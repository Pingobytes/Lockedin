package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Test

class PicturesRoundTest {
    @Test fun packedRoundComesBack() {
        val r = Pictures.round(4, kotlin.random.Random(1)).answer(false).answer(true).answer(false)
        assertEquals(r, Pictures.unpack(Pictures.pack(r)))
    }

    @Test fun newAndEmptyRoundsComeBack() {
        for (n in listOf(0, 1, 5)) Pictures.round(n).let { assertEquals(it, Pictures.unpack(Pictures.pack(it))) }
    }
}
