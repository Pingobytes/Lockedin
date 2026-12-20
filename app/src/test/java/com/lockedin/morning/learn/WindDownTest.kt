package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class WindDownTest {
    @Test fun volumeFadesAtTheEnd() {
        val total = 30 * 60_000L
        assertEquals(1f, WindDown.volume(total, total), 0f)
        assertEquals(1f, WindDown.volume(5 * 60_000L, total), 0f)
        assertEquals(0.25f, WindDown.volume(150_000L, total), 0.001f)
        assertEquals(0f, WindDown.volume(0, total), 0f)
        assertEquals(0f, WindDown.volume(-5, total), 0f)
        assertEquals(3 * 60_000L, WindDown.fadeMs(15 * 60_000L))
    }

    @Test fun afterMidnightIsStillTonight() {
        assertEquals(LocalDate.of(2026, 12, 20), WindDown.evening(LocalDateTime.of(2026, 12, 21, 1, 30)))
        assertEquals(LocalDate.of(2026, 12, 21), WindDown.evening(LocalDateTime.of(2026, 12, 21, 4, 0)))
    }

    @Test fun headLines() {
        assertEquals(listOf("Call mum", "PE kit"), WindDown.lines(" Call mum \n\n  \nPE kit"))
        assertEquals(WindDown.MAX_LINES, WindDown.lines(List(50) { "a$it" }.joinToString("\n")).size)
    }

    @Test fun goodThingsReplaceAndRemove() {
        var j = WindDown.putGood("", "2026-12-20", listOf("Sun", " ", "Tea", "Walk", "More"))
        assertEquals(listOf("Sun", "Tea", "Walk"), WindDown.good(j)["2026-12-20"])
        j = WindDown.putGood(j, "2026-12-20", listOf("Rain"))
        assertEquals(listOf("Rain"), WindDown.good(j)["2026-12-20"])
        assertNull(WindDown.good(WindDown.putGood(j, "2026-12-20", emptyList()))["2026-12-20"])
        assertEquals(j, WindDown.putGood(j, "not a day", listOf("x")))
        assertTrue(WindDown.good("{bad").isEmpty())
    }

    @Test fun monthCells() {
        val c = WindDown.cells(YearMonth.of(2026, 12))
        assertEquals(0, c.size % 7)
        assertNull(c[0]) // 1 December 2026 is a Tuesday.
        assertEquals(LocalDate.of(2026, 12, 1), c[1])
        assertEquals(31, c.count { it != null })
    }

    @Test fun routineSteps() {
        var l = emptyList<WindDown.Step>()
        WindDown.SUGGESTIONS.forEach { l = WindDown.add(l, it) }
        l = WindDown.add(l, WindDown.Step("empty your head"))
        l = WindDown.add(l, WindDown.Step("  "))
        assertEquals(4, l.size)
        assertEquals(l, WindDown.steps(WindDown.write(l)))
        assertEquals("Empty your head", WindDown.move(l, 2, -1)[1].text)
        assertEquals(l, WindDown.move(l, 0, -1))
        assertTrue(WindDown.steps("nope").isEmpty())
        assertNull(WindDown.notice(emptyList()))
    }
}
