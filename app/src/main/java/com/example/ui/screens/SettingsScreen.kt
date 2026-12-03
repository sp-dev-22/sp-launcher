package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.model.FavoriteSlots
import com.example.data.model.LauncherApps

/**
 * Settings, in two tabs (v1.15.0, rule tightened in v1.24.0): "Settings"
 * holds ONLY the launcher's own settings (themes, backup, ...),
 * "Apps" holds the launcher's apps. An app must never live in the Settings
 * tab — Auto-Reply Bot did until v1.24.0, and moved to Apps. Hidden Apps
 * and Locked Apps deliberately live nowhere here — they open from the search
 * screen's menu instead.
 *
 * v1.25.0: the Apps tab holds exactly eleven apps, in this order — Study
 * Manager, Study Popups, Goals, Alerts, Checklist, Countdowns, Banners,
 * Progress, Ai Auto Reply, Ai Chats, Focus. Checklist opens the Tasks
 * screen (the Home Checklist is the task list); Focus is the new timed
 * study-session app.
 * v1.27.0: thirteen apps — Mobile Recharge Manager and Expense Manager
 * join at the end. Both are offline HTML apps in a WebView, with no Home
 * widget and no drawer entry. Settings tab gains "Smart Suggestions"
 * (v1.27.0) and "What's New" (v1.27.0: reopens the update popup).
 * v1.28.0: the two HTML apps are native now. Settings > Widgets is gone
 * — each app's Home widget is toggled from its own ⋮ menu instead — and
 * the AI Assistant settings left the Settings tab too (they open from
 * the Ai Chats ⋮ menu). The Settings tab holds exactly ten launcher
 * settings: Themes, Automatics, Notification badges, Notification Texts,
 * Smart Suggestions, Favorites, Backup & Restore, Support the developer,
 * Set Default Launcher, What's New.
 */
