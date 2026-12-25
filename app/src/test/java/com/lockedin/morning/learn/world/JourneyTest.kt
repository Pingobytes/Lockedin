package com.lockedin.morning.learn.world

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class JourneyTest {
    @Test fun storiesHaveNoDeadDoorsAndEveryRoomIsReachable() {
        Journey.STORIES.forEach { s ->
            val seen = mutableSetOf<String>()
            fun go(r: String) { if (seen.add(r)) s.rooms.getValue(r).doors.forEach { go(it.to) } }
            go("start")
            assertEquals(s.title, s.rooms.keys, seen)
            assertTrue(s.rooms.filter { it.value.doors.isEmpty() }.all { it.key.startsWith("end") })
        }
    }

    @Test fun levelsHaveAnAnswerButNotForFree() {
        Journey.LEVELS.forEachIndexed { i, l ->
            assertFalse("$i", Journey.solved(l, emptyMap()))
            val cells = (0 until l.w * l.h).filter { it !in l.walls && it != l.goal }
            val one = cells.asSequence().flatMap { c -> (0..4).asSequence().map { mapOf(c to it) } }
            val two = cells.asSequence().flatMap { a -> cells.asSequence().filter { it > a }.flatMap { b -> (0..24).asSequence().map { mapOf(a to it / 5, b to it % 5) } } }
            assertTrue("level $i", (one + two).any { Journey.solved(l, it) })
        }
    }

    @Test fun mindsPointToEarlierPeople() {
        val by = Journey.MINDS.associateBy { it.name }
        Journey.MINDS.forEach { m -> m.from.keys.forEach { f -> assertTrue("$f → ${m.name}", by.getValue(f).year < m.year) } }
    }

    @Test fun weeklyPrizesWaitForSunday() {
        val d = LocalDate.of(2026, 12, 23).toEpochDay()
        val b = Prizes.give(Prizes.Book(weekly = true), "a", "A", "", d)
        assertTrue(Prizes.waiting(b, d).isEmpty())
        assertEquals(1, Prizes.waiting(b, LocalDate.of(2026, 12, 27).toEpochDay()).size)
        assertEquals(b, Prizes.give(b, "a", "A", "", d + 1))
    }

    @Test fun stylesNeedDifferentSubjectsAndAReason() {
        val why = "Both spread from one point and grow faster with more contacts"
        assertEquals(1, Prizes.styles(listOf(Prizes.Link("Art", "Art", why), Prizes.Link("Art", "Maths", "same"))).size)
        assertEquals(2, Prizes.styles(listOf(Prizes.Link("Art", "Maths", why))).size)
    }

    @Test fun audiencesTripsAndStop() {
        val t = Prizes.Talk("Tides", "A child", "", true, 1)
        assertTrue(Prizes.twoAudiences(listOf(t, t)).isEmpty())
        assertEquals(setOf("tides"), Prizes.twoAudiences(listOf(t, t.copy(topic = "tides ", audience = "An expert"))))
        assertTrue(Prizes.kept(600, 604)); assertFalse(Prizes.kept(600, 620)); assertFalse(Prizes.kept(-1, 0))
        val a = Journey.Trip("1", "Go", listOf(Journey.Offer("Ann", "Route", "x"), Journey.Offer("Ann", "Water", "x")))
        val b = a.copy(offers = listOf(Journey.Offer("Bo", "Weather", "y"), Journey.Offer("ann", "Route", "z")))
        assertFalse(Journey.ready(a)); assertTrue(Journey.ready(Journey.join(a, b))); assertEquals(3, Journey.join(a, b).offers.size)
    }

    @Test fun newTermKeepsTheOldWorld() {
        val w = Journey.World(term = "Autumn", goal = "Reach the sea", scene = mapOf(1 to 2))
        val b = Journey.newTerm(Journey.Book(w), "Winter")
        assertEquals(w, b.old.single()); assertEquals("Reach the sea", b.now.goal); assertTrue(b.now.scene.isEmpty())
    }

    @Test fun factsNeedASentence() {
        assertTrue(Journey.supports("The hall had twelve pillars.", "Columns")); assertFalse(Journey.supports("The hall was old.", "Columns"))
        assertEquals(2, Journey.sentences("The hall had twelve pillars. A gate stood in the south.").size)
    }
}
