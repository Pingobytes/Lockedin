package com.lockedin.morning.learn

import com.lockedin.morning.learn.Abc.Do
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AbcTest {
    private val n = Abc.GRID
    private fun ink(f: (Int, Int) -> Boolean) = BooleanArray(n * n) { f(it % n, it / n) }
    /** A letter L: a line down at the left and a line to the right at the bottom. */
    private val l = Abc.Shape(ink { x, y -> x in 10..12 && y in 8..40 || y in 38..40 && x in 10..34 })
    private fun line(vararg v: Int) = FloatArray(v.size) { v[it] / n.toFloat() }

    @Test fun eachAlphabetHasItsLetters() {
        assertEquals(mapOf("hiragana" to 46, "katakana" to 46, "hangul" to 24, "cyrillic" to 33, "greek" to 24), Abc.ALL.associate { it.id to it.letters.size })
        Abc.ALL.forEach { s ->
            assertEquals(s.id, s.letters.size, s.letters.map { it.sign }.distinct().size); assertEquals("two letters of ${s.id} have the same answer", s.letters.size, s.letters.map { it.sound }.distinct().size)
            s.letters.forEach { assertTrue(it.sign, it.sign.length == 1 && it.hint.length in 5..90 && it.sound.isNotBlank() && it.voice.isNotBlank()) }
        }
        // Hiragana and katakana have the same sounds in the same order.
        assertEquals(Abc.set("hiragana")!!.letters.map { it.sound }, Abc.set("katakana")!!.letters.map { it.sound })
        Abc.set("cyrillic")!!.letters.forEach { assertEquals(it.sign.lowercase(), it.small) }; Abc.set("greek")!!.letters.forEach { assertEquals(it.sign.lowercase(), it.small) }
    }

    private fun trace(vararg v: FloatArray) = Abc.traced(Abc.check(l, v.toList()))

    @Test fun aGoodLineIsGood() {
        assertTrue(trace(line(11, 8, 11, 39, 34, 39))); assertTrue("two lines are fine too", trace(line(12, 39, 34, 38), line(12, 9, 10, 39)))
        assertTrue("a line that shakes a little", trace(line(10, 7, 13, 15, 9, 25, 12, 38, 20, 41, 26, 37, 35, 40)))
        assertTrue("many slow points are the same as two", trace(FloatArray(400) { if (it % 2 == 0) 11f / n else (8 + it / 2 * 31f / 199) / n }, line(11, 39, 34, 39)))
    }

    @Test fun aWrongLineIsNotGood() {
        assertFalse("half of it", trace(line(11, 8, 11, 39))); assertFalse("nothing", trace()); assertFalse("a dot", trace(line(11, 8)))
        assertFalse("another place", trace(line(36, 8, 36, 39, 46, 39)))
        assertFalse("the whole box full of lines", trace(*(2..46 step 4).map { line(1, it, 47, it) }.toTypedArray()))
    }

    @Test fun fromMemoryTheSizeIsFree() {
        val back = Abc.Shape(ink { x, y -> x in 32..34 && y in 8..40 || y in 38..40 && x in 10..34 }); val flat = Abc.Shape(ink { x, y -> y in 23..25 && x in 6..42 }); val all = mapOf("L" to l, "J" to back, "-" to flat)
        val small = listOf(line(30, 4, 30, 20, 41, 20)); assertEquals("small, in a corner", null, Abc.read("L", all, small)); assertFalse("the same thing on the grey letter", trace(small[0]))
        assertEquals("a letter that looks the other way", "J", Abc.read("L", all, listOf(line(34, 8, 34, 39, 12, 39)))); assertEquals(null, Abc.read("J", all, listOf(line(34, 8, 34, 39, 12, 39))))
        assertEquals(null, Abc.read("-", all, listOf(line(10, 30, 40, 31)))); assertTrue(Abc.read("-", all, listOf(line(20, 6, 20, 40))) != null); assertEquals("", Abc.read("L", all, listOf(line(4, 4, 44, 44), line(44, 4, 4, 44), line(24, 4, 24, 44))))
    }

    @Test fun aLessonHasNewLettersFirst() {
        val s = Abc.set("hiragana")!!; assertEquals("あいうえお", Abc.next(s, emptySet()).joinToString("") { it.sign }); assertEquals("いうえおか", Abc.next(s, setOf("あ")).joinToString("") { it.sign })
        val steps = Abc.lesson(s, Abc.next(s, emptySet()), Random(2)); assertEquals(listOf(5, 5, 3, 2), Do.entries.map { d -> steps.count { it.what == d } })
        (steps + Abc.mix(s, s.letters.map { it.sign }.toSet(), Random(2))).filter { it.what == Do.READ || it.what == Do.PICK }.forEach { assertEquals(4, it.options.distinctBy { o -> o.sound }.size); assertTrue(it.letter in it.options) }
        assertEquals(4, Abc.lesson(s, listOf(s.letters.last()), Random(1)).size)
        assertTrue(Abc.next(s, s.letters.map { it.sign }.toSet()).isEmpty())
    }

    @Test fun whatYouKnowIsKept() {
        var t = Abc.write("", "greek", setOf("Α", "Β")); t = Abc.write(t, "hangul", setOf("ㄱ")); t = Abc.write(t, "greek", setOf("Α"))
        assertEquals(setOf("Α"), Abc.known("greek", t)); assertEquals(setOf("ㄱ"), Abc.known("hangul", t)); assertEquals(emptySet<String>(), Abc.known("cyrillic", t))
    }
}
