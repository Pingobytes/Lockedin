package com.lockedin.morning.learn

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrTest {
    private fun ints(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun knownErrorCorrection() {
        // "HELLO WORLD" at 1-M, the well known worked example.
        val data = ints(32, 91, 11, 120, 209, 114, 220, 77, 67, 64, 236, 17, 236, 17, 236, 17)
        assertArrayEquals(ints(196, 35, 39, 119, 235, 215, 231, 226, 93, 23), Qr.ecc(data, 10))
    }

    @Test fun knownDataWords() {
        val want = ints(0x40, 0x26, 0x86, 0x90, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11, 0xEC, 0x11)
        assertArrayEquals(want, Qr.data("hi".toByteArray(), 1, Qr.Level.M))
    }

    @Test fun knownFormatAndVersionBits() {
        assertEquals(0x5412, Qr.formatBits(Qr.Level.M, 0))
        assertEquals(0x40CE, Qr.formatBits(Qr.Level.M, 5))
        assertEquals(0x77C4, Qr.formatBits(Qr.Level.L, 0))
        assertEquals(0x662F, Qr.formatBits(Qr.Level.L, 4))
        assertEquals(0x07C94, Qr.versionBits(7))
        assertEquals(0x085BC, Qr.versionBits(8))
    }

    @Test fun remainderOfACorrectBlockIsZero() {
        for (degree in listOf(10, 18, 26, 30)) {
            val data = ByteArray(100) { (it * 37 + degree).toByte() }
            assertArrayEquals(ByteArray(degree), Qr.ecc(data + Qr.ecc(data, degree), degree))
        }
    }

    @Test fun sizesPerVersion() {
        assertEquals(26, Qr.totalWords(1))
        assertEquals(196, Qr.totalWords(7))
        assertEquals(1588, Qr.totalWords(25))
        assertEquals(14, Qr.capacity(1, Qr.Level.M))
        assertEquals(17, Qr.capacity(1, Qr.Level.L))
        assertEquals(213, Qr.capacity(10, Qr.Level.M))
        assertEquals(997, Qr.capacity(25, Qr.Level.M))
        assertEquals(1273, Qr.capacity(25, Qr.Level.L))
        assertEquals(21, Qr.encode("a".repeat(14))!!.size)
        assertEquals(2, Qr.encode("a".repeat(15))!!.version)
        assertEquals(Qr.Level.L, Qr.encode("a".repeat(998))!!.level)
        assertNull(Qr.encode("a".repeat(1274)))
    }

    @Test fun alignmentPlaces() {
        assertArrayEquals(intArrayOf(), Qr.alignments(1))
        assertArrayEquals(intArrayOf(6, 18), Qr.alignments(2))
        assertArrayEquals(intArrayOf(6, 22, 38), Qr.alignments(7))
        assertArrayEquals(intArrayOf(6, 26, 46, 66), Qr.alignments(14))
        assertArrayEquals(intArrayOf(6, 32, 58, 84, 110), Qr.alignments(25))
    }

    @Test fun functionPatterns() {
        val c = Qr.encode("x".repeat(100))!!
        val n = c.size
        for ((x, y) in listOf(0 to 0, n - 7 to 0, 0 to n - 7)) for (dy in 0..6) for (dx in 0..6) {
            val ring = maxOf(Math.abs(dx - 3), Math.abs(dy - 3))
            assertEquals("finder $dx $dy", ring != 2, c[x + dx, y + dy])
        }
        for (i in 8 until n - 8) { assertEquals(i % 2 == 0, c[i, 6]); assertEquals(i % 2 == 0, c[6, i]) }
        assertTrue(c[8, n - 8])
        // The free modules are exactly the code words and the few spare bits.
        for (v in 1..Qr.MAX_VERSION) assertTrue("version $v", Qr.Frame(v).path().size - Qr.totalWords(v) * 8 in 0..7)
    }

    /** Reads a code back the way a scanner does, without error correction. */
    private fun decode(c: Qr.Code): String {
        val n = c.size
        var format = 0
        fun bit(i: Int, x: Int, y: Int) { if (c[x, y]) format = format or (1 shl i) }
        for (i in 0..5) bit(i, 8, i)
        bit(6, 8, 7); bit(7, 8, 8); bit(8, 7, 8)
        for (i in 9..14) bit(i, 14 - i, 8)
        assertEquals(Qr.formatBits(c.level, c.mask), format)

        val used = Qr.Frame(c.version).used
        val bits = ArrayList<Int>()
        var right = n - 1
        var up = true
        while (right > 0) {
            if (right == 6) right--
            for (v in 0 until n) {
                val y = if (up) n - 1 - v else v
                for (x in intArrayOf(right, right - 1)) if (!used[y * n + x]) bits.add(if (c[x, y] != Qr.masked(c.mask, x, y)) 1 else 0)
            }
            up = !up
            right -= 2
        }
        val words = IntArray(Qr.totalWords(c.version)) { w -> (0 until 8).fold(0) { a, i -> a * 2 + bits[w * 8 + i] } }

        val blocks = Qr.blocks(c.version, c.level)
        val total = Qr.dataWords(c.version, c.level)
        val sizes = IntArray(blocks) { total / blocks + if (it >= blocks - total % blocks) 1 else 0 }
        val parts = List(blocks) { ArrayList<Int>() }
        var at = 0
        for (i in 0..total / blocks) for (b in 0 until blocks) if (i < sizes[b]) parts[b].add(words[at++])
        val eccSize = Qr.eccPerBlock(c.version, c.level)
        val checks = List(blocks) { ArrayList<Int>() }
        for (i in 0 until eccSize) for (b in 0 until blocks) checks[b].add(words[at++])
        for (b in 0 until blocks) {
            val data = ByteArray(sizes[b]) { parts[b][it].toByte() }
            assertArrayEquals(ByteArray(eccSize) { checks[b][it].toByte() }, Qr.ecc(data, eccSize))
        }

        val data = parts.flatten()
        val stream = data.joinToString("") { it.toString(2).padStart(8, '0') }
        assertEquals("0100", stream.take(4))
        val count = if (c.version < 10) 8 else 16
        val length = stream.substring(4, 4 + count).toInt(2)
        return String(ByteArray(length) { stream.substring(4 + count + it * 8, 12 + count + it * 8).toInt(2).toByte() }, Charsets.UTF_8)
    }

    @Test fun roundTrip() {
        for (v in listOf(1, 2, 7, 10, 14, 25)) for (level in Qr.Level.values()) {
            val text = String(CharArray(Qr.capacity(v, level)) { 'A' + (it * 7 % 57) })
            val code = Qr.build(text.toByteArray(), v, level)
            assertEquals("version $v $level", text, decode(code))
        }
        val words = "Zoë ☕ café, 東京"
        assertEquals(words, decode(Qr.encode(words)!!))
    }

    @Test fun wifiEscaping() {
        val s = Qr.wifi("""My;Net,"a":\""", """p;a\ss""", wpa = true, hidden = true)
        assertEquals("""WIFI:T:WPA;S:My\;Net\,\"a\"\:\\;P:p\;a\\ss;H:true;;""", s)
        assertEquals(Qr.Read.Wifi("""My;Net,"a":\""", """p;a\ss""", "WPA", true), Qr.read(s))
        assertEquals("WIFI:T:nopass;S:Cafe;;", Qr.wifi("Cafe", "ignored", wpa = false, hidden = false))
    }

    @Test fun kindsOfText() {
        assertEquals(Qr.Read.Link("https://example.com/a?b=1"), Qr.read(" https://example.com/a?b=1\n"))
        assertTrue(Qr.read("javascript:alert(1)") is Qr.Read.Plain)
        assertTrue(Qr.read("https://a.example and more") is Qr.Read.Plain)
        assertTrue(Qr.read("WIFI:;;") is Qr.Read.Plain)
        assertTrue(Qr.read("LockedIn cards: Empty") is Qr.Read.Plain)
        val card = Qr.contact("Ann, B", "0400 000 000", "")
        assertTrue(card.contains("FN:Ann\\, B\nTEL:0400 000 000\nEND:VCARD"))
    }

    @Test fun deckSplitAndJoin() {
        val cards = List(60) { Qr.Card("Question $it\twith a tab é", "Answer $it\nsecond line " + "é".repeat(20)) }
        val texts = Qr.pack("Biology", cards)
        assertTrue(texts.size > 1)
        texts.forEach { assertTrue(it.toByteArray().size <= Qr.PART_BYTES); assertNotNull(Qr.encode(it)) }
        assertTrue(texts[0].startsWith("LockedIn cards: Biology (part 1 of ${texts.size})\n"))
        // Any order, and the same part two times.
        val all = Qr.join(texts.reversed() + texts[0])!!
        assertEquals("Biology", all.title)
        assertTrue(all.missing.isEmpty())
        assertEquals(60, all.cards.size)
        assertEquals("Question 59 with a tab é", all.cards.last().question)
        assertEquals((2..texts.size).toList(), Qr.join(listOf(texts[0]))!!.missing)

        val one = Qr.pack("Small", listOf(Qr.Card("q", "a")))
        assertEquals(listOf("LockedIn cards: Small\nq\ta"), one)
        // A very long card is cut so that it fits one code.
        val long = Qr.pack("t".repeat(300), listOf(Qr.Card("q".repeat(2000), "😀".repeat(2000))))
        assertEquals(1, long.size)
        assertTrue(long[0].toByteArray().size <= Qr.PART_BYTES)
        assertTrue(Qr.pack("None", listOf(Qr.Card("", "a"))).isEmpty())
        assertNull(Qr.join(listOf("hello")))
    }
}
