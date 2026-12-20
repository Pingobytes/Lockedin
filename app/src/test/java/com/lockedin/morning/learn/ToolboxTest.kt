package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class ToolboxTest {
    @Test fun wheelStopsOnTheChosenPart() {
        var at = 0f
        for (n in 2..16) for (i in 0 until n) for (j in listOf(0f, 0.5f, 1f)) {
            val end = Chance.wheelTarget(at, i, n, j)
            assertEquals(i, Chance.wheelIndex(end, n))
            assertTrue(end >= at + 4 * 360)
            at = end % 360f
        }
    }

    @Test fun diceAndTeams() {
        assertTrue(Chance.roll(6, 20, Random(1)).let { l -> l.size == 6 && l.all { it in 1..20 } })
        val names = listOf("a", "b", "c", "d", "e", "f", "g")
        val t = Chance.teams(names, 3, 5)
        assertEquals(names, t.flatten().sorted())
        assertEquals(listOf(3, 2, 2), t.map { it.size })
        assertEquals(t, Chance.teams(names, 3, 5))
        assertEquals(2, Chance.teams(listOf("a", "b"), 8, 1).size)
    }

    @Test fun unitsBothWays() {
        fun c(k: Units.Kind, x: Double, a: String, b: String) = shortNumber(Units.convert(x, k.units.first { it.name == a }, k.units.first { it.name == b }))
        assertEquals("212", c(Units.Kind.Temperature, 100.0, "°C", "°F"))
        assertEquals("-40", c(Units.Kind.Temperature, -40.0, "°F", "°C"))
        assertEquals("273.15", c(Units.Kind.Temperature, 0.0, "°C", "K"))
        assertEquals("1.609344", c(Units.Kind.Length, 1.0, "mile", "km"))
        assertEquals("1024", c(Units.Kind.Data, 1.0, "KiB", "byte"))
        assertEquals("100", c(Units.Kind.Speed, 100.0, "km/h", "km/h"))
        assertEquals(1.5, typedNumber("1,5")!!, 0.0)
        assertNull(typedNumber("-"))
    }

    @Test fun billAddsUp() {
        assertEquals(listOf(334L, 333L, 333L), Split.bill(1000, 0.0, listOf(1, 1, 1), false))
        assertEquals(listOf(825L, 275L), Split.bill(1000, 10.0, listOf(3, 1), false))
        assertEquals(listOf(900L, 300L), Split.bill(1000, 10.0, listOf(3, 1), true))
        assertEquals(listOf(500L, 500L), Split.bill(1000, 0.0, listOf(1, 1), true))
    }

    @Test fun bestPriceAndPercent() {
        val a = Deals.unitPrice(500, 1.0, Deals.Size.Kg)
        val b = Deals.unitPrice(300, 500.0, Deals.Size.G)
        assertEquals(50.0, a!!, 1e-9)
        assertEquals(setOf(0), Deals.winners(listOf(a, b, null)))
        assertEquals(emptySet<Int>(), Deals.winners(listOf(a, null)))
        assertEquals(30.0, Percent.of(15.0, 200.0), 1e-9)
        assertEquals(-50.0, Percent.change(10.0, 5.0)!!, 1e-9)
        assertNull(Percent.what(1.0, 0.0))
        assertEquals(75.0, Percent.discounted(100.0, 25.0), 1e-9)
    }

    @Test fun decisionsCountersAndWords() {
        var d = Decisions.add(emptyList(), "  Which   bike? ", 5)
        d = Decisions.on(d, 5) { x -> Decisions.option(x, 1) { Decisions.reason(Decisions.reason(it, "Light", 9, true), "Cost", 1, false) } }
        assertEquals(2, d[0].options[1].score)
        assertEquals(1, Decisions.best(d[0]))
        assertEquals(d, Decisions.read(Decisions.write(d)))
        var t = Tallies.add(emptyList(), "Laps", 1)
        t = Tallies.bump(Tallies.bump(t, 1, -1), 1, 1)
        assertEquals(1, t[0].count)
        assertEquals(t, Tallies.read(Tallies.write(t)))
        assertEquals(0, Tallies.reset(t, 1)[0].count)
        assertEquals(listOf("a \"b\"", "c, d"), Words.read(Words.write(listOf("a \"b\"", "c, d"))))
        assertTrue(Tallies.read("junk").isEmpty() && Words.read("").isEmpty())
    }

    @Test fun stopwatchRunsOnAndSurvivesARestart() {
        var s = Stopwatch.start(Stopwatch.State(), 1000, 50_000, 3)
        s = Stopwatch.lap(s, 3000, 52_000, 3)
        s = Stopwatch.lap(s, 4000, 53_000, 3)
        assertEquals(listOf(2000L, 1000L), Stopwatch.lengths(s))
        assertEquals(1 to 0, Stopwatch.marks(Stopwatch.lengths(s)))
        assertEquals(9000, Stopwatch.elapsed(s, 10_000, 59_000, 3))
        // New boot: the elapsed clock starts again, so the date and time count.
        assertEquals(60_000, Stopwatch.elapsed(s, 500, 110_000, 4))
        val r = Stopwatch.rebase(s, 500, 110_000, 4)
        assertEquals(61_000, Stopwatch.elapsed(r, 1500, 999_999, 4))
        assertEquals(s, Stopwatch.read(Stopwatch.write(s)))
        val off = Stopwatch.stop(s, 5000, 54_000, 3)
        assertEquals(4000, Stopwatch.elapsed(off, 99_000, 999_000, 7))
        assertEquals("1:01:01.50", Stopwatch.text(3_661_500))
    }
}
