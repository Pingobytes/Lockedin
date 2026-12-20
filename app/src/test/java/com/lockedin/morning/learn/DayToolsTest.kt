package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DayToolsTest {
    private val day = LocalDate.of(2026, 12, 20)

    private fun unique(list: List<String>, atLeast: Int) {
        assertTrue("${list.size} < $atLeast", list.size >= atLeast)
        assertEquals(list.size, list.map { it.lowercase() }.toSet().size)
        assertTrue(list.all { it.isNotBlank() })
    }

    @Test fun contentIsLargeAndHasNoRepeats() {
        unique(Kind.ACTS, 60)
        unique(Questions.ALL, 120)
        assertEquals(listOf("Friends", "Family", "Work", "Deep", "Silly"), Talk.GROUPS.map { it.first })
        unique(Talk.GROUPS.flatMap { it.second }, 100)
        unique(WordList.ALL.map { it.word }, 150)
        assertTrue(WordList.ALL.all { it.meaning.endsWith(".") && it.example.isNotBlank() })
        unique(Riddles.ALL.map { it.ask }, 100)
        assertTrue(Riddles.ALL.all { it.answer.isNotBlank() })
        unique(Bored.ALL.map { it.text }, 100)
        for (m in listOf(5, 15, 60)) for (out in listOf(false, true)) assertTrue(Bored.fit(m, out).size >= 10)
    }

    @Test fun everyItemComesBeforeOneComesAgain() {
        for (size in listOf(1, 2, 37, 64, 74, 111, 128, 150))
            assertEquals(size, (0 until size).map { Daily.index(day.plusDays(it.toLong()), size) }.toSet().size)
        assertTrue(Daily.index(LocalDate.of(1960, 1, 1), 64) in 0..63)
    }

    @Test fun streaks() {
        val set = setOf(day.minusDays(1), day.minusDays(2), day.minusDays(10), day.minusDays(11), day.minusDays(12))
        assertEquals(2, Days.streak(set, day))
        assertEquals(3, Days.streak(set + day, day))
        assertEquals(0, Days.streak(set, day.plusDays(1)))
        assertEquals(3, Days.best(set))
        assertEquals(0, Days.best(emptySet()))
        assertEquals(set, Days.read(Days.write(set)))
        assertEquals(set, Days.flip(Days.flip(set, day), day))
        assertTrue(Days.read("").isEmpty())
    }

    @Test fun declutterCounts() {
        var list = Declutter.bump(emptyList(), day, "bin", 2, 1)
        list = Declutter.bump(list, day, "give", 3, 2)
        list = Declutter.bump(list, day, "keep", 4, 3)
        list = Declutter.bump(list, day, "bin", -5, 4)
        assertEquals(1, list.size)
        assertEquals(3, Declutter.gone(Declutter.on(list, day)))
        assertEquals(4, Declutter.total(list, "keep"))
        assertEquals(1, Declutter.number(day, day))
        assertEquals(30, Declutter.number(day, day.plusDays(29)))
        assertNull(Declutter.number(day, day.plusDays(30)))
        assertNull(Declutter.number(day, day.minusDays(1)))
    }

    @Test fun eyeRestRounds() {
        assertEquals(Eyes.At(false, Eyes.WORK, 0), Eyes.at(0))
        assertEquals(Eyes.At(true, Eyes.REST, 0), Eyes.at(Eyes.WORK))
        assertEquals(Eyes.At(false, Eyes.WORK, 1), Eyes.at(Eyes.WORK + Eyes.REST))
    }
}
