package com.lockedin.morning.learn

import com.lockedin.morning.learn.RoundTable.Followup
import com.lockedin.morning.learn.RoundTable.Turn
import org.junit.Assert.*
import org.junit.Test

class RoundTableTest {
    @Test
    fun closedUntilComplete() {
        val t = Turn("", vote = "First", hours = 4)
        val a = listOf(t, t.copy(hours = 5))
        assertTrue(RoundTable.tally(a, 3).isEmpty())
        assertTrue(RoundTable.tally(a, 2).isEmpty())
        assertNull(RoundTable.range(a))
        val done = a + t.copy(vote = "Other", hours = 8)
        assertEquals(4..8, RoundTable.range(done))
        assertEquals(mapOf("First" to 2, "Other" to 1), RoundTable.tally(done, 3))
    }

    @Test
    fun roles() {
        for (n in 3..8) for (seat in 0 until n) assertEquals(
            n,
            (0 until n).map { RoundTable.role(seat, it, n) }.distinct().size,
        )
        assertEquals(
            listOf("A", "C"),
            RoundTable.groups(listOf("A", "B", "C"), listOf("I", "II"))["I"],
        )
    }

    @Test
    fun handover() {
        val log = listOf(Followup("Why?", "Evidence", ""), Followup("Next?", "", "A"))
        assertEquals(listOf("1. Why? → Evidence"), RoundTable.notes(log))
        assertEquals(listOf("Next? · A"), RoundTable.handover(log))
        val rows = listOf(Turn("A", topic = "I", uncertain = true, claims = setOf("II")))
        assertEquals(listOf("I"), RoundTable.unresolved(listOf("I", "II"), rows))
        assertEquals(setOf("I"), RoundTable.unclaimed(listOf("I", "II"), rows))
    }

    @Test
    fun writing() {
        assertEquals(listOf("Why?" to 2), RoundTable.cluster(listOf("Why?", " WHy  ", "!")))
        assertFalse(RoundTable.single("One. Two."))
        assertTrue(RoundTable.single("Use 2.5."))
        assertTrue(RoundTable.participation(listOf(1, 0, 3)).contains("75%"))
    }
}
