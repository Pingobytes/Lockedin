package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MovesTest {
    @Test fun posesStayInTheBox() {
        Moves.ALL.forEach { m -> (m.a.all + m.b.all).forEach { p -> assertTrue(m.name, p.x in 0.05f..0.95f && p.y in 0.03f..0.95f) } }
    }

    @Test fun mixAndNext() {
        val m = Moves.ALL[0]
        assertEquals(m.a, Moves.mix(m.a, m.b, 0f))
        assertEquals((m.a.lHand.y + m.b.lHand.y) / 2, Moves.mix(m.a, m.b, 0.5f).lHand.y, 0.0001f)
        assertEquals(0, Moves.next(Moves.ALL.size - 1))
    }
}
