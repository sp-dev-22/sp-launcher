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
 * Goals, Banners, Countdowns, Progress. Nothing else is a Home widget: the
 * Study Popups toggle left in v1.25.0 (its rows live inside the Progress
 * Bars card), so Home only ever shows these eleven.
 *
 * The v1.23.0 widget keys ("progress", "banners", "countdowns", "checklist")
 * ride in [widgetVisibility] and are toggled through [onToggleWidgetVisible].
 * Clock, Date, Alerts, Tasks, Study Manager and Goals keep their own (older)
 * toggles above, which the caller wires to the same stored settings — so a
 * widget appears exactly once here.
 *
 * v1.26.0: the "LAUNCHER ENTRIES" (Drawer Apps Entries) section is gone —
 * the 13 Launcher apps must not be shown in the app drawer, so there is
 * nothing left to toggle there. The apps still open from Settings > Apps
 * and from the Home favorites bar.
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
    onToggleWidgetVisible: (String, Boolean) -> Unit = { _, _ -> }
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

// v1.26.0: LauncherRow deleted with the LAUNCHER ENTRIES section.
