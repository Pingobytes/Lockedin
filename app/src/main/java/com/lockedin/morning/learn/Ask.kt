package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ask the teacher: questions that wait for the next class.
 * Stored as JSON in Settings: [{"i": id, "x": examId or "", "q": question, "a": answer, "d": answered}].
 */
object Ask {
    const val MAX = 200
    const val MAX_TEXT = 200
    const val MAX_ANSWER = 500

    data class Question(val id: Long, val exam: String, val text: String, val answer: String = "", val answered: Boolean = false)

    // ---- Pure helpers ----

    /** Oldest first, as stored. */
    fun read(json: String): List<Question> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val text = o.optString("q", "").trim().take(MAX_TEXT)
            if (text.isEmpty()) null
            else Question(o.optLong("i", 0L), o.optString("x", ""), text, o.optString("a", "").trim().take(MAX_ANSWER), o.optBoolean("d", false))
        }
    }.getOrDefault(emptyList())

    private fun write(l: List<Question>): String = JSONArray().also { a ->
        l.forEach { a.put(JSONObject().put("i", it.id).put("x", it.exam).put("q", it.text).put("a", it.answer).put("d", it.answered)) }
    }.toString()

    private fun clean(text: String) = text.replace('\n', ' ').trim().take(MAX_TEXT)

    /** Adds a question. When the list is full, answered ones go first, then the oldest. */
    fun add(json: String, exam: String, text: String): String {
        val t = clean(text)
        if (t.isEmpty()) return json
        val list = read(json)
        var next = list + Question((list.maxOfOrNull { it.id } ?: 0L) + 1L, exam, t)
        while (next.size > MAX) next = next - (next.firstOrNull { it.answered } ?: next.first())
        return write(next)
    }

    fun edit(json: String, id: Long, text: String): String {
        val t = clean(text)
        if (t.isEmpty()) return json
        return write(read(json).map { if (it.id == id) it.copy(text = t) else it })
    }

    /** Marks a question answered or open again. The written answer is optional and stays when you open it again. */
    fun answer(json: String, id: Long, answered: Boolean, answer: String? = null): String =
        write(read(json).map { if (it.id == id) it.copy(answered = answered, answer = answer?.trim()?.take(MAX_ANSWER) ?: it.answer) else it })

    fun remove(json: String, id: Long): String = write(read(json).filterNot { it.id == id })

    /** The list of one exam. The general list ("") also holds the questions of exams that are gone. Open first, newest first. */
    fun of(list: List<Question>, exam: String, exams: Set<String>): List<Question> =
        list.filter { if (exam.isEmpty()) it.exam !in exams else it.exam == exam }.reversed().sortedBy { it.answered }

    fun openCount(json: String, exam: String): Int = read(json).count { it.exam == exam && !it.answered }

    /** The open questions as plain text, oldest first. */
    fun shareText(title: String, list: List<Question>): String {
        val open = list.filterNot { it.answered }.sortedBy { it.id }
        return (listOf(if (title.isEmpty()) "Questions for class" else "Questions for class: $title") +
            open.mapIndexed { i, q -> "${i + 1}. ${q.text}" }).joinToString("\n")
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Question> = read(s.questions)
    fun openCount(exam: String): Int = openCount(s.questions, exam)
    @Synchronized fun add(exam: String, text: String) { s.questions = add(s.questions, exam, text) }
    @Synchronized fun edit(id: Long, text: String) { s.questions = edit(s.questions, id, text) }
    @Synchronized fun answer(id: Long, answered: Boolean, answer: String? = null) { s.questions = answer(s.questions, id, answered, answer) }
    @Synchronized fun remove(id: Long) { s.questions = remove(s.questions, id) }

    /** Makes a flashcard from an answered question. With an exam, the card joins it through a note (see [Mistakes.makeCard]). False when you have this card already. */
    suspend fun makeCard(q: Question): Boolean = withContext(Dispatchers.IO) {
        val exam = Exams.byId(q.exam)
        val noteId = if (exam == null) "ask" else "ask-${exam.id}"
        val now = Time.now()
        if (App.db.videos().get(noteId) == null) {
            val title = if (exam == null) "Class questions" else "${exam.title} questions"
            App.db.videos().upsert(Video(noteId, title, "Study", durationSec = 0, status = VideoStatus.DONE, addedAt = now, completedAt = now, notes = ""))
        }
        val front = Mistakes.cardFront(q.text)
        val new = App.db.cards().ofVideos(listOf(noteId)).none { it.front == front && it.back == q.answer }
        if (new) App.db.cards().insertAll(listOf(Card(videoId = noteId, kind = CardKind.FLASH, front = front, back = q.answer, createdAt = now)))
        if (exam != null) Exams.addNote(exam.id, noteId)
        new
    }
}
