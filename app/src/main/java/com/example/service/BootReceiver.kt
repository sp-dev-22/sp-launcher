package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.repository.LauncherPreferences
import com.example.util.FocusTimerController
import com.example.util.LowBatteryMode

/** Re-arms Study Manager, Alert and Task reminders after a reboot or app update. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val prefs = LauncherPreferences.getInstance(context)
                StudyReminderScheduler.rescheduleAll(context, prefs.studyCourses.value)
                AlertReminderScheduler.rescheduleAll(context, prefs.alerts.value)
                TaskReminderScheduler.rescheduleAll(context, prefs.tasks.value)
                StudyPopupScheduler.reschedule(context, prefs.popupSettings.value)
                AutoBackupScheduler.reschedule(context, prefs.autoBackupEnabled.value)
                // v1.30.0: the daily Recharge validity check (KEEP — already
                // enqueued work is left alone).
                RechargeValidityWorker.enqueue(context)
                // v1.34.1: the "Aaj ka Task" morning/evening nudges are gone,
                // so there is nothing to re-arm here — only a running focus timer.
                // v1.36.0 (§25): Low Battery Mode state + snapshot persist
                // across reboot — re-evaluate against the trigger now and
                // re-arm the time-window edge alarm.
                LowBatteryMode.evaluate(context, prefs)
                LowBatteryScheduler.reschedule(context, prefs)
                // v1.42.0: a persisted Focus session settles after reboot /
                // update too — recorded if its time ran out, break resumed
                // if the break ended. The hourglass itself returns when
                // the launcher next opens (foreground-service rules).
                FocusTimerController.restoreOnLaunch(context)
                val focusEnd = prefs.focusEndsAtMillis.value
                if (prefs.focusTaskId.value != null && focusEnd > System.currentTimeMillis()) {
                    TodayReminderScheduler.scheduleFocusEnd(context, focusEnd)
                }
            }
        }
    }
}
