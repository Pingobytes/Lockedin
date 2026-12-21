package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.random.Random

class PartyKitTest {
    private fun clean(name: String, list: List<String>, min: Int) {
        assertTrue("$name has ${list.size}", list.size >= min)
        assertEquals("$name has duplicates", list.size, list.map { it.lowercase() }.toSet().size)
        for (s in list) { assertTrue("$name blank", s.isNotBlank()); assertTrue("$name long: $s", s.length < 100) }
        val bad = Regex("kiss|drunk|beer|wine|sex|naked|underwear|stupid|hate|crush|date\\b|boyfriend|girlfriend|money|password|salary", RegexOption.IGNORE_CASE)
        for (s in list) assertFalse("$name unsafe: $s", bad.containsMatchIn(s))
    }

    @Test fun truthAndDareLists() {
        assertEquals(60, TruthDare.TRUTHS.size); assertEquals(60, TruthDare.DARES.size)
        clean("truths", TruthDare.TRUTHS, 60); clean("dares", TruthDare.DARES, 60)
    }

    @Test fun charadesCategories() {
        assertEquals(6, Charades.CATEGORIES.size)
        for ((n, words) in Charades.CATEGORIES) clean(n, words, 25)
    }

    @Test fun twentyIdeas() {
        assertEquals(40, Twenty.IDEAS.size); clean("ideas", Twenty.IDEAS, 40)
        assertEquals(20, Twenty.left("")); assertEquals(17, Twenty.left("YNY")); assertEquals(0, Twenty.left("Y".repeat(25)))
    }

    @Test fun iceAndNever() {
        val all = IceBreakers.LIGHT + IceBreakers.MEDIUM + IceBreakers.DEEP
        assertEquals(80, all.size); clean("ice", all, 80)
        assertEquals(3, IceBreakers.LEVELS.size)
        assertEquals(70, NeverPrompts.ALL.size); clean("never", NeverPrompts.ALL, 70)
        assertTrue(NeverPrompts.ALL.all { it.startsWith("Never have I ever") })
    }

    @Test fun teamNameLists() {
        clean("adj", TeamNames.ADJECTIVES, 40); clean("nouns", TeamNames.NOUNS, 40)
        for (s in TeamNames.ADJECTIVES + TeamNames.NOUNS) assertFalse("space in $s", ' ' in s)
        val names = TeamNames.make(Random(1))
        assertEquals(12, names.size); assertEquals(12, names.toSet().size)
        assertTrue(names.all(TeamNames::isValid))
        assertFalse(TeamNames.isValid("Mighty")); assertFalse(TeamNames.isValid("Mighty Bananas"))
    }

    @Test fun noRepeatUsesAllBeforeAgain() {
        val rnd = Random(7)
        var used = ""
        var last = -1
        repeat(3) {
            val seen = mutableSetOf<Int>()
            repeat(9) {
                val (i, u) = NoRepeat.next(9, used, rnd)
                assertTrue("repeat $i", seen.add(i)); assertTrue(i != last)
                used = u; last = i
            }
            assertEquals(9, seen.size)
        }
        assertEquals(0, NoRepeat.next(1, "0", rnd).first)
    }

    @Test fun noRepeatIgnoresBadInput() {
        val (i, u) = NoRepeat.next(5, "x,99,-1,2", Random(3))
        assertTrue(i in 0..4 && i != 2); assertEquals("2,$i", u)
    }

    @Test fun bingoOrderHasNoRepeats() {
        for (max in listOf(75, 90)) for (seed in 1..20) {
            val o = Bingo.order(max, Random(seed))
            assertEquals(max, o.size); assertEquals((1..max).toList(), o.sorted())
        }
        assertTrue(Bingo.order(75, Random(1)) != Bingo.order(75, Random(2)))
    }

    @Test fun bingoLetters() {
        assertEquals("B", Bingo.letter(1, 75)); assertEquals("B", Bingo.letter(15, 75)); assertEquals("I", Bingo.letter(16, 75))
        assertEquals("N", Bingo.letter(45, 75)); assertEquals("G", Bingo.letter(60, 75)); assertEquals("O", Bingo.letter(75, 75))
        assertEquals("", Bingo.letter(40, 90))
    }

