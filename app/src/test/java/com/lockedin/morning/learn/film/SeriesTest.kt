package com.lockedin.morning.learn.film

import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.learn.Workflows.Cue
import com.lockedin.morning.learn.film.Film.Chapter
import com.lockedin.morning.learn.film.Series.Item
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SeriesTest {
    private fun v(id: String, t: String, c: String = "Prof", s: Int = 0, done: Long = 0) = Video(id, t, c, 600, status = s, addedAt = id.hashCode().toLong(), completedAt = done)

    @Test fun groupsAndNext() {
        val l = listOf(v("b", "Calculus limits Part 2"), v("a", "Calculus limits Part 1", s = VideoStatus.DONE, done = 9), v("c", "Calculus limits Part 3"), v("x", "Cooking eggs"))
        val g = Series.groups(l) { "" }; assertEquals(1, g.size); assertEquals(listOf("a", "b", "c"), g[0].items.map { it.id })
        assertEquals("b", Series.nextUp(g).single().second.id); assertEquals(setOf("c"), Series.beyond(g, mapOf(g[0].name to "b")))
        assertEquals(7, Series.number("Lecture 7: Heat")); assertNull(Series.number("The year 1984 explained"))
    }

    @Test fun startsAfterKnownTopics() {
        val l = listOf(v("a", "Physics: Vectors"), v("b", "Physics: Forces"), v("c", "Physics: Energy"))
        assertEquals("b", Series.startAt(l, listOf("Vectors explained"))?.id); assertEquals("a", Series.startAt(l, emptyList())?.id)
    }

    private fun lines(vararg s: String) = s.mapIndexed { i, t -> Cue(i * 60, t) }
    @Test fun clipsAndSavedTime() {
        val full = lines("Planets move around the bright yellow sun slowly", "Gravity pulls apples toward green ground daily", "Comets carry frozen water across empty space")
        val m = mapOf("full" to Film.sight("d", 180, emptyList(), full), "clip" to Film.sight("d", 120, emptyList(), full.take(2)), "own" to Film.sight("d", 120, emptyList(), lines("Volcanoes throw melted rock into cold air", "Lava builds large islands inside warm oceans")))
        assertEquals("clip" to "full", Series.copies(m).single().let { it.clip to it.full }); assertEquals(120 to 120, Series.saves("clip", m)); assertEquals(120 to 0, Series.saves("own", m))
    }

    @Test fun sessionsEndAtChapters() {
        val c = listOf(0, 300, 600, 1500).map { Chapter(it, "c$it") }
        assertEquals(listOf(0..1, 2..2, 3..3), Series.sessions(c, 1800, 10)); assertEquals(listOf(0..3), Series.sessions(c, 1800, 40))
    }

    @Test fun finishDay() {
        val d = LocalDate.of(2026, 12, 25)
        assertEquals(d.plusDays(2), Series.finish(listOf(1200, 600), d) { if (it == d.plusDays(1)) 0 else 15 }); assertNull(Series.finish(listOf(60), d) { 0 })
    }

    @Test fun findsATopicThatComesLater() {
        val l = listOf(v("a", "Chemistry 1 Atoms"), v("b", "Chemistry 2 Bonds"), v("c", "Chemistry 3 Electronegativity"))
        val e = Series.assumes(l) { if (it == "b") listOf(Cue(5, "Remember that electronegativity tells who gets the electron.")) else emptyList() }
        assertEquals("b" to "c", e.single().let { it.at.id to it.later.id })
    }

    @Test fun mergesQueues() {
        val a = listOf(Item("1", "a"), Item("2", "b", must = true)); val b = listOf(Item("3", "c", must = true), Item("1", "a"), Item("4", "d"))
        assertEquals(listOf("2", "3", "1", "4"), Series.merge(a, b).map { it.id })
        assertEquals(listOf(listOf("c"), listOf("a", "b")), Series.moveGroup(listOf(listOf("a", "b"), listOf("c")), 0, 1))
    }

    @Test fun limitsOfAWeek() {
        val week = listOf(v("a", "War"), v("b", "Maths"), v("c", "Art", "Other"))
        assertFalse(Series.inLimits(Series.State(share = 50), week, "prof", "New")); assertTrue(Series.inLimits(Series.State(share = 50), week, "Other", "New"))
        assertFalse(Series.inLimits(Series.State(themes = "war, crime"), week, "Z", "The war of 1812")); assertTrue(Series.inLimits(Series.State(themes = "war", themeMax = 2), week, "Z", "The war of 1812"))
    }

    @Test fun visualAndCounter() {
        assertTrue(Series.visual(listOf(Cue(0, "Look at this diagram here. You can see the arrow.")), 60) > Series.visual(listOf(Cue(0, "Honour is an old idea. People wrote about it.")), 20))
        assertEquals(1, Series.counter(setOf("water"), listOf(Cue(0, "Water expands. This doesn't hold for warm water. Fish swim."))).size)
        assertTrue("magnet" in Series.concepts(listOf(Cue(0, "Hello everyone. A magnet pulls iron. The magnet has poles.")), "Magnet basics"))
    }

    @Test fun losersAndLists() {
        assertEquals(listOf(Triple("Art", 5, 0)), Series.losers(listOf("Maths", "Art"), listOf(1, 1), List(10) { "Maths" }))
        val p = Series.PlayList("p", "P", "d", listOf(Item("1", "A"), Item("2", "B"), Item("3", "C")), listOf(Item("2", "B"), Item("1", "A"), Item("4", "D")))
        val l = Series.listChanges(p); assertEquals("New: D", l[0]); assertEquals("Gone: C", l[1]); assertTrue(l[2].startsWith("New order"))
        assertNotNull(Series.revised(v("a", "Fractions Part 2"), 600, listOf(Triple("n", "Fractions Part 2", 900)))); assertNull(Series.revised(v("a", "Fractions Part 2"), 600, listOf(Triple("n", "Fractions Part 3", 900))))
        assertEquals(listOf(Series.Move("X", "a", "b")), Series.moves(mapOf("X" to "a", "Y" to "a"), mapOf("X" to "b", "Y" to "b"), setOf("X")))
    }
}
