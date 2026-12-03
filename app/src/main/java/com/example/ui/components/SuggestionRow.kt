package com.example.ui.components

import android.app.Activity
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SuggestionItem
import com.example.util.BiometricHelper

/**
 * The thin RED line above the suggestion row (v1.27.0): the same 3dp
 * look and 24dp height as the rainbow expand line, but solid red, so the
 * suggestion row reads as different at a glance. It is a marker only —
 * it does nothing when tapped.
 */
@Composable
fun RedSuggestionDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(24.dp)
            .testTag("suggestion_red_line"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFE53935))
        )
    }
}

/**
 * The 3rd Favorites row (v1.27.0): "SUGGESTED FOR YOU", 5 slots at most.
 * Rows 1 and 2 are never touched by this — this row only ever shows what
 * the suggestion engine picked. Hidden apps show frozen: their real name
 * is never shown, only "Hidden", with a slightly blurred icon. Tapping a
 * frozen slot asks for the vault PIN (or fingerprint) first; tapping a
 * normal slot launches it straight away.
 *
 * v1.28.0: Auto needs the Usage Access grant. Without it the row is
 * replaced by [SuggestionPermissionCard] — a prompt, never wrong or
 * empty suggestions.
 */
@Composable
fun SuggestionRow(
    suggestions: List<SuggestionItem>,
    isDarkTheme: Boolean,
    onSuggestionClick: (SuggestionItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isDarkTheme) Color(0xFF1B1B1F) else Color(0xFFFFFFFF))
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .testTag("suggestion_row")
    ) {
        Text(
            text = "SUGGESTED FOR YOU",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 2.dp)
                .testTag("suggestion_label")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (suggestions.isEmpty()) {
                Text(
                    text = "Use apps and suggestions will appear here",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                suggestions.forEach { item ->
                    SuggestionSlot(
                        item = item,
                        isDarkTheme = isDarkTheme,
                        onClick = { onSuggestionClick(item) }
                    )
                }
            }
        }
    }
}

/**
 * The Usage Access prompt (v1.28.0): shown in place of the suggestion row
 * while Smart Suggestions is ON but the system Usage Access grant is not.
 * It never shows wrong or empty suggestions — one tap opens the system
 * Usage Access screen, and coming back refreshes the grant on resume.
 */
@Composable
fun SuggestionPermissionCard(
    onOpenUsageAccessSettings: () -> Unit,
    isDarkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isDarkTheme) Color(0xFF1B1B1F) else Color(0xFFFFFFFF))
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .testTag("suggestion_permission_card")
    ) {
        Text(
            text = "Suggestions ke liye Usage Access chahiye",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Auto suggestion tumhare asli app use se seekhta hai — bina permission ke wo kuch suggest nahi karega.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        TextButton(
            onClick = onOpenUsageAccessSettings,
            modifier = Modifier.testTag("suggestion_permission_open_btn")
        ) { Text("Usage Access dein") }
    }
}

@Composable
private fun SuggestionSlot(
    item: SuggestionItem,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("suggestion_slot_${item.app.packageName}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (item.hidden) {
            // Frozen: blurred icon, fake name — the real name never shows.
            Box(
                modifier = Modifier
                    .blur(4.dp)
                    .alpha(0.75f)
            ) {
                RealAppIcon(app = item.app, size = 34.dp, isDarkTheme = isDarkTheme)
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Hidden",
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
            )
        } else {
            RealAppIcon(app = item.app, size = 34.dp, isDarkTheme = isDarkTheme)
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = item.app.label,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
            )
        }
    }
}

/**
 * The frozen-suggestion unlock (v1.27.0): the Hidden Apps vault PIN, or
 * the fingerprint when the device can do one (same framework
 * BiometricPrompt the vault and App Lock already use — no new
 * dependency). A correct PIN/fingerprint opens the app ONCE: the app is
 * never unhidden by this flow, so it stays out of the drawer and the
 * next tap asks again.
 */
@Composable
fun HiddenSuggestionPinDialog(
    item: SuggestionItem,
    onUnlock: () -> Unit,
    checkPin: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val fingerprintAvailable = BiometricHelper.isAvailable(context)
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var fingerprintError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hidden app", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(
                    "Enter the Hidden Apps PIN to open this app once. It stays hidden when you leave it.",
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("PIN") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hidden_suggestion_pin_input")
                )
                error?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
                if (fingerprintAvailable) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            BiometricHelper.authenticate(
                                activity = activity,
                                title = "Hidden app",
                                subtitle = "Fingerprint to open this app once",
                                onSuccess = onUnlock,
                                onError = { fingerprintError = it }
                            )
                        },
                        modifier = Modifier.testTag("hidden_suggestion_fingerprint_btn")
                    ) { Text("Use fingerprint") }
                    fingerprintError?.let {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (checkPin(pin)) onUnlock()
                    else error = "Wrong PIN."
                },
                modifier = Modifier.testTag("hidden_suggestion_pin_open_btn")
            ) { Text("Open once") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
