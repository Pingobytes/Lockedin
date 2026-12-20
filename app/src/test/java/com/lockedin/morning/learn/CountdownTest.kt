package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CountdownTest {
    private val today = LocalDate.of(2026, 12, 20)
    private fun exam(title: String, date: String) = Exams.Exam(title, title, date, emptyList(), "2026-12-01")

    @Test fun picksTheNextThreeAndSkipsPast() {
        val l = listOf(exam("d", "2027-02-01"), exam("old", "2026-12-19"), exam("a", "2026-12-20"), exam("c", "2027-01-05"), exam("b", "2026-12-28"))
        assertEquals(listOf("a", "b", "c"), Countdown.pick(l, today).map { it.title })
    }

    @Test fun headline() {
        assertEquals("Today", Countdown.headline(0).first)
        assertEquals("1" to "day until", Countdown.headline(1))
        assertEquals("12" to "days until", Countdown.headline(12))
    }

    @Test fun dueOncePerDay() {
        assertTrue(Countdown.due(true, "2026-12-19", "2026-12-20"))
        assertFalse(Countdown.due(true, "2026-12-20", "2026-12-20"))
        assertFalse(Countdown.due(false, "", "2026-12-20"))
    }
}
