package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.AlertItem
import com.example.data.model.GoalItem
import com.example.data.model.TaskItem
import com.example.ui.screens.QrScanEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Export & Share for the Launcher apps (v1.36.0, FUTURE_UPDATES §24).
 *
 * Text / JSON / PDF for Goals, Alerts, Checklist, Progress and the QR
 * Scanner history — offered from each app's ⋮ menu in Settings > Apps.
 * (Study Manager, Expense Manager and Mobile Recharge Manager already
 * had their own internal export, so they get no ⋮ export; theirs was
 * upgraded in place instead. Study Popups and Focus have no export.)
 *
 * Export writes through SAF CreateDocument (like StudyExport). Share
 * stages the file in cacheDir/exports/ and sends it through the
 * FileProvider already in the manifest (file_paths.xml lists exports/).
 * Framework APIs only — no new dependency.
 */
object LauncherExport {

    enum class Format(val label: String, val extension: String, val mimeType: String) {
        TEXT("Text", "txt", "text/plain"),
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
            Format.TEXT -> Payload(
                "$baseName.txt", format.mimeType, text.toByteArray(Charsets.UTF_8)
            )
            Format.JSON -> Payload(
                "$baseName.json", format.mimeType, json.toByteArray(Charsets.UTF_8)
            )
            Format.PDF -> Payload("$baseName.pdf", format.mimeType, textToPdf(text))
        }

    private fun root(section: String): JSONObject = JSONObject().apply {
        put("app", "SP Launcher")
        put("section", section)
        put("exportedAt", System.currentTimeMillis())
    }

    // ------------------------------------------------------------- Goals

    fun goals(goals: List<GoalItem>, format: Format): Payload {
        val sb = StringBuilder()
        sb.append("SP Launcher — Goals\n")
        sb.append("Exported: ").append(date(System.currentTimeMillis())).append("\n\n")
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
                put("createdAtMillis", goal.createdAtMillis)
            })
        }
        val json = root("goals").put("goals", arr).toString(2)
        return payload("sp-launcher-goals", format, sb.toString(), json)
    }

    // ------------------------------------------------------------ Alerts

    fun alerts(alerts: List<AlertItem>, format: Format): Payload {
        val sb = StringBuilder()
        sb.append("SP Launcher — Alerts\n")
        sb.append("Exported: ").append(date(System.currentTimeMillis())).append("\n\n")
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
        val sb = StringBuilder()
        sb.append("SP Launcher — Checklist\n")
        sb.append("Exported: ").append(date(System.currentTimeMillis())).append("\n\n")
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
        val sb = StringBuilder()
        sb.append("SP Launcher — Progress (7 days)\n")
        sb.append("Exported: ").append(date(System.currentTimeMillis())).append("\n\n")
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

    // ------------------------------------------------------- QR history

    fun qrHistory(history: List<QrScanEntry>, format: Format): Payload {
        val sb = StringBuilder()
        sb.append("SP Launcher — QR Scanner History\n")
        sb.append("Exported: ").append(date(System.currentTimeMillis())).append("\n\n")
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

    /** Shares plain text as a staged .txt file (Expense/Recharge summaries). */
    fun shareText(context: Context, fileName: String, text: String, chooserTitle: String): Boolean =
        share(
            context,
            Payload(fileName, Format.TEXT.mimeType, text.toByteArray(Charsets.UTF_8)),
            chooserTitle
        )

    /** Shares JSON text as a staged .json file (internal-export backups). */
    fun shareJson(context: Context, fileName: String, json: String, chooserTitle: String): Boolean =
        share(
            context,
            Payload(fileName, Format.JSON.mimeType, json.toByteArray(Charsets.UTF_8)),
            chooserTitle
        )

    // ---------------------------------------------------------------- PDF

    /**
     * Plain text -> a simple multi-page PDF (framework PdfDocument, same
     * page size as StudyExport). Long lines wrap; the first line is the
     * heading. Used by every text-shaped export above and by the Expense
     * summary / Recharge list upgrades.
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
