package com.lockedin.morning.learn

import com.lockedin.morning.data.Card
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ReviewPlanTest {
    private val day = LocalDate.of(2026, 10, 3)
    private val zone = ZoneId.of("Australia/Sydney")

    private fun card(id: Long, source: String = "A", d: Long = 0) =
        Card(
            id,
            source,
            "basic",
            "Q",
            "A",
            state = Fsrs.REVIEW,
            stability = 10.0,
            due = day.plusDays(d).atStartOfDay(zone).toInstant().toEpochMilli(),
        )

    @Test
    fun datesAndBudget() {
        val cards =
            listOf(
                card(1, d = -5),
                card(2, d = 2),
                card(3, d = 7),
                card(4, d = 14),
                card(5).copy(suspended = true),
                card(6).copy(state = 0),
            )
        val f = ReviewPlan.forecast(cards, day, zone, 1, 3, mapOf(2L to 20))
        assertEquals(2, f.away)
        assertEquals(45, f.seconds.take(7).sum())
        assertEquals(2, f.spareNew)
        assertEquals(3, f.recovery.sum())
        assertTrue(f.recovery.all { it <= 1 })
        assertEquals(1, f.counts[2])
        assertTrue(ReviewPlan.retention(cards, 95) > ReviewPlan.retention(cards, 80))
    }

    @Test
    fun capExpires() {
        assertEquals(5, ReviewPlan.capped(30, 5, day.toString(), day))
        assertEquals(30, ReviewPlan.capped(30, 5, day.toString(), day.plusDays(1)))
        assertEquals(30, ReviewPlan.capped(30, 5, "oops", day))
    }

    @Test
    fun mixing() {
        val cards =
            listOf(
                card(1),
                card(2),
                card(3, "B"),
                card(4, "C").copy(lapses = 3),
                card(5, "D").copy(state = 0),
            )
        fun ids(spread: Boolean, siblings: Boolean, reserve: Int, room: Int = 1) =
            ReviewPlan.pick(cards, 5, room, spread, siblings, setOf("B"), reserve).map { it.id }
        assertEquals(listOf(1L, 3L, 4L, 2L, 5L), ids(true, false, 0))
        assertEquals(listOf(1L, 4L, 5L), ids(true, true, 0))
        assertEquals(listOf(4L, 1L, 2L, 3L), ids(false, false, 1, 0))
    }

    @Test
    fun pace() {
        assertNull(ReviewPlan.updateTime(null, 0))
        assertEquals(20, ReviewPlan.updateTime(20, 301))
        assertEquals(25, ReviewPlan.updateTime(20, 40))
        assertEquals(
            mapOf(4L to 30),
            ReviewPlan.times(mapOf("pace.4" to 30, "x" to 12, "pace.3" to -3)),
        )
    }
}
