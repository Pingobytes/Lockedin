package com.lockedin.morning.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The text for the human voice, and the choice of the Android voice. */
class SayTextTest {
    @Test fun `only words and marks stay`() {
        assertEquals("Drink water, now.", SayText.clean("💧  Drink water , now."))
        assertEquals("Study - Dictation", SayText.clean("Study – *Dictation*"))
        assertEquals("a, for example b", SayText.clean("a, e.g. b"))
        assertEquals("", SayText.clean("→ … ⭐")); assertEquals("", SayText.clean(""))
    }

    @Test fun `maths signs are words in English only`() {
        assertEquals("3 times 4 equals 12", SayText.clean("3 × 4 = 12")); assertEquals("100 degrees.", SayText.clean("100 °C."))
        assertEquals("x squared is less than 9", SayText.clean("x² < 9"))
        assertEquals("a b", SayText.clean("a<b", "de")); assertTrue("equals" !in SayText.clean("3 = 3", "de"))
    }

    @Test fun `a long text has short parts and loses no word`() {
        val t = "The heart is a muscle. It pushes blood through your body, about 100,000 times a day. The blood carries oxygen to every cell, and it takes the waste away. When you run, your muscles need more oxygen, so your heart beats faster. " + "word ".repeat(80).trim()
        val p = SayText.parts(t)
        assertTrue(p[0].length <= 111); assertTrue(p.all { it.length <= 221 }); assertEquals(t, p.joinToString(" "))
        assertTrue(p[0], p[0].endsWith("a day."))
        assertEquals(listOf("Short."), SayText.parts("Short.")); assertEquals(emptyList<String>(), SayText.parts(""))
        val one = "x".repeat(500); assertEquals(one, SayText.parts(one).joinToString(""))
    }

    @Test fun `a small word after a point is not a new sentence`() {
        val p = SayText.parts("a".repeat(40) + " approx. five and " + "b".repeat(30) + " done, then " + "c".repeat(60))
        assertTrue(p[0], p[0].endsWith("done,"))
    }

    @Test fun `each letter has its number`() {
        val index = IntArray(65536) { if (it < 128) it else -1 }
        assertArrayEquals("<en>Hi.</en>".map { it.code.toLong() }.toLongArray(), SayText.ids("Hi", "en", index))
        assertArrayEquals("<fr>e!</fr>".map { it.code.toLong() }.toLongArray(), SayText.ids("é!", "fr", index))
    }

    @Test fun `the silence at the ends goes away and the words get louder`() {
        val rate = 44_100; val a = FloatArray(rate * 2) { i -> if (i in rate / 2 until rate * 3 / 2) 0.2f * kotlin.math.sin(i * 0.05f) else 0.0005f }
        val b = SayText.tidy(a, rate); val sec = b.size / rate.toFloat()
        assertTrue("$sec", sec in 1.1f..1.25f); val top = b.maxOf { it.toInt() } / 32_767f; assertTrue("$top", top in 0.2f..0.25f)
        assertEquals(0, b[0].toInt()); assertEquals(rate / 10, SayText.tidy(FloatArray(rate), rate).size)
        assertTrue(SayText.tidy(FloatArray(rate) { i -> if (i % 4000 == 0) 0.9f else 0.03f * kotlin.math.sin(i * 0.05f) }, rate).maxOf { it.toInt() } < 32_767)
    }

    @Test fun `the best Android voice stays on the phone`() {
        fun one(n: String, c: String = "GBR", q: Int = 400, net: Boolean = false, here: Boolean = true) = Reader.One(n, "eng", c, q, 200, net, here)
        val all = listOf(one("us", "USA", 500), one("old", q = 300), one("good"), one("net", q = 500, net = true), one("gone", q = 500, here = false))
        assertEquals("good", Reader.best(all, "old", "eng", "GBR")?.name)
        assertEquals("us", Reader.best(all, "old", "eng", "")?.name)
        assertEquals("b", Reader.best(listOf(one("a"), one("b"), one("c")), "b", "eng", "GBR")?.name)
        assertEquals(null, Reader.best(all, "old", "deu", "DEU"))
    }

    private fun file(rate: Int, bits: Int, data: ByteArray, extra: Boolean = false, size: Int = data.size): ByteArray {
        fun i(n: Int) = byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte())
        return "RIFF".toByteArray() + i(0) + "WAVE".toByteArray() + (if (extra) "LIST".toByteArray() + i(3) + ByteArray(4) else ByteArray(0)) + "fmt ".toByteArray() + i(16) + byteArrayOf(1, 0, 1, 0) + i(rate) + i(rate * bits / 8) + byteArrayOf((bits / 8).toByte(), 0, bits.toByte(), 0) + "data".toByteArray() + i(size) + data
    }
    @Test fun `a wav file`() {
        val two = byteArrayOf(0, 0, 0, 16, 0, 32, 0, 48) // 0, 4096, 8192, 12288
        assertEquals(listOf(0, 4096, 8192, 12288), SayText.wav(file(1000, 16, two), 1000)!!.map { it.toInt() })
        assertEquals(listOf(0, 2048, 4096, 6144, 8192, 10240, 12288, 12288), SayText.wav(file(1000, 16, two, true, -1), 2000)!!.map { it.toInt() })
        assertEquals(listOf(-32768, 0, 32512), SayText.wav(file(8, 8, byteArrayOf(0, -128, -1)), 8)!!.map { it.toInt() })
        org.junit.Assert.assertNull(SayText.wav("no".toByteArray(), 8)); org.junit.Assert.assertNull(SayText.wav(ByteArray(60), 8))
    }
}
