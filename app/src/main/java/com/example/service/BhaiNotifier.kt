package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AiBanner
import com.example.data.model.NotificationTextKind
import com.example.data.repository.LauncherPreferences
import com.example.data.repository.NotificationTextHelper

/**
 * "Bhai se baat" (v1.23.0, free text in v1.24.0): when a contact writes
 * "bhai se baat", the bot pauses for that contact and the user is nudged —
 * the phone vibrates, an orange banner lands on Home, and a notification
 * offers "Resume bot" / "Dismiss".
 *
 * The banner and the vibration always happen; the notification is skipped
 * silently when notifications are off or the permission is missing.
 */
object BhaiNotifier {

    private const val CHANNEL_ID = "bhai_se_baat"
    const val NOTIF_ID = 7402

    /** Extras read by [BhaiActionReceiver]. */
    const val EXTRA_ACTION = "action"
    const val EXTRA_PROFILE_ID = "profileId"
    const val EXTRA_PHONE = "phone"
    const val ACTION_RESUME = "resume"
    const val ACTION_DISMISS = "dismiss"

    fun show(context: Context, contactName: String, profileId: String = "sms") {
        val appContext = context.applicationContext ?: context
        vibrate(appContext)
        try {
            LauncherPreferences(appContext).addBanner(
                AiBanner(
                    title = "$contactName baat karna chahta hai",
                    body = "Bhai se baat — bot paused hai. Resume karne ke liye Banners screen kholo ya notification se Resume dabao.",
                    colorKey = "orange"
                ),
                makeActive = true
            )
        } catch (_: Exception) {
            // The banner is a bonus; the notification below still goes out.
        }
        postNotification(appContext, contactName, profileId)
    }

    fun cancel(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID)
        } catch (_: Exception) {
            // Already gone — nothing to do.
        }
    }

    private fun vibrate(context: Context) {
        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            val pattern = longArrayOf(0, 400, 200, 400)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (_: Exception) {
            // No vibrator, or vibrate failed — the banner still shows.
        }
    }

    private fun postNotification(context: Context, contactName: String, profileId: String) {
        if (!BannerNotifier.canNotify(context)) return
        ensureChannel(context)

        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resume = Intent(context, BhaiActionReceiver::class.java).apply {
            putExtra(EXTRA_ACTION, ACTION_RESUME)
            putExtra(EXTRA_PROFILE_ID, profileId)
            putExtra(EXTRA_PHONE, "")
        }
        val resumePending = PendingIntent.getBroadcast(
            context,
            7403,
            resume,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismiss = Intent(context, BhaiActionReceiver::class.java).apply {
            putExtra(EXTRA_ACTION, ACTION_DISMISS)
        }
        val dismissPending = PendingIntent.getBroadcast(
            context,
            7404,
            dismiss,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "$contactName baat karna chahta hai"
        val text = "Bhai se baat — bot paused hai. Resume karne ke liye Resume dabao."
        // v1.25.0: the text rotates through the stored "bhai" variants.
        val resolvedText = NotificationTextHelper.resolve(
            LauncherPreferences(context), NotificationTextKind.BHAI, text, title = contactName
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(resolvedText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(resolvedText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Resume bot", resumePending)
            .addAction(0, "Dismiss", dismissPending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call.
        } catch (_: Exception) {
            // Notification failed — the banner and vibration already happened.
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Bhai se baat",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Study Bot se 'Bhai se baat' ki request"
                }
            )
        } catch (_: Exception) {
            // Channel creation failed; the notify call will fail silently too.
        }
    }
}
