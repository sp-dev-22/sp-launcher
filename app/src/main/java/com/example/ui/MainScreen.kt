package com.example.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.BuildConfig
import com.example.data.model.LauncherApps
import com.example.service.openBadgeListenerSettings
import com.example.ui.anim.RainbowBackground
import com.example.ui.components.AppActionBottomSheet
import com.example.ui.components.AppLockPinDialog
import com.example.ui.components.FavoritesScreen
import com.example.ui.components.HiddenSuggestionPinDialog
import com.example.data.model.SuggestionItem
import com.example.ui.components.ThemesSheet
import com.example.ui.components.UndoBar
import com.example.ui.components.WebAppDataMigration
import com.example.ui.components.WhatsNewDialog
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AutoAnimationsScreen
import com.example.ui.screens.AutoReplyBotScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AiContentScreen
import com.example.ui.screens.AiMemoryScreen
import com.example.ui.screens.AiSettingsScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.BannersScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CardsScreen
import com.example.ui.screens.CountdownsScreen
import com.example.ui.screens.DrawerScreen
import com.example.ui.screens.ExpenseScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HiddenAppsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationTextsScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.RechargeScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyManagerScreen
import com.example.ui.screens.StudyPopupsScreen
import com.example.ui.screens.SuggestionSettingsScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TodayPickerSheet
import com.example.ui.screens.RewardScreen
import com.example.ui.screens.TimeTableScreen
import com.example.ui.theme.LauncherTheme
import com.example.ui.theme.isRainbowTheme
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

    // Keep auto night mode and the per-hour / per-day theme rotation in step with the clock.
    LaunchedEffect(Unit) {
        while (true) {
            viewModel.refreshAutoNightMode()
            viewModel.refreshAutoTheme()
            viewModel.refreshBadgeListenerState()
            // v1.27.0: suggestions follow the hour — recompute as time passes.
            viewModel.refreshSuggestions()
            delay(60_000L)
        }
    }

    val isDarkTheme by viewModel.isNightMode.collectAsState()
    val allApps by viewModel.installedApps.collectAsState()
    val favoriteAppInfos by viewModel.favoriteAppInfos.collectAsState()
    val favoritePackages by viewModel.favorites.collectAsState()
    val groups by viewModel.groups.collectAsState()
    // v1.26.0: the favorites picker lists installed apps AND the 11
    // Launcher apps (Settings > Apps), so any of them can be added to the
    // bar. The drawer itself is untouched — it still lists only installed
    // apps (drawerApps below).
    val pickerApps = remember(allApps) { allApps + LauncherApps.appInfos }
    // v1.26.0: favorites bar expanded (2 rows) or collapsed (1 row).
    val favoritesExpanded by viewModel.favoritesExpanded.collectAsState()

    val showTime by viewModel.showTime.collectAsState()
    val showDate by viewModel.showDate.collectAsState()
    val showAlerts by viewModel.showAlerts.collectAsState()
    val showTasks by viewModel.showTasks.collectAsState()

    val alerts by viewModel.alerts.collectAsState()
    val tasks by viewModel.tasks.collectAsState()

    // Themes
    val themeKey by viewModel.themeKey.collectAsState()
    val autoThemeMode by viewModel.autoThemeMode.collectAsState()
    val showAutoAnimations by viewModel.showAutoAnimations.collectAsState()
    val showStudyDue by viewModel.showStudyDue.collectAsState()
    val studyDueItems by viewModel.studyDueItems.collectAsState()

    val selectedAppForActions by viewModel.selectedAppForActions.collectAsState()
    val showAddFavoritesScreen by viewModel.showAddFavoritesScreen.collectAsState()
    val showThemesSheet by viewModel.showThemesSheet.collectAsState()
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
    // v1.21.0: countdowns, banners and the AI chat.
    val countdowns by viewModel.countdowns.collectAsState()
    val homeBanners by viewModel.homeBanners.collectAsState()
    val weekProgress by viewModel.weekProgress.collectAsState()
    val showCountdowns by viewModel.showCountdowns.collectAsState()
    val showBanners by viewModel.showBanners.collectAsState()
    val showAiChat by viewModel.showAiChat.collectAsState()
    val showAiSettings by viewModel.showAiSettings.collectAsState()
    val showAiMemory by viewModel.showAiMemory.collectAsState()
    // v1.23.0: Auto-Reply Bot and the Progress screen, plus which Home
    // widgets are switched on.
    val showAutoReplyBot by viewModel.showAutoReplyBot.collectAsState()
    val showProgress by viewModel.showProgress.collectAsState()
    val widgetVisibility by viewModel.widgetVisibility.collectAsState()
    // v1.25.0: Focus, Notification Texts, and the AI content viewer.
    val showFocus by viewModel.showFocus.collectAsState()
    val showNotificationTexts by viewModel.showNotificationTexts.collectAsState()
    val openAiContent by viewModel.openAiContent.collectAsState()
    // v1.27.0: Smart App Suggestion row + settings, and the two offline
    // apps (native from v1.28.0). Hidden apps are needed here twice: the
    // Favorites pickers must never list them, and a frozen suggestion
    // needs the vault PIN to open.
    val suggestions by viewModel.suggestions.collectAsState()
    val suggestionsEnabled by viewModel.suggestionsEnabled.collectAsState()
    val usageAccessGranted by viewModel.usageAccessGranted.collectAsState()
    val hiddenApps by viewModel.hiddenApps.collectAsState()
    val showSuggestionSettings by viewModel.showSuggestionSettings.collectAsState()
    val suggestionMode by viewModel.suggestionMode.collectAsState()
    val suggestionWindows by viewModel.suggestionWindows.collectAsState()
    val showRechargeManager by viewModel.showRechargeManager.collectAsState()
    val showExpenseManager by viewModel.showExpenseManager.collectAsState()
    val rechargeMembers by viewModel.rechargeMembers.collectAsState()
    val expenseState by viewModel.expenseState.collectAsState()
    // v1.28.0: the one-time WebView → native migration runs once, on first
    // launch after the update, through a hidden WebView (see below).
    var webAppMigrationDone by remember { mutableStateOf(viewModel.isWebAppMigrationAttempted()) }
    // v1.27.0: the frozen hidden suggestion waiting for its PIN/fingerprint.
    var pendingHiddenSuggestion by remember { mutableStateOf<SuggestionItem?>(null) }
    val studyProgress by viewModel.studyProgress.collectAsState()
    val autoNight by viewModel.autoNightMode.collectAsState()
    val nightStart by viewModel.nightStartMinutes.collectAsState()
    val nightEnd by viewModel.nightEndMinutes.collectAsState()

    // Theme animations (v1.14.0): lighter Diwali effects, OFF by default.
    val diwaliAnimationsEnabled by viewModel.diwaliAnimationsEnabled.collectAsState()
    val powerSaveMode by viewModel.isPowerSaveMode.collectAsState()

    // App Lock (v1.14.0)
    val lockedApps by viewModel.lockedApps.collectAsState()
    val appLockDialog by viewModel.appLockDialog.collectAsState()
    val showAppLock by viewModel.showAppLock.collectAsState()

    // Date widget tap target (v1.15.0): in-app Calendar, or the system Calendar app.
    val dateOpensSystem by viewModel.dateOpensSystem.collectAsState()
    val context = LocalContext.current

    // What's New popup (v1.17.0).
    val showWhatsNew by viewModel.showWhatsNew.collectAsState()

    // Notification badges (v1.18.0): unread counts per package, plus whether
    // the user has granted Notification access at all.
    val badgeCounts by viewModel.badgeCounts.collectAsState()
    val badgeListenerEnabled by viewModel.badgeListenerEnabled.collectAsState()

    // Aaj ka Task (v1.19.4): today's picks, the streak, the focus timer, the
    // morning picker sheet and the reward screen.
    val todayPickTasks by viewModel.todayPickTasks.collectAsState()
    val todayPicks by viewModel.todayPicks.collectAsState()
    val todayStreak by viewModel.todayStreak.collectAsState()
    val todayBestStreak by viewModel.streakBest.collectAsState()
    val focusTaskId by viewModel.focusTaskId.collectAsState()
    val focusEndsAtMillis by viewModel.focusEndsAtMillis.collectAsState()
    val showTodayPicker by viewModel.showTodayPicker.collectAsState()
    val unlockedReward by viewModel.unlockedReward.collectAsState()

    // True while any fullscreen overlay is up (all of them, including
    // Automatics, which is drawn after the Scaffold). Drives the touch shield.
    val anyOverlay = showAddFavoritesScreen || showStudyManager || showBackupRestore ||
        showTimeTable || showStudyPopups || showCards || showCalendar || showGoals ||
        showAlertsScreen || showTasksScreen || showSupport || showSearch ||
        showHiddenApps || showPractice || showAppLock || showAutoAnimations ||
        showCountdowns || showBanners || showAiChat || showAiSettings || showAiMemory ||
        showAutoReplyBot || showProgress || showFocus || showNotificationTexts ||
        showRechargeManager || showExpenseManager || showSuggestionSettings ||
        openAiContent != null ||
        unlockedReward != null

    val currentTheme = LauncherTheme.fromKey(themeKey)
    val rainbow = isRainbowTheme(currentTheme)

    // An animation shows only on the Home page, only with its own theme active, only
    // when its toggle is on, and never while Battery Saver is on.
    val onHomePage = pagerState.currentPage == 1
    val showDiwaliAnimations = onHomePage && rainbow && diwaliAnimationsEnabled && !powerSaveMode

    // Back handling: when not on Center Home page (page 1), pressing Back scrolls back to Home page
    BackHandler(
        enabled = pagerState.currentPage != 1 || showAddFavoritesScreen || showStudyManager ||
            showBackupRestore || showTimeTable || showStudyPopups || showCards || showCalendar ||
            showGoals || showAlertsScreen || showTasksScreen || showSupport || showSearch ||
            showHiddenApps || showPractice || showAutoAnimations || showAppLock ||
            showCountdowns || showBanners || showAiChat || showAiSettings || showAiMemory ||
            showAutoReplyBot || showProgress || showFocus || showNotificationTexts ||
            showRechargeManager || showExpenseManager || showSuggestionSettings ||
            openAiContent != null ||
            unlockedReward != null
    ) {
        when {
            unlockedReward != null -> viewModel.dismissReward()
            openAiContent != null -> viewModel.setOpenAiContent(null)
            showSuggestionSettings -> viewModel.setShowSuggestionSettings(false)
            showExpenseManager -> viewModel.setShowExpenseManager(false)
            showRechargeManager -> viewModel.setShowRechargeManager(false)
            showNotificationTexts -> viewModel.setShowNotificationTexts(false)
            showFocus -> viewModel.setShowFocus(false)
            showAiMemory -> viewModel.setShowAiMemory(false)
            showAiSettings -> viewModel.setShowAiSettings(false)
            showAiChat -> viewModel.setShowAiChat(false)
            showAutoReplyBot -> viewModel.setShowAutoReplyBot(false)
            showProgress -> viewModel.setShowProgress(false)
            showBanners -> viewModel.setShowBanners(false)
            showCountdowns -> viewModel.setShowCountdowns(false)
            showAutoAnimations -> viewModel.setShowAutoAnimations(false)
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
        containerColor = if (rainbow) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Rainbow theme: a soft rainbow wash behind everything.
            if (rainbow) {
                RainbowBackground(dark = isDarkTheme)
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> {
                        // Left Page: Settings
                        SettingsScreen(
                            isDarkTheme = isDarkTheme,
                            onOpenThemes = { viewModel.setShowThemesSheet(true) },
                            onOpenAutoAnimations = { viewModel.setShowAutoAnimations(true) },
                            onOpenStudyManager = { viewModel.setShowStudyManager(true) },
                            onOpenAlerts = { viewModel.setShowAlertsScreen(true) },
                            onOpenTasks = { viewModel.setShowTasksScreen(true) },
                            onOpenStudyPopups = { viewModel.setShowStudyPopups(true) },
                            onOpenGoals = { viewModel.setShowGoals(true) },
                            onOpenProgress = { viewModel.setShowProgress(true) },
                            onOpenFavorites = { viewModel.setShowAddFavoritesScreen(true) },
                            onOpenBackupRestore = { viewModel.setShowBackupRestore(true) },
                            onOpenSupport = { viewModel.setShowSupport(true) },
                            onOpenCountdowns = { viewModel.setShowCountdowns(true) },
                            onOpenBanners = { viewModel.setShowBanners(true) },
                            onOpenAiChat = { viewModel.setShowAiChat(true) },
                            onOpenAutoReplyBot = { viewModel.setShowAutoReplyBot(true) },
                            onOpenChecklist = { viewModel.setShowTasksScreen(true) },
                            onOpenFocus = { viewModel.setShowFocus(true) },
                            onOpenNotificationTexts = { viewModel.setShowNotificationTexts(true) },
                            // v1.27.0: Smart Suggestions settings, What's New
                            // reopen, and the two offline apps.
                            onOpenSuggestionSettings = { viewModel.setShowSuggestionSettings(true) },
                            onOpenWhatsNew = { viewModel.showWhatsNewAgain() },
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
                            onOpenAppSettings = { key -> viewModel.openAppSettings(key) },
                            onSetDefaultLauncher = onSetDefaultLauncher,
                            backupWarning = backupWarning,
                            badgesEnabled = badgeListenerEnabled,
                            onOpenBadgeSettings = { openBadgeListenerSettings(context) },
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
                            // Aaj ka Task (v1.19.4)
                            todayPicks = todayPickTasks,
                            todayStreak = todayStreak,
                            todayBestStreak = todayBestStreak,
                            focusTaskId = focusTaskId,
                            focusEndsAtMillis = focusEndsAtMillis.takeIf { focusTaskId != null },
                            onOpenTodayPicker = { viewModel.setShowTodayPicker(true) },
                            onStartFocus = { taskId, minutes ->
                                viewModel.startFocus(taskId, minutes)
                            },
                            onStopFocus = { viewModel.stopFocus() },
                            // v1.26.0: favorites bar expansion — the rainbow
                            // line between the search bar and the bar toggles it.
                            favoritesExpanded = favoritesExpanded,
                            onToggleFavoritesExpanded = {
                                viewModel.setFavoritesExpanded(!favoritesExpanded)
                            },
                            // v1.27.0: Smart App Suggestion — the 3rd row.
                            // A normal suggestion launches straight away; a
                            // frozen hidden one asks for the vault PIN (or
                            // fingerprint) first and opens only once.
                            // v1.28.0: OFF hides the row; ON without Usage
                            // Access shows the prompt card instead.
                            suggestions = suggestions,
                            suggestionsEnabled = suggestionsEnabled,
                            usageAccessGranted = usageAccessGranted,
                            onSuggestionClick = { item ->
                                if (item.hidden) pendingHiddenSuggestion = item
                                else viewModel.launchApp(item.app)
                            },
                            onOpenUsageAccessSettings = {
                                viewModel.openUsageAccessSettings(context)
                            },
                            // v1.22.0: progress bars + several Home banners
                            weekProgress = weekProgress,
                            onOpenStudyPopups = { viewModel.setShowStudyPopups(true) },
                            homeBanners = homeBanners,
                            onDismissBanner = { id -> viewModel.dismissHomeBanner(id) },
                            onOpenBanners = { viewModel.setShowBanners(true) },
                            countdowns = countdowns,
                            onOpenCountdowns = { viewModel.setShowCountdowns(true) },
                            // v1.23.0: widget visibility — off means hidden.
                            // v1.25.0: the Study Popups rows inside the
                            // Progress card have no toggle any more — they are
                            // always part of the Progress widget.
                            showProgress = widgetVisibility["progress"] ?: true,
                            showBannersWidget = widgetVisibility["banners"] ?: true,
                            showCountdownsWidget = widgetVisibility["countdowns"] ?: true,
                            showChecklist = widgetVisibility["checklist"] ?: true,
                            showPopupsRow = true,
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
            // v1.27.0: hidden apps never appear in the Favorite Apps picker
            // or in the group picker (both lists come from this one list).
            if (showAddFavoritesScreen) {
                FavoritesScreen(
                    allApps = allApps.filter { it.packageName !in hiddenApps },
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
                    todayPicks = todayPicks,
                    onToggleTodayPick = { id -> viewModel.toggleTodayPick(id) },
                    onOpenTodayPicker = { viewModel.setShowTodayPicker(true) },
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

            // v1.21.0: countdowns, banners, the AI chat and its setup. Settings is
            // drawn above the chat, because it opens from the chat's gear.
            if (showCountdowns) {
                CountdownsScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowCountdowns(false) }
                )
            }

            if (showBanners) {
                BannersScreen(
                    viewModel = viewModel,
                    isDarkTheme = isDarkTheme,
                    onBack = { viewModel.setShowBanners(false) }
                )
            }

            if (showAiChat) {
                AiChatScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowAiChat(false) },
                    onOpenSettings = { viewModel.setShowAiSettings(true) }
                )
            }

            if (showAiSettings) {
                AiSettingsScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowAiSettings(false) },
                    onOpenMemory = { viewModel.setShowAiMemory(true) }
                )
            }

            if (showAiMemory) {
                AiMemoryScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowAiMemory(false) }
                )
            }

            // v1.23.0: Auto-Reply Bot and the 7-day Progress screen.
            if (showAutoReplyBot) {
                AutoReplyBotScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowAutoReplyBot(false) }
                )
            }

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

            // v1.25.0: Focus, Notification Texts, and the AI content viewer.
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

            if (showNotificationTexts) {
                NotificationTextsScreen(
                    viewModel = viewModel,
                    onBack = { viewModel.setShowNotificationTexts(false) }
                )
            }

            // v1.27.0: the two offline Launcher apps (native from v1.28.0)
            // and Smart Suggestion settings.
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

            if (showSuggestionSettings) {
                SuggestionSettingsScreen(
                    mode = suggestionMode,
                    windows = suggestionWindows,
                    allApps = allApps,
                    hiddenApps = hiddenApps,
                    onSetMode = { viewModel.setSuggestionMode(it) },
                    onAddWindow = { viewModel.addSuggestionWindow(it) },
                    onDeleteWindow = { viewModel.deleteSuggestionWindow(it) },
                    suggestionsEnabled = suggestionsEnabled,
                    onSetSuggestionsEnabled = { viewModel.setSuggestionsEnabled(it) },
                    usageAccessGranted = usageAccessGranted,
                    onOpenUsageAccessSettings = {
                        viewModel.openUsageAccessSettings(context)
                    },
                    onBack = { viewModel.setShowSuggestionSettings(false) }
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

            openAiContent?.let { block ->
                AiContentScreen(
                    block = block,
                    viewModel = viewModel,
                    onBack = { viewModel.setOpenAiContent(null) }
                )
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
        }
    }

    // Aaj ka Task (v1.19.4): the morning picker — 1 to 3 of the existing tasks.
    if (showTodayPicker) {
        TodayPickerSheet(
            tasks = tasks,
            selected = todayPicks,
            onSave = { ids -> viewModel.setTodayPicks(ids) },
            onDismiss = { viewModel.setShowTodayPicker(false) }
        )
    }

    // App Action Bottom Sheet (from Drawer long press)
    selectedAppForActions?.let { app ->
        val isFav = favoritePackages.contains(app.packageName)
        val isLocked = lockedApps.contains(app.packageName)
        AppActionBottomSheet(
            app = app,
            isFavorite = isFav,
            onToggleFavorite = { viewModel.toggleFavorite(app.packageName) },
            onAppInfo = { viewModel.openAppInfo(app.packageName) },
            onUninstall = { viewModel.uninstallApp(app.packageName) },
            onDismiss = { viewModel.selectAppForActions(null) },
            isLocked = isLocked,
            onToggleLock = {
                if (isLocked) viewModel.requestUnlockApp(app.packageName)
                else viewModel.requestLockApp(app.packageName)
            },
            onShare = { viewModel.shareApp(app.packageName, app.label) }
        )
    }

    // App Lock PIN dialog (set / verify to open / verify to unlock / change PIN)
    appLockDialog?.let { dialog ->
        val appLabel = when (dialog) {
            is AppLockDialog.SetupPin ->
                allApps.firstOrNull { it.packageName == dialog.packageName }?.label
                    ?: dialog.packageName
            is AppLockDialog.VerifyToLaunch -> dialog.app.label
            is AppLockDialog.VerifyToUnlock ->
                allApps.firstOrNull { it.packageName == dialog.packageName }?.label
                    ?: dialog.packageName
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
            onChangePin = { pin -> viewModel.changeAppLockPin(pin) }
        )
    }

    // Frozen hidden suggestion (v1.27.0): PIN or fingerprint opens the app
    // ONCE — the app is never unhidden, so the next tap asks again.
    pendingHiddenSuggestion?.let { item ->
        HiddenSuggestionPinDialog(
            item = item,
            onUnlock = {
                pendingHiddenSuggestion = null
                viewModel.launchApp(item.app)
            },
            checkPin = { pin -> viewModel.checkVaultPin(pin) },
            onDismiss = { pendingHiddenSuggestion = null }
        )
    }

    // Themes Sheet: palettes and night mode only. The schedules live on their own
    // screen (Settings > Automatics).
    if (showThemesSheet) {
        ThemesSheet(
            currentTheme = currentTheme,
            isDarkTheme = isDarkTheme,
            onSelectTheme = { viewModel.setTheme(it.key) },
            onToggleNightMode = { viewModel.setNightMode(it) },
            onOpenAutoAnimations = {
                viewModel.setShowThemesSheet(false)
                viewModel.setShowAutoAnimations(true)
            },
            onDismiss = { viewModel.setShowThemesSheet(false) }
        )
    }

    // What's New (v1.17.0): once after an update. Dismissing by any means
    // records the version, so it never shows again for this version.
    if (showWhatsNew) {
        WhatsNewDialog(
            versionName = BuildConfig.VERSION_NAME,
            onDismiss = { viewModel.dismissWhatsNew() }
        )
    }

    // Automatics (auto night mode, auto theme change, theme animations)
    if (showAutoAnimations) {
        AutoAnimationsScreen(
            autoNightEnabled = autoNight,
            nightStartMinutes = nightStart,
            nightEndMinutes = nightEnd,
            autoThemeMode = autoThemeMode,
            onToggleAutoNight = { viewModel.setAutoNightMode(it) },
            onSetNightWindow = { s, e -> viewModel.setNightWindow(s, e) },
            onSetAutoThemeMode = { viewModel.setAutoThemeMode(it) },
            diwaliAnimationsEnabled = diwaliAnimationsEnabled,
            onToggleDiwaliAnimations = { viewModel.setDiwaliAnimationsEnabled(it) },
            onBack = { viewModel.setShowAutoAnimations(false) }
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
