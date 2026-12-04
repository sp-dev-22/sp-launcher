package com.example.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.util.DailyFocus

/**
 * Fires a daily auto-backup at a fixed time of day (v1.34.1).
 *
 * Before v1.34.1 the alarm was set 24h after the toggle was switched on, so the
 * backup drifted with the toggle time instead of running once a day at a quiet
 * hour. Now it fires at [BACKUP_MINUTES] local time every day: [reschedule]
 * always arms the *next* 03:00 (today if it is still ahead, otherwise tomorrow),
 * and the receiver re-arms itself after every fire, so one alarm at a time is
 * all this ever needs. One alarm at a time; each fire asks for the next.
 */
object AutoBackupScheduler {

    private const val SCHEME = "spbackup"

    /** 03:00 local — the phone is idle, the user is asleep, nothing is in the way. */
    const val BACKUP_MINUTES = 3 * 60

    /** The channel a failed auto-backup is reported on (v1.34.1). */
    const val CHANNEL_ID = "backup_channel"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Backup",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Auto backup fail hone par batata hai"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun alarmManager(context: Context): AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, AutoBackupReceiver::class.java).apply {
            data = Uri.parse("$SCHEME://next")
        }
        return PendingIntent.getBroadcast(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun cancel(context: Context) {
        val am = alarmManager(context) ?: return
        val pi = pendingIntent(context)
        am.cancel(pi)
        pi.cancel()
    }

    fun reschedule(context: Context, enabled: Boolean) {
        cancel(context)
        if (!enabled) return
        val am = alarmManager(context) ?: return
        val next = DailyFocus.nextOccurrence(BACKUP_MINUTES, System.currentTimeMillis())
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pendingIntent(context))
    }
}
