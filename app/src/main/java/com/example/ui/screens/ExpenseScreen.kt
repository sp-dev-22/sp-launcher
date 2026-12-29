package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.ui.components.SHEET_MAX_HEIGHT_FRACTION
import com.example.ui.components.scrollablePopupContent
import com.example.data.model.ExpenseState
import com.example.data.model.ExpenseTag
import com.example.data.model.ExpenseTx
import com.example.data.model.ExpenseWallet
import com.example.data.model.GullakEntry
import com.example.data.model.gullakBalance
import com.example.data.model.gullakBySource
import com.example.data.model.inr
import com.example.data.model.monthOf
import com.example.data.model.monthStats
import com.example.data.model.sourceLabel
import com.example.data.model.todayIso
import com.example.data.model.totalMoney
import com.example.data.model.uid
import com.example.data.model.walletBalance
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Expense Manager — native from v1.28.0 (was the "Pink Penny" offline HTML
 * app in a WebView in v1.27.0). Same features, same data: wallets with
 * balances derived from transactions, expense / income / transfer entries,
 * tags, a Gullak savings pot that money only enters by moving from a
 * wallet, monthly budget + goal, per-month summary, JSON backup.
 *
 * Data is the same JSON the HTML app stored (`pinkpenny_v3`), so an old
 * export imports unchanged and the one-time WebView migration just copies
 * it over. The HTML app's own light/dark theme is gone — the native
 * screen follows the launcher theme. No Home widget, no drawer entry.
 */
private enum class ExpenseTab { HOME, GULLAK, HISTORY, WALLETS, SUMMARY }

@Composable
fun ExpenseScreen(
    state: ExpenseState,
    onSaveState: (ExpenseState) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(ExpenseTab.HOME) }
    var txSheet by remember { mutableStateOf<TxSheetState?>(null) }
    var gullakSheet by remember { mutableStateOf<String?>(null) } // "add" | "out"
    var walletSheet by remember { mutableStateOf<String?>(null) } // wallet id | "new"
    var showSettings by remember { mutableStateOf(false) }
    var sumMonth by remember { mutableStateOf(monthOf(todayIso())) }
    var confirm by remember { mutableStateOf<ConfirmState?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    val titles = mapOf(
        ExpenseTab.HOME to ("Expense Tracker" to "Pocket money, kept honestly"),
        ExpenseTab.GULLAK to ("Piggy Bank" to "The part you did not spend"),
        ExpenseTab.HISTORY to ("History" to "Every rupee, accounted for"),
        ExpenseTab.WALLETS to ("Wallets" to "Where your money actually sits"),
        ExpenseTab.SUMMARY to ("Summary" to "Your month, at a glance")
    )
    val (title, subtitle) = titles[tab]!!

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("expense_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("expense_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                ExpenseTab.HOME -> ExpenseHomeTab(
                    state = state,
                    onOpenTx = { txSheet = TxSheetState(null, "expense") },
                    onOpenGullak = { tab = ExpenseTab.GULLAK },
                    onEditTx = { txSheet = TxSheetState(it.id, it.type) }
                )
                ExpenseTab.GULLAK -> ExpenseGullakTab(
                    state = state,
                    onAdd = { gullakSheet = "add" },
                    onTakeOut = { gullakSheet = "out" }
                )
                ExpenseTab.HISTORY -> ExpenseHistoryTab(
                    state = state,
                    onEditTx = { txSheet = TxSheetState(it.id, it.type) }
                )
                ExpenseTab.WALLETS -> ExpenseWalletsTab(
                    state = state,
                    onEditWallet = { walletSheet = it },
                    onNewWallet = { walletSheet = "new" },
                    onMoveMoney = { txSheet = TxSheetState(null, "transfer") },
                    onGullakInfo = { toast("The piggy bank is managed from its own tab") }
                )
                ExpenseTab.SUMMARY -> ExpenseSummaryTab(
                    state = state,
                    month = sumMonth,
                    onMonth = { sumMonth = it }
                )
            }
        }

        NavigationBar {
            NavigationBarItem(
                selected = tab == ExpenseTab.HOME,
                onClick = { tab = ExpenseTab.HOME },
                icon = { Icon(Icons.Default.Home, contentDescription = null) },
                label = { Text("Home", fontSize = 10.sp) }
            )
            NavigationBarItem(
                selected = tab == ExpenseTab.GULLAK,
                onClick = { tab = ExpenseTab.GULLAK },
                icon = { Icon(Icons.Default.Savings, contentDescription = null) },
                label = { Text("Piggy Bank", fontSize = 10.sp) }
            )
            NavigationBarItem(
                selected = tab == ExpenseTab.HISTORY,
                onClick = { tab = ExpenseTab.HISTORY },
                icon = { Icon(Icons.Default.List, contentDescription = null) },
                label = { Text("History", fontSize = 10.sp) }
            )
            NavigationBarItem(
                selected = tab == ExpenseTab.WALLETS,
                onClick = { tab = ExpenseTab.WALLETS },
                icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                label = { Text("Wallets", fontSize = 10.sp) }
            )
            NavigationBarItem(
                selected = tab == ExpenseTab.SUMMARY,
                onClick = { tab = ExpenseTab.SUMMARY },
                icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                label = { Text("Summary", fontSize = 10.sp) }
            )
        }
    }

    txSheet?.let { sheet ->
        ExpenseTxSheet(
            state = state,
            editingId = sheet.editingId,
            initialType = sheet.type,
            onSave = { next ->
                onSaveState(next)
                txSheet = null
            },
            onUpdateState = { next -> onSaveState(next) },
            onRequestDelete = { tx ->
                confirm = ConfirmState(
                    title = "Delete this entry?",
                    message = "It will be removed from your history and your balances recalculated.",
                    onYes = {
                        onSaveState(deleteExpenseTx(state, tx.id))
                        txSheet = null
                        toast("Deleted")
                    }
                )
            },
            onRequestRefuse = { tx ->
                onSaveState(toggleRefuseExpense(state, tx.id))
                txSheet = null
            },
            onDismiss = { txSheet = null },
            onToast = { toast(it) }
        )
    }

    gullakSheet?.let { mode ->
        ExpenseGullakSheet(
            state = state,
            mode = mode,
            onSave = { next ->
                onSaveState(next)
                gullakSheet = null
            },
            onDismiss = { gullakSheet = null },
            onToast = { toast(it) }
        )
    }

    walletSheet?.let { id ->
        ExpenseWalletSheet(
            state = state,
            walletId = if (id == "new") null else id,
            onSave = { next ->
                onSaveState(next)
                walletSheet = null
            },
            onRequestDelete = { wallet ->
                confirm = ConfirmState(
                    title = "Delete this wallet?",
                    message = "Only possible because it has no entries.",
                    onYes = {
                        onSaveState(state.copy(wallets = state.wallets.filterNot { it.id == wallet.id }))
                        walletSheet = null
                    }
                )
            },
            onDismiss = { walletSheet = null },
            onToast = { toast(it) }
        )
    }

    if (showSettings) {
        ExpenseSettingsSheet(
            state = state,
            onSave = { next ->
                onSaveState(next)
                showSettings = false
            },
            onRequestReset = {
                confirm = ConfirmState(
                    title = "Reset everything?",
                    message = "All entries, notes and the piggy bank will be erased. This cannot be undone.",
                    onYes = {
                        onSaveState(ExpenseState())
                        showSettings = false
                        toast("Fresh start")
                    }
                )
            },
            onDismiss = { showSettings = false },
            onToast = { toast(it) }
        )
    }

    confirm?.let { c ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(c.title, fontWeight = FontWeight.Bold) },
            text = { Text(c.message, modifier = Modifier.scrollablePopupContent()) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    c.onYes()
                }) { Text("Yes, do it") }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text("Cancel") }
            }
        )
    }
}

