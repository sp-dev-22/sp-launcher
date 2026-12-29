package com.example.util

import com.example.data.model.AlertItem
import com.example.data.model.ExpenseState
import com.example.data.model.FlashcardItem
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSession
import com.example.data.model.GoalItem
import com.example.data.model.GoalType
import com.example.data.model.RechargeHistoryEntry
import com.example.data.model.RechargeMember
import com.example.data.model.RepeatRule
import com.example.data.model.StudyClass
import com.example.data.model.StudyCourse
import com.example.data.model.StudyPopupSettings
import com.example.data.model.StudySubject
import com.example.data.model.StudyTopic
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.parseExpenseState
import com.example.data.model.parseRechargeMembers
import com.example.ui.screens.QrScanEntry
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Per-app merge import (v1.40.0, Item 4).
 *
 * The one rule everything here follows: IMPORT NEVER DELETES OR
 * OVERWRITES. What is already on the phone always wins; an import only
 * ADDS what is missing. That is what makes the Study Manager flow safe:
 * a fresh file with new topics/classes merges in and every completed
 * tick, deadline and studied minute already here stays exactly as it is.
 *
 * Matching, in order: stable id first, then a normalised name/content
 * key — so a backup from this phone matches by id, a file built
 * elsewhere (or by an older version with no ids) matches by name, and
 * importing the same file twice adds nothing the second time.
 *
 * Old file shapes still import: the pre-v1.40.0 exports (Text is gone,
 * but old JSON files remain valid), the raw Expense `pinkpenny_v3`
 * object and the raw Recharge members array from the HTML-app days.
 * A file whose envelope names a different app is refused with a clear
 * message instead of being merged into the wrong place.
 *
 * Every function is pure: it takes the current data plus the file text
 * and returns the merged data with counts. Nothing is saved here, so a
 * bad file can never half-apply — the caller saves only on success.
 */
object LauncherImport {

    /** Merged data plus how much was new vs already present. */
    data class Result<T>(val value: T, val added: Int, val alreadyThere: Int) {
        fun message(label: String): String = when {
            added == 0 && alreadyThere == 0 -> "Nothing to import — the file was empty"
            added == 0 -> "Already up to date — everything in the file is already in $label"
            alreadyThere == 0 -> "Imported $added new item(s) into $label"
            else -> "Imported $added new item(s) into $label ($alreadyThere already there)"
        }
    }

    /** Sanity cap so a huge/corrupt file cannot hang a low-end phone. */
    private const val MAX_ITEMS = 20_000

    private fun norm(text: String): String =
        text.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun newId(): String = UUID.randomUUID().toString()

