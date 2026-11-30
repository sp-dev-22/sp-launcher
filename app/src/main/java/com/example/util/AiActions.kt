package com.example.util

import com.example.data.model.AiBannerColors
import com.example.data.model.CountdownItem
import org.json.JSONArray
import org.json.JSONObject

/** One change the AI chat asked the launcher to make (v1.21.0). */
sealed class AiAction {
    data class AddCountdown(
        val title: String,
        val targetMillis: Long,
        val note: String
    ) : AiAction()

    data class AddBanner(
        val title: String,
        val body: String,
        val colorKey: String
    ) : AiAction()

    data class AddCards(
        val deck: String,
        val cards: List<AiCard>
    ) : AiAction()
}

/** One flashcard the AI wrote: the question and its answer. */
data class AiCard(val front: String, val back: String)

/**
 * Reads the machine-readable tail of an AI reply.
 *
 * The model is asked to answer in plain text and, when it is changing something
 * in the app, to end with one fenced ```json block:
 *
 * ```json
 * {"actions":[{"type":"countdown","title":"RRB NTPC","date":"15/03/2027"}]}
 * ```
 *
 * Everything is validated here before it touches stored data: a missing title,
 * an impossible date or an unknown type is dropped, never guessed. Pure Kotlin,
 * so it is unit tested (see `AiActionsTest`).
 */
object AiActions {

    const val MAX_COUNTDOWNS = 10
    const val MAX_BANNERS = 5
    const val MAX_CARDS = 60

    data class Parsed(val text: String, val actions: List<AiAction>)

    private val FENCE = Regex("```[a-zA-Z]*\\s*([\\s\\S]*?)```")

    fun parse(reply: String): Parsed {
        val raw = reply.trim()
        if (raw.isEmpty()) return Parsed("", emptyList())

        var block: JSONObject? = null
        var display = raw

        // 1) A fenced block — the shape the prompt asks for. The last valid one wins.
        for (match in FENCE.findAll(raw)) {
            val candidate = match.groupValues[1].trim()
            val parsed = parseObject(candidate)
            if (parsed != null) {
                block = parsed
                display = (raw.removeRange(match.range)).trim()
            }
        }

        // 2) No fence: some replies end with the bare JSON object. Walk back from the
        //    last '{' until one parses as an actions object.
        if (block == null && raw.contains("\"actions\"")) {
            var index = raw.lastIndexOf('{')
            var attempts = 0
            while (index >= 0 && attempts < 40) {
                val parsed = parseObject(raw.substring(index))
                if (parsed != null) {
                    block = parsed
                    display = raw.substring(0, index).trim()
                    break
                }
                index = raw.lastIndexOf('{', index - 1)
                attempts++
            }
        }

        if (block == null) return Parsed(raw, emptyList())

        val actions = readActions(block)
        val fallback = block.optString("reply", "").ifBlank { block.optString("say", "") }
        val text = display.ifBlank { fallback }.trim()
        return Parsed(text, actions)
    }

    // ------------------------------------------------------------- internals

    private fun parseObject(text: String): JSONObject? {
        return try {
            val obj = JSONObject(text)
            if (obj.optJSONArray("actions") != null) obj else null
        } catch (_: Exception) {
            null
        }
    }

