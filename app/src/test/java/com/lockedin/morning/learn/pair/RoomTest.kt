package com.lockedin.morning.learn.pair

import com.lockedin.morning.learn.pair.Room.Ev
import com.lockedin.morning.learn.pair.Room.Line
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class RoomTest {
    private val stroke = Line("fake", listOf(0, 0, 10, 10))
    private fun host() = listOf("Ann", "Bo").fold(Room.Host(Room.State("T"))) { h, n -> Room.reduce(h, n, Ev("join")) }

    @Test fun guessesStayPrivateUntilTheReveal() {
        var h = Room.reduce(Room.freeze(host()), "Bo", Ev("line", line = stroke))
        assertTrue(Room.out(h).board.isEmpty()); assertTrue(Room.out(h).guesses.isEmpty()); assertEquals(1, Room.out(h).guessed)
        h = Room.reveal(h); assertEquals("Bo", Room.out(h).guesses.single().who)
        assertTrue(Room.thaw(h).guesses.isEmpty())
    }

    @Test fun nobodyCanDrawAsAnotherPersonOrRemoveTheirLines() {
        var h = Room.reduce(host(), "Ann", Ev("line", line = stroke.copy(who = "Bo")))
        assertEquals("Ann", h.state.board.single().who)
        h = Room.reduce(h, "Bo", Ev("undo")); assertEquals(1, h.state.board.size)
        assertTrue(Room.reduce(h, "Ann", Ev("undo")).state.board.isEmpty())
        assertEquals(h, Room.reduce(h, "Ann", Ev("line", line = Line("", listOf(0, 0, 5000, 1)))))
    }

    @Test fun hiddenRoomSendsNothing() {
        val h = Room.reduce(Room.reduce(host(), "Ann", Ev("line", line = stroke)), "Bo", Ev("ask", "Why?")).let { it.copy(state = it.state.copy(hidden = true)) }
        assertTrue(Room.out(h).board.isEmpty()); assertTrue(Room.out(h).topics.isEmpty())
    }

    @Test fun similarQuestionsCluster() {
        val t = Room.group(listOf("Why do heavy objects not fall faster?", "do heavy objects fall faster", "What is a mole?"))
        assertEquals(listOf(2, 1), t.map { it.n })
        assertEquals(1, Room.group(listOf("Why?", "why?")).size)
    }

    @Test fun codesNeedTheKey() {
        val k = Room.key()
        assertEquals("hé", Room.unlock(k, Room.lock(k, "hé"))); assertNull(Room.unlock(Room.key(), Room.lock(k, "x")))
        val d = Room.door("Join: " + Room.Door("192.168.1.5", 4242, k).text())!!
        assertEquals(4242, d.port); assertArrayEquals(k, d.key); assertNull(Room.door("LIROOM.x"))
    }

    @Test fun twoPhonesShareABoard() {
        val k = Room.key()
        val s = Room.Server(k, "Physics", "Ann") {}
        val got = java.util.concurrent.LinkedBlockingQueue<Any>()
        val g = Room.Guest(Room.Door("127.0.0.1", s.port, k), "Ann") { got.put(it ?: "end") }
        fun wait(f: (Room.State) -> Boolean): Room.State { while (true) { val x = got.poll(5, java.util.concurrent.TimeUnit.SECONDS) ?: error("nothing"); if (x is Room.State && f(x)) return x } }
        assertEquals(listOf("Ann", "Ann 2"), wait { it.people.size == 2 }.people.map { it.name })
        g.send(Ev("line", line = stroke)); assertEquals("Ann 2", wait { it.board.isNotEmpty() }.board.single().who)
        g.send(Ev("help", n = 1)); assertEquals(1, wait { it.people[1].help == 1 }.people[1].help)
        // A phone with a wrong key gets nothing.
        val bad = java.util.concurrent.LinkedBlockingQueue<Any>()
        Room.Guest(Room.Door("127.0.0.1", s.port, Room.key()), "Eve") { bad.put(it ?: "end") }
        assertEquals("end", bad.poll(5, java.util.concurrent.TimeUnit.SECONDS)); assertEquals(2, s.host.state.people.size)
        s.close(); assertFalse(wait { !it.open }.open)
        while (got.poll(5, java.util.concurrent.TimeUnit.SECONDS) != "end") Unit
    }

    @Test fun partnerRules() {
        val at = LocalDateTime.of(2026, 12, 7, 16, 0)
        val busy: (LocalDate) -> List<IntRange> = { if (it.dayOfWeek.value == 2) listOf(950..1000) else emptyList() }
        assertEquals(at.plusDays(2), Partner.nextSlot(at, 30, busy)); assertEquals(at.plusDays(3), Partner.nextSlot(at, 30, busy, listOf(at.plusDays(2))))
        val a = Partner.HintAsk("1", "p", "t", 1); assertTrue(Partner.fits(a, Partner.Hint("1", 1, ""))); assertFalse(Partner.fits(a, Partner.Hint("1", 2, "")))
        val l = Partner.Later("x", "q", "Bo", 0); assertEquals(107L, Partner.answered(l, true, 100)!!.due); assertNull(Partner.answered(l.copy(step = 2), true, 100)); assertEquals(0, Partner.answered(l.copy(step = 2), false, 100)!!.step)
        val (x, y) = Partner.halves(listOf(1, 2, 3, 4, 5), 3); assertEquals(5, (x + y).toSet().size); assertTrue(y.isNotEmpty()); assertEquals(x to y, Partner.halves(listOf(1, 2, 3, 4, 5), 3))
        assertEquals(754, Partner.seconds("12:34")); assertNull(Partner.seconds("1:99")); assertNull(Partner.seconds("x"))
    }
}
