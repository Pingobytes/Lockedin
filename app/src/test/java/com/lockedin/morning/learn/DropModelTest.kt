package com.lockedin.morning.learn

import org.junit.Assert.*
import org.junit.Test

class DropModelTest {
    @Test
    fun releaseAndImpact() {
        for (speed in 1..6) for (height in 5..20) {
            val run = DropModel(speed, height)
            assertEquals(height.toDouble(), run.at(-1).above, 1e-8)
            assertEquals(0.0, run.at(121).above, 1e-8)
            assertEquals(speed * run.duration, run.landing, 1e-8)
            assertTrue(run.steps().all { it.ball == it.cart })
        }
    }

    @Test
    fun brakeOnlyAffectsCartAfterDecision() {
        val run = DropModel(6, 20, true)
        assertEquals(6.0, run.at(60).cart, 1e-8)
        assertEquals(15.0, run.at(60).above, 1e-8)
        assertEquals(6.0, run.at(120).cart, 1e-8)
        assertEquals(12.0, run.landing, 1e-8)
        assertTrue(run.isPredictionCorrect(11.95))
        assertFalse(run.isPredictionCorrect(11.8))
    }

    @Test
    fun faultIsDetectableAtExactlyOneTransition() {
        val run = DropModel()
        for (fault in 24..95) {
            val jumps = (1..120).filter { run.at(it, fault).ball - run.at(it - 1, fault).ball > .5 }
            assertEquals(listOf(fault), jumps)
            assertEquals(run.at(120).above, run.at(120, fault).above, 0.0)
        }
    }
}
