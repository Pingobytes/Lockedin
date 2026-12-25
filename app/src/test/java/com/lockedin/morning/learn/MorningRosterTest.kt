package com.lockedin.morning.learn

import com.lockedin.morning.learn.MorningRoster.Busy
import com.lockedin.morning.learn.MorningRoster.Plan
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class MorningRosterTest {
    private val day = LocalDate.of(2026, 12, 31)
    private val p = Plan(day.toString(), "AAAAA--BBBBB--")

    @Test
    fun independentPinsAndTasks() {
        val next = day.plusDays(1)
        val both = p.remind(day, "Today").remind(next, "Tomorrow").pin(day, "A").pin(next, "B")
        val decoded = MorningRoster.parse(MorningRoster.encode(both))
        assertEquals("Today", decoded.note(day))
        assertEquals("Tomorrow", decoded.note(next))
        assertEquals("A", decoded.pin(next, "").pinned(day))
        assertEquals("B", decoded.pin(day, "").pinned(next))
    }

    @Test
    fun mergesCalendarOverlaps() {
        val plan =
            p.copy(
                busy =
                    listOf(
                        Busy(day.toString(), 435, 470),
                        Busy(day.toString(), 420, 445),
                        Busy(day.toString(), 480, 550),
                    )
            )
        assertEquals(470 until 480, plan.nextWindow(day, 400, 550))
        assertNull(plan.nextWindow(day, 481, 550))
        assertNull(plan.nextWindow(day.plusDays(6), 350, 660))
        assertEquals(420 until 510, p.nextWindow(day, 0, 1440))
    }

    @Test
    fun wrapsAfterFourteenDays() {
        assertNull(p.code(day.minusDays(1)))
        assertEquals('A', p.code(day.plusDays(14)))
        assertEquals('B', p.code(day.plusDays(7)))
        assertFalse(p.allows(day.plusDays(5), 450))
        assertTrue(p.allows(day, 420))
        assertFalse(p.allows(day, 510))
        assertEquals(p, MorningRoster.parse(MorningRoster.encode(p)))
    }

    @Test
    fun dateAndIntervalSpecific() {
        val filtered = p.copy(busy = listOf(Busy(day.toString(), 440, 470)))
        assertTrue(filtered.allows(day, 439))
        assertFalse(filtered.allows(day, 440))
        assertTrue(filtered.allows(day, 470))
        assertTrue(filtered.allows(day.plusDays(1), 440))
        val zone = ZoneId.of("Australia/Brisbane")
        assertEquals(
            day.atTime(7, 20).atZone(zone).toInstant().toEpochMilli(),
            filtered.deadline(day, 430, zone),
        )
        assertEquals(
            day.atTime(8, 30).atZone(zone).toInstant().toEpochMilli(),
            filtered.deadline(day, 480, zone),
        )
    }

    @Test
    fun invalidInputCannotStartALock() {
        assertFalse(MorningRoster.parse("broken").allows(day, 420))
        assertFalse(p.copy(cycle = "X").allows(day, 420))
        assertTrue(Plan().allows(day, 420))
    }

    @Test
    fun firstTaskAndLunch() {
        val withTask = p.remind(day, "Bring notes")
        assertFalse(withTask.allows(day, 450))
        assertTrue(withTask.copy(handled = day.toString(), lunch = day.toString()).allows(day, 450))
        assertTrue(withTask.allows(day.plusDays(1), 450))
    }

    @Test
    fun tomorrowSelectionRespectsTimeAndRecovery() {
        val pin = p.pin(day, "toon-motion")
        assertTrue(pin.selected(day, emptySet(), 10000, 10000))
        assertFalse(pin.selected(day, setOf("toon-motion"), 10000, 1))
        assertFalse(pin.selected(day, emptySet(), 9000, 10000))
        assertFalse(pin.selected(day.plusDays(1), emptySet(), 10000, 100))
    }
}
