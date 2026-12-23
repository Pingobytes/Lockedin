package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CastTest {
    private val names = "Sarah" to "James"
    private val cards = (1..9).map { "Question $it?" to "Answer $it" }

    @Test fun `each card is asked by one person and answered by the other`() {
        val s = Cast.fromCards("Biology", cards, names, 4)
        cards.forEach { (q, a) -> val i = s.indexOfFirst { q in it.text }; assertTrue(q, i > 0); assertEquals(0, s[i].host); assertEquals(4350, s[i].rest); assertEquals(1, s[i + 1].host); assertTrue(s[i + 1].text, "$a." in s[i + 1].text) }
        assertTrue(s.all { it.text.isNotBlank() }); assertEquals("Hello", s.first().chapter); assertEquals(cards.size + 2, s.count { it.chapter.isNotEmpty() })
    }
    @Test fun `earlier cards come back, and never the one that you just heard`() {
        val s = Cast.fromCards("Biology", (1..21).map { "Q$it?" to "A$it" }, names, 0).filter { it.host == 0 }.mapNotNull { Regex("Q(\\d+)\\?").find(it.text)?.groupValues?.get(1)?.toInt() }
        assertEquals(26, s.size); assertEquals((1..21).toSet(), s.toSet()); assertTrue("$s", s.zipWithNext().all { (a, b) -> a != b }); assertTrue(s.groupBy { it }.values.all { it.size <= 2 })
    }
    @Test fun `one card, no card and a gap`() {
        assertEquals(emptyList<Cast.Say>(), Cast.fromCards("X", listOf("" to "a", "??" to "b"), names, 3)); assertTrue(Cast.fromCards("X", cards.take(1), names, 3).any { "one question." in it.text })
        assertTrue(Cast.fromCards("X", listOf("The ____ pumps blood" to "heart"), names, 3).any { "The blank pumps blood." in it.text })
    }

    private val note = """
        The heart
        The heart is a pump with four chambers. It beats about 100,000 times a day. Dr. smith wrote this. It never rests.
        The right side sends blood to the lungs.
        The lungs
        In the lungs, the blood takes oxygen. Then it goes back to the heart.
    """.trimIndent()
    @Test fun `notes become turns with chapters and a second look`() {
        val s = Cast.fromText("The body", note, emptyList(), names)
        assertEquals(listOf("Hello", "The heart", "The lungs", "One more time", "The end"), s.map { it.chapter }.filter { it.isNotEmpty() })
        val said = s.joinToString(" ") { it.text }; for (w in listOf("100,000 times", "Dr. smith wrote this", "takes oxygen", "back to the heart")) assertTrue(w, w in said)
        assertEquals(2, s.count { "four chambers" in it.text }); assertTrue(s.map { it.host }.toSet() == setOf(0, 1)); assertTrue(s.all { it.text.length < 330 })
    }
    @Test fun `the points of a lesson come at the end`() = assertTrue(Cast.fromText("The body", note, listOf("Valves stop the blood", "The left side is stronger"), names).takeLast(4).map { it.text }.containsAll(listOf("Valves stop the blood.", "The left side is stronger.")))
    @Test fun `a list of short lines is read, and empty text gives nothing`() {
        val s = Cast.fromText("Shopping", "Milk\nBread\nTwo eggs\nCheese", emptyList(), names); val said = s.joinToString(" ") { it.text }; assertTrue(said, listOf("Milk", "Bread", "Two eggs", "Cheese").all { it in said })
        assertEquals(emptyList<Cast.Say>(), Cast.fromText("X", " \n--\n", emptyList(), names))
    }

    @Test fun `the talk of an AI`() {
        val raw = "Sure! Here is it:\n# The start\nA: Hello **you** (laughs)\nB: Hi. What is this about\n# Blood\nA: The heart.\nb : It pumps.\nA: Why?\nB: To move oxygen."
        val s = Cast.fromAi(raw)!!; assertEquals(6, s.size); assertEquals("Hello you.", s[0].text); assertEquals("The start", s[0].chapter); assertEquals("Blood", s[2].chapter); assertEquals(900, s[1].rest); assertEquals(1, s[3].host)
        assertNull(Cast.fromAi("I cannot do that.")); assertNull(Cast.fromAi((1..9).joinToString("\n") { "A: Line $it" }))
    }
    @Test fun `saved episodes`() {
        val e = Cast.Episode(5L, "Biology", 61_000, listOf(Cast.Chapter(0, "Hello"), Cast.Chapter(9000, "Heart")), "train"); assertEquals(listOf(e), Cast.read(Cast.write(listOf(e)))); assertEquals(emptyList<Cast.Episode>(), Cast.read("[{]")); assertEquals(1, Cast.minutes(5000)); assertEquals(2, Cast.minutes(95_000))
        assertTrue(Cast.guess(Cast.fromCards("B", cards, names, 3)) in 60_000..180_000)
    }
}
