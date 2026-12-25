package com.lockedin.morning.learn

import com.lockedin.morning.learn.Workflows.Cue
import org.junit.Assert.*
import org.junit.Test

class CaptionToolsTest {
    @Test
    fun sync() {
        val pairs = CaptionTools.anchors("110=130\n10=10\nx=y")
        assertEquals(70, CaptionTools.align(60, pairs))
        assertEquals(-1, CaptionTools.align(-1, pairs))
        assertEquals(60, CaptionTools.align(60, listOf(3 to 8, 4 to 6)))
        assertEquals(0, CaptionTools.align(2, listOf(100 to 1)))
    }

    @Test
    fun passages() {
        val cues =
            listOf(
                Cue(0, "Our"),
                Cue(2, "planet."),
                Cue(6, "Next we"),
                Cue(7, "go home."),
                Cue(19, "End."),
            )
        assertEquals("Our planet.", CaptionTools.join(cues, 0))
        assertEquals("Next we go home.", CaptionTools.join(cues, 3))
        assertEquals(listOf(0, 2, 4), CaptionTools.stops(cues))
        assertEquals(6, CaptionTools.stopping(cues, 1))
        assertEquals(cues[3], CaptionTools.nearest(cues, 9))
        assertEquals(7.0, CaptionTools.skip(3.0, 10, 7.0), 0.0)
    }

    @Test
    fun spelling() {
        assertTrue(CaptionTools.approx("planets", "planet"))
        assertTrue(CaptionTools.approx("pleNet", "planet"))
        assertFalse(CaptionTools.approx("an", "in"))
        assertFalse(CaptionTools.approx("plane", "space"))
    }

    @Test
    fun math() {
        assertEquals(0.75, CaptionTools.pace("v = d / t"), 0.0)
        assertEquals("v\u00A0=\u00A0d\u00A0/\u00A0t", CaptionTools.grouped("v = d / t"))
        assertTrue(CaptionTools.suspect("20 cm", "2 cm"))
        assertFalse(CaptionTools.suspect("5 cm", "5 cm"))
    }
}
