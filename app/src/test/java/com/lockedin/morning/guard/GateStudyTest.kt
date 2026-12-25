package com.lockedin.morning.guard

import com.lockedin.morning.guard.GateStudy.Outcome
import org.junit.Assert.*
import org.junit.Test

class GateStudyTest {
    private val start = 20750L
    private val test = GateStudy(123, start, Outcome.LEAVE, false)
    private val full =
        (start until start + 14).fold(test) { s, d -> s.record(d, if (s.extra(d)) 0 else 180) }

    @Test
    fun alternateAcrossWeekBoundary() {
        for (n in 0..6) assertNotEquals(test.extra(start + n), test.extra(start + 7 + n))
        assertFalse(test.extra(start - 1))
        assertFalse(test.extra(start + 14))
        assertEquals(test, test.record(start - 1, 20))
        assertEquals(test, test.record(start + 14, 20))
        assertEquals(test, test.record(start, -1))
    }

    @Test
    fun unknownDaysDoNotCountAsZero() {
        val s = test.record(start, 0)
        assertEquals(0.0, s.day(start).all.score(Outcome.MINUTES)!!, 0.0)
        assertNull(s.day(start + 1).all.score(Outcome.MINUTES))
        assertEquals(0, s.compare(start + 14).pairs)
    }

    @Test
    fun compareCompletedPairsOnly() {
        assertEquals(2, full.compare(start + 9).pairs)
        assertNull(full.compare(start + 9).extra)
        val result = full.compare(start + 10)
        assertEquals(3, result.pairs)
        assertEquals(100.0, result.extra!!, 0.0)
        assertEquals(0.0, result.usual!!, 0.0)
        assertEquals(7, full.compare(start + 14).pairs)
    }

    @Test
    fun highVolumeDayDoesNotDominate() {
        val s = (1..9).fold(full.copy(outcome = Outcome.MINUTES)) { day, _ -> day.record(start, 0) }
        val result = s.compare(start + 14)
        assertEquals((6 * 3.0 + 0.3) / 7, result.usual!!, 0.00001)
        assertEquals(0.0, result.extra!!, 0.0)
    }

    @Test
    fun flagsPersistAfterReconnect() {
        val s =
            full.check(start, true, true).check(start, false, true).check(start + 1, false, false)
        assertEquals(5, s.compare(start + 14).pairs)
        assertEquals(12, s.groups().first().total)
        assertEquals(s, s.note(start, " ", false))
        assertEquals(s, s.check(start + 14, true, true))
    }

    @Test
    fun exclusionAndNoteAreReversible() {
        val s = full.note(start, "conference", true)
        assertEquals(6, s.compare(start + 14).pairs)
        assertEquals(full, s.note(start, "", false))
        assertEquals(240, s.note(start, "x".repeat(400), true).day(start).note.length)
        assertEquals(s, GateStudy.read(s.encode()))
        assertNull(GateStudy.read("{"))
    }

    @Test
    fun bucketsResetEachDay() {
        val s =
            (1..8)
                .fold(test) { s, i -> s.record(start, if (i == 8) 0 else 60) }
                .record(start + 1, 0)
        val rows = s.groups()
        assertEquals(listOf(4, 3, 2), rows.map { it.total })
        assertEquals(listOf(1, 0, 1), rows.map { it.left })
    }

    @Test
    fun followUpExpiresWithoutConsent() {
        val end = test.after
        assertEquals(test, test.tryCue(end))
        assertEquals(full, full.tryCue(end - 1))
        val s = full.tryCue(end)
        assertTrue(s.extra(end + 6))
        assertFalse(s.extra(end + 7))
        assertEquals(s, s.keep(end + 6))
        assertTrue(s.keep(end + 7).extra(end + 90))
        assertEquals(full, s.keep(end + 7).undo())
        assertEquals(full, s.undo())
    }
}
