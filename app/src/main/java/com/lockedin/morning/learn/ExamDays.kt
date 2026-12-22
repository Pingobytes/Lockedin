package com.lockedin.morning.learn

import java.time.LocalDate

/** Puts the work for each exam into the free hours of the days before it. The work is divided, so no day gets all of it. */
object ExamDays {
    /** [busy]: appointments and classes, in minutes of the day. */
    data class Day(val day: LocalDate, val busy: List<Pair<Int, Int>>)
    /** [each]: minutes for one chapter. */
    data class Job(val key: String, val name: String, val exam: LocalDate, val chapters: List<String>, val each: Int)
    data class Block(val day: LocalDate, val start: Int, val min: Int, val key: String, val name: String, val what: String) { val end get() = start + min }
    data class Out(val blocks: List<Block>, /** Free minutes of each day. */ val free: Map<LocalDate, Int>, /** Minutes that do not fit before the exam. */ val short: Map<String, Int>)

    private const val REVIEW = 30
    private const val LAST = 2L
    /** With no chapters, there is a review on each of the last days. */
    private const val SOON = 14L

    fun free(busy: List<Pair<Int, Int>>, from: Int, to: Int): Int = Timetable.free(from, to, busy).sumOf { it.second - it.first }

    /** [now]: minutes of today that are gone. */
    fun plan(days: List<Day>, jobs: List<Job>, from: Int, to: Int, most: Int, today: LocalDate, now: Int): Out {
        val left = jobs.associate { it.key to it.chapters.size * it.each }.toMutableMap()
        val done = mutableMapOf<String, Int>()
        val blocks = mutableListOf<Block>()
        fun start(d: Day) = if (d.day == today) maxOf(from, (now + 4) / 5 * 5) else from
        val free = days.associate { it.day to free(it.busy, start(it), to) }
        fun open(d: LocalDate) = minOf(free[d] ?: 0, most) >= 15
        for (d in days) {
            if (!open(d.day)) continue
            val needs = mutableListOf<Timetable.Need>()
            for (j in jobs.filter { it.exam > d.day }.sortedBy { it.exam }) {
                val rest = left.getValue(j.key)
                val learn = days.filter { it.day >= d.day && it.day < j.exam && open(it.day) }
                val early = learn.filter { it.day < j.exam.minusDays(LAST) }
                val min = when {
                    rest > 0 -> { val n = (if (early.isNotEmpty()) early else learn).size; if (early.isNotEmpty() && d.day !in early.map { it.day }) rest else ((rest + n - 1) / n).let { (it + 14) / 15 * 15 }.coerceIn(minOf(30, rest), rest) }
                    j.exam <= d.day.plusDays(if (j.chapters.isEmpty()) SOON else LAST) -> REVIEW
                    else -> 0
                }
                if (min > 0) needs.add(Timetable.Need(j.key, j.name, min, ""))
            }
            for (b in Timetable.fit(needs, start(d), to, d.busy, most).blocks) {
                val j = jobs.first { it.key == b.need.key }
                val rest = left.getValue(j.key)
                val at = done.getOrDefault(j.key, 0)
                val what = if (rest > 0) j.chapters.getOrNull(at / j.each) ?: j.chapters.last() else "Review"
                blocks.add(Block(d.day, b.start, b.min, j.key, j.name, what))
                if (rest > 0) { left[j.key] = (rest - b.min).coerceAtLeast(0); done[j.key] = at + b.min }
            }
        }
        return Out(blocks.sortedWith(compareBy({ it.day }, { it.start })), free, left.filterValues { it >= 15 })
    }

    fun job(e: Exams.Exam, each: Int) = Job(e.key, e.title, e.day, e.open.map { it.name }, each)
}
