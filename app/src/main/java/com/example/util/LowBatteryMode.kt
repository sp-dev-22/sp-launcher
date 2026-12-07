package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.LauncherPreferences
import org.json.JSONObject
import java.util.Calendar

/**
 * Low Battery Mode (v1.36.0, FUTURE_UPDATES §25).
 *
 * Auto-starts on the user-set trigger — battery percentage OR time
 * duration, whichever comes first (the user can turn auto start off in
 * Settings > Low Battery Mode, and can also turn the mode on/off by
 * hand there). Charging always ends an auto-started mode.
 *
 * On ON it snapshots the current wallpaper selection, Day/Night mode,
 * theme, Rainbow/Diwali animations and every Automatics setting, then
 * applies: no wallpaper, Night Mode, Default Theme, animations Off,
 * Automatics Off — and shows a notification. On OFF it restores the
 * snapshot exactly as it was and shows a notification again.
 *
 * State + snapshot live in [LauncherPreferences], so a reboot or an app
 * restart keeps the mode correct: BootReceiver, the launcher-resume
 * check, a dynamically registered battery receiver, the 60-second
 * MainScreen tick and a scheduled alarm at the window edges all call
 * [evaluate]. No polling loop of its own — low-RAM friendly.
 */
object LowBatteryMode {

    const val CHANNEL_ID = "low_battery_channel"
    private const val NOTIFICATION_ID = 47836

    /** What the battery says right now. Percent is -1 when unknown. */
    data class BatteryState(val percent: Int, val charging: Boolean)

    fun batteryState(context: Context): BatteryState {
        val intent = try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        } ?: return BatteryState(-1, false)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryState(percent, charging)
    }

    /** True when [minutesOfDay] is inside the (possibly overnight) window. */
    fun inWindow(minutesOfDay: Int, startMinutes: Int, endMinutes: Int): Boolean =
        if (startMinutes <= endMinutes) {
            minutesOfDay in startMinutes until endMinutes
        } else {
            minutesOfDay >= startMinutes || minutesOfDay < endMinutes
        }

    private fun minutesNow(): Int {
        val now = Calendar.getInstance()
        return now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
    }

    /**
     * The auto trigger right now: battery at/below the set percentage OR
     * inside the set time duration — never while charging.
     */
    fun triggerActive(context: Context, prefs: LauncherPreferences): Boolean {
        val battery = batteryState(context)
        if (battery.charging) return false
        val batteryTrigger =
            battery.percent in 0..prefs.lowBatteryPercent.value
        val timeTrigger = inWindow(
            minutesNow(),
            prefs.lowBatteryStartMinutes.value,
            prefs.lowBatteryEndMinutes.value
        )
        return batteryTrigger || timeTrigger
    }

    /**
     * Brings the mode in line with the trigger. Cheap and idempotent —
     * safe to call on every resume, battery broadcast and minute tick.
     * A manually started mode is left alone until the user turns it off
     * by hand; turning auto start off ends an auto-started mode.
     */
    fun evaluate(context: Context, prefs: LauncherPreferences) {
        if (prefs.lowBatteryManual.value && prefs.lowBatteryActive.value) return
        if (!prefs.lowBatteryAutoStart.value) {
            if (prefs.lowBatteryActive.value) turnOff(context, prefs)
            return
        }
        val trigger = triggerActive(context, prefs)
        // A manual turn-off while the trigger was active suppresses
        // auto start until the trigger clears once.
        if (prefs.lowBatteryManualOff.value) {
            if (!trigger) prefs.setLowBatteryManualOff(false)
            return
        }
        when {
            trigger && !prefs.lowBatteryActive.value -> turnOn(context, prefs, manual = false)
            !trigger && prefs.lowBatteryActive.value -> turnOff(context, prefs)
        }
    }

    /** The Settings screen's manual switch. */
    fun setManual(context: Context, prefs: LauncherPreferences, on: Boolean) {
        if (on) {
            prefs.setLowBatteryManualOff(false)
            if (!prefs.lowBatteryActive.value) {
                turnOn(context, prefs, manual = true)
            } else {
                // Already on (auto): keep it on by hand from here.
                prefs.setLowBatteryState(active = true, manual = true)
            }
        } else if (prefs.lowBatteryActive.value) {
            turnOff(context, prefs)
            // Stay off until the trigger clears — no bounce-back.
            if (triggerActive(context, prefs)) prefs.setLowBatteryManualOff(true)
        }
    }

    private fun turnOn(context: Context, prefs: LauncherPreferences, manual: Boolean) {
        // Snapshot first — everything the mode is about to change.
        val snapshot = JSONObject().apply {
            put("wallpaper", prefs.imageWallpaperSelection.value)
            put("nightMode", prefs.isNightMode.value)
            put("theme", prefs.themeKey.value)
            put("diwaliAnimations", prefs.diwaliAnimations.value)
            put("autoNight", prefs.autoNightMode.value)
            put("autoTheme", prefs.autoThemeMode.value)
            put("autoWallpaper", prefs.autoWallpaperMode.value)
            // Rotation clocks too, so a restored Automatics schedule
            // does not step immediately just because time passed.
            put("autoThemeLast", prefs.lastAutoThemeMillis())
            put("autoWallpaperLast", prefs.lastAutoWallpaperMillis())
        }
        prefs.setLowBatterySnapshot(snapshot.toString())
        prefs.setLowBatteryState(active = true, manual = manual)

        // No wallpaper, Night Mode, Default Theme, animations Off,
        // Automatics Off (auto night / auto theme / auto wallpaper).
        prefs.setImageWallpaperSelection("")
        prefs.setNightMode(true)
        prefs.setTheme("default")
        prefs.setDiwaliAnimations(false)
        prefs.setAutoNightMode(false)
        prefs.setAutoThemeMode("off")
        prefs.setAutoWallpaperMode("off")

        notify(
            context,
            "Low Battery Mode is ON",
            "Wallpaper off, Night Mode on, Default Theme, animations and " +
                "Automatics off. Everything comes back when the mode ends."
        )
    }

    private fun turnOff(context: Context, prefs: LauncherPreferences) {
        val raw = prefs.lowBatterySnapshot()
        prefs.setLowBatteryState(active = false, manual = false)
        prefs.setLowBatterySnapshot(null)
        if (raw != null) {
            try {
                val snapshot = JSONObject(raw)
                prefs.setImageWallpaperSelection(snapshot.optString("wallpaper", ""))
                prefs.setNightMode(snapshot.optBoolean("nightMode", false))
                prefs.setTheme(snapshot.optString("theme", "default"))
                prefs.setDiwaliAnimations(snapshot.optBoolean("diwaliAnimations", false))
                prefs.setAutoNightMode(snapshot.optBoolean("autoNight", false))
                prefs.setAutoThemeMode(snapshot.optString("autoTheme", "off"))
                prefs.setAutoWallpaperMode(snapshot.optString("autoWallpaper", "off"))
                prefs.setLastAutoThemeMillis(snapshot.optLong("autoThemeLast", 0L))
                prefs.setLastAutoWallpaperMillis(snapshot.optLong("autoWallpaperLast", 0L))
            } catch (_: Exception) {
                // A damaged snapshot must never crash the launcher; the
                // mode is off either way and settings stay as they are.
            }
        }
        notify(
            context,
            "Low Battery Mode is OFF",
            "Everything is back as it was — wallpaper, theme, mode, " +
                "animations and Automatics restored."
        )
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Low Battery Mode",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Tells you when Low Battery Mode turns on or off"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun notify(context: Context, title: String, text: String) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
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
}
