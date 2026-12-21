package com.lockedin.morning.learn

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.IsoFields
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** The tone generator: a sine wave and the note that is nearest to a pitch. */
object ToneMath {
    const val MIN = 50
    const val MAX = 2000
    const val RATE = 32_000
    private val NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun clamp(hz: Int) = hz.coerceIn(MIN, MAX)

    /** The slider runs from 0 to 1 and goes up in equal musical steps, so low pitches are easy to set. */
    fun fromSlider(p: Float): Int = clamp((MIN * (MAX.toDouble() / MIN).pow(p.coerceIn(0f, 1f).toDouble())).roundToInt())
    fun toSlider(hz: Int): Float = (ln(clamp(hz).toDouble() / MIN) / ln(MAX.toDouble() / MIN)).toFloat()

    /** The MIDI number of the nearest note. A4 (440 Hz) is 69. */
    fun nearest(hz: Double): Int = (69 + 12 * ln(hz / 440.0) / ln(2.0)).roundToInt()
    fun noteHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)
    fun noteName(midi: Int): String = NAMES[Math.floorMod(midi, 12)] + (Math.floorDiv(midi, 12) - 1)

    /** How far the pitch is from its nearest note, in cents (100 cents is one semitone). */
    fun cents(hz: Double): Int = (1200 * ln(hz / noteHz(nearest(hz))) / ln(2.0)).roundToInt()

    fun label(hz: Int): String {
        val m = nearest(hz.toDouble()); val c = cents(hz.toDouble())
        return noteName(m) + if (c == 0) "" else if (c > 0) " +$c cents" else " $c cents"
    }

    /**
     * Fills [out] with a sine wave and returns the new phase (in turns, 0 to 1), so the next block joins without a click.
     * The volume goes from [from] to [to] (0 to 1) across the block.
     */
    fun fill(out: ShortArray, phase: Double, hz: Double, from: Float, to: Float): Double {
        var p = phase
        val step = hz / RATE
        for (i in out.indices) {
            val gain = from + (to - from) * i / out.size
            out[i] = (sin(2 * PI * p) * gain * 0.4 * Short.MAX_VALUE).roundToInt().toShort()
            p += step
            if (p >= 1.0) p -= 1.0
        }
        return p
    }
}

/** Angles: 0 degrees points right, and the angle grows counter-clockwise, like on a maths page. */
object AngleMath {
    fun norm(deg: Double): Double { val r = deg % 360.0; return if (r < 0) r + 360.0 else r }

    /** The angle of the point (x, y) as seen from (cx, cy). The screen y axis points down, so it is flipped. */
    fun of(cx: Double, cy: Double, x: Double, y: Double): Double = norm(Math.toDegrees(atan2(cy - y, x - cx)))

    /** The turn from arm 1 to arm 2, counter-clockwise, 0 up to (not including) 360. */
    fun between(a1: Double, a2: Double): Double = norm(a2 - a1)

    fun radians(deg: Double) = Math.toRadians(deg)

    /** The nearest multiple of [step] degrees. 357 snaps to 0, not to 360. */
    fun snap(deg: Double, step: Int = 15): Double = norm((norm(deg) / step).roundToInt() * step.toDouble())
}

/** Graph paper: the distance and the middle of two points, and the grid step. */
object GraphMath {
    fun distance(x1: Double, y1: Double, x2: Double, y2: Double) = hypot(x2 - x1, y2 - y1)
    fun midpoint(x1: Double, y1: Double, x2: Double, y2: Double) = Pair((x1 + x2) / 2, (y1 + y2) / 2)

    /** The smallest of 1, 2, 5, 10, 20, 50, ... that is at least [min]. */
    fun niceStep(min: Double): Double {
        if (min <= 0 || min.isNaN()) return 1.0
        val e = floor(kotlin.math.log10(min))
        val base = 10.0.pow(e)
        return listOf(1.0, 2.0, 5.0, 10.0).map { it * base }.first { it >= min * 0.999999 }
    }

    fun snap(v: Double, step: Double): Double = (v / step).roundToInt() * step

