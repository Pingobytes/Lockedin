package com.lockedin.morning.learn

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** "When to call": the hours when both cities are awake (8:00 to 22:00). */
object CallTime {
    const val SLOT = 15
    const val SLOTS = 24 * 60 / SLOT
    const val FROM = 8 * 60
    const val TO = 22 * 60

    /** The time of [instant] in [zone], in minutes after midnight. */
    fun minuteOfDay(instant: Instant, zone: ZoneId): Int = instant.atZone(zone).let { it.hour * 60 + it.minute }

    /** The difference in minutes: how far [away] is ahead of [home] at [instant]. */
    fun diff(instant: Instant, home: ZoneId, away: ZoneId): Int =
        (instant.atZone(away).offset.totalSeconds - instant.atZone(home).offset.totalSeconds) / 60

    /** For each 15 minutes of [day] in [home] (from midnight): are both places awake? */
    fun overlap(day: LocalDate, home: ZoneId, away: ZoneId): BooleanArray {
        val start = day.atStartOfDay(home).toInstant()
        return BooleanArray(SLOTS) { i ->
            val t = start.plusSeconds(i * SLOT * 60L)
            val h = minuteOfDay(t, home)
            val a = minuteOfDay(t, away)
            h in FROM until TO && a in FROM until TO
        }
    }

    /** Runs of true slots as (start minute, end minute) in home time. */
    fun windows(slots: BooleanArray): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        var from = -1
        for (i in 0..slots.size) {
            val on = i < slots.size && slots[i]
            if (on && from < 0) from = i
            if (!on && from >= 0) { out.add(from * SLOT to i * SLOT); from = -1 }
        }
        return out
    }

    fun hoursOf(slots: BooleanArray): Double = slots.count { it } * SLOT / 60.0

    fun clock(minutes: Int): String = "%02d:%02d".format(minutes / 60 % 24, minutes % 60)

    fun diffText(minutes: Int): String {
        if (minutes == 0) return "The same time"
        val h = abs(minutes) / 60
        val m = abs(minutes) % 60
        val t = listOfNotNull(if (h > 0) "$h h" else null, if (m > 0) "$m min" else null).joinToString(" ")
        return if (minutes > 0) "$t ahead" else "$t behind"
    }

    /** The clock in [away] when it is [homeMinute] (minutes after midnight) on [day] in [home]. */
    fun awayClock(day: LocalDate, home: ZoneId, away: ZoneId, homeMinute: Int): Int =
        minuteOfDay(day.atStartOfDay(home).toInstant().plusSeconds(homeMinute * 60L), away)
}

/** The jet lag helper. A guide only. */
object JetLag {
    const val DAYS_BEFORE = 3

    class Day(val offset: Int, val date: LocalDate, val shiftHours: Double)

    /** Minutes the arrival clock is ahead of the departure clock. Positive: you fly east. */
    fun diff(departureMinutes: Int, arrivalMinutes: Int): Int = arrivalMinutes - departureMinutes

    fun direction(diff: Int): String = when { diff > 0 -> "east"; diff < 0 -> "west"; else -> "none" }

    fun hours(diff: Int): Double = abs(diff) / 60.0

    /** Shift 1 hour a day, from 3 days before the flight. Days -3, -2, -1 and 0 (the flight day). */
    fun plan(diff: Int, flight: LocalDate): List<Day> {
        val total = hours(diff)
        return (DAYS_BEFORE downTo 0).map { d ->
            val step = (DAYS_BEFORE - d + 1).coerceAtMost(DAYS_BEFORE).toDouble()
            Day(-d, flight.minusDays(d.toLong()), minOf(step, total))
        }
    }

    fun hoursText(h: Double): String = if (h == h.toInt().toDouble()) "${h.toInt()} h" else "%.1f h".format(h)

