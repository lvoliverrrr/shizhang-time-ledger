package com.shizhang.ledger.desktop

import com.shizhang.ledger.data.EntitlementVault
import com.sun.jna.platform.win32.Crypt32Util
import java.io.File
import java.util.Base64

/**
 * 桌面端 Pro 许可 token 加密缓存。
 *
 * - Windows：Windows DPAPI（CurrentUser 作用域；JNA 直接调 CryptProtectData / CryptUnprotectData）。
 *   密文只能被同一 Windows 用户解开：拷走文件或换用户都无法还原。
 * - DPAPI 不可用（如受限账户/调用失败）或其他系统（macOS/Linux）：退化为「混淆信封」
 *   （固定前缀 + 与应用常量异或 + base64），只提高手工篡改门槛，不等同于加密（见 DECISIONS）。
 * - 无论哪种方式，读回的 token 仍要在 AppViewModel.isPro 里做 ECDSA 验签，不信任存储的布尔值。
 */
class DesktopEntitlementVault(private val dir: File) : EntitlementVault {
    private val file = File(dir, "entitlement.vault")
    private val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")

    override fun load(): String? {
        if (!file.isFile) return null
        return try {
            val text = file.readText(Charsets.UTF_8).trim()
            when {
                text.startsWith(DPAPI_PREFIX) -> {
                    val ct = Base64.getDecoder().decode(text.substring(DPAPI_PREFIX.length))
                    String(Crypt32Util.cryptUnprotectData(ct), Charsets.UTF_8)
                }
                text.startsWith(OBF_PREFIX) -> {
                    val raw = Base64.getDecoder().decode(text.substring(OBF_PREFIX.length))
                    String(mask(raw), Charsets.UTF_8)
                }
                else -> null
            }
        } catch (t: Throwable) {
            null
        }
    }

    override fun save(token: String?) {
        if (token.isNullOrBlank()) {
            try { file.delete() } catch (t: Throwable) {}
            return
        }
        try { dir.mkdirs() } catch (t: Throwable) {}
        val bytes = token.toByteArray(Charsets.UTF_8)
        var payload: String? = null
        if (isWindows) {
            payload = try {
                DPAPI_PREFIX + Base64.getEncoder().encodeToString(Crypt32Util.cryptProtectData(bytes))
            } catch (t: Throwable) {
                null
            }
        }
        if (payload == null) payload = OBF_PREFIX + Base64.getEncoder().encodeToString(mask(bytes))
        try {
            val tmp = File(dir, "entitlement.vault.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(payload, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (t: Throwable) {
            // 写失败不崩溃：本次会话仍可用（内存里的 token），下次启动需重新激活
        }
    }

    /** XOR 掩码（自反：再调用一次即还原）。 */
    private fun mask(b: ByteArray): ByteArray = ByteArray(b.size) { i -> (b[i].toInt() xor KEY[i % KEY.size].toInt()).toByte() }

    companion object {
        const val DPAPI_PREFIX = "dpapi1:"
        const val OBF_PREFIX = "obf1:"

        // 应用内固定混淆掩码（非密钥；仅避免明文落盘与手工改写）
        private val KEY = byteArrayOf(
            58, 47, 97, 106, -34, -34, -106, 22, 112, 21, -3, -81,
            112, -125, 66, 24, 79, -9, -123, -13, 116, -25, 104, -15,
        )
    }
}