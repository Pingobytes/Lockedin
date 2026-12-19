package com.lockedin.morning.learn

import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuelTest {
    private fun card(i: Int, back: String = "a$i", suspended: Boolean = false) =
        Card(id = i.toLong(), videoId = "v", kind = CardKind.FLASH, front = "q$i", back = back, suspended = suspended)

    private fun info(mine: Boolean, my: Int? = null, their: Int? = null, myMs: Long? = my?.let { 1000 }, theirMs: Long? = their?.let { 1000 }, friend: String = "f") =
        Duel.Info(1, mine, friend, "Sam", "🙂", 10, 0, my, myMs, their, theirMs)

    @Test fun picksTenOrNone() {
        val all = Duel.usable((1..30).map { card(it) })
        val d = Duel.pick(all, kotlin.random.Random(1))
        assertEquals(10, d.size)
        assertEquals(10, d.distinct().size)
        assertEquals(6, Duel.pick(all.take(6)).size)
        assertTrue(Duel.pick(all.take(4)).isEmpty())
    }

    @Test fun leavesOutPausedLongAndEmptyCards() {
        val l = Duel.usable(listOf(card(1), card(2, suspended = true), card(3, back = "x".repeat(501)), card(4, back = " "), card(1)))
        assertEquals(listOf(Duel.Q("q1", "a1")), l)
    }

    @Test fun keepsTheChoices() {
        val mcq = Card(videoId = "v", kind = CardKind.MCQ, front = "q", back = "b", options = "x\ny\nz", answer = 2)
        val q = Duel.question(mcq)
        assertEquals("z", q.a)
        assertEquals(listOf("x", "y", "z"), q.o)
        assertEquals(2, q.c)
        assertEquals(listOf(q), Duel.readCards(Duel.writeCards(listOf(q))))
    }

    @Test fun staysUnderTheSizeCap() {
        val big = (1..10).map { Duel.Q("é".repeat(499) + it % 10, "é".repeat(500)) }
        val d = Duel.pick(big)
        assertTrue(d.size in Duel.MIN_CARDS until 10)
        assertTrue(Duel.writeCards(d).toByteArray().size <= Duel.MAX_BYTES)
    }

    @Test fun scoreThenTimeWins() {
        assertEquals(Duel.Outcome.WIN, Duel.outcome(8, 90_000, 7, 1_000))
        assertEquals(Duel.Outcome.LOSS, Duel.outcome(7, 1_000, 8, 90_000))
        assertEquals(Duel.Outcome.WIN, Duel.outcome(7, 999, 7, 1_000))
        assertEquals(Duel.Outcome.DRAW, Duel.outcome(7, 1_000, 7, 1_000))
        assertNull(Duel.outcome(info(mine = true, my = 5)))
    }

    @Test fun states() {
        assertEquals(Duel.State.MY_TURN, Duel.state(info(mine = false)))
        assertEquals(Duel.State.THEIR_TURN, Duel.state(info(mine = true, my = 5)))
        assertEquals(Duel.State.DONE, Duel.state(info(mine = false, my = 5, their = 6)))
    }

    @Test fun recordPerFriend() {
        val r = Duel.records(listOf(info(true, 9, 1), info(false, 1, 9), info(true, 5, 5), info(true, 4), info(true, 2, 1, friend = "g")))
        assertEquals(listOf("f", "g"), r.map { it.friendId })
        assertEquals(listOf(1, 1, 1), r[0].let { listOf(it.wins, it.losses, it.draws) })
    }

    @Test fun clockText() {
        assertEquals("0:00.0", Duel.clock(0))
        assertEquals("1:02.3", Duel.clock(62_345))
        assertEquals(1L, Duel.time(0))
        assertEquals(Duel.MAX_MS, Duel.time(Long.MAX_VALUE))
    }

    @Test fun waitingResultsSurviveARestart() {
        val p = Duel.Pending("k", 7, 4_200, to = "f", name = "Sam", cards = listOf(Duel.Q("q", "a")))
        val l = Duel.put(Duel.put(emptyList(), p), p.copy(error = "No internet connection."))
        assertEquals(1, l.size)
        assertEquals(l, Duel.readPending(Duel.writePending(l)))
        assertEquals("", Duel.writePending(Duel.drop(l, "k")))
        assertTrue(Duel.readPending("").isEmpty())
        assertTrue(Duel.hopeless("This duel is over."))
        assertTrue(!Duel.hopeless("No internet connection."))
    }

    @Test fun readsTheServerList() {
        val d = Duel.readList("""[{"id":3,"mine":false,"friend_id":"x","name":"Sam","emoji":"🙂","n":10,"ago":5,"my_score":null,"my_ms":null,"their_score":null,"their_ms":null}]""")
        assertEquals(Duel.State.MY_TURN, Duel.state(d.single()))
    }
}
