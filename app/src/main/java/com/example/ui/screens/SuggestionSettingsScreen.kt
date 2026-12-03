package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.model.AppInfo
import com.example.data.model.ManualSuggestionWindow
import com.example.data.model.SuggestionMode
import java.util.UUID

/**
 * Smart App Suggestion settings (v1.27.0, Usage Access from v1.28.0).
 *
 * Auto (default, ON): the launcher scores real usage — UsageStatsManager
 * foreground time over the last 7 days — and suggests the top 5. That
 * needs the Usage Access system permission: the toggle below switches
 * the whole row on/off, and the button opens the system Usage Access
 * screen. Without the grant Auto shows a prompt card on Home instead of
 * wrong suggestions. Nothing leaves the phone.
 *
 * Manual: the user sets time windows with apps (e.g. 7–9 BSTC + Testbook,
 * 2–4 Amazon + Vi + PhonePe). A window covering right now wins over Auto;
 * when no window covers now, Auto fills the row instead. At most 5 apps
 * per window — the row has 5 slots.
 */
@Composable
fun SuggestionSettingsScreen(
    mode: SuggestionMode,
    windows: List<ManualSuggestionWindow>,
    allApps: List<AppInfo>,
    hiddenApps: Set<String>,
    onSetMode: (SuggestionMode) -> Unit,
    onAddWindow: (ManualSuggestionWindow) -> Unit,
    onDeleteWindow: (String) -> Unit,
    // v1.28.0: the on/off toggle and the Usage Access grant. The grant is
    // re-read every time this screen opens (the ViewModel refreshes it).
    suggestionsEnabled: Boolean = true,
    onSetSuggestionsEnabled: (Boolean) -> Unit = {},
    usageAccessGranted: Boolean = false,
    onOpenUsageAccessSettings: () -> Unit = {},
    onBack: () -> Unit
) {
    var showAddWindow by remember { mutableStateOf(false) }
    val appMap = remember(allApps) { allApps.associateBy { it.packageName } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("suggestion_settings_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("suggestion_settings_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Smart Suggestions",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            item {
                Text(
                    text = "The 3rd favorites row, \"SUGGESTED FOR YOU\". Rows 1 and 2 never move — only this row changes. Everything is offline: usage stats never leave this phone.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // v1.28.0: on/off + the Usage Access grant. OFF hides the whole
            // 3rd row; ON without the grant shows a prompt card on Home.
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Smart Suggestions",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (suggestionsEnabled)
                                "3rd row \"SUGGESTED FOR YOU\" dikhegi"
                            else
                                "Band hai — 3rd row bilkul nahi dikhegi",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                        )
                    }
                    Switch(
                        checked = suggestionsEnabled,
                        onCheckedChange = onSetSuggestionsEnabled,
                        modifier = Modifier.testTag("suggestion_enabled_switch")
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (suggestionsEnabled) {
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (usageAccessGranted)
                                "Usage Access: granted ✓ — Auto tumhare asli use se seekhega"
                            else
                                "Usage Access: nahi mila — Auto tab tak kaam nahi karega",
                            fontSize = 13.sp,
                            color = if (usageAccessGranted)
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                            else
                                MaterialTheme.colorScheme.error
                        )
                        if (!usageAccessGranted) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onOpenUsageAccessSettings,
                                modifier = Modifier.testTag("suggestion_usage_access_btn")
                            ) { Text("Usage Access dein") }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "System settings khulegi — wahan SP Launcher ko Usage Access on karo, phir wapas aao.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }

            item {
                ModeRow(
                    selected = mode == SuggestionMode.AUTO,
                    title = "Auto (default)",
                    subtitle = "Pichhle 7 din ka asli use — kitni der kaunsa app khula, aur abhi haal me kya khula",
                    onClick = { onSetMode(SuggestionMode.AUTO) },
                    testTag = "suggestion_mode_auto"
                )
                Spacer(modifier = Modifier.height(10.dp))
                ModeRow(
                    selected = mode == SuggestionMode.MANUAL,
                    title = "Manual",
                    subtitle = "Your own time windows below win when they cover right now; Auto fills the row otherwise",
                    onClick = { onSetMode(SuggestionMode.MANUAL) },
                    testTag = "suggestion_mode_manual"
                )
                Spacer(modifier = Modifier.height(20.dp))
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TIME WINDOWS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showAddWindow = true },
                        modifier = Modifier.testTag("suggestion_add_window_btn")
                    ) { Text("Add window") }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (windows.isEmpty()) {
                item {
                    Text(
                        text = "No time windows yet. Add one — e.g. 7:00–9:00 with BSTC and Testbook.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(windows, key = { it.id }) { window ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${formatMinutes(window.startMinutes)} – ${formatMinutes(window.endMinutes)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = window.packages.joinToString(", ") { pkg ->
                                    if (pkg in hiddenApps) "Hidden" else appMap[pkg]?.label ?: pkg
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteWindow(window.id) },
                            modifier = Modifier.testTag("suggestion_delete_window_${window.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete window")
                        }
                    }
                }
            }
        }
    }

    if (showAddWindow) {
        AddWindowDialog(
            allApps = allApps,
            hiddenApps = hiddenApps,
            onSave = { start, end, packages ->
                onAddWindow(
                    ManualSuggestionWindow(
                        id = UUID.randomUUID().toString(),
                        startMinutes = start,
                        endMinutes = end,
                        packages = packages
                    )
                )
                showAddWindow = false
            },
            onDismiss = { showAddWindow = false }
        )
    }
}

