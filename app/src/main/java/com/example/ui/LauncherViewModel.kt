package com.example.ui

import android.app.Application
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.model.AlertItem
import com.example.data.model.AiAttachment
import com.example.data.model.AiBanner
import com.example.data.model.AiChatSession
import com.example.data.model.AiContentBlock
import com.example.data.model.AiMemoryItem
import com.example.data.model.AiMessage
import com.example.data.model.ActiveFocusSession
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSession
import com.example.data.model.StudyClassRef
import com.example.data.model.BotLogEntry
import com.example.data.model.BotMemoryItem
import com.example.data.model.BotProfile
import com.example.data.model.CountdownItem
import com.example.data.model.ExpenseState
import com.example.data.model.RechargeHistoryEntry
import com.example.data.model.RechargeMember
import com.example.data.model.daysLeft
import com.example.data.model.todayIso
import com.example.data.model.AppGroup
import com.example.data.model.AppInfo
import com.example.data.model.ContactEntry
import com.example.data.model.DeviceFile
import com.example.data.model.FavoriteSlots
import com.example.data.model.LauncherApps
import com.example.data.model.ManualSuggestionWindow
import com.example.data.model.SuggestionItem
import com.example.data.model.SuggestionMode
import com.example.data.model.CardStats
import com.example.data.model.FlashcardItem
import com.example.data.model.StudyProgress
import com.example.data.model.StudyCourse
import com.example.data.model.StudyDueItem
import com.example.data.model.TaskItem
import com.example.data.model.GoalItem
import com.example.data.model.ComedyMovie
import com.example.data.model.ComedyMovies
import com.example.data.model.allClassRefs
import com.example.data.repository.AppRepository
import com.example.data.repository.AiClient
import com.example.data.repository.AssistantRepository
import com.example.data.repository.LauncherPreferences
import com.example.data.model.SubjectPlanSettings
import com.example.data.model.TimeTableSettings
import com.example.data.model.StudyPopupSettings
import com.example.service.AlertReminderScheduler
import com.example.service.AutoBackupScheduler
import com.example.service.AiContentNotifier
import com.example.service.BadgeListenerService
import com.example.service.BannerNotifier
import com.example.service.TaskReminderScheduler
import com.example.service.TodayReminderScheduler
import com.example.service.isBadgeListenerEnabled
import com.example.service.StudyPopupScheduler
import com.example.service.StudyReminderScheduler
import com.example.util.AppLock
import com.example.util.AiAction
import com.example.util.AiActions
import com.example.util.AiData
import com.example.util.AiPrompts
import com.example.util.ProgressCalc
import com.example.util.AutoBackup
import com.example.util.BackupSupport
import com.example.util.CardFileParser
import com.example.util.DailyFocus
import com.example.util.GoalProgress
import com.example.util.ShareApp
import com.example.util.TimeTablePlanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Which App Lock PIN dialog is up, if any (v1.14.0). */
sealed interface AppLockDialog {
    /** No PIN exists yet — set one, then lock this app. */
    data class SetupPin(val packageName: String) : AppLockDialog

    /** A locked app was tapped — verify the PIN, then launch it. */
    data class VerifyToLaunch(val app: AppInfo) : AppLockDialog

    /** Unlock was asked from the drawer sheet or the App Lock screen — verify first. */
    data class VerifyToUnlock(val packageName: String) : AppLockDialog

    /** Change the PIN — current PIN first, then the new one twice. */
    data object ChangePin : AppLockDialog
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appRepository = AppRepository(application)
    private val preferences = LauncherPreferences(application)

    private val _installedApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val installedApps: StateFlow<List<AppInfo>> = _installedApps.asStateFlow()

    // v1.28.1 hotfix: these two MUST live here, before the init block
    // below. init calls refreshSuggestions(), which touches both of them,
    // and Kotlin initialises properties in declaration order — when they
    // sat down at line ~1285 (after init), the init call hit them while
    // they were still null and the app crashed on every launch
    // (NullPointerException in refreshUsageAccess). v1.27.0 survived only
    // because its refreshSuggestions() returned early on the empty app
    // list before touching _suggestions; v1.28.0 added the
    // refreshUsageAccess() call first, so the crash fired every time,
    // on update and on fresh install alike.
    private val _suggestions = MutableStateFlow<List<SuggestionItem>>(emptyList())
    val suggestions: StateFlow<List<SuggestionItem>> = _suggestions.asStateFlow()

    private val _usageAccessGranted = MutableStateFlow(false)
    val usageAccessGranted: StateFlow<Boolean> = _usageAccessGranted.asStateFlow()

    /** True while the app list is (re)loading — screens show a loading sign, not an empty state. */
    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val isNightMode = preferences.isNightMode
    val favorites = preferences.favorites
    val groups = preferences.groups
    val autoThemeMode = preferences.autoThemeMode

    // Theme animations (v1.14.0): lighter Diwali effects, OFF by default.
    // (The Winter effects left with the Winter theme in v1.15.0.)
    val diwaliAnimationsEnabled = preferences.diwaliAnimations

    fun setDiwaliAnimationsEnabled(enabled: Boolean) = preferences.setDiwaliAnimations(enabled)

