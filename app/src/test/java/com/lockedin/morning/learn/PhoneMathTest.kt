package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Random
import kotlin.math.abs

class PhoneMathTest {
    @Test fun notesFromFrequencies() {
        assertEquals(69, ToneMath.nearest(440.0))
        assertEquals("A4", ToneMath.noteName(69))
        assertEquals("C4", ToneMath.noteName(ToneMath.nearest(261.63)))
        assertEquals("A2", ToneMath.noteName(ToneMath.nearest(110.0)))
        assertEquals("C-1", ToneMath.noteName(0))
        assertEquals("A4", ToneMath.label(440))
        assertEquals("A#4 -1 cents", ToneMath.label(466))
        assertEquals(0, ToneMath.cents(440.0))
        assertEquals(25, ToneMath.cents(440.0 * Math.pow(2.0, 25 / 1200.0)))
        assertEquals(440.0, ToneMath.noteHz(69), 1e-9)
    }

    @Test fun sliderCoversTheRange() {
        assertEquals(50, ToneMath.fromSlider(0f))
        assertEquals(2000, ToneMath.fromSlider(1f))
        for (hz in listOf(50, 100, 440, 1000, 2000)) assertEquals(hz, ToneMath.fromSlider(ToneMath.toSlider(hz)))
        assertEquals(2000, ToneMath.clamp(9999)); assertEquals(50, ToneMath.clamp(1))
    }

    @Test fun sineBlocksJoinAndStayInRange() {
        val a = ShortArray(256); val b = ShortArray(256)
        val p = ToneMath.fill(a, 0.0, 440.0, 1f, 1f)
        assertTrue(p in 0.0..1.0)
        ToneMath.fill(b, p, 440.0, 1f, 1f)
        assertEquals(0, a[0].toInt())
        assertTrue(abs(b[0] - a[255]) < 4000) // no jump between blocks
        assertTrue(a.all { abs(it.toInt()) <= 0.41 * Short.MAX_VALUE })
        val quiet = ShortArray(64); ToneMath.fill(quiet, 0.25, 440.0, 0f, 0f)
        assertTrue(quiet.all { it.toInt() == 0 })
    }

    @Test fun anglesNormalise() {
        assertEquals(0.0, AngleMath.of(0.0, 0.0, 10.0, 0.0), 1e-9)
        assertEquals(90.0, AngleMath.of(0.0, 0.0, 0.0, -10.0), 1e-9) // up on the screen
        assertEquals(270.0, AngleMath.of(0.0, 0.0, 0.0, 10.0), 1e-9)
        assertEquals(180.0, AngleMath.of(5.0, 5.0, -5.0, 5.0), 1e-9)
        assertEquals(350.0, AngleMath.norm(-10.0), 1e-9)
        assertEquals(10.0, AngleMath.norm(370.0), 1e-9)
        assertEquals(0.0, AngleMath.norm(720.0), 1e-9)
        assertEquals(60.0, AngleMath.between(300.0, 0.0), 1e-9)
        assertEquals(300.0, AngleMath.between(0.0, 300.0), 1e-9)
        assertEquals(Math.PI / 2, AngleMath.radians(90.0), 1e-12)
    }

    @Test fun anglesSnap() {
        assertEquals(45.0, AngleMath.snap(43.0), 1e-9)
        assertEquals(0.0, AngleMath.snap(358.0), 1e-9)
        assertEquals(0.0, AngleMath.snap(-3.0), 1e-9)
        assertEquals(15.0, AngleMath.snap(8.0), 1e-9)
        assertEquals(90.0, AngleMath.snap(80.0, 30), 1e-9)
    }

    @Test fun distanceAndMidpoint() {
        assertEquals(5.0, GraphMath.distance(0.0, 0.0, 3.0, 4.0), 1e-9)
        assertEquals(5.0, GraphMath.distance(3.0, 4.0, 0.0, 0.0), 1e-9)
        assertEquals(0.0, GraphMath.distance(2.0, 2.0, 2.0, 2.0), 1e-9)
        assertEquals(Pair(1.5, 2.0), GraphMath.midpoint(0.0, 0.0, 3.0, 4.0))
        assertEquals(Pair(-1.0, 0.0), GraphMath.midpoint(-3.0, -2.0, 1.0, 2.0))
    }

    @Test fun gridSteps() {
        assertEquals(1.0, GraphMath.niceStep(0.7), 1e-9)
        assertEquals(2.0, GraphMath.niceStep(1.5), 1e-9)
        assertEquals(5.0, GraphMath.niceStep(3.0), 1e-9)
        assertEquals(10.0, GraphMath.niceStep(7.0), 1e-9)
        assertEquals(0.5, GraphMath.niceStep(0.3), 1e-9)
        assertEquals(1.0, GraphMath.niceStep(1.0), 1e-9)
        assertEquals(1.5, GraphMath.snap(1.4, 0.5), 1e-9)
        assertEquals("3", GraphMath.fmt(3.0)); assertEquals("2.5", GraphMath.fmt(2.5)); assertEquals("-0.25", GraphMath.fmt(-0.25))
        assertEquals("1.414", GraphMath.fmt(Math.sqrt(2.0)))
    }

