package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Random

class RememberToolsTest {
    private fun rec(name: String, vararg f: Pair<String, String>) = Keep.Rec().with("name" to name, *f)

    @Test fun saveEditRemoveAndReadBack() {
        var l = Keep.put(emptyList(), rec("  Passport ", "place" to "Blue \"box\""), 5)
        l = Keep.put(l, rec("Keys"), 5)
        assertEquals(listOf("Keys", "Passport"), l.map { it.name })
        assertEquals(listOf(6L, 5L), l.map { it.id })
        assertEquals(l, Keep.read(Keep.write(l)))
        l = Keep.put(l, l[1].with("place" to ""), 9)
        assertEquals("", l[1]["place"])
        assertEquals(l, Keep.put(l, rec("  "), 9))
        assertEquals(l, Keep.put(l, rec("Full"), 9, max = 2))
        assertEquals(listOf("Passport"), Keep.remove(l, 6).map { it.name })
        assertTrue(Keep.read("junk").isEmpty() && Keep.read("").isEmpty())
    }

    @Test fun searchAndPick() {
        val l = listOf(Keep.Rec(1, mapOf("name" to "Passport", "place" to "Desk")), Keep.Rec(2, mapOf("name" to "Tent", "place" to "Loft")))
        assertEquals(listOf(2L), Keep.find(l, "loft ten", listOf("name", "place")).map { it.id })
        assertEquals(l, Keep.find(l, " ", listOf("name")))
        repeat(20) { assertEquals(2L, Keep.pick(l, 1, Random(it.toLong()))!!.id) }
        assertEquals(1L, Keep.pick(l.take(1), 1, Random(1))!!.id)
        assertNull(Keep.pick(emptyList(), 0, Random(1)))
    }

    @Test fun daysOutStopWhenReturned() {
        val today = LocalDate.of(2026, 12, 20)
        assertEquals(19L, Keep.daysOut(rec("Drill", "date" to "2026-12-01"), today))
        assertEquals(4L, Keep.daysOut(rec("Drill", "date" to "2026-12-01", "back" to "2026-12-05"), today))
        assertNull(Keep.daysOut(rec("Drill"), today))
    }

    @Test fun parkingMeter() {
        assertNull(Meter.left(0, 0, 10))
        assertEquals(60_000L, Meter.left(0, 2, 60_000))
        assertEquals(-60_000L, Meter.left(0, 1, 120_000))
        assertEquals("01:00", Meter.text(59_001))
        assertEquals("1:00:00", Meter.text(3_600_000))
        assertEquals("01:05", Meter.text(-65_000))
    }

    @Test fun recipeLinesScale() {
        assertEquals("4 eggs", Recipes.scale("2 eggs", 2.0))
        assertEquals("800g flour", Recipes.scale("400g flour", 2.0))
        assertEquals("3 cups milk", Recipes.scale("1 1/2 cups milk", 2.0))
        assertEquals("1 tsp salt", Recipes.scale("½ tsp salt", 2.0))
        assertEquals("0.75 l stock", Recipes.scale("1,5 l stock", 0.5))
        assertEquals("4-6 cloves", Recipes.scale("2-3 cloves", 2.0))
        assertEquals("salt to taste", Recipes.scale("salt to taste", 3.0))
        assertEquals("1/0 odd", Recipes.scale("1/0 odd", 2.0))
        assertEquals("1/3 cup", Recipes.scale("1/3 cup", 1.0))
        assertEquals(listOf("a", "b"), Recipes.lines(" a \n\n b\n"))
    }

    @Test fun oneLineADayAndWishTotals() {
        val l = listOf(rec("Snow", "day" to "2027-02-28"), rec("Sun", "day" to "2028-02-29"))
        assertEquals("Snow", Lines.yearAgo(l, LocalDate.of(2028, 2, 29))!!.name)
        assertNull(Lines.yearAgo(l, LocalDate.of(2027, 2, 28)))
        val w = listOf(rec("a", "price" to "10.50"), rec("b", "price" to "2"), rec("c"), rec("d", "price" to "5", "got" to "2026-12-20"))
        assertEquals(1250L, wishTotal(w, false, 2))
        assertEquals(500L, wishTotal(w, true, 2))
    }
}
