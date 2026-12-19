package com.lockedin.morning.learn

import com.lockedin.morning.data.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

class GardenTest {
    private val monday = LocalDate.of(2026, 12, 14)
    private fun row(day: String, sec: Int, subject: String = "📚 Textbook", kind: String = "timer", t: Long = 0) =
        StudySession(day = day, t = t, subject = subject, kind = kind, sec = sec, stops = 0, reached = false)

    @Test fun stageFollowsMinutes() {
        assertEquals(Garden.Stage.Sprout, Garden.stage(14))
        assertEquals(Garden.Stage.Small, Garden.stage(15))
        assertEquals(Garden.Stage.Small, Garden.stage(29))
        assertEquals(Garden.Stage.Grown, Garden.stage(30))
        assertEquals(Garden.Stage.Grown, Garden.stage(49))
        assertEquals(Garden.Stage.Tall, Garden.stage(50))
    }

    @Test fun speciesIsStableAndBuiltInsDiffer() {
        assertEquals(Garden.species("✏️ Maths"), Garden.species("✏️ Maths"))
        val built = listOf("📖 Bible", "📚 Textbook", "📝 Homework", "🗣️ Language", "📕 Reading").map(Garden::species)
        assertEquals(5, built.toSet().size)
        // All chapters of one exam are one plant kind.
        assertEquals(Garden.plant(row("2026-12-14", 600, "🎓 Biology: Cells")).subject, Garden.plant(row("2026-12-14", 600, "🎓 Biology: Genes")).subject)
    }

    @Test fun weekCountsTimedSessionsFromMondayToSunday() {
        val all = listOf(
            row("2026-12-13", 600), row("2026-12-14", 90, t = 2), row("2026-12-20", 3000, t = 3), row("2026-12-21", 600),
            row("2026-12-15", 59), row("2026-12-15", 600, kind = "photo"), row("2026-12-16", 90, "📖 Bible", t = 1),
        )
        val w = Garden.week(all, LocalDate.of(2026, 12, 20))
        assertEquals(monday, w.monday)
        assertEquals(listOf(1, 1, 50), w.plants.map { it.minutes })
        assertEquals(53, w.minutes)
        assertEquals(2, w.subjects.size)
        assertEquals("📚 Textbook", w.subjects.first().first)
        assertEquals(1, Garden.week(all, Garden.previous(w.monday)).plants.size)
        assertEquals(1, Garden.week(all, Garden.next(w.monday)).plants.size)
    }

    @Test fun plantsDoNotOverlapAndStayInTheGarden() {
        val ratio = 1f / 0.92f
        for (n in 1..120) {
            val s = Garden.spots(n, ratio)
            assertEquals(n, s.size)
            s.forEach {
                assertTrue(it.x - it.size / 2 >= 0f && it.x + it.size / 2 <= 1f)
                assertTrue(it.y <= 1f && it.y - it.size * Garden.TALL / ratio >= 0f)
            }
            for (i in s.indices) for (j in i + 1 until s.size) {
                val apart = abs(s[i].x - s[j].x) >= (s[i].size + s[j].size) / 2 - 1e-4f || abs(s[i].y - s[j].y) >= s[i].size * Garden.TALL / ratio - 1e-4f
                assertTrue("$n plants: $i and $j overlap", apart)
            }
        }
        assertTrue(Garden.spots(40, ratio).first().size < Garden.spots(1, ratio).first().size)
        assertTrue(Garden.spots(40, ratio).maxOf { it.row } >= 3)
    }
}
