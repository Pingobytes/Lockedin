package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class DayPhotosTest {
    private val today = LocalDate.of(2026, 12, 22)
    private fun ago(n: Long) = today.minusDays(n)

    @Test fun fileNames() {
        assertEquals("2026-12-22.jpg", DayPhotos.fileName(today))
        assertEquals(today, DayPhotos.day("2026-12-22.jpg"))
        for (bad in listOf("2026-02-30.jpg", "2026-12-22.jpg.part", "2026-12-22.png", "+12026-12-22.jpg", "notes.jpg", ".jpg", ""))
            assertNull(bad, DayPhotos.day(bad))
    }

    @Test fun streak() {
        assertEquals(0, DayPhotos.streak(emptySet(), today))
        assertEquals(3, DayPhotos.streak(setOf(ago(0), ago(1), ago(2), ago(4)), today))
        // Today without a photo does not break it yet.
        assertEquals(2, DayPhotos.streak(setOf(ago(1), ago(2)), today))
        assertEquals(0, DayPhotos.streak(setOf(ago(2), ago(3)), today))
    }

    @Test fun monthGrid() {
        // February 2028 is a leap month that starts on a Tuesday.
        val g = DayPhotos.monthGrid(YearMonth.of(2028, 2))
        assertNull(g[0])
        assertEquals(LocalDate.of(2028, 2, 1), g[1])
        assertEquals(29, g.count { it != null })
        assertEquals(35, g.size)
        // June 2026 starts on a Monday, and March 2026 on a Sunday.
        assertEquals(LocalDate.of(2026, 6, 1), DayPhotos.monthGrid(YearMonth.of(2026, 6))[0])
        val march = DayPhotos.monthGrid(YearMonth.of(2026, 3))
        assertEquals(LocalDate.of(2026, 3, 1), march[6])
        assertEquals(42, march.size)
    }

    @Test fun pastDays() {
        assertTrue(DayPhotos.canAdd(today, today))
        assertTrue(DayPhotos.canAdd(ago(7), today))
        assertFalse(DayPhotos.canAdd(ago(8), today))
        assertFalse(DayPhotos.canAdd(today.plusDays(1), today))
    }

    @Test fun filmSelection() {
        val days = listOf(ago(0), ago(400), ago(29), ago(30), LocalDate.of(2026, 1, 1))
        assertEquals(listOf(ago(29), ago(0)), DayPhotos.film(days, today, DayPhotos.Film.MONTH))
        assertEquals(listOf(LocalDate.of(2026, 1, 1), ago(30), ago(29), ago(0)), DayPhotos.film(days, today, DayPhotos.Film.YEAR))
        assertEquals(days.sorted(), DayPhotos.film(days, today, DayPhotos.Film.ALL))
    }

    @Test fun linesRoundTripAndLimits() {
        var json = DayPhotos.withLine("", today, "A \"good\" day\nat the beach")
        json = DayPhotos.withLine(json, ago(1), "x".repeat(200))
        val map = DayPhotos.lines(json)
        assertEquals("A \"good\" day at the beach", map["2026-12-22"])
        assertEquals(DayPhotos.MAX_LINE, map["2026-12-21"]!!.length)
        assertEquals(setOf("2026-12-22"), DayPhotos.lines(DayPhotos.withLine(json, ago(1), "")).keys)
        assertTrue(DayPhotos.lines("{broken").isEmpty())
        assertTrue(DayPhotos.lines("[1]").isEmpty())
        assertTrue(DayPhotos.lines("""{"nonsense":"a","2026-12-22":5}""").isEmpty())
    }

    @Test fun notice() {
        assertFalse(DayPhotos.needsNotice(false, 18 * 60 + 59))
        assertTrue(DayPhotos.needsNotice(false, 19 * 60))
        assertTrue(DayPhotos.needsNotice(false, 21 * 60))
        assertFalse(DayPhotos.needsNotice(false, 21 * 60 + 1))
        assertFalse(DayPhotos.needsNotice(true, 20 * 60))
    }
}
