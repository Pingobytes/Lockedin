package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SleepTest {
    private val today = LocalDate.of(2026, 12, 20)
    private fun nights(vararg last: Int) = Sleep.nights(last.reversed().mapIndexed { i, s -> today.minusDays(i.toLong()).toString() to s }.toMap(), today)

    @Test fun fourteenNightsOldestFirst() {
        val n = nights(2, 4)
        assertEquals(Sleep.NIGHTS, n.size)
        assertEquals(today, n.last().day)
        assertEquals(4, n.last().score)
        assertEquals(3.0, Sleep.average(n)!!, 0.001)
        assertNull(Sleep.average(nights()))
    }

    @Test fun poorNeedsTwoRecentAnswers() {
        assertFalse(Sleep.poor(nights(1)))
        assertTrue(Sleep.poor(nights(2, 2)))
        assertFalse(Sleep.poor(nights(3, 3)))
        assertFalse(Sleep.poor(nights(1, 1, 4, 4, 4, 4, 4)))
    }

    @Test fun warnOnlyNearAnExam() {
        val bad = nights(2, 1)
        assertTrue(Sleep.warn(7, bad))
        assertFalse(Sleep.warn(8, bad))
        assertFalse(Sleep.warn(null, bad))
        assertFalse(Sleep.warn(2, nights(5, 5)))
    }

    @Test fun wakeAndBedtime() {
        assertEquals(360 to Sleep.From.ALARM, Sleep.wake(360, 420, true, 400))
        assertEquals(420 to Sleep.From.OWN, Sleep.wake(15 * 60, 420, true, 400))
        assertEquals(400 to Sleep.From.NIGHT, Sleep.wake(null, -1, true, 400))
        assertEquals(420 to Sleep.From.USUAL, Sleep.wake(null, -1, false, 400))
        assertEquals(22 * 60 + 45, Sleep.bedtime(7 * 60, 8))
    }
}