@Composable
fun SettingsScreen(
    isDarkTheme: Boolean,
    onOpenThemes: () -> Unit,
    onOpenAutoAnimations: () -> Unit,
    onOpenStudyManager: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenStudyPopups: () -> Unit,
    onOpenGoals: () -> Unit,
    // v1.23.2: Progress lives in the Apps tab now, not in the drawer.
    onOpenProgress: () -> Unit = {},
    onOpenFavorites: () -> Unit,
    onOpenBackupRestore: () -> Unit,
    onOpenSupport: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    // v1.21.0: countdowns, banners and the AI chat
    onOpenCountdowns: () -> Unit = {},
    onOpenBanners: () -> Unit = {},
    onOpenAiChat: () -> Unit = {},
    // v1.23.0: Auto-Reply Bot
    onOpenAutoReplyBot: () -> Unit = {},
    // v1.25.0: Checklist (the Tasks screen) and Focus, both Apps-tab apps.
    onOpenChecklist: () -> Unit = {},
    onOpenFocus: () -> Unit = {},
    // v1.25.0: Notification Texts — a launcher setting, so it lives here.
    onOpenNotificationTexts: () -> Unit = {},
    // v1.27.0: Smart Suggestions settings, the What's New popup reopen,
    // and the two offline apps.
    onOpenSuggestionSettings: () -> Unit = {},
    onOpenWhatsNew: () -> Unit = {},
    onOpenRechargeManager: () -> Unit = {},
    onOpenExpenseManager: () -> Unit = {},
    // v1.26.0: Add to Favorites from the Apps tab — the bar's current slots
    // (to show "already in Favorites") and the add action (false = full).
    favorites: List<String> = emptyList(),
    onAddLauncherAppToFavorites: (String) -> Boolean = { false },
    // v1.28.0: the Apps-tab ⋮ menu — per-app widget toggle (only for apps
    // with a Home widget), remove-from-favorites, and the app's own
    // settings (only Ai Chats has one).
    isWidgetVisible: (String) -> Boolean = { true },
    onToggleAppWidget: (String) -> Unit = {},
    onRemoveLauncherAppFromFavorites: (String) -> Unit = {},
    onOpenAppSettings: (String) -> Unit = {},
    backupWarning: String? = null,
    badgesEnabled: Boolean = false,
    onOpenBadgeSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var selectedTab by remember { mutableIntStateOf(0) }

    // v1.26.0: which Launcher app's actions are open (⋮ or long-press on
    // its Apps-tab row), and whether its Add just hit a full favorites bar.
    var launcherActionsKey by remember { mutableStateOf<String?>(null) }
    var launcherAddFailed by remember { mutableStateOf(false) }
    fun openLauncherActions(key: String) {
        launcherActionsKey = key
        launcherAddFailed = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("settings_screen")
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Title
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp
            ),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Clean underline below Settings title
        Box(
            modifier = Modifier
                .width(180.dp)
                .height(2.dp)
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f))
        )

        Spacer(modifier = Modifier.height(16.dp))

        TabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.testTag("settings_tabs")
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Settings") },
                modifier = Modifier.testTag("settings_tab_settings")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Apps") },
                modifier = Modifier.testTag("settings_tab_apps")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            if (selectedTab == 0) {
                // ---- Settings tab: the launcher's own settings ----

                // Themes (Default, Pink, Green, Orange, Grey, Ocean, Lavender, Rainbow) + Night Mode
                SettingsItemRow(
                    title = "Themes",
                    subtitle = "Default, Pink, Green, Orange, Grey, Ocean, Lavender, Rainbow & Night Mode",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenThemes,
                    testTag = "settings_themes"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Automatics: the schedules (moved off the Themes sheet)
                SettingsItemRow(
                    title = "Automatics",
                    subtitle = "Auto night mode and auto theme change",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenAutoAnimations,
                    testTag = "settings_auto_animations"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Notification badges (v1.18.0): unread counts on drawer and
                // favorites icons. Needs Notification access, granted in
                // system settings — tapping opens that screen.
                SettingsItemRow(
                    title = "Notification badges",
                    subtitle = if (badgesEnabled)
                        "On - unread counts on app icons"
                    else
                        "Off - tap to allow notification access",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenBadgeSettings,
                    testTag = "settings_notification_badges"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Notification Texts (v1.25.0): one default text + alternates
                // per notification kind, so the same notification arrives
                // with different text at different times.
                SettingsItemRow(
                    title = "Notification Texts",
                    subtitle = "Har notification ka text badlo — subah, dopahar, shaam alag-alag",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.TextFields,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenNotificationTexts,
                    testTag = "settings_notification_texts"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Smart Suggestions (v1.27.0): Auto time+frequency learning
                // (offline) or your own manual time windows for the 3rd row.
                SettingsItemRow(
                    title = "Smart Suggestions",
                    subtitle = "Auto ya manual time windows — 3rd row \"SUGGESTED FOR YOU\"",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenSuggestionSettings,
                    testTag = "settings_smart_suggestions"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Favorites (pick apps for the Home Screen + drag to reorder)
                SettingsItemRow(
                    title = "Favorites",
                    subtitle = "Pick apps for the Home Screen and drag to reorder",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenFavorites,
                    testTag = "settings_favorites"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Backup & Restore (warning replaces the subtitle when auto-backup is
                // on but its folder is missing or unusable — v1.13 hint)
                SettingsItemRow(
                    title = "Backup & Restore",
                    subtitle = backupWarning ?: "Save or restore all settings, alerts, checklist and study data",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenBackupRestore,
                    testTag = "settings_backup_restore"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Support the developer (tips + links)
                SettingsItemRow(
                    title = "Support the developer",
                    subtitle = "Send a tip on UPI, or find me on GitHub and YouTube",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenSupport,
                    testTag = "settings_support"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Set Default Launcher
                SettingsItemRow(
                    title = "Set Default Launcher",
                    subtitle = "Set SP Launcher as system home screen",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onSetDefaultLauncher,
                    testTag = "settings_default_launcher"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // What's New (v1.27.0): reopens the same popup shown on
                // first launch after an update — display only, it changes
                // no shown-version state.
                SettingsItemRow(
                    title = "What's New",
                    subtitle = "Is update me kya naya hai — wahi popup dobara dekho",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenWhatsNew,
                    testTag = "settings_whats_new"
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Version marker — makes it obvious which build is installed.
                Text(
                    text = "SP Launcher v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_version")
                )
            } else {
                // ---- Apps tab: exactly thirteen apps, in this order (v1.27.0) ----

                // 1. Study Manager
                SettingsItemRow(
                    title = "Study Manager",
                    subtitle = "Courses > Subjects > Topics > Classes, deadlines & reminders",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenStudyManager,
                    onLongClick = { openLauncherActions("study") },
                    onMoreClick = { openLauncherActions("study") },
                    testTag = "settings_study_manager"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 2. Study Popups (MCQ & flashcards)
                SettingsItemRow(
                    title = "Study Popups",
                    subtitle = "MCQ & flashcard nudges through the day",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenStudyPopups,
                    onLongClick = { openLauncherActions("popups") },
                    onMoreClick = { openLauncherActions("popups") },
                    testTag = "settings_study_popups"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 3. Goals (regular activity tracker)
                SettingsItemRow(
                    title = "Goals",
                    subtitle = "Track a regular activity and tick it from the Home widget",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenGoals,
                    onLongClick = { openLauncherActions("goals") },
                    onMoreClick = { openLauncherActions("goals") },
                    testTag = "settings_goals"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 4. Alerts (standalone screen since v1.16.0)
                SettingsItemRow(
                    title = "Alerts",
                    subtitle = "Reminders with optional notifications",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenAlerts,
                    onLongClick = { openLauncherActions("alerts") },
                    onMoreClick = { openLauncherActions("alerts") },
                    testTag = "settings_alerts"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 5. Checklist — the Home Checklist is the task list, so it
                // opens the Tasks screen.
                SettingsItemRow(
                    title = "Checklist",
                    subtitle = "Things to do, with due dates and reminders",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Checklist,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenChecklist,
                    onLongClick = { openLauncherActions("checklist") },
                    onMoreClick = { openLauncherActions("checklist") },
                    testTag = "settings_checklist"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 6. Countdowns (v1.21.0)
                SettingsItemRow(
                    title = "Countdowns",
                    subtitle = "Exam, result, interview — kitne din baaki",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenCountdowns,
                    onLongClick = { openLauncherActions("countdowns") },
                    onMoreClick = { openLauncherActions("countdowns") },
                    testTag = "settings_countdowns"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 7. Banners (v1.21.0)
                SettingsItemRow(
                    title = "Banners",
                    subtitle = "AI ke banaye banners — Home par lagao ya notification bhejo",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenBanners,
                    onLongClick = { openLauncherActions("banners") },
                    onMoreClick = { openLauncherActions("banners") },
                    testTag = "settings_banners"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 8. Progress (v1.23.2): no longer a drawer app — it lives here.
                SettingsItemRow(
                    title = "Progress",
                    subtitle = "7 din ki progress — Checklist, Study Tasks, Alerts, Study Popups, Focus",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenProgress,
                    onLongClick = { openLauncherActions("progress") },
                    onMoreClick = { openLauncherActions("progress") },
                    testTag = "settings_progress"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 9. Ai Auto Reply (v1.23.0, moved to Apps in v1.24.0 — it is
                // an app, not a setting): one app, many bots — Messages par
                // Study Bot, WhatsApp par Auto Reply, har bot ki apni memory.
                SettingsItemRow(
                    title = "Ai Auto Reply",
                    subtitle = "Har app ke alag bots — Messages Study Bot, WhatsApp Auto Reply",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Message,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenAutoReplyBot,
                    onLongClick = { openLauncherActions("auto_reply") },
                    onMoreClick = { openLauncherActions("auto_reply") },
                    testTag = "settings_auto_reply_bot"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 10. Ai Chats (v1.21.0)
                SettingsItemRow(
                    title = "Ai Chats",
                    subtitle = "Gemini se padhai, plan aur banners — jab chaho",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenAiChat,
                    onLongClick = { openLauncherActions("ai_chat") },
                    onMoreClick = { openLauncherActions("ai_chat") },
                    testTag = "settings_ai_chat"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 11. Focus (v1.25.0): timed study sessions from presets, a new
                // study task, any Study Manager task, or the AI chat.
                SettingsItemRow(
                    title = "Focus",
                    subtitle = "Preset ya study task par timed focus session — minutes Progress me dikhte hain",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenFocus,
                    onLongClick = { openLauncherActions("focus") },
                    onMoreClick = { openLauncherActions("focus") },
                    testTag = "settings_focus"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 12. Mobile Recharge Manager (v1.27.0, native from v1.28.0):
                // family recharges, expiry alerts, phone me hi save hota hai.
                // No Home widget, no drawer entry.
                SettingsItemRow(
                    title = "Mobile Recharge Manager",
                    subtitle = "Family recharges aur expiry — offline, phone me hi save hota hai",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenRechargeManager,
                    onLongClick = { openLauncherActions("recharge") },
                    onMoreClick = { openLauncherActions("recharge") },
                    testTag = "settings_recharge_manager"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 13. Expense Manager (v1.27.0, native from v1.28.0):
                // pocket-money expense tracker, phone me hi save hota hai.
                // No Home widget, no drawer entry.
                SettingsItemRow(
                    title = "Expense Manager",
                    subtitle = "Pocket money kharcha track karo — offline, phone me hi save hota hai",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenExpenseManager,
                    onLongClick = { openLauncherActions("expense") },
                    onMoreClick = { openLauncherActions("expense") },
                    testTag = "settings_expense_manager"
                )
            }

            Spacer(modifier = Modifier.height(36.dp))
        }
    }

    // v1.26.0: Launcher-app actions — Add to Favorites. The row tap itself
    // still opens the app; this dialog is only for the shortcut. Adding
    // respects the 10-slot bar: when it is full the dialog says so instead
    // of dropping the tap silently. Removing the favorite later (from the
    // Favorites screen) never deletes the app or its data.
    // v1.28.0: the same dialog now holds every per-app action — Show/Hide
    // Widget (only for apps with a Home widget), Add/Remove From Favorites
    // (only for apps that support it), and Settings (only Ai Chats has its
    // own settings screen). An unsupported app's menu never shows its item.
    launcherActionsKey?.let { key ->
        val entry = LauncherApps.BY_KEY[key]
        val label = entry?.label ?: key
        val alreadyFavorite = LauncherApps.packageFor(key) in favorites
        val hasWidget = entry?.widgetKey != null
        val widgetVisible = hasWidget && isWidgetVisible(key)
        AlertDialog(
            onDismissRequest = { launcherActionsKey = null },
            title = { Text(label) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (launcherAddFailed) {
                        Text(
                            "Favorites bar is full (${FavoriteSlots.MAX_SLOTS} slots). Remove one first, then add $label.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (hasWidget) {
                        TextButton(
                            onClick = {
                                onToggleAppWidget(key)
                                launcherActionsKey = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (widgetVisible) "Hide Widget" else "Show Widget",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (entry?.supportsFavorite == true) {
                        TextButton(
                            onClick = {
                                if (alreadyFavorite) {
                                    onRemoveLauncherAppFromFavorites(key)
                                    launcherActionsKey = null
                                } else if (onAddLauncherAppToFavorites(key)) {
                                    launcherActionsKey = null
                                } else {
                                    launcherAddFailed = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (alreadyFavorite) "Remove From Favorites" else "Add to Favorites",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (entry?.hasSettings == true) {
                        TextButton(
                            onClick = {
                                onOpenAppSettings(key)
                                launcherActionsKey = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Settings",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { launcherActionsKey = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SettingsItemRow(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    enabled: Boolean = true,
    testTag: String,
    // v1.26.0: Apps-tab rows open the Launcher-app actions (Add to
    // Favorites) on long-press or on the ⋮ button. Settings-tab rows pass
    // neither, so they look and behave exactly as before.
    onLongClick: (() -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled)
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            else
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (enabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 0.65f else 0.35f)
                )
            }

            if (onMoreClick != null) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.testTag("${testTag}_more")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More actions for $title",
                        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }
}
