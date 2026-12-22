package com.lockedin.morning.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PcLineTest {
    private val key = "bb6ad2f62a792b915318ba90a7e576e907f85aac07834094d3b70e67b1289615"

    // The same numbers are in pc/test_pc.py.
    @Test fun sameAsThePc() {
        assertEquals(key, PcLine.key("abcde-fghjk"))
        assertEquals("""2bded3c9dc2379614bf00504c0ace4af869b2452cff36b9d4d6f75e7327195ea {"n":5,"on":true}""", PcLine.seal(key, """{"n":5,"on":true}"""))
        assertTrue(PcLine.unseal(key, """46266e6dbd39717f2b2166b26d8d1b16e72a008a4468508b385461cfbf358401 {"n":5,"ok":true}""")!!.getBoolean("ok"))
    }

    @Test fun wrongAnswersAreNothing() {
        assertNull(PcLine.unseal(key, """2bded3c9dc2379614bf00504c0ace4af869b2452cff36b9d4d6f75e7327195ea {"n":5,"on":true}"""))  // a question is not an answer
        assertNull(PcLine.unseal(key, """46266e6dbd39717f2b2166b26d8d1b16e72a008a4468508b385461cfbf358401 {"n":5,"ok":true}""".replace("true", "false")))
        assertNull(PcLine.unseal(key, ""))
        assertNull(PcLine.unseal(PcLine.key("ZZZZZZZZZZ"), """46266e6dbd39717f2b2166b26d8d1b16e72a008a4468508b385461cfbf358401 {"n":5,"ok":true}"""))
    }

    // The same lines are in pc/test_pc.py.
    @Test fun hiddenLines() {
        val nonce = ByteArray(16) { it.toByte() }
        assertEquals("2 AAECAwQFBgcICQoLDA0OD7cvohdO2QTp89M4kicWVqktu6IFEyFRcPpCW2UpZ5QXGFkwhmKH5XFIsmK3zZpIUy6VUBA+WxOahXA=",
            PcLine.hide(key, "{\"n\":5,\"t\":\"Größe \uD83C\uDF0D\"}", nonce = nonce))
        val back = "2 AAECAwQFBgcICQoLDA0ODxq4o706v66R88H42QqHvBFJTDN6NBs0zagLlDio99i0dV/g2pqO0MqvtXz1Bpm8oeG2Vu05L1w7Tdc="
        assertEquals("ä", PcLine.show(key, back)!!.getString("t"))
        assertNull(PcLine.show(key, back, back = false))  // an answer is not a question
        assertNull(PcLine.show(PcLine.key("ZZZZZZZZZZ"), back))
        assertNull(PcLine.show(key, back.replace("ODxq4", "ODxq5")))
        for (bad in listOf("", "2 ", "2 AAAA", "2 ???")) assertNull(PcLine.show(key, bad))
        val long = "{\"t\":\"${"x".repeat(20_000)}\"}"
        assertEquals(20_000, PcLine.show(key, PcLine.hide(key, long), back = false)!!.getString("t").length)
        assertFalse(PcLine.hide(key, long) == PcLine.hide(key, long))
    }

    @Test fun codes() {
        assertEquals("ABCDEFGHJK", PcLine.clean(" abcde fghjk\n"))
        assertTrue(PcLine.whole("ABCDE-FGHJK"))
        assertFalse(PcLine.whole("ABCDE-FGHJ"))
        // O, I, L, 0 and 1 are not in a code: they look too much alike.
        assertFalse(PcLine.whole("OIL01-FGHJK"))
    }

    @Test fun whatIsOn() {
        val s = PcLine.Now(study = true, rest = false, studyLeft = 600, subject = "\uD83D\uDCDA Biology", focus = false, focusLeft = 0, task = "")
        assertEquals("Biology" to 600, PcLine.on(s, true))
        assertNull(PcLine.on(s.copy(rest = true), true))  // the PC is open in your break
        val f = PcLine.Now(false, false, 0, "", true, 1200, "")
        assertEquals("Focus" to 1200, PcLine.on(f, true))
        assertNull(PcLine.on(f, false))
        assertNull(PcLine.on(s.copy(study = false), true))
    }

    @Test fun words() {
        assertEquals("chess.com", PcLine.word(" https://www.Chess.com/play "))
        assertEquals("youtube", PcLine.word("YouTube"))
        assertEquals("steam", PcLine.word("steam"))
        assertEquals("", PcLine.word("  "))
    }
}
