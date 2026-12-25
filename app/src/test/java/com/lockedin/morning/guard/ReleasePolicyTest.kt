package com.lockedin.morning.guard

import org.junit.Assert.*
import org.junit.Test

class ReleasePolicyTest {
    @Test
    fun absoluteLimitIncludesBreaks() {
        assertEquals(61000L, ReleasePolicy.deadline(1000L, 1, 0))
        assertEquals(9100L, ReleasePolicy.deadline(1000L, 10, 9100))
        assertEquals(9001000L, ReleasePolicy.deadline(1000L, 0, 0))
        assertEquals(36001000L, ReleasePolicy.deadline(1000L, Int.MAX_VALUE, 0))
    }

    private fun fault(
        now: Long = 1000,
        start: Long = 900,
        end: Long = 1500,
        reboot: Boolean = false,
        crashes: Int = 0,
        phase: String = "VIDEO",
        hasVideo: Boolean = true,
    ) = ReleasePolicy.fault(now, start, end, reboot, crashes, phase, hasVideo)

    @Test
    fun resumesOnlyCoherentState() {
        assertNull(fault())
        assertNull(fault(phase = "PICKING", hasVideo = false))
        assertNotNull(fault(phase = "INVALID"))
        assertNotNull(fault(phase = "QUIZ", hasVideo = false))
        assertNotNull(fault(end = 1000))
        assertNotNull(fault(start = 1001))
        assertNotNull(fault(end = Long.MAX_VALUE))
    }

    @Test
    fun crashesAndRebootFailOpen() {
        assertNotNull(fault(reboot = true))
        assertNull(fault(crashes = 1))
        assertNotNull(fault(crashes = 2))
    }
}
