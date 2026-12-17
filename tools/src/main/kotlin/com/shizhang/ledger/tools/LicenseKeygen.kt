/**
 * 时账 TIME LEDGER — 离线许可码工具（tools/license-keygen）
 *
 * 用法（在工程根目录）：
 *   ./gradlew :tools:licenseKeygen --args="keygen /path/to/outdir"
 *   SHIZHANG_LICENSE_PRIVATE_KEY=/path/to/private.pem ./gradlew :tools:licenseKeygen --args="issue --id SZ-2026-0001"
 *   ./gradlew :tools:licenseKeygen --args="issue --key /path/to/private.pem --id SZ-2026-0001 --edition desktop"
 *   ./gradlew :tools:licenseKeygen --args="verify SZ1-..."
 *   ./gradlew :tools:licenseKeygen --args="inspect SZ1-..."
 *
 * 注意：
 * - 生成/签发的私钥永远不要提交到仓库，也不要打进任何安装包。
 * - 产品公钥硬编码在 shared/commonMain/.../domain/Platform.kt（LICENSE_PUBLIC_KEY_B64），
 *   可用 verify 的 --pub 参数指定其他公钥（例如单测用的 TEST 公钥）。
 */
package com.shizhang.ledger.tools

import com.shizhang.ledger.domain.LICENSE_PUBLIC_KEY_B64
import com.shizhang.ledger.domain.License
import com.shizhang.ledger.domain.base64Url
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

private fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)

private fun pemWrap(label: String, der: ByteArray): String {
    val enc = Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(der)
    return "-----BEGIN $label-----\n$enc\n-----END $label-----\n"
}

private fun pemDecode(text: String, label: String): ByteArray {
    val body = text.lines()
        .filterNot { it.startsWith("-----") }
        .joinToString("")
        .trim()
    return Base64.getDecoder().decode(body)
}

private fun loadPrivateKey(path: String): PrivateKey {
    val f = File(path)
    if (!f.exists()) throw IllegalArgumentException("找不到私钥文件：${f.absolutePath}")
    val der = pemDecode(f.readText(), "PRIVATE KEY")
    return KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(der))
}

private fun cmdKeygen(args: List<String>): Int {
    val outDir = File(args.getOrNull(0) ?: "license_keys").apply { mkdirs() }
    val g = KeyPairGenerator.getInstance("EC")
    g.initialize(ECGenParameterSpec("secp256r1"))
    val kp = g.generateKeyPair()
    val privPem = pemWrap("PRIVATE KEY", kp.private.encoded)
    val pubDer = kp.public.encoded
    File(outDir, "shizhang_license_private.pem").writeText(privPem)
    File(outDir, "shizhang_license_public.der").writeBytes(pubDer)
    File(outDir, "shizhang_license_public.b64").writeText(b64(pubDer))
    println("已生成密钥对：")
    println("  私钥（离线保存，勿泄露）: ${File(outDir, "shizhang_license_private.pem").absolutePath}")
    println("  公钥（写入 shared/.../domain/Platform.kt 的 LICENSE_PUBLIC_KEY_B64）: ${b64(pubDer)}")
    return 0
}

private fun flagValue(args: List<String>, name: String): String? {
    val i = args.indexOf(name)
    return if (i >= 0 && i + 1 < args.size) args[i + 1] else null
}

private fun cmdIssue(args: List<String>): Int {
    val keyPath = flagValue(args, "--key") ?: System.getenv("SHIZHANG_LICENSE_PRIVATE_KEY")
    if (keyPath.isNullOrBlank()) {
        println("缺少私钥：--key <path> 或环境变量 SHIZHANG_LICENSE_PRIVATE_KEY")
        return 2
    }
    val product = flagValue(args, "--product") ?: License.PRODUCT
    if (product != License.PRODUCT) {
        println("产品不匹配：本工具只签发 ${License.PRODUCT}（收到 $product）")
        return 2
    }
    val id = flagValue(args, "--id") ?: "SZ-${System.currentTimeMillis()}"
    val edition = flagValue(args, "--edition") ?: "desktop"
    val issuedAt = flagValue(args, "--issued-at")?.toLongOrNull() ?: System.currentTimeMillis()
    val payload = License.payloadString(issuedAt = issuedAt, licenseId = id, edition = edition)
    val priv = loadPrivateKey(keyPath)
    val sig = Signature.getInstance("SHA256withECDSA")
    sig.initSign(priv)
    sig.update(payload.toByteArray(Charsets.UTF_8))
    val code = License.PREFIX + base64Url(payload.toByteArray(Charsets.UTF_8)) + "." + base64Url(sig.sign())
    println("payload: $payload")
    println("license: $code")
    return 0
}

private fun cmdVerify(args: List<String>): Int {
    val code = args.firstOrNull { !it.startsWith("--") } ?: run { println("用法: verify <code> [--pub <b64>]"); return 2 }
    val pub = flagValue(args, "--pub") ?: LICENSE_PUBLIC_KEY_B64
    val p = License.verify(code, pub)
    if (p == null) {
        println("INVALID")
        return 1
    }
    println("VALID product=${p.product} edition=${p.edition} issuedAt=${p.issuedAt} licenseId=${p.licenseId}")
    return 0
}

private fun cmdInspect(args: List<String>): Int {
    val code = args.firstOrNull { !it.startsWith("--") } ?: run { println("用法: inspect <code>"); return 2 }
    val body = code.trim().removePrefix(License.PREFIX)
    val first = body.split('.').firstOrNull() ?: return 1
    val raw = try {
        String(Base64.getUrlDecoder().decode(first.padEnd((first.length + 3) / 4 * 4, '=')), Charsets.UTF_8)
    } catch (t: Throwable) {
        println("无法解析 payload")
        return 1
    }
    val p = License.parsePayload(raw)
    println(raw)
    println(if (p == null) "payload 结构不合法" else "licenseId=${p.licenseId} edition=${p.edition} issuedAt=${p.issuedAt} v=${p.v}")
    return 0
}

private fun usage() {
    println(
        """
       时账 TIME LEDGER 离线许可码工具
         keygen <outDir>                              生成新的 EC P-256 密钥对（开发/自测用）
         issue --key <pem> --id <licenseId> [--edition desktop] [--issued-at <ms>]
                                                      用离线私钥签发许可码（或设 SHIZHANG_LICENSE_PRIVATE_KEY）
         verify <code> [--pub <b64>]                  用内置公钥验签
         inspect <code>                               只看 payload（不验签）
        """.trimIndent(),
    )
}

fun main(args: Array<String>) {
    val rc = when (args.firstOrNull()) {
        "keygen" -> cmdKeygen(args.drop(1))
        "issue", "sign" -> cmdIssue(args.drop(1))
        "verify" -> cmdVerify(args.drop(1))
        "inspect" -> cmdInspect(args.drop(1))
        else -> { usage(); 1 }
    }
    if (rc != 0) kotlin.system.exitProcess(rc)
}