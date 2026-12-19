package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Test

class WalkTest {
    @Test fun missedCardComesBackLater() {
        val s = Walk.mark(listOf(1, 2, 3, 4, 5, 6), emptyMap(), 0, got = false)
        assertEquals(listOf(1, 2, 3, 4, 1, 5, 6), s.queue)
        assertEquals(mapOf(0 to false), s.marks)
    }

    @Test fun missedLastCardComesAgainAndStopsAtTheLimit() {
        var s = Walk.Step(listOf(1), emptyMap<Int, Boolean>())
        repeat(5) { s = Walk.mark(s.queue, s.marks, it, got = false) }
        assertEquals(List(Walk.MAX_ASKS) { 1 }, s.queue)
    }

    @Test fun secondPressAndBadPlaceDoNothing() {
        val s = Walk.mark(listOf(1, 2), emptyMap(), 0, got = true)
        assertEquals(s, Walk.mark(s.queue, s.marks, 0, got = false))
        assertEquals(s, Walk.mark(s.queue, s.marks, 9, got = false))
    }

    @Test fun counts() {
        // 1: known. 2: missed, then known. 3: missed twice. 4: not marked.
        val queue = listOf(1, 2, 3, 4, 2, 3)
        val marks = mapOf(0 to true, 1 to false, 2 to false, 4 to true, 5 to false)
        assertEquals(Walk.Count(cards = 4, first = 1, later = 1, missed = 1, unmarked = 1), Walk.count(queue, marks))
    }
}
