package com.lockedin.morning.learn.ease

import org.junit.Assert.*
import org.junit.Test

class EaseTest {
    private fun f(s: String) = Ease.formulas(s).map { s.substring(it).trim() }

    @Test fun findsFormulasOnly() {
        assertEquals(listOf("E = mc²"), f("Einstein wrote E = mc² in a letter."))
        assertEquals(1, f("Solve 3x + 4 = 10 now").size)
        assertEquals(emptyList<String>(), f("Use tea and/or milk on 3/4/2026, or C++."))
    }

    @Test fun voiceSpelling() {
        assertEquals("shuh-vawn met Siobhans", Ease.spoken("Siobhan met Siobhans", mapOf("Siobhan" to "shuh-vawn")))
        assertEquals("a implies b", Ease.spoken("a ⇒ b", mapOf("⇒" to "implies")))
    }

    @Test fun simpleWordsKeepTerms() {
        assertEquals("Say how good or bad the photosynthesis model", Ease.plain("Evaluate the photosynthesis model"))
        assertNull(Ease.plain("Find the mass")); assertNull(Ease.plain("The hypothesis", setOf("hypothesis")))
    }

    @Test fun scanGoesRound() { assertEquals(0, Ease.scan(2, 3)); assertEquals(0, Ease.scan(-1, 3)); assertEquals(-1, Ease.scan(0, 0)) }

    @Test fun layoutProblems() {
        fun b(n: String, l: Float, t: Float, r: Float, d: Float, tap: Boolean = true, cut: Boolean = false) = Ease.Box(n, l, t, r, d, tap, cut)
        assertEquals(emptyList<String>(), Ease.clipped(listOf(b("ok", 0f, 0f, 100f, 100f), b("in", 10f, 10f, 90f, 90f, tap = false)), 400f, 96f))
        assertEquals(4, Ease.clipped(listOf(b("a", 0f, 0f, 100f, 100f), b("b", 50f, 0f, 150f, 100f), b("c", 350f, 200f, 450f, 300f), b("d", 0f, 400f, 20f, 500f), b("e", 0f, 600f, 90f, 610f, false, true)), 400f, 96f).size)
    }

    @Test fun stagesFeelDifferent() { val l = listOf("Picking", "Video", "Quiz", "Explain", "Done").map { Ease.pattern(it).toList() }; assertEquals(5, l.distinct().size) }
}
