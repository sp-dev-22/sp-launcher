package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.example.data.model.FocusSession
import com.example.ui.LauncherViewModel
import com.example.ui.components.ProgressBarsCard
import com.example.util.DailyFocus

/**
 * Progress (v1.23.0): the 7-day Progress Bars as their own screen, opened from
 * Settings > Apps (since v1.23.2). Tapping a row opens the screen behind it.
 * v1.25.0: a Focus section below the bars — sessions per day, total focus
 * minutes per day, and a per-subject/topic breakdown for the same 7 days.
 */
@Composable
fun ProgressScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit,
    onOpenTasks: () -> Unit = {},
    onOpenAlerts: () -> Unit = {},
    onOpenStudyManager: () -> Unit = {},
    onOpenStudyPopups: () -> Unit = {},
    onOpenFocus: () -> Unit = {}
) {
    val weekProgress by viewModel.weekProgress.collectAsState()
    val focusSessions by viewModel.focusSessions.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("progress_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("progress_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Progress",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            ProgressBarsCard(
                days = weekProgress,
                onOpenTasks = onOpenTasks,
                onOpenAlerts = onOpenAlerts,
                onOpenStudyManager = onOpenStudyManager,
                onOpenStudyPopups = onOpenStudyPopups,
                onOpenFocus = onOpenFocus
            )
            FocusProgressSection(
                sessions = focusSessions,
                weekProgress = weekProgress,
                onOpenFocus = onOpenFocus
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FocusProgressSection(
    sessions: List<FocusSession>,
    weekProgress: List<com.example.util.ProgressCalc.ProgressDay>,
    onOpenFocus: () -> Unit
) {
    val today = DailyFocus.epochDay(System.currentTimeMillis())
    val weekDays = (today - 3)..(today + 3)
    val weekSessions = sessions.filter { session ->
        val day = DailyFocus.epochDay(session.startedAtMillis)
        day in weekDays
    }
    val totalMinutes = weekSessions.filter { it.completed }.sumOf { it.durationMinutes }
    val bySubject = weekSessions.filter { it.completed }
        .groupBy { if (it.subject.isNotBlank()) it.subject else "General" }
        .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
        .entries.sortedByDescending { it.value }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("progress_focus_section"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "FOCUS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$totalMinutes min · 7 din",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (weekSessions.isEmpty()) {
                Text(
                    text = "Is hafte koi focus session nahi hai. Focus app se shuru karo.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                )
            } else {
                // Sessions + minutes per day, same 7-day shape as the bars above.
                weekProgress.forEach { day ->
                    val daySessions = weekSessions.filter {
                        DailyFocus.epochDay(it.startedAtMillis) == day.epochDay
                    }
                    val done = daySessions.count { it.completed }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (day.offset == 0) "Aaj" else day.label,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$done/${daySessions.size} sessions · ${day.focusMinutes} min",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                        )
                    }
                }
                if (bySubject.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Subject-wise",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                    bySubject.forEach { (subject, minutes) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = subject,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$minutes min",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            androidx.compose.material3.TextButton(onClick = onOpenFocus) {
                Text("Focus app kholo", fontSize = 13.sp)
            }
        }
    }
}
