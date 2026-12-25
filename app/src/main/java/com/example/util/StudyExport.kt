package com.example.util

import com.example.data.model.StudyCourse
import com.example.data.model.StudyStatus
import com.example.data.model.status
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Study Manager export text/JSON (v1.40.0, Item 4). The JSON backup now
 * carries the stable id of every course/subject/topic/class plus
 * completedAt/studiedMinutes, so [LauncherImport] can merge a fresh file
 * into existing data without losing completed ticks. Files made by older
 * versions (names only) still import — they merge by name path.
 * Share-as-PDF renders [toPlainText] through [LauncherExport.textToPdf].
 */
object StudyExport {

    private fun date(millis: Long?): String {
        if (millis == null) return "—"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun toJson(courses: List<StudyCourse>): String {
        val coursesArr = JSONArray()
        for (course in courses) {
            val courseObj = JSONObject()
            courseObj.put("id", course.id)
            courseObj.put("name", course.name)
            val subjectsArr = JSONArray()
            for (subject in course.subjects) {
                val subjectObj = JSONObject()
                subjectObj.put("id", subject.id)
                subjectObj.put("name", subject.name)
                val topicsArr = JSONArray()
                for (topic in subject.topics) {
                    val topicObj = JSONObject()
                    topicObj.put("id", topic.id)
                    topicObj.put("name", topic.name)
                    topicObj.put("deadline", topic.deadlineMillis ?: JSONObject.NULL)
                    topicObj.put("alert", topic.alertMillis ?: JSONObject.NULL)
                    topicObj.put("studiedMinutes", topic.studiedMinutes)
                    val classesArr = JSONArray()
                    for (clazz in topic.classes) {
                        val classObj = JSONObject()
                        classObj.put("id", clazz.id)
                        classObj.put("name", clazz.name)
                        classObj.put("completed", clazz.isCompleted)
                        classObj.put("deadline", clazz.deadlineMillis ?: JSONObject.NULL)
                        classObj.put("alert", clazz.alertMillis ?: JSONObject.NULL)
                        classObj.put("completedAt", clazz.completedAtMillis ?: JSONObject.NULL)
                        classObj.put("studiedMinutes", clazz.studiedMinutes)
                        classesArr.put(classObj)
                    }
                    topicObj.put("classes", classesArr)
                    topicsArr.put(topicObj)
                }
                subjectObj.put("topics", topicsArr)
                subjectsArr.put(subjectObj)
            }
            courseObj.put("subjects", subjectsArr)
            coursesArr.put(courseObj)
        }
        val root = JSONObject()
        root.put("app", "SP Launcher")
        root.put("section", "studyManager")
        root.put("formatVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("courses", coursesArr)
        return root.toString(2)
    }

    fun toPlainText(courses: List<StudyCourse>): String {
        val sb = StringBuilder()
        sb.append("SP Launcher — Study Manager\n")
        sb.append("Exported: ").append(date(System.currentTimeMillis())).append("\n\n")

        var total = 0
        var done = 0
        var missed = 0
        var pending = 0

        for (course in courses) {
            sb.append("COURSE: ").append(course.name).append("\n")
            for (subject in course.subjects) {
                sb.append("  SUBJECT: ").append(subject.name).append("\n")
                for (topic in subject.topics) {
                    sb.append("    TOPIC: ").append(topic.name)
                    if (topic.deadlineMillis != null) {
                        sb.append("  [deadline: ").append(date(topic.deadlineMillis)).append("]")
                    }
                    sb.append("\n")
                    for (clazz in topic.classes) {
                        total++
                        when (clazz.status()) {
                            StudyStatus.COMPLETED -> done++
                            StudyStatus.MISSED -> missed++
                            StudyStatus.PENDING -> pending++
                        }
                        sb.append("      ").append(if (clazz.isCompleted) "[x]" else "[ ]").append(" ").append(clazz.name)
                        if (clazz.deadlineMillis != null) {
                            sb.append("  (deadline: ").append(date(clazz.deadlineMillis)).append(")")
                        }
                        sb.append("\n")
                    }
                }
            }
        }
        sb.append("\nSummary: ").append(done).append("/").append(total)
            .append(" completed, ").append(missed).append(" missed, ").append(pending).append(" pending\n")
        return sb.toString()
    }
}
