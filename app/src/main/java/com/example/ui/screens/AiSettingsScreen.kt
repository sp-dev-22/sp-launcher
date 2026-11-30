package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.AiClient
import com.example.ui.LauncherViewModel

/** Model names offered as one-tap presets. Any other name can be typed in by hand. */
private val MODEL_PRESETS = listOf(
    "gemini-2.5-flash",
    "gemini-2.5-pro",
    "gemini-2.0-flash"
)

/**
 * AI setup (v1.21.0): the on/off switch, the user's own Gemini key, the model
 * name (a preset or typed by hand) and the banner-notification toggle.
 * v1.22.0: the default model for new chats (each chat can override it), and a
 * door to AI Memory.
 */
@Composable
fun AiSettingsScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit,
    onOpenMemory: () -> Unit = {}
) {
    val context = LocalContext.current
    val enabled by viewModel.aiEnabled.collectAsState()
    val savedKey by viewModel.aiApiKey.collectAsState()
    val savedModel by viewModel.aiModel.collectAsState()
    val bannerNotify by viewModel.bannerNotifications.collectAsState()
    val testResult by viewModel.aiTestResult.collectAsState()

    var keyText by remember { mutableStateOf(savedKey) }
    var modelText by remember { mutableStateOf(savedModel) }
    var showKey by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("ai_settings_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ai_settings_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "AI Assistant",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // On / off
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
                        Text("AI on", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (enabled) "Chat, banners, countdowns aur cards chal rahe hain"
                            else "Off — app bilkul offline rehta hai",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.setAiEnabled(it) },
                        modifier = Modifier.testTag("ai_enable_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // API key
            Text(
                text = "Gemini API key",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = keyText,
                onValueChange = {
                    keyText = it
                    viewModel.setAiApiKey(it)
                },
                placeholder = { Text("AIza…") },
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
                    .testTag("ai_key_field")
            )
            TextButton(
                onClick = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://aistudio.google.com/app/apikey")
                    )
                    runCatching { context.startActivity(intent) }
                }
            ) {
                Text("Free key lo: aistudio.google.com/app/apikey", fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Model name — presets, and the field accepts any name by hand.
            // This is the default for new chats; every chat can pick its own.
            Text(
                text = "Model (nayi chats ke liye default)",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = modelText,
                onValueChange = {
                    modelText = it
                    viewModel.setAiModel(it)
                },
                placeholder = { Text(AiClient.DEFAULT_MODEL) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_model_field")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MODEL_PRESETS.forEach { preset ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .clickable {
                                modelText = preset
                                viewModel.setAiModel(preset)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(text = preset, fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { viewModel.testAiConnection() },
                    modifier = Modifier.testTag("ai_test_btn")
                ) { Text("Test connection", fontSize = 13.sp) }
                testResult?.let { result ->
                    Text(
                        text = result,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Banner notifications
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
                        Text("Banner notifications", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "AI ka banaya banner notification me bhi aaye",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    Switch(
                        checked = bannerNotify,
                        onCheckedChange = { viewModel.setBannerNotifications(it) },
                        modifier = Modifier.testTag("ai_banner_notify_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // AI Memory (v1.22.0): what the AI remembers about the user.
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenMemory() }
                    .testTag("ai_memory_row"),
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
                        Text("AI Memory", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = "AI ko tumhare baare me kya yaad rahe — dekho, badlo, hatao",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    Text("›", fontSize = 20.sp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Honest privacy note: the app now has one door to the internet.
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "What leaves the phone",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Only your chat messages, attached files, AI memory and the data " +
                            "you let a chat auto-share go to Google's Gemini API, and only when " +
                            "you send a message. The key and the whole conversation stay on this " +
                            "phone. With AI off, SP Launcher makes no network request at all.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}
