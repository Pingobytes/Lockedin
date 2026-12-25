package com.lockedin.morning.guard

import com.lockedin.morning.guard.Safety.Live
import org.junit.Assert.*
import org.junit.Test

class SafetyTest {
    @Test fun timelineHasStartLongerAndEnd() {
        var l = Safety.follow(emptyList(), listOf(Live("focus", "Focus", "why", 600_000), Live("gate", "Gate", "", 0)), 1_000, "")
        assertEquals(1, l.size)
        l = Safety.follow(l, listOf(Live("focus", "Focus", "why", 900_000)), 2_000, ""); assertEquals(listOf(2_000L), l[0].more); assertEquals(900_000, l[0].until)
        assertEquals("The time was over", Safety.follow(l, emptyList(), 900_100, "")[0].how); assertEquals("You used the exit", Safety.follow(l, emptyList(), 5_000, "You used the exit")[0].how)
        assertEquals(l, Safety.follow(l, listOf(Live("focus", "Focus", "why", 900_000)), 3_000, ""))
    }
    @Test fun exitMovesAboveTheKeyboard() {
        assertEquals(Safety.Place(0, true), Safety.place(2000, 1000, 900, 150, 140, 140, 130))
        assertEquals(Safety.Place(50, true), Safety.place(1000, 1000, 700, 350, 140, 140, 130))
        assertFalse(Safety.place(1000, 1000, 900, 150, 140, 140, 130).fits); assertFalse(Safety.place(1000, 100, 0, 150, 140, 140, 130).fits)
    }
    @Test fun fewerLimitsWin() {
        assertEquals(listOf("lesson", "night"), Safety.reconcile(true, false, false, true, service = false, enabled = true, paused = false))
        assertTrue(Safety.reconcile(true, true, true, true, service = true, enabled = true, paused = false).isEmpty())
        assertEquals("Pause all decides. It already covers work hours. No rule stays.", Safety.together(Safety.Ex.WORK, Safety.Ex.PAUSE))
        assertEquals("Both count. No rule stays.", Safety.together(Safety.Ex.HOLIDAY, Safety.Ex.WORK))
        assertTrue(Safety.together(Safety.Ex.PASS, Safety.Ex.ESSENTIAL).endsWith("opens in all of them."))
    }
    @Test fun threeTimesLonger() {
        val h = 3_600_000L; var x = Safety.longer(null, 0, h); assertEquals(0, x.times)
        for (i in 2..4) x = Safety.longer(x, (i - 1) * h, i * h); assertEquals(3, x.times); assertEquals(setOf("a"), Safety.review(Safety.State(longer = mapOf("a" to x))))
        assertEquals(0, Safety.longer(x, 60 * h, 70 * h).times)
    }
    @Test fun savedRulesComeBack() {
        val m = mapOf("enabled" to true, "leaveBy" to 480, "gatedApps" to "a,b", "geminiKey" to "secret")
        assertEquals(mapOf("enabled" to true, "leaveBy" to 480, "gatedApps" to "a,b"), Safety.unpack(Safety.pack(m)))
        assertNull(Safety.broken(m)); assertEquals("windowStartHour", Safety.broken(m + ("windowStartHour" to 40))); assertEquals("nightLock", Safety.broken(m + ("nightLock" to "yes")))
    }
    @Test fun smallRules() {
        assertTrue(Safety.stale(100, 200)); assertFalse(Safety.stale(300, 200)); assertFalse(Safety.stale(0, 200))
        assertEquals(setOf("w"), Safety.onlyWork(setOf("a", "b"), setOf("b", "w"))); assertEquals(20, Safety.fair(30, 10)); assertTrue(Safety.isLockNote(48)); assertFalse(Safety.isLockNote(11))
    }
}
