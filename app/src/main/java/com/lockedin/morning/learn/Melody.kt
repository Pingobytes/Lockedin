package com.lockedin.morning.learn

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The melody of a voice: how high it is and how loud it is, 50 times each second. "Say it like them" compares two of them,
 * and the talk coach looks at one. All of this is pure, and it never leaves the phone.
 */
object Melody {
    /** The work runs at this rate. It is enough for the pitch of a voice. */
    const val RATE = 11_025
    const val STEP_MS = 20
    private const val HOP = RATE * STEP_MS / 1000
    private const val LONGEST = RATE / 70
    private const val SHORTEST = RATE / 420
    private const val WINDOW = LONGEST * 2

    /** [pitch] in semitones above 55 Hz, or NaN where no voice sounds. [loud] from 0 to 1. */
    class Line(val pitch: FloatArray, val loud: FloatArray) { val size get() = pitch.size; val ms get() = size * STEP_MS }

    /** Makes the sound smaller: from [from] numbers a second to [RATE]. */
    fun down(a: ShortArray, from: Int): FloatArray {
        val step = from.toDouble() / RATE; val n = (a.size / step).toInt()
        return FloatArray(n) { i ->
            val s = (i * step).toInt(); val e = maxOf(s + 1, ((i + 1) * step).toInt()).coerceAtMost(a.size)
            var sum = 0f; for (k in s until e) sum += a[k]; sum / (e - s) / 32_768f
        }
    }

    fun read(a: FloatArray): Line {
        val n = ((a.size - WINDOW) / HOP).coerceAtLeast(0)
        val loud = FloatArray(n) { i -> var s = 0f; for (k in i * HOP until i * HOP + HOP) s += a[k] * a[k]; sqrt(s / HOP) }
        val top = (loud.maxOrNull() ?: 0f).coerceAtLeast(0.004f)
        val pitch = FloatArray(n) { i -> if (loud[i] < maxOf(top * 0.08f, 0.004f)) Float.NaN else tone(a, i * HOP) }
        return Line(smooth(pitch), FloatArray(n) { (loud[it] / top).coerceIn(0f, 1f) })
    }

    /** The same for a sound that comes in small pieces, for example a talk of ten minutes. [loud] is not made even here. */
    class Stream {
        val loud = ArrayList<Float>(); val pitch = ArrayList<Float>()
        private var rest = FloatArray(0)
        fun add(a: ShortArray, from: Int) {
            rest += down(a, from); var at = 0
            while (rest.size - at >= WINDOW + HOP) { var s = 0f; for (k in at until at + HOP) s += rest[k] * rest[k]; val l = sqrt(s / HOP); loud += l; pitch += if (l < 0.006f) Float.NaN else tone(rest, at); at += HOP }
            rest = rest.copyOfRange(at, rest.size)
        }
    }

    /** The pitch at one place (the YIN method): the shortest wave length at which the sound repeats itself. */
    fun tone(a: FloatArray, at: Int): Float {
        val d = FloatArray(LONGEST + 1); var sum = 0f; var best = -1
        for (lag in 1..LONGEST) {
            var s = 0f
            for (k in 0 until LONGEST) { val x = a[at + k] - a[at + k + lag]; s += x * x }
            sum += s
            d[lag] = if (sum > 0f) s * lag / sum else 1f
        }
        for (lag in SHORTEST until LONGEST) if (d[lag] < 0.16f && d[lag] <= d[lag + 1]) { best = lag; break }
        if (best < 0) return Float.NaN
        // Between two samples.
        val p = d[best - 1]; val q = d[best]; val r = d[best + 1]; val b = p - 2 * q + r
        val lag = best + if (b != 0f) ((p - r) / (2 * b)).coerceIn(-0.5f, 0.5f) else 0f
        return 12 * log2(RATE / lag / 55f)
    }

