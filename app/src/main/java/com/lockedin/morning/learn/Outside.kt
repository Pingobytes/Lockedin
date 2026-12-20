package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Outside time: a start and stop timer, and the total of the week. No location. */
object Outside {
    /** A timer that was forgotten counts this much at most. */
    const val MAX_MS = 12 * 3_600_000L
    private const val KEEP_DAYS = 400

    /** [start]: when the running timer began (epoch ms), or 0. [days]: day to seconds. */
    data class State(val start: Long = 0, val days: Map<String, Long> = emptyMap())

    fun read(json: String): State = try {
        val o = JSONObject(json)
        val d = o.optJSONObject("days") ?: JSONObject()
        val m = sortedMapOf<String, Long>()
        for (k in d.keys()) d.optLong(k).let { if (it > 0 && Time.parse(k) != null) m[k] = it.coerceAtMost(86_400) }
        State(o.optLong("start").coerceAtLeast(0), m)
    } catch (_: Exception) { State() }

    fun write(s: State): String {
        val d = JSONObject()
        s.days.toSortedMap().entries.toList().takeLast(KEEP_DAYS).forEach { d.put(it.key, it.value) }
        return JSONObject().put("start", s.start).put("days", d).toString()
    }

    fun ran(s: State, now: Long): Long = if (s.start == 0L) 0 else (now - s.start).coerceIn(0, MAX_MS)

    fun start(s: State, now: Long) = if (s.start != 0L) s else s.copy(start = now)

    /** Seconds of each day from [from] to [to]: a walk over midnight counts on both days. */
    fun split(from: Long, to: Long, zone: ZoneId): Map<String, Long> {
        val m = linkedMapOf<String, Long>()
        var t = from
        while (t < to) {
            val day = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
            val end = minOf(to, day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            ((end - t) / 1000).let { if (it > 0) m[Time.format(day)] = it }
            t = end
        }
        return m
    }

    fun stop(s: State, now: Long, zone: ZoneId): State {
        val days = s.days.toMutableMap()
        split(s.start, s.start + ran(s, now), zone).forEach { (d, sec) -> days[d] = ((days[d] ?: 0) + sec).coerceAtMost(86_400) }
        return State(0, days)
    }

    /** Monday to Sunday of the week of [today], in seconds. A running timer counts too. */
    fun week(s: State, today: LocalDate, now: Long, zone: ZoneId): List<Long> {
        val live = if (s.start == 0L) emptyMap() else split(s.start, s.start + ran(s, now), zone)
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L..6L).map { Time.format(monday.plusDays(it)) }.map { (s.days[it] ?: 0) + (live[it] ?: 0) }
    }

    // ---------------------------------------------------------------- with Settings

    private val s get() = App.settings
    fun state(): State = read(s.outside)
    fun toggle() {
        val v = state()
        s.outside = write(if (v.start == 0L) start(v, Time.now()) else stop(v, Time.now(), Time.zone()))
    }
}
