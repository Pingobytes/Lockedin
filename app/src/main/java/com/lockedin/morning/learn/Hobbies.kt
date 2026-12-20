package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Hobbies: a practice timer and a weekly goal in minutes. The timer is a start time, so it goes on while the app is closed.
 * Stored as JSON in Settings: {"h": [{"id", "n", "k": kind, "g": minutes a week}], "l": [{"h": hobby, "d": day, "m": minutes}],
 * "on": {"h": hobby, "t": start in ms}}.
 */
object Hobbies {
    const val MAX = 12
    const val MAX_NAME = 30
    const val MAX_LOGS = 2000
    /** Days with no practice that do not end a streak. */
    const val REST = 2
    /** A timer that you forgot counts at most this long. */
    const val MAX_MIN = 8 * 60
    val GOALS = listOf(30, 60, 120, 180, 300)
    enum class Kind(val label: String) { Music("Music"), Art("Drawing"), Language("Language"), Sport("Sport"), Craft("Craft"), Other("Other") }

    data class Hobby(val id: Long, val name: String, val kind: Kind, val goal: Int)
    data class Log(val hobby: Long, val day: String, val minutes: Int)
    data class Running(val hobby: Long, val start: Long) {
        fun seconds(now: Long): Long = ((now - start) / 1000).coerceIn(0, MAX_MIN * 60L)
    }
    data class State(val hobbies: List<Hobby> = emptyList(), val logs: List<Log> = emptyList(), val on: Running? = null)

    // ---- Pure helpers ----

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val h = o.optJSONArray("h") ?: JSONArray()
        val l = o.optJSONArray("l") ?: JSONArray()
        State(
            (0 until h.length()).mapNotNull { n ->
                val x = h.optJSONObject(n) ?: return@mapNotNull null
                Hobby(x.optLong("id"), x.optString("n", ""), Kind.values().firstOrNull { it.name == x.optString("k") } ?: Kind.Other,
                    x.optInt("g", 60).coerceAtLeast(1)).takeIf { it.name.isNotBlank() }
            },
            (0 until l.length()).mapNotNull { n -> l.optJSONObject(n)?.let { Log(it.optLong("h"), it.optString("d", ""), it.optInt("m")) } },
            o.optJSONObject("on")?.let { Running(it.optLong("h"), it.optLong("t")) },
        )
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject()
        .put("h", JSONArray().also { a -> s.hobbies.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("k", it.kind.name).put("g", it.goal)) } })
        .put("l", JSONArray().also { a -> s.logs.forEach { a.put(JSONObject().put("h", it.hobby).put("d", it.day).put("m", it.minutes)) } })
        .apply { s.on?.let { put("on", JSONObject().put("h", it.hobby).put("t", it.start)) } }
        .toString()

    fun add(s: State, name: String, kind: Kind, goal: Int, now: Long): State {
        val n = name.replace('\n', ' ').trim().take(MAX_NAME)
        if (n.isEmpty() || s.hobbies.size >= MAX) return s
        return s.copy(hobbies = s.hobbies + Hobby(maxOf(now, (s.hobbies.maxOfOrNull { it.id } ?: 0L) + 1), n, kind, goal.coerceAtLeast(1)))
    }
    fun remove(s: State, id: Long) = State(s.hobbies.filter { it.id != id }, s.logs.filter { it.hobby != id }, s.on?.takeIf { it.hobby != id })

    /** Starts the timer. One timer at a time: a running one is stopped and logged first. */
    fun start(s: State, id: Long, now: Long): State =
        if (s.hobbies.none { it.id == id } || s.on?.hobby == id) s else stop(s, now).copy(on = Running(id, now))

    /** Stops the timer and logs the full minutes, on the day that it started. Under 1 minute, nothing is logged. */
    fun stop(s: State, now: Long, day: (Long) -> String = Time::dayOf): State {
        val r = s.on ?: return s
        val min = (r.seconds(now) / 60).toInt()
        return log(s.copy(on = null), r.hobby, day(r.start), min)
    }
    fun log(s: State, id: Long, day: String, minutes: Int): State =
        if (minutes <= 0 || s.hobbies.none { it.id == id }) s
        else s.copy(logs = (s.logs + Log(id, day, minutes.coerceAtMost(MAX_MIN))).takeLast(MAX_LOGS))

    fun weekStart(today: LocalDate): LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Minutes of each day of this week, Monday first. */
    fun week(s: State, id: Long, today: LocalDate): List<Int> {
        val by = s.logs.filter { it.hobby == id }.groupBy { it.day }.mapValues { (_, l) -> l.sumOf { it.minutes } }
        return (0L..6L).map { by[weekStart(today).plusDays(it).toString()] ?: 0 }
    }

    /**
     * Practice days in a row, where up to [REST] rest days in a row do not end the row.
     * Today does not count against you: it is not over yet.
     */
    fun streak(s: State, id: Long, today: LocalDate): Int {
        val days = s.logs.filter { it.hobby == id }.mapNotNull { Time.parse(it.day) }.filter { !it.isAfter(today) }.distinct().sortedDescending()
        var last = today
        var n = 0
        for (d in days) {
            val gap = ChronoUnit.DAYS.between(d, last)
            if (gap > REST + 1) break
            n++
            last = d
        }
        return n
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.hobbies)
    @Synchronized fun change(f: (State) -> State) { s.hobbies = write(f(state())) }
    fun add(name: String, kind: Kind, goal: Int) = change { add(it, name, kind, goal, Time.now()) }
    fun start(id: Long) = change { start(it, id, Time.now()) }
    fun stop() = change { stop(it, Time.now()) }
}