    /** Takes away single wrong points: a jump of an octave, or a point that stands alone. */
    fun smooth(p: FloatArray): FloatArray = FloatArray(p.size) { i ->
        if (p[i].isNaN()) Float.NaN else { val near = (i - 2..i + 2).mapNotNull { p.getOrNull(it)?.takeIf { x -> !x.isNaN() } }.sorted(); if (near.size < 3) Float.NaN else near[near.size / 2] }
    }

    /** Only the part with the voice in it, and its pitch around 0: so a deep voice and a high voice compare well. */
    fun trim(l: Line): Line {
        val from = l.loud.indexOfFirst { it > 0.12f }; val to = l.loud.indexOfLast { it > 0.12f }
        if (from < 0 || l.pitch.none { !it.isNaN() }) return Line(FloatArray(0), FloatArray(0))
        val p = l.pitch.copyOfRange(from, to + 1); val v = p.filter { !it.isNaN() }.sorted(); val mid = if (v.isEmpty()) 0f else v[v.size / 2]
        return Line(FloatArray(p.size) { if (p[it].isNaN()) Float.NaN else (p[it] - mid).coerceIn(-14f, 14f) }, l.loud.copyOfRange(from, to + 1))
    }

    /** For each step of [a], the step of [b] that belongs to it. A slow word and a fast word then lie over each other. */
    fun match(a: Line, b: Line): IntArray {
        val n = a.size; val m = b.size
        if (n == 0 || m == 0) return IntArray(n)
        val far = maxOf(12, abs(n - m) + minOf(n, m) / 4)
        val cost = Array(n) { FloatArray(m) { Float.MAX_VALUE } }
        fun gap(i: Int, j: Int): Float {
            val p = a.pitch[i]; val q = b.pitch[j]
            val h = if (p.isNaN() && q.isNaN()) 0f else if (p.isNaN() || q.isNaN()) 2f else minOf(abs(p - q), 6f) * 0.5f
            return h + abs(a.loud[i] - b.loud[j]) * 3f
        }
        for (i in 0 until n) { val mid = i.toLong() * m / n; for (j in maxOf(0, mid.toInt() - far)..minOf(m - 1, mid.toInt() + far)) {
            val best = if (i == 0 && j == 0) 0f else minOf(if (i > 0) cost[i - 1][j] + 0.3f else Float.MAX_VALUE, if (j > 0) cost[i][j - 1] + 0.3f else Float.MAX_VALUE, if (i > 0 && j > 0) cost[i - 1][j - 1] else Float.MAX_VALUE)
            if (best < Float.MAX_VALUE) cost[i][j] = best + gap(i, j)
        } }
        val out = IntArray(n); var i = n - 1; var j = m - 1
        while (true) {
            out[i] = j
            if (i == 0 && j == 0) break
            val up = if (i > 0) cost[i - 1][j] else Float.MAX_VALUE; val left = if (j > 0) cost[i][j - 1] else Float.MAX_VALUE; val both = if (i > 0 && j > 0) cost[i - 1][j - 1] else Float.MAX_VALUE
            if (both <= up && both <= left && both < Float.MAX_VALUE) { i--; j-- } else if (up <= left && i > 0) i-- else if (j > 0) j-- else i--
        }
        return out
    }

    /** [melody], [rhythm] and [speed] are 0 to 100. [yours] lies on the steps of the example. [tip] = the one thing to change. */
    class Score(val melody: Int, val rhythm: Int, val speed: Int, val yours: FloatArray, val tip: String) { val all get() = (melody * 5 + rhythm * 3 + speed * 2) / 10 }

