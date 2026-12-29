package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppGroup
import com.example.data.model.AppInfo
import com.example.data.model.FavoriteSlots
import com.example.data.model.matchesStoredIdentity
import com.example.data.model.resolveAppIdentity

/**
 * The single "Favorites" screen, and the only place app groups are made.
 *
 * The top section is the Home taskbar itself: at most fifteen slots (v1.41.0: 3 rows x 5),
 * each either an app entry or a group, drag to reorder. Below it are the groups, then every
 * installed app entry — a dual-icon app appears once per icon, and each icon can take its
 * own slot. Legacy bare-package slots resolve to the package's main entry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    allApps: List<AppInfo>,
    initialFavorites: List<String>,
    groups: List<AppGroup>,
    onSave: (List<String>) -> Unit,
    onAddGroup: (List<String>) -> AppGroup?,
    onUpdateGroup: (AppGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onBack: () -> Unit
) {
    val groupMap = remember(groups) { groups.associateBy { it.id } }

    val favoriteOrder = remember {
        mutableStateListOf<String>().apply { addAll(initialFavorites.take(FavoriteSlots.MAX_SLOTS)) }
    }

    var showGroupEditor by remember { mutableStateOf<AppGroup?>(null) }
    var creatingGroup by remember { mutableStateOf(false) }
    var fullMessage by remember { mutableStateOf(false) }

    // v1.44.0: [allApps] contains every Launcher app plus the
    // non-hidden installed apps — never a hidden installed app. A
    // stored slot that does not resolve here (a hidden app, or a
    // ghost) is therefore not shown by name or icon anywhere on
    // this screen, but it stays in favoriteOrder untouched, so
    // saving never drops it and unhiding restores it. Group counts
    // likewise count only members that resolve here.
    fun visibleGroupCount(group: AppGroup): Int =
        group.packages.count { allApps.resolveAppIdentity(it) != null }

    fun labelFor(slot: String): String = if (FavoriteSlots.isGroup(slot)) {
        groupMap[FavoriteSlots.groupId(slot)]?.let { "${visibleGroupCount(it)} apps" }
            ?: "Group"
    } else {
        allApps.resolveAppIdentity(slot)?.label ?: "App"
    }

    val visibleFavoriteSlots = favoriteOrder.filter { slot ->
        FavoriteSlots.isGroup(slot) || allApps.resolveAppIdentity(slot) != null
    }
    val hasUnshownSlots = visibleFavoriteSlots.size != favoriteOrder.size

    fun addSlot(slot: String) {
        if (favoriteOrder.contains(slot)) return
        if (favoriteOrder.size >= FavoriteSlots.MAX_SLOTS) {
            fullMessage = true
            return
        }
        favoriteOrder.add(slot)
    }

    val stepPx = with(LocalDensity.current) { 56.dp.toPx() }
    // An entry already in the bar (by identity, or as a legacy
    // bare-package slot meaning the main entry) is not offered again;
    // a dual-icon app's other icon still is.
    val notFavorites = allApps.filter { app ->
        favoriteOrder.none { slot -> app.matchesStoredIdentity(slot) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Favorites",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 22.sp
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("favorites_back_btn")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    onSave(favoriteOrder.toList())
                    onBack()
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.testTag("save_favorites_fab")
            ) {
                Icon(imageVector = Icons.Default.Check, contentDescription = "Save Favorites")
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("favorites_screen_list"),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                SectionHeader("YOUR BAR — ${favoriteOrder.size} / ${FavoriteSlots.MAX_SLOTS} SLOTS")
            }

            if (fullMessage) {
                item {
                    Text(
                        text = "The bar is full: ${FavoriteSlots.MAX_SLOTS} slots, apps and groups together. " +
                            "Remove one first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            }

            if (hasUnshownSlots) {
                item {
                    Text(
                        text = "Some favorites are not shown here. They stay in your bar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            }

            if (visibleFavoriteSlots.isEmpty()) {
                item {
                    Text(
                        text = if (favoriteOrder.isEmpty())
                            "No favorites yet. Tick apps below, or make a group."
                        else
                            "Tick apps below, or make a group.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            } else {
                itemsIndexed(visibleFavoriteSlots, key = { _, slot -> slot }) { _, slot ->
                    // Dragging moves within the full stored order
                    // (unshown slots keep their places relative to
                    // the rest as far as one step allows).
                    val drag = rememberDragStep(stepPx) { dir ->
                        val current = favoriteOrder.indexOf(slot)
                        val target = current + dir
                        if (current >= 0 && target in favoriteOrder.indices) {
                            val moved = favoriteOrder.removeAt(current)
                            favoriteOrder.add(target, moved)
                        }
                    }
                    val isGroup = FavoriteSlots.isGroup(slot)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationY = drag.offset.value }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                            .testTag("favorite_row_$slot"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragHandle,
                            contentDescription = "Drag to reorder",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            modifier = Modifier
                                .size(26.dp)
                                .then(drag.modifier)
                                .testTag("favorite_drag_$slot")
                        )
                        Spacer(modifier = Modifier.width(10.dp))

                        val app = if (isGroup) null else allApps.resolveAppIdentity(slot)
                        if (app != null) {
                            RealAppIcon(app = app, size = 26.dp, isDarkTheme = false)
                            Spacer(modifier = Modifier.width(8.dp))
                        } else if (isGroup) {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Text(
                            text = labelFor(slot),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFC62828))
                                .clickable { favoriteOrder.remove(slot) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("remove_favorite_$slot")
                        ) {
                            Text("Remove", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            item { SectionHeader("GROUPS — ONE SLOT EACH") }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { creatingGroup = true }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("new_group_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "New group",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            items(groups, key = { it.id }) { group ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .testTag("group_row_${group.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Group · ${visibleGroupCount(group)} apps",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    // A group that is not in the bar (removed earlier, or restored from a
                    // backup) needs its way back in: without this, Edit/Delete were its only
                    // actions and it could never take a slot again.
                    val groupSlot = FavoriteSlots.forGroup(group.id)
                    if (groupSlot in favoriteOrder) {
                        Text(
                            text = "In bar",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    } else {
                        Text(
                            text = "Add",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { addSlot(groupSlot) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("add_group_${group.id}")
                        )
                    }
                    Text(
                        text = "Edit",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { showGroupEditor = group }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    Text(
                        text = "Delete",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .clickable {
                                onDeleteGroup(group.id)
                                favoriteOrder.remove(FavoriteSlots.forGroup(group.id))
                            }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            item { SectionHeader("ALL APPS") }

            items(notFavorites, key = { it.id }) { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { addSlot(app.id) }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("app_checkbox_row_${app.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = false,
                        onCheckedChange = { addSlot(app.id) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = Color(0xFF8D4A38),
                            checkmarkColor = Color.White
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    RealAppIcon(app = app, size = 26.dp, isDarkTheme = false)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (creatingGroup) {
        GroupEditorDialog(
            allApps = allApps,
            existing = null,
            onSave = { packages ->
                val created = onAddGroup(packages)
                creatingGroup = false
                if (created != null) {
                    // The new group takes its bar slot through the same path as every
                    // other slot, so the 15-slot limit is judged by the bar on this
                    // screen. If the bar is full the group still exists below, with
                    // its own Add button, ready for when a slot frees up.
                    addSlot(FavoriteSlots.forGroup(created.id))
                }
            },
            onDismiss = { creatingGroup = false }
        )
    }

    showGroupEditor?.let { group ->
        GroupEditorDialog(
            allApps = allApps,
            existing = group,
            onSave = { packages ->
                onUpdateGroup(group.copy(packages = packages))
                showGroupEditor = null
            },
            onDismiss = { showGroupEditor = null }
        )
    }
}

/**
 * Pick the apps that share one slot.
 *
 * A group has no name: it is just up to four apps packed into a single favourites slot, which is
 * how fifteen slots can hold sixty apps (v1.41.0).
 */
