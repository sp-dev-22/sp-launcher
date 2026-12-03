package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiAttachment
import com.example.data.model.AiChatSession
import com.example.data.model.AiContentBlock
import com.example.data.model.AiContentType
import com.example.data.model.AiMessage
import com.example.data.repository.AiClient
import com.example.ui.LauncherViewModel
import com.example.util.AiData
import com.example.util.AiPrompts
import com.example.util.DateText

/** Four openers for an empty chat — each one shows what the AI can actually do. */
private val STARTERS = listOf(
    "Aaj ka study plan banao",
    "RRB exam ka alert banao — 15 March 2027",
    "Ek motivation alert banao",
    "GK ke 5 flashcards banao",
    "Maths par 25 min ka focus session shuru karo"
)

private val MODEL_PRESETS = listOf(
    "gemini-2.5-flash",
    "gemini-2.5-pro",
    "gemini-2.0-flash"
)

/**
 * The AI chat (v1.22.0). Many sessions, each with its own model and its own
 * auto-share choices; files can be attached to a turn; the AI's memory lives
 * on the AI Memory screen. Every turn goes to Gemini with the user's own key;
 * the reply is stored locally, and anything it asked for is already applied by
 * the ViewModel before the bubble is drawn.
 */
@Composable
fun AiChatScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val sessions by viewModel.aiSessions.collectAsState()
    val activeSessionId by viewModel.activeAiSessionId.collectAsState()
    val messages by viewModel.activeAiMessages.collectAsState()
    val sending by viewModel.aiSending.collectAsState()
    val error by viewModel.aiError.collectAsState()
    val enabled by viewModel.aiEnabled.collectAsState()
    val apiKey by viewModel.aiApiKey.collectAsState()
    val globalModel by viewModel.aiModel.collectAsState()
    // v1.25.0: the notes / quiz / flashcards / test blocks the AI made.
    val aiContents by viewModel.aiContents.collectAsState()

    LaunchedEffect(Unit) { viewModel.ensureAiSession() }

    val session = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()
    val modelName = session?.model?.ifBlank { globalModel } ?: globalModel

    var input by remember { mutableStateOf("") }
    val attachments = remember { mutableStateListOf<AiAttachment>() }
    var showSessions by remember { mutableStateOf(false) }
    var showNewSession by remember { mutableStateOf(false) }
    var showSessionSettings by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val attachLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
            }
        }.getOrNull() ?: "file.txt"
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull().orEmpty()
        if (text.isBlank()) return@rememberLauncherForActivityResult
        attachments.add(
            AiAttachment(
                name = name,
                text = text.take(AiAttachment.MAX_ATTACHMENT_CHARS)
            )
        )
    }

    LaunchedEffect(messages.size, sending) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    val ready = enabled && apiKey.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_chat_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ai_chat_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session?.title ?: "AI Chat",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "$modelName • ${sessions.size} chat",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                )
            }
            IconButton(
                onClick = { showSessions = true },
                modifier = Modifier.testTag("ai_chat_sessions_btn")
            ) {
                Icon(Icons.Default.List, contentDescription = "All chats")
            }
            IconButton(
                onClick = { showNewSession = true },
                modifier = Modifier.testTag("ai_chat_new_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = "New chat")
            }
            IconButton(
                onClick = { showSessionSettings = true },
                modifier = Modifier.testTag("ai_chat_session_settings_btn")
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Chat settings")
            }
            IconButton(
                onClick = { viewModel.clearAiChat() },
                modifier = Modifier.testTag("ai_chat_clear_btn")
            ) {
                Icon(
                    Icons.Default.DeleteSweep,
                    contentDescription = "Clear this chat",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        }

        if (!ready) {
            SetupNotice(onOpenSettings = onOpenSettings)
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            state = listState,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 14.dp, end = 14.dp, top = 6.dp, bottom = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Column {
                        Text(
                            text = "Kuch bhi poocho — ya seedha bolo kya banana hai:",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        STARTERS.forEach { starter ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .clickable { input = starter }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(text = starter, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { message ->
                MessageBubble(
                    message = message,
                    contents = aiContents.filter { it.id in message.contentIds },
                    onOpenContent = { id -> viewModel.openAiContent(id) }
                )
            }

            if (sending) {
                item {
                    Row(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Soch raha hoon…",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            error?.let { message ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = message,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                            TextButton(
                                onClick = { viewModel.clearAiError() },
                                modifier = Modifier.align(Alignment.End)
                            ) { Text("Dismiss", fontSize = 12.sp) }
                        }
                    }
                }
            }
        }

        // Attached files, waiting to be sent with the next turn.
        if (attachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                attachments.forEach { attachment ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "📎 ${attachment.name}", fontSize = 11.sp)
                        IconButton(
                            onClick = { attachments.remove(attachment) },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            IconButton(
                onClick = {
                    attachLauncher.launch(
                        arrayOf("text/*", "application/json", "text/markdown", "text/csv")
                    )
                },
                enabled = ready && !sending,
                modifier = Modifier.testTag("ai_chat_attach_btn")
            ) {
                Icon(
                    Icons.Default.AttachFile,
                    contentDescription = "Attach a text file",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Poocho ya likho…", fontSize = 13.sp) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input"),
                maxLines = 4
            )
            IconButton(
                onClick = {
                    val text = input
                    val files = attachments.toList()
                    input = ""
                    attachments.clear()
                    viewModel.sendAiMessage(text, files)
                },
                enabled = ready && !sending && (input.isNotBlank() || attachments.isNotEmpty()),
                modifier = Modifier.testTag("ai_chat_send_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = if (ready && !sending && (input.isNotBlank() || attachments.isNotEmpty()))
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.35f)
                )
            }
        }
    }

    if (showSessions) {
        SessionsDialog(
            sessions = sessions,
            activeId = session?.id,
            onSelect = { id ->
                viewModel.setActiveAiSession(id)
                showSessions = false
            },
            onDelete = { id -> viewModel.deleteAiSession(id) },
            onNew = {
                showSessions = false
                showNewSession = true
            },
            onDismiss = { showSessions = false }
        )
    }

    if (showNewSession) {
        NewSessionDialog(
            globalModel = globalModel,
            onCreate = { title, model ->
                viewModel.createAiSession(title, model)
                showNewSession = false
            },
            onDismiss = { showNewSession = false }
        )
    }

    if (showSessionSettings && session != null) {
        SessionSettingsDialog(
            session = session,
            onRename = { title -> viewModel.renameAiSession(session.id, title) },
            onModel = { model -> viewModel.setAiSessionModel(session.id, model) },
            onShare = { type, on -> viewModel.setAiSessionShare(session.id, type, on) },
            onDelete = {
                viewModel.deleteAiSession(session.id)
                showSessionSettings = false
            },
            onDismiss = { showSessionSettings = false }
        )
    }
}

@Composable
private fun SetupNotice(onOpenSettings: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "AI setup baaki hai",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Gemini API key daalo aur AI on karo. Key sirf is phone me rehti hai.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("ai_chat_open_settings")
            ) { Text("AI setup kholo", fontSize = 13.sp) }
        }
    }
}

