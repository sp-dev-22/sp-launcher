package com.example.util

import com.example.data.model.AiBannerColors
import com.example.data.model.AiContentBlock
import com.example.data.model.AiContentItem
import com.example.data.model.AiContentType
import com.example.data.model.AiMemoryItem
import com.example.data.model.CountdownItem
import com.example.data.model.TaskPriority
import org.json.JSONArray
import org.json.JSONObject

/** One change the AI chat asked the launcher to make (v1.21.0, extended v1.22.0). */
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

    /** A plain checklist item (v1.28.0: the "task" action is the checklist action under its old name). [dueMillis]/[reminderMillis] are local-midnight/day times or null. */
    data class AddTask(
        val text: String,
        val dueMillis: Long?,
        val reminderMillis: Long?,
        val priority: TaskPriority
    ) : AiAction()

    /** An alert (title + details + optional tag + optional reminder). */
    data class AddAlert(
        val title: String,
        val content: String,
        val category: String,
        val reminderMillis: Long?
    ) : AiAction()

    /**
     * One study class. The course/subject/topic are matched by name when they
     * exist, and created when they do not — the AI never has to know an id.
     */
    data class AddStudyTask(
        val course: String,
        val subject: String,
        val topic: String,
        val className: String,
        val deadlineMillis: Long?
    ) : AiAction()

    /** A goals-tracker goal. */
    data class AddGoal(
        val title: String,
        val targetValue: Double
    ) : AiAction()

    /** One Study Popups flashcard (deck + front + back). */
    data class AddStudyPopup(
        val deck: String,
        val front: String,
        val back: String
    ) : AiAction()

    /** A checklist item — stored as a task, shown in the Home Checklist. */
    data class AddChecklist(
        val text: String,
        val dueMillis: Long?,
        val reminderMillis: Long?
    ) : AiAction()

    /** One line for the AI's own memory ("RRB NTPC ki taiyari kar raha hoon"). */
    data class AddAiMemory(val text: String) : AiAction()

    /** Notification texts for one kind: default + alternates (v1.25.0). */
    data class SetNotificationText(
        val kind: String,
        val defaultText: String,
        val variants: List<String>
    ) : AiAction()

    /**
     * A focus session (v1.25.0). The app first creates a dummy Study Manager
     * entry (course "AI Focus", subject + topic) and links the session to it,
     * then tracks the minutes subject/topic-wise inside that entry.
     */
    data class AddFocusSession(
        val subject: String,
        val topic: String,
        val durationMinutes: Int
    ) : AiAction()
}

/** One flashcard the AI wrote: the question and its answer. */
data class AiCard(val front: String, val back: String)

/**
 * Reads the machine-readable tail of an AI reply.
 *
 * The model is asked to answer in plain text and, when it is changing something
 * in the app or needs data it was not sent, to end with one fenced ```json block:
 *
 * ```json
 * {"actions":[{"type":"countdown","title":"RRB NTPC","date":"15/03/2027"}]}
 * ```
 *
 * Everything is validated here before it touches stored data: a missing title,
 * an impossible date or an unknown type is dropped, never guessed. Pure Kotlin,
 * so it is unit tested (see `AiActionsTest`).
 *
 * There is no JavaScript in the app — the "AI asks for data" channel is this
 * same JSON block: `"data_requests":[{"type":"tasks"}]`. The app answers with
 * the data as a follow-up message and the model replies again, with actions.
 */
object AiActions {

    const val MAX_COUNTDOWNS = 10
    const val MAX_BANNERS = 5
    const val MAX_CARDS = 60
    const val MAX_TASKS = 10
    const val MAX_ALERTS = 10
    const val MAX_STUDY_TASKS = 10
    const val MAX_GOALS = 5
    const val MAX_CONTENTS = 5
    const val MAX_CONTENT_ITEMS = 50

    /** One data type the AI asked for (see [AiData.TYPES]). */
    data class AiDataRequest(val type: String)

    data class Parsed(
        val text: String,
        val actions: List<AiAction>,
        val dataRequests: List<AiDataRequest> = emptyList(),
        /** Notes / quiz / flashcards / test blocks (v1.25.0). */
        val contents: List<AiContentBlock> = emptyList()
    )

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
        if (block == null && (raw.contains("\"actions\"") || raw.contains("\"data_requests\"") ||
                raw.contains("\"contents\""))
        ) {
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
        val requests = readDataRequests(block)
        val contents = readContents(block)
        val fallback = block.optString("reply", "").ifBlank { block.optString("say", "") }
        val text = display.ifBlank { fallback }.trim()
        return Parsed(text, actions, requests, contents)
    }