    /** What to do with sleep on a day of the plan. */
    fun advice(diff: Int, shift: Double): String = when {
        diff == 0 || shift <= 0.0 -> "No change"
        diff > 0 -> "Sleep and wake ${hoursText(shift)} earlier than usual"
        else -> "Sleep and wake ${hoursText(shift)} later than usual"
    }

    /** The shift that is left after the plan. */
    fun left(diff: Int): Double = (hours(diff) - DAYS_BEFORE).coerceAtLeast(0.0)
}

/** The luggage weight list. Weights are kept in kg. */
object Luggage {
    const val KG_PER_LB = 0.45359237
    const val MAX = 40
    val LIMITS = listOf(7, 10, 15, 20, 23, 32)

    class Item(val name: String, val kg: Double)

    fun toKg(value: Double, pounds: Boolean): Double = if (pounds) value * KG_PER_LB else value
    fun toLb(kg: Double): Double = kg / KG_PER_LB
    fun total(items: List<Item>): Double = items.sumOf { it.kg }
    fun left(limit: Double, total: Double): Double = limit - total
    fun fraction(limit: Double, total: Double): Float = if (limit <= 0.0) 0f else (total / limit).coerceIn(0.0, 1.0).toFloat()

    fun kgText(kg: Double): String = "%.2f".format(java.util.Locale.ROOT, kg).trimEnd('0').trimEnd('.') + " kg"
    fun lbText(kg: Double): String = "%.1f".format(java.util.Locale.ROOT, toLb(kg)) + " lb"

    fun encode(items: List<Item>): String = items.joinToString("\n") { it.name.replace('\t', ' ').replace('\n', ' ') + "\t" + it.kg }
    fun decode(text: String): List<Item> = text.split("\n").mapNotNull { line ->
        val p = line.split("\t")
        val kg = p.getOrNull(1)?.toDoubleOrNull()
        if (p.size == 2 && kg != null && kg.isFinite() && kg >= 0) Item(p[0], kg) else null
    }.take(MAX)
}

/** A quick tip calculator. */
object TipCalc {
    val PERCENTS = listOf(5, 10, 12, 15, 18, 20)

    fun tip(bill: Double, percent: Double): Double =
        BigDecimal(bill * percent / 100).setScale(2, RoundingMode.HALF_UP).toDouble()
    fun total(bill: Double, percent: Double): Double = BigDecimal(bill + tip(bill, percent)).setScale(2, RoundingMode.HALF_UP).toDouble()
    fun money(x: Double): String = "%.2f".format(java.util.Locale.ROOT, x)
}

/** The road trip planner. */
object RoadTrip {
    const val MAX_LEGS = 12

    class Leg(val name: String, val km: Double, val speed: Double) {
        val minutes: Int get() = if (speed <= 0.0) 0 else (km / speed * 60).roundToInt()
    }

    class Row(val label: String, val driveMinutes: Int, val clockMinutes: Int, val dayShift: Int)

    fun totalMinutes(legs: List<Leg>): Int =
        legs.sumOf { if (it.speed <= 0.0) 0.0 else it.km / it.speed * 60 }.roundToInt()

    fun totalKm(legs: List<Leg>): Double = legs.sumOf { it.km }