@Composable
private fun ModeRow(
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
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
            )
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return "%02d:%02d".format(h, m)
}

@Composable
private fun AddWindowDialog(
    allApps: List<AppInfo>,
    hiddenApps: Set<String>,
    onSave: (Int, Int, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var startHour by remember { mutableStateOf("7") }
    var startMinute by remember { mutableStateOf("0") }
    var endHour by remember { mutableStateOf("9") }
    var endMinute by remember { mutableStateOf("0") }
    var error by remember { mutableStateOf<String?>(null) }
    val selected = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add time window", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Pick up to 5 apps for this window.", fontSize = 12.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = startHour,
                        onValueChange = { startHour = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("From hour") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("suggestion_from_hour")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedTextField(
                        value = startMinute,
                        onValueChange = { startMinute = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("min") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("suggestion_from_minute")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("–", fontSize = 16.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedTextField(
                        value = endHour,
                        onValueChange = { endHour = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("To hour") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("suggestion_to_hour")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedTextField(
                        value = endMinute,
                        onValueChange = { endMinute = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("min") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("suggestion_to_minute")
                    )
                }
                error?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    "${selected.size} / 5 selected",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    items(allApps, key = { it.packageName }) { app ->
                        val isSelected = selected.contains(app.packageName)
                        val full = selected.size >= 5 && !isSelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !full) {
                                    if (isSelected) selected.remove(app.packageName)
                                    else if (!full) selected.add(app.packageName)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                enabled = !full,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (selected.size < 5) selected.add(app.packageName)
                                    } else selected.remove(app.packageName)
                                }
                            )
                            Text(
                                text = if (app.packageName in hiddenApps) "Hidden" else app.label,
                                fontSize = 14.sp,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (full) 0.4f else 1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val sh = startHour.toIntOrNull()
                    val sm = startMinute.toIntOrNull()
                    val eh = endHour.toIntOrNull()
                    val em = endMinute.toIntOrNull()
                    error = when {
                        sh == null || sm == null || eh == null || em == null -> "Enter hours (0–23) and minutes (0–59)."
                        sh !in 0..23 || eh !in 0..23 || sm !in 0..59 || em !in 0..59 -> "Hours are 0–23, minutes 0–59."
                        selected.isEmpty() -> "Pick at least one app."
                        else -> {
                            val start = sh * 60 + sm
                            val end = eh * 60 + em
                            if (start >= end) "The end time must be after the start time." else null
                        }
                    }
                    if (error == null) {
                        val start = (startHour.toInt() * 60) + startMinute.toInt()
                        val end = (endHour.toInt() * 60) + endMinute.toInt()
                        onSave(start, end, selected.toList())
                    }
                },
                modifier = Modifier.testTag("suggestion_window_save_btn")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
