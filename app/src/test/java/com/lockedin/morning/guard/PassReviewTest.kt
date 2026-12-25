package com.lockedin.morning.guard

import com.lockedin.morning.guard.PassPlan.Label
import com.lockedin.morning.guard.PassPlan.Record
import com.lockedin.morning.guard.PassPlan.Report
import com.lockedin.morning.guard.PassPlan.Review
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class PassReviewTest {
    private val zone = ZoneId.of("Australia/Brisbane")
    private val today = LocalDate.of(2026, 1, 2)
    private val yesterday = today.minusDays(1)

    private fun record(
        day: Long,
        minute: Int,
        key: String = "app",
        used: Int = 10,
        label: Label = Label.NONE,
    ): Record {
        val start =
            today
                .minusDays(day)
                .atStartOfDay(zone)
                .plusMinutes(minute.toLong())
                .toInstant()
                .toEpochMilli()
        return Record(key, "task", start, 60, used, "Finished", label = label)
    }

    private fun week(r: Report) = PassReview(r, today, zone)

    @Test
    fun requiresUserLabelsBeforeRevealingDifference() {
        val first = record(1, 0)
        val second = record(1, 1439, used = 30)
        val r = Report().add(first).add(second).add(record(0, 0))
        assertFalse(week(r).days.first().canCompare)
        val data = r.label(first, Label.NEED).label(second, Label.HABIT)
        val day = week(data).days.first()
        assertTrue(day.canCompare)
        assertEquals(10, day.necessary)
        assertEquals(30, day.choice)
        assertEquals(40, day.total)
        assertEquals(data, data.label(first, Label.CHOICE))
    }

    @Test
    fun missingAndConfirmedZeroDiffer() {
        val r = Report().add(record(1, 1)).add(record(3, 3))
        assertNull(week(r).average)
        val zero = r.review(today.minusDays(2), Review(zero = true))
        assertEquals(6, week(zero).average)
        assertEquals(3, week(zero).baseline.size)
        assertEquals(10, week(zero.add(record(2, 2))).average)
        assertNull(week(zero.review(yesterday, Review(event = "match"))).average)
    }

    @Test
    fun rollingHistoryDoesNotBecomeZero() {
        var r = Report().add(record(1, 0))
        repeat(60) { r = r.add(record(0, it)) }
        val day = week(r.review(yesterday, Review(zero = true))).days.first()
        assertTrue(day.incomplete)
        assertFalse(day.known)
        assertFalse(day.eligible)
    }

    @Test
    fun storedEstimateAndNotesStayBounded() {
        var r = Report()
        repeat(20) { r = r.review(today.minusDays(it.toLong()), Review(36, "a".repeat(150))) }
        assertEquals(14, r.reviews.size)
        assertEquals(100, r.reviews.getValue(yesterday.toString()).event.length)
        assertEquals(r, PassPlan.report(PassPlan.encode(r)))
        assertEquals(Report(), PassPlan.report("""{"history":[],"reopens":{}}"""))
    }

    @Test
    fun repeatedSwitchesUseLocalFirstChange() {
        val data =
            listOf(530, 490, 510).flatMapIndexed { i, time ->
                listOf("a", "b", "a", "c").mapIndexed { n, app -> record(i + 1L, time + n, app) }
            }
        assertEquals(511, week(Report(history = data.reversed())).typicalMinute)
        assertNull(week(Report(history = data.drop(1))).typicalMinute)
        assertNull(week(Report(history = data.map { it.copy(key = "a") })).typicalMinute)
        assertNull(
            week(
                    Report(
                        history =
                            data.map {
                                if (it.key == "c") it.copy(start = it.start + 600000) else it
                            }
                    )
                )
                .typicalMinute
        )
    }

    @Test
    fun habitNeedsThreePositiveBriefVisits() {
        val rows =
            listOf(0, 8, 10, 11).mapIndexed { i, t -> record(1, i, used = t, label = Label.HABIT) }
        assertTrue(week(Report(history = rows)).shortHabits.isEmpty())
        assertEquals(
            3,
            week(Report(history = rows).add(record(1, 7, label = Label.HABIT))).shortHabits["app"],
        )
    }
}
