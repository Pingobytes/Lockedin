package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TravelTest {
    private fun noDuplicates(names: List<String>) = assertEquals(names.size, names.map { it.lowercase() }.toSet().size)

    // ---------- Phrases
    @Test fun everyLanguageHasEveryPhrase() {
        assertEquals(10, Phrases.ALL.size)
        noDuplicates(Phrases.ALL.map { it.name })
        for (l in Phrases.ALL) {
            assertEquals("${l.name} phrase count", Phrases.KEYS.size, l.words.size)
            for (k in Phrases.KEYS) assertTrue("${l.name} / $k", l.say(k).isNotBlank())
        }
        assertEquals(Phrases.KEYS.size, Phrases.KEYS.toSet().size)
    }

    @Test fun phraseSearch() {
        val french = Phrases.ALL.first { it.name == "French" }
        assertEquals(Phrases.KEYS.size, Phrases.search(french, "").size)
        assertEquals("Merci", Phrases.search(french, "thank").single().second)
        assertEquals("Où est la gare ?", Phrases.search(french, "gare").single().second)
        assertEquals(1, Phrases.search(french, "OU EST LA GARE").size)
        assertTrue(Phrases.search(french, "zzzz").isEmpty())
    }

    // ---------- Cities and call time
    @Test fun citiesMatchTheZoneRules() {
        assertTrue(TravelCities.ALL.size >= 40)
        noDuplicates(TravelCities.ALL.map { it.name })
        noDuplicates(TravelCities.ALL.map { it.zone })
        val jan = Instant.parse("2026-01-15T12:00:00Z")
        val jul = Instant.parse("2026-07-15T12:00:00Z")
        for (c in TravelCities.ALL) {
            val rules = ZoneId.of(c.zone).rules
            assertEquals("${c.name} standard offset", c.std * 60, rules.getStandardOffset(jan).totalSeconds)
            val uses = rules.getOffset(jan) != rules.getOffset(jul)
            assertEquals("${c.name} daylight saving", c.dst, uses)
        }
    }

    @Test fun offsetLabels() {
        assertEquals("+0", offsetLabel(0))
        assertEquals("+5:30", offsetLabel(330))
        assertEquals("-8", offsetLabel(-480))
        assertEquals("+5:45", offsetLabel(345))
        assertEquals("UTC+1", TravelCities.ALL.first { it.name == "Paris" }.offsetText)
        assertTrue(TravelCities.ALL.first { it.name == "Paris" }.note.contains("may change with daylight saving"))
    }

    @Test fun diffAtFixedInstants() {
        val paris = ZoneId.of("Europe/Paris")
        val ny = ZoneId.of("America/New_York")
        val tokyo = ZoneId.of("Asia/Tokyo")
        val london = ZoneId.of("Europe/London")
        val jan = Instant.parse("2026-01-15T12:00:00Z")
        val jul = Instant.parse("2026-07-15T12:00:00Z")
        assertEquals(-360, CallTime.diff(jan, paris, ny))
        assertEquals(-360, CallTime.diff(jul, paris, ny))
        assertEquals(540, CallTime.diff(jan, london, tokyo))
        assertEquals(480, CallTime.diff(jul, london, tokyo))
        assertEquals(13 * 60, CallTime.minuteOfDay(jan, paris))
        assertEquals(14 * 60, CallTime.minuteOfDay(jul, paris))
        assertEquals(7 * 60, CallTime.minuteOfDay(jan, ny))
        assertEquals("6 h behind", CallTime.diffText(-360))
        assertEquals("5 h 30 min ahead", CallTime.diffText(330))
        assertEquals("The same time", CallTime.diffText(0))
    }

    @Test fun overlapLondonTokyo() {
        val london = ZoneId.of("Europe/London")
        val tokyo = ZoneId.of("Asia/Tokyo")
        val jan = CallTime.overlap(LocalDate.of(2026, 1, 15), london, tokyo)
        assertEquals(CallTime.SLOTS, jan.size)
        assertEquals(listOf(8 * 60 to 13 * 60), CallTime.windows(jan))
        assertEquals(5.0, CallTime.hoursOf(jan), 0.0001)
        // London 08:00 is Tokyo 17:00, and London 13:00 is Tokyo 22:00.
        assertEquals(17 * 60, CallTime.awayClock(LocalDate.of(2026, 1, 15), london, tokyo, 8 * 60))
        assertEquals(22 * 60, CallTime.awayClock(LocalDate.of(2026, 1, 15), london, tokyo, 13 * 60))
        // In July London is 1 hour closer: Tokyo is 8 hours ahead, so the overlap is 8:00 to 14:00.
        val jul = CallTime.overlap(LocalDate.of(2026, 7, 15), london, tokyo)
        assertEquals(listOf(8 * 60 to 14 * 60), CallTime.windows(jul))
    }

    @Test fun overlapSameZoneAndFarZones() {
        val paris = ZoneId.of("Europe/Paris")
        assertEquals(listOf(8 * 60 to 22 * 60), CallTime.windows(CallTime.overlap(LocalDate.of(2026, 1, 15), paris, paris)))
        // Paris and Sydney: 10 hours apart in January, so only a short overlap.
        val s = CallTime.overlap(LocalDate.of(2026, 1, 15), paris, ZoneId.of("Australia/Sydney"))
        assertTrue(CallTime.hoursOf(s) in 0.0..4.0)
        assertEquals("08:00", CallTime.clock(480))
        assertEquals("00:00", CallTime.clock(1440))
        assertEquals(listOf(0 to 15), CallTime.windows(BooleanArray(96) { it == 0 }))
        assertTrue(CallTime.windows(BooleanArray(96)).isEmpty())
    }

    @Test fun searchCities() {
        assertEquals("Sao Paulo", TravelCities.search("sao").single().name)
        assertEquals(TravelCities.ALL.size, TravelCities.search("").size)
        assertNotNull(TravelCities.indexOfZone("Europe/London"))
        assertNull(TravelCities.indexOfZone("Nowhere/Land"))
    }

    // ---------- Jet lag
    @Test fun jetLagDirectionAndHours() {
        val d = JetLag.diff(0, 540)
        assertEquals(540, d)
        assertEquals("east", JetLag.direction(d))
        assertEquals(9.0, JetLag.hours(d), 0.0)
        val w = JetLag.diff(60, -300)
        assertEquals(-360, w)
        assertEquals("west", JetLag.direction(w))
        assertEquals("none", JetLag.direction(0))
        assertEquals(5.5, JetLag.hours(330), 0.0)
    }

    @Test fun jetLagPlan() {
        val flight = LocalDate.of(2026, 3, 10)
        val plan = JetLag.plan(540, flight)
        assertEquals(listOf(-3, -2, -1, 0), plan.map { it.offset })
        assertEquals(listOf(1.0, 2.0, 3.0, 3.0), plan.map { it.shiftHours })
        assertEquals(LocalDate.of(2026, 3, 7), plan[0].date)
        assertEquals(flight, plan[3].date)
        // A small change is never more than the whole change.
        assertEquals(listOf(1.0, 2.0, 2.0, 2.0), JetLag.plan(120, flight).map { it.shiftHours })
        assertEquals(listOf(0.5, 0.5, 0.5, 0.5), JetLag.plan(-30, flight).map { it.shiftHours })
        assertEquals(6.0, JetLag.left(540), 0.0)
        assertEquals(0.0, JetLag.left(120), 0.0)
        assertEquals("Sleep and wake 1 h earlier than usual", JetLag.advice(540, 1.0))
        assertEquals("Sleep and wake 2.5 h later than usual", JetLag.advice(-300, 2.5))
        assertEquals("No change", JetLag.advice(0, 0.0))
    }

    // ---------- Plugs
    @Test fun plugData() {
        assertTrue(Plugs.COUNTRIES.size >= 40)
        noDuplicates(Plugs.COUNTRIES.map { it.name })
        assertEquals(('A'..'N').toList(), Plugs.TYPES.map { it.letter })
        for (c in Plugs.COUNTRIES) {
            assertTrue(c.name, c.letterList.isNotEmpty())
            assertEquals(c.name, c.letters.split("/").size, c.letterList.size)
        }
        val uk = Plugs.COUNTRIES.first { it.name == "United Kingdom" }
        assertEquals("G", uk.letters); assertEquals("230 V, 50 Hz", uk.power)
        assertEquals("A/B", Plugs.COUNTRIES.first { it.name == "United States" }.letters)
        assertEquals("120 V, 60 Hz", Plugs.COUNTRIES.first { it.name == "United States" }.power)
        assertEquals("I", Plugs.COUNTRIES.first { it.name == "Australia" }.letters)
        assertEquals("100 V, 50 or 60 Hz", Plugs.COUNTRIES.first { it.name == "Japan" }.power)
        for (t in Plugs.TYPES) {
            assertTrue(t.text.isNotBlank())
            t.pins?.let { assertTrue("${t.letter} pins", it.size >= 2) }
        }
        assertNull(Plugs.TYPES.first { it.letter == 'H' }.pins)
    }

    @Test fun plugSearch() {
        assertEquals("United Kingdom", Plugs.search("kingdom").single().name)
        assertTrue(Plugs.search("g").any { it.name == "United Kingdom" })
        assertTrue(Plugs.search("i").any { it.name == "Australia" })
        assertEquals(Plugs.COUNTRIES.size, Plugs.search("").size)
    }

    // ---------- Luggage
    @Test fun luggageConversions() {
        assertEquals(0.45359237, Luggage.toKg(1.0, true), 1e-9)
        assertEquals(10.0, Luggage.toKg(10.0, false), 0.0)
        assertEquals(22.0462, Luggage.toLb(10.0), 0.001)
        assertEquals(1.0, Luggage.toLb(Luggage.toKg(1.0, true)), 1e-9)
        assertEquals("1.5 kg", Luggage.kgText(1.5))
        assertEquals("2 kg", Luggage.kgText(2.0))
        assertEquals("22.0 lb", Luggage.lbText(9.98))
    }

    @Test fun luggageTotals() {
        val items = listOf(Luggage.Item("Shoes", 1.2), Luggage.Item("Coat", Luggage.toKg(4.0, true)))
        val total = Luggage.total(items)
        assertEquals(1.2 + 1.81436948, total, 1e-6)
        assertEquals(20 - total, Luggage.left(20.0, total), 1e-9)
        assertTrue(Luggage.left(3.0, total) < 0)
        assertEquals(0f, Luggage.fraction(0.0, 5.0), 0f)
        assertEquals(1f, Luggage.fraction(5.0, 50.0), 0f)
        assertEquals(0.5f, Luggage.fraction(20.0, 10.0), 0f)
        assertEquals(listOf(7, 10, 15, 20, 23, 32), Luggage.LIMITS)
    }

    @Test fun luggageSaveText() {
        val back = Luggage.decode(Luggage.encode(listOf(Luggage.Item("Shoes", 1.2), Luggage.Item("A\tB\nC", 0.5))))
        assertEquals(2, back.size)
        assertEquals("Shoes", back[0].name); assertEquals(1.2, back[0].kg, 0.0)
        assertEquals("A B C", back[1].name)
        assertTrue(Luggage.decode("bad\nx\ty").isEmpty())
        assertTrue(Luggage.decode("").isEmpty())
    }

    // ---------- Tips
    @Test fun tipMaths() {
        assertEquals(9.0, TipCalc.tip(50.0, 18.0), 0.0)
        assertEquals(59.0, TipCalc.total(50.0, 18.0), 0.0)
        assertEquals(1.34, TipCalc.tip(8.95, 15.0), 0.0)
        assertEquals(0.0, TipCalc.tip(0.0, 20.0), 0.0)
        assertEquals("9.00", TipCalc.money(9.0))
    }

    @Test fun tipGuideData() {
        assertTrue(TipGuide.COUNTRIES.size >= 30)
        noDuplicates(TipGuide.COUNTRIES.map { it.name })
        for (c in TipGuide.COUNTRIES) assertTrue(c.name, c.line.isNotBlank() && c.line.length < 100)
        assertTrue(TipGuide.COUNTRIES.first { it.name == "United States" }.line.contains("15-20%"))
        assertTrue(TipGuide.COUNTRIES.first { it.name == "Japan" }.line.contains("not expected"))
        assertEquals("Japan", TipGuide.search("japan").single().name)
    }

    // ---------- Road trip
    @Test fun legTimes() {
        assertEquals(120, RoadTrip.Leg("A", 180.0, 90.0).minutes)
        assertEquals(75, RoadTrip.Leg("B", 100.0, 80.0).minutes)
        assertEquals(0, RoadTrip.Leg("C", 100.0, 0.0).minutes)
        val legs = listOf(RoadTrip.Leg("A", 180.0, 90.0), RoadTrip.Leg("B", 100.0, 80.0))
        assertEquals(195, RoadTrip.totalMinutes(legs))
        assertEquals(280.0, RoadTrip.totalKm(legs), 0.0)
        assertEquals("3 h 15 min", RoadTrip.duration(195))
        assertEquals("45 min", RoadTrip.duration(45))
        assertEquals("2 h 05 min", RoadTrip.duration(125))
    }

    @Test fun stopsEveryTwoHours() {
        // 5 hours of driving from 08:00, a stop every 2 hours, each of 15 minutes.
        val rows = RoadTrip.schedule(300, 2, 15, 8 * 60)
        assertEquals(listOf("Stop 1", "Stop 2", "Arrive"), rows.map { it.label })
        assertEquals(listOf(10 * 60, 12 * 60 + 15, 13 * 60 + 30), rows.map { it.clockMinutes })
        assertEquals(listOf(120, 240, 300), rows.map { it.driveMinutes })
        // Exactly 4 hours: one stop, none at the end.
        assertEquals(listOf("Stop 1", "Arrive"), RoadTrip.schedule(240, 2, 0, 0).map { it.label })
        // Short drive: only the arrival.
        assertEquals(listOf("Arrive"), RoadTrip.schedule(90, 2, 15, 600).map { it.label })
        assertTrue(RoadTrip.schedule(0, 2, 15, 0).isEmpty())
    }

    @Test fun scheduleCrossesMidnight() {
        val rows = RoadTrip.schedule(300, 2, 0, 22 * 60)
        assertEquals(0, rows[0].clockMinutes)   // 22:00 + 2 h is 00:00 of the next day
        assertEquals(1, rows[0].dayShift)
        assertEquals(3 * 60, rows.last().clockMinutes)
        assertEquals(1, rows.last().dayShift)
        assertEquals("03:00", RoadTrip.clock(rows.last().clockMinutes))
    }

    @Test fun legSaveText() {
        val back = RoadTrip.decode(RoadTrip.encode(listOf(RoadTrip.Leg("Leeds to York", 40.5, 80.0))))
        assertEquals(1, back.size)
        assertEquals("Leeds to York", back[0].name); assertEquals(40.5, back[0].km, 0.0)
        assertTrue(RoadTrip.decode("a\t10\t0").isEmpty())
        assertTrue(RoadTrip.decode("junk").isEmpty())
    }

    // ---------- Travel journal
    @Test fun journalFormatAndParse() {
        val a = TravelLog.add(emptyList(), LocalDate.of(2026, 5, 1), "Lisbon", "Pastel de nata by the river")
        val b = TravelLog.add(a, LocalDate.of(2026, 5, 3), "Porto", "Bridge at sunset")
        val c = TravelLog.add(b, LocalDate.of(2026, 5, 3), "", "Late train")
        assertEquals(listOf("Late train", "Bridge at sunset", "Pastel de nata by the river"), c.map { it.text })
        val saved = TravelLog.format(c)
        val back = TravelLog.parse(saved)
        assertEquals(3, back.size)
        assertEquals("2026-05-03", back[0].date); assertEquals("", back[0].place)
        assertEquals("Porto", back[1].place)
        assertEquals(saved, TravelLog.format(back))
        assertEquals("Porto: Bridge at sunset", TravelLog.shortLine(back[1]))
        assertEquals("Late train", TravelLog.shortLine(back[0]))
    }

    @Test fun journalIsSafeAndCapped() {
        assertTrue(TravelLog.add(emptyList(), LocalDate.of(2026, 5, 1), "x", "   ").isEmpty())
        val e = TravelLog.add(emptyList(), LocalDate.of(2026, 5, 1), "A\tB", "one\ntwo\tthree").single()
        assertEquals("A B", e.place); assertEquals("one two three", e.text)
        assertTrue(TravelLog.parse("bad line\n2026-13-45\tx\ty\n2026-01-01\tx\t").isEmpty())
        assertEquals(TravelLog.TEXT_MAX, TravelLog.add(emptyList(), LocalDate.of(2026, 5, 1), "", "x".repeat(500)).single().text.length)
        var list = emptyList<TravelLog.Entry>()
        repeat(250) { list = TravelLog.add(list, LocalDate.of(2026, 1, 1).plusDays(it.toLong()), "p", "entry $it") }
        assertEquals(TravelLog.MAX, list.size)
        assertEquals("entry 249", list.first().text)
        assertEquals(TravelLog.MAX, TravelLog.parse(TravelLog.format(list) + "\n2020-01-01\tp\told").size)
    }

    @Test fun journalOldDateGoesInPlace() {
        var l = TravelLog.add(emptyList(), LocalDate.of(2026, 5, 10), "", "ten")
        l = TravelLog.add(l, LocalDate.of(2026, 5, 20), "", "twenty")
        l = TravelLog.add(l, LocalDate.of(2026, 5, 15), "", "fifteen")
        assertEquals(listOf("twenty", "fifteen", "ten"), l.map { it.text })
    }

    // ---------- Days away
    @Test fun daysAwayNumbers() {
        val t = DaysAway.trip(LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 8), LocalDate.of(2026, 6, 20))!!
        assertEquals(7, t.nights); assertEquals(8, t.days); assertEquals(168, t.hours)
        assertEquals(11, t.untilDeparture); assertEquals(18, t.untilReturn)
        assertEquals("11 days to go", DaysAway.countdown(t))
        assertEquals("7 nights, 8 days, 168 hours, 1 full week", DaysAway.inNumbers(t))
    }

    @Test fun daysAwayStates() {
        val dep = LocalDate.of(2026, 7, 1)
        val ret = LocalDate.of(2026, 7, 2)
        assertEquals("Tomorrow you go", DaysAway.countdown(DaysAway.trip(dep, ret, dep.minusDays(1))!!))
        assertEquals("You go today", DaysAway.countdown(DaysAway.trip(dep, ret, dep)!!))
        assertEquals("Your trip is on now. 0 days until you return", DaysAway.countdown(DaysAway.trip(dep, ret, ret)!!))
        assertEquals("This trip is over", DaysAway.countdown(DaysAway.trip(dep, ret, ret.plusDays(1))!!))
        assertNull(DaysAway.trip(ret, dep, dep))
        val same = DaysAway.trip(dep, dep, dep)!!
        assertEquals(0, same.nights); assertEquals(1, same.days)
        assertEquals("0 nights, 1 day, 0 hours, 0 full weeks", DaysAway.inNumbers(same))
    }

    // ---------- Emergency
    @Test fun emergencyData() {
        assertTrue(Emergency.COUNTRIES.size >= 40)
        noDuplicates(Emergency.COUNTRIES.map { it.name })
        for (c in Emergency.COUNTRIES) assertTrue(c.name, c.numbers.isNotBlank() && c.numbers.any { it.isDigit() })
        fun n(name: String) = Emergency.COUNTRIES.first { it.name == name }.numbers
        assertTrue(n("United Kingdom").startsWith("999"))
        assertEquals("911", n("United States")); assertEquals("911", n("Canada"))
        assertTrue(n("Australia").startsWith("000"))
        assertTrue(n("Japan").contains("110") && n("Japan").contains("119"))
        assertEquals("112", n("Spain"))
        assertTrue(Emergency.NOTE.contains("112"))
        assertFalse(Emergency.search("japan").isEmpty())
        assertEquals(Emergency.COUNTRIES.size, Emergency.search("").size)
    }

    @Test fun countryNamesAgreeBetweenLists() {
        val plug = Plugs.COUNTRIES.map { it.name }.toSet()
        for (c in TipGuide.COUNTRIES) assertTrue("Tip name: ${c.name}", c.name in plug || c.name in Emergency.COUNTRIES.map { it.name })
        for (c in Emergency.COUNTRIES) assertTrue("Emergency name: ${c.name}", c.name in plug || c.name in setOf("Romania"))
    }
}
