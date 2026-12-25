package com.lockedin.morning.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class SoundPrintTest {
    @Test fun findsTheIntroduction() {
        val r = Random(4); val intro = FloatArray(120) { r.nextFloat() * 6 }
        fun rest(n: Int) = FloatArray(n) { r.nextFloat() * 6 }
        val a = rest(30) + intro + rest(300); val b = rest(80) + intro + rest(200)
        val (x, y, n) = SoundPrint.same(a, b)!!
        assertEquals(30.0, x.toDouble(), 6.0); assertEquals(80.0, y.toDouble(), 6.0); assertEquals(120.0, n.toDouble(), 10.0)
        assertNull(SoundPrint.same(rest(400), rest(400))); assertNull(SoundPrint.same(FloatArray(300), FloatArray(300)))
    }
}
