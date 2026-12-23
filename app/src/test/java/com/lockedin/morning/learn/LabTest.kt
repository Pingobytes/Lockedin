package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LabTest {
    private fun v(vararg x: Number) = FloatArray(x.size) { x[it].toFloat() }
    private fun near(want: Double, got: Double, by: Double = 0.02) = assertTrue("wanted $want, got $got", abs(want - got) <= by)

    /** All positions of the sliders. */
    private fun all(e: Lab.Exp): Sequence<FloatArray> = e.knobs.fold(sequenceOf(FloatArray(0))) { s, k ->
        s.flatMap { a -> (0..Math.round((k.to - k.from) / k.step)).asSequence().map { a + k.snap(k.from + it * k.step) } }
    }

    @Test fun `each task can be done, and none is done at the start`() {
        for (e in Lab.ALL) e.goals.forEachIndexed { i, g ->
            assertTrue("${e.id} $i is done at the start", !g.ok(e.start()))
            assertTrue("${e.id} $i cannot be done", all(e).any(g.ok))
        }
        assertEquals(8, Lab.ALL.map { it.id }.toSet().size)
    }

    @Test fun `each position has numbers that a person can read`() {
        for (e in Lab.ALL) for (x in all(e)) for ((name, text) in e.read(x)) assertTrue("${e.id} ${x.toList()} $name: $text", text.isNotBlank() && listOf("NaN", "Inf", "-0 ").none { it in "$text " } && text.length < 22)
    }

    @Test fun `the rules of nature`() {
        near(2.006, Lab.swing(v(1, 2, 20, 2))); near(Lab.swing(v(1, 2, 20, 2)), Lab.swing(v(1, 9, 20, 2)), 0.0)
        near(2.02, Lab.fall(v(20, 2, 0), true)); near(Lab.fall(v(20, 2, 0), false), Lab.fall(v(20, 2, 0), true), 0.0)
        // In air, the feather falls 60 m with 1.5 m/s. The hammer is a little later than without air.
        near(40.1, Lab.fall(v(60, 2, 1), true), 0.2); assertTrue(Lab.fall(v(60, 2, 1), false) in 3.5..3.7)
        near(40.77, Lab.range(v(45, 20, 2))); near(Lab.range(v(30, 14, 2)), Lab.range(v(60, 14, 2))); near(10.19, Lab.peak(v(45, 20, 2)))
        near(0.3, Lab.current(v(6, 2, 0))); near(1.2, Lab.current(v(6, 2, 1))); near(0.9, Lab.light(v(6, 2, 0))); near(3.6, Lab.light(v(6, 4, 1)))
        near(24.0, Lab.picture(v(24, 12))!!); near(-1.0, Lab.size(v(24, 12))!!); near(-10.0, Lab.picture(v(5, 10))!!); assertNull(Lab.picture(v(12, 12)))
        near(101.3, Lab.pressure(v(20, 2.4)), 0.4); near(2 * Lab.pressure(v(20, 3)), Lab.pressure(v(20, 1.5)))
        near(0.92, Lab.under(v(2, 1))); near(1.0, Lab.under(v(2, 0)))
    }

    @Test fun `a thing in the air falls and lands at the right time`() {
        for (x in all(Lab.byId("fall")!!)) for (f in listOf(true, false)) {
            val t = Lab.fall(x, f)
            near(x[0].toDouble(), Lab.fallen(x, f, t), 0.05); near(0.0, Lab.fallen(x, f, 0.0)); assertTrue(Lab.fallen(x, f, t / 2) <= x[0] * 0.55)
        }
    }

    @Test fun `numbers have no useless zeros`() {
        assertEquals(listOf("2", "0.5", "10", "0", "-1.3"), listOf(Lab.num(2.0), Lab.num(0.5), Lab.num(10.0, 0), Lab.num(-0.01), Lab.num(-1.26)))
        assertEquals("1.5 V", Lab.byId("circuit")!!.knobs[0].show(1.5f)); assertEquals("Mars", Lab.byId("throw")!!.knobs[2].show(1f))
        assertEquals(1.5f, Lab.byId("circuit")!!.knobs[0].snap(2f)); assertEquals(12f, Lab.byId("circuit")!!.knobs[0].snap(99f))
    }
}
