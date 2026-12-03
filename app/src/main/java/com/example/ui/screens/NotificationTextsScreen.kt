package com.example.ui.screens

import androidx.compose.foundation.background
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
import com.example.data.model.NotificationTextKind
import com.example.ui.LauncherViewModel

/**
 * Notification Texts (v1.25.0): every notification kind gets one editable
 * default text plus a list of alternate texts. The receivers rotate through
 * them by time slot (see [NotificationTextHelper]), so the same notification
 * arrives with different text in the morning, afternoon, evening and night.
 *
 * Nothing set for a kind means the old hard-coded text is used — this screen
 * changes nothing until the user (or the AI) writes a text here.
 * "{title}" in a text is replaced with the item the notification is about.
 */
@Composable
fun NotificationTextsScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val texts by viewModel.notificationTexts.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("notification_texts_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("notification_texts_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Notification Texts",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Har notification ka default text badlo, ya kai alternate texts likho — wahi notification subah, dopahar, shaam aur raat me alag-alag text ke saath aayega. \"{title}\" likho to wahan us cheez ka naam aa jayega (task, alert ya study popup ka title). Kuch na likha ho to purana text hi aata hai.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(16.dp))

            NotificationTextKind.ALL.forEach { (kind, label) ->
                val set = texts[kind]
                var expanded by remember { mutableStateOf(set != null) }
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (set == null) "Default text (purana wala)"
                                    else "Default + ${set.variants.size} alternate",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                                )
                            }
                            TextButton(onClick = { expanded = !expanded }) {
                                Text(if (expanded) "Band karo" else "Badlo")
                            }
                            if (set != null) {
                                IconButton(onClick = { viewModel.deleteNotificationText(kind) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Reset")
                                }
                            }
                        }
                        if (expanded) {
                            Spacer(modifier = Modifier.height(8.dp))
                            var defaultText by remember(kind) {
                                mutableStateOf(set?.defaultText ?: "")
                            }
                            var newVariant by remember(kind) { mutableStateOf("") }
                            var currentVariants by remember(kind) {
                                mutableStateOf(set?.variants ?: emptyList())
                            }
                            OutlinedTextField(
                                value = defaultText,
                                onValueChange = { defaultText = it },
                                label = { Text("Default text") },
                                placeholder = { Text("Jaise: {title} ka time ho gaya") },
                                minLines = 1,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Alternate texts (${currentVariants.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            currentVariants.forEachIndexed { index, variant ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = variant,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        currentVariants = currentVariants.filterIndexed { i, _ -> i != index }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete variant")
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newVariant,
                                    onValueChange = { newVariant = it },
                                    label = { Text("Naya alternate text") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (newVariant.isNotBlank() && currentVariants.size < 10) {
                                            currentVariants = currentVariants + newVariant.trim()
                                            newVariant = ""
                                        }
                                    },
                                    enabled = newVariant.isNotBlank()
                                ) { Text("Add") }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    viewModel.setNotificationText(kind, defaultText, currentVariants)
                                },
                                enabled = defaultText.isNotBlank() || currentVariants.isNotEmpty(),
                                modifier = Modifier.testTag("notification_text_save_$kind")
                            ) { Text("Save") }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
