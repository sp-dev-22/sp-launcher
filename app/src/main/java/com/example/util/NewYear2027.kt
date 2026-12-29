package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.data.model.ImageWallpapers
import com.example.data.repository.LauncherPreferences
import java.util.Calendar

/**
 * 2027 Special (v1.42.0): the one-time hero wallpaper, the January
 * greeting letter timing, and the single Cyber Security Alert
 * notification.
 *
 * Rules, exactly as agreed:
 * - The hero wallpaper (bundled in the APK as a base64 asset, so it works
 *   offline) applies itself once, on the first launch after update or
 *   install — never again, and never over a wallpaper the user chose
 *   later. The previous wallpaper stays in Downloaded so it can be
 *   re-applied any time.
 * - The greeting letter shows automatically once, only on the first
 *   launch between 1 and 31 January 2027, before What's New.
 * - One Cyber Security Alert notification in that same January window;
 *   tapping it opens the full alert, never the greeting. It never repeats.
 */
object NewYear2027 {

    /** Catalogue id of the bundled hero wallpaper (one of the 27). */
    const val HERO_WALLPAPER_ID = "ny27_01_aurora-dance"

    private const val HERO_ASSET = "hero2027.b64"
    private const val CHANNEL_ID = "cyber_security_2027"
    private const val NOTIFICATION_ID = 4202

    fun isJanuary2027(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        return cal.get(Calendar.YEAR) == 2027 && cal.get(Calendar.MONTH) == Calendar.JANUARY
    }

    /**
     * Applies the bundled hero wallpaper once. Blocking file IO — call
     * from an IO dispatcher. Returns true when the hero is now applied
     * (or already was). On any failure nothing changes and the flag stays
     * unset, so the next launch retries instead of losing the moment.
     */
    fun applyHeroOnce(context: Context, prefs: LauncherPreferences): Boolean {
        if (prefs.hero2027Applied.value) return true
        return try {
            val encoded = context.assets.open(HERO_ASSET).bufferedReader().use { it.readText() }
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            if (bytes.size < 1024) return false
            val filename = DownloadedWallpapers.filename(HERO_WALLPAPER_ID)
            val dest = DownloadedWallpapers.file(context, filename)
            DownloadedWallpapers.dir(context).mkdirs()
            dest.writeBytes(bytes)

            // Keep the previous wallpaper reachable in Downloaded.
            val previous = prefs.imageWallpaperSelection.value
            when {
                previous.startsWith(ImageWallpapers.DOWNLOADED_PREFIX) -> {
                    prefs.addDownloadedWallpaper(
                        previous.removePrefix(ImageWallpapers.DOWNLOADED_PREFIX)
                    )
                }
                previous.startsWith(ImageWallpapers.GALLERY_PREFIX) -> {
                    val uri = Uri.parse(previous.removePrefix(ImageWallpapers.GALLERY_PREFIX))
                    val kept = DownloadedWallpapers.importGalleryPhoto(
                        context, uri, "previous_wallpaper_${System.currentTimeMillis()}.jpg"
                    )
                    if (kept != null) prefs.addDownloadedWallpaper(kept.name)
                }
            }

            prefs.addDownloadedWallpaper(filename)
            prefs.setImageWallpaperSelection(ImageWallpapers.downloadedSelection(filename))
            prefs.setHero2027Applied(true)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Posts the single Cyber Security Alert notification (January 2027,
     * once). Safe when notification permission is off: the Settings >
     * Cyber Security Alert button still opens the full alert.
     */
    fun postCyberNotificationOnce(context: Context, prefs: LauncherPreferences) {
        if (prefs.cyber2027Notified.value) return
        if (!isJanuary2027()) return
        prefs.setCyber2027Notified(true)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java)
                if (manager != null && manager.getNotificationChannel(CHANNEL_ID) == null) {
                    manager.createNotificationChannel(
                        NotificationChannel(
                            CHANNEL_ID,
                            "Cyber Security Alert",
                            NotificationManager.IMPORTANCE_DEFAULT
                        ).apply {
                            description = "Stay-alert safety messages from SP DEV 22"
                        }
                    )
                }
            }
            val intent = Intent().apply {
                setClassName(context.packageName, "com.example.MainActivity")
                putExtra("sp_open", "cyber")
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            val pending = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle("🛡️ Cyber Security Alert 2027")
                .setContentText("New year, new scams. Tap to read how to stay safe in 2027.")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "New year, new scams. OTP, UPI and fake-call fraud is rising — " +
                            "tap to read the full Cyber Security Alert from SP DEV 22."
                    )
                )
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: Exception) {
            // Permission off or system refusal: Settings button still works.
        }
    }
}
