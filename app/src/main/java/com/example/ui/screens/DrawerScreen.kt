package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppInfo
import com.example.data.model.CustomTab
import com.example.ui.components.AppDrawerItem
import com.example.ui.components.LoadingIndicator
import com.example.ui.components.scrollablePopupContent
import kotlinx.coroutines.launch

/** The synthetic id of the unassigned-apps tab (never stored). */
private const val ALL_APPS_TAB_ID = "__all_apps__"

/**
 * The app drawer (right page): a 4-column grid over the search entry.
 *
 * Custom Tabs (v1.36.0, FUTURE_UPDATES §26): the user creates tabs with
 * their own names (up to 20) and moves apps into them from the
 * long-press sheet — one app, one tab. The tab names sit in a
 * left-right swipeable strip (LazyRow) above the grid; long-press a
 * tab name to rename, reorder (left/right arrows, §27) or delete it,
 * tap "+" for a new one. The first
 * tab is created from the long-press sheet ("New tab…"), so with no
 * custom tabs the drawer looks exactly as before.
 *
 * "All Apps" (v1.39.0 category-sections view) is always the first
 * chip while custom tabs exist: one scrollable grid holding EVERY
 * drawer app, grouped under its category section — one section per
 * custom tab (in tab order) plus an "Other Apps" section for apps
 * with no tab. Section chips above the grid jump straight to a
 * section; scrolling moves through the sections in order, and
 * (v1.40.0) the section whose apps fill the middle of the screen is
 * the active one — its chip highlights and auto-scrolls into view in
 * the chips row. Hidden
 * apps never reach this
 * screen (drawerApps already excludes them), locked apps and badges
 * behave inside tabs exactly as outside, and search is untouched.
 * Launcher apps never appear here, so they are never in a tab.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DrawerScreen(
    apps: List<AppInfo>,
    onOpenSearch: () -> Unit,
    isDarkTheme: Boolean,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    isLoadingApps: Boolean = false,
    lockedApps: Set<String> = emptySet(),
    badgeCounts: Map<String, Int> = emptyMap(),
    customTabs: List<CustomTab> = emptyList(),
    customTabAssignments: Map<String, String> = emptyMap(),
    onAddCustomTab: (String) -> CustomTab? = { null },
    onRenameCustomTab: (String, String) -> Unit = { _, _ -> },
    onDeleteCustomTab: (String) -> Unit = {},
    onMoveCustomTab: (String, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTabId by remember { mutableStateOf<String?>(null) }
    var showCreateTab by remember { mutableStateOf(false) }
    var editTab by remember { mutableStateOf<CustomTab?>(null) }

    val tabIds = remember(customTabs) { customTabs.map { it.id }.toSet() }
    // v1.41.0: an entry's tab is stored under its identity
    // ("package/activity"); a legacy bare-package assignment belongs
    // to the package's main entry only, so a dual-icon app's second
    // icon starts unassigned and can take its own tab.
    fun tabIdFor(app: AppInfo): String? =
        customTabAssignments[app.id]
            ?: if (app.isMainEntry) customTabAssignments[app.packageName] else null
    // Apps with no (live) custom tab — the All Apps tab's contents.
    val unassignedApps = remember(apps, customTabAssignments, tabIds) {
        apps.filter { tabIdFor(it) !in tabIds }
    }
    val showAllAppsTab = customTabs.isNotEmpty()
    // The tab actually shown: the picked one when it still exists,
    // else All Apps (the category-sections view) while tabs exist.
    val effectiveTabId = when {
        selectedTabId == ALL_APPS_TAB_ID && showAllAppsTab -> ALL_APPS_TAB_ID
        selectedTabId != null && selectedTabId in tabIds -> selectedTabId
        else -> ALL_APPS_TAB_ID
    }
    // v1.39.0: category sections for the All Apps view — every app
    // under its own tab's section (tab order), unassigned apps last
    // under "Other Apps". Empty sections are skipped. Launcher apps
    // never reach `apps`, so they are in no section (standing rule).
    val allAppsSections = remember(apps, customTabs, customTabAssignments, unassignedApps) {
        if (customTabs.isEmpty()) emptyList()
        else {
            val sections = customTabs.mapNotNull { tab ->
                val inTab = apps.filter { tabIdFor(it) == tab.id }
                if (inTab.isEmpty()) null else tab.name to inTab
            }
            if (unassignedApps.isEmpty()) sections
            else sections + ("Other Apps" to unassignedApps)
        }
    }
    val showSections = showAllAppsTab && effectiveTabId == ALL_APPS_TAB_ID
    val visibleApps = remember(apps, customTabAssignments, effectiveTabId) {
        when {
            customTabs.isEmpty() -> apps
            effectiveTabId == ALL_APPS_TAB_ID -> apps
            else -> apps.filter { tabIdFor(it) == effectiveTabId }
        }
    }
    // Grid state + section start indices for the jump chips. Each
    // section is 1 header item + its app items in the grid.
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val sectionStartIndices = remember(allAppsSections) {
        var index = 0
        allAppsSections.map { (_, sectionApps) ->
            val start = index
            index += 1 + sectionApps.size
            start
        }
    }
    // v1.40.0: active-section sync for the section chips. Every grid
    // item knows its section (-1 = a section header); the active
    // section is the one with the most app items in the middle band
    // of the screen while scrolling. derivedStateOf over the visible
    // items only (~a screenful), so scrolling stays cheap on a
    // low-end phone and only the chips row recomposes on a change.
    val itemSections = remember(allAppsSections) {
        buildList {
            allAppsSections.forEachIndexed { sectionIndex, (_, sectionApps) ->
                add(-1) // header
                repeat(sectionApps.size) { add(sectionIndex) }
            }
        }
    }
    val activeSectionIndex by remember(showSections, itemSections) {
        derivedStateOf {
            if (!showSections || itemSections.isEmpty()) {
                -1
            } else {
                val layout = gridState.layoutInfo
                val viewportStart = layout.viewportStartOffset
                val viewportEnd = layout.viewportEndOffset
                val centre = (viewportStart + viewportEnd) / 2
                // Middle half of the screen: the band the user means
                // by "screen ke beech mein".
                val bandStart = viewportStart + (viewportEnd - viewportStart) / 4
                val bandEnd = viewportEnd - (viewportEnd - viewportStart) / 4
                val counts = mutableMapOf<Int, Int>()
                var nearestSection = -1
                var nearestDistance = Int.MAX_VALUE
                for (item in layout.visibleItemsInfo) {
                    val section = itemSections.getOrNull(item.index) ?: -1
                    if (section < 0) continue
                    val itemCentre = item.offset.y + item.size.height / 2
                    if (itemCentre in bandStart..bandEnd) {
                        counts[section] = (counts[section] ?: 0) + 1
                    }
                    val distance = kotlin.math.abs(itemCentre - centre)
                    if (distance < nearestDistance) {
                        nearestDistance = distance
                        nearestSection = section
                    }
                }
                // Most apps in the middle wins; a tie (or an empty
                // band, e.g. a header sits in the middle) falls back
                // to the section nearest the exact centre.
                val best = counts.maxByOrNull { it.value }
                when {
                    best == null -> nearestSection
                    counts.values.count { it == best.value } > 1 -> nearestSection
                    else -> best.key
                }
            }
        }
    }
    // Keep the active chip in view: when the active section changes
    // (grid scroll or a chip-tap jump), scroll the chips row so the
    // highlighted chip is viewable, centred when it already is. A
    // manual chip swipe is never fought — while the user is dragging
    // the chips row, auto-scroll stands down, and it only ever runs
    // on an active-section change, not continuously.
    val sectionChipsState = rememberLazyListState()
    LaunchedEffect(activeSectionIndex, showSections) {
        if (!showSections || activeSectionIndex < 0) return@LaunchedEffect
        if (sectionChipsState.isScrollInProgress) return@LaunchedEffect
        val layout = sectionChipsState.layoutInfo
        val chip = layout.visibleItemsInfo.firstOrNull { it.index == activeSectionIndex }
        if (chip == null) {
            // Off-screen chip: bring it in with a little context
            // before it instead of pinning it to the edge.
            sectionChipsState.animateScrollToItem(activeSectionIndex, scrollOffset = -120)
        } else {
            val viewportCentre =
                (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            val chipCentre = chip.offset + chip.size / 2
            val delta = (chipCentre - viewportCentre).toFloat()
            // Only nudge when meaningfully off-centre, so a chip the
            // user just tapped does not jitter under their finger.
            if (kotlin.math.abs(delta) > 24f) {
                sectionChipsState.animateScrollBy(delta)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("drawer_screen")
    ) {
        // Custom tab names — left-right swipeable (v1.36.0, §26).
        if (customTabs.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("drawer_custom_tabs"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showAllAppsTab) {
                    item(key = ALL_APPS_TAB_ID) {
                        TabChip(
                            label = "All Apps",
                            selected = effectiveTabId == ALL_APPS_TAB_ID,
                            testTag = "drawer_tab_all_apps",
                            onClick = { selectedTabId = ALL_APPS_TAB_ID },
                            onLongClick = null
                        )
                    }
                }
                items(customTabs, key = { it.id }) { tab ->
                    TabChip(
                        label = tab.name,
                        selected = effectiveTabId == tab.id,
                        testTag = "drawer_tab_${tab.id}",
                        onClick = { selectedTabId = tab.id },
                        onLongClick = { editTab = tab }
                    )
                }
                if (customTabs.size < CustomTab.MAX_TABS) {
                    item(key = "__new_tab__") {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { showCreateTab = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("drawer_tab_new")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "New tab",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "New tab",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // v1.39.0: section jump chips for the All Apps
        // category-sections view — tap a chip to jump to that
        // section, or just scroll through the sections. v1.40.0: the
        // chip of the section filling the middle of the screen is
        // highlighted and kept in view (see activeSectionIndex).
        if (showSections && allAppsSections.size > 1) {
            LazyRow(
                state = sectionChipsState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("drawer_section_chips"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(allAppsSections.withIndex().toList(), key = { it.index }) { (sectionIndex, section) ->
                    TabChip(
                        label = section.first,
                        selected = sectionIndex == activeSectionIndex,
                        testTag = "drawer_section_chip_$sectionIndex",
                        onClick = {
                            scope.launch {
                                gridState.animateScrollToItem(
                                    sectionStartIndices.getOrNull(sectionIndex) ?: 0
                                )
                            }
                        },
                        onLongClick = null
                    )
                }
            }
        }

        // App Grid (4 columns)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (isLoadingApps) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingIndicator()
                }
            } else if (visibleApps.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (customTabs.isEmpty()) {
                            "No apps installed"
                        } else {
                            "No apps in this tab yet.\nLong-press an app to move it here."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = gridState,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (showSections) {
                        // v1.39.0: All Apps category sections — a
                        // full-width header, then that category's
                        // apps, section after section in one scroll.
                        allAppsSections.forEachIndexed { sectionIndex, (sectionName, sectionApps) ->
                            item(
                                key = "section_header_$sectionIndex",
                                span = { GridItemSpan(maxLineSpan) }
                            ) {
                                Text(
                                    text = sectionName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                        .testTag("drawer_section_header_$sectionIndex")
                                )
                            }
                            items(sectionApps, key = { it.id }) { app ->
                                AppDrawerItem(
                                    app = app,
                                    isDarkTheme = isDarkTheme,
                                    onClick = { onAppClick(app) },
                                    onLongClick = { onAppLongClick(app) },
                                    // Legacy lock = bare package: it covers
                                    // every icon of the app (no bypass via
                                    // the second icon); a new lock is per
                                    // entry identity.
                                    isLocked = app.id in lockedApps ||
                                        app.packageName in lockedApps,
                                    badgeCount = badgeCounts[app.packageName] ?: 0
                                )
                            }
                        }
                    } else {
                        items(visibleApps, key = { it.id }) { app ->
                            AppDrawerItem(
                                app = app,
                                isDarkTheme = isDarkTheme,
                                onClick = { onAppClick(app) },
                                onLongClick = { onAppLongClick(app) },
                                isLocked = app.id in lockedApps ||
                                    app.packageName in lockedApps,
                                badgeCount = badgeCounts[app.packageName] ?: 0
                            )
                        }
                    }
                }
            }
        }

        // Search entry - opens the universal search screen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val searchBarColor = if (isDarkTheme) Color(0xFF26262A) else Color(0xFFF7EBE5)
            val placeholderColor = if (isDarkTheme) Color(0xFF9E9E9E) else Color(0xFF7D726D)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(searchBarColor)
                    .clickable { onOpenSearch() }
                    .padding(horizontal = 16.dp)
                    .testTag("drawer_search_button"),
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
                    text = "Search apps, checklist, notes…",
                    color = placeholderColor,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Create a tab (the "+" chip; the first tab comes from the
    // long-press sheet's "New tab…" in MainScreen).
    if (showCreateTab) {
        TabNameDialog(
            title = "New tab",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showCreateTab = false },
            onConfirm = { name ->
                showCreateTab = false
                val created = onAddCustomTab(name)
                if (created != null) {
                    selectedTabId = created.id
                } else {
                    Toast.makeText(
                        context,
                        "Tab not created — the name is empty or you already have ${CustomTab.MAX_TABS} tabs",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    // Rename / reorder / delete a tab (long-press its name, §27).
    editTab?.let { tab ->
        // Live position: after an arrow tap the list reorders under the
        // open dialog, so position and arrow enabled-states must read
        // the current list, not the snapshot taken on long-press.
        val liveIndex = customTabs.indexOfFirst { it.id == tab.id }
        var confirmDelete by remember(tab.id) { mutableStateOf(false) }
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text("Delete tab \"${tab.name}\"?", fontWeight = FontWeight.Bold) },
                text = {
                    Text("Apps in this tab will move to the Other Apps section in All Apps. The apps will not be deleted.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        onDeleteCustomTab(tab.id)
                        if (selectedTabId == tab.id) selectedTabId = null
                        confirmDelete = false
                        editTab = null
                    }) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                }
            )
        } else {
            TabNameDialog(
                title = "Rename tab",
                initialName = tab.name,
                confirmLabel = "Save",
                onDismiss = { editTab = null },
                onConfirm = { name ->
                    onRenameCustomTab(tab.id, name)
                    editTab = null
                },
                onDelete = { confirmDelete = true },
                reorderPosition = if (liveIndex >= 0) liveIndex + 1 else null,
                reorderCount = customTabs.size,
                onMoveLeft = { onMoveCustomTab(tab.id, -1) },
                onMoveRight = { onMoveCustomTab(tab.id, 1) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = fg,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

/** Name entry for creating/renaming a custom tab. The rename dialog
 * also carries the §27 Reorder arrows (null callbacks = create dialog,
 * no reorder row). Moving keeps the dialog open so several taps can
 * walk the tab across the strip; [reorderPosition] is 1-based. */
@Composable
private fun TabNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
    reorderPosition: Int? = null,
    reorderCount: Int = 0,
    onMoveLeft: (() -> Unit)? = null,
    onMoveRight: (() -> Unit)? = null
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.scrollablePopupContent()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text("Tab name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_tab_name_input")
                )
                val moveLeft = onMoveLeft
                val moveRight = onMoveRight
                if (moveLeft != null && moveRight != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Reorder",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = moveLeft,
                            enabled = (reorderPosition ?: 1) > 1,
                            modifier = Modifier.testTag("custom_tab_move_left_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChevronLeft,
                                contentDescription = "Move tab left"
                            )
                        }
                        Text(
                            text = "Position ${reorderPosition ?: 1} of $reorderCount",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                                .copy(alpha = 0.7f),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = moveRight,
                            enabled = (reorderPosition ?: reorderCount) < reorderCount,
                            modifier = Modifier.testTag("custom_tab_move_right_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Move tab right"
                            )
                        }
                    }
                    Text(
                        text = "Use the arrows to move this tab left or right.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                if (onDelete != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("custom_tab_delete_btn")
                    ) {
                        Text("Delete tab", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("custom_tab_confirm_btn")
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
