package com.shizhang.ledger.desktop

import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.domain.signed
import com.shizhang.ledger.ui.HostBridge
import java.awt.Color
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.io.File

/** 桌面宿主：无系统闹钟（由 ticker 跨日结算），存图到 ~/Pictures/时账，系统托盘通知。 */
class DesktopHost : HostBridge {
    override val isDesktop: Boolean = true
    private var tray: TrayIcon? = null

    override fun requestNotificationPermission() {}

    override fun rescheduleAlarm(data: AppData) {}

    override fun cancelAlarm() {}

    override suspend fun savePng(bytes: ByteArray, fileName: String): String {
        return try {
            val home = File(System.getProperty("user.home"))
            val pics = File(home, "Pictures")
            val isMonth = fileName.startsWith("时账月票")
            val dir = if (pics.isDirectory) File(pics, "时账") else File(home, "Documents/时账")
            dir.mkdirs()
            File(dir, fileName).writeBytes(bytes)
            val where = if (pics.isDirectory) "图片/时账" else "文稿/时账"
            if (isMonth) "月票已存到 $where" else "小票已存到 $where"
        } catch (t: Throwable) {
            "保存失败，请重试"
        }
    }

    override fun notifyReceipt(summary: DaySummary) {
        try {
            if (!SystemTray.isSupported()) return
            val t = tray ?: run {
                val img = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics()
                g.color = Color(0xD9, 0x49, 0x34)
                g.fillRect(0, 0, 16, 16)
                g.dispose()
                TrayIcon(img, "时账 TIME LEDGER").also {
                    SystemTray.getSystemTray().add(it)
                    tray = it
                }
            }
            val body = if (summary.net >= 0) "今天净赚 ${signed(summary.net)} 分 · 还能玩 ${summary.net} 分钟 3A"
            else "今天透支 ${-summary.net} 分 · 明天先还"
            t.displayMessage("时账 · 今天的小票打好了", body, TrayIcon.MessageType.NONE)
        } catch (t: Throwable) {
        }
    }
}