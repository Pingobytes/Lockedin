package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CapsuleTest {
    private val today = LocalDate.of(2026, 1, 31)
    private fun one(opens: LocalDate = today.plusDays(10)) = Capsule.add("", "Exam", "Hello", opens, today, 5)

    @Test fun addsOnlyWithTextAndAFutureDay() {
        assertEquals("", Capsule.add("", "a", "  ", today.plusDays(1), today, 1))
        assertEquals("", Capsule.add("", "a", "x", today, today, 1))
        assertEquals("A note to me", Capsule.read(Capsule.add("", " ", "x", today.plusDays(1), today, 1))[0].title)
    }

    @Test fun capsTextAndCount() {
        var raw = ""
        repeat(Capsule.MAX + 3) { raw = Capsule.add(raw, "t".repeat(100), "x".repeat(3000), today.plusDays(1), today, 1) }
        val all = Capsule.read(raw)
        assertEquals(Capsule.MAX, all.size)
        assertEquals(Capsule.MAX, all.map { it.id }.distinct().size)
        assertEquals(Capsule.MAX_TEXT, all[0].text.length)
        assertEquals(Capsule.MAX_TITLE, all[0].title.length)
    }

    @Test fun staysClosedUntilItsDay() {
        val raw = one()
        val c = Capsule.read(raw)[0]
        assertEquals(10, c.left(today))
        assertEquals(0.5f, c.progress(today.plusDays(5)), 0.001f)
        assertEquals(false, Capsule.read(Capsule.open(raw, c.id, today.plusDays(9)))[0].opened)
        assertTrue(Capsule.read(Capsule.open(raw, c.id, today.plusDays(10)))[0].opened)
    }

    @Test fun tellsOnceAndAlsoWhenTheDayWasMissed() {
        val raw = one()
        assertNull(Capsule.notice(raw, today.plusDays(9)))
        assertNotNull(Capsule.notice(raw, today.plusDays(10)))
        assertNotNull(Capsule.notice(raw, today.plusDays(30)))
        val told = Capsule.told(raw, today.plusDays(10))
        assertNull(Capsule.notice(told, today.plusDays(10)))
    }

    @Test fun openedCapsuleIsNotTold() {
        val raw = one()
        assertNull(Capsule.notice(Capsule.open(raw, Capsule.read(raw)[0].id, today.plusDays(10)), today.plusDays(10)))
    }

    @Test fun brokenJsonIsEmpty() {
        assertTrue(Capsule.read("").isEmpty())
        assertTrue(Capsule.read("{}").isEmpty())
        assertTrue(Capsule.read("[1,{\"x\":\"a\",\"o\":\"soon\"}]").isEmpty())
        assertNull(Capsule.notice("oops", today))
    }

    @Test fun removes() {
        val raw = one()
        assertTrue(Capsule.read(Capsule.remove(raw, Capsule.read(raw)[0].id)).isEmpty())
    }
}
