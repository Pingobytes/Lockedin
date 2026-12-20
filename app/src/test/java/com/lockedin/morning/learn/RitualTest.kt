package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RitualTest {
    @Test fun offByDefaultWithSuggestions() {
        val s = Ritual.read("")
        assertFalse(s.on)
        assertFalse(s.shows)
        assertEquals(Ritual.SUGGESTED, s.items)
    }

    @Test fun savesAndReads() {
        val s = Ritual.State(true, listOf("Water", "Desk \"clear\""))
        assertEquals(s, Ritual.read(Ritual.write(s)))
        assertTrue(s.shows)
        assertFalse(s.copy(items = emptyList()).shows)
    }

    @Test fun atMostSixAndNoDoubles() {
        var s = Ritual.State()
        s = Ritual.add(s, "  ")
        s = Ritual.add(s, "desk CLEAR")
        assertEquals(4, s.items.size)
        s = Ritual.add(Ritual.add(Ritual.add(s, "five"), "six"), "seven")
        assertEquals(Ritual.MAX_ITEMS, s.items.size)
        assertFalse("seven" in s.items)
        assertFalse("six" in Ritual.remove(s, "six").items)
    }
}
