package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

/**
 * Mobile Recharge Manager — native from v1.28.0 (was an offline HTML app
 * in a WebView in v1.27.0). One record per family member / SIM: the plan
 * amount, its validity in days, and the start/end dates — any two of the
 * three fill in the third. Every recharge is kept in [history], newest
 * last, so the last 10 are shown per member.
 *
 * Storage is the same JSON shape the HTML app used under localStorage key
 * `family_recharge_v2` (a JSON array of members), kept in SharedPreferences
 * so an old WebView backup imports and exports byte-for-byte the same way.
 * Dates are ISO "yyyy-MM-dd" strings, local dates, exactly as the HTML
 * app stored them.
 */
data class RechargeHistoryEntry(
    val start: String? = null,
    val end: String? = null,
    val amount: Int = 0,
    val validityDays: Int = 28
)

data class RechargeMember(
    val id: String = "m" + UUID.randomUUID().toString(),
    val name: String,
    val amount: Int = 0,
    /** Validity in days. */
    val validityDays: Int = 28,
    /** ISO "yyyy-MM-dd" or null when no dates are set yet. */
    val start: String? = null,
    val end: String? = null,
    val note: String = "",
    /**
     * v1.30.0: notify 1 day before and on the day this plan's validity
     * ends. Default ON — old stored plans (no key) get reminders too.
     */
    val validityReminder: Boolean = true,
    val history: List<RechargeHistoryEntry> = emptyList()
)

/** Days from today until [member]'s plan ends; null when no end date is set. */
fun RechargeMember.daysLeft(todayIso: String = todayIso()): Int? {
    val end = end ?: return null
    return diffDaysIso(todayIso, end)
}

/** The HTML app's estimate: amount / validity * 30, rounded. */
fun RechargeMember.monthlyEstimate(): Int {
    val v = validityDays.takeIf { it > 0 } ?: 28
    return Math.round(amount.toFloat() / v * 30)
}

/** Fraction of the current validity used, 0..1, for the progress bar. */
fun RechargeMember.usedFraction(todayIso: String = todayIso()): Float {
    val s = start ?: return 0f
    val e = end ?: return 0f
    val total = diffDaysIso(s, e) ?: return 0f
    if (total <= 0) return 0f
    val left = daysLeft(todayIso) ?: return 0f
    return ((total - left).toFloat() / total).coerceIn(0f, 1f)
}

/** Today's local date as ISO "yyyy-MM-dd". */
fun todayIso(): String {
    val c = Calendar.getInstance()
    return "%04d-%02d-%02d".format(
        c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
    )
}

/** "2026-12-03" -> "3 Dec 2026"; null/blank/invalid -> "—". */
fun prettyIsoDate(iso: String?): String {
    if (iso.isNullOrBlank()) return "—"
    val parts = iso.split("-")
    if (parts.size != 3) return "—"
    val y = parts[0].toIntOrNull() ?: return "—"
    val m = parts[1].toIntOrNull() ?: return "—"
    val d = parts[2].toIntOrNull() ?: return "—"
    if (m !in 1..12 || d !in 1..31) return "—"
    val months = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    return "$d ${months[m - 1]} $y"
}

/** Whole days from [fromIso] to [toIso]; null when either date is invalid. */
fun diffDaysIso(fromIso: String, toIso: String): Int? {
    val a = parseIso(fromIso) ?: return null
    val b = parseIso(toIso) ?: return null
    return Math.round((b.timeInMillis - a.timeInMillis) / 86_400_000f)
}

/** ISO date plus [days]; "" when the input is invalid. */
fun addDaysIso(iso: String, days: Int): String {
    val c = parseIso(iso) ?: return ""
    c.add(Calendar.DAY_OF_YEAR, days)
    return "%04d-%02d-%02d".format(
        c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
    )
}

private fun parseIso(iso: String): Calendar? {
    val parts = iso.split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null
    return Calendar.getInstance().apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, d)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
}

/**
 * Any two of start / end / validity fill in the third — the same rule the
 * HTML form used. Returns (start, end, validityDays). [changed] is which
 * field the user just edited ("s", "e" or "v"); it decides the direction,
 * exactly like the HTML `syncDates`.
 */
fun syncRechargeDates(
    start: String?,
    end: String?,
    validityDays: Int?,
    changed: String
): Triple<String?, String?, Int> {
    val s = start?.ifBlank { null }
    val e = end?.ifBlank { null }
    val v = validityDays?.takeIf { it > 0 }
    when (changed) {
        "s" -> {
            if (s != null && v != null) return Triple(s, addDaysIso(s, v).ifBlank { null }, v)
            if (s != null && e != null) {
                val d = diffDaysIso(s, e)
                if (d != null && d > 0) return Triple(s, e, d)
            }
        }
        "e" -> {
            if (e != null && v != null) return Triple(addDaysIso(e, -v).ifBlank { null }, e, v)
            if (s != null && e != null) {
                val d = diffDaysIso(s, e)
                if (d != null && d > 0) return Triple(s, e, d)
            }
        }
        "v" -> {
            if (v != null) {
                if (s != null) return Triple(s, addDaysIso(s, v).ifBlank { null }, v)
                if (e != null) return Triple(addDaysIso(e, -v).ifBlank { null }, e, v)
            }
        }
    }
    return Triple(s, e, v ?: 28)
}

// ------------------------------------------------------------- JSON
// The stored shape is the HTML app's `family_recharge_v2` array, so an
// export from the old WebView app imports here unchanged, and vice versa.

fun RechargeMember.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("amount", amount)
    put("validity", validityDays)
    if (start != null) put("start", start) else put("start", JSONObject.NULL)
    if (end != null) put("end", end) else put("end", JSONObject.NULL)
    put("note", note)
    put("validityReminder", validityReminder)
    val hist = JSONArray()
    history.forEach { h ->
        hist.put(JSONObject().apply {
            if (h.start != null) put("start", h.start) else put("start", JSONObject.NULL)
            if (h.end != null) put("end", h.end) else put("end", JSONObject.NULL)
            put("amount", h.amount)
            put("validity", h.validityDays)
        })
    }
    put("history", hist)
}

fun rechargeMembersToJson(members: List<RechargeMember>): String {
    val array = JSONArray()
    members.forEach { array.put(it.toJson()) }
    return array.toString()
}

fun parseRechargeMembers(raw: String?): List<RechargeMember> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        val array = JSONArray(raw)
        val out = mutableListOf<RechargeMember>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val hist = mutableListOf<RechargeHistoryEntry>()
            val hArr = o.optJSONArray("history")
            if (hArr != null) {
                for (j in 0 until hArr.length()) {
                    val h = hArr.optJSONObject(j) ?: continue
                    hist.add(
                        RechargeHistoryEntry(
                            start = h.optString("start", "").ifBlank { null },
                            end = h.optString("end", "").ifBlank { null },
                            amount = h.optInt("amount", 0),
                            validityDays = h.optInt("validity", 28)
                        )
                    )
                }
            }
            out.add(
                RechargeMember(
                    id = o.optString("id", "").ifBlank { "m" + UUID.randomUUID().toString() },
                    name = o.optString("name", ""),
                    amount = o.optInt("amount", 0),
                    validityDays = o.optInt("validity", 28).takeIf { it > 0 } ?: 28,
                    start = o.optString("start", "").ifBlank { null },
                    end = o.optString("end", "").ifBlank { null },
                    note = o.optString("note", ""),
                    validityReminder = o.optBoolean("validityReminder", true),
                    history = hist
                )
            )
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}
