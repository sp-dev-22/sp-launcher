package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.repository.LauncherPreferences
import com.example.util.DailyFocus
import com.example.util.ExactAlarms
import com.example.util.LowBatteryMode

/**
 * Low Battery Mode's time-window alarm (v1.36.0, FUTURE_UPDATES §25).
 *
 * One alarm at a time, armed for the next window edge (start or end,
 * whichever comes first). When it fires the mode is re-evaluated and
 * the alarm re-arms itself for the following edge — the same
 * one-alarm pattern as AutoBackupScheduler. The battery-percentage
 * trigger needs no alarm: the ViewModel's battery receiver, the
 * launcher-resume check and the 60-second MainScreen tick cover it.
 */
class LowBatteryReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = LauncherPreferences.getInstance(context)
        LowBatteryMode.evaluate(context, prefs)
        LowBatteryScheduler.reschedule(context, prefs)
    }
}

object LowBatteryScheduler {

    private const val SCHEME = "splowbattery"

    private fun alarmManager(context: Context): AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, LowBatteryReceiver::class.java).apply {
            data = Uri.parse("$SCHEME://edge")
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

    /**
     * Arms the next window edge while the Timer trigger is on; cancels when it
     * is off. Exact when allowed, inexact otherwise (see [ExactAlarms]) —
     * a window edge a few minutes late in Doze is still caught by the
     * resume/minute checks.
     */
    fun reschedule(context: Context, prefs: LauncherPreferences) {
        cancel(context)
        if (!prefs.lowBatteryTimerTrigger.value) return
        val am = alarmManager(context) ?: return
        val now = System.currentTimeMillis()
        val nextStart = DailyFocus.nextOccurrence(prefs.lowBatteryStartMinutes.value, now)
        val nextEnd = DailyFocus.nextOccurrence(prefs.lowBatteryEndMinutes.value, now)
        ExactAlarms.schedule(am, minOf(nextStart, nextEnd), pendingIntent(context))
    }
}
