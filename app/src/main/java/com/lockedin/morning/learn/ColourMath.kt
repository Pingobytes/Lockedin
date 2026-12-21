package com.lockedin.morning.learn

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/** Colour maths for the Colour converter and the Colour palettes tools. A colour is one Int: 0xRRGGBB. */
object ColourMath {
    /** Hue 0 to 360, saturation 0 to 1, lightness 0 to 1. */
    data class Hsl(val h: Double, val s: Double, val l: Double)

    fun pack(r: Int, g: Int, b: Int): Int = (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    fun red(c: Int) = (c shr 16) and 255
    fun green(c: Int) = (c shr 8) and 255
    fun blue(c: Int) = c and 255

    fun hex(c: Int): String = "#%06X".format(c and 0xFFFFFF)

    /** "#E63946", "e63946", "#fa0" or "FA0" give a colour. Anything else gives null. */
    fun parseHex(text: String): Int? {
        val t = text.trim().removePrefix("#")
        if (t.isEmpty() || !t.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return when (t.length) {
            6 -> t.toInt(16)
            3 -> pack(t[0].digitToInt(16) * 17, t[1].digitToInt(16) * 17, t[2].digitToInt(16) * 17)
            else -> null
        }
    }

    fun toHsl(c: Int): Hsl {
        val r = red(c) / 255.0
        val g = green(c) / 255.0
        val b = blue(c) / 255.0
        val hi = max(r, max(g, b))
        val lo = min(r, min(g, b))
        val l = (hi + lo) / 2
        val d = hi - lo
        if (d == 0.0) return Hsl(0.0, 0.0, l)
        val s = d / (1 - abs(2 * l - 1))
        val h = when (hi) {
            r -> ((g - b) / d).mod(6.0)
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        } * 60
        return Hsl(h.mod(360.0), s.coerceIn(0.0, 1.0), l)
    }

    fun fromHsl(h: Double, s: Double, l: Double): Int {
        val hh = h.mod(360.0)
        val ss = s.coerceIn(0.0, 1.0)
        val ll = l.coerceIn(0.0, 1.0)
        val c = (1 - abs(2 * ll - 1)) * ss
        val x = c * (1 - abs((hh / 60).mod(2.0) - 1))
        val m = ll - c / 2
        val (r, g, b) = when ((hh / 60).toInt()) {
            0 -> Triple(c, x, 0.0)
            1 -> Triple(x, c, 0.0)
            2 -> Triple(0.0, c, x)
            3 -> Triple(0.0, x, c)
            4 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        fun ch(v: Double) = Math.round((v + m) * 255).toInt()
        return pack(ch(r), ch(g), ch(b))
    }

    /** "rgb(230, 57, 70)" */
    fun rgbText(c: Int) = "rgb(${red(c)}, ${green(c)}, ${blue(c)})"

    /** "hsl(355, 78%, 56%)" */
    fun hslText(c: Int): String {
        val x = toHsl(c)
        return "hsl(${Math.round(x.h) % 360}, ${Math.round(x.s * 100)}%, ${Math.round(x.l * 100)}%)"
    }

    /** WCAG relative luminance, 0 (black) to 1 (white). */
    fun luminance(c: Int): Double {
        fun lin(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(red(c)) + 0.7152 * lin(green(c)) + 0.0722 * lin(blue(c))
    }

    /** WCAG contrast ratio, 1 to 21. */
    fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    const val AA_TEXT = 4.5
    const val AA_LARGE = 3.0
    const val AAA_TEXT = 7.0

    /** "Pass" or "Fail" for normal text at level AA. */
    fun passText(ratio: Double) = if (ratio >= AA_TEXT) "Pass" else "Fail"

    /** Black or white: the one with more contrast on [c]. */
    fun bestText(c: Int): Int = if (contrast(c, 0x000000) >= contrast(c, 0xFFFFFF)) 0x000000 else 0xFFFFFF
}

/** Five-colour palettes. */
object Palettes {
    const val SIZE = 5

    enum class Harmony(val label: String) { Random("Random"), Complementary("Complementary"), Analogous("Analogous"), Triad("Triad") }

    // For each harmony: the hue shift, and the lightness shift, of each of the five colours. The first colour is the base.
    private val HUES = mapOf(
        Harmony.Complementary to doubleArrayOf(0.0, 0.0, 180.0, 180.0, 180.0),
        Harmony.Analogous to doubleArrayOf(0.0, -30.0, 30.0, -60.0, 60.0),
        Harmony.Triad to doubleArrayOf(0.0, 120.0, 240.0, 0.0, 120.0),
    )
    private val LIGHT = mapOf(
        Harmony.Complementary to doubleArrayOf(0.0, 0.2, 0.0, -0.15, 0.22),
        Harmony.Analogous to doubleArrayOf(0.0, 0.0, 0.0, 0.1, -0.1),
        Harmony.Triad to doubleArrayOf(0.0, 0.0, 0.0, 0.2, 0.2),
    )
    const val JITTER_HUE = 8.0

    /** Five colours of [harmony] from [base]. The first one is [base]. The others move a little each time ([rnd]). */
    fun from(base: Int, harmony: Harmony, rnd: Random): List<Int> {
        if (harmony == Harmony.Random) return random(rnd)
        val b = ColourMath.toHsl(base)
        val hues = HUES.getValue(harmony)
        val lights = LIGHT.getValue(harmony)
        return List(SIZE) { i ->
            if (i == 0) base else ColourMath.fromHsl(
                b.h + hues[i] + (rnd.nextDouble() * 2 - 1) * JITTER_HUE,
                (b.s + (rnd.nextDouble() * 2 - 1) * 0.08).coerceIn(0.25, 1.0),
                (b.l + lights[i] + (rnd.nextDouble() * 2 - 1) * 0.05).coerceIn(0.12, 0.92),
            )
        }
    }

    /** Five random colours that look good together: they share one range of saturation. */
    fun random(rnd: Random): List<Int> {
        val h0 = rnd.nextDouble() * 360
        val s = 0.45 + rnd.nextDouble() * 0.4
        return List(SIZE) { i ->
            ColourMath.fromHsl(h0 + i * (25 + rnd.nextDouble() * 45) + rnd.nextDouble() * 20, s + (rnd.nextDouble() - 0.5) * 0.2, 0.3 + rnd.nextDouble() * 0.5)
        }
    }

    /** A new palette. Colours in [locked] (by place) stay as they are in [current]. */
    fun again(current: List<Int>, locked: Set<Int>, harmony: Harmony, base: Int?, rnd: Random): List<Int> {
        val fresh = from(base ?: ColourMath.fromHsl(rnd.nextDouble() * 360, 0.55 + rnd.nextDouble() * 0.35, 0.4 + rnd.nextDouble() * 0.2), harmony, rnd)
        return List(SIZE) { i -> if (i in locked && i < current.size) current[i] else fresh[i] }
    }
}