private data class TxSheetState(val editingId: String?, val type: String)

private data class ConfirmState(
    val title: String,
    val message: String,
    val onYes: () -> Unit
)

// ------------------------------------------------------------- state ops
// Ports of the HTML app's logic: balances derive from transactions, the
// Gullak only ever receives money through a transfer, and a refused
// expense moves its full amount to the Gullak as a skipped spend.

/** Moves [amount] from [fromWalletId] into the Gullak; null when invalid. */
internal fun moveToGullak(
    state: ExpenseState,
    amount: Int,
    source: String,
    fromWalletId: String?,
    note: String,
    date: String,
    linkTxId: String? = null
): ExpenseState? {
    val amt = amount
    val g = state.gullakWallet ?: return null
    if (amt <= 0) return null
    val from = fromWalletId ?: state.normalWallets().firstOrNull()?.id ?: return null
    // The source must be a real normal wallet — never the Gullak itself
    // and never a missing wallet, or money would be invented.
    if (state.normalWallets().none { it.id == from }) return null
    val tx = ExpenseTx(
        id = uid("t"), type = "transfer", title = "To piggy bank",
        amount = amt, from = from, to = g.id, date = date, note = note, source = source
    )
    val entry = GullakEntry(
        id = uid("g"), txId = tx.id, srcTxId = linkTxId,
        date = date, amount = amt, source = source, note = note
    )
    return state.copy(
        txs = state.txs + tx,
        gullak = state.gullak.copy(entries = state.gullak.entries + entry)
    )
}

/** Takes [amount] out of the Gullak into [toWalletId]; null when invalid. */
internal fun takeFromGullak(
    state: ExpenseState,
    amount: Int,
    toWalletId: String,
    note: String,
    date: String
): ExpenseState? {
    val g = state.gullakWallet ?: return null
    if (amount <= 0) return null
    if (state.normalWallets().none { it.id == toWalletId }) return null
    val tx = ExpenseTx(
        id = uid("t"), type = "transfer", title = "Out of piggy bank",
        amount = amount, from = g.id, to = toWalletId, date = date, note = note, source = "withdraw"
    )
    val entry = GullakEntry(
        id = uid("g"), txId = tx.id, date = date,
        amount = amount, source = "withdraw", note = note
    )
    return state.copy(
        txs = state.txs + tx,
        gullak = state.gullak.copy(entries = state.gullak.entries + entry)
    )
}

/** Removes every Gullak entry (and its transfer) born from [txId]. */
internal fun removeGullakForTx(state: ExpenseState, txId: String): ExpenseState {
    val kill = state.gullak.entries.filter { it.txId == txId || it.srcTxId == txId }
    if (kill.isEmpty()) return state
    val txIds = kill.mapNotNull { it.txId }.toSet()
    return state.copy(
        gullak = state.gullak.copy(entries = state.gullak.entries - kill.toSet()),
        txs = state.txs.filterNot { it.type == "transfer" && it.id in txIds }
    )
}

/** The Gullak entry whose transfer is [txId], if this transfer is a Gullak movement. */
internal fun gullakEntryForTx(state: ExpenseState, txId: String): GullakEntry? =
    state.gullak.entries.firstOrNull { it.txId == txId }

/**
 * True for a transfer the Gullak system created (manual add/take-out,
 * refused-skip, save-on-item): it has a linked [GullakEntry] and/or moves
 * money into or out of the Gullak wallet. Editing one directly would
 * desync the entry history from the transfer, so the sheet blocks it.
 */
internal fun isSystemGullakTransfer(state: ExpenseState, tx: ExpenseTx): Boolean {
    if (tx.type != "transfer") return false
    if (gullakEntryForTx(state, tx.id) != null) return true
    val gullakId = state.gullakWallet?.id ?: return false
    return tx.from == gullakId || tx.to == gullakId
}

/**
 * A transfer born from another entry (refused-skip / save-on-item) must
 * not be deleted on its own — its source entry would keep the refused /
 * saved status with no money in the Gullak. Delete or edit the source
 * entry instead. Everything else (including a standalone Gullak
 * add/take-out, whose entry is removed with it) can be deleted.
 */
internal fun canDeleteExpenseTx(state: ExpenseState, tx: ExpenseTx): Boolean =
    gullakEntryForTx(state, tx.id)?.srcTxId == null

