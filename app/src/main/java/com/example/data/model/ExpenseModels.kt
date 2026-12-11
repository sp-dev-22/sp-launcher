package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Expense Manager — native from v1.28.0 (was the "Pink Penny" offline HTML
 * app in a WebView in v1.27.0). Pocket-money tracking: wallets, expense /
 * income / transfer entries, tags, and a Gullak (savings pot) that money
 * only ever enters by moving from a wallet — never invented.
 *
 * Storage is the same JSON shape the HTML app used under localStorage key
 * `pinkpenny_v3`, kept in SharedPreferences, so an old WebView backup
 * imports and exports byte-for-byte the same way, and the one-time
 * migration from the WebView is a plain copy of that string. Dates are
 * ISO "yyyy-MM-dd" strings.
 *
 * Balances are always worked out from the transactions, never typed by
 * hand — so they cannot drift. That is the rule the HTML app lived by,
 * and the native code keeps it: [walletBalance] derives everything.
 */
data class ExpenseWallet(
    val id: String = "w" + UUID.randomUUID().toString(),
    val name: String,
    val opening: Int = 0,
    /** True only for the Gullak pot wallet. */
    val gullak: Boolean = false
)

data class ExpenseTag(
    val id: String = "g" + UUID.randomUUID().toString(),
    val name: String
)

/** type: "expense" | "income" | "transfer". */
data class ExpenseTx(
    val id: String = "t" + UUID.randomUUID().toString(),
    val type: String,
    val title: String,
    val amount: Int = 0,
    /** Wallet for expense/income; null for transfers (uses [from]/[to]). */
    val wallet: String? = null,
    val tag: String? = null,
    /** ISO "yyyy-MM-dd". */
    val date: String,
    val note: String = "",
    /** What the item actually cost (expense only, optional). */
    val itemAmount: Int = 0,
    /** amount - itemAmount when the recorded amount was more (expense only). */
    val saveAmount: Int = 0,
    /** A refused expense does not come out of its wallet. */
    val refused: Boolean = false,
    /** Transfer source wallet id. */
    val from: String? = null,
    /** Transfer destination wallet id. */
    val to: String? = null,
    /** Transfer reason ("withdraw", "self", "skip", "save-on-item", ...). */
    val source: String? = null
)

/** One Gullak movement. source: self | skip | save-on-item | refund | other | reward | withdraw. */
data class GullakEntry(
    val id: String = "g" + UUID.randomUUID().toString(),
    val txId: String? = null,
    val srcTxId: String? = null,
    val date: String,
    val amount: Int = 0,
    val source: String,
    val note: String = "",
    val ts: Long = System.currentTimeMillis()
)

data class ExpenseSettings(
    val budget: Int = 0,
    /** The HTML app also had its own light/dark theme; native follows the launcher theme. */
    val theme: String = "light"
)

data class ExpenseGullak(
    val goal: Int = 3000,
    val entries: List<GullakEntry> = emptyList()
)

data class ExpenseState(
    val settings: ExpenseSettings = ExpenseSettings(),
    val wallets: List<ExpenseWallet> = listOf(
        ExpenseWallet(id = "w_cash", name = "Cash"),
        ExpenseWallet(id = "w_upi", name = "UPI / Bank"),
        ExpenseWallet(id = "w_gullak", name = "Piggy Bank", gullak = true)
    ),
    val tags: List<ExpenseTag> = listOf(
        ExpenseTag(id = "g_food", name = "Food"),
        ExpenseTag(id = "g_travel", name = "Travel"),
        ExpenseTag(id = "g_study", name = "Study"),
        ExpenseTag(id = "g_fun", name = "Fun"),
        ExpenseTag(id = "g_other", name = "Other")
    ),
    val txs: List<ExpenseTx> = emptyList(),
    val gullak: ExpenseGullak = ExpenseGullak()
) {
    val gullakWallet: ExpenseWallet? get() = wallets.firstOrNull { it.gullak }
    fun normalWallets(): List<ExpenseWallet> = wallets.filter { !it.gullak }
    fun walletById(id: String?): ExpenseWallet? = wallets.firstOrNull { it.id == id }
    fun tagById(id: String?): ExpenseTag? = tags.firstOrNull { it.id == id }
}

