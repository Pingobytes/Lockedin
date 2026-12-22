package com.lockedin.morning.guard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveInboxTest {
    private val base = LiveTimer.Now("Biology", 50 * 60, 40 * 60 + 30, true, breaks = listOf(25 * 60), nextBreak = 15 * 60 + 30)

    @Test fun faceOfARunningTimer() {
        val f = LiveTimer.face(base)
        assertEquals("Biology", f.title)
        assertEquals("Break in 16 min", f.text)
        assertTrue(f.counts)
        assertEquals(listOf(500), f.marks)
        assertEquals(9 * 60 * 1000 / (50 * 60), f.done)
        assertEquals(listOf(LiveTimer.PAUSE), f.actions)
    }

    @Test fun faceChangesOnceAMinute() {
        val keys = (0 until 180).map { LiveTimer.face(base.copy(left = base.left - it, nextBreak = base.nextBreak!! - it)).key }.distinct()
        assertTrue("${keys.size}", keys.size <= 7)
    }

    @Test fun stoppedAndBreak() {
        val stopped = LiveTimer.face(base.copy(running = false, canBreak = true))
        assertFalse(stopped.counts)
        assertEquals("Stopped", stopped.chip)
        assertEquals(listOf(LiveTimer.START, LiveTimer.BREAK), stopped.actions)
        val rest = LiveTimer.face(base.copy(running = false, rest = 120, restOf = 300))
        assertEquals("Break", rest.title)
        assertEquals(600, rest.done)
        assertEquals(listOf(LiveTimer.BACK), rest.actions)
        assertEquals(120, rest.leftSec)
        // In the exam hall and in silent study there is no Pause button.
        assertTrue(LiveTimer.face(base.copy(hall = true)).actions.isEmpty())
        assertTrue(LiveTimer.face(base.copy(plain = false)).actions.isEmpty())
        assertEquals("Stopped: I hear voices", LiveTimer.face(base.copy(running = false, plain = false, why = "Stopped: I hear voices")).title)
    }

    @Test fun ownBreak() {
        val min = 60_000L
        assertFalse(Study.mayBreak(14 * min, 0, 60 * min))
        assertTrue(Study.mayBreak(15 * min, 0, 60 * min))
        assertFalse(Study.mayBreak(29 * min, 15 * min, 60 * min))
        assertTrue(Study.mayBreak(30 * min, 15 * min, 60 * min))
        assertFalse(Study.mayBreak(59 * min, 15 * min, 60 * min))
        assertEquals(listOf(25), Study.breaksAt(50, 25))
        assertEquals(emptyList<Int>(), Study.breaksAt(50, 0))
    }

    @Test fun focusFace() {
        val f = LiveTimer.focus("Focus", "Until 10:25", 0, 25 * 60_000L, 5 * 60_000L)
        assertEquals(200, f.done)
        assertEquals(20 * 60, f.leftSec)
    }

    private val rules = Inbox.Rules("me", people = listOf("Mum", "José Ruiz"), apps = setOf("school"), hidden = "Sensitive notification content hidden")
    private fun holds(title: String, text: String = "hello", pkg: String = "com.whatsapp", category: String = "msg", ongoing: Boolean = false, summary: Boolean = false) =
        Inbox.holds(Inbox.Note(pkg, title, text, category, ongoing, summary), rules)

    @Test fun messagesWait() {
        assertTrue(holds("Tom"))
        assertTrue(holds("Mumbai trip"))
        assertTrue(holds("José"))
        assertTrue(holds("50% off", "Only today", "com.shop", "promo"))
    }

    @Test fun someComeThrough() {
        assertFalse(holds("Mum"))
        assertFalse(holds("MUM (2 messages)"))
        assertFalse(holds("Jose Ruiz"))
        assertFalse(holds("Tom", category = "call"))
        assertFalse(holds("Alarm", category = "alarm", pkg = "com.x"))
        assertFalse(holds("Homework", pkg = "school"))
        assertFalse(holds("Spotify", ongoing = true))
        assertFalse(holds("4 new messages", summary = true))
        assertFalse(holds("Anything", pkg = "me"))
        assertFalse(holds("Battery low", pkg = "com.android.systemui"))
        assertFalse(holds("My Bank", "Sensitive notification content hidden"))
    }

    @Test fun codes() {
        for (x in listOf("Your verification code is 482913", "G-482913 is your Google verification code", "123 456 is your OTP", "Tu código es 4821", "PIN: 9921")) assertTrue(x, Inbox.code(x))
        for (x in listOf("See you at 18:30", "The code is on the door", "Meeting 2026", "Order 482913 is on its way", "It costs $4500, use the code")) assertFalse(x, Inbox.code(x))
    }

    @Test fun waitAndCount() {
        assertEquals(24 * 60_000L + 4000, Inbox.waitMs(24 * 60))
        assertEquals(30 * 60_000L, Inbox.waitMs(7200))
        assertEquals(60_000L, Inbox.waitMs(5))
        assertEquals("WhatsApp 3, Gmail 2, X 1 and 2 more", Inbox.count(listOf("WhatsApp", "Gmail", "WhatsApp", "X", "Gmail", "WhatsApp", "Y", "Z")))
        assertEquals(listOf("Mum", "Dad"), Inbox.people(" Mum \n\nDad"))
    }
}
