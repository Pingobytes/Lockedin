package com.lockedin.morning.guard

import com.lockedin.morning.guard.ExitGesture.Result.*
import org.junit.Assert.assertEquals
import org.junit.Test

class ExitGestureTest {
    private val press = ExitGesture()

    private fun tap(end: Long): ExitGesture.Result {
        press.down()
        return press.up(end - 80, end, true)
    }

    @Test
    fun upBeforeDelayedTimer() {
        press.down()
        assertEquals(OPTIONS, press.up(100, 2100, true))
        assertEquals(NONE, press.held())
    }

    @Test
    fun timerBeforeUp() {
        press.down()
        assertEquals(OPTIONS, press.held())
        assertEquals(NONE, press.up(0, 2500, true))
    }

    @Test
    fun threeTapsAndReset() {
        assertEquals(HINT, tap(100))
        assertEquals(HINT, tap(280))
        assertEquals(PRIVATE, tap(650))
        assertEquals(HINT, tap(910))
    }

    @Test
    fun longGapsAndHoldsBreakATapSequence() {
        tap(900)
        tap(1800)
        assertEquals(HINT, tap(5800))
        assertEquals(1, press.taps)
        press.down()
        assertEquals(OPTIONS, press.held())
        assertEquals(HINT, tap(8500))
        assertEquals(1, press.taps)
    }

    @Test
    fun noPrivateActionWhenCallerHasNone() {
        repeat(4) {
            press.down()
            assertEquals(HINT, press.up(10, 100, false))
        }
    }
}
