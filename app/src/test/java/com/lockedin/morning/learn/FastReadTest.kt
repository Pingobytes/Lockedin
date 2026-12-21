package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FastReadTest {
    private fun words(s: String) = FastRead.split(s).map { it.text }

    @Test fun splitting() {
        assertTrue(FastRead.split("").isEmpty())
        assertTrue(FastRead.split("  \n\n — ... ").isEmpty())
        assertEquals(listOf("one", "two"), words("  one    two \t "))
        assertEquals(listOf("well—", "known", "up-to-date"), words("well—known up-to-date"))
        assertEquals(listOf("yes", "no"), words("yes - no"))
        assertEquals(FastRead.COMMA, FastRead.split("yes - no")[0].pause)
        assertEquals(listOf("café", "naïve", "东京", "😀"), words("café naïve 东京 😀"))
    }

    @Test fun pauses() {
        val t = FastRead.split("Well, it ends. \"Really?\" then a wrapped\nline\n\nNext")
        assertEquals(FastRead.COMMA, t[0].pause)
        assertEquals(FastRead.SENTENCE, t[2].pause)
        assertEquals(FastRead.SENTENCE, t[3].pause)
        assertEquals(FastRead.NONE, t[6].pause)
        assertEquals(FastRead.PARAGRAPH, t[7].pause)
        assertEquals(FastRead.PARAGRAPH, t.last().pause)
        assertEquals(FastRead.PARAGRAPH, FastRead.split("End.\nNew line")[0].pause)
    }

    @Test fun longWordsAreCut() {
        for (word in listOf("a".repeat(15), "a".repeat(100), "𝔸".repeat(30))) {
            val parts = words(word)
            assertTrue(parts.all { it.length <= FastRead.MAX_WORD })
            assertTrue(parts.dropLast(1).all { it.endsWith("-") })
            assertTrue(parts.none { it.removeSuffix("-").last().isHighSurrogate() })
            assertEquals(word, parts.joinToString("") { it.removeSuffix("-") })
        }
        assertEquals(1, words("a".repeat(FastRead.MAX_WORD)).size)
    }

    @Test fun focusLetter() {
        assertEquals(0, FastRead.focus("a"))
        assertEquals(1, FastRead.focus("the"))
        assertEquals(2, FastRead.focus("reading"))
        assertEquals(3, FastRead.focus("\"reading,\""))
        assertEquals(0, FastRead.focus("..."))
        assertEquals(0, FastRead.focus("😀"))
    }

    @Test fun averageStaysAtTheSpeed() {
        val t = FastRead.split("Photosynthesis is how plants eat. It needs light, water and carbon dioxide.\n\n".repeat(20))
        val mean = FastRead.meanWeight(t)
        for (wpm in listOf(100, 250, 700)) {
            val total = t.sumOf { FastRead.millis(it, wpm, mean) }
            val want = t.size * 60_000L / wpm
            assertTrue("$wpm", total in (want * 98 / 100)..(want * 101 / 100))
        }
        val plain = FastRead.Token("word")
        assertTrue(FastRead.millis(plain.copy(pause = FastRead.SENTENCE), 250, 1f) > FastRead.millis(plain.copy(pause = FastRead.COMMA), 250, 1f))
        assertTrue(FastRead.millis(plain, 250, 1f, 0) > FastRead.millis(plain, 250, 1f, 2))
    }

    @Test fun minutesLeft() {
        assertEquals(4, FastRead.minutesLeft(1000, 0, 250))
        assertEquals(1, FastRead.minutesLeft(1000, 999, 250))
        assertEquals(0, FastRead.minutesLeft(1000, 1000, 250))
        assertEquals(10, FastRead.minutesLeft(1000, 0, 1))
    }

    @Test fun sentenceAroundAWord() {
        val t = FastRead.split("One two. Three four five. Six")
        assertEquals(2..4, FastRead.sentence(t, 3))
        assertEquals(0..1, FastRead.sentence(t, 0))
        assertEquals(IntRange.EMPTY, FastRead.sentence(emptyList(), 0))
    }
}
