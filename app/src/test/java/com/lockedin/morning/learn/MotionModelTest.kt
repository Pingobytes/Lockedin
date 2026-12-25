package com.lockedin.morning.learn

import org.junit.Assert.*
import org.junit.Test

class MotionModelTest {
    @Test
    fun momentumAndEnergy() {
        for (k in 1..16) for (f in 0..MotionModel.END) {
            val m = k / 4.0
            val s = MotionModel.collision(f, m)
            assertEquals(2 * m, m * s.vx + s.vy, 1e-8)
            assertEquals(4 * m, m * s.vx * s.vx + s.vy * s.vy, 1e-8)
            assertTrue(s.y - s.x >= .3999999)
        }
    }

    @Test
    fun contactAndReverse() {
        assertEquals(0.0, MotionModel.collision(120, 1.0).vx, 0.0)
        assertEquals(2.0, MotionModel.collision(119, 1.0).vx, 0.0)
        assertTrue(MotionModel.collision(130, .25).vx < 0)
    }

    @Test
    fun routeRoundtrip() {
        val points = listOf(MotionModel.Point(0f, 0f), MotionModel.Point(1f, 1f))
        assertEquals(points, MotionModel.decode(MotionModel.encode(points)))
        assertEquals(MotionModel.Point(.5f, .5f), MotionModel.at(points, .5f))
        assertEquals(.7071f, MotionModel.spread(points), .001f)
        assertTrue(MotionModel.decode("-1,5;NaN,0;broken").isEmpty())
    }
}
