package com.example.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.model.AlertItem
import com.example.data.model.ActiveFocusSession
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSession
import com.example.data.model.StudyClassRef
import com.example.data.model.ExpenseState
import com.example.data.model.RechargeMember
import com.example.data.model.AppGroup
import com.example.data.model.CustomTab
import com.example.data.model.AppInfo
import com.example.data.model.matchesStoredIdentity
import com.example.data.model.resolveAppIdentity
import com.example.data.model.ContactEntry
import com.example.data.model.DeviceFile
import com.example.data.model.FavoriteSlots
import com.example.data.model.LauncherApps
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
import com.example.data.model.ImageWallpaper
import com.example.data.model.ImageWallpapers
import com.example.data.repository.AppRepository
import com.example.data.repository.AssistantRepository
import com.example.data.repository.LauncherPreferences
import com.example.data.model.SubjectPlanSettings
import com.example.data.model.StudyPopupSettings
import com.example.service.AlertReminderScheduler
import com.example.service.AutoBackupScheduler
import com.example.service.BadgeListenerService
import com.example.service.FocusHourglassService
import com.example.service.LowBatteryScheduler
import com.example.service.RechargeValidityWorker
import com.example.service.TaskReminderScheduler
import com.example.service.TodayReminderScheduler
import com.example.service.isBadgeListenerEnabled
import com.example.service.StudyPopupScheduler
import com.example.service.StudyReminderScheduler
import com.example.util.AppLock
import com.example.util.LauncherExport
import com.example.util.LauncherImport
import com.example.util.LowBatteryMode
import com.example.util.ProgressCalc
import com.example.util.AutoBackup
import com.example.util.BackupSupport
import com.example.util.CardFileParser
import com.example.util.DownloadedWallpapers
import com.example.util.FocusTimerController
import com.example.util.NewYear2027
import com.example.util.WallpaperBackup
import com.example.ui.theme.ThemeShades
import com.example.ui.theme.WallpaperThemeColors
import com.example.util.GoalProgress
import com.example.util.ShareApp
import com.example.util.TimeTablePlanner
import com.example.util.SystemAlerts
import com.example.util.SystemWidgets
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

    /**
     * A locked Launcher app was opened (v1.36.0, §23) — verify the PIN
     * (or fingerprint), then open its screen. [key] is the Launcher-app
     * key, [screen] its deep-link screen, [label] its Apps-tab name.
     */
    data class VerifyToOpenLauncherApp(
        val key: String,
        val screen: String,
        val label: String
    ) : AppLockDialog

    /** Change the PIN — current PIN first, then the new one twice. */
    data object ChangePin : AppLockDialog

    /**
     * A locked Launcher app's data action (Export JSON / Share PDF /
     * Import, or its Home-widget toggle) was asked from Settings —
     * verify the PIN (or fingerprint), then run exactly that one
     * pending action. [actionLabel] completes "Enter PIN to …",
     * e.g. "export data from". The action itself is held by the
     * ViewModel, never in this state, and dismissing drops it.
     */
    data class VerifyToRunLauncherDataAction(
        val key: String,
        val label: String,
        val actionLabel: String
    ) : AppLockDialog
}

/**
 * Failed-PIN throttling (v1.44.0 safety batch): the first two wrong
 * PINs are free (typos), then an escalating wait — 5s, 10s, 20s,
 * 40s, capped at 60s — before the next PIN is even checked. Held in
 * the ViewModel, so dismissing and reopening a dialog does not reset
 * it; it resets on a correct PIN (or a fingerprint success, which
 * never waits). In-memory only: killing the process clears it, but
 * the stored PIN is a salted slow hash, so this is a speed bump on
 * top of that, not the only defence. Never a permanent lockout.
 */
private class PinThrottle {
    private var failures = 0
    private var retryAtElapsed = 0L

    fun remainingMs(): Long =
        (retryAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L)

    fun recordFailure() {
        failures++
        val delaySeconds = when (failures) {
            1, 2 -> 0L
            3 -> 5L
            4 -> 10L
            5 -> 20L
            6 -> 40L
            else -> 60L
        }
        if (delaySeconds > 0L) {
            retryAtElapsed = SystemClock.elapsedRealtime() + delaySeconds * 1000L
        }
    }

    fun reset() {
        failures = 0
        retryAtElapsed = 0L
    }
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appRepository = AppRepository(application)
    private val preferences = LauncherPreferences.getInstance(application)

    private val _installedApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val installedApps: StateFlow<List<AppInfo>> = _installedApps.asStateFlow()

    /** True while the app list is (re)loading — screens show a loading sign, not an empty state. */
    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val isNightMode = preferences.isNightMode
    val favorites = preferences.favorites
    val groups = preferences.groups
    // Animations (v1.14.0): lighter Diwali effects, OFF by default.
    // Home only; theme-free since v1.37.0 (fixed themes gone).
    val diwaliAnimationsEnabled = preferences.diwaliAnimations

    fun setDiwaliAnimationsEnabled(enabled: Boolean) = preferences.setDiwaliAnimations(enabled)

    // App Lock (v1.14.0): the locked apps, and whether a PIN exists yet.
    val lockedApps = preferences.lockedApps

    // App Lock for the Launcher's own apps (v1.36.0, §23): locked keys,
    // same PIN as above.
    val lockedLauncherApps = preferences.lockedLauncherApps

    // Custom Tabs in the app drawer (v1.36.0, §26).
    val customTabs = preferences.customTabs
    val customTabAssignments = preferences.customTabAssignments

    fun addCustomTab(name: String): CustomTab? = preferences.addCustomTab(name)

    fun renameCustomTab(id: String, name: String) = preferences.renameCustomTab(id, name)

    fun deleteCustomTab(id: String) = preferences.deleteCustomTab(id)

    /** Moves a tab one place left (-1) or right (+1) in the strip (§27). */
    fun moveCustomTab(id: String, direction: Int) =
        preferences.moveCustomTab(id, direction)

    /**
     * Moves one entry into a tab (null = out of every tab). One entry,
     * one tab; a dual-icon app's icons move independently (v1.41.0).
     * Moving the main entry also clears its legacy bare-package
     * assignment so the old tab cannot come back.
     */
    fun moveAppToCustomTab(app: AppInfo, tabId: String?) =
        preferences.setAppCustomTab(
            identity = app.id,
            tabId = tabId,
            alsoClear = if (app.isMainEntry) setOf(app.packageName) else emptySet()
        )

    // Low Battery Mode (v1.36.0, §25): settings + live state. The engine
    // is util/LowBatteryMode; the window-edge alarm is LowBatteryScheduler.
    val lowBatteryBatteryTrigger = preferences.lowBatteryBatteryTrigger
    val lowBatteryTimerTrigger = preferences.lowBatteryTimerTrigger
    val systemAlertsEnabled = preferences.systemAlertsEnabled
    val lowBatteryPercent = preferences.lowBatteryPercent
    val lowBatteryStartMinutes = preferences.lowBatteryStartMinutes
    val lowBatteryEndMinutes = preferences.lowBatteryEndMinutes
    val lowBatteryActive = preferences.lowBatteryActive
    val lowBatteryManual = preferences.lowBatteryManual

    // v1.41.0: Themes + Automatics + Low Battery Mode live on one
    // Appearance screen (UI merge only — each section's logic is
    // untouched). Opening it re-checks the Low Battery trigger so
    // the status shown is current.
    private val _showAppearance = MutableStateFlow(false)
    val showAppearance: StateFlow<Boolean> = _showAppearance.asStateFlow()

    fun setShowAppearance(show: Boolean) {
        _showAppearance.value = show
        if (show) refreshLowBatteryMode()
    }

    /** Battery level/charging right now, for the Low Battery screen. */
    fun lowBatteryStateNow(): LowBatteryMode.BatteryState =
        LowBatteryMode.batteryState(getApplication())

    fun setLowBatteryBatteryTrigger(enabled: Boolean) {
        if (enabled) preferences.setLowBatteryManualOff(false)
        preferences.setLowBatteryBatteryTrigger(enabled)
        refreshLowBatteryMode()
    }

