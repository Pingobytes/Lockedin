package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InOrderTest {
    private val three = "One\n\n  Two  \nThree\n"

    @Test fun linesAreTrimmedAndEmptyOnesGo() = assertEquals(listOf("One", "Two", "Three"), InOrder.lines(three))

    @Test fun problemsInPlainWords() {
        assertNull(InOrder.problem("A", three))
        assertTrue(InOrder.problem(" ", three) != null)
        assertTrue(InOrder.problem("A", "a\nb") != null)
        assertTrue(InOrder.problem("A", (1..11).joinToString("\n")) != null)
        assertTrue(InOrder.problem("A", "a\na\na") != null)
    }

    @Test fun brokenJsonGivesAnEmptyList() {
        listOf("", "{", "{}", "[1,2]", "[{\"id\":1}]", "[{\"id\":1,\"s\":[\"a\"]}]").forEach { assertTrue(InOrder.all(it).isEmpty()) }
    }

    @Test fun saveChangeAndDelete() {
        val (json, id) = InOrder.save("", 0, "A", three)
        assertEquals(1L, id)
        val timed = InOrder.record(json, id, 5000, 0)
        assertEquals(5000L, InOrder.all(timed)[0].best)
        assertEquals(5000L, InOrder.all(InOrder.save(timed, id, "B", three).first)[0].best)
        assertEquals(0L, InOrder.all(InOrder.save(timed, id, "B", "x\ny\nz").first)[0].best)
        assertEquals(0L, InOrder.save(json, 0, "A", "a").second)
        assertTrue(InOrder.all(InOrder.delete(json, id)).isEmpty())
    }

    @Test fun onlyARoundWithoutMistakesCanBeTheBest() {
        val json = InOrder.save("", 0, "A", three).first
        assertEquals(0L, InOrder.all(InOrder.record(json, 1, 100, 1))[0].best)
        val best = InOrder.record(json, 1, 900, 0)
        assertEquals(900L, InOrder.all(InOrder.record(best, 1, 2000, 0))[0].best)
    }

    @Test fun theListIsFull() {
        var json = ""
        repeat(InOrder.MAX_LISTS) { json = InOrder.save(json, 0, "L$it", three).first }
        assertEquals(0L, InOrder.save(json, 0, "more", three).second)
    }

    @Test fun mixedIsNeverInTheRightOrder() {
        val lists = listOf(listOf("a", "b", "c"), listOf("a", "a", "b"), listOf("a", "b", "a", "b"))
        lists.forEach { steps ->
            repeat(200) { seed ->
                val mix = InOrder.mix(steps, kotlin.random.Random(seed))
                assertEquals(steps.indices.toList(), mix.sorted())
                assertNotEquals(steps, mix.map { steps[it] })
            }
        }
    }

    @Test fun sameWordsAreBothRight() {
        val steps = listOf("a", "b", "a")
        assertTrue(InOrder.right(steps, 0, 2))
        assertFalse(InOrder.right(steps, 1, 0))
        assertFalse(InOrder.right(steps, 3, 0))
    }
}