internal fun deleteExpenseTx(state: ExpenseState, txId: String): ExpenseState {
    val tx = state.txs.firstOrNull { it.id == txId } ?: return state
    if (!canDeleteExpenseTx(state, tx)) return state
    val cleaned = removeGullakForTx(state, txId)
    return cleaned.copy(txs = cleaned.txs.filterNot { it.id == txId })
}

/** Refuse / un-refuse an expense (full amount goes to the Gullak as a skip). */
internal fun toggleRefuseExpense(state: ExpenseState, txId: String): ExpenseState {
    val t = state.txs.firstOrNull { it.id == txId } ?: return state
    if (t.type != "expense") return state
    return if (!t.refused) {
        var next = state.copy(
            txs = state.txs.map { if (it.id == txId) it.copy(refused = true) else it }
        )
        next = removeGullakForTx(next, txId)
        // If the skip transfer cannot be created, change nothing at all —
        // a refused expense without its Gullak transfer desyncs balances.
        moveToGullak(next, t.amount, "skip", t.wallet, "Refused: ${t.title}", t.date, txId)
            ?: state
    } else {
        var next = state.copy(
            txs = state.txs.map { if (it.id == txId) it.copy(refused = false) else it }
        )
        next = removeGullakForTx(next, txId)
        if (t.saveAmount > 0) {
            moveToGullak(
                next, t.saveAmount, "save-on-item", t.wallet,
                "${t.title} — saved ${inr(t.saveAmount)}", t.date, txId
            ) ?: state
        } else next
    }
}

/**
 * Edits an expense/income entry and rebuilds its Gullak linkage in the
 * same state, or null when the edit cannot be applied consistently
 * (missing entry, a transfer, or the Gullak transfer cannot be created)
 * — in which case the caller must save nothing.
 *
 * A refused expense keeps exactly one Gullak movement: the full edited
 * amount as a "skip" from the edited wallet on the edited date. Its
 * saveAmount is recorded on the entry but never moved separately, or the
 * saved part would be counted twice. A normal expense moves only its
 * saveAmount ("save-on-item"); the item cost leaves the wallet directly.
 */
internal fun editExpenseTx(
    state: ExpenseState,
    editingId: String,
    title: String,
    amount: Int,
    walletId: String,
    tagId: String,
    date: String,
    note: String,
    itemAmount: Int
): ExpenseState? {
    val editing = state.txs.firstOrNull { it.id == editingId } ?: return null
    if (editing.type == "transfer") return null
    val cleanTitle = title.trim()
    val itemInt = if (editing.type == "expense") itemAmount else 0
    val saveAmount =
        if (editing.type == "expense" && itemInt > 0 && amount > itemInt) amount - itemInt else 0
    var next = removeGullakForTx(state, editing.id)
    next = next.copy(
        txs = next.txs.map {
            if (it.id == editing.id) it.copy(
                title = cleanTitle, amount = amount, wallet = walletId,
                tag = tagId, date = date, note = note.trim(),
                itemAmount = itemInt, saveAmount = saveAmount
            ) else it
        }
    )
    return when {
        editing.refused && editing.type == "expense" -> moveToGullak(
            next, amount, "skip", walletId, "Refused: $cleanTitle", date, editing.id
        )
        saveAmount > 0 -> moveToGullak(
            next, saveAmount, "save-on-item", walletId,
            "$cleanTitle — saved ${inr(saveAmount)}", date, editing.id
        )
        else -> next
    }
}

// ------------------------------------------------------------- shared bits

/** "2026-12-03" -> "3 Dec" (year added when it is not this year). */
private fun prettyDateShort(iso: String): String {
    val parts = iso.split("-")
    if (parts.size != 3) return iso
    val y = parts[0].toIntOrNull() ?: return iso
    val m = parts[1].toIntOrNull() ?: return iso
    val d = parts[2].toIntOrNull() ?: return iso
    val months = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    if (m !in 1..12) return iso
    val thisYear = Calendar.getInstance().get(Calendar.YEAR)
    return if (y == thisYear) "$d ${months[m - 1]}" else "$d ${months[m - 1]} ${y % 100}"
}

private fun monthNameOf(month: String): String {
    val parts = month.split("-")
    if (parts.size != 2) return month
    val y = parts[0].toIntOrNull() ?: return month
    val m = parts[1].toIntOrNull() ?: return month
    if (m !in 1..12) return month
    return try {
        val cal = Calendar.getInstance().apply { set(y, m - 1, 1) }
        SimpleDateFormat("MMMM yyyy", Locale("en", "IN")).format(cal.time)
    } catch (_: Exception) {
        month
    }
}

private fun shiftMonth(month: String, delta: Int): String {
    val parts = month.split("-")
    if (parts.size != 2) return month
    var y = parts[0].toIntOrNull() ?: return month
    var m = (parts[1].toIntOrNull() ?: return month) - 1 + delta
    y += Math.floorDiv(m, 12)
    m = Math.floorMod(m, 12)
    return "%04d-%02d".format(y, m + 1)
}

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
        { _, year, month, day -> onPicked("%04d-%02d-%02d".format(year, month + 1, day)) },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
    ).show()
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = 3.dp, top = 20.dp, bottom = 9.dp)
    )
}

