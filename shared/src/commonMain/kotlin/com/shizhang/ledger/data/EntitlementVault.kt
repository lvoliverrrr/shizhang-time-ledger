package com.shizhang.ledger.data

/**
 * Pro 许可 token 的本地加密缓存抽象。
 *
 * 落盘时由平台实现加密（Android：Android Keystore AES-GCM；Windows 桌面：DPAPI；其他桌面：混淆信封），
 * 读回的是许可码原文，调用方（AppViewModel.isPro）每次仍必须重新做 ECDSA 验签——绝不信任任何存储的布尔值。
 */
interface EntitlementVault {
    /** 读回明文 token；不存在或解密失败返回 null。 */
    fun load(): String?

    /** 加密写入；token 为 null 或空表示清除。 */
    fun save(token: String?)
}

/** 进程内内存实现（测试 / 不落盘场景）。 */
class MemoryEntitlementVault(initial: String? = null) : EntitlementVault {
    var token: String? = initial
    var saves = 0
    override fun load(): String? = token
    override fun save(token: String?) {
        this.token = token?.takeIf { it.isNotBlank() }
        saves++
    }
}