package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class BrainGamesTest {
    @Test fun scoresKeepTheBest() {
        var s = Scores.best("", "a", 5)
        s = Scores.best(s, "a", 3)
        s = Scores.best(s, "t", 900, lowerWins = true)
        s = Scores.best(s, "t", 1200, lowerWins = true)
        s = Scores.best(s, "t", 700, lowerWins = true)
        assertEquals(5, Scores.get(s, "a"))
        assertEquals(700, Scores.get(s, "t"))
        assertNull(Scores.get(s, "none"))
        assertEquals(301, Reaction.average(listOf(300, 300, 301, 301, 301)))
    }

    @Test fun slidingPuzzleCanAlwaysBeSolved() {
        val r = Random(1)
        for (w in listOf(3, 4)) repeat(500) {
            val t = Slide.shuffle(w, r)
            assertEquals((0 until w * w).toList(), t.sorted())
            assertTrue(Slide.solvable(t, w))
            assertFalse(Slide.solved(t))
        }
        assertFalse(Slide.solvable(listOf(2, 1, 3, 4, 5, 6, 7, 8, 0), 3))
        assertFalse(Slide.solvable((1..13).toList() + listOf(15, 14, 0), 4))
        // Every state that legal moves reach is solvable.
        var t = Slide.goal(4)
        repeat(500) { t = Slide.move(t, 4, r.nextInt(16)).first; assertTrue(Slide.solvable(t, 4)) }
    }

    @Test fun slidingMovesAWholeLine() {
        val (t, n) = Slide.move(Slide.goal(3), 3, 6)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 0, 7, 8), t)
        assertEquals(2, n)
        assertEquals(0, Slide.move(t, 3, 1).second)
        assertTrue(Slide.solved(Slide.move(t, 3, 8).first))
    }

    @Test fun sumsHaveWholeAnswers() {
        val r = Random(2)
        for (level in 0..2) repeat(2000) {
            val s = Sums.make(level, r)
            assertTrue(s.answer >= 0)
            when (s.sign) {
                '+' -> assertEquals(s.answer, s.a + s.b)
                '-' -> assertEquals(s.answer, s.a - s.b)
                '×' -> assertEquals(s.answer, s.a * s.b)
                else -> { assertEquals(0, s.a % s.b); assertEquals(s.answer, s.a / s.b) }
            }
        }
    }

    @Test fun wordsAndAnagrams() {
        val w = GameWords.ALL
        assertTrue(w.size >= 300)
        assertEquals(w.size, w.toSet().size)
        assertTrue(w.all { x -> x.length in 4..7 && x.all { it in 'a'..'z' } })
        val r = Random(3)
        w.forEach { val m = Scramble.mix(it, r); assertNotEquals(it, m); assertEquals(it.toList().sorted(), m.toList().sorted()) }
        assertTrue(Scramble.accepts("post", "stop"))
        assertTrue(Scramble.accepts("post", "post"))
        assertFalse(Scramble.accepts("post", "tops"))
        assertFalse(Scramble.accepts("post", "star"))
    }

    @Test fun noughtsWinsAndDraws() {
        assertEquals('X', Noughts.result("XXXOO...."))
        assertEquals('O', Noughts.result("X.OXO.O.X"))
        assertEquals('=', Noughts.result("XOXXOOOXX"))
        assertNull(Noughts.result(Noughts.EMPTY))
        assertEquals('O', Noughts.turn("X........", 'X'))
        assertEquals(2, Noughts.perfect("XX.OO....", 'X', Random(1)))
        assertEquals(2, Noughts.perfect("XX..O....", 'O', Random(1)))
    }

    @Test fun hardPhoneNeverLoses() {
        val r = Random(4)
        // Every line of play by a person, against the perfect player, with either side first.
        fun play(b: String, turn: Char) {
            val res = Noughts.result(b)
            if (res != null) { assertNotEquals('X', res); return }
            if (turn == 'O') play(Noughts.put(b, Noughts.perfect(b, 'O', r), 'O'), 'X')
            else b.indices.filter { b[it] == '.' }.forEach { play(Noughts.put(b, it, 'X'), 'O') }
        }
        play(Noughts.EMPTY, 'X')
        play(Noughts.EMPTY, 'O')
    }

    @Test fun minesFirstTapIsSafe() {
        val r = Random(5)
        for (first in 0 until 64) repeat(20) {
            val m = Mines.place(first, r)
            assertEquals(Mines.COUNT, Mines.size(m))
            assertFalse(Mines.has(m, first))
            assertEquals(0, Mines.near(m, first))
            val o = Mines.open(m, 0L, 0L, first)
            assertTrue(Mines.size(o) > 1)
            assertFalse(Mines.lost(m, o))
        }
    }

    @Test fun minesWinAndLose() {
        val m = Mines.place(0, Random(6))
        var o = 0L
        (0 until 64).filter { !Mines.has(m, it) }.forEach { o = Mines.open(m, o, 0L, it) }
        assertTrue(Mines.won(m, o))
        val boom = (0 until 64).first { Mines.has(m, it) }
        assertTrue(Mines.lost(m, Mines.open(m, 0L, 0L, boom)))
        assertEquals(0L, Mines.open(m, 0L, Mines.flip(0L, boom), boom))
        assertEquals(3, Mines.around(0).size)
        assertEquals(8, Mines.around(9).size)
    }

    @Test fun otherGames() {
        val r = Random(7)
        var last: ColourTrap.Card? = null
        repeat(500) { val c = ColourTrap.next(r, last); assertNotEquals(last, c); assertTrue(c.ink in 0..3 && c.word in 0..3); last = c }
        assertEquals(0, ColourTrap.score(0, false))
        assertEquals(3, ColourTrap.score(2, true))
        assertEquals((1..25).toList(), Hunt.shuffle(r).sorted())
        assertEquals(7, NumberMemory.digits(7, r).length)
        val seq = PatternGame.grow(PatternGame.grow("", r), r)
        assertEquals(2, seq.length)
        assertTrue(PatternGame.onTrack(seq, seq.take(1)))
        assertFalse(PatternGame.onTrack(seq, seq + "0"))
    }
}
