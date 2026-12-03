package com.example.util

import com.example.data.model.AiMessage

/**
 * The 10K-character context window (v1.31.0): everything sent to Gemini in
 * one turn — system prompt + memory + chat history + the current message —
 * must fit in [MAX_CHARS] characters. Both the Auto Reply bot and AI Chats
 * use this, so the rule is the same everywhere:
 *
 * - MEMORY outranks chat: memory lines are trimmed only after the chat
 *   history is already empty (and then newest-first, inside a small
 *   budget — see [fitMemoryLines]).
 * - Oldest chat turns are dropped first; the newest turn — the current
 *   message — is NEVER dropped.
 */
object ContextWindow {

    /** System prompt + memory + chat + current message, all together. */
    const val MAX_CHARS = 10_000

    /** Memory lines together may take at most this many characters. */
    const val MEMORY_BUDGET_CHARS = 2_000

    /**
     * Keeps the newest memory lines that fit in [maxChars] (newest last).
     * A single line longer than the budget is kept on its own — dropping a
     * user's line entirely would be worse than a long prompt.
     */
    fun fitMemoryLines(lines: List<String>, maxChars: Int = MEMORY_BUDGET_CHARS): List<String> {
        if (lines.isEmpty()) return lines
        val kept = mutableListOf<String>()
        var total = 0
        for (line in lines.asReversed()) {
            if (kept.isNotEmpty() && total + line.length + 2 > maxChars) break
            kept.add(0, line)
            total += line.length + 2
        }
        return kept
    }

    /**
     * Drops the oldest turns of [history] until [systemPrompt] + history
     * fits in [MAX_CHARS]. The last turn (the current message) is never
     * dropped, even if it alone is over the cap.
     */
    fun fitHistory(systemPrompt: String, history: List<AiMessage>): List<AiMessage> {
        if (history.isEmpty()) return history
        var turns = history
        var total = systemPrompt.length + turns.sumOf { it.text.length }
        while (turns.size > 1 && total > MAX_CHARS) {
            total -= turns.first().text.length
            turns = turns.drop(1)
        }
        return turns
    }
}
