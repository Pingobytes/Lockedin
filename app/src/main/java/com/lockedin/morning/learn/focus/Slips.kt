package com.lockedin.morning.learn.focus

import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.kit.Shelf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable

/** What pulls the attention away. The learner writes it down, and the app only counts. Two things together are not a cause. */
internal object Slips {
    val KINDS = listOf("Notification", "Own urge", "Another person", "Tired or hungry", "Something important", "Noise")
    val REASONS = listOf("Task too hard", "Task boring", "Waited for something", "Worried", "Habit", "Had to")

    /** Times in ms. 0 = this step did not occur. */
    @Serializable data class Slip(val at: Long, val kind: String, val reason: String = "", val left: Long = 0, val back: Long = 0, val place: String = "")

    @Serializable data class Stay(val place: String, val from: Long, val to: Long = 0)

    @Serializable data class Dawn(val day: String, val minutes: Int, val inTime: Boolean)

    /** [kind] is "earn", or the start of the title of a reminder. */
    @Serializable data class Mark(val at: Long, val kind: String)

    @Serializable
    data class Book(
        val slips: List<Slip> = emptyList(),
        val stays: List<Stay> = emptyList(),
        val guess: List<Int> = emptyList(),
        val guessDay: String = "",
        val dawns: List<Dawn> = emptyList(),
        val marks: List<Mark> = emptyList(),
        val quietFrom: String = "",
        val watch: Boolean = false,
    )

    val shelf = Shelf("slips", Book.serializer()) { Book() }

    @Volatile private var quiet: String? = null

    /** A week without XP. The learner starts it. */
    fun quietNow(): Boolean {
        val from = quiet ?: runCatching { shelf.load().quietFrom }.getOrDefault("").also { quiet = it }
        return inWeek(from, runCatching { Time.todayDate() }.getOrNull() ?: return false)
    }

    fun quietChanged() { quiet = null }

    fun inWeek(from: String, today: LocalDate) = Time.parse(from)?.let { today >= it && today < it.plusDays(7) } == true

    /** Saves a time when the learner switched the comparison on. */
    @Synchronized
    fun mark(kind: String) {
        if (Practice.on) return
        runCatching { val b = shelf.load(); if (b.watch) shelf.save(b.copy(marks = (b.marks + Mark(Time.now(), kind.take(30))).takeLast(400))) }
    }

    @Synchronized
    fun dawn(day: String, minutes: Int, inTime: Boolean) {
        if (Practice.on) return
        runCatching { val b = shelf.load(); if (b.watch) shelf.save(b.copy(dawns = (b.dawns.filter { it.day != day } + Dawn(day, minutes, inTime)).takeLast(120))) }
    }