    /** A short number: "3", "2.5", "-0.25". */
    fun fmt(v: Double): String {
        val r = (v * 1000).roundToInt() / 1000.0
        return if (r == r.toLong().toDouble()) r.toLong().toString() else r.toString().trimEnd('0').trimEnd('.')
    }
}

/** Week numbers (ISO 8601: weeks start on Monday and week 1 has the first Thursday) and calendar grids. */
object WeekMath {
    fun isoWeek(d: LocalDate): Int = d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
    fun isoYear(d: LocalDate): Int = d.get(IsoFields.WEEK_BASED_YEAR)
    fun dayOfYear(d: LocalDate): Int = d.dayOfYear
    fun daysLeft(d: LocalDate): Int = d.lengthOfYear() - d.dayOfYear

    /** The ISO week of the first day of each of the 12 months of [year]. */
    fun monthStarts(year: Int): List<Int> = (1..12).map { isoWeek(LocalDate.of(year, it, 1)) }

    /** Week of year text, for example "Week 53 of 2020". */
    fun text(d: LocalDate) = "Week ${isoWeek(d)} of ${isoYear(d)}"

    /** The day numbers of one month in rows of 7. A null is an empty cell. */
    fun month(year: Int, month: Int, mondayFirst: Boolean): List<List<Int?>> {
        val ym = YearMonth.of(year, month)
        val first = ym.atDay(1).dayOfWeek.value // Monday is 1, Sunday is 7
        val lead = if (mondayFirst) first - 1 else first % 7
        val cells: List<Int?> = List(lead) { null } + (1..ym.lengthOfMonth()).toList()
        return cells.chunked(7).map { row -> row + List(7 - row.size) { null } }
    }

    /** The seven day letters, in order, as day-of-week numbers (Monday is 1). */
    fun weekdays(mondayFirst: Boolean): List<Int> = if (mondayFirst) (1..7).toList() else listOf(7, 1, 2, 3, 4, 5, 6)
}

/** Random numbers, lottery picks and a deck of cards. */
object Picks {
    const val LIMIT = 1_000_000
    const val MAX_COUNT = 100

    /** How many different whole numbers fit from [min] to [max]. */
    fun size(min: Int, max: Int): Int = if (max < min) 0 else max - min + 1

    /** [count] numbers from [min] to [max]. With [noRepeat] each number shows once, and there can be fewer than [count]. */
    fun numbers(min: Int, max: Int, count: Int, noRepeat: Boolean, r: java.util.Random): List<Int> {
        val lo = min.coerceIn(-LIMIT, LIMIT); val hi = max.coerceIn(-LIMIT, LIMIT)
        val n = size(lo, hi)
        if (n == 0 || count <= 0) return emptyList()
        val k = count.coerceAtMost(MAX_COUNT)
        if (!noRepeat) return List(k) { lo + r.nextInt(n) }
        val want = k.coerceAtMost(n)
        if (n <= 2 * want) {
            // A small range: shuffle all of it and take the first few.
            val all = (lo..hi).toMutableList()
            all.shuffle(r)
            return all.take(want)
        }
        val seen = LinkedHashSet<Int>()
        while (seen.size < want) seen.add(lo + r.nextInt(n))
        return seen.toList()
    }

    /** A lottery-style pick: [n] different numbers from 1 to [m], in order. */
    fun lottery(n: Int, m: Int, r: java.util.Random): List<Int> = numbers(1, m, n.coerceIn(1, m), true, r).sorted()

    private val RANKS = listOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")
    private val SUITS = listOf("♠", "♥", "♦", "♣")
    val DECK: List<String> = SUITS.flatMap { s -> RANKS.map { it + s } }

    fun shuffledDeck(r: java.util.Random): List<String> = DECK.shuffled(r)
}

/** The tap speed test. */
object TapTest {
    const val SECONDS = 10
    fun isBest(taps: Int, best: Int) = taps > best
    fun perSecond(taps: Int): Double = taps.toDouble() / SECONDS
}
