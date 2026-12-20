package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlansLifeTest {
    private val day = LocalDate.of(2026, 12, 20)

    @Test fun tripListsReuseAndNotice() {
        var l = Trips.add(emptyList(), "Coast", day.plusDays(1), 3, Trips.Type.Beach, 1)
        assertTrue(l[0].pack.any { it.name == "Tops (3)" } && l[0].pack.any { it.name == "Swimwear" })
        l = Trips.tick(l, 1, false, "Tops (3)")
        l = Trips.removeItem(l, 1, false, "Hat")
        l = Trips.addItem(l, 1, false, "Kite")
        // More nights: counts change, ticks, own things and removals stay.
        val more = Trips.edit(l, 1, "Coast", day.plusDays(1), 5, Trips.Type.Beach)[0]
        assertTrue(more.pack.first { it.name == "Tops (5)" }.done)
        assertTrue(more.pack.any { it.name == "Kite" })
        assertTrue(more.pack.none { it.name == "Hat" || it.name == "Tops (3)" })
        val (told, _) = Trips.notice(l, day)!!
        assertNull(Trips.notice(told, day))
        val again = Trips.reuse(told, 1, "Coast again", day.plusDays(30), 3, Trips.Type.Beach, 2)
        assertEquals(2, again.size)
        assertTrue(again[1].pack.none { it.done } && again[1].pack.any { it.name == "Kite" })
        assertNotNull(Trips.notice(again, day.plusDays(29)))
        assertEquals(again, Trips.read(Trips.write(again)))
    }

    @Test fun birthdayOn29February() {
        val born = LocalDate.of(2000, 2, 29)
        assertEquals(LocalDate.of(2027, 2, 28), KeyDates.nextYearly(born, day))
        assertEquals(LocalDate.of(2028, 2, 29), KeyDates.nextYearly(born, LocalDate.of(2027, 3, 1)))
        assertEquals(LocalDate.of(2027, 2, 28), KeyDates.nextYearly(born, LocalDate.of(2027, 2, 28)))
        val unknown = KeyDates.add(emptyList(), "Sam", KeyDates.Kind.Birthday, LocalDate.of(0, 2, 29), 0, 1)
        assertNull(KeyDates.read(KeyDates.write(unknown))[0].years(day))
    }

    @Test fun dateNoticesGoOnce() {
        var l = KeyDates.add(emptyList(), "Mum", KeyDates.Kind.Birthday, LocalDate.of(1970, 12, 27), 0, 1)
        assertNull(KeyDates.notice(l, day.minusDays(1)))
        l = KeyDates.notice(l, day)!!.first
        assertNull(KeyDates.notice(l, day.plusDays(1)))
        l = KeyDates.notice(l, day.plusDays(6))!!.first
        assertNull(KeyDates.notice(l, day.plusDays(7)))
        // Next year it goes again.
        assertNotNull(KeyDates.notice(l, LocalDate.of(2027, 12, 20)))
        val pass = KeyDates.add(emptyList(), "Passport", KeyDates.Kind.Passport, day.plusDays(30), 0, 1)
        assertNotNull(KeyDates.notice(pass, day))
        assertNull(KeyDates.notice(pass, day.plusDays(31)))
    }

    @Test fun renewedRollsForward() {
        val l = KeyDates.add(emptyList(), "Car", KeyDates.Kind.Car, day.minusYears(2), 1, 1)
        assertEquals(day.plusYears(1).toString(), KeyDates.renewed(l, 1, day)[0].date)
        val early = KeyDates.add(emptyList(), "Car", KeyDates.Kind.Car, day.plusDays(5), 1, 1)
        assertEquals(day.plusDays(5).plusYears(1).toString(), KeyDates.renewed(early, 1, day)[0].date)
    }

    @Test fun upkeepDueDoneUndoAndNotice() {
        var l = Upkeep.add(emptyList(), "Oil", 6, true, null, Upkeep.Pic.Oil, 1)
        assertTrue(l[0].due(day))
        l = Upkeep.notice(l, day)!!.first
        assertNull(Upkeep.notice(l, day))
        l = Upkeep.done(l, 1, day)
        assertEquals(182L, l[0].left(day))
        assertEquals(0f, l[0].part(day), 0.001f)
        assertNotNull(Upkeep.notice(l, day.plusMonths(6)))
        assertEquals("", Upkeep.undo(l, 1, day)[0].last)
        // A changed name keeps the history. An earlier "last done" drops the later ones.
        assertEquals(l[0].history, Upkeep.edit(l, 1, "Car oil", 6, true, day)[0].history)
        assertEquals(listOf(day.minusDays(3).toString()), Upkeep.edit(l, 1, "Oil", 6, true, day.minusDays(3))[0].history)
        assertEquals(l, Upkeep.read(Upkeep.write(l)))
    }
}
