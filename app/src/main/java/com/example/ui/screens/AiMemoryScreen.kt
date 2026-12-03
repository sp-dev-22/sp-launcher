package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BotMemoryItem
import com.example.ui.LauncherViewModel

/**
 * AI Memory (v1.22.0): what the AI remembers about the user. Every line here
 * goes into the system prompt of every chat, so the AI knows it without being
 * told twice — and the user can see, edit or delete any of it, any time.
 * Nothing is written here by the AI itself; only the user writes memory.
 *
 * v1.31.0: ONE store — this screen shows the shared bot memory (the
 * unified bot's global lines), so what AI Chats remembers, the Auto Reply
 * bot remembers too, and vice versa. The old separate ai_memory store is
 * gone (migrated once in LauncherPreferences).
 */
@Composable
fun AiMemoryScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val memory by viewModel.aiMemory.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BotMemoryItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_memory_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ai_memory_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "AI Memory",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { adding = true },
                modifier = Modifier.testTag("ai_memory_add_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add memory")
            }
        }

        Text(
            text = "AI ko ye baatein har chat me yaad rahengi. Jo likhna nahi chahte, use hata do — AI use bhool jayega.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        if (memory.isEmpty()) {
            Column(modifier = Modifier.padding(32.dp)) {
                Text(
                    text = "Abhi koi memory nahi hai.\nJaise: \"RRB NTPC ki taiyari kar raha hoon, Maths weak hai.\"",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp
                )
            ) {
                items(memory, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.text,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { editing = item }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = { viewModel.deleteAiMemory(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        MemoryEditorDialog(
            title = "Nayi memory",
            initial = "",
            onSave = { text ->
                viewModel.addAiMemory(text)
                adding = false
            },
            onDismiss = { adding = false }
        )
    }

    editing?.let { item ->
        MemoryEditorDialog(
            title = "Memory badlo",
            initial = item.text,
            onSave = { text ->
                viewModel.updateAiMemory(item.copy(text = text))
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    title: String,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Jaise: subah 6 baje padhta hoon") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Ye line AI ke system prompt me jayegi — har chat me.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text) },
                enabled = text.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
