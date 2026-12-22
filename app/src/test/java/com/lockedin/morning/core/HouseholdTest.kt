package com.lockedin.morning.core

import com.lockedin.morning.core.Household.Op
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HouseholdTest {
    private val json = """{"id":3,"name":"Flat 3","code":"AB12CD34","members":[{"name":"Zed","emoji":"🙂","me":true},{"name":"Mum","emoji":"🐻","me":false}],
        "items":[{"kind":"shop","name":"Milk","every":7,"done":false,"day":null,"by":"Mum","by_emoji":"🐻","by_me":false},{"kind":"shop","name":"Eggs","every":7,"done":true,"day":null,"by":null,"by_me":false},
        {"kind":"chore","name":"Dishes","every":2,"done":false,"day":"2026-12-20","by":"Mum","by_me":false},{"kind":"chore","name":"Bins","every":7,"done":false,"day":null,"by":null,"by_me":false}]}"""
    private val h = Household.read(json)!!
    private val today = LocalDate.of(2026, 12, 22)

    @Test fun readsTheServer() {
        assertEquals(listOf("Zed", "Mum"), h.members.map { it.name })
        assertEquals(1, h.toBuy)
        assertEquals("Mum", h.items[0].by); assertEquals("", h.items[1].by); assertEquals("", h.items[3].day)
        assertEquals(2, h.due(today))
        assertEquals(listOf("Milk", "Eggs"), h.shop.map { it.name })
        assertNull(Household.read("null")); assertNull(Household.read(""))
    }

    @Test fun changesShowAtOnce() {
        val x = Household.apply(h, listOf(Op("add", "shop", "eggs"), Op("add", "shop", "Bread"), Op("tick", "shop", "MILK", done = true), Op("tick", "chore", "Dishes", done = true, day = "2026-12-22")))
        assertEquals(listOf("Eggs", "Bread", "Milk"), x.shop.map { it.name })
        assertEquals(1, x.due(today))
        assertTrue(x.items.first { it.name == "Dishes" }.byMe)
        assertEquals(listOf("Eggs", "Bread"), Household.apply(x, listOf(Op("clear"))).shop.map { it.name })
        assertEquals("", Household.apply(x, listOf(Op("tick", "chore", "Dishes", done = false, day = "2026-12-22"))).items.first { it.name == "Dishes" }.day)
        // An old tick from a phone that was offline does not go back in time.
        assertEquals("2026-12-22", Household.apply(x, listOf(Op("tick", "chore", "Dishes", done = true, day = "2026-12-21"))).items.first { it.name == "Dishes" }.day)
        assertEquals(3, Household.apply(h, listOf(Op("remove", "chore", "bins"))).items.size)
    }

    @Test fun theWaitingListIsSaved() {
        val l = listOf(Op("add", "chore", "Water the \"plants\"", 3), Op("tick", "shop", "Milk", done = true, day = "2026-12-22"), Op("clear"))
        assertEquals(l, Household.readOps(Household.writeOps(l)))
        assertEquals("", Household.writeOps(emptyList())); assertTrue(Household.readOps("broken").isEmpty())
    }
}
