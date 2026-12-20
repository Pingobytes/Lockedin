package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Keep in touch: people whose names you type, and how often you want to be in touch. Nothing comes from the contacts.
 * Stored as JSON in Settings: [{"id", "n": name, "e": every, "l": day of the last time}].
 */
object Touch {
    enum class Every(val label: String) {
        Week("Weekly"), TwoWeeks("Every 2 weeks"), Month("Monthly"), Quarter("Every 3 months");

        fun after(d: LocalDate): LocalDate = when (this) {
            Week -> d.plusWeeks(1); TwoWeeks -> d.plusWeeks(2); Month -> d.plusMonths(1); Quarter -> d.plusMonths(3)
        }
    }

    const val MAX = 40
    const val MAX_NAME = 40

    data class Person(val id: Long, val name: String, val every: Every, val last: LocalDate) {
        val next: LocalDate get() = every.after(last)
        fun due(today: LocalDate) = today >= next
        /** How close the next time is: 0 = you were just in touch, 1 = due. */
        fun progress(today: LocalDate): Float =
            (ChronoUnit.DAYS.between(last, today).toFloat() / ChronoUnit.DAYS.between(last, next)).coerceIn(0f, 1f)
        fun say(today: LocalDate): String {
            val d = ChronoUnit.DAYS.between(today, next)
            return when {
                d < -1 -> "${-d} days late"
                d == -1L -> "1 day late"
                d == 0L -> "Due today"
                d == 1L -> "Due tomorrow"
                else -> "In $d days"
            }
        }
    }

    // ---- Pure helpers ----

    /** The next one due comes first. */
    fun read(json: String): List<Person> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val last = runCatching { LocalDate.parse(o.optString("l")) }.getOrNull() ?: return@mapNotNull null
            Person(o.optLong("id"), o.optString("n", ""), Every.values().firstOrNull { it.name == o.optString("e") } ?: Every.Month, last)
                .takeIf { it.name.isNotBlank() }
        }.sortedWith(compareBy({ it.next }, { it.name.lowercase() }))
    }.getOrDefault(emptyList())

    fun write(list: List<Person>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("e", it.every.name).put("l", it.last.toString())) }
    }.toString()

    /** A new person counts from [today]. */
    fun add(json: String, name: String, every: Every, today: LocalDate): String {
        val n = name.replace('\n', ' ').trim().take(MAX_NAME)
        val all = read(json)
        if (n.isEmpty() || all.size >= MAX || all.any { it.name.equals(n, true) }) return json
        return write(all + Person((all.maxOfOrNull { it.id } ?: 0L) + 1, n, every, today))
    }

    fun done(json: String, id: Long, today: LocalDate): String = write(read(json).map { if (it.id == id) it.copy(last = today) else it })

    fun remove(json: String, id: Long): String = write(read(json).filter { it.id != id })

    fun notice(all: List<Person>, today: LocalDate): Pair<String, String>? {
        val due = all.filter { it.due(today) }
        if (due.isEmpty()) return null
        return "👋 Keep in touch" to when (due.size) {
            1 -> "Say hello to ${due[0].name}."
            2 -> "Say hello to ${due[0].name} and ${due[1].name}."
            else -> "Say hello to ${due[0].name}, ${due[1].name} and ${due.size - 2} more."
        }
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Person> = read(s.keepTouch)
    @Synchronized fun add(name: String, every: Every) { s.keepTouch = add(s.keepTouch, name, every, Time.todayDate()) }
    @Synchronized fun done(id: Long) { s.keepTouch = done(s.keepTouch, id, Time.todayDate()) }
    @Synchronized fun remove(id: Long) { s.keepTouch = remove(s.keepTouch, id) }
}
