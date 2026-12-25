package com.lockedin.morning.learn

import com.lockedin.morning.learn.WorkBlock.Journal
import com.lockedin.morning.learn.WorkBlock.MIN
import com.lockedin.morning.learn.WorkBlock.Task
import org.junit.Assert.*
import org.junit.Test

class WorkBlockTest {
    private val start = 1234000L
    private val task = Task("One proof", "Explain the last step", "Practice", "Quiet", 10, 5)
    private val run = task.begin(start)

    @Test
    fun pauseResumeDoesNotCountBreaks() {
        val pause = run.pause(start + MIN)
        assertEquals(MIN, pause.elapsed(start + 8 * MIN))
        assertEquals(pause, pause.pause(start + 9 * MIN))
        val resume = pause.resume(start + 10 * MIN)
        assertEquals(2 * MIN, resume.elapsed(start + 11 * MIN))
        assertEquals(8 * MIN, resume.left(start + 11 * MIN))
    }

    @Test
    fun midpointOnlyIfNoProgress() {
        assertFalse(run.check(start + 5 * MIN - 1))
        assertTrue(run.check(start + 5 * MIN))
        assertFalse(run.copy(checked = true).check(start + 5 * MIN))
        assertFalse(run.log("Finished example").check(start + 6 * MIN))
        assertFalse(run.check(start + 9 * MIN))
        assertTrue(run.closing(start + 9 * MIN))
        assertFalse(run.closing(start + 10 * MIN))
        assertTrue(run.finished(start + 10 * MIN))
    }

    @Test
    fun freshRoundPreservesWorkAndEarlierTime() {
        val earlier = run.log("Diagram").copy(notes = "Need labels")
        val fresh = earlier.restart(start + 3 * MIN)
        assertEquals(2, fresh.round)
        assertEquals(10 * MIN, fresh.left(start + 3 * MIN))
        assertEquals(5 * MIN, fresh.total(start + 5 * MIN))
        assertEquals("Need labels", fresh.notes)
        assertEquals(earlier.steps, fresh.steps)
        assertTrue(fresh.check(start + 8 * MIN))
        assertFalse(fresh.log("Labels").check(start + 8 * MIN))
    }

    @Test
    fun commitmentsAtEndpointAndDuringPause() {
        val edge = start + 15 * MIN
        assertEquals(run, run.extend(start + MIN, edge - 1))
        val extra = run.extend(start + MIN, edge)
        assertEquals(15 * MIN, extra.length)
        assertEquals(extra, extra.extend(start + MIN, Long.MAX_VALUE))
        assertEquals(run, run.extend(start + 10 * MIN, Long.MAX_VALUE))
        val paused = run.pause(start + MIN)
        assertEquals(paused, paused.extend(start + 3 * MIN, edge))
        val shifted = paused.resume(start + 3 * MIN)
        assertEquals(shifted, shifted.extend(start + 4 * MIN, edge))
        assertEquals(15 * MIN, shifted.extend(start + 4 * MIN, edge + 2 * MIN).length)
    }

    @Test
    fun nearestBusyInterval() {
        assertEquals(start, WorkBlock.freeUntil(start, listOf(start - 1 to start + 1)))
        assertEquals(Long.MAX_VALUE, WorkBlock.freeUntil(start, listOf(start - 1 to start)))
        assertEquals(
            start + 2,
            WorkBlock.freeUntil(start, listOf(start + 6 to start + 9, start + 2 to start + 4)),
        )
    }

    @Test
    fun noTimerForOutputOnly() {
        val r = task.copy(minutes = 0).begin(start)
        assertFalse(r.finished(start + 999 * MIN))
        assertFalse(r.closing(start + MIN))
        assertFalse(r.check(start + 60 * MIN))
        assertEquals(r, r.extend(start, Long.MAX_VALUE))
        assertEquals(999 * MIN, r.elapsed(start + 999 * MIN))
    }

    @Test
    fun minimumsAndBuffer() {
        val blank = Journal()
        assertEquals(blank, blank.begin(task, start, 11))
        assertEquals(blank, blank.begin(task.copy(stop = " "), start, 5))
        val active = blank.begin(task, start, 10)
        assertEquals(10, active.minimum["Practice"])
        assertEquals(active, active.begin(task, start + 1, 1))
        val end = active.end(start + 2 * MIN, 4, "Works best in quiet")
        assertEquals(2 * MIN, end.archive.first().duration)
        assertEquals(end, end.begin(task, start + 7 * MIN - 1, 1))
        assertNotNull(end.begin(task, start + 7 * MIN, 1).active)
        assertEquals(end, end.end(start + 8 * MIN, 1, ""))
    }

    @Test
    fun environmentComparisonOmitsSkippedRatings() {
        val records =
            listOf(
                run.result(start + 1, 4, ""),
                run.result(start + 2, null, ""),
                run.result(start + 3, 2, ""),
                task.copy(setting = "Outdoors").begin(start).result(start + MIN, 5, "ok"),
            )
        val journal = Journal(archive = records)
        assertEquals(2 to 3.0, journal.ratings()["Quiet"])
        assertEquals(1 to 5.0, journal.ratings()["Outdoors"])
        assertEquals(journal, WorkBlock.read(WorkBlock.encode(journal)))
        assertNull(WorkBlock.read("{broken"))
    }

    @Test
    fun clockDoesNotCountBackwardsAndDeadlineCapsReviewDelay() {
        assertEquals(0L, run.elapsed(start - 100))
        assertEquals(10 * MIN, run.elapsed(start + 90 * MIN))
    }

    @Test
    fun boundedHistoryAndProgress() {
        var session = run
        repeat(100) { session = session.log("Done $it") }
        assertEquals(80, session.steps.size)
        val journal = Journal(active = session)
        assertEquals(journal, WorkBlock.read(WorkBlock.encode(journal)))
        var result = Journal()
        repeat(70) { result = result.copy(active = session).end(start + MIN, it % 5 + 1, "$it") }
        assertEquals(40, result.archive.size)
        assertEquals("69", result.archive.first().worked)
    }

    @Test
    fun finalOutputStillFitsAfterEightySteps() {
        val full = run.copy(steps = List(80) { "Step $it" })
        val result = full.withOutput("  Article submitted  ")
        assertEquals(full, full.withOutput(" "))
        assertEquals(full.steps, result.steps.take(80))
        assertEquals("Article submitted", result.steps.last())
        assertEquals(result, result.withOutput("Added twice"))
    }
}
