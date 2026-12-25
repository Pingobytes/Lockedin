package com.lockedin.morning.guard

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class LessonReturnTest {
    @Test
    fun independentReturns() {
        val today = LocalDate.of(2026, 12, 25)
        val first = LessonReturn.set("invalid", "toon-a+b", today.plusDays(3))
        val both = LessonReturn.set(first, "other", today.plusDays(4))
        val updated = LessonReturn.set(both, "toon-a+b", today.plusDays(1))
        assertEquals(2, LessonReturn.read(updated).size)
        assertEquals(today.plusDays(1), LessonReturn.read(updated)["toon-a+b"])
        assertEquals(
            mapOf("other" to today.plusDays(4)),
            LessonReturn.read(LessonReturn.remove(updated, "toon-a+b")),
        )
    }

    @Test
    fun updatingAnOldEntryProtectsItWhenHistoryIsFull() {
        val date = LocalDate.of(2026, 12, 25)
        val full = (1..250).joinToString("\n") { "id$it=$date" }
        val updated = LessonReturn.set(full, "id1", date.plusDays(1))
        val current = LessonReturn.read(LessonReturn.set(updated, "new", date))
        assertEquals(250, current.size)
        assertEquals(date.plusDays(1), current["id1"])
        assertFalse("id2" in current)
    }
}
