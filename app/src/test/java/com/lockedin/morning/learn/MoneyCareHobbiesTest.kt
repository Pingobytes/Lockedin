package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MoneyCareHobbiesTest {
    private val day = LocalDate.of(2026, 12, 20) // A Sunday.

    @Test fun spendingByMonthAndCategory() {
        var s = Money.spend(Money.State(), 500, "Food", "lunch", day, 1)
        s = Money.spend(s, 250, "Food", "", day, 1)
        s = Money.spend(s, 900, "Fun", "", day.minusMonths(1), 1)
        s = Money.spend(s, 0, "Fun", "", day, 1)
        val m = Money.month(s, YearMonth.from(day))
        assertEquals(750L, Money.total(m))
        assertEquals(mapOf("Food" to 750L), Money.byCategory(m))
        assertEquals(3, s.spends.map { it.id }.distinct().size)
        assertEquals(s, Money.read(Money.write(Money.budget(s, "Food", 0))))
    }

    @Test fun billDueDaysAndNotice() {
        val s = Money.addBill(Money.addBill(Money.State(), "Rent", 100, 31, 1), "Music", 10, 21, 1)
        assertEquals(LocalDate.of(2027, 2, 28), s.bills[0].next(LocalDate.of(2027, 2, 1)))
        assertEquals(LocalDate.of(2027, 1, 21), s.bills[1].next(day.plusDays(2)))
        assertEquals(110L, Money.billsTotal(s))
        assertEquals("Music", Money.notice(s, day)?.second)
        assertEquals("Rent", Money.notice(s, LocalDate.of(2027, 2, 27))?.second)
        assertNull(Money.notice(s, day.plusDays(1)))
    }

    @Test fun savingsNeverUnderZero() {
        var s = Money.addGoal(Money.State(), "Bike", 1000, 5)
        s = Money.save(s, 5, 400)
        assertEquals(0.4f, s.goals[0].fill, 0.001f)
        assertEquals(0L, Money.save(s, 5, -900).goals[0].saved)
    }

    @Test fun careMoodDoneAndUndo() {
        var l = Care.add(emptyList(), "Rex", Care.Kind.Dog, 7)
        assertEquals(Care.Mood.Waiting, l[0].mood(day))
        l[0].tasks.forEach { l = Care.done(l, 7, it.id, day) }
        assertEquals(Care.Mood.Happy, l[0].mood(day))
        assertNull(Care.notice(l, day))
        assertEquals(Care.Mood.Sad, l[0].mood(day.plusDays(2)))
        assertEquals("", Care.undo(l, 7, 1, day)[0].tasks[0].done)
        assertEquals(l, Care.read(Care.write(l)))
    }

    @Test fun timerCountsFromTheStart() {
        var s = Hobbies.add(Hobbies.State(), "Guitar", Hobbies.Kind.Music, 60, 1)
        s = Hobbies.start(s, 1, 1_000)
        s = Hobbies.read(Hobbies.write(s))
        s = Hobbies.stop(s, 1_000 + 25 * 60_000 + 59_000) { day.toString() }
        assertNull(s.on)
        assertEquals(25, Hobbies.week(s, 1, day)[6])
        val forgot = Hobbies.stop(Hobbies.start(s, 1, 0), 100 * 3_600_000L) { day.toString() }
        assertEquals(Hobbies.MAX_MIN, forgot.logs.last().minutes)
    }

    @Test fun streakAllowsTwoRestDays() {
        var s = Hobbies.add(Hobbies.State(), "Draw", Hobbies.Kind.Art, 60, 1)
        listOf(0L, 3L, 4L, 8L).forEach { s = Hobbies.log(s, 1, day.minusDays(it).toString(), 10) }
        assertEquals(3, Hobbies.streak(s, 1, day))
        assertEquals(3, Hobbies.streak(s, 1, day.plusDays(3)))
        assertEquals(0, Hobbies.streak(s, 1, day.plusDays(4)))
    }
}
