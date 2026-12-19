package com.lockedin.morning.learn

import com.lockedin.morning.App
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/** Confidence check: your guess before a test, and the real score after it. Both are 0 to 100. */
object Confidence {
    const val PAPER = "paper"
    const val TEST = "test"
    const val OWN = "own"
    const val MAX = 40
    /** The verdict looks at the newest tries only. */
    const val RECENT = 5
    private const val CLOSE = 5
    private const val SPREAD = 10

    data class Try(val date: String, val kind: String, val guess: Int, val real: Int)

    /** The tries of one exam, newest last. Bad or missing JSON gives an empty list. */
    fun parse(json: String, examId: String): List<Try> = runCatching {
        val a = JSONObject(json).optJSONArray(examId) ?: return@runCatching emptyList()
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            Try(o.optString("d"), o.optString("k", OWN), o.optInt("g").coerceIn(0, 100), o.optInt("r").coerceIn(0, 100))
        }
    }.getOrDefault(emptyList())

    private fun put(json: String, examId: String, list: List<Try>): String {
        val all = runCatching { JSONObject(json) }.getOrDefault(JSONObject())
        all.put(examId, JSONArray().also { a -> list.forEach { a.put(JSONObject().put("d", it.date).put("k", it.kind).put("g", it.guess).put("r", it.real)) } })
        return all.toString()
    }

    fun add(json: String, examId: String, t: Try): String =
        put(json, examId, (parse(json, examId) + t.copy(guess = t.guess.coerceIn(0, 100), real = t.real.coerceIn(0, 100))).takeLast(MAX))

    fun remove(json: String, examId: String, index: Int): String = put(json, examId, parse(json, examId).filterIndexed { i, _ -> i != index })

    /** One plain line about the newest guesses, or null without any try. */
    fun verdict(list: List<Try>): String? {
        val l = list.takeLast(RECENT)
        if (l.isEmpty()) return null
        val mean = l.sumOf { it.guess - it.real }.toDouble() / l.size
        val miss = l.sumOf { abs(it.guess - it.real) }.toDouble() / l.size
        return when {
            mean > CLOSE -> "You guess about ${mean.roundToInt()} points too high."
            mean < -CLOSE -> "You guess about ${(-mean).roundToInt()} points too low."
            miss > SPREAD -> "Your guesses miss by about ${miss.roundToInt()} points, up and down."
            else -> "Your guesses are close."
        }
    }

    // ---- With the settings ----

    private val s get() = App.settings
    fun history(examId: String) = parse(s.guesses, examId)
    /** Does nothing when the guess was skipped (below 0). */
    fun save(examId: String, date: String, kind: String, guess: Int, real: Int) {
        if (guess < 0 || examId.isEmpty()) return
        s.guesses = add(s.guesses, examId, Try(date, kind, guess, real))
    }
    fun delete(examId: String, index: Int) { s.guesses = remove(s.guesses, examId, index) }
}
