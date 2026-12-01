package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AiBanner
import com.example.data.model.NotificationTextKind
import com.example.data.repository.LauncherPreferences
import com.example.data.repository.NotificationTextHelper

/**
 * The notification banner (v1.21.0): a banner the AI chat wrote, delivered as a
 * notification. One at a time — a newer banner replaces the older one, so the
 * shade never fills up with old notices.
 *
 * Nothing here runs unless the user turned "Banner notifications" on, and the
 * notification permission is the one the app already asks for.
 */
object BannerNotifier {

    private const val CHANNEL_ID = "ai_banner_channel"
    private const val NOTIF_ID = 7401

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun show(context: Context, banner: AiBanner) {
        if (!canNotify(context)) return
        ensureChannel(context)

        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = banner.body.ifBlank { banner.title }
        // v1.25.0: an AI-made banner's text rotates through the stored
        // "ai_banner" variants ("{title}" = the banner title); a banner the
        // user wrote keeps its own text.
        val resolvedText = if (banner.createdByAi) {
            NotificationTextHelper.resolve(
                LauncherPreferences(context), NotificationTextKind.AI_BANNER, text, title = banner.title
            )
        } else {
            text
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(banner.title)
            .setContentText(resolvedText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(resolvedText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call: nothing to do.
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "AI banners",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Banners written by the AI chat"
            }
        )
    }
}
