package com.example.service

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.LauncherPreferences

/**
 * Delivers the end of a focus timer (v1.19.4).
 *
 * v1.34.1: the morning and evening "Aaj ka Task" nudges are gone, with the
 * picker — only the focus-done alarm is left. The tone rule still holds: the
 * notification says what is next, never a scolding.
 */
class TodayReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(TodayReminderScheduler.EXTRA_KIND).orEmpty()
        if (kind != TodayReminderScheduler.KIND_FOCUS_DONE) return

        val prefs = LauncherPreferences.getInstance(context)
        val minutes = prefs.focusMinutes.value
        // The timer is over: clear it so Home stops counting down.
        prefs.saveFocus(null, 0L, 0)
        show(
            context,
            notificationId(kind),
            "Focus pura",
            if (minutes > 0) {
                "$minutes minute ho gaye. Checklist item tick kar do, ya ek break le lo."
            } else {
                "Focus session khatam. Checklist item tick kar do, ya ek break le lo."
            }
        )
    }

    private fun notificationId(kind: String): Int = "today-$kind".hashCode()

    private fun show(context: Context, id: Int, title: String, text: String) {
        TodayReminderScheduler.ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, TodayReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the notify call.
        }
    }
}