    fun duration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h == 0) "$m min" else "$h h ${m.toString().padStart(2, '0')} min"
    }

    fun clock(minutes: Int): String = "%02d:%02d".format(minutes / 60 % 24, minutes % 60)

    /**
     * The stops: one after each [everyHours] hours of driving, but not at the end. Each stop lasts [stopMinutes].
     * The last row is the arrival. [startMinute] is the start time in minutes after midnight.
     */
    fun schedule(totalDrive: Int, everyHours: Int, stopMinutes: Int, startMinute: Int): List<Row> {
        if (totalDrive <= 0) return emptyList()
        val every = (everyHours * 60).coerceAtLeast(30)
        val rows = ArrayList<Row>()
        var n = 1
        while (n * every < totalDrive) {
            val at = startMinute + n * every + (n - 1) * stopMinutes
            rows.add(Row("Stop $n", n * every, at % 1440, at / 1440))
            n++
        }
        val arrive = startMinute + totalDrive + (n - 1) * stopMinutes
        rows.add(Row("Arrive", totalDrive, arrive % 1440, arrive / 1440))
        return rows
    }

    fun encode(legs: List<Leg>): String = legs.joinToString("\n") { it.name.replace('\t', ' ').replace('\n', ' ') + "\t" + it.km + "\t" + it.speed }
    fun decode(text: String): List<Leg> = text.split("\n").mapNotNull { line ->
        val p = line.split("\t")
        val km = p.getOrNull(1)?.toDoubleOrNull()
        val sp = p.getOrNull(2)?.toDoubleOrNull()
        if (p.size == 3 && km != null && sp != null && km.isFinite() && sp.isFinite() && km >= 0 && sp > 0) Leg(p[0], km, sp) else null
    }.take(MAX_LEGS)
}

/** The travel journal. One entry is a date, a place and one line. */
object TravelLog {
    const val MAX = 200
    const val PLACE_MAX = 40
    const val TEXT_MAX = 120

    class Entry(val date: String, val place: String, val text: String)

    private fun clean(s: String, max: Int) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim().take(max)

    /** A line of the saved text is "date TAB place TAB text". */
    fun format(list: List<Entry>): String = list.joinToString("\n") { "${it.date}\t${it.place}\t${it.text}" }

    fun parse(saved: String): List<Entry> = saved.split("\n").mapNotNull { line ->
        val p = line.split("\t")
        if (p.size != 3 || runCatching { LocalDate.parse(p[0]) }.isFailure || p[2].isBlank()) null
        else Entry(p[0], clean(p[1], PLACE_MAX), clean(p[2], TEXT_MAX))
    }.take(MAX)

    /** Adds an entry. Newest date first. The newest entry of a day comes first. Keeps [MAX] entries. Blank text adds nothing. */
    fun add(list: List<Entry>, date: LocalDate, place: String, text: String): List<Entry> {
        val t = clean(text, TEXT_MAX)
        if (t.isEmpty()) return list
        val new = Entry(date.toString(), clean(place, PLACE_MAX), t)
        val before = list.indexOfFirst { it.date <= new.date }
        val at = if (before < 0) list.size else before
        return (list.take(at) + new + list.drop(at)).take(MAX)
    }

    fun shortLine(e: Entry): String = if (e.place.isEmpty()) e.text else "${e.place}: ${e.text}"
}

/** Days away: nights, days and a countdown. */
object DaysAway {
    class Trip(val nights: Long, val days: Long, val hours: Long, val untilDeparture: Long, val untilReturn: Long)

    /** Null if the return date is before the departure date. */
    fun trip(departure: LocalDate, ret: LocalDate, today: LocalDate): Trip? {
        if (ret.isBefore(departure)) return null
        val nights = ChronoUnit.DAYS.between(departure, ret)
        return Trip(nights, nights + 1, nights * 24, ChronoUnit.DAYS.between(today, departure), ChronoUnit.DAYS.between(today, ret))
    }

    private fun many(n: Long, word: String) = "$n $word" + if (n == 1L) "" else "s"

    fun countdown(t: Trip): String = when {
        t.untilDeparture > 1 -> "${t.untilDeparture} days to go"
        t.untilDeparture == 1L -> "Tomorrow you go"
        t.untilDeparture == 0L -> "You go today"
        t.untilReturn >= 0 -> "Your trip is on now. ${many(t.untilReturn, "day")} until you return"
        else -> "This trip is over"
    }

    fun inNumbers(t: Trip): String =
        "${many(t.nights, "night")}, ${many(t.days, "day")}, ${t.hours} hours, ${t.days / 7} full ${if (t.days / 7 == 1L) "week" else "weeks"}"
}
