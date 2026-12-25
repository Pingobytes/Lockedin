package com.lockedin.morning.learn

import com.lockedin.morning.learn.Workflows.Cue
import kotlin.math.roundToInt

internal object CaptionTools {
    fun align(sec: Int, marks: List<Pair<Int, Int>>): Int {
        if (sec < 0 || marks.isEmpty()) return sec
        val (x, a) = marks.first()
        if (marks.size < 2) return (sec + a - x).coerceAtLeast(0)
        val (y, b) = marks.last()
        if (x >= y || a >= b) return sec
        return (a + (sec - x).toDouble() * (b - a) / (y - x)).roundToInt().coerceAtLeast(0)
    }

    fun anchors(text: String) =
        text
            .lines()
            .mapNotNull { line ->
                val a = line.substringBefore('=').trim().toIntOrNull()
                val b = line.substringAfter('=', "").trim().toIntOrNull()
                if (a == null || b == null || a !in 0..86400 || b !in 0..86400) null else a to b
            }
            .sortedBy { it.first }
            .take(2)

    fun nearest(cues: List<Cue>, t: Int) =
        if (t < 0) null else cues.filter { it.sec >= 0 }.minByOrNull { kotlin.math.abs(it.sec - t) }

    fun stops(cues: List<Cue>): List<Int> {
        val out = mutableListOf<Int>()
        val boundary =
            Regex("""(?i)^(next|finally|in summary|on the other hand|firstly|chapter|now let)\b""")
        for ((i, c) in cues.withIndex()) {
            if (
                i == 0 ||
                    c.sec >= 0 && cues[i - 1].sec >= 0 && c.sec - cues[i - 1].sec >= 9 ||
                    boundary.containsMatchIn(c.text)
            )
                out += i
        }
        return out
    }

    fun stopping(cues: List<Cue>, time: Int) =
        cues
            .zipWithNext()
            .firstOrNull { (a, b) ->
                b.sec > time && a.text.trim().lastOrNull() in listOf('.', '!', '?')
            }
            ?.second
            ?.sec

    fun join(lines: List<Cue>, index: Int): String {
        var a = index
        var b = index
        fun end(i: Int) = lines[i].text.trim().lastOrNull() in listOf('.', '?', '!')
        while (a > 0 && !end(a - 1) && index - a < 4) a--
        while (b < lines.lastIndex && !end(b) && b - index < 4) b++
        return (a..b).joinToString(" ") { lines[it].text.trim() }
    }

    fun approx(typed: String, word: String): Boolean {
        val a = typed.lowercase()
        val b = word.lowercase()
        if (a == b) return true
        if (minOf(a.length, b.length) < 3 || kotlin.math.abs(a.length - b.length) > 1) return false
        if (a.length == b.length) return a.indices.count { a[it] != b[it] } == 1
        val (x, y) = if (a.length > b.length) a to b else b to a
        val i = y.indices.firstOrNull { x[it] != y[it] } ?: y.length
        return x.removeRange(i, i + 1) == y
    }

    private val maths = Regex("""[\p{L}\p{N}]+(?:\s*[-=+×÷*/^<>≤≥±]\s*[\p{L}\p{N}]+)+""")

    fun grouped(text: String) = text.replace(maths) { it.value.replace(' ', '\u00A0') }

    fun pace(text: String) =
        if (
            maths.containsMatchIn(text) ||
                Regex("""(?i)\b(equals|squared|divided by|equation)\b""").containsMatchIn(text)
        )
            0.75
        else 1.0

    fun numbers(text: String) = Regex("""\d+(?:[.,]\d+)?""").findAll(text).map { it.value }.toList()

    fun suspect(text: String, shown: String) =
        shown.isNotBlank() && numbers(text).isNotEmpty() && numbers(text) != numbers(shown)

    fun skip(current: Double, distance: Int, furthest: Double) =
        (current + distance).coerceIn(0.0, furthest.coerceAtLeast(0.0))
}
