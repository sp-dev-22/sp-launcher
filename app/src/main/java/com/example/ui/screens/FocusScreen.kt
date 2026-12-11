package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.example.ui.components.scrollablePopupContent
import com.example.data.model.ActiveFocusSession
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSession
import com.example.data.model.StudyClassRef
import com.example.data.model.allClassRefs
import com.example.ui.LauncherViewModel
import com.example.util.DateText
import kotlinx.coroutines.delay

/**
 * Focus (v1.25.0): timed study sessions, from anywhere.
 *
 * - A preset (15 / 25 / 45 / 60 min by default, plus the user's own).
 * - A new study task: subject + topic typed here, the task is created in
 *   Study Manager inline and the session links to it.
 * - Any Study Manager task: pick a pending class and focus on it.
 * - The AI chat: when the AI starts a session it first creates a dummy
 *   Study Manager entry (course "AI Focus") and links the session to it.
 *
 * The live timer pauses, resumes and stops; finishing (or stopping) records
 * the session and adds the minutes to the linked Study Manager entry, so
 * Progress shows them per day and per subject/topic.
 */
@Composable
fun FocusScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit,
    onOpenProgress: () -> Unit = {}
) {
    val presets by viewModel.focusPresets.collectAsState()
    val sessions by viewModel.focusSessions.collectAsState()
    val active by viewModel.activeFocus.collectAsState()
    val courses by viewModel.studyCourses.collectAsState()

    var showAddPreset by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<FocusPreset?>(null) }
    var showPickTask by remember { mutableStateOf(false) }
    var showNewTask by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("focus_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("focus_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Focus",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onOpenProgress) { Text("Progress") }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // The live timer, when a session is running.
            active?.let { session ->
                ActiveFocusCard(
                    session = session,
                    onPause = { viewModel.pauseFocusSession() },
                    onResume = { viewModel.resumeFocusSession() },
                    onStop = { viewModel.stopFocusSession() },
                    onFinished = { viewModel.finishActiveFocus() }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            Text(
                text = "PRESETS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(8.dp))

            presets.forEach { preset ->
                PresetRow(
                    preset = preset,
                    enabled = active == null,
                    onStart = { viewModel.startFocusFromPreset(preset) },
                    onEdit = { editingPreset = preset },
                    onDelete = { viewModel.deleteFocusPreset(preset.id) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            TextButton(
                onClick = { showAddPreset = true },
                enabled = active == null,
                modifier = Modifier.testTag("focus_add_preset_btn")
            ) { Text("Create a new preset") }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "FOCUS ON A STUDY TASK",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showPickTask = true },
                    enabled = active == null,
                    modifier = Modifier.testTag("focus_pick_task_btn")
                ) { Text("Choose from Study Manager") }
                Button(
                    onClick = { showNewTask = true },
                    enabled = active == null,
                    modifier = Modifier.testTag("focus_new_task_btn")
                ) { Text("New study task") }
            }
            if (active != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Stop the running session first, then start a new one.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "PREVIOUS SESSIONS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (sessions.isEmpty()) {
                Text(
                    text = "No focus session yet. Start one from a preset.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            } else {
                sessions.takeLast(20).reversed().forEach { session ->
                    SessionRow(session, onDelete = { viewModel.deleteFocusSession(session.id) })
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showAddPreset || editingPreset != null) {
        PresetDialog(
            preset = editingPreset,
            onSave = { name, minutes, subject, topic ->
                if (editingPreset != null) {
                    viewModel.updateFocusPreset(
                        editingPreset!!.copy(
                            name = name,
                            durationMinutes = minutes,
                            subject = subject,
                            topic = topic
                        )
                    )
                } else {
                    viewModel.addFocusPreset(
                        FocusPreset(
                            name = name,
                            durationMinutes = minutes,
                            subject = subject,
                            topic = topic
                        )
                    )
                }
                showAddPreset = false
                editingPreset = null
            },
            onDismiss = { showAddPreset = false; editingPreset = null }
        )
    }

    if (showPickTask) {
        PickStudyTaskDialog(
            refs = courses.flatMap { it.allClassRefs() }.filter { !it.clazz.isCompleted },
            onPick = { ref, minutes ->
                viewModel.startFocusFromStudyClass(ref, minutes)
                showPickTask = false
            },
            onDismiss = { showPickTask = false }
        )
    }

    if (showNewTask) {
        NewStudyTaskDialog(
            onStart = { subject, topic, minutes ->
                viewModel.startFocusFromNewTask(subject, topic, minutes)
                showNewTask = false
            },
            onDismiss = { showNewTask = false }
        )
    }
}

@Composable
private fun ActiveFocusCard(
    session: ActiveFocusSession,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onFinished: () -> Unit
) {
    var remainingMillis by remember { mutableStateOf(0L) }
    val paused = session.isPaused

    // Ticks once a second while running; finishing is the ViewModel's job.
    LaunchedEffect(session.endsAtMillis, paused) {
        while (true) {
            val left = if (paused) {
                session.pausedRemainingMillis ?: 0L
            } else {
                session.endsAtMillis - System.currentTimeMillis()
            }
            remainingMillis = left.coerceAtLeast(0L)
            if (left <= 0L && !paused) {
                onFinished()
                break
            }
            delay(1000L)
        }
    }

    val totalSeconds = remainingMillis / 1000L
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val label = "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("focus_active_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (session.topic.isNotBlank()) session.topic else "Focus session",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            if (session.subject.isNotBlank()) {
                Text(
                    text = session.subject,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (paused) "Paused — ${session.totalMinutes} min session"
                else "${session.totalMinutes} min session in progress",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { if (paused) onResume() else onPause() },
                    modifier = Modifier.testTag("focus_pause_btn")
                ) {
                    Icon(
                        if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    Text(if (paused) "Resume" else "Pause")
                }
                Button(
                    onClick = onStop,
                    modifier = Modifier.testTag("focus_stop_btn")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("Stop")
                }
            }
        }
    }
}

@Composable
private fun PresetRow(
    preset: FocusPreset,
    enabled: Boolean,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onStart() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = preset.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                val where = listOf(preset.subject, preset.topic)
                    .filter { it.isNotBlank() }.joinToString(" · ")
                Text(
                    text = "${preset.durationMinutes} min" + if (where.isNotBlank()) " · $where" else "",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "Edit preset")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete preset")
            }
        }
    }
}

@Composable
private fun SessionRow(session: FocusSession, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (session.topic.isNotBlank()) session.topic else "Focus session",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                val where = session.subject.ifBlank { "" }
                Text(
                    text = "${session.durationMinutes} min" +
                        (if (where.isNotBlank()) " · $where" else "") +
                        (if (session.completed) " · completed" else " · stopped midway") +
                        " · ${DateText.stamp(session.startedAtMillis)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete session")
            }
        }
    }
}

