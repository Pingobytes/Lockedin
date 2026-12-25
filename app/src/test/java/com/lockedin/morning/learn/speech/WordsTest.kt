package com.lockedin.morning.learn.speech

import com.lockedin.morning.learn.speech.Words.Fault
import com.lockedin.morning.learn.speech.Words.Structure
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class WordsTest {
    @Test
    fun hardSoundsComeBack() {
        val t = Words.SOUNDS.associate { it.name to listOf(9, 0) } + ("ban / van" to listOf(1, 8))
        repeat(10) { assertEquals("ban / van", Words.next(t, "en", Random(it)).name) }
        assertEquals("es", Words.next(t, "es", Random(1)).lang)
        Words.SOUNDS.forEach { s -> assertTrue(s.name, s.pairs.all { it.first.isNotEmpty() && it.second.isNotEmpty() && it.first != it.second }) }
        Words.GENDER.values.forEach { (g, l) -> assertTrue(l.all { it.group in g.indices }); assertEquals(l.size, l.distinctBy { it.word }.size) }
    }

    @Test
    fun tensesFollowTheEvent() {
        val e = Words.EVENTS[0]
        assertEquals(listOf("She had written a letter before I arrived.", "She wrote a letter yesterday.", "She writes a letter every day.", "She will write a letter tomorrow.", "She will have written a letter by Friday."), (-2..2).map { Words.say(e, it) })
    }

    @Test
    fun findsStructures() {
        fun n(t: String, s: Structure) = Words.uses(listOf(t), emptyMap()).first { it.s == s }.times
        assertEquals(1, n("The bridge was built in 1932. It is old.", Structure.Passive))
        assertEquals(1, n("If I had time, I would call.", Structure.Condition))
        assertEquals(0, n("If I have time, I call.", Structure.Condition))
        assertEquals(1, n("I have lost my key.".replace("lost", "finished"), Structure.Perfect))
        assertEquals(1, n("She was cooking.", Structure.Continuous))
        val u = Words.uses(listOf("Nothing here."), mapOf("Passive" to true, "Modal" to false))
        assertEquals(listOf(Structure.Passive), Words.avoided(u, 200).map { it.s })
        assertTrue(Words.avoided(u, 100).isEmpty())
    }

    @Test
    fun pausesMeetPunctuation() {
        val text = "One two three, four five six. Seven eight nine ten"
        // 2 s speech, 0.5 s quiet, 2 s speech, 0.8 s quiet, 3 s speech with a short breath inside.
        val l = List(5) { 0f } + List(40) { .2f } + List(10) { .001f } + List(40) { .2f } + List(16) { .001f } + List(30) { .2f } + List(3) { .001f } + List(30) { .2f } + List(9) { 0f }
        val p = Words.pauses(l)
        assertEquals(2, p.size)
        assertEquals(2.25, p[0].from, .06)
        val s = Words.stops(text)
        assertEquals(listOf(',', '.'), s.map { it.mark })
        val (fits, extra) = Words.align(s, p, .25, l.size * .05 - .45)
        assertTrue(fits.all { it.pause != null })
        assertTrue(extra.isEmpty())
        val (one, _) = Words.align(s, p.drop(1), .25, l.size * .05 - .45)
        assertEquals(1, one.count { it.pause == null })
        assertTrue(Words.pauses(List(40) { 0f }).isEmpty())
    }

    @Test
    fun checksStrokes() {
        Words.SIGNS.forEach { c -> c.strokes.forEachIndexed { i, l -> assertEquals(c.sign, Fault.None, Words.stroke(c, i, l)) } }
        val ten = Words.SIGNS.first { it.sign == "十" }
        assertEquals(Fault.Direction, Words.stroke(ten, 0, ten.strokes[0].reversed()))
        assertEquals(Fault.Order, Words.stroke(ten, 0, ten.strokes[1]))
        assertEquals(Fault.Shape, Words.stroke(ten, 0, listOf(ten.strokes[0][0], ten.strokes[0][0])))
    }
}