    private fun readActions(block: JSONObject): List<AiAction> {
        val array = block.optJSONArray("actions") ?: return emptyList()
        val actions = mutableListOf<AiAction>()
        var countdowns = 0
        var banners = 0
        var cards = 0

        for (i in 0 until array.length()) {
            val entry = array.optJSONObject(i) ?: continue
            when (entry.optString("type").trim().lowercase()) {
                "countdown" -> {
                    if (countdowns >= MAX_COUNTDOWNS) continue
                    val title = entry.optString("title").trim()
                    if (title.isBlank()) continue
                    val dateRaw = firstNonBlank(
                        entry.optString("date"),
                        entry.optString("dateText"),
                        entry.optString("target")
                    ) ?: continue
                    val millis = DateText.parseLocalDate(dateRaw) ?: continue
                    actions.add(
                        AiAction.AddCountdown(
                            title = title,
                            targetMillis = millis,
                            note = entry.optString("note").trim()
                        )
                    )
                    countdowns++
                }

                "banner" -> {
                    if (banners >= MAX_BANNERS) continue
                    val title = entry.optString("title").trim()
                    if (title.isBlank()) continue
                    val body = firstNonBlank(entry.optString("body"), entry.optString("message")).orEmpty()
                    actions.add(
                        AiAction.AddBanner(
                            title = title,
                            body = body,
                            colorKey = AiBannerColors.fromKey(entry.optString("color"))
                        )
                    )
                    banners++
                }

                "cards" -> {
                    if (cards >= MAX_CARDS) continue
                    val deck = entry.optString("deck").trim().ifBlank { "AI Deck" }
                    val list = entry.optJSONArray("cards") ?: continue
                    val made = mutableListOf<AiCard>()
                    for (c in 0 until list.length()) {
                        if (cards >= MAX_CARDS) break
                        val card = list.optJSONObject(c) ?: continue
                        val front = firstNonBlank(card.optString("front"), card.optString("q"))?.trim()
                            ?: continue
                        if (front.isBlank()) continue
                        val back = firstNonBlank(card.optString("back"), card.optString("a"))
                            ?.trim()
                            .orEmpty()
                        made.add(AiCard(front = front, back = back))
                        cards++
                    }
                    if (made.isNotEmpty()) actions.add(AiAction.AddCards(deck = deck, cards = made))
                }
            }
        }
        return actions
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }
}

/** The instructions the chat sends with every request. */
object AiPrompts {

    fun system(
        now: Long = System.currentTimeMillis(),
        countdowns: List<CountdownItem> = emptyList()
    ): String {
        val builder = StringBuilder()
        builder.appendLine("You are SP Assistant, the AI inside SP Launcher — a student's Android launcher in India.")
        builder.appendLine("Today is ${DateText.pretty(now)}.")
        builder.appendLine("Reply briefly and warmly, in the language the user writes in (Hindi, Hinglish or English).")
        builder.appendLine("Be practical: study plans, doubts, motivation, exam strategy. Never invent facts, dates or sources.")

        if (countdowns.isNotEmpty()) {
            builder.appendLine()
            builder.appendLine("The user's countdowns:")
            countdowns.take(10).forEach { item ->
                val days = Countdowns.daysLeft(item, now)
                builder.appendLine("- ${item.title}: ${DateText.pretty(item.targetMillis)} (${Countdowns.label(days)})")
            }
        }

        builder.appendLine()
        builder.appendLine("You can also change the app for the user. Only when the user asks for it — a new countdown, a banner, or study cards — end your reply with exactly one fenced JSON block, after your normal text:")
        builder.appendLine("```json")
        builder.appendLine("{\"actions\":[")
        builder.appendLine("  {\"type\":\"countdown\",\"title\":\"RRB NTPC Exam\",\"date\":\"15/03/2027\",\"note\":\"Admit card in February\"},")
        builder.appendLine("  {\"type\":\"banner\",\"title\":\"Aaj 2 ghante Maths\",\"body\":\"Ek chapter, ek mock test\",\"color\":\"blue\"},")
        builder.appendLine("  {\"type\":\"cards\",\"deck\":\"AI: GK\",\"cards\":[{\"front\":\"Capital of India?\",\"back\":\"New Delhi\"}]}")
        builder.appendLine("]}")
        builder.appendLine("```")
        builder.appendLine("Rules for the block: date as dd/mm/yyyy; colour one of blue, pink, green, orange, purple, grey; at most 10 countdowns, 5 banners and 60 cards per reply. Never put JSON in the reply when the user did not ask for a change.")
        return builder.toString()
    }
}
