package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class GadgetsTest {
    @Test fun metronomeKeepsTimeAndAccentsTheFirstBeat() {
        val r = Metro.Renderer()
        val beats = mutableListOf<Metro.Beat>()
        val buf = ShortArray(512)
        // 140 BPM for 10 minutes.
        repeat((Metro.RATE * 600 + 511) / 512) { r.fill(buf, 140, 3) { beats += it } }
        assertEquals(listOf(0, 1, 2, 0, 1), beats.take(5).map { it.inBar })
        assertEquals((1000 * Metro.RATE * 60.0 / 140).toLong().toDouble(), beats[1000].frame.toDouble(), 1.0)
    }

    @Test fun tapTempo() {
        var t = emptyList<Long>()
        assertNull(Metro.tapBpm(Metro.tap(t, 100)))
        for (i in 0..3) t = Metro.tap(t, 1000L + i * 500)
        assertEquals(120, Metro.tapBpm(t))
        assertEquals(1, Metro.tap(t, 9000).size)
        assertEquals(Metro.MAX, Metro.tapBpm(listOf(0L, 10L)))
    }

    @Test fun levelTiltAndRotation() {
        val (x, y) = Spirit.tilt(0f, 0f, 9.8f)
        assertTrue(Spirit.isLevel(x, y))
        assertEquals(45f, Spirit.tilt(7f, 0f, 7f).first, 0.01f)
        assertEquals(-2f to 1f, Spirit.onScreen(1f, 2f, 1))
        assertEquals(1.5f to -2f, Spirit.read(Spirit.write(1.5f, -2f)))
        assertEquals(0f to 0f, Spirit.read(""))
    }

    @Test fun compassNamesAndShortTurn() {
        assertEquals("North", Bearing.name(359f))
        assertEquals("East", Bearing.name(90f))
        assertEquals("North-west", Bearing.name(-45f))
        assertEquals(361f, Bearing.ease(359f, 3f, 0.5f), 0.01f)
    }

    @Test fun countdown() {
        assertEquals(60_000L, Countdowns.left(1000, 60_000, 1000))
        assertEquals(0L, Countdowns.left(1000, 60_000, 90_000))
        assertEquals("1:00", Countdowns.text(59_001))
        assertEquals("1:00:00", Countdowns.text(3_600_000))
        assertEquals("0:00", Countdowns.text(0))
    }

    @Test fun scoreboard() {
        var b = Scoreboard.count(Scoreboard.Board(), 9)
        assertEquals(Scoreboard.MAX_PLAYERS, b.players.size)
        assertTrue(Scoreboard.leaders(b).isEmpty())
        b = Scoreboard.bump(Scoreboard.bump(b, 1, 5), 2, 5)
        assertEquals(setOf(1, 2), Scoreboard.leaders(b))
        b = Scoreboard.rename(b, 0, "  Ann  ")
        assertEquals(b, Scoreboard.read(Scoreboard.write(b)))
        assertEquals(0, Scoreboard.reset(b).players.sumOf { it.score })
        assertEquals(Scoreboard.Board(), Scoreboard.read("junk"))
    }

    @Test fun chessClock() {
        var g = Chess.start(1, 5)
        g = Chess.tap(g, 0, 1000)
        assertEquals(1, g.turn)
        assertEquals(50_000L, Chess.left(g, 1, 11_000))
        assertEquals(g, Chess.tap(g, 0, 11_000))
        g = Chess.tap(g, 1, 11_000)
        assertEquals(55_000L, g.b)
        g = Chess.pause(g, 21_000)
        assertEquals(50_000L, Chess.left(g, 0, 999_000))
        g = Chess.resume(g, 30_000)
        assertEquals(0, Chess.flagged(g, 90_000))
        assertEquals(g, Chess.tap(g, 0, 90_000))
    }

    @Test fun worldClock() {
        val zones = World.zones(listOf("Europe/London", "Etc/UTC", "America/New_York", "EST"))
        assertEquals(listOf("Europe/London", "America/New_York"), zones)
        assertEquals(listOf("America/New_York"), World.search(zones, "new yo"))
        assertEquals("New York", World.city("America/New_York"))
        val t = World.at(LocalDateTime.of(2026, 1, 10, 20, 0), ZoneId.of("Europe/London"), ZoneId.of("Asia/Kolkata"))
        assertEquals(330, t.aheadMinutes)
        assertEquals(1, t.dayShift)
        assertEquals("5 h 30 min ahead", World.ahead(t.aheadMinutes))
        assertEquals("5 h behind", World.ahead(-300))
        assertEquals(listOf("Europe/Paris"), World.read("Europe/Paris\nNo/Where"))
    }

    @Test fun dates() {
        val a = LocalDate.of(2026, 1, 31)
        assertEquals(29L, DateSums.days(LocalDate.of(2026, 3, 1), a))
        assertEquals(LocalDate.of(2026, 2, 28), DateSums.add(a, 1, DateSums.Unit.Months))
        assertEquals(LocalDate.of(2026, 1, 17), DateSums.add(a, -2, DateSums.Unit.Weeks))
        assertEquals("1 year, 0 months, 1 day", DateSums.span(LocalDate.of(2027, 2, 1), a))
        val leap = LocalDate.of(2004, 2, 29)
        assertEquals(LocalDate.of(2027, 2, 28), DateSums.nextBirthday(leap, LocalDate.of(2026, 3, 1)))
        assertEquals(23, DateSums.age(leap, LocalDate.of(2027, 2, 28)))
        assertEquals(22, DateSums.age(leap, LocalDate.of(2027, 2, 27)))
    }

    @Test fun morse() {
        assertEquals("... --- ...", Morse.encode("sos"))
        assertEquals(".- / -...", Morse.encode(" a  b # "))
        assertEquals("", Morse.encode("#"))
        assertEquals(27, Morse.flashes("SOS").sumOf { it.units })
        assertEquals(listOf(Morse.Flash(true, 1), Morse.Flash(false, 7), Morse.Flash(true, 3)), Morse.flashes("e t"))
        assertTrue(1000.0 / (2 * Morse.UNIT_MS) < 3)
    }
}
