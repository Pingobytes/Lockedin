package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONObject
import java.time.LocalDate

/** Water: you count your glasses against a number that you set. It all stays on the phone. */
object Water {
    const val DEFAULT_GOAL = 8
    val GOALS = 1..20
    private const val MAX_GLASSES = 40
    private const val KEEP_DAYS = 400
    /** The most notices in one day. */
    const val NOTICES = 3
    /** The times that the notices can be between. */
    val FROM_TIMES = (6 * 60)..(14 * 60)
    val UNTIL_TIMES = (15 * 60)..(23 * 60)

    /** [days]: day (yyyy-MM-dd) to glasses. */
    data class State(val goal: Int = DEFAULT_GOAL, val days: Map<String, Int> = emptyMap()) {
        fun on(day: String) = days[day] ?: 0
    }

    fun read(json: String): State = try {
        val o = JSONObject(json)
        val d = o.optJSONObject("days") ?: JSONObject()
        val m = sortedMapOf<String, Int>()
        for (k in d.keys()) d.optInt(k).coerceIn(0, MAX_GLASSES).let { if (it > 0 && Time.parse(k) != null) m[k] = it }
        State(o.optInt("goal", DEFAULT_GOAL).coerceIn(GOALS.first, GOALS.last), m)
    } catch (_: Exception) { State() }

    fun write(s: State): String {
        val d = JSONObject()
        s.days.toSortedMap().entries.toList().takeLast(KEEP_DAYS).forEach { d.put(it.key, it.value) }
        return JSONObject().put("goal", s.goal).put("days", d).toString()
    }

    /** Adds [by] glasses (or takes them away) on [day]. */
    fun add(s: State, day: String, by: Int): State {
        val n = (s.on(day) + by).coerceIn(0, MAX_GLASSES)
        return s.copy(days = if (n == 0) s.days - day else s.days + (day to n))
    }

    fun goal(s: State, goal: Int) = s.copy(goal = goal.coerceIn(GOALS.first, GOALS.last))

    /** The glasses of the last [n] days, oldest first. */
    fun last(s: State, today: LocalDate, n: Int = 14): List<Pair<LocalDate, Int>> =
        (n - 1 downTo 0).map { today.minusDays(it.toLong()) }.map { it to s.on(Time.format(it)) }

    /**
     * The window from [from] to [until] has [NOTICES] equal parts, with at most one notice in each.
     * Returns the mark to save ("day#part") if a notice can go now, or null. [sent] is the last saved mark.
     */
    fun mark(on: Boolean, sent: String, today: String, locked: Boolean, minute: Int, from: Int, until: Int, glasses: Int, goal: Int): String? {
        if (!on || locked || glasses >= goal || until <= from || minute < from || minute >= until) return null
        val part = (minute - from) * NOTICES / (until - from)
        val last = if (sent.substringBefore('#') == today) sent.substringAfter('#').toIntOrNull() ?: -1 else -1
        return if (part > last) "$today#$part" else null
    }

    // ---------------------------------------------------------------- with Settings

    private val s get() = App.settings
    fun state(): State = read(s.water)
    fun save(v: State) { s.water = write(v) }
}
