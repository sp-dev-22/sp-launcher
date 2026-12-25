package com.example.ui.components

import android.content.pm.ShortcutInfo
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppInfo
import com.example.data.model.CustomTab
import com.example.util.AppShortcuts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The drawer long-press sheet: the app's own shortcuts first, then the
 * launcher's actions (Favorites, App Lock, Move to tab, App Info,
 * Share, Uninstall).
 *
 * v1.36.0 (§22 App Shortcuts Scroll Fix): the whole sheet is a
 * LazyColumn capped at 75% of the screen height, so an app with many
 * shortcuts (WhatsApp) scrolls instead of cutting shortcuts off.
 *
 * v1.36.0 (§26 Custom Tabs): "Move to tab" lists the user's drawer
 * tabs — one app, one tab — plus "New tab…" while under the 20-tab
 * limit. Shown only when [onMoveToTab] is provided (drawer apps).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppActionBottomSheet(
    app: AppInfo,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    onDismiss: () -> Unit,
    isLocked: Boolean = false,
    onToggleLock: () -> Unit = {},
    onShare: () -> Unit = {},
    customTabs: List<CustomTab> = emptyList(),
    currentTabId: String? = null,
    onMoveToTab: ((String?) -> Unit)? = null,
    onNewTab: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    // §22: never taller than 75% of the screen — the rest scrolls.
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.75f).dp

    // The app's own shortcuts (v1.18.0): loaded off the main thread, shown at
    // the top of the sheet. An app with no shortcuts shows no section at all.
    val shortcuts by produceState<List<ShortcutInfo>>(
        initialValue = emptyList(),
        app.packageName
    ) {
        value = withContext(Dispatchers.IO) {
            AppShortcuts.getShortcuts(context, app.packageName)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f))
            )
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .testTag("app_action_bottom_sheet")
        ) {
            item {
                // App Title centered with a underline
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 120.dp)
                        .height(2.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
                )

                Spacer(modifier = Modifier.height(20.dp))
            }

            // The app's own shortcuts (v1.18.0), first — they are the app's
            // actions, so they sit above the launcher's actions. (§22: as
            // LazyColumn items they all stay reachable by scrolling.)
            items(shortcuts, key = { it.id }) { shortcut ->
                ShortcutRow(
                    shortcut = shortcut,
                    onClick = {
                        if (!AppShortcuts.launchShortcut(context, shortcut)) {
                            Toast.makeText(
                                context,
                                "Could not open this shortcut",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        onDismiss()
                    }
                )
            }

            if (shortcuts.isNotEmpty()) {
                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
                }
            }

            item {
                // Action: Add / Remove from Favorites
                ActionRow(
                    icon = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                    iconTint = if (isFavorite) Color(0xFFF57C00)
                    else MaterialTheme.colorScheme.onSurface,
                    text = if (isFavorite) "Remove from Favorites" else "Add to Favorites",
                    testTag = "action_toggle_favorite"
                ) {
                    onToggleFavorite()
                    onDismiss()
                }

                // Action: Lock / Unlock app (v1.14.0 App Lock). Locking asks for a PIN
                // the first time; unlocking always asks for the current PIN.
                ActionRow(
                    icon = if (isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                    text = if (isLocked) "Unlock app" else "Lock app",
                    testTag = "action_toggle_lock"
                ) {
                    onToggleLock()
                    onDismiss()
                }
            }

            // v1.36.0 (§26): Move to tab — the user's custom drawer tabs.
            if (onMoveToTab != null) {
                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
                    Text(
                        text = "MOVE TO TAB",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                items(customTabs, key = { it.id }) { tab ->
                    ActionRow(
                        icon = if (tab.id == currentTabId) Icons.Default.Check
                        else Icons.Default.List,
                        text = tab.name,
                        testTag = "action_move_to_tab_${tab.id}"
                    ) {
                        onMoveToTab(tab.id)
                        onDismiss()
                    }
                }
                item {
                    if (currentTabId != null) {
                        ActionRow(
                            icon = Icons.Default.List,
                            text = "No tab (Other Apps)",
                            testTag = "action_move_to_no_tab"
                        ) {
                            onMoveToTab(null)
                            onDismiss()
                        }
                    }
                    if (onNewTab != null && customTabs.size < CustomTab.MAX_TABS) {
                        ActionRow(
                            icon = Icons.Default.List,
                            text = "New tab…",
                            testTag = "action_new_tab"
                        ) {
                            onDismiss()
                            onNewTab()
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    )
                }
            }

            item {
                // Action: App Info
                ActionRow(
                    icon = Icons.Default.Info,
                    text = "App Info",
                    testTag = "action_app_info"
                ) {
                    onAppInfo()
                    onDismiss()
                }

                // Action: Share app (v1.18.0): sends the APK via the share sheet.
                ActionRow(
                    icon = Icons.Default.Share,
                    text = "Share app",
                    testTag = "action_share"
                ) {
                    onShare()
                    onDismiss()
                }

                // Action: Uninstall
                ActionRow(
                    icon = Icons.Default.Delete,
                    iconTint = MaterialTheme.colorScheme.error,
                    text = "Uninstall",
                    textColor = MaterialTheme.colorScheme.error,
                    testTag = "action_uninstall"
                ) {
                    onUninstall()
                    onDismiss()
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

/** One action row in the sheet — icon, label, whole row tappable. */
@Composable
private fun ActionRow(
    icon: ImageVector,
    text: String,
    testTag: String,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = textColor
        )
    }
}

/** One shortcut row (v1.18.0): the shortcut's own icon, or a blank space when it has none. */
@Composable
private fun ShortcutRow(
    shortcut: ShortcutInfo,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(initialValue = null, shortcut.id) {
        value = withContext(Dispatchers.IO) {
            AppShortcuts.shortcutIcon(context, shortcut, 96)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bitmap = icon
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Spacer(modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = shortcut.shortLabel.toString(),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
