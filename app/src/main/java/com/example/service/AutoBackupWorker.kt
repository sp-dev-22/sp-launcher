package com.example.service

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.repository.LauncherPreferences
import com.example.util.AutoBackup
import com.example.util.SystemAlerts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Runs one auto-backup off the main thread (v1.44.0).
 *
 * Building the ZIP (backup.json plus every wallpaper JPG) and writing it
 * through the Storage Access Framework is far too heavy for a
 * BroadcastReceiver's main thread, and can outlast the broadcast window.
 * [AutoBackupReceiver] only enqueues this worker and re-arms the daily
 * alarm; the work itself — and the saved/failed notification — happens
 * here, on an IO dispatcher, under WorkManager's process guarantees.
 * Unique work with KEEP so a second fire cannot run two backups at once.
 */
class AutoBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        val prefs = LauncherPreferences.getInstance(context)
        if (!prefs.autoBackupEnabled.value) {
            // Turned off between the alarm firing and the worker running.
            return@withContext Result.success()
        }
        try {
            // v1.38.0 (§33): saved -> quiet alert, failed -> problem
            // alert; both tap through to Backup & Restore.
            if (AutoBackup.perform(context, prefs)) {
                SystemAlerts.backupSaved(context, prefs)
            } else {
                SystemAlerts.backupFailed(context, prefs)
            }
            Result.success()
        } catch (_: Exception) {
            // AutoBackup.perform already turns its own failures into false;
            // this is only for the unexpected. Report once, do not retry —
            // the next daily alarm is the retry.
            try {
                SystemAlerts.backupFailed(context, prefs)
            } catch (_: Exception) {
            }
            Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_ONE_TIME = "auto_backup_now"

        /** Enqueues one backup run; a queued/running one is kept, not duplicated. */
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<AutoBackupWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_ONE_TIME, ExistingWorkPolicy.KEEP, request
            )
        }
    }
}
