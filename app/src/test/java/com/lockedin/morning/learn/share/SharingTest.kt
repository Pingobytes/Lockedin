package com.lockedin.morning.learn.share

import com.lockedin.morning.learn.share.Sharing.Answer
import com.lockedin.morning.learn.share.Sharing.Collection
import com.lockedin.morning.learn.share.Sharing.Copy
import com.lockedin.morning.learn.share.Sharing.Mark
import com.lockedin.morning.learn.share.Sharing.Piece
import org.junit.Assert.*
import org.junit.Test

class SharingTest {
    private val c = Collection("c1", "Cells", "Ana", listOf(Piece("A", "1"), Piece("B", "2"), Piece("C", "3")), people = listOf("Ben"))

    @Test
    fun invitationsHaveALimitAndADate() {
        var i: Sharing.Invite? = Sharing.Invite("i", "c1", 2, 100)
        fun ask(who: String, day: Long = 100, blocked: Set<String> = emptySet()) = Sharing.admit(i, Sharing.Request("i", who, who), day, blocked).also { i = it.first ?: i }.second
        assertEquals(Answer.Blocked, ask("x", blocked = setOf("x")))
        assertEquals(Answer.Yes, ask("a"))
        assertEquals(Answer.Yes, ask("a"))
        assertEquals(Answer.Yes, ask("b"))
        assertEquals(Answer.Full, ask("c"))
        assertEquals(2, i!!.admitted.size)
        assertEquals(Answer.Late, ask("a", 101))
        i = i!!.copy(closed = true)
        assertEquals(Answer.Closed, ask("a"))
        assertEquals(Answer.Unknown, Sharing.admit(null, Sharing.Request("q", "a", ""), 1, emptySet()).second)
    }

    @Test
    fun consentCoversOnlyTheSameContent() {
        assertEquals(listOf("Ben"), Sharing.missing(c))
        val yes = c.copy(consent = mapOf("Ben" to Sharing.print(c)))
        assertTrue(Sharing.missing(yes).isEmpty())
        assertEquals(listOf("Ben"), Sharing.missing(yes.copy(pieces = c.pieces.drop(1))))
        assertTrue(Sharing.outgoing(yes).people.isEmpty())
    }

    @Test
    fun comparesVersions() {
        val d = Sharing.diff(c.pieces, listOf(Piece("A", "1"), Piece("X", "9"), Piece("C", "3")))
        assertEquals(listOf(Mark.Same, Mark.Removed, Mark.Added, Mark.Same), d.map { it.mark })
        assertEquals(3, Sharing.diff(emptyList(), c.pieces).count { it.mark == Mark.Added })
        assertTrue(Sharing.diff(emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun aSecondImportKeepsProgress() {
        val first = Sharing.receive(emptyList(), c)
        val used = first.map { it.copy(known = mapOf("Ana" to setOf(0, 1), "Ben" to setOf(2)), notes = mapOf(2 to "hard")) }
        assertEquals(used, Sharing.receive(used, c))
        val new = c.copy(pieces = listOf(Piece("C", "3"), Piece("A", "1")))
        val waits = Sharing.receive(used, new).single()
        assertEquals(c, waits.content)
        val done = Sharing.update(waits)
        assertEquals(Copy(new, mapOf("Ana" to setOf(1), "Ben" to setOf(0)), mapOf(0 to "hard")), done)
    }

    @Test
    fun acceptedChangesAreInTheHistoryAndCorrectionsHaveNoReporter() {
        val n = Sharing.accept(c, Sharing.Proposal(c.copy(pieces = c.pieces + Piece("D")), "Cy", "acc", ""), 5)
        assertEquals("Cy", n.edits.last().by)
        assertEquals("1 added, 0 removed", n.edits.last().what)
        val f = Sharing.correct(c, Sharing.Report("c1", "Cells", c.pieces[0], "wrong", "acc-7", "Dee"), "The answer is 4.", 9)
        assertFalse(f.toString().contains("Dee") || f.toString().contains("acc-7"))
        assertEquals("Ana", n.by)
    }

    @Test
    fun findsNames() {
        assertTrue(Sharing.reveals("maria_lopez9", "María José López"))
        assertFalse(Sharing.reveals("maria9", "María López"))
        assertFalse(Sharing.reveals("Sam", "Sam"))
        assertEquals(listOf("we met jo ann there."), Sharing.names("Water boils. we met jo ann there.", Sharing.Known(listOf("Jo Ann", ""))))
        assertEquals("a\n█████", Sharing.redact(listOf("a", "b"), setOf(1)))
    }
}
