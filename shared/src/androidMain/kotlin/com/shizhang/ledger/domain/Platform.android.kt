package com.shizhang.ledger.domain

import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

actual fun verifyEcdsaP256(payload: ByteArray, signature: ByteArray, publicKeyBase64: String): Boolean {
    return try {
        val keyBytes = Base64.decode(publicKeyBase64, Base64.DEFAULT)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initVerify(key)
        sig.update(payload)
        sig.verify(signature)
    } catch (t: Throwable) {
        false
    }
}

private fun padB64(s: String): String {
    val r = s.length % 4
    return if (r == 0) s else s + "=".repeat(4 - r)
}

actual fun base64UrlEncode(bytes: ByteArray): String =
    Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

actual fun base64UrlDecode(s: String): ByteArray? = try {
    Base64.decode(padB64(s), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
} catch (t: Throwable) {
    null
}

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun encodePngBytes(bitmap: ImageBitmap): ByteArray {
    val out = ByteArrayOutputStream()
    bitmap.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
    return out.toByteArray()
}

actual fun upscaleImage(bitmap: ImageBitmap, factor: Int): ImageBitmap {
    if (factor <= 1) return bitmap
    val src = bitmap.asAndroidBitmap()
    val w = (src.width * factor).coerceAtLeast(1)
    val h = (src.height * factor).coerceAtLeast(1)
    val scaled = android.graphics.Bitmap.createScaledBitmap(src, w, h, true)
    return scaled.asImageBitmap()
}

actual fun logDebug(tag: String, msg: String) {
    // release 构建中由 R8 移除 Log 调用（见 proguard-rules.pro）
    android.util.Log.d(tag, msg)
}