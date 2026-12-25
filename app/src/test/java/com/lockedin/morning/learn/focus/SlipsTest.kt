package com.lockedin.morning.learn.focus

import com.lockedin.morning.learn.focus.Slips.Slip
import com.lockedin.morning.learn.focus.Slips.Stay
import com.lockedin.morning.learn.focus.Slips.Use
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SlipsTest {
    private val m = 60_000L

    @Test fun returnsNeedThreeExamples() {
        val l = listOf(1, 5, 9).map { Slip(0, "Noise", back = it * m) } + Slip(0, "Own urge", back = m)
        assertEquals(mapOf("Noise" to 5 * m), Slips.returns(l))
        assertEquals(20L, Slips.gap(listOf(Slip(10, "a", left = 30), Slip(10, "a"))))
        assertNull(Slips.gap(emptyList()))
    }

    @Test fun shortVisitsBreakLongSpans() {
        val uses = listOf(Use("a", 30 * m, 31 * m), Use("a", 50 * m, 51 * m), Use("b", 90 * m, 100 * m))
        val (now, without) = Slips.cost(uses, 0, 120 * m)
        assertEquals(2 to 69, now)
        assertEquals(1 to 90, without)
    }

    @Test fun overlappingUseDoesNotCountTwice() = assertEquals(1 to 30, Slips.free(listOf(Use("a", 0, 50 * m), Use("b", 10 * m, 20 * m)), 0, 80 * m))

    @Test fun placeRatesUseOnlyStudyTime() {
        val r = Slips.rates(listOf(Slip(10 * m, "Noise", place = "Library"), Slip(200 * m, "Noise", place = "Library")), listOf(Stay("Library", 0, 300 * m), Stay("Bus", 300 * m, 310 * m)), listOf(0L..120 * m), 400 * m)
        assertEquals(setOf("Library"), r.keys)
        assertEquals(2.0, r.getValue("Library").first, .01); assertEquals(.5, r.getValue("Library").second, .01)
    }

    @Test fun earlyEndsAreCountedForEachApp() {
        val r = Slips.before(listOf(Use("x", 5, 6), Use("x", 7, 8), Use("x", 1_000_005, 1_000_009)), listOf(0L..10L to false, 1_000_000L..1_000_010L to true))
        assertEquals(mapOf("x" to (2 to 1)), r)
    }

    @Test fun comparisonsStayQuietWithFewData() {
        assertNull(Slips.after(listOf(1), emptyList(), 100)); assertNull(Slips.spentAtOnce(listOf(1), listOf(1))); assertNull(Slips.queue(emptyList()))
        val mon = LocalDate.of(2026, 12, 7)
        val days = (0L..4L).associate { mon.plusDays(it) to 10 }
        assertNull(Slips.routine(days, setOf(mon)))
        val two = (0L..11L).associate { mon.plusDays(it) to if (it < 5) 10 else 30 }
        val s = Slips.routine(two, (0L..4L).map { mon.plusDays(it) }.toSet())!!
        assertEquals(10.0, s.with, .01); assertEquals(30.0, s.without, .01); assertEquals(5, s.nWithout)
    }

    @Test fun guessWeekAndFlicks() {
        assertEquals(Triple(listOf(9), listOf(14), listOf(20)), Slips.compare(listOf(14, 9), listOf(20, 9, 9)))
        assertTrue(Slips.inWeek("2026-12-20", LocalDate.of(2026, 12, 26))); assertFalse(Slips.inWeek("2026-12-20", LocalDate.of(2026, 12, 27))); assertFalse(Slips.inWeek("", LocalDate.of(2026, 12, 27)))
        assertEquals(listOf("a" to 5), Slips.flicks((1..5).map { Use("a", 0, 500) } + Use("b", 0, 500)))
        assertEquals(40, Slips.spentAtOnce(listOf(0, 1_000_000, 2_000_000, 3_000_000, 4_000_000), listOf(5, 1_000_100)))
    }

    @Test fun shortQueues() {
        val l = listOf(5, 6, 7).map { Slips.Dawn("$it", it, true) } + listOf(20, 21, 22, 23).map { Slips.Dawn("$it", it, it == 20) }
        assertEquals((100 to 3) to (25 to 4), Slips.queue(l))
    }
}
