package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TaskItem
import com.example.util.DailyFocus
import kotlinx.coroutines.delay
import java.util.Calendar

/** The three focus lengths offered on a task, in minutes. */
private val FOCUS_LENGTHS = listOf(15, 25, 45)

/** One short line under today's list — a nudge, never a scolding. */
private val MOTIVATION_LINES = listOf(
    "Chhota step bhi step hai.",
    "Aaj ek kaam, kal aadat.",
    "Shuru karna hi sabse mushkil part hai.",
    "Ek checklist item pure — ek film unlocked.",
    "Dheere chalo, bas rukna nahi."
)

/**
 * Home card for "Aaj ki Checklist" (v1.19.4).
 *
 * The whole idea in one card: pick one to three tasks in the morning, tick them
 * off during the day, and run a short focus timer on the one you are doing right
 * now. Nothing is stored here — every value comes from the ViewModel and every
 * tap goes back to it, so the card and the Tasks screen can never disagree.
 *
 * The countdown is drawn from [focusEndsAtMillis] and the clock, never from a
 * stored counter, so closing the app or letting the phone sleep cannot lose time.
 */
@Composable
fun TodayCard(
    picks: List<TaskItem>,
    streak: Int,
    bestStreak: Int,
    focusTaskId: String?,
    focusEndsAtMillis: Long?,
    onPickTasks: () -> Unit,
    onToggleTask: (String) -> Unit,
    onStartFocus: (String, Int) -> Unit,
    onStopFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val done = picks.count { it.isCompleted }
    var lengthPickerFor by remember { mutableStateOf<String?>(null) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    // One tick a second, and only while a timer is actually running.
    LaunchedEffect(focusEndsAtMillis) {
        val end = focusEndsAtMillis ?: return@LaunchedEffect
        nowMillis = System.currentTimeMillis()
        while (System.currentTimeMillis() < end) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val remaining = if (focusEndsAtMillis != null) {
        (focusEndsAtMillis - nowMillis).coerceAtLeast(0L)
    } else {
        0L
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("today_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AAJ KI CHECKLIST",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (streak > 0) {
                        StreakPill(streak)
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    TextButton(
                        onClick = onPickTasks,
                        modifier = Modifier.testTag("today_pick_btn")
                    ) {
                        Text(
                            text = if (picks.isEmpty()) "Chuno" else "Badlo",
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (picks.isEmpty()) {
                Text(
                    text = "Aaj ke liye 1 se 3 checklist items chuno. Chhote wale — jo aaj sach me ho sakein.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                )
                if (bestStreak > 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Best streak: $bestStreak din",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                    )
                }
            } else {
                Text(
                    text = DailyFocus.progressLine(done, picks.size),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))

                picks.forEach { task ->
                    TodayTaskRow(
                        task = task,
                        isFocused = focusTaskId == task.id,
                        remainingMillis = if (focusTaskId == task.id) remaining else 0L,
                        lengthPickerOpen = lengthPickerFor == task.id,
                        onToggle = { onToggleTask(task.id) },
                        onOpenLengths = {
                            lengthPickerFor = if (lengthPickerFor == task.id) null else task.id
                        },
                        onStartFocus = { minutes ->
                            lengthPickerFor = null
                            onStartFocus(task.id, minutes)
                        },
                        onStopFocus = onStopFocus
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (done >= picks.size) {
                        "Aaj ka din pura. Kal phir milte hain."
                    } else {
                        motivationForToday()
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                if (bestStreak > 0) {
                    Text(
                        text = "Best streak: $bestStreak din",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    )
                }
            }
        }
    }
}

/** A gentle "5 din" badge — no fire emoji, no shouting. */
@Composable
private fun StreakPill(streak: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = "$streak din",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun TodayTaskRow(
    task: TaskItem,
    isFocused: Boolean,
    remainingMillis: Long,
    lengthPickerOpen: Boolean,
    onToggle: () -> Unit,
    onOpenLengths: () -> Unit,
    onStartFocus: (Int) -> Unit,
    onStopFocus: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                contentDescription = if (task.isCompleted) "Pure ho gaya" else "Tick karo",
                tint = if (task.isCompleted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                },
                modifier = Modifier
                    .size(22.dp)
                    .clickable { onToggle() }
                    .testTag("today_toggle_${task.id}")
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = task.text,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                color = if (task.isCompleted) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f)
            )

            if (isFocused && remainingMillis > 0L) {
                Text(
                    text = DailyFocus.formatRemaining(remainingMillis),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("today_countdown_${task.id}")
                )
                IconButton(
                    onClick = onStopFocus,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("today_focus_stop_${task.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Focus roko",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else if (isFocused) {
                // The session ran out: the alarm has already said so; let the user clear it.
                Text(
                    text = "Focus pura",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = onStopFocus,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Focus band karo",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else if (!task.isCompleted) {
                IconButton(
                    onClick = onOpenLengths,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("today_focus_${task.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Focus timer",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (lengthPickerOpen && !task.isCompleted && !isFocused) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Focus:",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                FOCUS_LENGTHS.forEach { minutes ->
                    TextButton(
                        onClick = { onStartFocus(minutes) },
                        modifier = Modifier.testTag("today_focus_${minutes}_${task.id}")
                    ) {
                        Text(text = "$minutes min", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

/** Rotates through the nudge lines by day, so the card is not the same sentence daily. */
private fun motivationForToday(): String {
    val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    return MOTIVATION_LINES[day % MOTIVATION_LINES.size]
}
