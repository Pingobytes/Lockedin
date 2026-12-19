package com.lockedin.morning.learn

import com.lockedin.morning.core.Time
import com.lockedin.morning.data.StudySession
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt

/** Focus garden: each study session grows one plant. Nothing wilts, and nothing dies. */
object Garden {
    enum class Species(val label: String) { Fern("Fern"), Sunflower("Sunflower"), Cactus("Cactus"), Tulip("Tulip"), Pine("Pine"), Mushroom("Mushroom") }

    /** How big a plant is. [height] is its part of a full plant. */
    enum class Stage(val height: Float) { Sprout(0.42f), Small(0.6f), Grown(0.8f), Tall(1f) }

    data class Plant(val species: Species, val stage: Stage, val subject: String, val minutes: Int, val day: String)

    /** Rows with less time are a slip of the thumb. A photo row is not a timed session. */
    fun counts(s: StudySession) = s.sec >= 60 && s.kind != "photo"

    fun stage(minutes: Int) = when {
        minutes < 15 -> Stage.Sprout
        minutes < 30 -> Stage.Small
        minutes < 50 -> Stage.Grown
        else -> Stage.Tall
    }

    /** FNV-1a. The start value gives the five built-in subjects five different plants. */
    fun species(subject: String): Species {
        var h = 0x811c9dc6.toInt()
        for (b in subject.toByteArray(Charsets.UTF_8)) h = (h xor (b.toInt() and 0xFF)) * 0x01000193
        return Species.values()[Integer.remainderUnsigned(h, Species.values().size)]
    }

    fun plant(s: StudySession): Plant {
        val subject = Subjects.of(s.subject)
        return Plant(species(subject), stage(s.sec / 60), subject, s.sec / 60, s.day)
    }

    data class Week(val monday: LocalDate, val plants: List<Plant>, val minutes: Int) {
        val sunday: LocalDate get() = monday.plusDays(6)
        /** Subjects with their minutes, the most studied first. */
        val subjects: List<Pair<String, Int>> get() = plants.groupBy { it.subject }.map { (n, l) -> n to l.sumOf { it.minutes } }.sortedByDescending { it.second }
        /** The kinds of plants in this week, each with its subjects. */
        val legend: List<Pair<Species, List<Pair<String, Int>>>> get() = subjects.groupBy { species(it.first) }.toList()
    }

    /** The week (Monday to Sunday) that has [day]. Plants are in the order in which you grew them. */
    fun week(all: List<StudySession>, day: LocalDate): Week {
        val monday = Subjects.monday(day)
        val days = (0L..6L).map { Time.format(monday.plusDays(it)) }.toSet()
        val rows = all.filter { it.day in days && counts(it) }.sortedBy { it.t }
        // Add the seconds first, so that the total does not lose the rest of each session.
        return Week(monday, rows.map(::plant), rows.sumOf { it.sec } / 60)
    }

    fun previous(monday: LocalDate): LocalDate = monday.minusWeeks(1)
    fun next(monday: LocalDate): LocalDate = monday.plusWeeks(1)

    fun line(w: Week, current: Boolean): String {
        val n = w.plants.size
        return when {
            n == 0 -> if (current) "Your soil is ready. Study once to grow a plant." else "You did not study in this week."
            n == 1 -> if (current) "Your first plant of the week is here." else "You grew one plant."
            n < 5 -> "Your garden has a good start."
            n < 12 -> "Your garden grows well."
            else -> "What a full garden."
        }
    }

    /** Where a plant stands. [x] is its middle (0..1 of the width), [y] its foot (0..1 of the height), [size] its box width as a part of the width. */
    data class Spot(val x: Float, val y: Float, val size: Float, val row: Int)

    /** A plant is at most this many times as high as its box is wide. */
    const val TALL = 1.3f
    /** The ground starts here (0..1 of the height). */
    const val HORIZON = 0.34f

    fun rows(n: Int): Int = if (n <= 3) 1 else ceil(sqrt(n * 0.6)).toInt()

    /**
     * Places for [n] plants, back row first. [ratio] is height / width of the garden.
     * The boxes of the plants do not overlap. More plants give more rows and smaller plants.
     */
    fun spots(n: Int, ratio: Float): List<Spot> {
        if (n <= 0) return emptyList()
        val rows = rows(n)
        val cols = (n + rows - 1) / rows
        val side = 0.04f
        val slot = (1f - 2 * side) / cols
        // The part of the height that the rows use.
        val top = HORIZON - 0.04f
        val band = (0.96f - top) / rows
        val size = min(min(slot * 0.94f, band * ratio / TALL), 0.4f)
        val step = min(band, size * TALL / ratio * 1.25f)
        // Few rows stand in the middle of the ground.
        val first = (top + 0.96f) / 2 - step * rows / 2
        val full = n / rows
        val more = n % rows
        return (0 until rows).flatMap { r ->
            // The front rows take the rest, and each row is in the middle.
            val inRow = full + if (r >= rows - more) 1 else 0
            val left = 0.5f - slot * inRow / 2
            (0 until inRow).map { c -> Spot(left + slot * (c + 0.5f), first + step * (r + 0.85f), size, r) }
        }
    }
}
