package com.lockedin.morning.learn

import com.lockedin.morning.learn.ProjectBook.Attachment
import com.lockedin.morning.learn.ProjectBook.Booking
import com.lockedin.morning.learn.ProjectBook.Change
import com.lockedin.morning.learn.ProjectBook.Milestone
import com.lockedin.morning.learn.ProjectBook.Project
import com.lockedin.morning.learn.ProjectBook.Supply
import org.junit.Assert.*
import org.junit.Test

class ProjectBookTest {
    private val a = Milestone("Bridge carries load", 30)
    private val b = Milestone("Paint rails", 15, core = false)
    private val p = Project("Bridge", plan = listOf(a, b))

    @Test
    fun transferConservesTime() {
        val result = p.trade(b.id, a.id)
        assertEquals(45, result.plan.filter { it.active }.sumOf { it.minutes })
        assertEquals(a.id, result.plan.last().tradedTo)
        assertTrue(runCatching { result.trade(b.id, a.id) }.isFailure)
        assertTrue(runCatching { p.trade(a.id, b.id) }.isFailure)
        assertTrue(runCatching { p.replace(b.copy(proof = "done")).trade(b.id, a.id) }.isFailure)
    }

    @Test
    fun essentialsRequireEvidence() {
        assertFalse(Project("Untitled").complete)
        assertFalse(p.replace(b.copy(proof = "Done")).complete)
        assertTrue(p.replace(a.copy(picture = "local")).complete)
        assertFalse(p.replace(a.copy(proof = "  ")).complete)
    }

    @Test
    fun changeOnlyInvalidatesTargetUntilReview() {
        val change = Change("Load", "2kg", "5kg", a.id)
        val new = p.copy(changes = listOf(change))
        assertEquals(listOf(a.id), new.stale)
        val reviewed = new.replace(a.copy(revision = 1))
        assertTrue(reviewed.stale.isEmpty())
        assertEquals(
            listOf(a.id),
            reviewed.copy(changes = listOf(change, change.copy(after = "6kg"))).stale,
        )
    }

    @Test
    fun calendarOverlapsAcrossMidnight() {
        val late = Booking("Scope", "A", "2026-12-25T23:30", 60)
        assertTrue(late.conflicts(Booking("scope ", "B", "2026-12-26T00:00", 20)))
        assertFalse(late.conflicts(Booking("scope", "B", "2026-12-26T00:30", 20)))
        assertFalse(late.conflicts(late.copy(item = "Stand")))
    }

    @Test
    fun reworkClockStopsOnce() {
        val built = p.copy(since = 1000).stop(62000)
        val revision = built.copy(since = 70000, rework = true).stop(101000)
        assertEquals(61L, revision.firstSec)
        assertEquals(31L, revision.redoSec)
        assertEquals(revision, revision.stop(200000))
        assertEquals(0L, p.copy(since = 500).stop(400).firstSec)
    }

    @Test
    fun checklistForStock() {
        val wood = Supply("Posts", 10, 3, 5)
        assertEquals(2, wood.missing)
        assertFalse(p.copy(supplies = listOf(wood)).available)
        assertTrue(p.copy(supplies = listOf(wood.copy(stock = 7))).available)
        assertEquals(0, wood.copy(used = 11).missing)
    }

    @Test
    fun exportOnlyProof() {
        val work =
            p.replace(
                    a.copy(
                        proof = "Public test",
                        skill = "Loading",
                        improvement = "private",
                        decision = "private",
                        waiting = "private",
                    )
                )
                .copy(
                    note = "private",
                    later = listOf("private action"),
                    next = "private",
                    files = listOf(Attachment("id", "private", "private")),
                )
        assertEquals(
            "Bridge\n\nBridge carries load\nSkill · Loading\nPublic test\n",
            work.portfolio(),
        )
        assertEquals(1, work.reel().size)
        assertFalse(work.reel().first().contains("private"))
        assertEquals(work, ProjectBook.read(ProjectBook.encode(work)))
        assertNull(ProjectBook.read("not a record"))
    }

    @Test
    fun followUpUsesLeastPractisedSkill() {
        val build =
            p.copy(
                plan =
                    listOf(
                        a.copy(proof = "1", skill = "Build"),
                        b.copy(proof = "2", skill = "Paint"),
                        Milestone("Add deck", 40, proof = "3", skill = "Build"),
                    )
            )
        assertTrue(build.followUp()!!.startsWith("paint"))
        assertNull(p.followUp())
    }

    @Test
    fun missingPhotoReopensMilestone() {
        val done = p.replace(a.copy(picture = "abc")).copy(decision = "Ready")
        assertEquals(done, done.checkProof(setOf("abc")))
        val restored = done.checkProof(emptySet())
        assertFalse(restored.complete)
        assertTrue(restored.decision.isEmpty())
        assertFalse(restored.portfolio().contains("photo", ignoreCase = true))
    }

    @Test
    fun paragraphLinksRespectLineEndings() {
        assertEquals(
            listOf("one\ntwo", "three"),
            ProjectBook.paragraphs("one\r\ntwo\r\n \r\nthree\r\n"),
        )
    }
}