    @Test fun isoWeeksOfKnownDates() {
        assertEquals(1, WeekMath.isoWeek(LocalDate.of(2026, 1, 1)))
        assertEquals(53, WeekMath.isoWeek(LocalDate.of(2021, 1, 3)))
        assertEquals(2020, WeekMath.isoYear(LocalDate.of(2021, 1, 3)))
        assertEquals("Week 53 of 2020", WeekMath.text(LocalDate.of(2021, 1, 3)))
        assertEquals(1, WeekMath.isoWeek(LocalDate.of(2024, 12, 30))) // belongs to week 1 of 2025
        assertEquals(2025, WeekMath.isoYear(LocalDate.of(2024, 12, 30)))
        assertEquals(52, WeekMath.isoWeek(LocalDate.of(2026, 12, 27)))
        assertEquals(53, WeekMath.isoWeek(LocalDate.of(2026, 12, 31)))
    }

    @Test fun dayCounts() {
        assertEquals(1, WeekMath.dayOfYear(LocalDate.of(2026, 1, 1)))
        assertEquals(365, WeekMath.dayOfYear(LocalDate.of(2026, 12, 31)))
        assertEquals(366, WeekMath.dayOfYear(LocalDate.of(2024, 12, 31)))
        assertEquals(364, WeekMath.daysLeft(LocalDate.of(2026, 1, 1)))
        assertEquals(0, WeekMath.daysLeft(LocalDate.of(2026, 12, 31)))
        assertEquals(1, WeekMath.daysLeft(LocalDate.of(2026, 12, 30)))
        val starts = WeekMath.monthStarts(2026)
        assertEquals(12, starts.size); assertEquals(1, starts[0]); assertEquals(5, starts[1]); assertTrue(starts.all { it in 1..53 })
    }

    @Test fun monthGrids() {
        // 1 January 2026 is a Thursday.
        val mon = WeekMath.month(2026, 1, true)
        assertEquals(listOf(null, null, null, 1, 2, 3, 4), mon[0])
        assertEquals(5, mon.size)
        val sun = WeekMath.month(2026, 1, false)
        assertEquals(listOf(null, null, null, null, 1, 2, 3), sun[0])
        for (g in listOf(mon, sun)) {
            assertTrue(g.all { it.size == 7 })
            assertEquals((1..31).toList(), g.flatten().filterNotNull())
        }
        // 1 February 2026 is a Sunday: a full first row for Sunday-first.
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), WeekMath.month(2026, 2, false)[0])
        assertEquals(listOf(null, null, null, null, null, null, 1), WeekMath.month(2026, 2, true)[0])
        assertEquals(29, WeekMath.month(2024, 2, true).flatten().filterNotNull().size)
        assertEquals(listOf(7, 1, 2, 3, 4, 5, 6), WeekMath.weekdays(false))
    }

    @Test fun randomNumbersStayInRange() {
        val r = Random(5)
        repeat(200) {
            val l = Picks.numbers(-3, 4, 20, false, r)
            assertEquals(20, l.size); assertTrue(l.all { it in -3..4 })
        }
        assertTrue(Picks.numbers(5, 4, 3, false, r).isEmpty())
        assertEquals(listOf(7, 7, 7), Picks.numbers(7, 7, 3, false, r))
    }

    @Test fun noRepeatSamplingHasNoRepeats() {
        val r = Random(9)
        repeat(300) {
            val min = r.nextInt(50) - 25; val n = 1 + r.nextInt(40); val max = min + n - 1
            val k = 1 + r.nextInt(60)
            val l = Picks.numbers(min, max, k, true, r)
            assertEquals(minOf(k, n), l.size)
            assertEquals(l.size, l.toSet().size)
            assertTrue(l.all { it in min..max })
        }
        // Every number of a small range comes out when you ask for all of them.
        assertEquals((1..10).toSet(), Picks.numbers(1, 10, 10, true, r).toSet())
        // A big range, few numbers.
        val big = Picks.numbers(-1_000_000, 1_000_000, 100, true, r)
        assertEquals(100, big.toSet().size)
        // The count is capped.
        assertEquals(Picks.MAX_COUNT, Picks.numbers(1, 1000, 500, true, r).size)
    }

    @Test fun lotteryPicks() {
        val r = Random(3)
        repeat(100) {
            val l = Picks.lottery(6, 49, r)
            assertEquals(6, l.size); assertEquals(l.sorted(), l); assertEquals(6, l.toSet().size); assertTrue(l.all { it in 1..49 })
        }
        assertEquals(listOf(1, 2, 3), Picks.lottery(3, 3, r))
        assertEquals(listOf(1, 2), Picks.lottery(9, 2, r)) // N is capped at M
    }

    @Test fun deckHas52DifferentCards() {
        assertEquals(52, Picks.DECK.size)
        assertEquals(52, Picks.DECK.toSet().size)
        val s = Picks.shuffledDeck(Random(1))
        assertEquals(Picks.DECK.toSet(), s.toSet()); assertEquals(52, s.size)
        assertTrue(s != Picks.DECK)
    }

    @Test fun tapScores() {
        assertTrue(TapTest.isBest(31, 30)); assertTrue(!TapTest.isBest(30, 30)); assertTrue(TapTest.isBest(1, 0))
        assertEquals(5.5, TapTest.perSecond(55), 1e-9)
    }
}