    @Test fun bottleMapsAngleToPlayer() {
        assertEquals(0, Bottle.player(0.0, 4)); assertEquals(0, Bottle.player(44.9, 4)); assertEquals(1, Bottle.player(45.1, 4))
        assertEquals(1, Bottle.player(90.0, 4)); assertEquals(2, Bottle.player(180.0, 4)); assertEquals(3, Bottle.player(270.0, 4))
        assertEquals(0, Bottle.player(359.0, 4)); assertEquals(0, Bottle.player(-10.0, 4)); assertEquals(3, Bottle.player(-90.0, 4))
        assertEquals(0, Bottle.player(725.0, 4)); assertEquals(0, Bottle.player(123.0, 1))
        for (n in 2..12) for (k in 0 until n) assertEquals(k, Bottle.player(k * 360.0 / n, n))
        for (n in 2..12) for (a in 0 until 3600) assertTrue(Bottle.player(a / 10.0, n) in 0 until n)
    }

    @Test fun bottleTargetTurnsAtLeastTwice() {
        val r = Random(5)
        repeat(200) { val t = Bottle.target(100.0, r); assertTrue(t - 100 in 720.0..2160.0) }
        val ends = (1..50).map { Bottle.target(0.0, Random(it)) % 360 }.toSet()
        assertTrue(ends.size > 20)
    }

    @Test fun fuseAndTicks() {
        repeat(500) { val f = HotPotato.fuse(Random(it)); assertTrue(f in 15_000L..60_000L) }
        val fuse = 30_000L
        var prev = Long.MAX_VALUE
        for (t in 0..30_000 step 500) { val g = HotPotato.tickGap(t.toLong(), fuse); assertTrue(g <= prev); assertTrue(g in 120L..900L); prev = g }
        assertEquals(900L, HotPotato.tickGap(0, fuse)); assertEquals(120L, HotPotato.tickGap(fuse, fuse)); assertEquals(120L, HotPotato.tickGap(fuse * 2, fuse))
    }

    /** Runs the ranker with an oracle: item i has hidden score [score][i]. Higher is better. */
    private fun run(score: List<Int>): Pair<List<Int>, Int> {
        val answers = mutableListOf<Boolean>()
        while (true) when (val s = Ranker.step(score.size, answers)) {
            is Ranker.Step.Ask -> answers += score[s.a] > score[s.b]
            is Ranker.Step.Done -> return s.order to answers.size
        }
    }

    @Test fun rankerMatchesTrueOrderWithFewQuestions() {
        for (n in 1..10) for (seed in 1..60) {
            val score = (0 until n).toList().shuffled(Random(seed * 31 + n))
            val (order, asked) = run(score)
            assertEquals("n=$n seed=$seed", (0 until n).sortedByDescending { score[it] }, order)
            assertTrue("n=$n asked $asked", asked <= Ranker.maxQuestions(n))
            if (n >= 2) assertTrue(asked <= n * ceil(ln(n.toDouble()) / ln(2.0) - 1e-9).toInt())
        }
    }

    @Test fun rankerWorstCaseWithinBound() {
        // A comparator that always prefers the right item or always the left item.
        for (n in 3..10) for (left in listOf(true, false)) {
            val answers = mutableListOf<Boolean>()
            while (true) when (Ranker.step(n, answers)) {
                is Ranker.Step.Ask -> answers += left
                is Ranker.Step.Done -> break
            }
            assertTrue(answers.size <= Ranker.maxQuestions(n))
        }
    }

    @Test fun rankerUndoReplays() {
        val score = listOf(5, 1, 4, 2, 3)
        val first = Ranker.step(5, emptyList()) as Ranker.Step.Ask
        val second = Ranker.step(5, listOf(score[first.a] > score[first.b]))
        assertTrue(second is Ranker.Step.Ask)
        assertEquals(first, Ranker.step(5, emptyList()))
    }

    @Test fun rankerParse() {
        assertEquals(listOf("Tea", "coffee", "Milk"), Ranker.parse("  Tea \n\ncoffee\nCoffee\nTea \n Milk "))
        assertEquals(listOf("Coffee", "Tea"), Ranker.parse("Coffee\n  tea  \nCOFFEE").map { if (it.equals("tea", true)) "Tea" else it })
        assertEquals(Ranker.MAX, Ranker.parse((1..20).joinToString("\n")).size)
        assertEquals("a b", Ranker.parse("a    b").single())
    }
}
