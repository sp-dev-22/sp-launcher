@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppGroup
import com.example.data.model.AppInfo
import com.example.data.model.FavoriteSlots
import com.example.data.model.resolveAppIdentity

/** One filled slot of the bar, already resolved to the app or the group it points at. */
data class BarSlot(
    val key: String,
    val app: AppInfo?,
    val group: AppGroup?,
    val groupApps: List<AppInfo>
)

/**
 * The Home-screen taskbar.
 *
 * It sits at the very bottom of Home, on top of the scrolling widget column, so it never moves
 * when the widgets scroll. Fifteen slots at most (v1.41.0: 3 rows x 5 columns) — apps and
 * groups together — plus a "+" that opens the Favorites screen when there is still room. The
 * rainbow line above the bar cycles how many rows show: 1 -> 2 -> 3 -> 1. Hiding rows never
 * deletes their slots.
 */
@Composable
fun FavoritesBar(
    favorites: List<String>,
    apps: List<AppInfo>,
    groups: List<AppGroup>,
    isDarkTheme: Boolean,
    onLaunchApp: (AppInfo) -> Unit,
    onEdit: () -> Unit,
    badgeCounts: Map<String, Int> = emptyMap(),
    // v1.41.0: how many rows show (1, 2 or 3), cycled by the rainbow line.
    rows: Int = 1,
    // v1.35.0: true when an image wallpaper is applied — the bar goes
    // translucent so the wallpaper shows through (see barColor below).
    hasImageWallpaper: Boolean = false,
    modifier: Modifier = Modifier
) {
    val groupMap = remember(groups) { groups.associateBy { it.id } }

    // v1.41.0: a slot is an entry identity ("package/activity"); a
    // legacy bare-package slot resolves to the package's main entry,
    // so old favorites keep showing the same icon. Group members
    // resolve the same way.
    //
    // v1.44.0: [apps] never contains hidden installed apps (the
    // caller filters them; Launcher apps always stay), so a hidden
    // app's slot simply does not resolve here and is not drawn —
    // the stored slot/group is untouched and unhiding restores it.
    // A group whose members are all hidden/unresolved is likewise
    // not drawn at all, instead of showing an empty "0 apps" slot
    // that gives the group away.
    val slots = remember(favorites, apps, groups) {
        favorites.mapNotNull { slot ->
            if (FavoriteSlots.isGroup(slot)) {
                val group = groupMap[FavoriteSlots.groupId(slot)] ?: return@mapNotNull null
                val groupApps = group.packages.mapNotNull { apps.resolveAppIdentity(it) }
                if (groupApps.isEmpty()) return@mapNotNull null
                BarSlot(
                    key = slot,
                    app = null,
                    group = group,
                    groupApps = groupApps
                )
            } else {
                val app = apps.resolveAppIdentity(slot) ?: return@mapNotNull null
                BarSlot(key = slot, app = app, group = null, groupApps = emptyList())
            }
        }
    }

    var openGroup by remember { mutableStateOf<BarSlot?>(null) }

    // v1.35.0: with a wallpaper the bar uses the exact Goals-widget alpha
    // (0.35 dark / 0.5 light) so the picture shows through but the labels
    // stay readable; without one it is the solid colour it always was.
    val barColor = if (hasImageWallpaper) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDarkTheme) 0.35f else 0.5f)
    } else if (isDarkTheme) Color(0xFF1B1B1F) else Color(0xFFFFFFFF)
    val outline = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)

    // v1.41.0: show the first [rows] rows of 5. The stored list is
    // never cut here — hiding rows must not lose their entries.
    val visibleRowCount = rows.coerceIn(1, FavoriteSlots.MAX_ROWS)
    val visibleSlots = slots.take(visibleRowCount * FavoriteSlots.COLUMNS)
    val slotRows = visibleSlots.chunked(FavoriteSlots.COLUMNS)
    // The "+" lives in the last visible row, but only when that row has a
    // free cell: with every visible row full it shows no "+" until the
    // rainbow line reveals another row.
    val showAdd = favorites.size < FavoriteSlots.MAX_SLOTS &&
        visibleSlots.size < visibleRowCount * FavoriteSlots.COLUMNS

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(barColor)
            .border(width = 0.6.dp, color = outline)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("favorites_bar")
    ) {
        slotRows.forEachIndexed { rowIndex, rowSlots ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowSlots.forEach { slot ->
                    if (slot.group != null) {
                        GroupSlot(
                            slot = slot,
                            isDarkTheme = isDarkTheme,
                            badgeCount = slot.groupApps.sumOf { badgeCounts[it.packageName] ?: 0 },
                            onClick = { openGroup = slot }
                        )
                    } else {
                        AppSlot(
                            app = slot.app!!,
                            isDarkTheme = isDarkTheme,
                            badgeCount = badgeCounts[slot.app.packageName] ?: 0,
                            onClick = { onLaunchApp(slot.app) },
                            onLongClick = onEdit
                        )
                    }
                }

                if (showAdd && rowIndex == slotRows.lastIndex) {
                    AddSlot(isDarkTheme = isDarkTheme, onClick = onEdit)
                }
            }
        }
        // An empty bar has no rows at all — the "+" is the whole bar.
        if (slotRows.isEmpty() && showAdd) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AddSlot(isDarkTheme = isDarkTheme, onClick = onEdit)
            }
        }
    }

    val sheetGroup = openGroup
    if (sheetGroup != null) {
        GroupSheet(
            slot = sheetGroup,
            isDarkTheme = isDarkTheme,
            badgeCounts = badgeCounts,
            onLaunchApp = { app ->
                openGroup = null
                onLaunchApp(app)
            },
            onEdit = {
                openGroup = null
                onEdit()
            },
            onDismiss = { openGroup = null }
        )
    }
}

