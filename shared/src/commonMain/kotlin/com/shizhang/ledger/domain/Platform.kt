package com.shizhang.ledger.domain

/** 产品许可公钥（X.509 SubjectPublicKeyInfo, Base64）。对应私钥离线保存在 secure/license/，绝不进仓库与安装包。 */
const val LICENSE_PUBLIC_KEY_B64: String =
    "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEQaJuX0MsMx4VWMQVN4A89P4KT+earKaIGacOYOfCRCsv2xE0apa7lA3DRUNb/iUF14zpKaTH4sksRZB0tn7lWg=="

expect fun verifyEcdsaP256(payload: ByteArray, signature: ByteArray, publicKeyBase64: String): Boolean

expect fun base64UrlEncode(bytes: ByteArray): String

expect fun base64UrlDecode(s: String): ByteArray?

expect fun nowMillis(): Long

expect fun encodePngBytes(bitmap: androidx.compose.ui.graphics.ImageBitmap): ByteArray

/** 位图整数倍放大（Pro 高清导出用；无更好方案时按双线性放大）。 */
expect fun upscaleImage(bitmap: androidx.compose.ui.graphics.ImageBitmap, factor: Int): androidx.compose.ui.graphics.ImageBitmap

expect fun logDebug(tag: String, msg: String)