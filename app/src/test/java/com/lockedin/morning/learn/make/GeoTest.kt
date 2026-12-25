package com.lockedin.morning.learn.make

import com.lockedin.morning.learn.puzzle.Pt
import org.junit.Assert.*
import org.junit.Test

class GeoTest {
    @Test
    fun theSunIsWhereItShouldBe() {
        // 21 June 2026, 12:02 UTC is solar noon in London: 90 − 51.5 + 23.4 degrees high, in the south.
        val s = Geo.sun(1782043320000, 51.51, -0.13)
        assertEquals(61.9, s.alt, .7)
        assertEquals(180.0, s.az, 5.0)
        assertEquals(0 to 0, Geo.off(Geo.SunNote(1782043320000, Math.round(s.az).toInt(), Math.round(s.alt).toInt()), 51.51, -0.13))
    }

    @Test
    fun buildingsMakeShade() {
        val b = listOf(Geo.House(0.0, 0.0, 10.0, 2.0, 5.0))
        assertTrue(Geo.shaded(5.0, 4.0, 180.0, 45.0, b))
        assertFalse(Geo.shaded(5.0, 9.0, 180.0, 45.0, b))
        assertFalse(Geo.shaded(5.0, 4.0, 0.0, 45.0, b))
        assertTrue(Geo.shaded(5.0, 9.0, 0.0, -1.0, b))
        val day = 1782000000000
        val open = Geo.light(6, 12.0, day, 51.5, 0.0, emptyList())
        val shut = Geo.light(6, 12.0, day, 51.5, 0.0, b)
        assertEquals(16.5, open[0], 1.0)
        assertTrue(shut.sum() < open.sum())
    }

    @Test
    fun waterNeverGoesUp() {
        repeat(12) {
            val s = Geo.Slope(it)
            val f = Geo.flow(s, Pt(.5, .1))
            assertTrue(f.size > 2)
            assertTrue(Geo.uphill(s, f).isEmpty())
            assertEquals(0.0, Geo.apart(f, f), 1e-9)
            assertTrue(Geo.uphill(s, f.reversed()).isNotEmpty())
        }
    }

    @Test
    fun landmarkCluesHaveOneAnswer() {
        repeat(60) {
            val f = Geo.find(it, false)
            val (a, b) = f.known.map { k -> k.second }
            val o = Geo.other(a, b, f.target)
            assertEquals(a.to(f.target), a.to(o), 1e-6)
            assertEquals(b.to(f.target), b.to(o), 1e-6)
            assertTrue(o.x !in 0.0..100.0 || o.y !in 0.0..100.0 || Geo.wind(a, o) != Geo.wind(a, f.target))
        }
    }

    @Test
    fun hidesExactPlacesAndMakesScaleBars() {
        val s = Geo.blur(Geo.Seen(1, "Nest", 51.507351, -0.127758, 3, "by the red gate"))
        assertEquals(51.51, s.lat, 1e-9)
        assertEquals("", s.note)
        assertEquals(20.0, Geo.length(10.0, 50f, 100f)!!, 1e-9)
        assertNull(Geo.length(10.0, 2f, 100f))
        assertEquals(20.0, Geo.bar(.1, 700f), 1e-9)
        assertEquals(10.0, Geo.bar(.1, 500f), 1e-9)
    }
}
