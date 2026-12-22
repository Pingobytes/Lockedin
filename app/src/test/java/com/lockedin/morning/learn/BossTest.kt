package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class BossTest {
    private val day = LocalDate.of(2026, 12, 1)
    private fun work(vararg w: Pair<Int, Boss.Day>) = w.associate { (n, d) -> day.plusDays(n.toLong()) to d }
    private fun fight(chapters: Int, days: Long, today: Long, w: Map<LocalDate, Boss.Day> = emptyMap(), won: LocalDate? = null) = Boss.fight(day, day.plusDays(days), chapters, day.plusDays(today), w, won)
    private fun hit(minutes: Int = 0, right: Int = 0, chapters: Int = 0, tests: Int = 0) = Boss.Day(day, minutes, right, chapters, tests)

    @Test fun `each subject has its monster`() {
        for ((title, form) in listOf("Biology" to Boss.Form.Cells, "AP Calculus" to Boss.Form.Numbers, "IT" to Boss.Form.Bug, "Italian" to Boss.Form.Ink, "Physical chemistry" to Boss.Form.Storm,
            "Organic Chemistry" to Boss.Form.Flask, "History" to Boss.Form.Mummy, "Geography" to Boss.Form.Lava, "Biography reading" to Boss.Form.Cells, "" to Boss.Form.Fur, "Final 2" to Boss.Form.Fur)) assertEquals(title, form, Boss.form(title))
    }

    @Test fun `work takes life and a day off gives some back`() {
        assertEquals(40 * 2 + 15 * 10, Boss.most(2, day, day.plusDays(10)))
        assertEquals(15 * 60, Boss.most(0, day, day.plusDays(400)))
        val f = fight(2, 10, 3, work(0 to hit(minutes = 30, right = 10), 2 to hit(chapters = 1)))
        // 230 - 50 = 180. Day 1 is off: + 7. Then - 40. Today is not over, so nothing comes back.
        assertEquals(listOf(180, 187, 147, 147), f.days.map { it.life })
        assertEquals(7, f.days[1].healed); assertEquals(0, f.days[3].healed); assertEquals(90, f.hits)
        assertNull(f.beaten)
    }

    @Test fun `it never gets more than its full life, and the first day is free`() = assertEquals(listOf(230, 230, 230), fight(2, 10, 2).days.map { it.life })

    @Test fun `it stays down when you beat it`() {
        val w = work(0 to hit(tests = 50, minutes = 120), 1 to hit(minutes = 60))
        val f = fight(2, 10, 8, w)
        assertEquals(day.plusDays(1), f.beaten); assertEquals(0, f.life); assertEquals(Boss.Mood.Beaten, f.mood); assertEquals(0, Boss.pace(f, 2))
        // A saved win counts, also when a chapter comes later and the numbers are not enough any more.
        assertEquals(0, fight(9, 10, 8, w, won = day.plusDays(1)).life)
    }

    @Test fun `it says how fast you must go`() {
        val f = fight(2, 10, 0)
        assertEquals(23, Boss.pace(f, 10)); assertEquals(230, Boss.pace(f, 0)); assertEquals(230, Boss.pace(f, -3))
        assertEquals(listOf(Boss.Mood.Strong, Boss.Mood.Tired, Boss.Mood.Weak, Boss.Mood.Beaten), listOf(100, 60, 20, 0).map { Boss.mood(it, 100) })
        assertTrue(Boss.talk(f, day, 10).contains("10 days")); assertTrue(Boss.talk(f, day, 1).contains("1 day."))
        assertTrue(Boss.talk(fight(2, 10, 0, work(0 to hit(chapters = 1))), day, 10).contains("chapter"))
        assertTrue(Boss.talk(fight(2, 10, 2, work(0 to hit(minutes = 30))), day.plusDays(2), 8).contains("day off"))
    }

    @Test fun `each monster has four pictures`() {
        val s = Boss.read(File("src/main/assets/bosses.txt").readText())
        assertEquals(emptyList<String>(), Boss.Form.entries.flatMap { f -> Boss.Mood.entries.flatMap { m -> Boss.draw(s, f, m).errors.map { "${f.id} ${m.key}: $it" } } })
        assertEquals(Boss.Form.entries.size, Boss.Form.entries.map { it.boss }.toSet().size)
    }
}
