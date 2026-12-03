package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AlertItem
import com.example.data.model.AiAttachment
import com.example.data.model.AiBanner
import com.example.data.model.AiBannerColors
import com.example.data.model.AiChatSession
import com.example.data.model.AiAutoShare
import com.example.data.model.AiMemoryItem
import com.example.data.model.BotChannel
import com.example.data.model.BotContactState
import com.example.data.model.BotKeys
import com.example.data.model.BotLogEntry
import com.example.data.model.BotMemoryItem
import com.example.data.model.BotProfile
import com.example.data.model.AiContentBlock
import com.example.data.model.AiContentItem
import com.example.data.model.AiMessage
import com.example.data.model.NotificationTextSet
import com.example.data.model.SuggestionMode
import com.example.data.model.SuggestionLaunchCount
import com.example.data.model.ManualSuggestionWindow
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSession
import com.example.data.model.AppGroup
import com.example.data.model.CountdownItem
import com.example.data.model.ExpenseState
import com.example.data.model.ExpenseTx
import com.example.data.model.ExpenseWallet
import com.example.data.model.ExpenseTag
import com.example.data.model.ExpenseGullak
import com.example.data.model.GullakEntry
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
import com.example.util.DailyFocus
import com.example.data.model.GoalType
import com.example.data.model.TaskPriority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class LauncherPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("focus_launcher_prefs", Context.MODE_PRIVATE)

    init {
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
    }

    /**
     * v1.28.0 one-time migration: Date/Time widgets are always visible now
     * (their toggles left with Settings > Widgets), so force them on once.
     * The "Date opens" choice is untouched — it still decides what a tap
     * on the Date widget opens.
     */
    private fun applyWidgetDefaultsV128() {
        if (prefs.getBoolean(KEY_WIDGET_DEFAULTS_V128, false)) return
        prefs.edit()
            .putBoolean(KEY_SHOW_TIME, true)
            .putBoolean(KEY_SHOW_DATE, true)
            .putBoolean(KEY_WIDGET_DEFAULTS_V128, true)
            .apply()
        // The showTime/showDate flows initialise from prefs after this init
        // block, so they pick the forced-on values up on their own.
    }

    /**
     * Starts a fresh day of picks when the stored day is not today, and drops a
     * focus timer whose end time has passed. Called from [init], so it runs before
     * any StateFlow reads its first value — every entry point (the app, a reminder
     * receiver, a reboot) gets today's state, not yesterday's.
     */
    private fun rollOverTodayIfNeeded() {
        val today = DailyFocus.dayKey(System.currentTimeMillis())
        val storedDay = prefs.getString(KEY_TODAY_PICK_DAY, "") ?: ""
        if (storedDay != today) {
            prefs.edit()
                .putString(KEY_TODAY_PICK_DAY, today)
                .putString(KEY_TODAY_PICKS, "[]")
                .putStringSet(KEY_REWARDED_TASKS, emptySet())
                .apply()
        }
        val focusEnd = prefs.getLong(KEY_FOCUS_END, 0L)
        if (focusEnd > 0L && focusEnd <= System.currentTimeMillis()) {
            prefs.edit()
                .remove(KEY_FOCUS_TASK)
                .putLong(KEY_FOCUS_END, 0L)
                .putInt(KEY_FOCUS_MINUTES, 0)
                .apply()
        }
    }

    private val _isNightMode = MutableStateFlow(prefs.getBoolean(KEY_NIGHT_MODE, false))
    val isNightMode: StateFlow<Boolean> = _isNightMode.asStateFlow()

    // Auto night mode: go dark between the window's start and end times.
    private val _autoNightMode = MutableStateFlow(prefs.getBoolean(KEY_AUTO_NIGHT, false))
    val autoNightMode: StateFlow<Boolean> = _autoNightMode.asStateFlow()

    private val _nightStartMinutes = MutableStateFlow(prefs.getInt(KEY_NIGHT_START, 19 * 60))
    val nightStartMinutes: StateFlow<Int> = _nightStartMinutes.asStateFlow()

    private val _nightEndMinutes = MutableStateFlow(prefs.getInt(KEY_NIGHT_END, 7 * 60))
    val nightEndMinutes: StateFlow<Int> = _nightEndMinutes.asStateFlow()

    // Hidden apps (kept out of the drawer) and the vault PIN (entered as a time).
    private val _hiddenApps = MutableStateFlow(prefs.getStringSet(KEY_HIDDEN_APPS, emptySet()) ?: emptySet())
    val hiddenApps: StateFlow<Set<String>> = _hiddenApps.asStateFlow()

    private val _vaultPin = MutableStateFlow(prefs.getString(KEY_VAULT_PIN, "1234") ?: "1234")
    val vaultPin: StateFlow<String> = _vaultPin.asStateFlow()

    // App Lock (v1.14.0): one PIN for the whole launcher, stored only as its SHA-256 hash
    // (see util/AppLock), plus the set of locked package names. The plaintext PIN is
    // never stored anywhere. Backup exports every pref, so the hash travels with the
    // user's own backup file — the same trust the plaintext vault PIN already has there.
    private val _appLockPinHash = MutableStateFlow(prefs.getString(KEY_APP_LOCK_PIN_HASH, "") ?: "")
    val appLockPinHash: StateFlow<String> = _appLockPinHash.asStateFlow()

    private val _lockedApps = MutableStateFlow(prefs.getStringSet(KEY_LOCKED_APPS, emptySet()) ?: emptySet())
    val lockedApps: StateFlow<Set<String>> = _lockedApps.asStateFlow()

    // Theme animations (v1.14.0): lighter Diwali effects, OFF by default.
    // They show only while the Rainbow theme is active, on the Home screen only.
    // (The Winter effects left with the Winter theme in v1.15.0.)
    private val _diwaliAnimations = MutableStateFlow(prefs.getBoolean(KEY_ANIMATIONS_DIWALI, false))
    val diwaliAnimations: StateFlow<Boolean> = _diwaliAnimations.asStateFlow()

    // Auto-backup (a daily JSON written into a folder the user picks, via SAF).
    private val _autoBackupEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_BACKUP, false))
    val autoBackupEnabled: StateFlow<Boolean> = _autoBackupEnabled.asStateFlow()

    private val _backupFolderUri = MutableStateFlow(prefs.getString(KEY_BACKUP_URI, null))
    val backupFolderUri: StateFlow<String?> = _backupFolderUri.asStateFlow()

    private val _lastBackupMillis = MutableStateFlow(prefs.getLong(KEY_LAST_BACKUP, 0L))
    val lastBackupMillis: StateFlow<Long> = _lastBackupMillis.asStateFlow()

    // Selected colour theme key (see LauncherTheme): default / pink / green / saffron /
    // seattle / ocean / lavender / diwali (Rainbow). A saved "winter" key still resolves
    // to Ocean (see LauncherTheme.fromKey) — Winter was merged into Ocean in v1.15.0.
    private val _themeKey = MutableStateFlow(prefs.getString(KEY_THEME, "default") ?: "default")
    val themeKey: StateFlow<String> = _themeKey.asStateFlow()

    // Favourites bar slots: a package name for an app, a Launcher app's
    // "sp-launcher:<key>" identity, or "group:<id>" for an app group.
    // Ten slots in total (v1.26.0: 2 rows x 5), apps and groups together.
    private val _favorites = MutableStateFlow(loadFavorites())
    val favorites: StateFlow<List<String>> = _favorites.asStateFlow()

    // v1.26.0: whether the favourites bar shows both rows (expanded) or
    // just the first row of 5. Persisted, so it survives a restart — and it
    // travels in a backup like every other preference. Collapsing never
    // drops slots: only what is shown changes, never what is stored.
    private val _favoritesExpanded =
        MutableStateFlow(prefs.getBoolean(KEY_FAVORITES_EXPANDED, false))
    val favoritesExpanded: StateFlow<Boolean> = _favoritesExpanded.asStateFlow()

    fun setFavoritesExpanded(expanded: Boolean) {
        prefs.edit().putBoolean(KEY_FAVORITES_EXPANDED, expanded).apply()
        _favoritesExpanded.value = expanded
    }

    // ---- Smart App Suggestion (v1.27.0) ----
    //
    // Auto mode scores apps from launch history recorded here: one count
    // per package per hour-of-day, built only from launches made through
    // this launcher. Nothing is uploaded anywhere — the counts live in this
    // SharedPreferences file and travel only in the user's own backup, like
    // every other preference. Manual mode stores the user's own time
    // windows instead; Auto stays the default until the user switches.

    private val _suggestionMode = MutableStateFlow(
        runCatching { SuggestionMode.valueOf(prefs.getString(KEY_SUGGESTION_MODE, "AUTO") ?: "AUTO") }
            .getOrDefault(SuggestionMode.AUTO)
    )
    val suggestionMode: StateFlow<SuggestionMode> = _suggestionMode.asStateFlow()

    fun setSuggestionMode(mode: SuggestionMode) {
        prefs.edit().putString(KEY_SUGGESTION_MODE, mode.name).apply()
        _suggestionMode.value = mode
    }

    /**
     * Smart Suggestion on/off (v1.28.0): OFF hides the 3rd Favorites row
     * entirely — no row, no prompt card. ON is the v1.27.0 default, kept
     * so an update never silently switches suggestions off.
     */
    private val _suggestionsEnabled = MutableStateFlow(prefs.getBoolean(KEY_SUGGESTIONS_ENABLED, true))
    val suggestionsEnabled: StateFlow<Boolean> = _suggestionsEnabled.asStateFlow()

    fun setSuggestionsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SUGGESTIONS_ENABLED, enabled).apply()
        _suggestionsEnabled.value = enabled
    }

    /**
     * The one-time WebView → native migration (v1.28.0) has been attempted:
     * once the hidden WebView has read the old localStorage keys (or found
     * nothing there), this is set so the migration never runs again. Set
     * even when there was nothing to migrate.
     */
    fun isWebAppMigrationAttempted(): Boolean =
        prefs.getBoolean(KEY_WEBAPP_MIGRATION_DONE, false)

    fun setWebAppMigrationAttempted() {
        prefs.edit().putBoolean(KEY_WEBAPP_MIGRATION_DONE, true).apply()
    }

    private val _suggestionWindows = MutableStateFlow(loadSuggestionWindows())
    val suggestionWindows: StateFlow<List<ManualSuggestionWindow>> = _suggestionWindows.asStateFlow()

    fun saveSuggestionWindows(list: List<ManualSuggestionWindow>) {
        val cleaned = list.map {
            it.copy(packages = it.packages.distinct().take(5))
        }.filter { it.startMinutes in 0..1439 && it.endMinutes in 0..1439 && it.startMinutes < it.endMinutes }
        val array = JSONArray()
        for (w in cleaned) {
            val pkgs = JSONArray()
            w.packages.forEach { pkgs.put(it) }
            array.put(JSONObject().apply {
                put("id", w.id)
                put("start", w.startMinutes)
                put("end", w.endMinutes)
                put("packages", pkgs)
            })
        }
        prefs.edit().putString(KEY_SUGGESTION_WINDOWS, array.toString()).apply()
        _suggestionWindows.value = cleaned
    }

    fun addSuggestionWindow(window: ManualSuggestionWindow) =
        saveSuggestionWindows(_suggestionWindows.value + window)

    fun deleteSuggestionWindow(id: String) =
        saveSuggestionWindows(_suggestionWindows.value.filterNot { it.id == id })

    private fun loadSuggestionWindows(): List<ManualSuggestionWindow> {
        val raw = prefs.getString(KEY_SUGGESTION_WINDOWS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<ManualSuggestionWindow>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val pkgs = mutableListOf<String>()
                val arr = o.optJSONArray("packages")
                if (arr != null) for (j in 0 until arr.length()) pkgs.add(arr.optString(j))
                list.add(
                    ManualSuggestionWindow(
                        id = o.optString("id", "").ifBlank { java.util.UUID.randomUUID().toString() },
                        startMinutes = o.optInt("start", 0),
                        endMinutes = o.optInt("end", 0),
                        packages = pkgs.distinct().take(5)
                    )
                )
            }
            list.filter { it.startMinutes in 0..1439 && it.endMinutes in 0..1439 && it.startMinutes < it.endMinutes }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private val _suggestionLaunches = MutableStateFlow(loadSuggestionLaunches())
    val suggestionLaunches: StateFlow<List<SuggestionLaunchCount>> = _suggestionLaunches.asStateFlow()

    /** Records one launch through this launcher (package + hour of day). */
    fun recordSuggestionLaunch(packageName: String, nowMillis: Long = System.currentTimeMillis()) {
        if (packageName.isBlank() || LauncherApps.isLauncherApp(packageName)) return
        val hour = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
            .get(java.util.Calendar.HOUR_OF_DAY)
        val current = _suggestionLaunches.value.toMutableList()
        val idx = current.indexOfFirst { it.packageName == packageName && it.hour == hour }
        if (idx >= 0) current[idx] = current[idx].copy(count = current[idx].count + 1)
        else current.add(SuggestionLaunchCount(packageName, hour, 1))
        // Cap: keep the busiest buckets, so the history file stays small.
        val capped = current.sortedByDescending { it.count }.take(MAX_SUGGESTION_LAUNCH_BUCKETS)
        saveSuggestionLaunches(capped)
    }

    private fun saveSuggestionLaunches(list: List<SuggestionLaunchCount>) {
        val array = JSONArray()
        for (e in list) {
            array.put(JSONObject().apply {
                put("pkg", e.packageName)
                put("hour", e.hour)
                put("count", e.count)
            })
        }
        prefs.edit().putString(KEY_SUGGESTION_LAUNCHES, array.toString()).apply()
        _suggestionLaunches.value = list
    }

    private fun loadSuggestionLaunches(): List<SuggestionLaunchCount> {
        val raw = prefs.getString(KEY_SUGGESTION_LAUNCHES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<SuggestionLaunchCount>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val pkg = o.optString("pkg", "")
                val hour = o.optInt("hour", -1)
                val count = o.optInt("count", 0)
                if (pkg.isNotBlank() && hour in 0..23 && count > 0) {
                    list.add(SuggestionLaunchCount(pkg, hour, count))
                }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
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
        parseRechargeMembers(prefs.getString(KEY_RECHARGE_MEMBERS, null))

    private val _expenseState = MutableStateFlow(loadExpenseState())
    val expenseState: StateFlow<ExpenseState> = _expenseState.asStateFlow()

    fun saveExpenseState(state: ExpenseState) {
        prefs.edit().putString(KEY_EXPENSE_STATE, state.toJson().toString()).apply()
        _expenseState.value = state
    }

    private fun loadExpenseState(): ExpenseState =
        parseExpenseState(prefs.getString(KEY_EXPENSE_STATE, null)) ?: ExpenseState()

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

    // Theme rotation: off / hour / day
    private val _autoThemeMode = MutableStateFlow(prefs.getString(KEY_AUTO_THEME, "off") ?: "off")
    val autoThemeMode: StateFlow<String> = _autoThemeMode.asStateFlow()

    private val _showTime = MutableStateFlow(prefs.getBoolean(KEY_SHOW_TIME, true))
    val showTime: StateFlow<Boolean> = _showTime.asStateFlow()

    // SP Assistant (v1.12) source toggles, from Search > three-dot menu > Search Settings.
    // All default ON; the permissions behind Contacts and Files are still asked lazily.
    private val _searchContacts = MutableStateFlow(prefs.getBoolean(KEY_SEARCH_CONTACTS, true))
    val searchContacts: StateFlow<Boolean> = _searchContacts.asStateFlow()

    private val _searchFiles = MutableStateFlow(prefs.getBoolean(KEY_SEARCH_FILES, true))
    val searchFiles: StateFlow<Boolean> = _searchFiles.asStateFlow()

    private val _searchCalc = MutableStateFlow(prefs.getBoolean(KEY_SEARCH_CALC, true))
    val searchCalc: StateFlow<Boolean> = _searchCalc.asStateFlow()

    private val _searchWeb = MutableStateFlow(prefs.getBoolean(KEY_SEARCH_WEB, true))
    val searchWeb: StateFlow<Boolean> = _searchWeb.asStateFlow()

    private val _searchVoice = MutableStateFlow(prefs.getBoolean(KEY_SEARCH_VOICE, true))
    val searchVoice: StateFlow<Boolean> = _searchVoice.asStateFlow()

    // Home search bar (v1.13): the search box also lives on the Home screen, above
    // the favorites bar. Shown by default; hidden from Search Settings.
    private val _searchHomeBar = MutableStateFlow(prefs.getBoolean(KEY_SEARCH_HOME_BAR, true))
    val searchHomeBar: StateFlow<Boolean> = _searchHomeBar.asStateFlow()

    private val _showDate = MutableStateFlow(prefs.getBoolean(KEY_SHOW_DATE, true))
    val showDate: StateFlow<Boolean> = _showDate.asStateFlow()

    // Date widget tap target (v1.15.0): false = the in-app Calendar (the default, as
    // before), true = the system Calendar app. Set under Widgets > "Date opens".
    private val _dateOpensSystem = MutableStateFlow(prefs.getBoolean(KEY_DATE_OPENS_SYSTEM, false))
    val dateOpensSystem: StateFlow<Boolean> = _dateOpensSystem.asStateFlow()

    private val _showAlerts = MutableStateFlow(prefs.getBoolean(KEY_SHOW_ALERTS, true))
    val showAlerts: StateFlow<Boolean> = _showAlerts.asStateFlow()

    private val _showTasks = MutableStateFlow(prefs.getBoolean(KEY_SHOW_TASKS, true))
    val showTasks: StateFlow<Boolean> = _showTasks.asStateFlow()

    private val _showStudyDue = MutableStateFlow(prefs.getBoolean(KEY_SHOW_STUDY_DUE, true))
    val showStudyDue: StateFlow<Boolean> = _showStudyDue.asStateFlow()

    // Goals (regular activity tracker) and their Home widget toggle
    private val _showGoalsWidget = MutableStateFlow(prefs.getBoolean(KEY_SHOW_GOALS, true))
    val showGoalsWidget: StateFlow<Boolean> = _showGoalsWidget.asStateFlow()

    // What's New popup (v1.17.0): the versionCode the popup was last shown for.
    // 0 means "never shown" — a fresh install, or an update from a version older
    // than 1.17.0 (see hasPreExistingData: user data tells the two apart).
    private val _lastShownVersionCode = MutableStateFlow(prefs.getInt(KEY_LAST_SHOWN_VERSION, 0))
    val lastShownVersionCode: StateFlow<Int> = _lastShownVersionCode.asStateFlow()

    private val _goals = MutableStateFlow(loadGoals())
    val goals: StateFlow<List<GoalItem>> = _goals.asStateFlow()

    // ---- v1.21.0: countdowns, banners and the AI chat ----

    private val _countdowns = MutableStateFlow(loadCountdowns())
    val countdowns: StateFlow<List<CountdownItem>> = _countdowns.asStateFlow()

    private val _aiBanners = MutableStateFlow(loadBanners())
    val aiBanners: StateFlow<List<AiBanner>> = _aiBanners.asStateFlow()

    /** The banner the Home card shows. Empty means "no banner on Home". */
    private val _activeBannerId = MutableStateFlow(prefs.getString(KEY_ACTIVE_BANNER, "") ?: "")
    val activeBannerId: StateFlow<String> = _activeBannerId.asStateFlow()

    /**
     * The banners Home shows, in order (v1.22.0). The old single [KEY_ACTIVE_BANNER]
     * is migrated into this list on first load, so an existing Home banner survives.
     */
    private val _homeBannerIds = MutableStateFlow(loadHomeBannerIds())
    val homeBannerIds: StateFlow<List<String>> = _homeBannerIds.asStateFlow()

    private val _aiMessages = MutableStateFlow(loadAiMessages())
    val aiMessages: StateFlow<List<AiMessage>> = _aiMessages.asStateFlow()

    /** AI chat sessions (v1.22.0). Empty on old installs — one default is created lazily. */
    private val _aiSessions = MutableStateFlow(loadAiSessions())
    val aiSessions: StateFlow<List<AiChatSession>> = _aiSessions.asStateFlow()

    private val _activeAiSessionId = MutableStateFlow(
        prefs.getString(KEY_ACTIVE_AI_SESSION, "") ?: ""
    )
    val activeAiSessionId: StateFlow<String> = _activeAiSessionId.asStateFlow()

    /** What the AI should remember about the user (v1.22.0), edited in AI Memory. */
    private val _aiMemory = MutableStateFlow(loadAiMemory())
    val aiMemory: StateFlow<List<AiMemoryItem>> = _aiMemory.asStateFlow()

    private val _aiEnabled = MutableStateFlow(prefs.getBoolean(KEY_AI_ENABLED, false))
    val aiEnabled: StateFlow<Boolean> = _aiEnabled.asStateFlow()

    private val _aiApiKey = MutableStateFlow(prefs.getString(KEY_AI_API_KEY, "") ?: "")
    val aiApiKey: StateFlow<String> = _aiApiKey.asStateFlow()

    private val _aiModel = MutableStateFlow(
        prefs.getString(KEY_AI_MODEL, AiClient.DEFAULT_MODEL) ?: AiClient.DEFAULT_MODEL
    )
    val aiModel: StateFlow<String> = _aiModel.asStateFlow()

    private val _bannerNotifications = MutableStateFlow(prefs.getBoolean(KEY_BANNER_NOTIFY, true))
    val bannerNotifications: StateFlow<Boolean> = _bannerNotifications.asStateFlow()

    // Calendar events the user cleared. Keyed by "<kind>:<id>:<dayStartMillis>" so a cleared
    // item stays hidden on that day only, and reappears if its date is moved.
    private val _clearedCalendarEvents =
        MutableStateFlow(prefs.getStringSet(KEY_CLEARED_CALENDAR, emptySet()) ?: emptySet())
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
    private val _todayPickDay = MutableStateFlow(prefs.getString(KEY_TODAY_PICK_DAY, "") ?: "")
    val todayPickDay: StateFlow<String> = _todayPickDay.asStateFlow()

    private val _streakCount = MutableStateFlow(prefs.getInt(KEY_STREAK_COUNT, 0))
    val streakCount: StateFlow<Int> = _streakCount.asStateFlow()

    /** The best streak ever reached — kept when the current one breaks. */
    private val _streakBest = MutableStateFlow(prefs.getInt(KEY_STREAK_BEST, 0))
    val streakBest: StateFlow<Int> = _streakBest.asStateFlow()

    /** The last day all of today's picks were finished, "yyyy-MM-dd" ("" = never). */
    private val _streakLastDay = MutableStateFlow(prefs.getString(KEY_STREAK_LAST_DAY, "") ?: "")
    val streakLastDay: StateFlow<String> = _streakLastDay.asStateFlow()

    /** Task ids that already unlocked a film today, so a re-tick never pays twice. */
    private val _rewardedTaskIds =
        MutableStateFlow(prefs.getStringSet(KEY_REWARDED_TASKS, emptySet()) ?: emptySet())
    val rewardedTaskIds: StateFlow<Set<String>> = _rewardedTaskIds.asStateFlow()

    /** Every film handed out so far (newest last) — the "not twice in a week" memory. */
    private val _movieHistory = MutableStateFlow(loadMovieHistory())
    val movieHistory: StateFlow<List<MovieReward>> = _movieHistory.asStateFlow()

    /** The focus timer's task, its end time and its length. Null id = no timer. */
    private val _focusTaskId = MutableStateFlow(prefs.getString(KEY_FOCUS_TASK, null))
    val focusTaskId: StateFlow<String?> = _focusTaskId.asStateFlow()

    private val _focusEndsAtMillis = MutableStateFlow(prefs.getLong(KEY_FOCUS_END, 0L))
    val focusEndsAtMillis: StateFlow<Long> = _focusEndsAtMillis.asStateFlow()

    private val _focusMinutes = MutableStateFlow(prefs.getInt(KEY_FOCUS_MINUTES, 0))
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

    // ---- Auto-Reply Bot (v1.23.0, memory-driven in v1.24.0): bot profiles,
    // bot memory and logs, Home widget visibility and launcher aliases. ----

    private val _botProfiles = MutableStateFlow(loadBotProfiles())
    val botProfiles: StateFlow<List<BotProfile>> = _botProfiles.asStateFlow()

    private val _botMemory = MutableStateFlow(loadBotMemory())
    val botMemory: StateFlow<List<BotMemoryItem>> = _botMemory.asStateFlow()

    private val _botLogs = MutableStateFlow(loadBotLogs())
    val botLogs: StateFlow<List<BotLogEntry>> = _botLogs.asStateFlow()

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

    // ---- AI-made content (v1.25.0): notes / quiz / flashcards / test blocks. ----

    private val _aiContents = MutableStateFlow(loadAiContents())
    val aiContents: StateFlow<List<AiContentBlock>> = _aiContents.asStateFlow()

    // ---- Notification text variants (v1.25.0): per-kind default + alternates. ----

    private val _notificationTexts = MutableStateFlow(loadNotificationTexts())
    val notificationTexts: StateFlow<Map<String, NotificationTextSet>> =
        _notificationTexts.asStateFlow()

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
        prefs.edit().putString(KEY_VAULT_PIN, pin).apply()
        _vaultPin.value = pin
    }

    /** Stores the App Lock PIN's SHA-256 hash (never the PIN itself). Empty means no PIN yet. */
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

    // ---- Auto-Reply Bot (v1.23.0, memory-driven in v1.24.0) ----

    /** Inserts or replaces one bot profile, matched by id. */
    fun saveBotProfile(p: BotProfile) {
        val current = _botProfiles.value.toMutableList()
        val idx = current.indexOfFirst { it.id == p.id }
        if (idx >= 0) current[idx] = p else current.add(p)
        saveBotProfiles(current)
    }

    /** Deletes one bot profile (its memory and logs stay, keyed by profile id). */
    fun deleteBotProfile(id: String) {
        saveBotProfiles(_botProfiles.value.filterNot { it.id == id })
    }

    private fun saveBotProfiles(list: List<BotProfile>) {
        val array = JSONArray()
        for (p in list) array.put(botProfileToJson(p))
        prefs.edit().putString(KEY_BOT_PROFILES, array.toString()).apply()
        _botProfiles.value = list
    }

    /** The stored profile, or its built-in default when nothing is stored. */
    fun botProfile(id: String): BotProfile {
        _botProfiles.value.firstOrNull { it.id == id }?.let { return it }
        return when (id) {
            "whatsapp" -> BotProfile.whatsappDefault()
            else -> BotProfile.smsDefault()
        }
    }

    private fun botProfileToJson(p: BotProfile): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("title", p.title)
        put("channel", p.channel)
        put("enabled", p.enabled)
        put("apiKey", p.apiKey)
        put("model", p.model)
        put("systemPrompt", p.systemPrompt)
        put("aboutUser", p.aboutUser)
        put("trigger", p.trigger)
        put("keyword", p.keyword)
        put("dailyLimit", p.dailyLimit)
        put("contacts", JSONArray().apply { p.contacts.forEach { put(it) } })
        put("pausedContacts", JSONArray().apply { p.pausedContacts.forEach { put(it) } })
        put("createdAtMillis", p.createdAtMillis)
    }

    private fun botProfileFromJson(o: JSONObject): BotProfile {
        fun strings(key: String): List<String> {
            val arr = o.optJSONArray(key) ?: return emptyList()
            return List(arr.length()) { arr.optString(it, "") }.filter { it.isNotBlank() }
        }
        val id = o.optString("id", "")
        // v1.24.0 migration: old profiles stored no channel — it follows the
        // id — and their titles were "Study Bot (SMS)" / "Personal Auto-Reply
        // Bot (WhatsApp)"; shorten those to the user-facing bot names.
        val channel = o.optString("channel", "").ifBlank {
            if (id == "whatsapp") BotChannel.WHATSAPP else BotChannel.SMS
        }
        val title = when (o.optString("title", "")) {
            "Study Bot (SMS)" -> "Study Bot"
            "Personal Auto-Reply Bot (WhatsApp)" -> "Auto Reply"
            else -> o.optString("title", "")
        }
        return BotProfile(
            id = id,
            title = title,
            channel = channel,
            enabled = o.optBoolean("enabled", false),
            apiKey = o.optString("apiKey", ""),
            model = o.optString("model", ""),
            systemPrompt = o.optString("systemPrompt", ""),
            aboutUser = o.optString("aboutUser", ""),
            trigger = o.optString("trigger", "any").ifBlank { "any" },
            keyword = o.optString("keyword", ""),
            dailyLimit = o.optInt("dailyLimit", 50),
            contacts = strings("contacts"),
            pausedContacts = strings("pausedContacts"),
            createdAtMillis = o.optLong("createdAtMillis", 0L)
        )
    }

    private fun loadBotProfiles(): List<BotProfile> {
        val raw = prefs.getString(KEY_BOT_PROFILES, null)
            ?: return listOf(BotProfile.smsDefault(), BotProfile.whatsappDefault())
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<BotProfile>()
            for (i in 0 until array.length()) {
                val p = botProfileFromJson(array.getJSONObject(i))
                if (p.id.isNotBlank()) list.add(p)
            }
            if (list.isEmpty()) listOf(BotProfile.smsDefault(), BotProfile.whatsappDefault()) else list
        } catch (_: Exception) {
            listOf(BotProfile.smsDefault(), BotProfile.whatsappDefault())
        }
    }

    // v1.24.0: the study menu is gone (bot_menu_v123 is left unread in old
    // backups — it is simply ignored now), so there is no save/load for it.

    // Bot contact states live as one JSON object keyed "profileId|phone" (no
    // StateFlow: they are read and written on demand by the bot engine, and
    // need no reload after a backup import — the object is read fresh).
    private fun botStateKey(profileId: String, phone: String) = "$profileId|$phone"

    fun botState(profileId: String, phone: String): BotContactState? {
        val raw = prefs.getString(KEY_BOT_STATES, null) ?: return null
        return try {
            val obj = JSONObject(raw).optJSONObject(botStateKey(profileId, phone)) ?: return null
            botContactStateFromJson(profileId, phone, obj)
        } catch (_: Exception) {
            null
        }
    }

    fun saveBotState(state: BotContactState) {
        val raw = prefs.getString(KEY_BOT_STATES, null)
        val obj = try {
            if (raw == null) JSONObject() else JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
        obj.put(botStateKey(state.profileId, state.phone), botContactStateToJson(state))
        prefs.edit().putString(KEY_BOT_STATES, obj.toString()).apply()
    }

    private fun botContactStateToJson(s: BotContactState): JSONObject = JSONObject().apply {
        put("menu", s.menu)
        put("subject", s.subject)
        put("source", s.source)
        put("quizSubject", s.quizSubject)
        put("quizIndex", s.quizIndex)
        put("quizScore", s.quizScore)
        put("quizAnswer", s.quizAnswer)
        put("quizAsked", s.quizAsked)
        put("dayKey", s.dayKey)
        put("dayCount", s.dayCount)
        put("lastBody", s.lastBody)
        put("lastMillis", s.lastMillis)
        put("seenFirst", s.seenFirst)
    }

    private fun botContactStateFromJson(profileId: String, phone: String, o: JSONObject): BotContactState =
        BotContactState(
            profileId = profileId,
            phone = phone,
            menu = o.optString("menu", "main").ifBlank { "main" },
            subject = o.optString("subject", ""),
            source = o.optString("source", ""),
            quizSubject = o.optString("quizSubject", ""),
            quizIndex = o.optInt("quizIndex", 0),
            quizScore = o.optInt("quizScore", 0),
            quizAnswer = o.optInt("quizAnswer", 0),
            quizAsked = o.optBoolean("quizAsked", false),
            dayKey = o.optString("dayKey", ""),
            dayCount = o.optInt("dayCount", 0),
            lastBody = o.optString("lastBody", ""),
            lastMillis = o.optLong("lastMillis", 0L),
            seenFirst = o.optBoolean("seenFirst", false)
        )

    /** Pauses (true) or resumes (false) the bot for one contact. */
    fun setBotPaused(profileId: String, phone: String, paused: Boolean) {
        val profile = botProfile(profileId)
        val current = profile.pausedContacts
        val next = if (paused) {
            if (phone in current) current else current + phone
        } else {
            current.filterNot { it == phone }
        }
        if (next != current) saveBotProfile(profile.copy(pausedContacts = next))
    }

    fun addBotMemory(item: BotMemoryItem) {
        saveBotMemory((_botMemory.value + item).takeLast(MAX_BOT_MEMORY))
    }

    /** Replaces one memory line (the user editing their own memory). */
    fun updateBotMemory(item: BotMemoryItem) {
        saveBotMemory(_botMemory.value.map { if (it.id == item.id) item else it })
    }

    /**
     * The duplicate-reply claim (v1.24.0, the Messages double-reply fix).
     *
     * The same incoming message reaches the bot twice — SMS broadcast +
     * Messages notification — and the two paths spell the sender
     * differently (phone number vs contact name), so a per-sender check
     * alone cannot catch it. This claims the reply under TWO fingerprints
     * at once: sender+body (60s, exact re-delivery) and body-only per bot
     * (60s, the same message via the other path). Returns false when
     * either fingerprint was already claimed inside its window — the
     * caller must then stay silent. The check-and-claim is one
     * synchronised step, so two racing paths cannot both win.
     */
    fun claimBotReply(profileId: String, senderKey: String, body: String): Boolean {
        val cleanBody = body.trim().lowercase()
        if (cleanBody.isEmpty()) return false
        val now = System.currentTimeMillis()
        synchronized(claimLock) {
            val kept = loadBotRecentClaims().filter { now - it.second < SENDER_CLAIM_WINDOW_MS }
            val senderKeyClaim = "$profileId|$senderKey|$cleanBody"
            val bodyKeyClaim = "$profileId||$cleanBody"
            if (kept.any { it.first == senderKeyClaim || it.first == bodyKeyClaim }) {
                saveBotRecentClaims(kept)
                return false
            }
            val next = (kept + (senderKeyClaim to now) + (bodyKeyClaim to now))
                .takeLast(MAX_BOT_RECENT_CLAIMS)
            saveBotRecentClaims(next)
            return true
        }
    }

    private fun loadBotRecentClaims(): List<Pair<String, Long>> {
        val raw = prefs.getString(KEY_BOT_RECENT, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<Pair<String, Long>>()
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val key = o.optString("key", "")
                if (key.isBlank()) continue
                list.add(key to o.optLong("at", 0L))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveBotRecentClaims(list: List<Pair<String, Long>>) {
        val array = JSONArray()
        for ((key, at) in list) {
            array.put(JSONObject().apply { put("key", key); put("at", at) })
        }
        prefs.edit().putString(KEY_BOT_RECENT, array.toString()).apply()
    }

    private fun saveBotMemory(list: List<BotMemoryItem>) {
        val array = JSONArray()
        for (m in list) {
            array.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("profileId", m.profileId)
                    put("phone", m.phone)
                    put("text", m.text)
                    put("addedByUser", m.addedByUser)
                    put("createdAtMillis", m.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_BOT_MEMORY, array.toString()).apply()
        _botMemory.value = list
    }

    fun deleteBotMemory(id: String) {
        saveBotMemory(_botMemory.value.filterNot { it.id == id })
    }

    fun clearBotMemory(profileId: String, phone: String) {
        saveBotMemory(_botMemory.value.filterNot { it.profileId == profileId && it.phone == phone })
    }

    private fun loadBotMemory(): List<BotMemoryItem> {
        val raw = prefs.getString(KEY_BOT_MEMORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<BotMemoryItem>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val text = o.optString("text", "")
                if (text.isBlank()) continue
                list.add(
                    BotMemoryItem(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        // v1.25.0 migration: memory saved before bots had ids
                        // (blank profileId) belonged to the one SMS bot — it
                        // now belongs to "sms", so it is not silently lost.
                        profileId = o.optString("profileId", "").ifBlank { "sms" },
                        phone = o.optString("phone", ""),
                        text = text,
                        addedByUser = o.optBoolean("addedByUser", false),
                        createdAtMillis = o.optLong("createdAtMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addBotLog(entry: BotLogEntry) {
        saveBotLogs((_botLogs.value + entry).takeLast(MAX_BOT_LOGS))
    }

    private fun saveBotLogs(list: List<BotLogEntry>) {
        val array = JSONArray()
        for (e in list) {
            array.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("profileId", e.profileId)
                    put("phone", e.phone)
                    put("direction", e.direction)
                    put("text", e.text)
                    put("atMillis", e.atMillis)
                }
            )
        }
        prefs.edit().putString(KEY_BOT_LOGS, array.toString()).apply()
        _botLogs.value = list
    }

    fun clearBotLogs(profileId: String) {
        saveBotLogs(_botLogs.value.filterNot { it.profileId == profileId })
    }

    private fun loadBotLogs(): List<BotLogEntry> {
        val raw = prefs.getString(KEY_BOT_LOGS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<BotLogEntry>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val text = o.optString("text", "")
                if (text.isBlank()) continue
                list.add(
                    BotLogEntry(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        profileId = o.optString("profileId", ""),
                        phone = o.optString("phone", ""),
                        direction = o.optString("direction", "info"),
                        text = text,
                        atMillis = o.optLong("atMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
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
        val raw = prefs.getString(KEY_WIDGET_VIS, null) ?: return emptyMap()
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
        val raw = prefs.getString(KEY_FOCUS_PRESETS, null) ?: return FocusPreset.defaults()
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

    private fun loadFocusSessions(): List<FocusSession> {
        val raw = prefs.getString(KEY_FOCUS_SESSIONS, null) ?: return emptyList()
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

    // ---- AI-made content (v1.25.0) ----

    fun saveAiContents(list: List<AiContentBlock>) {
        val array = JSONArray()
        for (b in list) array.put(aiContentToJson(b))
        prefs.edit().putString(KEY_AI_CONTENTS, array.toString()).apply()
        _aiContents.value = list
    }

    fun addAiContents(blocks: List<AiContentBlock>) {
        if (blocks.isEmpty()) return
        saveAiContents((_aiContents.value + blocks).takeLast(MAX_AI_CONTENTS))
    }

    fun deleteAiContent(id: String) {
        saveAiContents(_aiContents.value.filterNot { it.id == id })
    }

    fun aiContent(id: String): AiContentBlock? = _aiContents.value.firstOrNull { it.id == id }

    private fun aiContentToJson(b: AiContentBlock): JSONObject = JSONObject().apply {
        put("id", b.id)
        put("type", b.type)
        put("title", b.title)
        put("durationMinutes", b.durationMinutes)
        put("sessionId", b.sessionId)
        put("createdAtMillis", b.createdAtMillis)
        val items = JSONArray()
        for (item in b.items) {
            items.put(
                JSONObject().apply {
                    put("text", item.text)
                    put("options", JSONArray().apply { item.options.forEach { put(it) } })
                    put("answer", item.answer)
                    put("answerIndex", item.answerIndex)
                }
            )
        }
        put("items", items)
    }

    private fun aiContentFromJson(o: JSONObject): AiContentBlock? {
        val title = o.optString("title", "")
        if (title.isBlank()) return null
        val items = mutableListOf<AiContentItem>()
        val arr = o.optJSONArray("items")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val text = item.optString("text", "")
                if (text.isBlank() && item.optString("answer", "").isBlank()) continue
                val options = mutableListOf<String>()
                val opts = item.optJSONArray("options")
                if (opts != null) {
                    for (j in 0 until opts.length()) options.add(opts.optString(j, ""))
                }
                items.add(
                    AiContentItem(
                        text = text,
                        options = options.filter { it.isNotBlank() },
                        answer = item.optString("answer", ""),
                        answerIndex = item.optInt("answerIndex", -1)
                    )
                )
            }
        }
        return AiContentBlock(
            id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
            type = o.optString("type", ""),
            title = title,
            items = items,
            durationMinutes = o.optInt("durationMinutes", 0),
            sessionId = o.optString("sessionId", ""),
            createdAtMillis = o.optLong("createdAtMillis", 0L)
        )
    }

    private fun loadAiContents(): List<AiContentBlock> {
        val raw = prefs.getString(KEY_AI_CONTENTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<AiContentBlock>()
            for (i in 0 until array.length()) {
                aiContentFromJson(array.optJSONObject(i) ?: continue)?.let { list.add(it) }
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---- Notification text variants (v1.25.0) ----

    /** The stored set for [kind], or null when the user/AI never set one. */
    fun notificationTextSet(kind: String): NotificationTextSet? = _notificationTexts.value[kind]

    fun setNotificationText(kind: String, defaultText: String, variants: List<String>) {
        val clean = variants.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)
        val next = _notificationTexts.value.toMutableMap()
        next[kind] = NotificationTextSet(
            kind = kind,
            defaultText = defaultText.trim(),
            variants = clean
        )
        saveNotificationTexts(next)
    }

    fun deleteNotificationText(kind: String) {
        val next = _notificationTexts.value.toMutableMap()
        next.remove(kind)
        saveNotificationTexts(next)
    }

    private fun saveNotificationTexts(map: Map<String, NotificationTextSet>) {
        val obj = JSONObject()
        for ((kind, set) in map) {
            obj.put(
                kind,
                JSONObject().apply {
                    put("default", set.defaultText)
                    put("variants", JSONArray().apply { set.variants.forEach { put(it) } })
                }
            )
        }
        prefs.edit().putString(KEY_NOTIFICATION_TEXTS, obj.toString()).apply()
        _notificationTexts.value = map
    }

    private fun loadNotificationTexts(): Map<String, NotificationTextSet> {
        val raw = prefs.getString(KEY_NOTIFICATION_TEXTS, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, NotificationTextSet>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val kind = keys.next()
                val setObj = obj.optJSONObject(kind) ?: continue
                val variants = mutableListOf<String>()
                val arr = setObj.optJSONArray("variants")
                if (arr != null) {
                    for (i in 0 until arr.length()) variants.add(arr.optString(i, ""))
                }
                map[kind] = NotificationTextSet(
                    kind = kind,
                    defaultText = setObj.optString("default", ""),
                    variants = variants.filter { it.isNotBlank() }
                )
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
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

    // ---- Countdowns (v1.21.0) ----

    fun saveCountdowns(list: List<CountdownItem>) {
        val array = JSONArray()
        for (item in list) {
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("targetMillis", item.targetMillis)
                    put("note", item.note)
                    put("colorIndex", item.colorIndex)
                    put("createdByAi", item.createdByAi)
                    put("createdAtMillis", item.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_COUNTDOWNS, array.toString()).apply()
        _countdowns.value = list
    }

    fun addCountdown(item: CountdownItem) {
        saveCountdowns(_countdowns.value + item)
    }

    fun updateCountdown(item: CountdownItem) {
        saveCountdowns(_countdowns.value.map { if (it.id == item.id) item else it })
    }

    fun deleteCountdown(id: String) {
        saveCountdowns(_countdowns.value.filterNot { it.id == id })
    }

    private fun loadCountdowns(): List<CountdownItem> {
        val raw = prefs.getString(KEY_COUNTDOWNS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<CountdownItem>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val title = o.optString("title", "")
                if (title.isBlank()) continue
                list.add(
                    CountdownItem(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        title = title,
                        targetMillis = o.optLong("targetMillis", 0L),
                        note = o.optString("note", ""),
                        colorIndex = o.optInt("colorIndex", 0),
                        createdByAi = o.optBoolean("createdByAi", false),
                        createdAtMillis = o.optLong("createdAtMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---- Banners (v1.21.0) ----

    fun saveBanners(list: List<AiBanner>) {
        val array = JSONArray()
        for (banner in list) {
            array.put(
                JSONObject().apply {
                    put("id", banner.id)
                    put("title", banner.title)
                    put("body", banner.body)
                    put("colorKey", banner.colorKey)
                    put("createdByAi", banner.createdByAi)
                    put("createdAtMillis", banner.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_BANNERS, array.toString()).apply()
        _aiBanners.value = list
    }

    fun addBanner(banner: AiBanner, makeActive: Boolean = true) {
        saveBanners(listOf(banner) + _aiBanners.value)
        if (makeActive) setHomeBanner(banner.id, true)
    }

    fun deleteBanner(id: String) {
        saveBanners(_aiBanners.value.filterNot { it.id == id })
        if (_activeBannerId.value == id) setActiveBanner("")
        setHomeBanner(id, false)
    }

    fun setActiveBanner(id: String) {
        prefs.edit().putString(KEY_ACTIVE_BANNER, id).apply()
        _activeBannerId.value = id
        if (id.isNotBlank()) setHomeBanner(id, true)
    }

    // ---- Home banners, plural (v1.22.0) ----

    fun saveHomeBannerIds(ids: List<String>) {
        val array = JSONArray()
        ids.distinct().forEach { array.put(it) }
        prefs.edit().putString(KEY_HOME_BANNER_IDS, array.toString()).apply()
        _homeBannerIds.value = ids.distinct()
    }

    /** Puts a banner on Home (true) or takes just that one off Home (false). */
    fun setHomeBanner(id: String, onHome: Boolean) {
        val current = _homeBannerIds.value.toMutableList()
        if (onHome) {
            if (id !in current) current.add(0, id)
        } else {
            current.remove(id)
        }
        saveHomeBannerIds(current)
    }

    /** The X on one Home banner: it leaves Home but stays in the banner list. */
    fun dismissHomeBanner(id: String) = setHomeBanner(id, false)

    private fun loadHomeBannerIds(): List<String> {
        val raw = prefs.getString(KEY_HOME_BANNER_IDS, null)
        if (raw != null) {
            return try {
                val array = JSONArray(raw)
                List(array.length()) { array.optString(it, "") }.filter { it.isNotBlank() }
            } catch (_: Exception) {
                emptyList()
            }
        }
        // First run after the v1.22.0 update: keep the one old Home banner.
        val old = prefs.getString(KEY_ACTIVE_BANNER, "") ?: ""
        return if (old.isBlank()) emptyList() else listOf(old)
    }

    private fun loadBanners(): List<AiBanner> {
        val raw = prefs.getString(KEY_BANNERS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<AiBanner>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val title = o.optString("title", "")
                if (title.isBlank()) continue
                list.add(
                    AiBanner(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        title = title,
                        body = o.optString("body", ""),
                        colorKey = AiBannerColors.fromKey(o.optString("colorKey")),
                        createdByAi = o.optBoolean("createdByAi", false),
                        createdAtMillis = o.optLong("createdAtMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---- AI chat and its settings (v1.21.0) ----

    fun addAiMessage(message: AiMessage) {
        val updated = (_aiMessages.value + message).takeLast(MAX_AI_MESSAGES)
        saveAiMessages(updated)
    }

    private fun saveAiMessages(updated: List<AiMessage>) {
        val array = JSONArray()
        for (m in updated) {
            array.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("fromUser", m.fromUser)
                    put("text", m.text)
                    put("atMillis", m.atMillis)
                    m.actionsNote?.let { put("actionsNote", it) }
                    if (m.sessionId.isNotBlank()) put("sessionId", m.sessionId)
                    if (m.contentIds.isNotEmpty()) {
                        put("contentIds", JSONArray().apply { m.contentIds.forEach { put(it) } })
                    }
                    if (m.attachments.isNotEmpty()) {
                        val files = JSONArray()
                        for (a in m.attachments) {
                            files.put(
                                JSONObject().apply {
                                    put("name", a.name)
                                    put("text", a.text)
                                }
                            )
                        }
                        put("attachments", files)
                    }
                }
            )
        }
        prefs.edit().putString(KEY_AI_CHAT, array.toString()).apply()
        _aiMessages.value = updated
    }

    fun clearAiMessages() {
        prefs.edit().putString(KEY_AI_CHAT, "[]").apply()
        _aiMessages.value = emptyList()
    }

    /** Clears one session's turns, leaving the other chats alone. */
    fun clearAiSessionMessages(sessionId: String) {
        saveAiMessages(_aiMessages.value.filterNot { it.sessionId == sessionId })
    }

    private fun loadAiMessages(): List<AiMessage> {
        val raw = prefs.getString(KEY_AI_CHAT, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<AiMessage>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val text = o.optString("text", "")
                if (text.isBlank()) continue
                val attachments = mutableListOf<AiAttachment>()
                val files = o.optJSONArray("attachments")
                if (files != null) {
                    for (j in 0 until files.length()) {
                        val f = files.optJSONObject(j) ?: continue
                        attachments.add(
                            AiAttachment(
                                name = f.optString("name", "file"),
                                text = f.optString("text", "")
                            )
                        )
                    }
                }
                list.add(
                    AiMessage(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        fromUser = o.optBoolean("fromUser", false),
                        text = text,
                        atMillis = o.optLong("atMillis", 0L),
                        actionsNote = o.optString("actionsNote", "").ifBlank { null },
                        sessionId = o.optString("sessionId", ""),
                        attachments = attachments,
                        contentIds = run {
                            val ids = mutableListOf<String>()
                            val arr = o.optJSONArray("contentIds")
                            if (arr != null) {
                                for (j in 0 until arr.length()) ids.add(arr.optString(j, ""))
                            }
                            ids.filter { it.isNotBlank() }
                        }
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---- AI chat sessions (v1.22.0) ----

    fun saveAiSessions(list: List<AiChatSession>) {
        val array = JSONArray()
        for (s in list) {
            array.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("model", s.model)
                    put("autoShare", autoShareToJson(s.autoShare))
                    put("createdAtMillis", s.createdAtMillis)
                    put("updatedAtMillis", s.updatedAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_AI_SESSIONS, array.toString()).apply()
        _aiSessions.value = list
    }

    fun addAiSession(session: AiChatSession) {
        saveAiSessions(_aiSessions.value + session)
        setActiveAiSession(session.id)
    }

    fun updateAiSession(session: AiChatSession) {
        saveAiSessions(
            _aiSessions.value.map {
                if (it.id == session.id) session.copy(updatedAtMillis = System.currentTimeMillis())
                else it
            }
        )
    }

    fun deleteAiSession(id: String) {
        saveAiSessions(_aiSessions.value.filterNot { it.id == id })
        clearAiSessionMessages(id)
        if (_activeAiSessionId.value == id) {
            setActiveAiSession(_aiSessions.value.firstOrNull()?.id ?: "")
        }
    }

    fun setActiveAiSession(id: String) {
        prefs.edit().putString(KEY_ACTIVE_AI_SESSION, id).apply()
        _activeAiSessionId.value = id
    }

    private fun autoShareToJson(share: AiAutoShare): JSONObject = JSONObject().apply {
        put("countdowns", share.countdowns)
        put("tasks", share.tasks)
        put("study", share.study)
        put("alerts", share.alerts)
        put("banners", share.banners)
        put("goals", share.goals)
        put("popups", share.popups)
    }

    private fun autoShareFromJson(o: JSONObject?): AiAutoShare {
        if (o == null) return AiAutoShare()
        return AiAutoShare(
            countdowns = o.optBoolean("countdowns", true),
            tasks = o.optBoolean("tasks", true),
            study = o.optBoolean("study", true),
            alerts = o.optBoolean("alerts", false),
            banners = o.optBoolean("banners", false),
            goals = o.optBoolean("goals", false),
            popups = o.optBoolean("popups", false)
        )
    }

    private fun loadAiSessions(): List<AiChatSession> {
        val raw = prefs.getString(KEY_AI_SESSIONS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<AiChatSession>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val title = o.optString("title", "")
                if (title.isBlank()) continue
                list.add(
                    AiChatSession(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        title = title,
                        model = o.optString("model", ""),
                        autoShare = autoShareFromJson(o.optJSONObject("autoShare")),
                        createdAtMillis = o.optLong("createdAtMillis", 0L),
                        updatedAtMillis = o.optLong("updatedAtMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---- AI memory (v1.22.0) ----

    fun saveAiMemory(list: List<AiMemoryItem>) {
        val array = JSONArray()
        for (item in list) {
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("createdAtMillis", item.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_AI_MEMORY, array.toString()).apply()
        _aiMemory.value = list
    }

    fun addAiMemory(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        saveAiMemory(_aiMemory.value + AiMemoryItem(text = trimmed))
    }

    fun updateAiMemory(item: AiMemoryItem) {
        if (item.text.isBlank()) return
        saveAiMemory(_aiMemory.value.map { if (it.id == item.id) item else it })
    }

    fun deleteAiMemory(id: String) {
        saveAiMemory(_aiMemory.value.filterNot { it.id == id })
    }

    private fun loadAiMemory(): List<AiMemoryItem> {
        val raw = prefs.getString(KEY_AI_MEMORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val list = mutableListOf<AiMemoryItem>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val text = o.optString("text", "")
                if (text.isBlank()) continue
                list.add(
                    AiMemoryItem(
                        id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        text = text,
                        createdAtMillis = o.optLong("createdAtMillis", 0L)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setAiEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_ENABLED, enabled).apply()
        _aiEnabled.value = enabled
    }

    fun setAiApiKey(key: String) {
        prefs.edit().putString(KEY_AI_API_KEY, key.trim()).apply()
        _aiApiKey.value = key.trim()
    }

    fun setAiModel(model: String) {
        val cleaned = AiClient.normaliseModel(model)
        prefs.edit().putString(KEY_AI_MODEL, cleaned).apply()
        _aiModel.value = cleaned
    }

    fun setBannerNotifications(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BANNER_NOTIFY, enabled).apply()
        _bannerNotifications.value = enabled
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

    fun setTheme(key: String) {
        prefs.edit().putString(KEY_THEME, key).apply()
        _themeKey.value = key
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
     * copy and places the new group through its own slot path, so the 10-slot limit is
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
    }

    /**
     * Same pruning for a single removed package (v1.18.0), for
     * PackageChangedReceiver: a broadcast receiver must stay cheap, so it
     * prunes just the package the system reports instead of re-scanning.
     */
    fun pruneUninstalledPackage(packageName: String) {
        // v1.26.0: a Launcher app is never uninstalled — nothing to prune.
        if (LauncherApps.isLauncherApp(packageName)) return
        var groupsChanged = false
        val keptGroups = mutableListOf<AppGroup>()
        for (group in _groups.value) {
            if (packageName !in group.packages) {
                keptGroups.add(group)
                continue
            }
            groupsChanged = true
            val kept = group.packages.filterNot { it == packageName }
            if (kept.isEmpty()) {
                removeFavorite(FavoriteSlots.forGroup(group.id))
            } else {
                keptGroups.add(group.copy(packages = kept))
            }
        }
        if (groupsChanged) saveGroups(keptGroups)
        removeFavorite(packageName)
    }

    // ---- Theme rotation ----

    fun setAutoThemeMode(mode: String) {
        prefs.edit().putString(KEY_AUTO_THEME, mode).apply()
        _autoThemeMode.value = mode
    }

    /** When the auto rotation last stepped to a new theme (epoch millis); 0 means never. */
    fun lastAutoThemeMillis(): Long = prefs.getLong(KEY_AUTO_THEME_LAST, 0L)

    fun setLastAutoThemeMillis(value: Long) {
        prefs.edit().putLong(KEY_AUTO_THEME_LAST, value).apply()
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
        _todayPickDay.value = prefs.getString(KEY_TODAY_PICK_DAY, "") ?: today
        _rewardedTaskIds.value = prefs.getStringSet(KEY_REWARDED_TASKS, emptySet()) ?: emptySet()
        _focusTaskId.value = prefs.getString(KEY_FOCUS_TASK, null)
        _focusEndsAtMillis.value = prefs.getLong(KEY_FOCUS_END, 0L)
        _focusMinutes.value = prefs.getInt(KEY_FOCUS_MINUTES, 0)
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
        val raw = prefs.getString(KEY_GROUPS, null) ?: return emptyList()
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
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptyList()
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
        val raw = prefs.getString(KEY_TASKS, null)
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
        val raw = prefs.getString(KEY_TODAY_PICKS, null) ?: return emptyList()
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
        val raw = prefs.getString(KEY_MOVIE_HISTORY, null) ?: return emptyList()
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
        val raw = prefs.getString(KEY_GOALS, null) ?: return emptyList()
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
        val raw = prefs.getString(KEY_ALERTS, null)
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
    }

    private fun loadStudyCourses(): List<StudyCourse> {
        val raw = prefs.getString(KEY_STUDY_DATA, null) ?: return emptyList()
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
            alertMillis = if (obj.has("alertMillis")) obj.optLong("alertMillis") else null
        )
    }

    private fun studyClassFromJson(obj: JSONObject): StudyClass = StudyClass(
        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
        name = obj.optString("name", "Class"),
        isCompleted = obj.optBoolean("isCompleted", false),
        deadlineMillis = if (obj.has("deadlineMillis")) obj.optLong("deadlineMillis") else null,
        alertMillis = if (obj.has("alertMillis")) obj.optLong("alertMillis") else null,
        completedAtMillis = if (obj.has("completedAtMillis")) obj.optLong("completedAtMillis") else null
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
        val raw = prefs.getString(KEY_TIMETABLE, null) ?: return TimeTableSettings()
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
        val raw = prefs.getString(KEY_FLASHCARD_BANK, null) ?: return emptyList()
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
        val raw = prefs.getString(KEY_POPUP_SETTINGS, null) ?: return StudyPopupSettings()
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
                disabledDecks = decks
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

    /**
     * Serialises every stored preference (settings + alerts + tasks + study data ...).
     *
     * Format v2: the App-use/limits keys and the old screen-time flag are gone, the
     * notes data now lives under [KEY_ALERTS] and every alert may carry a reminder.
     */
    fun exportAllData(): String {
        val data = JSONObject()
        for ((key, value) in prefs.all) {
            when (value) {
                is Boolean, is Int, is Long, is Float, is String -> data.put(key, value)
                is Set<*> -> {
                    val array = JSONArray()
                    value.forEach { array.put(it) }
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

    /** Restores a backup produced by [exportAllData]. Returns true on success. */
    fun importAllData(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            val data = root.optJSONObject("prefs") ?: return false
            val editor = prefs.edit().clear()
            val keys = data.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                // The Now/Next strip left in v1.18.0: never restore its dead toggle.
                if (key == LEGACY_NOW_NEXT_KEY) continue
                when (val value = data.get(key)) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Double -> editor.putFloat(key, value.toFloat())
                    is String -> editor.putString(key, value)
                    is JSONArray -> {
                        val set = mutableSetOf<String>()
                        for (i in 0 until value.length()) set.add(value.getString(i))
                        editor.putStringSet(key, set)
                    }
                    else -> Unit
                }
            }
            editor.apply()
            reloadAll()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Re-reads every preference into its StateFlow after a bulk import. */
    private fun reloadAll() {
        _isNightMode.value = prefs.getBoolean(KEY_NIGHT_MODE, false)
        _autoNightMode.value = prefs.getBoolean(KEY_AUTO_NIGHT, false)
        _nightStartMinutes.value = prefs.getInt(KEY_NIGHT_START, 19 * 60)
        _nightEndMinutes.value = prefs.getInt(KEY_NIGHT_END, 7 * 60)
        _hiddenApps.value = prefs.getStringSet(KEY_HIDDEN_APPS, emptySet()) ?: emptySet()
        _vaultPin.value = prefs.getString(KEY_VAULT_PIN, "1234") ?: "1234"
        _appLockPinHash.value = prefs.getString(KEY_APP_LOCK_PIN_HASH, "") ?: ""
        _lockedApps.value = prefs.getStringSet(KEY_LOCKED_APPS, emptySet()) ?: emptySet()
        _diwaliAnimations.value = prefs.getBoolean(KEY_ANIMATIONS_DIWALI, false)
        _autoBackupEnabled.value = prefs.getBoolean(KEY_AUTO_BACKUP, false)
        _backupFolderUri.value = prefs.getString(KEY_BACKUP_URI, null)
        _lastBackupMillis.value = prefs.getLong(KEY_LAST_BACKUP, 0L)
        _favorites.value = loadFavorites()
        _favoritesExpanded.value = prefs.getBoolean(KEY_FAVORITES_EXPANDED, false)
        _groups.value = loadGroups()
        _autoThemeMode.value = prefs.getString(KEY_AUTO_THEME, "off") ?: "off"
        _showTime.value = prefs.getBoolean(KEY_SHOW_TIME, true)
        _searchContacts.value = prefs.getBoolean(KEY_SEARCH_CONTACTS, true)
        _searchFiles.value = prefs.getBoolean(KEY_SEARCH_FILES, true)
        _searchCalc.value = prefs.getBoolean(KEY_SEARCH_CALC, true)
        _searchWeb.value = prefs.getBoolean(KEY_SEARCH_WEB, true)
        _searchVoice.value = prefs.getBoolean(KEY_SEARCH_VOICE, true)
        _searchHomeBar.value = prefs.getBoolean(KEY_SEARCH_HOME_BAR, true)
        _showDate.value = prefs.getBoolean(KEY_SHOW_DATE, true)
        _dateOpensSystem.value = prefs.getBoolean(KEY_DATE_OPENS_SYSTEM, false)
        _showAlerts.value = prefs.getBoolean(KEY_SHOW_ALERTS, true)
        _showTasks.value = prefs.getBoolean(KEY_SHOW_TASKS, true)
        _showStudyDue.value = prefs.getBoolean(KEY_SHOW_STUDY_DUE, true)
        _showGoalsWidget.value = prefs.getBoolean(KEY_SHOW_GOALS, true)
        _lastShownVersionCode.value = prefs.getInt(KEY_LAST_SHOWN_VERSION, 0)
        _goals.value = loadGoals()
        _clearedCalendarEvents.value =
            prefs.getStringSet(KEY_CLEARED_CALENDAR, emptySet()) ?: emptySet()
        _themeKey.value = prefs.getString(KEY_THEME, "default") ?: "default"
        _alerts.value = loadAlerts()
        _tasks.value = loadTasks()
        // Aaj ka Task (v1.19.4) travels in a backup like everything else.
        _todayPicks.value = loadTodayPicks()
        _todayPickDay.value = prefs.getString(KEY_TODAY_PICK_DAY, "") ?: ""
        _streakCount.value = prefs.getInt(KEY_STREAK_COUNT, 0)
        _streakBest.value = prefs.getInt(KEY_STREAK_BEST, 0)
        _streakLastDay.value = prefs.getString(KEY_STREAK_LAST_DAY, "") ?: ""
        _rewardedTaskIds.value = prefs.getStringSet(KEY_REWARDED_TASKS, emptySet()) ?: emptySet()
        _movieHistory.value = loadMovieHistory()
        _focusTaskId.value = prefs.getString(KEY_FOCUS_TASK, null)
        _focusEndsAtMillis.value = prefs.getLong(KEY_FOCUS_END, 0L)
        _focusMinutes.value = prefs.getInt(KEY_FOCUS_MINUTES, 0)
        // v1.21.0: countdowns, banners and the AI chat travel in a backup too.
        _countdowns.value = loadCountdowns()
        _aiBanners.value = loadBanners()
        _activeBannerId.value = prefs.getString(KEY_ACTIVE_BANNER, "") ?: ""
        _homeBannerIds.value = loadHomeBannerIds()
        _aiMessages.value = loadAiMessages()
        _aiSessions.value = loadAiSessions()
        _activeAiSessionId.value = prefs.getString(KEY_ACTIVE_AI_SESSION, "") ?: ""
        _aiMemory.value = loadAiMemory()
        _aiEnabled.value = prefs.getBoolean(KEY_AI_ENABLED, false)
        _aiApiKey.value = prefs.getString(KEY_AI_API_KEY, "") ?: ""
        _aiModel.value = prefs.getString(KEY_AI_MODEL, AiClient.DEFAULT_MODEL)
            ?: AiClient.DEFAULT_MODEL
        _bannerNotifications.value = prefs.getBoolean(KEY_BANNER_NOTIFY, true)
        _studyCourses.value = loadStudyCourses()
        _timeTable.value = loadTimeTable()
        _flashcardBank.value = loadFlashcardBank()
        _popupSettings.value = loadPopupSettings()
        // v1.23.0: bot profiles, memory, logs, widget visibility and
        // launcher aliases travel in a backup too. (Bot contact states have no
        // StateFlow — they are read fresh from prefs on every message.)
        // v1.24.0: the study menu is gone, so it is no longer reloaded.
        _botProfiles.value = loadBotProfiles()
        _botMemory.value = loadBotMemory()
        _botLogs.value = loadBotLogs()
        _widgetVisibility.value = loadWidgetVisibility()
        // v1.26.0: launcher aliases are gone (see the note above the
        // widget-visibility flow) — nothing to reload here.
        // v1.25.0: Focus, AI-made content and notification texts travel too.
        _focusPresets.value = loadFocusPresets()
        _focusSessions.value = loadFocusSessions()
        _aiContents.value = loadAiContents()
        _notificationTexts.value = loadNotificationTexts()
        // v1.27.0: Smart App Suggestion mode, manual windows and launch
        // history travel in a backup too.
        _suggestionMode.value = runCatching {
            SuggestionMode.valueOf(prefs.getString(KEY_SUGGESTION_MODE, "AUTO") ?: "AUTO")
        }.getOrDefault(SuggestionMode.AUTO)
        _suggestionWindows.value = loadSuggestionWindows()
        _suggestionLaunches.value = loadSuggestionLaunches()
        // v1.28.0: suggestion on/off + the native Recharge / Expense data.
        _suggestionsEnabled.value = prefs.getBoolean(KEY_SUGGESTIONS_ENABLED, true)
        _rechargeMembers.value = loadRechargeMembers()
        _expenseState.value = loadExpenseState()
    }

    companion object {
        private const val KEY_NIGHT_MODE = "is_night_mode"
        private const val KEY_AUTO_NIGHT = "auto_night"
        private const val KEY_NIGHT_START = "night_start_minutes"
        private const val KEY_NIGHT_END = "night_end_minutes"
        private const val KEY_HIDDEN_APPS = "hidden_apps"
        private const val KEY_VAULT_PIN = "vault_pin"
        private const val KEY_APP_LOCK_PIN_HASH = "app_lock_pin_hash"
        private const val KEY_LOCKED_APPS = "locked_apps"
        private const val KEY_ANIMATIONS_DIWALI = "animations_diwali"
        private const val KEY_DATE_OPENS_SYSTEM = "date_opens_system"
        private const val KEY_AUTO_BACKUP = "auto_backup"
        private const val KEY_BACKUP_URI = "backup_folder_uri"
        private const val KEY_LAST_BACKUP = "last_backup_millis"
        private const val KEY_FAVORITES = "favorite_packages"
        // v1.26.0: favorites bar expanded (2 rows) or collapsed (1 row).
        private const val KEY_FAVORITES_EXPANDED = "favorites_expanded_v126"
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

        // v1.21.0: countdowns, banners, the AI chat and its settings. The API key
        // is the user's own and never leaves the phone except in a request to
        // Gemini — and it is written into a backup only because a backup is the
        // user's own file.
        private const val KEY_COUNTDOWNS = "countdowns_data"
        private const val KEY_BANNERS = "ai_banners_data"
        private const val KEY_ACTIVE_BANNER = "ai_active_banner_id"
        private const val KEY_HOME_BANNER_IDS = "ai_home_banner_ids"
        private const val KEY_AI_CHAT = "ai_chat_history"
        private const val KEY_AI_SESSIONS = "ai_chat_sessions"
        private const val KEY_ACTIVE_AI_SESSION = "ai_active_session_id"
        private const val KEY_AI_MEMORY = "ai_memory"
        private const val KEY_AI_ENABLED = "ai_enabled"
        private const val KEY_AI_API_KEY = "ai_api_key"
        private const val KEY_AI_MODEL = "ai_model"
        private const val KEY_BANNER_NOTIFY = "ai_banner_notify"

        // v1.23.0: Auto-Reply Bot (SMS + WhatsApp), Home widget visibility and
        // launcher aliases. All ride in a backup like the other bot/AI data.
        // v1.24.0: the study menu key (bot_menu_v123) is no longer read, and
        // bot_recent_v124 holds the duplicate-reply claims.
        private const val KEY_BOT_PROFILES = "bot_profiles_v123"
        private const val KEY_BOT_STATES = "bot_states_v123"
        private const val KEY_BOT_MEMORY = "bot_memory_v123"
        private const val KEY_BOT_LOGS = "bot_logs_v123"
        private const val KEY_BOT_RECENT = "bot_recent_v124"
        private const val KEY_WIDGET_VIS = "home_widget_visibility_v123"
        // v1.26.0: KEY_LAUNCHER_ALIASES ("launcher_aliases_v123") deleted
        // with the "Drawer Apps Entries" options in Settings > Widgets.

        // v1.25.0: Focus presets/sessions, AI-made content and notification texts.
        private const val KEY_FOCUS_PRESETS = "focus_presets_v125"
        private const val KEY_FOCUS_SESSIONS = "focus_sessions_v125"
        private const val KEY_AI_CONTENTS = "ai_contents_v125"
        private const val KEY_NOTIFICATION_TEXTS = "notification_texts_v125"

        // v1.27.0: Smart App Suggestion — mode, manual time windows and the
        // offline per-package per-hour launch counts. All ride in a backup
        // like every other preference (exportAllData dumps prefs.all).
        private const val KEY_SUGGESTION_MODE = "suggestion_mode_v127"
        private const val KEY_SUGGESTION_WINDOWS = "suggestion_windows_v127"
        private const val KEY_SUGGESTION_LAUNCHES = "suggestion_launches_v127"

        // v1.28.0: Smart Suggestion on/off, the one-time WebView → native
        // migration flag, the forced-on Date/Time widget defaults, and the
        // native Recharge / Expense data (same JSON shapes the HTML apps
        // stored in WebView localStorage).
        private const val KEY_SUGGESTIONS_ENABLED = "suggestions_enabled_v128"
        private const val KEY_WEBAPP_MIGRATION_DONE = "webapp_migration_done_v128"
        private const val KEY_WIDGET_DEFAULTS_V128 = "widget_defaults_applied_v128"
        private const val KEY_RECHARGE_MEMBERS = "recharge_members_v128"
        private const val KEY_EXPENSE_STATE = "expense_state_v128"

        /** Launch-history cap (v1.27.0): only the busiest hour buckets are kept. */
        private const val MAX_SUGGESTION_LAUNCH_BUCKETS = 300

        /** AI-made content cap (v1.25.0): only the newest blocks are kept. */
        const val MAX_AI_CONTENTS = 100

        /** Focus session cap (v1.25.0): only the newest sessions are kept. */
        const val MAX_FOCUS_SESSIONS = 500

        /** Bot memory and log caps (v1.23.0): only the newest entries are kept. */
        const val MAX_BOT_MEMORY = 200
        const val MAX_BOT_LOGS = 200

        /** Duplicate-reply claims (v1.24.0): both fingerprints live 60s. */
        private const val SENDER_CLAIM_WINDOW_MS = 60_000L
        private const val MAX_BOT_RECENT_CLAIMS = 100

        /** Guards [claimBotReply]: the SMS receiver and the notification
         * listener run on different threads and must not both win a claim. */
        private val claimLock = Any()

        /** How much of the conversation is kept. Older turns fall off the top. */
        const val MAX_AI_MESSAGES = 200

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
            KEY_AUTO_THEME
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
