package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.BuildConfig
import com.example.data.model.ImageWallpaperSource
import com.example.data.model.ImageWallpapers
import com.example.data.model.AppInfo
import com.example.data.model.LauncherApps
import com.example.data.model.matchesStoredIdentity
import com.example.data.model.resolveAppIdentity
import com.example.service.openBadgeListenerSettings
import com.example.ui.components.AppActionBottomSheet
import com.example.ui.components.AppLockPinDialog
import com.example.ui.components.FavoritesScreen
import com.example.ui.components.UndoBar
import com.example.ui.components.WebAppDataMigration
import com.example.ui.components.ImageWallpaperBackground
import com.example.ui.components.CyberSecurityAlertDialog
import com.example.ui.components.Greeting2027Dialog
import com.example.ui.components.WhatsNewDialog
import com.example.ui.components.scrollablePopupContent
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CardsScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.WallpapersScreen
import com.example.ui.screens.DrawerScreen
import com.example.ui.screens.ExpenseScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HiddenAppsScreen
import com.example.ui.screens.SystemWidgetsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.RechargeScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.util.DownloadedWallpapers
import com.example.ui.screens.StudyManagerScreen
import com.example.ui.screens.StudyPopupsScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.RewardScreen
import com.example.ui.screens.TimeTableScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun MainScreen(
    viewModel: LauncherViewModel,
    onSetDefaultLauncher: () -> Unit
) {
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    val undoMessage by viewModel.undoMessage.collectAsState()

    // Keep auto night mode and the per-hour / per-day wallpaper rotation in step with the clock.
    LaunchedEffect(Unit) {
        while (true) {
            viewModel.refreshAutoNightMode()
            viewModel.refreshAutoWallpaper()
            viewModel.refreshBadgeListenerState()
            // Low Battery Mode (v1.36.0): the minute tick catches the
            // time-window edges while the launcher stays open.
            viewModel.refreshLowBatteryMode()
            delay(60_000L)
        }
    }

    val isDarkTheme by viewModel.isNightMode.collectAsState()
    val allApps by viewModel.installedApps.collectAsState()
    val favoriteAppInfos by viewModel.favoriteAppInfos.collectAsState()
    val favoritePackages by viewModel.favorites.collectAsState()
    val groups by viewModel.groups.collectAsState()
    // v1.41.0: favorites bar rows (1, 2 or 3), cycled by the rainbow line.
    val favoritesRows by viewModel.favoritesRows.collectAsState()

    val showTime by viewModel.showTime.collectAsState()
    val showDate by viewModel.showDate.collectAsState()
    val showAlerts by viewModel.showAlerts.collectAsState()
    val showTasks by viewModel.showTasks.collectAsState()

    val alerts by viewModel.alerts.collectAsState()
    val tasks by viewModel.tasks.collectAsState()

    // v1.37.0 (§30): no fixed themes — colours follow the wallpaper.
    val wallpaperShades by viewModel.wallpaperThemeShades.collectAsState()
    val autoWallpaperMode by viewModel.autoWallpaperMode.collectAsState()
    val showStudyDue by viewModel.showStudyDue.collectAsState()
    val studyDueItems by viewModel.studyDueItems.collectAsState()

    val selectedAppForActions by viewModel.selectedAppForActions.collectAsState()
    val showAddFavoritesScreen by viewModel.showAddFavoritesScreen.collectAsState()
    val showStudyManager by viewModel.showStudyManager.collectAsState()
    val showBackupRestore by viewModel.showBackupRestore.collectAsState()
    val showTimeTable by viewModel.showTimeTable.collectAsState()
    val showCalendar by viewModel.showCalendar.collectAsState()
    val showGoals by viewModel.showGoals.collectAsState()
    val showAlertsScreen by viewModel.showAlertsScreen.collectAsState()
    val showTasksScreen by viewModel.showTasksScreen.collectAsState()
    val showSupport by viewModel.showSupport.collectAsState()
    val goals by viewModel.goals.collectAsState()
    val showGoalsWidget by viewModel.showGoalsWidget.collectAsState()
    val showSearch by viewModel.showSearch.collectAsState()
    val searchAutoVoice by viewModel.searchAutoVoice.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()
    val showHomeSearchBar by viewModel.searchHomeBarEnabled.collectAsState()
    val autoBackupOn by viewModel.autoBackupEnabled.collectAsState()
    val backupFolder by viewModel.backupFolderUri.collectAsState()
    val backupFolderValid by viewModel.backupFolderValid.collectAsState()
    // Settings > Backup & Restore warning (v1.13): shown only when auto-backup is
    // on but its folder cannot actually be used.
    val backupWarning = when {
        !autoBackupOn || backupFolderValid -> null
        backupFolder == null -> "Backup folder not selected"
        else -> "Backup folder unavailable"
    }
    val showHiddenApps by viewModel.showHiddenApps.collectAsState()
    val clockOverride by viewModel.clockOverride.collectAsState()
    val drawerApps by viewModel.drawerApps.collectAsState()
    val showPractice by viewModel.showPractice.collectAsState()
    val showStudyPopups by viewModel.showStudyPopups.collectAsState()
    val showCards by viewModel.showCards.collectAsState()
    // v1.21.0: the AI chat (v1.29.0: countdowns and banners are gone —
    // their data lives in Alerts now).
    val weekProgress by viewModel.weekProgress.collectAsState()
    // v1.29.0: QR Scanner.
    val showQrScanner by viewModel.showQrScanner.collectAsState()
    // v1.33.0: the cleanup note. (v1.34.1: CSS wallpapers are gone.)
    val showWallpapers by viewModel.showWallpapers.collectAsState()
    // v1.34.0: image wallpapers — show in BOTH light and dark mode.
    val imageWallpaperSelection by viewModel.imageWallpaperSelection.collectAsState()
    val cleanupNote by viewModel.cleanupNote.collectAsState()
    // v1.23.0: the Progress screen, plus which Home widgets are switched on.
    // (v1.33.0: the Auto-Reply Bot flag is gone with the bot.)
    val showProgress by viewModel.showProgress.collectAsState()
    val widgetVisibility by viewModel.widgetVisibility.collectAsState()
    // v1.25.0: Focus.
    val showFocus by viewModel.showFocus.collectAsState()
    // v1.27.0: the two offline apps (native from v1.28.0). Hidden apps
    // are needed here so the Favorites pickers never list them.
    // (v1.29.0: Smart App Suggestion row + settings removed.)
    val hiddenApps by viewModel.hiddenApps.collectAsState()
    // v1.26.0: the favorites picker lists installed apps AND the
    // Launcher apps (Settings > Apps), so any of them can be added
    // to the bar. The drawer itself is untouched — it still lists
    // only installed apps (drawerApps below).
    // v1.44.0: hidden installed apps are excluded from this one
    // list, which feeds both the Home favorites bar (via HomeScreen)
    // and the Favorites screen/group editor — so a hidden app shows
    // in neither, while its stored slot/group is preserved and
    // unhiding restores it. Launcher apps are not hidden installed
    // apps and always stay resolvable, so stored Launcher-app
    // favorites/groups display and survive group edits. (Before,
    // the Favorites screen got installed apps only, so Launcher-app
    // favorites showed as raw "sp-launcher:…" slots and group edits
    // silently dropped them.)
    val pickerApps = remember(allApps, hiddenApps) {
        (allApps + LauncherApps.appInfos).filter { app ->
            LauncherApps.isLauncherApp(app.packageName) ||
                (app.id !in hiddenApps && app.packageName !in hiddenApps)
        }
    }
    val showRechargeManager by viewModel.showRechargeManager.collectAsState()
    val showExpenseManager by viewModel.showExpenseManager.collectAsState()
    val rechargeMembers by viewModel.rechargeMembers.collectAsState()
    val expenseState by viewModel.expenseState.collectAsState()
    // v1.28.0: the one-time WebView → native migration runs once, on first
    // launch after the update, through a hidden WebView (see below).
    var webAppMigrationDone by remember { mutableStateOf(viewModel.isWebAppMigrationAttempted()) }
    val studyProgress by viewModel.studyProgress.collectAsState()
    val autoNight by viewModel.autoNightMode.collectAsState()
    val nightStart by viewModel.nightStartMinutes.collectAsState()
    val nightEnd by viewModel.nightEndMinutes.collectAsState()

    // Animations (v1.14.0): lighter Diwali effects, OFF by default.
    val diwaliAnimationsEnabled by viewModel.diwaliAnimationsEnabled.collectAsState()
    val powerSaveMode by viewModel.isPowerSaveMode.collectAsState()

    // App Lock (v1.14.0)
    val lockedApps by viewModel.lockedApps.collectAsState()
    // v1.36.0 (§23/§25/§26): locked Launcher apps, Low Battery Mode,
    // custom drawer tabs.
    val lockedLauncherApps by viewModel.lockedLauncherApps.collectAsState()
    val customTabs by viewModel.customTabs.collectAsState()
    val customTabAssignments by viewModel.customTabAssignments.collectAsState()
    val showAppearance by viewModel.showAppearance.collectAsState()
    val lowBatteryBatteryTrigger by viewModel.lowBatteryBatteryTrigger.collectAsState()
    val lowBatteryTimerTrigger by viewModel.lowBatteryTimerTrigger.collectAsState()
    val lowBatteryPercent by viewModel.lowBatteryPercent.collectAsState()
    val lowBatteryStartMinutes by viewModel.lowBatteryStartMinutes.collectAsState()
    val lowBatteryEndMinutes by viewModel.lowBatteryEndMinutes.collectAsState()
    val lowBatteryActive by viewModel.lowBatteryActive.collectAsState()
    val lowBatteryManual by viewModel.lowBatteryManual.collectAsState()
    val systemAlertsEnabled by viewModel.systemAlertsEnabled.collectAsState()
    val showSystemWidgets by viewModel.showSystemWidgets.collectAsState()
    val systemWidgets by viewModel.systemWidgets.collectAsState()
    // "New tab…" from an app's long-press sheet: the app waiting for its tab.
    var newTabForApp by remember { mutableStateOf<AppInfo?>(null) }
    val appLockDialog by viewModel.appLockDialog.collectAsState()
    val showAppLock by viewModel.showAppLock.collectAsState()

    // Date widget tap target (v1.15.0): in-app Calendar, or the system Calendar app.
    val dateOpensSystem by viewModel.dateOpensSystem.collectAsState()
    val context = LocalContext.current

    // What's New popup (v1.17.0).
    val showWhatsNew by viewModel.showWhatsNew.collectAsState()
    // 2027 Special (v1.42.0): greeting letter + Cyber Security Alert.
    val showGreeting2027 by viewModel.showGreeting2027.collectAsState()
    val showCyberAlert by viewModel.showCyberAlert.collectAsState()

    // Notification badges (v1.18.0): unread counts per package, plus whether
    // the user has granted Notification access at all.
    val badgeCounts by viewModel.badgeCounts.collectAsState()
    val badgeListenerEnabled by viewModel.badgeListenerEnabled.collectAsState()

    // Aaj ka Task (v1.19.4): today's picks (Tasks screen "Aaj" pill), the
    // focus timer and the reward screen. v1.34.1: the morning picker sheet is
    // gone, and Home no longer shows the picks card (v1.22.0) — the dead
    // Home params (todayPickTasks, streak, focus) went with it.
    val todayPicks by viewModel.todayPicks.collectAsState()
    val unlockedReward by viewModel.unlockedReward.collectAsState()

    // True while any fullscreen overlay is up. Drives the touch shield.
    val anyOverlay = showAddFavoritesScreen || showStudyManager || showBackupRestore ||
        showTimeTable || showStudyPopups || showCards || showCalendar || showGoals ||
        showAlertsScreen || showTasksScreen || showSupport || showSearch ||
        showHiddenApps || showPractice || showAppLock || showAppearance ||
        showQrScanner || showProgress || showFocus || showWallpapers ||
        showRechargeManager || showExpenseManager || showSystemWidgets ||
        unlockedReward != null

    // v1.34.0: the image wallpaper — light AND dark mode both (Android
    // jaisa: photo wallpaper hamesha dikhta hai). Since v1.37.0 its
    // colours are also the theme. (v1.34.1: CSS wallpapers are gone.)
    val imageWallpaper = ImageWallpapers.resolve(imageWallpaperSelection)

    // v1.35.0: wallpaper behind the Favorites bar and the status bar too —
    // one flag, shared by HomeScreen (widgets + bar) and the Scaffold below.
    // No wallpaper: everything stays solid, exactly as before.
    val hasImageWallpaper = imageWallpaper !is ImageWallpaperSource.None

    // An animation shows only on the Home page, only when its toggle
    // is on, and never while Battery Saver is on. (Theme-free since
    // v1.37.0 — fixed themes are gone.)
    val onHomePage = pagerState.currentPage == 1
    val showDiwaliAnimations = onHomePage && diwaliAnimationsEnabled && !powerSaveMode

    // Back handling: when not on Center Home page (page 1), pressing Back scrolls back to Home page
    BackHandler(
        enabled = pagerState.currentPage != 1 || showAddFavoritesScreen || showStudyManager ||
            showBackupRestore || showTimeTable || showStudyPopups || showCards || showCalendar ||
            showGoals || showAlertsScreen || showTasksScreen || showSupport || showSearch ||
            showHiddenApps || showPractice || showAppearance || showAppLock ||
            showQrScanner || showProgress || showFocus || showWallpapers ||
            showRechargeManager || showExpenseManager || showSystemWidgets ||
            unlockedReward != null
    ) {
        when {
            unlockedReward != null -> viewModel.dismissReward()
            showAppearance -> viewModel.setShowAppearance(false)
            showSystemWidgets -> viewModel.setShowSystemWidgets(false)
            showExpenseManager -> viewModel.setShowExpenseManager(false)
            showRechargeManager -> viewModel.setShowRechargeManager(false)
            showWallpapers -> viewModel.setShowWallpapers(false)
            showFocus -> viewModel.setShowFocus(false)
            showProgress -> viewModel.setShowProgress(false)
            showQrScanner -> viewModel.setShowQrScanner(false)
            showAppLock -> viewModel.setShowAppLock(false)
            showPractice -> viewModel.setShowPractice(false)
            showHiddenApps -> viewModel.setShowHiddenApps(false)
            showCards -> viewModel.setShowCards(false)
            showCalendar -> viewModel.setShowCalendar(false)
            showGoals -> viewModel.setShowGoals(false)
            showAlertsScreen -> viewModel.setShowAlertsScreen(false)
            showTasksScreen -> viewModel.setShowTasksScreen(false)
            showSupport -> viewModel.setShowSupport(false)
            showSearch -> viewModel.setShowSearch(false)
            showStudyPopups -> viewModel.setShowStudyPopups(false)
            showTimeTable -> viewModel.setShowTimeTable(false)
            showStudyManager -> viewModel.setShowStudyManager(false)
            showBackupRestore -> viewModel.setShowBackupRestore(false)
            showAddFavoritesScreen -> viewModel.setShowAddFavoritesScreen(false)
            pagerState.currentPage != 1 -> coroutineScope.launch { pagerState.animateScrollToPage(1) }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("launcher_main_scaffold"),
        // v1.35.0: transparent while a wallpaper is on, so the wallpaper
        // behind the Scaffold shows through the status bar; solid (as
        // always) when there is no wallpaper.
        containerColor = if (hasImageWallpaper) Color.Transparent
        else MaterialTheme.colorScheme.background
    ) { innerPadding ->
        // v1.35.0: this outer Box is full-screen and ignores innerPadding,
        // so the wallpaper reaches behind the edge-to-edge status bar (and
        // navigation bar). The theme background underneath is the fallback
        // if the wallpaper picture fails to load. The inner Box below still
        // keeps innerPadding, so the clock and widgets never slide under
        // the status bar. (The content inside the inner Box keeps its
        // original indentation — only this wrapper is new.)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // v1.34.0: the image wallpaper sits behind everything and
            // shows in light mode too. (v1.35.0: it is drawn here now,
            // outside the padded Box, so it also reaches behind the
            // status bar. v1.37.0: no fixed themes, no rainbow wash —
            // no wallpaper means the neutral theme background.)
            if (hasImageWallpaper) {
                ImageWallpaperBackground(
                    source = imageWallpaper,
                    isDarkTheme = isDarkTheme,
                    downloadedDir = DownloadedWallpapers.dir(context)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> {
                        // Left Page: Settings
                        SettingsScreen(
                            isDarkTheme = isDarkTheme,
                            onOpenAppearance = { viewModel.setShowAppearance(true) },
                            onOpenWallpapers = { viewModel.setShowWallpapers(true) },
                            onOpenStudyManager = { viewModel.setShowStudyManager(true) },
                            onOpenAlerts = { viewModel.setShowAlertsScreen(true) },
                            onOpenTasks = { viewModel.setShowTasksScreen(true) },
                            onOpenStudyPopups = { viewModel.setShowStudyPopups(true) },
                            onOpenGoals = { viewModel.setShowGoals(true) },
                            onOpenProgress = { viewModel.setShowProgress(true) },
                            onOpenFavorites = { viewModel.setShowAddFavoritesScreen(true) },
                            onOpenBackupRestore = { viewModel.setShowBackupRestore(true) },
                            onOpenSupport = { viewModel.setShowSupport(true) },
                            onOpenQrScanner = { viewModel.setShowQrScanner(true) },
                            onOpenChecklist = { viewModel.setShowTasksScreen(true) },
                            onOpenFocus = { viewModel.setShowFocus(true) },
                            // v1.27.0: What's New reopen and the two offline apps.
                            onOpenWhatsNew = { viewModel.showWhatsNewAgain() },
                            onOpenGreeting2027 = { viewModel.openGreeting2027() },
                            onOpenCyberAlert = { viewModel.openCyberAlert() },
                            onOpenRechargeManager = { viewModel.setShowRechargeManager(true) },
                            onOpenExpenseManager = { viewModel.setShowExpenseManager(true) },
                            // v1.26.0: Add to Favorites from the Apps tab.
                            favorites = favoritePackages,
                            onAddLauncherAppToFavorites = { key ->
                                viewModel.addLauncherAppToFavorites(key)
                            },
                            // v1.28.0: the Apps-tab ⋮ menu — per-app widget
                            // toggle, remove-from-favorites, app settings.
                            isWidgetVisible = { key -> viewModel.isAppWidgetVisible(key) },
                            onToggleAppWidget = { key ->
                                val visible = viewModel.isAppWidgetVisible(key)
                                viewModel.setAppWidgetVisible(key, !visible)
                            },
                            onRemoveLauncherAppFromFavorites = { key ->
                                viewModel.removeLauncherAppFromFavorites(key)
                            },
                            onSetDefaultLauncher = onSetDefaultLauncher,
                            backupWarning = backupWarning,
                            badgesEnabled = badgeListenerEnabled,
                            onOpenBadgeSettings = { openBadgeListenerSettings(context) },
                            // v1.34.1: Clock & Date controls back in Settings.
                            showTime = showTime,
                            showDate = showDate,
                            dateOpensSystem = dateOpensSystem,
                            onToggleShowTime = { viewModel.setShowTime(it) },
                            onToggleShowDate = { viewModel.setShowDate(it) },
                            onSetDateOpensSystem = { viewModel.setDateOpensSystem(it) },
                            // v1.41.0: Appearance row subtitle while Low
                            // Battery Mode overrides Themes/Automatics.
                            lowBatteryActive = lowBatteryActive,
                            // v1.36.0 (§23): ⋮ menu Lock/Unlock, same PIN.
                            lockedLauncherApps = lockedLauncherApps,
                            onToggleLauncherAppLock = { key ->
                                val identity = LauncherApps.packageFor(key)
                                if (viewModel.isAppLocked(identity)) {
                                    viewModel.requestUnlockApp(identity)
                                } else {
                                    viewModel.requestLockApp(identity)
                                }
                            },
                            // v1.40.0 (Item 4): ⋮ menu Import/Export/Share.
                            exportPayload = { key, format ->
                                viewModel.launcherExportPayload(key, format)
                            },
                            onImportLauncherAppData = { key, text ->
                                viewModel.importLauncherAppData(key, text)
                            },
                            // v1.44.0: a locked Launcher app's Export /
                            // Share / Import (and widget toggle) asks
                            // for the App Lock PIN/fingerprint first.
                            onRequestLauncherDataAction = { key, label, actionLabel, keepAllowance, action ->
                                viewModel.requestLauncherDataAction(
                                    key, label, actionLabel, keepAllowance, action
                                )
                            },
                            onLauncherDataActionCancelled = { key ->
                                viewModel.cancelLauncherDataAction(key)
                            },
                            onOpenSystemWidgets = { viewModel.setShowSystemWidgets(true) },
                            systemAlertsEnabled = systemAlertsEnabled,
                            onToggleSystemAlerts = { viewModel.setSystemAlertsEnabled(it) },
                            onCheckForUpdates = { cb -> viewModel.checkForUpdates(cb) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    1 -> {
                        // Center Page: Home
                        HomeScreen(
                            favoriteApps = favoriteAppInfos,
                            allApps = pickerApps,
                            favorites = favoritePackages,
                            groups = groups,
                            showTime = showTime,
                            showDate = showDate,
                            showAlerts = showAlerts,
                            showTasks = showTasks,
                            alerts = alerts,
                            tasks = tasks,
                            showStudyDue = showStudyDue,
                            studyDueItems = studyDueItems,
                            studyProgress = studyProgress,
                            showGoals = showGoalsWidget,
                            goals = goals,
                            isDarkTheme = isDarkTheme,
                            onTickGoal = { id -> viewModel.tickGoal(id) },
                            onOpenGoals = { viewModel.setShowGoals(true) },
                            onAppClick = { app -> viewModel.launchApp(app) },
                            onAppLongClick = { viewModel.setShowAddFavoritesScreen(true) },
                            onEditFavorites = { viewModel.setShowAddFavoritesScreen(true) },
                            onToggleTask = { id -> viewModel.toggleTask(id) },
                            onAddTask = { text -> viewModel.addTask(text) },
                            onOpenAlerts = { viewModel.setShowAlertsScreen(true) },
                            onOpenTasks = { viewModel.setShowTasksScreen(true) },
                            onOpenStudyManager = { viewModel.setShowStudyManager(true) },
                            badgeCounts = badgeCounts,
                            // Date tap (v1.15.0): the in-app Calendar, or the system
                            // Calendar app when the user picked that under Widgets.
                            onOpenCalendar = {
                                if (dateOpensSystem) openSystemCalendar(context)
                                else viewModel.setShowCalendar(true)
                            },
                            // Time tap (v1.15.0): the system Clock app. It did nothing
                            // at all before, so this is pure gain.
                            onTimeClick = { openSystemClock(context) },
                            clockOverrideMillis = clockOverride,
                            isLoadingApps = isLoadingApps,
                            showSearchBar = showHomeSearchBar,
                            onOpenSearch = { autoVoice -> viewModel.openSearch(autoVoice) },
                            showDiwaliAnimations = showDiwaliAnimations,
                            // v1.41.0: favorites bar rows — the rainbow
                            // line cycles 1 -> 2 -> 3 -> 1.
                            favoritesRows = favoritesRows,
                            onCycleFavoritesRows = {
                                viewModel.cycleFavoritesRows()
                            },
                            // v1.22.0: progress bars (v1.29.0: Home banners
                            // and Smart Suggestions removed).
                            weekProgress = weekProgress,
                            onOpenStudyPopups = { viewModel.setShowStudyPopups(true) },
                            // v1.23.0: widget visibility — off means hidden.
                            // v1.25.0: the Study Popups rows inside the
                            // Progress card have no toggle any more — they are
                            // always part of the Progress widget.
                            showProgress = widgetVisibility["progress"] ?: true,
                            showChecklist = widgetVisibility["checklist"] ?: true,
                            showPopupsRow = true,
                            // v1.35.0: widgets go transparent only when an
                            // image wallpaper is actually applied.
                            hasImageWallpaper = hasImageWallpaper,
                            systemWidgets = systemWidgets,
                            onRemoveSystemWidget = { viewModel.removeSystemWidget(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    2 -> {
                        // Right Page: App Drawer
                        DrawerScreen(
                            apps = drawerApps,
                            onOpenSearch = { viewModel.openSearch(false) },
                            isDarkTheme = isDarkTheme,
                            onAppClick = { app -> viewModel.launchApp(app) },
                            onAppLongClick = { app -> viewModel.selectAppForActions(app) },
                            isLoadingApps = isLoadingApps,
                            lockedApps = lockedApps,
                            badgeCounts = badgeCounts,
                            // v1.36.0 (§26): custom tabs.
                            customTabs = customTabs,
                            customTabAssignments = customTabAssignments,
                            onAddCustomTab = { name -> viewModel.addCustomTab(name) },
                            onRenameCustomTab = { id, name ->
                                viewModel.renameCustomTab(id, name)
                            },
                            onDeleteCustomTab = { id -> viewModel.deleteCustomTab(id) },
                            onMoveCustomTab = { id, direction ->
                                viewModel.moveCustomTab(id, direction)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Overlay touch shield (v1.17.0, bug 2): every fullscreen screen
            // above is drawn over the pager, and a tap on an empty part of one
            // used to fall through to the page below — a long-press on the
            // Hidden Apps title gap opened the drawer app's menu underneath.
            // This shield sits between the pager and the overlays and swallows
            // those taps with a no-op clickable (no ripple). Taps on real
            // controls and scrolls inside the screens still work: inner
            // clickables and scrollables consume their gestures first, and a
            // clickable only claims the press, never a drag. It only exists
            // while an overlay is up, so Home/Drawer taps are untouched. The
            // dialogs and bottom sheets need no shield — their Popup windows
            // already consume outside touches with their scrims.
            if (anyOverlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { /* swallow: nothing beneath an overlay may be tapped */ }
                        .testTag("overlay_touch_shield")
                )
            }

            // Fullscreen Favorites (pick apps + groups, drag to reorder)
            // Hidden apps never appear in the Favorite Apps picker or
            // in the group picker, and Launcher apps do (pickerApps).
            if (showAddFavoritesScreen) {
                FavoritesScreen(
                    allApps = pickerApps,
                    initialFavorites = favoritePackages,
                    groups = groups,
                    onSave = { newFavorites -> viewModel.reorderFavorites(newFavorites) },
                    onAddGroup = { packages -> viewModel.addGroup(packages) },
                    onUpdateGroup = { group -> viewModel.updateGroup(group) },
                    onDeleteGroup = { id -> viewModel.deleteGroup(id) },
                    onBack = { viewModel.setShowAddFavoritesScreen(false) }
                )
            }

            // Fullscreen Study Manager
            if (showStudyManager) {
                StudyManagerScreen(
                    viewModel = viewModel,
                    isDarkTheme = isDarkTheme,
                    onBack = { viewModel.setShowStudyManager(false) },
                    onOpenTimeTable = { viewModel.setShowTimeTable(true) }
                )
            }

            // Fullscreen Backup & Restore
            if (showBackupRestore) {
                BackupRestoreScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowBackupRestore(false) }
                )
            }

            // Fullscreen Quick Time Table
            if (showTimeTable) {
                TimeTableScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowTimeTable(false) }
                )
            }

            // Fullscreen Study Popups
            if (showStudyPopups) {
                StudyPopupsScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowStudyPopups(false) }
                )
            }

            // Fullscreen Cards (browse / edit / decks)
            if (showCards) {
                CardsScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowCards(false) }
                )
            }

            // Fullscreen in-app Calendar
            if (showCalendar) {
                CalendarScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowCalendar(false) }
                )
            }

            // Fullscreen Goals (regular activity tracker)
            if (showGoals) {
                GoalsScreen(
                    goals = goals,
                    onAdd = { goal -> viewModel.addGoal(goal) },
                    onUpdate = { goal -> viewModel.updateGoal(goal) },
                    onDelete = { id -> viewModel.deleteGoal(id) },
                    onReset = { id -> viewModel.resetGoal(id) },
                    onBack = { viewModel.setShowGoals(false) }
                )
            }

            // Fullscreen Alerts (reminders with optional notifications)
            if (showAlertsScreen) {
                AlertsScreen(
                    alerts = alerts,
                    onAddAlert = { viewModel.addAlert(it) },
                    onEditAlert = { viewModel.updateAlert(it) },
                    onRemoveAlert = { viewModel.removeAlert(it) },
                    onMoveAlert = { id, dir -> viewModel.moveAlert(id, dir) },
                    onPinAlert = { id, pinned -> viewModel.setAlertPinned(id, pinned) },
                    onArchiveAlert = { id, archived -> viewModel.setAlertArchived(id, archived) },
                    onBack = { viewModel.setShowAlertsScreen(false) }
                )
            }

            // Fullscreen Tasks (things to do, with due dates and reminders)
            if (showTasksScreen) {
                TasksScreen(
                    tasks = tasks,
                    onAddTask = { viewModel.addTask(it) },
                    onRemoveTask = { viewModel.removeTask(it) },
                    onEditTaskItem = { task -> viewModel.updateTaskItem(task) },
                    onMoveTask = { id, dir -> viewModel.moveTask(id, dir) },
                    onToggleTask = { id -> viewModel.toggleTask(id) },
                    // Aaj ka Task (v1.19.4): pick or unpick straight from the list.
                    // v1.34.1: the "AAJ KA TASK" strip and the picker are gone;
                    // the per-task "Aaj" pill below is the only way to pick now.
                    todayPicks = todayPicks,
                    onToggleTodayPick = { id -> viewModel.toggleTodayPick(id) },
                    onBack = { viewModel.setShowTasksScreen(false) }
                )
            }

            // Fullscreen Universal Search (its menu is the door to the vault and to App Lock)
            if (showSearch) {
                SearchScreen(
                    viewModel = viewModel,
                    autoStartVoice = searchAutoVoice,
                    onBack = { viewModel.setShowSearch(false) }
                )
            }

            // The vault, opened from the search menu (Hidden Apps, PIN first)
            if (showHiddenApps) {
                HiddenAppsScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowHiddenApps(false) }
                )
            }

            // App Lock management (locked apps + change PIN), from the search menu
            if (showAppLock) {
                AppLockScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowAppLock(false) }
                )
            }

            // Fullscreen flashcard Practice
            if (showPractice) {
                PracticeScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowPractice(false) }
                )
            }

            // Fullscreen Support (tips + links)
            if (showSupport) {
                SupportScreen(onBack = { viewModel.setShowSupport(false) })
            }

            // v1.29.0: QR Scanner (Launcher app — no activity, alias or widget).
            if (showQrScanner) {
                QrScannerScreen(
                    onBack = { viewModel.setShowQrScanner(false) }
                )
            }

            // v1.34.0: image wallpapers (Settings > Wallpapers).
            if (showWallpapers) {
                WallpapersScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowWallpapers(false) }
                )
            }

            // v1.23.0: the 7-day Progress screen.
            if (showProgress) {
                ProgressScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowProgress(false) },
                    onOpenTasks = { viewModel.setShowTasksScreen(true) },
                    onOpenAlerts = { viewModel.setShowAlertsScreen(true) },
                    onOpenStudyManager = { viewModel.setShowStudyManager(true) },
                    onOpenStudyPopups = { viewModel.setShowStudyPopups(true) },
                    onOpenFocus = { viewModel.setShowFocus(true) }
                )
            }

            // v1.25.0: Focus.
            if (showFocus) {
                FocusScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowFocus(false) },
                    onOpenProgress = {
                        viewModel.setShowFocus(false)
                        viewModel.setShowProgress(true)
                    }
                )
            }

            // v1.27.0: the two offline Launcher apps (native from v1.28.0).
            if (showRechargeManager) {
                RechargeScreen(
                    members = rechargeMembers,
                    onSaveMembers = { viewModel.saveRechargeMembers(it) },
                    onBack = { viewModel.setShowRechargeManager(false) }
                )
            }

            if (showExpenseManager) {
                ExpenseScreen(
                    state = expenseState,
                    onSaveState = { viewModel.saveExpenseState(it) },
                    onBack = { viewModel.setShowExpenseManager(false) }
                )
            }

            // v1.41.0: Appearance — Themes, Automatics and Low
            // Battery Mode in sections on one screen (UI merge only).
            if (showAppearance) {
                val batteryNow = viewModel.lowBatteryStateNow()
                AppearanceScreen(
                    wallpaperShades = wallpaperShades,
                    hasWallpaper = hasImageWallpaper,
                    isDarkTheme = isDarkTheme,
                    onToggleNightMode = { viewModel.setNightMode(it) },
                    autoNightEnabled = autoNight,
                    nightStartMinutes = nightStart,
                    nightEndMinutes = nightEnd,
                    onToggleAutoNight = { viewModel.setAutoNightMode(it) },
                    onSetNightWindow = { start, end ->
                        viewModel.setNightWindow(start, end)
                    },
                    autoWallpaperMode = autoWallpaperMode,
                    onSetAutoWallpaperMode = { viewModel.setAutoWallpaperMode(it) },
                    diwaliAnimationsEnabled = diwaliAnimationsEnabled,
                    onToggleDiwaliAnimations = {
                        viewModel.setDiwaliAnimationsEnabled(it)
                    },
                    lowBatteryBatteryTrigger = lowBatteryBatteryTrigger,
                    onToggleLowBatteryBatteryTrigger = {
                        viewModel.setLowBatteryBatteryTrigger(it)
                    },
                    lowBatteryTimerTrigger = lowBatteryTimerTrigger,
                    onToggleLowBatteryTimerTrigger = {
                        viewModel.setLowBatteryTimerTrigger(it)
                    },
                    lowBatteryPercent = lowBatteryPercent,
                    onSetLowBatteryPercent = { viewModel.setLowBatteryPercent(it) },
                    lowBatteryStartMinutes = lowBatteryStartMinutes,
                    lowBatteryEndMinutes = lowBatteryEndMinutes,
                    onSetLowBatteryWindow = { start, end ->
                        viewModel.setLowBatteryWindow(start, end)
                    },
                    lowBatteryActive = lowBatteryActive,
                    lowBatteryManual = lowBatteryManual,
                    currentBatteryPercent = batteryNow.percent,
                    isCharging = batteryNow.charging,
                    onSetLowBatteryManual = { viewModel.setLowBatteryManual(it) },
                    onBack = { viewModel.setShowAppearance(false) }
                )
            }

            // v1.38.0 (§21): Settings > System Widgets picker.
            if (showSystemWidgets) {
                SystemWidgetsScreen(
                    added = systemWidgets,
                    onAdd = { viewModel.addSystemWidget(it) },
                    onRemove = { viewModel.removeSystemWidget(it) },
                    onBack = { viewModel.setShowSystemWidgets(false) }
                )
            }

            // v1.28.0: one-time WebView → native migration. Runs once, on
            // first launch after the update, through a hidden WebView that
            // reads the old localStorage keys; afterwards the flag is set
            // and this leaves the composition.
            if (!webAppMigrationDone) {
                WebAppDataMigration { rechargeJson, expenseJson ->
                    viewModel.migrateWebAppData(rechargeJson, expenseJson)
                    webAppMigrationDone = true
                }
            }

            // Aaj ka Task (v1.19.4): the reward screen a pure task opens. It sits
            // above every other overlay, because it is the answer to the tap that
            // just happened — nothing should cover it.
            unlockedReward?.let { movie ->
                RewardScreen(
                    movie = movie,
                    onDismiss = { viewModel.dismissReward() }
                )
            }

            // Delete-undo bar (drawn here; the sheet draws its own copy so it stays reachable)
            UndoBar(
                message = undoMessage,
                onUndo = { viewModel.performUndo() },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            } // inner Box — padded content (v1.35.0)
        } // outer Box — full-screen wallpaper layer (v1.35.0)
    }

    // App Action Bottom Sheet (from Drawer long press)
    selectedAppForActions?.let { app ->
        // v1.41.0 identity: favorites/lock/tab state is per entry,
        // with legacy bare-package entries meaning the main entry
        // (lock: covering every icon, so no bypass).
        val isFav = favoritePackages.any { slot -> app.matchesStoredIdentity(slot) }
        val isLocked = app.id in lockedApps || app.packageName in lockedApps
        AppActionBottomSheet(
            app = app,
            isFavorite = isFav,
            onToggleFavorite = { viewModel.toggleFavorite(app) },
            onAppInfo = { viewModel.openAppInfo(app.packageName) },
            onUninstall = { viewModel.uninstallApp(app.packageName) },
            onDismiss = { viewModel.selectAppForActions(null) },
            isLocked = isLocked,
            onToggleLock = {
                if (isLocked) viewModel.requestUnlockApp(app.id)
                else viewModel.requestLockApp(app.id)
            },
            onShare = { viewModel.shareApp(app.packageName, app.label) },
            // v1.36.0 (§26): Move to tab (one entry, one tab).
            customTabs = customTabs,
            currentTabId = customTabAssignments[app.id]
                ?: if (app.isMainEntry) customTabAssignments[app.packageName] else null,
            onMoveToTab = { tabId -> viewModel.moveAppToCustomTab(app, tabId) },
            onNewTab = { newTabForApp = app }
        )
    }

    // v1.36.0 (§26): "New tab…" from the long-press sheet — name the
    // tab, and the app that asked moves straight into it.
    newTabForApp?.let { app ->
        var tabName by remember(app.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newTabForApp = null },
            title = { Text("New tab") },
            text = {
                Column(modifier = Modifier.scrollablePopupContent()) {
                    Text(
                        "Enter a name for the tab — this app will move into that tab.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = tabName,
                        onValueChange = { tabName = it.take(30) },
                        label = { Text("Tab name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_custom_tab_name_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val tab = viewModel.addCustomTab(tabName)
                        if (tab != null) {
                            viewModel.moveAppToCustomTab(app, tab.id)
                        } else {
                            Toast.makeText(
                                context,
                                "Tab not created — the name is empty or you already have 20 tabs",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        newTabForApp = null
                    },
                    enabled = tabName.isNotBlank(),
                    modifier = Modifier.testTag("new_custom_tab_create_btn")
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { newTabForApp = null }) { Text("Cancel") }
            }
        )
    }

    // App Lock PIN dialog (set / verify to open / verify to unlock / change PIN)
    appLockDialog?.let { dialog ->
        val appLabel = when (dialog) {
            is AppLockDialog.SetupPin ->
                LauncherApps.entryFor(dialog.packageName)?.label
                    ?: allApps.resolveAppIdentity(dialog.packageName)?.label
                    ?: dialog.packageName
            is AppLockDialog.VerifyToLaunch -> dialog.app.label
            is AppLockDialog.VerifyToUnlock ->
                LauncherApps.entryFor(dialog.packageName)?.label
                    ?: allApps.resolveAppIdentity(dialog.packageName)?.label
                    ?: dialog.packageName
            is AppLockDialog.VerifyToOpenLauncherApp -> dialog.label
            is AppLockDialog.VerifyToRunLauncherDataAction -> dialog.label
            AppLockDialog.ChangePin -> ""
        }
        val setupPackage = (dialog as? AppLockDialog.SetupPin)?.packageName
        AppLockPinDialog(
            dialog = dialog,
            appLabel = appLabel,
            onDismiss = { viewModel.dismissAppLockDialog() },
            onSetupPin = { pin ->
                setupPackage?.let { viewModel.saveAppLockPinAndLock(pin, it) }
            },
            onVerifyPin = { pin -> viewModel.verifyAppLockPin(pin) },
            onSubmitVerify = { pin -> viewModel.submitAppLockPin(pin) },
            onSubmitBiometric = { viewModel.submitAppLockBiometric() },
            onChangePin = { pin -> viewModel.changeAppLockPin(pin) },
            pinRetryRemainingMs = { viewModel.appLockPinRetryRemainingMs() }
        )
    }

    // 2027 Special (v1.42.0): the greeting letter comes first in January;
    // What's New waits behind it. The cyber alert opens from the greeting,
    // its notification, or Settings — never stacked under the greeting.
    if (showGreeting2027) {
        Greeting2027Dialog(
            onDismiss = { viewModel.dismissGreeting2027() },
            onOpenCyberAlert = {
                viewModel.dismissGreeting2027()
                viewModel.openCyberAlert()
            },
            onOpenWallpapers = {
                viewModel.dismissGreeting2027()
                viewModel.setShowWallpapers(true)
            }
        )
    } else if (showCyberAlert) {
        CyberSecurityAlertDialog(onDismiss = { viewModel.dismissCyberAlert() })
    }

    // What's New (v1.17.0): once after an update. Dismissing by any means
    // records the version, so it never shows again for this version.
    if (showWhatsNew && !showGreeting2027 && !showCyberAlert) {
        WhatsNewDialog(
            versionName = BuildConfig.VERSION_NAME,
            cleanupNote = cleanupNote.ifBlank { null },
            onDismiss = { viewModel.dismissWhatsNew() }
        )
    }

}

/** Opens the system Clock app (alarms tab). No clock app -> a toast, never a crash. */
private fun openSystemClock(context: Context) {
    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No clock app found", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Opens the system Calendar app at today. No calendar app -> a toast, never a crash.
 * Needs no permission: viewing the calendar is a plain ACTION_VIEW.
 */
private fun openSystemCalendar(context: Context) {
    val timeUri = CalendarContract.CONTENT_URI.buildUpon()
        .appendPath("time")
        .appendPath(System.currentTimeMillis().toString())
        .build()
    val intent = Intent(Intent.ACTION_VIEW, timeUri)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No calendar app found", Toast.LENGTH_SHORT).show()
    }
}
