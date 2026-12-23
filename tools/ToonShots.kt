package com.lockedin.morning.tools

import com.lockedin.morning.learn.Toon
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs

/**
 * Draws the explainer lessons on a computer, with no phone: one sheet for each lesson, with the picture at the end of
 * each sentence. For the people who write lessons. It is not in the app and not in the tests.
 *
 *     ToonShots <out folder> <script or folder>… [id=heart,water] [mid]     mid = also the middle of each sentence
 */
private const val K = 3.2f

fun main(a: Array<String>) {
    val out = File(a[0]).apply { mkdirs() }
    val ids = a.firstOrNull { it.startsWith("id=") }?.drop(3)?.split(',')?.toSet()
    val mid = "mid" in a
    val files = a.drop(1).filter { !it.startsWith("id=") && it != "mid" }.map(::File).flatMap { f -> if (f.isDirectory) f.listFiles()!!.sorted() else listOf(f) }
    val face = Font.createFont(Font.TRUETYPE_FONT, File("app/src/main/res/font").listFiles()!!.first { "sans" in it.name || "text" in it.name })
    for (l in files.flatMap { Toon.parse(it.readText()) }) {
        if (ids != null && l.id !in ids) continue
        l.errors.forEach { println("ERROR $it") }
        val at = l.says.flatMap { s -> if (mid) listOf(s.at + s.ms / 2 to "…", s.at + s.ms - 60 to s.text) else listOf(s.at + s.ms - 60 to s.text) }
        val cols = if (at.size <= 6) 3 else 4; val w = (Toon.W * K).toInt(); val h = (Toon.H * K).toInt(); val cell = h + 58
        val rows = (at.size + cols - 1) / cols
        val sheet = BufferedImage(cols * (w + 8), rows * cell, BufferedImage.TYPE_INT_RGB)
        val g = sheet.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = Color(0x101418); g.fillRect(0, 0, sheet.width, sheet.height)
        at.forEachIndexed { i, (t, say) ->
            val x = i % cols * (w + 8); val y = i / cols * cell
            val s = g.create(x, y, w, h) as Graphics2D
            s.paint = GradientPaint(0f, 0f, Color(l.top), 0f, h.toFloat(), Color(l.low)); s.fillRect(0, 0, w, h)
            val pen = Paint(s, face); Toon.draw(l, t, pen)
            if (!mid || i % 2 == 1) pen.check { println("WARN ${l.id}, sentence ${if (mid) i / 2 + 1 else i + 1}: $it") }
            s.dispose()
            g.color = Color.WHITE; g.font = face.deriveFont(15f)
            var line = "${if (mid) i / 2 + 1 else i + 1}. "; var ly = y + h + 18
            for (word in say.split(' ')) { if (g.fontMetrics.stringWidth(line + word) > w - 8) { g.drawString(line, x + 4, ly); ly += 17; line = "" }; line += "$word " }
            g.drawString(line, x + 4, ly)
        }
        g.dispose()
        ImageIO.write(sheet, "png", File(out, "${l.id}.png"))
        println("${l.id}: ${l.says.size} sentences, ${l.ms / 1000} s, ${l.questions.size} questions, ${l.cards.size} cards, ${l.points.size} points")
    }
}

internal class Paint(val g: Graphics2D, val face: Font) : Toon.Pen {
    init { g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON) }
    private val boxes = mutableListOf<Pair<String, java.awt.geom.Rectangle2D.Float>>()
    fun check(say: (String) -> Unit) {
        boxes.forEachIndexed { i, (a, r) ->
            if (r.x < 1 || r.y < 1 || r.x + r.width > Toon.W - 1 || r.y + r.height > Toon.H - 1) say("\"$a\" is partly outside the stage")
            boxes.drop(i + 1).forEach { (b, q) -> if (r.intersects(q)) say("\"$a\" lies on \"$b\"") }
        }
    }
    private fun c(v: Int, a: Float) = Color(v shr 16 and 255, v shr 8 and 255, v and 255, (a * 255).toInt().coerceIn(0, 255))

    override fun shape(lines: List<FloatArray>, closed: Boolean, width: Float, top: Int, low: Int, y0: Float, y1: Float, a: Float) {
        val p = Path2D.Float()
        for (l in lines) { p.moveTo(l[0] * K, l[1] * K); var i = 2; while (i < l.size) { p.lineTo(l[i] * K, l[i + 1] * K); i += 2 }; if (closed) p.closePath() }
        g.paint = if (top == low || y1 - y0 < 0.1f) c(top, a) else GradientPaint(0f, y0 * K, c(top, a), 0f, y1 * K, c(low, a))
        if (width > 0) { g.stroke = BasicStroke(width * K, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); g.draw(p) } else g.fill(p)
    }

    override fun words(t: String, x: Float, y: Float, size: Float, turn: Float, color: Int, a: Float, align: Int) {
        g.font = face.deriveFont(Font.BOLD, size * K); g.color = c(color, a)
        val w = g.fontMetrics.stringWidth(t); val old = g.transform
        if (a > 0.3f && abs(turn % 360) < 20) boxes += t to java.awt.geom.Rectangle2D.Float(x + when (align) { -1 -> 0f; 1 -> -w / K; else -> -w / 2f / K }, y - size * 0.38f, w / K, size * 0.76f)
        g.translate((x * K).toDouble(), (y * K).toDouble()); g.rotate(Math.toRadians(turn.toDouble()))
        g.drawString(t, when (align) { -1 -> 0f; 1 -> -w.toFloat(); else -> -w / 2f }, size * K * 0.35f)
        g.transform = old
    }
}

/** One picture for each word of [names], four in a row. [draw] draws it on the stage of a lesson. */
internal fun sheet(out: File, names: List<String>, ground: (String) -> Pair<Int, Int> = { com.lockedin.morning.learn.LabDraw.ground(it.substringBefore('=').substringBefore('@')) }, draw: (String, Toon.Pen) -> Unit) {
    val face = Font.createFont(Font.TRUETYPE_FONT, File("app/src/main/res/font").listFiles()!!.first { "sans" in it.name || "text" in it.name })
    val w = (Toon.W * K).toInt(); val h = (Toon.H * K).toInt(); val cols = minOf(4, names.size)
    val img = BufferedImage(cols * (w + 8), (names.size + cols - 1) / cols * (h + 8), BufferedImage.TYPE_INT_RGB); val g = img.createGraphics()
    names.forEachIndexed { i, n ->
        val s = g.create(i % cols * (w + 8), i / cols * (h + 8), w, h) as Graphics2D; val (top, low) = ground(n)
        s.paint = GradientPaint(0f, 0f, Color(top), 0f, h.toFloat(), Color(low)); s.fillRect(0, 0, w, h)
        val pen = Paint(s, face); draw(n, pen); pen.check { println("WARN $n: $it") }; s.dispose()
    }
    g.dispose(); ImageIO.write(img, "png", out)
}
