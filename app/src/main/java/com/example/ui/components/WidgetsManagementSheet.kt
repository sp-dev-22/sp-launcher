package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Widget settings (v1.25.0): exactly eleven Home widget toggles, in this
 * order — Date, Time, Date Opens, Study Manager, Tasks, Alerts, Checklist,
 * Goals, Banners, Countdowns, Progress — plus which features also get their
 * own launcher entry. Nothing else is a Home widget: the Study Popups toggle
 * left in v1.25.0 (its rows live inside the Progress Bars card), so Home only
 * ever shows these eleven.
 *
 * The v1.23.0 widget keys ("progress", "banners", "countdowns", "checklist")
 * and launcher-alias keys ride in [widgetVisibility] / [launcherAliases]
 * and are toggled through [onToggleWidgetVisible] / [onToggleLauncherAlias].
 * Clock, Date, Alerts, Tasks, Study Manager and Goals keep their own (older)
 * toggles above, which the caller wires to the same stored settings — so a
 * widget appears exactly once here. Progress has no launcher toggle: since
 * v1.23.2 it is not a drawer app at all — it lives in Settings > Apps — so
 * there is no Progress launcher row here. Its Progress Bars widget toggle
 * above is the only Progress switch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetsManagementSheet(
    showTime: Boolean,
    showDate: Boolean,
    showAlerts: Boolean,
    showTasks: Boolean,
    showStudyDue: Boolean,
    showGoals: Boolean,
    onToggleShowTime: (Boolean) -> Unit,
    onToggleShowDate: (Boolean) -> Unit,
    onToggleShowAlerts: (Boolean) -> Unit,
    onToggleShowTasks: (Boolean) -> Unit,
    onToggleShowStudyDue: (Boolean) -> Unit,
    onToggleShowGoals: (Boolean) -> Unit,
    onOpenGoals: () -> Unit,
    onDismiss: () -> Unit,
    // Date widget tap target (v1.15.0): false = in-app Calendar, true = system Calendar.
    dateOpensSystem: Boolean = false,
    onSetDateOpensSystem: (Boolean) -> Unit = {},
    // v1.23.0 Home widgets that live in the widgetVisibility map (v1.23.1:
    // now toggled here instead of on the old separate screen).
    widgetVisibility: Map<String, Boolean> = emptyMap(),
    onToggleWidgetVisible: (String, Boolean) -> Unit = { _, _ -> },
    // v1.23.0 launcher entries, by the same widget keys (Progress has no
    // entry since v1.23.2 — it lives in Settings > Apps).
    launcherAliases: Map<String, Boolean> = emptyMap(),
    onToggleLauncherAlias: (String, Boolean) -> Unit = { _, _ -> }
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .testTag("widgets_management_sheet")
        ) {
            Text(
                text = "Widgets Configuration",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Text(
                text = "WIDGETS VISIBILITY TOGGLES",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // v1.25.0: exactly these eleven toggles, in this order — Date,
            // Time, Date Opens, Study Manager, Tasks, Alerts, Checklist,
            // Goals, Banners, Countdowns, Progress. Nothing else.
            ToggleRow("Show Date", showDate, onToggleShowDate)
            ToggleRow("Show Clock (Time)", showTime, onToggleShowTime)
            // Date widget tap target (v1.15.0): the in-app Calendar, or the
            // system Calendar app. Only shown while the Date widget is on —
            // the choice means nothing when the widget is hidden.
            if (showDate) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Date opens",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("date_opens_row")
                ) {
                    ChoiceChip("In-app Calendar", !dateOpensSystem) { onSetDateOpensSystem(false) }
                    ChoiceChip("System Calendar", dateOpensSystem) { onSetDateOpensSystem(true) }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            ToggleRow("Show Study Manager", showStudyDue, onToggleShowStudyDue)
            ToggleRow("Show Tasks Widget", showTasks, onToggleShowTasks)
            ToggleRow("Show Alerts Widget", showAlerts, onToggleShowAlerts)
            ToggleRow(
                "Show Checklist",
                widgetVisibility["checklist"] ?: true,
                { onToggleWidgetVisible("checklist", it) }
            )
            ToggleRow("Show Goals Widget", showGoals, onToggleShowGoals)
            ToggleRow(
                "Show Banners Widget",
                widgetVisibility["banners"] ?: true,
                { onToggleWidgetVisible("banners", it) }
            )
            ToggleRow(
                "Show Countdowns Widget",
                widgetVisibility["countdowns"] ?: true,
                { onToggleWidgetVisible("countdowns", it) }
            )
            ToggleRow(
                "Show Progress Bars",
                widgetVisibility["progress"] ?: true,
                { onToggleWidgetVisible("progress", it) }
            )

            TextButton(onClick = onOpenGoals) {
                Text(text = "Manage goals", fontSize = 13.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "LAUNCHER ENTRIES",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "On karne par wo feature app drawer me apne icon se bhi khulega.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(8.dp))

            LauncherRow(
                label = "Banners app",
                trailing = {
                    Switch(
                        checked = launcherAliases["banners"] ?: false,
                        onCheckedChange = { onToggleLauncherAlias("banners", it) },
                        modifier = Modifier.testTag("launcher_switch_banners")
                    )
                }
            )
            LauncherRow(
                label = "Countdowns app",
                trailing = {
                    Switch(
                        checked = launcherAliases["countdowns"] ?: false,
                        onCheckedChange = { onToggleLauncherAlias("countdowns", it) },
                        modifier = Modifier.testTag("launcher_switch_countdowns")
                    )
                }
            )
            LauncherRow(
                label = "Tasks app",
                trailing = {
                    Switch(
                        checked = launcherAliases["tasks"] ?: false,
                        onCheckedChange = { onToggleLauncherAlias("tasks", it) },
                        modifier = Modifier.testTag("launcher_switch_tasks")
                    )
                }
            )
            LauncherRow(
                label = "Study app",
                trailing = {
                    Switch(
                        checked = launcherAliases["study"] ?: false,
                        onCheckedChange = { onToggleLauncherAlias("study", it) },
                        modifier = Modifier.testTag("launcher_switch_study")
                    )
                }
            )
            LauncherRow(
                label = "Alerts app",
                trailing = {
                    Switch(
                        checked = launcherAliases["alerts"] ?: false,
                        onCheckedChange = { onToggleLauncherAlias("alerts", it) },
                        modifier = Modifier.testTag("launcher_switch_alerts")
                    )
                }
            )
            LauncherRow(
                label = "Study Popups app",
                trailing = {
                    Switch(
                        checked = launcherAliases["popups"] ?: false,
                        onCheckedChange = { onToggleLauncherAlias("popups", it) },
                        modifier = Modifier.testTag("launcher_switch_popups")
                    )
                }
            )
            LauncherRow(
                label = "Goals app",
                trailing = {
                    Switch(
                        checked = launcherAliases["goals"] ?: false,
                        onCheckedChange = { onToggleLauncherAlias("goals", it) },
                        modifier = Modifier.testTag("launcher_switch_goals")
                    )
                }
            )
            LauncherRow(
                label = "Focus app",
                trailing = {
                    Switch(
                        checked = launcherAliases["focus"] ?: false,
                        onCheckedChange = { onToggleLauncherAlias("focus", it) },
                        modifier = Modifier.testTag("launcher_switch_focus")
                    )
                }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun LauncherRow(label: String, trailing: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        trailing()
    }
}
