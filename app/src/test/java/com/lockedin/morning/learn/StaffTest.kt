package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class StaffTest {
    @Test fun theNotesHaveTheRightNamesAndSounds() {
        assertEquals(listOf(60, 62, 64, 65, 67, 69, 71, 72), (0..7).map(Staff::midi)); assertEquals(57, Staff.midi(-2)); assertEquals(48, Staff.midi(-7)); assertEquals(36, Staff.midi(-14))
        assertEquals("A", Staff.letter(-2)); assertEquals("C", Staff.letter(7)); assertEquals("G", Staff.letter(Staff.Clef.BASS.bottom)); assertEquals("E", Staff.letter(Staff.Clef.TREBLE.bottom))
    }

    @Test fun thePlaceOnTheStaffIsRight() {
        val t = Staff.Clef.TREBLE; val b = Staff.Clef.BASS
        assertEquals("E is on the bottom line.", Staff.where(2, t)); assertEquals("G is on the second line.", Staff.where(4, t)); assertEquals("F is in the first space from the bottom.", Staff.where(3, t)); assertEquals("F is on the top line.", Staff.where(10, t))
        assertEquals("D is just under the staff.", Staff.where(1, t)); assertEquals("C is under the staff, on extra line 1.", Staff.where(0, t)); assertEquals("A is under the staff, on extra line 2.", Staff.where(-2, t)); assertEquals("B is under the staff, below extra line 1.", Staff.where(-1, t))
        assertEquals("G is just above the staff.", Staff.where(11, t)); assertEquals("A is above the staff, on extra line 1.", Staff.where(12, t)); assertEquals("B is above the staff, above extra line 1.", Staff.where(13, t)); assertEquals("C is above the staff, on extra line 2.", Staff.where(14, t))
        assertEquals("F is on the fourth line.", Staff.where(-4, b)); assertEquals("C is above the staff, on extra line 1.", Staff.where(0, b))
    }

    @Test fun eachRoundIsFair() {
        for (m in Staff.MODES) for (seed in 1..20) {
            val r = Staff.round(m, Random(seed)); assertEquals(m.id, Staff.ROUND, r.size)
            r.forEach { a -> assertTrue(a.answer in a.options); assertEquals(a.options.size, a.options.distinct().size) }
            if (m.group == "Read") { assertTrue(r.all { it.notes.single() in m.notes }); r.zipWithNext { a, b -> assertTrue("the same note two times", a.notes != b.notes) } }
        }
        Staff.round(Staff.mode("pitch")!!, Random(3)).forEach { a -> val d = Staff.midi(a.notes[1]) - Staff.midi(a.notes[0]); assertEquals(a.answer, if (d > 0) "Higher" else if (d < 0) "Lower" else "The same") }
        Staff.round(Staff.mode("jump")!!, Random(3)).forEach { a -> assertEquals(Staff.JUMPS.first { it.name == a.answer }.halves, Staff.midi(a.notes[1]) - Staff.midi(a.notes[0])) }
        repeat(20) { Staff.round(Staff.mode("chord")!!, Random(it)).forEach { a -> val (x, y, z) = a.notes.map(Staff::midi); assertEquals(7, z - x); assertEquals(if (a.answer == "Major") 4 else 3, y - x) } }
    }

    @Test fun theSoundHasTheRightTone() {
        val s = Staff.sound(listOf(listOf(69)), ring = 1f); assertEquals(Staff.RATE, s.size); assertTrue(s.maxOf { abs(it.toInt()) } in 24000..25100); assertTrue("it ends softly", abs(s.last().toInt()) < 200)
        // 440 waves in a second: count how often the first quarter goes up through zero, and let the high parts pass by a small distance.
        fun power(f: Double) = (0 until 8000).let { r -> var a = 0.0; var b = 0.0; for (i in r) { a += s[i] * kotlin.math.sin(2 * Math.PI * f * i / Staff.RATE); b += s[i] * kotlin.math.cos(2 * Math.PI * f * i / Staff.RATE) }; a * a + b * b }
        assertTrue(power(440.0) > 100 * power(415.3)); assertTrue(power(440.0) > 100 * power(466.2)); assertTrue(power(440.0) > power(880.0))
        val two = Staff.sound(listOf(listOf(60), listOf(64)), each = 0.5f, ring = 1f); assertEquals(Staff.RATE * 3 / 2, two.size)
    }

    @Test fun theBestRoundsAreRead() { assertEquals(mapOf("pitch" to 8, "bass1" to 10), Staff.best("pitch=8,bass1=10")); assertEquals(emptyMap<String, Int>(), Staff.best("")) }
}
