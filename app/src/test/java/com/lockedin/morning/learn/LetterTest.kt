package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Test

class LetterTest {
    @Test fun cleanTrimsAndClosesGaps() {
        assertEquals("a\n\nb", Letter.clean("  a\n\n\n\n\nb \n "))
        assertEquals("", Letter.clean(" \n "))
    }

    @Test fun limitsLengthAndLines() {
        assertEquals(Letter.MAX, Letter.limit("x".repeat(900)).length)
        assertEquals(10, Letter.limit("a\n".repeat(30)).split("\n").size)
        assertEquals("a\n", Letter.limit("a\n"))
    }
}
