package com.lockedin.morning.learn

import com.lockedin.morning.App
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Read music: notes on a staff, and training for the ear. A note is a number of white keys from middle C: C = 0, D = 1, the B below = -1. */
object Staff {
    val LETTERS = listOf("C", "D", "E", "F", "G", "A", "B")
    private val HALVES = intArrayOf(0, 2, 4, 5, 7, 9, 11)
    fun letter(n: Int) = LETTERS[Math.floorMod(n, 7)]
    /** The MIDI number: middle C = 60. */
    fun midi(n: Int) = 60 + 12 * Math.floorDiv(n, 7) + HALVES[Math.floorMod(n, 7)]

    enum class Clef(val bottom: Int, val title: String) { TREBLE(2, "Treble clef"), BASS(-10, "Bass clef") }

    /** One kind of round. [group] = "Read" or "Ear". */
    class Mode(val id: String, val group: String, val title: String, val about: String, val clef: Clef = Clef.TREBLE, val notes: IntRange = 0..0)
    val MODES = listOf(
        Mode("treble1", "Read", "First five", "C to G", Clef.TREBLE, 0..4), Mode("treble2", "Read", "The staff", "C to high G", Clef.TREBLE, 0..11), Mode("treble3", "Read", "Extra lines", "Low A to top C", Clef.TREBLE, -2..14),
        Mode("bass1", "Read", "First five", "C to G", Clef.BASS, -7..-3), Mode("bass2", "Read", "The staff", "Low F to middle C", Clef.BASS, -11..0), Mode("bass3", "Read", "Extra lines", "Low C to E", Clef.BASS, -14..2),
        Mode("pitch", "Ear", "Up or down", "Is the second note higher or lower?"), Mode("jump", "Ear", "How big is the jump?", "Hear the distance between two notes"), Mode("chord", "Ear", "Major or minor", "Is the chord bright or dark?"))
    fun mode(id: String) = MODES.firstOrNull { it.id == id }

    /** [notes] = what you see or hear. [together] = all at the same time. [say] = what the answer means. */
    class Ask(val notes: List<Int>, val together: Boolean, val options: List<String>, val answer: String, val say: String)
    const val ROUND = 10

    /** The distances, with a tune that starts with each one. */
    class Jump(val name: String, val halves: Int, val tune: String)
    val JUMPS = listOf(Jump("Second", 2, "Happy birthday"), Jump("Third", 4, "Oh, when the saints"), Jump("Fourth", 5, "Here comes the bride"), Jump("Fifth", 7, "Twinkle, twinkle, little star"), Jump("Octave", 12, "Somewhere over the rainbow"))
    /** Two white keys with that many half steps between them. */
    private fun pairs(halves: Int) = (0..6).flatMap { a -> (1..7).map { a to a + it } }.filter { (a, b) -> midi(b) - midi(a) == halves }

    fun round(m: Mode, r: Random = Random): List<Ask> = when (m.id) {
        "pitch" -> List(ROUND) { i ->
            // First far away, then near.
            val far = (8 - i).coerceIn(1, 7); val a = r.nextInt(0, 8); val same = i == 3 || i == 7; val up = r.nextBoolean(); val b = if (same) a else if (up) a + far else a - far
            Ask(listOf(a, b), false, listOf("Higher", "Lower", "The same"), if (same) "The same" else if (up) "Higher" else "Lower", if (same) "Both are ${letter(a)}." else "${letter(a)}, then ${letter(b)}.")
        }
        "jump" -> (JUMPS + JUMPS).shuffled(r).map { j -> val (a, b) = pairs(j.halves).random(r); Ask(listOf(a, b), false, JUMPS.map { it.name }, j.name, "${letter(a)} to ${letter(b)}. Like “${j.tune}”.") }
        "chord" -> List(ROUND) { it % 2 == 0 }.shuffled(r).map { major -> val a = (if (major) listOf(0, 3, 4) else listOf(1, 2, 5)).random(r)
            Ask(listOf(a, a + 2, a + 4), true, listOf("Major", "Minor"), if (major) "Major" else "Minor", "${letter(a)} ${if (major) "major" else "minor"}: ${letter(a)}, ${letter(a + 2)} and ${letter(a + 4)}.") }
        else -> { var last = 99; List(ROUND) { val n = m.notes.filter { it != last }.random(r); last = n; Ask(listOf(n), false, LETTERS, letter(n), where(n, m.clef)) } }
    }

