package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class ColourTest {
    @Test fun hexParsing() {
        assertEquals(0xE63946, ColourMath.parseHex("#E63946"))
        assertEquals(0xE63946, ColourMath.parseHex("e63946"))
        assertEquals(0xFFAA00, ColourMath.parseHex("#fa0"))
        assertEquals(0x000000, ColourMath.parseHex(" 000 "))
        assertNull(ColourMath.parseHex(""))
        assertNull(ColourMath.parseHex("#12"))
        assertNull(ColourMath.parseHex("#12345"))
        assertNull(ColourMath.parseHex("#GGGGGG"))
        assertEquals("#E63946", ColourMath.hex(0xE63946))
        assertEquals("#00000A", ColourMath.hex(10))
    }

    @Test fun rgbToHslKnownColours() {
        fun check(c: Int, h: Double, s: Double, l: Double) {
            val x = ColourMath.toHsl(c)
            assertEquals(h, x.h, 0.6); assertEquals(s, x.s, 0.01); assertEquals(l, x.l, 0.01)
        }
        check(0xFF0000, 0.0, 1.0, 0.5)
        check(0x00FF00, 120.0, 1.0, 0.5)
        check(0x0000FF, 240.0, 1.0, 0.5)
        check(0xFFFF00, 60.0, 1.0, 0.5)
        check(0x00FFFF, 180.0, 1.0, 0.5)
        check(0xFF00FF, 300.0, 1.0, 0.5)
        check(0xFFFFFF, 0.0, 0.0, 1.0)
        check(0x000000, 0.0, 0.0, 0.0)
        check(0x808080, 0.0, 0.0, 0.5)
        check(0x800000, 0.0, 1.0, 0.25)
    }

    @Test fun hslToRgbKnownColours() {
        assertEquals(0xFF0000, ColourMath.fromHsl(0.0, 1.0, 0.5))
        assertEquals(0x00FF00, ColourMath.fromHsl(120.0, 1.0, 0.5))
        assertEquals(0x0000FF, ColourMath.fromHsl(240.0, 1.0, 0.5))
        assertEquals(0xFFFFFF, ColourMath.fromHsl(200.0, 0.5, 1.0))
        assertEquals(0x000000, ColourMath.fromHsl(200.0, 0.5, 0.0))
        assertEquals(0x808080, ColourMath.fromHsl(0.0, 0.0, 0.5))
        assertEquals(0xFF0000, ColourMath.fromHsl(360.0, 1.0, 0.5))
        assertEquals(0x00FFFF, ColourMath.fromHsl(-180.0, 1.0, 0.5))
    }

    @Test fun roundTripKeepsEveryColourWithinOne() {
        val steps = (0..255 step 15) + 255
        for (r in steps) for (g in steps) for (b in steps) {
            val c = ColourMath.pack(r, g, b)
            val x = ColourMath.toHsl(c)
            val back = ColourMath.fromHsl(x.h, x.s, x.l)
            assertEquals("r of $c", r.toDouble(), ColourMath.red(back).toDouble(), 1.0)
            assertEquals("g of $c", g.toDouble(), ColourMath.green(back).toDouble(), 1.0)
            assertEquals("b of $c", b.toDouble(), ColourMath.blue(back).toDouble(), 1.0)
        }
    }

    @Test fun textForms() {
        assertEquals("rgb(230, 57, 70)", ColourMath.rgbText(0xE63946))
        assertEquals("hsl(0, 100%, 50%)", ColourMath.hslText(0xFF0000))
        assertEquals("hsl(0, 0%, 100%)", ColourMath.hslText(0xFFFFFF))
    }

    @Test fun contrastRatios() {
        assertEquals(21.0, ColourMath.contrast(0x000000, 0xFFFFFF), 0.001)
        assertEquals(21.0, ColourMath.contrast(0xFFFFFF, 0x000000), 0.001)
        assertEquals(1.0, ColourMath.contrast(0x336699, 0x336699), 0.001)
        // Two well-known values: #767676 is the lightest grey that passes AA on white, #777777 is not.
        assertTrue(ColourMath.contrast(0x767676, 0xFFFFFF) >= 4.5)
        assertTrue(ColourMath.contrast(0x777777, 0xFFFFFF) < 4.5)
        assertEquals(4.54, ColourMath.contrast(0x767676, 0xFFFFFF), 0.01)
        assertEquals("Pass", ColourMath.passText(4.5))
        assertEquals("Fail", ColourMath.passText(4.49))
        assertEquals(0x000000, ColourMath.bestText(0xFFFF00))
        assertEquals(0xFFFFFF, ColourMath.bestText(0x000080))
    }

    @Test fun packClamps() {
        assertEquals(0xFF0000, ColourMath.pack(300, -5, 0))
        assertEquals(255, ColourMath.red(0xFF0000))
        assertEquals(1, ColourMath.blue(0x000001))
    }

    private fun hueGap(a: Double, b: Double): Double { val d = abs(a - b) % 360; return if (d > 180) 360 - d else d }

    @Test fun harmoniesHaveFiveColoursAndKeepTheBase() {
        val base = 0xE63946
        for (h in Palettes.Harmony.values()) {
            val p = Palettes.from(base, h, Random(5))
            assertEquals(5, p.size)
            if (h != Palettes.Harmony.Random) assertEquals(base, p[0])
        }
        repeat(50) { assertEquals(5, Palettes.random(Random(it)).size) }
    }

    @Test fun complementaryHasTheOppositeHue() {
        val base = 0xE63946
        val h0 = ColourMath.toHsl(base).h
        repeat(30) {
            val p = Palettes.from(base, Palettes.Harmony.Complementary, Random(it))
            for (i in 2..4) assertTrue(hueGap(ColourMath.toHsl(p[i]).h, h0 + 180) <= 14)
            for (i in 1..1) assertTrue(hueGap(ColourMath.toHsl(p[i]).h, h0) <= 14)
        }
    }

    @Test fun analogousStaysNear() {
        val base = 0x3A86FF
        val h0 = ColourMath.toHsl(base).h
        repeat(30) {
            val p = Palettes.from(base, Palettes.Harmony.Analogous, Random(it))
            for (c in p) assertTrue(hueGap(ColourMath.toHsl(c).h, h0) <= 75)
        }
    }

    @Test fun triadSpreadsThree() {
        val base = 0xE63946
        val h0 = ColourMath.toHsl(base).h
        repeat(30) {
            val p = Palettes.from(base, Palettes.Harmony.Triad, Random(it))
            assertTrue(hueGap(ColourMath.toHsl(p[1]).h, h0 + 120) <= 14)
            assertTrue(hueGap(ColourMath.toHsl(p[2]).h, h0 + 240) <= 14)
        }
    }

    @Test fun lockedColoursStay() {
        val current = Palettes.random(Random(1))
        val next = Palettes.again(current, setOf(1, 3), Palettes.Harmony.Random, null, Random(2))
        assertEquals(current[1], next[1]); assertEquals(current[3], next[3])
        assertEquals(5, next.size)
        val free = Palettes.again(current, emptySet(), Palettes.Harmony.Random, null, Random(3))
        assertNotEquals(current, free)
        // With a base colour, the colours that are not locked still change.
        val a = Palettes.again(current, setOf(0), Palettes.Harmony.Triad, 0x336699, Random(4))
        val b = Palettes.again(a, setOf(0), Palettes.Harmony.Triad, 0x336699, Random(5))
        assertNotEquals(a, b)
    }
}
