package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The lessons that the app draws itself: the real files in assets/lessons. */
class ExplainersTest {
    private val all = File("src/main/assets/lessons").listFiles()!!.sortedBy { it.name }.flatMap { Toon.parse(it.readText()) }
    private fun bad(test: (Toon.Lesson) -> Boolean) = all.filter(test).map { it.id }

    @Test fun `each lesson can be drawn`() {
        assertEquals(emptyList<String>(), all.flatMap { it.errors })
        assertTrue("${all.size}", all.size >= 34)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(emptyList<String>(), bad { it.title.isBlank() || it.pic.isBlank() || it.group.isBlank() || it.about.isBlank() })
        assertEquals(emptyList<String>(), bad { '+' in it.id || '-' in it.id || ',' in it.id })
    }

    @Test fun `the sentences are short and a lesson takes about a minute`() {
        assertEquals(emptyList<String>(), bad { it.says.size !in 7..13 })
        assertEquals(emptyList<String>(), all.flatMap { l -> l.says.filter { it.text.length !in 8..125 }.map { "${l.id}: ${it.text}" } })
        assertEquals(emptyList<String>(), all.filter { it.ms !in 30_000..100_000 }.map { "${it.id} ${it.ms / 1000} s" })
        // The sentences follow each other with no holes.
        assertEquals(emptyList<String>(), bad { l -> l.says.zipWithNext().any { (a, b) -> a.at + a.ms != b.at } })
    }

    @Test fun `each lesson has a fair quiz, cards and points`() {
        assertEquals(emptyList<String>(), bad { it.questions.size < 4 || it.cards.size < 4 || it.points.size < 2 })
        assertEquals(emptyList<String>(), all.flatMap { l -> l.questions.filter { it.options.size != 4 || it.options.toSet().size != 4 || it.answer !in 0..3 || it.explain.isBlank() }.map { "${l.id}: ${it.q}" } })
        // The right answer is not always in the same place.
        assertEquals(setOf(0, 1, 2, 3), all.flatMap { l -> l.questions.map { it.answer } }.toSet())
        assertEquals(emptyList<String>(), all.flatMap { l -> l.cards.filter { it.front.isBlank() || it.back.isBlank() }.map { l.id } })
    }

    @Test fun `the next lesson is one that you did not watch`() {
        val ids = all.map { it.id }
        assertEquals(ids[0], Toons.next(all, emptySet())!!.id)
        assertEquals(ids[2], Toons.next(all, setOf(ids[0], ids[1]))!!.id)
        assertEquals(ids[0], Toons.next(all, emptySet(), ids.last())!!.id)
        assertNull(Toons.next(all, ids.toSet()))
    }

    @Test fun `a morning with no internet gets one lesson for each minute, new ones first`() {
        val a = Toons.offline(all, emptySet(), 5, 100)!!
        assertEquals(5, a.id.removePrefix(Toons.PREFIX).split('+').toSet().size)
        assertEquals(a, Toons.offline(all, emptySet(), 5, 100))
        assertNotEquals(a.id, Toons.offline(all, emptySet(), 5, 101)!!.id)
        val seen = all.drop(6).map { it.id }.toSet()
        assertTrue(Toons.offline(all, seen, 5, 7)!!.id.removePrefix(Toons.PREFIX).split('+').none { it in seen })
        assertEquals(8, Toons.offline(all, emptySet(), 60, 1)!!.id.split('+').size); assertEquals(3, Toons.offline(all, emptySet(), 1, 1)!!.id.split('+').size)
        assertNull(Toons.offline(emptyList(), emptySet(), 5, 1))
        assertTrue(Toons.isToon(a.id) && !Toons.isToon("dQw4w9WgXcQ"))
    }

    @Test fun `a row of lessons gives ten questions from all of them`() {
        val three = all.take(3); val p = Toons.pack(three)
        assertEquals(10, p.questions.size)
        assertTrue(three.all { l -> p.questions.count { it in l.questions } >= 3 })
        assertEquals(three.sumOf { it.cards.size }, p.flashcards.size)
        assertEquals(all[0].questions, Toons.pack(all.take(1)).questions)
    }
}
