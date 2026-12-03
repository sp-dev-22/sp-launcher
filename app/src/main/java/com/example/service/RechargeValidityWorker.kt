package com.example.service

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.model.daysLeft
import com.example.data.model.todayIso
import com.example.data.repository.LauncherPreferences
import java.util.concurrent.TimeUnit

/**
 * Mobile Recharge validity notifications (v1.30.0): once a day, checks
 * every Recharge Manager plan and notifies when a plan's validity ends
 * tomorrow (1 day left) or today (0 days left), so a recharge is never
 * missed. Tapping the notification opens the Recharge Manager.
 *
 * Battery-friendly: one periodic WorkManager job a day (the system picks
 * the time, survives reboots and updates), no exact alarms. Each plan has
 * a "Validity reminder" switch (default ON); OFF plans never notify. A
 * warning fires once per (plan, end date, days left) — the stored key
 * stops the same warning from repeating if the worker runs twice in a
 * day, and a recharged plan (new end date) warns again when it is due.
 *
 * No new permission: POST_NOTIFICATIONS is already used for Alerts. When
 * it is off, the check simply skips (MainActivity asks for it on launch).
 */
class RechargeValidityWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            checkAndNotify(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.failure()
        }
    }

    companion object {
        private const val UNIQUE_PERIODIC = "recharge_validity_daily"
        private const val UNIQUE_ONE_TIME = "recharge_validity_now"

        /** Tiny prefs file holding the warnings already sent. */
        private const val NOTIFY_PREFS = "sp_launcher_recharge_notify"

        /** Daily check, kept across reboots and updates (KEEP). */
        fun enqueue(context: Context) {
            val request = PeriodicWorkRequestBuilder<RechargeValidityWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request
            )
        }

        /**
         * One immediate check — run after a plan is saved/edited, so an
         * expiry tomorrow is caught even before the next daily run.
         */
        fun enqueueOneTime(context: Context) {
            val request = OneTimeWorkRequestBuilder<RechargeValidityWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_ONE_TIME, ExistingWorkPolicy.KEEP, request
            )
        }

        /** The check itself: notify for plans ending tomorrow or today. Never throws. */
        fun checkAndNotify(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            val prefs = LauncherPreferences.getInstance(context)
            val today = todayIso()
            val notified = context.getSharedPreferences(NOTIFY_PREFS, Context.MODE_PRIVATE)
            val editor = notified.edit()
            var changed = false
            AlertReminderScheduler.ensureChannel(context)
            for (member in prefs.rechargeMembers.value) {
                if (!member.validityReminder) continue
                val end = member.end ?: continue
                val left = member.daysLeft(today) ?: continue
                if (left != 0 && left != 1) continue
                val key = "${member.id}|$end|$left"
                if (notified.contains(key)) continue
                val title = "Recharge validity — ${member.name}"
                val message = if (left == 1) {
                    "${member.name} ka recharge kal khatm ho raha hai (₹${member.amount}, ${member.validityDays} din) — recharge kar lein"
                } else {
                    "${member.name} ka recharge aaj khatm ho raha hai (₹${member.amount}, ${member.validityDays} din) — recharge kar lein"
                }
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("sp_open", "recharge")
                }
                val contentPi = PendingIntent.getActivity(
                    context, member.id.hashCode(), openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notification = NotificationCompat.Builder(context, AlertReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_focus)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(contentPi)
                    .build()
                try {
                    NotificationManagerCompat.from(context).notify("recharge-$key".hashCode(), notification)
                } catch (_: SecurityException) {
                    // Permission revoked between the check and the notify — nothing to do.
                }
                editor.putBoolean(key, true)
                changed = true
            }
            if (changed) editor.apply()
        }
    }
}