@Composable
private fun PresetDialog(
    preset: FocusPreset?,
    onSave: (String, Int, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(preset?.name ?: "") }
    var minutes by remember { mutableStateOf((preset?.durationMinutes ?: 25).toString()) }
    var subject by remember { mutableStateOf(preset?.subject ?: "") }
    var topic by remember { mutableStateOf(preset?.topic ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (preset == null) "New preset" else "Edit preset", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.scrollablePopupContent()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    placeholder = { Text("e.g. Maths Focus") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val mins = minutes.toIntOrNull()?.coerceIn(1, 480) ?: 25
                    if (name.isNotBlank()) onSave(name.trim(), mins, subject.trim(), topic.trim())
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PickStudyTaskDialog(
    refs: List<StudyClassRef>,
    onPick: (StudyClassRef, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var minutes by remember { mutableStateOf("25") }
    var query by remember { mutableStateOf("") }
    val shown = refs.filter {
        query.isBlank() || it.pathLabel.contains(query, ignoreCase = true)
    }.take(30)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a study task", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.scrollablePopupContent()) {
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search (subject / topic)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (shown.isEmpty()) {
                    Text(
                        text = "There are no pending study tasks.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        shown.forEach { ref ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onPick(ref, minutes.toIntOrNull()?.coerceIn(1, 480) ?: 25)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = ref.pathLabel, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun NewStudyTaskDialog(
    onStart: (String, String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var subject by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("25") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New study task + focus", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.scrollablePopupContent()) {
                Text(
                    text = "This task will also be created in Study Manager (course \"Focus\"), and the session minutes will be added to it.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    placeholder = { Text("e.g. Maths") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topic") },
                    placeholder = { Text("e.g. Algebra") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Minutes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (subject.isNotBlank() || topic.isNotBlank()) {
                        onStart(
                            subject.trim().ifBlank { "General" },
                            topic.trim().ifBlank { subject.trim().ifBlank { "General" } },
                            minutes.toIntOrNull()?.coerceIn(1, 480) ?: 25
                        )
                    }
                }
            ) { Text("Start") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
