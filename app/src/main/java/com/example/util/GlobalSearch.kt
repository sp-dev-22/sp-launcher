package com.example.util

import com.example.data.model.AlertItem
import com.example.data.model.AppInfo
import com.example.data.model.ContactEntry
import com.example.data.model.FlashcardItem
import com.example.data.model.StudyCourse
import com.example.data.model.TaskItem
import com.example.data.model.allClassRefs
import java.util.Locale

enum class SearchKind { APP, TASK, NOTE, CLASS, CARD, CONTACT }

data class SearchHit(
    val kind: SearchKind,
    val title: String,
    val subtitle: String,
    val refId: String,
)

/**
 * One search box over everything the app knows: apps, tasks, notes,
 * study classes, cards.
 *
 * v1.41.0 search-lag fix. The old search ran inside composition on
 * every keystroke and, for study classes, rebuilt every class ref
 * and its "Course > Subject > Topic > Class" path label (2,290 of
 * them) and case-folded each one, per keystroke, on the UI thread —
 * typing stuttered. It also filtered each whole list before taking
 * the first 25, so even a query matching early scanned everything.
 *
 * Now the searchable text is lowercased ONCE into an [Index] when
 * the underlying data changes (built off the UI thread by the
 * caller), and a query is a plain substring scan over those ready
 * strings that stops at [perKind] hits per kind. Results — kinds,
 * order, cap, titles, subtitles — are exactly what they were.
 */
object GlobalSearch {

    /** One indexed row: the hit it produces plus its ready-to-scan text. */
    internal class Entry(
        val hit: SearchHit,
        val haystacks: List<String>,
        val digits: String = "",
    )

    /**
     * The prebuilt search index. Build it when the data changes (off
     * the UI thread), then [search] it per keystroke.
     */
    class Index internal constructor(
        private val byKind: List<List<Entry>>,
    ) {
        fun search(query: String, perKind: Int = 25): List<SearchHit> {
            val q = query.trim().lowercase(Locale.ROOT)
            if (q.isBlank()) return emptyList()
            val queryDigits = PhoneNumbers.digits(q)
            val out = mutableListOf<SearchHit>()
            for (entries in byKind) {
                var taken = 0
                for (entry in entries) {
                    if (taken >= perKind) break
                    val matches = entry.haystacks.any { it.contains(q) } ||
                        (queryDigits.length >= 3 && entry.digits.contains(queryDigits))
                    if (matches) {
                        out.add(entry.hit)
                        taken++
                    }
                }
            }
            return out
        }
    }

    fun index(
        apps: List<AppInfo>,
        tasks: List<TaskItem>,
        alerts: List<AlertItem>,
        courses: List<StudyCourse>,
        cards: List<FlashcardItem>,
        contacts: List<ContactEntry> = emptyList(),
    ): Index {
        fun lower(text: String): String = text.lowercase(Locale.ROOT)

        // Kind order is the result order: apps, contacts, tasks,
        // notes, study classes, cards — as it has always been.
        val appEntries = apps.map { app ->
            Entry(
                // refId is the entry identity (v1.41.0), so a dual-icon
                // app's second icon opens itself, not the main entry.
                hit = SearchHit(SearchKind.APP, app.label, "App", app.id),
                haystacks = listOf(lower(app.label)),
            )
        }
        // Contacts match on the name, or on the number when the query
        // is digits (digits precomputed here, not per keystroke).
        val contactEntries = contacts.map { entry ->
            Entry(
                hit = SearchHit(SearchKind.CONTACT, entry.name, entry.number, entry.id),
                haystacks = listOf(lower(entry.name)),
                digits = PhoneNumbers.digits(entry.number),
            )
        }
        val taskEntries = tasks.map { task ->
            Entry(
                hit = SearchHit(
                    SearchKind.TASK,
                    task.text,
                    if (task.isCompleted) "Task - done" else "Task",
                    task.id,
                ),
                haystacks = listOf(lower(task.text)),
            )
        }
        val noteEntries = alerts.filter { !it.archived }.map { alert ->
            Entry(
                hit = SearchHit(SearchKind.NOTE, alert.title, "Note", alert.id),
                haystacks = listOf(lower(alert.title), lower(alert.content)),
            )
        }
        // The expensive one: every class ref and path label is built
        // and lowercased once here. The path label ends with the class
        // name, so scanning it covers the old name-or-path matching.
        val classEntries = courses.flatMap { it.allClassRefs() }.map { ref ->
            val path = ref.pathLabel
            Entry(
                hit = SearchHit(SearchKind.CLASS, ref.clazz.name, path, ref.clazz.id),
                haystacks = listOf(lower(path)),
            )
        }
        val cardEntries = cards.map { card ->
            Entry(
                hit = SearchHit(
                    SearchKind.CARD,
                    card.front,
                    if (card.deck.isBlank()) "Card" else "Card - ${card.deck}",
                    card.id,
                ),
                haystacks = listOf(lower(card.front), lower(card.back)),
            )
        }
        return Index(
            listOf(appEntries, contactEntries, taskEntries, noteEntries, classEntries, cardEntries)
        )
    }

    /** One-shot search (builds a throwaway index). Prefer [index] + [Index.search]. */
    fun search(
        query: String,
        apps: List<AppInfo>,
        tasks: List<TaskItem>,
        alerts: List<AlertItem>,
        courses: List<StudyCourse>,
        cards: List<FlashcardItem>,
        contacts: List<ContactEntry> = emptyList(),
        perKind: Int = 25,
    ): List<SearchHit> =
        index(apps, tasks, alerts, courses, cards, contacts).search(query, perKind)
}
