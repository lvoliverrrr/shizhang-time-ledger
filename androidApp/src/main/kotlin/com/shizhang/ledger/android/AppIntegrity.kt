package com.shizhang.ledger.android

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import android.util.Base64
import com.shizhang.ledger.BuildConfig
import com.shizhang.ledger.domain.logDebug
import java.security.MessageDigest

/**
 * 安装包签名证书自校验（release）。
 *
 * - 从 PackageManager 读取当前 APK 的签名证书，算 SHA-256，与内置的期望摘要（release keystore 证书）比对；
 * - 期望摘要不以明文十六进制字符串出现在 dex 里：以两段 XOR 掩码后的 base64 常量保存，运行时还原；
 * - debug 构建直接放行；API 28+ 走 GET_SIGNING_CERTIFICATES（支持签名轮换历史），26/27 走 GET_SIGNATURES；
 * - 返回 false 时调用方（AppViewModel）只降级 Pro / 导出增强，不闪退、不删除用户数据；
 * - 日志只在 debug 构建输出（release 由 R8 移除 Log.d）。
 */
object AppIntegrity {
    private const val A0 = "WD1dzjUpMhfgbxpAwerUpEZiaEZFp5aKIvMDUuAKzbo="
    private const val A1 = "9P99g2oeP2Dn0H2t06TsdqtH8Hkk7nUI0gHdNG05PRI="

    /** 运行时还原期望的证书 SHA-256（32 字节）。 */
    private fun expectedDigest(): ByteArray {
        val a = Base64.decode(A0, Base64.DEFAULT)
        val b = Base64.decode(A1, Base64.DEFAULT)
        return ByteArray(a.size) { i -> (a[i].toInt() xor b[i % b.size].toInt()).toByte() }
    }

    fun isSignatureValid(ctx: Context): Boolean {
        if (BuildConfig.DEBUG) return true
        return try {
            val pm = ctx.packageManager
            val pkg = ctx.packageName
            val certs: List<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val si = info.signingInfo ?: return false
                val arr = if (si.hasMultipleSigners()) si.apkContentsSigners else si.signingCertificateHistory
                arr?.toList() ?: emptyList()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.toList() ?: emptyList()
            }
            if (certs.isEmpty()) return false
            val md = MessageDigest.getInstance("SHA-256")
            val want = expectedDigest()
            var ok = false
            for (c in certs) {
                md.reset()
                val got = md.digest(c.toByteArray())
                if (got.size == want.size && got.indices.all { got[it] == want[it] }) {
                    ok = true
                    break
                }
            }
            if (!ok) logDebug("AppIntegrity", "signature digest mismatch")
            ok
        } catch (t: Throwable) {
            logDebug("AppIntegrity", "check failed: ${t.javaClass.simpleName}")
            false
        }
    }
}