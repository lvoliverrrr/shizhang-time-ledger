package com.shizhang.ledger.domain

/**
 * 桌面/直发许可码：`SZ1-<base64url(payload)>.<base64url(signature)>`
 * payload 为 `v=1&product=shizhang_pro&edition=desktop&issuedAt=<millis>&licenseId=<id>`，
 * 签名算法 ECDSA P-256 + SHA-256。App 只内置公钥。
 */
data class LicensePayload(
    val v: Int,
    val product: String,
    val edition: String,
    val issuedAt: Long,
    val licenseId: String,
)

object License {
    const val PREFIX = "SZ1-"
    const val PRODUCT = "shizhang_pro"

    fun payloadString(issuedAt: Long, licenseId: String, edition: String = "desktop", v: Int = 1): String =
        "v=$v&product=$PRODUCT&edition=$edition&issuedAt=$issuedAt&licenseId=$licenseId"

    fun parsePayload(s: String): LicensePayload? {
        val map = HashMap<String, String>()
        for (pair in s.split("&")) {
            val i = pair.indexOf('=')
            if (i <= 0) return null
            map[pair.substring(0, i)] = pair.substring(i + 1)
        }
        val v = map["v"]?.toIntOrNull() ?: return null
        val product = map["product"] ?: return null
        val edition = map["edition"] ?: return null
        val issuedAt = map["issuedAt"]?.toLongOrNull() ?: return null
        val licenseId = map["licenseId"] ?: return null
        if (licenseId.isBlank()) return null
        return LicensePayload(v, product, edition, issuedAt, licenseId)
    }

    /** 解析许可码；结构不合法或签名不通过返回 null。 */
    fun verify(code: String?, publicKeyB64: String = LICENSE_PUBLIC_KEY_B64): LicensePayload? {
        if (code.isNullOrBlank()) return null
        val c = code.trim()
        if (!c.startsWith(PREFIX)) return null
        val body = c.substring(PREFIX.length)
        val parts = body.split('.')
        if (parts.size != 2) return null
        val payloadBytes = base64UrlDecode(parts[0]) ?: return null
        val sig = base64UrlDecode(parts[1]) ?: return null
        if (sig.isEmpty()) return null
        val payload = parsePayload(payloadBytes.decodeToString()) ?: return null
        if (payload.v != 1 || payload.product != PRODUCT) return null
        if (!verifyEcdsaP256(payloadBytes, sig, publicKeyB64)) return null
        return payload
    }
}

fun base64Url(b: ByteArray): String = base64UrlEncode(b)