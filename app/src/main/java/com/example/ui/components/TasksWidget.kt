package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home-screen checklist. Tasks are now left/right swipeable (one card per task, with page dots)
 * and completed tasks are pushed to the end automatically.
 */
@Composable
fun TasksWidget(
    tasks: List<TaskItem>,
    isDarkTheme: Boolean,
    onToggleTask: (String) -> Unit,
    onAddTask: (String) -> Unit,
    onManageTasks: () -> Unit,
    // v1.35.0: when an image wallpaper is applied, the card (and the
    // per-task row inside it) goes transparent like the Goals widget
    // (same alpha); otherwise solid.
    hasImageWallpaper: Boolean = false,
    modifier: Modifier = Modifier
) {
    var showQuickAdd by remember { mutableStateOf(false) }
    var newTaskText by remember { mutableStateOf("") }

    // Auto-move completed tasks to the end. sortedBy is stable, so open tasks keep their order.
    val sortedTasks = remember(tasks) { tasks.sortedBy { it.isCompleted } }
    val pendingCount = tasks.count { !it.isCompleted }

    val transparentAlpha = if (isDarkTheme) 0.35f else 0.5f
    val containerColor = if (hasImageWallpaper) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = transparentAlpha)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val taskRowColor = if (hasImageWallpaper) {
        MaterialTheme.colorScheme.surface.copy(alpha = transparentAlpha)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            // Tapping the widget opens the Tasks screen (v1.17.0): the
            // onManageTasks callback was passed in but never used. The inner
            // per-task toggle and the + button keep working — inner clickables
            // consume their taps first, so only taps elsewhere reach this one.
            .clickable { onManageTasks() }
            .testTag("tasks_widget_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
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
                    text = if (tasks.isEmpty()) "TASKS" else "TASKS  ($pendingCount open)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )

                IconButton(
                    onClick = { showQuickAdd = !showQuickAdd },
                    modifier = Modifier.size(28.dp).testTag("quick_add_task_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add item",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(visible = showQuickAdd, enter = fadeIn(), exit = fadeOut()) {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newTaskText,
                            onValueChange = { newTaskText = it },
                            placeholder = { Text("New item...", fontSize = 13.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_task_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (newTaskText.isNotBlank()) {
                                    onAddTask(newTaskText)
                                    newTaskText = ""
                                    showQuickAdd = false
                                }
                            },
                            modifier = Modifier.testTag("submit_new_task_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Submit",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            if (sortedTasks.isEmpty()) {
                Text(
                    text = "No pending items. Tap + to add one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                val pagerState = rememberPagerState(pageCount = { sortedTasks.size })

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tasks_pager")
                ) { page ->
                    val task = sortedTasks[page]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(taskRowColor)
                            .clickable { onToggleTask(task.id) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("task_item_${task.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (task.isCompleted) Icons.Default.CheckCircle else Icons.Outlined.Circle,
                            contentDescription = if (task.isCompleted) "Completed" else "Incomplete",
                            tint = if (task.isCompleted) {
                                Color(0xFF4CAF50)
                            } else {
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                            },
                            modifier = Modifier.size(22.dp)
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                    fontSize = 14.sp
                                ),
                                color = if (task.isCompleted) {
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (task.priority != TaskPriority.NONE || task.dueMillis != null) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (task.priority != TaskPriority.NONE) {
                                        PriorityChip(task.priority)
                                        if (task.dueMillis != null) Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    task.dueMillis?.let { due ->
                                        Text(
                                            text = dueLabel(due, task.isCompleted),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (!task.isCompleted && due < System.currentTimeMillis()) {
                                                Color(0xFFE53935)
                                            } else {
                                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (sortedTasks.size > 1) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(sortedTasks.size) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(if (selected) 6.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.25f)
                                    )
                            )
                        }
                    }
                }

            }
        }
    }
}

private fun dueLabel(dueMillis: Long, isCompleted: Boolean): String {
    val text = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(dueMillis))
    return if (!isCompleted && dueMillis < System.currentTimeMillis()) "Overdue \u00b7 $text" else "Due $text"
}

@Composable
private fun PriorityChip(priority: TaskPriority) {
    val (label, color) = when (priority) {
        TaskPriority.HIGH -> "HIGH" to Color(0xFFE53935)
        TaskPriority.MEDIUM -> "MED" to Color(0xFFF9A825)
        TaskPriority.LOW -> "LOW" to Color(0xFF43A047)
        TaskPriority.NONE -> return
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = label, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color)
    }
}
