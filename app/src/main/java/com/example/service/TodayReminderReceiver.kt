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
import com.example.data.model.TaskItem
import com.example.data.repository.LauncherPreferences

/**
 * Delivers the light daily nudges of "Aaj ka Task" (v1.19.4) and the end of a
 * focus timer, then re-arms tomorrow's alarms.
 *
 * The tone rule is the point of this file: a morning reminder is a plan, an
 * evening reminder is a nudge, never a scolding. Nothing here says "you failed" —
 * it says what is left and that one small step is enough.
 */
class TodayReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(TodayReminderScheduler.EXTRA_KIND).orEmpty()
        if (kind.isEmpty()) return

        val prefs = LauncherPreferences.getInstance(context)
        when (kind) {
            TodayReminderScheduler.KIND_MORNING -> {
                val picks = pickedTasks(prefs)
                show(
                    context,
                    notificationId(kind),
                    "Aaj ki Checklist",
                    morningText(picks)
                )
                // The receiver re-arms both nudges for their next occurrence.
                TodayReminderScheduler.reschedule(context)
            }
            TodayReminderScheduler.KIND_EVENING -> {
                val picks = pickedTasks(prefs)
                show(
                    context,
                    notificationId(kind),
                    "Aaj ki Checklist",
                    eveningText(picks)
                )
                TodayReminderScheduler.reschedule(context)
            }
            TodayReminderScheduler.KIND_FOCUS_DONE -> {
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
        }
    }

    /** Today's picks, resolved to the live task rows (deleted tasks simply drop out). */
    private fun pickedTasks(prefs: LauncherPreferences): List<TaskItem> {
        val tasks = prefs.tasks.value
        return prefs.todayPicks.value.mapNotNull { id -> tasks.firstOrNull { it.id == id } }
    }

    private fun morningText(picks: List<TaskItem>): String {
        if (picks.isEmpty()) {
            return "Aaj ke 1–3 checklist items chuno — bas do minute lagenge."
        }
        val done = picks.count { it.isCompleted }
        if (done == picks.size) {
            return "Sab ${picks.size} items pehle hi pure ho gaye. Aaj ka din tumhara."
        }
        val names = picks.filter { !it.isCompleted }.joinToString(", ") { it.text }
        return "Aaj $done/${picks.size} pure. Baaki: $names"
    }

    private fun eveningText(picks: List<TaskItem>): String {
        if (picks.isEmpty()) {
            return "Aaj koi checklist item chuna nahi. Abhi ek chuno — kal se aadat ban jayegi."
        }
        val remaining = picks.filter { !it.isCompleted }
        if (remaining.isEmpty()) {
            return "Sab pure ho gaya. Kal phir milte hain."
        }
        val first = remaining.first().text
        return if (remaining.size == 1) {
            "Bas ek bacha hai: $first. Ek chhota step kaafi hai."
        } else {
            "${remaining.size} bache hain — pehle wala: $first. Ek chhota step kaafi hai."
        }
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
