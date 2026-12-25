package com.lockedin.morning.learn

import com.lockedin.morning.learn.SceneBoard.Area
import com.lockedin.morning.learn.SceneBoard.Part
import com.lockedin.morning.learn.SceneBoard.Point
import org.junit.Assert.*
import org.junit.Test

class SceneLabelTest {
    @Test fun labelGoesBehindAnObject() {
        val still = Part("Disc", "Parcel", Point(500, 300), Point(500, 300)); val away = Part("Frame", "Truck", Point(100, 380), Point(900, 380))
        val l = SceneBoard.hidden(listOf(still, away)); assertEquals(1, l.size); assertTrue(l[0].startsWith("“Parcel” is behind Truck"))
        assertTrue(SceneBoard.hidden(listOf(still, away.copy(inside = "Parcel"))).isEmpty())
    }

    @Test fun labelLeavesTheHole() {
        val p = Part("Disc", "Sun", Point(500, 70), Point(500, 70)); val hole = Area(465, 130, 535, 180)
        assertTrue(SceneBoard.label(p, 0).hits(hole)); assertFalse(SceneBoard.label(p, 0, listOf(hole)).hits(hole))
    }

    @Test fun levels() {
        val l = listOf(Part("Disc", "Cell", Point(500, 300), Point(500, 300)), Part("Ring", "Nucleus", Point(400, 300), Point(400, 300), "Cell"))
        assertEquals(listOf("Cell"), SceneBoard.view(l, "").map { it.name }); assertEquals(listOf("Nucleus"), SceneBoard.view(l, "Cell").map { it.name })
        assertEquals("Cell", l[1].inside)
    }
}
