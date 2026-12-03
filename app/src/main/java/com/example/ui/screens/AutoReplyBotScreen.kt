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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AlertItem
import com.example.data.model.BotChannel
import com.example.data.model.BotLogEntry
import com.example.data.model.BotMemoryItem
import com.example.data.model.BotProfile
import com.example.data.repository.BotEngine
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
 * Auto-Reply Bot (v1.29.0): ONE unified bot, no menu.
 *
 * One bot answers on BOTH WhatsApp and Messages — the editor picks its
 * apps with multi-select checkboxes (both on by default), and the engine
 * threads the incoming channel through chunking, the intro and the reply
 * length (SMS 300-char chunks, WhatsApp ~900-char messages). Every edit
 * saves immediately; there is no Save button. The bot stays OFF until the
 * user turns it on.
 *
 * Memory is where the bot's power lives now: the user can add ANYTHING to
 * a bot's memory, and every line goes into that bot's replies. The bot
 * also writes its own short notes about each contact; both kinds can be
 * deleted any time. v1.29.0 smart-save: when "Important cheez suggest
 * karo" is on, the bot spots important things in chat and files them in
 * the Pending section below — NOTHING is saved without the user tapping
 * Save, Save+Alert or Ignore.
 */
@Composable
fun AutoReplyBotScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val profiles by viewModel.botProfiles.collectAsState()
    val memory by viewModel.botMemory.collectAsState()
    val logs by viewModel.botLogs.collectAsState()
    val globalKey by viewModel.aiApiKey.collectAsState()
    val globalModel by viewModel.aiModel.collectAsState()

    // null = bot list; otherwise the id of the bot being edited.
    // v1.29.0: no default bots — an empty list stays empty until the user
    // creates the unified bot (the + button makes it, not a fake default).
    var selectedId by remember { mutableStateOf<String?>(null) }
    val shownProfiles = profiles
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
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            if (selected == null) {
                IconButton(
                    onClick = {
                        // First bot ever = the unified bot (both apps on);
                        // further bots are blank, both apps on by default.
                        val bot = if (profiles.none { it.id == BotProfile.UNIFIED_ID }) {
                            BotProfile.whatsappDefault()
                        } else {
                            BotProfile.newBot()
                        }
                        viewModel.saveBotProfile(bot)
                        selectedId = bot.id
                    },
                    modifier = Modifier.testTag("bot_add_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Naya bot")
                }
            }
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
                memory = memory.filter { it.profileId == selected.id },
                logs = logs.filter { it.profileId == selected.id },
                globalKey = globalKey,
                globalModel = globalModel,
                onDelete = {
                    viewModel.deleteBotProfile(selected.id)
                    selectedId = null
                }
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
        // Safety note: SMS costs money, and a bot only ever answers chosen contacts.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            )
        ) {
            Text(
                text = "Ek hi bot WhatsApp aur Messages dono par jawab deta hai — " +
                    "bot ke andar dono apps on/off kar sakte ho. SMS reply me SMS " +
                    "balance lagta hai. Bot sirf chune hue contacts ko reply karta " +
                    "hai, aur sab bots band (OFF) hain jab tak tum on na karo.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                modifier = Modifier.padding(16.dp)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (profiles.isEmpty()) {
            Text(
                text = "Abhi koi bot nahi hai — upar + dabakar unified bot banao. " +
                    "Wo WhatsApp aur Messages dono par jawab dega.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        profiles.forEach { profile ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { onSelect(profile) }
                    .testTag("bot_profile_${profile.id}"),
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
                            text = "${BotChannel.labels(profile.channels)} · " +
                                "${if (profile.enabled) "ON" else "OFF"} · ${triggerLabel(profile.trigger)} · " +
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
    memory: List<BotMemoryItem>,
    logs: List<BotLogEntry>,
    globalKey: String,
    globalModel: String,
    onDelete: () -> Unit
) {
    var showKey by remember { mutableStateOf(false) }
    var newContact by remember { mutableStateOf("") }
    var newMemory by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // v1.29.0 Pending smart-save: the engine's suggestions for this bot.
    val context = LocalContext.current
    val pendingAll by BotEngine.pendingItems.collectAsState()
    LaunchedEffect(Unit) { BotEngine.refreshPending(context) }
    val pending = pendingAll.filter { it.profileId == profile.id }
    // v1.25.0: editing one memory line (view + add + delete already existed).
    var editingMemory by remember { mutableStateOf<BotMemoryItem?>(null) }
    var editingMemoryText by remember { mutableStateOf("") }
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

        // Bot ka naam — user jo chahe naam de sakta hai.
        SectionTitle("Bot ka naam")
        OutlinedTextField(
            value = profile.title,
            onValueChange = { viewModel.saveBotProfile(profile.copy(title = it)) },
            placeholder = { Text("Jaise: Study Bot") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bot_name_field")
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Ye naam sirf tumhe dikhega — bot khud ko is naam se nahi bulata.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Kin apps par jawab de — dono on kar sakte ho, kam se kam ek on rahega.
        SectionTitle("Kin apps par")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            )
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                BotChannel.OPTIONS.forEach { (channel, label) ->
                    val checked = channel in profile.channels
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = if (checked) {
                                    // Last checked app stays on — a bot with
                                    // no app would answer nobody, silently.
                                    if (profile.channels.size <= 1) profile.channels
                                    else profile.channels - channel
                                } else {
                                    profile.channels + channel
                                }
                                viewModel.saveBotProfile(profile.copy(channels = next))
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("bot_channel_$channel"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { want ->
                                val next = if (want) {
                                    profile.channels + channel
                                } else if (profile.channels.size <= 1) {
                                    profile.channels
                                } else {
                                    profile.channels - channel
                                }
                                viewModel.saveBotProfile(profile.copy(channels = next))
                            }
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (channel == BotChannel.SMS)
                                    "SMS + Google/Samsung Messages"
                                else "WhatsApp notifications se reply",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Dono apps on hain to ek hi bot dono par jawab dega — " +
                "ek message ka jawab sirf ek baar milega.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Important cheez suggest karo — smart-save ka on/off.
        SettingRow(
            title = "Important cheez suggest karo",
            subtitle = if (profile.suggestImportant) {
                "Chat me \"yaad rakhna, kal 10 baje test hai\" jaisi baat dikhe to " +
                    "Pending me suggest karega — save tumhare haan ke bina nahi hoga"
            } else {
                "Band — bot kuch suggest nahi karega, sirf jawab dega"
            }
        ) {
            Switch(
                checked = profile.suggestImportant,
                onCheckedChange = { viewModel.saveBotProfile(profile.copy(suggestImportant = it)) },
                modifier = Modifier.testTag("bot_suggest_important_switch")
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
                    sub = "Sirf jab pehle message me keyword ho",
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

        // Paused contacts — STOP pauses the bot for that contact.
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

        // Memory — the bot's power now lives here, not in a menu. The user
        // can add ANYTHING: it goes into every reply of this bot.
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
        Text(
            text = "Bot ki taakat yahin hai: jo yahan likhoge, bot har jawab me use yaad " +
                "rakhega. Jaise: \"Kal 10 baje test hai\" ya " +
                "\"Somdatt ka exam 15 Dec ko hai\".",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newMemory,
                onValueChange = { newMemory = it },
                placeholder = { Text("Bot ko kya yaad rakhna hai?") },
                minLines = 1,
                maxLines = 4,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bot_memory_field")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val trimmed = newMemory.trim()
                    if (trimmed.isNotEmpty()) {
                        viewModel.addBotMemory(
                            BotMemoryItem(
                                profileId = profile.id,
                                phone = "",
                                text = trimmed,
                                addedByUser = true
                            )
                        )
                    }
                    newMemory = ""
                },
                modifier = Modifier.testTag("bot_memory_add_btn")
            ) { Text("Add") }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (memory.isEmpty()) {
            Text(
                text = "Abhi koi memory nahi hai.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        } else {
            // User-written lines first, then the bot's own notes.
            val userLines = memory.filter { it.addedByUser }
            val autoLines = memory.filter { !it.addedByUser }
            (userLines + autoLines).forEach { item ->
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
                            Text(
                                text = if (item.addedByUser) "Tumne likha"
                                else if (item.phone.isBlank()) "Bot ka note"
                                else item.phone,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(text = item.text, fontSize = 13.sp)
                        }
                        IconButton(onClick = {
                            editingMemory = item
                            editingMemoryText = item.text
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit memory")
                        }
                        IconButton(onClick = { viewModel.deleteBotMemory(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete memory")
                        }
                    }
                }
            }
        }

        // Pending — important cheezein jo bot ne chat me dekhi. NOTHING is
        // saved without approval: Save writes it to memory (as a bot note,
        // so it counts in the bot's 5 auto-note prompt slots), Save+Alert
        // also creates an Alert with the suggested title, Ignore drops it.
        // Items expire after 7 days, max 3 per bot.
        Spacer(modifier = Modifier.height(14.dp))
        SectionTitle("Pending — save karne se pehle poochha jayega")
        Text(
            text = "Bot ko chat me koi important baat dikhi (\"yaad rakhna, kal 10 " +
                "baje test hai\") to wo yahan suggest karega. Tumhare haan ke " +
                "bina kuch save nahi hoga.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (pending.isEmpty()) {
            Text(
                text = "Abhi koi pending suggestion nahi hai.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
        } else {
            pending.forEach { item ->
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
                        Text(
                            text = item.suggestedText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${item.phone.ifBlank { "Bot" }} · ${formatMillis(item.createdAtMillis)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    viewModel.addBotMemory(
                                        BotMemoryItem(
                                            profileId = profile.id,
                                            phone = item.phone,
                                            text = item.suggestedText,
                                            addedByUser = false
                                        )
                                    )
                                    BotEngine.removePending(context, item.id)
                                },
                                modifier = Modifier.testTag("pending_save_${item.id}")
                            ) { Text("Save", fontSize = 13.sp) }
                            Button(
                                onClick = {
                                    viewModel.addBotMemory(
                                        BotMemoryItem(
                                            profileId = profile.id,
                                            phone = item.phone,
                                            text = item.suggestedText,
                                            addedByUser = false
                                        )
                                    )
                                    viewModel.addAlert(
                                        AlertItem(
                                            title = item.suggestedAlertTitle,
                                            content = item.suggestedText
                                        )
                                    )
                                    BotEngine.removePending(context, item.id)
                                },
                                modifier = Modifier.testTag("pending_save_alert_${item.id}")
                            ) { Text("Save+Alert", fontSize = 13.sp) }
                            TextButton(
                                onClick = { BotEngine.removePending(context, item.id) },
                                modifier = Modifier.testTag("pending_ignore_${item.id}")
                            ) { Text("Ignore", fontSize = 13.sp) }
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

        // Delete this bot.
        Spacer(modifier = Modifier.height(20.dp))
        TextButton(
            onClick = { showDeleteConfirm = true },
            modifier = Modifier.testTag("bot_delete_btn")
        ) {
            Text("Is bot ko delete karo", color = MaterialTheme.colorScheme.error)
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Bot delete karein?") },
            text = { Text("\"${profile.title}\" delete ho jayega. Is bot ki memory aur log reh jayenge, lekin bot kisi ko reply nahi karega.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    // v1.25.0: edit one memory line — the change saves immediately and the
    // next reply already uses the new line.
    editingMemory?.let { item ->
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            title = { Text("Memory badlo", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editingMemoryText,
                    onValueChange = { editingMemoryText = it },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = editingMemoryText.trim()
                        if (trimmed.isNotBlank()) {
                            viewModel.updateBotMemory(item.copy(text = trimmed))
                        }
                        editingMemory = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingMemory = null }) { Text("Cancel") }
            }
        )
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
