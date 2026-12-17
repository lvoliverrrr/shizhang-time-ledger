package com.shizhang.ledger.data

import android.content.Context
import java.io.File

/** Android 应用私有目录存储：tmp + rename 原子写。 */
class AndroidStorageFile(context: Context) : StorageFile {
    private val file = File(context.filesDir, "shizhang_state.json")

    override fun readText(): String? {
        if (!file.exists()) return null
        return try { file.readText(Charsets.UTF_8) } catch (t: Throwable) { null }
    }

    override fun writeText(text: String) {
        val tmp = File(file.parentFile, "shizhang_state.json.tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(text, Charsets.UTF_8)
            tmp.delete()
        }
    }
}