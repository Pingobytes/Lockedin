package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuessTimeTest {
    private fun done(guess: Int, real: Long, id: Long = real) = GuessTime.Done(id, "t", guess, real)

    @Test fun timesATaskAcrossASave() {
        var s = GuessTime.start(GuessTime.State(), " Maths ", 10, 1_000)
        s = GuessTime.read(GuessTime.write(s))
        assertEquals("Maths", s.running!!.name)
        s = GuessTime.finish(s, 1_000 + 14 * 60_000)
        assertNull(s.running)
        assertEquals(840L, s.done.single().real)
    }

    @Test fun refusesBadStarts() {
        val empty = GuessTime.State()
        assertEquals(empty, GuessTime.start(empty, "  ", 10, 1))
        assertEquals(empty, GuessTime.start(empty, "a", 0, 1))
        assertEquals(empty, GuessTime.start(empty, "a", 1000, 1))
        val one = GuessTime.start(empty, "a", 5, 1)
        assertEquals(one, GuessTime.start(one, "b", 5, 2))
        assertNull(GuessTime.cancel(one).running)
    }

    @Test fun clockNeverGoesBelowZeroOrAboveADay() {
        val r = GuessTime.Running("a", 5, 10_000_000)
        assertEquals(0L, r.seconds(0))
        assertEquals(GuessTime.MAX_REAL, r.seconds(Long.MAX_VALUE / 2))
    }

    @Test fun keepsTheLastSixty() {
        var s = GuessTime.State()
        for (i in 1..70) s = GuessTime.finish(GuessTime.start(s, "t$i", 1, i * 100_000L), i * 100_000L + 60_000)
        assertEquals(60, s.done.size)
        assertEquals("t11", s.done.first().name)
    }

    @Test fun factorIsTheMedianFromThreeTasks() {
        assertNull(GuessTime.factor(listOf(done(1, 60), done(1, 120))))
        assertEquals(2.0, GuessTime.factor(listOf(done(1, 600), done(1, 60), done(1, 120)))!!, 1e-9)
        assertEquals(1.5, GuessTime.factor(listOf(done(1, 600), done(1, 60), done(1, 120), done(1, 60, 4)))!!, 1e-9)
        assertEquals(28, GuessTime.plan(20, 1.4))
        assertEquals(1, GuessTime.plan(5, 0.01))
        assertEquals("1.4", GuessTime.times(1.4))
    }

    @Test fun brokenJsonIsEmpty() {
        assertEquals(GuessTime.State(), GuessTime.read(""))
        assertEquals(GuessTime.State(), GuessTime.read("[1]"))
        assertTrue(GuessTime.read("{\"d\":[1,{\"n\":\"a\",\"g\":0}]}").done.isEmpty())
    }
}
