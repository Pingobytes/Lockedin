package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class FamilyKitTest {
    @Test fun moneyTextsAndCents() {
        assertEquals(1250, Fam.cents("12.50")); assertEquals(350, Fam.cents("3,5")); assertEquals(500, Fam.cents("5")); assertEquals(5, Fam.cents(".05"))
        assertNull(Fam.cents("")); assertNull(Fam.cents("a")); assertNull(Fam.cents("1.234")); assertNull(Fam.cents("1.2.3")); assertNull(Fam.cents("-4")); assertNull(Fam.cents("999999999"))
        assertEquals("12.50", Fam.money(1250)); assertEquals("-0.05", Fam.money(-5)); assertEquals("0.00", Fam.money(0))
        assertEquals("an owl", Fam.a("owl")); assertEquals("a fox", Fam.a("fox"))
        assertEquals("a b", Fam.clean("  a|\n b ", 10))
    }

    @Test fun starsGridCountAndCaps() {
        var goals = Stars.add(emptyList(), "Tidy room", 5)
        assertEquals(1, goals.size)
        var g = goals[0]
        g = Stars.toggle(g, 100); g = Stars.toggle(g, 98); g = Stars.toggle(g, 90)
        assertEquals(listOf(false, false, false, false, true, false, true), Stars.grid(g, 100)) // days 94..100
        assertEquals(3, Stars.count(g)); assertEquals(2, Stars.toGo(g)); assertFalse(Stars.done(g))
        g = Stars.toggle(g, 100)
        assertEquals(2, Stars.count(g))
        // 60 days of history at most: the oldest go first.
        var big = Stars.Goal("x", 10, emptySet())
        for (d in 1L..80L) big = Stars.toggle(big, d)
        assertEquals(60, big.days.size); assertEquals(21L, big.days.min()); assertEquals(80L, big.days.max())
        // At most 6 goals.
        repeat(10) { goals = Stars.add(goals, "g$it", 3) }
        assertEquals(6, goals.size)
        assertEquals(goals, Stars.read(Stars.write(goals)))
        assertEquals(g, Stars.read(Stars.write(listOf(g)))[0])
        assertEquals(emptyList<Stars.Goal>(), Stars.read("garbage"))
        assertEquals(1, Stars.add(emptyList(), "A", 0).first().target)
        assertTrue(Stars.add(emptyList(), "   ", 3).isEmpty())
        assertTrue(Stars.done(Stars.Goal("a", 2, setOf(1L, 2L))))
    }

    @Test fun jarPointsRewardsAndHistory() {
        var s = PointJar.addReward(PointJar.State(), "Ice cream", 10)
        s = PointJar.addReward(s, "Movie night", 25)
        assertEquals(2, s.rewards.size)
        assertEquals(s, PointJar.addReward(s, "", 5)); assertEquals(s, PointJar.addReward(s, "Free", 0))
        s = PointJar.change(s, 12, "Tidy room")
        assertEquals(12, s.points); assertTrue(PointJar.canBuy(s, 0)); assertFalse(PointJar.canBuy(s, 1))
        assertEquals(0.48f, PointJar.level(s), 0.001f)
        assertEquals(s, PointJar.buy(s, 1))
        s = PointJar.buy(s, 0)
        assertEquals(2, s.points); assertEquals(-10, s.history[0].delta); assertEquals("Got: Ice cream", s.history[0].note)
        assertEquals(s, PointJar.change(s, -3, "too much")) // never below 0
        repeat(30) { s = PointJar.change(s, 1, "n$it") }
        assertEquals(20, s.history.size); assertEquals("n29", s.history[0].note)
        assertEquals(s, PointJar.read(PointJar.write(s)))
        assertEquals(1f, PointJar.level(PointJar.State(points = 500)), 0f)
        assertEquals(0.5f, PointJar.level(PointJar.State(points = 25)), 0f) // no reward: top is 50
        assertEquals(1, PointJar.removeReward(s, 0).rewards.size)
        assertEquals(PointJar.State(), PointJar.read("nonsense"))
    }

    @Test fun readingTotalsAndStreak() {
        val today = 20_000L // a Wednesday? Monday = floorMod(day + 3, 7) == 0
        val monday = ReadLog.weekStart(today)
        assertEquals(0L, Math.floorMod(monday + 3, 7L)); assertTrue(today - monday in 0..6)
        var l = emptyList<ReadLog.Entry>()
        l = ReadLog.add(l, monday - 1, "Old", 50)
        l = ReadLog.add(l, today, "Frog and Toad", 15)
        l = ReadLog.add(l, today, "  ", 5)
        assertEquals("A book", l[0].title)
        assertEquals(20, ReadLog.weekMinutes(l, today))
        assertEquals(l, ReadLog.add(l, today, "Zero", 0))
        // Streak: today, yesterday, the day before.
        val s = ReadLog.add(ReadLog.add(ReadLog.add(emptyList(), 10, "a", 5), 9, "b", 5), 8, "c", 5)
        assertEquals(3, ReadLog.streak(s, 10)); assertEquals(3, ReadLog.streak(s, 11)); assertEquals(0, ReadLog.streak(s, 12))
        assertEquals(0, ReadLog.streak(emptyList(), 5))
        // 100 entries at most.
        var many = emptyList<ReadLog.Entry>()
        repeat(130) { many = ReadLog.add(many, it.toLong(), "b$it", 1) }
        assertEquals(100, many.size); assertEquals(129L, many[0].day)
        assertEquals(many, ReadLog.read(ReadLog.write(many)))
        assertEquals(600, ReadLog.add(emptyList(), 1, "x", 9999)[0].minutes)
    }

    @Test fun allowanceBalanceAndGoal() {
        var s = Allowance.State(child = "Sam", weekly = 500, goalName = "Bike", goal = 2000)
        s = Allowance.add(s, 500, 1, "Weekly")
        s = Allowance.add(s, -150, 2, "Sweets")
        s = Allowance.add(s, 0, 3, "none")
        assertEquals(2, s.lines.size); assertEquals(350L, Allowance.balance(s))
        assertEquals(0.175f, Allowance.progress(s), 0.0001f)
        assertEquals(0f, Allowance.progress(s.copy(goal = 0)), 0f)
        s = Allowance.add(s, -900, 4, "overspent")
        assertEquals(-550L, Allowance.balance(s)); assertEquals(0f, Allowance.progress(s), 0f)
        assertEquals(s, Allowance.read(Allowance.write(s)))
        repeat(150) { s = Allowance.add(s, 1, 5, "x") }
        assertEquals(100, s.lines.size)
        assertEquals(Allowance.State(), Allowance.read("junk"))
    }

    @Test fun choresAreFair() {
        val r = Random(7)
        for (people in 1..7) for (chores in 0..20) {
            val p = List(people) { "P$it" }; val c = List(chores) { "C$it" }
            val out = FairChores.assign(p, c, r)
            assertEquals(people, out.size)
            val sizes = out.map { it.size }
            assertTrue("$people $chores $sizes", sizes.max() - sizes.min() <= 1)
            assertEquals(c.sorted(), out.flatten().sorted())
        }
        assertTrue(FairChores.assign(emptyList(), listOf("a"), r).isEmpty())
        // The extra chores do not always go to the same person.
        val firsts = (1..60).map { FairChores.assign(listOf("A", "B", "C"), listOf("x"), Random(it.toLong())).indexOfFirst { l -> l.isNotEmpty() } }.toSet()
        assertEquals(setOf(0, 1, 2), firsts)
    }

    @Test fun timerFractionAndLabel() {
        assertEquals(0.5f, KidTimer.fraction(30_000, 60_000), 0f); assertEquals(0f, KidTimer.fraction(5, 0), 0f); assertEquals(1f, KidTimer.fraction(90, 60), 0f)
        assertEquals("12:05", KidTimer.label(725_000)); assertEquals("0:01", KidTimer.label(1)); assertEquals("0:00", KidTimer.label(-5)); assertEquals("5:00", KidTimer.label(300_000))
        assertEquals(listOf(5, 10, 15, 30), KidTimer.PRESETS)
    }

    @Test fun storiesAreShortAndCalm() {
        for (l in listOf(Bedtale.HEROES, Bedtale.PLACES, Bedtale.HELPERS, Bedtale.PROBLEMS)) { assertTrue(l.size >= 12); assertEquals(l.size, l.distinct().size) }
        assertTrue(Bedtale.PLACES.all { it.startsWith("the ") })
        assertEquals(Bedtale.PROBLEMS.size, Bedtale.PROBLEMS.map { it.label }.distinct().size)
        val r = Random(3)
        repeat(300) {
            val story = Bedtale.story(r.nextInt(Bedtale.HEROES.size), r.nextInt(Bedtale.PLACES.size), r.nextInt(Bedtale.HELPERS.size), r.nextInt(Bedtale.PROBLEMS.size), r)
            assertTrue(story.size in 8..10)
            for (s in story) {
                assertTrue(s, s.endsWith(".")); assertFalse(s, "  " in s); assertFalse(s, Regex("\\ba [aeio]").containsMatchIn(s)); assertFalse(s, "$" in s)
            }
            assertTrue(story.last().contains("sleep") || story.last().contains("slept"))
        }
        val a = Bedtale.story(0, 1, 2, 3, Random(5)); val b = Bedtale.story(0, 1, 2, 3, Random(5))
        assertEquals(a, b)
    }

    @Test fun spyPrompts() {
        assertEquals(60, ISpy.LOOKS.size); assertEquals(60, ISpy.LOOKS.distinct().size)
        assertEquals(20, ISpy.LETTERS.size); assertEquals(20, ISpy.LETTERS.distinct().size)
        assertTrue(ISpy.LOOKS.contains("something red") && ISpy.LOOKS.contains("something round"))
        // No repeats until all are used.
        val r = Random(1); var used = ""; val seen = mutableSetOf<Int>()
        repeat(ISpy.LOOKS.size) { val (i, u) = NoRepeat.next(ISpy.LOOKS.size, used, kotlin.random.Random(1)); assertTrue(seen.add(i)); used = u }
    }

    @Test fun huntsHaveEnoughItems() {
        assertEquals(4, Scavenger.ITEMS.size)
        for (l in Scavenger.ITEMS) { assertTrue(l.size >= 20); assertEquals(l.size, l.distinct().size) }
        val r = Random(2)
        for (k in 0..3) repeat(50) {
            val h = Scavenger.pick(k, r)
            assertEquals(12, h.size); assertEquals(12, h.distinct().size); assertTrue(Scavenger.ITEMS[k].containsAll(h))
        }
    }

    @Test fun feelingsAreComplete() {
        val names = listOf("Happy", "Sad", "Angry", "Scared", "Excited", "Tired", "Worried", "Proud", "Calm", "Silly", "Lonely", "Surprised")
        assertEquals(names, Feelings.ALL.map { it.name })
        for (f in Feelings.ALL) { assertTrue(f.tries.size in 2..3); assertTrue(f.line.isNotBlank()); assertEquals(f.tries.size, f.tries.distinct().size) }
    }
}
