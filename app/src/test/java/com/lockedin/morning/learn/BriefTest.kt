package com.lockedin.morning.learn

import com.lockedin.morning.learn.Brief.Facts
import com.lockedin.morning.learn.Brief.Pic
import com.lockedin.morning.learn.Brief.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BriefTest {
    private val day = LocalDate.of(2026, 12, 23)
    private fun say(f: Facts) = Brief.lines(f).joinToString(" ") { it.text }

    @Test fun `times as a person says them`() = listOf(480 to "eight o'clock", 495 to "quarter past eight", 510 to "half past eight", 525 to "quarter to nine", 490 to "ten past eight", 520 to "twenty to nine", 485 to "five past eight",
        483 to "eight oh three", 517 to "eight thirty-seven", 720 to "noon", 0 to "twelve o'clock", 705 to "quarter to twelve", 765 to "quarter to one", 1140 to "seven o'clock").forEach { (m, w) -> assertEquals(w, Brief.time(m)) }

    @Test fun `a full day`() {
        val f = Facts("Zack ", day, 420, listOf(Slot(660, "✏️ History"), Slot(540, "Maths"), Slot(400, "Early"), Slot(780, "PE")), listOf(Slot(1020, "Football")), listOf("English, Essay" to 1, "Physics, Lab" to 0, "Art" to 6), listOf("Biology" to 5, "Far" to 60),
            23, listOf("Today is the birthday of Mum."), listOf("Rent"), 7 * 60 + 25, 6)
        val t = say(f)
        for (w in listOf("Good morning, Zack. It is Wednesday, the 23rd of December.", "You slept 7 hours and a half.", "Your Biology exam is in 5 days.", "You have three classes. Maths is first, at nine o'clock. Then History and PE.", "In your calendar: Football at five o'clock.",
            "Physics, Lab is due today. English, Essay is due tomorrow.", "Today is the birthday of Mum.", "You pay Rent today.", "23 cards wait for you in Review. That is about 5 minutes.", "a streak of 6 days")) assertTrue("$w | $t", w in t)
        assertFalse("Early" in t || "Far" in t || "Art" in t); assertEquals(Pic.SUN, Brief.lines(f).first().pic); assertEquals(Pic.GO, Brief.lines(f).last().pic)
    }
    @Test fun `an empty day still says something`() { val l = Brief.lines(Facts("", day, 800)); assertEquals(2, l.size); assertTrue(l[0].text.startsWith("Good afternoon. It is")); assertTrue("Nothing is planned" in l[1].text) }
    @Test fun `short sleep, late work, one of each`() {
        val t = say(Facts("", LocalDate.of(2026, 5, 11), 300, listOf(Slot(540, "Maths")), homework = listOf("Essay" to -2), cards = 1, sleepMin = 5 * 60 + 10)); for (w in listOf("11th of May", "You slept 5 hours. That is short", "one class: Maths at nine", "Essay is late.", "One card waits")) assertTrue("$w | $t", w in t)
        assertTrue("Next is Art, in 6 days." in say(Facts("", day, 400, homework = listOf("Art" to 6)))); assertTrue("exam is today. You are ready." in say(Facts("", day, 400, exams = listOf("Biology" to 0))))
    }
    @Test fun `it speaks by itself once in the morning`() { assertTrue(Brief.wants(true, "2026-12-22", "2026-12-23", 420)); assertFalse(Brief.wants(true, "2026-12-23", "2026-12-23", 420)); assertFalse(Brief.wants(false, "", "2026-12-23", 420)); assertFalse(Brief.wants(true, "", "2026-12-23", 800)); assertFalse(Brief.wants(true, "", "2026-12-23", 100)) }
    @Test fun `lists`() { assertEquals("a, b and c", Brief.list(listOf("a", "b", "c"))); assertEquals("a", Brief.list(listOf("a"))); assertEquals("", Brief.list(emptyList())) }
}
