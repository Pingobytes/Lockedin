package com.lockedin.morning.learn

import com.lockedin.morning.learn.Recordings.Data
import com.lockedin.morning.learn.Recordings.Entry
import com.lockedin.morning.learn.Recordings.Mark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingsTest {
    private fun entry(id: Long, start: Long = id) = Entry(id, "Lesson $id", start, 1000, listOf(Mark(5, "x")))

    @Test fun roundTrip() {
        val d = Data(listOf(entry(2), entry(1)), asked = true)
        assertEquals(d, Recordings.read(Recordings.write(d)))
    }

    @Test fun brokenJsonIsEmpty() {
        for (bad in listOf("", "{", "[]", "null", "{\"list\":5}")) assertTrue(bad, Recordings.read(bad).list.isEmpty())
    }

    @Test fun oneBadEntryDoesNotHideTheOthers() {
        val d = Recordings.read("""{"list":[{"title":"no id"},{"id":7,"title":"ok","ms":-4,"marks":[{"at":-9}]}]}""")
        assertEquals(listOf(Entry(7, "ok", 0, 0, listOf(Mark(0)))), d.list)
    }

    @Test fun newestFirst() {
        val d = Recordings.read(Recordings.write(Data(listOf(entry(1, 10), entry(2, 30), entry(3, 20)))))
        assertEquals(listOf(2L, 3L, 1L), d.list.map { it.id })
    }

    @Test fun limits() {
        val many = Entry(1, "t".repeat(100), 999_999, 1, List(300) { Mark(it.toLong(), "m".repeat(200)) })
        val d = Recordings.read(Recordings.write(Data(listOf(many) + (2L..260L).map { entry(it) })))
        assertEquals(Recordings.MAX, d.list.size)
        assertEquals(Recordings.MAX_TITLE, d.list[0].title.length)
        assertEquals(Recordings.MAX_MARKS, d.list[0].marks.size)
        assertEquals(Recordings.MAX_TEXT, d.list[0].marks[0].text.length)
        // The oldest go first.
        assertTrue(d.list.none { it.id == 2L })
    }

    @Test fun positionLeavesPausesOut() {
        assertEquals(60_000L, Recordings.position(now = 100_000, start = 20_000, pausedTotal = 20_000, pausedAt = 0))
        // During a pause the place does not move.
        assertEquals(30_000L, Recordings.position(now = 500_000, start = 20_000, pausedTotal = 10_000, pausedAt = 60_000))
        assertEquals(0L, Recordings.position(now = 10, start = 20, pausedTotal = 0, pausedAt = 0))
    }

    @Test fun markStepsBackButNotBelowZero() {
        assertEquals(55_000L, Recordings.markAt(60_000))
        assertEquals(0L, Recordings.markAt(3000))
        assertEquals(0L, Recordings.markAt(0))
    }

    @Test fun formats() {
        assertEquals("0:00", Recordings.time(999))
        assertEquals("1:05:09", Recordings.time(3_909_000))
        assertEquals("0.0 MB", Recordings.size(-5))
        assertEquals("0.5 MB", Recordings.size(512L * 1024))
        assertEquals("21 MB", Recordings.size(21L * 1024 * 1024))
        assertEquals("1.5 GB", Recordings.size(1536L * 1024 * 1024))
    }

    @Test fun checkFindsOrphansAndMissing() {
        val c = Recordings.check(listOf("1.m4a", "9.m4a", "junk.tmp", "3.m4a"), listOf(entry(1), entry(2), entry(3)), running = 0)
        assertEquals(listOf("9.m4a", "junk.tmp"), c.orphans)
        assertEquals(listOf(2L), c.missing)
    }

    @Test fun runningOneIsNeverBroken() {
        val c = Recordings.check(listOf("5.m4a"), listOf(entry(4)), running = 5)
        assertTrue(c.orphans.isEmpty())
        assertTrue(Recordings.check(emptyList(), listOf(entry(5)), running = 5).missing.isEmpty())
        assertEquals(listOf(4L), c.missing)
    }
}
