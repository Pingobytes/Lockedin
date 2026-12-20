package com.lockedin.morning.learn

import com.lockedin.morning.learn.Mistakes.Why
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RedoTest {
    private fun d(day: Int) = LocalDate.of(2026, 12, day)
    private val base = Mistakes.add("", "bio", "Cells", "", Why.Gap, "2026-12-01")
    private fun one(j: String) = Mistakes.list(j, "bio")[0]
    private fun due(j: String, day: Int) = Mistakes.redoDue(Mistakes.list(j, "bio"), d(day)).size

    @Test fun comesBackAfterThreeAndSevenDays() {
        assertEquals(0, due(base, 3))
        assertEquals(1, due(base, 4))
        val j = Mistakes.passed(base, "bio", 1, "2026-12-04")
        assertFalse(one(j).fixed)
        assertEquals(0, due(j, 7))
        assertEquals(1, due(j, 8))
        val done = Mistakes.passed(j, "bio", 1, "2026-12-08")
        assertTrue(one(done).fixed)
        assertEquals(0, due(done, 30))
    }

    @Test fun aLateFirstRedoDoesNotAskAgainAtOnce() {
        val j = Mistakes.passed(base, "bio", 1, "2026-12-20")
        assertEquals(0, due(j, 20))
        assertEquals(1, due(j, 24))
    }

    @Test fun stillWrongStartsAgain() {
        val j = Mistakes.stillWrong(Mistakes.passed(base, "bio", 1, "2026-12-04"), "bio", 1, "2026-12-09")
        assertEquals(0, one(j).step)
        assertEquals("2026-12-01", one(j).day)
        assertEquals(0, due(j, 11))
        assertEquals(1, due(j, 12))
    }

    @Test fun notFixedAgainStartsFromToday() {
        val j = Mistakes.toggleFixed(Mistakes.toggleFixed(base, "bio", 1), "bio", 1, "2026-12-10")
        assertEquals(0, due(j, 12))
        assertEquals(1, due(j, 13))
    }

    @Test fun oldStoredEntriesStayReadable() {
        val old = """[{"id":"bio","e":[{"i":1,"t":"Cells","n":"x","w":"Gap","d":"2026-12-01","f":false},{"i":2,"t":"Old","w":"Time","d":"","f":false}]}]"""
        val l = Mistakes.list(old, "bio")
        assertEquals(2, l.size)
        assertEquals(0, l[0].step)
        assertEquals("", l[0].from)
        assertEquals("", l[0].last)
        assertEquals(listOf(1L), Mistakes.redoDue(l, d(4)).map { it.id })
        assertNull(Mistakes.dueDay(l[1]))
    }

    @Test fun oneBannerForAllExams() {
        var j = Mistakes.add(base, "chem", "Acids", "", Why.Gap, "2026-11-20")
        j = Mistakes.add(j, "gone", "Old", "", Why.Gap, "2026-11-01")
        assertEquals(2 to "chem", Mistakes.redoBanner(j, listOf("bio", "chem"), d(10)))
        assertNull(Mistakes.redoBanner(j, listOf("bio"), d(2)))
    }
}
