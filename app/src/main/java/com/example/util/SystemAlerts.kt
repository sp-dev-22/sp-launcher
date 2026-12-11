package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.repository.LauncherPreferences
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * System Alerts (v1.38.0, §33): one place for launcher health
 * notifications — auto-backup folder missing, backup saved/failed,
 * update available (GitHub releases), wallpaper download failure and
 * low storage. Low Battery ON/OFF keeps its own channel. Every alert
 * respects the System Alerts toggle, has a cooldown so it never
 * spams, and tapping it opens the relevant screen. All English.
 */
object SystemAlerts {

    const val CHANNEL_ID = "system_alerts_channel"
    private const val DAY = 24L * 60 * 60 * 1000

    const val ID_BACKUP_FOLDER = 47901
    const val ID_BACKUP_SAVED = 47902
    const val ID_BACKUP_FAILED = 47903
    const val ID_UPDATE = 47904
    const val ID_WALLPAPER_FAIL = 47905
    const val ID_STORAGE = 47906

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID, "System Alerts",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Backup, update, storage and download alerts"
                        setShowBadge(false)
                    }
                )
            }
        }
    }

    fun notify(
        context: Context,
        prefs: LauncherPreferences,
        id: Int,
        title: String,
        text: String,
        deepLink: String? = null,
        url: String? = null,
        lowPriority: Boolean = false
    ) {
        if (!prefs.systemAlertsEnabled.value) return
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val intent = if (url != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (deepLink != null) putExtra("sp_open", deepLink)
            }
        }
        val pi = PendingIntent.getActivity(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(
                if (lowPriority) NotificationCompat.PRIORITY_LOW
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun cooldownOk(prefs: LauncherPreferences, key: String, millis: Long): Boolean {
        val now = System.currentTimeMillis()
        if (now - prefs.alertLastMillis(key) < millis) return false
        prefs.setAlertLastMillis(key, now)
        return true
    }

    /**
     * Launch checks (call on IO): backup folder, low storage, and the
     * once-a-day GitHub update check. Each is cooldown-guarded.
     */
    fun checkOnLaunch(context: Context, prefs: LauncherPreferences) {
        if (!prefs.systemAlertsEnabled.value) return
        // (i) Auto backup ON but folder missing/invalid — once a day.
        if (prefs.autoBackupEnabled.value &&
            !BackupSupport.isFolderValid(context, prefs.backupFolderUri.value)
        ) {
            if (cooldownOk(prefs, "backup_folder", DAY)) {
                notify(
                    context, prefs, ID_BACKUP_FOLDER,
                    "Auto backup needs a folder",
                    "Auto backup is on, but no backup folder is selected " +
                        "(or it is no longer available). Tap to choose a folder.",
                    deepLink = "backup"
                )
            }
        }
        // (vii) Low storage — once a day.
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val free = stat.availableBytes
            val total = stat.totalBytes
            if (free < 500L * 1024 * 1024 || (total > 0 && free * 20 < total)) {
                if (cooldownOk(prefs, "storage", DAY)) {
                    val freeMb = free / (1024 * 1024)
                    notify(
                        context, prefs, ID_STORAGE,
                        "Storage is running low",
                        "Only about $freeMb MB is free. Freeing some space " +
                            "will keep the launcher and backups working well."
                    )
                }
            }
        } catch (_: Exception) {
        }
        // (v) Update check, throttled to once a day.
        checkForUpdate(context, prefs, force = false)
    }

    fun backupSaved(context: Context, prefs: LauncherPreferences) {
        notify(
            context, prefs, ID_BACKUP_SAVED,
            "Backup saved",
            "Your daily auto backup was saved to the backup folder.",
            deepLink = "backup", lowPriority = true
        )
    }

    fun backupFailed(context: Context, prefs: LauncherPreferences) {
        notify(
            context, prefs, ID_BACKUP_FAILED,
            "Auto backup failed",
            "The auto backup could not be saved. Check the backup folder — " +
                "tap to open Backup & Restore.",
            deepLink = "backup"
        )
    }

    fun wallpaperDownloadFailed(
        context: Context, prefs: LauncherPreferences, name: String
    ) {
        notify(
            context, prefs, ID_WALLPAPER_FAIL,
            "Wallpaper download failed",
            "\"$name\" could not be downloaded. Check your connection and try again.",
            deepLink = "wallpapers"
        )
    }

    /**
     * GitHub update check (§33): reads the public latest-release API
     * (no token), compares its tag with the installed version, and
     * notifies once per new version. Offline/failure is silent.
     * Blocking network — call on IO. Returns a short English result
     * for the manual Settings check, or null when throttled/silent.
     */
    fun checkForUpdate(
        context: Context,
        prefs: LauncherPreferences,
        force: Boolean
    ): String? {
        if (!force && !cooldownOk(prefs, "update_check", DAY)) return null
        return try {
            val conn = URL(
                "https://api.github.com/repos/sp-dev-22/sp-launcher/releases/latest"
            ).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "SP-Launcher")
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                return if (force) "Could not check for updates. Try again later." else null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").removePrefix("v")
            val page = json.optString(
                "html_url", "https://github.com/sp-dev-22/sp-launcher/releases"
            )
            if (tag.isBlank()) {
                return if (force) "Could not check for updates. Try again later." else null
            }
            if (isNewer(tag, BuildConfig.VERSION_NAME)) {
                if (prefs.updateNotifiedVersion() != tag || force) {
                    prefs.setUpdateNotifiedVersion(tag)
                    notify(
                        context, prefs, ID_UPDATE,
                        "Update available: v$tag",
                        "SP Launcher v$tag is available (you have " +
                            "v${BuildConfig.VERSION_NAME}). Tap to open the release page.",
                        url = page
                    )
                }
                "Update available: v$tag"
            } else {
                if (force) "You are on the latest version (v${BuildConfig.VERSION_NAME})."
                else null
            }
        } catch (_: Exception) {
            if (force) "Could not check for updates. Check your connection." else null
        }
    }

    /** Numeric dotted-version compare: is [candidate] newer than [current]? */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = candidate.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val b = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
