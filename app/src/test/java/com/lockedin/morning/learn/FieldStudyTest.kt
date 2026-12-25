package com.lockedin.morning.learn

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class FieldStudyTest {
    @Test
    fun noSensitiveMetadata() {
        val n =
            FieldStudy.note(
                "Plant",
                "Detail",
                "Sighting",
                "Creek",
                LocalDate.now(),
                true,
                false,
                "",
            )
        assertEquals("", n.location)
        assertEquals("", n.date)
        assertTrue(FieldStudy.firstSightings(listOf(n)).isEmpty())
    }

    @Test
    fun samplesAndScale() {
        val sample = FieldStudy.sample(99, 5)
        assertEquals(5, sample.distinct().size)
        assertTrue(sample.all { it in 0..24 })
        assertEquals(8.0, FieldStudy.estimate(2.0, 3.0, 12.0)!!, 0.001)
        assertNull(FieldStudy.estimate(2.0, 0.0, 12.0))
        assertEquals(listOf("B", "C"), FieldStudy.route(10, listOf("A" to 11, "B" to 2, "C" to 7)))
    }

    @Test
    fun vocabulary() {
        val score =
            FieldStudy.unlock(
                listOf("I read", "You read", "I sleep", "He jumps"),
                setOf("i", "you"),
            )
        assertEquals(listOf("read" to 2, "sleep" to 1), score)
    }

    @Test
    fun toyModels() {
        assertEquals(600.0 to 1000.0, FieldStudy.box(10.0, 10.0, 10.0))
        assertNull(FieldStudy.tower(listOf(.1, .2, .3)))
        assertEquals(1, FieldStudy.tower(listOf(0.0, .6)))
        assertEquals(60f, FieldStudy.balance(.25f, 20f), .001f)
    }
}
