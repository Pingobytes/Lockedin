package com.lockedin.morning.learn

import org.junit.Assert.*
import org.junit.Test

class DawnTest {
    @Test fun spokenTimes() {
        val seven = 420
        mapOf("I must leave at half past eight" to 510, "leave at quarter to nine" to 525, "at 8:15" to 495, "at 8.15" to 495, "at eight" to 480, "in forty minutes" to 460, "in an hour" to 480, "in half an hour" to 450, "at 2 pm" to 840, "2 p.m." to 840, "at twenty past seven" to 440,
            "at noon" to 720, "at six" to 1080, "at 17:30" to 1050, "at one" to 780).forEach { (t, m) -> assertEquals(t, m, Dawn.time(t, seven)) }
        assertNull(Dawn.time("soon", seven))
    }
    @Test fun errands() {
        assertEquals("Buy milk on the way", Dawn.errand("Hi Tom, how are you? Can you buy milk on the way?")); assertEquals("The parcel is at the shop", Dawn.errand("The parcel is at the shop."))
        assertEquals("Call mum · Buy milk", Dawn.join("Call mum", " Buy  milk ")); assertEquals("Buy milk", Dawn.join("Buy milk", "Buy milk"))
    }
    @Test fun alarms() {
        val l = listOf(Dawn.Wake("Gym"), Dawn.Wake("Early gym")); assertEquals("Early gym", Dawn.match("Alarm 06:00 early gym", l)?.label); assertEquals("Gym", Dawn.match("GYM!", l)?.label); assertNull(Dawn.match("Work", l))
    }
    @Test fun minutes() {
        assertEquals(20, Dawn.saved(450, 480, 10)); val t = listOf(Dawn.Small("a", 5), Dawn.Small("b", 15), Dawn.Small("c", 30), Dawn.Small("d", 18, "x")); assertEquals("b", Dawn.fit(t, 20, "x")?.name)
        assertTrue(Dawn.missed(800, 780, false, false, true)); assertFalse(Dawn.missed(700, 780, false, false, true)); assertTrue(Dawn.inWindow(305, 300, 10)); assertFalse(Dawn.inWindow(310, 300, 10))
    }
}
