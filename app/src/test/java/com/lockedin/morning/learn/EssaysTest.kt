package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EssaysTest {
    private val quote = "To be, or not to be, that is the question"
    private fun essay() = Essays.addQuote(Essays.Essay(5, "Is Hamlet mad?", "He only acts mad.", target = 100), "“$quote”", "Act 3").let { e -> e.copy(paras = e.paras.mapIndexed { i, p -> if (i == 0) p.copy(point = "He plans everything", quotes = listOf(1)) else p }) }

    @Test fun storeKeepsAll() {
        val e = essay().copy(draft = "Line \"one\"\n\nLine two", close = "So he is not.", minutes = 12)
        val s = Essays.put(Essays.put("", e), e.copy(id = 6, question = "Other"))
        assertEquals(listOf(e, e.copy(id = 6, question = "Other")), Essays.all(s))
        assertEquals(1, Essays.all(Essays.drop(s, 5)).size)
        assertEquals("New", Essays.all(Essays.put(s, e.copy(question = "New")))[0].question)
        assertTrue(Essays.all("broken").isEmpty())
        assertEquals(quote, e.quotes[0].text)
        assertTrue(Essays.dropQuote(e, 1).paras[0].quotes.isEmpty())
    }

    @Test fun shapeAndPace() {
        val b = Essays.blocks(essay())
        assertEquals(5, b.size); assertEquals(10, b[0].words); assertEquals(26, b[1].words); assertEquals(0.5f, b[1].fill)
        assertEquals(0, Essays.at(b, 0)); assertEquals(1, Essays.at(b, 10)); assertEquals(4, Essays.at(b, 5000))
        assertEquals(50, Essays.pace(100, 1620 / 2, 1800)); assertEquals(100, Essays.pace(100, 1800, 1800)); assertEquals(0, Essays.pace(100, 5, 0))
        assertTrue(essay().ready in 0.2f..0.4f)
    }

    private fun titles(draft: String) = Essays.check(essay().copy(draft = draft)).associate { it.title to it.good }

    @Test fun checksFindProblems() {
        assertTrue(Essays.check(essay()).isEmpty())
        val bad = titles("I don't think so. " + "madness ".repeat(40) + "and he goes on without any end at all in this one long line.")
        assertEquals(false, bad["Too short"]); assertEquals(false, bad["1 planned quote is not in the text"]); assertEquals(false, bad["Spoken words"])
        assertEquals(false, bad["The same word many times"]); assertEquals(false, bad["1 very long sentence"]); assertEquals(false, bad["An idea from your plan is missing"])
        val good = titles("Hamlet plans each step. He asks: \"To be or not to be: that is the question.\" " + "The king fears this quiet prince. His mother sees only grief there. ".repeat(7))
        assertEquals(true, good["The length is right"]); assertEquals(true, good["Your quotes are in the text"]); assertFalse("Spoken words" in good)
        // Spoken words inside a quote are fine.
        assertFalse("Spoken words" in titles("He says \"I don't know\" and leaves."))
    }

    @Test fun quoteCards() {
        val c = Essays.cards(essay())
        assertEquals("Finish the quote (Act 3): \"To be, …\"", c[0].front); assertEquals(quote, c[0].back)
        assertTrue(Essays.text(essay()).contains("\"$quote\" (Act 3)"))
    }
}
