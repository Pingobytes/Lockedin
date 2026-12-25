package com.lockedin.morning.learn

import com.lockedin.morning.data.Habit
import com.lockedin.morning.data.HabitMark
import java.time.LocalDate
import java.time.LocalTime

internal object HabitPattern {
    data class Pairing(val first: Habit, val second: Habit, val both: Int, val either: Int)

    /** Check-ins have day precision. Suggest a cue without inferring the order of the actions. */
    fun pairing(habits: List<Habit>, marks: List<HabitMark>, today: LocalDate): Pairing? {
        if (habits.size < 2) return null
        val days = (0L..29L).associate { today.minusDays(it).toString() to (1 shl it.toInt()) }
        val masks = mutableMapOf<Long, Int>()
        for (mark in marks) {
            if (!mark.done) continue
            val bit = days[mark.day] ?: continue
            masks[mark.habitId] = (masks[mark.habitId] ?: 0) or bit
        }
        val eligible = habits.filter { !it.archived && Integer.bitCount(masks[it.id] ?: 0) >= 4 }
        var best: Pairing? = null
        for ((i, a) in eligible.withIndex()) for (j in i + 1 until eligible.size) {
            val b = eligible[j]
            if (a.cue.isNotBlank() && a.cue.equals(b.cue, true)) continue
            val x = masks.getValue(a.id)
            val y = masks.getValue(b.id)
            val both = Integer.bitCount(x and y)
            val either = Integer.bitCount(x or y)
            if (both < 4 || both * 10 < either * 7) continue
            val previous = best
            if (
                previous == null ||
                    both > previous.both ||
                    both == previous.both && either < previous.either
            )
                best = Pairing(a, b, both, either)
        }
        return best
    }

    data class Day(
        val date: LocalDate,
        val status: String,
        val load: String = "",
        val ease: String = "",
        val cause: String = "",
        val slot: String = "",
        val chain: String = "",
        val dismissed: Boolean = false,
        val voluntary: Boolean = false,
    ) {
        val done
            get() = status == "Usual" || status == "Small"

        val missed
            get() = status == "Skipped" || status == "Missed"
    }

    fun weeks(days: List<Day>, today: LocalDate): List<Int>? {
        val data =
            days
                .filter { it.date.isBefore(today) && it.date >= today.minusDays(28) }
                .distinctBy { it.date }
        return (0L..3L).map { n ->
            val last = today.minusDays(1 + n * 7)
            val week = data.filter { it.date in last.minusDays(6)..last }
            if (week.none { it.status != "Rest" }) return null
            week.count { it.done }
        }
    }

    data class Ratio(val count: Int, val outOf: Int) {
        fun higher(other: Ratio) = count * other.outOf > other.count * outOf

        override fun toString() = "$count of $outOf"
    }

    fun workload(days: List<Day>): Pair<Ratio, Ratio>? {
        fun rating(load: String): Ratio {
            val group = days.filter { it.done && it.load == load && it.ease.isNotBlank() }
            return Ratio(group.count { it.ease == "Easy" }, group.size)
        }
        val light = rating("0–2")
        val busy = rating("3+")
        return if (minOf(light.outOf, busy.outOf) < 3) null else light to busy
    }

    private fun repeated(keys: List<String>) =
        keys.groupingBy { it }.eachCount().filterValues { it >= 3 }.maxByOrNull { it.value }

    fun displaced(days: List<Day>) =
        repeated(
            days
                .filter { it.missed && it.cause.isNotBlank() && it.slot.isNotBlank() }
                .map { "${it.cause.trim().lowercase()} · ${it.slot}" }
        )

    fun preceding(days: List<Day>) =
        repeated(
            days
                .filter { it.missed }
                .mapNotNull { day ->
                    val steps =
                        day.chain
                            .split('>')
                            .map { it.trim().lowercase() }
                            .filter { it.isNotEmpty() }
                    if (steps.size < 2) null else steps.joinToString(" → ")
                }
        )

    fun dismissals(days: List<Day>): Ratio {
        val marked = days.filter { it.dismissed && it.status != "Rest" }
        return Ratio(marked.count { it.voluntary && it.done }, marked.size)
    }

    fun reflect(days: List<Day>) = days.count { it.status == "Skipped" } >= 3

    fun afterWake(minute: Int, offset: Int): Pair<LocalTime, Boolean>? {
        if (minute !in 0..1439 || offset !in 0..720) return null
        return LocalTime.ofSecondOfDay(minute * 60L).plusMinutes(offset.toLong()) to
            (minute + offset >= 1440)
    }

    fun limitedOrder(order: List<String>, saved: List<String>): List<String> {
        val active = order.toSet()
        return saved.filter { it in active }.distinct() + (order - saved.toSet())
    }

    fun advance(goal: Int, limit: Int, seconds: Int, manageable: Boolean): Int =
        if (manageable && goal in 1 until limit && seconds >= goal * 60) goal + 1 else goal

    data class Effort(val saved: Int = 0, val started: Long = 0) {
        fun seconds(now: Long, limit: Int): Int {
            val span = if (started > 0) (now - started).coerceAtLeast(0) / 1000 else 0
            return (saved + span).coerceIn(0L, limit * 60L).toInt()
        }

        fun stop(now: Long, limit: Int) = Effort(maxOf(saved, seconds(now, limit)))

        fun add(min: Int, limit: Int) =
            if (started > 0 || min <= 0 || saved >= limit * 60) this
            else Effort(minOf(limit * 60, saved + min * 60))
    }
}
