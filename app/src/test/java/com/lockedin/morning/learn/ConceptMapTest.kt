package com.lockedin.morning.learn

import org.junit.Assert.*
import org.junit.Test

class ConceptMapTest {
    private fun links(vararg lines: String) =
        ConceptMap(lines.map { ConceptMap.parse("$it | Book")!! })

    private val graph =
        links("A|Defines|B", "B|Cause|C", "D|Example|A", "E|Evidence|B", "C|Analogy|Z", "Q|Cause|R")

    @Test
    fun closestKnown() {
        assertEquals(listOf("C", "B", "E"), graph.shortest("C", setOf("E", "D")))
        assertEquals(listOf("C"), graph.shortest("C", setOf("C")))
        assertTrue(graph.shortest("C", setOf("Q")).isEmpty())
        assertEquals(setOf("A"), graph.examplesOnly)
    }

    @Test
    fun directions() {
        assertEquals(listOf("A", "E", "B", "C"), graph.plan("C", emptySet()).study)
        assertEquals(listOf("C"), graph.plan("C", setOf("B")).study)
        assertEquals(setOf("B", "C"), graph.affected("A"))
        assertEquals(setOf("B"), graph.middle("A", "C"))
        assertEquals(listOf("C" to "Z"), graph.gaps(listOf("A", "B", "C", "Z")))
    }

    @Test
    fun cycleBlocked() {
        val m = links("A|Defines|B", "B|Defines|A", "B|Needs|C")
        assertEquals(setOf("A", "B"), m.circular.toSet())
        assertEquals(setOf("A", "B", "C"), m.plan("C", emptySet()).blocked)
        assertEquals(listOf("B", "C"), m.plan("C", setOf("A")).study)
    }

    @Test
    fun sourceRequired() {
        assertNull(ConceptMap.parse("A|Cause|B|"))
        assertNull(ConceptMap.parse("A|Connects|B|Source"))
        assertEquals("Notes", ConceptMap.parse(" Fact | Example | Idea | Notes")!!.source)
    }
}
