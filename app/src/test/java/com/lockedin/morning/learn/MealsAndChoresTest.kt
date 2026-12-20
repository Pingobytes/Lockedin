package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MealsAndChoresTest {
    private val wed = LocalDate.of(2026, 12, 23)
    private fun meals(vararg n: String) = n.fold(Meals.State()) { s, x -> Meals.saveMeal(s, 0, x, emptyList(), 1) }

    @Test fun weekStartsOnMonday() {
        assertEquals(LocalDate.of(2026, 12, 21), Meals.days(wed)[0])
        assertEquals(LocalDate.of(2027, 1, 3), Meals.days(wed, 1)[6])
    }

    @Test fun surpriseSkipsMealsOfTheWeek() {
        var s = meals("Tacos", "Soup")
        s = Meals.plan(s, wed, "tacos", wed)
        assertEquals("Soup", Meals.surprise(s, wed.plusDays(1)) { 0 })
        s = Meals.plan(s, wed.plusDays(1), "Soup", wed)
        assertNull(Meals.surprise(s, wed.plusDays(2)) { 0 })
    }

    @Test fun weekIngredientsAreAddedOnce() {
        var s = Meals.saveMeal(Meals.State(), 0, "Tacos", Meals.ingredients("Beans, Onion\n\nbeans"), 1)
        assertEquals(listOf("Beans", "Onion"), s.meals[0].ingredients)
        s = Meals.saveMeal(s, 0, "Soup", listOf("onion", "Stock"), 2)
        s = Meals.plan(Meals.plan(s, wed, "Tacos", wed), wed.plusDays(6), "Soup", wed)
        s = Meals.addShop(s, listOf("ONION"), 3)
        s = Meals.tick(s, s.shop[0].id)
        s = Meals.addShop(s, Meals.weekIngredients(s, wed), 4)
        s = Meals.addShop(s, Meals.weekIngredients(s, wed), 5)
        assertEquals(listOf("ONION", "Beans", "Stock"), s.shop.map { it.name })
        assertTrue(s.shop.none { it.done })
        assertEquals(3, s.shop.map { it.id }.toSet().size)
    }

    @Test fun shoppingClearsAndShares() {
        var s = Meals.addShop(Meals.State(), listOf("Milk", "Eggs"), 1)
        s = Meals.tick(s, s.shop[0].id)
        assertEquals("Shopping list\n- Eggs", Meals.shareText(s.shop))
        assertEquals(1, Meals.clearTicked(s).shop.size)
        assertEquals(s, Meals.read(Meals.write(s)))
        assertEquals(Meals.State(), Meals.read(""))
    }

    @Test fun cookTimersRingOnce() {
        var l = CookTimers.add(emptyList(), "", 2, 1000)!!
        l = CookTimers.add(l, "Rice", 10, 1000)!!
        assertEquals("Timer 1", l[0].name)
        assertTrue(l[0].id != l[1].id)
        assertEquals(l, CookTimers.read(CookTimers.write(l)))
        assertTrue(!CookTimers.mustRing(l[0], 1000))
        assertTrue(CookTimers.mustRing(l[0], l[0].end))
        assertTrue(!CookTimers.mustRing(l[0].copy(rang = true), l[0].end))
        assertTrue(!CookTimers.mustRing(l[0], l[0].end + 24 * 3_600_000L))
        repeat(6) { l = CookTimers.add(l, "x", 1, 1000)!! }
        assertNull(CookTimers.add(l, "x", 1, 1000))
    }

    @Test fun choresComeBack() {
        var l = Chores.add(Chores.add(emptyList(), "Dishes", 1, 1), "Vacuum", 7, 1)
        assertEquals(0f, Chores.tidiness(l, wed))
        l = Chores.done(l, l[0].id, wed)
        assertEquals(0.5f, Chores.tidiness(l, wed))
        assertEquals(listOf("Vacuum"), Chores.due(l, wed).map { it.name })
        assertEquals("Dishes", Chores.due(l, wed.plusDays(3))[0].name)
        assertEquals(2, Chores.undo(l, l[0].id, wed).let { Chores.due(it, wed).size })
        assertEquals(l, Chores.read(Chores.write(l)))
    }

    @Test fun tidyPicksOneAtATimeAndNoticeNamesThem() {
        val l = Chores.add(Chores.add(emptyList(), "Dishes", 1, 1), "Vacuum", 7, 1)
        val first = Chores.next(l, wed, emptyList())!!
        val second = Chores.next(l, wed, listOf(first.id))!!
        assertTrue(first.id != second.id)
        assertEquals(first.id, Chores.next(l, wed, listOf(first.id, second.id))!!.id)
        assertNotNull(Chores.notice(l, wed))
        assertNull(Chores.notice(Chores.done(Chores.done(l, first.id, wed), second.id, wed), wed))
    }
}
