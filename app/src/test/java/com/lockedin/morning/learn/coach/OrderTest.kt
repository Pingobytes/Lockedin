package com.lockedin.morning.learn.coach

import com.lockedin.morning.data.Card
import com.lockedin.morning.learn.coach.Order.State
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class OrderTest {
    private val day = 86_400_000L
    private fun c(id: Long, src: String = "a", f: String = "front$id", b: String = "back$id", st: Int = 2, stab: Double = 5.0, laps: Int = 0, last: Long = 0, due: Long = 0) = Card(id, src, "flash", f, b, state = st, stability = stab, reps = if (st == 0) 0 else 2, lapses = laps, lastReview = last, due = due, difficulty = 5.0)

    @Test fun cardsThatWait() {
        val l = listOf(c(1, st = 1), c(2), c(3, "k"), c(4, "k"), c(5, "w", "volcano", st = 0), c(6, "w", "glacier", st = 0), c(7))
        val s = State(after = mapOf(2L to 1L), keep = mapOf("k" to 2), big = setOf(7), wait = setOf("w"))
        val m = l.associateBy { it.id }
        assertEquals(listOf(1L, 3L, 6L), Order.ready(l, s, false, m::get, setOf("glacier"), mapOf("k" to 1)).map { it.id })
        assertTrue(7L in Order.ready(l, s, true, m::get, emptySet(), emptyMap()).map { it.id })
    }
    @Test fun oneCardOfEachIdeaFirst() {
        val l = listOf(c(1, f = "Boiling point water", b = "hundred degrees"), c(2, f = "Water boiling temperature", b = "hundred degrees"), c(3, f = "Capital France", b = "Paris city"))
        assertEquals(listOf(1L, 3L, 2L), Order.spread(l).map { it.id })
        assertEquals(listOf(1L, 3L, 2L, 4L), Order.mixed(listOf(c(1, "a"), c(2, "a", due = 1), c(3, "b"), c(4, "b", due = 1), c(5, "z")), setOf("a", "b"), 9).map { it.id })
        assertEquals(2L, Order.rare(listOf(c(1, last = 9 * day), c(2, laps = 4), c(3)), 1, 10 * day).single().id)
    }
    @Test fun whyThisCard() {
        assertTrue(Order.why(c(1, due = 0, last = 0), c(2, due = 3 * day, last = 3 * day), 5 * day).contains("3 days more overdue")); assertTrue(Order.why(c(1), c(2, st = 0), day).startsWith("It is a review"))
    }
    @Test fun homeDayOnAJourney() {
        val now = ZonedDateTime.of(2026, 12, 25, 1, 0, 0, 0, ZoneId.of("Asia/Tokyo")).toInstant().toEpochMilli(); val here = ZoneId.of("Asia/Tokyo")
        val s = State(zone = "Europe/Berlin", zoneUntil = "2026-12-28")
        assertEquals(LocalDate.of(2026, 12, 24), Order.day(s, now, here)); assertEquals(8, Order.ends(s, now, here).hour); assertEquals(LocalDate.of(2026, 12, 25), Order.day(s.copy(zoneUntil = "2026-12-24"), now, here))
        val r = Order.Rehearsal("Driving", "2027-01-01", 600); assertEquals(3, Order.rehearsalDays(r, LocalDate.of(2026, 12, 25)).size); assertNotNull(Order.rehearsalNow(listOf(r), LocalDate.of(2026, 12, 25), 560, emptySet())); assertNull(Order.rehearsalNow(listOf(r), LocalDate.of(2026, 12, 26), 560, emptySet()))
    }
    @Test fun reasonAgainstAnswer() {
        val o = listOf("Heat makes air rise", "Cold water sinks", "Wind pushes clouds")
        assertEquals("", Order.clash(o, 0, "Because heat makes the air lighter")); assertTrue(Order.clash(o, 0, "The cold water goes down and sinks").contains("Cold water")); assertTrue(Order.clash(o, 0, "Heat does not make it rise").contains("not so"))
        assertEquals("", Order.clash(o, 0, "It is not the cold water. Heat does it"))
    }
    @Test fun changesOneNumber() {
        val n = Order.near("12*(3+5)", 1, 0)!!; assertEquals("12*(4+5)", n.text); assertEquals(108.0, n.answer, 1e-9); assertNull(Order.near("12", 3, 0))
        val r = Order.recognise(c(1), listOf(c(1), c(2), c(3), c(4), c(5, "z")), 7); assertEquals(4, r.size); assertTrue("back1" in r)
    }
    @Test fun mapsAndNotes() {
        val m = Order.map("Plants need sunlight for growth. Sunlight gives energy to plants. Roots take water from soil."); assertTrue(m.any { it.a == "plants" && it.b == "sunlight" || it.a == "sunlight" && it.b == "energy" })
        val n = listOf(Order.Note("1", "Music", "rhythm and maths fractions", "2026-02-01"), Order.Note("2", "Rhythm fractions", "", "2026-01-01"), Order.Note("3", "Cooking", "eggs", "2026-01-02"))
        assertEquals("2", Order.together(n, "rhythm", "fractions")?.id); assertEquals(listOf("1"), Order.orphans(n, setOf("2"), setOf("fractions")).map { it.first.id })
    }
    @Test fun placesAndPictures() {
        val r = mapOf("Sun" to (.5f to .1f), "Sea" to (.5f to .9f)); assertEquals(listOf("“Sun” must be above “Sea”."), Order.swaps(r, mapOf("Sun" to (.5f to .8f), "Sea" to (.5f to .2f)))); assertTrue(Order.swaps(r, r).isEmpty())
        assertTrue(Order.familiar(listOf(50, 95, 90, 100))); assertFalse(Order.familiar(listOf(100, 100)))
    }
}