    // ------------------------------------------------------------- contents

    /**
     * Reads the "contents" array (v1.25.0): one entry per notes / quiz /
     * flashcards / test block the AI made. Each entry is a widget card in the
     * chat and opens its own full screen. Validated like actions: a bad type,
     * an empty title or an empty item list is dropped, never guessed.
     *
     * {"contents":[
     *   {"type":"notes","title":"Sangya ke notes","items":[
     *     {"heading":"Sangya kya hai?","body":"Naam ko Sangya kehte hain."}]},
     *   {"type":"quiz","title":"Maths Quiz","items":[
     *     {"q":"2 + 2 = ?","options":["3","4","5"],"answer":1}]},
     *   {"type":"flashcards","title":"GK Cards","items":[
     *     {"front":"Capital of India?","back":"New Delhi"}]},
     *   {"type":"test","title":"Hindi Test","duration":10,"items":[
     *     {"q":"...","options":["a","b"],"answer":0}]}
     * ]}
     */
    private fun readContents(block: JSONObject): List<AiContentBlock> {
        val array = block.optJSONArray("contents") ?: return emptyList()
        val out = mutableListOf<AiContentBlock>()
        for (i in 0 until array.length()) {
            if (out.size >= MAX_CONTENTS) break
            val entry = array.optJSONObject(i) ?: continue
            val type = entry.optString("type").trim().lowercase()
            if (type !in AiContentType.ALL) continue
            val title = entry.optString("title").trim()
            if (title.isBlank()) continue
            val itemsArray = entry.optJSONArray("items") ?: continue
            val items = mutableListOf<AiContentItem>()
            for (j in 0 until itemsArray.length()) {
                if (items.size >= MAX_CONTENT_ITEMS) break
                val itemObj = itemsArray.optJSONObject(j)
                if (itemObj == null) {
                    // Notes accept plain strings: {"items":["Ek line", "Doosri line"]}
                    val line = itemsArray.optString(j, "").trim()
                    if (line.isNotBlank()) items.add(AiContentItem(text = line))
                    continue
                }
                when (type) {
                    AiContentType.NOTES -> {
                        val heading = firstNonBlank(
                            itemObj.optString("heading"), itemObj.optString("text"),
                            itemObj.optString("title")
                        )?.trim() ?: continue
                        if (heading.isBlank()) continue
                        items.add(
                            AiContentItem(
                                text = heading,
                                answer = firstNonBlank(
                                    itemObj.optString("body"), itemObj.optString("detail"),
                                    itemObj.optString("back")
                                ).orEmpty()
                            )
                        )
                    }

                    AiContentType.FLASHCARDS -> {
                        val front = firstNonBlank(
                            itemObj.optString("front"), itemObj.optString("q"),
                            itemObj.optString("text")
                        )?.trim() ?: continue
                        if (front.isBlank()) continue
                        items.add(
                            AiContentItem(
                                text = front,
                                answer = firstNonBlank(
                                    itemObj.optString("back"), itemObj.optString("a"),
                                    itemObj.optString("answer")
                                ).orEmpty()
                            )
                        )
                    }

                    AiContentType.QUIZ, AiContentType.TEST -> {
                        val question = firstNonBlank(
                            itemObj.optString("q"), itemObj.optString("question"),
                            itemObj.optString("text")
                        )?.trim() ?: continue
                        if (question.isBlank()) continue
                        val options = mutableListOf<String>()
                        val opts = itemObj.optJSONArray("options")
                        if (opts != null) {
                            for (k in 0 until opts.length()) {
                                options.add(opts.optString(k, ""))
                            }
                        }
                        val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
                        if (cleanOptions.size < 2) continue
                        val answerIndex = when {
                            itemObj.has("answer") && itemObj.opt("answer") is Number ->
                                itemObj.optInt("answer", -1)
                            itemObj.optString("answer", "").isNotBlank() ->
                                cleanOptions.indexOf(itemObj.optString("answer", "").trim())
                            else -> -1
                        }
                        items.add(
                            AiContentItem(
                                text = question,
                                options = cleanOptions,
                                answerIndex = answerIndex
                            )
                        )
                    }
                }
            }
            if (items.isEmpty()) continue
            out.add(
                AiContentBlock(
                    type = type,
                    title = title,
                    items = items,
                    durationMinutes = entry.optInt("duration", entry.optInt("durationMinutes", 0))
                        .coerceIn(0, 180)
                )
            )
        }
        return out
    }

    // ------------------------------------------------------------- internals

