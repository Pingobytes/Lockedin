package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SprintTest {
    @Test fun needsFiveCards() {
        assertFalse(Sprint.enough(4))
        assertTrue(Sprint.enough(5))
    }

    @Test fun deckHasEachCardOnce() {
        val d = Sprint.deck(listOf(1L, 2L, 3L, 4L, 5L, 5L), kotlin.random.Random(3))
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), d.sorted())
        assertEquals(Sprint.MAX_CARDS, Sprint.deck((1L..500L).toList()).size)
    }

    @Test fun clockAndBest() {
        assertEquals(59_900L, Sprint.tick(60_000, 100))
        assertEquals(0L, Sprint.tick(50, 100))
        assertEquals(60_000L, Sprint.tick(60_000, -5))
        assertEquals(1, Sprint.seconds(1))
        assertEquals(0, Sprint.seconds(0))
        assertEquals(7, Sprint.best(7, 3))
        assertTrue(Sprint.isNewBest(3, 4))
        assertFalse(Sprint.isNewBest(3, 3))
    }
}
