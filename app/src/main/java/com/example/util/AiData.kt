package com.example.util

import com.example.data.model.AiBanner
import com.example.data.model.AlertItem
import com.example.data.model.CountdownItem
import com.example.data.model.FlashcardItem
import com.example.data.model.GoalItem
import com.example.data.model.StudyClassRef
import com.example.data.model.TaskItem

/**
 * The data the AI chat can be sent (v1.22.0) — either automatically, when the
 * session's auto-share says so, or because the AI asked for it by name in its
 * reply (see [AiActions.AiDataRequest]).
 *
 * Everything here is a short plain-text summary, never the raw stored JSON:
 * at most a handful of lines per type, so a chat never drowns in data. The
 * user picks, per session, which types go automatically; anything else the AI
 * only gets when it asks for it — and the ask is visible in the chat.
 */
object AiData {

    /** Everything a summary can be built from, in one place. */
    data class Bundle(
        val tasks: List<TaskItem> = emptyList(),
        val alerts: List<AlertItem> = emptyList(),
        val studyClasses: List<StudyClassRef> = emptyList(),
        val banners: List<AiBanner> = emptyList(),
        val countdowns: List<CountdownItem> = emptyList(),
        val goals: List<GoalItem> = emptyList(),
        val cards: List<FlashcardItem> = emptyList(),
        val todayPicks: List<TaskItem> = emptyList(),
        val now: Long = System.currentTimeMillis()
    )

    /** The types the AI may ask for, in the words the system prompt teaches it. */
    val TYPES = listOf("countdowns", "tasks", "study", "alerts", "banners", "goals", "popups", "today")

    /** One type's summary, or null when the type is unknown or empty. */
    fun summaryFor(type: String, bundle: Bundle): String? = when (type) {
        "countdowns" -> if (bundle.countdowns.isEmpty()) null else buildString {
            appendLine("Countdowns:")
            bundle.countdowns.take(10).forEach {
                appendLine("- ${it.title}: ${DateText.pretty(it.targetMillis)} (${Countdowns.label(it, bundle.now)})")
            }
        }.trimEnd()

        "tasks" -> if (bundle.tasks.isEmpty()) null else buildString {
            appendLine("Checklist:")
            bundle.tasks.take(20).forEach {
                val state = if (it.isCompleted) "done" else "pending"
                val due = it.dueMillis?.let { d -> " due ${DateText.pretty(d)}" }.orEmpty()
                appendLine("- [$state] ${it.text}$due")
            }
        }.trimEnd()

        "study" -> if (bundle.studyClasses.isEmpty()) null else buildString {
            appendLine("Study tasks:")
            bundle.studyClasses.take(20).forEach { ref ->
                val c = ref.clazz
                val state = if (c.isCompleted) "done" else "pending"
                val due = c.deadlineMillis?.let { d -> " due ${DateText.pretty(d)}" }.orEmpty()
                appendLine("- [$state] ${ref.pathLabel}$due")
            }
        }.trimEnd()

        "alerts" -> if (bundle.alerts.isEmpty()) null else buildString {
            appendLine("Alerts:")
            bundle.alerts.filterNot { it.archived }.take(20).forEach {
                val whenText = it.reminderMillis?.let { r -> " reminder ${DateText.pretty(r)}" }.orEmpty()
                appendLine("- ${it.title}$whenText")
            }
        }.trimEnd()

        "banners" -> if (bundle.banners.isEmpty()) null else buildString {
            appendLine("Banners:")
            bundle.banners.take(10).forEach { appendLine("- ${it.title}: ${it.body}") }
        }.trimEnd()

        "goals" -> if (bundle.goals.isEmpty()) null else buildString {
            appendLine("Goals:")
            bundle.goals.take(10).forEach {
                appendLine("- ${it.title}: ${it.currentValue}/${it.targetValue}")
            }
        }.trimEnd()

        "popups" -> if (bundle.cards.isEmpty()) null else buildString {
            val due = bundle.cards.count { it.nextDueMillis == null || it.nextDueMillis <= bundle.now }
            val mastered = bundle.cards.count { it.locked }
            appendLine("Study popups: ${bundle.cards.size} cards, $due due, $mastered mastered.")
            bundle.cards.filter { it.nextDueMillis == null || it.nextDueMillis <= bundle.now }
                .take(10).forEach { appendLine("- ${it.front} (deck: ${it.deck})") }
        }.trimEnd()

        "today" -> buildString {
            appendLine("Today (${DateText.pretty(bundle.now)}):")
            if (bundle.todayPicks.isEmpty()) appendLine("- No checklist items picked for today.")
            bundle.todayPicks.take(3).forEach {
                appendLine("- [${if (it.isCompleted) "done" else "pending"}] ${it.text}")
            }
        }.trimEnd()

        else -> null
    }

    /** Summaries for the session's auto-shared types, joined for the system prompt. */
    fun autoSharedSummary(share: com.example.data.model.AiAutoShare, bundle: Bundle): String {
        val parts = mutableListOf<String>()
        if (share.countdowns) summaryFor("countdowns", bundle)?.let { parts.add(it) }
        if (share.tasks) summaryFor("tasks", bundle)?.let { parts.add(it) }
        if (share.study) summaryFor("study", bundle)?.let { parts.add(it) }
        if (share.alerts) summaryFor("alerts", bundle)?.let { parts.add(it) }
        if (share.banners) summaryFor("banners", bundle)?.let { parts.add(it) }
        if (share.goals) summaryFor("goals", bundle)?.let { parts.add(it) }
        if (share.popups) summaryFor("popups", bundle)?.let { parts.add(it) }
        return parts.joinToString("\n\n")
    }

    /** The answer to the AI's data requests: one block per requested type. */
    fun requestedSummary(types: List<String>, bundle: Bundle): String {
        val parts = types.distinct().mapNotNull { summaryFor(it, bundle) }
        return if (parts.isEmpty()) "No data found for the requested types."
        else parts.joinToString("\n\n")
    }
}