@Composable
private fun MessageBubble(
    message: AiMessage,
    contents: List<AiContentBlock> = emptyList(),
    onOpenContent: (String) -> Unit = {}
) {
    val isUser = message.fromUser
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            Text(
                text = message.text,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            // v1.25.0: the notes / quiz / flashcards / test the AI made in
            // this turn — each one a widget card with an Open button.
            contents.forEach { block ->
                Spacer(modifier = Modifier.height(8.dp))
                AiContentCard(block, onOpen = { onOpenContent(block.id) })
            }
            if (message.attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                message.attachments.forEach { attachment ->
                    Text(
                        text = "📎 ${attachment.name}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
            }
            message.actionsNote?.let { note ->
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = note,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = DateText.stamp(message.atMillis),
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
        }
    }
}

/**
 * One AI-made content block inside the chat (v1.25.0): its type, title and
 * item count, with an Open button that runs it on its own full screen.
 */
@Composable
private fun AiContentCard(block: AiContentBlock, onOpen: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_content_card_${block.type}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AiContentType.label(block.type),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = block.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${block.items.size} items" +
                        if (block.type == AiContentType.TEST && block.durationMinutes > 0)
                            " · ${block.durationMinutes} min" else "",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            TextButton(onClick = onOpen) { Text("Open", fontSize = 13.sp) }
        }
    }
}

@Composable
private fun SessionsDialog(
    sessions: List<AiChatSession>,
    activeId: String?,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onNew: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("AI Chats", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                if (sessions.isEmpty()) {
                    Text("Abhi koi chat nahi hai.", fontSize = 13.sp)
                } else {
                    sessions.forEach { session ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(session.id) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    fontSize = 14.sp,
                                    fontWeight = if (session.id == activeId) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    text = session.model.ifBlank { AiClient.DEFAULT_MODEL },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                                )
                            }
                            if (sessions.size > 1) {
                                IconButton(onClick = { onDelete(session.id) }) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = "Delete chat")
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = onNew) { Text("Nayi chat banao") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Band karo") }
        }
    )
}

@Composable
private fun NewSessionDialog(
    globalModel: String,
    onCreate: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(globalModel) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nayi chat", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Chat ka naam") },
                    placeholder = { Text("Jaise: RRB Maths") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("Model (is chat ke liye)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MODEL_PRESETS.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .clickable { model = preset }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(text = preset, fontSize = 10.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Model baad me bhi chat settings se badla ja sakta hai.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(title, model) }) { Text("Banao") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SessionSettingsDialog(
    session: AiChatSession,
    onRename: (String) -> Unit,
    onModel: (String) -> Unit,
    onShare: (String, Boolean) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(session.title) }
    var model by remember { mutableStateOf(session.model) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chat settings", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        onRename(it)
                    },
                    label = { Text("Chat ka naam") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = model,
                    onValueChange = {
                        model = it
                        onModel(it)
                    },
                    label = { Text("Model") },
                    placeholder = { Text(AiClient.DEFAULT_MODEL) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "AI ko khud se kya bheja jaye",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Jo on hai, wo har message ke saath Gemini ko jayega. Baaki data AI sirf tab dekhega jab wo khud maangega.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                AiData.TYPES.filter { it != "today" }.forEach { type ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = AiPrompts.shareLabel(type),
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = session.autoShare.isOn(type),
                            onCheckedChange = { onShare(type, it) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = onDelete) {
                    Text("Ye chat delete karo", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