/** The part of an expense that really left the wallet (item cost, not the recorded amount). */
fun ExpenseTx.realAmount(): Int =
    if (type == "expense" && saveAmount > 0 && itemAmount > 0) itemAmount else amount

/** Balance of one wallet, derived from opening + transactions. Never typed. */
fun ExpenseState.walletBalance(walletId: String): Int {
    val w = walletById(walletId) ?: return 0
    var b = w.opening
    for (t in txs) {
        if (t.type == "transfer") {
            if (t.from == walletId) b -= t.amount
            if (t.to == walletId) b += t.amount
            continue
        }
        if (t.refused) continue
        if (t.type == "income" && t.wallet == walletId) b += t.amount
        if (t.type == "expense" && t.wallet == walletId) b -= t.realAmount()
    }
    return b
}

fun ExpenseState.gullakBalance(): Int {
    val g = gullakWallet ?: return 0
    return walletBalance(g.id)
}

fun ExpenseState.totalMoney(): Int = wallets.sumOf { walletBalance(it.id) }

fun ExpenseState.liquidMoney(): Int = normalWallets().sumOf { walletBalance(it.id) }

data class MonthStats(
    val spent: Int,
    val received: Int,
    val savedOnItems: Int,
    val refused: Int
)

/** "2026-12" for a "2026-12-03" date. */
fun monthOf(dateIso: String): String = dateIso.take(7)

fun ExpenseState.monthStats(month: String): MonthStats {
    var spent = 0
    var got = 0
    var saved = 0
    var refused = 0
    for (t in txs) {
        if (monthOf(t.date) != month) continue
        if (t.type == "expense") {
            if (t.refused) {
                refused += t.amount
                continue
            }
            spent += t.realAmount()
            if (t.saveAmount > 0) saved += t.saveAmount
        }
        if (t.type == "income") got += t.amount
    }
    return MonthStats(spent, got, saved, refused)
}

/** Gullak totals by source (withdraw counts negative in the caller's display). */
fun ExpenseState.gullakBySource(): Map<String, Int> {
    val out = mutableMapOf<String, Int>()
    for (e in gullak.entries) {
        out[e.source] = (out[e.source] ?: 0) + e.amount
    }
    return out
}

fun sourceLabel(source: String): String = when (source) {
    "self" -> "money I added"
    "skip" -> "a skipped spend"
    "save-on-item" -> "saved on an item"
    "refund" -> "a refund"
    "other" -> "other"
    "reward" -> "a streak reward"
    "withdraw" -> "taken out"
    else -> "piggy bank"
}

fun uid(prefix: String): String =
    prefix + System.currentTimeMillis().toString(36) +
        UUID.randomUUID().toString().replace("-", "").take(4)

// ------------------------------------------------------------- JSON
// The stored shape is the HTML app's `pinkpenny_v3` object, so an export
// from the old WebView app imports here unchanged, and vice versa.

fun ExpenseState.toJson(): JSONObject = JSONObject().apply {
    put("v", 3)
    put("settings", JSONObject().apply {
        put("theme", settings.theme)
        put("budget", settings.budget)
    })
    val wArr = JSONArray()
    wallets.forEach { w ->
        wArr.put(JSONObject().apply {
            put("id", w.id)
            put("name", w.name)
            put("opening", w.opening)
            put("gullak", w.gullak)
        })
    }
    put("wallets", wArr)
    val tArr = JSONArray()
    tags.forEach { t ->
        tArr.put(JSONObject().apply {
            put("id", t.id)
            put("name", t.name)
        })
    }
    put("tags", tArr)
    val txArr = JSONArray()
    txs.forEach { t ->
        txArr.put(JSONObject().apply {
            put("id", t.id)
            put("type", t.type)
            put("title", t.title)
            put("amount", t.amount)
            if (t.wallet != null) put("wallet", t.wallet)
            if (t.tag != null) put("tag", t.tag)
            put("date", t.date)
            put("note", t.note)
            put("itemAmount", t.itemAmount)
            put("saveAmount", t.saveAmount)
            put("refused", t.refused)
            if (t.from != null) put("from", t.from)
            if (t.to != null) put("to", t.to)
            if (t.source != null) put("source", t.source)
        })
    }
    put("txs", txArr)
    put("gullak", JSONObject().apply {
        put("goal", gullak.goal)
        val eArr = JSONArray()
        gullak.entries.forEach { e ->
            eArr.put(JSONObject().apply {
                put("id", e.id)
                if (e.txId != null) put("txId", e.txId)
                if (e.srcTxId != null) put("srcTxId", e.srcTxId)
                put("date", e.date)
                put("amount", e.amount)
                put("source", e.source)
                put("note", e.note)
                put("ts", e.ts)
            })
        }
        put("entries", eArr)
    })
}

