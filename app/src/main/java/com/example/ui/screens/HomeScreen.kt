package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.viewinterop.AndroidView
import com.example.util.SystemWidgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlertItem
import com.example.data.model.AppGroup
import com.example.data.model.AppInfo
import com.example.data.model.GoalItem
import com.example.data.model.StudyDueItem
import com.example.data.model.StudyProgress
import com.example.data.model.TaskItem
import com.example.ui.anim.DiwaliAnimationLayer
import com.example.ui.components.AlertsWidget
import com.example.ui.components.ClockWidget
import com.example.ui.components.FavoritesBar
import com.example.ui.components.RainbowFavoritesDivider
import com.example.ui.components.GoalsWidget
import com.example.ui.components.LoadingIndicator
import com.example.ui.components.ProgressBarsCard
import com.example.ui.components.StudyDueWidget
import com.example.ui.components.TasksWidget
import com.example.util.ProgressCalc

@Composable
fun HomeScreen(
    favoriteApps: List<AppInfo>,
    allApps: List<AppInfo>,
    favorites: List<String>,
    groups: List<AppGroup>,
    showTime: Boolean,
    showDate: Boolean,
    showAlerts: Boolean,
    showTasks: Boolean,
    alerts: List<AlertItem>,
    tasks: List<TaskItem>,
    showStudyDue: Boolean,
    studyDueItems: List<StudyDueItem>,
    studyProgress: StudyProgress,
    showGoals: Boolean,
    goals: List<GoalItem>,
    isDarkTheme: Boolean,
    onTickGoal: (String) -> Unit,
    onOpenGoals: () -> Unit,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onEditFavorites: () -> Unit,
    onToggleTask: (String) -> Unit,
    onAddTask: (String) -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenStudyManager: () -> Unit,
    badgeCounts: Map<String, Int> = emptyMap(),
    onOpenCalendar: () -> Unit,
    onTimeClick: () -> Unit,
    clockOverrideMillis: Long?,
    isLoadingApps: Boolean = false,
    showSearchBar: Boolean = true,
    onOpenSearch: (autoVoice: Boolean) -> Unit = {},
    showDiwaliAnimations: Boolean = false,
    // v1.34.1: the "Aaj ka Task" Home card is gone (the picker and its
    // morning/evening nudges went with it). The picks, streak and focus timer
    // still live in the ViewModel/preferences — the Tasks screen "Aaj" pill,
    // the reward and the focus-done alarm still use them — but Home shows
    // the 7-day Progress Bars instead, so these params are gone too.
    // v1.22.0: the 7-day progress week (today ± 3 days).
    weekProgress: List<ProgressCalc.ProgressDay> = emptyList(),
    onOpenStudyPopups: () -> Unit = {},
    // v1.26.0: favorites bar expansion — false (default) shows 1 row of 5,
    // true shows 2 rows of 5 (10 slots). Toggled by the rainbow line.
    favoritesExpanded: Boolean = false,
    onToggleFavoritesExpanded: () -> Unit = {},
    // v1.29.0: Smart App Suggestion, Home banners and the Countdowns
    // widget removed — dated alerts live in the Alerts widget now.
    // v1.23.0: widget toggles — each widget can be hidden from Home.
    showProgress: Boolean = true,
    showChecklist: Boolean = true,
    showPopupsRow: Boolean = true,
    // v1.35.0: true when an image wallpaper is applied — Progress,
    // Study Due, Alerts and Tasks widgets go transparent like Goals.
    // v1.35.1: Goals and the search bar follow the same rule now
    // (translucent with a wallpaper, solid without) — before, Goals was
    // translucent always and the search bar solid always. Clock is text
    // only; Favorites goes translucent with a wallpaper too.
    hasImageWallpaper: Boolean = false,
    // v1.38.0 (§21): added system widgets, rendered under the clock.
    systemWidgets: List<SystemWidgets.Added> = emptyList(),
    onRemoveSystemWidget: (SystemWidgets.Added) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    // The favourites bar is pinned to the bottom; everything else scrolls above it, so the bar
    // stays put however many widgets the user has switched on.
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                // Room for whatever is pinned at the bottom: the favorites bar,
                // plus the search bar above it when that is switched on, plus
                // the rainbow line and the second favorites row when expanded.
                // (v1.29.0: the suggestion row's ~84dp is gone with it.)
                .padding(
                    bottom = ((if (showSearchBar) 150 else 84) +
                        (if (favoritesExpanded) 64 else 0)).dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                // Digital Clock & Date Widget
                ClockWidget(
                    showTime = showTime,
                    showDate = showDate,
                    onDateClick = onOpenCalendar,
                    onTimeClick = onTimeClick,
                    overrideMillis = clockOverrideMillis,
                    modifier = Modifier.fillMaxWidth()
                )


                // System widgets (v1.38.0, §21 light): hosted Android
                // widgets under the clock, each with a small remove
                // button. Stale ids render nothing (pruned in picker).
                systemWidgets.forEach { widget ->
                    Spacer(modifier = Modifier.height(8.dp))
                    SystemWidgetCard(
                        widget = widget,
                        onRemove = { onRemoveSystemWidget(widget) }
                    )
                }

                // Progress Bars (v1.22.0): today, the 3 days before and the 3
                // days after — Tasks, Study Tasks, Alerts, Checklist and Study
                // Popups, each as done/total. This replaces the "Aaj ka Task"
                // widget; the picks/streak data itself is untouched.
                // v1.23.0: the Progress widget can be switched off in Home
                // Widgets, and its Checklist / Study Popups rows with it.
                if (showProgress) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ProgressBarsCard(
                        days = weekProgress,
                        onOpenTasks = onOpenTasks,
                        onOpenAlerts = onOpenAlerts,
                        onOpenStudyManager = onOpenStudyManager,
                        onOpenStudyPopups = onOpenStudyPopups,
                        isDarkTheme = isDarkTheme,
                        hasImageWallpaper = hasImageWallpaper,
                        showChecklist = showChecklist,
                        showPopups = showPopupsRow,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Study Manager status — progress + tasks due, in one combined card
                if (showStudyDue && (studyDueItems.isNotEmpty() || studyProgress.total > 0)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    StudyDueWidget(
                        items = studyDueItems,
                        progress = studyProgress,
                        isDarkTheme = isDarkTheme,
                        onOpenStudyManager = onOpenStudyManager,
                        hasImageWallpaper = hasImageWallpaper,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Goals widget (regular activity tracker) - tick straight from here
                if (showGoals && goals.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    GoalsWidget(
                        goals = goals,
                        isDarkTheme = isDarkTheme,
                        onTick = onTickGoal,
                        onOpenGoals = onOpenGoals,
                        // v1.35.1: the wallpaper rule — solid with no
                        // wallpaper (before, Goals was translucent always).
                        hasImageWallpaper = hasImageWallpaper,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Alerts widget (with custom tags + optional reminders) - hidden when empty
                if (showAlerts && alerts.isNotEmpty()) {
                    AlertsWidget(
                        items = alerts,
                        isDarkTheme = isDarkTheme,
                        onManage = onOpenAlerts,
                        hasImageWallpaper = hasImageWallpaper,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Interactive Tasks Widget (hidden when there are no tasks)
                if (showTasks && tasks.isNotEmpty()) {
                    TasksWidget(
                        tasks = tasks,
                        isDarkTheme = isDarkTheme,
                        onToggleTask = onToggleTask,
                        onAddTask = onAddTask,
                        onManageTasks = onOpenTasks,
                        hasImageWallpaper = hasImageWallpaper,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (favorites.isEmpty() && favoriteApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoadingApps) {
                            // First open: the app list is still loading — say so,
                            // instead of looking like an empty launcher.
                            LoadingIndicator()
                        } else {
                            Text(
                                text = "Swipe right to the App Drawer,\nor tap + in the bar below to add favorites",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Pinned at the bottom: the Home search bar (v1.13, optional) directly
        // above the favorites bar. Both open the one Search screen — the bar is
        // only a door, never a second search. Between them sits the rainbow
        // line (v1.26.0): tap it to expand the favorites bar to 2 rows.
        Column(
            modifier = Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showSearchBar) {
                HomeSearchBar(
                    isDarkTheme = isDarkTheme,
                    onOpenSearch = onOpenSearch,
                    // v1.35.1: the wallpaper rule — translucent with a
                    // wallpaper, solid without (before, always solid).
                    hasImageWallpaper = hasImageWallpaper
                )
            }
            RainbowFavoritesDivider(
                expanded = favoritesExpanded,
                onToggle = onToggleFavoritesExpanded
            )
            FavoritesBar(
                favorites = favorites,
                apps = allApps,
                groups = groups,
                isDarkTheme = isDarkTheme,
                onLaunchApp = onAppClick,
                onEdit = onEditFavorites,
                badgeCounts = badgeCounts,
                expanded = favoritesExpanded,
                // v1.35.0: translucent bar when a wallpaper is applied.
                hasImageWallpaper = hasImageWallpaper
            )
        }

        // Theme animations (v1.14.0): Home screen only, only while their own theme is
        // active — MainScreen decides both, so this just draws what it is told to.
        // The canvas takes no pointer input, so nothing here blocks a tap.
        if (showDiwaliAnimations) {
            DiwaliAnimationLayer(modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * The Home search bar: a fake search box in the app drawer's style. Tapping it
 * opens Search; tapping its mic opens Search and starts voice input at once.
 */
@Composable
private fun HomeSearchBar(
    isDarkTheme: Boolean,
    onOpenSearch: (autoVoice: Boolean) -> Unit,
    // v1.35.1: the wallpaper rule, same alphas as Goals (0.35 dark /
    // 0.5 light) — translucent with a wallpaper, solid without.
    hasImageWallpaper: Boolean = false
) {
    val baseColor = if (isDarkTheme) Color(0xFF26262A) else Color(0xFFF7EBE5)
    val barColor = if (hasImageWallpaper) {
        baseColor.copy(alpha = if (isDarkTheme) 0.35f else 0.5f)
    } else {
        baseColor
    }
    val placeholderColor = if (isDarkTheme) Color(0xFF9E9E9E) else Color(0xFF7D726D)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(barColor)
                .clickable { onOpenSearch(false) }
                .padding(start = 16.dp, end = 4.dp)
                .testTag("home_search_bar"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = placeholderColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Search apps, contacts, files…",
                color = placeholderColor,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onOpenSearch(true) },
                modifier = Modifier.testTag("home_search_mic")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Voice search",
                    tint = placeholderColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}


/** One hosted system widget on Home (v1.38.0, §21). */
@Composable
private fun SystemWidgetCard(
    widget: SystemWidgets.Added,
    onRemove: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val info = remember(widget.id) {
        try {
            SystemWidgets.manager(context).getAppWidgetInfo(widget.id)
        } catch (_: Exception) {
            null
        }
    } ?: return
    val heightDp = info.minHeight.coerceIn(80, 300)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(heightDp.dp)
            .testTag("system_widget_home_${widget.id}")
    ) {
        AndroidView(
            factory = { ctx ->
                SystemWidgets.host(ctx).createView(ctx, widget.id, info).apply {
                    setAppWidget(widget.id, info)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(28.dp)
                .testTag("system_widget_remove_${widget.id}")
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Remove widget",
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