    /** Where a note is on the staff, in words. */
    fun where(n: Int, clef: Clef): String {
        val p = n - clef.bottom; val names = listOf("bottom", "second", "middle", "fourth", "top"); val l = letter(n)
        return when {
            p in 0..8 && p % 2 == 0 -> "$l is on the ${names[p / 2]} line."
            p in 0..8 -> "$l is in the ${listOf("first", "second", "third", "fourth")[p / 2]} space from the bottom."
            p == -1 -> "$l is just under the staff."; p == 9 -> "$l is just above the staff."
            p < 0 -> "$l is under the staff" + if (p % 2 == 0) ", on extra line ${-p / 2}." else ", below extra line ${(-p - 1) / 2}."
            else -> "$l is above the staff" + if (p % 2 == 0) ", on extra line ${(p - 8) / 2}." else ", above extra line ${(p - 9) / 2}."
        }
    }

    // ------------------------------------------------------------------ your best rounds

    const val XP = 5
    fun best(s: String = App.settings.musicBest): Map<String, Int> = s.split(',').filter { '=' in it }.associate { it.substringBefore('=') to (it.substringAfter('=').toIntOrNull() ?: 0) }
    /** The end of a round. True = you get points: 7 of 10 or more. */
    @Synchronized fun finish(m: Mode, right: Int): Boolean {
        val b = best(); if (right > (b[m.id] ?: -1)) App.settings.musicBest = (b + (m.id to right)).entries.joinToString(",") { "${it.key}=${it.value}" }
        if (right < 7) return false
        Progress.award(XP); return true
    }

    // ------------------------------------------------------------------ the sound

    const val RATE = 22050
    /** The sound of a soft piano. Each inner list sounds together, and they come one after the other. */
    fun sound(groups: List<List<Int>>, each: Float = 0.75f, ring: Float = 1.5f): ShortArray {
        val step = (RATE * each).toInt(); val long = (RATE * ring).toInt(); val out = FloatArray(step * (groups.size - 1).coerceAtLeast(0) + long)
        groups.forEachIndexed { g, midis -> midis.forEach { m ->
            val f = 440.0 * 2.0.pow((m - 69) / 12.0)
            for (i in 0 until long) {
                val t = i / RATE.toDouble(); var v = 0.0
                // The high parts of the sound die first, as on a real string.
                for (h in 1..6) if (f * h < RATE * 0.45) v += sin(2 * PI * f * h * t) * PARTS[h - 1] * exp(-t * (2.0 + h * 1.1))
                val soft = minOf(1.0, t / 0.006) * minOf(1.0, (long - i) / (RATE * 0.05))
                out[g * step + i] += (v * soft / midis.size.coerceAtLeast(1)).toFloat()
            }
        } }
        val top = out.maxOfOrNull { kotlin.math.abs(it) } ?: 1f
        return ShortArray(out.size) { (out[it] / maxOf(top, 0.01f) * 25000).toInt().toShort() }
    }
    private val PARTS = doubleArrayOf(1.0, 0.55, 0.32, 0.16, 0.09, 0.05)

    // ------------------------------------------------------------------ the drawing, on the stage of a Toon (160 × 140)

    private const val GAP = 10f
    private const val LOW = 92f
    fun y(n: Int, clef: Clef) = LOW - (n - clef.bottom) * GAP / 2

    /** The staff, its clef and some notes. [ink] = lines and clef. [colour] = the notes. */
    fun draw(pen: Toon.Pen, clef: Clef, notes: List<Int>, ink: Int, colour: (Int) -> Int, together: Boolean = false, from: Float = 88f) {
        val s = Sketch(pen)
        for (i in 0..4) s.lines(8f, LOW - i * GAP, 152f, LOW - i * GAP, w = 0.9f, c = ink, a = 0.75f)
        if (clef == Clef.TREBLE) { s.ribbon(TREBLE, 28f, LOW - GAP, GAP, ink); s.dot(28f - 0.42f * GAP, LOW - GAP + 2.38f * GAP, 0.36f * GAP, ink) }
        else { s.ribbon(BASS, 27f, LOW - 3 * GAP, GAP, ink); s.dot(27f - 0.72f * GAP, LOW - 3 * GAP + 0.05f * GAP, 0.42f * GAP, ink); s.dot(27f + 1.75f * GAP, LOW - 3.5f * GAP, 0.2f * GAP, ink); s.dot(27f + 1.75f * GAP, LOW - 2.5f * GAP, 0.2f * GAP, ink) }
        val wide = if (notes.size < 2 || together) 0f else (140f - from) / (notes.size - 1)
        notes.forEachIndexed { i, n -> note(s, from + i * wide, n, clef, ink, colour(i), stem = !together || i == notes.lastIndex, long = if (together) (notes.last() - notes.first()) * GAP / 2 else 0f) }
    }
    private fun note(s: Sketch, x: Float, n: Int, clef: Clef, ink: Int, c: Int, stem: Boolean, long: Float) {
        val p = n - clef.bottom; val yy = y(n, clef)
        if (p < 0) for (k in -2 downTo p step 2) s.lines(x - 9f, LOW - k * GAP / 2, x + 9f, LOW - k * GAP / 2, w = 0.9f, c = ink, a = 0.75f)
        if (p > 8) for (k in 10..p step 2) s.lines(x - 9f, LOW - k * GAP / 2, x + 9f, LOW - k * GAP / 2, w = 0.9f, c = ink, a = 0.75f)
        val up = p < 4 || long > 0
        if (stem) { if (up) s.lines(x + 5.3f, yy - 1 + long, x + 5.3f, yy - 33f, w = 1.3f, c = c) else s.lines(x - 5.3f, yy + 1, x - 5.3f, yy + 33f, w = 1.3f, c = c) }
        // The head leans a little.
        val pts = FloatArray(52) { i -> val a = (i / 2) * 2 * PI / 26; val u = 6.1 * kotlin.math.cos(a); val v = 4.3 * sin(a); if (i % 2 == 0) (x + u * 0.94 + v * 0.34).toFloat() else (yy - u * 0.34 + v * 0.94).toFloat() }
        s.p.shape(listOf(pts), true, 0f, c, c, 0f, 0f, 1f)
    }

