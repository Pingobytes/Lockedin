package com.lockedin.morning.learn

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ReasoningTest {
    @Test
    fun missingAndExtraSteps() {
        val expected = listOf("a", "b", "c")
        assertNull(Reasoning.firstError(expected, expected))
        assertEquals(1, Reasoning.firstError(expected, listOf(" a ", "x", "x")))
        assertEquals(2, Reasoning.firstError(expected, expected.take(2)))
        assertEquals(3, Reasoning.firstError(expected, expected + "d"))
    }

    @Test
    fun units() {
        assertEquals(2, Reasoning.unitMismatch("1 m\n100 cm\n100 cm²"))
        assertNull(Reasoning.unitMismatch("10 m/s\n36 km/h"))
        assertEquals(0, Reasoning.unitMismatch("100 mystery"))
    }

    @Test
    fun followup() {
        val day = LocalDate.of(2026, 5, 22)
        val r =
            Reasoning.Record(day, "Find speed", "15", "inverse", "Input", "Calculate", "Multiply")
        assertFalse(r.due(day.plusWeeks(2)))
        val done = r.copy(why = "Wrong direction")
        assertFalse(done.due(day.plusDays(6)))
        assertTrue(done.due(day.plusDays(7)))
        assertFalse(done.copy(outcome = "Applied").due(day.plusDays(8)))
        assertEquals(1, Reasoning.patterns(listOf(r, done.copy(rule = "INVERSE"))).size)
        assertFalse(done.mentor().contains(done.why))
    }

    @Test
    fun evidence() {
        assertEquals(1, Reasoning.conflicts(listOf("x|Up|A", "X|Down|B", "z|Up|B")).size)
        assertEquals(emptyList<String>(), Reasoning.conflicts(listOf("x|Up|A", "x|Up|B")))
        assertEquals(
            listOf(1815 to "B"),
            Reasoning.chronology(1850, 1800, listOf(1799 to "A", 1815 to "B")),
        )
    }
}
