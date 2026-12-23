package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Talk coach: practise a class talk. You see your notes, and after it your pace, your rests and how lively your voice is. */
object TalkCoach {
    const val MAX = 12
    const val MAX_TEXT = 12_000
    const val KEEP = 12
    /** A good talk has this many words in a minute. */
    val PACE = 110..160
    const val XP = 5

    /** One time that you gave the talk. [pace] = words in a minute. [lively] = semitones. [day] = yyyy-MM-dd. */
    data class Run(val day: String, val sec: Int, val pace: Int, val rests: Int, val lively: Float)
    data class Talk(val id: String, val title: String, val text: String, val min: Int, val runs: List<Run> = emptyList()) { val cards get() = cards(text); val words get() = words(text) }

    fun words(t: String) = t.split(Regex("\\s+")).count { w -> w.any(Char::isLetterOrDigit) }
    /** An empty line starts a new card. A long part becomes more than one card, cut after a sentence. */
    fun cards(text: String): List<String> = text.trim().split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }.flatMap { p ->
        if (words(p) <= 60) listOf(p) else {
            val out = mutableListOf(""); for (s in p.split(Regex("(?<=[.!?])\\s+"))) if (out.last().isNotEmpty() && words(out.last()) + words(s) > 50) out += s else out[out.lastIndex] = (out.last() + " " + s).trim()
            out
        }
    }
    /** How long the talk takes at a calm pace, in seconds. */
    fun seconds(words: Int) = words * 60 / 135

    // ---------------------------------------------------------------- the sound

    /** [silent] = rests as seconds from the start and their length. [loud] = 60 numbers from 0 to 1 for the picture. */
    class Heard(val sec: Int, val pace: Int, val spoken: Int, val silent: List<Pair<Float, Float>>, val lively: Float, val steady: Float, val loud: List<Float>)

    /** [loud] and [pitch] are the lines of [Melody], for the whole talk. [words] = the words that you said. */
    fun hear(loud: FloatArray, pitch: FloatArray, words: Int): Heard {
        val step = Melody.STEP_MS / 1000f; val n = loud.size; val sec = n * step
        // The room has its own noise: a rest is near the quiet end, not at zero.
        val sorted = loud.sorted(); val room = sorted.getOrElse(n / 10) { 0f }; val high = sorted.getOrElse(n * 9 / 10) { 0f }
        val line = room + (high - room) * 0.18f
        val rests = mutableListOf<Pair<Float, Float>>(); var from = -1; var spoken = 0
        var first = loud.indexOfFirst { it > line }.coerceAtLeast(0); val last = loud.indexOfLast { it > line }
        if (high - room < 0.002f) first = n
        for (i in first..last) {
            if (loud[i] <= line) { if (from < 0) from = i } else { if (from >= 0 && (i - from) * step >= 0.6f) rests += from * step to (i - from) * step else if (from >= 0) spoken += i - from; from = -1; spoken++ }
        }
        val talk = (spoken * step).coerceAtLeast(1f)
        val p = pitch.filter { !it.isNaN() }; val mid = if (p.isEmpty()) 0f else p.sorted()[p.size / 2]; val near = p.filter { it - mid in -11f..11f }
        val mean = near.sum() / near.size.coerceAtLeast(1); val lively = if (near.size < 20) 0f else sqrt(near.sumOf { ((it - mean) * (it - mean)).toDouble() } / near.size).toFloat()
        val said = loud.filter { it > line }; val avg = said.sum() / said.size.coerceAtLeast(1)
        val steady = if (said.size < 20 || avg <= 0f) 0f else (1f - sqrt(said.sumOf { ((it - avg) * (it - avg)).toDouble() } / said.size).toFloat() / avg).coerceIn(0f, 1f)
        val bars = List(60) { b -> val a = b * n / 60; val e = maxOf(a + 1, (b + 1) * n / 60).coerceAtMost(n); if (a >= n) 0f else { var m = 0f; for (i in a until e) m += loud[i]; (m / (e - a) / high.coerceAtLeast(0.001f)).coerceIn(0f, 1f) } }
        // Short rests belong to normal speech. The long ones do not count as talk.
        val time = (talk + rests.sumOf { minOf(it.second, 1f).toDouble() }.toFloat()).coerceAtLeast(1f)
        return Heard(sec.roundToInt(), (words * 60 / time).roundToInt(), talk.roundToInt(), rests, lively, steady, bars)
    }

    enum class Mark { GOOD, NEARLY, WORK }
    /** What to say about it: a name, a value, a mark and one sentence. */
    class Note(val name: String, val value: String, val mark: Mark, val text: String)

    fun notes(h: Heard, targetMin: Int, words: Int): List<Note> = buildList {
        val target = targetMin * 60; val off = h.sec - target
        add(Note("Time", clock(h.sec), when { kotlin.math.abs(off) <= target / 10 -> Mark.GOOD; kotlin.math.abs(off) <= target / 4 -> Mark.NEARLY; else -> Mark.WORK },
            if (kotlin.math.abs(off) <= target / 10) "Right on time." else if (off > 0) "${clock(off)} too long. Take out one point." else "${clock(-off)} too short. Add an example, or speak more slowly."))
        if (words >= 20) add(Note("Pace", "${h.pace} words a minute", when (h.pace) { in PACE -> Mark.GOOD; in 95..180 -> Mark.NEARLY; else -> Mark.WORK },
            when { h.pace > PACE.last -> "Too fast to follow. Breathe after each sentence."; h.pace < PACE.first -> "A little slow. Know your first words of each card by heart."; else -> "Easy to follow." }))
        val per = if (h.sec == 0) 0f else h.silent.size * 60f / h.sec
        add(Note("Rests", if (h.silent.size == 1) "1 rest" else "${h.silent.size} rests", when { per in 3f..16f && h.silent.none { it.second > 5 } -> Mark.GOOD; per in 1.5f..22f -> Mark.NEARLY; else -> Mark.WORK },
            (h.silent.maxByOrNull { it.second }?.takeIf { it.second > 5 })?.let { "You stopped for ${it.second.roundToInt()} seconds at ${clock(it.first.roundToInt())}. Practise that part." }
                ?: if (per < 3f) "Few rests. Stop for one second after each important point." else if (per > 16f) "Many small stops. Practise until the sentences come in one piece." else "People have time to think."))
        add(Note("Voice", when { h.lively >= 3f -> "Lively"; h.lively >= 1.9f -> "Quite lively"; else -> "Flat" }, when { h.lively >= 3f -> Mark.GOOD; h.lively >= 1.9f -> Mark.NEARLY; else -> Mark.WORK },
            if (h.lively >= 3f) "Your voice goes up and down. That keeps people awake." else "Go up at the word that matters most in each sentence."))
    }
    fun clock(sec: Int) = "%d:%02d".format(sec / 60, sec % 60)

    // ---------------------------------------------------------------- saved

    fun read(json: String): List<Talk> = try {
        val a = JSONArray(json)
        (0 until minOf(a.length(), MAX)).mapNotNull { i -> try {
            val o = a.getJSONObject(i); val r = o.optJSONArray("r") ?: JSONArray()
            Talk(o.getString("id"), o.getString("t"), o.getString("x").take(MAX_TEXT), o.optInt("m", 3).coerceIn(1, 30), (0 until minOf(r.length(), KEEP)).map { k -> r.getJSONObject(k).let { Run(it.getString("d"), it.getInt("s"), it.getInt("p"), it.getInt("n"), it.getDouble("l").toFloat()) } })
        } catch (_: Exception) { null } }
    } catch (_: Exception) { emptyList() }
    fun write(l: List<Talk>): String = JSONArray().apply { l.take(MAX).forEach { t ->
        put(JSONObject().put("id", t.id).put("t", t.title).put("x", t.text).put("m", t.min).put("r", JSONArray().apply { t.runs.takeLast(KEEP).forEach { put(JSONObject().put("d", it.day).put("s", it.sec).put("p", it.pace).put("n", it.rests).put("l", (it.lively * 10).roundToInt() / 10.0)) } }))
    } }.toString()
    fun put(l: List<Talk>, t: Talk): List<Talk> = if (l.any { it.id == t.id }) l.map { if (it.id == t.id) t else it } else (listOf(t) + l).take(MAX)
}
