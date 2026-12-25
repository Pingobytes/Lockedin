package com.lockedin.morning.learn

import com.lockedin.morning.data.Habit
import com.lockedin.morning.data.HabitMark
import com.lockedin.morning.learn.HabitPattern.Day
import com.lockedin.morning.learn.HabitPattern.Effort
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class HabitPatternTest {
    private val today = LocalDate.of(2026, 1, 5)
    private val a = Habit(id = 3, name = "Water", createdDay = "2025-10-01")
    private val b = a.copy(id = 5, name = "Read")

    private fun marks(id: Long, days: IntRange) =
        days.map { HabitMark(today.minusDays(it.toLong()).toString(), id, true) }

    @Test
    fun sharedCueCountsDistinctDaysOnly() {
        val left = marks(3, 0..4)
        val right = marks(5, 1..4)
        val pair =
            HabitPattern.pairing(
                listOf(a, b),
                left + right + right + marks(3, 30..32) + marks(5, -4..-1),
                today,
            )!!
        assertEquals(4, pair.both)
        assertEquals(5, pair.either)
        assertNull(
            HabitPattern.pairing(
                listOf(a, b),
                left + right.dropLast(1) + right.last().copy(done = false),
                today,
            )
        )
        assertNull(HabitPattern.pairing(listOf(a, b), marks(3, 0..9) + right, today))
    }

    @Test
    fun noSuggestionForRetiredOrAlreadyPaired() {
        val data = marks(3, 0..9) + marks(5, 0..9)
        assertNull(HabitPattern.pairing(listOf(a, b.copy(archived = true)), data, today))
        assertNull(
            HabitPattern.pairing(listOf(a.copy(cue = "walk"), b.copy(cue = "Walk")), data, today)
        )
    }

    @Test
    fun completedWeeksIgnoreTodayAndRest() {
        val weeks =
            (1L..28L).map { Day(today.minusDays(it), if (it % 2L == 0L) "Small" else "Missed") }
        assertEquals(
            listOf(3, 4, 3, 4),
            HabitPattern.weeks(weeks + weeks + Day(today, "Usual"), today),
        )
        assertNull(HabitPattern.weeks(weeks.drop(7) + Day(today.minusDays(1), "Rest"), today))
        assertEquals(
            0,
            HabitPattern.weeks(weeks.drop(7) + Day(today.minusDays(1), "Skipped"), today)!!.first(),
        )
    }

    @Test
    fun countedTimeSurvivesSeveralShortEfforts() {
        val e = Effort(0, 1000).stop(31000, 3)
        assertEquals(30, e.saved)
        assertEquals(30, e.stop(61000, 3).saved)
        val again = e.copy(started = 80000)
        assertEquals(again, again.add(1, 3))
        assertEquals(30, again.seconds(100, 3))
        assertEquals(110, again.stop(160000, 3).saved)
        assertEquals(180, again.stop(900000, 3).saved)
        assertEquals(180, e.add(3, 3).saved)
        assertEquals(e, e.stop(0, 0))
    }

    @Test
    fun advancementRequiresExplicitConsentAndGoal() {
        assertEquals(5, HabitPattern.advance(5, 8, 299, true))
        assertEquals(5, HabitPattern.advance(5, 8, 300, false))
        assertEquals(6, HabitPattern.advance(5, 8, 300, true))
        assertEquals(5, HabitPattern.advance(5, 5, 300, true))
        assertEquals(0, HabitPattern.advance(0, 8, 300, true))
    }

    @Test
    fun wakeAnchorHandlesMidnight() {
        assertEquals(LocalTime.of(7, 45) to false, HabitPattern.afterWake(420, 45))
        assertEquals(LocalTime.of(0, 10) to true, HabitPattern.afterWake(1430, 20))
        assertNull(HabitPattern.afterWake(-1, 30))
    }

    @Test
    fun loadNeedsRatingsInBothGroups() {
        val days =
            (1L..6L).map {
                Day(
                    today.minusDays(it),
                    "Usual",
                    if (it <= 3) "0–2" else "3+",
                    if (it == 4L) "Hard" else "Easy",
                )
            }
        assertNull(HabitPattern.workload(days.drop(1) + days.first().copy(status = "Rest")))
        val (light, busy) = HabitPattern.workload(days)!!
        assertTrue(light.higher(busy))
        assertEquals("2 of 3", busy.toString())
    }

    @Test
    fun displacedAndPrecedingAreSelfReported() {
        val days =
            (1L..3L).map {
                Day(
                    today.minusDays(it),
                    "Skipped",
                    cause = "Walk",
                    slot = "Morning",
                    chain = "work > TV",
                )
            }
        assertEquals("walk · Morning", HabitPattern.displaced(days)!!.key)
        assertEquals("work → tv", HabitPattern.preceding(days)!!.key)
        assertNull(HabitPattern.displaced(days.drop(1) + days.first().copy(slot = "Evening")))
        assertNull(HabitPattern.preceding(days.drop(1) + days.first().copy(chain = "TV")))
        assertTrue(HabitPattern.reflect(days))
        assertFalse(HabitPattern.reflect(days.drop(1) + days.first().copy(status = "Missed")))
    }

    @Test
    fun independentStartsExcludeMissesAndUncheckedDismissals() {
        val first = Day(today, "Small", dismissed = true, voluntary = true)
        val days =
            listOf(
                first,
                first.copy(status = "Missed"),
                first.copy(dismissed = false),
                first.copy(voluntary = false),
            )
        assertEquals("1 of 3", HabitPattern.dismissals(days).toString())
    }

    @Test
    fun limitedOrderKeepsNewStepsAndRemovesObsoleteOnes() {
        val normal = listOf("Warm up", "Row", "Stretch")
        val kit = listOf("Row", "Swim", "Row", "Warm up")
        assertEquals(listOf("Row", "Warm up", "Stretch"), HabitPattern.limitedOrder(normal, kit))
        assertEquals(normal, HabitPattern.limitedOrder(normal, emptyList()))
    }
}
