package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Personal challenges of 7, 14 or 30 days. You tick each day.
 * Stored as JSON in Settings: [{"id", "t": text, "n": days, "s": first day, "d": [ticked days]}].
 */
object Challenges {
    const val MAX_RUNNING = 3
    /** Old ones that the list keeps. */
    const val MAX_KEPT = 30
    const val MAX_TEXT = 60
    val LENGTHS = listOf(7, 14, 30)
    val IDEAS = listOf("No phone at meals", "Walk 20 minutes", "Read 10 pages", "Cold finish to the shower")

    enum class Day { Done, Missed, Today, Ahead }

    data class Challenge(val id: Long, val text: String, val length: Int, val start: String, val done: Set<String> = emptySet()) {
        private val first get() = Time.parse(start)
        fun date(i: Int): LocalDate? = first?.plusDays(i.toLong())
        /** 0 = the first day. */
        private fun index(today: LocalDate): Long = first?.let { ChronoUnit.DAYS.between(it, today) } ?: length.toLong()
        fun running(today: LocalDate) = index(today) < length
        /** "Day 3" of the challenge, at most its length. */
        fun dayNo(today: LocalDate) = (index(today) + 1).coerceIn(1, length.toLong()).toInt()
        fun days(today: LocalDate): List<Day> = (0 until length).map { i ->
            val d = date(i)
            when {
                d == null -> Day.Missed
                d.toString() in done -> Day.Done
                d < today -> Day.Missed
                d == today -> Day.Today
                else -> Day.Ahead
            }
        }
        fun doneCount(today: LocalDate) = days(today).count { it == Day.Done }
        fun missed(today: LocalDate) = days(today).count { it == Day.Missed }
        /** You can tick today, and yesterday if you forgot. */
        fun canTick(day: LocalDate, today: LocalDate): Boolean {
            val i = index(day)
            return i >= 0 && i < length && (day == today || day == today.minusDays(1))
        }
        fun ticked(day: LocalDate) = day.toString() in done
    }

    // ---- Pure helpers ----

    fun read(json: String): List<Challenge> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { n ->
            val x = a.optJSONObject(n) ?: return@mapNotNull null
            val d = x.optJSONArray("d") ?: JSONArray()
            Challenge(x.optLong("id"), x.optString("t"), x.optInt("n", 7).coerceIn(1, 30), x.optString("s"), (0 until d.length()).map { d.optString(it) }.toSet())
                .takeIf { it.text.isNotBlank() && Time.parse(it.start) != null }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<Challenge>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("id", it.id).put("t", it.text).put("n", it.length).put("s", it.start).put("d", JSONArray(it.done.sorted()))) }
    }.toString()

    fun running(list: List<Challenge>, today: LocalDate) = list.filter { it.running(today) }

    fun add(list: List<Challenge>, text: String, length: Int, today: LocalDate, now: Long): List<Challenge> {
        val t = text.replace('\n', ' ').trim().take(MAX_TEXT)
        val on = running(list, today)
        if (t.isEmpty() || length !in LENGTHS || on.size >= MAX_RUNNING || on.any { it.text.equals(t, ignoreCase = true) }) return list
        val new = Challenge(maxOf(now, (list.maxOfOrNull { it.id } ?: 0L) + 1), t, length, today.toString())
        val old = list.filter { !it.running(today) }.takeLast(MAX_KEPT)
        return old + on + new
    }

    fun remove(list: List<Challenge>, id: Long) = list.filter { it.id != id }

    /** Ticks or unticks a day. */
    fun toggle(list: List<Challenge>, id: Long, day: LocalDate, today: LocalDate) = list.map {
        if (it.id != id || !it.canTick(day, today)) it
        else it.copy(done = if (it.ticked(day)) it.done - day.toString() else it.done + day.toString())
    }

    /** The daily notice, or null when nothing is left to tick today. */
    fun notice(list: List<Challenge>, today: LocalDate): Pair<String, String>? {
        val open = running(list, today).filter { !it.ticked(today) }
        if (open.isEmpty()) return null
        return "🎯 Your challenge today" to open.joinToString(", ") { it.text }
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Challenge> = read(s.challenges)
    @Synchronized fun change(f: (List<Challenge>) -> List<Challenge>) { s.challenges = write(f(all())) }
}
