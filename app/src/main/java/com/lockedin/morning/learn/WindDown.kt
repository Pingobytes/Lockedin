package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/**
 * Wind down: sleep sounds that fade, a place for tomorrow's worries, three good things, and your evening steps.
 * Nothing here locks the phone, and no lock needs it. It all stays on the phone.
 */
object WindDown {
    // ---------------------------------------------------------------- sleep sounds
    val LENGTHS = listOf(15, 30, 45, 60)
    private const val FADE_MS = 5 * 60_000L

    /** The fade is the last 5 minutes, or the last fifth of a short timer. */
    fun fadeMs(totalMs: Long): Long = minOf(FADE_MS, totalMs / 5)

    /** 1 before the fade, then down to 0. Squared, so that the ear hears an even fade. */
    fun volume(leftMs: Long, totalMs: Long): Float {
        if (leftMs <= 0) return 0f
        val fade = fadeMs(totalMs)
        if (leftMs >= fade) return 1f
        val f = leftMs.toFloat() / fade
        return f * f
    }

    // ---------------------------------------------------------------- the evening

    /** Until 4 in the morning it is still the same evening. */
    fun evening(now: LocalDateTime): LocalDate = now.minusHours(4).toLocalDate()
    fun tonight(): LocalDate = evening(LocalDateTime.now(Time.zone()))

    // ---------------------------------------------------------------- empty your head

    /** The session number of a thought that you parked at bedtime (a study session has its start time). */
    const val BEDTIME = -1L
    const val MAX_LINES = 20

    /** One thing on each line. Empty lines do not count. */
    fun lines(text: String): List<String> = text.split('\n').map { it.trim().take(Parking.MAX_TEXT) }.filter { it.isNotEmpty() }.take(MAX_LINES)

    // ---------------------------------------------------------------- three good things
    const val MAX_GOOD = 120
    const val KEEP_DAYS = 1500

    /** Day (yyyy-MM-dd) to its lines. Bad JSON gives an empty map. */
    fun good(json: String): Map<String, List<String>> = try {
        val o = JSONObject(json)
        val m = sortedMapOf<String, List<String>>()
        for (k in o.keys()) {
            val a = o.optJSONArray(k) ?: continue
            val l = clean((0 until a.length()).map { a.optString(it) })
            if (l.isNotEmpty() && Time.parse(k) != null) m[k] = l
        }
        m
    } catch (_: Exception) { emptyMap() }

    private fun clean(l: List<String>) = l.map { it.replace('\n', ' ').trim().take(MAX_GOOD) }.filter { it.isNotEmpty() }.take(3)

    /** One entry for each day. A new one replaces the old one, and an empty one removes the day. */
    fun putGood(json: String, day: String, lines: List<String>): String {
        if (Time.parse(day) == null) return json
        val m = good(json).toSortedMap()
        val l = clean(lines)
        if (l.isEmpty()) m.remove(day) else m[day] = l
        val o = JSONObject()
        m.entries.toList().takeLast(KEEP_DAYS).forEach { o.put(it.key, JSONArray(it.value)) }
        return o.toString()
    }

    /** The cells of a month, Monday first. A null is an empty cell. */
    fun cells(month: YearMonth): List<LocalDate?> {
        val before = month.atDay(1).dayOfWeek.value - 1
        val l = List<LocalDate?>(before) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        return l + List((7 - l.size % 7) % 7) { null }
    }

    // ---------------------------------------------------------------- the routine
    const val MAX_STEPS = 12
    const val MAX_STEP = 60
    val MINUTES = listOf(0, 2, 5, 10, 15)
    /** The times that the notice can have. */
    val NOTICE_TIMES = 18 * 60..(23 * 60 + 30)

    /** [min] = 0 for no timer. [open] = a page of the app for this step, or empty. */
    data class Step(val text: String, val min: Int = 0, val open: String = "")

    val SUGGESTIONS = listOf(
        Step("Charge the phone away from the bed"), Step("Wash and brush teeth", 5),
        Step("Empty your head", 5, "head"), Step("Three good things", 2, "good"),
    )

    fun steps(json: String): List<Step> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("t").trim().take(MAX_STEP)
            val open = o.optString("o")
            if (t.isEmpty()) null else Step(t, o.optInt("m").coerceIn(0, 60), if (open == "head" || open == "good") open else "")
        }.take(MAX_STEPS)
    }.getOrDefault(emptyList())

    fun write(l: List<Step>): String = JSONArray().also { a -> l.forEach { a.put(JSONObject().put("t", it.text).put("m", it.min).put("o", it.open)) } }.toString()

    fun add(l: List<Step>, step: Step): List<Step> {
        val t = step.copy(text = step.text.replace('\n', ' ').trim().take(MAX_STEP))
        return if (t.text.isEmpty() || l.size >= MAX_STEPS || l.any { it.text.equals(t.text, true) }) l else l + t
    }

    /** Moves the step at [i] by [by] places. */
    fun <T> move(l: List<T>, i: Int, by: Int): List<T> =
        if (i !in l.indices || i + by !in l.indices) l else l.toMutableList().apply { add(i + by, removeAt(i)) }

    fun notice(steps: List<Step>): Pair<String, String>? = steps.firstOrNull()?.let {
        "🌙 Time to wind down" to "First: ${it.text}. Tap to start your evening routine."
    }

    // ---------------------------------------------------------------- with Settings

    private val s get() = App.settings
    fun good(): Map<String, List<String>> = good(s.goodThings)
    fun saveGood(day: String, lines: List<String>) { s.goodThings = putGood(s.goodThings, day, lines) }
    fun steps(): List<Step> = steps(s.routine)
    fun save(l: List<Step>) { s.routine = write(l) }

    /** Puts each line in the parking lot. Returns how many. */
    fun park(text: String): Int = lines(text).onEach { Parking.park(it, BEDTIME) }.size
}
