package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.AlertItem
import com.example.data.model.ExpenseState
import com.example.data.model.FlashcardItem
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSession
import com.example.data.model.GoalItem
import com.example.data.model.RechargeMember
import com.example.data.model.StudyCourse
import com.example.data.model.StudyPopupSettings
import com.example.data.model.TaskItem
import com.example.data.model.daysLeft
import com.example.data.model.gullakBalance
import com.example.data.model.inr
import com.example.data.model.monthlyEstimate
import com.example.data.model.prettyIsoDate
import com.example.data.model.toJson
import com.example.data.model.totalMoney
import com.example.data.model.walletBalance
import com.example.ui.screens.QrScanEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Import / Export / Share for the Launcher apps (v1.40.0, Item 4).
 *
 * Exactly two file formats exist now, for every Launcher app:
 *  - JSON = the app's own backup file. Export writes it, Import reads it
 *    back and MERGES it (see [LauncherImport]) — importing never
 *    overwrites or deletes what is already on the phone.
 *  - PDF = the share format. Share stages a readable PDF and opens the
 *    share sheet.
 * The old Text format and the scattered internal export buttons are gone;
 * all three actions live in each app's ⋮ menu in Settings > Apps.
 * (Progress is a derived view of the other apps, so it exports/shares
 * only — there is no stored Progress data an import could merge into.)
 *
 * Export writes through SAF CreateDocument. Share stages the file in
 * cacheDir/exports/ and sends it through the FileProvider already in
 * the manifest. Framework APIs only — no new dependency.
 */
object LauncherExport {

    enum class Format(val label: String, val extension: String, val mimeType: String) {
        JSON("JSON", "json", "application/json"),
        PDF("PDF", "pdf", "application/pdf")
    }

    /** One ready-to-write export: file name, MIME type and the bytes. */
    data class Payload(val fileName: String, val mimeType: String, val bytes: ByteArray)

    private fun date(millis: Long?): String {
        if (millis == null) return "—"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
    }

    private fun payload(baseName: String, format: Format, text: String, json: String): Payload =
        when (format) {
            Format.JSON -> Payload(
                "$baseName.json", format.mimeType, json.toByteArray(Charsets.UTF_8)
            )
            Format.PDF -> Payload("$baseName.pdf", format.mimeType, textToPdf(text))
        }

    private fun root(section: String): JSONObject = JSONObject().apply {
        put("app", "SP Launcher")
        put("section", section)
        put("formatVersion", 1)
        put("exportedAt", System.currentTimeMillis())
    }

    private fun header(title: String): StringBuilder = StringBuilder().apply {
        append("SP Launcher — ").append(title).append("\n")
        append("Exported: ").append(date(System.currentTimeMillis())).append("\n\n")
    }

    // ------------------------------------------------------- Study Manager

    fun study(courses: List<StudyCourse>, format: Format): Payload =
        payload(
            "sp-launcher-study", format,
            StudyExport.toPlainText(courses), StudyExport.toJson(courses)
        )

    // -------------------------------------------------------- Study Popups

    fun popups(
        cards: List<FlashcardItem>,
        settings: StudyPopupSettings,
        format: Format
    ): Payload {
        val sb = header("Study Popups")
        sb.append("Popups: ").append(if (settings.enabled) "on" else "off")
            .append(", ").append(clock(settings.startMinutes))
            .append(" to ").append(clock(settings.stopMinutes))
            .append(", every ").append(settings.intervalMinutes).append(" minutes")
            .append(", via ").append(
                if (settings.delivery == StudyPopupSettings.DELIVERY_OVERLAY) {
                    "overlay window"
                } else {
                    "notification"
                }
            ).append("\n\n")
        if (cards.isEmpty()) sb.append("No cards yet.\n")
        for (card in cards) {
            sb.append("- ").append(card.front).append("\n")
            sb.append("  ").append(card.back.replace("\n", "\n  ")).append("\n")
            if (card.deck.isNotBlank()) sb.append("  Deck: ").append(card.deck).append("\n")
            if (card.locked) sb.append("  [mastered]\n")
        }
        val arr = JSONArray()
        for (card in cards) {
            arr.put(JSONObject().apply {
                put("id", card.id)
                put("front", card.front)
                put("back", card.back)
                put("locked", card.locked)
                put("repeatStage", card.repeatStage)
                put("nextDueMillis", card.nextDueMillis ?: JSONObject.NULL)
                put("deck", card.deck)
                put("masteredAtMillis", card.masteredAtMillis ?: JSONObject.NULL)
            })
        }
        val json = root("studyPopups")
            .put("settings", JSONObject().apply {
                put("enabled", settings.enabled)
                put("startMinutes", settings.startMinutes)
                put("stopMinutes", settings.stopMinutes)
                put("intervalMinutes", settings.intervalMinutes)
                put("delivery", settings.delivery)
                put("disabledDecks", JSONArray(settings.disabledDecks))
            })
            .put("cards", arr)
            .toString(2)
        return payload("sp-launcher-study-popups", format, sb.toString(), json)
    }

