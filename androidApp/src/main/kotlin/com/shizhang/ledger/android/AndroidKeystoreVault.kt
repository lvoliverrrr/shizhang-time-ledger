package com.shizhang.ledger.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.shizhang.ledger.data.EntitlementVault
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Pro 许可 token 加密缓存（Android）。
 *
 * - 密钥：Android Keystore 内生成不可导出的 AES-256-GCM 密钥（alias `shizhang.entitlement.v1`），明文永不离开 Keystore；
 * - 加密：每次写入生成随机 12 字节 IV，密文 = IV || ciphertext(+16B tag)，base64 后写应用私有目录 `entitlement.vault`（tmp+rename 原子写）；
 * - 卸载 / 清除数据时 Keystore 密钥一并销毁；解密失败（密钥失效、文件被改）返回 null，按未激活处理，用户可重新输入许可码；
 * - 读回的仍是许可码原文，isPro 每次重新做 ECDSA 验签，不信任存储的布尔值。
 */
class AndroidKeystoreVault(context: Context) : EntitlementVault {
    private val file = File(context.applicationContext.filesDir, "entitlement.vault")

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    override fun load(): String? {
        if (!file.isFile) return null
        return try {
            val raw = Base64.decode(file.readText(Charsets.UTF_8).trim(), Base64.NO_WRAP)
            if (raw.size <= IV_LEN) return null
            val iv = raw.copyOfRange(0, IV_LEN)
            val ct = raw.copyOfRange(IV_LEN, raw.size)
            val c = Cipher.getInstance(TRANSFORM)
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            String(c.doFinal(ct), Charsets.UTF_8)
        } catch (t: Throwable) {
            null
        }
    }

    override fun save(token: String?) {
        if (token.isNullOrBlank()) {
            try { file.delete() } catch (t: Throwable) {}
            return
        }
        try {
            val c = Cipher.getInstance(TRANSFORM)
            c.init(Cipher.ENCRYPT_MODE, key())
            val iv = c.iv
            val ct = c.doFinal(token.toByteArray(Charsets.UTF_8))
            val blob = Base64.encodeToString(iv + ct, Base64.NO_WRAP)
            val tmp = File(file.parentFile, "entitlement.vault.tmp")
            tmp.writeText(blob, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(blob, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (t: Throwable) {
            // 写失败不崩溃：本次会话仍可用（内存里的 token），下次启动需重新激活
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val ALIAS = "shizhang.entitlement.v1"
        private const val TRANSFORM = "AES/GCM/NoPadding"
        private const val IV_LEN = 12
        private const val TAG_BITS = 128
    }
}