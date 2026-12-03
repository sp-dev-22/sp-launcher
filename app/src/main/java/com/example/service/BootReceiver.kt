package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.repository.LauncherPreferences

/** Re-arms Study Manager, Alert, Task and Aaj ka Task reminders after a reboot or app update. */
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
                // Aaj ka Task (v1.19.4): the daily nudges and any running focus timer.
                TodayReminderScheduler.reschedule(context)
                val focusEnd = prefs.focusEndsAtMillis.value
                if (prefs.focusTaskId.value != null && focusEnd > System.currentTimeMillis()) {
                    TodayReminderScheduler.scheduleFocusEnd(context, focusEnd)
                }
            }
        }
    }
}
