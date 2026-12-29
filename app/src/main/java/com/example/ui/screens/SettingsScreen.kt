package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.scrollablePopupContent
import com.example.BuildConfig
import com.example.data.model.FavoriteSlots
import com.example.data.model.LauncherApps
import com.example.util.FileIo
import com.example.util.NewYear2027
import com.example.util.LauncherExport

/**
 * Settings, in two tabs (v1.15.0, rule tightened in v1.24.0): "Settings"
 * holds ONLY the launcher's own settings (themes, backup, ...),
 * "Apps" holds the launcher's apps. An app must never live in the Settings
 * tab — Auto-Reply Bot did until v1.24.0, and moved to Apps. Hidden Apps
 * and Locked Apps deliberately live nowhere here — they open from the search
 * screen's menu instead.
 *
 * v1.25.0: the Apps tab holds exactly eleven apps, in this order — Study
 * Manager, Study Popups, Goals, Alerts, Checklist, Progress, Ai Auto
 * Reply, Ai Chats, Focus. Checklist opens the Tasks screen (the Home
 * Checklist is the task list); Focus is the new timed study-session app.
 * v1.27.0: Mobile Recharge Manager and Expense Manager join at the end.
 * v1.29.0: twelve apps — Countdowns and Banners are gone (merged into
 * Alerts), QR Scanner joins at the end. Settings tab gains "What's New"
 * (v1.27.0: reopens the update popup).
 * v1.28.0: the two HTML apps are native now. Settings > Widgets is gone
 * — each app's Home widget is toggled from its own ⋮ menu instead — and
 * the AI Assistant settings left the Settings tab too (they open from
 * the Ai Chats ⋮ menu). The Settings tab holds exactly ten launcher
 * settings: Themes, Wallpapers, Automatics, Clock & Date, Notification
 * badges, Favorites, Backup & Restore, Support the developer, Set Default
 * Launcher, What's New.
 * v1.29.0: Banners removed (migrated to Alerts) and Countdowns merged
 * into Alerts, so the Apps tab holds eleven apps until the QR Scanner
 * joins as the twelfth; Smart Suggestions removed entirely.
 * v1.34.1: Clock & Date is back in the Settings tab — its controls were
 * orphaned when Settings > Widgets went in v1.28.0.
 */
