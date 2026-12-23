package com.lockedin.morning.tools

import com.lockedin.morning.learn.Abc
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import kotlin.math.sin
import kotlin.random.Random

/** Tests the check of Learn an alphabet with the letters of a real font: pics.sh AbcCheckKt - <font file>
 * The middle line of a letter, with a hand that shakes, must be good. The middle line of another letter must not be good. */
private const val N = Abc.GRID
private fun ink(f: Font, s: String): BooleanArray {
    val z = N * 4; val im = BufferedImage(z, z, BufferedImage.TYPE_BYTE_GRAY); val g = im.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    val r = f.deriveFont(1000f).createGlyphVector(g.fontRenderContext, s).visualBounds
    val size = minOf(0.8, 0.72 * 1000 / maxOf(r.width, r.height, 1.0)); val k = z * size / 1000
    g.color = Color.WHITE; g.font = f.deriveFont((z * size).toFloat()); g.drawString(s, (z / 2.0 - r.centerX * k).toFloat(), (z / 2.0 - r.centerY * k).toFloat())
    return BooleanArray(N * N) { i -> var a = 0; for (y in 0..3) for (x in 0..3) a += im.raster.getSample(i % N * 4 + x, i / N * 4 + y, 0); a > 16 * 110 }
}
/** The middle line of a letter, written by a hand that shakes, leans and has another size. Each point is a very short line. */
private fun hand(l: FloatArray, r: Random, shake: Float, k: Float = 1f, o: Float = 0f, lean: Float = 0f): List<FloatArray> {
    val a = r.nextFloat() * 6; val b = r.nextFloat() * 6; val t = (r.nextFloat() - 0.5f) * 2 * lean; val sx = 1 + (r.nextFloat() - 0.5f) * lean * 2
    return (l.indices step 2).map { i -> val x = l[i]; val y = l[i + 1]
        val u = x * sx + shake * sin(y / 7f + a) + (r.nextFloat() - 0.5f) * shake + (y - 24) * t; val v = y + shake * sin(x / 7f + b) + (r.nextFloat() - 0.5f) * shake; floatArrayOf((u * k + o) / N, (v * k + o) / N) }
}

fun main(args: Array<String>) {
    val fonts = Font.createFonts(File(args[1])); val f = fonts.firstOrNull { it.name.contains("CJK JP") } ?: fonts[0]; println(f.name); val r = Random(1); val times = 6
    for (s in Abc.ALL) {
        val g = s.letters.flatMap { it.forms }.associateWith { Abc.Shape(ink(f, it)) }
        val trace = g.filter { (_, x) -> (1..times).any { !Abc.traced(Abc.check(x, hand(x.line, r, 1.3f))) } }.keys
        val caps = g.filterKeys { k -> s.letters.any { it.sign == k } }
        val no = ArrayList<String>(); val yes = ArrayList<String>()
        for ((c, x) in caps) repeat(times) { val h = hand(x.line, r, 1.2f, 0.7f, 6f, 0.12f); Abc.read(c, caps, h)?.let { no += "$c>${it.ifEmpty { "?" }}" }; for (d in caps.keys) if (d != c && Abc.read(d, caps, h) == null) yes += "$d<$c" }
        val n = caps.size * times
        println("${s.id}: trace not good: ${trace.joinToString("")} | from memory not good: ${no.size} of $n: ${no.distinct().take(30).joinToString(" ")} | another letter counts: ${yes.size} of ${n * (caps.size - 1)}: ${yes.distinct().take(40).joinToString(" ")}")
    }
    listOf("し", "く", "Λ").forEach { c -> val l = Abc.Shape(ink(f, c)).line; println("$c " + (l.indices step 2).map { l[it] / N to l[it + 1] / N }.sortedBy { it.second }.filterIndexed { i, _ -> i % 4 == 0 }.joinToString(" ") { "%.2f,%.2f".format(it.first, it.second) }) }
}
