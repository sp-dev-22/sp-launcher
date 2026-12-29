package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AlertItem
import com.example.data.model.ActiveFocusSession
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSession
import com.example.data.model.AppGroup
import com.example.data.model.CustomTab
import com.example.data.model.ExpenseState
import com.example.data.model.RechargeMember
import com.example.data.model.parseExpenseState
import com.example.data.model.parseRechargeMembers
import com.example.data.model.rechargeMembersToJson
import com.example.data.model.toJson
import com.example.data.model.FavoriteSlots
import com.example.data.model.LauncherApps
import com.example.data.model.FlashcardItem
import com.example.data.model.StudyPopupSettings
import com.example.data.model.SubjectPlanSettings
import com.example.data.model.TimeTableEntry
import com.example.data.model.TimeTableSettings
import com.example.data.model.StudyClass
import com.example.data.model.StudyCourse
import com.example.data.model.StudySubject
import com.example.data.model.StudyTopic
import com.example.data.model.RepeatRule
import com.example.data.model.TaskItem
import com.example.data.model.GoalItem
import com.example.data.model.MovieReward
import com.example.data.model.ComedyMovies
import com.example.util.AppLock
import com.example.util.DailyFocus
import com.example.data.model.GoalType
import com.example.data.model.TaskPriority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class LauncherPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("focus_launcher_prefs", Context.MODE_PRIVATE)

    // Defensive typed reads: a wrong-typed stored value (for example from a
    // damaged restore) must fall back to the default, never crash-loop the
    // launcher. These read prefs.all and check the runtime type instead of
    // using SharedPreferences' throwing typed getters.
    private fun safeBoolean(key: String, default: Boolean): Boolean =
        prefs.all[key] as? Boolean ?: default

    private fun safeInt(key: String, default: Int): Int = when (val value = prefs.all[key]) {
        is Int -> value
        is Long -> value.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
        else -> default
    }

    private fun safeLong(key: String, default: Long): Long = when (val value = prefs.all[key]) {
        is Long -> value
        is Int -> value.toLong()
        else -> default
    }

    private fun safeString(key: String, default: String?): String? =
        prefs.all[key] as? String ?: default

    private fun safeStringSet(key: String, default: Set<String>): Set<String> {
        val value = prefs.all[key] as? Set<*> ?: return default
        return value.filterIsInstance<String>().toSet()
    }

    /**
     * Migrates the vault PIN from legacy plaintext (or the old default when
     * it was never changed) to a salted slow hash. Runs before the StateFlows
     * initialise, so no plaintext is exposed to the UI. Existing users keep
     * the same PIN; only its storage changes.
     */
    private fun migrateVaultPinIfNeeded() {
        val existingHash = safeString(KEY_VAULT_PIN_HASH, "").orEmpty()
        val legacyPin = safeString(KEY_VAULT_PIN, null)
        if (existingHash.isBlank()) {
            val pin = legacyPin?.filter { it.isDigit() }?.takeIf { it.length == 4 }
                ?: DEFAULT_VAULT_PIN
            prefs.edit()
                .putString(KEY_VAULT_PIN_HASH, AppLock.hashPin(pin))
                .remove(KEY_VAULT_PIN)
                .apply()
        } else if (legacyPin != null) {
            prefs.edit().remove(KEY_VAULT_PIN).apply()
        }
    }

    init {
        migrateVaultPinIfNeeded()
        // The Now/Next strip left in v1.18.0: drop its stored toggle, so no dead
        // pref lingers in the file (or travels in a backup) after the update.
        if (prefs.contains(LEGACY_NOW_NEXT_KEY)) {
            prefs.edit().remove(LEGACY_NOW_NEXT_KEY).apply()
        }
        // Aaj ka Task (v1.19.4): a new day starts with no picks, and a focus timer
        // that already ran out is cleared here so the Home card never shows a
        // countdown that stopped hours ago.
        rollOverTodayIfNeeded()
        // v1.28.0: Settings > Widgets is gone, so the Date and Time widgets
        // have no toggle any more — they are always shown. A user who had
        // hidden one in an older version gets it back once, here, instead
        // of losing the widget with no way to bring it back.
        applyWidgetDefaultsV128()
        applyMigrationV129()
        applyMigrationV133()
        applyMigrationV134()
        applyMigrationV1342()
        applyMigrationV137()
        applyMigrationV138()
    }

    /**
     * v1.28.0 one-time migration: Date/Time widgets are always visible now
     * (their toggles left with Settings > Widgets), so force them on once.
     * The "Date opens" choice is untouched — it still decides what a tap
     * on the Date widget opens.
     */
    private fun applyWidgetDefaultsV128() {
        if (safeBoolean(KEY_WIDGET_DEFAULTS_V128, false)) return
        prefs.edit()
            .putBoolean(KEY_SHOW_TIME, true)
            .putBoolean(KEY_SHOW_DATE, true)
            .putBoolean(KEY_WIDGET_DEFAULTS_V128, true)
            .apply()
        // The showTime/showDate flows initialise from prefs after this init
        // block, so they pick the forced-on values up on their own.
    }

    private fun readJsonArray(key: String): JSONArray {
        val raw = safeString(key, null) ?: return JSONArray()
        return try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
    }

    /**
     * v1.29.0 one-time migration: Banners and Countdowns are gone — Alerts
     * does their job now — Smart App Suggestion is gone, and the "sms"
     * Study Bot is gone (the single unified bot, id "whatsapp", answers on
     * both apps). Runs in [init], before any StateFlow reads prefs, so the
     * converted data is picked up on first load; and again (forced) after a
     * backup restore, because a restore re-inserts the deleted keys
     * verbatim. The guard is set even when there was nothing to migrate,
     * so a second launch is a no-op.
     */
    private fun applyMigrationV129(force: Boolean = false) {
        if (!force && safeBoolean(KEY_MIGRATION_V129, false)) return
        val editor = prefs.edit()
        // Banners + Countdowns -> Alerts (kept in the same alerts_data JSON).
        val homeIds = readJsonArray("ai_home_banner_ids").let { arr ->
            List(arr.length()) { arr.optString(it, "") }.filter { it.isNotBlank() }.toSet()
        }
        val banners = readJsonArray("ai_banners_data")
        val countdowns = readJsonArray("countdowns_data")
        if (banners.length() > 0 || countdowns.length() > 0) {
            val alerts = readJsonArray(KEY_ALERTS)
            for (i in 0 until banners.length()) {
                val b = banners.optJSONObject(i) ?: continue
                if (b.optString("title", "").isBlank()) continue
                alerts.put(JSONObject().apply {
                    put("id", java.util.UUID.randomUUID().toString())
                    put("title", b.optString("title", ""))
                    put("content", b.optString("body", ""))
                    put("category", "")
                    put("repeat", "NONE")
                    put("pinned", homeIds.contains(b.optString("id", "")))
                    put("archived", false)
                })
            }
            for (i in 0 until countdowns.length()) {
                val c = countdowns.optJSONObject(i) ?: continue
                if (c.optString("title", "").isBlank()) continue
                val target = c.optLong("targetMillis", 0L)
                alerts.put(JSONObject().apply {
                    put("id", java.util.UUID.randomUUID().toString())
                    put("title", c.optString("title", ""))
                    put("content", c.optString("note", ""))
                    put("category", "")
                    if (target > 0L) {
                        put("targetDateMillis", target)
                        put("reminderMillis", target)
                    }
                    put("repeat", "NONE")
                    put("pinned", false)
                    put("archived", false)
                })
            }
            editor.putString(KEY_ALERTS, alerts.toString())
        }
        // Purge the "sms" bot rows; the unified bot keeps id "whatsapp".
        purgeSmsBotRows(editor)
        // Drop the deleted feature keys (and the old single-banner id).
        editor.remove("countdowns_data")
            .remove("ai_banners_data")
            .remove("ai_active_banner_id")
            .remove("ai_home_banner_ids")
            .remove("ai_banner_notify")
            .remove("suggestion_mode_v127")
            .remove("suggestion_windows_v127")
            .remove("suggestion_launches_v127")
            .remove("suggestions_enabled_v128")
            .putBoolean(KEY_MIGRATION_V129, true)
            .apply()
    }

    /**
     * v1.33.0 one-time migration: Auto Reply + AI Chats and Notification
     * Texts are gone (see FUTURE_UPDATES.md §12/§15). Their stored data is
     * purged — bot profiles/states/memory/logs/claims, AI chat history and
     * sessions, the AI key/model/prompt, AI-made content and the
     * notification-text variants — plus the removed apps' Favorites and
     * group entries. Live data (Study, Goals, Alerts, Checklist, Progress,
     * Focus, Recharge, Expense, QR history, Favorites of live apps, Themes,
     * badges) is never touched. Runs in [init] and again (forced) after a
     * backup restore, because a restore re-inserts the deleted keys.
     * The [REMOVED_FEATURE_KEYS] denylist is shared with [importAllData],
     * which drops those keys from a backup instead of restoring them.
     * Works on the raw preference strings only (never the StateFlows):
     * it runs from init, before the flows are initialised.
     */
    private fun applyMigrationV133(force: Boolean = false) {
        if (!force && safeBoolean(KEY_MIGRATION_V133, false)) return
        val editor = prefs.edit()
        var removed = 0
        for (key in REMOVED_FEATURE_KEYS) {
            if (prefs.contains(key)) {
                editor.remove(key)
                removed++
            }
        }
        // The removed apps' Favorites shortcuts and group entries.
        var prunedFavorites = 0
        val favRaw = safeString(KEY_FAVORITES, null)
        if (favRaw != null) {
            try {
                val arr = JSONArray(favRaw)
                val kept = JSONArray()
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "")
                    if (v == "sp-launcher:auto_reply" || v == "sp-launcher:ai_chat") prunedFavorites++
                    else kept.put(v)
                }
                if (prunedFavorites > 0) editor.putString(KEY_FAVORITES, kept.toString())
            } catch (_: Exception) {
            }
        }
        var prunedGroups = 0
        val groupsRaw = safeString(KEY_GROUPS, null)
        if (groupsRaw != null) {
            try {
                val arr = JSONArray(groupsRaw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val pkgs = obj.optJSONArray("packages") ?: continue
                    val kept = JSONArray()
                    for (j in 0 until pkgs.length()) {
                        val v = pkgs.optString(j, "")
                        if (v == "sp-launcher:auto_reply" || v == "sp-launcher:ai_chat") prunedGroups++
                        else kept.put(v)
                    }
                    obj.put("packages", kept)
                }
                if (prunedGroups > 0) editor.putString(KEY_GROUPS, arr.toString())
            } catch (_: Exception) {
            }
        }
        // A small note of what was removed, shown in the What's New popup.
        if (removed > 0 || prunedFavorites > 0 || prunedGroups > 0) {
            val bits = mutableListOf<String>()
            if (removed > 0) bits.add("$removed old feature key(s)")
            if (prunedFavorites > 0) bits.add("$prunedFavorites Favorites shortcut(s)")
            if (prunedGroups > 0) bits.add("$prunedGroups group entry(ies)")
            editor.putString(
                KEY_CLEANUP_NOTE,
                "v1.33.0 cleanup: " + bits.joinToString(", ") +
                    " removed (Auto Reply, AI Chats, Notification Texts)."
            )
        }
        editor.putBoolean(KEY_MIGRATION_V133, true).apply()
    }

    /**
     * v1.34.1 one-time migration: CSS wallpapers are gone — image
     * wallpapers are the only wallpaper system now. Drops the stored CSS
     * wallpaper store and selection (both keys are in
     * [REMOVED_FEATURE_KEYS], so a backup restore drops them too).
     * Runs in [init] and again (forced) after a backup restore, because
     * a restore re-inserts the deleted keys verbatim. The guard is set
     * even when there was nothing to migrate, so a second launch is a
     * no-op. Live data is never touched.
     */
    private fun applyMigrationV134(force: Boolean = false) {
        if (!force && safeBoolean(KEY_MIGRATION_V134, false)) return
        val editor = prefs.edit()
        // The CSS keys are in REMOVED_FEATURE_KEYS, so this also covers
        // a restore that re-inserted them — same pattern as V133.
        for (key in listOf("css_wallpapers_v133", "css_wallpaper_selection_v133")) {
            if (prefs.contains(key)) editor.remove(key)
        }
        editor.putBoolean(KEY_MIGRATION_V134, true).apply()
    }

    /**
     * v1.34.2 one-time migration: the bundled pre-set wallpapers are
     * gone. A stored selection of "preset:<id>" points at a picture
     * that no longer ships, so it is cleared to "" (None) — the Home
     * screen goes back to the plain background instead of keeping a
     * dead selection. "downloaded:<file>" and "gallery:<uri>" selections
     * are untouched: downloads still resolve from filesDir/wallpapers/
     * and gallery picks still resolve from the stored URI. Runs in
     * [init] (before any StateFlow reads prefs, so the cleared value is
     * what the UI sees) and again (forced) after a backup restore,
     * because a restore re-inserts the old selection verbatim — same
     * pattern as V129/V133/V134. The guard is set even when there was
     * nothing to clear, so a second launch is a no-op.
     *
     * Belt and braces: even without this migration nothing crashes —
     * ImageWallpapers.resolve() already treats any "preset:..." value
     * as None, and the auto rotation pool no longer contains pre-sets.
     * This just stops the dead value lingering in prefs (and travelling
     * in backups) for ever.
     */
    private fun applyMigrationV1342(force: Boolean = false) {
        if (!force && safeBoolean(KEY_MIGRATION_V1342, false)) return
        val selection = safeString(KEY_IMAGE_WALLPAPER_SELECTION, "") ?: ""
        val editor = prefs.edit()
        if (selection.startsWith("preset:")) {
            editor.putString(KEY_IMAGE_WALLPAPER_SELECTION, "")
        }
        editor.putBoolean(KEY_MIGRATION_V1342, true).apply()
    }


    /**
     * v1.37.0 one-time migration (§30): fixed themes are gone — the
     * colour roles now come from the current wallpaper. Drops the
     * stored theme key and the auto-theme-rotation settings.
     * Runs in [init] and again (forced) after a backup
     * restore, same pattern as V134. Live data is never touched.
     */
    private fun applyMigrationV137(force: Boolean = false) {
        if (!force && safeBoolean(KEY_MIGRATION_V137, false)) return
        val editor = prefs.edit()
        for (key in listOf(KEY_THEME, KEY_AUTO_THEME, KEY_AUTO_THEME_LAST)) {
            if (prefs.contains(key)) editor.remove(key)
        }
        editor.putBoolean(KEY_MIGRATION_V137, true).apply()
    }

    /**
     * v1.38.0 migration (§32): Low Battery master Auto Start is gone,
     * replaced by separate Battery-trigger and Timer-trigger toggles.
     * Old Auto Start ON -> both ON, OFF -> both OFF. Runs in init and
     * forced after backup restore, so an old backup harmonises.
     */
    private fun applyMigrationV138(force: Boolean = false) {
        if (!force && safeBoolean(KEY_MIGRATION_V138, false)) return
        val editor = prefs.edit()
        if (prefs.contains(KEY_LOW_BATTERY_AUTO_START)) {
            val old = safeBoolean(KEY_LOW_BATTERY_AUTO_START, true)
            if (!prefs.contains(KEY_LOW_BATTERY_BATTERY_TRIGGER)) {
                editor.putBoolean(KEY_LOW_BATTERY_BATTERY_TRIGGER, old)
            }
            if (!prefs.contains(KEY_LOW_BATTERY_TIMER_TRIGGER)) {
                editor.putBoolean(KEY_LOW_BATTERY_TIMER_TRIGGER, old)
            }
            editor.remove(KEY_LOW_BATTERY_AUTO_START)
        }
        editor.putBoolean(KEY_MIGRATION_V138, true).apply()
    }

    /** Drops every stored "sms" bot row (profiles, states, claims) and
     * re-keys its memory rows to the unified bot. v1.33.0: the bot keys are
     * gone (see REMOVED_FEATURE_KEYS), so this uses the raw key strings —
     * the migration still runs for users updating from before v1.29.0. */
    private fun purgeSmsBotRows(editor: SharedPreferences.Editor) {
        val rawProfiles = safeString("bot_profiles_v123", null)
        if (rawProfiles != null) {
            try {
                val arr = JSONArray(rawProfiles)
                val kept = JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    if (o.optString("id", "") != "sms") kept.put(o)
                }
                editor.putString("bot_profiles_v123", kept.toString())
            } catch (_: Exception) { }
        }
        // Contact states are one JSON object keyed "profileId|phone".
        val rawStates = safeString("bot_states_v123", null)
        if (rawStates != null) {
            try {
                val obj = JSONObject(rawStates)
                val drop = mutableListOf<String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k.startsWith("sms|")) drop.add(k)
                }
                if (drop.isNotEmpty()) {
                    for (k in drop) obj.remove(k)
                    editor.putString("bot_states_v123", obj.toString())
                }
            } catch (_: Exception) { }
        }
        // Duplicate-reply claims are {"key": "profileId|...", "at": ...}.
        val rawRecent = safeString("bot_recent_v124", null)
        if (rawRecent != null) {
            try {
                val arr = JSONArray(rawRecent)
                val kept = JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    if (!o.optString("key", "").startsWith("sms|")) kept.put(o)
                }
                editor.putString("bot_recent_v124", kept.toString())
            } catch (_: Exception) { }
        }
        // Memory rows keyed to "sms" (or blank) belong to the unified bot now.
        val rawMemory = safeString("bot_memory_v123", null)
        if (rawMemory != null) {
            try {
                val arr = JSONArray(rawMemory)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pid = o.optString("profileId", "")
                    if (pid.isBlank() || pid == "sms") o.put("profileId", "whatsapp")
                }
                editor.putString("bot_memory_v123", arr.toString())
            } catch (_: Exception) { }
        }
    }

    /**
     * Starts a fresh day of picks when the stored day is not today, and drops a
     * focus timer whose end time has passed. Called from [init], so it runs before
     * any StateFlow reads its first value — every entry point (the app, a reminder
     * receiver, a reboot) gets today's state, not yesterday's.
     */
    private fun rollOverTodayIfNeeded() {
        val today = DailyFocus.dayKey(System.currentTimeMillis())
        val storedDay = safeString(KEY_TODAY_PICK_DAY, "") ?: ""
        if (storedDay != today) {
            prefs.edit()
                .putString(KEY_TODAY_PICK_DAY, today)
                .putString(KEY_TODAY_PICKS, "[]")
                .putStringSet(KEY_REWARDED_TASKS, emptySet())
                .apply()
        }
        val focusEnd = safeLong(KEY_FOCUS_END, 0L)
        if (focusEnd > 0L && focusEnd <= System.currentTimeMillis()) {
            prefs.edit()
                .remove(KEY_FOCUS_TASK)
                .putLong(KEY_FOCUS_END, 0L)
                .putInt(KEY_FOCUS_MINUTES, 0)
                .apply()
        }
    }

    private val _isNightMode = MutableStateFlow(safeBoolean(KEY_NIGHT_MODE, false))
    val isNightMode: StateFlow<Boolean> = _isNightMode.asStateFlow()

    // Auto night mode: go dark between the window's start and end times.
    private val _autoNightMode = MutableStateFlow(safeBoolean(KEY_AUTO_NIGHT, false))
    val autoNightMode: StateFlow<Boolean> = _autoNightMode.asStateFlow()

    private val _nightStartMinutes = MutableStateFlow(safeInt(KEY_NIGHT_START, 19 * 60))
    val nightStartMinutes: StateFlow<Int> = _nightStartMinutes.asStateFlow()

    private val _nightEndMinutes = MutableStateFlow(safeInt(KEY_NIGHT_END, 7 * 60))
    val nightEndMinutes: StateFlow<Int> = _nightEndMinutes.asStateFlow()

    // Hidden apps (kept out of the drawer) and the vault PIN (entered as a time).
    private val _hiddenApps = MutableStateFlow(safeStringSet(KEY_HIDDEN_APPS, emptySet()) ?: emptySet())
    val hiddenApps: StateFlow<Set<String>> = _hiddenApps.asStateFlow()

    private val _vaultPinHash = MutableStateFlow(safeString(KEY_VAULT_PIN_HASH, "") ?: "")
    val vaultPinHash: StateFlow<String> = _vaultPinHash.asStateFlow()

    // App Lock (v1.14.0): one PIN for the whole launcher, stored only as a
    // salted slow hash (see util/AppLock), plus the set of locked package
    // names. The plaintext PIN is never stored, and secret material is
    // excluded from whole-backup export/restore.
    private val _appLockPinHash = MutableStateFlow(safeString(KEY_APP_LOCK_PIN_HASH, "") ?: "")
    val appLockPinHash: StateFlow<String> = _appLockPinHash.asStateFlow()

    private val _lockedApps = MutableStateFlow(safeStringSet(KEY_LOCKED_APPS, emptySet()) ?: emptySet())
    val lockedApps: StateFlow<Set<String>> = _lockedApps.asStateFlow()

    // App Lock for the Launcher's own apps (v1.36.0, FUTURE_UPDATES §23):
    // the locked Launcher-app keys ("goals", "expense", ...), same PIN as
    // the drawer apps above. A separate set, so drawer pruning can never
    // touch it and AppLockScreen can list the two kinds apart.
    private val _lockedLauncherApps =
        MutableStateFlow(safeStringSet(KEY_LOCKED_LAUNCHER_APPS, emptySet()) ?: emptySet())
    val lockedLauncherApps: StateFlow<Set<String>> = _lockedLauncherApps.asStateFlow()

    // Custom Tabs in the app drawer (v1.36.0, FUTURE_UPDATES §26): the
    // user's tabs (id + name, in order) and which tab each app sits in
    // (package -> tab id; one app, one tab). "All Apps" is never stored —
    // it exists only while some drawer app has no tab.
    private val _customTabs = MutableStateFlow(loadCustomTabs())
    val customTabs: StateFlow<List<CustomTab>> = _customTabs.asStateFlow()

    private val _customTabAssignments = MutableStateFlow(loadCustomTabAssignments())
    val customTabAssignments: StateFlow<Map<String, String>> =
        _customTabAssignments.asStateFlow()

    // Low Battery Mode (v1.36.0, FUTURE_UPDATES §25): auto-start on the
    // user-set trigger (battery percentage OR time duration), the mode's
    // live state, and the snapshot of everything it changed, so turning
    // off restores the launcher exactly as it was. All of it persists,
    // so a reboot or app restart keeps the mode correct.
    // v1.38.0 (§32): separate Battery / Timer trigger toggles (master gone).
    private val _lowBatteryBatteryTrigger =
        MutableStateFlow(safeBoolean(KEY_LOW_BATTERY_BATTERY_TRIGGER, true))
    val lowBatteryBatteryTrigger: StateFlow<Boolean> = _lowBatteryBatteryTrigger.asStateFlow()

    private val _lowBatteryTimerTrigger =
        MutableStateFlow(safeBoolean(KEY_LOW_BATTERY_TIMER_TRIGGER, true))
    val lowBatteryTimerTrigger: StateFlow<Boolean> = _lowBatteryTimerTrigger.asStateFlow()

    // v1.38.0 (§33): System Alerts master toggle + cooldown stamps.
    private val _systemAlertsEnabled =
        MutableStateFlow(safeBoolean(KEY_SYSTEM_ALERTS, true))
    val systemAlertsEnabled: StateFlow<Boolean> = _systemAlertsEnabled.asStateFlow()

    // v1.38.0 (§21): added system widgets, JSON [{id,pkg,cls}].
    private val _systemWidgets =
        MutableStateFlow(safeString(KEY_SYSTEM_WIDGETS, "[]") ?: "[]")
    val systemWidgetsJson: StateFlow<String> = _systemWidgets.asStateFlow()

    private val _lowBatteryPercent =
        MutableStateFlow(safeInt(KEY_LOW_BATTERY_PERCENT, 30))
    val lowBatteryPercent: StateFlow<Int> = _lowBatteryPercent.asStateFlow()

    private val _lowBatteryStartMinutes =
        MutableStateFlow(safeInt(KEY_LOW_BATTERY_START, 22 * 60))
    val lowBatteryStartMinutes: StateFlow<Int> = _lowBatteryStartMinutes.asStateFlow()

    private val _lowBatteryEndMinutes =
        MutableStateFlow(safeInt(KEY_LOW_BATTERY_END, 5 * 60))
    val lowBatteryEndMinutes: StateFlow<Int> = _lowBatteryEndMinutes.asStateFlow()

    private val _lowBatteryActive =
        MutableStateFlow(safeBoolean(KEY_LOW_BATTERY_ACTIVE, false))
    val lowBatteryActive: StateFlow<Boolean> = _lowBatteryActive.asStateFlow()

    /** True when the user turned the mode on by hand (auto checks leave it alone). */
    private val _lowBatteryManual =
        MutableStateFlow(safeBoolean(KEY_LOW_BATTERY_MANUAL, false))
    val lowBatteryManual: StateFlow<Boolean> = _lowBatteryManual.asStateFlow()

    /**
     * True after a manual turn-off while the trigger is still active:
     * auto start stays suppressed until the trigger clears once, so the
     * mode does not bounce straight back on at the next check.
     */
    private val _lowBatteryManualOff =
        MutableStateFlow(safeBoolean(KEY_LOW_BATTERY_MANUAL_OFF, false))
    val lowBatteryManualOff: StateFlow<Boolean> = _lowBatteryManualOff.asStateFlow()

    // Animations (v1.14.0): lighter Diwali effects, OFF by default.
    // Home screen only; theme-free since v1.37.0 (fixed themes gone).
    private val _diwaliAnimations = MutableStateFlow(safeBoolean(KEY_ANIMATIONS_DIWALI, false))
    val diwaliAnimations: StateFlow<Boolean> = _diwaliAnimations.asStateFlow()

    // Auto-backup (a daily JSON written into a folder the user picks, via SAF).
    private val _autoBackupEnabled = MutableStateFlow(safeBoolean(KEY_AUTO_BACKUP, false))
    val autoBackupEnabled: StateFlow<Boolean> = _autoBackupEnabled.asStateFlow()

    private val _backupFolderUri = MutableStateFlow(safeString(KEY_BACKUP_URI, null))
    val backupFolderUri: StateFlow<String?> = _backupFolderUri.asStateFlow()

    private val _lastBackupMillis = MutableStateFlow(safeLong(KEY_LAST_BACKUP, 0L))
    val lastBackupMillis: StateFlow<Long> = _lastBackupMillis.asStateFlow()

    // ---- Image wallpapers (v1.34.0): the selection — "" = no image,
    // "downloaded:<filename>" = a website wallpaper saved in the
    // launcher, "gallery:<uri>" = a gallery picture. (v1.34.2: bundled
    // pre-sets are gone — a stored "preset:<id>" is cleared to "" by
    // applyMigrationV1342.) See ImageWallpapers.kt.
    private val _imageWallpaperSelection =
        MutableStateFlow(safeString(KEY_IMAGE_WALLPAPER_SELECTION, "") ?: "")
    val imageWallpaperSelection: StateFlow<String> = _imageWallpaperSelection.asStateFlow()

    // v1.34.1: website wallpapers downloaded into the launcher — the file
    // names under filesDir/wallpapers/ (e.g. "img_01_bubbles_blue.jpg"), in
    // download order. The files themselves are internal storage; the list
    // rides in a backup like every other preference (a restored list whose
    // files are gone simply shows no tiles — see existingFilenames).
    private val _downloadedWallpapers =
        MutableStateFlow(loadDownloadedWallpapers())
    val downloadedWallpapers: StateFlow<List<String>> = _downloadedWallpapers.asStateFlow()

    // v1.33.0 cleanup note (see applyMigrationV133): what the upgrade
    // removed, shown once in the What's New popup.
    private val _cleanupNote = MutableStateFlow(safeString(KEY_CLEANUP_NOTE, "") ?: "")
    val cleanupNote: StateFlow<String> = _cleanupNote.asStateFlow()

    // Favourites bar slots: an app identity ("package/activity" since
    // v1.41.0; legacy slots are bare package names and resolve to the
    // main entry), a Launcher app's "sp-launcher:<key>" identity, or
    // "group:<id>" for an app group. Fifteen slots in total (v1.41.0:
    // 3 rows x 5), apps and groups together.
    private val _favorites = MutableStateFlow(loadFavorites())
    val favorites: StateFlow<List<String>> = _favorites.asStateFlow()

    // One-time Favorites seeding guard: once true, an intentionally empty
    // bar stays empty. Existing installs with favorites are already seeded.
    private val _favoritesSeeded = MutableStateFlow(
        safeBoolean(KEY_FAVORITES_SEEDED, _favorites.value.isNotEmpty())
    )
    val favoritesSeeded: StateFlow<Boolean> = _favoritesSeeded.asStateFlow()

    fun setFavoritesSeeded(seeded: Boolean) {
        prefs.edit().putBoolean(KEY_FAVORITES_SEEDED, seeded).apply()
        _favoritesSeeded.value = seeded
    }

    // v1.41.0: how many favourites rows show — the rainbow line cycles
    // 1 -> 2 -> 3 -> 1. Persisted, so the chosen row count survives a
    // restart and travels in a backup like every other preference.
    // Hiding rows never drops slots: only what is shown changes.
    // Migration: before v1.41.0 this was a boolean (expanded = 2 rows,
    // collapsed = 1 row); a store or old backup without the row count
    // reads that boolean, so the bar looks exactly as it did. The
    // boolean is still written alongside, so a new backup restored on
    // an old version keeps its expanded/collapsed look there.
    private val _favoritesRows = MutableStateFlow(loadFavoritesRows())
    val favoritesRows: StateFlow<Int> = _favoritesRows.asStateFlow()

    private fun loadFavoritesRows(): Int =
        if (prefs.contains(KEY_FAVORITES_ROWS)) {
            safeInt(KEY_FAVORITES_ROWS, 1).coerceIn(1, FavoriteSlots.MAX_ROWS)
        } else if (safeBoolean(KEY_FAVORITES_EXPANDED, false)) {
            2
        } else {
            1
        }

    fun setFavoritesRows(rows: Int) {
        val clamped = rows.coerceIn(1, FavoriteSlots.MAX_ROWS)
        prefs.edit()
            .putInt(KEY_FAVORITES_ROWS, clamped)
            .putBoolean(KEY_FAVORITES_EXPANDED, clamped > 1)
            .apply()
        _favoritesRows.value = clamped
    }

    // -------------------------------------------------------------
    // Mobile Recharge Manager + Expense Manager (v1.28.0: native)
    //
    // Both were offline HTML apps in a WebView in v1.27.0, storing their
    // data in WebView localStorage. The native screens keep the exact same
    // JSON shapes (family_recharge_v2 array / pinkpenny_v3 object) in
    // SharedPreferences, so an old WebView backup imports unchanged, the
    // one-time migration is a plain copy of the stored string, and both
    // ride in the launcher's own backup like every other preference
    // (exportAllData dumps prefs.all).
    // -------------------------------------------------------------

    private val _rechargeMembers = MutableStateFlow(loadRechargeMembers())
    val rechargeMembers: StateFlow<List<RechargeMember>> = _rechargeMembers.asStateFlow()

    fun saveRechargeMembers(members: List<RechargeMember>) {
        prefs.edit().putString(KEY_RECHARGE_MEMBERS, rechargeMembersToJson(members)).apply()
        _rechargeMembers.value = members
    }

    private fun loadRechargeMembers(): List<RechargeMember> =
        parseRechargeMembers(safeString(KEY_RECHARGE_MEMBERS, null))

    private val _expenseState = MutableStateFlow(loadExpenseState())
    val expenseState: StateFlow<ExpenseState> = _expenseState.asStateFlow()

    fun saveExpenseState(state: ExpenseState) {
        prefs.edit().putString(KEY_EXPENSE_STATE, state.toJson().toString()).apply()
        _expenseState.value = state
    }

    private fun loadExpenseState(): ExpenseState =
        parseExpenseState(safeString(KEY_EXPENSE_STATE, null)) ?: ExpenseState()

    fun isWebAppMigrationAttempted(): Boolean =
        safeBoolean(KEY_WEBAPP_MIGRATION_DONE, false)

    fun setWebAppMigrationAttempted() {
        prefs.edit().putBoolean(KEY_WEBAPP_MIGRATION_DONE, true).apply()
    }

    /**
     * The one-time WebView → native migration: [rechargeJson] is the old
     * `family_recharge_v2` array string (or null when the WebView had
     * nothing), [expenseJson] the old `pinkpenny_v3` object string. Only
     * valid, non-empty data replaces what is already stored — a failed
     * parse never wipes the native data. The attempted flag is set by the
     * caller either way, so this runs once.
     */
    fun migrateWebAppData(rechargeJson: String?, expenseJson: String?) {
        val members = parseRechargeMembers(rechargeJson)
        if (members.isNotEmpty() && _rechargeMembers.value.isEmpty()) {
            saveRechargeMembers(members)
        }
        val state = parseExpenseState(expenseJson)
        val nativeEmpty = _expenseState.value.txs.isEmpty() &&
            _expenseState.value.gullak.entries.isEmpty()
        if (state != null && nativeEmpty &&
            (state.txs.isNotEmpty() || state.gullak.entries.isNotEmpty())
        ) {
            saveExpenseState(state)
        }
    }

    // App groups (only ever shown in the favourites bar)
    private val _groups = MutableStateFlow(loadGroups())
    val groups: StateFlow<List<AppGroup>> = _groups.asStateFlow()

    // Wallpaper rotation (v1.34.1): off / hour / day, on its own clock
    // (user chose "Alag se"). Default off, so existing users
    // never get their wallpaper changed on its own. Since v1.37.0 each
    // step also re-colours the launcher from the new wallpaper.
    private val _autoWallpaperMode =
        MutableStateFlow(safeString(KEY_AUTO_WALLPAPER_MODE, "off") ?: "off")
    val autoWallpaperMode: StateFlow<String> = _autoWallpaperMode.asStateFlow()

    private val _showTime = MutableStateFlow(safeBoolean(KEY_SHOW_TIME, true))
    val showTime: StateFlow<Boolean> = _showTime.asStateFlow()

    // SP Assistant (v1.12) source toggles, from Search > three-dot menu > Search Settings.
    // All default ON; the permissions behind Contacts and Files are still asked lazily.
    private val _searchContacts = MutableStateFlow(safeBoolean(KEY_SEARCH_CONTACTS, true))
    val searchContacts: StateFlow<Boolean> = _searchContacts.asStateFlow()

    private val _searchFiles = MutableStateFlow(safeBoolean(KEY_SEARCH_FILES, true))
    val searchFiles: StateFlow<Boolean> = _searchFiles.asStateFlow()

    private val _searchCalc = MutableStateFlow(safeBoolean(KEY_SEARCH_CALC, true))
    val searchCalc: StateFlow<Boolean> = _searchCalc.asStateFlow()

    private val _searchWeb = MutableStateFlow(safeBoolean(KEY_SEARCH_WEB, true))
    val searchWeb: StateFlow<Boolean> = _searchWeb.asStateFlow()

    private val _searchVoice = MutableStateFlow(safeBoolean(KEY_SEARCH_VOICE, true))
    val searchVoice: StateFlow<Boolean> = _searchVoice.asStateFlow()

    // Home search bar (v1.13): the search box also lives on the Home screen, above
    // the favorites bar. Shown by default; hidden from Search Settings.
    private val _searchHomeBar = MutableStateFlow(safeBoolean(KEY_SEARCH_HOME_BAR, true))
    val searchHomeBar: StateFlow<Boolean> = _searchHomeBar.asStateFlow()

    private val _showDate = MutableStateFlow(safeBoolean(KEY_SHOW_DATE, true))
    val showDate: StateFlow<Boolean> = _showDate.asStateFlow()

    // Date widget tap target (v1.15.0): false = the in-app Calendar (the default, as
    // before), true = the system Calendar app. Set under Widgets > "Date opens".
    private val _dateOpensSystem = MutableStateFlow(safeBoolean(KEY_DATE_OPENS_SYSTEM, false))
    val dateOpensSystem: StateFlow<Boolean> = _dateOpensSystem.asStateFlow()

    private val _showAlerts = MutableStateFlow(safeBoolean(KEY_SHOW_ALERTS, true))
    val showAlerts: StateFlow<Boolean> = _showAlerts.asStateFlow()

    private val _showTasks = MutableStateFlow(safeBoolean(KEY_SHOW_TASKS, true))
    val showTasks: StateFlow<Boolean> = _showTasks.asStateFlow()

    private val _showStudyDue = MutableStateFlow(safeBoolean(KEY_SHOW_STUDY_DUE, true))
    val showStudyDue: StateFlow<Boolean> = _showStudyDue.asStateFlow()

    // Goals (regular activity tracker) and their Home widget toggle
    private val _showGoalsWidget = MutableStateFlow(safeBoolean(KEY_SHOW_GOALS, true))
    val showGoalsWidget: StateFlow<Boolean> = _showGoalsWidget.asStateFlow()

    // What's New popup (v1.17.0): the versionCode the popup was last shown for.
    // 0 means "never shown" — a fresh install, or an update from a version older
    // than 1.17.0 (see hasPreExistingData: user data tells the two apart).
    private val _lastShownVersionCode = MutableStateFlow(safeInt(KEY_LAST_SHOWN_VERSION, 0))
    val lastShownVersionCode: StateFlow<Int> = _lastShownVersionCode.asStateFlow()

    private val _goals = MutableStateFlow(loadGoals())
    val goals: StateFlow<List<GoalItem>> = _goals.asStateFlow()

    // Calendar events the user cleared. Keyed by "<kind>:<id>:<dayStartMillis>" so a cleared
    // item stays hidden on that day only, and reappears if its date is moved.
    private val _clearedCalendarEvents =
        MutableStateFlow(safeStringSet(KEY_CLEARED_CALENDAR, emptySet()) ?: emptySet())
    val clearedCalendarEvents: StateFlow<Set<String>> = _clearedCalendarEvents.asStateFlow()

    private val _alerts = MutableStateFlow(loadAlerts())
    val alerts: StateFlow<List<AlertItem>> = _alerts.asStateFlow()

    private val _tasks = MutableStateFlow(loadTasks())
    val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()

    // ---- Aaj ka Task (v1.19.4): today's 1-3 picks, the streak, the focus timer
    // and the comedy-reward history. All of it rides on the existing task list:
    // a pick is only a task id, so no second database exists. ----

    /** Task ids picked for today, at most [MAX_TODAY_PICKS], in pick order. */
    private val _todayPicks = MutableStateFlow(loadTodayPicks())
    val todayPicks: StateFlow<List<String>> = _todayPicks.asStateFlow()

    /** The local day ("yyyy-MM-dd") [_todayPicks] belongs to. A new day starts empty. */
    private val _todayPickDay = MutableStateFlow(safeString(KEY_TODAY_PICK_DAY, "") ?: "")
    val todayPickDay: StateFlow<String> = _todayPickDay.asStateFlow()

    private val _streakCount = MutableStateFlow(safeInt(KEY_STREAK_COUNT, 0))
    val streakCount: StateFlow<Int> = _streakCount.asStateFlow()

    /** The best streak ever reached — kept when the current one breaks. */
    private val _streakBest = MutableStateFlow(safeInt(KEY_STREAK_BEST, 0))
    val streakBest: StateFlow<Int> = _streakBest.asStateFlow()

    /** The last day all of today's picks were finished, "yyyy-MM-dd" ("" = never). */
    private val _streakLastDay = MutableStateFlow(safeString(KEY_STREAK_LAST_DAY, "") ?: "")
    val streakLastDay: StateFlow<String> = _streakLastDay.asStateFlow()

    /** Task ids that already unlocked a film today, so a re-tick never pays twice. */
    private val _rewardedTaskIds =
        MutableStateFlow(safeStringSet(KEY_REWARDED_TASKS, emptySet()) ?: emptySet())
    val rewardedTaskIds: StateFlow<Set<String>> = _rewardedTaskIds.asStateFlow()

    /** Every film handed out so far (newest last) — the "not twice in a week" memory. */
    private val _movieHistory = MutableStateFlow(loadMovieHistory())
    val movieHistory: StateFlow<List<MovieReward>> = _movieHistory.asStateFlow()

    /** The focus timer's task, its end time and its length. Null id = no timer. */
    private val _focusTaskId = MutableStateFlow(safeString(KEY_FOCUS_TASK, null))
    val focusTaskId: StateFlow<String?> = _focusTaskId.asStateFlow()

    private val _focusEndsAtMillis = MutableStateFlow(safeLong(KEY_FOCUS_END, 0L))
    val focusEndsAtMillis: StateFlow<Long> = _focusEndsAtMillis.asStateFlow()

    private val _focusMinutes = MutableStateFlow(safeInt(KEY_FOCUS_MINUTES, 0))
    val focusMinutes: StateFlow<Int> = _focusMinutes.asStateFlow()

    // Study Manager tree (Course > Subject > Topic > Class)
    private val _studyCourses = MutableStateFlow(loadStudyCourses())
    val studyCourses: StateFlow<List<StudyCourse>> = _studyCourses.asStateFlow()

    // Quick Time Table (settings + last generated plan)
    private val _timeTable = MutableStateFlow(loadTimeTable())
    val timeTable: StateFlow<TimeTableSettings> = _timeTable.asStateFlow()

    // Study Popups (cards + their schedule)
    private val _flashcardBank = MutableStateFlow(loadFlashcardBank())
    val flashcardBank: StateFlow<List<FlashcardItem>> = _flashcardBank.asStateFlow()

    private val _popupSettings = MutableStateFlow(loadPopupSettings())
    val popupSettings: StateFlow<StudyPopupSettings> = _popupSettings.asStateFlow()

    private val _widgetVisibility = MutableStateFlow(loadWidgetVisibility())
    val widgetVisibility: StateFlow<Map<String, Boolean>> = _widgetVisibility.asStateFlow()

    // v1.26.0: the "Drawer Apps Entries" (launcher-alias) options are gone
    // from Settings > Widgets, and the alias toggles with them — the 11
    // Launcher apps must not be shown in the app drawer, so there is nothing
    // left to toggle. The old stored map (launcher_aliases_v123) is simply
    // never read again; the alias components themselves are disabled at
    // launch by LauncherViewModel, so a previously switched-on entry leaves
    // the drawer too.

    // ---- Focus (v1.25.0): presets and recorded sessions. ----

    private val _focusPresets = MutableStateFlow(loadFocusPresets())
    val focusPresets: StateFlow<List<FocusPreset>> = _focusPresets.asStateFlow()

    private val _focusSessions = MutableStateFlow(loadFocusSessions())
    val focusSessions: StateFlow<List<FocusSession>> = _focusSessions.asStateFlow()

    // ---- v1.42.0: the live Focus session (persisted), the hourglass
    // overlay state/settings, and the 2027 Special one-time flags. ----
    private val _activeFocusSession = MutableStateFlow(loadActiveFocusSession())
    val activeFocusSession: StateFlow<ActiveFocusSession?> = _activeFocusSession.asStateFlow()

    private val _hourglassOn = MutableStateFlow(safeBoolean(KEY_HOURGLASS_ON, false))
    val hourglassOn: StateFlow<Boolean> = _hourglassOn.asStateFlow()

    private val _hourglassLarge = MutableStateFlow(safeBoolean(KEY_HOURGLASS_LARGE, false))
    val hourglassLarge: StateFlow<Boolean> = _hourglassLarge.asStateFlow()

    private val _hourglassShowTime =
        MutableStateFlow(safeBoolean(KEY_HOURGLASS_SHOW_TIME, true))
    val hourglassShowTime: StateFlow<Boolean> = _hourglassShowTime.asStateFlow()

    /**
     * Floating Focus clock style (v1.43.0): "hourglass", "digital" or
     * "analog" — one overlay system, three faces. Remembered between
     * sessions; changing it never touches the running timer.
     */
    private val _focusClockStyle =
        MutableStateFlow(safeString(KEY_FOCUS_CLOCK_STYLE, "hourglass") ?: "hourglass")
    val focusClockStyle: StateFlow<String> = _focusClockStyle.asStateFlow()

    private val _hero2027Applied =
        MutableStateFlow(safeBoolean(KEY_HERO_2027_APPLIED, false))
    val hero2027Applied: StateFlow<Boolean> = _hero2027Applied.asStateFlow()

    private val _greeting2027Shown =
        MutableStateFlow(safeBoolean(KEY_GREETING_2027_SHOWN, false))
    val greeting2027Shown: StateFlow<Boolean> = _greeting2027Shown.asStateFlow()

    private val _cyber2027Notified =
        MutableStateFlow(safeBoolean(KEY_CYBER_2027_NOTIFIED, false))
    val cyber2027Notified: StateFlow<Boolean> = _cyber2027Notified.asStateFlow()

    fun setNightMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NIGHT_MODE, enabled).apply()
        _isNightMode.value = enabled
    }

    fun setAutoNightMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_NIGHT, enabled).apply()
        _autoNightMode.value = enabled
    }

    fun setNightWindow(startMinutes: Int, endMinutes: Int) {
        prefs.edit().putInt(KEY_NIGHT_START, startMinutes).putInt(KEY_NIGHT_END, endMinutes).apply()
        _nightStartMinutes.value = startMinutes
        _nightEndMinutes.value = endMinutes
    }

    fun setAppHidden(packageName: String, hidden: Boolean) {
        val current = _hiddenApps.value.toMutableSet()
        if (hidden) current.add(packageName) else current.remove(packageName)
        prefs.edit().putStringSet(KEY_HIDDEN_APPS, current).apply()
        _hiddenApps.value = current
    }

    fun setVaultPin(pin: String) {
        val hash = AppLock.hashPin(pin)
        prefs.edit()
            .putString(KEY_VAULT_PIN_HASH, hash)
            .remove(KEY_VAULT_PIN)
            .apply()
        _vaultPinHash.value = hash
    }

    /** Verifies the vault PIN against its salted hash, migrating legacy storage if needed. */
    fun checkVaultPin(pin: String): Boolean {
        val digits = pin.filter { it.isDigit() }
        if (digits.length != 4) return false
        if (_vaultPinHash.value.isBlank()) {
            migrateVaultPinIfNeeded()
            _vaultPinHash.value = safeString(KEY_VAULT_PIN_HASH, "") ?: ""
        }
        val ok = AppLock.pinMatches(digits, _vaultPinHash.value)
        if (ok && AppLock.needsUpgrade(_vaultPinHash.value)) {
            setVaultPin(digits)
        }
        return ok
    }

    /** Stores the App Lock PIN hash (never the PIN itself). Empty means no PIN yet. */
    fun setAppLockPinHash(hash: String) {
        prefs.edit().putString(KEY_APP_LOCK_PIN_HASH, hash).apply()
        _appLockPinHash.value = hash
    }

    fun setAppLocked(packageName: String, locked: Boolean) {
        val current = _lockedApps.value.toMutableSet()
        if (locked) current.add(packageName) else current.remove(packageName)
        prefs.edit().putStringSet(KEY_LOCKED_APPS, current).apply()
        _lockedApps.value = current
    }

    /** Locks/unlocks one Launcher app by its key (v1.36.0, §23). */
    fun setLauncherAppLocked(key: String, locked: Boolean) {
        val current = _lockedLauncherApps.value.toMutableSet()
        if (locked) current.add(key) else current.remove(key)
        prefs.edit().putStringSet(KEY_LOCKED_LAUNCHER_APPS, current).apply()
        _lockedLauncherApps.value = current
    }

    // ---- Custom Tabs (v1.36.0, §26) ----

    private fun loadCustomTabs(): List<CustomTab> {
        val raw = safeString(KEY_CUSTOM_TABS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val name = obj.optString("name", "")
                    if (id.isNotBlank() && name.isNotBlank()) add(CustomTab(id, name))
                }
            }.take(CustomTab.MAX_TABS)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCustomTabs(tabs: List<CustomTab>) {
        val arr = JSONArray()
        for (tab in tabs) {
            arr.put(JSONObject().apply {
                put("id", tab.id)
                put("name", tab.name)
            })
        }
        prefs.edit().putString(KEY_CUSTOM_TABS, arr.toString()).apply()
        _customTabs.value = tabs
    }

    private fun loadCustomTabAssignments(): Map<String, String> {
        val raw = safeString(KEY_CUSTOM_TAB_ASSIGNMENTS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val tabId = obj.optString(pkg, "")
                // A Launcher app must never sit in a drawer tab.
                if (tabId.isNotBlank() && !LauncherApps.isLauncherApp(pkg)) {
                    map[pkg] = tabId
                }
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveCustomTabAssignments(assignments: Map<String, String>) {
        val obj = JSONObject()
        for ((pkg, tabId) in assignments) obj.put(pkg, tabId)
        prefs.edit().putString(KEY_CUSTOM_TAB_ASSIGNMENTS, obj.toString()).apply()
        _customTabAssignments.value = assignments
    }

    /**
     * Creates a tab. Returns the new tab, or null when the name is blank
     * or the 20-tab limit is already reached.
     */
    fun addCustomTab(name: String): CustomTab? {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || _customTabs.value.size >= CustomTab.MAX_TABS) return null
        val tab = CustomTab(name = trimmed)
        saveCustomTabs(_customTabs.value + tab)
        return tab
    }

    fun renameCustomTab(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        saveCustomTabs(
            _customTabs.value.map { if (it.id == id) it.copy(name = trimmed) else it }
        )
    }

    /**
     * Moves a tab one place left (direction < 0) or right (direction > 0)
     * in the tab strip (FUTURE_UPDATES §27). Tab order IS the list order:
     * [saveCustomTabs] writes the tabs as a JSON array in list order, so
     * the new order persists across restarts, and because backup dumps
     * every preference (prefs.all) the order is backed up and restored
     * exactly as before — no separate order field to keep in sync.
     * Moving past either end (or an unknown id) is a no-op.
     */
    fun moveCustomTab(id: String, direction: Int) {
        if (direction == 0) return
        val tabs = _customTabs.value
        val from = tabs.indexOfFirst { it.id == id }
        if (from < 0) return
        val to = from + if (direction < 0) -1 else 1
        if (to !in tabs.indices) return
        val reordered = tabs.toMutableList()
        val moved = reordered.removeAt(from)
        reordered.add(to, moved)
        saveCustomTabs(reordered)
    }

    /** Deletes a tab; its apps go back to unassigned (the All Apps tab). */
    fun deleteCustomTab(id: String) {
        saveCustomTabs(_customTabs.value.filterNot { it.id == id })
        val kept = _customTabAssignments.value.filterValues { it != id }
        if (kept.size != _customTabAssignments.value.size) {
            saveCustomTabAssignments(kept)
        }
    }

    /**
     * Moves [packageName] into tab [tabId] (null = out of every tab).
     * One app, one tab: the old assignment is simply overwritten.
     * Launcher apps are refused — they never appear in the drawer.
     */
    fun setAppCustomTab(
        identity: String,
        tabId: String?,
        alsoClear: Set<String> = emptySet()
    ) {
        if (LauncherApps.isLauncherApp(identity)) return
        val next = _customTabAssignments.value.toMutableMap()
        // v1.41.0: moving an entry also drops its legacy bare-package
        // assignment (the caller passes it for a main entry), so the
        // old key can never resurrect the previous tab.
        alsoClear.forEach { next.remove(it) }
        if (tabId == null) next.remove(identity) else next[identity] = tabId
        saveCustomTabAssignments(next)
    }

    // ---- Low Battery Mode settings + state (v1.36.0, §25) ----
    // The engine that applies/restores lives in util/LowBatteryMode;
    // these are just the persisted settings, state and snapshot.

    fun setLowBatteryBatteryTrigger(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOW_BATTERY_BATTERY_TRIGGER, enabled).apply()
        _lowBatteryBatteryTrigger.value = enabled
    }

    fun setLowBatteryTimerTrigger(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOW_BATTERY_TIMER_TRIGGER, enabled).apply()
        _lowBatteryTimerTrigger.value = enabled
    }

    fun setSystemAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SYSTEM_ALERTS, enabled).apply()
        _systemAlertsEnabled.value = enabled
    }

    fun setSystemWidgetsJson(json: String) {
        prefs.edit().putString(KEY_SYSTEM_WIDGETS, json).apply()
        _systemWidgets.value = json
    }

    /** Generic cooldown stamp for System Alerts (§33). */
    fun alertLastMillis(key: String): Long = safeLong("alert_last_$key", 0L)

    fun setAlertLastMillis(key: String, value: Long) {
        prefs.edit().putLong("alert_last_$key", value).apply()
    }

    fun updateNotifiedVersion(): String = safeString(KEY_UPDATE_NOTIFIED, "") ?: ""

    fun setUpdateNotifiedVersion(v: String) {
        prefs.edit().putString(KEY_UPDATE_NOTIFIED, v).apply()
    }

    fun setLowBatteryPercent(percent: Int) {
        val clamped = percent.coerceIn(5, 95)
        prefs.edit().putInt(KEY_LOW_BATTERY_PERCENT, clamped).apply()
        _lowBatteryPercent.value = clamped
    }

    fun setLowBatteryWindow(startMinutes: Int, endMinutes: Int) {
        prefs.edit()
            .putInt(KEY_LOW_BATTERY_START, startMinutes)
            .putInt(KEY_LOW_BATTERY_END, endMinutes)
            .apply()
        _lowBatteryStartMinutes.value = startMinutes
        _lowBatteryEndMinutes.value = endMinutes
    }

    fun setLowBatteryState(active: Boolean, manual: Boolean) {
        prefs.edit()
            .putBoolean(KEY_LOW_BATTERY_ACTIVE, active)
            .putBoolean(KEY_LOW_BATTERY_MANUAL, manual)
            .apply()
        _lowBatteryActive.value = active
        _lowBatteryManual.value = manual
    }

    fun setLowBatteryManualOff(suppressed: Boolean) {
        prefs.edit().putBoolean(KEY_LOW_BATTERY_MANUAL_OFF, suppressed).apply()
        _lowBatteryManualOff.value = suppressed
    }

    /** The pre-mode snapshot JSON, or null when the mode is off. */
    fun lowBatterySnapshot(): String? = safeString(KEY_LOW_BATTERY_SNAPSHOT, null)

    fun setLowBatterySnapshot(snapshot: String?) {
        val editor = prefs.edit()
        if (snapshot == null) editor.remove(KEY_LOW_BATTERY_SNAPSHOT)
        else editor.putString(KEY_LOW_BATTERY_SNAPSHOT, snapshot)
        editor.apply()
    }

    fun setDiwaliAnimations(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANIMATIONS_DIWALI, enabled).apply()
        _diwaliAnimations.value = enabled
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_BACKUP, enabled).apply()
        _autoBackupEnabled.value = enabled
    }

    fun setBackupFolderUri(uri: String?) {
        prefs.edit().putString(KEY_BACKUP_URI, uri).apply()
        _backupFolderUri.value = uri
    }

    fun setLastBackupMillis(millis: Long) {
        prefs.edit().putLong(KEY_LAST_BACKUP, millis).apply()
        _lastBackupMillis.value = millis
    }

    fun setShowTime(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_TIME, enabled).apply()
        _showTime.value = enabled
    }

    fun setSearchContacts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEARCH_CONTACTS, enabled).apply()
        _searchContacts.value = enabled
    }

    fun setSearchFiles(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEARCH_FILES, enabled).apply()
        _searchFiles.value = enabled
    }

    fun setSearchCalc(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEARCH_CALC, enabled).apply()
        _searchCalc.value = enabled
    }

    fun setSearchWeb(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEARCH_WEB, enabled).apply()
        _searchWeb.value = enabled
    }

    fun setSearchVoice(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEARCH_VOICE, enabled).apply()
        _searchVoice.value = enabled
    }

    fun setSearchHomeBar(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEARCH_HOME_BAR, enabled).apply()
        _searchHomeBar.value = enabled
    }

    fun setShowDate(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_DATE, enabled).apply()
        _showDate.value = enabled
    }

    fun setDateOpensSystem(system: Boolean) {
        prefs.edit().putBoolean(KEY_DATE_OPENS_SYSTEM, system).apply()
        _dateOpensSystem.value = system
    }

    fun setShowAlerts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_ALERTS, enabled).apply()
        _showAlerts.value = enabled
    }

    fun setShowTasks(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_TASKS, enabled).apply()
        _showTasks.value = enabled
    }

    fun setShowStudyDue(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_STUDY_DUE, enabled).apply()
        _showStudyDue.value = enabled
    }

    fun setShowGoalsWidget(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_GOALS, enabled).apply()
        _showGoalsWidget.value = enabled
    }

    /**
     * True when this install already holds user data from an older version
     * (v1.18.0). Only keys that user action writes are checked — the favourites
     * seed and the auto-theme marker are written at startup, so they cannot
     * tell a fresh install from an update and are deliberately left out.
     */
    fun hasPreExistingData(): Boolean {
        return PRE_EXISTING_DATA_KEYS.any { prefs.contains(it) }
    }

    fun setLastShownVersionCode(code: Int) {
        prefs.edit().putInt(KEY_LAST_SHOWN_VERSION, code).apply()
        _lastShownVersionCode.value = code
    }

    /** Home widget visibility: a missing key means visible. */
    fun setWidgetVisible(key: String, visible: Boolean) {
        val next = _widgetVisibility.value.toMutableMap()
        next[key] = visible
        saveWidgetVisibility(next)
    }

    fun isWidgetVisible(key: String): Boolean = _widgetVisibility.value[key] ?: true

    private fun saveWidgetVisibility(map: Map<String, Boolean>) {
        val obj = JSONObject()
        for ((k, v) in map) obj.put(k, v)
        prefs.edit().putString(KEY_WIDGET_VIS, obj.toString()).apply()
        _widgetVisibility.value = map
    }

    private fun loadWidgetVisibility(): Map<String, Boolean> {
        val raw = safeString(KEY_WIDGET_VIS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Boolean>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optBoolean(k, true)
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    // v1.26.0: setLauncherAlias / loadLauncherAliases deleted with the
    // "Drawer Apps Entries" options in Settings > Widgets (see the note
    // above the widget-visibility flow).

    // ---- Focus (v1.25.0) ----

    fun saveFocusPresets(list: List<FocusPreset>) {
        val array = JSONArray()
        for (p in list) {
            array.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("durationMinutes", p.durationMinutes)
                    put("subject", p.subject)
                    put("topic", p.topic)
                    put("createdAtMillis", p.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_FOCUS_PRESETS, array.toString()).apply()
        _focusPresets.value = list
    }

    fun addFocusPreset(preset: FocusPreset) {
        saveFocusPresets(_focusPresets.value + preset)
    }

    fun updateFocusPreset(preset: FocusPreset) {
        saveFocusPresets(_focusPresets.value.map { if (it.id == preset.id) preset else it })
    }

    fun deleteFocusPreset(id: String) {
        saveFocusPresets(_focusPresets.value.filterNot { it.id == id })
    }

    private fun loadFocusPresets(): List<FocusPreset> {
        val raw = safeString(KEY_FOCUS_PRESETS, null) ?: return FocusPreset.defaults()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<FocusPreset>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val name = o.optString("name", "")
                if (name.isBlank()) continue
                list.add(
                    FocusPreset(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        name = name,
                        durationMinutes = o.optInt("durationMinutes", 25).coerceIn(1, 480),
                        subject = o.optString("subject", ""),
                        topic = o.optString("topic", ""),
                        createdAtMillis = o.optLong("createdAtMillis", 0L)
                    )
                )
            }
            if (list.isEmpty()) FocusPreset.defaults() else list
        } catch (_: Exception) {
            FocusPreset.defaults()
        }
    }

    fun saveFocusSessions(list: List<FocusSession>) {
        val array = JSONArray()
        for (s in list) {
            array.put(
                JSONObject().apply {
                    put("id", s.id)
                    s.presetId?.let { put("presetId", it) }
                    s.studyTaskId?.let { put("studyTaskId", it) }
                    put("subject", s.subject)
                    put("topic", s.topic)
                    put("startedAtMillis", s.startedAtMillis)
                    s.endedAtMillis?.let { put("endedAtMillis", it) }
                    put("durationMinutes", s.durationMinutes)
                    put("completed", s.completed)
                    put("createdAtMillis", s.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_FOCUS_SESSIONS, array.toString()).apply()
        _focusSessions.value = list
    }

    fun addFocusSession(session: FocusSession) {
        saveFocusSessions((_focusSessions.value + session).takeLast(MAX_FOCUS_SESSIONS))
    }

    fun deleteFocusSession(id: String) {
        saveFocusSessions(_focusSessions.value.filterNot { it.id == id })
    }

    // ---- v1.42.0: live Focus session + hourglass + 2027 flags ----

    /** Saves (or clears, when null) the running Focus session. */
    fun saveActiveFocusSession(session: ActiveFocusSession?) {
        if (session == null) {
            prefs.edit().remove(KEY_ACTIVE_FOCUS_SESSION).apply()
        } else {
            val o = JSONObject().apply {
                session.presetId?.let { put("presetId", it) }
                session.studyTaskId?.let { put("studyTaskId", it) }
                put("subject", session.subject)
                put("topic", session.topic)
                put("totalMinutes", session.totalMinutes)
                put("startedAtMillis", session.startedAtMillis)
                put("endsAtMillis", session.endsAtMillis)
                session.pausedRemainingMillis?.let { put("pausedRemainingMillis", it) }
                put("accumulatedMillis", session.accumulatedMillis)
                put("segmentStartedAtMillis", session.segmentStartedAtMillis)
                put("breakEndsAtMillis", session.breakEndsAtMillis)
                put("breakTotalMinutes", session.breakTotalMinutes)
            }
            prefs.edit().putString(KEY_ACTIVE_FOCUS_SESSION, o.toString()).apply()
        }
        _activeFocusSession.value = session
    }

    private fun loadActiveFocusSession(): ActiveFocusSession? {
        val raw = safeString(KEY_ACTIVE_FOCUS_SESSION, null) ?: return null
        return try {
            val o = JSONObject(raw)
            val total = o.optInt("totalMinutes", 0)
            if (total <= 0) return null
            ActiveFocusSession(
                presetId = o.optString("presetId", "").ifBlank { null },
                studyTaskId = o.optString("studyTaskId", "").ifBlank { null },
                subject = o.optString("subject", ""),
                topic = o.optString("topic", ""),
                totalMinutes = total,
                startedAtMillis = o.optLong("startedAtMillis", 0L),
                endsAtMillis = o.optLong("endsAtMillis", 0L),
                pausedRemainingMillis =
                    if (o.has("pausedRemainingMillis")) o.optLong("pausedRemainingMillis") else null,
                accumulatedMillis = o.optLong("accumulatedMillis", 0L),
                segmentStartedAtMillis = o.optLong("segmentStartedAtMillis", 0L),
                breakEndsAtMillis = o.optLong("breakEndsAtMillis", 0L),
                breakTotalMinutes = o.optInt("breakTotalMinutes", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun setHourglassOn(on: Boolean) {
        prefs.edit().putBoolean(KEY_HOURGLASS_ON, on).apply()
        _hourglassOn.value = on
    }

    fun setHourglassLarge(large: Boolean) {
        prefs.edit().putBoolean(KEY_HOURGLASS_LARGE, large).apply()
        _hourglassLarge.value = large
    }

    fun setHourglassShowTime(show: Boolean) {
        prefs.edit().putBoolean(KEY_HOURGLASS_SHOW_TIME, show).apply()
        _hourglassShowTime.value = show
    }

    fun setFocusClockStyle(style: String) {
        val safe = if (style in setOf("hourglass", "digital", "analog")) style else "hourglass"
        prefs.edit().putString(KEY_FOCUS_CLOCK_STYLE, safe).apply()
        _focusClockStyle.value = safe
    }

    /** Saved overlay position in pixels; -1 = never placed (use a corner). */
    fun hourglassPosition(): Pair<Int, Int> =
        safeInt(KEY_HOURGLASS_X, -1) to safeInt(KEY_HOURGLASS_Y, -1)

    fun saveHourglassPosition(x: Int, y: Int) {
        prefs.edit().putInt(KEY_HOURGLASS_X, x).putInt(KEY_HOURGLASS_Y, y).apply()
    }

    fun setHero2027Applied(applied: Boolean) {
        prefs.edit().putBoolean(KEY_HERO_2027_APPLIED, applied).apply()
        _hero2027Applied.value = applied
    }

    fun setGreeting2027Shown(shown: Boolean) {
        prefs.edit().putBoolean(KEY_GREETING_2027_SHOWN, shown).apply()
        _greeting2027Shown.value = shown
    }

    fun setCyber2027Notified(notified: Boolean) {
        prefs.edit().putBoolean(KEY_CYBER_2027_NOTIFIED, notified).apply()
        _cyber2027Notified.value = notified
    }

    private fun loadFocusSessions(): List<FocusSession> {
        val raw = safeString(KEY_FOCUS_SESSIONS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<FocusSession>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                list.add(
                    FocusSession(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        presetId = o.optString("presetId", "").ifBlank { null },
                        studyTaskId = o.optString("studyTaskId", "").ifBlank { null },
                        subject = o.optString("subject", ""),
                        topic = o.optString("topic", ""),
                        startedAtMillis = o.optLong("startedAtMillis", 0L),
                        endedAtMillis = if (o.has("endedAtMillis")) o.optLong("endedAtMillis") else null,
                        durationMinutes = o.optInt("durationMinutes", 0),
                        completed = o.optBoolean("completed", false),
                        createdAtMillis = o.optLong("createdAtMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Adds [minutes] of focus to one Study Manager class (by id) and to its
     * topic, so the session shows subject/topic-wise inside Study Manager
     * and in Progress. No-op when the class is gone.
     */
    fun addFocusMinutesToStudyClass(classId: String, minutes: Int) {
        if (classId.isBlank() || minutes <= 0) return
        saveStudyCourses(_studyCourses.value.map { course ->
            course.copy(subjects = course.subjects.map { subject ->
                subject.copy(topics = subject.topics.map { topic ->
                    var topicMinutes = topic.studiedMinutes
                    val classes = topic.classes.map { clazz ->
                        if (clazz.id == classId) {
                            topicMinutes += minutes
                            clazz.copy(studiedMinutes = clazz.studiedMinutes + minutes)
                        } else clazz
                    }
                    topic.copy(classes = classes, studiedMinutes = topicMinutes)
                })
            })
        })
    }

    /**
     * Creates the dummy Study Manager entry a Focus session (or the AI chat)
     * needs: a class under [courseName] > subject > topic, named after the
     * topic. Returns the new class id so the session can link to it.
     */
    fun createFocusStudyEntry(courseName: String, subject: String, topic: String): String {
        val className = "Focus: ${topic.trim().ifBlank { "General" }}"
        val id = addStudyClassByName(
            courseName = courseName.trim().ifBlank { "Focus" },
            subjectName = subject.trim().ifBlank { "General" },
            topicName = topic.trim().ifBlank { "General" },
            className = className
        )
        return id
    }

    // ---- Goals ----

    fun saveGoals(list: List<GoalItem>) {
        val array = JSONArray()
        for (goal in list) {
            array.put(
                JSONObject().apply {
                    put("id", goal.id)
                    put("title", goal.title)
                    put("type", goal.type.name)
                    put("startText", goal.startText)
                    put("endText", goal.endText)
                    put("stepValue", goal.stepValue)
                    put("stepLabel", goal.stepLabel)
                    put("targetValue", goal.targetValue)
                    put("currentValue", goal.currentValue)
                    put("totalValue", goal.totalValue)
                    put("resetDaily", goal.resetDaily)
                    put("lastResetEpochDay", goal.lastResetEpochDay)
                    put("colorIndex", goal.colorIndex)
                    put("createdAtMillis", goal.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_GOALS, array.toString()).apply()
        _goals.value = list
    }

    fun addGoal(goal: GoalItem) {
        val current = _goals.value.toMutableList()
        current.add(goal)
        saveGoals(current)
    }

    fun updateGoal(goal: GoalItem) {
        saveGoals(_goals.value.map { if (it.id == goal.id) goal else it })
    }

    fun deleteGoal(id: String) {
        saveGoals(_goals.value.filterNot { it.id == id })
    }

    fun restoreGoal(goal: GoalItem, index: Int) {
        val current = _goals.value.toMutableList()
        val at = index.coerceIn(0, current.size)
        current.add(at, goal)
        saveGoals(current)
    }

    // ---- Calendar: cleared events ----

    fun clearCalendarEvent(key: String) {
        val current = _clearedCalendarEvents.value.toMutableSet()
        current.add(key)
        prefs.edit().putStringSet(KEY_CLEARED_CALENDAR, current).apply()
        _clearedCalendarEvents.value = current
    }

    fun unclearCalendarEvent(key: String) {
        val current = _clearedCalendarEvents.value.toMutableSet()
        if (current.remove(key)) {
            prefs.edit().putStringSet(KEY_CLEARED_CALENDAR, current).apply()
            _clearedCalendarEvents.value = current
        }
    }

    // ---- Image wallpapers (v1.34.0) ----

    fun setImageWallpaperSelection(selection: String) {
        prefs.edit().putString(KEY_IMAGE_WALLPAPER_SELECTION, selection).apply()
        _imageWallpaperSelection.value = selection
    }

    // ---- Downloaded website wallpapers (v1.34.1) ----

    private fun loadDownloadedWallpapers(): List<String> {
        val array = readJsonArray(KEY_DOWNLOADED_WALLPAPERS)
        val list = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val name = array.optString(i, "")
            if (name.isNotBlank()) list.add(name)
        }
        return list
    }

    /** Records a freshly downloaded wallpaper (no-op when already listed). */
    fun addDownloadedWallpaper(filename: String) {
        if (filename.isBlank()) return
        val current = _downloadedWallpapers.value
        if (current.contains(filename)) return
        val updated = current + filename
        val array = JSONArray()
        updated.forEach { array.put(it) }
        prefs.edit().putString(KEY_DOWNLOADED_WALLPAPERS, array.toString()).apply()
        _downloadedWallpapers.value = updated
    }

    /** Removes a wallpaper from the recorded list (no-op when not listed). */
    fun removeDownloadedWallpaper(filename: String) {
        if (filename.isBlank()) return
        val current = _downloadedWallpapers.value
        if (!current.contains(filename)) return
        val updated = current - filename
        val array = JSONArray()
        updated.forEach { array.put(it) }
        prefs.edit().putString(KEY_DOWNLOADED_WALLPAPERS, array.toString()).apply()
        _downloadedWallpapers.value = updated
    }

    fun saveFavorites(list: List<String>) {
        // Never let more than MAX_SLOTS favourites through, whatever the caller sends.
        val capped = list.distinct().take(FavoriteSlots.MAX_SLOTS)
        val array = JSONArray()
        capped.forEach { array.put(it) }
        prefs.edit().putString(KEY_FAVORITES, array.toString()).apply()
        _favorites.value = capped
    }

    /** True when another favourites-bar slot can still be used. */
    fun canAddFavorite(): Boolean = _favorites.value.size < FavoriteSlots.MAX_SLOTS

    /** Returns false when the bar is already full. */
    fun addFavorite(packageName: String): Boolean {
        val current = _favorites.value.toMutableList()
        if (current.contains(packageName)) return true
        if (current.size >= FavoriteSlots.MAX_SLOTS) return false
        current.add(packageName)
        saveFavorites(current)
        return true
    }

    fun removeFavorite(packageName: String) {
        val current = _favorites.value.toMutableList()
        if (current.remove(packageName)) {
            saveFavorites(current)
        }
    }

    /** Returns false when the bar is full and the app could not be added. */
    fun toggleFavorite(packageName: String): Boolean {
        val current = _favorites.value.toMutableList()
        if (current.contains(packageName)) {
            current.remove(packageName)
            saveFavorites(current)
            return true
        }
        if (current.size >= FavoriteSlots.MAX_SLOTS) return false
        current.add(packageName)
        saveFavorites(current)
        return true
    }

    // ---- App groups ----

    fun saveGroups(list: List<AppGroup>) {
        val array = JSONArray()
        for (group in list) {
            val packages = JSONArray()
            group.packages.take(FavoriteSlots.MAX_APPS_PER_GROUP).forEach { packages.put(it) }
            array.put(
                JSONObject().apply {
                    put("id", group.id)
                    put("packages", packages)
                }
            )
        }
        prefs.edit().putString(KEY_GROUPS, array.toString()).apply()
        _groups.value = list
    }

    /**
     * Creates a group of up to four apps.
     *
     * The group is NOT put in the bar here: the Favourites screen holds the bar's working
     * copy and places the new group through its own slot path, so the 15-slot limit is
     * judged by the bar on screen, not by a saved list the user cannot see. (Before
     * v1.11.5 this checked and filled the saved bar directly, which is why a second
     * group so often refused to be made.)
     */
    fun addGroup(packages: List<String>): AppGroup? {
        val apps = packages.distinct().take(FavoriteSlots.MAX_APPS_PER_GROUP)
        if (apps.isEmpty()) return null
        val group = AppGroup(packages = apps)
        saveGroups(_groups.value + group)
        return group
    }

    fun updateGroup(group: AppGroup) {
        saveGroups(_groups.value.map { if (it.id == group.id) group else it })
    }

    fun deleteGroup(groupId: String) {
        saveGroups(_groups.value.filterNot { it.id == groupId })
        removeFavorite(FavoriteSlots.forGroup(groupId))
    }

    fun setGroupPackages(groupId: String, packages: List<String>) {
        saveGroups(
            _groups.value.map {
                if (it.id == groupId) {
                    it.copy(packages = packages.distinct().take(FavoriteSlots.MAX_APPS_PER_GROUP))
                } else {
                    it
                }
            }
        )
    }

    /**
     * Drops every uninstalled package from the groups and the favourites bar
     * (v1.18.0). An uninstalled app used to linger in AppGroup.packages: the bar
     * showed the group as "0 apps" while the editor counted the ghost ("1 / 4
     * selected") with nothing ticked — and a full group locked every row, so
     * nothing could be added until the group was deleted and rebuilt. A group
     * left with no apps at all is removed together with its bar slot.
     *
     * Call only with a FRESH package-manager scan: pruning against the cached
     * app list would drop apps that were installed after the cache was written.
     *
     * [installed] holds every live identity AND every live package name
     * (v1.41.0), so a new "package/activity" entry and a legacy bare
     * package entry both survive while their app is installed.
     */
    fun pruneUninstalledPackages(installed: Set<String>) {
        var groupsChanged = false
        val keptGroups = mutableListOf<AppGroup>()
        for (group in _groups.value) {
            // v1.26.0: a Launcher app ("sp-launcher:<key>") is never an
            // installed package, so it must never be pruned from a group.
            val kept = group.packages.filter { LauncherApps.isLauncherApp(it) || it in installed }
            if (kept.size != group.packages.size) groupsChanged = true
            if (kept.isEmpty()) {
                // Empty group: drop it and its bar slot entirely.
                removeFavorite(FavoriteSlots.forGroup(group.id))
            } else {
                keptGroups.add(group.copy(packages = kept))
            }
        }
        if (groupsChanged) saveGroups(keptGroups)
        // v1.26.0: Launcher-app favorites ("sp-launcher:<key>") are not
        // installed packages — never prune them, or a favorite added from
        // Settings > Apps would vanish on the next app-list refresh.
        val keptFavorites =
            _favorites.value.filter { FavoriteSlots.isGroup(it) || LauncherApps.isLauncherApp(it) || it in installed }
        if (keptFavorites.size != _favorites.value.size) saveFavorites(keptFavorites)
        // v1.36.0: an uninstalled app leaves its custom tab too, so a tab
        // never counts (or holds) a ghost. Assignments pointing at a tab
        // that no longer exists are dropped the same way. (v1.41.0: the
        // key may be an entry identity or a legacy bare package name —
        // [installed] contains both forms.)
        val tabIds = _customTabs.value.map { it.id }.toSet()
        val keptAssignments = _customTabAssignments.value.filter { (identity, tabId) ->
            identity in installed && tabId in tabIds
        }
        if (keptAssignments.size != _customTabAssignments.value.size) {
            saveCustomTabAssignments(keptAssignments)
        }
    }

    /**
     * Same pruning for a single removed package (v1.18.0), for
     * PackageChangedReceiver: a broadcast receiver must stay cheap, so it
     * prunes just the package the system reports instead of re-scanning.
     */
    fun pruneUninstalledPackage(packageName: String) {
        // v1.26.0: a Launcher app is never uninstalled — nothing to prune.
        if (LauncherApps.isLauncherApp(packageName)) return
        // v1.41.0: every entry of the package goes — legacy bare-package
        // entries and "package/activity" identities alike.
        fun isThisPackage(identity: String): Boolean =
            identity == packageName || identity.startsWith("$packageName/")
        var groupsChanged = false
        val keptGroups = mutableListOf<AppGroup>()
        for (group in _groups.value) {
            if (group.packages.none { isThisPackage(it) }) {
                keptGroups.add(group)
                continue
            }
            groupsChanged = true
            val kept = group.packages.filterNot { isThisPackage(it) }
            if (kept.isEmpty()) {
                removeFavorite(FavoriteSlots.forGroup(group.id))
            } else {
                keptGroups.add(group.copy(packages = kept))
            }
        }
        if (groupsChanged) saveGroups(keptGroups)
        _favorites.value.filter { isThisPackage(it) }
            .forEach { removeFavorite(it) }
        // v1.36.0: the removed app leaves its custom tab as well.
        val keptAssignments = _customTabAssignments.value
            .filterKeys { !isThisPackage(it) }
        if (keptAssignments.size != _customTabAssignments.value.size) {
            saveCustomTabAssignments(keptAssignments)
        }
    }

    // ---- Wallpaper rotation (v1.34.1) ----

    fun setAutoWallpaperMode(mode: String) {
        prefs.edit().putString(KEY_AUTO_WALLPAPER_MODE, mode).apply()
        _autoWallpaperMode.value = mode
    }

    /** When the auto rotation last stepped to a new wallpaper (epoch millis); 0 means never. */
    fun lastAutoWallpaperMillis(): Long = safeLong(KEY_AUTO_WALLPAPER_LAST, 0L)

    fun setLastAutoWallpaperMillis(value: Long) {
        prefs.edit().putLong(KEY_AUTO_WALLPAPER_LAST, value).apply()
    }

    fun saveTasks(list: List<TaskItem>) {
        val array = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                put("isCompleted", item.isCompleted)
                item.dueMillis?.let { put("dueMillis", it) }
                item.reminderMillis?.let { put("reminderMillis", it) }
                put("repeat", item.repeat.name)
                put("priority", item.priority.name)
                item.completedAtMillis?.let { put("completedAtMillis", it) }
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_TASKS, array.toString()).apply()
        _tasks.value = list
    }

    fun addTask(text: String) {
        if (text.isBlank()) return
        val current = _tasks.value.toMutableList()
        current.add(TaskItem(text = text.trim()))
        saveTasks(current)
    }

    /** Adds a fully-built task (v1.22.0, for the AI chat: due, reminder, priority). */
    fun addTaskItem(item: TaskItem) {
        if (item.text.isBlank()) return
        saveTasks(_tasks.value + item)
    }

    fun toggleTask(id: String) {
        val now = System.currentTimeMillis()
        val current = _tasks.value.map {
            if (it.id == id) {
                val completing = !it.isCompleted
                it.copy(
                    isCompleted = completing,
                    completedAtMillis = if (completing) now else null
                )
            } else it
        }
        saveTasks(current)
    }

    fun removeTask(id: String) {
        val current = _tasks.value.filter { it.id != id }
        saveTasks(current)
    }

    fun updateTask(id: String, text: String) {
        if (text.isBlank()) return
        saveTasks(_tasks.value.map { if (it.id == id) it.copy(text = text.trim()) else it })
    }

    /** Replaces a task wholesale (task editor: text + due + reminder + repeat + priority). */
    fun updateTaskItem(task: TaskItem) {
        saveTasks(_tasks.value.map { if (it.id == task.id) task else it })
    }

    fun moveTask(id: String, direction: Int) {
        val list = _tasks.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        val target = index + direction
        if (index < 0 || target !in list.indices) return
        list.add(target, list.removeAt(index))
        saveTasks(list)
    }

    // ---------------------------------------------------------------------
    // Aaj ka Task (v1.19.4)
    // ---------------------------------------------------------------------

    /** Replaces today's picks: at most [MAX_TODAY_PICKS], in the order given. */
    fun setTodayPicks(ids: List<String>) {
        val today = DailyFocus.dayKey(System.currentTimeMillis())
        val clean = ids.distinct().take(MAX_TODAY_PICKS)
        val array = JSONArray()
        clean.forEach { array.put(it) }
        prefs.edit()
            .putString(KEY_TODAY_PICKS, array.toString())
            .putString(KEY_TODAY_PICK_DAY, today)
            .apply()
        _todayPicks.value = clean
        _todayPickDay.value = today
    }

    /** Adds or removes one task from today's picks. Returns true when it is picked now. */
    fun toggleTodayPick(id: String): Boolean {
        val current = _todayPicks.value
        val next = when {
            id in current -> current - id
            current.size >= MAX_TODAY_PICKS -> current
            else -> current + id
        }
        if (next != current) setTodayPicks(next)
        return id in next
    }

    /** Stores the streak after a finished day. The best record only ever grows. */
    fun saveStreak(count: Int, lastDay: String) {
        val best = maxOf(_streakBest.value, count)
        prefs.edit()
            .putInt(KEY_STREAK_COUNT, count)
            .putInt(KEY_STREAK_BEST, best)
            .putString(KEY_STREAK_LAST_DAY, lastDay)
            .apply()
        _streakCount.value = count
        _streakBest.value = best
        _streakLastDay.value = lastDay
    }

    /** Records one film as handed out, so the same one rests for a week. */
    fun addMovieReward(index: Int, dayKey: String) {
        val history = _movieHistory.value + MovieReward(
            index = index,
            dayKey = dayKey,
            unlockedAtMillis = System.currentTimeMillis()
        )
        // Only the last 60 rewards can matter for a 7-day rule; keeping the file small.
        val trimmed = history.takeLast(60)
        val array = JSONArray()
        for (reward in trimmed) {
            array.put(JSONObject().apply {
                put("index", reward.index)
                put("dayKey", reward.dayKey)
                put("unlockedAtMillis", reward.unlockedAtMillis)
            })
        }
        prefs.edit().putString(KEY_MOVIE_HISTORY, array.toString()).apply()
        _movieHistory.value = trimmed
    }

    /** Marks a task as already rewarded today, so ticking it twice pays once. */
    fun markRewardGiven(taskId: String) {
        val next = _rewardedTaskIds.value + taskId
        prefs.edit().putStringSet(KEY_REWARDED_TASKS, next).apply()
        _rewardedTaskIds.value = next
    }

    /**
     * Re-checks the day, called on every resume. A launcher can stay open across
     * midnight, and yesterday's picks must not survive into the new day.
     */
    fun refreshTodayIfNeeded() {
        val today = DailyFocus.dayKey(System.currentTimeMillis())
        if (_todayPickDay.value == today) return
        rollOverTodayIfNeeded()
        _todayPicks.value = loadTodayPicks()
        _todayPickDay.value = safeString(KEY_TODAY_PICK_DAY, "") ?: today
        _rewardedTaskIds.value = safeStringSet(KEY_REWARDED_TASKS, emptySet()) ?: emptySet()
        _focusTaskId.value = safeString(KEY_FOCUS_TASK, null)
        _focusEndsAtMillis.value = safeLong(KEY_FOCUS_END, 0L)
        _focusMinutes.value = safeInt(KEY_FOCUS_MINUTES, 0)
    }

    /** Saves the running focus timer. A null [taskId] clears it. */
    fun saveFocus(taskId: String?, endsAtMillis: Long, minutes: Int) {
        val editor = prefs.edit()
        if (taskId == null) {
            editor.remove(KEY_FOCUS_TASK)
        } else {
            editor.putString(KEY_FOCUS_TASK, taskId)
        }
        editor.putLong(KEY_FOCUS_END, if (taskId == null) 0L else endsAtMillis)
        editor.putInt(KEY_FOCUS_MINUTES, if (taskId == null) 0 else minutes)
        editor.apply()
        _focusTaskId.value = taskId
        _focusEndsAtMillis.value = if (taskId == null) 0L else endsAtMillis
        _focusMinutes.value = if (taskId == null) 0 else minutes
    }

    /**
     * The one place a finished task changes today's progress (v1.19.4).
     *
     * Called from every path that ticks a task — the Home card, the Tasks screen
     * and the notification's "Done" action — so the rules cannot drift apart:
     * a completed *pick* unlocks one comedy film (once a day, never one from the
     * last week), and finishing every pick moves the streak. Un-ticking takes
     * nothing back: the film was earned when it was earned.
     *
     * @return the unlocked film's index in [ComedyMovies.ALL], or null when this
     *         tick did not unlock anything.
     */
    fun recordTaskCompletion(taskId: String): Int? {
        val taskList = _tasks.value
        val task = taskList.firstOrNull { it.id == taskId } ?: return null
        if (!task.isCompleted) return null

        val today = DailyFocus.dayKey(System.currentTimeMillis())
        val picks = _todayPicks.value
        var unlocked: Int? = null

        if (taskId in picks && taskId !in _rewardedTaskIds.value) {
            val index = DailyFocus.pickMovieIndex(
                count = ComedyMovies.ALL.size,
                history = _movieHistory.value,
                today = today
            )
            addMovieReward(index, today)
            markRewardGiven(taskId)
            unlocked = index
        }

        // Every pick done → the streak moves, once per day.
        if (picks.isNotEmpty() && _streakLastDay.value != today) {
            val allDone = picks.all { id -> taskList.firstOrNull { it.id == id }?.isCompleted == true }
            if (allDone) {
                saveStreak(
                    count = DailyFocus.nextStreak(_streakLastDay.value, _streakCount.value, today),
                    lastDay = today
                )
            }
        }
        return unlocked
    }

    fun saveAlerts(list: List<AlertItem>) {
        val array = JSONArray()
        for (item in list) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("content", item.content)
                put("category", item.category)
                item.reminderMillis?.let { put("reminderMillis", it) }
                item.targetDateMillis?.let { put("targetDateMillis", it) }
                put("repeat", item.repeat.name)
                put("pinned", item.pinned)
                put("archived", item.archived)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_ALERTS, array.toString()).apply()
        _alerts.value = list
    }

    fun addAlert(alert: AlertItem) {
        val current = _alerts.value.toMutableList()
        current.add(alert)
        saveAlerts(current)
    }

    fun updateAlert(alert: AlertItem) {
        val current = _alerts.value.map { if (it.id == alert.id) alert else it }
        saveAlerts(current)
    }

    fun removeAlert(id: String) {
        val current = _alerts.value.filter { it.id != id }
        saveAlerts(current)
    }

    fun moveAlert(id: String, direction: Int) {
        val list = _alerts.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        val target = index + direction
        if (index < 0 || target !in list.indices) return
        list.add(target, list.removeAt(index))
        saveAlerts(list)
    }

    fun setAlertPinned(id: String, pinned: Boolean) {
        saveAlerts(_alerts.value.map { if (it.id == id) it.copy(pinned = pinned) else it })
    }

    fun setAlertArchived(id: String, archived: Boolean) {
        saveAlerts(_alerts.value.map { if (it.id == id) it.copy(archived = archived) else it })
    }

    private fun loadGroups(): List<AppGroup> {
        val raw = safeString(KEY_GROUPS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<AppGroup>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val packagesArr = obj.optJSONArray("packages") ?: JSONArray()
                val packages = mutableListOf<String>()
                for (j in 0 until packagesArr.length()) packages.add(packagesArr.getString(j))
                list.add(
                    AppGroup(
                        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                        packages = packages.take(FavoriteSlots.MAX_APPS_PER_GROUP)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadFavorites(): List<String> {
        val raw = safeString(KEY_FAVORITES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until array.length()) {
                list.add(array.getString(i))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadTasks(): List<TaskItem> {
        val raw = safeString(KEY_TASKS, null)
        if (raw == null) {
            return emptyList()
        }
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<TaskItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    TaskItem(
                        id = obj.getString("id"),
                        text = obj.getString("text"),
                        isCompleted = obj.getBoolean("isCompleted"),
                        dueMillis = if (obj.has("dueMillis")) obj.optLong("dueMillis") else null,
                        reminderMillis = if (obj.has("reminderMillis")) obj.optLong("reminderMillis") else null,
                        repeat = runCatching { RepeatRule.valueOf(obj.optString("repeat", "NONE")) }
                            .getOrDefault(RepeatRule.NONE),
                        priority = runCatching { TaskPriority.valueOf(obj.optString("priority", "NONE")) }
                            .getOrDefault(TaskPriority.NONE),
                        completedAtMillis = if (obj.has("completedAtMillis")) obj.optLong("completedAtMillis") else null
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadTodayPicks(): List<String> {
        val raw = safeString(KEY_TODAY_PICKS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until array.length()) {
                val id = array.optString(i, "")
                if (id.isNotBlank()) list.add(id)
            }
            list.take(MAX_TODAY_PICKS)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadMovieHistory(): List<MovieReward> {
        val raw = safeString(KEY_MOVIE_HISTORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<MovieReward>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    MovieReward(
                        index = obj.optInt("index", 0),
                        dayKey = obj.optString("dayKey", ""),
                        unlockedAtMillis = obj.optLong("unlockedAtMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadGoals(): List<GoalItem> {
        val raw = safeString(KEY_GOALS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<GoalItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    GoalItem(
                        id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        title = obj.optString("title"),
                        type = runCatching { GoalType.valueOf(obj.optString("type", "LIMITED")) }
                            .getOrDefault(GoalType.LIMITED),
                        startText = obj.optString("startText", "Beginner"),
                        endText = obj.optString("endText", "Pro"),
                        stepValue = obj.optDouble("stepValue", 1.0),
                        stepLabel = obj.optString("stepLabel"),
                        targetValue = obj.optDouble("targetValue", 100.0),
                        currentValue = obj.optDouble("currentValue", 0.0),
                        totalValue = obj.optDouble("totalValue", 0.0),
                        resetDaily = obj.optBoolean("resetDaily", false),
                        lastResetEpochDay = obj.optLong("lastResetEpochDay", 0L),
                        colorIndex = obj.optInt("colorIndex", 0),
                        createdAtMillis = obj.optLong("createdAtMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadAlerts(): List<AlertItem> {
        val raw = safeString(KEY_ALERTS, null)
        if (raw == null) {
            return emptyList()
        }
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<AlertItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    AlertItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        content = obj.getString("content"),
                        category = obj.optString("category", ""),
                        reminderMillis = if (obj.has("reminderMillis")) obj.optLong("reminderMillis") else null,
                        targetDateMillis = if (obj.has("targetDateMillis")) obj.optLong("targetDateMillis") else null,
                        repeat = runCatching { RepeatRule.valueOf(obj.optString("repeat", "NONE")) }
                            .getOrDefault(RepeatRule.NONE),
                        pinned = obj.optBoolean("pinned", false),
                        archived = obj.optBoolean("archived", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---------------------------------------------------------------------
    // Study Manager storage
    // ---------------------------------------------------------------------

    fun saveStudyCourses(list: List<StudyCourse>) {
        val array = JSONArray()
        for (course in list) array.put(studyCourseToJson(course))
        prefs.edit().putString(KEY_STUDY_DATA, array.toString()).apply()
        _studyCourses.value = list
    }

    fun addStudyCourse(name: String) {
        if (name.isBlank()) return
        saveStudyCourses(_studyCourses.value + StudyCourse(name = name.trim()))
    }

    fun addStudySubject(courseId: String, name: String) {
        if (name.isBlank()) return
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id == courseId) course.copy(subjects = course.subjects + StudySubject(name = name.trim()))
            else course
        })
    }

    fun addStudyTopic(courseId: String, subjectId: String, name: String) {
        if (name.isBlank()) return
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id == subjectId) subject.copy(topics = subject.topics + StudyTopic(name = name.trim()))
                else subject
            })
        })
    }

    fun addStudyClass(courseId: String, subjectId: String, topicId: String, name: String) {
        if (name.isBlank()) return
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id == topicId) topic.copy(classes = topic.classes + StudyClass(name = name.trim()))
                    else topic
                })
            })
        })
    }

    /**
     * Adds a study class by names, creating any missing course/subject/topic
     * (v1.22.0, for the AI chat — the AI never knows an id). Matching is by
     * trimmed, case-insensitive name. Returns the new class id ("" when
     * nothing was added), so a Focus session can link to it (v1.25.0).
     */
    fun addStudyClassByName(
        courseName: String,
        subjectName: String,
        topicName: String,
        className: String,
        deadlineMillis: Long? = null
    ): String {
        if (className.isBlank()) return ""
        val course = courseName.trim().ifBlank { "General" }
        val subject = subjectName.trim().ifBlank { "General" }
        val topic = topicName.trim().ifBlank { "General" }
        val clazz = StudyClass(name = className.trim(), deadlineMillis = deadlineMillis)
        val courses = _studyCourses.value.toMutableList()
        var courseIdx = courses.indexOfFirst { it.name.trim().equals(course, ignoreCase = true) }
        if (courseIdx < 0) {
            courses.add(StudyCourse(name = course))
            courseIdx = courses.lastIndex
        }
        val courseObj = courses[courseIdx]
        var subjectIdx = courseObj.subjects.indexOfFirst { it.name.trim().equals(subject, ignoreCase = true) }
        val subjects = courseObj.subjects.toMutableList()
        if (subjectIdx < 0) {
            subjects.add(StudySubject(name = subject))
            subjectIdx = subjects.lastIndex
        }
        val subjectObj = subjects[subjectIdx]
        var topicIdx = subjectObj.topics.indexOfFirst { it.name.trim().equals(topic, ignoreCase = true) }
        val topics = subjectObj.topics.toMutableList()
        if (topicIdx < 0) {
            topics.add(StudyTopic(name = topic))
            topicIdx = topics.lastIndex
        }
        val topicObj = topics[topicIdx]
        topics[topicIdx] = topicObj.copy(classes = topicObj.classes + clazz)
        subjects[subjectIdx] = subjectObj.copy(topics = topics)
        courses[courseIdx] = courseObj.copy(subjects = subjects)
        saveStudyCourses(courses)
        return clazz.id
    }

    fun toggleStudyClass(courseId: String, subjectId: String, topicId: String, classId: String) {
        var completedNow = false
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id != topicId) topic else topic.copy(classes = topic.classes.map { clazz ->
                        if (clazz.id == classId) {
                            val completed = !clazz.isCompleted
                            completedNow = completed
                            clazz.copy(
                                isCompleted = completed,
                                completedAtMillis = if (completed) System.currentTimeMillis() else null,
                                // Completing a task auto-clears its Reminder and Deadline so the
                                // notification/timer does not linger for something already done.
                                deadlineMillis = if (completed) null else clazz.deadlineMillis,
                                alertMillis = if (completed) null else clazz.alertMillis
                            )
                        } else clazz
                    })
                })
            })
        })
        // A completed class leaves the Time Table too (v1.18.0): its plan entry
        // is stale the moment its Reminder and Deadline are cleared.
        if (completedNow) pruneTimeTableEntries(setOf(classId))
    }

    /**
     * Clears the Reminder and Deadline of every study task — both topic-level and class-level —
     * without touching completion marks. Backs the "Clean" button in Study Manager.
     */
    fun clearAllStudySchedules() {
        saveStudyCourses(_studyCourses.value.map { course ->
            course.copy(subjects = course.subjects.map { subject ->
                subject.copy(topics = subject.topics.map { topic ->
                    topic.copy(
                        deadlineMillis = null,
                        alertMillis = null,
                        classes = topic.classes.map { clazz ->
                            clazz.copy(deadlineMillis = null, alertMillis = null)
                        }
                    )
                })
            })
        })
        // Every schedule is cleared, so the whole plan is stale (v1.18.0).
        clearTimeTableEntries()
    }

    fun deleteStudyCourse(courseId: String) {
        // The course's classes leave the Time Table with it (v1.18.0).
        val classIds = _studyCourses.value
            .firstOrNull { it.id == courseId }
            ?.subjects?.flatMap { subject ->
                subject.topics.flatMap { topic -> topic.classes.map { it.id } }
            }?.toSet() ?: emptySet()
        saveStudyCourses(_studyCourses.value.filterNot { it.id == courseId })
        pruneTimeTableEntries(classIds)
    }

    fun deleteStudySubject(courseId: String, subjectId: String) {
        val classIds = _studyCourses.value
            .firstOrNull { it.id == courseId }
            ?.subjects?.firstOrNull { it.id == subjectId }
            ?.topics?.flatMap { topic -> topic.classes.map { it.id } }
            ?.toSet() ?: emptySet()
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id == courseId) course.copy(subjects = course.subjects.filterNot { it.id == subjectId })
            else course
        })
        pruneTimeTableEntries(classIds)
    }

    fun deleteStudyTopic(courseId: String, subjectId: String, topicId: String) {
        val classIds = _studyCourses.value
            .firstOrNull { it.id == courseId }
            ?.subjects?.firstOrNull { it.id == subjectId }
            ?.topics?.firstOrNull { it.id == topicId }
            ?.classes?.map { it.id }?.toSet() ?: emptySet()
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id == subjectId) subject.copy(topics = subject.topics.filterNot { it.id == topicId })
                else subject
            })
        })
        pruneTimeTableEntries(classIds)
    }

    fun deleteStudyClass(courseId: String, subjectId: String, topicId: String, classId: String) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id == topicId) topic.copy(classes = topic.classes.filterNot { it.id == classId })
                    else topic
                })
            })
        })
        pruneTimeTableEntries(setOf(classId))
    }

    fun setStudyTopicSchedule(
        courseId: String, subjectId: String, topicId: String,
        deadlineMillis: Long?, alertMillis: Long?
    ) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id == topicId) topic.copy(deadlineMillis = deadlineMillis, alertMillis = alertMillis)
                    else topic
                })
            })
        })
    }

    fun setStudyClassSchedule(
        courseId: String, subjectId: String, topicId: String, classId: String,
        deadlineMillis: Long?, alertMillis: Long?
    ) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id != topicId) topic else topic.copy(classes = topic.classes.map { clazz ->
                        if (clazz.id == classId) clazz.copy(deadlineMillis = deadlineMillis, alertMillis = alertMillis)
                        else clazz
                    })
                })
            })
        })
        // Clearing the schedule clears the plan entry too (v1.18.0).
        if (deadlineMillis == null && alertMillis == null) {
            pruneTimeTableEntries(setOf(classId))
        }
    }

    private fun studyCourseToJson(course: StudyCourse): JSONObject = JSONObject().apply {
        put("id", course.id)
        put("name", course.name)
        val subjects = JSONArray()
        for (subject in course.subjects) subjects.put(studySubjectToJson(subject))
        put("subjects", subjects)
    }

    private fun studySubjectToJson(subject: StudySubject): JSONObject = JSONObject().apply {
        put("id", subject.id)
        put("name", subject.name)
        val topics = JSONArray()
        for (topic in subject.topics) topics.put(studyTopicToJson(topic))
        put("topics", topics)
    }

    private fun studyTopicToJson(topic: StudyTopic): JSONObject = JSONObject().apply {
        put("id", topic.id)
        put("name", topic.name)
        topic.deadlineMillis?.let { put("deadlineMillis", it) }
        topic.alertMillis?.let { put("alertMillis", it) }
        put("studiedMinutes", topic.studiedMinutes.coerceAtLeast(0))
        val classes = JSONArray()
        for (clazz in topic.classes) classes.put(studyClassToJson(clazz))
        put("classes", classes)
    }

    private fun studyClassToJson(clazz: StudyClass): JSONObject = JSONObject().apply {
        put("id", clazz.id)
        put("name", clazz.name)
        put("isCompleted", clazz.isCompleted)
        clazz.deadlineMillis?.let { put("deadlineMillis", it) }
        clazz.alertMillis?.let { put("alertMillis", it) }
        clazz.completedAtMillis?.let { put("completedAtMillis", it) }
        put("studiedMinutes", clazz.studiedMinutes.coerceAtLeast(0))
    }

    private fun loadStudyCourses(): List<StudyCourse> {
        val raw = safeString(KEY_STUDY_DATA, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<StudyCourse>()
            for (i in 0 until array.length()) list.add(studyCourseFromJson(array.getJSONObject(i)))
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun studyCourseFromJson(obj: JSONObject): StudyCourse {
        val subjectsArr = obj.optJSONArray("subjects") ?: JSONArray()
        val subjects = mutableListOf<StudySubject>()
        for (i in 0 until subjectsArr.length()) subjects.add(studySubjectFromJson(subjectsArr.getJSONObject(i)))
        return StudyCourse(
            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
            name = obj.optString("name", "Course"),
            subjects = subjects
        )
    }

    private fun studySubjectFromJson(obj: JSONObject): StudySubject {
        val topicsArr = obj.optJSONArray("topics") ?: JSONArray()
        val topics = mutableListOf<StudyTopic>()
        for (i in 0 until topicsArr.length()) topics.add(studyTopicFromJson(topicsArr.getJSONObject(i)))
        return StudySubject(
            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
            name = obj.optString("name", "Subject"),
            topics = topics
        )
    }

    private fun studyTopicFromJson(obj: JSONObject): StudyTopic {
        val classesArr = obj.optJSONArray("classes") ?: JSONArray()
        val classes = mutableListOf<StudyClass>()
        for (i in 0 until classesArr.length()) classes.add(studyClassFromJson(classesArr.getJSONObject(i)))
        return StudyTopic(
            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
            name = obj.optString("name", "Topic"),
            classes = classes,
            deadlineMillis = if (obj.has("deadlineMillis")) obj.optLong("deadlineMillis") else null,
            alertMillis = if (obj.has("alertMillis")) obj.optLong("alertMillis") else null,
            studiedMinutes = obj.optInt("studiedMinutes", 0).coerceAtLeast(0)
        )
    }

    private fun studyClassFromJson(obj: JSONObject): StudyClass = StudyClass(
        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
        name = obj.optString("name", "Class"),
        isCompleted = obj.optBoolean("isCompleted", false),
        deadlineMillis = if (obj.has("deadlineMillis")) obj.optLong("deadlineMillis") else null,
        alertMillis = if (obj.has("alertMillis")) obj.optLong("alertMillis") else null,
        completedAtMillis = if (obj.has("completedAtMillis")) obj.optLong("completedAtMillis") else null,
        studiedMinutes = obj.optInt("studiedMinutes", 0).coerceAtLeast(0)
    )

    fun renameStudyCourse(courseId: String, name: String) {
        if (name.isBlank()) return
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id == courseId) course.copy(name = name.trim()) else course
        })
    }

    fun renameStudySubject(courseId: String, subjectId: String, name: String) {
        if (name.isBlank()) return
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id == subjectId) subject.copy(name = name.trim()) else subject
            })
        })
    }

    fun renameStudyTopic(courseId: String, subjectId: String, topicId: String, name: String) {
        if (name.isBlank()) return
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id == topicId) topic.copy(name = name.trim()) else topic
                })
            })
        })
    }

    fun renameStudyClass(courseId: String, subjectId: String, topicId: String, classId: String, name: String) {
        if (name.isBlank()) return
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id != topicId) topic else topic.copy(classes = topic.classes.map { clazz ->
                        if (clazz.id == classId) clazz.copy(name = name.trim()) else clazz
                    })
                })
            })
        })
    }

    // ---------------------------------------------------------------------
    // Drag & drop reordering (moves an item among its siblings)
    // ---------------------------------------------------------------------

    fun moveStudyCourse(courseId: String, direction: Int) {
        val list = _studyCourses.value.toMutableList()
        val index = list.indexOfFirst { it.id == courseId }
        val target = index + direction
        if (index < 0 || target !in list.indices) return
        list.add(target, list.removeAt(index))
        saveStudyCourses(list)
    }

    fun moveStudySubject(courseId: String, subjectId: String, direction: Int) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else {
                val subjects = course.subjects.toMutableList()
                val index = subjects.indexOfFirst { it.id == subjectId }
                val target = index + direction
                if (index < 0 || target !in subjects.indices) course
                else {
                    subjects.add(target, subjects.removeAt(index))
                    course.copy(subjects = subjects)
                }
            }
        })
    }

    fun moveStudyTopic(courseId: String, subjectId: String, topicId: String, direction: Int) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else {
                    val topics = subject.topics.toMutableList()
                    val index = topics.indexOfFirst { it.id == topicId }
                    val target = index + direction
                    if (index < 0 || target !in topics.indices) subject
                    else {
                        topics.add(target, topics.removeAt(index))
                        subject.copy(topics = topics)
                    }
                }
            })
        })
    }

    fun moveStudyClass(courseId: String, subjectId: String, topicId: String, classId: String, direction: Int) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id != topicId) topic else {
                        val classes = topic.classes.toMutableList()
                        val index = classes.indexOfFirst { it.id == classId }
                        val target = index + direction
                        if (index < 0 || target !in classes.indices) topic
                        else {
                            classes.add(target, classes.removeAt(index))
                            topic.copy(classes = classes)
                        }
                    }
                })
            })
        })
    }

    // ---------------------------------------------------------------------
    // Quick Time Table
    // ---------------------------------------------------------------------

    fun saveTimeTable(settings: TimeTableSettings) {
        prefs.edit().putString(KEY_TIMETABLE, timeTableToJson(settings).toString()).apply()
        _timeTable.value = settings
    }

    /**
     * Drops every plan entry (and generated-class mark) for [classIds] (v1.18.0).
     * Completing a class clears its Reminder and Deadline in Study Manager, but
     * the generated plan used to keep the stale entry — the class stayed in the
     * Time Table as if it were still scheduled. The plan mirrors live class
     * data now; regenerating rebuilds it.
     */
    private fun pruneTimeTableEntries(classIds: Set<String>) {
        if (classIds.isEmpty()) return
        val settings = _timeTable.value
        if (settings.entries.none { it.classId in classIds } &&
            settings.generatedClassIds.none { it in classIds }
        ) return
        saveTimeTable(
            settings.copy(
                entries = settings.entries.filterNot { it.classId in classIds },
                generatedClassIds = settings.generatedClassIds.filterNot { it in classIds }
            )
        )
    }

    /** Drops the whole plan (entries + generated-class marks), keeping the settings (v1.18.0). */
    private fun clearTimeTableEntries() {
        val settings = _timeTable.value
        if (settings.entries.isEmpty() && settings.generatedClassIds.isEmpty()) return
        saveTimeTable(settings.copy(entries = emptyList(), generatedClassIds = emptyList()))
    }

    private fun timeTableToJson(s: TimeTableSettings): JSONObject = JSONObject().apply {
        put("windowStart", s.windowStartMinutes)
        put("windowEnd", s.windowEndMinutes)
        put("days", s.days)
        val ss = JSONObject()
        for ((id, v) in s.subjectSettings) {
            ss.put(id, JSONObject().apply {
                put("duration", v.durationMinutes)
                put("rest", v.restMinutes)
                put("sessions", v.sessionsPerDay)
            })
        }
        put("subjectSettings", ss)
        val entriesArr = JSONArray()
        for (e in s.entries) {
            entriesArr.put(JSONObject().apply {
                put("day", e.day)
                put("dateMillis", e.dateMillis)
                put("courseId", e.courseId)
                put("subjectId", e.subjectId)
                put("subjectName", e.subjectName)
                put("topicId", e.topicId)
                put("classId", e.classId)
                put("className", e.className)
                put("startMillis", e.startMillis)
                put("endMillis", e.endMillis)
                put("isFree", e.isFree)
            })
        }
        put("entries", entriesArr)
        val idsArr = JSONArray()
        for (id in s.generatedClassIds) idsArr.put(id)
        put("generatedClassIds", idsArr)
    }

    private fun loadTimeTable(): TimeTableSettings {
        val raw = safeString(KEY_TIMETABLE, null) ?: return TimeTableSettings()
        return try {
            val obj = JSONObject(raw)
            val ssObj = obj.optJSONObject("subjectSettings")
            val subjectSettings = mutableMapOf<String, SubjectPlanSettings>()
            if (ssObj != null) {
                val keys = ssObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = ssObj.optJSONObject(k) ?: continue
                    subjectSettings[k] = SubjectPlanSettings(
                        durationMinutes = v.optInt("duration", 45),
                        restMinutes = v.optInt("rest", 10),
                        sessionsPerDay = v.optInt("sessions", 1)
                    )
                }
            }
            val entriesArr = obj.optJSONArray("entries") ?: JSONArray()
            val entries = mutableListOf<TimeTableEntry>()
            for (i in 0 until entriesArr.length()) {
                val e = entriesArr.getJSONObject(i)
                entries.add(
                    TimeTableEntry(
                        day = e.optInt("day", 0),
                        dateMillis = e.optLong("dateMillis", 0L),
                        courseId = e.optString("courseId", ""),
                        subjectId = e.optString("subjectId", ""),
                        subjectName = e.optString("subjectName", ""),
                        topicId = e.optString("topicId", ""),
                        classId = e.optString("classId", ""),
                        className = e.optString("className", ""),
                        startMillis = e.optLong("startMillis", 0L),
                        endMillis = e.optLong("endMillis", 0L),
                        isFree = e.optBoolean("isFree", false)
                    )
                )
            }
            val idsArr = obj.optJSONArray("generatedClassIds") ?: JSONArray()
            val ids = mutableListOf<String>()
            for (i in 0 until idsArr.length()) ids.add(idsArr.getString(i))
            TimeTableSettings(
                windowStartMinutes = obj.optInt("windowStart", 9 * 60),
                windowEndMinutes = obj.optInt("windowEnd", 21 * 60),
                days = obj.optInt("days", 7),
                subjectSettings = subjectSettings,
                entries = entries,
                generatedClassIds = ids
            )
        } catch (_: Exception) {
            TimeTableSettings()
        }
    }

    // ---------------------------------------------------------------------
    // Study Popups (MCQ + flashcard banks and their schedule)
    // ---------------------------------------------------------------------

    fun saveFlashcardBank(list: List<FlashcardItem>) {
        val arr = JSONArray()
        for (c in list) {
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("front", c.front)
                put("back", c.back)
                put("locked", c.locked)
                put("repeatStage", c.repeatStage)
                c.nextDueMillis?.let { put("nextDueMillis", it) }
                put("deck", c.deck)
                c.masteredAtMillis?.let { put("masteredAtMillis", it) }
            })
        }
        prefs.edit().putString(KEY_FLASHCARD_BANK, arr.toString()).apply()
        _flashcardBank.value = list
    }

    fun savePopupSettings(s: StudyPopupSettings) {
        prefs.edit().putString(KEY_POPUP_SETTINGS, JSONObject().apply {
            put("enabled", s.enabled)
            put("start", s.startMinutes)
            put("stop", s.stopMinutes)
            put("interval", s.intervalMinutes)
            put("delivery", s.delivery)
            val decks = JSONArray(); s.disabledDecks.forEach { decks.put(it) }
            put("disabledDecks", decks)
        }.toString()).apply()
        _popupSettings.value = s
    }

    fun updateCard(card: FlashcardItem) {
        saveFlashcardBank(_flashcardBank.value.map { if (it.id == card.id) card else it })
    }

    fun deleteCard(id: String) {
        saveFlashcardBank(_flashcardBank.value.filterNot { it.id == id })
    }

    private fun loadFlashcardBank(): List<FlashcardItem> {
        val raw = safeString(KEY_FLASHCARD_BANK, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<FlashcardItem>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    FlashcardItem(
                        id = o.optString("id", java.util.UUID.randomUUID().toString()),
                        front = o.optString("front", ""),
                        back = o.optString("back", ""),
                        locked = o.optBoolean("locked", false),
                        repeatStage = o.optInt("repeatStage", 0),
                        nextDueMillis = if (o.has("nextDueMillis")) o.optLong("nextDueMillis") else null,
                        deck = o.optString("deck", ""),
                        masteredAtMillis = if (o.has("masteredAtMillis")) o.optLong("masteredAtMillis") else null
                    )
                )
            }
            list
        } catch (_: Exception) { emptyList() }
    }

    private fun loadPopupSettings(): StudyPopupSettings {
        val raw = safeString(KEY_POPUP_SETTINGS, null) ?: return StudyPopupSettings()
        return try {
            val o = JSONObject(raw)
            val decksArr = o.optJSONArray("disabledDecks") ?: JSONArray()
            val decks = mutableListOf<String>()
            for (i in 0 until decksArr.length()) decks.add(decksArr.getString(i))
            StudyPopupSettings(
                enabled = o.optBoolean("enabled", false),
                startMinutes = o.optInt("start", 9 * 60),
                stopMinutes = o.optInt("stop", 21 * 60),
                intervalMinutes = o.optInt("interval", 10),
                disabledDecks = decks,
                delivery = if (o.optString("delivery") == StudyPopupSettings.DELIVERY_OVERLAY) {
                    StudyPopupSettings.DELIVERY_OVERLAY
                } else {
                    StudyPopupSettings.DELIVERY_NOTIFICATION
                }
            )
        } catch (_: Exception) { StudyPopupSettings() }
    }

    // ---------------------------------------------------------------------
    // Undo / restore (backs the delete-undo snackbar)
    // ---------------------------------------------------------------------

    fun restoreTask(task: TaskItem, index: Int) {
        val list = _tasks.value.toMutableList()
        list.add(index.coerceIn(0, list.size), task)
        saveTasks(list)
    }

    fun restoreAlert(alert: AlertItem, index: Int) {
        val list = _alerts.value.toMutableList()
        list.add(index.coerceIn(0, list.size), alert)
        saveAlerts(list)
    }

    fun restoreCard(card: FlashcardItem, index: Int) {
        val list = _flashcardBank.value.toMutableList()
        list.add(index.coerceIn(0, list.size), card)
        saveFlashcardBank(list)
    }

    fun restoreStudyCourse(course: StudyCourse, index: Int) {
        val list = _studyCourses.value.toMutableList()
        list.add(index.coerceIn(0, list.size), course)
        saveStudyCourses(list)
    }

    fun restoreStudySubject(courseId: String, subject: StudySubject, index: Int) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id == courseId) {
                val subjects = course.subjects.toMutableList()
                subjects.add(index.coerceIn(0, subjects.size), subject)
                course.copy(subjects = subjects)
            } else course
        })
    }

    fun restoreStudyTopic(courseId: String, subjectId: String, topic: StudyTopic, index: Int) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else {
                    val topics = subject.topics.toMutableList()
                    topics.add(index.coerceIn(0, topics.size), topic)
                    subject.copy(topics = topics)
                }
            })
        })
    }

    fun restoreStudyClass(courseId: String, subjectId: String, topicId: String, clazz: StudyClass, index: Int) {
        saveStudyCourses(_studyCourses.value.map { course ->
            if (course.id != courseId) course else course.copy(subjects = course.subjects.map { subject ->
                if (subject.id != subjectId) subject else subject.copy(topics = subject.topics.map { topic ->
                    if (topic.id != topicId) topic else {
                        val classes = topic.classes.toMutableList()
                        classes.add(index.coerceIn(0, classes.size), clazz)
                        topic.copy(classes = classes)
                    }
                })
            })
        })
    }

    // ---------------------------------------------------------------------
    // Backup & Restore (whole-app export / import)
    // ---------------------------------------------------------------------

    /** Metadata shown before a whole-backup restore is confirmed. */
    data class BackupInfo(
        val formatVersion: Int?,
        val exportedAtMillis: Long?
    )

    private enum class BackupPrefType { BOOLEAN, INT, LONG, FLOAT, STRING, STRING_SET }

    private data class ValidatedBackup(
        val info: BackupInfo,
        val values: Map<String, Any>
    )

    /**
     * Serialises stored preferences for a whole-app backup.
     *
     * Secret material (vault/App Lock PIN hashes and any legacy plaintext
     * vault PIN) is deliberately excluded. A restore preserves the current
     * device's secrets instead of importing secrets from a file.
     */
    fun exportAllData(): String {
        val data = JSONObject()
        for ((key, value) in prefs.all) {
            if (key in SECRET_KEYS) continue
            when (value) {
                is Boolean, is Int, is Long, is Float, is String -> data.put(key, value)
                is Set<*> -> {
                    val array = JSONArray()
                    value.filterIsInstance<String>().forEach { array.put(it) }
                    data.put(key, array)
                }
                else -> Unit
            }
        }
        val root = JSONObject()
        root.put("app", "SP Launcher")
        root.put("formatVersion", 3)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("prefs", data)
        return root.toString(2)
    }

    /** Validates a backup and returns its metadata, without changing anything. */
    fun inspectBackup(json: String): BackupInfo? = validateBackup(json)?.info

    private fun validateBackup(json: String): ValidatedBackup? {
        return try {
            val root = JSONObject(json)
            if (root.has("app")) {
                val app = root.opt("app")
                if (app !is String || app != "SP Launcher") return null
            }
            val formatVersion: Int? = if (root.has("formatVersion")) {
                val raw = root.opt("formatVersion")
                val parsed = integralNumber(raw) ?: return null
                if (parsed !in 1L..3L) return null
                parsed.toInt()
            } else {
                null
            }
            val exportedAt: Long? = if (root.has("exportedAt")) {
                integralNumber(root.opt("exportedAt"))?.takeIf { it > 0L }
            } else {
                null
            }
            val data = root.optJSONObject("prefs") ?: return null
            val values = linkedMapOf<String, Any>()
            var recognizedRestoreKeys = 0
            val keys = data.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val raw = data.opt(key)
                if (raw == null || raw == JSONObject.NULL) return null

                // Secrets and device state are never taken from a backup.
                // Removed/legacy keys are recognized for compatibility but
                // are not restored; migrations handle any live conversion.
                if (key in SECRET_KEYS || key in DEVICE_STATE_KEYS ||
                    key in REMOVED_FEATURE_KEYS || key == LEGACY_NOW_NEXT_KEY ||
                    key == KEY_THEME || key == KEY_AUTO_THEME || key == KEY_AUTO_THEME_LAST
                ) {
                    val expected = backupPrefType(key)
                    if (expected != null && !isValidBackupValue(key, raw, expected)) return null
                    continue
                }

                val expected = backupPrefType(key) ?: continue // unknown future key: ignore safely
                if (!isValidBackupValue(key, raw, expected)) return null
                values[key] = convertBackupValue(raw, expected)
                recognizedRestoreKeys++
            }
            if (recognizedRestoreKeys == 0) return null
            ValidatedBackup(BackupInfo(formatVersion, exportedAt), values)
        } catch (_: Exception) {
            null
        }
    }

    private fun integralNumber(raw: Any?): Long? = when (raw) {
        is Int -> raw.toLong()
        is Long -> raw
        is Double -> if (raw.isFinite() && raw % 1.0 == 0.0 &&
            raw >= Long.MIN_VALUE.toDouble() && raw <= Long.MAX_VALUE.toDouble()
        ) raw.toLong() else null
        else -> null
    }

    private fun isValidBackupValue(key: String, raw: Any, type: BackupPrefType): Boolean =
        when (type) {
            BackupPrefType.BOOLEAN -> raw is Boolean
            BackupPrefType.INT -> integralNumber(raw)?.let {
                it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()
            } == true
            BackupPrefType.LONG -> integralNumber(raw) != null
            BackupPrefType.FLOAT -> when (raw) {
                is Int, is Long -> true
                is Double -> raw.isFinite()
                else -> false
            }
            BackupPrefType.STRING -> raw is String && isValidJsonStringPref(key, raw)
            BackupPrefType.STRING_SET -> raw is JSONArray &&
                (0 until raw.length()).all { raw.opt(it) is String }
        }

    private fun convertBackupValue(raw: Any, type: BackupPrefType): Any = when (type) {
        BackupPrefType.BOOLEAN -> raw as Boolean
        BackupPrefType.INT -> integralNumber(raw)!!.toInt()
        BackupPrefType.LONG -> integralNumber(raw)!!
        BackupPrefType.FLOAT -> when (raw) {
            is Int -> raw.toFloat()
            is Long -> raw.toFloat()
            else -> (raw as Double).toFloat()
        }
        BackupPrefType.STRING -> raw as String
        BackupPrefType.STRING_SET -> {
            val array = raw as JSONArray
            (0 until array.length()).map { array.getString(it) }.toSet()
        }
    }

    private fun isValidJsonStringPref(key: String, value: String): Boolean {
        if (value.isBlank()) return true
        return try {
            when (key) {
                in JSON_ARRAY_STRING_KEYS -> JSONArray(value)
                in JSON_OBJECT_STRING_KEYS -> JSONObject(value)
                else -> return true
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun backupPrefType(key: String): BackupPrefType? {
        if (key.startsWith("alert_last_")) return BackupPrefType.LONG
        return when (key) {
            in BOOLEAN_BACKUP_KEYS -> BackupPrefType.BOOLEAN
            in INT_BACKUP_KEYS -> BackupPrefType.INT
            in LONG_BACKUP_KEYS -> BackupPrefType.LONG
            in STRING_SET_BACKUP_KEYS -> BackupPrefType.STRING_SET
            in STRING_BACKUP_KEYS -> BackupPrefType.STRING
            else -> null
        }
    }

    private fun snapshotPrefs(): Map<String, Any?> = prefs.all.mapValues { (_, value) ->
        if (value is Set<*>) value.filterIsInstance<String>().toSet() else value
    }

    private fun writePrefsSnapshot(snapshot: Map<String, Any?>): Boolean {
        val editor = prefs.edit().clear()
        for ((key, value) in snapshot) {
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Int -> editor.putInt(key, value)
                is Long -> editor.putLong(key, value)
                is Float -> editor.putFloat(key, value)
                is String -> editor.putString(key, value)
                is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                else -> Unit
            }
        }
        return editor.commit()
    }

    /**
     * Restores a backup produced by [exportAllData].
     *
     * The file is fully validated before anything is cleared. Current
     * device state and PIN secrets are preserved. If migration/reload
     * fails after applying, the pre-restore snapshot is written back.
     */
    fun importAllData(json: String): Boolean {
        val validated = validateBackup(json) ?: return false
        val snapshot = snapshotPrefs()
        val preserved = (DEVICE_STATE_KEYS + SECRET_KEYS).mapNotNull { key ->
            if (prefs.contains(key)) key to prefs.all[key] else null
        }.toMap()

        return try {
            val editor = prefs.edit().clear()
            for ((key, value) in validated.values) {
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is String -> editor.putString(key, value)
                    is Set<*> -> editor.putStringSet(
                        key,
                        value.filterIsInstance<String>().toSet()
                    )
                    else -> Unit
                }
            }
            for ((key, value) in preserved) {
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is String -> editor.putString(key, value)
                    is Set<*> -> editor.putStringSet(
                        key,
                        value.filterIsInstance<String>().toSet()
                    )
                    else -> Unit
                }
            }
            if (!editor.commit()) throw IllegalStateException("Restore commit failed")

            applyMigrationV129(force = true)
            applyMigrationV133(force = true)
            applyMigrationV134(force = true)
            applyMigrationV1342(force = true)
            applyMigrationV137(force = true)
            applyMigrationV138(force = true)
            migrateVaultPinIfNeeded()
            reloadAll()
            true
        } catch (_: Exception) {
            try {
                writePrefsSnapshot(snapshot)
                reloadAll()
            } catch (_: Exception) {
                // Defensive reads in reloadAll should prevent a crash loop;
                // the snapshot write above is the rollback attempt.
            }
            false
        }
    }

    /** Re-reads every preference into its StateFlow after a bulk import. */
    private fun reloadAll() {
        _isNightMode.value = safeBoolean(KEY_NIGHT_MODE, false)
        _autoNightMode.value = safeBoolean(KEY_AUTO_NIGHT, false)
        _nightStartMinutes.value = safeInt(KEY_NIGHT_START, 19 * 60)
        _nightEndMinutes.value = safeInt(KEY_NIGHT_END, 7 * 60)
        _hiddenApps.value = safeStringSet(KEY_HIDDEN_APPS, emptySet()) ?: emptySet()
        _vaultPinHash.value = safeString(KEY_VAULT_PIN_HASH, "") ?: ""
        _appLockPinHash.value = safeString(KEY_APP_LOCK_PIN_HASH, "") ?: ""
        _lockedApps.value = safeStringSet(KEY_LOCKED_APPS, emptySet()) ?: emptySet()
        // v1.36.0: locked Launcher apps, custom tabs and Low Battery Mode
        // all travel in a backup like every other preference.
        _lockedLauncherApps.value =
            safeStringSet(KEY_LOCKED_LAUNCHER_APPS, emptySet()) ?: emptySet()
        _customTabs.value = loadCustomTabs()
        _customTabAssignments.value = loadCustomTabAssignments()
        _lowBatteryBatteryTrigger.value =
            safeBoolean(KEY_LOW_BATTERY_BATTERY_TRIGGER, true)
        _lowBatteryTimerTrigger.value =
            safeBoolean(KEY_LOW_BATTERY_TIMER_TRIGGER, true)
        _systemAlertsEnabled.value = safeBoolean(KEY_SYSTEM_ALERTS, true)
        _systemWidgets.value = safeString(KEY_SYSTEM_WIDGETS, "[]") ?: "[]"
        _lowBatteryPercent.value = safeInt(KEY_LOW_BATTERY_PERCENT, 30)
        _lowBatteryStartMinutes.value = safeInt(KEY_LOW_BATTERY_START, 22 * 60)
        _lowBatteryEndMinutes.value = safeInt(KEY_LOW_BATTERY_END, 5 * 60)
        _lowBatteryActive.value = safeBoolean(KEY_LOW_BATTERY_ACTIVE, false)
        _lowBatteryManual.value = safeBoolean(KEY_LOW_BATTERY_MANUAL, false)
        _lowBatteryManualOff.value = safeBoolean(KEY_LOW_BATTERY_MANUAL_OFF, false)
        _diwaliAnimations.value = safeBoolean(KEY_ANIMATIONS_DIWALI, false)
        _autoBackupEnabled.value = safeBoolean(KEY_AUTO_BACKUP, false)
        _backupFolderUri.value = safeString(KEY_BACKUP_URI, null)
        _lastBackupMillis.value = safeLong(KEY_LAST_BACKUP, 0L)
        _favorites.value = loadFavorites()
        _favoritesSeeded.value = safeBoolean(KEY_FAVORITES_SEEDED, _favorites.value.isNotEmpty())
        _favoritesRows.value = loadFavoritesRows()
        _groups.value = loadGroups()
        _showTime.value = safeBoolean(KEY_SHOW_TIME, true)
        _searchContacts.value = safeBoolean(KEY_SEARCH_CONTACTS, true)
        _searchFiles.value = safeBoolean(KEY_SEARCH_FILES, true)
        _searchCalc.value = safeBoolean(KEY_SEARCH_CALC, true)
        _searchWeb.value = safeBoolean(KEY_SEARCH_WEB, true)
        _searchVoice.value = safeBoolean(KEY_SEARCH_VOICE, true)
        _searchHomeBar.value = safeBoolean(KEY_SEARCH_HOME_BAR, true)
        _showDate.value = safeBoolean(KEY_SHOW_DATE, true)
        _dateOpensSystem.value = safeBoolean(KEY_DATE_OPENS_SYSTEM, false)
        _showAlerts.value = safeBoolean(KEY_SHOW_ALERTS, true)
        _showTasks.value = safeBoolean(KEY_SHOW_TASKS, true)
        _showStudyDue.value = safeBoolean(KEY_SHOW_STUDY_DUE, true)
        _showGoalsWidget.value = safeBoolean(KEY_SHOW_GOALS, true)
        _lastShownVersionCode.value = safeInt(KEY_LAST_SHOWN_VERSION, 0)
        _goals.value = loadGoals()
        _clearedCalendarEvents.value =
            safeStringSet(KEY_CLEARED_CALENDAR, emptySet()) ?: emptySet()
        _alerts.value = loadAlerts()
        _tasks.value = loadTasks()
        // Aaj ka Task (v1.19.4) travels in a backup like everything else.
        _todayPicks.value = loadTodayPicks()
        _todayPickDay.value = safeString(KEY_TODAY_PICK_DAY, "") ?: ""
        _streakCount.value = safeInt(KEY_STREAK_COUNT, 0)
        _streakBest.value = safeInt(KEY_STREAK_BEST, 0)
        _streakLastDay.value = safeString(KEY_STREAK_LAST_DAY, "") ?: ""
        _rewardedTaskIds.value = safeStringSet(KEY_REWARDED_TASKS, emptySet()) ?: emptySet()
        _movieHistory.value = loadMovieHistory()
        _focusTaskId.value = safeString(KEY_FOCUS_TASK, null)
        _focusEndsAtMillis.value = safeLong(KEY_FOCUS_END, 0L)
        _focusMinutes.value = safeInt(KEY_FOCUS_MINUTES, 0)
        // v1.29.0: countdowns and banners are gone — their data migrates
        // to Alerts in applyMigrationV129().
        // v1.33.0: Auto Reply/AI Chats/Notification Texts are gone — their
        // data is purged by applyMigrationV133(), nothing to reload.
        // v1.34.1: CSS wallpapers are gone — their data is purged by
        // applyMigrationV134(), nothing to reload.
        _cleanupNote.value = safeString(KEY_CLEANUP_NOTE, "") ?: ""
        // v1.34.0: the image wallpaper selection travels in a backup too.
        _imageWallpaperSelection.value =
            safeString(KEY_IMAGE_WALLPAPER_SELECTION, "") ?: ""
        // v1.34.1: downloaded website wallpapers + auto wallpaper mode too.
        _downloadedWallpapers.value = loadDownloadedWallpapers()
        _autoWallpaperMode.value = safeString(KEY_AUTO_WALLPAPER_MODE, "off") ?: "off"
        _studyCourses.value = loadStudyCourses()
        _timeTable.value = loadTimeTable()
        _flashcardBank.value = loadFlashcardBank()
        _popupSettings.value = loadPopupSettings()
        // v1.23.0: widget visibility travels in a backup too.
        // (Bot profiles/memory/logs left in v1.33.0 — nothing to reload.)
        _widgetVisibility.value = loadWidgetVisibility()
        // v1.26.0: launcher aliases are gone (see the note above the
        // widget-visibility flow) — nothing to reload here.
        // v1.25.0: Focus travels too.
        // (AI-made content and notification texts left in v1.33.0.)
        _focusPresets.value = loadFocusPresets()
        _focusSessions.value = loadFocusSessions()
        _activeFocusSession.value = loadActiveFocusSession()
        _hourglassOn.value = safeBoolean(KEY_HOURGLASS_ON, false)
        _hourglassLarge.value = safeBoolean(KEY_HOURGLASS_LARGE, false)
        _hourglassShowTime.value = safeBoolean(KEY_HOURGLASS_SHOW_TIME, true)
        _focusClockStyle.value = safeString(KEY_FOCUS_CLOCK_STYLE, "hourglass") ?: "hourglass"
        _hero2027Applied.value = safeBoolean(KEY_HERO_2027_APPLIED, false)
        _greeting2027Shown.value = safeBoolean(KEY_GREETING_2027_SHOWN, false)
        _cyber2027Notified.value = safeBoolean(KEY_CYBER_2027_NOTIFIED, false)
        // v1.28.0: the native Recharge / Expense data travels in a backup too.
        // (Smart App Suggestion left in v1.29.0 — nothing to reload.)
        _rechargeMembers.value = loadRechargeMembers()
        _expenseState.value = loadExpenseState()
    }

    companion object {
        /**
         * The single LauncherPreferences for this process (v1.32.0).
         * Before this, every caller built its own copy — the UI's
         * [LauncherViewModel] and every receiver/scheduler — each with its
         * own in-memory StateFlows (_alerts, _tasks, ...). A write through
         * one copy never updated another copy's flows (no
         * SharedPreferences listener anywhere, and reloadAll() only runs
         * after a backup import) — so a change saved outside the UI never
         * appeared immediately. Now everyone shares one instance, so a
         * write updates the same flow objects the screens collect with
         * collectAsState — changes appear instantly, no restart needed.
         * (v1.33.0: the Auto Reply bot that first exposed this bug is gone.)
         */
        @Volatile
        private var INSTANCE: LauncherPreferences? = null

        fun getInstance(context: Context): LauncherPreferences {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LauncherPreferences(context.applicationContext).also { INSTANCE = it }
            }
        }

        private const val KEY_NIGHT_MODE = "is_night_mode"
        private const val KEY_AUTO_NIGHT = "auto_night"
        private const val KEY_NIGHT_START = "night_start_minutes"
        private const val KEY_NIGHT_END = "night_end_minutes"
        private const val KEY_HIDDEN_APPS = "hidden_apps"
        private const val KEY_VAULT_PIN = "vault_pin"
        private const val KEY_VAULT_PIN_HASH = "vault_pin_hash_v144"
        private const val DEFAULT_VAULT_PIN = "1234"
        private const val KEY_APP_LOCK_PIN_HASH = "app_lock_pin_hash"
        private const val KEY_LOCKED_APPS = "locked_apps"
        // v1.36.0: App Lock for the Launcher's own apps (locked keys),
        // Custom Tabs in the drawer, and Low Battery Mode (settings,
        // live state and the restore snapshot). All ride in backups via
        // exportAllData, and reloadAll re-reads them after a restore.
        private const val KEY_LOCKED_LAUNCHER_APPS = "locked_launcher_apps_v136"
        private const val KEY_CUSTOM_TABS = "custom_tabs_v136"
        private const val KEY_CUSTOM_TAB_ASSIGNMENTS = "custom_tab_assignments_v136"
        private const val KEY_LOW_BATTERY_AUTO_START = "low_battery_auto_start_v136"
        private const val KEY_LOW_BATTERY_BATTERY_TRIGGER = "low_battery_battery_trigger_v138"
        private const val KEY_LOW_BATTERY_TIMER_TRIGGER = "low_battery_timer_trigger_v138"
        private const val KEY_SYSTEM_ALERTS = "system_alerts_enabled_v138"
        private const val KEY_SYSTEM_WIDGETS = "system_widgets_v138"
        private const val KEY_UPDATE_NOTIFIED = "update_notified_version_v138"
        private const val KEY_LOW_BATTERY_PERCENT = "low_battery_percent_v136"
        private const val KEY_LOW_BATTERY_START = "low_battery_start_minutes_v136"
        private const val KEY_LOW_BATTERY_END = "low_battery_end_minutes_v136"
        private const val KEY_LOW_BATTERY_ACTIVE = "low_battery_active_v136"
        private const val KEY_LOW_BATTERY_MANUAL = "low_battery_manual_v136"
        private const val KEY_LOW_BATTERY_SNAPSHOT = "low_battery_snapshot_v136"
        private const val KEY_LOW_BATTERY_MANUAL_OFF = "low_battery_manual_off_v136"
        private const val KEY_ANIMATIONS_DIWALI = "animations_diwali"
        private const val KEY_DATE_OPENS_SYSTEM = "date_opens_system"
        private const val KEY_AUTO_BACKUP = "auto_backup"
        private const val KEY_BACKUP_URI = "backup_folder_uri"
        private const val KEY_LAST_BACKUP = "last_backup_millis"
        private const val KEY_FAVORITES = "favorite_packages"
        // v1.26.0: favorites bar expanded (2 rows) or collapsed (1 row).
        private const val KEY_FAVORITES_EXPANDED = "favorites_expanded_v126"
        private const val KEY_FAVORITES_ROWS = "favorites_rows_v141"
        private const val KEY_FAVORITES_SEEDED = "favorites_seeded_v144"
        private const val KEY_SHOW_TIME = "show_time"
        private const val KEY_SEARCH_CONTACTS = "search_contacts"
        private const val KEY_SEARCH_FILES = "search_files"
        private const val KEY_SEARCH_CALC = "search_calc"
        private const val KEY_SEARCH_WEB = "search_web"
        private const val KEY_SEARCH_VOICE = "search_voice"
        private const val KEY_SEARCH_HOME_BAR = "search_home_bar"
        private const val KEY_SHOW_DATE = "show_date"
        private const val KEY_SHOW_ALERTS = "show_alerts"
        private const val KEY_SHOW_TASKS = "show_tasks"
        private const val KEY_ALERTS = "alerts_data"
        private const val KEY_TASKS = "tasks_data"
        private const val KEY_STUDY_DATA = "study_manager_data"
        private const val KEY_THEME = "theme_key"
        private const val KEY_SHOW_STUDY_DUE = "show_study_due"
        private const val KEY_SHOW_GOALS = "show_goals_widget"
        private const val KEY_LAST_SHOWN_VERSION = "last_shown_version_code"

        // Aaj ka Task (v1.19.4): today's picks, the streak, the focus timer and
        // the comedy-reward history. Small keys only — the tasks themselves stay
        // in KEY_TASKS, so nothing is stored twice.
        private const val KEY_TODAY_PICKS = "today_picks"
        private const val KEY_TODAY_PICK_DAY = "today_pick_day"
        private const val KEY_STREAK_COUNT = "today_streak_count"
        private const val KEY_STREAK_BEST = "today_streak_best"
        private const val KEY_STREAK_LAST_DAY = "today_streak_last_day"
        private const val KEY_REWARDED_TASKS = "today_rewarded_tasks"
        private const val KEY_MOVIE_HISTORY = "today_movie_history"
        private const val KEY_FOCUS_TASK = "today_focus_task"
        private const val KEY_FOCUS_END = "today_focus_end"
        private const val KEY_FOCUS_MINUTES = "today_focus_minutes"

        // v1.33.0: the AI chat keys are gone with Auto Reply + AI Chats
        // (see REMOVED_FEATURE_KEYS below).
        // v1.33.0: the Auto-Reply Bot keys are gone with the bot
        // (see REMOVED_FEATURE_KEYS below). Home widget visibility stays.
        private const val KEY_WIDGET_VIS = "home_widget_visibility_v123"
        // v1.26.0: KEY_LAUNCHER_ALIASES ("launcher_aliases_v123") deleted
        // with the "Drawer Apps Entries" options in Settings > Widgets.

        // v1.25.0: Focus presets/sessions. (AI-made content and
        // notification texts left in v1.33.0 — see REMOVED_FEATURE_KEYS.)
        private const val KEY_FOCUS_PRESETS = "focus_presets_v125"
        private const val KEY_FOCUS_SESSIONS = "focus_sessions_v125"

        // v1.42.0: persisted live Focus session, hourglass overlay
        // state/settings/position, and the 2027 Special one-time flags.
        private const val KEY_ACTIVE_FOCUS_SESSION = "active_focus_session_v142"
        private const val KEY_HOURGLASS_ON = "hourglass_on_v142"
        private const val KEY_HOURGLASS_LARGE = "hourglass_large_v142"
        private const val KEY_HOURGLASS_SHOW_TIME = "hourglass_show_time_v142"
        private const val KEY_FOCUS_CLOCK_STYLE = "focus_clock_style_v143"
        private const val KEY_HOURGLASS_X = "hourglass_x_v142"
        private const val KEY_HOURGLASS_Y = "hourglass_y_v142"
        private const val KEY_HERO_2027_APPLIED = "hero_2027_applied_v142"
        private const val KEY_GREETING_2027_SHOWN = "greeting_2027_shown_v142"
        private const val KEY_CYBER_2027_NOTIFIED = "cyber_2027_notified_v142"

        /** Keys a backup restore must never overwrite (see importAllData). */
        private val DEVICE_STATE_KEYS = listOf(
            KEY_ACTIVE_FOCUS_SESSION, KEY_HOURGLASS_ON, KEY_HOURGLASS_X,
            KEY_HOURGLASS_Y, KEY_HERO_2027_APPLIED, KEY_GREETING_2027_SHOWN,
            KEY_CYBER_2027_NOTIFIED
        )

        /** Secret material: never exported and never restored from a file. */
        private val SECRET_KEYS = setOf(
            KEY_VAULT_PIN, KEY_VAULT_PIN_HASH, KEY_APP_LOCK_PIN_HASH
        )

        private val BOOLEAN_BACKUP_KEYS = setOf(
            KEY_NIGHT_MODE, KEY_AUTO_NIGHT, KEY_LOW_BATTERY_AUTO_START,
            KEY_LOW_BATTERY_BATTERY_TRIGGER, KEY_LOW_BATTERY_TIMER_TRIGGER,
            KEY_SYSTEM_ALERTS, KEY_LOW_BATTERY_ACTIVE, KEY_LOW_BATTERY_MANUAL,
            KEY_LOW_BATTERY_MANUAL_OFF, KEY_ANIMATIONS_DIWALI,
            KEY_DATE_OPENS_SYSTEM, KEY_AUTO_BACKUP, KEY_FAVORITES_EXPANDED,
            KEY_FAVORITES_SEEDED, KEY_SHOW_TIME, KEY_SEARCH_CONTACTS,
            KEY_SEARCH_FILES, KEY_SEARCH_CALC, KEY_SEARCH_WEB, KEY_SEARCH_VOICE,
            KEY_SEARCH_HOME_BAR, KEY_SHOW_DATE, KEY_SHOW_ALERTS, KEY_SHOW_TASKS,
            KEY_SHOW_STUDY_DUE, KEY_SHOW_GOALS, KEY_HOURGLASS_ON,
            KEY_HOURGLASS_LARGE, KEY_HOURGLASS_SHOW_TIME, KEY_HERO_2027_APPLIED,
            KEY_GREETING_2027_SHOWN, KEY_CYBER_2027_NOTIFIED,
            KEY_MIGRATION_V129, KEY_MIGRATION_V133, KEY_MIGRATION_V134,
            KEY_MIGRATION_V137, KEY_MIGRATION_V138, KEY_MIGRATION_V1342,
            KEY_WEBAPP_MIGRATION_DONE, KEY_WIDGET_DEFAULTS_V128,
            "ai_banner_notify", "suggestions_enabled_v128", "ai_enabled", "ai_memory_migrated_v131",
            LEGACY_NOW_NEXT_KEY
        )

        private val INT_BACKUP_KEYS = setOf(
            KEY_NIGHT_START, KEY_NIGHT_END, KEY_LOW_BATTERY_PERCENT,
            KEY_LOW_BATTERY_START, KEY_LOW_BATTERY_END, KEY_FAVORITES_ROWS,
            KEY_LAST_SHOWN_VERSION, KEY_STREAK_COUNT, KEY_STREAK_BEST,
            KEY_FOCUS_MINUTES, KEY_HOURGLASS_X, KEY_HOURGLASS_Y
        )

        private val LONG_BACKUP_KEYS = setOf(
            KEY_LAST_BACKUP, KEY_FOCUS_END, KEY_AUTO_WALLPAPER_LAST,
            KEY_AUTO_THEME_LAST
        )

        private val STRING_SET_BACKUP_KEYS = setOf(
            KEY_HIDDEN_APPS, KEY_LOCKED_APPS, KEY_LOCKED_LAUNCHER_APPS,
            KEY_CLEARED_CALENDAR, KEY_REWARDED_TASKS
        )

        private val STRING_BACKUP_KEYS = setOf(
            KEY_VAULT_PIN, KEY_VAULT_PIN_HASH, KEY_APP_LOCK_PIN_HASH,
            KEY_CUSTOM_TABS, KEY_CUSTOM_TAB_ASSIGNMENTS, KEY_SYSTEM_WIDGETS,
            KEY_UPDATE_NOTIFIED, KEY_LOW_BATTERY_SNAPSHOT, KEY_BACKUP_URI,
            KEY_FAVORITES, KEY_ALERTS, KEY_TASKS, KEY_STUDY_DATA, KEY_THEME,
            KEY_TODAY_PICKS, KEY_TODAY_PICK_DAY, KEY_STREAK_LAST_DAY,
            KEY_MOVIE_HISTORY, KEY_FOCUS_TASK, KEY_WIDGET_VIS,
            KEY_FOCUS_PRESETS, KEY_FOCUS_SESSIONS, KEY_ACTIVE_FOCUS_SESSION,
            KEY_FOCUS_CLOCK_STYLE, KEY_CLEANUP_NOTE,
            KEY_IMAGE_WALLPAPER_SELECTION, KEY_DOWNLOADED_WALLPAPERS,
            KEY_AUTO_WALLPAPER_MODE, KEY_RECHARGE_MEMBERS, KEY_EXPENSE_STATE,
            KEY_GOALS, KEY_TIMETABLE, KEY_FLASHCARD_BANK, KEY_POPUP_SETTINGS,
            KEY_GROUPS, KEY_AUTO_THEME,
            "countdowns_data", "ai_banners_data", "ai_active_banner_id",
            "ai_home_banner_ids", "suggestion_mode_v127",
            "suggestion_windows_v127", "suggestion_launches_v127",
            "bot_profiles_v123", "bot_states_v123", "bot_memory_v123",
            "bot_logs_v123", "bot_recent_v124", "bot_pending_v129",
            "ai_chat_history", "ai_chat_sessions", "ai_active_session_id",
            "ai_memory", "ai_system_prompt_v131", "ai_api_key", "ai_model",
            "ai_contents_v125", "notification_texts_v125",
            "css_wallpapers_v133", "css_wallpaper_selection_v133"
        )

        private val JSON_ARRAY_STRING_KEYS = setOf(
            KEY_CUSTOM_TABS, KEY_SYSTEM_WIDGETS, KEY_FAVORITES, KEY_ALERTS,
            KEY_TASKS, KEY_STUDY_DATA, KEY_TODAY_PICKS, KEY_MOVIE_HISTORY,
            KEY_FOCUS_PRESETS, KEY_FOCUS_SESSIONS, KEY_DOWNLOADED_WALLPAPERS,
            KEY_RECHARGE_MEMBERS, KEY_GOALS, KEY_FLASHCARD_BANK, KEY_GROUPS,
            "countdowns_data", "ai_banners_data", "ai_home_banner_ids",
            "suggestion_windows_v127", "suggestion_launches_v127",
            "bot_profiles_v123", "bot_memory_v123", "bot_logs_v123",
            "bot_recent_v124", "bot_pending_v129", "ai_chat_history",
            "ai_chat_sessions", "ai_contents_v125", "notification_texts_v125",
            "css_wallpapers_v133"
        )

        private val JSON_OBJECT_STRING_KEYS = setOf(
            KEY_CUSTOM_TAB_ASSIGNMENTS, KEY_LOW_BATTERY_SNAPSHOT,
            KEY_WIDGET_VIS, KEY_ACTIVE_FOCUS_SESSION, KEY_EXPENSE_STATE,
            KEY_TIMETABLE, KEY_POPUP_SETTINGS,
            "bot_states_v123", "ai_memory"
        )

        // v1.28.0: the one-time WebView → native migration flag, the
        // forced-on Date/Time widget defaults, and the native Recharge /
        // Expense data (same JSON shapes the HTML apps stored in WebView
        // localStorage).
        // v1.29.0: Banners/Countdowns → Alerts, Smart Suggestion removal
        // and the "sms" bot purge (see applyMigrationV129).
        private const val KEY_MIGRATION_V129 = "migration_applied_v129"
        // v1.33.0: Auto Reply/AI Chats + Notification Texts removal guard
        // and the cleanup note.
        private const val KEY_MIGRATION_V133 = "migration_applied_v133"
        private const val KEY_CLEANUP_NOTE = "cleanup_note_v133"
        // v1.34.1: CSS wallpapers removal guard (see applyMigrationV134).
        // The CSS keys themselves are gone — they live only in
        // REMOVED_FEATURE_KEYS below, as raw strings.
        private const val KEY_MIGRATION_V134 = "migration_applied_v134"
        // v1.37.0: fixed themes removal guard (see applyMigrationV137).
        private const val KEY_MIGRATION_V137 = "migration_applied_v137"
        private const val KEY_MIGRATION_V138 = "migration_applied_v138"
        // v1.34.2: bundled pre-set wallpapers removal guard (see
        // applyMigrationV1342) — a stored "preset:<id>" selection is
        // cleared to None on upgrade.
        private const val KEY_MIGRATION_V1342 = "migration_applied_v1342"
        // v1.34.0: the image wallpaper selection — "" = none,
        // "downloaded:<filename>" = a website wallpaper saved in the
        // launcher, "gallery:<uri>" = a gallery picture (see
        // ImageWallpapers.kt). Rides in a backup like every
        // other preference; a gallery URI may not survive a restore if
        // the photo or its permission is gone — then no image shows
        // (never a broken picture).
        private const val KEY_IMAGE_WALLPAPER_SELECTION = "image_wallpaper_selection_v134"

        // v1.34.1: website wallpapers downloaded into the launcher — a JSON
        // array of file names under filesDir/wallpapers/ (see
        // DownloadedWallpapers). Selection strings for them look like
        // "downloaded:<filename>" (see ImageWallpapers).
        private const val KEY_DOWNLOADED_WALLPAPERS = "downloaded_wallpapers_v1341"

        // v1.34.1: auto wallpaper change — mode ("off" / "hour" / "day",
        // default "off") and when it last stepped (epoch millis).
        private const val KEY_AUTO_WALLPAPER_MODE = "auto_wallpaper_mode"
        private const val KEY_AUTO_WALLPAPER_LAST = "auto_wallpaper_last_change"

        /** Keys of features removed in v1.29.0–v1.34.1: never restored from a
         * backup, purged by applyMigrationV133 / applyMigrationV134 on
         * upgrade. Live-feature keys are never in this list. */
        private val REMOVED_FEATURE_KEYS = listOf(
            // v1.29.0: Banners, Countdowns, Smart Suggestion, WebApp leftovers.
            "countdowns_data", "ai_banners_data", "ai_active_banner_id",
            "ai_home_banner_ids", "ai_banner_notify",
            "suggestion_mode_v127", "suggestion_windows_v127",
            "suggestion_launches_v127", "suggestions_enabled_v128",
            // v1.33.0: Auto Reply + AI Chats — bot data, AI key/model/prompt,
            // chat history/sessions, AI-made content, old ai_memory.
            "bot_profiles_v123", "bot_states_v123", "bot_memory_v123",
            "bot_logs_v123", "bot_recent_v124", "bot_pending_v129",
            "ai_chat_history", "ai_chat_sessions", "ai_active_session_id",
            "ai_memory", "ai_memory_migrated_v131", "ai_system_prompt_v131",
            "ai_enabled", "ai_api_key", "ai_model", "ai_contents_v125",
            // v1.33.0: Notification Texts.
            "notification_texts_v125",
            // v1.34.1: CSS wallpapers (store + selection).
            "css_wallpapers_v133", "css_wallpaper_selection_v133"
        )
        private const val KEY_WEBAPP_MIGRATION_DONE = "webapp_migration_done_v128"
        private const val KEY_WIDGET_DEFAULTS_V128 = "widget_defaults_applied_v128"
        private const val KEY_RECHARGE_MEMBERS = "recharge_members_v128"
        private const val KEY_EXPENSE_STATE = "expense_state_v128"

        /** Focus session cap (v1.25.0): only the newest sessions are kept. */
        const val MAX_FOCUS_SESSIONS = 500

        /** A day holds at most three picks — enough to be doable, few enough to finish. */
        const val MAX_TODAY_PICKS = 3

        // Removed with the Now/Next strip in v1.18.0: the key is only ever
        // removed now (init + backup import), never read as a setting.
        private const val LEGACY_NOW_NEXT_KEY = "show_now_next_class"

        /**
         * Keys only user action writes (v1.18.0, for [LauncherPreferences.hasPreExistingData]).
         * The favourites seed and the auto-theme marker are written at startup,
         * so they are deliberately not here — they cannot tell a fresh install
         * from an update.
         */
        private val PRE_EXISTING_DATA_KEYS = listOf(
            KEY_STUDY_DATA, KEY_ALERTS, KEY_TASKS, KEY_GOALS, KEY_GROUPS,
            KEY_TIMETABLE, KEY_FLASHCARD_BANK, KEY_POPUP_SETTINGS,
            KEY_HIDDEN_APPS, KEY_LOCKED_APPS, KEY_APP_LOCK_PIN_HASH, KEY_VAULT_PIN,
            KEY_THEME, KEY_CLEARED_CALENDAR, KEY_AUTO_BACKUP, KEY_BACKUP_URI,
            KEY_LAST_BACKUP, KEY_NIGHT_MODE, KEY_AUTO_NIGHT, KEY_NIGHT_START,
            KEY_NIGHT_END, KEY_ANIMATIONS_DIWALI, KEY_DATE_OPENS_SYSTEM,
            KEY_SHOW_TIME, KEY_SEARCH_CONTACTS, KEY_SEARCH_FILES, KEY_SEARCH_CALC,
            KEY_SEARCH_WEB, KEY_SEARCH_VOICE, KEY_SEARCH_HOME_BAR, KEY_SHOW_DATE,
            KEY_SHOW_ALERTS, KEY_SHOW_TASKS, KEY_SHOW_STUDY_DUE, KEY_SHOW_GOALS,
            KEY_AUTO_THEME, KEY_AUTO_WALLPAPER_MODE
        )
        private const val KEY_GOALS = "goals_data"
        private const val KEY_CLEARED_CALENDAR = "cleared_calendar_events"
        private const val KEY_TIMETABLE = "timetable_settings"
        private const val KEY_FLASHCARD_BANK = "flashcard_bank"
        private const val KEY_POPUP_SETTINGS = "study_popup_settings"
        private const val KEY_GROUPS = "app_groups"
        private const val KEY_AUTO_THEME = "auto_theme_mode"
        private const val KEY_AUTO_THEME_LAST = "auto_theme_last_change"
    }
}
