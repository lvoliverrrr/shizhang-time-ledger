package com.shizhang.ledger.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** 跨端文件存储抽象：Android 写应用私有目录，桌面写应用支持目录。 */
interface StorageFile {
    fun readText(): String?
    fun writeText(text: String)
}

object DataCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun encode(d: AppData): String = json.encodeToString(d)

    fun decode(text: String?): AppData? {
        if (text.isNullOrBlank()) return null
        return try {
            json.decodeFromString<AppData>(text)
        } catch (t: Throwable) {
            null
        }
    }
}

class LedgerRepo(private val file: StorageFile) {
    fun load(): AppData {
        val text = try {
            file.readText()
        } catch (t: Throwable) {
            null
        }
        return DataCodec.decode(text) ?: AppData()
    }
    fun save(d: AppData) {
        try {
            file.writeText(DataCodec.encode(d))
        } catch (t: Throwable) {
            // 写失败不崩溃：保留内存状态，下次保存再试
        }
    }
}