package com.example.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.util.ExactAlarms

/**
 * The alarm that closes a focus timer (v1.19.4).
 *
 * v1.34.1: the morning (08:30) and evening (19:00) "Aaj ka Task" nudges are
 * gone, with the picker — [reschedule] and the morning/evening kinds went with
 * them. Only the focus timer is left: [scheduleFocusEnd] arms it,
 * [cancelFocusEnd] drops it when the timer is stopped early. The channel stays
 * because the focus-done notification still uses it.
 *
 * Exact when the phone allows it, inexact otherwise — the same rule the other
 * reminders follow. No permission beyond the notification one the app already
 * asks for.
 */
object TodayReminderScheduler {

    const val CHANNEL_ID = "today_channel"

    const val EXTRA_KIND = "today_extra_kind"
    const val KIND_FOCUS_DONE = "focus_done"

    private const val SCHEME = "sptoday"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Aaj ki Checklist",
                // v1.28.0: the daily checklist nudges channel.
                // v1.34.1: the nudges are gone; the channel now only carries
                // the focus-timer-done notification.
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Focus timer khatam hone ki notification"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun alarmManager(context: Context): AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    private fun pendingIntent(context: Context, kind: String): PendingIntent {
        val intent = Intent(context, TodayReminderReceiver::class.java).apply {
            data = Uri.parse("$SCHEME://$kind")
            putExtra(EXTRA_KIND, kind)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, kind.hashCode(), intent, flags)
    }

    /** Arms the alarm that says a focus timer is over. */
    fun scheduleFocusEnd(context: Context, endMillis: Long) {
        val am = alarmManager(context) ?: return
        if (endMillis <= System.currentTimeMillis()) return
        ExactAlarms.schedule(am, endMillis, pendingIntent(context, KIND_FOCUS_DONE))
    }

    /** Drops a focus timer alarm the user stopped early. */
    fun cancelFocusEnd(context: Context) {
        val am = alarmManager(context) ?: return
        val pi = pendingIntent(context, KIND_FOCUS_DONE)
        am.cancel(pi)
        pi.cancel()
    }
}
