package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.repository.LauncherPreferences
import com.example.util.AutoBackup
import com.example.util.SystemAlerts

/**
 * Daily auto-backup alarm entry point: hands the heavy ZIP/SAF work to
 * [AutoBackupWorker] (off the main thread, v1.44.0) and re-arms itself.
 * The reschedule happens even if enqueueing fails, so one bad day can
 * never silently stop the daily backup.
 *
 * v1.34.1: a failed backup is no longer silent. v1.38.0 (§33): saved
 * and failed both notify via SystemAlerts, tapping opens Backup.
 */
class AutoBackupReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = LauncherPreferences.getInstance(context)
        val enabled = prefs.autoBackupEnabled.value
        try {
            if (enabled) {
                try {
                    AutoBackupWorker.enqueue(context)
                } catch (_: Exception) {
                    // WorkManager unavailable for some reason — fall back to
                    // goAsync on a background thread rather than skipping
                    // today's backup or doing ZIP/SAF work on the main thread.
                    runWithGoAsync(context, prefs)
                }
            }
        } finally {
            AutoBackupScheduler.reschedule(context, enabled)
        }
    }

    private fun runWithGoAsync(context: Context, prefs: LauncherPreferences) {
        val pending = goAsync()
        val appContext = context.applicationContext
        Thread {
            try {
                if (AutoBackup.perform(appContext, prefs)) {
                    SystemAlerts.backupSaved(appContext, prefs)
                } else {
                    SystemAlerts.backupFailed(appContext, prefs)
                }
            } catch (_: Exception) {
                try {
                    SystemAlerts.backupFailed(appContext, prefs)
                } catch (_: Exception) {
                }
            } finally {
                pending.finish()
            }
        }.start()
    }
}
