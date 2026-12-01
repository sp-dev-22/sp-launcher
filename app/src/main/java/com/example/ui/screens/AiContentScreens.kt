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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.AiContentBlock
import com.example.data.model.AiContentType
import com.example.ui.LauncherViewModel
import kotlinx.coroutines.delay

/**
 * The AI-made content screens (v1.25.0): each block the AI built in a chat —
 * notes, a quiz, flashcards or a test — runs on its own full screen, opened
 * from the widget card inside the chat. Content is stored in
 * [LauncherPreferences], so closing the screen never loses it.
 */
@Composable
fun AiContentScreen(
    block: AiContentBlock,
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    when (block.type) {
        AiContentType.NOTES -> AiNotesScreen(block, onBack, onDelete = { viewModel.deleteAiContent(block.id); onBack() })
        AiContentType.QUIZ -> AiQuizScreen(block, onBack)
        AiContentType.FLASHCARDS -> AiFlashcardsScreen(block, onBack)
        AiContentType.TEST -> AiTestScreen(block, onBack)
        else -> AiNotesScreen(block, onBack, onDelete = { viewModel.deleteAiContent(block.id); onBack() })
    }
}

@Composable
private fun ContentTopBar(title: String, onBack: () -> Unit, onDelete: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.weight(1f)
        )
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
    }
}

@Composable
private fun AiNotesScreen(block: AiContentBlock, onBack: () -> Unit, onDelete: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_notes_screen")
    ) {
        ContentTopBar(block.title, onBack, onDelete)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            block.items.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(text = item.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        if (item.answer.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = item.answer, fontSize = 14.sp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AiQuizScreen(block: AiContentBlock, onBack: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    val items = block.items
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_quiz_screen")
    ) {
        ContentTopBar(block.title, onBack)
        if (items.isEmpty()) {
            Text(
                text = "Is quiz me koi sawaal nahi hai.",
                modifier = Modifier.padding(16.dp),
                fontSize = 14.sp
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            if (finished) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Quiz khatam!",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Score: $score / ${items.size}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { index = 0; selected = -1; score = 0; finished = false }) {
                    Text("Dobara khelo")
                }
            } else {
                val item = items[index]
                Text(
                    text = "Sawaal ${index + 1} / ${items.size}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = item.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(16.dp))
                item.options.forEachIndexed { optionIndex, option ->
                    val isSelected = selected == optionIndex
                    val isCorrect = item.answerIndex == optionIndex
                    val showAnswer = selected >= 0
                    val bg = when {
                        showAnswer && isCorrect -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        showAnswer && isSelected -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = selected < 0) {
                                selected = optionIndex
                                if (isCorrect) score++
                            },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = bg)
                    ) {
                        Text(
                            text = option,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                if (selected >= 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (item.answerIndex < 0) {
                        Text(
                            text = "Sahi jawab is quiz me nahi diya gaya.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    } else if (selected != item.answerIndex) {
                        Text(
                            text = "Sahi jawab: ${item.options.getOrNull(item.answerIndex).orEmpty()}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = "Sahi jawab! ✓",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (index + 1 >= items.size) finished = true
                            else { index++; selected = -1 }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (index + 1 >= items.size) "Result dekho" else "Agla sawaal")
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}

@Composable
private fun AiFlashcardsScreen(block: AiContentBlock, onBack: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }
    val items = block.items
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_flashcards_screen")
    ) {
        ContentTopBar(block.title, onBack)
        if (items.isEmpty()) {
            Text(
                text = "Is deck me koi card nahi hai.",
                modifier = Modifier.padding(16.dp),
                fontSize = 14.sp
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Card ${index + 1} / ${items.size}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            val item = items[index]
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { flipped = !flipped },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (flipped)
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else
                        MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (flipped) "JAWAB" else "SAWAAL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (flipped) item.answer.ifBlank { "(koi jawab nahi)" } else item.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Palatne ke liye tap karo",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { if (index > 0) { index--; flipped = false } },
                    enabled = index > 0
                ) { Text("Pichhla") }
                Button(
                    onClick = { if (index + 1 < items.size) { index++; flipped = false } },
                    enabled = index + 1 < items.size
                ) { Text("Agla") }
            }
        }
        }
    }
}

@Composable
private fun AiTestScreen(block: AiContentBlock, onBack: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var timeUp by remember { mutableStateOf(false) }
    var remainingSecs by remember { mutableIntStateOf(block.durationMinutes * 60) }

    val items = block.items
    val timed = block.durationMinutes > 0

    // The clock: when it hits zero the test ends, answered or not.
    LaunchedEffect(timed, finished) {
        if (!timed || finished) return@LaunchedEffect
        while (remainingSecs > 0) {
            delay(1000L)
            remainingSecs--
        }
        timeUp = true
        finished = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_test_screen")
    ) {
        ContentTopBar(block.title, onBack)
        if (items.isEmpty()) {
            Text(
                text = "Is test me koi sawaal nahi hai.",
                modifier = Modifier.padding(16.dp),
                fontSize = 14.sp
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            if (timed && !finished) {
                val mins = remainingSecs / 60
                val secs = remainingSecs % 60
                Text(
                    text = "Bacha time: ${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (finished) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = if (timeUp) "Time khatam!" else "Test khatam!",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Score: $score / ${items.size}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                val percent = if (items.isNotEmpty()) score * 100 / items.size else 0
                Text(
                    text = when {
                        percent >= 80 -> "Bahut badhiya! 🎉"
                        percent >= 50 -> "Achha hai — thoda aur practice karo."
                        else -> "Notes dobara padho aur phir try karo."
                    },
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = {
                    index = 0; selected = -1; score = 0
                    finished = false; timeUp = false
                    remainingSecs = block.durationMinutes * 60
                }) { Text("Dobara do") }
            } else {
                val item = items[index]
                Text(
                    text = "Sawaal ${index + 1} / ${items.size}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = item.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(16.dp))
                item.options.forEachIndexed { optionIndex, option ->
                    val isSelected = selected == optionIndex
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selected = optionIndex },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected)
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            else
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        )
                    ) {
                        Text(
                            text = option,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (selected == item.answerIndex) score++
                        if (index + 1 >= items.size) finished = true
                        else { index++; selected = -1 }
                    },
                    enabled = selected >= 0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (index + 1 >= items.size) "Submit karo" else "Agla sawaal")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}
