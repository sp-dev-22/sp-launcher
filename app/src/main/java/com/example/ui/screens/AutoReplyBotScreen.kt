package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BotLogEntry
import com.example.data.model.BotMenu
import com.example.data.model.BotMenuSubject
import com.example.data.model.BotProfile
import com.example.ui.LauncherViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Model names offered as one-tap presets. Any other name can be typed in by hand. */
private val BOT_MODEL_PRESETS = listOf(
    "gemini-2.5-flash",
    "gemini-2.5-pro",
    "gemini-2.0-flash"
)

/**
 * Auto-Reply Bot (v1.23.0): two profiles — SMS (Pushpendra's study menu) and
 * WhatsApp (the user's personal auto-reply). Each profile has its own on/off,
 * key/model, prompt, trigger, contacts and paused contacts, plus (SMS only)
 * the study menu, memory and log. Every edit saves immediately; there is no
 * Save button. Both profiles stay OFF until the user turns one on.
 */
@Composable
fun AutoReplyBotScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val profiles by viewModel.botProfiles.collectAsState()
    val menu by viewModel.botMenu.collectAsState()
    val memory by viewModel.botMemory.collectAsState()
    val logs by viewModel.botLogs.collectAsState()
    val globalKey by viewModel.aiApiKey.collectAsState()
    val globalModel by viewModel.aiModel.collectAsState()

    // null = profile list; otherwise the id of the profile being edited.
    var selectedId by remember { mutableStateOf<String?>(null) }
    val shownProfiles = if (profiles.isEmpty()) {
        listOf(BotProfile.smsDefault(), BotProfile.whatsappDefault())
    } else {
        profiles
    }
    val selected = shownProfiles.firstOrNull { it.id == selectedId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("auto_reply_bot_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (selected != null) selectedId = null else onBack()
                },
                modifier = Modifier.testTag("auto_reply_bot_back_btn")
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = selected?.title ?: "Auto-Reply Bot",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (selected == null) {
            BotProfileList(
                profiles = shownProfiles,
                onSelect = { selectedId = it.id }
            )
        } else {
            BotProfileEditor(
                viewModel = viewModel,
                profile = selected,
                menu = menu,
                memory = memory.filter { it.profileId == selected.id },
                logs = logs.filter { it.profileId == selected.id },
                globalKey = globalKey,
                globalModel = globalModel
            )
        }
    }
}

