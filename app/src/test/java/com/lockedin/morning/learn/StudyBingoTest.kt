package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StudyBingoTest {
    private val day = LocalDate.of(2026, 3, 1)
    private fun fresh() = StudyBingo.read("", day)

    @Test fun tasksAreDifferent() {
        assertEquals(45, StudyBingo.TASKS.size)
        assertEquals(45, StudyBingo.TASKS.distinct().size)
    }

    @Test fun cardIsFixedForTheDayWithAFreeMiddle() {
        assertEquals(StudyBingo.deal(day), StudyBingo.deal(day))
        assertNotEquals(StudyBingo.deal(day), StudyBingo.deal(day.plusDays(1)))
        val c = fresh()
        assertEquals(9, c.cells.distinct().size)
        assertEquals(-1, c.cells[4])
        assertTrue(c.stamped(4))
        assertEquals("Start", c.task(4))
    }

    @Test fun findsLinesAndFullCard() {
        var c = StudyBingo.toggle(fresh(), 3)
        assertEquals(0, c.lines.size)
        c = StudyBingo.toggle(c, 5)
        assertEquals(1, c.lines.size)
        for (i in listOf(0, 1, 2, 6, 7, 8)) c = StudyBingo.toggle(c, i)
        assertTrue(c.full)
        assertEquals(8, c.lines.size)
        assertEquals(8, c.history[day.toString()])
        assertEquals(c, StudyBingo.toggle(c, 4))
    }

    @Test fun swapsTwoTimesAndNotAStampedSquare() {
        val c = fresh()
        val stamped = StudyBingo.toggle(c, 0)
        assertEquals(stamped, StudyBingo.swap(stamped, 0))
        val one = StudyBingo.swap(c, 0)
        assertNotEquals(c.cells[0], one.cells[0])
        assertEquals(9, one.cells.distinct().size)
        val two = StudyBingo.swap(one, 1)
        assertEquals(2, two.swaps)
        assertEquals(two, StudyBingo.swap(two, 2))
    }

    @Test fun keepsTheCardTodayAndOnlyTheHistoryTomorrow() {
        val c = StudyBingo.swap(StudyBingo.toggle(StudyBingo.toggle(fresh(), 3), 5), 0)
        val raw = StudyBingo.write(c)
        assertEquals(c, StudyBingo.read(raw, day))
        val next = StudyBingo.read(raw, day.plusDays(1))
        assertEquals(1 shl 4, next.mask)
        assertEquals(0, next.swaps)
        val bars = StudyBingo.last(next, day.plusDays(1))
        assertEquals(14, bars.size)
        assertEquals(1, bars[12])
        assertEquals(0, bars[13])
    }

    @Test fun keepsOnlyFourteenDaysOfHistory() {
        var raw = ""
        for (i in 0..30L) raw = StudyBingo.write(StudyBingo.toggle(StudyBingo.read(raw, day.plusDays(i)), 0))
        assertEquals(14, StudyBingo.read(raw, day.plusDays(30)).history.size)
    }

    @Test fun brokenJsonGivesANewCard() {
        assertEquals(fresh(), StudyBingo.read("{oops", day))
        assertEquals(fresh(), StudyBingo.read("{\"d\":\"$day\",\"c\":[1,2]}", day))
        assertEquals(fresh(), StudyBingo.read("{\"d\":\"$day\",\"c\":[0,1,2,3,4,5,6,7,8],\"m\":511}", day))
    }
}
