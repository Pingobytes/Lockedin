package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DeskClockTest {
    @Test fun words() {
        assertEquals("midnight", DeskClock.words(0, 0))
        assertEquals("noon", DeskClock.words(12, 4))
        assertEquals("four o'clock", DeskClock.words(16, 0))
        assertEquals("twenty past four", DeskClock.words(4, 20))
        assertEquals("twenty past four", DeskClock.words(4, 24))
        assertEquals("half past noon", DeskClock.words(12, 30))
        assertEquals("twenty-five to five", DeskClock.words(4, 35))
        assertEquals("quarter to noon", DeskClock.words(11, 45))
        assertEquals("five to midnight", DeskClock.words(23, 59))
        assertEquals("quarter past midnight", DeskClock.words(0, 15))
        assertEquals("quarter to one", DeskClock.words(12, 45))
    }

    @Test fun allStepsOfADay() {
        val all = (0 until 288).map { DeskClock.words(it / 12, it % 12 * 5) }
        val count = all.groupingBy { it }.eachCount()
        // Noon and midnight phrases come once a day; the others come in the morning and again 12 hours later.
        count.forEach { (s, n) -> assertEquals(s, if ("noon" in s || "midnight" in s) 1 else 2, n) }
        assertEquals(24 + 132, count.size)
        (0 until 144).filter { "noon" !in all[it] && "midnight" !in all[it] }.forEach { assertEquals(all[it], all[it + 144]) }
    }

    @Test fun dots() = assertEquals(listOf(0, 4, 0, 4), listOf(0, 4, 55, 59).map { DeskClock.dots(it) })

    @Test fun burnInStaysSmallAndMoves() {
        for (m in 29_000_000L until 29_001_500L) {
            val (x, y) = DeskClock.shift(m)
            assertTrue(x in -0.03f..0.03f && y in -0.03f..0.03f)
            assertNotEquals(DeskClock.shift(m), DeskClock.shift(m + 1))
        }
    }

    @Test fun nightHours() {
        assertEquals(listOf(true, true, false, false, true), listOf(22, 5, 6, 21, 0).map { DeskClock.night(it) })
    }

    private val monday = LocalDate.of(2026, 3, 2)
    private val maths = Timetable.Lesson("1", "Maths", 0b0000001, 9 * 60, 10 * 60)
    private val art = Timetable.Lesson("2", "Art", 0b0000100, 13 * 60, 14 * 60)
    private fun exam(days: Long) = Exams.Exam("e", "Biology", monday.plusDays(days).toString(), emptyList(), monday.toString())
    private fun task(days: Long, done: String = "") = Homework.Task("h", "Essay", "English", monday.plusDays(days).toString(), 30, done = done)
    private fun next(now: Int, exams: List<Exams.Exam> = emptyList(), tasks: List<Homework.Task> = emptyList()) =
        DeskClock.next(monday, now, listOf(maths, art), exams, tasks) { "$it" }

    @Test fun classOfTodayComesFirst() {
        assertEquals("Maths at 540", next(500, listOf(exam(1))))
        assertEquals("Maths now, until 600", next(560, listOf(exam(1))))
    }

    @Test fun thenTheNearestExamOrHomework() {
        assertEquals("Exam: Biology, tomorrow", next(700, listOf(exam(1)), listOf(task(3))))
        assertEquals("Homework: Essay, due today", next(700, listOf(exam(2)), listOf(task(0))))
        assertEquals("Homework: Essay, late", next(700, tasks = listOf(task(-2))))
        // On the same day the exam wins. Old exams and finished tasks do not count.
        assertEquals("Exam: Biology, in 3 days", next(700, listOf(exam(3)), listOf(task(3))))
        assertEquals("Art on Wednesday at 780", next(700, listOf(exam(-1), exam(30)), listOf(task(1, done = "2026-03-01"))))
    }

    @Test fun nothing() = assertNull(DeskClock.next(monday, 0, emptyList(), emptyList(), emptyList()))
}
