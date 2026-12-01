package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.LauncherViewModel

/** One Home widget row: its widget key, label, and how it stays in sync. */
private data class WidgetRowDef(
    val key: String,
    val name: String,
    val subtitle: String,
    /** The pre-v1.23.0 visibility toggle this row mirrors, if it has one. */
    val existingVisible: Boolean? = null,
    /** Called alongside setWidgetVisible so the old toggle never disagrees. */
    val onSync: ((Boolean) -> Unit)? = null,
    /** False when the feature has no separate launcher entry (Checklist). */
    val hasLauncherEntry: Boolean = true
)

/**
 * Home Widgets (v1.23.0): every Home widget can be shown or hidden, and
 * switched on as its own launcher entry so it also opens from the app drawer
 * under its own icon. Checklist lives inside Progress, so it has no entry.
 */
@Composable
fun HomeWidgetsScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val widgetVisibility by viewModel.widgetVisibility.collectAsState()
    val launcherAliases by viewModel.launcherAliases.collectAsState()
    val showTasks by viewModel.showTasks.collectAsState()
    val showStudyDue by viewModel.showStudyDue.collectAsState()
    val showAlerts by viewModel.showAlerts.collectAsState()
    val showGoalsWidget by viewModel.showGoalsWidget.collectAsState()

    val rows = listOf(
        WidgetRowDef("progress", "Progress Bars", "7 din ke progress bars"),
        WidgetRowDef("banners", "Banners", "Home par dikhne wale banners"),
        WidgetRowDef("countdowns", "Countdowns", "Exam aur event countdowns"),
        WidgetRowDef(
            key = "tasks",
            name = "Tasks",
            subtitle = "Home par tasks widget",
            existingVisible = showTasks,
            onSync = { viewModel.setShowTasks(it) }
        ),
        WidgetRowDef(
            key = "study",
            name = "Study Tasks",
            subtitle = "Study Manager ke due tasks",
            existingVisible = showStudyDue,
            onSync = { viewModel.setShowStudyDue(it) }
        ),
        WidgetRowDef(
            key = "alerts",
            name = "Alerts",
            subtitle = "Home par alerts widget",
            existingVisible = showAlerts,
            onSync = { viewModel.setShowAlerts(it) }
        ),
        WidgetRowDef(
            key = "checklist",
            name = "Checklist",
            subtitle = "Progress ke andar dikhta hai",
            hasLauncherEntry = false
        ),
        WidgetRowDef("popups", "Study Popups", "Flashcard popup widget"),
        WidgetRowDef(
            key = "goals",
            name = "Goals",
            subtitle = "Home par goals widget",
            existingVisible = showGoalsWidget,
            onSync = { viewModel.setShowGoalsWidget(it) }
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_widgets_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("home_widgets_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Home Widgets",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Har widget ko Home par dikhao ya chhupao. Launcher entry on karne " +
                    "par wo feature app drawer me apne icon se bhi khulega.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
            )

            Spacer(modifier = Modifier.height(14.dp))

            rows.forEach { row ->
                // A missing widget entry means visible; a missing launcher entry
                // means off, except Progress, which starts with its entry on.
                val widgetVisible = widgetVisibility[row.key] ?: row.existingVisible ?: true
                val launcherEnabled = launcherAliases[row.key] ?: (row.key == "progress")

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("widget_row_${row.key}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.name, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = row.subtitle,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Widget",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            Switch(
                                checked = widgetVisible,
                                onCheckedChange = {
                                    viewModel.setWidgetVisible(row.key, it)
                                    row.onSync?.invoke(it)
                                },
                                modifier = Modifier.testTag("widget_switch_${row.key}")
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        if (row.hasLauncherEntry) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Launcher",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                Switch(
                                    checked = launcherEnabled,
                                    onCheckedChange = {
                                        viewModel.setLauncherAliasEnabled(row.key, it)
                                    },
                                    modifier = Modifier.testTag("launcher_switch_${row.key}")
                                )
                            }
                        } else {
                            Text(
                                text = "Progress ke andar",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                modifier = Modifier.width(64.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}
