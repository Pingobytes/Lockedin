package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import java.util.Random

class ExtraGamesTest {
    @Test fun passwordHasLengthAndEveryChosenKind() {
        val r = Random(1)
        for (seed in 0 until 300) {
            val rnd = Random(seed.toLong())
            val lower = r.nextBoolean(); val upper = r.nextBoolean(); val digits = r.nextBoolean(); val symbols = r.nextBoolean()
            val len = 8 + r.nextInt(33)
            val p = Password.make(len, lower, upper, digits, symbols, rnd)
            assertEquals(len, p.length)
            val none = !lower && !upper && !digits && !symbols
            assertEquals(lower || none, p.any { it in Password.LOWER })
            assertEquals(upper, p.any { it in Password.UPPER })
            assertEquals(digits, p.any { it in Password.DIGITS })
            assertEquals(symbols, p.any { it in Password.SYMBOLS })
        }
        val p = Password.make(8, true, true, true, true, SecureRandom())
        assertEquals(8, p.length)
        assertTrue(p.any { it in Password.SYMBOLS } && p.any { it in Password.DIGITS })
    }

    @Test fun entropyAndWords() {
        assertEquals(8 * 6.0, Password.passwordBits(8, 64), 1e-9)
        assertEquals(0.0, Password.passwordBits(10, 0), 0.0)
        assertEquals("weak", Password.strength(39.9))
        assertEquals("fair", Password.strength(40.0))
        assertEquals("fair", Password.strength(59.9))
        assertEquals("strong", Password.strength(60.0))
        assertEquals("strong", Password.strength(79.9))
        assertEquals("very strong", Password.strength(80.0))
        // 8 lower case letters are weak, 16 mixed characters are very strong.
        assertEquals("weak", Password.strength(Password.passwordBits(8, 26)))
        assertEquals("very strong", Password.strength(Password.passwordBits(16, Password.pool(true, true, true, true).length)))
        assertEquals(4 * Math.log(Password.WORDS.size.toDouble()) / Math.log(2.0), Password.passphraseBits(4), 1e-9)
    }

    @Test fun passphraseWordsAreClean() {
        assertTrue(Password.WORDS.size >= 256)
        assertEquals(Password.WORDS.size, Password.WORDS.toSet().size)
        for (w in Password.WORDS) assertTrue("Bad word: $w", w.isNotEmpty() && w.all { it in 'a'..'z' })
        for (n in Password.WORD_COUNTS) {
            val p = Password.passphrase(n, SecureRandom())
            assertEquals(n, p.split("-").size)
            assertTrue(p.split("-").all { it in Password.WORDS })
        }
    }

    @Test fun secretSantaIsAlwaysADerangement() {
        for (n in 3..20) for (seed in 0 until 300) {
            val to = SecretSanta.draw(n, Random(seed.toLong() * 31 + n))
            assertEquals(n, to.size)
            for (i in 0 until n) assertTrue("n=$n seed=$seed: $i gets themself", to[i] != i)
            // Each person gets exactly one gift.
            assertEquals((0 until n).toList(), to.sorted())
        }
    }

    @Test fun secretSantaNames() {
        assertEquals(listOf("Ann", "Bo", "Cy"), SecretSanta.names(" Ann \n\nBo\n  \nCy"))
        assertNotNull(SecretSanta.problem(listOf("A", "B")))
        assertNotNull(SecretSanta.problem(listOf("A", "b", "B")))
        assertNotNull(SecretSanta.problem(List(21) { "N$it" }))
        assertNull(SecretSanta.problem(listOf("A", "B", "C")))
        assertNull(SecretSanta.problem(List(20) { "N$it" }))
    }

    @Test fun typingMath() {
        // 300 correct letters in one minute are 60 words a minute.
        assertEquals(60, Typing.wpm(300, 60_000))
        assertEquals(30, Typing.wpm(75, 30_000))
        assertEquals(0, Typing.wpm(0, 1000))
        assertEquals(0, Typing.wpm(10, 0))
        assertEquals(3, Typing.correct("abcd", "abxd") )
        assertEquals(75, Typing.accuracy("abcd", "abxd"))
        assertEquals(100, Typing.accuracy("abcd", "abcd"))
        assertEquals(0, Typing.accuracy("", ""))
        assertTrue(Typing.SENTENCES.size >= 40)
        assertEquals(Typing.SENTENCES.size, Typing.SENTENCES.toSet().size)
        for (s in Typing.SENTENCES) assertTrue(s.length in 30..80)
    }

    @Test fun readingMath() {
        assertEquals(150, Reading.wpm(150, 60_000))
        assertEquals(300, Reading.wpm(150, 30_000))
        assertEquals(0, Reading.wpm(150, 0))
        assertTrue(Reading.counts(2, 2))
        assertTrue(!Reading.counts(1, 2))
        assertEquals(4, Reading.PASSAGES.size)
        for (p in Reading.PASSAGES) {
            assertTrue("${p.title}: ${Reading.words(p.text)} words", Reading.words(p.text) in 130..180)
            assertEquals(2, p.questions.size)
        }
    }

    @Test fun wouldYouRatherList() {
        val q = WouldYouRather.QUESTIONS
        assertTrue(q.size >= 60)
        assertEquals(q.size, q.toSet().size)
        for ((a, b) in q) assertTrue(a.isNotBlank() && b.isNotBlank() && a != b)
    }
}
