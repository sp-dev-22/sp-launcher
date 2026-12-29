package com.example

import com.example.data.model.ExpenseState
import com.example.data.model.ExpenseTx
import com.example.data.model.ExpenseWallet
import com.example.data.model.gullakBalance
import com.example.data.model.walletBalance
import com.example.ui.screens.canDeleteExpenseTx
import com.example.ui.screens.deleteExpenseTx
import com.example.ui.screens.editExpenseTx
import com.example.ui.screens.isSystemGullakTransfer
import com.example.ui.screens.moveToGullak
import com.example.ui.screens.toggleRefuseExpense
import com.example.util.AutoBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * v1.44.0 safety batch, pure-logic checks: Expense Gullak integrity
 * (refused edit, system-transfer delete rules) and auto-backup file-name
 * recognition / retention. No emulator needed.
 */
class SafetyBatchLogicTest {

    private fun baseState(): ExpenseState = ExpenseState(
        wallets = listOf(
            ExpenseWallet(id = "w_cash", name = "Cash", opening = 1000),
            ExpenseWallet(id = "w_upi", name = "UPI", opening = 2000),
            ExpenseWallet(id = "w_gullak", name = "Piggy Bank", gullak = true)
        ),
        txs = listOf(
            ExpenseTx(
                id = "t1", type = "expense", title = "Tea", amount = 200,
                wallet = "w_cash", date = "2026-12-01",
                itemAmount = 150, saveAmount = 50
            )
        )
    )

    @Test
    fun editingRefusedExpense_recreatesSkipForFullEditedAmountOnly() {
        // Refuse first: full 200 moves to the Gullak as a skip, the 50
        // saveAmount is not moved separately.
        val refused = toggleRefuseExpense(baseState(), "t1")
        assertEquals(1, refused.gullak.entries.size)
        assertEquals("skip", refused.gullak.entries[0].source)
        assertEquals(200, refused.gullakBalance())
        assertEquals(800, refused.walletBalance("w_cash"))

        // Edit amount/wallet/date/title while refused: exactly one skip
        // transfer, for the full new amount from the new wallet.
        val edited = editExpenseTx(
            refused, "t1", "Coffee", 300, "w_upi", "g_food",
            "2026-12-05", "", 200
        )!!
        val tx = edited.txs.first { it.id == "t1" }
        assertTrue(tx.refused)
        assertEquals(300, tx.amount)
        assertEquals(100, tx.saveAmount)
        assertEquals(1, edited.gullak.entries.size)
        val entry = edited.gullak.entries[0]
        assertEquals("skip", entry.source)
        assertEquals(300, entry.amount)
        assertEquals("2026-12-05", entry.date)
        assertEquals("t1", entry.srcTxId)
        assertEquals("Refused: Coffee", entry.note)
        val transfer = edited.txs.first { it.id == entry.txId }
        assertEquals("w_upi", transfer.from)
        assertEquals("w_gullak", transfer.to)
        assertEquals(300, transfer.amount)
        assertEquals("2026-12-05", transfer.date)
        // Balances: cash untouched again, UPI down the full 300, Gullak 300.
        assertEquals(1000, edited.walletBalance("w_cash"))
        assertEquals(1700, edited.walletBalance("w_upi"))
        assertEquals(300, edited.gullakBalance())
    }

    @Test
    fun editingNormalExpense_movesOnlySaveAmount() {
        val edited = editExpenseTx(
            baseState(), "t1", "Tea", 500, "w_cash", "g_food",
            "2026-12-02", "", 400
        )!!
        assertEquals(1, edited.gullak.entries.size)
        assertEquals("save-on-item", edited.gullak.entries[0].source)
        assertEquals(100, edited.gullakBalance())
        // Item cost 400 leaves directly, saved 100 moves to the Gullak.
        assertEquals(500, edited.walletBalance("w_cash"))
    }

    @Test
    fun unrefusing_restoresSaveOnItemOnly() {
        val refused = toggleRefuseExpense(baseState(), "t1")
        val back = toggleRefuseExpense(refused, "t1")
        assertEquals(1, back.gullak.entries.size)
        assertEquals("save-on-item", back.gullak.entries[0].source)
        assertEquals(50, back.gullakBalance())
        assertEquals(800, back.walletBalance("w_cash"))
    }

    @Test
    fun systemTransfer_cannotBeDeletedAlone_butSourceDeleteCleansUp() {
        val refused = toggleRefuseExpense(baseState(), "t1")
        val transfer = refused.txs.first { it.type == "transfer" }
        assertTrue(isSystemGullakTransfer(refused, transfer))
        assertFalse(canDeleteExpenseTx(refused, transfer))
        // Deleting the transfer alone changes nothing.
        assertEquals(refused, deleteExpenseTx(refused, transfer.id))
        // Deleting the source expense removes entry and transfer with it.
        val cleaned = deleteExpenseTx(refused, "t1")
        assertTrue(cleaned.txs.isEmpty())
        assertTrue(cleaned.gullak.entries.isEmpty())
        assertEquals(1000, cleaned.walletBalance("w_cash"))
        assertEquals(0, cleaned.gullakBalance())
    }

