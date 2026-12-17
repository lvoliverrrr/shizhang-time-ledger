package com.shizhang.ledger.android

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.DaySummary
import com.shizhang.ledger.ui.HostBridge
import java.io.File
import java.io.FileOutputStream

class AndroidHost(
    private val ctx: Context,
    private val requestPermission: () -> Unit,
) : HostBridge {
    override val isDesktop: Boolean = false

    override fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!ok) requestPermission()
    }

    override fun rescheduleAlarm(data: AppData) {
        AlarmScheduler.reschedule(ctx, data)
    }

    override fun cancelAlarm() {
        AlarmScheduler.cancel(ctx)
    }

    override suspend fun savePng(bytes: ByteArray, fileName: String): String {
        val isMonth = fileName.startsWith("时账月票")
        val toast = if (isMonth) "月票已存到相册 · 图片/时账" else "小票已存到相册 · 图片/时账"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = ctx.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/时账")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                    return toast
                }
            } else {
                val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                if (ok) {
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "时账")
                    dir.mkdirs()
                    val f = File(dir, fileName)
                    FileOutputStream(f).use { it.write(bytes) }
                    MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), arrayOf("image/png"), null)
                    return if (isMonth) "月票已存到 图片/时账" else "小票已存到 图片/时账"
                }
            }
        } catch (t: Throwable) {
            // fall through to app-private fallback
        }
        return try {
            val dir = File(ctx.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: ctx.filesDir, "时账")
            dir.mkdirs()
            val f = File(dir, fileName)
            FileOutputStream(f).use { it.write(bytes) }
            "已存到 ${f.absolutePath}"
        } catch (t: Throwable) {
            "保存失败，请重试"
        }
    }

    override fun notifyReceipt(summary: DaySummary) {
        // Android 由 AlarmReceiver 发系统通知；前台不重复提醒
    }

    override fun isAppSignatureValid(): Boolean = AppIntegrity.isSignatureValid(ctx)
}