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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CountdownItem
import com.example.util.Countdowns
import com.example.util.DateText
import com.example.ui.LauncherViewModel

/**
 * Countdowns (v1.21.0): exam, result, interview — any date the user is counting
 * towards. Each one is a name and a day; the Home card shows the nearest three
 * as "12 din baaki".
 */
@Composable
fun CountdownsScreen(
    viewModel: LauncherViewModel,
    onBack: () -> Unit
) {
    val countdowns by viewModel.countdowns.collectAsState()
    var editing by remember { mutableStateOf<CountdownItem?>(null) }
    var adding by remember { mutableStateOf(false) }

    val sorted = Countdowns.sortForHome(countdowns)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("countdowns_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("countdowns_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Countdowns",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { adding = true },
                modifier = Modifier.testTag("countdowns_add_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add countdown")
            }
        }

        if (sorted.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Koi countdown nahi hai.\n+ se exam ya result ki date daalo —\nHome par \"12 din baaki\" dikhega.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp
                )
            ) {
                items(sorted, key = { it.id }) { item ->
                    CountdownRow(
                        item = item,
                        onEdit = { editing = item },
                        onDelete = { viewModel.deleteCountdown(item.id) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }

    if (adding || editing != null) {
        CountdownEditorDialog(
            initial = editing,
            onSave = { title, millis, note ->
                val existing = editing
                if (existing == null) {
                    viewModel.addCountdown(
                        CountdownItem(title = title, targetMillis = millis, note = note)
                    )
                } else {
                    viewModel.updateCountdown(
                        existing.copy(title = title, targetMillis = millis, note = note)
                    )
                }
                adding = false
                editing = null
            },
            onDismiss = {
                adding = false
                editing = null
            }
        )
    }
}

@Composable
private fun CountdownRow(
    item: CountdownItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val days = Countdowns.daysLeft(item)
    val past = days < 0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("countdown_row_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (past) 0.35f else 0.7f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (past) 0.55f else 1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = DateText.pretty(item.targetMillis),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                if (item.note.isNotBlank()) {
                    Text(
                        text = item.note,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (past) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = Countdowns.label(days),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (past) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Edit countdown",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete countdown",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

/** Add / edit one countdown. A typed date plus four quick chips — no date picker to fight. */
@Composable
private fun CountdownEditorDialog(
    initial: CountdownItem?,
    onSave: (title: String, targetMillis: Long, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var dateText by remember(initial) {
        mutableStateOf(initial?.let { DateText.short(it.targetMillis) }.orEmpty())
    }
    var note by remember(initial) { mutableStateOf(initial?.note.orEmpty()) }
    var error by remember(initial) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "New countdown" else "Edit countdown",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Kis cheez ka countdown?") },
                    placeholder = { Text("RRB NTPC Exam") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("countdown_title_field")
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it; error = null },
                    label = { Text("Date (dd/mm/yyyy)") },
                    placeholder = { Text("15/03/2027") },
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("countdown_date_field")
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickChip("Kal") { dateText = DateText.short(DateText.daysFromToday(1)) }
                    QuickChip("7 din") { dateText = DateText.short(DateText.daysFromToday(7)) }
                    QuickChip("1 mahina") { dateText = DateText.short(DateText.daysFromToday(30)) }
                    QuickChip("1 saal") { dateText = DateText.short(DateText.daysFromToday(365)) }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanTitle = title.trim()
                    val millis = DateText.parseLocalDate(dateText)
                    when {
                        cleanTitle.isEmpty() -> error = "Naam likho."
                        millis == null -> error = "Date dd/mm/yyyy me likho, jaise 15/03/2027."
                        else -> onSave(cleanTitle, millis, note.trim())
                    }
                },
                modifier = Modifier.testTag("countdown_save_btn")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