    private fun clock(minutes: Int): String =
        "%d:%02d".format(minutes / 60, minutes % 60)

    // ------------------------------------------------------------- Goals

    fun goals(goals: List<GoalItem>, format: Format): Payload {
        val sb = header("Goals")
        if (goals.isEmpty()) sb.append("No goals yet.\n")
        for (goal in goals) {
            sb.append("- ").append(goal.title)
            sb.append("  [").append(goal.type.name.lowercase()).append("]")
            sb.append("\n  Current: ").append(trimNumber(goal.currentValue))
            if (goal.type.name == "LIMITED") {
                sb.append(" / ").append(trimNumber(goal.targetValue))
            }
            sb.append("  Total: ").append(trimNumber(goal.totalValue))
            sb.append("\n  Step: +").append(trimNumber(goal.stepValue))
            if (goal.stepLabel.isNotBlank()) sb.append(" (").append(goal.stepLabel).append(")")
            sb.append("\n  ").append(goal.startText).append(" -> ").append(goal.endText)
            if (goal.resetDaily) sb.append("\n  Resets daily")
            sb.append("\n")
        }
        val arr = JSONArray()
        for (goal in goals) {
            arr.put(JSONObject().apply {
                put("id", goal.id)
                put("title", goal.title)
                put("type", goal.type.name)
                put("startText", goal.startText)
                put("endText", goal.endText)
                put("stepValue", goal.stepValue)
                put("stepLabel", goal.stepLabel)
                put("targetValue", goal.targetValue)
                put("currentValue", goal.currentValue)
                put("totalValue", goal.totalValue)
                put("resetDaily", goal.resetDaily)
                put("lastResetEpochDay", goal.lastResetEpochDay)
                put("colorIndex", goal.colorIndex)
                put("createdAtMillis", goal.createdAtMillis)
            })
        }
        val json = root("goals").put("goals", arr).toString(2)
        return payload("sp-launcher-goals", format, sb.toString(), json)
    }

    // ------------------------------------------------------------ Alerts

    fun alerts(alerts: List<AlertItem>, format: Format): Payload {
        val sb = header("Alerts")
        if (alerts.isEmpty()) sb.append("No alerts yet.\n")
        for (alert in alerts) {
            sb.append("- ").append(alert.title)
            if (alert.pinned) sb.append("  [pinned]")
            if (alert.archived) sb.append("  [archived]")
            sb.append("\n")
            if (alert.content.isNotBlank()) sb.append("  ").append(alert.content).append("\n")
            if (alert.category.isNotBlank()) sb.append("  Tag: ").append(alert.category).append("\n")
            if (alert.reminderMillis != null) {
                sb.append("  Reminder: ").append(date(alert.reminderMillis))
                sb.append(" (").append(alert.repeat.name.lowercase()).append(")\n")
            }
            if (alert.targetDateMillis != null) {
                sb.append("  Target date: ").append(date(alert.targetDateMillis)).append("\n")
            }
        }
        val arr = JSONArray()
        for (alert in alerts) {
            arr.put(JSONObject().apply {
                put("id", alert.id)
                put("title", alert.title)
                put("content", alert.content)
                put("category", alert.category)
                put("reminderMillis", alert.reminderMillis ?: JSONObject.NULL)
                put("targetDateMillis", alert.targetDateMillis ?: JSONObject.NULL)
                put("repeat", alert.repeat.name)
                put("pinned", alert.pinned)
                put("archived", alert.archived)
            })
        }
        val json = root("alerts").put("alerts", arr).toString(2)
        return payload("sp-launcher-alerts", format, sb.toString(), json)
    }

