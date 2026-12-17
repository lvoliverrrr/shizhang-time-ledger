package com.shizhang.ledger.android

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.shizhang.ledger.R
import com.shizhang.ledger.data.AppData
import com.shizhang.ledger.data.AndroidStorageFile
import com.shizhang.ledger.data.LedgerRepo
import com.shizhang.ledger.domain.LedgerEngine
import com.shizhang.ledger.domain.nextBedTriggerMs
import com.shizhang.ledger.domain.signed
import kotlinx.datetime.TimeZone

object AlarmScheduler {
    private const val REQ = 1001
    const val ACTION_BED = "com.shizhang.ledger.action.BED_ALARM"

    private fun pending(ctx: Context): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_BED)
        return PendingIntent.getBroadcast(
            ctx, REQ, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun reschedule(ctx: Context, data: AppData) {
        if (!data.onboardingDone || data.manualMode) {
            cancel(ctx)
            return
        }
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val trigger = nextBedTriggerMs(System.currentTimeMillis(), TimeZone.currentSystemDefault(), data.bedMinutes)
            val pi = pending(ctx)
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            }
        } catch (t: Throwable) {
            // 权限被撤销等异常不崩溃
        }
    }

    fun cancel(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pending(ctx))
        } catch (t: Throwable) {
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        try {
            val app = context.applicationContext
            val repo = LedgerRepo(AndroidStorageFile(app))
            val data = repo.load()
            if (!data.onboardingDone || data.manualMode) return
            val tz = TimeZone.currentSystemDefault()
            val now = System.currentTimeMillis()
            val (d2, roll) = LedgerEngine.rolloverIfNeeded(data, now, tz)
            if (roll.closedDayKey != null) {
                repo.save(d2)
                d2.summaries[roll.closedDayKey]?.let { NotificationHelper.postReceipt(app, it.dayKey, it.net, it.count) }
            } else if (d2 != data) {
                repo.save(d2)
            }
            AlarmScheduler.reschedule(app, repo.load())
        } catch (t: Throwable) {
            // 失败不影响系统；下次打开 App 会补结算
        } finally {
            try { pending.finish() } catch (t: Throwable) {}
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        try {
            val app = context.applicationContext
            val data = LedgerRepo(AndroidStorageFile(app)).load()
            if (data.onboardingDone && !data.manualMode) AlarmScheduler.reschedule(app, data)
        } catch (t: Throwable) {
        }
    }
}

object NotificationHelper {
    const val CHANNEL_ID = "daily_receipt"
    private const val NOTIFY_ID = 2001

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(CHANNEL_ID, "每日小票", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "到睡点时提醒今天的小票已打好"
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    fun postReceipt(ctx: Context, dayKey: String, net: Int, count: Int) {
        try {
            ensureChannel(ctx)
            val body = if (net >= 0) "今天净赚 ${signed(net)} 分 · 还能玩 $net 分钟 3A"
            else "今天透支 ${-net} 分 · 明天先还"
            val open = Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_receipt", true)
            }
            val pi = PendingIntent.getActivity(
                ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_ledger)
                .setContentTitle("时账 · 今天的小票打好了")
                .setContentText(body)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFY_ID, n)
        } catch (t: Throwable) {
        }
    }
}