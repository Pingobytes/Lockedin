package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

class LifeTest {
    private val hour = 3_600_000L
    private val day = LocalDate.of(2026, 12, 20)

    @Test fun waitToBuy() {
        var j = WaitBuy.add("", " Headphones ", 9950, 24, 1000)
        j = WaitBuy.add(j, "Game", 0, 48, 1000)
        val (a, b) = WaitBuy.read(j).items
        assertEquals("Headphones", a.name)
        assertTrue(a.id != b.id)
        assertEquals(0.5f, a.progress(1000 + 12 * hour), 0.001f)
        assertEquals("12 h left", WaitBuy.left(a, 1000 + 12 * hour))
        // No skip before the time is up.
        assertEquals(j, WaitBuy.skip(j, a.id, 1000 + hour))
        assertNull(WaitBuy.notice(WaitBuy.read(j).items, 1000 + hour))
        assertEquals("Headphones: buy it or skip it?", WaitBuy.notice(WaitBuy.read(j).items, 1000 + 24 * hour)!!.second)
        j = WaitBuy.skip(j, a.id, 1000 + 24 * hour)
        val s = WaitBuy.read(j)
        assertEquals(9950, s.saved)
        assertEquals(listOf("Game"), s.items.map { it.name })
        assertEquals("Headphones", s.skipped.single().name)
        // Buying only takes it off the list.
        assertEquals(9950, WaitBuy.read(WaitBuy.remove(j, b.id)).saved)
        assertEquals(WaitBuy.State(), WaitBuy.read("broken"))
    }

    @Test fun prices() {
        assertEquals(129950L, WaitBuy.parse("1,299.50", 2))
        assertEquals(129950L, WaitBuy.parse("1.299,50", 2))
        assertEquals(129900L, WaitBuy.parse("1,299", 2))
        assertEquals(1250L, WaitBuy.parse("12.5", 2))
        assertEquals(1299L, WaitBuy.parse("1,299", 0))
        assertEquals(50L, WaitBuy.parse(".5", 2))
        assertNull(WaitBuy.parse("", 2))
        assertNull(WaitBuy.parse("abc", 2))
        assertEquals(WaitBuy.MAX_PRICE, WaitBuy.parse("99999999999999999999", 2))
        assertEquals("$12.50", WaitBuy.money(1250, Locale.US))
    }

    @Test fun keepInTouch() {
        var j = Touch.add("", "Sam", Touch.Every.Week, day)
        j = Touch.add(j, "sam", Touch.Every.Month, day)
        j = Touch.add(j, "Alex", Touch.Every.Quarter, day)
        val all = Touch.read(j)
        assertEquals(listOf("Sam", "Alex"), all.map { it.name })
        assertEquals(day.plusMonths(3), all[1].next)
        assertFalse(all[0].due(day.plusDays(6)))
        assertTrue(all[0].due(day.plusDays(7)))
        assertEquals("2 days late", all[0].say(day.plusDays(9)))
        assertEquals("In 7 days", all[0].say(day))
        assertEquals(1f, all[0].progress(day.plusDays(30)), 0f)
        assertNull(Touch.notice(all, day))
        assertEquals("Say hello to Sam.", Touch.notice(all, day.plusDays(7))!!.second)
        j = Touch.done(j, all[0].id, day.plusDays(7))
        assertNull(Touch.notice(Touch.read(j), day.plusDays(7)))
        assertEquals(listOf("Alex"), Touch.read(Touch.remove(j, all[0].id)).map { it.name })
    }

    @Test fun bag() {
        val mon = LocalDate.of(2026, 12, 21)
        var j = Bag.add("", DayOfWeek.MONDAY, "Keys")
        j = Bag.add(j, DayOfWeek.MONDAY, "Lunch")
        j = Bag.add(j, DayOfWeek.MONDAY, "keys")
        assertEquals(listOf("Keys", "Lunch"), Bag.read(j).items(DayOfWeek.MONDAY))
        j = Bag.tick(j, mon, "Keys")
        assertEquals(setOf("Keys"), Bag.read(j).ticks(mon))
        assertEquals("To pack: Lunch.", Bag.notice(Bag.read(j), mon)!!.second)
        // The ticks are gone for the next Monday.
        assertEquals(emptySet<String>(), Bag.read(j).ticks(mon.plusWeeks(1)))
        j = Bag.tick(j, mon, "Lunch")
        assertNull(Bag.notice(Bag.read(j), mon))
        assertNull(Bag.notice(Bag.read(j), mon.plusDays(1)))
        j = Bag.remove(Bag.remove(j, DayOfWeek.MONDAY, "Keys"), DayOfWeek.MONDAY, "Lunch")
        assertTrue(Bag.read(j).days.isEmpty())
    }

    @Test fun noticeTimes() {
        val t = "2026-12-20"
        assertTrue(Life.may(true, "", t, false, 10 * 60))
        assertFalse(Life.may(false, "", t, false, 10 * 60))
        assertFalse(Life.may(true, t, t, false, 10 * 60))
        assertFalse(Life.may(true, "", t, true, 10 * 60))
        assertFalse(Life.may(true, "", t, false, 8 * 60))
        assertFalse(Life.may(true, "", t, false, 19 * 60, from = 20 * 60, until = 24 * 60))
        assertTrue(Life.may(true, "", t, false, 20 * 60, from = 20 * 60, until = 24 * 60))
    }
}