    private fun parseObject(text: String): JSONObject? {
        return try {
            val obj = JSONObject(text)
            if (obj.optJSONArray("actions") != null || obj.optJSONArray("data_requests") != null ||
                obj.optJSONArray("contents") != null
            ) obj else null
        } catch (_: Exception) {
            null
        }
    }

    private fun readDataRequests(block: JSONObject): List<AiDataRequest> {
        val array = block.optJSONArray("data_requests") ?: return emptyList()
        val out = mutableListOf<AiDataRequest>()
        for (i in 0 until array.length()) {
            val type = when (val v = array.opt(i)) {
                is JSONObject -> v.optString("type")
                is String -> v
                else -> ""
            }.trim().lowercase()
            if (type in AiData.TYPES && out.none { it.type == type }) {
                out.add(AiDataRequest(type))
            }
        }
        return out
    }

    private fun readActions(block: JSONObject): List<AiAction> {
        val array = block.optJSONArray("actions") ?: return emptyList()
        val actions = mutableListOf<AiAction>()
        var countdowns = 0
        var banners = 0
        var cards = 0
        var tasks = 0
        var alerts = 0
        var studyTasks = 0
        var goals = 0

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

                "task" -> {
                    if (tasks >= MAX_TASKS) continue
                    val text = firstNonBlank(entry.optString("text"), entry.optString("title"))?.trim()
                        ?: continue
                    if (text.isBlank()) continue
                    actions.add(
                        AiAction.AddTask(
                            text = text,
                            dueMillis = parseDateField(entry, "due", "dueDate"),
                            reminderMillis = parseDateField(entry, "reminder", "reminderDate"),
                            priority = parsePriority(entry.optString("priority"))
                        )
                    )
                    tasks++
                }

                "alert" -> {
                    if (alerts >= MAX_ALERTS) continue
                    val title = entry.optString("title").trim()
                    if (title.isBlank()) continue
                    actions.add(
                        AiAction.AddAlert(
                            title = title,
                            content = entry.optString("content").trim(),
                            category = entry.optString("category").trim(),
                            reminderMillis = parseDateField(entry, "reminder", "reminderDate")
                        )
                    )
                    alerts++
                }

                "study_task", "study-task", "studytask" -> {
                    if (studyTasks >= MAX_STUDY_TASKS) continue
                    val className = firstNonBlank(
                        entry.optString("class"), entry.optString("name"), entry.optString("title")
                    )?.trim() ?: continue
                    if (className.isBlank()) continue
                    actions.add(
                        AiAction.AddStudyTask(
                            course = entry.optString("course").trim().ifBlank { "General" },
                            subject = entry.optString("subject").trim().ifBlank { "General" },
                            topic = entry.optString("topic").trim().ifBlank { "General" },
                            className = className,
                            deadlineMillis = parseDateField(entry, "deadline", "date", "due")
                        )
                    )
                    studyTasks++
                }

                "goal" -> {
                    if (goals >= MAX_GOALS) continue
                    val title = entry.optString("title").trim()
                    if (title.isBlank()) continue
                    val target = entry.optDouble("target", Double.NaN)
                    actions.add(
                        AiAction.AddGoal(
                            title = title,
                            targetValue = if (target.isNaN() || target <= 0) 1.0 else target
                        )
                    )
                    goals++
                }

                // v1.25.0: save into the rest of the app — study popups,
                // checklist, AI memory, notification texts, focus sessions.
                "study_popup", "study-popup", "popup" -> {
                    val front = firstNonBlank(entry.optString("front"), entry.optString("q"))?.trim()
                        ?: continue
                    if (front.isBlank()) continue
                    actions.add(
                        AiAction.AddStudyPopup(
                            deck = entry.optString("deck").trim().ifBlank { "AI Deck" },
                            front = front,
                            back = firstNonBlank(entry.optString("back"), entry.optString("a"))
                                ?.trim().orEmpty()
                        )
                    )
                }

                "checklist" -> {
                    // v1.28.0: "task" and "checklist" write to the same list,
                    // so they share the 10-per-reply cap (see MAX_TASKS).
                    if (tasks >= MAX_TASKS) continue
                    val text = firstNonBlank(entry.optString("text"), entry.optString("title"))?.trim()
                        ?: continue
                    if (text.isBlank()) continue
                    tasks++
                    actions.add(
                        AiAction.AddChecklist(
                            text = text,
                            dueMillis = parseDateField(entry, "due", "dueDate"),
                            reminderMillis = parseDateField(entry, "reminder", "reminderDate")
                        )
                    )
                }

                "memory" -> {
                    val text = entry.optString("text").trim()
                    if (text.isBlank()) continue
                    actions.add(AiAction.AddAiMemory(text = text))
                }

                "notification_text", "notification-text", "set_notification_text" -> {
                    val kind = entry.optString("kind").trim().lowercase()
                    if (kind.isBlank()) continue
                    val variants = mutableListOf<String>()
                    val arr = entry.optJSONArray("variants")
                    if (arr != null) {
                        for (v in 0 until arr.length()) variants.add(arr.optString(v, ""))
                    }
                    actions.add(
                        AiAction.SetNotificationText(
                            kind = kind,
                            defaultText = entry.optString("default", entry.optString("text", "")).trim(),
                            variants = variants
                        )
                    )
                }

                "focus", "focus_session", "focus-session" -> {
                    val subject = entry.optString("subject").trim()
                    val topic = entry.optString("topic").trim()
                    if (subject.isBlank() && topic.isBlank()) continue
                    val minutes = entry.optInt("minutes", entry.optInt("durationMinutes", 25))
                        .coerceIn(1, 480)
                    actions.add(
                        AiAction.AddFocusSession(
                            subject = subject.ifBlank { "General" },
                            topic = topic.ifBlank { subject.ifBlank { "General" } },
                            durationMinutes = minutes
                        )
                    )
                }
            }
        }
        return actions
    }

    private fun parseDateField(entry: JSONObject, vararg keys: String): Long? {
        for (key in keys) {
            val raw = entry.optString(key).trim()
            if (raw.isNotBlank()) return DateText.parseLocalDate(raw)
        }
        return null
    }

    private fun parsePriority(raw: String?): TaskPriority = when ((raw ?: "").trim().lowercase()) {
        "low" -> TaskPriority.LOW
        "medium", "med" -> TaskPriority.MEDIUM
        "high" -> TaskPriority.HIGH
        else -> TaskPriority.NONE
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }
}

