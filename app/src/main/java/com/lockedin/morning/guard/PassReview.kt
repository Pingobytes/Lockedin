package com.lockedin.morning.guard

import com.lockedin.morning.guard.PassPlan.Label
import com.lockedin.morning.guard.PassPlan.Record
import com.lockedin.morning.guard.PassPlan.Report
import com.lockedin.morning.guard.PassPlan.Review
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** No report can speak for visits made outside a recorded pass. */
internal class PassReview(report: Report, today: LocalDate, private val zone: ZoneId) {
    private fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone)

    data class Day(
        val date: LocalDate,
        val rows: List<Record>,
        val review: Review,
        val incomplete: Boolean,
    ) {
        val total = rows.sumOf { it.used }
        val necessary = rows.filter { it.label == Label.NEED }.sumOf { it.used }
        val unlabelled = rows.count { it.label == Label.NONE }
        val choice =
            rows.filter { it.label == Label.CHOICE || it.label == Label.HABIT }.sumOf { it.used }
        val known = !incomplete && (rows.isNotEmpty() || review.zero)
        val eligible = known && review.event.isBlank()
        val canCompare = known && unlabelled == 0

        // Four successive visits with three app changes, all within ten minutes.
        fun firstSwitch(): Long? {
            val ordered = rows.filter { it.used > 0 }.sortedBy { it.start }
            val cluster =
                ordered.windowed(4).firstOrNull {
                    it.last().start - it.first().start <= 600000 &&
                        it.zipWithNext().all { (a, b) -> a.key != b.key }
                }
            return cluster?.get(1)?.start
        }
    }

    private val byDay = report.history.groupBy { at(it.start).toLocalDate() }
    private val cutoff =
        (report.trimmed ?: report.history.takeIf { it.size == 60 }?.minOfOrNull { it.start })?.let {
            at(it).toLocalDate()
        }
    val days =
        (1L..7L).map { ago ->
            val d = today.minusDays(ago)
            Day(
                d,
                byDay[d].orEmpty(),
                report.reviews[d.toString()] ?: Review(),
                cutoff != null && d <= cutoff,
            )
        }
    val baseline = days.filter { it.eligible }
    val average = if (baseline.size < 3) null else baseline.sumOf { it.total } / baseline.size
    val switches =
        baseline
            .mapNotNull { it.firstSwitch() }
            .map { at(it).toLocalTime().toSecondOfDay() / 60 }
            .sorted()
    val typicalMinute =
        if (switches.size < 3) null
        else (switches[(switches.lastIndex) / 2] + switches[switches.size / 2]) / 2
    val shortHabits =
        report.history
            .filter { it.label == Label.HABIT && it.used in 1..10 }
            .groupingBy { it.key }
            .eachCount()
            .filterValues { it >= 3 }
}
