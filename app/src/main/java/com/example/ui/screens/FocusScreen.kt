package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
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
    val hourglassOn by viewModel.hourglassOn.collectAsState()
    val hourglassLarge by viewModel.hourglassLarge.collectAsState()
    val hourglassShowTime by viewModel.hourglassShowTime.collectAsState()
    val focusClockStyle by viewModel.focusClockStyle.collectAsState()
    val context = LocalContext.current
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
                    hourglassOn = hourglassOn,
                    clockStyle = focusClockStyle,
                    onPause = { viewModel.pauseFocusSession() },
                    onResume = { viewModel.resumeFocusSession() },
                    onStop = { viewModel.stopFocusSession() },
                    onFinished = { viewModel.finishActiveFocus() },
                    onBreak = { minutes -> viewModel.startBreakFocus(minutes) },
                    onEndBreak = { viewModel.endBreakFocus() },
                    onToggleHourglass = {
                        if (hourglassOn) {
                            viewModel.stopHourglass()
                        } else if (
                            Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                            Settings.canDrawOverlays(context)
                        ) {
                            viewModel.startHourglass()
                        } else {
                            // First use only: ask for the over-other-apps
                            // permission. Without it the hourglass above
                            // still runs inside Focus, and the timer too.
                            try {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:" + context.packageName)
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    "Allow \"Display over other apps\", then tap Show clock again",
                                    Toast.LENGTH_LONG
                                ).show()
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context,
                                    "Permission screen could not open — clock stays in Focus",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Focus clock settings (v1.42.0 hourglass; v1.43.0 style
            // choice): face + size + time label.
            Text(
                text = "FOCUS CLOCK",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Style", fontSize = 13.sp, modifier = Modifier.weight(1f))
                listOf(
                    "hourglass" to "⏳ Hourglass",
                    "digital" to "Digital",
                    "analog" to "Analog"
                ).forEach { (value, label) ->
                    if (focusClockStyle == value) {
                        Button(onClick = {}) { Text(label, fontSize = 12.sp) }
                    } else {
                        OutlinedButton(onClick = { viewModel.setFocusClockStyle(value) }) {
                            Text(label, fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Size", fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (hourglassLarge) {
                    OutlinedButton(onClick = { viewModel.setHourglassLarge(false) }) {
                        Text("Small")
                    }
                    Button(onClick = {}) { Text("Large") }
                } else {
                    Button(onClick = {}) { Text("Small") }
                    OutlinedButton(onClick = { viewModel.setHourglassLarge(true) }) {
                        Text("Large")
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Show time left under the clock",
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = hourglassShowTime,
                    onCheckedChange = { viewModel.setHourglassShowTime(it) },
                    modifier = Modifier.testTag("hourglass_show_time_switch")
                )
            }
            Text(
                text = "Start a session, then tap Show clock to float it over " +
                    "other apps. Drag it anywhere, tap it to come back here " +
                    "(double-tap spins the hourglass). The notification can hide " +
                    "it to save battery — the timer keeps running. Changing the " +
                    "style never disturbs a running session.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(20.dp))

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
    hourglassOn: Boolean,
    clockStyle: String,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onFinished: () -> Unit,
    onBreak: (Int) -> Unit,
    onEndBreak: () -> Unit,
    onToggleHourglass: () -> Unit
) {
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    // ~11 fps while this card is on screen: the in-app hourglass sand and
    // the countdown stay in step, and finishing/break-end is noticed even
    // when the floating hourglass is off. The timer itself is persisted,
    // so leaving this screen loses nothing.
    LaunchedEffect(session) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMillis = now
            when {
                session.isBreak && now >= session.breakEndsAtMillis -> {
                    onEndBreak()
                    break
                }
                session.isRunning && now >= session.endsAtMillis -> {
                    onFinished()
                    break
                }
            }
            delay(90L)
        }
    }

    val onBreak = session.isBreak
    val paused = session.isPaused
    val remainingMillis = if (onBreak) session.breakRemainingMillis(nowMillis)
    else session.focusRemainingMillis(nowMillis)
    val totalSeconds = (remainingMillis + 999L) / 1000L
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val label = "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    val fraction = if (onBreak) {
        val total = session.breakTotalMinutes * 60_000L
        if (total <= 0L) 0f else (remainingMillis.toFloat() / total).coerceIn(0f, 1f)
    } else {
        val total = session.totalMinutes * 60_000L
        if (total <= 0L) 0f else (remainingMillis.toFloat() / total).coerceIn(0f, 1f)
    }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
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
                        color = if (onBreak) Color(0xFF0D9488)
                        else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = when {
                            onBreak -> "Break — focus resumes when the sand runs out"
                            paused -> "Paused — ${session.totalMinutes} min session"
                            else -> "${session.totalMinutes} min session in progress"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                // The in-app clock preview: always here, permission or
                // not. Digital needs no preview — the big digits on the
                // left already are the digital face.
                when (clockStyle) {
                    "analog" -> AnalogCanvas(
                        fraction = fraction,
                        onBreak = onBreak,
                        paused = paused,
                        modifier = Modifier.size(72.dp)
                    )
                    "digital" -> Spacer(modifier = Modifier.width(4.dp))
                    else -> HourglassCanvas(
                        fraction = fraction,
                        onBreak = onBreak,
                        paused = paused,
                        modifier = Modifier.size(width = 48.dp, height = 72.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onBreak) {
                    Button(
                        onClick = onEndBreak,
                        modifier = Modifier.testTag("focus_resume_break_btn")
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("Resume focus")
                    }
                } else {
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
                }
                Button(
                    onClick = onStop,
                    modifier = Modifier.testTag("focus_stop_btn")
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("Stop")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onBreak(5) },
                    modifier = Modifier.testTag("focus_short_break_btn")
                ) { Text("Short break 5m") }
                OutlinedButton(
                    onClick = { onBreak(10) },
                    modifier = Modifier.testTag("focus_long_break_btn")
                ) { Text("Long break 10m") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onToggleHourglass,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("focus_hourglass_btn")
            ) {
                Text(if (hourglassOn) "Clock is floating — tap to turn off"
                else "Show clock over other apps")
            }
        }
    }
}

/**
 * The hourglass inside Focus (v1.42.0) — same sand rules as the floating
 * one: top chamber drains with the time left, amber for focus, teal for a
 * break, grey while paused.
 */
@Composable
private fun HourglassCanvas(
    fraction: Float,
    onBreak: Boolean,
    paused: Boolean,
    modifier: Modifier = Modifier
) {
    val sand = when {
        onBreak -> Color(0xFF2DD4BF)
        paused -> Color(0xFFA0A0AA)
        else -> Color(0xFFF5B041)
    }
    val glass = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    val cap = Color(0xFF785428)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = w * 0.08f
        val left = pad
        val right = w - pad
        val cx = w / 2f
        val capH = h * 0.07f
        val chamberTop = h * 0.06f + capH
        val chamberBottom = h * 0.94f - capH
        val neckY = h * 0.50f
        val neckHalf = w * 0.045f

        // The glass outline: two triangles meeting at the neck. All sand
        // is clipped to it (v1.43.0) so it can never spill outside.
        val glassPath = Path().apply {
            moveTo(left, chamberTop)
            lineTo(right, chamberTop)
            lineTo(cx + neckHalf, neckY)
            lineTo(right, chamberBottom)
            lineTo(left, chamberBottom)
            lineTo(cx - neckHalf, neckY)
            close()
        }
        val halfW = (right - left) / 2f
        clipPath(glassPath) {
            val topSandH = (neckY - chamberTop) * fraction
            if (topSandH > 1f) {
                val sandTopY = neckY - topSandH
                val half = neckHalf + (halfW - neckHalf) * fraction
                drawPath(
                    Path().apply {
                        moveTo(cx - half, sandTopY)
                        lineTo(cx + half, sandTopY)
                        lineTo(cx + neckHalf, neckY)
                        lineTo(cx - neckHalf, neckY)
                        close()
                    },
                    color = sand
                )
            }
            val bottomSandH = (chamberBottom - neckY) * (1f - fraction)
            if (bottomSandH > 1f) {
                val pileTopY = chamberBottom - bottomSandH
                // Pile width follows the bulb width at the pile's height.
                val half = neckHalf + (halfW - neckHalf) * fraction
                drawPath(
                    Path().apply {
                        moveTo(left, chamberBottom)
                        lineTo(right, chamberBottom)
                        lineTo(cx + half, pileTopY)
                        quadraticBezierTo(cx, pileTopY - bottomSandH * 0.25f, cx - half, pileTopY)
                        close()
                    },
                    color = sand
                )
            }
            if (!paused && fraction > 0.001f) {
                val bottomSandH = (chamberBottom - neckY) * (1f - fraction)
                drawLine(
                    color = sand,
                    start = Offset(cx, neckY),
                    end = Offset(cx, chamberBottom - bottomSandH * 1.25f),
                    strokeWidth = 2.5f
                )
            }
        }
        drawRoundRect(
            color = cap,
            topLeft = Offset(left, h * 0.06f),
            size = androidx.compose.ui.geometry.Size(right - left, capH)
        )
        drawRoundRect(
            color = cap,
            topLeft = Offset(left, h * 0.94f - capH),
            size = androidx.compose.ui.geometry.Size(right - left, capH)
        )
        drawPath(glassPath, color = glass, style = Stroke(width = 3f))
    }
}

/**
 * The analog face inside Focus (v1.43.0) — same rules as the floating
 * one: one full turn of the hand is the whole session (or break).
 */
@Composable
private fun AnalogCanvas(
    fraction: Float,
    onBreak: Boolean,
    paused: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = when {
        onBreak -> Color(0xFF2DD4BF)
        paused -> Color(0xFFA0A0AA)
        else -> Color(0xFFF5B041)
    }
    val tick = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = minOf(size.width, size.height) / 2f - 3f
        if (radius <= 4f) return@Canvas
        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val inner = radius * if (i % 3 == 0) 0.78f else 0.86f
            drawLine(
                color = tick,
                start = Offset(
                    cx + (inner * kotlin.math.cos(angle)).toFloat(),
                    cy + (inner * kotlin.math.sin(angle)).toFloat()
                ),
                end = Offset(
                    cx + (radius * 0.94f * kotlin.math.cos(angle)).toFloat(),
                    cy + (radius * 0.94f * kotlin.math.sin(angle)).toFloat()
                ),
                strokeWidth = 1.6f
            )
        }
        val elapsed = 1f - fraction
        drawArc(
            color = accent,
            startAngle = -90f,
            sweepAngle = elapsed * 360f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(width = radius * 0.10f)
        )
        drawArc(
            color = tick.copy(alpha = 0.25f),
            startAngle = -90f + elapsed * 360f,
            sweepAngle = fraction * 360f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = Stroke(width = radius * 0.10f)
        )
        val handAngle = Math.toRadians((-90f + elapsed * 360f).toDouble())
        drawLine(
            color = accent,
            start = Offset(cx, cy),
            end = Offset(
                cx + (radius * 0.76f * kotlin.math.cos(handAngle)).toFloat(),
                cy + (radius * 0.76f * kotlin.math.sin(handAngle)).toFloat()
            ),
            strokeWidth = maxOf(2.5f, radius * 0.09f)
        )
        drawCircle(color = accent, radius = maxOf(2.5f, radius * 0.10f), center = Offset(cx, cy))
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
