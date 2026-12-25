package com.lockedin.morning.learn.skill

import com.lockedin.morning.core.Time
import com.lockedin.morning.data.DayStat
import com.lockedin.morning.learn.SkillBook.Entry
import com.lockedin.morning.learn.kit.Shelf
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** Questions about progress that XP cannot answer. */
internal object Proof {
    /** [state]: 0 open, 1 an answer that is not enough, 2 a good answer. */
    @Serializable data class Ask(val text: String, val day: Long, val state: Int = 0, val answer: String = "", val done: Long = 0)

    @Serializable data class Feedback(val source: String, val what: String, val day: Long, val revised: Boolean = false)

    @Serializable data class Metric(val name: String, val top: String, val per: String, val goal: Int = 0)

    @Serializable data class Again(val title: String, val day: Long, val before: String, val now: String)

    @Serializable data class Show(val title: String, val words: String, val picks: List<String>)

    @Serializable data class Outside(val topic: String, val what: String, val file: String, val witness: String, val day: Long)

    @Serializable
    data class Book(
        val asks: List<Ask> = emptyList(),
        val feedback: List<Feedback> = emptyList(),
        val metrics: List<Metric> = emptyList(),
        val again: List<Again> = emptyList(),
        val shows: List<Show> = emptyList(),
        val outside: List<Outside> = emptyList(),
        /** Planned practice days in a week for each skill. */
        val plan: Map<String, Int> = emptyMap(),
        /** Seconds in question tools for each day. */
        val asking: Map<String, Int> = emptyMap(),
    )

    val shelf = Shelf("proof", Book.serializer()) { Book() }

    @Synchronized
    fun asked(sec: Int) {
        if (sec !in 3..7200) return
        val b = shelf.load()
        val d = Time.today()
        shelf.save(b.copy(asking = (b.asking + (d to (b.asking[d] ?: 0) + sec)).toSortedMap().entries.toList().takeLast(200).associate { it.toPair() }))
    }

    /** An attempt is familiar when the same skill already had an attempt in the same situation. */
    fun familiar(all: List<Entry>): Pair<List<Entry>, List<Entry>> {
        val seen = mutableSetOf<Pair<String, String>>()
        return all.sortedBy { it.date }.filter { it.context.isNotBlank() }.partition { !seen.add(it.topic to it.context.trim().lowercase()) }
    }

    fun share(l: List<Entry>) = if (l.isEmpty()) null else l.count { it.solo } * 100 / l.size

    /** The first practical problem without help. */
    fun firstPractical(all: List<Entry>) = all.filter { it.mode == "Practical" && it.solo }.minByOrNull { it.date }

    /** The longest break after which the skill still worked, and the shortest break after which it did not. */
    fun lasts(all: List<Entry>): Pair<Int?, Int?> {
        val pairs = all.sortedBy { it.date }.zipWithNext().filter { it.first.solo }
        fun days(p: Pair<Entry, Entry>) = (p.second.date.toEpochDay() - p.first.date.toEpochDay()).toInt()
        return pairs.filter { it.second.solo }.maxOfOrNull(::days) to pairs.filter { !it.second.solo }.minOfOrNull(::days)
    }

    /** Which method came in the 14 days before a first success without help, for each skill one time. */
    fun methods(all: List<Entry>): List<Pair<String, Int>> =
        all.groupBy { it.topic }.values.mapNotNull { l -> val win = l.filter { it.solo }.minByOrNull { it.date } ?: return@mapNotNull null; l.filter { it != win && it.method.isNotBlank() && it.date <= win.date && it.date >= win.date.minusDays(14) }.maxByOrNull { it.date }?.method?.trim()?.lowercase() }
            .groupingBy { it }.eachCount().toList().sortedByDescending { it.second }

    enum class Strength(val label: String) { None("No unaided success yet"), One("One exercise only"), Same("Several successes with the same exercise"), Narrow("Different exercises in one situation"), Good("Different exercises in different situations") }

    fun strength(l: List<Entry>): Strength {
        val s = l.filter { it.solo }
        return when {
            s.isEmpty() -> Strength.None
            s.size == 1 -> Strength.One
            s.map { it.problem.trim().lowercase() }.distinct().size == 1 -> Strength.Same
            s.map { it.context.trim().lowercase() }.distinct().size < 2 -> Strength.Narrow
            else -> Strength.Good
        }
    }

    /** Weeks with an attempt against weeks that the plan wanted. */
    fun practised(l: List<Entry>, perWeek: Int, today: LocalDate, weeks: Int = 4): Pair<Int, Int> = l.filter { it.date > today.minusDays(weeks * 7L) }.map { it.date }.distinct().size to perWeek * weeks

    fun verdict(done: Int, planned: Int, right: Int?): String = when {
        planned == 0 -> "Set the number of practice days to compare."
        done == 0 -> "No practice in four weeks. This says nothing about the difficulty."
        done * 2 < planned -> "There was little practice. Practise more before you judge this skill."
        (right ?: 0) < 50 -> "You practised as planned and it is still hard. Change the method or ask for help."
        else -> "You practised, and it works."
    }

    /** Quarter of the year: "2026 · 4". */
    fun term(d: LocalDate) = "${d.year} · ${(d.monthValue + 2) / 3}"

    fun mix(all: List<Entry>) = all.groupBy { term(it.date) }.toSortedMap().mapValues { (_, l) -> listOf("Solo", "Partner", "Practical").map { m -> l.count { it.mode == m } * 100 / l.size } }

    val COUNTS = mapOf<String, (DayStat) -> Int>("Lessons" to { it.lessons }, "Reviews" to { it.reviews }, "Right reviews" to { it.reviewsRight }, "Focus minutes" to { it.focusMin }, "Minutes in distracting apps" to { it.distractSec / 60 }, "Lesson minutes" to { it.watchSec / 60 }, "Urges resisted" to { it.backOuts })
    val PER = listOf("Total", "Per active day", "Per 100 reviews", "Per focus hour")

    fun value(m: Metric, days: List<DayStat>): Double? {
        val top = days.sumOf(COUNTS.getValue(m.top)).toDouble()
        val low = when (m.per) { "Per active day" -> days.count { it.lessons > 0 || it.reviews > 0 || it.focusMin > 0 }.toDouble(); "Per 100 reviews" -> days.sumOf { it.reviews } / 100.0; "Per focus hour" -> days.sumOf { it.focusMin } / 60.0; else -> 1.0 }
        return if (low == 0.0) null else top / low
    }

    /** Share of questions with a good answer, and the usual number of days. */
    fun answers(l: List<Ask>): Pair<Int, Long?>? = if (l.isEmpty()) null else l.count { it.state == 2 } * 100 / l.size to l.filter { it.state == 2 }.map { it.done - it.day }.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }

    fun sources(l: List<Feedback>) = l.groupBy { it.source.trim() }.map { (s, f) -> Triple(s, f.count { it.revised }, f.size) }.sortedByDescending { it.second * 100 / it.third }
}
