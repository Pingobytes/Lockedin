package com.lockedin.morning.learn

import java.time.LocalDate

/** Logic of the "A better day" tools of the Toolbox. The written content is in DayText.kt, DayWords.kt and DayFun.kt. */
object Daily {
    /** The place of today's item. The same all day, and every item comes once before one comes again. */
    fun index(day: LocalDate, size: Int): Int {
        if (size <= 1) return 0
        var step = 37 % size
        while (gcd(step, size) != 1) step++
        return Math.floorMod(day.toEpochDay() * step, size.toLong()).toInt()
    }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
}

/** A set of marked days, saved as "2026-12-20,2026-12-21". */
object Days {
    fun read(text: String): Set<LocalDate> = text.split(",").mapNotNull { Keep.day(it) }.toSet()
    fun write(days: Set<LocalDate>): String = days.sorted().joinToString(",")
    fun flip(days: Set<LocalDate>, day: LocalDate) = if (day in days) days - day else days + day

    /** Days in a row up to today. A today that is not marked yet does not break the run. */
    fun streak(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    fun best(days: Set<LocalDate>): Int {
        var best = 0
        for (d in days) {
            if (d.minusDays(1) in days) continue
            var n = 1
            while (d.plusDays(n.toLong()) in days) n++
            best = maxOf(best, n)
        }
        return best
    }
}

/** The declutter counter: one record for each day, with the things that you binned, gave away and kept. */
object Declutter {
    const val DAYS = 30
    const val MAX = 2000
    const val TOP = 9999

    fun count(r: Keep.Rec?, key: String) = r?.get(key)?.toIntOrNull() ?: 0
    fun on(list: List<Keep.Rec>, day: LocalDate) = list.firstOrNull { it.name == day.toString() }
    /** Things that left the house on this day. Kept things do not count. */
    fun gone(r: Keep.Rec?) = count(r, "bin") + count(r, "give")
    fun total(list: List<Keep.Rec>, key: String) = list.sumOf { count(it, key) }

    fun bump(list: List<Keep.Rec>, day: LocalDate, key: String, by: Int, now: Long): List<Keep.Rec> {
        val r = on(list, day) ?: Keep.Rec().with("name" to day.toString())
        return Keep.put(list, r.with(key to (count(r, key) + by).coerceIn(0, TOP).toString()), now, MAX)
    }

    /** Which day of the challenge [day] is: 1 to [DAYS]. null before the start or after the end. */
    fun number(start: LocalDate, day: LocalDate): Int? =
        (day.toEpochDay() - start.toEpochDay() + 1).takeIf { it in 1..DAYS }?.toInt()
}

/** The 20-20-20 rule: after 20 minutes at a screen, look 20 feet (6 m) away for 20 seconds. */
object Eyes {
    const val WORK = 20 * 60_000L
    const val REST = 20_000L

    data class At(val resting: Boolean, val left: Long, val done: Int)

    fun at(elapsed: Long): At {
        val t = elapsed.coerceAtLeast(0)
        val round = t % (WORK + REST)
        val resting = round >= WORK
        return At(resting, if (resting) WORK + REST - round else WORK - round, (t / (WORK + REST)).toInt())
    }
}