    fun setLowBatteryTimerTrigger(enabled: Boolean) {
        if (enabled) preferences.setLowBatteryManualOff(false)
        preferences.setLowBatteryTimerTrigger(enabled)
        LowBatteryScheduler.reschedule(getApplication(), preferences)
        refreshLowBatteryMode()
    }

    fun setSystemAlertsEnabled(enabled: Boolean) {
        preferences.setSystemAlertsEnabled(enabled)
    }

    // v1.38.0 (§21): added system widgets (light: add/remove, no resize).
    private val _showSystemWidgets = MutableStateFlow(false)
    val showSystemWidgets: StateFlow<Boolean> = _showSystemWidgets.asStateFlow()

    fun setShowSystemWidgets(show: Boolean) {
        _showSystemWidgets.value = show
        if (show) pruneStaleSystemWidgets()
    }

    val systemWidgets: StateFlow<List<SystemWidgets.Added>> =
        preferences.systemWidgetsJson
            .map { SystemWidgets.parse(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun addSystemWidget(widget: SystemWidgets.Added) {
        val current = SystemWidgets.parse(preferences.systemWidgetsJson.value)
        if (current.none { it.id == widget.id }) {
            preferences.setSystemWidgetsJson(
                SystemWidgets.serialize(current + widget)
            )
        }
    }

    fun removeSystemWidget(widget: SystemWidgets.Added) {
        try {
            SystemWidgets.host(getApplication()).deleteAppWidgetId(widget.id)
        } catch (_: Exception) {
        }
        val current = SystemWidgets.parse(preferences.systemWidgetsJson.value)
        preferences.setSystemWidgetsJson(
            SystemWidgets.serialize(current.filter { it.id != widget.id })
        )
    }

    /** Drops widget ids that are no longer bound (e.g. after restore). */
    fun pruneStaleSystemWidgets() {
        val current = SystemWidgets.parse(preferences.systemWidgetsJson.value)
        val alive = current.filter { SystemWidgets.isAlive(getApplication(), it) }
        if (alive.size != current.size) {
            preferences.setSystemWidgetsJson(SystemWidgets.serialize(alive))
        }
    }

    fun setLowBatteryPercent(percent: Int) {
        preferences.setLowBatteryPercent(percent)
        refreshLowBatteryMode()
    }

    fun setLowBatteryWindow(startMinutes: Int, endMinutes: Int) {
        preferences.setLowBatteryWindow(startMinutes, endMinutes)
        LowBatteryScheduler.reschedule(getApplication(), preferences)
        refreshLowBatteryMode()
    }

    /** The Low Battery screen's manual turn on/off now control. */
    fun setLowBatteryManual(on: Boolean) {
        LowBatteryMode.setManual(getApplication(), preferences, on)
    }

    /**
     * Re-checks the Low Battery trigger. Called on launcher resume, on
     * every battery broadcast, and from the 60-second MainScreen tick —
     * cheap and idempotent, no polling loop of its own.
     */
    fun refreshLowBatteryMode() {
        LowBatteryMode.evaluate(getApplication(), preferences)
    }

    // Battery broadcasts while the launcher process lives: percentage
    // crossing the trigger, and charging starting/stopping, are caught
    // at once instead of at the next resume. ACTION_BATTERY_CHANGED is
    // sticky and frequent, but evaluate() is a few comparisons and a
    // no-op unless the mode actually flips.
    private val lowBatteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshLowBatteryMode()
        }
    }
    val hasAppLockPin: StateFlow<Boolean> = preferences.appLockPinHash
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), preferences.appLockPinHash.value.isNotEmpty())

    private val _appLockDialog = MutableStateFlow<AppLockDialog?>(null)
    val appLockDialog: StateFlow<AppLockDialog?> = _appLockDialog.asStateFlow()

    // The one locked-app data action waiting on PIN/fingerprint
    // verification (see AppLockDialog.VerifyToRunLauncherDataAction).
    // Cleared on dismiss, so cancelling never runs it.
    private var pendingLauncherDataAction: (() -> Unit)? = null
    private var pendingLauncherDataKeepAllowance = false

    // Failed-PIN throttling for the App Lock PIN and the vault PIN.
    // Separate counters: guessing one must not lock out the other.
    private val appLockPinThrottle = PinThrottle()
    private val vaultPinThrottle = PinThrottle()

    /** Milliseconds until the next App Lock PIN will be checked (0 = now). */
    fun appLockPinRetryRemainingMs(): Long = appLockPinThrottle.remainingMs()

    /** Milliseconds until the next vault PIN will be checked (0 = now). */
    fun vaultPinRetryRemainingMs(): Long = vaultPinThrottle.remainingMs()

    fun dismissAppLockDialog() {
        pendingLauncherDataAction = null
        pendingLauncherDataKeepAllowance = false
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
        try {
            getApplication<Application>().unregisterReceiver(lowBatteryReceiver)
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
    // v1.33.0: the cleanup note (what the upgrade removed — shown in the
    // What's New popup).
    val cleanupNote = preferences.cleanupNote

    // v1.34.0: image wallpapers (Settings > Wallpapers) — the only
    // wallpaper system since v1.34.1 (CSS wallpapers are gone).
    val imageWallpaperSelection = preferences.imageWallpaperSelection

    // v1.37.0 (§30): the three colour roles read from the current
    // wallpaper — fixed themes are gone, these ARE the theme. Null
    // while no wallpaper is applied (neutral colours). Recomputed on
    // IO whenever the selection changes: manual apply, Auto Change,
    // Low Battery off/restore and backup restore all flow through the
    // selection, so one collector in init covers every path.
    private val _wallpaperThemeShades = MutableStateFlow<ThemeShades?>(null)
    val wallpaperThemeShades: StateFlow<ThemeShades?> = _wallpaperThemeShades.asStateFlow()

    /**
     * Picks an image wallpaper ("" = none, "downloaded:<filename>" or
     * "gallery:<uri>"). Clearing the image ("") leaves the background
     * plain. (v1.34.2: bundled pre-sets are gone — no "preset:<id>".)
     */
    fun setImageWallpaperSelection(selection: String) {
        preferences.setImageWallpaperSelection(selection)
    }

    // v1.34.1: website wallpapers downloaded into the launcher
    // (filesDir/wallpapers/, recorded in preferences).
    val downloadedWallpapers = preferences.downloadedWallpapers

    /** The id of the wallpaper currently downloading, or null when idle. */
    private val _downloadingWallpaperId = MutableStateFlow<String?>(null)
    val downloadingWallpaperId: StateFlow<String?> = _downloadingWallpaperId.asStateFlow()

    /**
     * Downloads one website wallpaper (full JPG from
     * sp-dev-22.github.io/wallpapers/images/) and records it, so it shows
     * in the Downloaded section and joins the auto rotation pool.
     * [onResult] runs on the main thread with true on success; on failure
     * (no network, or a 404) nothing is recorded and the screen shows an
     * error toast instead. A second tap while one download runs is ignored.
     */
    fun downloadWebsiteWallpaper(wallpaper: ImageWallpaper, onResult: (Boolean) -> Unit) {
        if (_downloadingWallpaperId.value != null) return
        _downloadingWallpaperId.value = wallpaper.id
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                DownloadedWallpapers.download(getApplication(), wallpaper.id)
            }
            _downloadingWallpaperId.value = null
            if (file != null) {
                preferences.addDownloadedWallpaper(file.name)
                onResult(true)
            } else {
                SystemAlerts.wallpaperDownloadFailed(
                    getApplication(), preferences, wallpaper.name
                )
                onResult(false)
            }
        }
    }

    /** Manual GitHub update check (Settings, §33). Result on main thread. */
    fun checkForUpdates(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                SystemAlerts.checkForUpdate(getApplication(), preferences, force = true)
            }
            onResult(result ?: "Could not check for updates. Try again later.")
        }
    }

    /** Shares a downloaded wallpaper JPG through the system share sheet. */
    fun shareDownloadedWallpaper(filename: String): Boolean {
        val context = getApplication<Application>()
        return DownloadedWallpapers.share(context, DownloadedWallpapers.file(context, filename))
    }

    /**
     * Imports gallery photos (v1.35.0): each picked photo is downscaled to
     * at most 1080x1920, saved under filesDir/wallpapers/ as
     * "myphoto_<millis>_<index>.jpg" and recorded in the downloaded list,
     * so it appears in the Downloaded grid, can be tapped to apply, shared,
     * and joins the auto-rotation pool exactly like a website download.
     * [onResult] runs on the main thread with (added, failed) counts;
     * a photo that fails to import is counted, never a crash. No limit
     * on how many photos — the picker itself caps one batch.
     * v1.35.1: [importingPhotos] is true while the import runs, so the
     * Wallpapers screen can show progress — before, nothing showed
     * until the import finished, and a slow import looked like the
     * picker had done nothing at all.
     */
    private val _importingPhotos = MutableStateFlow(false)
    val importingPhotos: StateFlow<Boolean> = _importingPhotos.asStateFlow()

    fun importGalleryPhotos(uris: List<Uri>, onResult: (added: Int, failed: Int) -> Unit) {
        if (uris.isEmpty()) return
        _importingPhotos.value = true
        viewModelScope.launch {
            val stamp = System.currentTimeMillis()
            val (added, failed) = withContext(Dispatchers.IO) {
                val context = getApplication<Application>()
                var ok = 0
                var bad = 0
                uris.forEachIndexed { index, uri ->
                    val filename = "myphoto_${stamp}_$index.jpg"
                    val file = DownloadedWallpapers.importGalleryPhoto(context, uri, filename)
                    if (file != null) {
                        preferences.addDownloadedWallpaper(file.name)
                        ok++
                    } else {
                        bad++
                    }
                }
                ok to bad
            }
            _importingPhotos.value = false
            onResult(added, failed)
        }
    }

    /**
     * Manually deletes a downloaded wallpaper (v1.39.0: ANY of them —
     * website download or imported gallery photo; before, only
     * imported "myphoto_*" photos could be deleted). This delete
     * button is the ONLY way a downloaded wallpaper is removed:
     * nothing auto-deletes downloaded wallpapers, and a catalogue
     * refresh never touches them. Removes the file and its list
     * entry; when the deleted wallpaper was the applied one, the
     * selection falls back to no wallpaper (plain background), so no
     * broken picture is left behind. Returns false only for a blank
     * or path-like file name, or when the file cannot be deleted.
     */
    fun deleteDownloadedWallpaper(filename: String): Boolean {
        if (filename.isBlank() || filename.contains('/') || filename.contains('\\')) return false
        val context = getApplication<Application>()
        val file = DownloadedWallpapers.file(context, filename)
        if (file.exists()) {
            val deleted = try { file.delete() } catch (_: Exception) { false }
            if (!deleted) return false
        }
        // File already gone (or just deleted): still clear the list entry
        // and the selection, so no dead tile is left behind.
        preferences.removeDownloadedWallpaper(filename)
        if (preferences.imageWallpaperSelection.value ==
            ImageWallpapers.downloadedSelection(filename)
        ) {
            preferences.setImageWallpaperSelection("")
        }
        return true
    }

    /**
     * Deletes several downloaded wallpapers at once (v1.41.0
     * select-to-delete). Manual only, same rules as the single
     * delete: an applied wallpaper in the batch clears the selection
     * to none. Returns (deleted, failed) counts for the toast.
     */
    fun deleteDownloadedWallpapers(filenames: Collection<String>): Pair<Int, Int> {
        var deleted = 0
        var failed = 0
        for (filename in filenames.distinct()) {
            if (deleteDownloadedWallpaper(filename)) deleted++ else failed++
        }
        return deleted to failed
    }

    /** True while wallpapers are being saved to the gallery (v1.41.0). */
    private val _savingWallpapersToGallery = MutableStateFlow(false)
    val savingWallpapersToGallery: StateFlow<Boolean> =
        _savingWallpapersToGallery.asStateFlow()

    /**
     * Saves downloaded wallpapers to the phone gallery
     * (Pictures/SP Launcher) — one, a selection, or all of them
     * (v1.41.0). Already-saved ones are skipped, never duplicated.
     * [onResult] runs on the main thread with
     * (saved, alreadyThere, failed) counts for the toast. A second
     * tap while a save runs is ignored.
     */
    fun saveWallpapersToGallery(
        filenames: Collection<String>,
        onResult: (saved: Int, alreadyThere: Int, failed: Int) -> Unit
    ) {
        if (_savingWallpapersToGallery.value) return
        val names = filenames.distinct()
        if (names.isEmpty()) {
            onResult(0, 0, 0)
            return
        }
        _savingWallpapersToGallery.value = true
        viewModelScope.launch {
            val (saved, alreadyThere, failed) = withContext(Dispatchers.IO) {
                val context = getApplication<Application>()
                var ok = 0
                var already = 0
                var bad = 0
                for (filename in names) {
                    when (DownloadedWallpapers.saveToGallery(context, filename)) {
                        DownloadedWallpapers.GallerySaveResult.SAVED -> ok++
                        DownloadedWallpapers.GallerySaveResult.ALREADY_THERE -> already++
                        DownloadedWallpapers.GallerySaveResult.FAILED -> bad++
                    }
                }
                Triple(ok, already, bad)
            }
            _savingWallpapersToGallery.value = false
            onResult(saved, alreadyThere, failed)
        }
    }

    val alerts = preferences.alerts
    val tasks = preferences.tasks

    // ---- Aaj ka Task (v1.19.4): today's picks and the focus timer.
    // The picks are task ids only, resolved against the same task list the Tasks
    // screen uses, so there is exactly one copy of every task.
    // v1.34.1: the morning picker sheet is gone, so the picker state
    // (showTodayPicker) and the bulk-pick setter (setTodayPicks) went with it;
    // the per-task pill (toggleTodayPick) is the only way to pick now. The
    // Home card is gone too, so the resolved pick list, the streak flows and
    // the focus exposures that only Home read are gone as well.
    val todayPicks = preferences.todayPicks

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
    // No vault PIN exposure (v1.44.0): only its salted hash is stored,
    // and the UI can only ask checkVaultPin() — never read the PIN.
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

    // 2027 Special (v1.42.0): greeting letter + Cyber Security Alert.
    // The greeting auto-shows once in January 2027 (before What's New —
    // MainScreen holds What's New back while it is up) and can be reopened
    // from Settings that month; the cyber alert is permanent in Settings
    // and opens from its one January notification (deep link "cyber").
    private val _showGreeting2027 = MutableStateFlow(false)
    val showGreeting2027: StateFlow<Boolean> = _showGreeting2027.asStateFlow()

    private val _showCyberAlert = MutableStateFlow(false)
    val showCyberAlert: StateFlow<Boolean> = _showCyberAlert.asStateFlow()

    fun openGreeting2027() {
        _showGreeting2027.value = true
    }

    fun dismissGreeting2027() {
        preferences.setGreeting2027Shown(true)
        _showGreeting2027.value = false
    }

    fun openCyberAlert() {
        _showCyberAlert.value = true
    }

    fun dismissCyberAlert() {
        _showCyberAlert.value = false
    }

    /**
     * January 2027 greeting + cyber notification, once (v1.42.0). Called
     * at launch and on every resume, so a launcher process that stays
     * alive across New Year still greets on the first January open.
     */
    /** Settles a persisted Focus session on resume (v1.42.0). */
    fun restoreFocusOnResume() {
        if (FocusTimerController.restoreOnLaunch(getApplication()) &&
            preferences.hourglassOn.value
        ) {
            FocusHourglassService.start(getApplication())
        }
    }

    fun check2027Special() {
        if (NewYear2027.isJanuary2027() && !preferences.greeting2027Shown.value &&
            !_showGreeting2027.value
        ) {
            _showGreeting2027.value = true
            NewYear2027.postCyberNotificationOnce(getApplication(), preferences)
        }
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
        combine(_installedApps, _searchQuery, preferences.hiddenApps) { apps, query, hidden ->
            // Hidden installed apps never surface here either (a legacy
            // bare-package hidden entry hides every icon of the package).
            val visible = apps.filter { it.id !in hidden && it.packageName !in hidden }
            if (query.isBlank()) visible
            else visible.filter { it.label.contains(query, ignoreCase = true) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // What the drawer and search actually show (hidden apps removed).
    // v1.41.0: a hidden entry is stored by identity; a legacy
    // bare-package hidden entry hides every icon of that package, so
    // the second icon is never a way around the vault.
    val drawerApps: StateFlow<List<AppInfo>> =
        combine(_installedApps, preferences.hiddenApps) { apps, hidden ->
            if (hidden.isEmpty()) apps
            else apps.filter { it.id !in hidden && it.packageName !in hidden }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Favorite apps for the Home Screen (installed entries + the
    // Launcher apps; a Launcher app's "sp-launcher:<key>" identity is
    // looked up in LauncherApps, never in the package manager, and a
    // legacy bare-package favorite resolves to the main entry).
    val favoriteAppInfos: StateFlow<List<AppInfo>> =
        combine(_installedApps, favorites, preferences.hiddenApps) { apps, favIds, hidden ->
            // A hidden installed app must not show through its stored
            // favorite slot (legacy bare-package hidden entries count).
            // The slot itself is kept, so unhiding brings it back.
            // Launcher apps are not hidden installed apps and always
            // resolve.
            val visibleInstalled =
                apps.filter { it.id !in hidden && it.packageName !in hidden }
            val all = visibleInstalled + LauncherApps.appInfos
            favIds.mapNotNull { all.resolveAppIdentity(it) }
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
        // v1.37.0 (§30): keep the wallpaper colour roles in step with
        // the applied wallpaper, whatever changed it.
        viewModelScope.launch {
            preferences.imageWallpaperSelection.collect { selection ->
                _wallpaperThemeShades.value = withContext(Dispatchers.IO) {
                    WallpaperThemeColors.shadesForSelection(getApplication(), selection)
                }
            }
        }
        // v1.38.0 (§33): System Alerts launch checks (backup folder,
        // low storage, daily GitHub update check) on IO.
        viewModelScope.launch(Dispatchers.IO) {
            SystemAlerts.checkOnLaunch(getApplication(), preferences)
        }
        // Re-arm any pending Alerts and Study Manager reminders on launch.
        rescheduleAlertReminders()
        rescheduleStudyReminders()
        rescheduleTaskReminders()
        // v1.30.0: the daily Recharge validity check (KEEP — already
        // enqueued work is left alone, so this is a no-op after the first run).
        RechargeValidityWorker.enqueue(getApplication())
        // v1.34.1: the "Aaj ka Task" morning/evening nudges are gone, so there
        // is nothing to arm here — the focus timer arms its own alarm when it starts.
        // v1.42.0: restore a persisted Focus session (record it if its
        // time ran out while the app was dead) and bring the hourglass
        // back if it was on.
        if (FocusTimerController.restoreOnLaunch(application) && preferences.hourglassOn.value) {
            FocusHourglassService.start(application)
        }
        // v1.42.0 2027 Special: hero wallpaper applies itself once (IO —
        // it decodes the bundled asset), the greeting letter auto-shows
        // once in January 2027, and its one cyber notification goes out.
        viewModelScope.launch(Dispatchers.IO) {
            NewYear2027.applyHeroOnce(application, preferences)
        }
        check2027Special()
        // What's New popup (v1.17.0): show it once when the app was updated.
        checkWhatsNew()
        // Notification badges (v1.18.0): is the listener granted?
        refreshBadgeListenerState()
        StudyPopupScheduler.reschedule(application, preferences.popupSettings.value)
        refreshAutoNightMode()
        // Watch Battery Saver so the theme animations can pause while it is on.
        getApplication<Application>().registerReceiver(
            powerSaveReceiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        )
        // Low Battery Mode (v1.36.0): watch the battery while this process
        // lives, evaluate once now (a reboot/restart lands here too, via
        // the launcher coming up), and arm the time-window edge alarm.
        val batteryFilter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        getApplication<Application>().registerReceiver(lowBatteryReceiver, batteryFilter)
        refreshLowBatteryMode()
        LowBatteryScheduler.reschedule(application, preferences)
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
        // Low Battery Mode (v1.36.0): every return to the launcher
        // re-checks the trigger (battery / time / charging).
        refreshLowBatteryMode()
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
            // Identities AND package names, so legacy bare-package
            // entries survive pruning while their app is installed.
            preferences.pruneUninstalledPackages(
                apps.flatMap { listOf(it.id, it.packageName) }.toSet()
            )

            // Seed the bar exactly once (v1.44.0): favoritesSeeded is
            // the one-time flag, so a bar the user deliberately emptied
            // stays empty on every refresh/return instead of being
            // re-seeded. An existing user's non-empty bar counts as
            // already seeded. An empty app scan decides nothing — the
            // next load retries.
            if (!preferences.favoritesSeeded.value && apps.isNotEmpty()) {
                if (favorites.value.isNotEmpty()) {
                    preferences.setFavoritesSeeded(true)
                } else {
                    // Never seed a hidden app into the bar.
                    val hidden = preferences.hiddenApps.value
                    val seedable = apps.filter {
                        it.id !in hidden && it.packageName !in hidden
                    }
                    val preferredKeywords = listOf("phone", "message", "camera", "gallery", "chrome", "browser", "whatsapp", "music", "contact", "file")
                    val seed = mutableListOf<String>()

                    for (kw in preferredKeywords) {
                        val match = seedable.firstOrNull {
                            it.label.contains(kw, ignoreCase = true) || it.packageName.contains(kw, ignoreCase = true)
                        }
                        if (match != null && !seed.contains(match.id)) {
                            seed.add(match.id)
                        }
                    }

                    if (seed.size < 6) {
                        for (app in seedable) {
                            if (!seed.contains(app.id)) {
                                seed.add(app.id)
                                if (seed.size >= 8) break
                            }
                        }
                    }
                    preferences.saveFavorites(seed)
                    preferences.setFavoritesSeeded(true)
                }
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

    /** True when the favourites bar still has a free slot. */
    fun canAddFavorite(): Boolean = preferences.canAddFavorite()

    /** Returns false when the bar is already full (fifteen slots in v1.41.0). */
    fun addFavorite(identity: String): Boolean = preferences.addFavorite(identity)

    // ---- Favorites bar rows + Launcher apps as favorites ----

    /** How many favorites rows show: 1, 2 or 3 (v1.41.0). */
    val favoritesRows = preferences.favoritesRows

    /** Rainbow line tap: 1 -> 2 -> 3 -> 1 rows, remembered. */
    fun cycleFavoritesRows() {
        val next = preferences.favoritesRows.value % FavoriteSlots.MAX_ROWS + 1
        preferences.setFavoritesRows(next)
    }

    /**
     * Adds one of the Launcher apps (Settings > Apps) to the favorites
     * bar, as a one-tap shortcut to its screen. Returns false — and says so
     * in the undo bar — when the bar is already full (15 slots); nothing is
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

    /** Removes one of the Launcher apps from the favorites bar (undo re-adds it). */
    fun removeLauncherAppFromFavorites(key: String) {
        val entry = LauncherApps.BY_KEY[key] ?: return
        val packageName = LauncherApps.packageFor(key)
        if (packageName !in preferences.favorites.value) return
        preferences.removeFavorite(packageName)
        offerUndo("${entry.label} removed from Favorites") {
            preferences.addFavorite(packageName)
        }
    }

    fun removeFavorite(identity: String) {
        preferences.removeFavorite(identity)
    }

    /**
     * Adds/removes one entry (drawer long-press sheet). A legacy
     * bare-package slot for the main entry counts as "already a
     * favorite" and is the one removed; a dual-icon app's other icon
     * gets its own slot.
     */
    fun toggleFavorite(app: AppInfo): Boolean {
        val existing = preferences.favorites.value
            .firstOrNull { slot -> app.matchesStoredIdentity(slot) }
        if (existing != null) {
            preferences.removeFavorite(existing)
            return true
        }
        val added = preferences.addFavorite(app.id)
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

    // ---- Wallpaper rotation (v1.34.1) — on its own clock
    // (user chose "Alag se"). Default off. Each step also re-colours
    // the launcher from the new wallpaper (v1.37.0, §30). ----

    val autoWallpaperMode = preferences.autoWallpaperMode

    fun setAutoWallpaperMode(mode: String) {
        preferences.setAutoWallpaperMode(mode)
        // Switching rotation on steps to the next wallpaper straight away, so the change is
        // visible at once.
        if (mode != "off") advanceAutoWallpaper()
    }

    /**
     * Steps the wallpaper forward once an hour or once a day, depending on the chosen mode.
     * Does nothing when rotation is off. The pool is only the website
     * downloads saved in the launcher (see ImageWallpapers.autoRotationPool) — the bundled
     * pre-sets are gone in v1.34.2, and gallery picks never rotate (FINAL pool decision,
     * 2026-12-04 15:55 IST). With nothing downloaded yet the pool is empty and the step
     * is a safe no-op: the current wallpaper is left alone, never a missing file.
     *
     * The step is measured from the last actual change, not read off the clock — same
     * as the old theme rotation did.
     */
    fun refreshAutoWallpaper() {
        val mode = preferences.autoWallpaperMode.value
        if (mode == "off") return
        val intervalMillis = if (mode == "hour") 3_600_000L else 86_400_000L
        val last = preferences.lastAutoWallpaperMillis()
        if (last == 0L) {
            preferences.setLastAutoWallpaperMillis(System.currentTimeMillis())
            return
        }
        if (System.currentTimeMillis() - last >= intervalMillis) advanceAutoWallpaper()
    }

    /** Moves to the pool entry after the current wallpaper, and stamps the change. */
    private fun advanceAutoWallpaper() {
        val context = getApplication<Application>()
        val pool = ImageWallpapers.autoRotationPool(
            DownloadedWallpapers.existingFilenames(context, preferences.downloadedWallpapers.value)
        )
        // One entry (or none) means there is nothing to step to.
        if (pool.size <= 1) return
        val index = pool.indexOf(preferences.imageWallpaperSelection.value)
        // A selection outside the pool (none, or a gallery pick) restarts from the top —
        // same guard as before, so a manual pick cannot stall the rotation.
        val next = pool[(index + 1) % pool.size]
        preferences.setImageWallpaperSelection(next)
        preferences.setLastAutoWallpaperMillis(System.currentTimeMillis())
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

    /** Adds or removes one task from today's picks (Tasks screen "Aaj" pill). */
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

    /**
     * App Lock gate for the Launcher's own apps (v1.36.0, §23). Every
     * way in — Apps tab, Favorites, Home widget tap, deep link, Search —
     * ends at one of the setShow* setters below, so guarding them guards
     * them all: a locked app asks for the PIN (or fingerprint) on EVERY
     * open, and only a just-verified open slips through (the one-shot
     * [verifiedLauncherScreen] flag, consumed by the setter it was
     * verified for). Closing a screen is never gated.
     */
    private var verifiedLauncherScreen: String? = null

    private fun guardLauncherOpen(screen: String, open: () -> Unit) {
        if (verifiedLauncherScreen == screen) {
            verifiedLauncherScreen = null
            open()
            return
        }
        val entry = LauncherApps.ALL.firstOrNull { it.screen == screen }
        if (entry != null && entry.key in preferences.lockedLauncherApps.value) {
            _appLockDialog.value = AppLockDialog.VerifyToOpenLauncherApp(
                key = entry.key,
                screen = entry.screen,
                label = entry.label
            )
            return
        }
        open()
    }

    fun setShowStudyManager(show: Boolean) {
        if (show) guardLauncherOpen("study") { _showStudyManager.value = true }
        else _showStudyManager.value = false
    }

    fun setShowBackupRestore(show: Boolean) {
        _showBackupRestore.value = show
    }


    fun setShowTimeTable(show: Boolean) {
        _showTimeTable.value = show
    }

    fun setShowCalendar(show: Boolean) {
        _showCalendar.value = show
    }

    fun setShowGoals(show: Boolean) {
        if (show) guardLauncherOpen("goals") { _showGoals.value = true }
        else _showGoals.value = false
    }

    fun setShowAlertsScreen(show: Boolean) {
        if (show) guardLauncherOpen("alerts") { _showAlertsScreen.value = true }
        else _showAlertsScreen.value = false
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
        // Checklist's screen key is "tasks" (see LauncherApps).
        if (show) guardLauncherOpen("tasks") { _showTasksScreen.value = true }
        else _showTasksScreen.value = false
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

    /**
     * The calendar overlay closes first, so the target screen is not drawn
     * underneath it. The target opens through its guarded setter, so a
     * locked Launcher app still asks for the PIN (v1.44.0: these used to
     * set the booleans directly and bypass App Lock).
     */
    fun openStudyManagerFromCalendar() {
        _showCalendar.value = false
        setShowStudyManager(true)
    }

    fun openStudyPopupsFromCalendar() {
        _showCalendar.value = false
        setShowStudyPopups(true)
    }

    /** The Alerts screen owns note reminders. */
    fun openAlertsFromCalendar() {
        _showCalendar.value = false
        setShowAlertsScreen(true)
    }

    /** The Tasks screen owns task due dates and reminders. */
    fun openTasksFromCalendar() {
        _showCalendar.value = false
        setShowTasksScreen(true)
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

    /**
     * Hides/unhides one entry (v1.41.0 identity). Unhiding also drops
     * a legacy bare-package hidden entry, so unticking the main entry
     * in the vault always brings the app back.
     */
    fun setAppHidden(app: AppInfo, hidden: Boolean) {
        preferences.setAppHidden(app.id, hidden)
        if (!hidden) preferences.setAppHidden(app.packageName, false)
    }

    /**
     * Stores the vault PIN. It is always kept as exactly four digits, so a PIN such as 0078
     * still matches when it is typed back in.
     */
    fun setVaultPin(pin: String) {
        val digits = pin.filter { it.isDigit() }.take(4)
        if (digits.length != 4) return
        // Stored only as a salted hash by preferences (v1.44.0).
        preferences.setVaultPin(digits)
        vaultPinThrottle.reset()
    }

    /**
     * True when [typed] is the vault PIN. Spaces and stray characters
     * are ignored. Verification (and legacy-plaintext migration) is
     * preferences' job; this adds failed-attempt throttling, shared
     * by the search-screen vault door and the change-PIN dialog, so
     * dismissing/reopening either does not reset the wait.
     */
    fun checkVaultPin(typed: String): Boolean {
        if (vaultPinThrottle.remainingMs() > 0L) return false
        val digits = typed.filter { it.isDigit() }
        if (digits.length != 4) return false
        val ok = preferences.checkVaultPin(digits)
        if (ok) vaultPinThrottle.reset() else vaultPinThrottle.recordFailure()
        return ok
    }

    /** Hidden entries, resolved to full [AppInfo]s (used by the LAUNCH tab). */
    val hiddenAppInfos: StateFlow<List<AppInfo>> =
        combine(_installedApps, preferences.hiddenApps) { apps, hidden ->
            apps.filter { it.id in hidden || it.packageName in hidden }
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
        if (show) guardLauncherOpen("popups") { _showStudyPopups.value = true }
        else _showStudyPopups.value = false
    }

    // Smart App Launching (no usage limits any more — just launch, unless the app is locked)
    fun launchApp(app: AppInfo) = launchAppInternal(app, allowHidden = false)

    /**
     * The vault's Launch tab (behind the vault PIN): the one place a
     * hidden installed app may be started without unhiding it. App
     * Lock still applies on top.
     */
    fun launchHiddenAppFromVault(app: AppInfo) =
        launchAppInternal(app, allowHidden = true)

    private fun launchAppInternal(app: AppInfo, allowHidden: Boolean) {
        // v1.26.0: a Launcher app is not an installed app — its tap opens
        // its screen inside this launcher, never through the
        // PackageManager. Launcher apps are never hidden installed
        // apps, so the hidden guard below never blocks them.
        LauncherApps.entryFor(app.packageName)?.let { entry ->
            openDeepLink(entry.screen)
            return
        }
        // Second defence (v1.44.0): a hidden installed app must not
        // launch from the favorites bar, a group sheet, search or any
        // other surface that still holds its AppInfo — only the vault
        // Launch tab may start it. A legacy bare-package hidden entry
        // hides (and blocks) every icon of the package.
        if (!allowHidden) {
            val hidden = preferences.hiddenApps.value
            if (app.id in hidden || app.packageName in hidden) return
        }
        // Locked by entry identity, or by a legacy bare-package lock
        // (which covers every icon of the app — no bypass through a
        // dual-icon app's second icon).
        val locked = preferences.lockedApps.value
        if (app.id in locked || app.packageName in locked) {
            _appLockDialog.value = AppLockDialog.VerifyToLaunch(app)
            return
        }
        appRepository.launchApp(app)
    }

    /** Called after a correct PIN/fingerprint for a launch. Internal only. */
    private fun launchLockedApp(app: AppInfo) {
        _appLockDialog.value = null
        appRepository.launchApp(app)
    }

    // ---------------------------------------------------------------------
    // App Lock (v1.14.0)
    // ---------------------------------------------------------------------

    /**
     * True when [identity] (an entry identity, a legacy bare package
     * name, or a Launcher app's "sp-launcher:<key>" identity) is
     * locked (v1.36.0, §23).
     */
    fun isAppLocked(identity: String): Boolean {
        val key = LauncherApps.keyFor(identity)
        return if (key != null) {
            key in preferences.lockedLauncherApps.value
        } else {
            identity in preferences.lockedApps.value
        }
    }

    /** Locks/unlocks either kind of app — the one place that routes by identity. */
    private fun setLockedIdentity(identity: String, locked: Boolean) {
        val key = LauncherApps.keyFor(identity)
        if (key != null) {
            preferences.setLauncherAppLocked(key, locked)
        } else {
            preferences.setAppLocked(identity, locked)
            // Unlocking also drops a legacy bare-package lock for the
            // same app, so a verified unlock never leaves the entry
            // still asking for a PIN.
            if (!locked && '/' in identity) {
                preferences.setAppLocked(identity.substringBefore('/'), false)
            }
        }
    }

    /**
     * From the drawer long-press sheet — or a Launcher app's ⋮ menu in
     * Settings > Apps (v1.36.0) — lock this app, asking for a PIN first
     * if none exists. One PIN locks every app, drawer and Launcher alike.
     */
    fun requestLockApp(packageName: String) {
        if (preferences.appLockPinHash.value.isEmpty()) {
            _appLockDialog.value = AppLockDialog.SetupPin(packageName)
        } else {
            setLockedIdentity(packageName, true)
            offerUndo("App locked") { setLockedIdentity(packageName, false) }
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
        appLockPinThrottle.reset()
        setLockedIdentity(packageName, true)
        _appLockDialog.value = null
        offerUndo("App locked") { setLockedIdentity(packageName, false) }
    }

    /**
     * True when the typed PIN matches the stored hash. Failed
     * attempts are throttled (see [PinThrottle]); during the wait no
     * PIN is checked at all. A correct PIN against a legacy hash
     * upgrades the stored hash to the current salted slow KDF —
     * only a typed PIN can do this, a fingerprint cannot.
     */
    fun verifyAppLockPin(pin: String): Boolean {
        if (appLockPinThrottle.remainingMs() > 0L) return false
        if (!AppLock.isValidPin(pin)) return false
        val stored = preferences.appLockPinHash.value
        val ok = AppLock.pinMatches(pin, stored)
        if (ok) {
            if (AppLock.needsUpgrade(stored)) {
                preferences.setAppLockPinHash(AppLock.hashPin(pin))
            }
            appLockPinThrottle.reset()
        } else {
            appLockPinThrottle.recordFailure()
        }
        return ok
    }

    /**
     * Runs a Launcher app's data action (Export JSON / Share PDF /
     * Import / Home-widget toggle from Settings), asking for the App
     * Lock PIN/fingerprint first when that app is locked (v1.44.0:
     * these used to run with no verification at all, so a locked
     * app's data could be exported or overwritten from Settings).
     * Unlocked apps run at once. Dismissing the dialog drops the
     * pending action — it never runs unverified, and the export
     * payload / import file picker is only reached inside [action],
     * i.e. after verification.
     */
    fun requestLauncherDataAction(
        key: String,
        label: String,
        actionLabel: String,
        // True only for Import: its allowance must survive until the
        // file picker returns and the merge runs (or is cancelled).
        // Every other action consumes/clears it synchronously, so no
        // allowance is ever left lying around for a later lock.
        keepAllowance: Boolean = false,
        action: () -> Unit
    ) {
        if (key in preferences.lockedLauncherApps.value) {
            pendingLauncherDataAction = action
            pendingLauncherDataKeepAllowance = keepAllowance
            _appLockDialog.value = AppLockDialog.VerifyToRunLauncherDataAction(
                key = key,
                label = label,
                actionLabel = actionLabel
            )
        } else {
            allowedLauncherDataKey = key
            try {
                action()
            } finally {
                if (!keepAllowance && allowedLauncherDataKey == key) {
                    allowedLauncherDataKey = null
                }
            }
        }
    }

    /**
     * The verified action will not produce/consume data after all
     * (e.g. the import file picker was cancelled) — drop its
     * one-shot allowance so no free pass is left lying around.
     */
    fun cancelLauncherDataAction(key: String) {
        if (allowedLauncherDataKey == key) allowedLauncherDataKey = null
    }

    // One-shot allowance for launcherExportPayload/importLauncherAppData:
    // set only when a data action starts (unlocked, or just verified),
    // consumed by the payload/import call it was granted for.
    private var allowedLauncherDataKey: String? = null

    /** Runs the pending data action exactly once, after verification. */
    private fun runPendingLauncherDataAction(
        dialog: AppLockDialog.VerifyToRunLauncherDataAction
    ) {
        val action = pendingLauncherDataAction
        val keepAllowance = pendingLauncherDataKeepAllowance
        pendingLauncherDataAction = null
        pendingLauncherDataKeepAllowance = false
        _appLockDialog.value = null
        if (action != null) {
            allowedLauncherDataKey = dialog.key
            try {
                action()
            } finally {
                if (!keepAllowance && allowedLauncherDataKey == dialog.key) {
                    allowedLauncherDataKey = null
                }
            }
        }
    }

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
            is AppLockDialog.VerifyToOpenLauncherApp -> {
                if (!verifyAppLockPin(pin)) return false
                openLauncherAppAfterVerify(d)
                true
            }
            is AppLockDialog.VerifyToRunLauncherDataAction -> {
                if (!verifyAppLockPin(pin)) return false
                runPendingLauncherDataAction(d)
                true
            }
            else -> false
        }
    }

    /**
     * A locked Launcher app verified (PIN or fingerprint): open its
     * screen once. The one-shot flag lets exactly this open through
     * the guard; the next open asks again.
     */
    private fun openLauncherAppAfterVerify(dialog: AppLockDialog.VerifyToOpenLauncherApp) {
        _appLockDialog.value = null
        verifiedLauncherScreen = dialog.screen
        openDeepLink(dialog.screen)
        // If the screen did not consume the flag (unknown screen), do
        // not leave a free pass lying around for a later open.
        if (verifiedLauncherScreen == dialog.screen) verifiedLauncherScreen = null
    }

    /**
     * Fingerprint success (v1.17.0): runs the pending verify action exactly as a
     * correct PIN would — launch the locked app, or unlock it. Only valid while
     * a verify dialog is up; anything else returns false.
     */
    fun submitAppLockBiometric(): Boolean {
        // Fingerprint is never throttled, and a good scan clears any
        // PIN wait. It cannot upgrade a legacy PIN hash (no PIN typed).
        val handled = when (val d = _appLockDialog.value) {
            is AppLockDialog.VerifyToLaunch -> {
                launchLockedApp(d.app)
                true
            }
            is AppLockDialog.VerifyToUnlock -> {
                unlockAppAfterPin(d.packageName)
                true
            }
            is AppLockDialog.VerifyToOpenLauncherApp -> {
                openLauncherAppAfterVerify(d)
                true
            }
            is AppLockDialog.VerifyToRunLauncherDataAction -> {
                runPendingLauncherDataAction(d)
                true
            }
            else -> false
        }
        if (handled) appLockPinThrottle.reset()
        return handled
    }

    /** Unlocks after a verified PIN (drawer app or Launcher app). */
    fun unlockAppAfterPin(packageName: String) {
        setLockedIdentity(packageName, false)
        _appLockDialog.value = null
        offerUndo("App unlocked") { setLockedIdentity(packageName, true) }
    }

    /** Changes the PIN after the current one was verified (hash only — the PIN is never stored). */
    fun changeAppLockPin(newPin: String) {
        if (!AppLock.isValidPin(newPin)) return
        val oldHash = preferences.appLockPinHash.value
        preferences.setAppLockPinHash(AppLock.hashPin(newPin))
        appLockPinThrottle.reset()
        _appLockDialog.value = null
        offerUndo("PIN changed") { preferences.setAppLockPinHash(oldHash) }
    }

    /**
     * Export / Share payload for a Launcher app's ⋮ menu (v1.40.0,
     * Item 4): every Launcher app, exactly two formats — JSON is the
     * app's backup file (Export), PDF is the share format (Share).
     * The old internal export buttons are gone; this menu is the one
     * place. Progress exports/shares only (it is a derived view).
     */
    fun launcherExportPayload(
        key: String,
        format: LauncherExport.Format
    ): LauncherExport.Payload? {
        // Second defence behind requestLauncherDataAction: a locked
        // app's payload is only built for the one verified action.
        val allowed = allowedLauncherDataKey == key
        if (allowed) allowedLauncherDataKey = null
        if (!allowed && key in preferences.lockedLauncherApps.value) return null
        return when (key) {
            "study" -> LauncherExport.study(preferences.studyCourses.value, format)
            "popups" -> LauncherExport.popups(
                preferences.flashcardBank.value, preferences.popupSettings.value, format
            )
            "goals" -> LauncherExport.goals(preferences.goals.value, format)
            "alerts" -> LauncherExport.alerts(preferences.alerts.value, format)
            "checklist" -> LauncherExport.checklist(preferences.tasks.value, format)
            "progress" -> LauncherExport.progress(weekProgress.value, format)
            "focus" -> LauncherExport.focus(
                preferences.focusPresets.value, preferences.focusSessions.value, format
            )
            "recharge" -> LauncherExport.recharge(preferences.rechargeMembers.value, format)
            "expense" -> LauncherExport.expense(preferences.expenseState.value, format)
            "qr_scanner" -> LauncherExport.qrHistory(
                com.example.ui.screens.QrScanHistory.load(getApplication()),
                format
            )
            else -> null
        }
    }

    /**
     * Merge-imports one Launcher app's JSON backup file (v1.40.0,
     * Item 4) and returns a user-readable result line. Import only
     * ADDS what is missing — existing data always wins and nothing is
     * deleted (see [LauncherImport]). A bad/wrong file changes
     * nothing: the merge is computed fully before anything is saved.
     */
    fun importLauncherAppData(key: String, raw: String): String {
        // Second defence behind requestLauncherDataAction: importing
        // into a locked app needs the one verified allowance, which
        // this call consumes whether the merge succeeds or not.
        val allowed = allowedLauncherDataKey == key
        if (allowed) allowedLauncherDataKey = null
        if (!allowed && key in preferences.lockedLauncherApps.value) {
            val label = LauncherApps.BY_KEY[key]?.label ?: key
            return "Import failed: $label is locked"
        }
        if (raw.length > 10 * 1024 * 1024) {
            return "Import failed: that file is too large"
        }
        val label = LauncherApps.BY_KEY[key]?.label ?: key
        return try {
            when (key) {
                "study" -> {
                    val result = LauncherImport.mergeStudy(
                        preferences.studyCourses.value, raw
                    )
                    preferences.saveStudyCourses(result.value)
                    rescheduleStudyReminders()
                    result.message(label)
                }
                "popups" -> {
                    val result = LauncherImport.mergePopups(
                        preferences.flashcardBank.value,
                        preferences.popupSettings.value,
                        raw
                    )
                    preferences.saveFlashcardBank(result.value.cards)
                    if (result.value.settingsApplied) {
                        preferences.savePopupSettings(result.value.settings)
                        StudyPopupScheduler.reschedule(
                            getApplication(), result.value.settings
                        )
                    }
                    result.message(label)
                }
                "goals" -> {
                    val result = LauncherImport.mergeGoals(preferences.goals.value, raw)
                    preferences.saveGoals(result.value)
                    result.message(label)
                }
                "alerts" -> {
                    val result = LauncherImport.mergeAlerts(preferences.alerts.value, raw)
                    preferences.saveAlerts(result.value)
                    rescheduleAlertReminders()
                    result.message(label)
                }
                "checklist" -> {
                    val result = LauncherImport.mergeChecklist(
                        preferences.tasks.value, raw
                    )
                    preferences.saveTasks(result.value)
                    rescheduleTaskReminders()
                    result.message(label)
                }
                "focus" -> {
                    val result = LauncherImport.mergeFocus(
                        preferences.focusPresets.value,
                        preferences.focusSessions.value,
                        raw
                    )
                    preferences.saveFocusPresets(result.value.presets)
                    // Same cap the recorder uses, newest sessions kept.
                    preferences.saveFocusSessions(
                        result.value.sessions.takeLast(
                            com.example.data.repository.LauncherPreferences
                                .MAX_FOCUS_SESSIONS
                        )
                    )
                    result.message(label)
                }
                "recharge" -> {
                    val result = LauncherImport.mergeRecharge(
                        preferences.rechargeMembers.value, raw
                    )
                    preferences.saveRechargeMembers(result.value)
                    result.message(label)
                }
                "expense" -> {
                    val result = LauncherImport.mergeExpense(
                        preferences.expenseState.value, raw
                    )
                    preferences.saveExpenseState(result.value)
                    result.message(label)
                }
                "qr_scanner" -> {
                    val history = com.example.ui.screens.QrScanHistory
                    val result = LauncherImport.mergeQrHistory(
                        history.load(getApplication()), raw, history.MAX_HISTORY
                    )
                    history.saveAll(getApplication(), result.value)
                    result.message(label)
                }
                else -> "Import is not available for $label"
            }
        } catch (e: IllegalArgumentException) {
            "Import failed: ${e.message}"
        } catch (_: Exception) {
            "Import failed: that file could not be read as a $label backup"
        }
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

    /** Study Popups delivery (v1.43.0): notification or overlay window. */
    fun setPopupDelivery(delivery: String) =
        savePopupSettings(preferences.popupSettings.value.copy(delivery = delivery))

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

    // v1.29.0: QR Scanner is a Launcher app (no activity, alias, widget
    // or drawer entry — same pattern as Recharge / Expense Manager).
    private val _showQrScanner = MutableStateFlow(false)
    val showQrScanner: StateFlow<Boolean> = _showQrScanner.asStateFlow()

    fun setShowQrScanner(show: Boolean) {
        if (show) guardLauncherOpen("qr_scanner") { _showQrScanner.value = true }
        else _showQrScanner.value = false
    }

    // v1.33.0: Settings > Wallpapers (CSS wallpapers).
    private val _showWallpapers = MutableStateFlow(false)
    val showWallpapers: StateFlow<Boolean> = _showWallpapers.asStateFlow()

    fun setShowWallpapers(show: Boolean) {
        _showWallpapers.value = show
    }

    // ---------------------------------------------------------------------
    // v1.23.0: widget visibility + launcher entries
    // (v1.33.0: the Auto-Reply Bot is gone — only widget visibility stays.)
    // ---------------------------------------------------------------------

    val widgetVisibility = preferences.widgetVisibility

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

    // Screen flags (v1.23.0): the Progress screen.
    // (v1.33.0: the Auto-Reply Bot flag is gone with the bot.)
    private val _showProgress = MutableStateFlow(false)
    val showProgress: StateFlow<Boolean> = _showProgress.asStateFlow()

    fun setShowProgress(show: Boolean) {
        if (show) guardLauncherOpen("progress") { _showProgress.value = true }
        else _showProgress.value = false
    }

    // v1.25.0: the Focus app.
    private val _showFocus = MutableStateFlow(false)
    val showFocus: StateFlow<Boolean> = _showFocus.asStateFlow()

    fun setShowFocus(show: Boolean) {
        if (show) guardLauncherOpen("focus") { _showFocus.value = true }
        else _showFocus.value = false
    }

    // v1.27.0: the two offline Launcher apps — Mobile Recharge Manager
    // and Expense Manager. HTML in a WebView in v1.27.0, native
    // Kotlin/Compose screens from v1.28.0. No Home widget for either.
    private val _showRechargeManager = MutableStateFlow(false)
    val showRechargeManager: StateFlow<Boolean> = _showRechargeManager.asStateFlow()

    fun setShowRechargeManager(show: Boolean) {
        if (show) guardLauncherOpen("recharge") { _showRechargeManager.value = true }
        else _showRechargeManager.value = false
    }

    private val _showExpenseManager = MutableStateFlow(false)
    val showExpenseManager: StateFlow<Boolean> = _showExpenseManager.asStateFlow()

    fun setShowExpenseManager(show: Boolean) {
        if (show) guardLauncherOpen("expense") { _showExpenseManager.value = true }
        else _showExpenseManager.value = false
    }

    // v1.28.0: native Recharge / Expense data (same JSON the HTML apps
    // stored in WebView localStorage) and the one-time migration from it.
    val rechargeMembers = preferences.rechargeMembers
    val expenseState = preferences.expenseState

    fun saveRechargeMembers(members: List<RechargeMember>) {
        preferences.saveRechargeMembers(members)
        // v1.30.0: check validity soon after a plan changes, so an expiry
        // tomorrow is caught even before the next daily run.
        RechargeValidityWorker.enqueueOneTime(getApplication())
    }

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

    // ---------------------------------------------------------------------
    // v1.25.0: Focus — presets, sessions and the live timer
    // ---------------------------------------------------------------------

    val focusPresets = preferences.focusPresets
    val focusSessions = preferences.focusSessions

    fun addFocusPreset(preset: FocusPreset) = preferences.addFocusPreset(preset)
    fun updateFocusPreset(preset: FocusPreset) = preferences.updateFocusPreset(preset)
    fun deleteFocusPreset(id: String) = preferences.deleteFocusPreset(id)
    fun deleteFocusSession(id: String) = preferences.deleteFocusSession(id)

    /**
     * The session that is running right now, or null when none is.
     * v1.42.0: persisted in preferences and mutated only through
     * [FocusTimerController], so the Focus screen, the hourglass service
     * and a process-kill restore all see the same timer.
     */
    val activeFocus: StateFlow<ActiveFocusSession?> = preferences.activeFocusSession

    // Hourglass settings/state (v1.42.0), shown in the Focus screen.
    val hourglassOn = preferences.hourglassOn
    val hourglassLarge = preferences.hourglassLarge
    val hourglassShowTime = preferences.hourglassShowTime
    val focusClockStyle = preferences.focusClockStyle

    fun setHourglassLarge(large: Boolean) = preferences.setHourglassLarge(large)

    fun setHourglassShowTime(show: Boolean) = preferences.setHourglassShowTime(show)

    /** Floating Focus clock face (v1.43.0): hourglass / digital / analog. */
    fun setFocusClockStyle(style: String) = preferences.setFocusClockStyle(style)

    /** Turns the floating hourglass on (permission checked by the screen). */
    fun startHourglass() {
        if (preferences.activeFocusSession.value == null) return
        preferences.setHourglassOn(true)
        FocusHourglassService.start(getApplication())
    }

    /** Turns the floating hourglass off; the session keeps running. */
    fun stopHourglass() {
        preferences.setHourglassOn(false)
        FocusHourglassService.stop(getApplication())
    }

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
    ): Boolean = FocusTimerController.start(
        getApplication(), subject, topic, minutes, studyTaskId, presetId
    )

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

    fun startBreakFocus(minutes: Int) =
        FocusTimerController.startBreak(getApplication(), minutes)

    fun endBreakFocus() {
        FocusTimerController.endBreak(getApplication())
    }

    fun pauseFocusSession() = FocusTimerController.pause(getApplication())

    fun resumeFocusSession() = FocusTimerController.resume(getApplication())

    /** Stops the running session early and records the minutes actually spent. */
    fun stopFocusSession() {
        FocusTimerController.stop(getApplication())
        FocusHourglassService.stop(getApplication())
    }

    /** The timer hit zero: records the full session as completed. */
    fun finishActiveFocus() {
        FocusTimerController.finishIfDue(getApplication())
    }

    /**
     * Opens one screen straight from a launcher entry (v1.23.0): the alias
     * activities are MainActivity subclasses, and MainActivity maps the entry
     * to one of these keys.
     */
    fun openDeepLink(screen: String) {
        when (screen) {
            "progress" -> setShowProgress(true)
            "countdowns" -> setShowAlertsScreen(true)
            "qr_scanner" -> setShowQrScanner(true)
            "tasks", "checklist" -> setShowTasksScreen(true)
            "study" -> setShowStudyManager(true)
            "alerts" -> setShowAlertsScreen(true)
            "popups" -> setShowStudyPopups(true)
            "goals" -> setShowGoals(true)
            "focus" -> setShowFocus(true)
            "cyber" -> openCyberAlert()
            "greeting" -> openGreeting2027()
            "recharge" -> setShowRechargeManager(true)
            "expense" -> setShowExpenseManager(true)
            "backup" -> setShowBackupRestore(true)
            "wallpapers" -> setShowWallpapers(true)
            "low_battery", "appearance", "themes", "automatics" -> setShowAppearance(true)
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
            // v1.36.0: a restored Low Battery state/settings take effect
            // at once (and the window-edge alarm follows the restore).
            refreshLowBatteryMode()
            LowBatteryScheduler.reschedule(getApplication(), preferences)
            // v1.38.0 (§33): a restored auto-backup-on with no folder
            // alerts at once (cooldown still applies).
            viewModelScope.launch(Dispatchers.IO) {
                SystemAlerts.checkOnLaunch(getApplication(), preferences)
            }
        }
        return ok
    }

    /**
     * Backup as a ZIP (v1.35.1): backup.json + every wallpaper JPG in
     * filesDir/wallpapers/ — current wallpaper, downloaded website
     * wallpapers and gallery imports, all as files, so a restore on a
     * fresh install brings the pictures back too. Before, the backup
     * was JSON only: it held the wallpaper names, but the files were
     * never in it, so after a restore every wallpaper was gone.
     * Returns null when the ZIP cannot be built.
     */
    fun exportBackupZip(): ByteArray? =
        WallpaperBackup.buildBackupZip(getApplication(), preferences)

    /**
     * Restores a ZIP backup from [exportBackupZip], or a legacy plain-JSON
     * backup from before v1.35.1. Returns false for an unreadable file.
     */
    fun restoreBackupBytes(bytes: ByteArray): Boolean {
        val ok = WallpaperBackup.restoreBackupBytes(getApplication(), preferences, bytes)
        if (ok) {
            rescheduleStudyReminders()
            rescheduleAlertReminders()
            StudyPopupScheduler.reschedule(getApplication<Application>(), preferences.popupSettings.value)
            refreshLowBatteryMode()
            LowBatteryScheduler.reschedule(getApplication(), preferences)
        }
        return ok
    }

    companion object {
        /** Total file results (media store + walk) the Assistant shows at most. */
        private const val FILE_RESULTS_CAP = 50

        /**
         * The launcher-entry aliases (v1.23.0), by widget key. v1.26.0: the
         * "Drawer Apps Entries" options are gone, so these are only ever
         * switched OFF now (see [disableLauncherAliasEntries]) — the 10
         * Launcher apps must not be shown in the app drawer. Checklist has
         * no entry, and Progress has none either.
         */
        private val ALIAS_COMPONENTS = mapOf(
            "tasks" to "com.example.TasksAlias",
            "study" to "com.example.StudyAlias",
            "alerts" to "com.example.AlertsAlias",
            "popups" to "com.example.PopupsAlias",
            "goals" to "com.example.GoalsAlias",
            "focus" to "com.example.FocusAlias"
        )

    }
}