@Composable
private fun AppSlot(
    app: AppInfo,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    badgeCount: Int = 0
) {
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp)
            .testTag("favorite_slot_${app.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            RealAppIcon(app = app, size = 34.dp, isDarkTheme = isDarkTheme)
            NotificationBadge(
                count = badgeCount,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = app.label,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun GroupSlot(
    slot: BarSlot,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    badgeCount: Int = 0
) {
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("favorite_group_slot_${slot.group?.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // A 2x2 mini-grid of the first four icons reads as "a bundle of apps".
        // The outer Box holds the badge: the inner box is clipped to a rounded
        // rect, which would cut the badge's corner off.
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val preview = slot.groupApps.take(4)
                if (preview.isEmpty()) {
                    Icon(
                        imageVector = Icons.Default.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Column {
                        preview.chunked(2).forEach { rowApps ->
                            Row {
                                rowApps.forEach { app ->
                                    RealAppIcon(
                                        app = app,
                                        size = 15.dp,
                                        isDarkTheme = isDarkTheme,
                                        modifier = Modifier.padding(0.5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            // Notification badge (v1.18.0): the unread total across the group.
            NotificationBadge(
                count = badgeCount,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        // Groups are unnamed: the icons say it all.
        Text(
            text = "${slot.groupApps.size} apps",
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun AddSlot(isDarkTheme: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(onClick = onClick, onLongClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("favorites_bar_add"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add a favorite",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = "Add",
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
        )
    }
}

/** The apps inside a group, opened by tapping the group's slot. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupSheet(
    slot: BarSlot,
    isDarkTheme: Boolean,
    onLaunchApp: (AppInfo) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    badgeCounts: Map<String, Int> = emptyMap()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .scrollablePopupContent(SHEET_MAX_HEIGHT_FRACTION)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "${slot.groupApps.size} apps",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "One slot in the favorites bar",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (slot.groupApps.isEmpty()) {
                Text(
                    "No installed apps in this group.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(slot.groupApps, key = { it.id }) { app ->
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .combinedClickable(
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onLaunchApp(app) }
                                )
                                .padding(vertical = 8.dp)
                                .testTag("group_app_${app.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                RealAppIcon(app = app, size = 42.dp, isDarkTheme = isDarkTheme)
                                NotificationBadge(
                                    count = badgeCounts[app.packageName] ?: 0,
                                    modifier = Modifier.align(Alignment.TopEnd)
                                )
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = app.label,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Edit groups",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .combinedClickable(onClick = onEdit, onLongClick = onEdit)
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            )
        }
    }
}

/**
 * The rainbow line between the Home search bar and the favorites bar
 * (v1.26.0): seven colour segments, only 3dp tall to look at, but a full
 * 24dp tall to tap — a 3dp line on its own is nearly untappable. Tapping
 * it cycles the favorites bar through 1, 2 and 3 rows (v1.41.0). The
 * row count lives in LauncherPreferences, so it survives a restart.
 */
@Composable
fun RainbowFavoritesDivider(
    rows: Int,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = listOf(
        Color(0xFFE53935), // red
        Color(0xFFFF9800), // orange
        Color(0xFFFFEB3B), // yellow
        Color(0xFF43A047), // green
        Color(0xFF1E88E5), // blue
        Color(0xFF5E35B1), // indigo
        Color(0xFF8E24AA) // violet
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .clickable(
                onClickLabel = "Favorites rows: $rows of ${FavoriteSlots.MAX_ROWS}. " +
                    "Tap for ${rows % FavoriteSlots.MAX_ROWS + 1}",
                onClick = onToggle
            )
            .testTag("favorites_expand_line"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
        ) {
            colors.forEach { color ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(color)
                )
            }
        }
    }
}
