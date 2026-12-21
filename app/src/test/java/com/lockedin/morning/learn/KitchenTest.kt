package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class KitchenTest {
    // ---- Scaler
    @Test fun tidyFractions() {
        assertEquals("1/2", Scaler.tidy(0.5))
        assertEquals("1 1/4", Scaler.tidy(1.25))
        assertEquals("1/3", Scaler.tidy(0.3333))
        assertEquals("2/3", Scaler.tidy(0.66))
        assertEquals("3/4", Scaler.tidy(0.75))
        assertEquals("1 1/2", Scaler.tidy(1.5))
        assertEquals("2", Scaler.tidy(2.0))
        assertEquals("1", Scaler.tidy(0.99))
        assertEquals("0.45", Scaler.tidy(0.45))
        assertEquals("0.01", Scaler.tidy(0.01))
        assertEquals("12", Scaler.tidy(12.3))
        assertEquals("100", Scaler.tidy(100.4))
        assertEquals("0", Scaler.tidy(0.0))
    }

    @Test fun parseAmounts() {
        assertEquals(0.5, Scaler.parse("1/2")!!, 1e-9)
        assertEquals(1.5, Scaler.parse("1 1/2")!!, 1e-9)
        assertEquals(1.5, Scaler.parse("1,5")!!, 1e-9)
        assertEquals(2.0, Scaler.parse(" 2 ")!!, 1e-9)
        assertNull(Scaler.parse(""))
        assertNull(Scaler.parse("abc"))
        assertNull(Scaler.parse("1/0"))
        assertNull(Scaler.parse("1 2"))
        assertNull(Scaler.parse("-3"))
    }

    @Test fun scaling() {
        val f = Scaler.factor(4.0, 6.0)!!
        assertEquals(1.5, f, 1e-9)
        assertEquals("3", Scaler.tidy(2 * f))
        assertEquals("3/4", Scaler.tidy(0.5 * f))
        assertEquals("1/2", Scaler.tidy(1.0 / 3 * f))
        assertEquals("1/2", Scaler.tidy(1.0 * Scaler.factor(4.0, 2.0)!!))
        assertNull(Scaler.factor(0.0, 6.0))
        assertNull(Scaler.factor(4.0, null))
    }

    // ---- Oven
    @Test fun ovenTemperatures() {
        val t = Oven.from(Oven.FROM_C, 180.0)!!
        assertEquals(350, t.f); assertEquals(160, t.fan); assertEquals("4", t.gas!!.mark)
        assertEquals(180, Oven.from(Oven.FROM_F, 350.0)!!.c)
        assertEquals(200, Oven.from(Oven.FROM_F, 400.0)!!.c)
        assertEquals(180, Oven.from(Oven.FROM_FAN, 160.0)!!.c)
        assertEquals("6", Oven.from(Oven.FROM_C, 200.0)!!.gas!!.mark)
        assertEquals(340, Oven.from(Oven.FROM_C, 170.0)!!.f)
        assertNull(Oven.from(Oven.FROM_C, 10.0))
        assertNull(Oven.from(Oven.FROM_C, 900.0))
        assertNull(Oven.from(Oven.FROM_C, Double.NaN))
    }

    @Test fun gasTable() {
        assertEquals("1/4", Oven.gasFor(110)!!.mark)
        assertEquals("9", Oven.gasFor(240)!!.mark)
        assertNull(Oven.gasFor(104)); assertNull(Oven.gasFor(300))
        assertEquals(Oven.GAS.map { it.mark }.size, Oven.GAS.map { it.mark }.toSet().size)
        for ((a, b) in Oven.GAS.zipWithNext()) assertTrue(a.c < b.c && a.f < b.f)
        for (g in Oven.GAS) assertTrue("${g.mark} f is far from c", Math.abs(g.f - (g.c * 9.0 / 5 + 32)) < 12)
        assertEquals(160, Oven.GAS.first { it.mark == "4" }.fan)
    }

    // ---- Eggs
    @Test fun eggLevels() {
        assertTrue(Eggs.LEVELS.size >= 3)
        for ((a, b) in Eggs.LEVELS.zipWithNext()) assertTrue(a.minutes < b.minutes && a.set < b.set)
        assertEquals(Eggs.LEVELS.size, Eggs.LEVELS.map { it.name }.toSet().size)
        assertEquals(listOf(6, 7, 9, 11), Eggs.LEVELS.map { it.minutes })
    }

    // ---- Swaps
    @Test fun swapList() {
        assertTrue(Swaps.ALL.size >= 40)
        assertEquals(Swaps.ALL.size, Swaps.ALL.map { it.item.lowercase() }.toSet().size)
        for (s in Swaps.ALL) assertTrue(s.item.isNotBlank() && s.use.isNotBlank() && s.use.length < 120)
    }

    @Test fun swapSearch() {
        assertTrue(Swaps.find("buttermilk").any { it.item.startsWith("Buttermilk") })
        assertTrue(Swaps.find("creme").isNotEmpty())
        assertTrue(Swaps.find("egg baking").any { it.item.startsWith("Egg in baking") })
        assertTrue(Swaps.find("zzzz").isEmpty())
        assertEquals(Swaps.ALL.size, Swaps.find("  ").size)
    }

    // ---- Dinner
    @Test fun mealList() {
        assertTrue(Dinner.MEALS.size >= 60)
        assertEquals(Dinner.MEALS.size, Dinner.MEALS.map { it.name.lowercase() }.toSet().size)
        for (k in Dinner.Kind.values()) assertTrue("$k", Dinner.MEALS.count { it.kind == k } >= 12)
        for (m in Dinner.MEALS) assertTrue(m.name.isNotBlank() && ',' !in m.name)
    }

    @Test fun mealPick() {
        val r = Random(7)
        repeat(300) {
            val k = Dinner.Kind.values()[it % 4]
            val first = Dinner.pick(k, -1, r)
            assertEquals(k, Dinner.MEALS[first].kind)
            val next = Dinner.pick(k, first, r)
            assertTrue(next != first)
            assertEquals(k, Dinner.MEALS[next].kind)
        }
        assertTrue(Dinner.pick(null, 0, r) in Dinner.MEALS.indices)
    }

    @Test fun mealFavourites() {
        var favs = emptySet<Int>()
        for (i in 0 until 30) favs = Dinner.toggle(favs, i)
        assertEquals(Dinner.MAX_FAVS, favs.size)
        assertEquals(Dinner.MAX_FAVS - 1, Dinner.toggle(favs, 0).size)
        assertEquals(favs, Dinner.toggle(favs, 25))
        assertEquals(setOf(3), Dinner.read(setOf("3", "x", "-1", "9999")))
        assertEquals(emptySet<Int>(), Dinner.toggle(emptySet(), 9999))
    }

    // ---- Fridge
    @Test fun fridgeSaveAndRead() {
        val items = Fridge.add(Fridge.add(emptyList(), "Milk", 100), "  Ham; and\ncheese ", 90)
        val back = Fridge.read(Fridge.write(items))
        assertEquals(listOf("Milk", "Ham and cheese"), back.map { it.name })
        assertEquals(listOf(100L, 90L), back.map { it.day })
        assertTrue(Fridge.read("junk\n;5\nname;x\n").isEmpty())
        assertTrue(Fridge.read("").isEmpty())
    }

    @Test fun fridgeCap() {
        var items = emptyList<Fridge.Item>()
        repeat(80) { items = Fridge.add(items, "Food $it", it.toLong()) }
        assertEquals(Fridge.MAX, items.size)
        assertEquals(items, Fridge.add(items, "More", 1))
        assertEquals(emptyList<Fridge.Item>(), Fridge.add(emptyList(), "   ", 1))
        assertEquals(Fridge.MAX, Fridge.read(Fridge.write(items) + "\nExtra;4").size)
    }

    @Test fun fridgeOrderAndColour() {
        val today = 100L
        val items = listOf(Fridge.Item("b", 105), Fridge.Item("a", 105), Fridge.Item("old", 98), Fridge.Item("soon", 101))
        assertEquals(listOf("old", "soon", "a", "b"), Fridge.sorted(items, today).map { it.name })
        assertEquals(Fridge.State.Expired, Fridge.state(-1))
        assertEquals(Fridge.State.Soon, Fridge.state(0))
        assertEquals(Fridge.State.Soon, Fridge.state(2))
        assertEquals(Fridge.State.Ok, Fridge.state(3))
        assertEquals("Out of date 2 days ago", Fridge.label(-2))
        assertEquals("Out of date yesterday", Fridge.label(-1))
        assertEquals("Last day is today", Fridge.label(0))
        assertEquals("1 day left", Fridge.label(1))
        assertEquals("5 days left", Fridge.label(5))
    }

    // ---- Coffee
    @Test fun coffeeRatios() {
        assertEquals(listOf(16, 15, 2, 8, 10), Coffee.BREWS.map { it.water })
        assertEquals(15.625, Coffee.grams(250.0, 16), 1e-9)
        assertEquals(18.0, Coffee.grams(36.0, 2), 1e-9)
        assertEquals(480.0, Coffee.waterFromCups(2.0), 1e-9)
        assertEquals(55.0, Coffee.golden(1000.0), 1e-9)
        assertEquals(0.0, Coffee.grams(-5.0, 16), 0.0)
        assertEquals(0.0, Coffee.golden(0.0), 0.0)
    }

    // ---- Pans
    @Test fun panAreas() {
        val r8 = Pans.ALL.first { it.shape == Pans.Shape.Round && it.a == 8.0 }
        val r9 = Pans.ALL.first { it.shape == Pans.Shape.Round && it.a == 9.0 }
        val s8 = Pans.ALL.first { it.shape == Pans.Shape.Square && it.a == 8.0 }
        val s9 = Pans.ALL.first { it.shape == Pans.Shape.Square && it.a == 9.0 }
        val big = Pans.ALL.first { it.shape == Pans.Shape.Rectangle && it.b == 13.0 }
        assertEquals(50.265, r8.area, 0.01)
        assertEquals(64.0, s8.area, 1e-9)
        assertEquals(117.0, big.area, 1e-9)
        assertEquals(1.0, Pans.scale(r9, r9), 1e-9)
        assertEquals(81.0 / 64.0, Pans.scale(r8, r9), 1e-9)
        assertEquals(64.0 / r8.area, Pans.scale(r8, s8), 1e-9)
        assertEquals(1.0, Pans.scale(r9, s8), 0.02)
        assertEquals(1.0, Pans.scale(s9, r9) * Pans.scale(r9, s9), 1e-9)
    }

    @Test fun panLabels() {
        assertEquals(Pans.ALL.size, Pans.ALL.map { it.label }.toSet().size)
        assertTrue(Pans.ALL.any { it.label == "Round 8 in (20 cm)" })
        assertTrue(Pans.ALL.any { it.label == "Rectangle 9 x 13 in (23 x 33 cm)" })
        assertTrue(Pans.ALL.count { it.shape == Pans.Shape.Round } >= 3)
    }

    // ---- Paint and tiles
    @Test fun paintMaths() {
        val area = Room.wallArea(4.0, 3.0, 2.4, 1, 1)
        assertEquals(30.3, area, 1e-9)
        assertEquals(6.06, Room.litres(area, 2, 10.0), 1e-9)
        assertEquals(6.5, Room.toBuy(6.06), 0.0)
        assertEquals(6.0, Room.toBuy(6.0), 0.0)
        assertEquals(0.0, Room.wallArea(1.0, 1.0, 2.4, 10, 10), 0.0)
        assertEquals(0.0, Room.litres(30.0, 2, 0.0), 0.0)
        assertEquals(12.0, Room.litres(60.0, 2, 10.0), 1e-9)
    }

    @Test fun tileMaths() {
        assertEquals(12.0, Room.floorArea(4.0, 3.0), 1e-9)
        assertEquals(0.0, Room.floorArea(-1.0, 3.0), 0.0)
        assertEquals(147, Room.tiles(12.0, 30.0, 30.0, 10))
        assertEquals(134, Room.tilesNoSpare(12.0, 30.0, 30.0))
        assertEquals(100, Room.tilesNoSpare(1.0, 10.0, 10.0))
        assertNull(Room.tiles(12.0, 0.0, 30.0, 10))
        assertNull(Room.tiles(0.0, 30.0, 30.0, 10))
    }

    // ---- Laundry
    @Test fun laundryList() {
        assertTrue(Laundry.ALL.size >= 20)
        assertEquals(Laundry.ALL.size, Laundry.ALL.map { it.id }.toSet().size)
        assertEquals(Laundry.ALL.size, Laundry.ALL.map { it.name }.toSet().size)
        for (s in Laundry.ALL) {
            assertTrue(s.name.isNotBlank() && s.meaning.isNotBlank())
            assertTrue(s.dots in 0..3 && s.bars in 0..2)
            if (s.number != 0) assertEquals(Laundry.Shape.Tub, s.shape)
            if (s.letter.isNotEmpty()) assertEquals(Laundry.Shape.Circle, s.shape)
            if (s.dots > 0) assertTrue(s.shape == Laundry.Shape.Iron || s.shape == Laundry.Shape.TumbleSquare)
            if (s.mark == Laundry.Mark.Slashes) assertEquals(Laundry.Shape.Triangle, s.shape)
            if (s.shape == Laundry.Shape.DrySquare) assertTrue(s.mark != Laundry.Mark.None && s.mark != Laundry.Mark.Slashes)
        }
        for (g in Laundry.Group.values()) assertTrue("$g", Laundry.ALL.any { it.group == g })
        assertTrue(Laundry.ALL.count { it.cross } >= 5)
    }

    @Test fun laundrySearch() {
        assertTrue(Laundry.find("bleach").size >= 3)
        assertTrue(Laundry.find("iron").any { it.id == "noiron" })
        assertNotNull(Laundry.find("tumble dry").firstOrNull { it.id == "notumble" })
        assertTrue(Laundry.find("zzzz").isEmpty())
        assertEquals(Laundry.ALL.size, Laundry.find("").size)
        assertFalse(Laundry.find("hand").isEmpty())
    }
}
