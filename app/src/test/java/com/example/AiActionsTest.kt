package com.example

import com.example.util.AiAction
import com.example.util.AiActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The AI reply parser (v1.22.0): the new creation actions and the data-request
 * channel. Pure Kotlin, checked without an emulator.
 */
class AiActionsTest {

    @Test
    fun parse_readsTaskAlertStudyTaskAndGoal() {
        val reply = """
            Ho gaya, ye bana diye:
            ```json
            {"actions":[
              {"type":"task","text":"Maths ke 20 sawal","due":"20/12/2026","priority":"high"},
              {"type":"alert","title":"Fees bharni hai","content":"Kal subah","reminder":"18/12/2026"},
              {"type":"study_task","course":"RRB NTPC","subject":"Maths","topic":"Algebra","class":"Chapter 3","deadline":"22/12/2026"},
              {"type":"goal","title":"Roz 2 litre paani","target":2}
            ]}
            ```
        """.trimIndent()
        val parsed = AiActions.parse(reply)
        assertEquals(4, parsed.actions.size)
        assertTrue(parsed.text.startsWith("Ho gaya"))

        val task = parsed.actions[0] as AiAction.AddTask
        assertEquals("Maths ke 20 sawal", task.text)
        assertTrue(task.dueMillis != null)
        assertEquals(com.example.data.model.TaskPriority.HIGH, task.priority)

        val alert = parsed.actions[1] as AiAction.AddAlert
        assertEquals("Fees bharni hai", alert.title)
        assertTrue(alert.reminderMillis != null)

        val study = parsed.actions[2] as AiAction.AddStudyTask
        assertEquals("RRB NTPC", study.course)
        assertEquals("Chapter 3", study.className)

        val goal = parsed.actions[3] as AiAction.AddGoal
        assertEquals("Roz 2 litre paani", goal.title)
        assertEquals(2.0, goal.targetValue, 0.001)
    }

    @Test
    fun parse_dropsInvalidActionsButKeepsValidOnes() {
        val reply = """
            ```json
            {"actions":[
              {"type":"task","text":"  "},
              {"type":"task","text":"Valid task"},
              {"type":"countdown","title":"Bad date","date":"31/02/2027"},
              {"type":"unknown","title":"Nope"}
            ]}
            ```
        """.trimIndent()
        val parsed = AiActions.parse(reply)
        assertEquals(1, parsed.actions.size)
        assertEquals("Valid task", (parsed.actions[0] as AiAction.AddTask).text)
    }

    @Test
    fun parse_readsDataRequests() {
        val reply = """
            Pehle tumhare tasks dekh leta hoon:
            ```json
            {"data_requests":[{"type":"tasks"},{"type":"study"},{"type":"bogus"}]}
            ```
        """.trimIndent()
        val parsed = AiActions.parse(reply)
        assertEquals(listOf("tasks", "study"), parsed.dataRequests.map { it.type })
        assertTrue(parsed.actions.isEmpty())
    }

    @Test
    fun parse_mapsCountdownToAlertWithDateAndDropsBanner() {
        // v1.29.0: no standalone countdowns or banners — "countdown" becomes
        // an alert with a target date, "banner" is an unknown type now and
        // is dropped like any other unknown type.
        val reply = """
            ```json
            {"actions":[
              {"type":"countdown","title":"RRB NTPC Exam","date":"15/03/2027"},
              {"type":"banner","title":"Aaj 2 ghante Maths","body":"Ek chapter","color":"pink"},
              {"type":"cards","deck":"AI: GK","cards":[{"front":"Capital of India?","back":"New Delhi"}]}
            ]}
            ```
        """.trimIndent()
        val parsed = AiActions.parse(reply)
        assertEquals(2, parsed.actions.size)
        val alert = parsed.actions[0] as AiAction.AddAlert
        assertEquals("RRB NTPC Exam", alert.title)
        assertTrue(alert.targetDateMillis != null)
        assertTrue(parsed.actions[1] is AiAction.AddCards)
    }

    @Test
    fun parse_alertWithDateKeepsTargetDate() {
        val reply = """
            ```json
            {"actions":[
              {"type":"alert","title":"RRB NTPC Exam","content":"Admit card in February","date":"15/03/2027"}
            ]}
            ```
        """.trimIndent()
        val parsed = AiActions.parse(reply)
        assertEquals(1, parsed.actions.size)
        val alert = parsed.actions[0] as AiAction.AddAlert
        assertEquals("RRB NTPC Exam", alert.title)
        assertEquals("Admit card in February", alert.content)
        assertTrue(alert.targetDateMillis != null)
        assertTrue(alert.reminderMillis == null)
    }
}
