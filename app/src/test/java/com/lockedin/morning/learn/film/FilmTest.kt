package com.lockedin.morning.learn.film

import com.lockedin.morning.learn.Workflows.Cue
import com.lockedin.morning.learn.film.Film.Chapter
import org.junit.Assert.*
import org.junit.Test

class FilmTest {
    @Test fun chaptersFromDescription() {
        val l = Film.chapters("Hello\n0:00 Start\n2:05 - Forces | see why things fall\n(1:02:03) The end\nPrice 3:4")
        assertEquals(listOf(0, 125, 3723), l.map { it.sec }); assertEquals("Start", l[0].title)
        assertTrue(Film.chapters("At 3:15 we eat").isEmpty())
        val r = Film.read(Film.text(listOf(Chapter(0, "A", "Know A"), Chapter(61, "B"))))
        assertEquals(listOf(Chapter(0, "A", "Know A"), Chapter(61, "B")), r)
    }

    @Test fun goalOfAChapter() {
        val cues = listOf(Cue(0, "Hi all. Today we will see why ice floats."), Cue(60, "Water is dense and heavy stuff."))
        val l = listOf(Chapter(0, "Ice"), Chapter(60, "Water"))
        assertEquals("Today we will see why ice floats.", Film.goal(l, 0, cues, 100)); assertEquals("Water is dense and heavy stuff.", Film.goal(l, 1, cues, 100))
    }

    @Test fun captionsStay() {
        val c = listOf(Cue(10, "One two three four five."), Cue(40, "Next."))
        assertEquals("One two three four five.", Film.now(c, 14.0, 4)?.text); assertNull(Film.now(c, 20.0, 4)); assertNotNull(Film.now(c, 20.0, 10)); assertNull(Film.now(c, 5.0, 4))
    }

    @Test fun silentParts() = assertEquals(listOf(12 to 28), Film.silent(listOf(Cue(10, "Look at this."), Cue(40, "word ".repeat(40))), 58))

    @Test fun examplesOnce() {
        val c = listOf(Cue(0, "For example a red ball falls down."), Cue(30, "Imagine the red ball falls again."), Cue(60, "Suppose a train leaves Paris."))
        assertEquals(listOf(0, 60), Film.examples(c).map { it.sec }); assertEquals(1, Film.examples(c, 10).size)
    }

    @Test fun numbers() {
        assertTrue(Film.clash("The rope is 5 metres", "5 cm").startsWith("The same number")); assertTrue(Film.clash("5 km", "5000 m").contains("same amount"))
        assertTrue(Film.clash("15 people", "50 people").contains("sound")); assertEquals("", Film.clash("5 metres", "5 m"))
        assertEquals(1, Film.risky(listOf(Cue(0, "It takes fifteen minutes."), Cue(9, "We are here."))).size)
    }

    @Test fun fixesWholeWords() = assertEquals("The Euler rule, not oilers", Film.fix("The oiler rule, not oilers", mapOf("oiler" to "Euler")))

    @Test fun doubtfulNames() { val l = Film.doubtful(listOf(Cue(0, "We thank Kepler today. Then photosynthesis starts."))); assertTrue("Kepler" in l && "photosynthesis" in l && "Then" !in l) }

    @Test fun whatChanged() {
        val a = listOf(Cue(0, "Planets move around the bright yellow sun slowly."), Cue(60, "Gravity pulls apples toward the green ground daily."))
        val b = a + Cue(120, "Comets carry frozen water across empty dark space.")
        val o = Film.sight("d", 120, listOf(Chapter(0, "Sun")), a); val n = Film.sight("e", 180, listOf(Chapter(0, "Sun"), Chapter(120, "Comets")), b)
        val l = Film.changes(o, n)
        assertEquals(listOf("It is now 1:00 longer.", "New chapters: Comets.", "New words in 2:00–3:00."), l); assertTrue(Film.changes(o, o).isEmpty())
    }
}
