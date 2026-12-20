package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceDownTest {
    private fun feed(s: FaceDown.State, z: Float, from: Long, to: Long): Pair<FaceDown.State, List<Long>> {
        var st = s
        val runs = mutableListOf<Long>()
        for (t in from..to step 200) { st = FaceDown.step(st, z, t); if (st.runMs >= 0) runs += st.runMs }
        return st to runs
    }

    @Test fun countsAfterTheDebounce() {
        assertFalse(feed(FaceDown.State(), -9.8f, 0, 600).first.down)
        val (s, _) = feed(FaceDown.State(), -9.8f, 0, 2000)
        assertTrue(s.down)
        assertEquals(800L, s.since)
    }

    @Test fun aShortFlipDoesNothing() {
        val (a, _) = feed(FaceDown.State(), -9.8f, 0, 400)
        val (b, _) = feed(a, 9.8f, 600, 800)
        assertFalse(feed(b, -9.8f, 1000, 1600).first.down)
    }

    @Test fun pickUpGivesTheRunOnce() {
        val (down, _) = feed(FaceDown.State(), -9.8f, 0, 10_000)
        val (up, runs) = feed(down, 2f, 10_200, 13_000)
        assertFalse(up.down)
        // From the start at 800 ms to the first sample of the pick-up.
        assertEquals(listOf(9_400L), runs)
    }

    @Test fun aBumpOnTheDeskKeepsCounting() {
        val (down, _) = feed(FaceDown.State(), -9.8f, 0, 2000)
        val (bump, _) = feed(down, 3f, 2200, 2400)
        val (still, runs) = feed(bump, -9.8f, 2600, 5000)
        assertTrue(still.down)
        assertEquals(800L, still.since)
        assertTrue(runs.isEmpty())
        // Between the two limits it stays face down.
        assertTrue(feed(still, -7f, 5200, 9000).first.down)
    }

    @Test fun keepsTotalsAndBest() {
        var j = FaceDown.record("", 60)
        j = FaceDown.record(j, 30)
        j = FaceDown.record(j, 2)
        assertEquals(FaceDown.Stats(90, 60, 2), FaceDown.read(j))
        assertEquals(FaceDown.Stats(), FaceDown.read("not json"))
    }
}
