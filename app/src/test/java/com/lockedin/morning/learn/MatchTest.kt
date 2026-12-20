package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchTest {
    private fun cards(n: Int) = (1L..n).map { Match.Pair(it, "Question $it", "Answer $it") }

    @Test fun onlyShortCardsWithOwnAnswersPlay() {
        assertFalse(Match.fits("x".repeat(Match.MAX_QUESTION + 1), "a"))
        assertFalse(Match.fits("q", "a".repeat(Match.MAX_ANSWER + 1)))
        assertFalse(Match.fits("Which of these is red?", "a"))
        assertFalse(Match.fits("q", "a\nb"))
        assertTrue(Match.fits("q", "a"))
        val same = cards(5) + Match.Pair(9, "Other", " answer 1 ")
        assertFalse(Match.enough(same))
        assertNull(Match.round(same))
        assertTrue(Match.enough(cards(6)))
    }

    @Test fun roundAndTiles() {
        val round = Match.round(cards(20), kotlin.random.Random(1))!!
        assertEquals(6, round.map { it.id }.distinct().size)
        val tiles = Match.tiles(round, 7)
        assertEquals(12, tiles.size)
        assertEquals(tiles, Match.tiles(round, 7))
        val q = tiles.first { it.question }
        assertTrue(Match.isPair(q, tiles.first { !it.question && it.id == q.id }))
        assertFalse(Match.isPair(q, q))
        assertFalse(Match.isPair(q, tiles.first { !it.question && it.id != q.id }))
    }

    @Test fun bestTimeIsTheLowest() {
        assertEquals(500L, Match.best(0, 500))
        assertEquals(400L, Match.best(500, 400))
        assertEquals(400L, Match.best(400, 500))
        assertFalse(Match.isNewBest(400, 400))
        assertEquals("1:02.3", Match.clock(62_345))
    }
}
