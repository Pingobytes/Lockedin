package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject

/**
 * The parking lot: a thought that interrupts a study session waits here until later.
 * Stored as JSON in Settings: [{"i": id, "t": text, "s": start of the session, "d": done}].
 */
object Parking {
    const val MAX = 100
    const val MAX_TEXT = 140

    data class Thought(val id: Long, val text: String, val session: Long, val done: Boolean = false)

    // ---- Pure helpers ----

    /** Oldest first, as stored. */
    fun read(json: String): List<Thought> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val text = o.optString("t", "").trim().take(MAX_TEXT)
            if (text.isEmpty()) null else Thought(o.optLong("i", 0L), text, o.optLong("s", 0L), o.optBoolean("d", false))
        }
    }.getOrDefault(emptyList())

    private fun write(l: List<Thought>): String = JSONArray().also { a ->
        l.forEach { a.put(JSONObject().put("i", it.id).put("t", it.text).put("s", it.session).put("d", it.done)) }
    }.toString()

    /** Adds a thought. When the list is full, done ones go first, then the oldest. */
    fun add(json: String, text: String, session: Long): String {
        val t = text.replace('\n', ' ').trim().take(MAX_TEXT)
        if (t.isEmpty()) return json
        val list = read(json)
        var next = list + Thought((list.maxOfOrNull { it.id } ?: 0L) + 1L, t, session)
        while (next.size > MAX) next = next - (next.firstOrNull { it.done } ?: next.first())
        return write(next)
    }

    fun setDone(json: String, id: Long, done: Boolean): String = write(read(json).map { if (it.id == id) it.copy(done = done) else it })
    fun remove(json: String, id: Long): String = write(read(json).filterNot { it.id == id })

    /** Open thoughts, newest first. */
    fun open(json: String): List<Thought> = read(json).filterNot { it.done }.reversed()

    /** The thoughts of one session, oldest first. */
    fun ofSession(json: String, session: Long): List<Thought> = read(json).filter { it.session == session }

    // ---- With Settings ----

    private val s get() = App.settings
    fun open(): List<Thought> = open(s.parked)
    fun ofSession(session: Long): List<Thought> = ofSession(s.parked, session)
    @Synchronized fun park(text: String, session: Long) { s.parked = add(s.parked, text, session) }
    @Synchronized fun setDone(id: Long, done: Boolean = true) { s.parked = setDone(s.parked, id, done) }
    @Synchronized fun remove(id: Long) { s.parked = remove(s.parked, id) }

    /** Moves a thought to the homework list, due tomorrow. */
    fun toHomework(t: Thought) {
        Homework.save(Homework.Task("", t.text, "", Time.format(Time.todayDate().plusDays(1)), 30))
        setDone(t.id)
    }
}
