package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class NightSkyTest {
    private fun ms(utc: String) = Instant.parse(utc).toEpochMilli()
    private fun city(name: String) = NightSky.CITIES.first { it.name == name }
    private val london = city("London")

    @Test fun siderealTimeAtJ2000() = assertEquals(280.46, NightSky.sidereal(ms("2000-01-01T12:00:00Z")), 0.01)

    @Test fun polarisStandsAtTheLatitude() {
        val polaris = NightSky.STARS.first { it.name == "Polaris" }
        for (h in 0..23) {
            val p = NightSky.star(polaris, ms("2026-03-01T00:00:00Z") + h * 3_600_000L, london)
            assertEquals(london.lat, p.alt, 0.8)
            assertTrue(p.az < 2 || p.az > 358)
        }
    }

    @Test fun siriusCulminates() {
        val sirius = NightSky.STARS.first { it.name == "Sirius" }
        val start = ms("2026-01-15T00:00:00Z")
        val top = (0 until 1440).maxOf { NightSky.star(sirius, start + it * 60_000L, london).alt }
        assertEquals(90 - (london.lat - sirius.dec), top, 0.05)
    }

    @Test fun moonPhases() {
        val full = NightSky.moon(ms("2024-04-23T23:49:00Z"))
        assertTrue(full.lit > 0.99)
        assertEquals("Full moon", full.name)
        val new = NightSky.moon(ms("2024-04-08T18:21:00Z"))
        assertTrue(new.lit < 0.01)
        assertEquals("New moon", new.name)
        val quarter = NightSky.moon(ms("2024-04-15T19:13:00Z"))
        assertEquals(0.5, quarter.lit, 0.03)
        assertEquals("First quarter", quarter.name)
        assertTrue(quarter.waxing)
    }

    @Test fun londonMidsummer() {
        val noon = NightSky.noon(ms("2024-06-20T15:00:00Z"), london)
        val n = NightSky.night(noon, london)
        assertEquals(ms("2024-06-20T20:21:00Z").toDouble(), n.sunset!!.toDouble(), 5 * 60_000.0)
        // In June it does not get fully dark in London.
        assertNull(n.dark)
        assertNotNull(n.sunrise)
    }

    @Test fun winterNightIsInOrder() {
        val n = NightSky.night(NightSky.noon(ms("2026-12-22T12:00:00Z"), london), london)
        assertTrue(n.sunset!! < n.dark!! && n.dark!! < n.dawn!! && n.dawn!! < n.sunrise!!)
    }

    @Test fun earlyMorningBelongsToTheNightBefore() {
        val before = NightSky.noon(ms("2026-12-22T18:00:00Z"), london)
        assertEquals(before, NightSky.noon(ms("2026-12-23T03:00:00Z"), london))
        assertEquals(before + 86_400_000L, NightSky.noon(ms("2026-12-23T11:00:00Z"), london))
    }

    @Test fun planetsAtOpposition() {
        fun elongation(name: String, utc: String) = NightSky.apart(NightSky.planet(name, ms(utc)), NightSky.sun(ms(utc)))
        assertTrue(elongation("Jupiter", "2023-11-03T05:00:00Z") > 177)
        assertTrue(elongation("Saturn", "2023-08-27T08:00:00Z") > 177)
        assertTrue(elongation("Mars", "2025-01-16T03:00:00Z") > 174)
        assertEquals(47.2, elongation("Venus", "2025-01-10T05:00:00Z"), 1.0)
    }

    @Test fun jupiterAtOppositionIsSeenAllNight() {
        val noon = NightSky.noon(ms("2023-11-03T15:00:00Z"), london)
        val seen = NightSky.planetsOf(NightSky.night(noon, london), noon, london).first { it.name == "Jupiter" }
        assertTrue(seen.to - seen.from > 9 * 3_600_000L)
    }

    @Test fun words() {
        assertEquals("north", NightSky.direction(359.0))
        assertEquals("south-east", NightSky.direction(135.0))
        assertEquals("west", NightSky.direction(-90.0))
        assertEquals("Look south-east, one third of the way up.", NightSky.where(NightSky.AltAz(30.0, 135.0)))
        assertEquals("Look almost straight up.", NightSky.where(NightSky.AltAz(80.0, 10.0)))
        assertEquals("It is below the horizon now.", NightSky.where(NightSky.AltAz(-1.0, 10.0)))
    }

    @Test fun data() {
        assertEquals(NightSky.STARS.size, NightSky.STARS.map { it.name }.distinct().size)
        assertTrue(NightSky.STARS.all { it.ra in 0.0..24.0 && it.dec in -90.0..90.0 && it.mag in -1.5..4.5 && it.type in "BAFGKM" })
        assertEquals(16, NightSky.FIGURES.size)
        assertTrue(NightSky.FIGURES.all { f -> f.lines.all { it.size >= 2 } })
        assertTrue(NightSky.CITIES.size >= 40)
        NightSky.CITIES.forEach { ZoneId.of(it.zone) }
    }

    @Test fun defaultCity() {
        val at = ms("2026-01-01T00:00:00Z")
        fun pick(saved: String, zone: String) = NightSky.city(saved, ZoneId.of(zone), Instant.ofEpochMilli(at)).name
        assertEquals("Perth", pick("Perth", "Europe/London"))
        assertEquals("Sydney", pick("", "Australia/Sydney"))
        assertEquals("Hobart", pick("Gone City", "Australia/Hobart"))
        assertEquals("Paris", pick("", "Europe/Oslo"))
        assertEquals("London", pick("", "Pacific/Kiritimati"))
    }

    @Test fun bestFigureIsUp() {
        val t = ms("2026-01-15T22:00:00Z")
        val (figure, at) = NightSky.best(t, london)!!
        assertTrue(figure.stars.all { NightSky.star(it, t, london).alt > 8 })
        assertTrue(at.alt > 8)
        // From Melbourne the Southern Cross is up on an April evening; from London never.
        val april = ms("2026-04-15T11:00:00Z")
        val crux = NightSky.FIGURES.first { it.name == "Crux" }
        assertTrue(crux.stars.all { NightSky.star(it, april, city("Melbourne")).alt > 8 })
        assertTrue(crux.stars.all { NightSky.star(it, april, london).alt < 0 })
    }
}
