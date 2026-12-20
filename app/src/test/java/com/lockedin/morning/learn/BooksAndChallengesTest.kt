package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BooksAndChallengesTest {
    private val day = LocalDate.parse("2026-12-16")

    private fun one(shelf: Books.Shelf, onPage: Int = 0) = Books.add(Books.State(), "Dune", "Herbert", 300, shelf, day, 1, onPage)

    @Test fun paceAndFinishDate() {
        var s = one(Books.Shelf.Reading, 100)
        val id = s.books[0].id
        assertNull(s.books[0].pace(day))
        s = Books.setPage(s, id, 140, day.plusDays(1))
        assertEquals(20.0, s.books[0].pace(day.plusDays(1))!!, 0.001)
        assertEquals(day.plusDays(9), s.books[0].finishBy(day.plusDays(1)))
    }

    @Test fun lastPageFinishesAndCountsForTheYear() {
        var s = one(Books.Shelf.Want)
        val id = s.books[0].id
        s = Books.setPage(s, id, 999, day)
        assertEquals(Books.Shelf.Finished, s.books[0].shelf)
        assertEquals(1, Books.finishedIn(s, 2026))
        assertEquals(0, Books.finishedIn(s, 2027))
        s = Books.rate(s, id, 4)
        assertEquals(4, s.books[0].rating)
        assertEquals(0, Books.startReading(s, id, day).books[0].page)
        val old = Books.add(Books.State(), "Old", "", 10, Books.Shelf.Finished, day, 1, thisYear = false)
        assertEquals(0, Books.finishedIn(old, 2026))
    }

    @Test fun timerAddsTimeAndIsCapped() {
        var s = Books.add(one(Books.Shelf.Reading), "Emma", "", 200, Books.Shelf.Reading, day, 1)
        val (a, b) = s.books.map { it.id }
        s = Books.startTimer(s, a, 1_000)
        s = Books.startTimer(s, b, 61_000)
        assertEquals(60, s.book(a)!!.sec)
        s = Books.stopTimer(s, 61_000 + 100 * 3_600_000L)
        assertEquals(Books.MAX_TIMER_MS / 1000, s.book(b)!!.sec)
        assertEquals(0L, s.started)
        assertEquals(0L, Books.remove(Books.startTimer(s, a, 5), a).timed)
    }

    @Test fun quotesRotateAndSurviveSaving() {
        var s = one(Books.Shelf.Reading)
        val id = s.books[0].id
        assertNull(Books.quoteOfDay(s, day))
        s = Books.addQuote(Books.addQuote(s, id, "Fear is the mind-killer.", 5), id, "Two", 5)
        assertEquals(Books.quoteOfDay(s, day), Books.quoteOfDay(s, day))
        assertTrue(Books.quoteOfDay(s, day)!!.second != Books.quoteOfDay(s, day.plusDays(1))!!.second)
        assertEquals(s, Books.read(Books.write(Books.setGoal(s, 0))))
        assertEquals(Books.State(), Books.read(""))
    }

    @Test fun missedDaysStayMissed() {
        var l = Challenges.add(emptyList(), "Walk 20 minutes", 7, day, 1)
        val id = l[0].id
        l = Challenges.toggle(l, id, day, day)
        val later = day.plusDays(3)
        l = Challenges.toggle(l, id, later.minusDays(1), later)
        // Two days ago cannot be ticked any more.
        l = Challenges.toggle(l, id, later.minusDays(2), later)
        assertEquals(2, l[0].doneCount(later))
        assertEquals(1, l[0].missed(later))
        assertEquals(Challenges.Day.Today, l[0].days(later)[3])
        assertEquals(4, l[0].dayNo(later))
        assertTrue(l[0].running(day.plusDays(6)))
        assertTrue(!l[0].running(day.plusDays(7)))
        assertTrue(l[0].canTick(day.plusDays(6), day.plusDays(7)))
        assertEquals(l, Challenges.read(Challenges.write(l)))
    }

    @Test fun threeRunAtMostAndNoticeStopsWhenTicked() {
        var l = emptyList<Challenges.Challenge>()
        Challenges.IDEAS.forEach { l = Challenges.add(l, it, 7, day, 1) }
        assertEquals(3, l.size)
        assertEquals(4, Challenges.add(l, "Stretch", 14, day.plusDays(7), 1).size)
        assertNotNull(Challenges.notice(l, day))
        l.forEach { l = Challenges.toggle(l, it.id, day, day) }
        assertNull(Challenges.notice(l, day))
    }
}
