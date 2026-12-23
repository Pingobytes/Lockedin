package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.sin

class MelodyTest {
    /** A voice of [sec] seconds: [hz] gives the pitch at 0..1. It has overtones, and it stops between the words. */
    private fun voice(sec: Float, rate: Int = Melody.RATE, gap: Boolean = true, hz: (Float) -> Float): FloatArray {
        var phase = 0.0; val n = (sec * rate).toInt()
        return FloatArray(n) { i -> val u = i / n.toFloat(); phase += 2 * PI * hz(u) / rate
            val open = if (gap && (u * 5) % 1f > 0.85f) 0f else 0.4f + 0.6f * abs(sin(u * 5 * PI)).toFloat()
            (0.3f * open * (sin(phase) + 0.6 * sin(2 * phase) + 0.4 * sin(3 * phase)) / 2).toFloat() }
    }
    private fun line(a: FloatArray) = Melody.trim(Melody.read(a))
    private fun up(at: Float) = { u: Float -> 180f * Math.pow(2.0, 5.0 / 12 * Math.exp(-((u - at) * (u - at)) / 0.02)).toFloat() }
    private val words = listOf("Where", "is", "the", "train", "station?")

    @Test fun `the pitch of a tone is right for deep and high voices`() {
        for (hz in listOf(85f, 110f, 160f, 220f, 330f)) {
            val p = Melody.read(voice(0.5f, gap = false) { hz }).pitch.filter { !it.isNaN() }
            assertTrue("$hz", p.size > 10); assertEquals("$hz", 12 * log2(hz / 55f), p.sorted()[p.size / 2], 0.3f)
        }
    }
    @Test fun `silence and noise have no pitch`() {
        assertTrue(Melody.read(FloatArray(8000)).pitch.all { it.isNaN() })
        val r = java.util.Random(3); val p = Melody.read(FloatArray(12_000) { r.nextFloat() - 0.5f }).pitch
        assertTrue("${p.count { !it.isNaN() }} of ${p.size}", p.count { !it.isNaN() } < p.size / 8)
        assertEquals(0, line(FloatArray(8000)).size); assertNull(Melody.compare(line(FloatArray(8000)), line(voice(1f) { 200f }), words))
    }
    @Test fun `a smaller sound keeps its pitch`() {
        val big = voice(0.6f, 44_100, false) { 200f }.let { f -> ShortArray(f.size) { (f[it] * 32_000).toInt().toShort() } }
        val p = Melody.read(Melody.down(big, 44_100)).pitch.filter { !it.isNaN() }
        assertEquals(12 * log2(200f / 55f), p.sorted()[p.size / 2], 0.3f)
    }

    @Test fun `small pieces give the same as one big piece`() {
        val a = voice(2f, 44_100) { 150f }.let { f -> ShortArray(f.size) { (f[it] * 32_000).toInt().toShort() } }; val s = Melody.Stream(); a.toList().chunked(2205).forEach { s.add(it.toShortArray(), 44_100) }
        assertTrue("${s.loud.size}", s.loud.size in 95..100); val p = s.pitch.filter { !it.isNaN() }.sorted(); assertTrue(p.size > 60); assertEquals(12 * log2(150f / 55f), p[p.size / 2], 0.3f)
    }

    @Test fun `the same melody in another voice gets a high score`() {
        val them = line(voice(1.6f, hz = up(0.75f))); val s = Melody.compare(them, line(voice(1.7f) { 0.6f * up(0.75f)(it) }), words)!!
        assertTrue("${s.melody} ${s.rhythm} ${s.speed}", s.all >= 80); assertEquals(them.size, s.yours.size)
    }
    @Test fun `a flat voice gets a low score and the right tip`() {
        val s = Melody.compare(line(voice(1.6f, hz = up(0.75f))), line(voice(1.6f) { 170f }), words)!!
        assertTrue("${s.melody}", s.melody < 60); assertTrue(s.tip, "flat" in s.tip)
    }
    @Test fun `the tip names the word`() {
        // The example goes up at the end (station), and you go up at the start.
        val s = Melody.compare(line(voice(1.6f, hz = up(0.85f))), line(voice(1.6f, hz = up(0.15f))), words)!!
        assertTrue("${s.melody}", s.melody < 70); assertTrue(s.tip, Regex("Go (higher|lower) at “(Where|is|station|train)”").containsMatchIn(s.tip))
    }
    @Test fun `too slow and too fast`() {
        val them = line(voice(1.4f, hz = up(0.5f)))
        assertTrue("slow" in Melody.compare(them, line(voice(2.6f, hz = up(0.5f))), words)!!.tip); assertTrue("fast" in Melody.compare(them, line(voice(0.8f, hz = up(0.5f))), words)!!.tip)
    }
    @Test fun `each word has a place`() {
        val r = Melody.spots(words, 100); assertEquals(5, r.size); assertEquals(0, r.first().first); assertEquals(99, r.last().last)
        assertTrue(r.zipWithNext().all { (a, b) -> a.last + 1 == b.first }); assertEquals(emptyList<IntRange>(), Melody.spots(emptyList(), 50))
    }
    @Test fun `the example of the pictures works`() {
        assertNotNull(Melody.compare(Melody.trim(Melody.demo(0.7f)), Melody.trim(Melody.demo(0.6f, 80)), words)); assertTrue(Melody.span(Melody.demo(0.7f).pitch) > 3f)
    }
}
