package com.lockedin.morning.guard

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class RuleCheckTest {
    private val zone = ZoneId.of("Australia/Brisbane")
    private val monday = LocalDate.of(2026, 1, 5).atStartOfDay(zone).toInstant().toEpochMilli()
    private val plan =
        RuleCheck.Policy(
            true,
            0,
            0,
            0,
            false,
            540,
            1020,
            31,
            420..599,
            360..599,
            1320,
            420,
            true,
            true,
            listOf(FocusSchedule("a", "Test", 1320, 90, 1)),
        )

    @Test
    fun overnight() {
        assertTrue(RuleCheck.within(1320, 90, 1, 0, 1320))
        assertTrue(RuleCheck.within(1320, 90, 1, 1, 89))
        assertFalse(RuleCheck.within(1320, 90, 1, 1, 90))
        assertFalse(RuleCheck.within(1320, 90, 1, 0, 20))
        assertFalse(RuleCheck.within(720, 720, 127, 2, 720))
    }

    @Test
    fun precedence() {
        val t = monday + 24 * 3600000L
        fun check(p: RuleCheck.Policy) = RuleCheck.preview(p, t, zone)
        assertTrue(check(plan).any { it.contains("Test") })
        assertTrue(check(plan).any { it.contains("confirmation") })
        assertFalse(check(plan.copy(holiday = t + 1)).any { it.contains("Test") })
        assertTrue(check(plan.copy(paused = t + 1, observation = t + 1)).single().contains("Pause"))
        assertTrue(check(plan.copy(observation = t + 1)).single().contains("Observation"))
        assertEquals("Restrictions off", check(plan.copy(enabled = false)).single())
        assertTrue(
            RuleCheck.preview(plan.copy(work = true), monday + 9 * 3600000, zone)
                .single()
                .contains("Work hours")
        )
    }

    @Test
    fun restoreRequiresReview() {
        assertTrue(RuleCheck.startupReason(true, false, 1, 0, monday).isNotEmpty())
        assertTrue(RuleCheck.startupReason(false, true, 0, 0, monday).isNotEmpty())
        assertTrue(RuleCheck.startupReason(false, false, 0, 0, monday).isEmpty())
        assertTrue(
            RuleCheck.startupReason(false, true, 1, monday - RuleCheck.DAY * 14, monday)
                .isNotEmpty()
        )
        assertTrue(
            RuleCheck.startupReason(false, true, 1, monday - RuleCheck.DAY * 13, monday).isEmpty()
        )
    }

    @Test
    fun receiptIsMinimal() {
        assertEquals(
            mapOf("a" to true),
            RuleCheck.changed(
                mapOf("a" to true, "b" to true, "c" to false),
                mapOf("a" to false, "c" to false),
            ),
        )
    }
}
