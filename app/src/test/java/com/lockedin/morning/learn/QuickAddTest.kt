package com.lockedin.morning.learn

import com.lockedin.morning.learn.QuickAdd.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class QuickAddTest {
    /** A Tuesday. */
    private val today = LocalDate.of(2026, 12, 22)
    private fun line(t: String, dayFirst: Boolean = true) = QuickAdd.line(t, today, dayFirst, 2)

    @Test fun exams() {
        line("bio exam 14 jan").let { assertEquals(Kind.Exam, it.kind); assertEquals("Bio", it.title); assertEquals(LocalDate.of(2027, 1, 14), it.day); assertTrue(it.ready) }
        line("Maths test on Friday").let { assertEquals("Maths", it.title); assertEquals(LocalDate.of(2026, 12, 25), it.day) }
        line("French exam").let { assertEquals(Kind.Exam, it.kind); assertNull(it.day); assertFalse(it.ready) }
        assertEquals(listOf("Cells", "Genes", "The heart"), line("bio exam 14 jan: cells, genes, the heart").names)
    }

    @Test fun homework() {
        line("history essay due friday").let { assertEquals(Kind.Homework, it.kind); assertEquals("History essay", it.title); assertEquals(LocalDate.of(2026, 12, 25), it.day) }
        line("read chapter 3 by tomorrow").let { assertEquals("Read chapter 3", it.title); assertEquals(today.plusDays(1), it.day) }
        line("hand in the lab report in 2 weeks").let { assertEquals(today.plusDays(14), it.day); assertEquals("Hand in the lab report", it.title) }
        assertEquals("Maths homework", line("maths hw on thu").title)
        assertEquals(LocalDate.of(2026, 12, 24), line("maths hw on thu").day)
    }

    @Test fun shopping() {
        assertEquals(listOf("Milk", "Bread", "Eggs"), line("buy milk, bread and eggs").names)
        assertEquals(Kind.Shop, line("Get some toothpaste").kind)
        assertEquals("Toothpaste", line("get some toothpaste").title)
    }

    @Test fun spending() {
        line("spent 4.50 on lunch").let { assertEquals(Kind.Spend, it.kind); assertEquals(450L, it.amount); assertEquals("Lunch", it.title); assertEquals("Food", it.category) }
        line("$12 cinema").let { assertEquals(1200L, it.amount); assertEquals("Fun", it.category) }
        line("paid 30 for the bus").let { assertEquals(3000L, it.amount); assertEquals("Bus", it.title); assertEquals("Travel", it.category) }
    }

    @Test fun datesHabitsAndThoughts() {
        line("mum's birthday 3 may").let { assertEquals(Kind.Date, it.kind); assertEquals("Mum", it.title); assertEquals(LocalDate.of(2027, 5, 3), it.day) }
        line("stretch every day").let { assertEquals(Kind.Habit, it.kind); assertEquals("Stretch", it.title) }
        line("ask Sam about the trip").let { assertEquals(Kind.Thought, it.kind); assertEquals("Ask Sam about the trip", it.title); assertTrue(it.ready) }
    }

    @Test fun daysInOtherForms() {
        fun day(t: String, first: Boolean = true) = QuickAdd.day(t, today, first).first
        assertEquals(LocalDate.of(2027, 1, 5), day("x 5/1")); assertEquals(LocalDate.of(2027, 5, 1), day("x 5/1", false))
        assertEquals(LocalDate.of(2026, 12, 25), day("x 12/25")); assertEquals(LocalDate.of(2026, 12, 25), day("x 25/12", false))
        assertEquals(LocalDate.of(2028, 3, 2), day("x March 2nd, 2028")); assertEquals(LocalDate.of(2026, 12, 29), day("x next tuesday"))
        assertNull(day("the sun is a star")); assertNull(day("31 feb")); assertNull(day("read 20 pages"))
        assertTrue(QuickAdd.dayFirst(Locale("en", "AU"))); assertFalse(QuickAdd.dayFirst(Locale.US))
    }

    @Test fun manyLines() {
        val l = QuickAdd.read("- bio exam 14 jan\n\n• buy milk\nhello", today, true, 2)
        assertEquals(listOf(Kind.Exam, Kind.Shop, Kind.Thought), l.map { it.kind })
    }
}
