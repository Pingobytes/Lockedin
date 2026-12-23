package com.lockedin.morning.learn

import com.lockedin.morning.learn.TalkCoach.Mark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class TalkCoachTest {
    /** [parts] = seconds of speech and seconds of rest, one after the other. Each second has 50 steps. */
    private fun talk(vararg parts: Float, room: Float = 0.01f, lively: Float = 4f): Pair<FloatArray, FloatArray> {
        val loud = mutableListOf<Float>(); val pitch = mutableListOf<Float>()
        parts.forEachIndexed { k, s -> repeat((s * 50).toInt()) { i -> if (k % 2 == 0) { loud += 0.25f + 0.1f * sin(i * 0.8f); pitch += 20f + lively * 1.42f * sin(i * 0.11f) } else { loud += room; pitch += Float.NaN } } }
        return loud.toFloatArray() to pitch.toFloatArray()
    }

    @Test fun `rests, pace and life of the voice`() {
        val (l, p) = talk(20f, 1f, 20f, 1.5f, 17.5f); val h = TalkCoach.hear(l, p, 140)
        assertEquals(60, h.sec); assertEquals(2, h.silent.size); assertEquals(20f, h.silent[0].first, 0.1f); assertEquals(1.5f, h.silent[1].second, 0.1f)
        assertTrue("${h.pace}", h.pace in 138..146); assertEquals(4f, h.lively, 0.4f); assertEquals(60, h.loud.size); assertTrue(h.steady > 0.6f)
    }
    @Test fun `a noisy room does not hide the rests`() { val (l, p) = talk(10f, 1f, 10f, room = 0.05f); assertEquals(1, TalkCoach.hear(l, p, 50).silent.size) }
    @Test fun `short stops between words are not rests`() { val (l, p) = talk(5f, 0.3f, 5f, 0.4f, 5f); assertEquals(0, TalkCoach.hear(l, p, 40).silent.size) }
    @Test fun `silence and nothing at all do not crash`() {
        val h = TalkCoach.hear(FloatArray(500), FloatArray(500) { Float.NaN }, 100); assertEquals(0, h.silent.size); assertEquals(0f, h.lively, 0f); TalkCoach.hear(FloatArray(0), FloatArray(0), 0); assertEquals(4, TalkCoach.notes(h, 1, 100).size)
    }

    @Test fun `the notes tell what to change`() {
        val (l, p) = talk(25f, 1f, 25f, 7f, 30f, lively = 0.8f); val n = TalkCoach.notes(TalkCoach.hear(l, p, 260), 1, 260).associateBy { it.name }
        assertEquals(Mark.WORK, n["Time"]!!.mark); assertTrue(n["Time"]!!.text, "0:28 too long" in n["Time"]!!.text); assertEquals(Mark.WORK, n["Pace"]!!.mark); assertTrue("fast" in n["Pace"]!!.text)
        assertTrue(n["Rests"]!!.text, "7 seconds at 0:51" in n["Rests"]!!.text); assertEquals("Flat", n["Voice"]!!.value)
        val (a, b) = talk(12f, 1f, 12f, 1f, 11f, 1f, 11f, 1f, 10f); val good = TalkCoach.notes(TalkCoach.hear(a, b, 135), 1, 135); assertEquals(listOf(Mark.GOOD), good.map { it.mark }.distinct())
    }

    @Test fun `cards`() {
        assertEquals(listOf("One.", "Two a\nTwo b"), TalkCoach.cards("One.\n\n \nTwo a\nTwo b\n")); assertEquals(emptyList<String>(), TalkCoach.cards("  "))
        val long = (1..12).joinToString(" ") { "This is sentence number $it of a long part of my talk." }; val c = TalkCoach.cards(long)
        assertTrue(c.size in 2..4); assertTrue(c.all { TalkCoach.words(it) <= 60 && it.endsWith(".") }); assertEquals(TalkCoach.words(long), c.sumOf { TalkCoach.words(it) })
    }
    @Test fun `saved talks`() {
        val t = TalkCoach.Talk("a", "Volcanoes", "Hello.\n\nBye.", 3, listOf(TalkCoach.Run("2026-12-23", 170, 130, 9, 3.2f)))
        assertEquals(listOf(t), TalkCoach.read(TalkCoach.write(listOf(t)))); assertEquals(emptyList<TalkCoach.Talk>(), TalkCoach.read("bad")); assertEquals(1, TalkCoach.read("[{\"id\":\"a\"},{\"id\":\"b\",\"t\":\"T\",\"x\":\"X\"}]").size)
        assertEquals("New", TalkCoach.put(listOf(t), t.copy(title = "New")).single().title); assertEquals(TalkCoach.MAX, (1..20).fold(emptyList<TalkCoach.Talk>()) { l, i -> TalkCoach.put(l, t.copy(id = "$i")) }.size)
    }
}
