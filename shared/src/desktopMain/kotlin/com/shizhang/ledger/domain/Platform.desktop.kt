package com.shizhang.ledger.domain

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

actual fun verifyEcdsaP256(payload: ByteArray, signature: ByteArray, publicKeyBase64: String): Boolean {
    return try {
        val keyBytes = Base64.getDecoder().decode(publicKeyBase64)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initVerify(key)
        sig.update(payload)
        sig.verify(signature)
    } catch (t: Throwable) {
        false
    }
}

actual fun base64UrlEncode(bytes: ByteArray): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

actual fun base64UrlDecode(s: String): ByteArray? = try {
    val padded = if (s.length % 4 == 0) s else s + "=".repeat(4 - s.length % 4)
    Base64.getUrlDecoder().decode(padded)
} catch (t: Throwable) {
    null
}

actual fun nowMillis(): Long = System.currentTimeMillis()

actual fun encodePngBytes(bitmap: ImageBitmap): ByteArray {
    val skiaBitmap = bitmap.asSkiaBitmap()
    val image = Image.makeFromBitmap(skiaBitmap)
    val data = image.encodeToData(EncodedImageFormat.PNG) ?: return ByteArray(0)
    return data.bytes
}

actual fun upscaleImage(bitmap: ImageBitmap, factor: Int): ImageBitmap {
    if (factor <= 1) return bitmap
    val skiaBitmap = bitmap.asSkiaBitmap()
    val w = (skiaBitmap.width * factor).coerceAtLeast(1)
    val h = (skiaBitmap.height * factor).coerceAtLeast(1)
    val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
    val canvas = surface.canvas
    canvas.drawImageRect(
        Image.makeFromBitmap(skiaBitmap),
        org.jetbrains.skia.Rect.makeWH(skiaBitmap.width.toFloat(), skiaBitmap.height.toFloat()),
        org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()),
        org.jetbrains.skia.SamplingMode.LINEAR,
        null,
        true,
    )
    val snap = surface.makeImageSnapshot()
    return snap.toComposeImageBitmap()
}

actual fun logDebug(tag: String, msg: String) {
    if (System.getenv("SHIZHANG_DEBUG") == "1") println("[$tag] $msg")
}