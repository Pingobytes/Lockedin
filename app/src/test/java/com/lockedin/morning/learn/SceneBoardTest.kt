package com.lockedin.morning.learn

import com.lockedin.morning.learn.SceneBoard.Point
import org.junit.Assert.*
import org.junit.Test

class SceneBoardTest {
    @Test
    fun interpolation() {
        val p = SceneBoard.sample.first()
        assertEquals(p.a, p.at(0))
        assertEquals(p.b, p.at(120))
        assertEquals(Point(320, 400), p.at(60))
        assertTrue(p.command(60).contains("320f"))
        assertTrue(p.description(60).contains("left"))
        assertEquals(SceneBoard.sample, SceneBoard.read(SceneBoard.encode(SceneBoard.sample)))
    }

    @Test
    fun crossing() {
        val p = SceneBoard.sample.first()
        val result = SceneBoard.overlaps(listOf(p, p.copy(name = "Return", a = p.b, b = p.a)))
        assertEquals(1, result.size)
        assertEquals(Point(930, 70), SceneBoard.bounds(Point(1400, 0)))
        assertTrue(SceneBoard.overlaps(SceneBoard.sample).isEmpty())
    }

    @Test
    fun ordered() {
        val steps = SceneBoard.parse("Prepare\nRead | Prepare\nReview | Read, Prepare")
        assertTrue(SceneBoard.gaps(steps).isEmpty())
        assertEquals(setOf("Read", "Prepare"), SceneBoard.gaps(steps.reversed())["Review"])
        assertTrue("A" in SceneBoard.gaps(SceneBoard.parse("A|A")))
    }

    @Test
    fun numeric() {
        val points = SceneBoard.series("Day,Height\nA,-10\nB\t-5\nC,0\nX,NaN\nY,Infinity")
        assertEquals(listOf(0f, .5f, 1f), SceneBoard.scale(points))
        assertEquals(listOf(.5f), SceneBoard.scale(points.take(1)))
    }
}
