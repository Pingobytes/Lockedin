package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VerbsTest {
    @Test fun everyVerbHasSixForms() {
        Verbs.Lang.values().forEach { l ->
            assertEquals(12, l.verbs.size)
            assertEquals(12, l.verbs.map { it.word }.distinct().size)
            l.verbs.forEach { v -> assertEquals(v.word, 6, v.forms.size); assertTrue(v.forms.none { it.isBlank() }) }
        }
    }

    @Test fun answersWithoutAccentsCount() {
        assertEquals(Verbs.Grade.RIGHT, Verbs.grade("  Está ", "está", "él"))
        assertEquals(Verbs.Grade.NO_ACCENTS, Verbs.grade("esta", "está", "él"))
        assertEquals(Verbs.Grade.NO_ACCENTS, Verbs.grade("weiss", "weiß", "ich"))
        assertEquals(Verbs.Grade.RIGHT, Verbs.grade("yo tengo", "tengo", "yo"))
        assertEquals(Verbs.Grade.RIGHT, Verbs.grade("J'ai", "ai", "je"))
        assertEquals(Verbs.Grade.RIGHT, Verbs.grade("sie sind", "sind", "sie (they)"))
        assertEquals(Verbs.Grade.WRONG, Verbs.grade("tiene", "tienes", "tú"))
        assertEquals(Verbs.Grade.WRONG, Verbs.grade("", "a", "il"))
    }

    @Test fun elisionOnlyForFrenchJeBeforeVowel() {
        assertEquals("j’ai", Verbs.joined(Verbs.Lang.FR, 0, "ai"))
        assertEquals("je vais", Verbs.joined(Verbs.Lang.FR, 0, "vais"))
        assertEquals("tu as", Verbs.joined(Verbs.Lang.FR, 1, "as"))
    }

    @Test fun quizHasTenQuestionsWithoutRepeats() {
        repeat(50) { n ->
            val q = Verbs.quiz(Verbs.State(), Verbs.Lang.ES, Random(n))
            assertEquals(10, q.size)
            assertEquals(10, q.map { it.code }.distinct().size)
            assertTrue(q.zipWithNext().none { it.first.verb == it.second.verb })
            assertTrue(q.groupBy { it.verb }.values.all { it.size <= 3 })
        }
    }

    @Test fun missedVerbsComeMoreOften() {
        var s = Verbs.State()
        repeat(20) { s = Verbs.record(s, Verbs.Lang.ES, Verbs.Lang.ES.verbs[3], false) }
        assertEquals(Verbs.MAX_MISSES, s.missed(Verbs.Lang.ES, Verbs.Lang.ES.verbs[3]))
        val random = Random(1)
        val count = (0 until 100).sumOf { Verbs.quiz(s, Verbs.Lang.ES, random).count { it.verb == 3 } }
        assertTrue(count > 180)
    }

    @Test fun rightAnswersClearMisses() {
        val v = Verbs.Lang.FR.verbs[0]
        var s = Verbs.record(Verbs.State(), Verbs.Lang.FR, v, false)
        assertEquals(1, Verbs.weak(s, Verbs.Lang.FR).size)
        assertTrue(Verbs.weak(s, Verbs.Lang.IT).isEmpty())
        s = Verbs.record(s, Verbs.Lang.FR, v, true)
        assertTrue(s.misses.isEmpty())
    }

    @Test fun fourDifferentOptionsWithTheRightOne() {
        Verbs.Lang.values().forEach { l ->
            for (code in 0 until 72) {
                val q = Verbs.Q.of(code)
                val o = Verbs.options(l, q, Random(code))
                assertEquals(4, o.distinct().size)
                assertTrue(l.verbs[q.verb].forms[q.person] in o)
            }
        }
    }

    @Test fun savedStateRoundTripsAndBrokenJsonIsEmpty() {
        val s = Verbs.State(Verbs.Lang.DE, true, mapOf("de:sein" to 2))
        assertEquals(s, Verbs.read(Verbs.write(s)))
        assertEquals(Verbs.State(), Verbs.read(""))
        assertEquals(Verbs.State(), Verbs.read("{oops"))
        assertEquals(Verbs.State(), Verbs.read("[]"))
    }
}