    fun median(l: List<Long>): Long? = l.sorted().let { if (it.isEmpty()) null else (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }

    /** Time from the interruption to the return, for each kind with three examples or more. */
    fun returns(l: List<Slip>) = l.filter { it.back > it.at }.groupBy { it.kind }.filterValues { it.size >= 3 }.mapValues { (_, v) -> median(v.map { it.back - it.at })!! }

    /** Time from noticing to leaving. */
    fun gap(l: List<Slip>) = median(l.filter { it.left >= it.at && it.left > 0 }.map { it.left - it.at })

    fun hour(ms: Long, z: ZoneId) = Instant.ofEpochMilli(ms).atZone(z).hour

    /** Right guesses, guessed hours without a slip, hours with a slip that nobody guessed. */
    fun compare(guess: List<Int>, real: List<Int>): Triple<List<Int>, List<Int>, List<Int>> = real.distinct().sorted().let { r -> Triple(guess.filter { it in r }.sorted(), guess.filter { it !in r }.sorted(), r.filter { it !in guess }) }

    /** Interruptions for each study hour at a place. Places with less than one hour stay out. */
    fun rates(slips: List<Slip>, stays: List<Stay>, study: List<LongRange>, now: Long): Map<String, Pair<Double, Double>> =
        stays.groupBy { it.place }.mapValues { (p, l) ->
            val spans = l.map { it.from to (if (it.to == 0L) now else it.to) }
            val ms = spans.sumOf { (a, b) -> study.sumOf { s -> (minOf(b, s.last) - maxOf(a, s.first)).coerceAtLeast(0) } }
            val n = slips.count { s -> s.place == p && spans.any { (a, b) -> s.at in a..b } && study.any { s.at in it } }
            ms / 3_600_000.0 to if (ms == 0L) 0.0 else n / (ms / 3_600_000.0)
        }.filterValues { it.first >= 1 }

    data class Use(val app: String, val from: Long, val to: Long)

    /** For each app: study sessions that had it open, and how many of these ended early. */
    fun before(uses: List<Use>, sessions: List<Pair<LongRange, Boolean>>): Map<String, Pair<Int, Int>> {
        val out = mutableMapOf<String, Pair<Int, Int>>()
        for ((span, reached) in sessions) uses.filter { it.from in span.first..span.last + 300_000 }.map { it.app }.distinct().forEach { a -> val (n, bad) = out[a] ?: (0 to 0); out[a] = n + 1 to bad + if (reached) 0 else 1 }
        return out.filterValues { it.first >= 2 }
    }

    /** Minutes that lie in free spans of [min] minutes or more. */
    fun free(uses: List<Use>, from: Long, to: Long, min: Int = 25): Pair<Int, Int> {
        var t = from
        var n = 0
        var sum = 0L
        fun gap(end: Long) { val d = end - t; if (d >= min * 60_000L) { n++; sum += d } }
        uses.filter { it.to > from && it.from < to }.sortedBy { it.from }.forEach { if (it.from > t) gap(it.from); t = maxOf(t, it.to) }
        if (to > t) gap(to)
        return n to (sum / 60_000).toInt()
    }

    /** What short visits cost: free spans now, and free spans without these visits. */
    fun cost(uses: List<Use>, from: Long, to: Long, short: Long = 180_000) = free(uses, from, to) to free(uses.filter { it.to - it.from >= short }, from, to)

    /** Phone opens in the ten minutes after a mark, and the usual number in ten minutes. */
    fun after(marks: List<Long>, uses: List<Use>, wake: Long, window: Long = 600_000): Pair<Double, Double>? {
        if (marks.size < 5 || wake <= 0) return null
        return marks.sumOf { m -> uses.count { it.from in m..m + window } } / marks.size.toDouble() to uses.size * window / wake.toDouble()
    }

    /** Share of earned time that somebody uses within ten minutes. */
    fun spentAtOnce(earned: List<Long>, opened: List<Long>): Int? = if (earned.size < 5) null else earned.count { e -> opened.any { it in e..e + 600_000 } } * 100 / earned.size

    data class Sides(val with: Double, val without: Double, val nWith: Int, val nWithout: Int)

    /** Compares only days of the same type: workdays with workdays, weekends with weekends. */
    fun routine(days: Map<LocalDate, Int>, chosen: Set<LocalDate>): Sides? {
        val pairs = listOf(true, false).mapNotNull { w ->
            val d = days.filterKeys { (it.dayOfWeek.value >= 6) == w }
            val a = d.filterKeys { it in chosen }.values
            val b = d.filterKeys { it !in chosen }.values
            if (a.size < 3 || b.size < 3) null else Triple(a.average(), b.average(), a.size to b.size)
        }
        if (pairs.isEmpty()) return null
        val n = pairs.sumOf { it.third.first }.toDouble()
        return Sides(pairs.sumOf { it.first * it.third.first } / n, pairs.sumOf { it.second * it.third.first } / n, pairs.sumOf { it.third.first }, pairs.sumOf { it.third.second })
    }

    /** Short and long morning queues: how often the lesson ended before leaving home. */
    fun queue(l: List<Dawn>): Pair<Pair<Int, Int>, Pair<Int, Int>>? {
        if (l.size < 6) return null
        val mid = l.map { it.minutes }.sorted()[l.size / 2]
        val (short, long) = l.partition { it.minutes < mid }
        if (short.size < 3 || long.size < 3) return null
        return (short.count { it.inTime } * 100 / short.size to short.size) to (long.count { it.inTime } * 100 / long.size to long.size)
    }

    /** Apps that open often and close again within seconds. */
    fun flicks(uses: List<Use>, max: Long = 10_000) = uses.filter { it.to - it.from < max }.groupingBy { it.app }.eachCount().filterValues { it >= 5 }.toList().sortedByDescending { it.second }
}
