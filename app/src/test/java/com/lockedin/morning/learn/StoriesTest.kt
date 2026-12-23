package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StoriesTest {
    private val all = Stories.IDS.map { Stories.parse(it, File("src/main/assets/stories/$it.txt").readText()) }

    @Test fun `each file is a story`() {
        assertEquals(Stories.IDS.toSet(), File("src/main/assets/stories").list()!!.map { it.removeSuffix(".txt") }.toSet())
        for (s in all) { assertTrue(s.id, s.title.length in 5..40 && s.about.length in 10..60 && s.parts.size >= 12); assertTrue("${s.id} ${s.words}", s.words in 450..750); assertTrue("${s.id} ${Stories.minutes(s)}", Stories.minutes(s) in 4..9); assertTrue(s.id, s.parts.last().let { "night" in it || "Sleep" in it }) }
    }
    @Test fun `all words are read, with long rests`() {
        for (s in all) {
            val l = Stories.lines(s); assertEquals(s.words + s.title.split(' ').size, l.sumOf { it.text.split(' ').size }); assertTrue(l.all { it.text.length < 260 && it.rest >= 700 && it.host == 0 })
            assertTrue(l.takeLast(4).map { it.rest }.average() > l.drop(1).take(4).map { it.rest }.average())
        }
    }
    @Test fun `only letters that every voice can say`() = all.forEach { s -> (s.parts + s.title + s.about).forEach { p -> assertTrue("${s.id}: $p", p.all { it in 'a'..'z' || it in 'A'..'Z' || it in " .,'-?" }) } }
}
