package com.lockedin.morning.learn

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SkillBookTest {
    private val day = LocalDate.of(2026, 7, 7)
    private val first =
        SkillBook.Entry(
            "Geometry",
            day,
            "Area",
            "12",
            "Practical",
            "Unaided",
            75,
            "Kitchen",
            "Visual",
            false,
            "",
            "",
        )

    @Test
    fun distinctEvidence() {
        val records =
            listOf(
                first,
                first.copy(date = day.plusDays(1)),
                first.copy(result = "With help", problem = "Volume"),
            )
        assertFalse(SkillBook.stats(records).single().achieved)
        assertNull(SkillBook.milestone(records))
        val last = first.copy(problem = "Perimeter", date = day.plusDays(8), context = "Garden")
        val all = records + last
        assertEquals(last, SkillBook.milestone(all))
        val stats = SkillBook.stats(all).single()
        assertEquals(75, stats.accuracy)
        assertEquals(8, stats.days)
        assertEquals(2, stats.settings)
        assertEquals(records, SkillBook.term(all, day))
    }
}
