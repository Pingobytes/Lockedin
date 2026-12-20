package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.StudySession
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reward jar: your study minutes fill a jar, and a full jar gives you the reward that you wrote.
 * Stored as JSON in Settings: {"r": reward, "h": hours, "s": start, "e": [{"r": reward, "h": hours, "t": claimed}]}.
 */
object Jar {
    val HOURS = listOf(2, 5, 10, 20)
    const val MARBLES = 60
    const val MAX_REWARD = 60
    const val MAX_EARNED = 50

    data class Current(val reward: String, val hours: Int, val start: Long)
    data class Earned(val reward: String, val hours: Int, val t: Long)
    data class State(val jar: Current? = null, val earned: List<Earned> = emptyList())

    // ---- Pure helpers ----

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val reward = o.optString("r", "")
        val e = o.optJSONArray("e") ?: JSONArray()
        State(
            if (reward.isBlank()) null else Current(reward, o.optInt("h", HOURS[0]).coerceAtLeast(1), o.optLong("s", 0L)),
            (0 until e.length()).mapNotNull { i ->
                val x = e.optJSONObject(i) ?: return@mapNotNull null
                Earned(x.optString("r", ""), x.optInt("h", 0), x.optLong("t", 0L))
            },
        )
    }.getOrDefault(State())

    fun write(s: State): String {
        val o = JSONObject()
        s.jar?.let { o.put("r", it.reward).put("h", it.hours).put("s", it.start) }
        o.put("e", JSONArray().also { a -> s.earned.forEach { a.put(JSONObject().put("r", it.reward).put("h", it.hours).put("t", it.t)) } })
        return o.toString()
    }

    /** Starts a jar. A jar that runs keeps its minutes when you change the reward or the size. */
    fun start(json: String, reward: String, hours: Int, now: Long): String {
        val r = reward.replace('\n', ' ').trim().take(MAX_REWARD)
        if (r.isEmpty()) return json
        val s = read(json)
        return write(s.copy(jar = Current(r, hours, s.jar?.start ?: now)))
    }

    /** Study seconds since [since]. A session that began before the jar counts only for the part after. */
    fun seconds(sessions: List<StudySession>, since: Long): Int =
        sessions.filter { it.t > since && Garden.counts(it) }.sumOf { minOf(it.sec.toLong(), (it.t - since) / 1000) }.toInt()

    fun full(sec: Int, hours: Int) = sec >= hours * 3600

    /** How many marbles are in the jar, with the part of the next one. */
    fun marbles(sec: Int, hours: Int): Float = (sec.toFloat() * MARBLES / (hours.coerceAtLeast(1) * 3600)).coerceIn(0f, MARBLES.toFloat())

    /** The study minutes that one marble stands for. */
    fun minutesPerMarble(hours: Int) = hours * 60 / MARBLES

    /** A full jar goes to the list of earned rewards, and an empty jar with the same reward starts. */
    fun claim(json: String, sec: Int, now: Long): String {
        val s = read(json)
        val j = s.jar ?: return json
        if (!full(sec, j.hours)) return json
        return write(State(j.copy(start = now), (s.earned + Earned(j.reward, j.hours, now)).takeLast(MAX_EARNED)))
    }

    /**
     * Where the marbles lie, from the bottom up: rows of 8 and 7. x is 0..1 of the width inside the jar,
     * y is the height above the floor in the same unit. The radius is [RADIUS].
     */
    const val RADIUS = 1f / 16
    fun spots(): List<Pair<Float, Float>> {
        val out = mutableListOf<Pair<Float, Float>>()
        var row = 0
        while (out.size < MARBLES) {
            val n = if (row % 2 == 0) 8 else 7
            for (i in 0 until n) if (out.size < MARBLES) out += (RADIUS * (1 + 2 * i + row % 2)) to (RADIUS * (1 + row * 1.732f))
            row++
        }
        return out
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.jar)
    @Synchronized fun start(reward: String, hours: Int) { s.jar = start(s.jar, reward, hours, Time.now()) }
    @Synchronized fun claim(sec: Int) { s.jar = claim(s.jar, sec, Time.now()) }
}
