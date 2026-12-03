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
import com.example.data.model.AiContentType
import com.example.data.model.NotificationTextKind
import com.example.data.repository.LauncherPreferences
import com.example.data.repository.NotificationTextHelper

/**
 * The notification that arrives when the AI chat makes something (v1.25.0):
 * notes, a quiz, flashcards or a test. One per block, so the shade never
 * fills up — a newer block of the same kind replaces the older one.
 *
 * The text comes from the "ai_created" notification texts when the user (or
 * the AI) set any — "{title}" is the block's title — and falls back to a
 * plain "AI ne ... banaya" line. Same permission as every other
 * notification in the app; nothing new is asked for.
 */
object AiContentNotifier {

    private const val CHANNEL_ID = "ai_content_channel"

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun show(context: Context, title: String, type: String) {
        if (!canNotify(context)) return
        ensureChannel(context)

        val prefs = LauncherPreferences.getInstance(context)
        val kindLabel = AiContentType.label(type)
        val fallback = "AI ne $kindLabel banaye: $title"
        val text = NotificationTextHelper.resolve(
            prefs, NotificationTextKind.AI_CREATED, fallback, title = title
        )

        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle("AI ne $kindLabel banaye")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify("ai-content-$type".hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call: nothing to do.
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "AI content",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notes, quiz, flashcards aur test jo AI chat ne banaye"
            }
        )
    }
}
