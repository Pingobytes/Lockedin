package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PalaceTest {
    private fun items(vararg t: String) = t.map { Palace.Item(it) }

    @Test fun savesAndReadsBack() {
        val (json, id) = Palace.save("", 0, " Shopping ", listOf(Palace.Item(" milk ", "a cow"), Palace.Item(" "), Palace.Item("eggs")))
        val h = Palace.byId(json, id)!!
        assertEquals("Shopping", h.name)
        assertEquals(listOf(Palace.Item("milk", "a cow"), Palace.Item("eggs")), h.items)
        assertEquals(-1, h.best)
        assertEquals(12, Palace.clean(List(20) { Palace.Item("i$it") }).size)
        assertEquals(12, Palace.Place.values().size)
        assertEquals(0L, Palace.save(json, 0, "x", items(" ")).second)
        assertTrue(Palace.all("not json").isEmpty())
    }

    @Test fun bestScoresAndChanges() {
        var (json, id) = Palace.save("", 0, "a", items("x", "y"))
        json = Palace.record(json, id, false, 2)
        json = Palace.record(json, id, false, 1)
        json = Palace.record(json, id, true, 9)
        assertEquals(2, Palace.byId(json, id)!!.best)
        assertEquals(2, Palace.byId(json, id)!!.bestBack)
        // A new name or note keeps the scores. New item words do not.
        json = Palace.save(json, id, "b", listOf(Palace.Item("x", "note"), Palace.Item("y"))).first
        assertEquals(2, Palace.byId(json, id)!!.best)
        json = Palace.save(json, id, "b", items("x", "z")).first
        assertEquals(-1, Palace.byId(json, id)!!.best)
        assertNull(Palace.byId(Palace.remove(json, id), id))
    }

    @Test fun walkOrder() {
        assertEquals(listOf(0, 1, 2), Palace.order(3, false))
        assertEquals(listOf(2, 1, 0), Palace.order(3, true))
        assertTrue("Milk" in Palace.Place.Door.prompt("milk"))
    }
}