    // --------------------------------------------------------- Checklist

    fun checklist(tasks: List<TaskItem>, format: Format): Payload {
        val sb = header("Checklist")
        if (tasks.isEmpty()) sb.append("No checklist items yet.\n")
        var done = 0
        for (task in tasks) {
            if (task.isCompleted) done++
            sb.append(if (task.isCompleted) "[x] " else "[ ] ").append(task.text)
            if (task.priority.name != "NONE") {
                sb.append("  [").append(task.priority.name.lowercase()).append("]")
            }
            sb.append("\n")
            if (task.dueMillis != null) sb.append("    Due: ").append(date(task.dueMillis)).append("\n")
            if (task.reminderMillis != null) {
                sb.append("    Reminder: ").append(date(task.reminderMillis))
                sb.append(" (").append(task.repeat.name.lowercase()).append(")\n")
            }
            if (task.completedAtMillis != null) {
                sb.append("    Completed: ").append(date(task.completedAtMillis)).append("\n")
            }
        }
        sb.append("\nSummary: ").append(done).append("/").append(tasks.size).append(" completed\n")
        val arr = JSONArray()
        for (task in tasks) {
            arr.put(JSONObject().apply {
                put("id", task.id)
                put("text", task.text)
                put("isCompleted", task.isCompleted)
                put("dueMillis", task.dueMillis ?: JSONObject.NULL)
                put("reminderMillis", task.reminderMillis ?: JSONObject.NULL)
                put("repeat", task.repeat.name)
                put("priority", task.priority.name)
                put("completedAtMillis", task.completedAtMillis ?: JSONObject.NULL)
            })
        }
        val json = root("checklist").put("tasks", arr).toString(2)
        return payload("sp-launcher-checklist", format, sb.toString(), json)
    }

    // ---------------------------------------------------------- Progress

    fun progress(week: List<ProgressCalc.ProgressDay>, format: Format): Payload {
        val sb = header("Progress (7 days)")
        val arr = JSONArray()
        for (day in week) {
            val dayDate = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
                .format(Date(day.sampleMillis))
            sb.append(dayDate).append(" (").append(day.label).append(")\n")
            sb.append("  Checklist: ").append(day.checklist.done).append("/").append(day.checklist.total).append("\n")
            sb.append("  Study tasks: ").append(day.study.done).append("/").append(day.study.total).append("\n")
            sb.append("  Alerts: ").append(day.alerts.done).append("/").append(day.alerts.total).append("\n")
            sb.append("  Study Popups: ").append(day.popups.done).append("/").append(day.popups.total).append("\n")
            sb.append("  Focus: ").append(day.focus.done).append("/").append(day.focus.total)
            sb.append(" sessions, ").append(day.focusMinutes).append(" minutes\n\n")
            arr.put(JSONObject().apply {
                put("epochDay", day.epochDay)
                put("offset", day.offset)
                put("dateMillis", day.sampleMillis)
                put("checklist", dayProgressJson(day.checklist))
                put("study", dayProgressJson(day.study))
                put("alerts", dayProgressJson(day.alerts))
                put("popups", dayProgressJson(day.popups))
                put("focus", dayProgressJson(day.focus))
                put("focusMinutes", day.focusMinutes)
            })
        }
        val json = root("progress").put("days", arr).toString(2)
        return payload("sp-launcher-progress", format, sb.toString(), json)
    }

    private fun dayProgressJson(progress: ProgressCalc.DayProgress): JSONObject =
        JSONObject().apply {
            put("done", progress.done)
            put("total", progress.total)
        }

    // ------------------------------------------------------------- Focus

