package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Car and home upkeep: jobs that come back after some days or months.
 * Stored as JSON in Settings: [{"id", "n", "e": every, "m": in months, "k": picture, "h": [dates done, oldest first], "t": told}].
 */
object Upkeep {
    const val MAX = 60
    const val MAX_NAME = 40
    const val MAX_EVERY = 999
    const val HISTORY = 6

    enum class Pic { Alarm, Oil, Tyre, Filter, Gutter, Washer, Car, Tool }
    class Preset(val name: String, val every: Int, val months: Boolean, val pic: Pic)
    val PRESETS = listOf(
        Preset("Test smoke alarm", 1, true, Pic.Alarm), Preset("Change car oil", 6, true, Pic.Oil), Preset("Check tyre pressure", 1, true, Pic.Tyre),
        Preset("Change air filter", 3, true, Pic.Filter), Preset("Clean gutters", 6, true, Pic.Gutter), Preset("Clean washing machine", 2, true, Pic.Washer),
        Preset("Service the car", 12, true, Pic.Car), Preset("Check car fluids", 14, false, Pic.Car), Preset("Clean dishwasher filter", 1, true, Pic.Filter),
    )

    data class Job(val id: Long, val name: String, val every: Int, val months: Boolean, val pic: Pic = Pic.Tool, val history: List<String> = emptyList(), val told: String = "") {
        /** "" = not sure. */
        val last: String get() = history.lastOrNull() ?: ""
        /** The day it is due, or null when you are not sure when you did it last. */
        fun dueDay(): LocalDate? = Time.parse(last)?.let { if (months) it.plusMonths(every.toLong()) else it.plusDays(every.toLong()) }
        /** Days left. 0 = today, under 0 = late. A job that was never done is due now. */
        fun left(today: LocalDate): Long = dueDay()?.let { ChronoUnit.DAYS.between(today, it) } ?: 0L
        fun due(today: LocalDate) = left(today) <= 0
        /** How close to due: 0 = just done, 1 = due. */
        fun part(today: LocalDate): Float {
            val from = Time.parse(last) ?: return 1f
            val all = ChronoUnit.DAYS.between(from, dueDay()).coerceAtLeast(1)
            return (ChronoUnit.DAYS.between(from, today).toFloat() / all).coerceIn(0f, 1f)
        }
        fun doneOn(today: LocalDate) = last == today.toString()
    }

    fun every(every: Int, months: Boolean): String {
        val unit = if (months) "month" else "day"
        return if (every == 1) "Every $unit" else "Every $every ${unit}s"
    }

    // ---- Pure helpers ----

    private fun clean(s: String) = s.replace('\n', ' ').trim().take(MAX_NAME)
    private fun on(list: List<Job>, id: Long, f: (Job) -> Job) = list.map { if (it.id == id) f(it) else it }

    /** The history with [day] as the last time. null = not sure: the history is cleared. */
    private fun withLast(history: List<String>, day: LocalDate?): List<String> =
        if (day == null) emptyList() else (history.filter { it < day.toString() } + day.toString()).takeLast(HISTORY)

    fun add(list: List<Job>, name: String, every: Int, months: Boolean, last: LocalDate?, pic: Pic, now: Long): List<Job> {
        val n = clean(name)
        if (n.isEmpty() || list.size >= MAX) return list
        val id = maxOf(now, (list.maxOfOrNull { it.id } ?: 0L) + 1)
        return list + Job(id, n, every.coerceIn(1, MAX_EVERY), months, pic, withLast(emptyList(), last))
    }
    fun edit(list: List<Job>, id: Long, name: String, every: Int, months: Boolean, last: LocalDate?) = on(list, id) {
        it.copy(name = clean(name).ifEmpty { it.name }, every = every.coerceIn(1, MAX_EVERY), months = months,
            history = if ((last?.toString() ?: "") == it.last) it.history else withLast(it.history, last), told = "")
    }
    fun remove(list: List<Job>, id: Long) = list.filter { it.id != id }
    fun done(list: List<Job>, id: Long, today: LocalDate) = on(list, id) { if (it.doneOn(today)) it else it.copy(history = withLast(it.history, today)) }
    fun undo(list: List<Job>, id: Long, today: LocalDate) = on(list, id) { if (it.doneOn(today)) it.copy(history = it.history.dropLast(1)) else it }

    fun sorted(list: List<Job>, today: LocalDate) = list.sortedWith(compareBy({ it.left(today) }, { it.name.lowercase() }))
    fun dueCount(list: List<Job>, today: LocalDate) = list.count { it.due(today) }

    /** One notice for each time a job comes due, and the list with that noted. */
    fun notice(list: List<Job>, today: LocalDate): Pair<List<Job>, Pair<String, String>>? {
        fun key(j: Job) = j.dueDay()?.toString() ?: "never"
        val due = list.filter { it.due(today) && it.told != key(it) }
        if (due.isEmpty()) return null
        val names = due.map { it.name }
        return list.map { j -> if (due.any { it.id == j.id }) j.copy(told = key(j)) else j } to
            ("🛠 Upkeep is due" to if (names.size <= 3) names.joinToString(", ") else "${names.take(2).joinToString(", ")} and ${names.size - 2} more")
    }

    fun read(json: String): List<Job> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val h = o.optJSONArray("h") ?: JSONArray()
            Job(o.optLong("id"), o.optString("n", ""), o.optInt("e", 1).coerceIn(1, MAX_EVERY), o.optBoolean("m"),
                Pic.values().firstOrNull { it.name == o.optString("k") } ?: Pic.Tool,
                (0 until h.length()).map { h.optString(it) }.filter { Time.parse(it) != null }, o.optString("t", "")).takeIf { it.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<Job>): String = JSONArray().also { a ->
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("n", it.name).put("e", it.every).put("m", it.months).put("k", it.pic.name)
                .put("h", JSONArray(it.history)).put("t", it.told))
        }
    }.toString()

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Job> = read(s.upkeep)
    @Synchronized fun change(f: (List<Job>) -> List<Job>) { s.upkeep = write(f(all())) }
    @Synchronized fun takeNotice(today: LocalDate): Pair<String, String>? = notice(all(), today)?.let { (l, n) -> s.upkeep = write(l); n }
}
