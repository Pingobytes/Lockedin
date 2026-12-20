package com.lockedin.morning.learn

import com.lockedin.morning.data.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JarTest {
    private fun row(t: Long, sec: Int, kind: String = "timer") = StudySession(day = "2026-12-20", t = t, subject = "x", kind = kind, sec = sec, stops = 0, reached = true)

    @Test fun onlyTimeSinceTheStartCounts() {
        val since = 10_000_000L
        val rows = listOf(row(since - 1, 600), row(since + 100_000, 600), row(since + 4_000_000, 1200), row(since + 5_000_000, 900, "photo"))
        assertEquals(100 + 1200, Jar.seconds(rows, since))
    }

    @Test fun startChangeAndClaim() {
        var j = Jar.start("", "  Get a coffee ", 2, 5000)
        j = Jar.start(j, "Movie", 5, 9000)
        assertEquals(Jar.Current("Movie", 5, 5000), Jar.read(j).jar)
        assertEquals(j, Jar.claim(j, 5 * 3600 - 1, 10_000))
        j = Jar.claim(j, 5 * 3600, 10_000)
        assertEquals(Jar.Current("Movie", 5, 10_000), Jar.read(j).jar)
        assertEquals(listOf(Jar.Earned("Movie", 5, 10_000)), Jar.read(j).earned)
    }

    @Test fun emptyRewardAndBadText() {
        assertEquals("", Jar.start("", "  ", 2, 1))
        assertEquals(Jar.State(), Jar.read("nonsense"))
    }

    @Test fun marbles() {
        assertEquals(30f, Jar.marbles(3600, 2), 0.001f)
        assertEquals(60f, Jar.marbles(99999, 2), 0.001f)
        assertEquals(2, Jar.minutesPerMarble(2))
        val spots = Jar.spots()
        assertEquals(Jar.MARBLES, spots.size)
        assertTrue(spots.all { it.first in Jar.RADIUS..1f - Jar.RADIUS + 0.001f })
    }
}