    fun focus(
        presets: List<FocusPreset>,
        sessions: List<FocusSession>,
        format: Format
    ): Payload {
        val sb = header("Focus")
        sb.append("Presets:\n")
        if (presets.isEmpty()) sb.append("  No presets yet.\n")
        for (preset in presets) {
            sb.append("- ").append(preset.name)
                .append("  ").append(preset.durationMinutes).append(" minutes")
            if (preset.subject.isNotBlank()) sb.append("  (").append(preset.subject)
            if (preset.topic.isNotBlank()) sb.append(" > ").append(preset.topic)
            if (preset.subject.isNotBlank()) sb.append(")")
            sb.append("\n")
        }
        val totalMinutes = sessions.sumOf { it.durationMinutes }
        sb.append("\nSessions: ").append(sessions.size)
            .append(", total ").append(totalMinutes).append(" minutes\n\n")
        for (session in sessions.sortedByDescending { it.startedAtMillis }.take(100)) {
            sb.append("- ").append(date(session.startedAtMillis))
                .append("  ").append(session.durationMinutes).append(" minutes")
            if (session.completed) sb.append("  [completed]")
            val label = listOf(session.subject, session.topic)
                .filter { it.isNotBlank() }.joinToString(" > ")
            if (label.isNotBlank()) sb.append("\n  ").append(label)
            sb.append("\n")
        }
        if (sessions.size > 100) {
            sb.append("\n(Only the latest 100 sessions are shown in this PDF; ")
            sb.append("the JSON backup holds all ").append(sessions.size).append(".)\n")
        }
        val presetArr = JSONArray()
        for (preset in presets) {
            presetArr.put(JSONObject().apply {
                put("id", preset.id)
                put("name", preset.name)
                put("durationMinutes", preset.durationMinutes)
                put("subject", preset.subject)
                put("topic", preset.topic)
                put("createdAtMillis", preset.createdAtMillis)
            })
        }
        val sessionArr = JSONArray()
        for (session in sessions) {
            sessionArr.put(JSONObject().apply {
                put("id", session.id)
                put("presetId", session.presetId ?: JSONObject.NULL)
                put("studyTaskId", session.studyTaskId ?: JSONObject.NULL)
                put("subject", session.subject)
                put("topic", session.topic)
                put("startedAtMillis", session.startedAtMillis)
                put("endedAtMillis", session.endedAtMillis ?: JSONObject.NULL)
                put("durationMinutes", session.durationMinutes)
                put("completed", session.completed)
                put("createdAtMillis", session.createdAtMillis)
            })
        }
        val json = root("focus")
            .put("presets", presetArr)
            .put("sessions", sessionArr)
            .toString(2)
        return payload("sp-launcher-focus", format, sb.toString(), json)
    }

    // ---------------------------------------------------------- Recharge

    fun recharge(members: List<RechargeMember>, format: Format): Payload {
        val sb = header("Mobile Recharge Manager")
        sb.append("Total monthly estimate: ₹")
            .append(members.sumOf { it.monthlyEstimate() }).append(" / month\n\n")
        if (members.isEmpty()) sb.append("No members yet.\n")
        for (member in members) {
            sb.append("- ").append(member.name).append("\n")
            sb.append("  Plan: ₹").append(member.amount)
                .append(" · ").append(member.validityDays).append(" days")
                .append(" · ₹").append(member.monthlyEstimate()).append("/month\n")
            sb.append("  Start: ").append(prettyIsoDate(member.start))
                .append("  End: ").append(prettyIsoDate(member.end))
            val left = member.daysLeft()
            if (left != null) sb.append("  (").append(left).append(" days left)")
            sb.append("\n")
            if (member.note.isNotBlank()) {
                sb.append("  Note: ").append(member.note).append("\n")
            }
            if (member.history.isNotEmpty()) {
                sb.append("  History:\n")
                for (entry in member.history) {
                    sb.append("    ").append(prettyIsoDate(entry.start))
                        .append(" to ").append(prettyIsoDate(entry.end))
                        .append(" · ₹").append(entry.amount)
                        .append(" · ").append(entry.validityDays).append(" days\n")
                }
            }
        }
        val arr = JSONArray()
        members.forEach { arr.put(it.toJson()) }
        val json = root("recharge").put("members", arr).toString(2)
        return payload("sp-launcher-recharge", format, sb.toString(), json)
    }

    // ----------------------------------------------------------- Expense