fun parseExpenseState(raw: String?): ExpenseState? {
    if (raw.isNullOrBlank()) return null
    return try {
        val p = JSONObject(raw)
        if (!p.has("txs")) return null
        val defaults = ExpenseState()
        val settingsObj = p.optJSONObject("settings")
        val settings = ExpenseSettings(
            budget = settingsObj?.optInt("budget", 0) ?: 0,
            theme = settingsObj?.optString("theme", "light") ?: "light"
        )
        val wallets = mutableListOf<ExpenseWallet>()
        p.optJSONArray("wallets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                wallets.add(
                    ExpenseWallet(
                        id = o.optString("id", "").ifBlank { uid("w") },
                        name = o.optString("name", "Wallet"),
                        opening = o.optInt("opening", 0),
                        gullak = o.optBoolean("gullak", false)
                    )
                )
            }
        }
        val tags = mutableListOf<ExpenseTag>()
        p.optJSONArray("tags")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                tags.add(
                    ExpenseTag(
                        id = o.optString("id", "").ifBlank { uid("g") },
                        name = o.optString("name", "Tag")
                    )
                )
            }
        }
        val txs = mutableListOf<ExpenseTx>()
        p.optJSONArray("txs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                txs.add(
                    ExpenseTx(
                        id = o.optString("id", "").ifBlank { uid("t") },
                        type = o.optString("type", "expense"),
                        title = o.optString("title", ""),
                        amount = o.optInt("amount", 0),
                        wallet = o.optString("wallet", "").ifBlank { null },
                        tag = o.optString("tag", "").ifBlank { null },
                        date = o.optString("date", todayIso()),
                        note = o.optString("note", ""),
                        itemAmount = o.optInt("itemAmount", 0),
                        saveAmount = o.optInt("saveAmount", 0),
                        refused = o.optBoolean("refused", false),
                        from = o.optString("from", "").ifBlank { null },
                        to = o.optString("to", "").ifBlank { null },
                        source = o.optString("source", "").ifBlank { null }
                    )
                )
            }
        }
        val gullakObj = p.optJSONObject("gullak")
        val entries = mutableListOf<GullakEntry>()
        gullakObj?.optJSONArray("entries")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                entries.add(
                    GullakEntry(
                        id = o.optString("id", "").ifBlank { uid("g") },
                        txId = o.optString("txId", "").ifBlank { null },
                        srcTxId = o.optString("srcTxId", "").ifBlank { null },
                        date = o.optString("date", todayIso()),
                        amount = o.optInt("amount", 0),
                        source = o.optString("source", "self"),
                        note = o.optString("note", ""),
                        ts = o.optLong("ts", System.currentTimeMillis())
                    )
                )
            }
        }
        ExpenseState(
            settings = settings,
            wallets = wallets.ifEmpty { defaults.wallets },
            tags = tags.ifEmpty { defaults.tags },
            txs = txs,
            gullak = ExpenseGullak(
                goal = gullakObj?.optInt("goal", 3000) ?: 3000,
                entries = entries
            )
        )
    } catch (_: Exception) {
        null
    }
}

/** "₹1,234" — Indian grouping, no decimals, like the HTML app. */
fun inr(amount: Int): String {
    val neg = amount < 0
    val s = Math.abs(amount).toString()
    val grouped = StringBuilder()
    var i = s.length
    var first = true
    while (i > 0) {
        val take = if (first) 3 else 2
        val start = maxOf(0, i - take)
        if (grouped.isNotEmpty()) grouped.insert(0, ",")
        grouped.insert(0, s.substring(start, i))
        i = start
        first = false
    }
    return (if (neg) "-₹" else "₹") + grouped.toString()
}