@Composable
private fun TxRowItem(tx: ExpenseTx, state: ExpenseState, onClick: (() -> Unit)? = null) {
    val isTransfer = tx.type == "transfer"
    val g = state.gullakWallet
    val intoGullak = isTransfer && tx.to == g?.id
    val wallet = state.walletById(tx.wallet)
    val tag = state.tagById(tx.tag)
    val route = if (isTransfer) {
        val from = state.walletById(tx.from)?.name ?: ""
        val to = state.walletById(tx.to)?.name ?: ""
        "$from → $to"
    } else ""
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title +
                        (if (tx.saveAmount > 0) "  • saved ${inr(tx.saveAmount)}" else "") +
                        (if (tx.refused) "  • refused" else ""),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = prettyDateShort(tx.date) +
                        (if (isTransfer) " · $route" else (if (wallet != null) " · ${wallet.name}" else "") + (if (tag != null) " · ${tag.name}" else "")) +
                        (if (tx.note.isNotBlank()) " · ${tx.note}" else ""),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
            Text(
                text = (if (tx.type == "income" || intoGullak) "+" else "−") + inr(tx.amount),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (tx.type == "income" || intoGullak) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun BudgetBar(state: ExpenseState, month: String) {
    val st = state.monthStats(month)
    val budget = state.settings.budget
    if (budget <= 0) return
    val pct = (st.spent.toFloat() / budget).coerceIn(0f, 1f)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Monthly budget", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${inr(st.spent)} of ${inr(budget)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { pct },
                modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(99.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
            )
            Text(
                text = if (budget - st.spent >= 0) "${inr(budget - st.spent)} left this month"
                else "${inr(st.spent - budget)} over budget",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 7.dp)
            )
        }
    }
}

