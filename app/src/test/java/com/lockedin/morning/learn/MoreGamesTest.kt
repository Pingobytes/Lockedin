package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class MoreGamesTest {
    @Test fun tablesQuestionsFitTheTable() {
        for (t in 2..12) {
            val qs = Tables.questions(t, Random(t.toLong()))
            assertEquals(Tables.QUESTIONS, qs.size)
            for (q in qs) { assertTrue(q.a == t || q.b == t); assertTrue(q.a in 2..12 && q.b in 2..12); assertEquals(q.a * q.b, q.answer) }
        }
        val mixed = Tables.questions(Tables.MIXED, Random(5))
        assertEquals(20, mixed.size)
        assertTrue(mixed.map { it.a }.toSet().size > 3)
        assertEquals(4000 + 6000, Tables.total(4000, 2))
    }

    @Test fun capitalsDataIsClean() {
        assertTrue(Capitals.ALL.size >= 80)
        assertEquals(Capitals.ALL.size, Capitals.ALL.map { it.first }.toSet().size)
        assertEquals(Capitals.ALL.size, Capitals.ALL.map { it.second }.toSet().size)
        assertTrue(Capitals.ALL.all { it.first.isNotBlank() && it.second.isNotBlank() })
    }

    @Test fun capitalsRoundHasFourDistinctOptions() {
        for (seed in 0 until 50) {
            val round = Capitals.round(Random(seed.toLong()))
            assertEquals(Capitals.ROUND, round.size)
            assertEquals(Capitals.ROUND, round.map { it.country }.toSet().size)
            for (q in round) {
                assertEquals(4, q.options.toSet().size)
                assertTrue(q.answer in 0..3)
                assertEquals(Capitals.ALL.first { it.first == q.country }.second, q.options[q.answer])
            }
        }
    }

    @Test fun triviaAnswersAreValid() {
        assertTrue(Trivia.ALL.size >= 100)
        assertEquals(Trivia.ALL.size, Trivia.ALL.map { it.text }.toSet().size)
        for (q in Trivia.ALL) {
            assertTrue(q.options.size == 2 || q.options.size == 3)
            assertEquals(q.options.size, q.options.toSet().size)
            assertTrue(q.answer in q.options.indices)
        }
        for (seed in 0 until 30) {
            val round = Trivia.round(Random(seed.toLong()))
            assertEquals(Trivia.ROUND, round.size)
            assertEquals(Trivia.ROUND, round.map { it.text }.toSet().size)
            for (q in round) {
                assertTrue(q.answer in q.options.indices)
                val original = Trivia.ALL.first { it.text == q.text }
                assertEquals(original.options[original.answer], q.options[q.answer])
            }
        }
    }

    @Test fun pairsDealHasEachSymbolTwice() {
        val d = Pairs.deal(Random(3))
        assertEquals(16, d.size)
        for (s in 0 until Pairs.SYMBOLS) assertEquals(2, d.count { it == s })
    }

    @Test fun lightsPressTogglesFiveCells() {
        assertEquals(5, LightsOut.count(LightsOut.press(0, 12)))
        assertEquals(3, LightsOut.count(LightsOut.press(0, 0)))
        assertEquals(4, LightsOut.count(LightsOut.press(0, 2)))
        for (i in 0 until 25) assertEquals(0, LightsOut.press(LightsOut.press(0, i), i))
    }

    @Test fun lightsBoardsAreAlwaysSolvable() {
        for (seed in 0 until 300) {
            val b = LightsOut.make(Random(seed.toLong()))
            assertTrue(LightsOut.count(b) >= 3)
            assertTrue("seed $seed", LightsOut.solvable(b))
        }
    }

    @Test fun slideMergesOnceAndKeepsOrder() {
        assertEquals(listOf(4, 0, 0, 0) to 4, G2048.slide(listOf(2, 2, 0, 0)))
        assertEquals(listOf(4, 4, 0, 0) to 8, G2048.slide(listOf(2, 2, 2, 2)))
        assertEquals(listOf(4, 2, 0, 0) to 4, G2048.slide(listOf(2, 2, 2, 0)))
        assertEquals(listOf(8, 0, 0, 0) to 8, G2048.slide(listOf(0, 4, 0, 4)))
        assertEquals(listOf(2, 4, 2, 4) to 0, G2048.slide(listOf(2, 4, 2, 4)))
        assertEquals(listOf(4, 2, 0, 0) to 4, G2048.slide(listOf(0, 2, 2, 2)))
    }

    @Test fun noDoubleMergeInOneMove() {
        // 2 2 4 -> 4 4 (not 8)
        val (line, gain) = G2048.slide(listOf(2, 2, 4, 0))
        assertEquals(listOf(4, 4, 0, 0), line)
        assertEquals(4, gain)
        val (l2, g2) = G2048.slide(listOf(4, 4, 8, 0))
        assertEquals(listOf(8, 8, 0, 0), l2)
        assertEquals(8, g2)
    }

    @Test fun moveInAllDirections() {
        val b = listOf(
            2, 0, 0, 2,
            0, 0, 0, 0,
            4, 4, 0, 0,
            0, 0, 0, 2,
        )
        val left = G2048.move(b, G2048.Dir.Left)
        assertEquals(listOf(4, 0, 0, 0, 0, 0, 0, 0, 8, 0, 0, 0, 2, 0, 0, 0), left.board)
        assertEquals(12, left.gained)
        assertTrue(left.moved)
        val right = G2048.move(b, G2048.Dir.Right)
        assertEquals(listOf(0, 0, 0, 4, 0, 0, 0, 0, 0, 0, 0, 8, 0, 0, 0, 2), right.board)
        val up = G2048.move(b, G2048.Dir.Up)
        assertEquals(listOf(2, 4, 0, 4, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), up.board)
        assertEquals(4, up.gained)
        val down = G2048.move(b, G2048.Dir.Down)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 4, 4, 0, 4), down.board)
    }

    @Test fun noMoveWhenNothingChanges() {
        val b = listOf(2, 4, 8, 16, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
        val m = G2048.move(b, G2048.Dir.Left)
        assertFalse(m.moved)
        assertEquals(0, m.gained)
        assertEquals(b, m.board)
    }

    @Test fun spawnPutsTwoOrFourOnAnEmptyCell() {
        val r = Random(9)
        var fours = 0
        for (i in 0 until 2000) {
            val b = List(16) { if (it == 7) 0 else 2 }
            val s = G2048.spawn(b, r)
            assertEquals(2 + 0, s[0])
            assertTrue(s[7] == 2 || s[7] == 4)
            if (s[7] == 4) fours++
        }
        assertTrue("fours: $fours", fours in 120..280)
        val full = List(16) { 2 }
        assertEquals(full, G2048.spawn(full, r))
        val s = G2048.start(Random(1))
        assertEquals(2, s.count { it != 0 })
    }

    @Test fun gameOverOnlyWhenNoMoveAndNoMerge() {
        val stuck = listOf(2, 4, 2, 4, 4, 2, 4, 2, 2, 4, 2, 4, 4, 2, 4, 2)
        assertTrue(G2048.over(stuck))
        val canMerge = stuck.toMutableList().also { it[1] = 2 }
        assertFalse(G2048.over(canMerge))
        val gap = stuck.toMutableList().also { it[15] = 0 }
        assertFalse(G2048.over(gap))
        assertFalse(G2048.over(G2048.start(Random(2))))
    }

    @Test fun hangmanMaskAndCounts() {
        assertEquals("_ _ _ _", Hangman.mask("farm", emptySet()))
        assertEquals("_ A _ _", Hangman.mask("farm", setOf('a', 'z')))
        assertEquals(1, Hangman.wrong("farm", setOf('a', 'z')))
        assertFalse(Hangman.won("farm", setOf('f', 'a', 'r')))
        assertTrue(Hangman.won("farm", setOf('f', 'a', 'r', 'm', 'q')))
        assertTrue(Hangman.lost("farm", "qwetyui".toSet()))
        assertFalse(Hangman.lost("farm", "qwetyu".toSet()))
        val w = Hangman.pick(Random(4))
        assertTrue(w in GameWords.ALL && w.length in 4..7)
    }

    @Test fun oddOneGetsHarder() {
        for (l in 1..40) assertTrue(OddOne.gap(l + 1) <= OddOne.gap(l))
        assertEquals(OddOne.MIN_GAP, OddOne.gap(60), 0.0001f)
        assertTrue(OddOne.gap(1) > 0.2f)
        for (l in 1..30) {
            val r = OddOne.make(l, Random(l.toLong()))
            assertTrue(r.side * r.side in 9..16)
            assertTrue(r.odd in 0 until r.side * r.side)
            assertTrue(r.oddValue > r.base && r.oddValue <= 1f)
        }
    }

    @Test fun miniSudokuGridsAreValid() {
        for (seed in 0 until 100) {
            val g = Mini4.solved(Random(seed.toLong()))
            assertTrue("seed $seed", Mini4.valid(g))
            assertEquals(1, Mini4.countSolutions(Mini4.puzzle(g, Random(seed.toLong()))))
        }
    }

    @Test fun miniSudokuPuzzleHasOneSolution() {
        for (seed in 0 until 100) {
            val sol = Mini4.solved(Random(seed.toLong()))
            val p = Mini4.puzzle(sol, Random(seed + 1000L))
            assertEquals(1, Mini4.countSolutions(p))
            assertTrue(p.count { it != 0 } in 6..15)
            assertTrue(p.count { it == 0 } > 0)
            for (i in 0 until 16) if (p[i] != 0) assertEquals(sol[i], p[i])
            assertTrue(Mini4.conflicts(p).isEmpty())
        }
    }

    @Test fun solverCountsSolutionsAndConflicts() {
        assertEquals(1, Mini4.countSolutions(listOf(1, 2, 3, 4, 3, 4, 1, 2, 2, 1, 4, 3, 4, 3, 2, 0)))
        assertEquals(2, Mini4.countSolutions(List(16) { 0 }.toMutableList().also { it[0] = 1 }))
        assertEquals(0, Mini4.countSolutions(listOf(1, 1) + List(14) { 0 }))
        assertEquals(setOf(0, 1), Mini4.conflicts(listOf(1, 1) + List(14) { 0 }))
        assertEquals(setOf(0, 5), Mini4.conflicts(List(16) { 0 }.toMutableList().also { it[0] = 3; it[5] = 3 }))
        assertEquals(setOf(0, 12), Mini4.conflicts(List(16) { 0 }.toMutableList().also { it[0] = 2; it[12] = 2 }))
        assertTrue(Mini4.conflicts(List(16) { 0 }.toMutableList().also { it[0] = 2; it[10] = 2 }).isEmpty())
        assertEquals(listOf(3), Mini4.wrong(listOf(1, 0, 0, 1), listOf(1, 2, 3, 4)))
    }

    @Test fun echoSpeedsUp() {
        assertTrue(Echo.lightMs(10) < Echo.lightMs(1))
        assertEquals(180, Echo.lightMs(100))
        assertEquals(80, Echo.gapMs(100))
    }
}
