package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class InsteadTest {
    private fun ms(d: String) = LocalDate.parse(d).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test fun addNoDoublesAndRemove() {
        var j = Instead.add("", " Drink water ")
        j = Instead.add(j, "drink WATER")
        j = Instead.add(j, "")
        j = Instead.add(j, "Step outside")
        assertEquals(listOf("Drink water", "Step outside"), Instead.read(j).list)
        assertEquals(listOf("Step outside"), Instead.read(Instead.remove(j, "Drink water")).list)
    }

    @Test fun countsThisWeekFromMonday() {
        var j = ""
        listOf("2026-12-13", "2026-12-14", "2026-12-20").forEach { j = Instead.did(j, ms(it)) }
        assertEquals(2, Instead.thisWeek(j, LocalDate.parse("2026-12-20"), ZoneOffset.UTC))
        assertEquals(0, Instead.thisWeek(j, LocalDate.parse("2026-12-21"), ZoneOffset.UTC))
    }

    @Test fun art() {
        assertEquals(Instead.Art.Water, Instead.art("Drink a glass of water"))
        assertEquals(Instead.Art.Window, Instead.art("Look out of a window"))
        assertEquals(Instead.Art.Outside, Instead.art("Step outside"))
        assertEquals(Instead.Art.Spark, Instead.art("Doodle"))
    }
}