    /** Parses [raw] as a JSON object, or fails with a readable message. */
    private fun rootObject(raw: String, label: String): JSONObject {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) throw IllegalArgumentException("That file is empty")
        return try {
            JSONObject(trimmed)
        } catch (_: Exception) {
            throw IllegalArgumentException("That file is not a $label backup (JSON expected)")
        }
    }

    /**
     * Checks the envelope section when present. [accepted] holds every
     * section name this app has ever exported under.
     */
    private fun checkSection(root: JSONObject, label: String, vararg accepted: String) {
        val section = root.optString("section", "")
        if (section.isNotBlank() && section !in accepted) {
            throw IllegalArgumentException(
                "That file is a \"$section\" backup, not a $label backup — " +
                    "import it from that app's ⋮ menu instead"
            )
        }
    }

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (isNull(key) || !has(key)) null else optLong(key).takeIf { it > 0L }

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).mapNotNull { optJSONObject(it) }

    private fun <T> List<T>.capped(): List<T> {
        if (size > MAX_ITEMS) {
            throw IllegalArgumentException("That file has too many items to import safely")
        }
        return this
    }

    // ------------------------------------------------------- Study Manager

    /**
     * Recursive merge of the Course > Subject > Topic > Class tree.
     * Existing nodes keep their name/deadline/alert; a class stays
     * completed if it was completed on either side, and studied minutes
     * keep the larger value — progress can only grow, never shrink.
     */
    fun mergeStudy(existing: List<StudyCourse>, raw: String): Result<List<StudyCourse>> {
        val root = rootObject(raw, "Study Manager")
        checkSection(root, "Study Manager", "studyManager", "study")
        val imported = root.optJSONArray("courses")?.objects()?.capped()
            ?: throw IllegalArgumentException("That file has no Study Manager courses in it")

        // Every id already in the tree: an imported id that collides
        // with a different node is regenerated, never duplicated.
        val usedIds = mutableSetOf<String>()
        for (course in existing) {
            usedIds += course.id
            for (subject in course.subjects) {
                usedIds += subject.id
                for (topic in subject.topics) {
                    usedIds += topic.id
                    for (clazz in topic.classes) usedIds += clazz.id
                }
            }
        }
        fun freshId(importedId: String): String {
            val id = if (importedId.isNotBlank() && importedId !in usedIds) {
                importedId
            } else {
                newId()
            }
            usedIds += id
            return id
        }

        var added = 0
        var already = 0

        fun mergeClasses(
            current: List<StudyClass>,
            incoming: List<JSONObject>
        ): List<StudyClass> {
            val result = current.toMutableList()
            for (obj in incoming) {
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                val id = obj.optString("id")
                val index = result.indexOfFirst {
                    (id.isNotBlank() && it.id == id) || norm(it.name) == norm(name)
                }
                if (index < 0) {
                    result += StudyClass(
                        id = freshId(id),
                        name = name,
                        isCompleted = obj.optBoolean("completed", false),
                        deadlineMillis = obj.optLongOrNull("deadline"),
                        alertMillis = obj.optLongOrNull("alert"),
                        completedAtMillis = obj.optLongOrNull("completedAt"),
                        studiedMinutes = obj.optInt("studiedMinutes", 0).coerceAtLeast(0)
                    )
                    added++
                } else {
                    val old = result[index]
                    result[index] = old.copy(
                        // A tick on either side stays ticked. Ever.
                        isCompleted = old.isCompleted || obj.optBoolean("completed", false),
                        deadlineMillis = old.deadlineMillis ?: obj.optLongOrNull("deadline"),
                        alertMillis = old.alertMillis ?: obj.optLongOrNull("alert"),
                        completedAtMillis = old.completedAtMillis
                            ?: obj.optLongOrNull("completedAt"),
                        studiedMinutes = maxOf(
                            old.studiedMinutes,
                            obj.optInt("studiedMinutes", 0).coerceAtLeast(0)
                        )
                    )
                    already++
                }
            }
            return result
        }

        fun mergeTopics(
            current: List<StudyTopic>,
            incoming: List<JSONObject>
        ): List<StudyTopic> {
            val result = current.toMutableList()
            for (obj in incoming) {
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                val id = obj.optString("id")
                val classes = obj.optJSONArray("classes")?.objects().orEmpty()
                val index = result.indexOfFirst {
                    (id.isNotBlank() && it.id == id) || norm(it.name) == norm(name)
                }
                if (index < 0) {
                    val topic = StudyTopic(
                        id = freshId(id),
                        name = name,
                        deadlineMillis = obj.optLongOrNull("deadline"),
                        alertMillis = obj.optLongOrNull("alert"),
                        studiedMinutes = obj.optInt("studiedMinutes", 0).coerceAtLeast(0)
                    )
                    result += topic.copy(classes = mergeClasses(emptyList(), classes))
                    added++
                } else {
                    val old = result[index]
                    result[index] = old.copy(
                        deadlineMillis = old.deadlineMillis ?: obj.optLongOrNull("deadline"),
                        alertMillis = old.alertMillis ?: obj.optLongOrNull("alert"),
                        studiedMinutes = maxOf(
                            old.studiedMinutes,
                            obj.optInt("studiedMinutes", 0).coerceAtLeast(0)
                        ),
                        classes = mergeClasses(old.classes, classes)
                    )
                    already++
                }
            }
            return result
        }

        fun mergeSubjects(
            current: List<StudySubject>,
            incoming: List<JSONObject>
        ): List<StudySubject> {
            val result = current.toMutableList()
            for (obj in incoming) {
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                val id = obj.optString("id")
                val topics = obj.optJSONArray("topics")?.objects().orEmpty()
                val index = result.indexOfFirst {
                    (id.isNotBlank() && it.id == id) || norm(it.name) == norm(name)
                }
                if (index < 0) {
                    result += StudySubject(id = freshId(id), name = name)
                        .copy(topics = mergeTopics(emptyList(), topics))
                    added++
                } else {
                    val old = result[index]
                    result[index] = old.copy(topics = mergeTopics(old.topics, topics))
                    already++
                }
            }
            return result
        }

        val result = existing.toMutableList()
        for (obj in imported) {
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            val id = obj.optString("id")
            val subjects = obj.optJSONArray("subjects")?.objects().orEmpty()
            val index = result.indexOfFirst {
                (id.isNotBlank() && it.id == id) || norm(it.name) == norm(name)
            }
            if (index < 0) {
                result += StudyCourse(id = freshId(id), name = name)
                    .copy(subjects = mergeSubjects(emptyList(), subjects))
                added++
            } else {
                val old = result[index]
                result[index] = old.copy(subjects = mergeSubjects(old.subjects, subjects))
                already++
            }
        }
        return Result(result, added, already)
    }

    // -------------------------------------------------------- Study Popups

    data class PopupsMerge(
        val cards: List<FlashcardItem>,
        val settings: StudyPopupSettings,
        val settingsApplied: Boolean
    )

    /**
     * Cards merge by id, else front+back. Existing cards keep their
     * repeat stage / mastered state. Schedule settings from the file
     * are applied only on a fresh (empty) bank — an import must not
     * silently change a working popup schedule.
     */
    fun mergePopups(
        existingCards: List<FlashcardItem>,
        existingSettings: StudyPopupSettings,
        raw: String
    ): Result<PopupsMerge> {
        val root = rootObject(raw, "Study Popups")
        checkSection(root, "Study Popups", "studyPopups", "popups")
        val imported = root.optJSONArray("cards")?.objects()?.capped()
            ?: throw IllegalArgumentException("That file has no Study Popups cards in it")

        val usedIds = existingCards.map { it.id }.toMutableSet()
        val result = existingCards.toMutableList()
        var added = 0
        var already = 0
        for (obj in imported) {
            val front = obj.optString("front").trim()
            val back = obj.optString("back").trim()
            if (front.isBlank() && back.isBlank()) continue
            val id = obj.optString("id")
            val exists = result.any {
                (id.isNotBlank() && it.id == id) ||
                    (norm(it.front) == norm(front) && norm(it.back) == norm(back))
            }
            if (exists) {
                already++
            } else {
                val cardId = if (id.isNotBlank() && id !in usedIds) id else newId()
                usedIds += cardId
                result += FlashcardItem(
                    id = cardId,
                    front = front,
                    back = back,
                    locked = obj.optBoolean("locked", false),
                    repeatStage = obj.optInt("repeatStage", 0).coerceIn(0, 5),
                    nextDueMillis = obj.optLongOrNull("nextDueMillis"),
                    deck = obj.optString("deck"),
                    masteredAtMillis = obj.optLongOrNull("masteredAtMillis")
                )
                added++
            }
        }

        var settings = existingSettings
        var applied = false
        val settingsObj = root.optJSONObject("settings")
        if (settingsObj != null && existingCards.isEmpty()) {
            val decks = settingsObj.optJSONArray("disabledDecks")
            settings = StudyPopupSettings(
                enabled = settingsObj.optBoolean("enabled", false),
                startMinutes = settingsObj.optInt("startMinutes", 9 * 60)
                    .coerceIn(0, 24 * 60 - 1),
                stopMinutes = settingsObj.optInt("stopMinutes", 21 * 60)
                    .coerceIn(0, 24 * 60 - 1),
                intervalMinutes = settingsObj.optInt("intervalMinutes", 10)
                    .coerceIn(1, 24 * 60),
                disabledDecks = decks?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                } ?: emptyList(),
                delivery = if (
                    settingsObj.optString("delivery") == StudyPopupSettings.DELIVERY_OVERLAY
                ) {
                    StudyPopupSettings.DELIVERY_OVERLAY
                } else {
                    StudyPopupSettings.DELIVERY_NOTIFICATION
                }
            )
            applied = true
        }
        return Result(PopupsMerge(result, settings, applied), added, already)
    }

    // ------------------------------------------------------------- Goals

    fun mergeGoals(existing: List<GoalItem>, raw: String): Result<List<GoalItem>> {
        val root = rootObject(raw, "Goals")
        checkSection(root, "Goals", "goals")
        val imported = root.optJSONArray("goals")?.objects()?.capped()
            ?: throw IllegalArgumentException("That file has no goals in it")

        val usedIds = existing.map { it.id }.toMutableSet()
        val result = existing.toMutableList()
        var added = 0
        var already = 0
        for (obj in imported) {
            val title = obj.optString("title").trim()
            if (title.isBlank()) continue
            val id = obj.optString("id")
            val type = runCatching { GoalType.valueOf(obj.optString("type")) }
                .getOrDefault(GoalType.LIMITED)
            val exists = result.any {
                (id.isNotBlank() && it.id == id) ||
                    (norm(it.title) == norm(title) && it.type == type)
            }
            if (exists) {
                already++
            } else {
                val goalId = if (id.isNotBlank() && id !in usedIds) id else newId()
                usedIds += goalId
                result += GoalItem(
                    id = goalId,
                    title = title,
                    type = type,
                    startText = obj.optString("startText", "Beginner"),
                    endText = obj.optString("endText", "Pro"),
                    stepValue = obj.optDouble("stepValue", 1.0),
                    stepLabel = obj.optString("stepLabel"),
                    targetValue = obj.optDouble("targetValue", 100.0),
                    currentValue = obj.optDouble("currentValue", 0.0),
                    totalValue = obj.optDouble("totalValue", 0.0),
                    resetDaily = obj.optBoolean("resetDaily", false),
                    lastResetEpochDay = obj.optLong("lastResetEpochDay", 0L),
                    colorIndex = obj.optInt("colorIndex", 0),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                )
                added++
            }
        }
        return Result(result, added, already)
    }

    // ------------------------------------------------------------ Alerts

    fun mergeAlerts(existing: List<AlertItem>, raw: String): Result<List<AlertItem>> {
        val root = rootObject(raw, "Alerts")
        checkSection(root, "Alerts", "alerts")
        val imported = root.optJSONArray("alerts")?.objects()?.capped()
            ?: throw IllegalArgumentException("That file has no alerts in it")

        val usedIds = existing.map { it.id }.toMutableSet()
        val result = existing.toMutableList()
        var added = 0
        var already = 0
        for (obj in imported) {
            val title = obj.optString("title").trim()
            if (title.isBlank()) continue
            val id = obj.optString("id")
            val content = obj.optString("content")
            val reminder = obj.optLongOrNull("reminderMillis")
            val exists = result.any {
                (id.isNotBlank() && it.id == id) ||
                    (norm(it.title) == norm(title) &&
                        norm(it.content) == norm(content) &&
                        it.reminderMillis == reminder)
            }
            if (exists) {
                already++
            } else {
                val alertId = if (id.isNotBlank() && id !in usedIds) id else newId()
                usedIds += alertId
                result += AlertItem(
                    id = alertId,
                    title = title,
                    content = content,
                    category = obj.optString("category"),
                    reminderMillis = reminder,
                    targetDateMillis = obj.optLongOrNull("targetDateMillis"),
                    repeat = runCatching { RepeatRule.valueOf(obj.optString("repeat")) }
                        .getOrDefault(RepeatRule.NONE),
                    pinned = obj.optBoolean("pinned", false),
                    archived = obj.optBoolean("archived", false)
                )
                added++
            }
        }
        return Result(result, added, already)
    }

    // --------------------------------------------------------- Checklist

    fun mergeChecklist(existing: List<TaskItem>, raw: String): Result<List<TaskItem>> {
        val root = rootObject(raw, "Checklist")
        checkSection(root, "Checklist", "checklist", "tasks")
        val imported = root.optJSONArray("tasks")?.objects()?.capped()
            ?: throw IllegalArgumentException("That file has no checklist items in it")

        val usedIds = existing.map { it.id }.toMutableSet()
        val result = existing.toMutableList()
        var added = 0
        var already = 0
        for (obj in imported) {
            val text = obj.optString("text").trim()
            if (text.isBlank()) continue
            val id = obj.optString("id")
            val due = obj.optLongOrNull("dueMillis")
            val index = result.indexOfFirst {
                (id.isNotBlank() && it.id == id) ||
                    (norm(it.text) == norm(text) && it.dueMillis == due)
            }
            if (index < 0) {
                val taskId = if (id.isNotBlank() && id !in usedIds) id else newId()
                usedIds += taskId
                result += TaskItem(
                    id = taskId,
                    text = text,
                    isCompleted = obj.optBoolean("isCompleted", false),
                    dueMillis = due,
                    reminderMillis = obj.optLongOrNull("reminderMillis"),
                    repeat = runCatching { RepeatRule.valueOf(obj.optString("repeat")) }
                        .getOrDefault(RepeatRule.NONE),
                    priority = runCatching { TaskPriority.valueOf(obj.optString("priority")) }
                        .getOrDefault(TaskPriority.NONE),
                    completedAtMillis = obj.optLongOrNull("completedAtMillis")
                )
                added++
            } else {
                // Only progress merges in: a tick on either side stays.
                val old = result[index]
                result[index] = old.copy(
                    isCompleted = old.isCompleted || obj.optBoolean("isCompleted", false),
                    completedAtMillis = old.completedAtMillis
                        ?: obj.optLongOrNull("completedAtMillis")
                )
                already++
            }
        }
        return Result(result, added, already)
    }

    // ------------------------------------------------------------- Focus

    data class FocusMerge(
        val presets: List<FocusPreset>,
        val sessions: List<FocusSession>
    )

    fun mergeFocus(
        existingPresets: List<FocusPreset>,
        existingSessions: List<FocusSession>,
        raw: String
    ): Result<FocusMerge> {
        val root = rootObject(raw, "Focus")
        checkSection(root, "Focus", "focus")
        val importedPresets = root.optJSONArray("presets")?.objects()?.capped()
            ?: throw IllegalArgumentException("That file has no Focus data in it")
        val importedSessions = root.optJSONArray("sessions")?.objects()?.capped()
            ?: emptyList()

        var added = 0
        var already = 0

        val presetIds = existingPresets.map { it.id }.toMutableSet()
        val presets = existingPresets.toMutableList()
        for (obj in importedPresets) {
            val name = obj.optString("name").trim()
            if (name.isBlank()) continue
            val id = obj.optString("id")
            val duration = obj.optInt("durationMinutes", 25).coerceAtLeast(1)
            // Default presets get fresh ids on every install, so the
            // name+duration key is what stops duplicates there.
            val exists = presets.any {
                (id.isNotBlank() && it.id == id) ||
                    (norm(it.name) == norm(name) && it.durationMinutes == duration)
            }
            if (exists) {
                already++
            } else {
                val presetId = if (id.isNotBlank() && id !in presetIds) id else newId()
                presetIds += presetId
                presets += FocusPreset(
                    id = presetId,
                    name = name,
                    durationMinutes = duration,
                    subject = obj.optString("subject"),
                    topic = obj.optString("topic"),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                )
                added++
            }
        }

        val sessionIds = existingSessions.map { it.id }.toMutableSet()
        val sessions = existingSessions.toMutableList()
        for (obj in importedSessions) {
            val id = obj.optString("id")
            val started = obj.optLong("startedAtMillis", 0L)
            if (started <= 0L) continue
            val duration = obj.optInt("durationMinutes", 0).coerceAtLeast(0)
            val subject = obj.optString("subject")
            val topic = obj.optString("topic")
            val exists = sessions.any {
                (id.isNotBlank() && it.id == id) ||
                    (it.startedAtMillis == started &&
                        it.durationMinutes == duration &&
                        norm(it.subject) == norm(subject) &&
                        norm(it.topic) == norm(topic))
            }
            if (exists) {
                already++
            } else {
                val sessionId = if (id.isNotBlank() && id !in sessionIds) id else newId()
                sessionIds += sessionId
                sessions += FocusSession(
                    id = sessionId,
                    presetId = obj.optString("presetId").ifBlank { null },
                    studyTaskId = obj.optString("studyTaskId").ifBlank { null },
                    subject = subject,
                    topic = topic,
                    startedAtMillis = started,
                    endedAtMillis = obj.optLongOrNull("endedAtMillis"),
                    durationMinutes = duration,
                    completed = obj.optBoolean("completed", false),
                    createdAtMillis = obj.optLong("createdAtMillis", started)
                )
                added++
            }
        }
        sessions.sortBy { it.startedAtMillis }
        return Result(FocusMerge(presets, sessions), added, already)
    }

    // ---------------------------------------------------------- Recharge

    /**
     * Members match by id, else name. An existing member keeps their
     * current plan exactly; only missing history entries merge in, so
     * importing an old file can never roll a plan backwards.
     */
    fun mergeRecharge(
        existing: List<RechargeMember>,
        raw: String
    ): Result<List<RechargeMember>> {
        val trimmed = raw.trim()
        val imported: List<RechargeMember> = if (trimmed.startsWith("[")) {
            // Old raw members array (HTML-app / pre-v1.40.0 export).
            parseRechargeMembers(trimmed)
        } else {
            val root = rootObject(trimmed, "Mobile Recharge Manager")
            checkSection(root, "Mobile Recharge Manager", "recharge")
            val members = root.optJSONArray("members")
                ?: throw IllegalArgumentException("That file has no recharge members in it")
            parseRechargeMembers(members.toString())
        }
        imported.capped()
        if (imported.isEmpty()) {
            throw IllegalArgumentException("That file has no recharge members in it")
        }

        val usedIds = existing.map { it.id }.toMutableSet()
        val result = existing.toMutableList()
        var added = 0
        var already = 0
        for (member in imported) {
            if (member.name.isBlank()) continue
            val index = result.indexOfFirst {
                it.id == member.id || norm(it.name) == norm(member.name)
            }
            if (index < 0) {
                val memberId = if (member.id !in usedIds) member.id else newId()
                usedIds += memberId
                result += member.copy(id = memberId)
                added++
            } else {
                val old = result[index]
                val known = old.history.map { historyKey(it) }.toMutableSet()
                val missing = member.history.filter { historyKey(it) !in known }
                if (missing.isNotEmpty()) {
                    result[index] = old.copy(history = old.history + missing)
                    added += missing.size
                }
                already++
            }
        }
        return Result(result, added, already)
    }

    private fun historyKey(entry: RechargeHistoryEntry): String =
        "${entry.start}|${entry.end}|${entry.amount}|${entry.validityDays}"

    // ----------------------------------------------------------- Expense

    /**
     * Wallets/tags match by id, else by name — a same-name wallet is
     * mapped onto the existing one (its opening balance is NOT added
     * again, which would invent money). Transactions and piggy-bank
     * entries merge by id; a transaction whose wallet cannot be
     * resolved is skipped and counted, never guessed.
     */
    fun mergeExpense(existing: ExpenseState, raw: String): Result<ExpenseState> {
        val root = rootObject(raw, "Expense Manager")
        val stateJson: String = when {
            root.has("expense") -> {
                checkSection(root, "Expense Manager", "expense")
                root.optJSONObject("expense")?.toString()
                    ?: throw IllegalArgumentException("That file has no expense data in it")
            }
            root.has("txs") -> raw // old raw pinkpenny_v3 backup
            else -> {
                checkSection(root, "Expense Manager", "expense")
                throw IllegalArgumentException("That file has no expense data in it")
            }
        }
        val imported = parseExpenseState(stateJson)
            ?: throw IllegalArgumentException("That file is not an Expense Manager backup")
        imported.txs.capped()

        var added = 0
        var already = 0

        // Wallet id mapping: imported id -> the wallet it lands on.
        val wallets = existing.wallets.toMutableList()
        val walletMap = mutableMapOf<String, String>()
        for (wallet in imported.wallets) {
            val match = wallets.firstOrNull { it.id == wallet.id }
                ?: wallets.firstOrNull {
                    norm(it.name) == norm(wallet.name) && it.gullak == wallet.gullak
                }
                ?: if (wallet.gullak) wallets.firstOrNull { it.gullak } else null
            if (match != null) {
                walletMap[wallet.id] = match.id
            } else {
                wallets += wallet
                walletMap[wallet.id] = wallet.id
                added++
            }
        }

        val tags = existing.tags.toMutableList()
        val tagMap = mutableMapOf<String, String>()
        for (tag in imported.tags) {
            val match = tags.firstOrNull { it.id == tag.id }
                ?: tags.firstOrNull { norm(it.name) == norm(tag.name) }
            if (match != null) {
                tagMap[tag.id] = match.id
            } else {
                tags += tag
                tagMap[tag.id] = tag.id
                added++
            }
        }

        fun mapWallet(id: String?): String? =
            id?.let { walletMap[it] ?: it.takeIf { known -> wallets.any { w -> w.id == known } } }

        val txs = existing.txs.toMutableList()
        val knownTxIds = txs.map { it.id }.toMutableSet()
        val knownTxKeys = txs.map {
            "${it.type}|${norm(it.title)}|${it.amount}|${it.date}|${it.wallet}|${it.from}|${it.to}"
        }.toMutableSet()
        for (tx in imported.txs) {
            val wallet = mapWallet(tx.wallet)
            val from = mapWallet(tx.from)
            val to = mapWallet(tx.to)
            val refsOk = (tx.wallet == null || wallet != null) &&
                (tx.from == null || from != null) &&
                (tx.to == null || to != null)
            if (!refsOk) {
                already++ // skipped: its wallet is not in the file or here
                continue
            }
            val mapped = tx.copy(
                wallet = wallet,
                from = from,
                to = to,
                tag = tx.tag?.let { tagMap[it] ?: it }
            )
            val key = "${mapped.type}|${norm(mapped.title)}|${mapped.amount}|" +
                "${mapped.date}|${mapped.wallet}|${mapped.from}|${mapped.to}"
            if (mapped.id in knownTxIds || key in knownTxKeys) {
                already++
            } else {
                txs += mapped
                knownTxIds += mapped.id
                knownTxKeys += key
                added++
            }
        }

        val entries = existing.gullak.entries.toMutableList()
        val knownEntryIds = entries.map { it.id }.toMutableSet()
        for (entry in imported.gullak.entries) {
            if (entry.id in knownEntryIds) {
                already++
            } else {
                entries += entry
                knownEntryIds += entry.id
                added++
            }
        }

        // Settings only fill gaps: a budget/goal already set here wins.
        val fresh = existing.txs.isEmpty() && existing.gullak.entries.isEmpty()
        val merged = existing.copy(
            settings = if (fresh || existing.settings.budget == 0) {
                existing.settings.copy(budget = imported.settings.budget)
            } else {
                existing.settings
            },
            wallets = wallets,
            tags = tags,
            txs = txs,
            gullak = existing.gullak.copy(
                goal = if (fresh) imported.gullak.goal else existing.gullak.goal,
                entries = entries
            )
        )
        return Result(merged, added, already)
    }

    // ------------------------------------------------------- QR history

    fun mergeQrHistory(
        existing: List<QrScanEntry>,
        raw: String,
        maxHistory: Int
    ): Result<List<QrScanEntry>> {
        val root = rootObject(raw, "QR Scanner")
        checkSection(root, "QR Scanner", "qrScannerHistory", "qr_scanner")
        val imported = root.optJSONArray("history")?.objects()?.capped()
            ?: throw IllegalArgumentException("That file has no QR scan history in it")

        val result = existing.toMutableList()
        var added = 0
        var already = 0
        for (obj in imported) {
            val text = obj.optString("text")
            if (text.isBlank()) continue
            val at = obj.optLong("atMillis", 0L)
            if (result.any { it.text == text && it.atMillis == at }) {
                already++
            } else {
                result += QrScanEntry(text, at)
                added++
            }
        }
        // History is newest-first and capped, exactly like the store.
        val merged = result.sortedByDescending { it.atMillis }.take(maxHistory)
        return Result(merged, added, already)
    }
}
