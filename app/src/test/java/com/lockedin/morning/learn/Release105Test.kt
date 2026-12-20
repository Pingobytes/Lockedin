package com.lockedin.morning.learn

import com.lockedin.morning.data.Checkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Release105Test {
    @Test fun paperMinutesAreWritingTimeOnly() {
        assertEquals(60, Paper.writingMinutes(70 * 60, 10))
        assertEquals(45, Paper.writingMinutes(45 * 60, 0))
        assertEquals(1, Paper.writingMinutes(5 * 60, 10))
    }

    @Test fun sleepCheckAloneIsNotAGrowUser() {
        assertFalse(Grow.usesGrow(false, listOf(Checkin("2026-12-19", sleep = 4))))
        assertFalse(Grow.usesGrow(false, emptyList()))
        assertTrue(Grow.usesGrow(true, emptyList()))
        assertTrue(Grow.usesGrow(false, listOf(Checkin("2026-12-19", mood = 3, sleep = 4))))
        assertTrue(Grow.usesGrow(false, listOf(Checkin("2026-12-19", note = "tired"))))
    }

    @Test fun duelClockKeepsItsTime() {
        val a = Duel.Q("one", "1")
        val b = Duel.Q("two", "2")
        assertEquals(DuelClock.key(listOf(a, b)), DuelClock.key(listOf(b, a)))
        assertNotEquals(DuelClock.key(listOf(a, b)), DuelClock.key(listOf(a)))
        assertEquals(5_000L, DuelClock.resume(0L, 5_000L))
        assertEquals(7_000L, DuelClock.resume(7_000L, 5_000L))
        assertEquals(Duel.MAX_MS, DuelClock.resume(0L, Long.MAX_VALUE))
    }
}
