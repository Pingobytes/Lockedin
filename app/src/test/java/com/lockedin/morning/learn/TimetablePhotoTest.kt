package com.lockedin.morning.learn

import com.lockedin.morning.learn.Photo.Word
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetablePhotoTest {
    /** Words of 10 px for each letter and 20 px high, from their left top. */
    private fun at(x: Int, y: Int, text: String): List<Word> { var l = x; return text.split(" ").map { w -> Word(w, l, y, l + w.length * 10, y + 20).also { l += w.length * 10 + 8 } } }
    private val DAY = listOf("MON", "TUE", "WED", "THU", "FRI")
    private fun head() = DAY.flatMapIndexed { i, d -> at(200 + i * 200, 40, d) }
    private fun say(l: List<TimetablePhoto.Cell>) = l.map { "${it.name} ${(0..6).filter { d -> it.days and (1 shl d) != 0 }.joinToString("")} ${it.start / 60}:${"%02d".format(it.start % 60)}-${it.end / 60}:${"%02d".format(it.end % 60)}" }

    @Test fun daysAcrossWithTimeRanges() {
        val f = TimetablePhoto.parse(listOf(head(),
            at(10, 100, "9:00 - 10:00"), at(200, 90, "Maths"), at(200, 114, "Room 12"), at(400, 100, "Physics"), at(600, 100, "Maths"), at(600, 122, "Mr Lee"),
            at(10, 180, "10:00 - 10:20"), at(600, 180, "BREAK"),
            at(10, 260, "10:20 - 11:20"), at(200, 250, "Physical"), at(200, 274, "Education"), at(400, 260, "Physics") + at(600, 260, "Art"),
            at(10, 340, "1:15 - 2:15"), at(1000, 340, "Music")))!!
        assertTrue(f.timed)
        assertEquals(listOf("Maths 02 9:00-10:00", "Physics 1 9:00-10:00", "Physical Education 0 10:20-11:20", "Physics 1 10:20-11:20", "Art 2 10:20-11:20", "Music 4 13:15-14:15"), say(f.cells))
    }

    @Test fun onlyStartTimes() {
        val f = TimetablePhoto.parse(listOf(head(), at(10, 100, "08:30"), at(10, 180, "09:20"), at(10, 260, "10:10"),
            at(200, 105, "Maths"), at(200, 185, "Maths"), at(400, 100, "Biology"), at(600, 262, "History"), at(800, 180, "Chemistry")))!!
        assertEquals(listOf("Maths 0 8:30-10:10", "Biology 1 8:30-9:20", "Chemistry 3 9:20-10:10", "History 2 10:10-11:00"), say(f.cells))
    }

    @Test fun startOverEnd() {
        val f = TimetablePhoto.parse(listOf(head(), at(10, 90, "9:00"), at(10, 114, "9:50"), at(10, 200, "10:00"), at(10, 224, "10:50"), at(10, 310, "11:10"), at(10, 334, "12:00"),
            at(200, 100, "Maths"), at(400, 210, "French"), at(600, 320, "Drama")))!!
        assertEquals(listOf("Maths 0 9:00-9:50", "French 1 10:00-10:50", "Drama 2 11:10-12:00"), say(f.cells))
    }

    @Test fun daysDownAndPeriodsAcross() {
        val rows = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday").flatMapIndexed { i, d -> listOf(at(10, 120 + i * 80, d)) }
        val f = TimetablePhoto.parse(rows + listOf(at(200, 40, "9:00-9:50"), at(400, 40, "9:50-10:40"), at(600, 40, "11:00-11:50"),
            at(200, 120, "Maths"), at(400, 120, "Maths"), at(600, 200, "Art"), at(200, 280, "Physics"), at(600, 440, "Art")))!!
        assertEquals(listOf("Maths 0 9:00-10:40", "Physics 2 9:00-9:50", "Art 14 11:00-11:50"), say(f.cells))
    }

    @Test fun timesInTheCells() {
        val f = TimetablePhoto.parse(listOf(head(), at(200, 100, "Algebra"), at(200, 122, "9:00-10:30"), at(400, 160, "11:00 - 12:15"), at(400, 182, "Biology"), at(600, 100, "Algebra"), at(600, 122, "9:00-10:30"),
            at(800, 300, "Chem Lab"), at(800, 322, "2:00-3:50 PM")))!!
        assertEquals(listOf("Algebra 02 9:00-10:30", "Biology 1 11:00-12:15", "Chem Lab 3 14:00-15:50"), say(f.cells))
    }

    @Test fun noTimesAtAll() {
        val f = TimetablePhoto.parse(listOf(head(), at(10, 100, "Period 1"), at(10, 200, "Period 2"), at(200, 100, "Maths"), at(400, 100, "Art"), at(600, 100, "Maths"), at(200, 200, "French"), at(800, 200, "Science")))!!
        assertFalse(f.timed)
        assertEquals(listOf("Period 1", "Period 2"), f.rows)
        assertEquals(listOf("Maths 02 9:00-9:50", "Art 1 9:00-9:50", "French 0 9:50-10:40", "Science 3 9:50-10:40"), say(TimetablePhoto.withTimes(f, listOf(540 to 590, 590 to 640))))
    }

    @Test fun otherPhotosGiveNothing() {
        assertNull(TimetablePhoto.parse(listOf(at(10, 10, "Dear parents"), at(10, 40, "See you on Monday"))))
        assertNull(TimetablePhoto.parse(emptyList()))
        assertEquals(listOf(13 * 60 + 15, 540, 720, 0), TimetablePhoto.times("1:15 9.00am 12:00 12am"))
        assertEquals("", TimetablePhoto.subject(listOf("Room 12", "Mr Lee")))
        assertEquals("Maths", TimetablePhoto.subject(listOf("Maths", "B204", "Ms Khan")))
    }

    @Test fun theAiReply() {
        val f = TimetablePhoto.reply("""{"classes":[{"name":"Maths","days":["Mon","Wed"],"start":"09:00","end":"10:00"},{"name":"Lunch","days":["Mon"],"start":"12:00","end":"13:00"},{"name":"Maths","days":["Mon"],"start":"10:00","end":"11:00"}]}""")
        assertEquals(listOf("Maths 0 9:00-11:00", "Maths 2 9:00-10:00"), say(f.cells))
        val g = TimetablePhoto.reply("""{"classes":[{"name":"Maths","days":["Mon"],"start":"","end":"","row":1},{"name":"Art","days":["Tue"],"row":3}]}""")
        assertEquals(3, g.rows.size)
    }
}