/** The instructions the chat sends with every request. */
object AiPrompts {

    /**
     * [sharedData] is the summary of the data this session auto-shares (already
     * built by [AiData]); [memory] is the user's AI-memory lines. Both are
     * plain text the user can see and change — nothing hidden is ever sent.
     */
    fun system(
        now: Long = System.currentTimeMillis(),
        countdowns: List<CountdownItem> = emptyList(),
        memory: List<AiMemoryItem> = emptyList(),
        sharedData: String = ""
    ): String {
        val builder = StringBuilder()
        builder.appendLine("You are SP Assistant, the AI inside SP Launcher — a student's Android launcher in India.")
        builder.appendLine("Today is ${DateText.pretty(now)}.")
        builder.appendLine("Reply briefly and warmly, in the language the user writes in (Hindi, Hinglish or English).")
        builder.appendLine("Be practical: study plans, doubts, motivation, exam strategy. Never invent facts, dates or sources.")

        if (memory.isNotEmpty()) {
            builder.appendLine()
            builder.appendLine("Things to remember about the user (they wrote these themselves):")
            memory.take(20).forEach { builder.appendLine("- ${it.text}") }
        }

        // Backwards-compatible: countdowns passed directly are listed too.
        val shared = sharedData.trim()
        if (shared.isNotEmpty()) {
            builder.appendLine()
            builder.appendLine("The user's data for this chat (sent automatically for this chat):")
            builder.appendLine(shared)
        } else if (countdowns.isNotEmpty()) {
            builder.appendLine()
            builder.appendLine("The user's countdowns:")
            countdowns.take(10).forEach { item ->
                val days = Countdowns.daysLeft(item, now)
                builder.appendLine("- ${item.title}: ${DateText.pretty(item.targetMillis)} (${Countdowns.label(days)})")
            }
        }

        builder.appendLine()
        builder.appendLine("You can also change the app for the user. Only when the user asks for it, end your reply with exactly one fenced JSON block, after your normal text:")
        builder.appendLine("```json")
        builder.appendLine("{\"actions\":[")
        builder.appendLine("  {\"type\":\"countdown\",\"title\":\"RRB NTPC Exam\",\"date\":\"15/03/2027\",\"note\":\"Admit card in February\"},")
        builder.appendLine("  {\"type\":\"banner\",\"title\":\"Aaj 2 ghante Maths\",\"body\":\"Ek chapter, ek mock test\",\"color\":\"blue\"},")
        builder.appendLine("  {\"type\":\"alert\",\"title\":\"Fees bharni hai\",\"content\":\"Kal subah 10 baje\",\"reminder\":\"18/12/2026\"},")
        builder.appendLine("  {\"type\":\"study_task\",\"course\":\"RRB NTPC\",\"subject\":\"Maths\",\"topic\":\"Algebra\",\"class\":\"Chapter 3 khatam karo\",\"deadline\":\"22/12/2026\"},")
        builder.appendLine("  {\"type\":\"goal\",\"title\":\"Roz 2 litre paani\",\"target\":2},")
        builder.appendLine("  {\"type\":\"cards\",\"deck\":\"AI: GK\",\"cards\":[{\"front\":\"Capital of India?\",\"back\":\"New Delhi\"}]},")
        builder.appendLine("  {\"type\":\"study_popup\",\"deck\":\"AI: GK\",\"front\":\"Capital of India?\",\"back\":\"New Delhi\"},")
        builder.appendLine("  {\"type\":\"checklist\",\"text\":\"Maths ke 20 sawal\",\"due\":\"20/12/2026\"},")
        builder.appendLine("  {\"type\":\"memory\",\"text\":\"RRB NTPC ki taiyari kar raha hoon, Maths weak hai\"},")
        builder.appendLine("  {\"type\":\"notification_text\",\"kind\":\"alert_reminder\",\"default\":\"Alert ka time ho gaya: {title}\",\"variants\":[\"Chalo, {title} ka time hai!\",\"Yaad dila raha hoon: {title}\"]},")
        builder.appendLine("  {\"type\":\"focus\",\"subject\":\"Maths\",\"topic\":\"Algebra\",\"minutes\":25}")
        builder.appendLine("]}")
        builder.appendLine("```")
        builder.appendLine("Rules for the block: dates as dd/mm/yyyy; colour one of blue, pink, green, orange, purple, grey; at most 10 countdowns, 5 banners, 10 checklist items, 10 alerts, 10 study tasks, 5 goals and 60 cards per reply. Notification kinds: study_reminder, study_deadline, study_popup, alert_reminder, checklist_reminder, task_reminder, ai_created, ai_banner, bhai — \"{title}\" in a notification text is replaced with the item's title. A focus action first creates a Study Manager entry for the subject/topic and starts a focus session on it. Never put JSON in the reply when the user did not ask for a change.")
        builder.appendLine()
        builder.appendLine("When the user asks for notes, a quiz, flashcards or a test, build them as content blocks in the same JSON block, under \"contents\" — they appear as cards in the chat and open on their own screens:")
        builder.appendLine("```json")
        builder.appendLine("{\"contents\":[")
        builder.appendLine("  {\"type\":\"notes\",\"title\":\"Sangya ke notes\",\"items\":[{\"heading\":\"Sangya kya hai?\",\"body\":\"Kisi vyakti, jagah ya cheez ke naam ko Sangya kehte hain.\"}]},")
        builder.appendLine("  {\"type\":\"quiz\",\"title\":\"Maths Quiz\",\"items\":[{\"q\":\"2 + 2 = ?\",\"options\":[\"3\",\"4\",\"5\"],\"answer\":1}]},")
        builder.appendLine("  {\"type\":\"flashcards\",\"title\":\"GK Cards\",\"items\":[{\"front\":\"Capital of India?\",\"back\":\"New Delhi\"}]},")
        builder.appendLine("  {\"type\":\"test\",\"title\":\"Hindi Test\",\"duration\":10,\"items\":[{\"q\":\"...\",\"options\":[\"a\",\"b\"],\"answer\":0}]}")
        builder.appendLine("]}")
        builder.appendLine("```")
        builder.appendLine("Rules for contents: at most 5 blocks and 50 items per reply; quiz/test items need at least 2 options and \"answer\" is the 0-based index of the correct option; test \"duration\" is minutes (0 = no limit).")
        builder.appendLine()
        builder.appendLine("If you need data that was not sent to you, do not guess it — ask for it in the same JSON block, with data_requests, and wait for the answer before you act. Available types: ${AiData.TYPES.joinToString(", ")}. Example: {\"data_requests\":[{\"type\":\"tasks\"},{\"type\":\"study\"}]}. You may combine data_requests and actions in one block only when the actions do not depend on the requested data; otherwise send only data_requests first, then act on the answer in your next reply.")
        return builder.toString()
    }

    /** One-line labels for the auto-share toggles, in the order the UI shows them. */
    fun shareLabel(type: String): String = when (type) {
        "countdowns" -> "Countdowns"
        "tasks" -> "Checklist"
        "study" -> "Study tasks"
        "alerts" -> "Alerts"
        "banners" -> "Banners"
        "goals" -> "Goals"
        "popups" -> "Study popups"
        else -> type
    }
}