@Composable
fun SettingsScreen(
    isDarkTheme: Boolean,
    // v1.41.0: Themes + Automatics + Low Battery Mode, one screen.
    onOpenAppearance: () -> Unit,
    // v1.34.0: image wallpapers (Settings > Wallpapers).
    onOpenWallpapers: () -> Unit = {},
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
    // v1.25.0: Checklist (the Tasks screen) and Focus, both Apps-tab apps.
    onOpenChecklist: () -> Unit = {},
    onOpenFocus: () -> Unit = {},
    // v1.27.0: the What's New popup reopen and the two offline apps.
    onOpenWhatsNew: () -> Unit = {},
    // v1.42.0 2027 Special: greeting reopen (January only) + cyber alert.
    onOpenGreeting2027: () -> Unit = {},
    onOpenCyberAlert: () -> Unit = {},
    onOpenRechargeManager: () -> Unit = {},
    onOpenExpenseManager: () -> Unit = {},
    // v1.29.0: QR Scanner — a Launcher app, no widget, no drawer entry.
    onOpenQrScanner: () -> Unit = {},
    // v1.26.0: Add to Favorites from the Apps tab — the bar's current slots
    // (to show "already in Favorites") and the add action (false = full).
    favorites: List<String> = emptyList(),
    onAddLauncherAppToFavorites: (String) -> Boolean = { false },
    // v1.28.0: the Apps-tab ⋮ menu — per-app widget toggle (only for apps
    // with a Home widget) and remove-from-favorites.
    // (v1.33.0: the app's own settings item is gone — no app has one now.)
    isWidgetVisible: (String) -> Boolean = { true },
    onToggleAppWidget: (String) -> Unit = {},
    onRemoveLauncherAppFromFavorites: (String) -> Unit = {},
    backupWarning: String? = null,
    badgesEnabled: Boolean = false,
    onOpenBadgeSettings: () -> Unit = {},
    // v1.34.1: Clock & Date controls are back (Settings > Widgets went in
    // v1.28.0 and orphaned them). Defaults unchanged: Time ON, Date ON,
    // date tap opens the in-app Calendar.
    showTime: Boolean = true,
    showDate: Boolean = true,
    dateOpensSystem: Boolean = false,
    onToggleShowTime: (Boolean) -> Unit = {},
    onToggleShowDate: (Boolean) -> Unit = {},
    onSetDateOpensSystem: (Boolean) -> Unit = {},
    // v1.41.0: shown on the Appearance row while Low Battery Mode is
    // overriding Themes/Automatics.
    lowBatteryActive: Boolean = false,
    // v1.36.0 (§23): App Lock for the Launcher's Apps — locked keys and
    // the ⋮ menu Lock/Unlock action (same PIN as drawer apps).
    lockedLauncherApps: Set<String> = emptySet(),
    onToggleLauncherAppLock: (String) -> Unit = {},
    // v1.40.0 (Item 4): Import / Export / Share from every Launcher
    // app's ⋮ menu — JSON backup out (Export), JSON merge in (Import,
    // never overwrites), PDF out (Share). This screen owns the
    // SAF/share launchers; the ViewModel builds payloads and merges.
    exportPayload: (String, LauncherExport.Format) -> LauncherExport.Payload? =
        { _, _ -> null },
    onImportLauncherAppData: (String, String) -> String = { _, _ -> "" },
    // v1.44.0: gate for a locked Launcher app's data actions. The
    // action runs at once when the app is unlocked; when it is
    // locked it runs only after App Lock PIN/fingerprint
    // verification, and not at all if that dialog is dismissed.
    // [actionLabel] completes "Enter PIN to …".
    onRequestLauncherDataAction: (
        key: String,
        label: String,
        actionLabel: String,
        keepAllowance: Boolean,
        action: () -> Unit
    ) -> Unit = { _, _, _, _, action -> action() },
    // The verified action was abandoned (import picker cancelled).
    onLauncherDataActionCancelled: (String) -> Unit = {},
    // v1.38.0 (§21/§33): system widgets picker, System Alerts toggle,
    // manual GitHub update check.
    onOpenSystemWidgets: () -> Unit = {},
    systemAlertsEnabled: Boolean = true,
    onToggleSystemAlerts: (Boolean) -> Unit = {},
    onCheckForUpdates: ((String) -> Unit) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var updateCheckResult by remember { mutableStateOf<String?>(null) }
    val settingsContext = LocalContext.current

    // v1.26.0: which Launcher app's actions are open (⋮ or long-press on
    // its Apps-tab row), and whether its Add just hit a full favorites bar.
    var launcherActionsKey by remember { mutableStateOf<String?>(null) }
    var launcherAddFailed by remember { mutableStateOf(false) }
    fun openLauncherActions(key: String) {
        launcherActionsKey = key
        launcherAddFailed = false
    }

    // v1.40.0 (Item 4): Export writes the JSON backup through SAF
    // CreateDocument; Import reads a JSON file through OpenDocument
    // and hands the text to the ViewModel's merge (which never
    // overwrites existing data); Share sends the PDF directly.
    val context = LocalContext.current
    var pendingExport by remember { mutableStateOf<LauncherExport.Payload?>(null) }
    val jsonExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingExport
        pendingExport = null
        if (uri != null && payload != null) {
            val ok = FileIo.writeBytes(context, uri, payload.bytes)
            Toast.makeText(
                context,
                if (ok) "Backup saved" else "Export failed",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
    var pendingImportKey by remember { mutableStateOf<String?>(null) }
    val jsonImport = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val key = pendingImportKey
        pendingImportKey = null
        if (uri == null && key != null) {
            // Picker cancelled: drop the one-shot allowance.
            onLauncherDataActionCancelled(key)
        }
        if (uri != null && key != null) {
            val text = FileIo.readText(context, uri)
            val message = if (text == null) {
                "Import failed: that file could not be read"
            } else {
                onImportLauncherAppData(key, text)
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    // Export/Share/Import all go through the App Lock gate: for a
    // locked Launcher app the payload is generated, the share sheet
    // opened and the import file picker launched only after PIN/
    // fingerprint verification — never before it.
    fun startExport(key: String, label: String) {
        onRequestLauncherDataAction(key, label, "export data from", false) {
            val payload = exportPayload(key, LauncherExport.Format.JSON)
            if (payload != null) {
                pendingExport = payload
                jsonExport.launch(payload.fileName)
            }
        }
    }

    fun startShare(key: String, label: String) {
        onRequestLauncherDataAction(key, label, "share data from", false) {
            val payload = exportPayload(key, LauncherExport.Format.PDF)
            if (payload != null) {
                val ok = LauncherExport.share(context, payload, "Share $label")
                if (!ok) {
                    Toast.makeText(context, "Could not share", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startImport(key: String, label: String) {
        onRequestLauncherDataAction(key, label, "import data into", true) {
            pendingImportKey = key
            // */* on purpose: backup files arriving via WhatsApp/Drive
            // often carry a generic MIME type; the merge validates the
            // content and refuses anything that is not this app's backup.
            jsonImport.launch(arrayOf("*/*"))
        }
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

                // Appearance (v1.41.0): Themes, Automatics and Low
                // Battery Mode merged into one screen, in sections.
                // The three old entries are gone — this is the one
                // place. While Low Battery Mode is on, the subtitle
                // says it is overriding the rest.
                SettingsItemRow(
                    title = "Appearance",
                    subtitle = if (lowBatteryActive)
                        "Low Battery Mode is ON — wallpaper off, Night Mode, neutral colours"
                    else
                        "Themes, Automatics and Low Battery Mode",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenAppearance,
                    testTag = "settings_appearance"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Wallpapers (v1.34.0 images): image wallpaper — launcher
                // colours follow it (v1.37.0), gallery se bhi chuno.
                SettingsItemRow(
                    title = "Wallpapers",
                    subtitle = "Image wallpaper — launcher colours follow it; pick from the gallery too",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenWallpapers,
                    testTag = "settings_wallpapers"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Clock & Date (v1.34.1): the Time/Date widget controls,
                // orphaned when Settings > Widgets went in v1.28.0.
                // Defaults are unchanged — Time ON, Date ON, date tap
                // opens the in-app Calendar.
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("settings_clock_date"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(
                            text = "Clock & Date",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Show the clock and date on the Home screen, and choose what tapping the date opens",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ClockDateSwitchRow(
                            title = "Show Clock",
                            subtitle = "Show the clock on Home",
                            checked = showTime,
                            onCheckedChange = onToggleShowTime,
                            testTag = "settings_show_clock"
                        )
                        ClockDateSwitchRow(
                            title = "Show Date",
                            subtitle = "Show the date on Home",
                            checked = showDate,
                            onCheckedChange = onToggleShowDate,
                            testTag = "settings_show_date"
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tapping the date opens",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                        )
                        ClockDateOptionRow(
                            selected = !dateOpensSystem,
                            title = "In-app Calendar",
                            subtitle = "The calendar inside the launcher",
                            onClick = { onSetDateOpensSystem(false) },
                            testTag = "settings_date_in_app"
                        )
                        ClockDateOptionRow(
                            selected = dateOpensSystem,
                            title = "System Calendar",
                            subtitle = "Your phone's calendar app",
                            onClick = { onSetDateOpensSystem(true) },
                            testTag = "settings_date_system"
                        )
                    }
                }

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

                // System Widgets (v1.38.0, §21): add Android system
                // widgets (Clock, Calendar, Weather...) to Home.
                SettingsItemRow(
                    title = "System Widgets",
                    subtitle = "Add Clock, Calendar, Weather and other system widgets to Home",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Widgets,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenSystemWidgets,
                    testTag = "settings_system_widgets"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // System Alerts (v1.38.0, §33).
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("settings_system_alerts"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "System Alerts",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp, fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Backup, update, storage and download notifications",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                            )
                        }
                        Switch(
                            checked = systemAlertsEnabled,
                            onCheckedChange = onToggleSystemAlerts,
                            modifier = Modifier.testTag("settings_system_alerts_switch")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Check for updates (v1.38.0, §33): GitHub latest release.
                SettingsItemRow(
                    title = "Check for updates",
                    subtitle = updateCheckResult
                        ?: "Check GitHub for a newer SP Launcher version",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = {
                        updateCheckResult = "Checking…"
                        onCheckForUpdates { result ->
                            updateCheckResult = result
                            Toast.makeText(
                                settingsContext, result, Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    testTag = "settings_check_updates"
                )

                Spacer(modifier = Modifier.height(16.dp))

                // What's New (v1.27.0): reopens the same popup shown on
                // first launch after an update — display only, it changes
                // no shown-version state.
                SettingsItemRow(
                    title = "What's New",
                    subtitle = "What is new in this update — see that popup again",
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

                // 2027 Greeting (v1.42.0): reopen the New Year letter —
                // January 2027 only, gone from February.
                if (NewYear2027.isJanuary2027()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    SettingsItemRow(
                        title = "2027 Greeting",
                        subtitle = "The New Year letter from SP DEV 22 — read it again",
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Celebration,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        onClick = onOpenGreeting2027,
                        testTag = "settings_greeting_2027"
                    )
                }

                // Cyber Security Alert (v1.42.0): permanent, all year.
                Spacer(modifier = Modifier.height(16.dp))
                SettingsItemRow(
                    title = "Cyber Security Alert",
                    subtitle = "Stay safe from OTP, UPI and fake-call fraud",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenCyberAlert,
                    testTag = "settings_cyber_alert"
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
                // ---- Apps tab: exactly eleven apps, in this order (v1.29.0:
                // Banners removed, Countdowns merged into Alerts; QR Scanner
                // joins separately as the twelfth) ----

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

                // 6. Progress (v1.23.2): no longer a drawer app — it lives here.
                SettingsItemRow(
                    title = "Progress",
                    subtitle = "7 days of progress — Checklist, Study Tasks, Alerts, Study Popups, Focus",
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

                // 7. Focus (v1.25.0): timed study sessions from presets, a new
                // study task, or any Study Manager task.
                SettingsItemRow(
                    title = "Focus",
                    subtitle = "Timed focus session on a preset or study task — minutes show in Progress",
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

                // 8. Mobile Recharge Manager (v1.27.0, native from v1.28.0):
                // family recharges, expiry alerts, phone me hi save hota hai.
                // No Home widget, no drawer entry.
                SettingsItemRow(
                    title = "Mobile Recharge Manager",
                    subtitle = "Family recharges and expiry — offline, saved only on your phone",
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

                // 9. Expense Manager (v1.27.0, native from v1.28.0):
                // pocket-money expense tracker, phone me hi save hota hai.
                // No Home widget, no drawer entry.
                SettingsItemRow(
                    title = "Expense Manager",
                    subtitle = "Track pocket-money spending — offline, saved only on your phone",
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

                Spacer(modifier = Modifier.height(16.dp))

                // 10. QR Scanner (v1.29.0): scan a QR code — text ya link
                // copy, open ya share karo. No Home widget, no drawer entry.
                SettingsItemRow(
                    title = "QR Scanner",
                    subtitle = "Scan a QR code — copy, open or share the text or link",
                    icon = {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    onClick = onOpenQrScanner,
                    onLongClick = { openLauncherActions("qr_scanner") },
                    onMoreClick = { openLauncherActions("qr_scanner") },
                    testTag = "settings_qr_scanner"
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
    // Widget (only for apps with a Home widget) and Add/Remove From Favorites
    // (only for apps that support it). An unsupported app's menu never shows
    // its item. (v1.33.0: the Settings item is gone — no app has one now.)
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollablePopupContent()
                ) {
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
                                // Showing a locked app's widget would
                                // put its data on Home, so this goes
                                // through the same gate as Export.
                                onRequestLauncherDataAction(
                                    key, label, "change the widget for", false
                                ) {
                                    onToggleAppWidget(key)
                                }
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
                    // v1.36.0 (§23): App Lock for this Launcher app —
                    // same PIN as drawer apps, fingerprint too. Locking
                    // the first app sets the PIN; unlocking asks for it.
                    TextButton(
                        onClick = {
                            onToggleLauncherAppLock(key)
                            launcherActionsKey = null
                        },
                        modifier = Modifier.fillMaxWidth()
                            .testTag("launcher_action_lock_$key")
                    ) {
                        Text(
                            text = if (key in lockedLauncherApps) "Unlock app" else "Lock app",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    // v1.40.0 (Item 4): Import / Export / Share for
                    // every Launcher app, here in the ⋮ menu only —
                    // never inside the apps. JSON is the backup
                    // format (Export out, Import merge in), PDF is
                    // the share format. Progress is a derived view,
                    // so it has Export/Share but no Import.
                    if (key != "progress") {
                        TextButton(
                            onClick = {
                                startImport(key, label)
                                launcherActionsKey = null
                            },
                            modifier = Modifier.fillMaxWidth()
                                .testTag("launcher_action_import_$key")
                        ) {
                            Text(
                                text = "Import backup (JSON)…",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            startExport(key, label)
                            launcherActionsKey = null
                        },
                        modifier = Modifier.fillMaxWidth()
                            .testTag("launcher_action_export_$key")
                    ) {
                        Text(
                            text = "Export backup (JSON)",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TextButton(
                        onClick = {
                            startShare(key, label)
                            launcherActionsKey = null
                        },
                        modifier = Modifier.fillMaxWidth()
                            .testTag("launcher_action_share_$key")
                    ) {
                        Text(text = "Share (PDF)", modifier = Modifier.fillMaxWidth())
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

// v1.34.1: Clock & Date section rows — same Switch pattern as
// AutoAnimationsScreen's SwitchRow, same radio pattern as the old
// Wallpapers screen's mode rows.
@Composable
private fun ClockDateSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun ClockDateOptionRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        }
    }
}

