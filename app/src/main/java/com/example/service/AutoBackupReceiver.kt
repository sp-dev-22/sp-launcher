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
import com.example.util.AutoBackup

/**
 * Runs the daily backup, then re-arms itself.
 *
 * v1.34.1: a failed backup is no longer silent. [AutoBackup.perform] returns
 * false when there is no folder, the folder grant is gone, or the write fails —
 * before, that just vanished; now the user gets one notification saying the
 * auto backup failed and to check the backup folder. The backup itself still
 * runs exactly as before (same JSON, same last-7-days retention).
 */
class AutoBackupReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = LauncherPreferences.getInstance(context)
        if (prefs.autoBackupEnabled.value) {
            val ok = AutoBackup.perform(context, prefs)
            if (!ok) showFailure(context)
        }
        AutoBackupScheduler.reschedule(context, prefs.autoBackupEnabled.value)
    }

    private fun showFailure(context: Context) {
        AutoBackupScheduler.ensureChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val text = "Auto backup fail ho gaya. Backup folder check karo — folder dobara chuno."
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, AutoBackupScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle("Auto backup fail ho gaya")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the notify call.
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 47808
    }
}