@Composable
private fun GullakRingCard(state: ExpenseState, onClick: () -> Unit) {
    val g = state.gullakBalance()
    val goal = state.gullak.goal
    val pct = if (goal > 0) (g.toFloat() / goal).coerceIn(0f, 1f) else 0f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(74.dp)) {
                CircularProgressIndicator(
                    progress = { pct },
                    modifier = Modifier.size(74.dp),
                    strokeWidth = 7.dp,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                )
                Text("${(pct * 100).toInt()}%", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(inr(g), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (goal > 0) "Goal ${inr(goal)}" else "No goal set",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

// ------------------------------------------------------------- tabs

@Composable
private fun ExpenseHomeTab(
    state: ExpenseState,
    onOpenTx: () -> Unit,
    onOpenGullak: () -> Unit,
    onEditTx: (ExpenseTx) -> Unit
) {
    val month = monthOf(todayIso())
    val st = state.monthStats(month)
    val recent = state.txs.sortedWith(
        compareByDescending<ExpenseTx> { it.date }.thenByDescending { it.id }
    ).take(5)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        // Hero: this month spent / received / kept.
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    "THIS MONTH",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )
                Text(
                    inr(st.spent),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    "spent in ${monthNameOf(month)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Received ${inr(st.received)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                    Text(
                        if (st.received - st.spent >= 0) "Kept ${inr(st.received - st.spent)}"
                        else "Overspent ${inr(st.spent - st.received)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f))
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        BudgetBar(state = state, month = month)
        SectionLabel("YOUR PIGGY BANK")
        GullakRingCard(state = state, onClick = onOpenGullak)
        SectionLabel("RECENT")
        if (recent.isEmpty()) {
            Text(
                "Nothing yet.\nTap + to record your first expense.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            recent.forEach { tx -> TxRowItem(tx, state) { onEditTx(tx) } }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onOpenTx, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add expense")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ExpenseGullakTab(
    state: ExpenseState,
    onAdd: () -> Unit,
    onTakeOut: () -> Unit
) {
    val g = state.gullakBalance()
    val goal = state.gullak.goal
    val pct = if (goal > 0) (g.toFloat() / goal).coerceIn(0f, 1f) else 0f
    val by = state.gullakBySource()
    val entries = state.gullak.entries.sortedByDescending { it.ts }.take(12)
    val rows = listOf(
        "self" to "Money I added",
        "skip" to "Spends I skipped",
        "save-on-item" to "Saved on items",
        "refund" to "Refunds and cashback",
        "other" to "Other"
    ).map { (k, label) -> label to (by[k] ?: 0) } +
        (if ((by["reward"] ?: 0) > 0) listOf("Streak rewards" to (by["reward"] ?: 0)) else emptyList()) +
        (if ((by["withdraw"] ?: 0) > 0) listOf("Taken out" to -(by["withdraw"] ?: 0)) else emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(112.dp)) {
                    CircularProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.size(112.dp),
                        strokeWidth = 7.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                    )
                    Text("${(pct * 100).toInt()}%", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("IN THE PIGGY BANK", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                Text(inr(g), fontSize = 38.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (goal > 0) {
                        if (g >= goal) "Goal reached. Raise it in settings."
                        else "${inr(goal - g)} to go"
                    } else "Set a goal in settings",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("Add money") }
            OutlinedButton(onClick = onTakeOut, modifier = Modifier.weight(1f)) { Text("Take out") }
        }
        SectionLabel("WHERE IT CAME FROM")
        rows.forEach { (label, amount) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, fontSize = 13.sp)
                Text(
                    (if (amount < 0) "−" else "") + inr(kotlin.math.abs(amount)),
                    fontSize = 13.sp, fontWeight = FontWeight.Bold
                )
            }
        }
        SectionLabel("PIGGY BANK ACTIVITY")
        if (entries.isEmpty()) {
            Text(
                "The piggy bank is empty.\nSkip one tea and log it above.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            entries.forEach { e ->
                val pos = e.source != "withdraw"
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            e.note.ifBlank { sourceLabel(e.source) },
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${prettyDateShort(e.date)} · ${sourceLabel(e.source)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    Text(
                        (if (pos) "+" else "−") + inr(e.amount),
                        fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        color = if (pos) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ExpenseHistoryTab(
    state: ExpenseState,
    onEditTx: (ExpenseTx) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("all") }
    var walletFilter by remember { mutableStateOf("all") }
    var tagFilter by remember { mutableStateOf("all") }
    val rows = state.txs.sortedWith(
        compareByDescending<ExpenseTx> { it.date }.thenByDescending { it.id }
    ).filter { t ->
        (typeFilter == "all" || t.type == typeFilter) &&
            (walletFilter == "all" ||
                (if (t.type == "transfer") t.from == walletFilter || t.to == walletFilter
                else t.wallet == walletFilter)) &&
            (tagFilter == "all" || t.tag == tagFilter) &&
            (query.isBlank() ||
                ((t.title + " " + t.note).contains(query, ignoreCase = true)))
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DropdownField(
                label = "Type",
                value = typeFilter,
                options = listOf("all" to "All types", "expense" to "Expense", "income" to "Income", "transfer" to "Transfer"),
                onSelect = { typeFilter = it },
                modifier = Modifier.weight(1f)
            )
            DropdownField(
                label = "Wallet",
                value = walletFilter,
                options = listOf("all" to "All wallets") + state.wallets.map { it.id to it.name },
                onSelect = { walletFilter = it },
                modifier = Modifier.weight(1f)
            )
            DropdownField(
                label = "Tag",
                value = tagFilter,
                options = listOf("all" to "All tags") + state.tags.map { it.id to it.name },
                onSelect = { tagFilter = it },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            if (rows.isEmpty()) {
                Text(
                    "Nothing matches these filters.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                rows.forEach { tx -> TxRowItem(tx, state) { onEditTx(tx) } }
            }
            Text(
                "${rows.size} entr${if (rows.size == 1) "y" else "ies"}" +
                    (if (rows.isNotEmpty()) " · tap any record to edit it" else ""),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun ExpenseWalletsTab(
    state: ExpenseState,
    onEditWallet: (String) -> Unit,
    onNewWallet: () -> Unit,
    onMoveMoney: () -> Unit,
    onGullakInfo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Text(
                    "ACROSS ALL WALLETS",
                    fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Text(inr(state.totalMoney()), fontSize = 30.sp, fontWeight = FontWeight.Bold)
            }
        }
        SectionLabel("WALLETS")
        state.wallets.forEach { w ->
            val bal = state.walletBalance(w.id)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp)
                    .clickable {
                        if (w.gullak) onGullakInfo() else onEditWallet(w.id)
                    },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            w.name + if (w.gullak) "  • locked pot" else "",
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Opening ${inr(w.opening)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    Text(inr(bal), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            OutlinedButton(onClick = onNewWallet, modifier = Modifier.weight(1f)) {
                Text("New wallet")
            }
            OutlinedButton(onClick = onMoveMoney, modifier = Modifier.weight(1f)) {
                Text("Move money")
            }
        }
        Text(
            "Balances are worked out from your transactions, never typed by hand — so they cannot drift.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(vertical = 12.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ExpenseSummaryTab(
    state: ExpenseState,
    month: String,
    onMonth: (String) -> Unit
) {
    val context = LocalContext.current
    val st = state.monthStats(month)
    val isCurrent = month == monthOf(todayIso())
    val net = st.received - st.spent
    val cal = Calendar.getInstance().apply {
        set(month.substring(0, 4).toInt(), month.substring(5, 7).toInt() - 1, 1)
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val daysCounted = if (isCurrent) Calendar.getInstance().get(Calendar.DAY_OF_MONTH) else daysInMonth
    val avg = if (daysCounted > 0) st.spent / daysCounted else 0
    val exps = state.txs.filter { it.type == "expense" && !it.refused && monthOf(it.date) == month }
    val biggest = exps.maxByOrNull { if (it.saveAmount > 0 && it.itemAmount > 0) it.itemAmount else it.amount }
    val byTag = exps.groupBy { it.tag ?: "none" }
        .mapValues { (_, list) -> list.sumOf { if (it.saveAmount > 0 && it.itemAmount > 0) it.itemAmount else it.amount } }
        .entries.sortedByDescending { it.value }
    val maxTag = byTag.firstOrNull()?.value ?: 0
    val g = state.gullakBalance()
    val goal = state.gullak.goal
    val gpct = if (goal > 0) (g.toFloat() / goal).coerceIn(0f, 1f) else 0f
    val by = state.gullakBySource()
    val srcRows = listOf(
        "Money I added" to (by["self"] ?: 0),
        "Spends I skipped" to (by["skip"] ?: 0),
        "Saved on items" to (by["save-on-item"] ?: 0),
        "Refunds and cashback" to (by["refund"] ?: 0),
        "Other" to (by["other"] ?: 0)
    ).filter { it.second != 0 } +
        (if ((by["withdraw"] ?: 0) > 0) listOf("Taken out" to -(by["withdraw"] ?: 0)) else emptyList())

    // v1.40.0 (Item 4): no summary export/share buttons here any
    // more — Import / Export / Share live in this app's ⋮ menu
    // (Settings > Apps); Share sends a PDF summary from there.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(4.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(onClick = { onMonth(shiftMonth(month, -1)) }) { Text("‹ Prev") }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        monthNameOf(month),
                        fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                    Text(
                        (if (net < 0) "−" else "") + inr(kotlin.math.abs(net)),
                        fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        if (net >= 0) "kept this month (received − spent)" else "spent more than received",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                    )
                }
                OutlinedButton(
                    onClick = { onMonth(shiftMonth(month, 1)) },
                    enabled = !isCurrent
                ) { Text("Next ›") }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("Spent", inr(st.spent), isRed = true, modifier = Modifier.weight(1f))
            SummaryTile("Received", inr(st.received), isGreen = true, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile("Saved on items", inr(st.savedOnItems), modifier = Modifier.weight(1f))
            SummaryTile("Refused spends", inr(st.refused), modifier = Modifier.weight(1f))
        }
        SectionLabel("AT A GLANCE")
        SummaryInfoRow("Daily average spend", "$daysCounted day${if (daysCounted == 1) "" else "s"} counted", inr(avg))
        SummaryInfoRow("Expenses recorded", "", "${exps.size}")
        biggest?.let { b ->
            SummaryInfoRow(
                "Biggest expense",
                "${b.title} · ${prettyDateShort(b.date)}",
                inr(if (b.saveAmount > 0 && b.itemAmount > 0) b.itemAmount else b.amount)
            )
        }
        BudgetBar(state = state, month = month)
        SectionLabel("SPENT BY TAG")
        if (byTag.isEmpty()) {
            Text("No expenses this month.", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
        } else {
            byTag.forEach { (tagId, amount) ->
                val name = if (tagId == "none") "No tag" else state.tagById(tagId)?.name ?: "No tag"
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${inr(amount)}  ${if (st.spent > 0) (amount * 100 / st.spent) else 0}%",
                            fontSize = 13.sp, fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { if (maxTag > 0) amount.toFloat() / maxTag else 0f },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                    )
                }
            }
        }
        SectionLabel("WALLETS")
        state.wallets.forEach { w ->
            SummaryInfoRow(w.name, "", inr(state.walletBalance(w.id)))
        }
        SectionLabel("PIGGY BANK")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("In the piggy bank", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(inr(g), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                if (goal > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { gpct },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                    )
                    Text(
                        "${(gpct * 100).toInt()}% of ${inr(goal)} goal",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = 7.dp)
                    )
                }
                srcRows.forEach { (label, amount) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f))
                        Text(
                            (if (amount < 0) "−" else "") + inr(kotlin.math.abs(amount)),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    isRed: Boolean = false,
    isGreen: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text(
                label.uppercase(),
                fontSize = 11.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
            Text(
                value,
                fontSize = 19.sp, fontWeight = FontWeight.Bold,
                color = when {
                    isRed -> MaterialTheme.colorScheme.error
                    isGreen -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun SummaryInfoRow(title: String, subtitle: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        }
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

// ------------------------------------------------------------- sheets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownField(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == value }?.second ?: value
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, fontSize = 11.sp) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name, fontSize = 13.sp) },
                    onClick = {
                        onSelect(id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseTxSheet(
    state: ExpenseState,
    editingId: String?,
    initialType: String,
    onSave: (ExpenseState) -> Unit,
    onUpdateState: (ExpenseState) -> Unit,
    onRequestDelete: (ExpenseTx) -> Unit,
    onRequestRefuse: (ExpenseTx) -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val editing = editingId?.let { id -> state.txs.firstOrNull { it.id == id } }
    var type by remember { mutableStateOf(editing?.type ?: initialType) }
    var title by remember { mutableStateOf(editing?.title ?: "") }
    var amount by remember { mutableStateOf(editing?.amount?.toString() ?: "") }
    var itemAmount by remember { mutableStateOf(editing?.itemAmount?.takeIf { it > 0 }?.toString() ?: "") }
    var walletId by remember { mutableStateOf(editing?.wallet ?: state.normalWallets().firstOrNull()?.id ?: "") }
    var tagId by remember { mutableStateOf(editing?.tag ?: state.tags.firstOrNull()?.id ?: "") }
    var date by remember { mutableStateOf(editing?.date ?: todayIso()) }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var fromId by remember { mutableStateOf(editing?.from ?: state.normalWallets().firstOrNull()?.id ?: "") }
    var toId by remember { mutableStateOf(editing?.to ?: state.normalWallets().getOrNull(1)?.id ?: "") }
    var showWalletAdd by remember { mutableStateOf(false) }
    var newWalletName by remember { mutableStateOf("") }
    var newWalletOpening by remember { mutableStateOf("") }
    var showTagAdd by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }

    val amountInt = amount.toIntOrNull() ?: 0
    val itemInt = itemAmount.toIntOrNull() ?: 0
    val saveAmount = if (type == "expense" && itemInt > 0 && amountInt > itemInt) amountInt - itemInt else 0

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // A Gullak system transfer (add / take-out / refused-skip /
    // save-on-item) is never edited directly: its amount, date and route
    // must stay in step with its piggy bank record. A standalone one can
    // be deleted (record removed with it); one born from another entry
    // is changed only through that entry.
    if (editing != null && isSystemGullakTransfer(state, editing)) {
        val linked = gullakEntryForTx(state, editing.id)
        val canDelete = canDeleteExpenseTx(state, editing)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scrollablePopupContent(SHEET_MAX_HEIGHT_FRACTION)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Piggy bank transfer",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${inr(editing.amount)} · ${prettyDateShort(editing.date)}" +
                        (if (editing.note.isNotBlank()) " · ${editing.note}" else ""),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (linked?.srcTxId != null) {
                        "This transfer was created automatically from another entry, " +
                            "so it cannot be edited or deleted here. Edit that entry, " +
                            "or undo its refused/saved status, and this transfer will " +
                            "update with it."
                    } else {
                        "This is a piggy bank transfer, so it cannot be edited here — " +
                            "its amount and date must stay in step with your piggy bank " +
                            "record. You can delete it below and add a fresh one from " +
                            "the Piggy Bank tab."
                    },
                    fontSize = 13.sp
                )
                if (canDelete) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { onRequestDelete(editing) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                Spacer(modifier = Modifier.height(9.dp))
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Close")
                }
            }
        }
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .scrollablePopupContent(SHEET_MAX_HEIGHT_FRACTION)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = when {
                    editing != null -> "Edit entry"
                    type == "transfer" -> "Move money"
                    else -> "New entry"
                },
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (editing == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("expense" to "Expense", "income" to "Income", "transfer" to "Transfer").forEach { (t, label) ->
                        OutlinedButton(
                            onClick = { type = t },
                            modifier = Modifier.weight(1f),
                            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                                containerColor = if (type == t) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else MaterialTheme.colorScheme.surface
                            )
                        ) { Text(label, fontSize = 12.sp) }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (type == "transfer") {
                DropdownField(
                    label = "From",
                    value = fromId,
                    options = state.normalWallets().map { it.id to it.name },
                    onSelect = { fromId = it }
                )
                Spacer(modifier = Modifier.height(8.dp))
                DropdownField(
                    label = "To",
                    value = toId,
                    options = state.normalWallets().map { it.id to it.name },
                    onSelect = { toId = it }
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text("Amount") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { showDatePicker(context, date) { date = it } }) {
                    Text(prettyDateShort(date))
                }
            } else {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What was it") },
                    placeholder = { Text("e.g. Tea packet") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text(if (type == "income") "Amount received" else "Amount you are recording") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == "expense") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = itemAmount,
                        onValueChange = { itemAmount = it.filter { c -> c.isDigit() } },
                        label = { Text("Item amount — what it actually cost (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (editing?.refused == true && amountInt > 0) {
                        // Refused: the full amount moves as a skipped spend;
                        // the saved part is never moved a second time.
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "${inr(amountInt)} will stay in your piggy bank as a refused spend",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (saveAmount > 0) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "${inr(saveAmount)} will go to your piggy bank automatically",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DropdownField(
                        label = "Wallet",
                        value = walletId,
                        options = state.normalWallets().map { it.id to it.name },
                        onSelect = { walletId = it },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = { showWalletAdd = !showWalletAdd }) { Text("+ New") }
                }
                if (showWalletAdd) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newWalletName,
                        onValueChange = { newWalletName = it },
                        label = { Text("Wallet name — e.g. SBI") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newWalletOpening,
                        onValueChange = { newWalletOpening = it.filter { c -> c.isDigit() } },
                        label = { Text("Opening balance (0)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val name = newWalletName.trim()
                            if (name.isBlank()) {
                                onToast("Give the wallet a name")
                                return@Button
                            }
                            if (state.wallets.any { it.name.equals(name, ignoreCase = true) }) {
                                onToast("That wallet already exists")
                                return@Button
                            }
                            val w = ExpenseWallet(
                                id = uid("w"), name = name,
                                opening = newWalletOpening.toIntOrNull() ?: 0
                            )
                            onUpdateState(state.copy(wallets = state.wallets + w))
                            walletId = w.id
                            newWalletName = ""
                            newWalletOpening = ""
                            showWalletAdd = false
                            onToast("Wallet added")
                        }) { Text("Add wallet") }
                        OutlinedButton(onClick = { showWalletAdd = false }) { Text("Cancel") }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DropdownField(
                        label = "Tag",
                        value = tagId,
                        options = state.tags.map { it.id to it.name },
                        onSelect = { tagId = it },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = { showTagAdd = !showTagAdd }) { Text("+ New") }
                }
                if (showTagAdd) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it },
                        label = { Text("Tag name — e.g. Recharge") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val name = newTagName.trim()
                            if (name.isBlank()) {
                                onToast("Give the tag a name")
                                return@Button
                            }
                            if (state.tags.any { it.name.equals(name, ignoreCase = true) }) {
                                onToast("That tag already exists")
                                return@Button
                            }
                            val t = ExpenseTag(id = uid("g"), name = name)
                            onUpdateState(state.copy(tags = state.tags + t))
                            tagId = t.id
                            newTagName = ""
                            showTagAdd = false
                            onToast("Tag added")
                        }) { Text("Add tag") }
                        OutlinedButton(onClick = { showTagAdd = false }) { Text("Cancel") }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { showDatePicker(context, date) { date = it } }) {
                    Text(prettyDateShort(date))
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    if (type == "transfer") {
                        if (amountInt <= 0) {
                            onToast("Enter an amount")
                            return@Button
                        }
                        if (fromId == toId) {
                            onToast("Pick two different wallets")
                            return@Button
                        }
                        // Only normal wallets here — piggy bank transfers
                        // are system transfers and never reach this save.
                        if (state.normalWallets().none { it.id == fromId } ||
                            state.normalWallets().none { it.id == toId }
                        ) {
                            onToast("Pick two wallets")
                            return@Button
                        }
                        if (editing != null) {
                            val next = state.copy(
                                txs = state.txs.map {
                                    if (it.id == editing.id) it.copy(
                                        amount = amountInt, from = fromId, to = toId, date = date
                                    ) else it
                                }
                            )
                            onSave(next)
                        } else {
                            val tx = ExpenseTx(
                                id = uid("t"), type = "transfer", title = "Wallet transfer",
                                amount = amountInt, from = fromId, to = toId, date = date
                            )
                            onSave(state.copy(txs = state.txs + tx))
                        }
                        onToast("Money moved")
                        return@Button
                    }
                    if (title.isBlank()) {
                        onToast("Give it a name")
                        return@Button
                    }
                    if (amountInt <= 0) {
                        onToast("Enter a valid amount")
                        return@Button
                    }
                    if (walletId.isBlank()) {
                        onToast("Pick a wallet")
                        return@Button
                    }
                    if (type == "expense" && itemInt > amountInt) {
                        onToast("Item amount cannot be more than what you recorded")
                        return@Button
                    }
                    if (editing != null) {
                        // Rebuilds the refused-skip / save-on-item Gullak
                        // transfer with the edited values, or nothing.
                        val next = editExpenseTx(
                            state, editing.id, title, amountInt, walletId,
                            tagId, date, note, itemInt
                        )
                        if (next == null) {
                            onToast("Could not update — check the wallet and try again")
                            return@Button
                        }
                        onSave(next)
                        onToast("Updated")
                    } else {
                        val tx = ExpenseTx(
                            id = uid("t"), type = type, title = title.trim(),
                            amount = amountInt, wallet = walletId, tag = tagId, date = date,
                            note = note.trim(), itemAmount = itemInt, saveAmount = saveAmount
                        )
                        var next = state.copy(txs = state.txs + tx)
                        if (saveAmount > 0) {
                            val moved = moveToGullak(
                                next, saveAmount, "save-on-item", walletId,
                                "${title.trim()} — saved ${inr(saveAmount)}", date, tx.id
                            )
                            if (moved == null) {
                                onToast("Could not save — check the wallet and try again")
                                return@Button
                            }
                            next = moved
                        }
                        onSave(next)
                        if (saveAmount > 0) onToast("${inr(saveAmount)} saved into your piggy bank")
                        else onToast("Saved")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (type == "transfer") "Move money" else "Save") }

            if (editing != null && editing.type != "transfer") {
                Spacer(modifier = Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    // Only an expense can be refused.
                    if (editing.type == "expense") {
                        OutlinedButton(
                            onClick = { onRequestRefuse(editing) },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (editing.refused) "Undo refuse" else "Mark refused", fontSize = 13.sp) }
                    }
                    OutlinedButton(
                        onClick = { onRequestDelete(editing) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Delete", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            if (editing != null && editing.type == "transfer") {
                // Manual wallet transfer (piggy bank transfers returned
                // earlier): deleting it touches no Gullak record.
                Spacer(modifier = Modifier.height(9.dp))
                OutlinedButton(
                    onClick = { onRequestDelete(editing) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Delete", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(modifier = Modifier.height(9.dp))
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseGullakSheet(
    state: ExpenseState,
    mode: String,
    onSave: (ExpenseState) -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("self") }
    var walletId by remember { mutableStateOf(state.normalWallets().firstOrNull()?.id ?: "") }
    var note by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val methods = listOf(
        "self" to "I put it in myself",
        "skip" to "A spend I skipped",
        "save-on-item" to "Saved on an item",
        "refund" to "Refund or cashback",
        "other" to "Something else"
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .scrollablePopupContent(SHEET_MAX_HEIGHT_FRACTION)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                if (mode == "add") "Add to piggy bank" else "Take out of piggy bank",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it.filter { c -> c.isDigit() } },
                label = { Text("Amount") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (mode == "add") {
                DropdownField(
                    label = "Where it came from",
                    value = method,
                    options = methods,
                    onSelect = { method = it }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            DropdownField(
                label = if (mode == "add") "Move it from" else "Move it into",
                value = walletId,
                options = state.normalWallets().map { it.id to it.name },
                onSelect = { walletId = it }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Skipped tea") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    val amt = amount.toIntOrNull() ?: 0
                    if (amt <= 0) {
                        onToast("Enter an amount")
                        return@Button
                    }
                    if (mode == "add") {
                        val next = moveToGullak(
                            state, amt, method, walletId,
                            note.trim().ifBlank { sourceLabel(method) }, todayIso()
                        )
                        if (next == null) {
                            onToast("Could not add to piggy bank")
                            return@Button
                        }
                        onSave(next)
                        onToast("${inr(amt)} added to your piggy bank")
                    } else {
                        if (amt > state.gullakBalance()) {
                            onToast("The piggy bank does not have that much")
                            return@Button
                        }
                        val next = takeFromGullak(
                            state, amt, walletId,
                            note.trim().ifBlank { "Taken out" }, todayIso()
                        )
                        if (next == null) {
                            onToast("Could not take out")
                            return@Button
                        }
                        onSave(next)
                        onToast("${inr(amt)} taken out")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (mode == "add") "Add to piggy bank" else "Take out") }
            Spacer(modifier = Modifier.height(9.dp))
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseWalletSheet(
    state: ExpenseState,
    walletId: String?,
    onSave: (ExpenseState) -> Unit,
    onRequestDelete: (ExpenseWallet) -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    val editing = walletId?.let { id -> state.wallets.firstOrNull { it.id == id } }
    var name by remember { mutableStateOf(editing?.name ?: "") }
    var opening by remember { mutableStateOf(editing?.opening?.toString() ?: "") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .scrollablePopupContent(SHEET_MAX_HEIGHT_FRACTION)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                if (editing != null) "Edit wallet" else "New wallet",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                placeholder = { Text("e.g. UPI / SBI") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = opening,
                onValueChange = { opening = it.filter { c -> c.isDigit() } },
                label = { Text("Opening balance") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isBlank()) {
                        onToast("Give the wallet a name")
                        return@Button
                    }
                    if (editing != null) {
                        onSave(
                            state.copy(
                                wallets = state.wallets.map {
                                    if (it.id == editing.id) it.copy(
                                        name = trimmed,
                                        opening = opening.toIntOrNull() ?: 0
                                    ) else it
                                }
                            )
                        )
                    } else {
                        onSave(
                            state.copy(
                                wallets = state.wallets + ExpenseWallet(
                                    id = uid("w"), name = trimmed,
                                    opening = opening.toIntOrNull() ?: 0
                                )
                            )
                        )
                    }
                    onToast("Wallet saved")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save wallet") }
            if (editing != null) {
                Spacer(modifier = Modifier.height(9.dp))
                OutlinedButton(
                    onClick = {
                        val used = state.txs.any {
                            it.wallet == editing.id || it.from == editing.id || it.to == editing.id
                        }
                        if (used) {
                            onToast("This wallet has entries — delete those first")
                            return@OutlinedButton
                        }
                        onRequestDelete(editing)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Delete wallet", color = MaterialTheme.colorScheme.error) }
            }
            Spacer(modifier = Modifier.height(9.dp))
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseSettingsSheet(
    state: ExpenseState,
    onSave: (ExpenseState) -> Unit,
    onRequestReset: () -> Unit,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var budget by remember { mutableStateOf(state.settings.budget.takeIf { it > 0 }?.toString() ?: "") }
    var goal by remember { mutableStateOf(state.gullak.goal.takeIf { it > 0 }?.toString() ?: "") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .scrollablePopupContent(SHEET_MAX_HEIGHT_FRACTION)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                "Settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = budget,
                onValueChange = { budget = it.filter { c -> c.isDigit() } },
                label = { Text("Monthly budget (₹, 0 = no budget)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it.filter { c -> c.isDigit() } },
                label = { Text("Piggy bank goal (₹)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "The honest version. Money only enters the piggy bank by moving from one of your wallets. Nothing is invented. Sources are tracked separately — self, skipped spends, saved on items, refunds — so the breakdown always tells you where each rupee actually came from.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    onSave(
                        state.copy(
                            settings = state.settings.copy(budget = budget.toIntOrNull() ?: 0),
                            gullak = state.gullak.copy(goal = goal.toIntOrNull() ?: 0)
                        )
                    )
                    onToast("Settings saved")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save settings") }

            // v1.40.0 (Item 4): backup download/share/restore moved to
            // this app's ⋮ menu (Settings > Apps) as Import (merge,
            // never overwrite) / Export (JSON) / Share (PDF). The old
            // "Replace everything?" restore is gone on purpose.
            Spacer(modifier = Modifier.height(9.dp))
            OutlinedButton(
                onClick = onRequestReset,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Reset everything", color = MaterialTheme.colorScheme.error) }
            Spacer(modifier = Modifier.height(9.dp))
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close")
            }
            Text(
                "Expense Tracker · Works fully offline · No account · Nothing leaves this phone",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                modifier = Modifier.padding(top = 14.dp)
            )
        }
    }
}
