package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskTest {
    @Test fun addEditAnswerRemove() {
        var j = Ask.add("", "bio", "  Why do cells\ndivide? ")
        j = Ask.add(j, "", "When is the test?")
        assertEquals("Why do cells divide?", Ask.read(j)[0].text)
        assertEquals(1, Ask.openCount(j, "bio"))
        j = Ask.edit(j, 1, "How do cells divide?")
        j = Ask.answer(j, 1, true, "By mitosis")
        val q = Ask.read(j)[0]
        assertEquals("How do cells divide?", q.text)
        assertEquals("By mitosis", q.answer)
        assertTrue(q.answered)
        assertEquals(0, Ask.openCount(j, "bio"))
        j = Ask.answer(j, 1, false)
        assertFalse(Ask.read(j)[0].answered)
        assertEquals("By mitosis", Ask.read(j)[0].answer)
        assertEquals(1, Ask.read(Ask.remove(j, 1)).size)
    }

    @Test fun blankAndBadInput() {
        assertEquals("", Ask.add("", "bio", "  "))
        assertTrue(Ask.read("nope").isEmpty())
        val j = Ask.add("", "bio", "A?")
        assertEquals(j, Ask.edit(j, 1, " "))
    }

    @Test fun generalListKeepsQuestionsOfGoneExams() {
        var j = Ask.add("", "bio", "A")
        j = Ask.add(j, "gone", "B")
        j = Ask.add(j, "", "C")
        assertEquals(listOf("C", "B"), Ask.of(Ask.read(j), "", setOf("bio")).map { it.text })
        assertEquals(listOf("A"), Ask.of(Ask.read(j), "bio", setOf("bio")).map { it.text })
    }

    @Test fun shareTextHasOnlyOpenOnes() {
        var j = Ask.add("", "bio", "A?")
        j = Ask.add(j, "bio", "B?")
        j = Ask.add(j, "bio", "C?")
        j = Ask.answer(j, 2, true)
        assertEquals("Questions for class: Bio\n1. A?\n2. C?", Ask.shareText("Bio", Ask.of(Ask.read(j), "bio", setOf("bio"))))
        assertTrue(Ask.shareText("", emptyList()).startsWith("Questions for class"))
    }

    @Test fun fullListDropsAnsweredFirst() {
        var j = ""
        repeat(Ask.MAX) { j = Ask.add(j, "bio", "Q$it") }
        j = Ask.answer(j, 5, true)
        j = Ask.add(j, "bio", "new")
        val l = Ask.read(j)
        assertEquals(Ask.MAX, l.size)
        assertEquals("Q0", l.first().text)
        assertFalse(l.any { it.id == 5L })
    }
}