    fun expense(state: ExpenseState, format: Format): Payload {
        val sb = header("Expense Manager")
        sb.append("Total money: ").append(inr(state.totalMoney())).append("\n")
        sb.append("Piggy bank: ").append(inr(state.gullakBalance()))
            .append(" of ").append(inr(state.gullak.goal)).append(" goal\n")
        if (state.settings.budget > 0) {
            sb.append("Monthly budget: ").append(inr(state.settings.budget)).append("\n")
        }
        sb.append("\nWallets:\n")
        for (wallet in state.wallets) {
            sb.append("- ").append(wallet.name).append(": ")
                .append(inr(state.walletBalance(wallet.id))).append("\n")
        }
        sb.append("\nRecent transactions:\n")
        if (state.txs.isEmpty()) sb.append("No transactions yet.\n")
        val recent = state.txs.sortedByDescending { it.date }.take(200)
        for (tx in recent) {
            sb.append("- ").append(prettyIsoDate(tx.date)).append("  ")
                .append(tx.type).append("  ").append(tx.title)
                .append("  ").append(inr(tx.amount))
            if (tx.refused) sb.append("  [refused]")
            if (tx.note.isNotBlank()) sb.append("\n  ").append(tx.note)
            sb.append("\n")
        }
        if (state.txs.size > recent.size) {
            sb.append("\n(Only the latest ").append(recent.size)
            sb.append(" transactions are shown in this PDF; the JSON backup holds all ")
            sb.append(state.txs.size).append(".)\n")
        }
        // The backup keeps the app's own stored shape (pinkpenny_v3)
        // inside the envelope, so merge-import and old files agree.
        val json = root("expense").put("expense", state.toJson()).toString(2)
        return payload("sp-launcher-expense", format, sb.toString(), json)
    }

    // ------------------------------------------------------- QR history

    fun qrHistory(history: List<QrScanEntry>, format: Format): Payload {
        val sb = header("QR Scanner History")
        if (history.isEmpty()) sb.append("No scans yet.\n")
        for (entry in history) {
            sb.append("- ").append(date(entry.atMillis)).append("\n")
            sb.append("  ").append(entry.text.replace("\n", "\n  ")).append("\n")
        }
        val arr = JSONArray()
        for (entry in history) {
            arr.put(JSONObject().apply {
                put("text", entry.text)
                put("atMillis", entry.atMillis)
            })
        }
        val json = root("qrScannerHistory").put("history", arr).toString(2)
        return payload("sp-launcher-qr-history", format, sb.toString(), json)
    }

    // ------------------------------------------------------------ Sharing

    /**
     * Stages [payload] in cacheDir/exports/ and opens the share sheet.
     * Returns false when the file cannot be staged or no app can take it.
     */
    fun share(context: Context, payload: Payload, chooserTitle: String): Boolean {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, payload.fileName)
            file.writeBytes(payload.bytes)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = payload.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    // ---------------------------------------------------------------- PDF

    /**
     * Plain text -> a simple multi-page PDF (framework PdfDocument).
     * Long lines wrap; the first line is the heading.
     */
    fun textToPdf(text: String): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val lineHeight = 16f
        val maxChars = 88
        val headingPaint = Paint().apply {
            color = Color.BLACK
            textSize = 16f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply { color = Color.BLACK; textSize = 11f }

        var pageNumber = 1
        var page = doc.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        )
        var canvas = page.canvas
        var y = margin + 10f

        fun newPage() {
            doc.finishPage(page)
            pageNumber++
            page = doc.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            canvas = page.canvas
            y = margin + 10f
        }

        fun line(lineText: String, paint: Paint = bodyPaint) {
            // Wrap long lines so nothing runs off the page edge.
            val chunks = if (lineText.length <= maxChars) {
                listOf(lineText)
            } else {
                lineText.chunked(maxChars)
            }
            for (chunk in chunks) {
                if (y > pageHeight - margin) newPage()
                canvas.drawText(chunk, margin, y, paint)
                y += lineHeight
            }
        }

        val lines = text.lines()
        lines.forEachIndexed { index, raw ->
            line(raw, if (index == 0) headingPaint else bodyPaint)
        }

        doc.finishPage(page)
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    private fun trimNumber(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
}
