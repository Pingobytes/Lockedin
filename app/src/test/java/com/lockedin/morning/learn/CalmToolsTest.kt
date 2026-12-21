package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalmToolsTest {
    @Test fun clockText() {
        assertEquals("10:00", mmss(600)); assertEquals("0:05", mmss(5)); assertEquals("0:00", mmss(-3))
    }

    @Test fun boxBreathingPhases() {
        val p = Breathing.PATTERNS[0]
        assertEquals(16, p.cycle)
        assertEquals(0, Breathing.at(p, 0.0).phase)
        assertEquals(1, Breathing.at(p, 4.5).phase)
        assertEquals(2, Breathing.at(p, 8.0).phase)
        assertEquals(3, Breathing.at(p, 15.9).phase)
        val next = Breathing.at(p, 16.5)
        assertEquals(0, next.phase); assertEquals(1, next.rounds)
    }

    @Test fun circleGrowsHoldsAndShrinks() {
        val p = Breathing.PATTERNS[0]
        assertEquals(0.5, Breathing.at(p, 2.0).level, 1e-9)       // half way in
        assertEquals(1.0, Breathing.at(p, 6.0).level, 1e-9)       // hold after in: full
        assertEquals(0.5, Breathing.at(p, 10.0).level, 1e-9)      // half way out
        assertEquals(0.0, Breathing.at(p, 14.0).level, 1e-9)      // hold after out: empty
    }

    @Test fun otherPatterns() {
        assertEquals(listOf(4, 7, 8), Breathing.PATTERNS[1].phases.map { it.secs })
        assertEquals(listOf(5, 5), Breathing.PATTERNS[2].phases.map { it.secs })
        assertEquals("Hold", Breathing.at(Breathing.PATTERNS[1], 5.0).let { Breathing.PATTERNS[1].phases[it.phase].word })
        assertEquals(1.0, Breathing.at(Breathing.PATTERNS[1], 8.0).level, 1e-9)
        assertEquals("Breathe out", Breathing.at(Breathing.PATTERNS[2], 6.0).let { Breathing.PATTERNS[2].phases[it.phase].word })
    }

    @Test fun groundingCountsDown() {
        assertEquals(listOf(5, 4, 3, 2, 1), Grounding.STEPS.map { it.count })
    }

    @Test fun relaxSteps() {
        assertEquals(8, Relax.PARTS.size)
        assertEquals(16, Relax.STEPS.size)
        assertEquals(listOf(true, false), Relax.STEPS.take(2).map { it.tense })
        assertEquals(listOf(5, 10), Relax.STEPS.take(2).map { it.secs })
        assertEquals(8 * 15, Relax.TOTAL)
        assertTrue(Relax.PARTS.all { Relax.HOW.containsKey(it) })
    }

    @Test fun moodSaveAndRead() {
        val d = LocalDate.of(2026, 12, 20)
        val log = Mood.set(Mood.set(emptyMap(), d, 4), d, 2)
        assertEquals(mapOf(d to 2), log)
        assertEquals(log, Mood.parse(Mood.format(log)))
        assertEquals(emptyMap<LocalDate, Int>(), Mood.set(emptyMap(), d, 9))
    }

    @Test fun moodParseSkipsBadParts() {
        val log = Mood.parse("2026-12-20:4, x:3,2026-12-21:9,2026-12-22,2026-12-23:1")
        assertEquals(setOf(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 23)), log.keys)
        assertTrue(Mood.parse("").isEmpty())
    }

    @Test fun moodKeepsLast120Days() {
        val start = LocalDate.of(2026, 1, 1)
        val log = (0 until 150).associate { start.plusDays(it.toLong()) to 3 }
        val back = Mood.parse(Mood.format(log))
        assertEquals(120, back.size)
        assertFalse(start in back.keys)
        assertTrue(start.plusDays(149) in back.keys)
    }

    @Test fun moodRowAndCounts() {
        val t = LocalDate.of(2026, 12, 20)
        val log = mapOf(t to 5, t.minusDays(1) to 5, t.minusDays(3) to 1, t.minusDays(20) to 2)
        val row = Mood.lastDays(log, t)
        assertEquals(14, row.size)
        assertEquals(5, row.last()); assertEquals(5, row[12]); assertNull(row[11]); assertEquals(1, row[10])
        assertEquals(listOf(1, 1, 0, 0, 2), Mood.counts(log))
    }

    @Test fun bedtimesForWakeTime() {
        val o = SleepCalc.bedtimes(7 * 60)
        assertEquals(listOf(6, 5), o.map { it.cycles })
        assertEquals(21 * 60 + 45, o[0].minute)   // 07:00 - 9 h - 15 min
        assertEquals(23 * 60 + 15, o[1].minute)   // 7.5 h
        assertEquals(9.0, o[0].hours, 1e-9)
    }

    @Test fun wakeTimesForBedtime() {
        val o = SleepCalc.wakeTimes(23 * 60)
        assertEquals(listOf(5, 6), o.map { it.cycles })
        assertEquals(6 * 60 + 45, o[0].minute)    // 23:00 + 15 + 7.5 h
        assertEquals(8 * 60 + 15, o[1].minute)
        assertTrue(SleepCalc.wakeTimes(0).all { it.minute in 0 until 1440 })
    }

    @Test fun tapTempo() {
        assertNull(Tempo.bpm(emptyList())); assertNull(Tempo.bpm(listOf(0L)))
        assertEquals(120, Tempo.bpm(listOf(0L, 500, 1000, 1500)))
        assertEquals(60, Tempo.bpm(listOf(0L, 1000)))
    }

    @Test fun tapTempoKeepsEightAndResets() {
        var taps = emptyList<Long>()
        for (i in 0 until 12) taps = Tempo.add(taps, i * 500L)
        assertEquals(8, taps.size)
        assertEquals(120, Tempo.bpm(taps))
        taps = Tempo.add(taps, taps.last() + 3001)
        assertEquals(1, taps.size)
        taps = Tempo.add(taps, taps.last() + 3000)
        assertEquals(2, taps.size)
    }

    @Test fun beatNames() {
        assertEquals("Largo", Tempo.name(50)); assertEquals("Andante", Tempo.name(90)); assertEquals("Allegro", Tempo.name(130))
        assertEquals("Presto", Tempo.name(180)); assertEquals("Prestissimo", Tempo.name(220)); assertEquals("Grave", Tempo.name(30))
    }

    @Test fun caffeineStopTime() {
        assertEquals(15 * 60, Caffeine.stopAt(23 * 60, 8))
        assertEquals(22 * 60, Caffeine.stopAt(6 * 60, 8))       // past midnight
        assertEquals(5, Caffeine.DRINKS.size)
        assertEquals(95, Caffeine.DRINKS.first { it.name.startsWith("Coffee") }.mg)
    }

    @Test fun waterRange() {
        val r = WaterNeed.range(70.0, WaterNeed.Level.Medium)!!
        assertEquals(2.31, r.lowL, 1e-9); assertEquals(2.66, r.highL, 1e-9)
        assertEquals(9, r.lowCups); assertEquals(11, r.highCups)
        val hi = WaterNeed.range(70.0, WaterNeed.Level.High)!!
        val lo = WaterNeed.range(70.0, WaterNeed.Level.Low)!!
        assertTrue(lo.lowL < r.lowL && r.lowL < hi.lowL)
        assertNull(WaterNeed.range(5.0, WaterNeed.Level.Low)); assertNull(WaterNeed.range(Double.NaN, WaterNeed.Level.Low))
    }

    @Test fun poundsToKilos() {
        assertEquals(45.359237, WaterNeed.kg(100.0, true), 1e-6)
        assertEquals(80.0, WaterNeed.kg(80.0, false), 0.0)
    }

    @Test fun affirmationContent() {
        assertTrue(Affirm.LINES.size >= 60)
        assertEquals(Affirm.LINES.size, Affirm.LINES.toSet().size)
        assertTrue(Affirm.LINES.all { it.isNotBlank() && it.length < 90 })
    }

    @Test fun affirmationFollowsTheDate() {
        val d = LocalDate.of(2026, 12, 21)
        assertEquals(Affirm.index(d), Affirm.index(d))
        assertNotNull(Affirm.LINES[Affirm.index(d)])
        val week = (0 until Affirm.LINES.size).map { Affirm.index(d.plusDays(it.toLong())) }.toSet()
        assertEquals(Affirm.LINES.size, week.size)
        assertEquals((Affirm.index(d) + 1) % Affirm.LINES.size, Affirm.index(d, 1))
        assertTrue(Affirm.index(d, 5000) in Affirm.LINES.indices)
    }

    @Test fun favouritesCapAt30() {
        var favs = emptySet<Int>()
        for (i in 0 until 40) favs = Affirm.toggle(favs, i)
        assertEquals(30, favs.size)
        assertEquals(29, Affirm.toggle(favs, 3).size)
        assertEquals(favs, Affirm.toggle(favs, 99))
        assertEquals(setOf(1, 2), Affirm.read(setOf("1", "2", "x", "9999")))
    }
}