@Composable
private fun BotProfileList(
    profiles: List<BotProfile>,
    onSelect: (BotProfile) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // Safety note: SMS costs money, and the bot only ever answers chosen contacts.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            )
        ) {
            Text(
                text = "SMS reply me SMS balance lagta hai, phone on aur network chahiye. " +
                    "Bot sirf chune hue contacts ko reply karta hai. Dono profile band (OFF) " +
                    "hain jab tak tum on na karo.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                modifier = Modifier.padding(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        profiles.forEach { profile ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { onSelect(profile) }
                    .testTag(if (profile.id == "sms") "bot_profile_sms" else "bot_profile_whatsapp"),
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
                        Text(profile.title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "${if (profile.enabled) "ON" else "OFF"} · ${triggerLabel(profile.trigger)} · " +
                                "${profile.contacts.size} contact${if (profile.contacts.size == 1) "" else "s"}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    Text("›", fontSize = 20.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

private fun triggerLabel(trigger: String): String = when (trigger) {
    "keyword" -> "Keyword se"
    "first" -> "Pehla message only"
    else -> "Har message"
}

@Composable
private fun BotProfileEditor(
    viewModel: LauncherViewModel,
    profile: BotProfile,
    menu: BotMenu,
    memory: List<com.example.data.model.BotMemoryItem>,
    logs: List<BotLogEntry>,
    globalKey: String,
    globalModel: String
) {
    var showKey by remember { mutableStateOf(false) }
    var newContact by remember { mutableStateOf("") }
    var limitText by remember(profile.id) { mutableStateOf(profile.dailyLimit.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // On / off
        SettingRow(
            title = if (profile.enabled) "Bot ON" else "Bot OFF",
            subtitle = if (profile.enabled) "Chune hue contacts ko reply karega"
            else "Band — kisi ko reply nahi karega"
        ) {
            Switch(
                checked = profile.enabled,
                onCheckedChange = { viewModel.saveBotProfile(profile.copy(enabled = it)) },
                modifier = Modifier.testTag("bot_enable_switch")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // API key — blank means the AI Chat key is used.
        SectionTitle("API key")
        OutlinedTextField(
            value = profile.apiKey,
            onValueChange = { viewModel.saveBotProfile(profile.copy(apiKey = it)) },
            placeholder = { Text("Khali chhodo to AI Chat wali key use hogi") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None
            else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showKey = !showKey }) {
                    Text(if (showKey) "Hide" else "Show", fontSize = 12.sp)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bot_key_field")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (globalKey.isBlank()) {
                "AI Chat wali key abhi set nahi hai — pehle AI Assistant me key dalo, ya yahan alag key likho."
            } else {
                "Khali chhodo to AI Chat wali key use hogi · Model: ${globalModel.ifBlank { "gemini-2.5-flash" }}"
            },
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Model — presets, and the field accepts any name by hand.
        SectionTitle("Model")
        OutlinedTextField(
            value = profile.model,
            onValueChange = { viewModel.saveBotProfile(profile.copy(model = it)) },
            placeholder = { Text(globalModel.ifBlank { "gemini-2.5-flash" }) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bot_model_field")
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BOT_MODEL_PRESETS.forEach { preset ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .clickable { viewModel.saveBotProfile(profile.copy(model = preset)) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(text = preset, fontSize = 11.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // System prompt
        SectionTitle("System prompt")
        OutlinedTextField(
            value = profile.systemPrompt,
            onValueChange = { viewModel.saveBotProfile(profile.copy(systemPrompt = it)) },
            placeholder = { Text("Bot ko kaise jawab dena hai, yahan likho") },
            minLines = 3,
            maxLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bot_prompt_field")
        )

        Spacer(modifier = Modifier.height(14.dp))

        // About the user
        SectionTitle("About user")
        OutlinedTextField(
            value = profile.aboutUser,
            onValueChange = { viewModel.saveBotProfile(profile.copy(aboutUser = it)) },
            placeholder = { Text("Bot ko tumhare baare me kya pata hona chahiye") },
            minLines = 2,
            maxLines = 6,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bot_about_field")
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Trigger: any message / keyword / first message only.
        SectionTitle("Kab reply kare")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                TriggerRow(
                    label = "Har message",
                    sub = "Contact ka har message ka jawab",
                    selected = profile.trigger == "any",
                    testTag = "bot_trigger_any",
                    onClick = { viewModel.saveBotProfile(profile.copy(trigger = "any")) }
                )
                TriggerRow(
                    label = "Keyword se",
                    sub = "Sirf jab message me keyword ho",
                    selected = profile.trigger == "keyword",
                    testTag = "bot_trigger_keyword",
                    onClick = { viewModel.saveBotProfile(profile.copy(trigger = "keyword")) }
                )
                TriggerRow(
                    label = "Pehla message only",
                    sub = "Har contact ko sirf pehli baar jawab",
                    selected = profile.trigger == "first",
                    testTag = "bot_trigger_first",
                    onClick = { viewModel.saveBotProfile(profile.copy(trigger = "first")) }
                )
            }
        }
        if (profile.trigger == "keyword") {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = profile.keyword,
                onValueChange = { viewModel.saveBotProfile(profile.copy(keyword = it)) },
                placeholder = { Text("Keyword, jaise PADHAI") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bot_keyword_field")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Daily limit
        SectionTitle("Daily limit")
        OutlinedTextField(
            value = limitText,
            onValueChange = {
                limitText = it.filter { ch -> ch.isDigit() }
                limitText.toIntOrNull()?.let { limit ->
                    viewModel.saveBotProfile(profile.copy(dailyLimit = limit))
                }
            },
            placeholder = { Text("50") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bot_daily_limit_field")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Ek din me isse zyada reply nahi karega.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Contacts
        SectionTitle("Contacts")
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newContact,
                onValueChange = { newContact = it },
                placeholder = { Text("Number ya WhatsApp naam likho, jaise 9876543210") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bot_contact_field")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val trimmed = newContact.trim()
                    if (trimmed.isNotEmpty() && trimmed !in profile.contacts) {
                        viewModel.saveBotProfile(profile.copy(contacts = profile.contacts + trimmed))
                    }
                    newContact = ""
                },
                modifier = Modifier.testTag("bot_contact_add_btn")
            ) { Text("Add") }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (profile.contacts.isEmpty()) {
            Text(
                text = "Abhi koi contact nahi — bot kisi ko reply nahi karega.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        } else {
            profile.contacts.forEach { contact ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = contact, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            viewModel.saveBotProfile(profile.copy(contacts = profile.contacts - contact))
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove contact")
                        }
                    }
                }
            }
        }

        // Paused contacts — "Bhai se baat" pauses the bot for that contact.
        if (profile.pausedContacts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            SectionTitle("Paused contacts")
            Text(
                text = "In contacts ke liye bot ruka hua hai — tum khud baat kar rahe ho.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            profile.pausedContacts.forEach { phone ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = phone, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.resumeBotContact(profile.id, phone) }) {
                            Text("Resume")
                        }
                    }
                }
            }
        }

        // Study menu (SMS profile only): the subjects and sources the brother sees.
        if (profile.id == "sms") {
            Spacer(modifier = Modifier.height(14.dp))
            SectionTitle("Study menu")
            Text(
                text = "Book/source ke naam yahin badlo — bhai ko menu me yahi dikhega.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            BotMenuEditor(
                menu = menu,
                onSave = { viewModel.saveBotMenu(it) }
            )
        }

        // Memory
        Spacer(modifier = Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Memory")
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = {
                    memory.map { it.phone }.distinct().forEach { phone ->
                        viewModel.clearBotMemory(profile.id, phone)
                    }
                },
                enabled = memory.isNotEmpty(),
                modifier = Modifier.testTag("bot_memory_clear_btn")
            ) { Text("Clear memory", fontSize = 12.sp) }
        }
        if (memory.isEmpty()) {
            Text(
                text = "Abhi koi memory nahi hai.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        } else {
            memory.forEach { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = item.phone, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = item.text, fontSize = 13.sp)
                        }
                        IconButton(onClick = { viewModel.deleteBotMemory(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete memory")
                        }
                    }
                }
            }
        }

        // Log — last 20 entries, newest first.
        Spacer(modifier = Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Log")
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = { viewModel.clearBotLogs(profile.id) },
                enabled = logs.isNotEmpty(),
                modifier = Modifier.testTag("bot_log_clear_btn")
            ) { Text("Clear log", fontSize = 12.sp) }
        }
        val recentLogs = logs.takeLast(20).reversed()
        if (recentLogs.isEmpty()) {
            Text(
                text = "Abhi koi log nahi hai.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        } else {
            recentLogs.forEach { entry ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row {
                            Text(
                                text = logDirectionLabel(entry),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${entry.phone} · ${formatMillis(entry.atMillis)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = entry.text, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

private fun logDirectionLabel(entry: BotLogEntry): String = when (entry.direction.toString().lowercase()) {
    "in" -> "In"
    "out" -> "Out"
    else -> "Info"
}

private fun formatMillis(millis: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(millis))

@Composable
private fun TriggerRow(
    label: String,
    sub: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                sub,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        }
    }
}

@Composable
private fun BotMenuEditor(
    menu: BotMenu,
    onSave: (BotMenu) -> Unit
) {
    var newSubject by remember { mutableStateOf("") }

    Column(modifier = Modifier.testTag("bot_menu_editor")) {
        menu.subjects.forEachIndexed { index, subject ->
            BotMenuSubjectEditor(
                subject = subject,
                onUpdate = { updated ->
                    val subjects = menu.subjects.toMutableList()
                    subjects[index] = updated
                    onSave(menu.copy(subjects = subjects))
                },
                onDelete = {
                    val subjects = menu.subjects.toMutableList()
                    subjects.removeAt(index)
                    onSave(menu.copy(subjects = subjects))
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newSubject,
                onValueChange = { newSubject = it },
                placeholder = { Text("Naya subject, jaise Hindi") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val trimmed = newSubject.trim()
                    if (trimmed.isNotEmpty()) {
                        onSave(
                            menu.copy(
                                subjects = menu.subjects +
                                    BotMenuSubject(name = trimmed, sources = emptyList())
                            )
                        )
                    }
                    newSubject = ""
                }
            ) { Text("Add") }
        }
    }
}

@Composable
private fun BotMenuSubjectEditor(
    subject: BotMenuSubject,
    onUpdate: (BotMenuSubject) -> Unit,
    onDelete: () -> Unit
) {
    var newSource by remember(subject.name) { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = subject.name,
                    onValueChange = { onUpdate(subject.copy(name = it)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete subject")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                subject.sources.forEach { source ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .clickable {
                                onUpdate(subject.copy(sources = subject.sources - source))
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(text = "$source ×", fontSize = 11.sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newSource,
                    onValueChange = { newSource = it },
                    placeholder = { Text("Source/book ka naam") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        val trimmed = newSource.trim()
                        if (trimmed.isNotEmpty() && trimmed !in subject.sources) {
                            onUpdate(subject.copy(sources = subject.sources + trimmed))
                        }
                        newSource = ""
                    }
                ) { Text("Add") }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
    )
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            content()
        }
    }
}
