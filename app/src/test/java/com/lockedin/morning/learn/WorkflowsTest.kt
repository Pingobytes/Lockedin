package com.lockedin.morning.learn

import org.junit.Assert.*
import org.junit.Test

class WorkflowsTest {
    @Test
    fun positionsUseEverySlot() {
        repeat(32) { seed ->
            val slots = Workflows.balanced(List(20) { 4 }, kotlin.random.Random(seed))
            assertTrue(slots.zipWithNext().none { it.first == it.second })
            assertTrue(slots.chunked(4).all { it.toSet() == setOf(0, 1, 2, 3) })
        }
    }

    @Test
    fun departureBudget() {
        val b = Workflows.budget(462, 480, emptyList(), 8, 3, 5, 0)
        assertEquals(2, b.left)
        assertEquals(10, b.capacity)
    }

    @Test
    fun schoolWins() {
        val b = Workflows.budget(462, 500, listOf(420, 480, 501), 8, 3, 5, 4)
        assertEquals(-2, b.left)
        assertEquals(6, b.capacity)
    }

    @Test
    fun noRollover() {
        assertEquals(0, Workflows.budget(510, 480, listOf(590), 3, 1, 0, 0).capacity)
    }

    @Test
    fun mixIsWeightedAndStable() {
        val result = Workflows.blend(listOf(1, 2, 4, 0), 7)
        assertEquals(mapOf(0 to 1, 1 to 2, 2 to 4), result.groupingBy { it }.eachCount())
        assertEquals(result, Workflows.blend(listOf(1, 2, 4, 0), 7))
        assertTrue(Workflows.blend(listOf(0, 0), 7).isEmpty())
    }

    @Test
    fun lastCompleteThought() {
        val list =
            Workflows.cues(
                "[00:00] Intro.\n[00:05] An example starts\n[00:10] and ends.\n[00:14] The next"
            )
        assertEquals(5, Workflows.thought(list, 16))
        assertEquals(5, Workflows.thought(list, 16, true))
        assertEquals(0, Workflows.thought(list, 4))
        assertEquals(37, Workflows.thought(emptyList(), 47))
        assertEquals(3605, Workflows.cues("[1:00:05] Hello").single().sec)
    }

    @Test
    fun sourceIsLocalAndRelevant() {
        val source = "[0:01] An apple falls.\n[0:05] Gravity is a force.\n[0:20] End."
        assertTrue(Workflows.passage(source, "0:06", "").contains("Gravity"))
        assertTrue(Workflows.passage(source, "", "Define gravity").contains("Gravity"))
        assertEquals("", Workflows.passage(source, "", "Photosynthesis"))
    }

    @Test
    fun scoringNeverCountsExcludedItems() {
        assertEquals(0, Workflows.countNeeded(0, 80))
        assertEquals(1, Workflows.countNeeded(1, 60))
        assertEquals(3, Workflows.countNeeded(4, 75))
    }

    @Test
    fun rubricFindsMultipleParagraphs() {
        val paragraphs =
            listOf("Growth and inflation", "Price inflation affects growth.", "Growth alone.")
        assertEquals(listOf(0, 1), Workflows.evidence(paragraphs, "Inflation and growth"))
        assertEquals(emptyList<Int>(), Workflows.evidence(paragraphs, "with the"))
    }

    @Test
    fun bothClipsStayInRange() {
        for (a in 0..100 step 5) for (b in 0..72 step 6) {
            val r = Workflows.aligned(100, 72, a, b)
            assertTrue(0 in r)
            assertTrue(r.all { it + a in 0..100 && it + b in 0..72 })
            assertTrue(a + r.first == 0 || b + r.first == 0)
            assertTrue(a + r.last == 100 || b + r.last == 72)
        }
    }

    @Test
    fun raceUsesDistanceAndTime() {
        assertEquals(2.5, Workflows.paceDistance(5.0, 25.0, 750.0), .001)
        assertEquals(5.0, Workflows.paceDistance(5.0, 12.5, 750.0), .001)
        assertEquals(0.0, Workflows.paceDistance(5.0, 0.0, 750.0), .001)
    }
}
