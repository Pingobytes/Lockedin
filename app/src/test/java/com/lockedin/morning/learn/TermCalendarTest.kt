package com.lockedin.morning.learn

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class TermCalendarTest {
    private val day = LocalDate.of(2026, 1, 1)
    private val zone = ZoneId.of("Australia/Brisbane")
    private val event =
        TermPlan.Unit(
            "term.event.a",
            "Science",
            "Sky",
            day,
            minutes = 60,
            start = LocalTime.of(12, 0),
            travel = 30,
        )

    @Test
    fun deadlines() {
        assertEquals(
            day.atTime(10, 30),
            TermCalendar.slot(day.atTime(7, 0), day.atTime(13, 30), 60, listOf(event)),
        )
        assertNull(TermCalendar.slot(day.atTime(11, 0), day.atTime(13, 30), 60, listOf(event)))
        assertEquals(
            day.atTime(13, 0),
            TermCalendar.slot(day.atTime(7, 0), day.atTime(14, 0), 60, listOf(event)),
        )
        assertNull(
            TermCalendar.slot(
                day.atTime(7, 0),
                day.atTime(14, 0),
                30,
                listOf(event),
                day.atTime(12, 0) to day.atTime(13, 0),
            )
        )
        val booked = TermCalendar.reserve(event, day.atTime(8, 0), 90)
        assertEquals("term.event.prep.a", booked.id)
    }

    @Test
    fun import() {
        val holidays =
            """BEGIN:VEVENT
UID:1
DTSTART;VALUE=DATE:20260101
SUMMARY:New
 Year
END:VEVENT
"""
        val regular =
            """BEGIN:VEVENT
UID:2
DTSTART:20260101T230000Z
DTEND:20260102T001500Z
SUMMARY:Lab
END:VEVENT
"""
        val r =
            TermCalendar.parse(
                holidays +
                    holidays +
                    regular +
                    regular.replace("UID:2", "UID:3\nRRULE:FREQ=WEEKLY"),
                zone,
            )
        assertEquals(2, r.skipped)
        assertEquals("NewYear", r.events.first().topic)
        assertEquals("Holiday", r.events.first().kind)
        assertEquals(day.plusDays(1), r.events.last().date)
        assertEquals(75, r.events.last().minutes)
        assertNull(TermCalendar.slot(day.atStartOfDay(), day.atTime(17, 0), 15, r.events))
    }
}