    @Test
    fun standaloneGullakTransfer_canBeDeletedWithItsEntry() {
        val added = moveToGullak(
            baseState(), 250, "self", "w_cash", "Added", "2026-12-03"
        )!!
        val transfer = added.txs.first { it.type == "transfer" }
        assertTrue(isSystemGullakTransfer(added, transfer))
        assertTrue(canDeleteExpenseTx(added, transfer))
        val cleaned = deleteExpenseTx(added, transfer.id)
        assertTrue(cleaned.gullak.entries.isEmpty())
        assertEquals(0, cleaned.gullakBalance())
        // Back to just the tea item cost (150) out of cash.
        assertEquals(850, cleaned.walletBalance("w_cash"))
    }

    @Test
    fun manualWalletTransfer_isNotSystemGullak() {
        val state = baseState().copy(
            txs = baseState().txs + ExpenseTx(
                id = "t9", type = "transfer", title = "Wallet transfer",
                amount = 100, from = "w_cash", to = "w_upi", date = "2026-12-03"
            )
        )
        val transfer = state.txs.first { it.id == "t9" }
        assertFalse(isSystemGullakTransfer(state, transfer))
        assertTrue(canDeleteExpenseTx(state, transfer))
    }

    @Test
    fun editWithMissingWallet_failsWithoutSaving() {
        val refused = toggleRefuseExpense(baseState(), "t1")
        assertNull(
            editExpenseTx(
                refused, "t1", "Tea", 300, "w_missing", "g_food",
                "2026-12-05", "", 0
            )
        )
    }

    // ------------------------------------------------------ auto-backup

    @Test
    fun backupNames_recognisedStrictly() {
        assertEquals("2026-12-29", AutoBackup.backupDateOf("sp-launcher-backup-2026-12-29.zip"))
        assertEquals("2026-12-29", AutoBackup.backupDateOf("sp-launcher-backup-2026-12-29.json"))
        assertEquals(
            "2026-12-29",
            AutoBackup.backupDateOf("sp-launcher-backup-2026-12-29-m3x9-abc123.zip")
        )
        assertNull(AutoBackup.backupDateOf("sp-launcher-backup-2026-02-30.zip"))
        assertNull(AutoBackup.backupDateOf("sp-launcher-backup-2026-12-29.zip.part"))
        assertNull(AutoBackup.backupDateOf("my-backup-2026-12-29.zip"))
        assertNull(AutoBackup.backupDateOf("sp-launcher-backup-final.zip"))
        assertNull(AutoBackup.backupDateOf("photo.jpg"))
        assertTrue(AutoBackup.isAutoBackupTemp("sp-launcher-backup-2026-12-29-m3x9-abc123.zip.part"))
        assertFalse(AutoBackup.isAutoBackupTemp("sp-launcher-backup-2026-12-29.zip"))
    }

    @Test
    fun retention_deletesOnlyAfterSuccessRules() {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = "2026-12-29"
        val keepFrom = fmt.parse(today)!!.time - 7L * 24 * 60 * 60 * 1000
        val finalName = "sp-launcher-backup-2026-12-29-m3x9-abc123.zip"
        // The verified final file itself is kept.
        assertFalse(AutoBackup.shouldDeleteAfterSuccess(finalName, today, keepFrom, finalName))
        // Today's older backup and stale temp files go.
        assertTrue(
            AutoBackup.shouldDeleteAfterSuccess(
                "sp-launcher-backup-2026-12-29.zip", today, keepFrom, finalName
            )
        )
        assertTrue(
            AutoBackup.shouldDeleteAfterSuccess(
                "sp-launcher-backup-2026-12-28-m1-a.zip.part", today, keepFrom, finalName
            )
        )
        // Inside retention stays, past retention goes.
        assertFalse(
            AutoBackup.shouldDeleteAfterSuccess(
                "sp-launcher-backup-2026-12-25.zip", today, keepFrom, finalName
            )
        )
        assertTrue(
            AutoBackup.shouldDeleteAfterSuccess(
                "sp-launcher-backup-2026-12-20.zip", today, keepFrom, finalName
            )
        )
        assertTrue(
            AutoBackup.shouldDeleteAfterSuccess(
                "sp-launcher-backup-2026-12-20.json", today, keepFrom, finalName
            )
        )
        // Unrelated files are never deleted.
        assertFalse(AutoBackup.shouldDeleteAfterSuccess("photo.jpg", today, keepFrom, finalName))
        assertFalse(
            AutoBackup.shouldDeleteAfterSuccess(
                "sp-launcher-backup-notes.zip", today, keepFrom, finalName
            )
        )
    }
}
