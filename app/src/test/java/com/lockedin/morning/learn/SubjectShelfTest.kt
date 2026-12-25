package com.lockedin.morning.learn

import com.lockedin.morning.learn.SubjectShelf.Filter
import com.lockedin.morning.learn.SubjectShelf.Lesson
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class SubjectShelfTest {
    private val a =
        Lesson(
            "1",
            "Forces and springs",
            "School",
            "Physics",
            mapOf(
                "style" to "Worked example",
                "level" to "Expert",
                "branches" to "Science/Forces",
                "practice" to "60",
                "requires" to "Newton, Energy",
                "equipment" to "Ruler, spring",
            ),
        )
    private val b = Lesson("2", "Elastic forces", "Tutor", "Mechanics")

    @Test
    fun strictFilters() {
        assertTrue(Filter(equipment = setOf("ruler", "spring")).reasons(a).isEmpty())
        assertTrue(Filter(equipment = setOf("ruler")).reasons(a).isNotEmpty())
        assertTrue(Filter(equipment = setOf("ruler")).reasons(b).isNotEmpty())
        assertTrue(Filter(level = 1).reasons(a).isNotEmpty())
        assertTrue(Filter(spoilers = true).reasons(b).isNotEmpty())
        assertTrue(Filter(requirements = mapOf("branches" to "science")).reasons(a).isEmpty())
        assertTrue(Filter(omit = setOf("forces")).reasons(a).isNotEmpty())
    }

    @Test
    fun audience() {
        assertEquals(100, Filter(preferPractice = 60).score(a))
        assertTrue(Filter(style = "Worked example").score(a) > Filter(style = "Interview").score(a))
        assertEquals(listOf("energy"), SubjectShelf.vocab(a, setOf("energy")))
        assertEquals(listOf(b), SubjectShelf.relatives(a, listOf(a, b)))
        assertEquals(listOf("art"), SubjectShelf.gaps(setOf("art", "physics"), listOf(a, b)))
        assertEquals(2, SubjectShelf.sample(listOf(a, b, b.copy(id = "3"))).size)
        assertEquals(setOf("A"), SubjectShelf.ceiling(listOf("A", "B", "A"), 2))
    }

    @Test
    fun seasons() {
        val day = LocalDate.of(2026, 12, 25)
        assertEquals("Summer", SubjectShelf.season(day, true))
        assertEquals("Winter", SubjectShelf.season(day, false))
        assertEquals("Spring", SubjectShelf.season(day.minusMonths(3), true))
    }

    @Test
    fun merge() {
        val combined =
            SubjectShelf.combine(mapOf("omit" to "live, spoilers"), mapOf("omit" to "scores, Live"))
        assertEquals(
            setOf("scores", "live", "spoilers"),
            SubjectShelf.terms(combined["omit"].orEmpty()),
        )
        assertEquals(a.extra, SubjectShelf.parse(SubjectShelf.json(a.extra)))
    }
}