    /** [them] and [you] come from [trim]. [words] = the words of the sentence. Null = there is no voice in one of them. */
    fun compare(them: Line, you: Line, words: List<String>): Score? {
        if (them.size < 10 || you.size < 10 || you.pitch.count { !it.isNaN() } < 8) return null
        val at = match(them, you); val yours = FloatArray(them.size) { you.pitch[at[it]] }
        val both = them.pitch.indices.filter { !them.pitch[it].isNaN() && !yours[it].isNaN() }
        val far = if (both.isEmpty()) 6f else both.sumOf { abs(them.pitch[it] - yours[it]).toDouble() }.toFloat() / both.size
        // Two semitones apart is still near. The span counts too: a flat voice is near in the middle, but it has no melody.
        val a = span(them.pitch); val b = span(you.pitch); val flat = if (a < 1f) 1f else (b / a).coerceAtMost(1f)
        val melody = ((1f - ((far - 0.8f) / 4.5f).coerceIn(0f, 1f)) * 100 * (0.45f + 0.55f * flat)).roundToInt()
        val off = them.loud.indices.sumOf { abs(them.loud[it] - you.loud[at[it]]).toDouble() }.toFloat() / them.size
        val rhythm = ((1f - ((off - 0.05f) / 0.35f).coerceIn(0f, 1f)) * 100).roundToInt()
        val pace = you.size / them.size.toFloat()
        val speed = ((1f - ((maxOf(pace, 1 / pace) - 1.1f) / 1.1f).coerceIn(0f, 1f)) * 100).roundToInt()
        val spots = spots(words, them.size)
        val worst = spots.indices.maxByOrNull { w -> spots[w].filter { it in both }.let { r -> if (r.size < 3) 0f else abs(r.sumOf { (them.pitch[it] - yours[it]).toDouble() }.toFloat() / r.size) } }
        val by = worst?.let { w -> spots[w].filter { it in both }.let { r -> if (r.isEmpty()) 0f else r.sumOf { (them.pitch[it] - yours[it]).toDouble() }.toFloat() / r.size } } ?: 0f
        val tip = when {
            pace > 1.45f -> "You were slow. Say it in one breath."
            pace < 0.68f -> "You were fast. Take your time."
            flat < 0.55f -> "Your voice stayed flat. Make the high parts higher."
            worst != null && abs(by) > 1.8f -> "Go ${if (by > 0) "higher" else "lower"} at “${words[worst].trim { !it.isLetterOrDigit() }}”."
            rhythm < 55 -> "The melody is good. Now make the strong words louder."
            else -> "That is very close. Try the next one."
        }
        return Score(melody.coerceIn(0, 100), rhythm, speed, yours, tip)
    }

    /** How far the voice goes up and down, without the outer tenth, in semitones. */
    fun span(p: FloatArray): Float = p.filter { !it.isNaN() }.sorted().let { if (it.size < 5) 0f else it[(it.size - 1) * 9 / 10] - it[(it.size - 1) / 10] }

    /** Where each word is, from the number of its letters. This is not exact, but it is near. */
    fun spots(words: List<String>, size: Int): List<IntRange> {
        val w = words.map { it.count(Char::isLetterOrDigit).coerceAtLeast(1) + 1 }; val all = w.sum().coerceAtLeast(1); var at = 0
        return w.map { n -> val from = at * size / all; at += n; from until maxOf(from + 1, at * size / all) }
    }

    fun word(percent: Int) = when { percent >= 85 -> "Just like them"; percent >= 70 -> "Very close"; percent >= 50 -> "Getting there"; else -> "Listen once more" }

    /** An example for the pictures of the app and for the mini videos: a sentence that goes up at [high], from 0 to 1. */
    fun demo(high: Float, size: Int = 90, wide: Float = 5f): Line = Line(
        FloatArray(size) { i -> val u = i / (size - 1f); if (i % 23 in 20..22) Float.NaN else wide * (kotlin.math.exp(-((u - high) * (u - high)) / 0.02f) - 0.35f - 0.4f * u + 0.25f * kotlin.math.sin(u * 19f)) },
        FloatArray(size) { i -> 0.25f + 0.7f * abs(kotlin.math.sin(i * 0.23f)) })
}
