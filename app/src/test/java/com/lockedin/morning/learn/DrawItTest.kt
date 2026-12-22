package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawItTest {
    @Test fun readyTopics() {
        assertEquals(6, DrawIt.READY.size)
        DrawIt.READY.forEach { assertEquals(it.words, DrawIt.words(it.words.joinToString("\n"))) }
    }

    @Test fun wordsAreCleanedAndCapped() {
        assertEquals(listOf("Sun", "rain"), DrawIt.words(" Sun \n\nsun\nrain"))
        assertEquals(DrawIt.MAX_WORDS, DrawIt.words((1..30).joinToString("\n")).size)
    }

    @Test fun nearPointsGoButTheEndStays() {
        assertEquals(listOf(0, 0, 5, 0, 6, 0), DrawIt.thin(listOf(0, 0, 1, 0, 5, 0, 5, 1, 6, 0)))
        assertEquals(listOf(3, 3), DrawIt.thin(listOf(3, 3, 3, 3)))
        assertEquals(listOf(0, 99), DrawIt.thin(listOf(-4, 120)))
        assertTrue(DrawIt.thin(emptyList()).isEmpty())
    }

    @Test fun drawingGoesToTextAndBack() {
        val lines = listOf(DrawIt.Line(0, listOf(0, 5, 99, 42)), DrawIt.Line(3, listOf(7, 8)))
        assertEquals("000059942;30708", DrawIt.encode(lines))
        assertEquals(lines, DrawIt.decode("000059942;30708"))
        assertEquals(listOf(lines[1]), DrawIt.decode("abc;9;0123;90708;30708;"))
        assertEquals("000059942", DrawIt.undo("000059942;30708"))
        assertEquals("", DrawIt.undo(""))
    }

    @Test fun aFullSheetDoesNotChange() {
        var art = ""
        repeat(DrawIt.MAX_STROKES + 3) { art = DrawIt.add(art, 1, listOf(1, 1)) }
        assertEquals(DrawIt.MAX_STROKES, DrawIt.decode(art).size)
    }

    @Test fun onlyTheLast12AreKept() {
        var json = ""
        repeat(DrawIt.MAX_SAVED + 2) { json = DrawIt.save(json, "t$it", listOf("a", "b"), listOf(1), "00101") }
        val all = DrawIt.all(json)
        assertEquals(DrawIt.MAX_SAVED, all.size)
        assertEquals("t2", all.first().topic)
        assertEquals(50, all.first().score)
        assertEquals(DrawIt.MAX_SAVED - 1, DrawIt.all(DrawIt.delete(json, all.first().id)).size)
    }

    @Test fun brokenJsonAndNoWords() {
        listOf("", "{", "[null]", "[{\"t\":\"x\"}]").forEach { assertTrue(DrawIt.all(it).isEmpty()) }
        val d = DrawIt.all("[{\"id\":1,\"y\":[4],\"a\":\"junk\"}]")[0]
        assertNull(d.score)
        assertTrue(d.ticked.isEmpty())
        assertEquals("", d.art)
    }
}
