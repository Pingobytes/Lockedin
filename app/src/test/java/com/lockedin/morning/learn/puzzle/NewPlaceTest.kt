package com.lockedin.morning.learn.puzzle

import org.junit.Assert.*
import org.junit.Test

class NewPlaceTest {
    private fun raw(second: String, opts: String = "\"A\",\"B\",\"C\"", name: String = "Leverage") = """Here: {"name":"$name","rule":"A long arm needs less force.","asks":[{"text":"A sailor lifts a heavy anchor with a bar. Where is the best place to push?","options":["At the end","Near the pivot","In the middle"]},{"text":"$second","options":[$opts]}]} done"""

    @Test fun `a new situation is kept`() {
        val m = NewPlace.read(raw("A nurse opens a stuck door. Which side needs the smallest push?"), "Levers")!!
        assertEquals("Levers", m.lesson); assertEquals("At the end", NewPlace.idea(m).asks[0].options[0])
    }
    @Test fun `the same situation again is refused`() = assertNull(NewPlace.read(raw("A sailor lifts a heavy anchor with a bar. Where must they push?"), "x"))
    @Test fun `bad forms are refused`() {
        assertNull(NewPlace.read("no json", "x"))
        assertNull(NewPlace.read(raw("A nurse opens a stuck door. Which side is best?", "\"A\",\"a\",\"C\""), "x"))
        assertNull(NewPlace.read(raw("A nurse uses leverage on a stuck door. Which side is best?"), "x"))
    }
}
