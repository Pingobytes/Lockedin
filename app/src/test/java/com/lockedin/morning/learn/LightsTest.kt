package com.lockedin.morning.learn

import com.lockedin.morning.learn.Lights.Light
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LightsTest {
    private fun d(day: Int) = LocalDate.of(2026, 12, day)

    @Test fun oneTapCycles() {
        var j = ""
        val seen = (1..4).map { j = Lights.cycle(j, "bio", "Cells"); Lights.of(j, "bio")["Cells"] ?: Light.None }
        assertEquals(listOf(Light.Red, Light.Amber, Light.Green, Light.None), seen)
        assertTrue(Lights.of(Lights.cycle("", "bio", "Cells"), "chem").isEmpty())
        assertTrue(Lights.of("not json", "bio").isEmpty())
    }

    @Test fun redThenAmberThenNoneThenGreen() {
        val c = listOf("g", "n", "a", "r")
        val l = mapOf("g" to Light.Green, "a" to Light.Amber, "r" to Light.Red)
        assertEquals("r", Lights.pick(c, l, emptyMap()))
        assertEquals("a", Lights.pick(c - "r", l, emptyMap()))
        assertEquals("n", Lights.pick(c - "r" - "a", l, emptyMap()))
        assertNull(Lights.pick(emptyList(), l, emptyMap()))
    }

    @Test fun thenTheOneNotStudiedForLongest() {
        val l = mapOf("a" to Light.Red, "b" to Light.Red, "c" to Light.Red)
        assertEquals("b", Lights.pick(listOf("a", "b", "c"), l, mapOf("a" to d(10), "b" to d(2), "c" to d(5))))
        assertEquals("c", Lights.pick(listOf("a", "b", "c"), l, mapOf("a" to d(10), "b" to d(2))))
    }

    @Test fun lastStudiedTakesTheNewestRecord() {
        val e = Exams.Exam("x", "Bio", "2027-01-20", listOf(Exams.Chapter("A", "2026-12-01"), Exams.Chapter("B"), Exams.Chapter("C")), "2026-12-01")
        val last = Lights.lastStudied(e, mapOf("A" to listOf(d(4))), listOf(e.label("B") to "2026-12-07", e.label("A") to "2026-12-02"))
        assertEquals(mapOf("A" to d(4), "B" to d(7)), last)
    }
}
