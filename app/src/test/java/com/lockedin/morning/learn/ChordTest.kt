package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordTest {
    private fun n(root: Int, t: Chords.Type) = Chords.notes(root, t).joinToString(" ")

    @Test fun triadsAndSevenths() {
        assertEquals("C E G", n(0, Chords.Type.Major))
        assertEquals("C E♭ G", n(0, Chords.Type.Minor))
        assertEquals("C E G B♭", n(0, Chords.Type.Seventh))
        assertEquals("C E G B", n(0, Chords.Type.Major7))
        assertEquals("C E♭ G B♭", n(0, Chords.Type.Minor7))
        assertEquals("C D G", n(0, Chords.Type.Sus2))
        assertEquals("C F G", n(0, Chords.Type.Sus4))
        assertEquals("C E♭ G♭", n(0, Chords.Type.Dim))
        assertEquals("C E G♯", n(0, Chords.Type.Aug))
    }

    @Test fun otherRoots() {
        assertEquals("G B D", n(7, Chords.Type.Major))
        assertEquals("G B D F", n(7, Chords.Type.Seventh))
        assertEquals("A C E", n(9, Chords.Type.Minor))
        assertEquals("F♯ A♯ C♯", n(6, Chords.Type.Major))
        assertEquals("F♯ A C♯", n(6, Chords.Type.Minor))
        assertEquals("E♭ G B♭", n(3, Chords.Type.Major))
        assertEquals("E♭ G♭ B♭", n(3, Chords.Type.Minor))
        assertEquals("C♯ E G♯", n(1, Chords.Type.Minor))
        assertEquals("D♭ F A♭", n(1, Chords.Type.Major))
        assertEquals("B♭ D F A", n(10, Chords.Type.Major7))
        assertEquals("F A C♯", n(5, Chords.Type.Aug))
        assertEquals("B D F", n(11, Chords.Type.Dim))
    }

    @Test fun doubleAccidentalsBecomePlainNames() {
        // F♯ augmented is F♯ A♯ C double sharp: shown as F♯ A♯ D.
        assertEquals("F♯ A♯ D", n(6, Chords.Type.Aug))
        // E♭ diminished is E♭ G♭ B double flat: shown as E♭ G♭ A.
        assertEquals("E♭ G♭ A", n(3, Chords.Type.Dim))
    }

    @Test fun majorScales() {
        fun s(r: Int) = Chords.majorScale(r).joinToString(" ")
        assertEquals("C D E F G A B", s(0))
        assertEquals("G A B C D E F♯", s(7))
        assertEquals("D E F♯ G A B C♯", s(2))
        assertEquals("F G A B♭ C D E", s(5))
        assertEquals("B♭ C D E♭ F G A", s(10))
        assertEquals("E♭ F G A♭ B♭ C D", s(3))
        assertEquals("A B C♯ D E F♯ G♯", s(9))
        assertEquals("B C♯ D♯ E F♯ G♯ A♯", s(11))
        assertEquals("D♭ E♭ F G♭ A♭ B♭ C", s(1))
    }

    @Test fun everyNoteIsInThePitchClassSet() {
        val names = listOf("C", "C♯", "D", "D♯", "E", "F", "F♯", "G", "G♯", "A", "A♯", "B")
        val flats = listOf("C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B")
        fun pc(name: String) = names.indexOf(name).takeIf { it >= 0 } ?: flats.indexOf(name).takeIf { it >= 0 } ?: when (name) {
            "E♯" -> 5; "B♯" -> 0; "C♭" -> 11; "F♭" -> 4; else -> error("name $name")
        }
        for (root in 0..11) for (t in Chords.Type.values()) {
            val notes = Chords.notes(root, t)
            assertEquals(t.steps.size, notes.size)
            assertEquals("$root $t", Chords.pitchClasses(root, t), notes.map { pc(it) }.toSet())
            assertEquals(Chords.rootName(root, t.minorKey), notes.first())
        }
    }

    @Test fun titles() {
        assertEquals("C", Chords.title(0, Chords.Type.Major))
        assertEquals("Cm", Chords.title(0, Chords.Type.Minor))
        assertEquals("E♭maj7", Chords.title(3, Chords.Type.Major7))
        assertEquals("C♯m7", Chords.title(1, Chords.Type.Minor7))
        assertEquals("C major", Chords.fullName(0, Chords.Type.Major))
        assertEquals("F♯ minor", Chords.fullName(6, Chords.Type.Minor))
    }

    @Test fun guitarShapesOnlyForMajorAndMinor() {
        for (r in 0..11) {
            assertNotNull(Chords.shapeFor(r, Chords.Type.Major))
            assertNotNull(Chords.shapeFor(r, Chords.Type.Minor))
            for (t in Chords.Type.values().filter { it != Chords.Type.Major && it != Chords.Type.Minor }) assertNull(Chords.shapeFor(r, t))
        }
    }

    @Test fun everyGuitarShapeSoundsTheRightNotes() {
        for (r in 0..11) for (t in listOf(Chords.Type.Major, Chords.Type.Minor)) {
            val shape = Chords.shapeFor(r, t)!!
            assertEquals(6, shape.frets.size)
            val sounded = Chords.soundedClasses(shape).filterNotNull()
            // The shape has only the notes of the chord, all of them, and the lowest one is the root.
            assertEquals("${Chords.title(r, t)} notes", Chords.pitchClasses(r, t), sounded.toSet())
            assertEquals("${Chords.title(r, t)} bass", r, sounded.first())
            assertTrue("${Chords.title(r, t)} has a gap", shape.frets.dropWhile { it < 0 }.none { it < 0 })
            assertTrue(shape.frets.all { it in -1..9 })
            if (shape.barre > 0) assertTrue(shape.frets.count { it == shape.barre } >= 2)
        }
    }
}
