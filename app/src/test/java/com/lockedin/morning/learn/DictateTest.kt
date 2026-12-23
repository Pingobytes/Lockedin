package com.lockedin.morning.learn

import com.lockedin.morning.learn.Dictate.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DictateTest {
    private fun kinds(want: String, typed: String, tag: String = "en-GB") = Dictate.check(want, typed, tag).marks.map { it.kind }

    @Test fun aRightWordIsRight() {
        assertTrue(Dictate.check("necessary", "Necessary ").right); assertTrue(Dictate.check("Do you see?", "do you see").right)
        assertTrue(Dictate.check("J'apprends une nouvelle langue.", "J’apprends une nouvelle langue", "fr-FR").right)
        assertTrue("French puts a space before ?", Dictate.check("Où est la gare ?", "Où est la gare?", "fr-FR").right)
        assertEquals(100, Dictate.check("I believe you.", "I believe you").percent)
    }

    @Test fun youSeeTheLettersThatYouMissed() {
        val m = Dictate.check("necessary", "necesary").marks.single()
        assertEquals(Kind.WRONG, m.kind); assertEquals(1, m.bad.size); assertTrue(m.bad.single() in 4..5)
        assertEquals("a letter too many", emptySet<Int>(), Dictate.check("necessary", "neccessary").marks.single().bad)
        assertEquals(setOf(4), Dictate.check("definitely", "defiitely").marks.single().bad)
        assertEquals("the sign before the word does not move the letters", setOf(1), Dictate.check("¿Qué hora es?", "Ue hora es", "es-ES").marks[0].bad.filter { it == 1 }.toSet())
    }

    @Test fun anAccentIsASmallMistake() {
        assertEquals(listOf(Kind.SMALL, Kind.RIGHT, Kind.RIGHT), kinds("¿Qué hora es?", "que hora es", "es-ES"))
        assertEquals(setOf(3), Dictate.check("¿Qué hora es?", "que hora es", "es-ES").marks[0].bad)
        assertEquals("a German noun has a capital", listOf(Kind.RIGHT, Kind.RIGHT, Kind.RIGHT, Kind.SMALL), kinds("Wo ist der Bahnhof?", "wo ist der bahnhof", "de-DE"))
        assertEquals(listOf(Kind.RIGHT, Kind.RIGHT), kinds("Me llamo", "me Llamo", "es-ES"))
    }

    @Test fun oneMissingWordDoesNotSpoilTheRest() {
        assertEquals(listOf(Kind.RIGHT, Kind.GONE, Kind.RIGHT, Kind.RIGHT), kinds("Blue is my favourite", "Blue my favourite"))
        val r = Dictate.check("The library opens", "The big library opens"); assertEquals(listOf("big"), r.extra); assertFalse(r.right); assertEquals(75, r.percent)
        assertEquals(listOf(Kind.GONE, Kind.GONE), kinds("Hello there", "")); assertEquals(0, Dictate.check("Hello there", "").percent)
        assertEquals(listOf(Kind.RIGHT, Kind.WRONG, Kind.RIGHT), kinds("Quisiera un café", "Quisiera in café", "es-ES"))
    }

    @Test fun yourListTakesWhatYouPaste() {
        assertEquals(listOf("cat", "dog", "ice cream"), Dictate.split("cat, dog, ice cream")); assertEquals(listOf("cat", "dog"), Dictate.split("1. cat\n2) dog\n\n"))
        assertEquals(listOf("First, we eat.", "Then we go."), Dictate.split("- First, we eat.\n• Then we go.")); assertEquals(listOf("When the bell rang, we all went home"), Dictate.split("When the bell rang, we all went home"))
        assertEquals(100, Dictate.split((1..140).joinToString("\n") { "word$it" }).size)
    }

    @Test fun aMistakeStaysUntilYouWriteItRight() {
        val l = Dictate.Line("rhythm", "en-GB", "Dance to the rhythm."); val m = Dictate.Line("weird", "en-GB")
        var s = Dictate.mark("", l, false); s = Dictate.mark(s, m, false); s = Dictate.mark(s, l, false)
        assertEquals(listOf(l, m), Dictate.again(s)); assertEquals(listOf(m), Dictate.again(Dictate.mark(s, l, true))); assertEquals("", Dictate.mark(Dictate.mark(s, l, true), m, true))
        assertEquals("rhythm. Dance to the rhythm. rhythm.", l.say); assertEquals("weird", m.say)
    }

    @Test fun theWordListsAreGood() {
        Dictate.WORDS.forEach { set ->
            assertTrue(set.id, set.lines.size >= 20); assertEquals(set.id, set.lines.size, set.lines.map { it.text }.distinct().size)
            set.lines.forEach { assertTrue("${it.text} is not in its sentence", it.more.contains(it.text, true) && it.more.last() in ".?") }
            assertEquals(Dictate.ROUND, Dictate.round(set, Random(1)).distinct().size)
        }
        assertEquals(7, Dictate.LANGUAGES.size)
    }
}
