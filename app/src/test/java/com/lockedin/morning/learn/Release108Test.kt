package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class Release108Test {
    @Test fun water() {
        var s = Water.add(Water.State(), "2026-12-20", 3)
        s = Water.goal(s, 99)
        assertEquals(20, s.goal)
        assertEquals(s, Water.read(Water.write(s)))
        assertEquals(0, Water.add(s, "2026-12-20", -9).on("2026-12-20"))
        assertEquals(Water.State(), Water.read("x"))
        val l = Water.last(s, LocalDate.of(2026, 12, 20))
        assertEquals(14, l.size)
        assertEquals(3, l.last().second)
    }

    @Test fun waterNoticesAreAtMostThree() {
        var sent = ""
        var n = 0
        for (m in 0 until 1440 step 15) Water.mark(true, sent, "d", false, m, 9 * 60, 20 * 60, 0, 8)?.let { sent = it; n++ }
        assertEquals(3, n)
        assertNull(Water.mark(true, "", "d", true, 600, 540, 1200, 0, 8))
        assertNull(Water.mark(true, "", "d", false, 600, 540, 1200, 8, 8))
        assertNull(Water.mark(false, "", "d", false, 600, 540, 1200, 0, 8))
    }

    @Test fun intervals() {
        val p = Intervals.Plan(20, 10, 2)
        assertEquals(55_000, Intervals.totalMs(p))
        assertEquals(Intervals.Kind.Ready, Intervals.at(p, 0).kind)
        assertEquals(Intervals.At(Intervals.Kind.Work, 1, 20_000, 20_000), Intervals.at(p, 5_000))
        assertEquals(Intervals.At(Intervals.Kind.Rest, 1, 10_000, 10_000), Intervals.at(p, 25_000))
        assertEquals(2, Intervals.at(p, 35_000).round)
        assertEquals(Intervals.Kind.Done, Intervals.at(p, 55_000).kind)
        assertEquals(Intervals.Kind.Done, Intervals.at(p, 9_999_999).kind)
        val noRest = Intervals.Plan(10, 0, 2)
        assertEquals(Intervals.Kind.Work, Intervals.at(noRest, 15_000).kind)
        assertEquals(Intervals.Kind.Done, Intervals.at(noRest, 25_000).kind)
    }

    @Test fun outsideSplitsAtMidnight() {
        val z = ZoneId.of("UTC")
        val midnight = LocalDate.of(2026, 12, 20).atStartOfDay(z).toInstant().toEpochMilli()
        val s = Outside.stop(Outside.start(Outside.State(), midnight - 60_000), midnight + 120_000, z)
        assertEquals(60L, s.days["2026-12-19"])
        assertEquals(120L, s.days["2026-12-20"])
        assertEquals(s, Outside.read(Outside.write(s)))
        assertEquals(180L, Outside.week(s, LocalDate.of(2026, 12, 20), midnight, z).sum())
        assertEquals(Outside.MAX_MS, Outside.ran(Outside.State(1), Long.MAX_VALUE / 2))
    }

    @Test fun sitting() {
        var u = Sitting.on(Sitting.Use(), 1_000)
        for (t in 1..30) u = Sitting.on(u, 1_000 + t * 60_000L)
        assertTrue(Sitting.due(u, 30))
        assertFalse(Sitting.due(u, 45))
        // A short pause goes on, a long one starts again.
        assertEquals(u.since, Sitting.on(u, u.lastOn + 60_000).since)
        assertFalse(Sitting.due(Sitting.on(u, u.lastOn + Sitting.BREAK_MS), 30))
    }
}
