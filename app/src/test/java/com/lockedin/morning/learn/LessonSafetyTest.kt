package com.lockedin.morning.learn

import com.lockedin.morning.guard.Guard
import com.lockedin.morning.ui.theme.exitStep
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class LessonSafetyTest {
    @Test fun realEmergencySkipsBothStrictSteps() {
        for (mode in listOf("type", "wait")) {
            assertEquals("hold", exitStep(true, mode, "Real emergency"))
            assertEquals(mode, exitStep(true, mode, "Not today"))
            assertEquals(mode, exitStep(true, mode, null))
            assertEquals("hold", exitStep(false, mode, "Not today"))
        }
    }

    @Test fun smartLockCannotStartAtOrAfterDeparture() {
        assertTrue(Guard.canLockLesson(true, true, true, 479, 480))
        assertFalse(Guard.canLockLesson(true, true, true, 480, 480))
        assertFalse(Guard.canLockLesson(true, true, true, 481, 480))
        assertTrue(Guard.canLockLesson(true, true, false, 481, 480))
        assertFalse(Guard.canLockLesson(false, true, false, 481, 480))
        assertFalse(Guard.canLockLesson(true, false, true, 479, 480))
    }

    @Test fun deadlineIsTheStartOfTheMinuteEvenIfOnlyASecondRemains() {
        val now = ZonedDateTime.parse("2026-12-24T07:59:59+10:00")
        val end = now.plusSeconds(1).toInstant().toEpochMilli()
        assertEquals(end, Discovery.deadline(now, 500, listOf(480)))
        assertEquals(end, Discovery.deadline(now, 480, listOf(530)))
        assertEquals(end, Discovery.deadline(now.plusSeconds(12), 480, listOf(530)))
        assertEquals(end, Discovery.deadline(now.plusSeconds(15), 510, listOf(480, 530)))
        assertNull(Discovery.deadline(now, 450, listOf(430)))
    }
}
