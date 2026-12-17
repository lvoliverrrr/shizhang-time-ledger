package com.shizhang.ledger.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.data.StorageFile
import com.shizhang.ledger.ui.App
import com.shizhang.ledger.ui.AppViewModel
import java.awt.Dimension
import java.io.File

/** 桌面端状态文件：macOS 写 Application Support，Windows 写 %APPDATA%，Linux 写 ~/.local/share。 */
class DesktopStorageFile(private val dir: File = defaultDataDir()) : StorageFile {
    private val file = File(dir, "shizhang_state.json")

    override fun readText(): String? {
        if (!file.exists()) return null
        return try { file.readText(Charsets.UTF_8) } catch (t: Throwable) { null }
    }

    override fun writeText(text: String) {
        dir.mkdirs()
        val tmp = File(dir, "shizhang_state.json.tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(text, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        fun defaultDataDir(): File {
            val home = System.getProperty("user.home")
            val os = System.getProperty("os.name").lowercase()
            return when {
                os.contains("mac") -> File(home, "Library/Application Support/ShiZhang")
                os.contains("win") -> File(System.getenv("APPDATA") ?: home, "ShiZhang")
                else -> File(home, ".local/share/ShiZhang")
            }
        }
    }
}

fun main() = application {
    val state = rememberWindowState(width = 430.dp, height = 900.dp, position = WindowPosition(Alignment.Center))
    val host = remember { DesktopHost() }
    val dataDir = remember { DesktopStorageFile.defaultDataDir() }
    val vault = remember { DesktopEntitlementVault(dataDir) }
    val vm = remember { AppViewModel(LedgerRepo(DesktopStorageFile(dataDir)), host, vault = vault) }
    Window(
        onCloseRequest = ::exitApplication,
        title = "时账 TIME LEDGER",
        state = state,
        onPreviewKeyEvent = { e ->
            if (e.type == KeyEventType.KeyDown && e.key == Key.Escape) {
                // 与 Android 返回键一致：先关浮层/返回上一屏；已在今日页则退出应用
                if (vm.handleBack()) true else { exitApplication(); true }
            } else false
        },
    ) {
        window.minimumSize = Dimension(390, 700)
        App(vm)
    }
}