package com.lockedin.morning.learn

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PracticeDeskTest {
    @Test
    fun privateAvailability() {
        val a =
            PracticeDesk.Turn(
                teach = "Algebra",
                need = "Physics",
                free = "Fri 1pm\nSat 10am",
                notes = "Force",
            )
        val b =
            PracticeDesk.Turn(
                teach = "physics",
                need = "Algebra",
                free = "Sat 10am\nMon 10am",
                notes = "Mass",
            )
        val m = PracticeDesk.pair(a, b, "mass\nforce\nenergy")
        assertEquals(listOf("Sat 10am"), m.slots)
        assertEquals(listOf("Algebra"), m.fromA)
        assertEquals(listOf("physics"), m.fromB)
        assertEquals(listOf("energy"), m.gaps)
    }

    @Test
    fun markBudget() {
        val exam = PracticeDesk.paper("One | 3 | Short | Answer\nTwo | 2 | Long")
        assertEquals(listOf(540, 900), PracticeDesk.schedule(exam, 1200, 300))
        assertEquals(2..4, PracticeDesk.range(exam, listOf(2, null)))
        assertEquals(5..5, PracticeDesk.range(exam, listOf(3, 2)))
        assertEquals(0..5, PracticeDesk.range(exam, emptyList()))
    }

    @Test
    fun restDoesNotCountAsAttempt() {
        val day = LocalDate.of(2026, 12, 25)
        val records =
            listOf(
                PracticeDesk.Opportunity(day, "Rest", false, 0),
                PracticeDesk.Opportunity(day.minusDays(1), "Usual", true, 5),
                PracticeDesk.Opportunity(day.minusDays(2), "Small", false, 1),
                PracticeDesk.Opportunity(day.minusDays(3), "Missed", false, 0),
            )
        assertTrue(PracticeDesk.summary(records).startsWith("2 of 3"))
        assertEquals(50, PracticeDesk.independence(records))
        assertNull(PracticeDesk.independence(records.take(1)))
    }
}