    // The clefs, drawn by hand: x, y and the width of the pen. One unit = the space between two lines. The middle is the line that gives the clef its name.
    private val TREBLE = floatArrayOf(0.12f, 0.42f, 0.1f, -0.42f, 0.22f, 0.16f, -0.5f, -0.38f, 0.22f, 0.08f, -0.9f, 0.3f, 0.86f, -0.55f, 0.36f, 1.08f, 0.2f, 0.32f, 0.7f, 0.86f, 0.22f, -0.12f, 1.07f, 0.18f, -1.02f, 0.72f, 0.3f,
        -1.42f, -0.2f, 0.36f, -1.12f, -1.2f, 0.34f, -0.42f, -2.02f, 0.3f, 0.3f, -2.76f, 0.32f, 0.72f, -3.55f, 0.32f, 0.7f, -4.35f, 0.22f, 0.42f, -4.82f, 0.08f, 0.02f, -4.4f, 0.16f, -0.2f, -3.6f, 0.18f, -0.08f, -2.5f, 0.18f,
        0.2f, -0.9f, 0.17f, 0.46f, 0.7f, 0.16f, 0.6f, 1.9f, 0.16f, 0.42f, 2.68f, 0.16f, -0.1f, 2.98f, 0.14f, -0.6f, 2.8f, 0.14f, -0.74f, 2.4f, 0.1f)
    private val BASS = floatArrayOf(-1.06f, -0.05f, 0.1f, -0.84f, -0.72f, 0.18f, -0.1f, -1.0f, 0.22f, 0.7f, -0.78f, 0.42f, 1.02f, 0.05f, 0.5f, 0.82f, 1.05f, 0.4f, 0.1f, 1.95f, 0.22f, -1.15f, 2.72f, 0.05f)

    /** A soft line that gets wider and thinner, like ink from a wide pen. [p] = x, y, width… */
    fun Sketch.ribbon(p: FloatArray, cx: Float, cy: Float, k: Float, c: Int) {
        val n = p.size / 3; val mid = ArrayList<FloatArray>()
        fun at(i: Int, j: Int) = p[i.coerceIn(0, n - 1) * 3 + j]
        for (i in 0 until n - 1) for (q in 0 until 10) { val t = q / 10f; mid += FloatArray(3) { j -> val a = at(i - 1, j); val b = at(i, j); val d = at(i + 1, j); val e = at(i + 2, j)
            0.5f * (2 * b + (d - a) * t + (2 * a - 5 * b + 4 * d - e) * t * t + (3 * b - a - 3 * d + e) * t * t * t) } }
        mid += floatArrayOf(at(n - 1, 0), at(n - 1, 1), at(n - 1, 2))
        // One small piece after the other: the line crosses itself, and one big shape would get holes there.
        fun side(i: Int): FloatArray { val a = mid[maxOf(i - 1, 0)]; val b = mid[minOf(i + 1, mid.lastIndex)]; val m = mid[i]; val l = hypot(b[0] - a[0], b[1] - a[1]).coerceAtLeast(1e-4f); val w = m[2].coerceAtLeast(0.04f) / 2; val ux = -(b[1] - a[1]) / l * w; val uy = (b[0] - a[0]) / l * w
            return floatArrayOf(cx + (m[0] + ux) * k, cy + (m[1] + uy) * k, cx + (m[0] - ux) * k, cy + (m[1] - uy) * k) }
        for (i in 0 until mid.lastIndex step 5) {
            val s = (i..minOf(i + 6, mid.lastIndex)).map(::side); val pts = s.flatMap { listOf(it[0], it[1]) } + s.reversed().flatMap { listOf(it[2], it[3]) }
            this.p.shape(listOf(pts.toFloatArray()), true, 0f, c, c, 0f, 0f, 1f)
        }
    }
}
