package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConfidenceTest {
    private fun t(g: Int, r: Int) = Confidence.Try("2026-12-20", Confidence.OWN, g, r)

    @Test fun verdicts() {
        assertNull(Confidence.verdict(emptyList()))
        assertEquals("You guess about 12 points too high.", Confidence.verdict(listOf(t(72, 60), t(82, 70))))
        assertEquals("You guess about 10 points too low.", Confidence.verdict(listOf(t(50, 60))))
        assertEquals("Your guesses are close.", Confidence.verdict(listOf(t(63, 60), t(58, 60))))
        assertEquals("Your guesses miss by about 20 points, up and down.", Confidence.verdict(listOf(t(80, 60), t(40, 60))))
    }

    @Test fun onlyRecentTriesCount() {
        assertEquals("Your guesses are close.", Confidence.verdict(listOf(t(100, 0)) + List(Confidence.RECENT) { t(60, 60) }))
    }

    @Test fun storeAddRemoveAndBadJson() {
        var j = Confidence.add("not json", "a", t(120, -5))
        j = Confidence.add(j, "a", t(50, 60))
        assertEquals(listOf(100 to 0, 50 to 60), Confidence.parse(j, "a").map { it.guess to it.real })
        assertEquals(listOf(50), Confidence.parse(Confidence.remove(j, "a", 0), "a").map { it.guess })
        assertEquals(emptyList<Confidence.Try>(), Confidence.parse(j, "b"))
        repeat(Confidence.MAX + 3) { j = Confidence.add(j, "a", t(1, 1)) }
        assertEquals(Confidence.MAX, Confidence.parse(j, "a").size)
    }
}
