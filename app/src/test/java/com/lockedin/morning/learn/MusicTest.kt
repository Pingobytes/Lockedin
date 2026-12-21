package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class MusicTest {
    private fun loud(x: ShortArray) = sqrt(x.sumOf { it.toDouble() * it } / x.size) / Short.MAX_VALUE

    @Test fun everyMoodMakesMusicThatIsNotTooLoud() {
        for (m in Music.MOODS) for (seed in 1..3) {
            val c = Music.Composer(m, seed)
            val piece = (0 until 14).map { c.next() }
            piece.forEach { assertEquals(c.frames * 2, it.size) }
            val all = piece.drop(1).flatMap { it.asList() }.toShortArray()
            assertTrue("${m.id} loud ${loud(all)}", loud(all) in 0.03..0.3)
            assertTrue("${m.id} top", all.maxOf { abs(it.toInt()) } < 0.8f * Short.MAX_VALUE)
        }
    }

    /** Notes sound on into the next bar, so there is no click between two bars. */
    @Test fun barsJoinWithNoClick() {
        for (m in Music.MOODS.filter { !it.beats }) {
            val c = Music.Composer(m, 5)
            var last = c.next()
            repeat(12) {
                val b = c.next()
                for (side in 0..1) assertTrue("${m.id} jump", abs(b[side] - last[last.size - 2 + side]) < 1500)
                last = b
            }
        }
    }

    @Test fun theLoopGoesBackWithNoClick() {
        for (m in Music.MOODS) {
            val x = Music.loop(m)
            assertTrue("${m.id} ${x.size}", x.size / Music.RATE in 10..30)
            assertTrue("${m.id} loud ${loud(x)}", loud(x) in 0.03..0.3)
            if (!m.beats) assertTrue("${m.id} join", abs(x.first() - x.last()) < 1500)
        }
    }

    @Test fun aNewPieceEachTimeButTheSameForOneSeed() {
        val m = Music.MOODS[0]
        fun piece(seed: Int) = Music.Composer(m, seed).let { c -> (0 until 4).flatMap { c.next().asList() } }
        assertEquals(piece(1), piece(1))
        assertFalse(piece(1) == piece(2))
    }

    @Test fun thePictureHasNotesInTheBar() {
        for (m in Music.MOODS) {
            val c = Music.Composer(m, 3)
            repeat(8) {
                c.next()
                assertEquals("${m.id} chord", 4, c.notes.count { it.soft })
                c.notes.forEach { n -> assertTrue(n.at in 0f..1f && n.pitch in 24..100) }
            }
        }
    }

    @Test fun moodsAreKnown() {
        assertEquals(Music.MOODS.size, Music.MOODS.map { it.id }.toSet().size)
        assertEquals("Deep focus", Music.mood("music-deep")?.name)
        assertEquals(null, Music.mood("rain"))
    }
}
