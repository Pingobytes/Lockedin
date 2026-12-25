package com.lockedin.morning.learn.way

import org.junit.Assert.*
import org.junit.Test

class WayTest {
    private fun walk(vararg r: String, gap: Long = 1000) = r.foldIndexed(Way.Book()) { i, b, x -> Way.visit(b, x, 1 + i * gap, "") }

    @Test fun wayBackAfterTwoLinks() {
        assertNull(Way.back(walk("desk/draft", "video/a")))
        assertEquals("desk/draft" to 2, Way.back(walk("desk/draft", "video/a", "books")))
        assertNull(Way.back(walk("desk/draft", "video/a", "books", "desk/draft")))
        assertEquals(1, walk("desk/draft", "video/a", "books", "desk/draft").steps.size)
        assertEquals(1, walk("desk/draft", "video/a", "today").steps.size)
    }

    @Test fun oftenNeedsThreeTimes() {
        var b = Way.Book(); var t = 0L
        repeat(3) { listOf("desk/projects", "graph", "today").forEach { r -> t += 1000; b = Way.visit(b, r, t, "") } }
        assertEquals(listOf("graph"), Way.often(b, "desk/projects")); assertEquals(emptyList<String>(), Way.often(b, "graph"))
    }

    @Test fun findsBySaidEffect() {
        assertEquals("desk/comfort", Way.wish("make the letters bigger").first().route)
        assertEquals("desk/access", Way.wish("I am stuck, let me out").first().route)
        assertEquals("settings/NIGHT", Way.wish("later bedtime").first().route)
        assertTrue(Way.wish("photosynthesis").isEmpty())
    }

    @Test fun historyByGoal() {
        assertTrue(Way.fits("study Study done: 25 min", "Study")); assertFalse(Way.fits("card added", "Unlock or leave"))
        assertTrue(Way.fits("gate_open Instagram", "unlock")); assertTrue(Way.fits("anything", ""))
    }

    @Test fun hiddenAreas() { assertFalse(Way.allowed("verbs", setOf("Languages"))); assertTrue(Way.allowed("verbs", emptySet())) }
}
