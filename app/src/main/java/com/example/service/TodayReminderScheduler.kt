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
import com.example.util.ExactAlarms

/**
 * Schedules the two light daily nudges of "Aaj ka Task" (v1.19.4), plus the alarm
 * that closes a focus timer.
 *
 * Both nudges are one-off alarms for the *next* occurrence: the receiver re-arms
 * them for the following day, so nothing depends on an exact repeating alarm
 * (which the system moves around in Doze anyway). Exact when the phone allows it,
 * inexact otherwise — the same rule the other reminders follow.
 *
 * Times are deliberately gentle: a morning reminder (08:30) and a soft evening one
 * (19:00). No permission beyond the notification one the app already asks for.
 */
object TodayReminderScheduler {

    const val CHANNEL_ID = "today_channel"

    const val EXTRA_KIND = "today_extra_kind"
    const val KIND_MORNING = "morning"
    const val KIND_EVENING = "evening"
    const val KIND_FOCUS_DONE = "focus_done"

    /** 08:30 local — "aaj ke tasks yaad dilao". */
    const val MORNING_MINUTES = 8 * 60 + 30

    /** 19:00 local — a soft reminder for whatever is left. */
    const val EVENING_MINUTES = 19 * 60

    private const val SCHEME = "sptoday"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Aaj ki Checklist",
                // v1.28.0: the daily checklist nudges channel.
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Morning and evening nudges for today's checklist"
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

    /** Arms the next morning and evening nudge. Safe to call any number of times. */
    fun reschedule(context: Context) {
        ensureChannel(context)
        val am = alarmManager(context) ?: return
        val now = System.currentTimeMillis()
        scheduleDaily(am, context, KIND_MORNING, MORNING_MINUTES, now)
        scheduleDaily(am, context, KIND_EVENING, EVENING_MINUTES, now)
    }

    private fun scheduleDaily(
        am: AlarmManager,
        context: Context,
        kind: String,
        minutesOfDay: Int,
        now: Long
    ) {
        ExactAlarms.schedule(
            am,
            DailyFocus.nextOccurrence(minutesOfDay, now),
            pendingIntent(context, kind)
        )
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
