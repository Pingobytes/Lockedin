package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParkingTest {
    @Test fun addListAndSession() {
        var j = Parking.add("", "  call mum  ", 10)
        j = Parking.add(j, "buy\npens", 20)
        assertEquals(listOf("buy pens", "call mum"), Parking.open(j).map { it.text })
        assertEquals(listOf("call mum"), Parking.ofSession(j, 10).map { it.text })
        assertTrue(Parking.open(j).map { it.id }.distinct().size == 2)
    }

    @Test fun doneAndRemove() {
        var j = Parking.add(Parking.add("", "a", 1), "b", 1)
        j = Parking.setDone(j, 1, true)
        assertEquals(listOf("b"), Parking.open(j).map { it.text })
        assertEquals(2, Parking.ofSession(j, 1).size)
        j = Parking.remove(j, 2)
        assertTrue(Parking.open(j).isEmpty())
    }

    @Test fun limitsAndBadInput() {
        assertEquals("", Parking.add("", "   ", 1))
        assertTrue(Parking.read("not json").isEmpty())
        assertEquals(Parking.MAX_TEXT, Parking.read(Parking.add("", "x".repeat(500), 1))[0].text.length)
        var j = ""
        repeat(Parking.MAX) { j = Parking.add(j, "t$it", 1) }
        j = Parking.setDone(j, 50, true)
        j = Parking.add(j, "new", 1)
        val l = Parking.read(j)
        assertEquals(Parking.MAX, l.size)
        assertTrue(l.none { it.id == 50L })
        assertEquals("t0", l.first().text)
    }
}
