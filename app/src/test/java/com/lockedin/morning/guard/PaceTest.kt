package com.lockedin.morning.guard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaceTest {
    private val noon = 1_766_000_040_000L / 60_000 * 60_000

    private fun looks(from: Long, ms: Long, on: Boolean, ends: List<Long> = emptyList()): List<Long> =
        generateSequence(from) { it + Pace.wait(it, false, on, ends) }.takeWhile { it < from + ms }.toList()

    @Test fun aLockIsStillCheckedEachSecond() {
        for (on in listOf(true, false)) assertEquals(1_000L, Pace.wait(noon + 123, true, on, listOf(noon + 200)))
    }

    @Test fun quietTimeNeedsAtMostATenthOfTheLooks() {
        val hour = 3_600_000L
        assertTrue(looks(noon, hour, true).size * 10 <= 3600)
        // One extra look for each full minute.
        assertTrue(looks(noon, hour, false).size <= 7 * 60)
    }

    @Test fun eachFullMinuteIsSeenAtOnce() {
        for (on in listOf(true, false)) for (start in listOf(0L, 1L, 7_301L, 59_999L)) {
            val l = looks(noon + start, 600_000, on)
            for (m in 1..9) assertTrue(l.any { it - (noon + m * 60_000) in 0..100 })
        }
    }

    @Test fun anEndInsideAMinuteIsSeenAtOnce() {
        val end = noon + 97_531
        for (on in listOf(true, false)) assertTrue(looks(noon, 200_000, on, listOf(0, noon - 5, end, Long.MAX_VALUE)).any { it - end in 0..100 })
    }

    @Test fun longSleepIsNotUse() {
        assertEquals(1.0, Pace.passed(1_000, Pace.LIVE), 0.0)
        assertEquals(3.0, Pace.passed(3_600_000, Pace.LIVE), 0.0)
        assertEquals(15.0, Pace.passed(15_000, Pace.CALM), 0.0)
        assertEquals(17.0, Pace.passed(3_600_000, Pace.CALM), 0.0)
        assertEquals(0.0, Pace.passed(-5, Pace.CALM), 0.0)
    }
}