    // App Lock (v1.14.0): the locked apps, and whether a PIN exists yet.
    val lockedApps = preferences.lockedApps
    val hasAppLockPin: StateFlow<Boolean> = preferences.appLockPinHash
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), preferences.appLockPinHash.value.isNotEmpty())

    private val _appLockDialog = MutableStateFlow<AppLockDialog?>(null)
    val appLockDialog: StateFlow<AppLockDialog?> = _appLockDialog.asStateFlow()

    fun dismissAppLockDialog() {
        _appLockDialog.value = null
    }

    // Battery Saver state: the theme animations pause while it is on (v1.14.0).
    private val _isPowerSaveMode = MutableStateFlow(isPowerSaveModeNow())
    val isPowerSaveMode: StateFlow<Boolean> = _isPowerSaveMode.asStateFlow()

    private val powerSaveReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            _isPowerSaveMode.value = isPowerSaveModeNow()
        }
    }

    private fun isPowerSaveModeNow(): Boolean {
        val pm = getApplication<Application>().getSystemService(Context.POWER_SERVICE) as? PowerManager
        return pm?.isPowerSaveMode == true
    }

    override fun onCleared() {
        super.onCleared()
        try {
            getApplication<Application>().unregisterReceiver(powerSaveReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was never registered — nothing to undo.
        }
    }

    // SP Assistant (v1.12): search source toggles + phone data
    val searchContactsEnabled = preferences.searchContacts
    val searchFilesEnabled = preferences.searchFiles
    val searchCalcEnabled = preferences.searchCalc
    val searchWebEnabled = preferences.searchWeb
    val searchVoiceEnabled = preferences.searchVoice
    val searchHomeBarEnabled = preferences.searchHomeBar

    fun setSearchContactsEnabled(enabled: Boolean) = preferences.setSearchContacts(enabled)
    fun setSearchFilesEnabled(enabled: Boolean) = preferences.setSearchFiles(enabled)
    fun setSearchCalcEnabled(enabled: Boolean) = preferences.setSearchCalc(enabled)
    fun setSearchWebEnabled(enabled: Boolean) = preferences.setSearchWeb(enabled)
    fun setSearchVoiceEnabled(enabled: Boolean) = preferences.setSearchVoice(enabled)
    fun setSearchHomeBarEnabled(enabled: Boolean) = preferences.setSearchHomeBar(enabled)

    private val _contacts = MutableStateFlow<List<ContactEntry>>(emptyList())
    val contacts: StateFlow<List<ContactEntry>> = _contacts.asStateFlow()

    private val _fileHits = MutableStateFlow<List<DeviceFile>>(emptyList())
    val fileHits: StateFlow<List<DeviceFile>> = _fileHits.asStateFlow()

    /** True while the v1.13 storage walk is running for the current query. */
    private val _isSearchingFiles = MutableStateFlow(false)
    val isSearchingFiles: StateFlow<Boolean> = _isSearchingFiles.asStateFlow()

    private var fileSearchJob: Job? = null

    fun hasContactsPermission(): Boolean = ContextCompat.checkSelfPermission(
        getApplication(), android.Manifest.permission.READ_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED

    fun hasFilesPermission(): Boolean {
        val app = getApplication<Application>()
        return if (android.os.Build.VERSION.SDK_INT >= 33) {
            listOf(
                android.Manifest.permission.READ_MEDIA_IMAGES,
                android.Manifest.permission.READ_MEDIA_VIDEO,
                android.Manifest.permission.READ_MEDIA_AUDIO
            ).any {
                ContextCompat.checkSelfPermission(app, it) == PackageManager.PERMISSION_GRANTED
            }
        } else {
            @Suppress("DEPRECATION")
            ContextCompat.checkSelfPermission(
                app, android.Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /** Loads the address book in the background. Does nothing without the permission. */
    fun refreshContacts() {
        if (!hasContactsPermission()) return
        viewModelScope.launch {
            _contacts.value = withContext(Dispatchers.IO) {
                AssistantRepository.loadContacts(getApplication())
            }
        }
    }

    /** True when All Files Access is granted, so the storage walk can run. */
    fun hasAllFilesAccess(): Boolean = AssistantRepository.hasAllFilesAccess()

    /**
     * Debounced files search; results land in [fileHits]. The media-store results
     * come first (fast, indexed). When All Files Access is granted, an on-demand
     * directory walk follows and streams in everything the media store does not
     * index — documents above all — merged in and deduped (walk hits by path,
     * walk vs media store by name + size), capped at 50 files in total. Changing
     * the query cancels the walk.
     */
    fun searchFiles(query: String) {
        fileSearchJob?.cancel()
        _isSearchingFiles.value = false
        val mediaOk = hasFilesPermission()
        val walkOk = hasAllFilesAccess()
        if (query.trim().length < 2 || (!mediaOk && !walkOk)) {
            _fileHits.value = emptyList()
            return
        }
        fileSearchJob = viewModelScope.launch {
            delay(250)
            val app = getApplication<Application>()
            val merged = mutableListOf<DeviceFile>()
            if (mediaOk) {
                merged += withContext(Dispatchers.IO) {
                    AssistantRepository.searchFiles(app, query)
                }
                _fileHits.value = merged.toList()
            }
            if (walkOk) {
                _isSearchingFiles.value = true
                try {
                    withContext(Dispatchers.IO) {
                        AssistantRepository.walkFiles(app, query, FILE_RESULTS_CAP) { batch ->
                            // This batch is a later snapshot of the walk's own list:
                            // keep the genuinely new files, appended in walk order.
                            val knownPaths = merged.mapNotNull { it.path }.toHashSet()
                            val knownNameSize = merged
                                .map { it.name.lowercase() + "|" + it.sizeBytes }
                                .toHashSet()
                            val fresh = batch.filter { hit ->
                                if (merged.size >= FILE_RESULTS_CAP) return@filter false
                                val path = hit.path
                                (path == null || path !in knownPaths) &&
                                    (hit.name.lowercase() + "|" + hit.sizeBytes) !in knownNameSize
                            }
                            if (fresh.isNotEmpty()) {
                                merged += fresh
                                _fileHits.value = merged.take(FILE_RESULTS_CAP)
                            }
                        }
                    }
                } finally {
                    _isSearchingFiles.value = false
                }
            }
        }
    }
    val showTime = preferences.showTime
    val showDate = preferences.showDate
    val showAlerts = preferences.showAlerts
    val showTasks = preferences.showTasks
    val showStudyDue = preferences.showStudyDue
    val themeKey = preferences.themeKey
    val alerts = preferences.alerts
    val tasks = preferences.tasks

    // ---- Aaj ka Task (v1.19.4): today's picks, the streak and the focus timer.
    // The picks are task ids only, resolved against the same task list the Tasks
    // screen uses, so there is exactly one copy of every task. ----
    val todayPicks = preferences.todayPicks
    val streakBest = preferences.streakBest
    val focusTaskId = preferences.focusTaskId
    val focusEndsAtMillis = preferences.focusEndsAtMillis

    /** Today's picks as live tasks, in pick order. A deleted task simply drops out. */
    val todayPickTasks: StateFlow<List<TaskItem>> =
        combine(preferences.todayPicks, preferences.tasks) { ids, taskList ->
            ids.mapNotNull { id -> taskList.firstOrNull { it.id == id } }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** The streak to show: a broken streak reads 0, while the best record is kept. */
    val todayStreak: StateFlow<Int> =
        combine(preferences.streakCount, preferences.streakLastDay) { count, lastDay ->
            DailyFocus.effectiveStreak(
                lastCompletedDay = lastDay,
                streak = count,
                today = DailyFocus.dayKey(System.currentTimeMillis())
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _showTodayPicker = MutableStateFlow(false)
    val showTodayPicker: StateFlow<Boolean> = _showTodayPicker.asStateFlow()

    /** The film just unlocked by a pure task; null when no reward screen is up. */
    private val _unlockedReward = MutableStateFlow<ComedyMovie?>(null)
    val unlockedReward: StateFlow<ComedyMovie?> = _unlockedReward.asStateFlow()
    val autoNightMode = preferences.autoNightMode
    val nightStartMinutes = preferences.nightStartMinutes
    val nightEndMinutes = preferences.nightEndMinutes
    val timeTable = preferences.timeTable
    val flashcardBank = preferences.flashcardBank
    val popupSettings = preferences.popupSettings
    val hiddenApps = preferences.hiddenApps
    val vaultPin = preferences.vaultPin
    val autoBackupEnabled = preferences.autoBackupEnabled
    val backupFolderUri = preferences.backupFolderUri
    val lastBackupMillis = preferences.lastBackupMillis

    /**
     * Whether the stored backup folder can really be written to right now (v1.13):
     * stored Uri + live write grant + folder still exists. Recomputed whenever the
     * stored folder changes; screens use it to show the "folder not selected /
     * unavailable" hints instead of letting auto-backup fail silently.
     */
    private val _backupFolderValid = MutableStateFlow(false)
    val backupFolderValid: StateFlow<Boolean> = _backupFolderValid.asStateFlow()

    // Goals (regular activity tracker) + the calendar's cleared-event set
    val goals = preferences.goals
    val showGoalsWidget = preferences.showGoalsWidget
    val clearedCalendarEvents = preferences.clearedCalendarEvents

    // Study Manager tree
    val studyCourses: StateFlow<List<StudyCourse>> = preferences.studyCourses

    // Study classes overdue, due today, or due within the next 7 days (Home "Due" card)
    val studyDueItems: StateFlow<List<StudyDueItem>> = studyCourses
        .map { courses -> computeStudyDue(courses) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun computeStudyDue(courses: List<StudyCourse>): List<StudyDueItem> {
        val now = System.currentTimeMillis()
        val endOfWindow = endOfWindowMillis()
        val items = mutableListOf<StudyDueItem>()
        for (course in courses) {
            for (ref in course.allClassRefs()) {
                if (ref.clazz.isCompleted) continue
                val deadline = ref.clazz.deadlineMillis ?: continue
                val overdue = deadline < now
                val withinWindow = deadline in now..endOfWindow
                if (overdue || withinWindow) {
                    items.add(StudyDueItem("${ref.topic.name} · ${ref.clazz.name}", deadline, overdue))
                }
            }
        }
        return items.sortedBy { it.deadlineMillis }
    }

    /** End of the day six days from now, i.e. the last moment of the "next 7 days" window. */
    private fun endOfWindowMillis(): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 6)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    // Dialog & Sheet States
    private val _selectedAppForActions = MutableStateFlow<AppInfo?>(null)
    val selectedAppForActions: StateFlow<AppInfo?> = _selectedAppForActions.asStateFlow()

    private val _showAddFavoritesScreen = MutableStateFlow(false)
    val showAddFavoritesScreen: StateFlow<Boolean> = _showAddFavoritesScreen.asStateFlow()

    private val _showStudyManager = MutableStateFlow(false)
    val showStudyManager: StateFlow<Boolean> = _showStudyManager.asStateFlow()

    private val _showBackupRestore = MutableStateFlow(false)
    val showBackupRestore: StateFlow<Boolean> = _showBackupRestore.asStateFlow()

    private val _showThemesSheet = MutableStateFlow(false)
    val showThemesSheet: StateFlow<Boolean> = _showThemesSheet.asStateFlow()

    private val _showTimeTable = MutableStateFlow(false)
    val showTimeTable: StateFlow<Boolean> = _showTimeTable.asStateFlow()

    private val _showCalendar = MutableStateFlow(false)
    val showCalendar: StateFlow<Boolean> = _showCalendar.asStateFlow()

    private val _showGoals = MutableStateFlow(false)
    val showGoals: StateFlow<Boolean> = _showGoals.asStateFlow()

    // Alerts / Tasks screens (v1.16.0): standalone screens now, not Widgets sheet
    // sections. Named "...Screen" because showAlerts / setShowAlerts already mean
    // the Home widget's visibility toggle.
    private val _showAlertsScreen = MutableStateFlow(false)
    val showAlertsScreen: StateFlow<Boolean> = _showAlertsScreen.asStateFlow()

    private val _showTasksScreen = MutableStateFlow(false)
    val showTasksScreen: StateFlow<Boolean> = _showTasksScreen.asStateFlow()

    // What's New popup (v1.17.0): true when the app was updated since the popup
    // was last shown. Decided once in init; dismissing records the version.
    // v1.27.0: Settings > "What's New" reopens the same popup on demand —
    // [_whatsNewPreview] marks that reopen, so dismissing it records nothing.
    private val _showWhatsNew = MutableStateFlow(false)
    val showWhatsNew: StateFlow<Boolean> = _showWhatsNew.asStateFlow()
    private val _whatsNewPreview = MutableStateFlow(false)

    /** Reopens the current version's What's New popup from Settings (v1.27.0). */
    fun showWhatsNewAgain() {
        _whatsNewPreview.value = true
        _showWhatsNew.value = true
    }

    private val _showSupport = MutableStateFlow(false)
    val showSupport: StateFlow<Boolean> = _showSupport.asStateFlow()

    private val _showSearch = MutableStateFlow(false)
    val showSearch: StateFlow<Boolean> = _showSearch.asStateFlow()

    /**
     * Set when Search was opened from the Home bar's mic: Search starts voice
     * input the moment it opens. Consumed (reset) by the search screen itself.
     */
    private val _searchAutoVoice = MutableStateFlow(false)
    val searchAutoVoice: StateFlow<Boolean> = _searchAutoVoice.asStateFlow()

    private val _showTimeGate = MutableStateFlow(false)
    val showTimeGate: StateFlow<Boolean> = _showTimeGate.asStateFlow()

    private val _showAutoAnimations = MutableStateFlow(false)
    val showAutoAnimations: StateFlow<Boolean> = _showAutoAnimations.asStateFlow()

    fun setShowAutoAnimations(show: Boolean) {
        _showAutoAnimations.value = show
    }

    private val _showHiddenApps = MutableStateFlow(false)
    val showHiddenApps: StateFlow<Boolean> = _showHiddenApps.asStateFlow()

    private val _showAppLock = MutableStateFlow(false)
    val showAppLock: StateFlow<Boolean> = _showAppLock.asStateFlow()

    private val _hiddenAppsMode = MutableStateFlow(HiddenAppsMode.MANAGE)
    val hiddenAppsMode: StateFlow<HiddenAppsMode> = _hiddenAppsMode.asStateFlow()

    private val _showPractice = MutableStateFlow(false)
    val showPractice: StateFlow<Boolean> = _showPractice.asStateFlow()

    private val _backupMessage = MutableStateFlow<String?>(null)
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()

    // When set, the Home clock shows this time instead of the device time (the decoy).
    private val _clockOverride = MutableStateFlow<Long?>(null)
    val clockOverride: StateFlow<Long?> = _clockOverride.asStateFlow()
    private var clockOverrideJob: Job? = null

    /** A message to show when a time table could not be generated (e.g. not enough time). */
    private val _timeTableAlert = MutableStateFlow<String?>(null)
    val timeTableAlert: StateFlow<String?> = _timeTableAlert.asStateFlow()

    private val _showStudyPopups = MutableStateFlow(false)
    val showStudyPopups: StateFlow<Boolean> = _showStudyPopups.asStateFlow()

    private val _cardImportCount = MutableStateFlow<Int?>(null)
    val cardImportCount: StateFlow<Int?> = _cardImportCount.asStateFlow()

    private val _showCards = MutableStateFlow(false)
    val showCards: StateFlow<Boolean> = _showCards.asStateFlow()

    val cardStats: StateFlow<CardStats> = flashcardBank
        .map { cards ->
            val today = startOfToday()
            CardStats(
                total = cards.size,
                mastered = cards.count { it.locked },
                due = cards.count { !it.locked && (it.nextDueMillis == null || it.nextDueMillis <= System.currentTimeMillis()) },
                masteredToday = cards.count { it.masteredAtMillis != null && it.masteredAtMillis >= today }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CardStats())

    val studyProgress: StateFlow<StudyProgress> = studyCourses
        .map { courses ->
            var total = 0
            var done = 0
            for (course in courses) for (subject in course.subjects) for (topic in subject.topics) for (clazz in topic.classes) {
                total++
                if (clazz.isCompleted) done++
            }
            StudyProgress(completed = done, total = total)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudyProgress())

    // Filtered apps for the App Drawer (search only)
    val filteredApps: StateFlow<List<AppInfo>> =
        combine(_installedApps, _searchQuery) { apps, query ->
            if (query.isBlank()) apps
            else apps.filter { it.label.contains(query, ignoreCase = true) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // What the drawer and search actually show (hidden apps removed).
    val drawerApps: StateFlow<List<AppInfo>> =
        combine(_installedApps, preferences.hiddenApps) { apps, hidden ->
            if (hidden.isEmpty()) apps else apps.filter { it.packageName !in hidden }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Favorite apps for the Home Screen (installed apps + the 13 Launcher
    // apps, resolved by the same map — a Launcher app's "sp-launcher:<key>"
    // identity is looked up in LauncherApps, never in the package manager).
    val favoriteAppInfos: StateFlow<List<AppInfo>> =
        combine(_installedApps, favorites) { apps, favPkgs ->
            val appMap = (apps + LauncherApps.appInfos).associateBy { it.packageName }
            favPkgs.mapNotNull { appMap[it] }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Notification badges (v1.18.0): unread counts per package, from the
    // listener service. Gated on the user having granted Notification access
    // in system settings — until then (and if it is ever revoked) the map is
    // empty, so no badge can show.
    private val _badgeListenerEnabled = MutableStateFlow(false)
    val badgeListenerEnabled: StateFlow<Boolean> = _badgeListenerEnabled.asStateFlow()

    val badgeCounts: StateFlow<Map<String, Int>> =
        combine(BadgeListenerService.counts, _badgeListenerEnabled) { counts, enabled ->
            if (enabled) counts else emptyMap()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** Re-reads whether Notification access is granted (cheap Secure read). */
    fun refreshBadgeListenerState() {
        _badgeListenerEnabled.value = isBadgeListenerEnabled(getApplication())
    }

    init {
        loadApps()
        // v1.26.0: the "Drawer Apps Entries" options are gone, so no alias
        // entry may stay switched on — a previously enabled one would keep
        // showing its app in the drawer. Disabling is idempotent and cheap.
        disableLauncherAliasEntries()
        // Keep the backup-folder validity in step with the stored folder (the
        // validity check touches the content resolver, so it runs on IO).
        viewModelScope.launch {
            preferences.backupFolderUri.collect { uri ->
                _backupFolderValid.value = withContext(Dispatchers.IO) {
                    BackupSupport.isFolderValid(getApplication(), uri)
                }
            }
        }
        // Re-arm any pending Alerts and Study Manager reminders on launch.
        rescheduleAlertReminders()
        rescheduleStudyReminders()
        rescheduleTaskReminders()
        // Aaj ka Task (v1.19.4): arm today's morning and evening nudges.
        TodayReminderScheduler.reschedule(application)
        // What's New popup (v1.17.0): show it once when the app was updated.
        checkWhatsNew()
        // v1.27.0: Smart App Suggestion row — first compute from whatever
        // the app list already holds (cache); loadApps recomputes again.
        refreshSuggestions()
        // Notification badges (v1.18.0): is the listener granted?
        refreshBadgeListenerState()
        StudyPopupScheduler.reschedule(application, preferences.popupSettings.value)
        refreshAutoNightMode()
        // Watch Battery Saver so the theme animations can pause while it is on.
        getApplication<Application>().registerReceiver(
            powerSaveReceiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        )
    }

    private var lastAppsLoadMillis = 0L

    /**
     * Reloads the app list, but at most once every few seconds. onResume fires on every return
     * to the launcher (Home press, unlock, closing an app), and a full package-manager scan each
     * time is wasteful and can make the launcher feel sluggish.
     */
    fun refreshApps() {
        // Notification badges (v1.18.0): the user may have just come back from
        // the system Notification-access screen — re-read the grant every
        // resume, outside the app-list throttle below.
        refreshBadgeListenerState()
        // v1.28.0: same for Usage Access — the user may have just switched
        // it on in system settings, so re-read it and refresh the row.
        refreshUsageAccess()
        refreshSuggestions()
        // Aaj ka Task (v1.19.4): the launcher can stay open across midnight, so
        // today's picks are re-checked on every resume.
        preferences.refreshTodayIfNeeded()
        val now = System.currentTimeMillis()
        // A missing cache file means PackageChangedReceiver invalidated it after
        // an install / removal / change — refresh even inside the throttle window.
        if (_installedApps.value.isNotEmpty() && now - lastAppsLoadMillis < 5_000L &&
            appRepository.hasCachedApps()
        ) return
        loadApps()
    }

    fun loadApps() {
        lastAppsLoadMillis = System.currentTimeMillis()
        viewModelScope.launch {
            // Fast boot (v1.17.0): when this process has no list yet, show the
            // cached list instantly and refresh quietly underneath.
            if (_installedApps.value.isEmpty()) {
                val cached = appRepository.loadCachedApps()
                if (cached.isNotEmpty()) _installedApps.value = cached
            }
            // Only spin while there is nothing to show (first launch, or an
            // empty cache): a background refresh over a shown list stays silent.
            val needsSpinner = _installedApps.value.isEmpty()
            if (needsSpinner) _isLoadingApps.value = true
            val apps = try {
                appRepository.getInstalledApps()
            } finally {
                _isLoadingApps.value = false
            }
            _installedApps.value = apps
            appRepository.saveCachedApps(apps)

            // Prune groups and favourites against the FRESH scan (v1.18.0): an
            // app uninstalled while the launcher was running leaves ghost
            // entries otherwise. Never prune against the cached list — it can
            // lag behind installs.
            preferences.pruneUninstalledPackages(apps.map { it.packageName }.toSet())

            // v1.27.0: the fresh app list is what suggestions are picked
            // from — uninstalled apps drop out of the row here.
            refreshSuggestions()

            if (favorites.value.isEmpty() && apps.isNotEmpty()) {
                val preferredKeywords = listOf("phone", "message", "camera", "gallery", "chrome", "browser", "whatsapp", "music", "contact", "file")
                val seed = mutableListOf<String>()

                for (kw in preferredKeywords) {
                    val match = apps.firstOrNull {
                        it.label.contains(kw, ignoreCase = true) || it.packageName.contains(kw, ignoreCase = true)
                    }
                    if (match != null && !seed.contains(match.packageName)) {
                        seed.add(match.packageName)
                    }
                }

                if (seed.size < 6) {
                    for (app in apps) {
                        if (!seed.contains(app.packageName)) {
                            seed.add(app.packageName)
                            if (seed.size >= 8) break
                        }
                    }
                }
                preferences.saveFavorites(seed)
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setNightMode(enabled: Boolean) {
        preferences.setNightMode(enabled)
    }

    fun setAutoNightMode(enabled: Boolean) {
        preferences.setAutoNightMode(enabled)
        refreshAutoNightMode()
    }

    fun setNightWindow(startMinutes: Int, endMinutes: Int) {
        preferences.setNightWindow(startMinutes, endMinutes)
        refreshAutoNightMode()
    }

    /** Applies the auto night schedule. Does nothing when auto night is off. */
    fun refreshAutoNightMode() {
        if (!preferences.autoNightMode.value) return
        setNightMode(isNightNow())
    }

    private fun isNightNow(): Boolean {
        val now = java.util.Calendar.getInstance()
        val minutes = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE)
        val start = preferences.nightStartMinutes.value
        val end = preferences.nightEndMinutes.value
        return if (start <= end) minutes in start until end else (minutes >= start || minutes < end)
    }

    fun setShowTime(enabled: Boolean) {
        preferences.setShowTime(enabled)
    }

    fun setShowDate(enabled: Boolean) {
        preferences.setShowDate(enabled)
    }

    /** Date widget tap target (v1.15.0): false = in-app Calendar, true = system Calendar. */
    val dateOpensSystem = preferences.dateOpensSystem

    fun setDateOpensSystem(system: Boolean) {
        preferences.setDateOpensSystem(system)
    }

    fun setShowAlerts(enabled: Boolean) {
        preferences.setShowAlerts(enabled)
    }

    fun setShowTasks(enabled: Boolean) {
        preferences.setShowTasks(enabled)
    }

    fun setShowStudyDue(enabled: Boolean) {
        preferences.setShowStudyDue(enabled)
    }

    fun setTheme(key: String) {
        preferences.setTheme(key)
    }

    /** True when the favourites bar still has a free slot. */
    fun canAddFavorite(): Boolean = preferences.canAddFavorite()

    /** Returns false when the bar is already full (ten slots in v1.26.0). */
    fun addFavorite(packageName: String): Boolean = preferences.addFavorite(packageName)

    // ---- v1.26.0: favorites bar expansion + Launcher apps as favorites ----

    /** Whether the bar shows both rows (true) or just the first row (false). */
    val favoritesExpanded = preferences.favoritesExpanded

    fun setFavoritesExpanded(expanded: Boolean) = preferences.setFavoritesExpanded(expanded)

    /**
     * Adds one of the 13 Launcher apps (Settings > Apps) to the favorites
     * bar, as a one-tap shortcut to its screen. Returns false — and says so
     * in the undo bar — when the bar is already full (10 slots); nothing is
     * silently dropped. Already there counts as success. Removing the
     * favorite later never touches the app or its data: the shortcut is
     * only a "sp-launcher:<key>" entry in the favorites list.
     */
    fun addLauncherAppToFavorites(key: String): Boolean {
        val entry = LauncherApps.BY_KEY[key] ?: return false
        val packageName = LauncherApps.packageFor(key)
        if (packageName in preferences.favorites.value) return true
        val added = preferences.addFavorite(packageName)
        if (!added) {
            offerUndo("Favorites bar is full (${FavoriteSlots.MAX_SLOTS} slots)") { }
        } else {
            offerUndo("${entry.label} added to Favorites") { }
        }
        return added
    }

    /** Removes one of the 13 Launcher apps from the favorites bar (undo re-adds it). */
    fun removeLauncherAppFromFavorites(key: String) {
        val entry = LauncherApps.BY_KEY[key] ?: return
        val packageName = LauncherApps.packageFor(key)
        if (packageName !in preferences.favorites.value) return
        preferences.removeFavorite(packageName)
        offerUndo("${entry.label} removed from Favorites") {
            preferences.addFavorite(packageName)
        }
    }

    fun removeFavorite(packageName: String) {
        preferences.removeFavorite(packageName)
    }

    fun toggleFavorite(packageName: String): Boolean {
        val added = preferences.toggleFavorite(packageName)
        if (!added) {
            offerUndo("Favorites bar is full (${FavoriteSlots.MAX_SLOTS} slots)") { }
        }
        return added
    }

    fun reorderFavorites(newOrder: List<String>) {
        preferences.saveFavorites(newOrder)
    }

    // ---- App groups (favourites bar only) ----

    /** Returns false when the bar has no room for the new group. */
    /**
     * Creates a group and returns it (null only when no apps were picked). Placing the
     * group in the bar is the Favourites screen's job — it owns the bar's working copy.
     */
    fun addGroup(packages: List<String>): AppGroup? = preferences.addGroup(packages)

    fun updateGroup(group: AppGroup) = preferences.updateGroup(group)

    fun deleteGroup(groupId: String) = preferences.deleteGroup(groupId)

    fun setGroupPackages(groupId: String, packages: List<String>) =
        preferences.setGroupPackages(groupId, packages)

    // ---- Theme rotation ----

    fun setAutoThemeMode(mode: String) {
        preferences.setAutoThemeMode(mode)
        // Switching rotation on steps to the next palette straight away, so the change is
        // visible at once — the old clock-based pick landed on the same theme every time
        // it was switched on at the same time of day.
        if (mode != "off") advanceAutoTheme()
    }

    /**
     * Steps the palette forward once an hour or once a day, depending on the chosen mode.
     * Does nothing when rotation is off. Every palette takes part, Rainbow included
     * (v1.14.0 — Rainbow used to be left out; Winter merged into Ocean in v1.15.0).
     *
     * The step is measured from the last actual change, not read off the clock: the
     * pre-v1.11.5 version picked palette[hour % size] / palette[day-of-year % size], so
     * switching the feature on at the same time of day always set the same theme.
     */
    fun refreshAutoTheme() {
        val mode = preferences.autoThemeMode.value
        if (mode == "off") return
        val intervalMillis = if (mode == "hour") 3_600_000L else 86_400_000L
        val last = preferences.lastAutoThemeMillis()
        if (last == 0L) {
            preferences.setLastAutoThemeMillis(System.currentTimeMillis())
            return
        }
        if (System.currentTimeMillis() - last >= intervalMillis) advanceAutoTheme()
    }

        /** Moves to the palette entry after the current theme, and stamps the change. */
    private fun advanceAutoTheme() {
        val palette = ROTATING_THEMES
        val index = palette.indexOf(preferences.themeKey.value)
        // A theme outside the rotation restarts from the top (no theme is outside it now,
        // but the guard stays so a future palette cannot stall the rotation).
        val next = palette[(index + 1) % palette.size]
        preferences.setTheme(next)
        preferences.setLastAutoThemeMillis(System.currentTimeMillis())
    }

    fun addTask(text: String) {
        preferences.addTask(text)
    }

    fun toggleTask(id: String) {
        preferences.toggleTask(id)
        rescheduleTaskReminders()
        onTodayTaskToggled(id)
    }

    fun removeTask(id: String) {
        val index = preferences.tasks.value.indexOfFirst { it.id == id }
        val removed = if (index >= 0) preferences.tasks.value[index] else null
        TaskReminderScheduler.cancel(getApplication<Application>(), id)
        preferences.removeTask(id)
        rescheduleTaskReminders()
        if (removed != null) offerUndo("Task deleted") { preferences.restoreTask(removed, index) }
    }

    fun updateTask(id: String, text: String) {
        preferences.updateTask(id, text)
    }

    fun updateTaskItem(task: TaskItem) {
        preferences.updateTaskItem(task)
        rescheduleTaskReminders()
    }

    fun moveTask(id: String, direction: Int) {
        preferences.moveTask(id, direction)
    }

    // ---- Aaj ka Task (v1.19.4) ----

    fun setShowTodayPicker(show: Boolean) {
        _showTodayPicker.value = show
    }

    /** Saves today's 1-3 picks. Nothing else moves: the tasks stay where they are. */
    fun setTodayPicks(ids: List<String>) {
        preferences.setTodayPicks(ids)
    }

    /** Adds or removes one task from today's picks (Tasks screen and picker both use this). */
    fun toggleTodayPick(id: String): Boolean = preferences.toggleTodayPick(id)

    /** Starts a focus timer of [minutes] on one task, and arms the alarm that ends it. */
    fun startFocus(taskId: String, minutes: Int) {
        val endMillis = System.currentTimeMillis() + minutes * 60_000L
        preferences.saveFocus(taskId, endMillis, minutes)
        TodayReminderScheduler.scheduleFocusEnd(getApplication(), endMillis)
    }

    fun stopFocus() {
        preferences.saveFocus(null, 0L, 0)
        TodayReminderScheduler.cancelFocusEnd(getApplication())
    }

    fun dismissReward() {
        _unlockedReward.value = null
    }

    /**
     * What a tick on a task means for today (v1.19.4). The rules themselves live
     * in [LauncherPreferences.recordTaskCompletion], because the notification's
     * "Done" action ticks tasks too and both paths must behave the same. All this
     * adds is the reward screen: a film the user can actually see.
     */
    private fun onTodayTaskToggled(taskId: String) {
        val task = preferences.tasks.value.firstOrNull { it.id == taskId } ?: return
        if (!task.isCompleted) return

        // A timer on a task that is now done has nothing left to count.
        if (preferences.focusTaskId.value == taskId) stopFocus()

        val unlockedIndex = preferences.recordTaskCompletion(taskId) ?: return
        _unlockedReward.value = ComedyMovies.of(unlockedIndex)
    }

    // ---- Alerts (with optional reminders) ----

    fun addAlert(alert: AlertItem) {
        preferences.addAlert(alert)
        rescheduleAlertReminders()
    }

    fun updateAlert(alert: AlertItem) {
        preferences.updateAlert(alert)
        rescheduleAlertReminders()
    }

    fun removeAlert(id: String) {
        val index = preferences.alerts.value.indexOfFirst { it.id == id }
        val removed = if (index >= 0) preferences.alerts.value[index] else null
        AlertReminderScheduler.cancel(getApplication(), id)
        preferences.removeAlert(id)
        rescheduleAlertReminders()
        if (removed != null) offerUndo("Note deleted") { preferences.restoreAlert(removed, index) }
    }

    fun moveAlert(id: String, direction: Int) {
        preferences.moveAlert(id, direction)
    }

    fun setAlertPinned(id: String, pinned: Boolean) {
        preferences.setAlertPinned(id, pinned)
    }

    fun setAlertArchived(id: String, archived: Boolean) {
        preferences.setAlertArchived(id, archived)
    }

    fun selectAppForActions(app: AppInfo?) {
        _selectedAppForActions.value = app
    }

    fun setShowAddFavoritesScreen(show: Boolean) {
        _showAddFavoritesScreen.value = show
    }

    fun setShowStudyManager(show: Boolean) {
        _showStudyManager.value = show
    }

    fun setShowBackupRestore(show: Boolean) {
        _showBackupRestore.value = show
    }

    fun setShowThemesSheet(show: Boolean) {
        _showThemesSheet.value = show
    }

    fun setShowTimeTable(show: Boolean) {
        _showTimeTable.value = show
    }

    fun setShowCalendar(show: Boolean) {
        _showCalendar.value = show
    }

    fun setShowGoals(show: Boolean) {
        _showGoals.value = show
    }

    fun setShowAlertsScreen(show: Boolean) {
        _showAlertsScreen.value = show
    }

    /**
     * What's New (v1.17.0), decided once at launch. Fresh install (never shown,
     * stored 0, no user data yet): record the version silently, no popup.
     * Updated since the popup was last shown: show it once. Same or newer
     * version already shown (or a downgrade): nothing.
     *
     * v1.18.0 fix: the popup pref did not exist before 1.17.0, so every install
     * updated from an older version also reads "never shown" — and v1.17.0
     * treated that as a fresh install. Existing user data now tells the two
     * apart: data present means an update, so the popup shows.
     */
    private fun checkWhatsNew() {
        val lastShown = preferences.lastShownVersionCode.value
        val current = BuildConfig.VERSION_CODE
        when {
            lastShown == 0 && preferences.hasPreExistingData() -> _showWhatsNew.value = true
            lastShown == 0 -> preferences.setLastShownVersionCode(current)
            lastShown < current -> _showWhatsNew.value = true
        }
    }

    /** Dismissing the What's New popup records the version, so it never re-shows. */
    fun dismissWhatsNew() {
        if (_whatsNewPreview.value) {
            // v1.27.0: the Settings reopen is display-only — it changes no
            // shown-version state at all.
            _whatsNewPreview.value = false
            _showWhatsNew.value = false
            return
        }
        preferences.setLastShownVersionCode(BuildConfig.VERSION_CODE)
        _showWhatsNew.value = false
    }

    fun setShowTasksScreen(show: Boolean) {
        _showTasksScreen.value = show
    }

    fun setShowSupport(show: Boolean) {
        _showSupport.value = show
    }

    fun setShowSearch(show: Boolean) {
        _showSearch.value = show
        if (!show) _searchAutoVoice.value = false
    }

    /** Opens Search; [autoVoice] = true starts voice input as soon as it opens. */
    fun openSearch(autoVoice: Boolean) {
        _searchAutoVoice.value = autoVoice
        _showSearch.value = true
    }

    /** The search screen calls this once it has acted on the auto-voice request. */
    fun consumeSearchAutoVoice() {
        _searchAutoVoice.value = false
    }

    fun setShowTimeGate(show: Boolean) {
        _showTimeGate.value = show
    }

    fun setShowHiddenApps(show: Boolean) {
        _showHiddenApps.value = show
        if (!show) _hiddenAppsMode.value = HiddenAppsMode.MANAGE
    }

    fun setShowAppLock(show: Boolean) {
        _showAppLock.value = show
    }

    fun setShowPractice(show: Boolean) {
        _showPractice.value = show
    }

    // ---------------------------------------------------------------------
    // Goals (regular activity tracker)
    // ---------------------------------------------------------------------

    fun setShowGoalsWidget(enabled: Boolean) = preferences.setShowGoalsWidget(enabled)

    fun addGoal(goal: GoalItem) = preferences.addGoal(goal)

    fun updateGoal(goal: GoalItem) = preferences.updateGoal(goal)

    fun deleteGoal(id: String) {
        val index = preferences.goals.value.indexOfFirst { it.id == id }
        val removed = if (index >= 0) preferences.goals.value[index] else null
        preferences.deleteGoal(id)
        if (removed != null) offerUndo("Goal deleted") { preferences.restoreGoal(removed, index) }
    }

    /** One tap on a goal, from the Home widget or anywhere else. */
    fun tickGoal(id: String) {
        val goal = preferences.goals.value.firstOrNull { it.id == id } ?: return
        val updated = GoalProgress.tick(goal)
        if (updated == goal) return
        preferences.updateGoal(updated)
        offerUndo("${goal.title}: ${GoalProgress.formatValue(updated.currentValue)}") {
            preferences.updateGoal(goal)
        }
    }

    /** Zeroes a goal's current progress but keeps its lifetime total. */
    fun resetGoal(id: String) {
        val goal = preferences.goals.value.firstOrNull { it.id == id } ?: return
        if (goal.currentValue == 0.0) return
        preferences.updateGoal(goal.copy(currentValue = 0.0))
        offerUndo("${goal.title} reset") { preferences.updateGoal(goal) }
    }

    /** Takes the last tap back (the undo bar's job, but also usable directly). */
    fun undoGoalTick(id: String) {
        val goal = preferences.goals.value.firstOrNull { it.id == id } ?: return
        preferences.updateGoal(GoalProgress.undo(goal))
    }

    // ---------------------------------------------------------------------
    // Calendar: open a screen from an event, and clear an event
    // ---------------------------------------------------------------------

    /** The calendar overlay closes first, so the target screen is not drawn underneath it. */
    fun openStudyManagerFromCalendar() {
        _showCalendar.value = false
        _showStudyManager.value = true
    }

    fun openStudyPopupsFromCalendar() {
        _showCalendar.value = false
        _showStudyPopups.value = true
    }

    /** The Alerts screen owns note reminders. */
    fun openAlertsFromCalendar() {
        _showCalendar.value = false
        _showAlertsScreen.value = true
    }

    /** The Tasks screen owns task due dates and reminders. */
    fun openTasksFromCalendar() {
        _showCalendar.value = false
        _showTasksScreen.value = true
    }

    /** Hides one event from the calendar. The item itself is untouched. */
    fun clearCalendarEvent(key: String) {
        preferences.clearCalendarEvent(key)
        offerUndo("Removed from calendar") { preferences.unclearCalendarEvent(key) }
    }

    // ---- flashcards: manual practice ----

    /** Grades a card from the Practice screen, using the same logic as the popups. */
    fun markCard(id: String, correct: Boolean) {
        val card = preferences.flashcardBank.value.firstOrNull { it.id == id } ?: return
        preferences.updateCard(com.example.util.SpacedRepetition.apply(card, correct))
    }

    // ---- auto-backup ----

    fun setAutoBackupEnabled(enabled: Boolean) {
        preferences.setAutoBackupEnabled(enabled)
        AutoBackupScheduler.reschedule(getApplication<Application>(), enabled)
    }

    fun setBackupFolderUri(uri: String?) {
        preferences.setBackupFolderUri(uri)
    }

    fun clearBackupMessage() {
        _backupMessage.value = null
    }

    fun runBackupNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val folder = preferences.backupFolderUri.value
            _backupMessage.value = when {
                folder.isNullOrBlank() ->
                    "No backup folder selected. Choose a folder first."
                !BackupSupport.isFolderValid(getApplication(), folder) ->
                    "Backup folder is not available (permission lost or folder deleted). Choose the folder again."
                AutoBackup.perform(getApplication(), preferences) -> "Backup saved."
                else -> "Backup failed. Choose the folder again and try once more."
            }
        }
    }

    // ---- hidden apps / vault ----

    fun setAppHidden(packageName: String, hidden: Boolean) {
        preferences.setAppHidden(packageName, hidden)
    }

    /**
     * Stores the vault PIN. It is always kept as exactly four digits, so a PIN such as 0078
     * still matches when it is typed back in.
     */
    fun setVaultPin(pin: String) {
        val digits = pin.filter { it.isDigit() }.take(4)
        if (digits.length != 4) return
        preferences.setVaultPin(digits)
    }

    /** True when [typed] is the vault PIN. Spaces and stray characters are ignored. */
    fun checkVaultPin(typed: String): Boolean {
        val digits = typed.filter { it.isDigit() }
        return digits.isNotEmpty() && digits == preferences.vaultPin.value.filter { it.isDigit() }
    }

    /** Hidden apps, resolved to full [AppInfo]s (used by the LAUNCH tab). */
    val hiddenAppInfos: StateFlow<List<AppInfo>> =
        combine(_installedApps, preferences.hiddenApps) { apps, hidden ->
            apps.filter { it.packageName in hidden }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setHiddenAppsMode(mode: HiddenAppsMode) {
        _hiddenAppsMode.value = mode
    }

    /** Pins the Home clock to [hour]:[minute] for 30 seconds (the decoy), then it reverts. */
    fun setClockOverride(hour: Int, minute: Int) {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        _clockOverride.value = cal.timeInMillis
        clockOverrideJob?.cancel()
        clockOverrideJob = viewModelScope.launch {
            delay(30_000)
            _clockOverride.value = null
        }
    }

    fun setShowStudyPopups(show: Boolean) {
        _showStudyPopups.value = show
    }

    // ---- Smart App Suggestion (v1.27.0, real UsageStats from v1.28.0) ----
    //
    // The 3rd Favorites row ("SUGGESTED FOR YOU", 5 slots). Rows 1 and 2
    // are never touched by this — only this row is recomputed. Auto scores
    // REAL usage from UsageStatsManager: foreground time over the last 7
    // days, with a bonus for apps used in the last 24 hours. That needs
    // the Usage Access system permission (PACKAGE_USAGE_STATS in the
    // manifest + the AppOps OPSTR_GET_USAGE_STATS grant, switched on in
    // system settings from Settings > Smart Suggestions). Without the
    // grant Auto shows a prompt card instead of wrong suggestions — never
    // an empty row pretending nothing is used. Manual windows covering
    // right now win over Auto, and Auto fills the row when no manual
    // window covers now. Hidden apps CAN be suggested (frozen, PIN /
    // fingerprint to open); they are only ever excluded from the
    // Favorites pickers, never here. Apps already in rows 1–2 (bar slots
    // or inside a group) are never suggested again, uninstalled apps drop
    // out on the next refresh, and the launcher itself is never suggested.
    // Everything is offline: usage stats are read on the phone and never
    // leave it. The v1.27.0 launcher-recorded launch counts are no longer
    // scored (they only ever saw launches made through this launcher).

    val suggestionMode = preferences.suggestionMode
    val suggestionWindows = preferences.suggestionWindows
    val suggestionsEnabled = preferences.suggestionsEnabled

    fun setSuggestionsEnabled(enabled: Boolean) {
        preferences.setSuggestionsEnabled(enabled)
        refreshSuggestions()
    }

    /**
     * True when the system Usage Access grant is on for this app — the
     * AppOps check, not a manifest flag: PACKAGE_USAGE_STATS is a
     * system-level permission the user switches on in Settings, so the
     * grant has to be re-read whenever the user may just have come back
     * from that screen (refreshApps does it on every resume).
     */
    fun hasUsageAccess(): Boolean {
        val appOps = getApplication<Application>()
            .getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), getApplication<Application>().packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), getApplication<Application>().packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Re-reads the Usage Access grant (cheap — call on resume). */
    fun refreshUsageAccess() {
        _usageAccessGranted.value = hasUsageAccess()
    }

    /** Opens the system Usage Access screen for this app. */
    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Usage Access settings nahi khul payi", Toast.LENGTH_SHORT).show()
        }
    }

    fun setSuggestionMode(mode: SuggestionMode) {
        preferences.setSuggestionMode(mode)
        refreshSuggestions()
    }

    fun addSuggestionWindow(window: ManualSuggestionWindow) {
        preferences.addSuggestionWindow(window)
        refreshSuggestions()
    }

    fun deleteSuggestionWindow(id: String) {
        preferences.deleteSuggestionWindow(id)
        refreshSuggestions()
    }

    fun refreshSuggestions(nowMillis: Long = System.currentTimeMillis()) {
        val apps = _installedApps.value
        if (apps.isEmpty() || !preferences.suggestionsEnabled.value) {
            _suggestions.value = emptyList()
            return
        }
        // v1.28.1: this stays AFTER the early return above. At ViewModel
        // init the app list is still empty, so init's refreshSuggestions()
        // must never reach the Usage Access check first — that ordering
        // is what crashed v1.28.0 on every launch.
        refreshUsageAccess()
        val selfPackage = getApplication<Application>().packageName
        val hidden = preferences.hiddenApps.value
        val inFavorites = preferences.favorites.value.toSet() +
            preferences.groups.value.flatMap { it.packages }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minuteOfDay = hour * 60 + cal.get(Calendar.MINUTE)
        val appMap = apps.associateBy { it.packageName }

        // Manual first: windows covering right now, in the order the user
        // listed their apps. Manual never blocks Auto — when no window
        // covers now, Auto fills the row instead.
        val manualPackages = if (preferences.suggestionMode.value == SuggestionMode.MANUAL) {
            preferences.suggestionWindows.value
                .filter { minuteOfDay in it.startMinutes until it.endMinutes }
                .flatMap { it.packages }
                .distinct()
        } else {
            emptyList()
        }

        val picked: List<String> = if (manualPackages.isNotEmpty()) {
            manualPackages
        } else if (!_usageAccessGranted.value) {
            // Auto without the grant: no suggestions at all. Home shows
            // the "Usage access dein" prompt card instead of this row.
            emptyList()
        } else {
            autoPackagesFromUsageStats(nowMillis)
        }

        _suggestions.value = picked
            .filter { it in appMap && it !in inFavorites && it != selfPackage }
            .distinct()
            .take(5)
            .mapNotNull { pkg -> appMap[pkg]?.let { SuggestionItem(it, pkg in hidden) } }
    }

    /**
     * Auto scoring from real usage: foreground time over the last 7 days
     * per package, plus a 1-hour bonus for apps used in the last 24 hours
     * so a just-used app outranks one that was heavy last week. Only
     * packages with actual foreground time are ever picked — an app that
     * was never opened is never suggested.
     */
    private fun autoPackagesFromUsageStats(nowMillis: Long): List<String> {
        val usageStats = try {
            getApplication<Application>()
                .getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        val start = nowMillis - 7L * 24 * 60 * 60 * 1000
        val stats = try {
            usageStats.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, nowMillis)
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        val dayAgo = nowMillis - 24L * 60 * 60 * 1000
        return stats
            .filter { it.totalTimeInForeground > 0 }
            .map { stat ->
                val recentBonus = if (stat.lastTimeUsed >= dayAgo) 3_600_000L else 0L
                stat.packageName to (stat.totalTimeInForeground + recentBonus)
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    // Smart App Launching (no usage limits any more — just launch, unless the app is locked)
    fun launchApp(app: AppInfo) {
        // v1.26.0: a Launcher app is not an installed app — its tap opens
        // its screen inside this launcher (Ai Chats opens the AI chat in
        // one tap), never through the PackageManager.
        LauncherApps.entryFor(app.packageName)?.let { entry ->
            openDeepLink(entry.screen)
            return
        }
        if (app.packageName in preferences.lockedApps.value) {
            _appLockDialog.value = AppLockDialog.VerifyToLaunch(app)
            return
        }
        // v1.28.0: Auto suggestions read real UsageStats now, so launches
        // no longer need recording here; the row refreshes all the same.
        refreshSuggestions()
        appRepository.launchApp(app.packageName)
    }

    /** Called by the PIN dialog after a correct PIN for a launch. */
    fun launchLockedApp(app: AppInfo) {
        _appLockDialog.value = null
        refreshSuggestions()
        appRepository.launchApp(app.packageName)
    }

    // ---------------------------------------------------------------------
    // App Lock (v1.14.0)
    // ---------------------------------------------------------------------

    /** From the drawer long-press sheet: lock this app, asking for a PIN first if none exists. */
    fun requestLockApp(packageName: String) {
        if (preferences.appLockPinHash.value.isEmpty()) {
            _appLockDialog.value = AppLockDialog.SetupPin(packageName)
        } else {
            preferences.setAppLocked(packageName, true)
            offerUndo("App locked") { preferences.setAppLocked(packageName, false) }
        }
    }

    /** From the drawer sheet or the App Lock screen: unlocking needs the current PIN first. */
    fun requestUnlockApp(packageName: String) {
        _appLockDialog.value = AppLockDialog.VerifyToUnlock(packageName)
    }

    fun requestChangeAppLockPin() {
        _appLockDialog.value = AppLockDialog.ChangePin
    }

    /** Saves a new PIN (hash only) and locks the app the setup started from. */
    fun saveAppLockPinAndLock(pin: String, packageName: String) {
        if (!AppLock.isValidPin(pin)) return
        preferences.setAppLockPinHash(AppLock.hashPin(pin))
        preferences.setAppLocked(packageName, true)
        _appLockDialog.value = null
        offerUndo("App locked") { preferences.setAppLocked(packageName, false) }
    }

    /** True when the typed PIN matches the stored hash. */
    fun verifyAppLockPin(pin: String): Boolean =
        AppLock.pinMatches(pin, preferences.appLockPinHash.value)

    /**
     * Submits a typed PIN for the verify dialog that is up (launch or unlock).
     * Returns true when it was accepted — the dialog closes and the action runs.
     * Returns false on a wrong PIN; the dialog stays up and shows the error.
     */
    fun submitAppLockPin(pin: String): Boolean {
        return when (val d = _appLockDialog.value) {
            is AppLockDialog.VerifyToLaunch -> {
                if (!verifyAppLockPin(pin)) return false
                launchLockedApp(d.app)
                true
            }
            is AppLockDialog.VerifyToUnlock -> {
                if (!verifyAppLockPin(pin)) return false
                unlockAppAfterPin(d.packageName)
                true
            }
            else -> false
        }
    }

    /**
     * Fingerprint success (v1.17.0): runs the pending verify action exactly as a
     * correct PIN would — launch the locked app, or unlock it. Only valid while
     * a verify dialog is up; anything else returns false.
     */
    fun submitAppLockBiometric(): Boolean {
        return when (val d = _appLockDialog.value) {
            is AppLockDialog.VerifyToLaunch -> {
                launchLockedApp(d.app)
                true
            }
            is AppLockDialog.VerifyToUnlock -> {
                unlockAppAfterPin(d.packageName)
                true
            }
            else -> false
        }
    }

    /** Unlocks after a verified PIN. */
    fun unlockAppAfterPin(packageName: String) {
        preferences.setAppLocked(packageName, false)
        _appLockDialog.value = null
        offerUndo("App unlocked") { preferences.setAppLocked(packageName, true) }
    }

    /** Changes the PIN after the current one was verified (hash only — the PIN is never stored). */
    fun changeAppLockPin(newPin: String) {
        if (!AppLock.isValidPin(newPin)) return
        val oldHash = preferences.appLockPinHash.value
        preferences.setAppLockPinHash(AppLock.hashPin(newPin))
        _appLockDialog.value = null
        offerUndo("PIN changed") { preferences.setAppLockPinHash(oldHash) }
    }

    fun openAppInfo(packageName: String) {
        appRepository.openAppInfo(packageName)
    }

    fun uninstallApp(packageName: String) {
        appRepository.uninstallApp(packageName)
    }

    /** Shares an app's APK via the system share sheet (v1.18.0). */
    fun shareApp(packageName: String, appLabel: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                ShareApp.share(getApplication(), packageName, appLabel)
            }
            if (!ok) {
                Toast.makeText(
                    getApplication(),
                    "Could not share this app",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // ---------------------------------------------------------------------
    // Study Manager
    // ---------------------------------------------------------------------

    // A freshly added course/subject/topic/class never carries a Reminder or Deadline, so there
    // is nothing to (re)schedule — skipping that work is what keeps adding instant.

    fun addStudyCourse(name: String) {
        preferences.addStudyCourse(name)
    }

    fun addStudySubject(courseId: String, name: String) {
        preferences.addStudySubject(courseId, name)
    }

    fun addStudyTopic(courseId: String, subjectId: String, name: String) {
        preferences.addStudyTopic(courseId, subjectId, name)
    }

    fun addStudyClass(courseId: String, subjectId: String, topicId: String, name: String) {
        preferences.addStudyClass(courseId, subjectId, topicId, name)
    }

    fun toggleStudyClass(courseId: String, subjectId: String, topicId: String, classId: String) {
        preferences.toggleStudyClass(courseId, subjectId, topicId, classId)
        rescheduleStudyReminders()
    }

    /** Clears every study task's Reminder & Deadline (backs the Study Manager "Clean" button). */
    fun clearAllStudySchedules() {
        preferences.clearAllStudySchedules()
        rescheduleStudyReminders()
    }

    fun deleteStudyCourse(courseId: String) {
        val index = preferences.studyCourses.value.indexOfFirst { it.id == courseId }
        val removed = if (index >= 0) preferences.studyCourses.value[index] else null
        preferences.deleteStudyCourse(courseId)
        rescheduleStudyReminders()
        if (removed != null) offerUndo("Course deleted") { preferences.restoreStudyCourse(removed, index) }
    }

    fun deleteStudySubject(courseId: String, subjectId: String) {
        val course = preferences.studyCourses.value.firstOrNull { it.id == courseId }
        val index = course?.subjects?.indexOfFirst { it.id == subjectId } ?: -1
        val removed = if (index >= 0) course?.subjects?.get(index) else null
        preferences.deleteStudySubject(courseId, subjectId)
        rescheduleStudyReminders()
        if (removed != null) offerUndo("Subject deleted") { preferences.restoreStudySubject(courseId, removed, index) }
    }

    fun deleteStudyTopic(courseId: String, subjectId: String, topicId: String) {
        val subject = preferences.studyCourses.value.firstOrNull { it.id == courseId }
            ?.subjects?.firstOrNull { it.id == subjectId }
        val index = subject?.topics?.indexOfFirst { it.id == topicId } ?: -1
        val removed = if (index >= 0) subject?.topics?.get(index) else null
        preferences.deleteStudyTopic(courseId, subjectId, topicId)
        rescheduleStudyReminders()
        if (removed != null) offerUndo("Topic deleted") {
            preferences.restoreStudyTopic(courseId, subjectId, removed, index)
        }
    }

    fun deleteStudyClass(courseId: String, subjectId: String, topicId: String, classId: String) {
        val topic = preferences.studyCourses.value.firstOrNull { it.id == courseId }
            ?.subjects?.firstOrNull { it.id == subjectId }
            ?.topics?.firstOrNull { it.id == topicId }
        val index = topic?.classes?.indexOfFirst { it.id == classId } ?: -1
        val removed = if (index >= 0) topic?.classes?.get(index) else null
        preferences.deleteStudyClass(courseId, subjectId, topicId, classId)
        rescheduleStudyReminders()
        if (removed != null) offerUndo("Class deleted") {
            preferences.restoreStudyClass(courseId, subjectId, topicId, removed, index)
        }
    }

    // ---- Drag & drop reordering (moves an item among its siblings) ----

    fun moveStudyCourse(courseId: String, direction: Int) = preferences.moveStudyCourse(courseId, direction)

    fun moveStudySubject(courseId: String, subjectId: String, direction: Int) =
        preferences.moveStudySubject(courseId, subjectId, direction)

    fun moveStudyTopic(courseId: String, subjectId: String, topicId: String, direction: Int) =
        preferences.moveStudyTopic(courseId, subjectId, topicId, direction)

    fun moveStudyClass(courseId: String, subjectId: String, topicId: String, classId: String, direction: Int) =
        preferences.moveStudyClass(courseId, subjectId, topicId, classId, direction)

    fun setStudyTopicSchedule(
        courseId: String, subjectId: String, topicId: String,
        deadlineMillis: Long?, alertMillis: Long?
    ) {
        preferences.setStudyTopicSchedule(courseId, subjectId, topicId, deadlineMillis, alertMillis)
        rescheduleStudyReminders()
    }

    fun setStudyClassSchedule(
        courseId: String, subjectId: String, topicId: String, classId: String,
        deadlineMillis: Long?, alertMillis: Long?
    ) {
        preferences.setStudyClassSchedule(courseId, subjectId, topicId, classId, deadlineMillis, alertMillis)
        rescheduleStudyReminders()
    }

    fun renameStudyCourse(courseId: String, name: String) = preferences.renameStudyCourse(courseId, name)

    fun renameStudySubject(courseId: String, subjectId: String, name: String) =
        preferences.renameStudySubject(courseId, subjectId, name)

    fun renameStudyTopic(courseId: String, subjectId: String, topicId: String, name: String) =
        preferences.renameStudyTopic(courseId, subjectId, topicId, name)

    fun renameStudyClass(courseId: String, subjectId: String, topicId: String, classId: String, name: String) =
        preferences.renameStudyClass(courseId, subjectId, topicId, classId, name)

    // ---------------------------------------------------------------------
    // Quick Time Table
    // ---------------------------------------------------------------------

    fun setTimeTableWindow(startMinutes: Int, endMinutes: Int) {
        val s = preferences.timeTable.value
        preferences.saveTimeTable(s.copy(windowStartMinutes = startMinutes, windowEndMinutes = endMinutes))
    }

    fun setTimeTableDays(days: Int) {
        val s = preferences.timeTable.value
        preferences.saveTimeTable(s.copy(days = days.coerceIn(1, 7)))
    }

    fun setSubjectPlan(subjectId: String, durationMinutes: Int, restMinutes: Int, sessionsPerDay: Int) {
        val s = preferences.timeTable.value
        val updated = s.subjectSettings.toMutableMap()
        updated[subjectId] = SubjectPlanSettings(
            durationMinutes = durationMinutes,
            restMinutes = restMinutes,
            sessionsPerDay = sessionsPerDay.coerceIn(1, 3)
        )
        preferences.saveTimeTable(s.copy(subjectSettings = updated))
    }

    fun generateTimeTable() {
        val settings = preferences.timeTable.value
        val courses = preferences.studyCourses.value
        if (courses.isEmpty()) {
            _timeTableAlert.value = "Add a course and a subject in Study Manager first."
            return
        }
        val result = TimeTablePlanner.generate(
            courses = courses,
            previousClassIds = settings.generatedClassIds.toSet(),
            settings = settings,
            todayStartMillis = startOfToday()
        )
        if (result.error != null) {
            // Not enough time — leave the existing plan untouched and surface the calculation.
            _timeTableAlert.value = result.error
            return
        }
        preferences.saveStudyCourses(result.courses)
        preferences.saveTimeTable(
            settings.copy(entries = result.entries, generatedClassIds = result.generatedClassIds)
        )
        _timeTableAlert.value = null
        rescheduleStudyReminders()
    }

    fun dismissTimeTableAlert() {
        _timeTableAlert.value = null
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // ---------------------------------------------------------------------
    // Study Popups
    // ---------------------------------------------------------------------

    private fun savePopupSettings(s: StudyPopupSettings) {
        preferences.savePopupSettings(s)
        StudyPopupScheduler.reschedule(getApplication<Application>(), s)
    }

    fun setPopupEnabled(enabled: Boolean) =
        savePopupSettings(preferences.popupSettings.value.copy(enabled = enabled))

    fun setPopupWindow(startMinutes: Int, endMinutes: Int) =
        savePopupSettings(preferences.popupSettings.value.copy(startMinutes = startMinutes, stopMinutes = endMinutes))

    fun setPopupInterval(minutes: Int) =
        savePopupSettings(preferences.popupSettings.value.copy(intervalMinutes = minutes))

    /** Reads one or more card files (JSON) and adds every card it finds. */
    fun importCardFiles(uris: List<Uri>) {
        viewModelScope.launch {
            val existing = preferences.flashcardBank.value.toMutableList()
            var added = 0
            for (uri in uris) {
                val text = withContext(Dispatchers.IO) {
                    try {
                        getApplication<Application>().contentResolver.openInputStream(uri)
                            ?.use { it.readBytes().decodeToString() }
                    } catch (_: Exception) { null }
                } ?: continue
                val deck = displayName(uri) ?: "file"
                val cards = CardFileParser.parse(text, deck)
                existing.addAll(cards)
                added += cards.size
            }
            if (added > 0) preferences.saveFlashcardBank(existing)
            _cardImportCount.value = added
        }
    }

    fun clearCards() {
        preferences.saveFlashcardBank(emptyList())
        _cardImportCount.value = null
    }

    fun setShowCards(show: Boolean) {
        _showCards.value = show
    }

    fun updateCard(card: FlashcardItem) {
        preferences.updateCard(card)
    }

    fun deleteCard(id: String) {
        val index = preferences.flashcardBank.value.indexOfFirst { it.id == id }
        val removed = if (index >= 0) preferences.flashcardBank.value[index] else null
        preferences.deleteCard(id)
        if (removed != null) offerUndo("Card deleted") { preferences.restoreCard(removed, index) }
    }

    /** Turns a whole deck on or off for the popups. */
    fun setDeckEnabled(deck: String, enabled: Boolean) {
        val s = preferences.popupSettings.value
        val disabled = s.disabledDecks.toMutableList()
        if (enabled) {
            disabled.remove(deck)
        } else if (!disabled.contains(deck)) {
            disabled.add(deck)
        }
        savePopupSettings(s.copy(disabledDecks = disabled))
    }

    private fun displayName(uri: Uri): String? = try {
        getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { cur ->
            val idx = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cur.moveToFirst()) cur.getString(idx) else null
        }
    } catch (_: Exception) { null }

    private var studyRescheduleJob: Job? = null
    private var alertRescheduleJob: Job? = null
    private var taskRescheduleJob: Job? = null

    /**
     * (Re)arms the Study Manager alarms. This walks every task and touches the AlarmManager, so
     * it runs off the main thread and debounces bursts of edits — doing it inline on the main
     * thread is what made adding / completing a class feel laggy.
     */
    private fun rescheduleStudyReminders() {
        studyRescheduleJob?.cancel()
        studyRescheduleJob = viewModelScope.launch(Dispatchers.Default) {
            delay(150)
            StudyReminderScheduler.rescheduleAll(getApplication<Application>(), preferences.studyCourses.value)
        }
    }

    /** Same as [rescheduleStudyReminders]: off the main thread, and debounced. */
    private fun rescheduleAlertReminders() {
        alertRescheduleJob?.cancel()
        alertRescheduleJob = viewModelScope.launch(Dispatchers.Default) {
            delay(150)
            AlertReminderScheduler.rescheduleAll(getApplication<Application>(), preferences.alerts.value)
        }
    }

    /** Same as [rescheduleStudyReminders]: off the main thread, and debounced. */
    private fun rescheduleTaskReminders() {
        taskRescheduleJob?.cancel()
        taskRescheduleJob = viewModelScope.launch(Dispatchers.Default) {
            delay(150)
            TaskReminderScheduler.rescheduleAll(getApplication<Application>(), preferences.tasks.value)
        }
    }

    // ---------------------------------------------------------------------
    // Undo (delete-undo snackbar)
    // ---------------------------------------------------------------------

    private val _undoMessage = MutableStateFlow<String?>(null)
    val undoMessage: StateFlow<String?> = _undoMessage.asStateFlow()
    private var lastUndo: (() -> Unit)? = null
    private var undoTimerJob: Job? = null

    private fun offerUndo(message: String, restore: () -> Unit) {
        lastUndo = restore
        // null then the message, so the bar re-shows even when the text is identical.
        _undoMessage.value = null
        _undoMessage.value = message
        // The bar hides itself after a few seconds. The timer lives here (not in the UI) so it
        // behaves the same whether the bar is drawn on the main screen or inside the sheet.
        undoTimerJob?.cancel()
        undoTimerJob = viewModelScope.launch {
            delay(4_000)
            lastUndo = null
            _undoMessage.value = null
        }
    }

    fun performUndo() {
        undoTimerJob?.cancel()
        lastUndo?.invoke()
        lastUndo = null
        _undoMessage.value = null
    }

    fun clearUndo() {
        undoTimerJob?.cancel()
        lastUndo = null
        _undoMessage.value = null
    }

    // ---------------------------------------------------------------------
    // v1.21.0: countdowns, banners and the AI chat
    // ---------------------------------------------------------------------

    val countdowns: StateFlow<List<CountdownItem>> = preferences.countdowns
    val aiBanners: StateFlow<List<AiBanner>> = preferences.aiBanners
    val aiMessages: StateFlow<List<AiMessage>> = preferences.aiMessages
    val aiEnabled: StateFlow<Boolean> = preferences.aiEnabled
    val aiApiKey: StateFlow<String> = preferences.aiApiKey
    val aiModel: StateFlow<String> = preferences.aiModel
    val bannerNotifications: StateFlow<Boolean> = preferences.bannerNotifications

    /** The banners Home shows (v1.22.0: several, in the stored order). */
    val homeBanners: StateFlow<List<AiBanner>> =
        combine(preferences.aiBanners, preferences.homeBannerIds) { banners, ids ->
            ids.mapNotNull { id -> banners.firstOrNull { it.id == id } }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Backwards-compatible single banner: the first Home banner, if any. */
    val activeBanner: StateFlow<AiBanner?> =
        homeBanners.map { it.firstOrNull() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * The 7-day progress week (v1.22.0): today, the three days before and the
     * three after, for tasks, study tasks, alerts, checklist, study popups
     * and Focus sessions (v1.25.0).
     */
    val weekProgress: StateFlow<List<ProgressCalc.ProgressDay>> =
        combine(
            preferences.tasks,
            preferences.studyCourses,
            preferences.alerts,
            preferences.flashcardBank,
            preferences.focusSessions
        ) { tasks, courses, alerts, cards, sessions ->
            ProgressCalc.computeWeek(
                tasks = tasks,
                allClasses = courses.flatMap { it.allClassRefs() }.map { it.clazz },
                alerts = alerts,
                cards = cards,
                sessions = sessions
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _showCountdowns = MutableStateFlow(false)
    val showCountdowns: StateFlow<Boolean> = _showCountdowns.asStateFlow()

    fun setShowCountdowns(show: Boolean) {
        _showCountdowns.value = show
    }

    private val _showBanners = MutableStateFlow(false)
    val showBanners: StateFlow<Boolean> = _showBanners.asStateFlow()

    fun setShowBanners(show: Boolean) {
        _showBanners.value = show
    }

    private val _showAiChat = MutableStateFlow(false)
    val showAiChat: StateFlow<Boolean> = _showAiChat.asStateFlow()

    fun setShowAiChat(show: Boolean) {
        _showAiChat.value = show
    }

    private val _showAiSettings = MutableStateFlow(false)
    val showAiSettings: StateFlow<Boolean> = _showAiSettings.asStateFlow()

    fun setShowAiSettings(show: Boolean) {
        _showAiSettings.value = show
    }

    // ---- Countdowns ----

    fun addCountdown(item: CountdownItem) = preferences.addCountdown(item)

    fun updateCountdown(item: CountdownItem) = preferences.updateCountdown(item)

    fun deleteCountdown(id: String) {
        val removed = preferences.countdowns.value.firstOrNull { it.id == id } ?: return
        preferences.deleteCountdown(id)
        offerUndo("Countdown deleted") { preferences.addCountdown(removed) }
    }

    // ---- Banners ----

    fun addBanner(title: String, body: String, colorKey: String, byAi: Boolean = false) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        val banner = AiBanner(
            title = trimmed,
            body = body.trim(),
            colorKey = colorKey,
            createdByAi = byAi
        )
        preferences.addBanner(banner, makeActive = true)
        if (preferences.bannerNotifications.value) BannerNotifier.show(getApplication(), banner)
    }

    fun deleteBanner(id: String) {
        val removed = preferences.aiBanners.value.firstOrNull { it.id == id } ?: return
        val wasOnHome = id in preferences.homeBannerIds.value
        preferences.deleteBanner(id)
        offerUndo("Banner deleted") {
            preferences.addBanner(removed, makeActive = false)
            if (wasOnHome) preferences.setHomeBanner(id, true)
        }
    }

    fun setActiveBanner(id: String) = preferences.setActiveBanner(id)

    /** Puts a banner on Home (true) or takes just that one off Home (false). */
    fun setHomeBanner(id: String, onHome: Boolean) = preferences.setHomeBanner(id, onHome)

    /** The X on one Home banner: it leaves Home but stays in the banner list. */
    fun dismissHomeBanner(id: String) = preferences.dismissHomeBanner(id)

    /** Backwards-compatible: dismisses the first Home banner. */
    fun dismissActiveBanner() {
        homeBanners.value.firstOrNull()?.let { preferences.dismissHomeBanner(it.id) }
    }

    fun notifyBanner(banner: AiBanner) = BannerNotifier.show(getApplication(), banner)

    // ---- AI settings ----

    fun setAiEnabled(enabled: Boolean) = preferences.setAiEnabled(enabled)

    fun setAiApiKey(key: String) = preferences.setAiApiKey(key)

    fun setAiModel(model: String) = preferences.setAiModel(model)

    fun setBannerNotifications(enabled: Boolean) = preferences.setBannerNotifications(enabled)

    // ---- The chat itself ----

    private val _aiSending = MutableStateFlow(false)
    val aiSending: StateFlow<Boolean> = _aiSending.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    fun clearAiError() {
        _aiError.value = null
    }

    private val _aiTestResult = MutableStateFlow<String?>(null)
    val aiTestResult: StateFlow<String?> = _aiTestResult.asStateFlow()

    fun clearAiTestResult() {
        _aiTestResult.value = null
    }

    fun clearAiChat() {
        activeSession()?.let { preferences.clearAiSessionMessages(it.id) }
            ?: preferences.clearAiMessages()
        _aiError.value = null
    }

    /** Clears every session's history. */
    fun clearAllAiChats() {
        preferences.clearAiMessages()
        _aiError.value = null
    }

    // ---- AI sessions (v1.22.0) ----

    val aiSessions: StateFlow<List<AiChatSession>> = preferences.aiSessions
    val activeAiSessionId: StateFlow<String> = preferences.activeAiSessionId
    val aiMemory: StateFlow<List<AiMemoryItem>> = preferences.aiMemory

    /**
     * The session in use. On an old install there are no sessions yet: the one
     * old conversation becomes the first session, keeping its model and history.
     */
    fun activeSession(): AiChatSession? {
        val sessions = preferences.aiSessions.value
        if (sessions.isEmpty()) return null
        val id = preferences.activeAiSessionId.value
        return sessions.firstOrNull { it.id == id } ?: sessions.firstOrNull()
    }

    /** The turns of the active session (or, before any session exists, the old chat). */
    val activeAiMessages: StateFlow<List<AiMessage>> =
        combine(preferences.aiMessages, preferences.aiSessions, preferences.activeAiSessionId) { messages, sessions, activeId ->
            if (sessions.isEmpty()) {
                messages
            } else {
                val id = activeId.ifBlank { sessions.first().id }
                messages.filter { it.sessionId.isBlank() || it.sessionId == id }
                    .map { if (it.sessionId.isBlank()) it.copy(sessionId = id) else it }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Creates a session — the user picks its title and its model here. */
    fun createAiSession(title: String, model: String): AiChatSession {
        val session = AiChatSession(
            title = title.trim().ifBlank { "New chat" },
            model = AiClient.normaliseModel(model.ifBlank { preferences.aiModel.value })
        )
        preferences.addAiSession(session)
        return session
    }

    fun renameAiSession(id: String, title: String) {
        val session = preferences.aiSessions.value.firstOrNull { it.id == id } ?: return
        if (title.isBlank()) return
        preferences.updateAiSession(session.copy(title = title.trim()))
    }

    fun setAiSessionModel(id: String, model: String) {
        val session = preferences.aiSessions.value.firstOrNull { it.id == id } ?: return
        preferences.updateAiSession(session.copy(model = AiClient.normaliseModel(model)))
    }

    fun setActiveAiSession(id: String) = preferences.setActiveAiSession(id)

    fun deleteAiSession(id: String) = preferences.deleteAiSession(id)

    /** Which data this session sends to Gemini without being asked. */
    fun setAiSessionShare(id: String, type: String, on: Boolean) {
        val session = preferences.aiSessions.value.firstOrNull { it.id == id } ?: return
        preferences.updateAiSession(session.copy(autoShare = session.autoShare.with(type, on)))
    }

    /**
     * Makes sure the old single conversation is not orphaned: when the user
     * first opens AI chat on v1.22.0, it becomes a session called "Pehli chat"
     * with the global model, and its turns get that session's id.
     */
    fun ensureAiSession() {
        if (preferences.aiSessions.value.isNotEmpty()) return
        val session = AiChatSession(
            title = "Pehli chat",
            model = preferences.aiModel.value
        )
        preferences.saveAiSessions(listOf(session))
        preferences.setActiveAiSession(session.id)
        val old = preferences.aiMessages.value
        if (old.any { it.sessionId.isBlank() }) {
            // Re-save the old turns under the new session (same text, same order).
            preferences.clearAiMessages()
            old.forEach { preferences.addAiMessage(it.copy(sessionId = session.id)) }
        }
    }

    // ---- AI memory (v1.22.0) ----

    private val _showAiMemory = MutableStateFlow(false)
    val showAiMemory: StateFlow<Boolean> = _showAiMemory.asStateFlow()

    fun setShowAiMemory(show: Boolean) {
        _showAiMemory.value = show
    }

    fun addAiMemory(text: String) = preferences.addAiMemory(text)

    fun updateAiMemory(item: AiMemoryItem) = preferences.updateAiMemory(item)

    fun deleteAiMemory(id: String) = preferences.deleteAiMemory(id)

    /** One request to Gemini with a throwaway conversation, so a key can be checked. */
    fun testAiConnection() {
        val key = preferences.aiApiKey.value
        if (key.isBlank()) {
            _aiTestResult.value = "Add a key first."
            return
        }
        _aiTestResult.value = "Testing…"
        viewModelScope.launch {
            val result = AiClient.send(
                apiKey = key,
                model = preferences.aiModel.value,
                systemPrompt = "Reply with the single word OK.",
                history = listOf(AiMessage(fromUser = true, text = "Say OK"))
            )
            _aiTestResult.value = when (result) {
                is AiClient.AiResult.Ok -> "Connected. Gemini said: ${result.text.take(80)}"
                is AiClient.AiResult.Error -> result.message
            }
        }
    }

    /**
     * Sends one chat turn in the active session: the user's message goes in,
     * Gemini answers, and any actions in the reply (countdowns, banners, cards,
     * tasks, alerts, study tasks, goals) are applied here — never by the UI —
     * so the chat, Home and the other screens can never disagree.
     *
     * If the reply only asks for data ([AiActions.AiDataRequest]), the data is
     * fetched from the phone and sent back in a second, invisible request, and
     * the model's next reply is the one the user sees. At most one such round.
     */
    fun sendAiMessage(raw: String, attachments: List<AiAttachment> = emptyList()) {
        val text = raw.trim()
        if ((text.isEmpty() && attachments.isEmpty()) || _aiSending.value) return
        if (!preferences.aiEnabled.value) {
            _aiError.value = "AI is off. Turn it on in Settings > AI Assistant."
            return
        }
        if (preferences.aiApiKey.value.isBlank()) {
            _aiError.value = "Add your Gemini API key in Settings > AI Assistant."
            return
        }
        ensureAiSession()
        val session = activeSession() ?: return
        val sessionId = session.id
        val model = session.model.ifBlank { preferences.aiModel.value }

        val displayText = text.ifBlank { attachments.joinToString(", ") { "📎 ${it.name}" } }
        preferences.addAiMessage(
            AiMessage(fromUser = true, text = displayText, sessionId = sessionId, attachments = attachments)
        )
        _aiSending.value = true
        _aiError.value = null

        viewModelScope.launch {
            val bundle = dataBundle()
            val systemPrompt = AiPrompts.system(
                countdowns = preferences.countdowns.value,
                memory = preferences.aiMemory.value,
                sharedData = AiData.autoSharedSummary(session.autoShare, bundle)
            )
            val history = sessionHistory(sessionId)
            val first = AiClient.send(
                apiKey = preferences.aiApiKey.value,
                model = model,
                systemPrompt = systemPrompt,
                history = history
            )
            when (first) {
                is AiClient.AiResult.Ok -> {
                    val parsed = AiActions.parse(first.text)
                    if (parsed.actions.isEmpty() && parsed.dataRequests.isNotEmpty()) {
                        // The AI needs data before it can answer: fetch it and ask again.
                        val dataText = AiData.requestedSummary(
                            parsed.dataRequests.map { it.type },
                            bundle
                        )
                        val followUp = history + AiMessage(
                            fromUser = true,
                            text = "Here is the data you asked for:\n$dataText\nNow answer the user's message using it.",
                            sessionId = sessionId
                        )
                        when (val second = AiClient.send(
                            apiKey = preferences.aiApiKey.value,
                            model = model,
                            systemPrompt = systemPrompt,
                            history = followUp
                        )) {
                            is AiClient.AiResult.Ok -> storeAiReply(second.text, sessionId)
                            is AiClient.AiResult.Error -> _aiError.value = second.message
                        }
                    } else {
                        storeAiReply(first.text, sessionId)
                    }
                }
                is AiClient.AiResult.Error -> _aiError.value = first.message
            }
            _aiSending.value = false
        }
    }

    /** Stores one model reply, applying its actions first. */
    private fun storeAiReply(reply: String, sessionId: String) {
        val parsed = AiActions.parse(reply)
        val note = applyAiActions(parsed.actions)
        // v1.25.0: notes / quiz / flashcards / test the AI made are stored
        // and pinned to this turn, so the chat can render them as cards.
        val contentIds = parsed.contents.map { it.id }
        if (parsed.contents.isNotEmpty()) {
            val blocks = parsed.contents.map { it.copy(sessionId = sessionId) }
            preferences.addAiContents(blocks)
            blocks.forEach { block ->
                AiContentNotifier.show(getApplication(), block.title, block.type)
            }
        }
        preferences.addAiMessage(
            AiMessage(
                fromUser = false,
                text = parsed.text.ifBlank { "Done." },
                actionsNote = note,
                sessionId = sessionId,
                contentIds = contentIds
            )
        )
    }

    /** The session's turns, with attached files folded into the user's text. */
    private fun sessionHistory(sessionId: String): List<AiMessage> {
        val turns = preferences.aiMessages.value
            .filter { it.sessionId.isBlank() || it.sessionId == sessionId }
        return turns.map { message ->
            if (!message.fromUser || message.attachments.isEmpty()) {
                message
            } else {
                val files = message.attachments.joinToString("\n\n") { attachment ->
                    "Attached file \"${attachment.name}\":\n${attachment.text}"
                }
                message.copy(text = "${message.text}\n\n$files")
            }
        }
    }

    /** Everything a data summary can be built from, right now. */
    private fun dataBundle(): AiData.Bundle = AiData.Bundle(
        tasks = preferences.tasks.value,
        alerts = preferences.alerts.value,
        studyClasses = preferences.studyCourses.value.flatMap { it.allClassRefs() },
        banners = preferences.aiBanners.value,
        countdowns = preferences.countdowns.value,
        goals = preferences.goals.value,
        cards = preferences.flashcardBank.value,
        todayPicks = todayPickTasks.value,
        now = System.currentTimeMillis()
    )

    /**
     * Applies the actions a reply asked for. Returns a one-line summary for the
     * chat bubble, or null when the reply changed nothing.
     */
    private fun applyAiActions(actions: List<AiAction>): String? {
        if (actions.isEmpty()) return null
        val parts = mutableListOf<String>()
        var countdowns = 0
        var banners = 0
        var cards = 0
        var tasks = 0
        var alerts = 0
        var studyTasks = 0
        var goals = 0
        var popups = 0
        var checklist = 0
        var memories = 0
        var notificationTexts = 0
        var focusSessions = 0

        for (action in actions) {
            when (action) {
                is AiAction.AddCountdown -> {
                    preferences.addCountdown(
                        CountdownItem(
                            title = action.title,
                            targetMillis = action.targetMillis,
                            note = action.note,
                            createdByAi = true
                        )
                    )
                    countdowns++
                }

                is AiAction.AddBanner -> {
                    val banner = AiBanner(
                        title = action.title,
                        body = action.body,
                        colorKey = action.colorKey,
                        createdByAi = true
                    )
                    preferences.addBanner(banner, makeActive = true)
                    if (preferences.bannerNotifications.value) {
                        BannerNotifier.show(getApplication(), banner)
                    }
                    banners++
                }

                is AiAction.AddCards -> {
                    val fresh = action.cards.map {
                        FlashcardItem(front = it.front, back = it.back, deck = action.deck)
                    }
                    if (fresh.isNotEmpty()) {
                        preferences.saveFlashcardBank(preferences.flashcardBank.value + fresh)
                        cards += fresh.size
                    }
                }

                is AiAction.AddTask -> {
                    preferences.addTaskItem(
                        TaskItem(
                            text = action.text,
                            dueMillis = action.dueMillis,
                            reminderMillis = action.reminderMillis,
                            priority = action.priority
                        )
                    )
                    tasks++
                    if (action.reminderMillis != null) rescheduleTaskReminders()
                }

                is AiAction.AddAlert -> {
                    preferences.addAlert(
                        AlertItem(
                            title = action.title,
                            content = action.content,
                            category = action.category,
                            reminderMillis = action.reminderMillis
                        )
                    )
                    alerts++
                    if (action.reminderMillis != null) rescheduleAlertReminders()
                }

                is AiAction.AddStudyTask -> {
                    preferences.addStudyClassByName(
                        courseName = action.course,
                        subjectName = action.subject,
                        topicName = action.topic,
                        className = action.className,
                        deadlineMillis = action.deadlineMillis
                    )
                    studyTasks++
                    if (action.deadlineMillis != null) rescheduleStudyReminders()
                }

                is AiAction.AddGoal -> {
                    preferences.addGoal(
                        GoalItem(
                            title = action.title,
                            targetValue = action.targetValue,
                            stepValue = 1.0
                        )
                    )
                    goals++
                }

                // v1.25.0: the AI can save into the rest of the app too.
                is AiAction.AddStudyPopup -> {
                    preferences.saveFlashcardBank(
                        preferences.flashcardBank.value + FlashcardItem(
                            front = action.front,
                            back = action.back,
                            deck = action.deck
                        )
                    )
                    popups++
                }

                is AiAction.AddChecklist -> {
                    preferences.addTaskItem(
                        TaskItem(
                            text = action.text,
                            dueMillis = action.dueMillis,
                            reminderMillis = action.reminderMillis
                        )
                    )
                    checklist++
                    if (action.reminderMillis != null) rescheduleTaskReminders()
                }

                is AiAction.AddAiMemory -> {
                    preferences.addAiMemory(action.text)
                    memories++
                }

                is AiAction.SetNotificationText -> {
                    preferences.setNotificationText(
                        action.kind,
                        action.defaultText,
                        action.variants
                    )
                    notificationTexts++
                }

                is AiAction.AddFocusSession -> {
                    // The dummy Study Manager entry first (course "AI Focus"),
                    // then the session linked to it — the minutes land on that
                    // entry subject/topic-wise. Counts only when a session
                    // actually starts (one may already be running).
                    val studyTaskId = preferences.createFocusStudyEntry(
                        courseName = "AI Focus",
                        subject = action.subject,
                        topic = action.topic
                    )
                    if (startFocusSession(
                            subject = action.subject,
                            topic = action.topic,
                            minutes = action.durationMinutes,
                            studyTaskId = studyTaskId.ifBlank { null }
                        )
                    ) {
                        focusSessions++
                    }
                }
            }
        }

        if (countdowns > 0) {
            parts.add("$countdowns countdown${if (countdowns == 1) "" else "s"}")
        }
        if (banners > 0) {
            parts.add("$banners banner${if (banners == 1) "" else "s"}")
        }
        if (cards > 0) parts.add("$cards card${if (cards == 1) "" else "s"}")
        // v1.28.0: the "task" and "checklist" AI actions both add to the same
        // list, so the summary names them once, as checklist items.
        val checklistItems = tasks + checklist
        if (checklistItems > 0) parts.add("$checklistItems checklist item${if (checklistItems == 1) "" else "s"}")
        if (alerts > 0) parts.add("$alerts alert${if (alerts == 1) "" else "s"}")
        if (studyTasks > 0) {
            parts.add("$studyTasks study task${if (studyTasks == 1) "" else "s"}")
        }
        if (goals > 0) parts.add("$goals goal${if (goals == 1) "" else "s"}")
        if (popups > 0) parts.add("$popups study popup${if (popups == 1) "" else "s"}")

        if (memories > 0) parts.add("$memories memor${if (memories == 1) "y" else "ies"}")
        if (notificationTexts > 0) parts.add("$notificationTexts notification text${if (notificationTexts == 1) "" else "s"}")
        if (focusSessions > 0) {
            parts.add("$focusSessions focus session${if (focusSessions == 1) "" else "s"} started")
        }
        if (parts.isEmpty()) return null
        return "Added " + parts.joinToString(", ")
    }

    // ---------------------------------------------------------------------
    // v1.23.0: Auto-Reply Bot + widget visibility + launcher entries
    // ---------------------------------------------------------------------

    val botProfiles = preferences.botProfiles
    val botMemory = preferences.botMemory
    val botLogs = preferences.botLogs
    val widgetVisibility = preferences.widgetVisibility

    fun saveBotProfile(p: BotProfile) = preferences.saveBotProfile(p)

    fun deleteBotProfile(id: String) = preferences.deleteBotProfile(id)

    fun addBotMemory(item: BotMemoryItem) = preferences.addBotMemory(item)

    fun updateBotMemory(item: BotMemoryItem) = preferences.updateBotMemory(item)

    fun setBotPaused(profileId: String, phone: String, paused: Boolean) =
        preferences.setBotPaused(profileId, phone, paused)

    fun resumeBotContact(profileId: String, phone: String) =
        preferences.setBotPaused(profileId, phone, false)

    fun clearBotMemory(profileId: String, phone: String) =
        preferences.clearBotMemory(profileId, phone)

    fun deleteBotMemory(id: String) = preferences.deleteBotMemory(id)

    fun clearBotLogs(profileId: String) = preferences.clearBotLogs(profileId)

    fun setWidgetVisible(key: String, visible: Boolean) =
        preferences.setWidgetVisible(key, visible)

    // ---- v1.28.0: per-app Home widgets (Settings > Widgets is gone) ----
    //
    // Each Launcher app's ⋮ menu toggles its own Home widget, using the
    // widget key in LauncherApps.Entry. The old Widgets sheet kept a
    // parallel widget-visibility map in sync with the older booleans
    // (showTasks, showAlerts, ...), so this does the same — one toggle,
    // both stores, never disagreeing. Checklist owns two Home pieces (the
    // swipeable Checklist cards + its row inside the Progress Bars card),
    // so its toggle sets both.

    /** True when [appKey]'s Home widget is currently shown. */
    fun isAppWidgetVisible(appKey: String): Boolean {
        val entry = LauncherApps.BY_KEY[appKey] ?: return false
        val widgetKey = entry.widgetKey ?: return false
        return when (widgetKey) {
            "study" -> preferences.showStudyDue.value
            "goals" -> preferences.showGoalsWidget.value
            "alerts" -> preferences.showAlerts.value
            "checklist" -> preferences.showTasks.value
            else -> preferences.isWidgetVisible(widgetKey)
        }
    }

    /** Shows/hides [appKey]'s Home widget (no-op for apps without one). */
    fun setAppWidgetVisible(appKey: String, visible: Boolean) {
        val entry = LauncherApps.BY_KEY[appKey] ?: return
        val widgetKey = entry.widgetKey ?: return
        when (widgetKey) {
            "study" -> {
                preferences.setShowStudyDue(visible)
                preferences.setWidgetVisible("study", visible)
            }
            "goals" -> {
                preferences.setShowGoalsWidget(visible)
                preferences.setWidgetVisible("goals", visible)
            }
            "alerts" -> {
                preferences.setShowAlerts(visible)
                preferences.setWidgetVisible("alerts", visible)
            }
            "checklist" -> {
                preferences.setShowTasks(visible)
                preferences.setWidgetVisible("tasks", visible)
                preferences.setWidgetVisible("checklist", visible)
            }
            else -> preferences.setWidgetVisible(widgetKey, visible)
        }
    }

    /**
     * Opens [appKey]'s own settings screen. Only Ai Chats has one (AI
     * Assistant — Gemini key, model, on/off); it used to live in the
     * Settings tab and now opens from the Ai Chats ⋮ menu (and still from
     * the chat screen's own gear).
     */
    fun openAppSettings(appKey: String) {
        when (appKey) {
            "ai_chat" -> setShowAiSettings(true)
        }
    }

    /**
     * v1.26.0: the "Drawer Apps Entries" options are gone from Settings >
     * Widgets, so the alias toggle (setLauncherAliasEnabled) is gone too.
     * What remains is the clean-up: every alias component is switched off
     * at launch, so an entry a user switched on in an older version leaves
     * the drawer instead of lingering there with no way to turn it off.
     * The manifest aliases stay declared but disabled; the features
     * themselves still open from Settings > Apps and from Favorites.
     */
    private fun disableLauncherAliasEntries() {
        val app = getApplication<Application>()
        for (aliasClass in ALIAS_COMPONENTS.values) {
            try {
                // The component lives under the manifest package (com.example),
                // which is not the applicationId — so the package comes from the
                // class name itself, not from the app's packageName.
                val component = ComponentName(aliasClass.substringBeforeLast('.'), aliasClass)
                app.packageManager.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            } catch (_: Exception) {
                // One entry failing to switch off changes nothing else.
            }
        }
    }

    // Screen flags (v1.23.0): the Auto-Reply Bot and Progress screens.
    private val _showAutoReplyBot = MutableStateFlow(false)
    val showAutoReplyBot: StateFlow<Boolean> = _showAutoReplyBot.asStateFlow()

    fun setShowAutoReplyBot(show: Boolean) {
        _showAutoReplyBot.value = show
    }

    private val _showProgress = MutableStateFlow(false)
    val showProgress: StateFlow<Boolean> = _showProgress.asStateFlow()

    fun setShowProgress(show: Boolean) {
        _showProgress.value = show
    }

    // v1.25.0: the Focus app.
    private val _showFocus = MutableStateFlow(false)
    val showFocus: StateFlow<Boolean> = _showFocus.asStateFlow()

    fun setShowFocus(show: Boolean) {
        _showFocus.value = show
    }

    // v1.25.0: Notification Texts settings.
    private val _showNotificationTexts = MutableStateFlow(false)
    val showNotificationTexts: StateFlow<Boolean> = _showNotificationTexts.asStateFlow()

    fun setShowNotificationTexts(show: Boolean) {
        _showNotificationTexts.value = show
    }

    // v1.27.0: the two offline Launcher apps — Mobile Recharge Manager
    // and Expense Manager. HTML in a WebView in v1.27.0, native
    // Kotlin/Compose screens from v1.28.0. No Home widget for either.
    private val _showRechargeManager = MutableStateFlow(false)
    val showRechargeManager: StateFlow<Boolean> = _showRechargeManager.asStateFlow()

    fun setShowRechargeManager(show: Boolean) {
        _showRechargeManager.value = show
    }

    private val _showExpenseManager = MutableStateFlow(false)
    val showExpenseManager: StateFlow<Boolean> = _showExpenseManager.asStateFlow()

    fun setShowExpenseManager(show: Boolean) {
        _showExpenseManager.value = show
    }

    // v1.28.0: native Recharge / Expense data (same JSON the HTML apps
    // stored in WebView localStorage) and the one-time migration from it.
    val rechargeMembers = preferences.rechargeMembers
    val expenseState = preferences.expenseState

    fun saveRechargeMembers(members: List<RechargeMember>) =
        preferences.saveRechargeMembers(members)

    fun saveExpenseState(state: ExpenseState) = preferences.saveExpenseState(state)

    fun isWebAppMigrationAttempted(): Boolean = preferences.isWebAppMigrationAttempted()

    /**
     * One-time WebView → native migration: [rechargeJson] is the old
     * `family_recharge_v2` string (or null when the WebView had nothing),
     * [expenseJson] the old `pinkpenny_v3` string. Only valid, non-empty
     * data replaces what is stored; the attempted flag is set either way
     * so this runs exactly once.
     */
    fun migrateWebAppData(rechargeJson: String?, expenseJson: String?) {
        preferences.migrateWebAppData(rechargeJson, expenseJson)
        preferences.setWebAppMigrationAttempted()
    }

    // v1.27.0: Smart App Suggestion settings screen (mode + manual windows).
    private val _showSuggestionSettings = MutableStateFlow(false)
    val showSuggestionSettings: StateFlow<Boolean> = _showSuggestionSettings.asStateFlow()

    fun setShowSuggestionSettings(show: Boolean) {
        _showSuggestionSettings.value = show
    }

    // ---------------------------------------------------------------------
    // v1.25.0: Focus — presets, sessions and the live timer
    // ---------------------------------------------------------------------

    val focusPresets = preferences.focusPresets
    val focusSessions = preferences.focusSessions

    fun addFocusPreset(preset: FocusPreset) = preferences.addFocusPreset(preset)
    fun updateFocusPreset(preset: FocusPreset) = preferences.updateFocusPreset(preset)
    fun deleteFocusPreset(id: String) = preferences.deleteFocusPreset(id)
    fun deleteFocusSession(id: String) = preferences.deleteFocusSession(id)

    /** The session that is running right now, or null when none is. */
    private val _activeFocus = MutableStateFlow<ActiveFocusSession?>(null)
    val activeFocus: StateFlow<ActiveFocusSession?> = _activeFocus.asStateFlow()

    /**
     * Starts a focus session. Returns false when one is already running —
     * the running session must be stopped first.
     */
    fun startFocusSession(
        subject: String,
        topic: String,
        minutes: Int,
        studyTaskId: String? = null,
        presetId: String? = null
    ): Boolean {
        if (_activeFocus.value != null) return false
        val safeMinutes = minutes.coerceIn(1, 480)
        val now = System.currentTimeMillis()
        _activeFocus.value = ActiveFocusSession(
            presetId = presetId,
            studyTaskId = studyTaskId,
            subject = subject.trim(),
            topic = topic.trim(),
            totalMinutes = safeMinutes,
            startedAtMillis = now,
            endsAtMillis = now + safeMinutes * 60_000L
        )
        return true
    }

    /** Starts a session from a preset (its subject/topic ride along). */
    fun startFocusFromPreset(preset: FocusPreset): Boolean =
        startFocusSession(
            subject = preset.subject,
            topic = preset.topic,
            minutes = preset.durationMinutes,
            presetId = preset.id
        )

    /** Starts a session on any Study Manager class (its subject/topic are the ref's). */
    fun startFocusFromStudyClass(ref: StudyClassRef, minutes: Int): Boolean =
        startFocusSession(
            subject = ref.subject.name,
            topic = ref.topic.name,
            minutes = minutes,
            studyTaskId = ref.clazz.id
        )

    /**
     * Starts a session on a brand-new study task: the task is created inline
     * in Study Manager (course "Focus") and the session links to it.
     */
    fun startFocusFromNewTask(subject: String, topic: String, minutes: Int): Boolean {
        val studyTaskId = preferences.createFocusStudyEntry(
            courseName = "Focus",
            subject = subject,
            topic = topic
        )
        return startFocusSession(
            subject = subject,
            topic = topic,
            minutes = minutes,
            studyTaskId = studyTaskId.ifBlank { null }
        )
    }

    fun pauseFocusSession() {
        val active = _activeFocus.value ?: return
        if (active.isPaused) return
        val remaining = (active.endsAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        _activeFocus.value = active.copy(pausedRemainingMillis = remaining)
    }

    fun resumeFocusSession() {
        val active = _activeFocus.value ?: return
        val remaining = active.pausedRemainingMillis ?: return
        _activeFocus.value = active.copy(
            endsAtMillis = System.currentTimeMillis() + remaining,
            pausedRemainingMillis = null
        )
    }

    /** Stops the running session early and records the minutes actually spent. */
    fun stopFocusSession() {
        val active = _activeFocus.value ?: return
        _activeFocus.value = null
        val elapsedMinutes = ((System.currentTimeMillis() - active.startedAtMillis) / 60_000L).toInt()
        if (elapsedMinutes < 1) return
        recordFocusSession(active, elapsedMinutes, completed = false)
    }

    /** The timer hit zero: records the full session as completed. */
    fun finishActiveFocus() {
        val active = _activeFocus.value ?: return
        _activeFocus.value = null
        recordFocusSession(active, active.totalMinutes, completed = true)
    }

    private fun recordFocusSession(active: ActiveFocusSession, minutes: Int, completed: Boolean) {
        val now = System.currentTimeMillis()
        preferences.addFocusSession(
            FocusSession(
                presetId = active.presetId,
                studyTaskId = active.studyTaskId,
                subject = active.subject,
                topic = active.topic,
                startedAtMillis = active.startedAtMillis,
                endedAtMillis = now,
                durationMinutes = minutes,
                completed = completed
            )
        )
        // The minutes land on the linked Study Manager entry, subject/topic-wise.
        active.studyTaskId?.let { preferences.addFocusMinutesToStudyClass(it, minutes) }
    }

    // ---------------------------------------------------------------------
    // v1.25.0: AI-made content + notification texts
    // ---------------------------------------------------------------------

    val aiContents = preferences.aiContents
    val notificationTexts = preferences.notificationTexts

    fun deleteAiContent(id: String) = preferences.deleteAiContent(id)

    fun setNotificationText(kind: String, defaultText: String, variants: List<String>) =
        preferences.setNotificationText(kind, defaultText, variants)

    fun deleteNotificationText(kind: String) = preferences.deleteNotificationText(kind)

    /** The AI content block currently open on its own screen, if any. */
    private val _openAiContent = MutableStateFlow<AiContentBlock?>(null)
    val openAiContent: StateFlow<AiContentBlock?> = _openAiContent.asStateFlow()

    fun setOpenAiContent(block: AiContentBlock?) {
        _openAiContent.value = block
    }

    /**
     * Opens one AI-made block on its own screen, by the id a chat card holds.
     * Unknown ids are ignored — a deleted block never opens a blank screen.
     */
    fun openAiContent(id: String) {
        _openAiContent.value = preferences.aiContent(id)
    }

    /**
     * Opens one screen straight from a launcher entry (v1.23.0): the alias
     * activities are MainActivity subclasses, and MainActivity maps the entry
     * to one of these keys.
     */
    fun openDeepLink(screen: String) {
        when (screen) {
            "progress" -> setShowProgress(true)
            "banners" -> setShowBanners(true)
            "countdowns" -> setShowCountdowns(true)
            "tasks", "checklist" -> setShowTasksScreen(true)
            "study" -> setShowStudyManager(true)
            "alerts" -> setShowAlertsScreen(true)
            "popups" -> setShowStudyPopups(true)
            "goals" -> setShowGoals(true)
            "auto_reply_bot" -> setShowAutoReplyBot(true)
            "ai_chat" -> setShowAiChat(true)
            "focus" -> setShowFocus(true)
            "recharge" -> setShowRechargeManager(true)
            "expense" -> setShowExpenseManager(true)
        }
    }

    // ---------------------------------------------------------------------
    // Backup & Restore
    // ---------------------------------------------------------------------

    fun exportAllData(): String = preferences.exportAllData()

    fun importAllData(json: String): Boolean {
        val ok = preferences.importAllData(json)
        if (ok) {
            rescheduleStudyReminders()
            rescheduleAlertReminders()
            StudyPopupScheduler.reschedule(getApplication<Application>(), preferences.popupSettings.value)
        }
        return ok
    }

    companion object {
        /** Total file results (media store + walk) the Assistant shows at most. */
        private const val FILE_RESULTS_CAP = 50

        /**
         * The launcher-entry aliases (v1.23.0), by widget key. v1.26.0: the
         * "Drawer Apps Entries" options are gone, so these are only ever
         * switched OFF now (see [disableLauncherAliasEntries]) — the 11
         * Launcher apps must not be shown in the app drawer. Checklist has
         * no entry, and Progress has none either.
         */
        private val ALIAS_COMPONENTS = mapOf(
            "banners" to "com.example.BannersAlias",
            "countdowns" to "com.example.CountdownsAlias",
            "tasks" to "com.example.TasksAlias",
            "study" to "com.example.StudyAlias",
            "alerts" to "com.example.AlertsAlias",
            "popups" to "com.example.PopupsAlias",
            "goals" to "com.example.GoalsAlias",
            "focus" to "com.example.FocusAlias"
        )

        /**
         * The palettes auto-rotation walks through, in order. Every palette takes part:
         * Rainbow joined in v1.14.0 (it used to be left out as a hand-picked choice),
         * and Winter left again in v1.15.0 (merged into Ocean).
         */
        private val ROTATING_THEMES = listOf(
            "default", "pink", "green", "saffron", "seattle", "ocean", "lavender",
            "diwali"
        )
    }
}
