package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.repository.LauncherPreferences
import com.example.util.AutoBackup
import com.example.util.SystemAlerts

/**
 * Runs the daily backup, then re-arms itself.
 *
 * v1.34.1: a failed backup is no longer silent. v1.38.0 (§33): saved
 * and failed both notify via SystemAlerts, tapping opens Backup.
 */
class AutoBackupReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = LauncherPreferences.getInstance(context)
        if (prefs.autoBackupEnabled.value) {
            // v1.38.0 (§33): saved -> quiet alert, failed -> problem
            // alert; both tap through to Backup & Restore.
            if (AutoBackup.perform(context, prefs)) {
                SystemAlerts.backupSaved(context, prefs)
            } else {
                SystemAlerts.backupFailed(context, prefs)
            }
        }
        AutoBackupScheduler.reschedule(context, prefs.autoBackupEnabled.value)
    }
}
