package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RechargeHistoryEntry
import com.example.data.model.RechargeMember
import com.example.data.model.daysLeft
import com.example.data.model.monthlyEstimate
import com.example.data.model.parseRechargeMembers
import com.example.data.model.prettyIsoDate
import com.example.data.model.rechargeMembersToJson
import com.example.data.model.syncRechargeDates
import com.example.data.model.todayIso
import com.example.data.model.usedFraction
import com.example.util.FileIo
import com.example.util.LauncherExport
import java.util.Calendar

/**
 * Mobile Recharge Manager — native from v1.28.0 (was an offline HTML app
 * in a WebView in v1.27.0). Same features, same data: family SIMs with
 * plan amount, validity and start/end dates (any two fill in the third),
 * days-left pills, monthly estimate, recharge history, JSON backup.
 *
 * Data is the same JSON the HTML app stored (`family_recharge_v2`), so an
 * old export imports unchanged and the one-time WebView migration just
 * copies it over. No Home widget, no drawer entry — it opens from
 * Settings > Apps and from Favorites.
 */
@Composable
fun RechargeScreen(
    members: List<RechargeMember>,
    onSaveMembers: (List<RechargeMember>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var showAdd by remember { mutableStateOf(false) }
    var rechargeId by remember { mutableStateOf<String?>(null) }
    var editId by remember { mutableStateOf<String?>(null) }
    var historyId by remember { mutableStateOf<String?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    val jsonExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            FileIo.writeText(context, uri, rechargeMembersToJson(members))
            toast("Backup save ho gaya")
        }
    }
    // v1.36.0 (§24): Text + PDF join the internal JSON export, plus Share.
    val textExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            FileIo.writeText(context, uri, buildRechargeText(members))
            toast("Recharge list save ho gayi")
        }
    }
    val pdfExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            FileIo.writeBytes(
                context, uri,
                LauncherExport.textToPdf(buildRechargeText(members))
            )
            toast("Recharge list save ho gayi")
        }
    }
    val jsonImport = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = FileIo.readText(context, uri)
        val imported = parseRechargeMembers(text)
        if (imported.isNotEmpty()) {
            onSaveMembers(imported)
            toast("Backup restore ho gaya")
        } else {
            toast("File theek nahi hai")
        }
    }

    val totalMonthly = members.sumOf { it.monthlyEstimate() }
    val expiring = members.filter { (it.daysLeft() ?: Int.MAX_VALUE) <= 3 }
        .map { it.name }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("recharge_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("recharge_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Mobile Recharge Manager",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
        ) {
            // Total monthly estimate + expiry alert (same as the HTML total card).
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = "₹$totalMonthly / महीना",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "पूरे परिवार का अंदाज़न monthly खर्च (सब SIMs मिलाकर)",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                    if (expiring.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "⚠ ध्यान दो: ${expiring.joinToString(", ")} का plan ख़त्म होने वाला है!",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (members.isEmpty()) {
                Text(
                    text = "अभी कोई SIM नहीं जोड़ा गया। नीचे से पहला member जोड़ो।",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }

            members.forEach { member ->
                RechargeMemberCard(
                    member = member,
                    rechargeOpen = rechargeId == member.id,
                    editOpen = editId == member.id,
                    historyOpen = historyId == member.id,
                    onToggleRecharge = {
                        rechargeId = if (rechargeId == member.id) null else member.id
                        editId = null
                    },
                    onToggleHistory = {
                        historyId = if (historyId == member.id) null else member.id
                    },
                    onToggleEdit = {
                        editId = if (editId == member.id) null else member.id
                        rechargeId = null
                    },
                    onRecharge = { amount, start, end, validity ->
                        val entry = RechargeHistoryEntry(start, end, amount, validity)
                        val updated = member.copy(
                            amount = amount, start = start, end = end,
                            validityDays = validity, history = member.history + entry
                        )
                        onSaveMembers(members.map { if (it.id == member.id) updated else it })
                        rechargeId = null
                        toast("Recharge save ho gaya")
                    },
                    onEdit = { updated ->
                        onSaveMembers(members.map { if (it.id == member.id) updated else it })
                        editId = null
                        toast("Save ho gaya")
                    },
                    onDeleteMember = { deleteId = member.id },
                    onToggleValidity = {
                        onSaveMembers(
                            members.map {
                                if (it.id == member.id) it.copy(validityReminder = !it.validityReminder)
                                else it
                            }
                        )
                    },
                    onDeleteHistory = { index ->
                        val kept = member.history.toMutableList().apply { removeAt(index) }
                        val last = kept.lastOrNull()
                        val updated = member.copy(
                            history = kept,
                            start = last?.start,
                            end = last?.end,
                            amount = last?.amount ?: member.amount,
                            validityDays = last?.validityDays ?: member.validityDays
                        )
                        onSaveMembers(members.map { if (it.id == member.id) updated else it })
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Add member
            if (showAdd) {
                RechargeAddForm(
                    onAdd = { member ->
                        onSaveMembers(members + member)
                        showAdd = false
                        toast("Member jud gaya")
                    },
                    onCancel = { showAdd = false }
                )
            } else {
                Button(
                    onClick = { showAdd = true },
                    modifier = Modifier.fillMaxWidth().testTag("recharge_add_btn")
                ) { Text("➕ नया member / SIM जोड़ो") }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Backup
            Text(
                text = "BACKUP",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { jsonExport.launch("family_recharge_backup.json") },
                    modifier = Modifier.weight(1f)
                ) { Text("Export (JSON)") }
                OutlinedButton(
                    onClick = { jsonImport.launch(arrayOf("application/json")) },
                    modifier = Modifier.weight(1f)
                ) { Text("Import") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { textExport.launch("family_recharge_list.txt") },
                    modifier = Modifier.weight(1f)
                ) { Text("Export (Text)") }
                OutlinedButton(
                    onClick = { pdfExport.launch("family_recharge_list.pdf") },
                    modifier = Modifier.weight(1f)
                ) { Text("Export (PDF)") }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val ok = LauncherExport.shareText(
                        context,
                        "family_recharge_list.txt",
                        buildRechargeText(members),
                        "Recharge list share karein"
                    )
                    if (!ok) toast("Share nahi ho paya")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Share recharge list") }
            Text(
                text = "Data सिर्फ़ तुम्हारे phone में रहता है • SP Family Tools",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                modifier = Modifier.padding(vertical = 14.dp)
            )
        }
    }

    // Delete-member confirm
    deleteId?.let { id ->
        val member = members.firstOrNull { it.id == id }
        if (member != null) {
            AlertDialog(
                onDismissRequest = { deleteId = null },
                title = { Text("Member hatana hai?", fontWeight = FontWeight.Bold) },
                text = { Text("${member.name} ko hatane se uska history bhi jayega.") },
                confirmButton = {
                    TextButton(onClick = {
                        onSaveMembers(members.filterNot { it.id == id })
                        deleteId = null
                        editId = null
                        toast("Member hata diya")
                    }) { Text("Hatao", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { deleteId = null }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun RechargeMemberCard(
    member: RechargeMember,
    rechargeOpen: Boolean,
    editOpen: Boolean,
    historyOpen: Boolean,
    onToggleRecharge: () -> Unit,
    onToggleHistory: () -> Unit,
    onToggleEdit: () -> Unit,
    onRecharge: (amount: Int, start: String?, end: String?, validity: Int) -> Unit,
    onEdit: (RechargeMember) -> Unit,
    onDeleteMember: () -> Unit,
    onToggleValidity: () -> Unit,
    onDeleteHistory: (Int) -> Unit
) {
    val daysLeft = member.daysLeft()
    val (pill, pillColor) = when {
        daysLeft == null -> "dates set नहीं" to MaterialTheme.colorScheme.tertiary
        daysLeft < 0 -> "ख़त्म हो गया!" to MaterialTheme.colorScheme.error
        daysLeft == 0 -> "आज ख़त्म!" to MaterialTheme.colorScheme.error
        daysLeft <= 3 -> "$daysLeft दिन बचे" to MaterialTheme.colorScheme.error
        daysLeft <= 7 -> "$daysLeft दिन बचे" to MaterialTheme.colorScheme.tertiary
        else -> "$daysLeft दिन बचे" to MaterialTheme.colorScheme.primary
    }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("recharge_member_${member.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = member.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = pill,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = pillColor
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Plan: ₹${member.amount} • ${member.validityDays} दिन • अंदाज़न ₹${member.monthlyEstimate()}/महीना",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
            Text(
                text = "Start: ${prettyIsoDate(member.start)} • End: ${prettyIsoDate(member.end)}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
            )
            if (member.note.isNotBlank()) {
                Text(
                    text = "📌 ${member.note}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            if (member.start != null && member.end != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { member.usedFraction() },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                    color = pillColor,
                    trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onToggleRecharge, modifier = Modifier.weight(1f)) {
                    Text("Recharge kiya", fontSize = 13.sp)
                }
                OutlinedButton(onClick = onToggleHistory) {
                    Text("History (${member.history.size})", fontSize = 13.sp)
                }
                OutlinedButton(onClick = onToggleEdit) { Text("✏️", fontSize = 13.sp) }
            }

            // v1.30.0: validity reminder — notify 1 day before and on the
            // day this plan's validity ends. Default ON.
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Validity khatm hone par notification",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = member.validityReminder,
                    onCheckedChange = { onToggleValidity() },
                    modifier = Modifier.testTag("recharge_reminder_switch_${member.id}")
                )
            }

            if (rechargeOpen) {
                Spacer(modifier = Modifier.height(10.dp))
                val formState = remember(member.id) {
                    RechargeFormState(member.amount, todayIso(), member.end, member.validityDays)
                }
                RechargeFormFields(state = formState)
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val (s, e, v) = formState.synced()
                        onRecharge(formState.amountValue(), s, e, v)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save karo") }
            }
            if (editOpen) {
                Spacer(modifier = Modifier.height(10.dp))
                RechargeEditForm(
                    member = member,
                    onSave = onEdit,
                    onDelete = onDeleteMember
                )
            }
            if (historyOpen) {
                Spacer(modifier = Modifier.height(10.dp))
                if (member.history.isEmpty()) {
                    Text(
                        text = "अभी कोई record नहीं",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                } else {
                    member.history.asReversed().take(10).forEachIndexed { revIdx, h ->
                        val idx = member.history.size - 1 - revIdx
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${prettyIsoDate(h.start)} → ${prettyIsoDate(h.end)} • ₹${h.amount} (${h.validityDays} दिन)",
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteHistory(idx) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete history entry",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Amount + the start/end/validity block. Any two of the three fill in the
 * third — the same rule the HTML form used (see [syncRechargeDates]).
 * The state is hoisted so the add/edit/recharge forms each own their
 * submit button; this composable only renders the fields.
 */
private class RechargeFormState(
    initialAmount: Int,
    initialStart: String?,
    initialEnd: String?,
    initialValidity: Int
) {
    var amount by mutableStateOf(if (initialAmount > 0) initialAmount.toString() else "")
    var start by mutableStateOf(initialStart)
    var end by mutableStateOf(initialEnd)
    var validity by mutableStateOf(initialValidity.toString())

    fun amountValue(): Int = amount.toIntOrNull() ?: 0

    fun applySync(changed: String) {
        val (s, e, v) = syncRechargeDates(start, end, validity.toIntOrNull(), changed)
        start = s
        end = e
        validity = v.toString()
    }

    fun synced(): Triple<String?, String?, Int> {
        val v = validity.toIntOrNull() ?: 28
        return syncRechargeDates(start, end, v, "v")
    }
}

@Composable
private fun RechargeFormFields(state: RechargeFormState) {
    val context = LocalContext.current
    Column {
        OutlinedTextField(
            value = state.amount,
            onValueChange = { state.amount = it.filter { c -> c.isDigit() } },
            label = { Text("₹ Amount") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    showDatePicker(context, state.start) {
                        state.start = it
                        state.applySync("s")
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text(state.start?.let { prettyIsoDate(it) } ?: "Start Date", fontSize = 12.sp) }
            OutlinedButton(
                onClick = {
                    showDatePicker(context, state.end) {
                        state.end = it
                        state.applySync("e")
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text(state.end?.let { prettyIsoDate(it) } ?: "End Date", fontSize = 12.sp) }
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = state.validity,
            onValueChange = {
                state.validity = it.filter { c -> c.isDigit() }.take(3)
                state.applySync("v")
            },
            label = { Text("Validity (दिन)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "💡 दो भरो, तीसरा ख़ुद भर जाएगा (Start + Validity → End • End + Validity → Start • Start + End → Validity)",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun RechargeEditForm(
    member: RechargeMember,
    onSave: (RechargeMember) -> Unit,
    onDelete: () -> Unit
) {
    var name by remember { mutableStateOf(member.name) }
    var note by remember { mutableStateOf(member.note) }
    val formState = remember(member.id) {
        RechargeFormState(member.amount, member.start, member.end, member.validityDays)
    }

    Column {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("नाम") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        RechargeFormFields(state = formState)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val (s, e, v) = formState.synced()
                    onSave(
                        member.copy(
                            name = name.trim().ifBlank { member.name },
                            amount = formState.amountValue(), start = s, end = e,
                            validityDays = v, note = note.trim()
                        )
                    )
                },
                modifier = Modifier.weight(1f)
            ) { Text("Save karo") }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier.weight(1f)
            ) { Text("🗑 Member हटाओ", color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun RechargeAddForm(
    onAdd: (RechargeMember) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val formState = remember { RechargeFormState(0, null, null, 28) }
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Text(
                text = "➕ नया member / SIM जोड़ो",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("नाम — जैसे Papa") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            RechargeFormFields(state = formState)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (चाहो तो) — जैसे Retention pack") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (name.isBlank()) {
                            Toast.makeText(context, "पहले नाम लिखो", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val (s, e, v) = formState.synced()
                        val amount = formState.amountValue()
                        val history = if (s != null || e != null) {
                            listOf(RechargeHistoryEntry(s, e, amount, v))
                        } else emptyList()
                        onAdd(
                            RechargeMember(
                                name = name.trim(), amount = amount,
                                validityDays = v, start = s, end = e,
                                note = note.trim(), history = history
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("जोड़ो") }
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
            }
        }
    }
}

/** Date-only picker (the HTML form used date inputs; native uses the system picker). */
private fun showDatePicker(context: Context, initialIso: String?, onPicked: (String) -> Unit) {
    val c = Calendar.getInstance()
    initialIso?.split("-")?.takeIf { it.size == 3 }?.let { parts ->
        val y = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        val d = parts[2].toIntOrNull()
        if (y != null && m != null && d != null) c.set(y, m - 1, d)
    }
    DatePickerDialog(
        context,
        { _, year, month, day ->
            onPicked("%04d-%02d-%02d".format(year, month + 1, day))
        },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
    ).show()
}

/** Plain-text recharge list (v1.36.0, §24) — the Text/PDF/Share export. */
private fun buildRechargeText(members: List<RechargeMember>): String {
    val sb = StringBuilder()
    sb.append("SP Launcher — Mobile Recharge Manager\n")
    sb.append("Total monthly estimate: ₹")
        .append(members.sumOf { it.monthlyEstimate() }).append(" / month\n\n")
    if (members.isEmpty()) sb.append("No members yet.\n")
    for (member in members) {
        sb.append("- ").append(member.name).append("\n")
        sb.append("  Plan: ₹").append(member.amount)
            .append(" · ").append(member.validityDays).append(" days")
            .append(" · ₹").append(member.monthlyEstimate()).append("/month\n")
        sb.append("  Start: ").append(prettyIsoDate(member.start))
            .append("  End: ").append(prettyIsoDate(member.end))
        val left = member.daysLeft()
        if (left != null) sb.append("  (").append(left).append(" days left)")
        sb.append("\n")
        if (member.note.isNotBlank()) {
            sb.append("  Note: ").append(member.note).append("\n")
        }
        if (member.history.isNotEmpty()) {
            sb.append("  History:\n")
            for (entry in member.history) {
                sb.append("    ").append(prettyIsoDate(entry.start))
                    .append(" to ").append(prettyIsoDate(entry.end))
                    .append(" · ₹").append(entry.amount)
                    .append(" · ").append(entry.validityDays).append(" days\n")
            }
        }
    }
    return sb.toString()
}
