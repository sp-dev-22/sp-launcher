package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
import com.example.ui.LauncherViewModel
import com.example.ui.components.ProgressBarsCard

/**
 * Progress (v1.23.0): the 7-day Progress Bars as their own screen, opened from
 * Settings > Apps (since v1.23.2). Tapping a row opens the screen behind it.
 */
@Composable
fun ProgressScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit,
    onOpenTasks: () -> Unit = {},
    onOpenAlerts: () -> Unit = {},
    onOpenStudyManager: () -> Unit = {},
    onOpenStudyPopups: () -> Unit = {}
) {
    val weekProgress by viewModel.weekProgress.collectAsState()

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
                onOpenStudyPopups = onOpenStudyPopups
            )
        }
    }
}
