package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Guess the time: you guess the minutes of a task, then the clock measures it.
 * Stored as JSON in Settings: {"r": {"n": task, "g": guess min, "s": start ms}, "d": [{"id", "n", "g", "r": real seconds}]}.
 */
object GuessTime {
    const val KEEP = 60
    const val MAX_NAME = 60
    const val MAX_GUESS = 999
    const val MAX_REAL = 24 * 3600L
    const val NEED = 3

    data class Running(val name: String, val guess: Int, val start: Long) {
        fun seconds(now: Long): Long = ((now - start) / 1000).coerceIn(0, MAX_REAL)
    }
    data class Done(val id: Long, val name: String, val guess: Int, val real: Long) {
        val minutes: Float get() = real / 60f
        val ratio: Double get() = real / (guess * 60.0)
    }
    data class State(val running: Running? = null, val done: List<Done> = emptyList())

    // ---- Pure helpers ----

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val running = o.optJSONObject("r")?.let {
            Running(it.optString("n", "").take(MAX_NAME), it.optInt("g"), it.optLong("s"))
        }?.takeIf { it.name.isNotBlank() && it.guess in 1..MAX_GUESS && it.start > 0 }
        val a = o.optJSONArray("d") ?: JSONArray()
        State(running, (0 until a.length()).mapNotNull { i ->
            val x = a.optJSONObject(i) ?: return@mapNotNull null
            Done(x.optLong("id"), x.optString("n", "").take(MAX_NAME), x.optInt("g"), x.optLong("r").coerceIn(1, MAX_REAL))
                .takeIf { it.name.isNotBlank() && it.guess in 1..MAX_GUESS }
        }.takeLast(KEEP))
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject().also { o ->
        s.running?.let { o.put("r", JSONObject().put("n", it.name).put("g", it.guess).put("s", it.start)) }
        o.put("d", JSONArray().also { a -> s.done.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("g", it.guess).put("r", it.real)) } })
    }.toString()

    /** Starts the clock. One task runs at a time. */
    fun start(s: State, name: String, guess: Int, now: Long): State {
        val n = name.replace('\n', ' ').trim().take(MAX_NAME)
        if (s.running != null || n.isEmpty() || guess !in 1..MAX_GUESS) return s
        return s.copy(running = Running(n, guess, now))
    }

    fun cancel(s: State): State = s.copy(running = null)

    fun finish(s: State, now: Long): State {
        val r = s.running ?: return s
        val id = maxOf(now, (s.done.maxOfOrNull { it.id } ?: 0L) + 1)
        return State(null, (s.done + Done(id, r.name, r.guess, r.seconds(now).coerceAtLeast(1))).takeLast(KEEP))
    }

    fun remove(s: State, id: Long): State = s.copy(done = s.done.filter { it.id != id })

    /** The median of real time / guess, from [NEED] tasks on. */
    fun factor(done: List<Done>): Double? {
        if (done.size < NEED) return null
        val r = done.map { it.ratio }.sorted()
        return if (r.size % 2 == 1) r[r.size / 2] else (r[r.size / 2 - 1] + r[r.size / 2]) / 2
    }

    /** The minutes to plan for a guess. */
    fun plan(guess: Int, factor: Double): Int = (guess * factor).roundToInt().coerceAtLeast(1)

    fun times(factor: Double): String = String.format(Locale.US, "%.1f", factor)

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.guessTimes)
    @Synchronized fun start(name: String, guess: Int) { s.guessTimes = write(start(state(), name, guess, Time.now())) }
    @Synchronized fun cancel() { s.guessTimes = write(cancel(state())) }
    @Synchronized fun finish() { s.guessTimes = write(finish(state(), Time.now())) }
    @Synchronized fun remove(id: Long) { s.guessTimes = write(remove(state(), id)) }
}
