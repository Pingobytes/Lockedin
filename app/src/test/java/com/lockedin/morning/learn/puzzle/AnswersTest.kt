package com.lockedin.morning.learn.puzzle

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class AnswersTest {
    @Test
    fun storiesHaveOneRightMethod() {
        for (seed in 0..400) {
            val l = Story.make(seed)
            assertTrue(l.answer > 0)
            l.methods.drop(1).forEach { assertTrue("$seed ${it.text}", abs(it.value - l.answer) > l.answer * .02) }
            val right = Story.amount(l)
            assertEquals("$seed $right", 2, Story.mark(l, 0, right).points)
            assertEquals(2, Story.mark(l, 0, Story.show(l.answer)).points)
            assertEquals(1, Story.mark(l, 0, Story.show(l.answer * 1.5)).points)
            assertEquals(0, Story.mark(l, 1, right).points)
            assertEquals(0, Story.mark(l, 0, "no idea").points.coerceAtMost(0))
        }
    }

    @Test
    fun storiesAcceptOtherUnits() {
        val trip = Story.make(0)
        assertEquals(2, Story.mark(trip, 0, "${(trip.answer * 1000).toInt()} m").points)
        assertEquals(1, Story.mark(trip, 0, "${trip.answer} kg").points)
        val sale = Story.make(6)
        assertEquals(2, Story.mark(sale, 0, "$" + Story.show(sale.answer)).points)
        val wrong = Story.make(0)
        assertTrue(Story.mark(wrong, 2, Story.show(wrong.methods[2].value)).follows)
    }

    @Test
    fun missingFactsAreAskedFor() {
        val gaps = (0..300).map(Story::gap)
        assertTrue(gaps.count { it.gap < 0 } in 40..120)
        gaps.forEach { g ->
            assertEquals(g.choices.size, g.choices.toSet().size)
            assertEquals(if (g.gap < 0) Story.ENOUGH else "Ask for ${g.level.facts[g.gap].name}.", g.choices[g.right])
        }
    }

    @Test
    fun readingsNeedAFairRange() {
        for (seed in 0..200) {
            val l = Reading.make(seed)
            assertTrue(l.value > l.from && l.value < l.to && l.tenths % 10 != 0)
            val low = l.from + l.tenths / 10 * l.step.toDouble()
            assertEquals(Reading.Fit.Good, Reading.check(l, low, low + l.step))
            assertEquals(Reading.Fit.Narrow, Reading.check(l, l.value, l.value))
            assertEquals(Reading.Fit.Wide, Reading.check(l, l.from.toDouble(), l.to.toDouble()))
            assertEquals(Reading.Fit.Misses, Reading.check(l, l.value + .1 * l.step, l.value + l.step))
        }
    }

    @Test
    fun drawingsHaveOneError() {
        for (seed in 0..400) {
            val l = OneEdit.make(seed)
            assertEquals(1, l.shown.indices.count { l.shown[it] != l.truth[it] })
            assertTrue(l.shown.all { it in 0..l.top })
            assertTrue(OneEdit.fixed(l, l.wrong, l.truth[l.wrong]))
            if (l.kind == OneEdit.Kind.LINE) assertEquals(4, l.shown.toSet().size)
        }
    }

    @Test
    fun proofsAllowEachValidOrder() {
        Proofs.all.forEach { p ->
            assertNull(Proofs.check(p, p.steps.indices.toList()))
            assertNotNull(Proofs.check(p, p.steps.indices.toList() + p.steps.size))
            assertNotNull(Proofs.check(p, p.steps.indices.reversed().toList()))
            assertNotNull(Proofs.check(p, p.steps.indices.drop(1)))
            p.steps.forEachIndexed { i, s -> assertTrue(s.after.all { it < i }) }
        }
        assertNull(Proofs.check(Proofs.all[0], listOf(0, 2, 1, 3, 4)))
        assertEquals(59 * 509, 2 * 3 * 5 * 7 * 11 * 13 + 1)
    }

    @Test
    fun halvesJoinToOneExplanation() {
        TwoHalves.all.forEach { c ->
            val best = c.ideas.map { i -> c.lines.indexOfFirst { it.idea == i } }.toSet()
            assertTrue(TwoHalves.check(c, best).ok)
            val all = TwoHalves.check(c, c.lines.indices.toSet())
            assertEquals(1, all.wrong)
            assertEquals(1, all.twice)
            // Neither answer is complete alone.
            assertTrue(TwoHalves.check(c, c.a.indices.toSet()).missing > 0)
            assertTrue(TwoHalves.check(c, c.b.indices.map { it + c.a.size }.toSet()).missing > 0)
        }
    }

    @Test
    fun writtenSetsAreComplete() {
        WeakStep.all.forEach { assertTrue(it.weak in 1..it.steps.lastIndex) }
        SameIdea.all.forEach { i -> assertEquals(2, i.asks.size); i.asks.forEach { assertEquals(3, it.options.toSet().size) } }
        assertTrue((0..20).map(CausePair::first).toSet().size == 2)
    }
}
