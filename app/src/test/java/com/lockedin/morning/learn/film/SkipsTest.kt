package com.lockedin.morning.learn.film

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class SkipsTest {
    @Test fun sameIntroInACourse() {
        val r = Random(9); val intro = FloatArray(100) { r.nextFloat() * 6 }
        val l = (0..2).map { i -> Skips.Own("u$i", "n$i", "s") to (FloatArray(i * 40) { r.nextFloat() * 6 } + intro + FloatArray(200) { r.nextFloat() * 6 }) }
        val f = Skips.find(l)
        assertEquals(3, f.size); assertEquals(4.0, f.getValue("u1").first.toDouble(), 1.0); assertEquals(10.0, (f.getValue("u2").second - f.getValue("u2").first).toDouble(), 2.0)
        assertTrue(Skips.inside(Skips.Own("a", "b", "c", 3, 9), 5)); assertFalse(Skips.inside(Skips.Own("a", "b", "c"), 0))
    }

    @Test fun printsOfScenes() {
        val a = mapOf("x" to IntArray(100) { it }); val b = Skips.prints(Skips.text(7, a))
        assertArrayEquals(a["x"], b["x"]); assertEquals(0, Skips.apart(a.getValue("x"), b.getValue("x"))); assertEquals(50, Skips.apart(IntArray(10), IntArray(10) { if (it < 5) 200 else 0 }))
    }
}
