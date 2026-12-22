package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompareTest {
    private val one = Compare.add("", "Mitosis", "Meiosis").first

    @Test fun namesMustBeTwoDifferentOnes() {
        assertNull(Compare.problem("A", "B"))
        assertTrue(Compare.problem("A", " ") != null)
        assertTrue(Compare.problem("Cell", "cell ") != null)
        assertTrue(Compare.problem("Both", "B") != null)
        assertEquals(0L, Compare.add(one, "x", "x").second)
    }

    @Test fun brokenJsonGivesAnEmptyList() {
        listOf("", "[", "{}", "[3]", "[{\"id\":1,\"a\":\"x\"}]").forEach { assertTrue(Compare.all(it).isEmpty()) }
    }

    @Test fun badPointsAreDropped() {
        val d = Compare.all("[{\"id\":1,\"a\":\"x\",\"b\":\"y\",\"p\":[{\"t\":\"ok\",\"w\":1},{\"t\":\"no\",\"w\":7},{\"t\":\" \",\"w\":0},5]}]")
        assertEquals(listOf(Compare.Point("ok", 1)), d[0].points)
    }

    @Test fun pointsAreAddedOnceAndRemoved() {
        var json = Compare.addPoint(one, 1, " Two  cells ", Compare.FIRST)
        json = Compare.addPoint(json, 1, "two cells", Compare.SECOND)
        assertEquals(listOf(Compare.Point("Two cells", Compare.FIRST)), Compare.all(json)[0].points)
        assertTrue(Compare.all(Compare.removePoint(json, 1, "Two cells"))[0].points.isEmpty())
        assertTrue(Compare.all(Compare.delete(json, 1)).isEmpty())
    }

    @Test fun aPartHasALimit() {
        var d = Compare.all(one)[0]
        repeat(Compare.MAX_PER_PART + 5) { d = Compare.with(d, "p$it", Compare.BOTH) }
        assertEquals(Compare.MAX_PER_PART, d.count(Compare.BOTH))
        assertEquals(1, Compare.with(d, "other part", Compare.FIRST).count(Compare.FIRST))
    }

    @Test fun oneCardForEachPoint() {
        var d = Compare.all(one)[0]
        d = Compare.with(d, "Copies DNA", Compare.BOTH)
        d = Compare.with(d, "Four cells", Compare.SECOND)
        val cards = Compare.cards(d)
        assertEquals(2, cards.map { it.first }.distinct().size)
        assertEquals("Both: Mitosis and Meiosis", cards[0].second)
        assertEquals("Meiosis", cards[1].second)
    }
}
