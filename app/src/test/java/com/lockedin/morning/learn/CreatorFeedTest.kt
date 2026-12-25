package com.lockedin.morning.learn

import com.lockedin.morning.learn.CreatorFeed.Upload
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CreatorFeedTest {
    private val id = "UC0123456789012345678901"
    private val day = LocalDate.of(2026, 5, 12)
    private val xml =
        """<feed><yt:channelId>$id</yt:channelId><author><name>School</name></author><entry><yt:videoId>abcDEF12345</yt:videoId><title>Gravity &amp; mass</title><published>2026-05-12T01:00:00+00:00</published></entry><entry><yt:videoId>sixDEF12345</yt:videoId><title>Gravity correction</title><published>2026-05-11T00:00:00Z</published></entry></feed>"""
    private val s = CreatorFeed.update(id, xml, day)

    @Test
    fun identity() {
        assertEquals(id, CreatorFeed.identifier("https://www.youtube.com/channel/$id/videos"))
        assertNull(CreatorFeed.identifier("https://unrelated.example/channel/$id"))
        assertNull(CreatorFeed.identifier("$id?x=1"))
        assertEquals("Gravity & mass", s.recent.first().title)
        val next =
            CreatorFeed.update(
                id,
                xml.replace("School", "New name"),
                day.plusDays(1),
                s.copy(series = "gravity", fails = 2),
            )
        assertEquals("New name", next.name)
        assertEquals("gravity", next.series)
        assertEquals(0, next.fails)
        assertEquals(next, CreatorFeed.decode(CreatorFeed.encode(next)))
    }

    @Test
    fun invalid() {
        for (bad in
            listOf(
                "",
                xml.replace(id, id + "0"),
                xml.substringBefore("<entry>"),
                xml.replace("published", "missing"),
            )) assertTrue(runCatching { CreatorFeed.update(id, bad, day) }.isFailure)
    }

    @Test
    fun eligibility() {
        assertEquals(1, s.copy(older = true).available(day).size)
        assertEquals(0, s.copy(trial = day).available(day).size)
        assertEquals(0, s.copy(fails = 3).available(day).size)
        assertEquals(0, s.copy(series = "plants").available(day).size)
        assertEquals(1, CreatorFeed.digest(listOf(s), "understand gravity", day).size)
        assertTrue(CreatorFeed.digest(listOf(s), "mass", day.plusDays(7)).isEmpty())
    }

    @Test
    fun editions() {
        val extra = Upload("newABC12345", "Vectors", day)
        val changed =
            s.copy(recent = listOf(extra) + s.recent.reversed(), edition = s.recent, locked = true)
        assertEquals(2, changed.changes().size)
        assertEquals(s.available(day), changed.available(day))
        assertEquals(1, CreatorFeed.related(listOf(s, changed.copy(id = "other"))).size)
        assertTrue(changed.copy(baseline = setOf("ancient", "history", "greece")).drift())
    }
}
