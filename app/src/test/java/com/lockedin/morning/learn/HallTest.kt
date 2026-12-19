package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HallTest {
    @Test fun longPaperHasAllAnnouncements() {
        val c = Hall.cues(120 * 60, 10 * 60)
        assertEquals(listOf(600, 600 + 3600, 600 + 5400, 600 + 6900), c.map { it.atSec })
        assertEquals("You may start.", c[0].text)
    }

    @Test fun sameSecondBecomesOne() {
        val c = Hall.cues(60 * 60, 0)
        assertEquals(listOf("Halfway. 30 minutes left.", "5 minutes left."), c.map { it.text })
    }

    @Test fun shortPaperHasNoExtraAnnouncements() {
        assertEquals(emptyList<Hall.Cue>(), Hall.cues(10 * 60, 0))
    }

    @Test fun noticeAndNext() {
        val c = Hall.cues(90 * 60, 300)
        assertEquals("Reading time. Do not write.", Hall.notice(c, 0, 300))
        assertEquals("You may start.", Hall.notice(c, 300, 300))
        assertEquals("You may start.", Hall.notice(c, 0, 0))
        assertEquals(1, Hall.said(c, 300))
        assertEquals(300, Hall.nextIn(c, 0))
        assertNull(Hall.nextIn(c, 100_000))
    }

    @Test fun clockAngles() {
        assertEquals(90f, Hall.hourAngle(15 * 3600), 0.01f)
        assertEquals(180f, Hall.minuteAngle(1800), 0.01f)
    }
}
