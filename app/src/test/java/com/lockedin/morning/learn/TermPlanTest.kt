package com.lockedin.morning.learn

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class TermPlanTest {
    private val day = LocalDate.of(2026, 12, 25)
    private val row = TermPlan.Unit("a", "Physics", "Forces", day, weight = 30, score = 50)

    @Test
    fun weighting() {
        val b = row.copy(id = "b", weight = 60, score = 25)
        assertEquals(mapOf("a" to 10, "b" to 30), TermPlan.allocate(listOf(row, b), 40))
        assertEquals(39, TermPlan.allocate(listOf(row, b), 39).values.sum())
        assertTrue(TermPlan.allocate(listOf(row.copy(score = 100)), 45).isEmpty())
    }

    @Test
    fun alternatives() {
        val a = row.copy(requirement = "Essay", status = "External")
        val b = a.copy(id = "b", status = "Planned")
        val c = b.copy(id = "c", course = "Chemistry")
        assertEquals(listOf(c), TermPlan.needed(listOf(a, b, c)))
        assertEquals(listOf(c), TermPlan.catchUp(listOf(a, b, c), day.plusDays(1)))
    }

    @Test
    fun campusAndHours() {
        val a =
            row.copy(place = "Lab", resources = "Ruler", closes = LocalTime.of(9, 15), travel = 30)
        val b = a.copy(id = "b", place = "School")
        assertTrue(a.unavailable)
        assertFalse(a.copy(remote = true).unavailable)
        assertEquals(8, a.depart.hour)
        assertEquals(1, TermPlan.carry(listOf(a, b)).size)
        assertTrue(TermPlan.carry(listOf(a, b.copy(remote = true))).isEmpty())
        assertEquals(a, TermPlan.parse(a.id, a.json()))
    }

    @Test
    fun dependencies() {
        val exam = row.copy(id = "c", kind = "Oral", date = day.plusDays(2))
        val earlier = exam.copy(id = "b", date = day.plusDays(1))
        assertEquals(earlier, TermPlan.firstAffected(listOf(exam, earlier), row))
        assertTrue(TermPlan.overlap(listOf(exam, earlier)).isEmpty())
        assertEquals(1, TermPlan.overlap(listOf(exam, earlier.copy(course = "Sport"))).size)
    }
}
