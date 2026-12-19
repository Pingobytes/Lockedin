package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PicturesTest {
    @Test fun boxFromAnyCorners() {
        val b = Pictures.box(0.8f, 0.9f, 0.2f, -1f)!!
        assertEquals(0.2f, b.x, 1e-5f); assertEquals(0f, b.y, 1e-5f)
        assertEquals(0.6f, b.w, 1e-5f); assertEquals(0.9f, b.h, 1e-5f)
        assertNull(Pictures.box(0.5f, 0.5f, 0.505f, 0.9f))
    }

    @Test fun topBoxWins() {
        val l = listOf(Pictures.Box(0f, 0f, 0.5f, 0.5f), Pictures.Box(0.2f, 0.2f, 0.5f, 0.5f))
        assertEquals(1, Pictures.hit(l, 0.3f, 0.3f))
        assertEquals(0, Pictures.hit(l, 0.1f, 0.1f))
        assertEquals(-1, Pictures.hit(l, 0.9f, 0.9f))
    }

    @Test fun storeChangeAndRemove() {
        val d = Pictures.Deck(5, "Cell", "e1", listOf(Pictures.Box(0.25f, 0.5f, 0.25f, 0.125f, "nucleus")))
        var j = Pictures.put("", d)
        assertEquals(listOf(d), Pictures.read(j))
        j = Pictures.put(j, d.copy(name = "Leaf"))
        assertEquals(listOf("Leaf"), Pictures.read(j).map { it.name })
        assertTrue(Pictures.read(Pictures.remove(j, 5)).isEmpty())
        assertTrue(Pictures.read("no json").isEmpty())
        assertTrue(Pictures.read("""[{"i":1,"b":[{"x":0.1}]}]""")[0].boxes.isEmpty())
    }

    @Test fun missedBoxComesBackBeforeTheEnd() {
        var r = Pictures.Round(listOf(0, 1, 2), 3)
        r = r.answer(false)
        assertEquals(listOf(1, 2, 0), r.queue)
        r = r.answer(true).answer(true)
        assertEquals(0, r.now)
        r = r.answer(false).answer(true)
        assertTrue(r.done)
        assertEquals(2, r.score)
    }
}