@Composable
private fun GroupEditorDialog(
    allApps: List<AppInfo>,
    existing: AppGroup?,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    // Stored members that do not resolve in [allApps] — a hidden
    // installed app (never listed here, v1.44.0) or a ghost — are
    // preserved exactly as stored: editing the group must not
    // silently drop them, so unhiding restores the member. They
    // still occupy one of the four places. Launcher-app members
    // resolve normally, because [allApps] includes the Launcher
    // apps, so they show, tick and save like any other member.
    val preserved = remember {
        (existing?.packages ?: emptyList())
            .filter { allApps.resolveAppIdentity(it) == null }
            .distinct()
    }
    val selected = remember {
        mutableStateListOf<String>().apply {
            // Stored members may be legacy bare package names: resolve
            // each to its entry identity so the tick lands on the main
            // entry, and saving writes identities from now on.
            addAll(
                (existing?.packages ?: emptyList())
                    .mapNotNull { allApps.resolveAppIdentity(it)?.id }
                    .distinct()
            )
        }
    }
    val totalSelected = preserved.size + selected.size

    fun saveSelection() {
        // Keep the original member order: preserved members stay
        // where they were, ticked members keep their places, and
        // newly ticked apps go last.
        val existingPackages = existing?.packages ?: emptyList()
        val keptInOrder = existingPackages.filter { stored ->
            stored in preserved ||
                allApps.resolveAppIdentity(stored)?.id in selected
        }
        val keptIds = keptInOrder
            .mapNotNull { allApps.resolveAppIdentity(it)?.id }
            .toSet()
        val added = selected.filter { it !in keptIds }
        onSave((keptInOrder + added).distinct())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New group" else "Edit group", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scrollablePopupContent()
            ) {
                Text(
                    "Pick up to ${FavoriteSlots.MAX_APPS_PER_GROUP} apps. They share one slot in the " +
                        "favorites bar.",
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "$totalSelected / ${FavoriteSlots.MAX_APPS_PER_GROUP} selected",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (preserved.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Some apps in this group are not shown here. " +
                            "They stay in the group.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                    items(allApps, key = { it.id }) { app ->
                        val isSelected = selected.contains(app.id)
                        val full = totalSelected >= FavoriteSlots.MAX_APPS_PER_GROUP && !isSelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !full) {
                                    if (isSelected) selected.remove(app.id)
                                    else if (!full) selected.add(app.id)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Checkbox(
                                checked = isSelected,
                                enabled = !full,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (totalSelected < FavoriteSlots.MAX_APPS_PER_GROUP) {
                                            selected.add(app.id)
                                        }
                                    } else {
                                        selected.remove(app.id)
                                    }
                                }
                            )
                            Text(
                                text = app.label,
                                fontSize = 14.sp,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurface.copy(
                                    alpha = if (full) 0.4f else 1f
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (totalSelected > 0) saveSelection() },
                modifier = Modifier.testTag("group_save_btn")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SectionHeader(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
    }
    Spacer(modifier = Modifier.height(4.dp))
}
