package com.lockedin.morning.guard

import com.lockedin.morning.guard.Extras.Count
import com.lockedin.morning.guard.Extras.Open
import com.lockedin.morning.guard.Extras.Rules
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ExtrasTest {
    @Test fun aLinkCoversOnlyItsPage() {
        val u = "https://www.reddit.com/r/maths/comments/abc/"
        assertTrue(Extras.covers(u, "reddit.com/r/maths/comments/abc?x=1")); assertTrue(Extras.covers(u, "reddit.com")); assertFalse(Extras.covers(u, "reddit.com/r/funny"))
        val v = "https://youtube.com/watch?v=abc"; assertTrue(Extras.covers(v, "m.youtube.com/watch?v=abc&t=3")); assertFalse(Extras.covers(v, "youtube.com/watch?v=xyz"))
        assertFalse(Extras.good("reddit")); assertTrue(Extras.good("https://a.org/x"))
    }

    @Test fun policies() {
        val teacher = Open("https://a.org/x", "app.video", 100); assertTrue(Extras.allows(teacher, "app.video", null, 50)); assertFalse(Extras.allows(teacher, "app.video", null, 100)); assertFalse(Extras.allows(teacher, "chrome", "a.org/y", 50))
        val only = Open("https://a.org/x", "chrome", 100, cite = true, strict = true)
        assertTrue(Extras.strayed(only, "b.org", 50)); assertFalse(Extras.strayed(only, "a.org/other", 50)); assertFalse(Extras.strayed(only, "b.org", 100)); assertFalse(Extras.strayed(only, "search words", 50))
    }

    @Test fun savedMinutesHaveACap() {
        assertEquals(10, Extras.gift(900, 50, 60)); assertEquals(5, Extras.gift(300, 0, 60)); assertEquals(0, Extras.gift(300, 60, 60))
        val sun = LocalDate.of(2026, 12, 27); val r = Rules(restDay = 7, saved = 30)
        assertEquals(1800, Extras.extra(r, sun)); assertEquals(0, Extras.extra(r, sun.plusDays(1)))
        val s = Extras.settle(r, sun); assertEquals(1800, Extras.extra(s, sun)); assertEquals(0, Extras.settle(s, sun.plusDays(1)).saved); assertEquals(30, Extras.settle(r, sun.minusDays(1)).saved)
    }

    @Test fun countsChanges() {
        var c = Count(); for (p in listOf("a", "a", "b", "a")) c = Extras.step(c, 1, p, false)
        assertEquals(3, c.n); assertEquals(3, Extras.step(c, 1, "z", true).n); assertEquals(1, Extras.step(c, 2, "a", false).n)
    }

    @Test fun meetingLinks() {
        assertEquals("https://meet.google.com/abc-defg-hij", Extras.link("Join: https://meet.google.com/abc-defg-hij.")); assertNotNull(Extras.link("https://us02web.zoom.us/j/123?pwd=x")); assertNull(Extras.link("https://evil.example/zoom.us"))
    }
}
