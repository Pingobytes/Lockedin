package com.lockedin.morning.learn

import com.lockedin.morning.core.PhoneCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ExamDaysTest {
    private val d0 = LocalDate.of(2026, 12, 22)
    private fun days(n: Int, busy: (Int) -> List<Pair<Int, Int>> = { emptyList() }) = (0 until n).map { ExamDays.Day(d0.plusDays(it.toLong()), busy(it)) }
    private val bio = ExamDays.Job("exam:b", "Biology", d0.plusDays(8), listOf("Cells", "Plants", "Blood", "Genes"), 45)

    @Test fun theWorkIsDivided() {
        val o = ExamDays.plan(days(9), listOf(bio), 960, 1260, 120, d0, 600)
        assertTrue(o.short.isEmpty())
        assertEquals(180, o.blocks.filter { it.what != "Review" }.sumOf { it.min })
        assertTrue(o.blocks.groupBy { it.day }.all { (_, l) -> l.sumOf { it.min } <= 60 })
        assertEquals(listOf("Cells", "Cells", "Plants", "Blood", "Blood", "Genes"), o.blocks.filter { it.what != "Review" }.map { it.what })
        // The last two days are for review. The day of the exam has nothing.
        assertEquals(listOf(6L, 7L), o.blocks.filter { it.what == "Review" }.map { it.day.toEpochDay() - d0.toEpochDay() })
    }

    @Test fun appointmentsStayFree() {
        val o = ExamDays.plan(days(9) { if (it % 2 == 0) listOf(900 to 1300) else listOf(1000 to 1100) }, listOf(bio), 960, 1260, 120, d0, 600)
        assertEquals(0, o.free[d0])
        assertTrue(o.blocks.none { (it.day.toEpochDay() - d0.toEpochDay()) % 2 == 0L })
        assertTrue(o.blocks.all { it.end <= 990 || it.start >= 1110 })
        assertTrue(o.short.isEmpty())
    }

    @Test fun itSaysWhatDoesNotFit() {
        val o = ExamDays.plan(days(3), listOf(bio.copy(exam = d0.plusDays(2), chapters = List(10) { "C$it" })), 960, 1260, 90, d0, 600)
        assertEquals(450 - o.blocks.sumOf { it.min }, o.short["exam:b"])
        assertTrue(o.blocks.sumOf { it.min } in 150..180)
    }

    @Test fun lateTodayAndNoChapters() {
        val o = ExamDays.plan(days(4), listOf(bio.copy(exam = d0.plusDays(3), chapters = emptyList())), 960, 1260, 120, d0, 1250)
        assertEquals(listOf(1L, 2L), o.blocks.map { it.day.toEpochDay() - d0.toEpochDay() })
        assertTrue(o.blocks.all { it.what == "Review" && it.min == 30 })
    }

    @Test fun eventsOverMidnight() {
        val z = ZoneId.of("Australia/Sydney")
        fun ms(d: LocalDate, h: Int) = d.atTime(h, 0).atZone(z).toInstant().toEpochMilli()
        assertEquals(listOf(Triple(d0, 600, 720)), PhoneCalendar.parts(ms(d0, 10), ms(d0, 12), z))
        assertEquals(listOf(Triple(d0, 1320, 1440), Triple(d0.plusDays(1), 0, 120)), PhoneCalendar.parts(ms(d0, 22), ms(d0.plusDays(1), 2), z))
        assertEquals(listOf(Triple(d0, 1320, 1440)), PhoneCalendar.parts(ms(d0, 22), ms(d0.plusDays(1), 0), z))
    }
}
