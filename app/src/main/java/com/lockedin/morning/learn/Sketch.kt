package com.lockedin.morning.learn

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Simple shapes on the stage of a [Toon] (160 × 140). The app and the picture tool for the PC draw the same thing. */
class Sketch(val p: Toon.Pen) {
    fun lines(vararg xy: Float, w: Float = 1.5f, c: Int = 0xFFFFFF, a: Float = 1f, closed: Boolean = false) = p.shape(listOf(xy), closed, w, c, c, 0f, 0f, a)
    fun fill(vararg xy: Float, c: Int, low: Int = c, a: Float = 1f) { val y = xy.filterIndexed { i, _ -> i % 2 == 1 }; p.shape(listOf(xy), true, 0f, c, low, y.min(), y.max(), a) }
    private fun round(x: Float, y: Float, rx: Float, ry: Float, from: Double = 0.0, to: Double = 2 * PI, n: Int = 30) = FloatArray(n * 2) { i -> (from + (to - from) * (i / 2) / (n - 1)).let { if (i % 2 == 0) x + rx * cos(it).toFloat() else y + ry * sin(it).toFloat() } }
    fun dot(x: Float, y: Float, r: Float, c: Int, low: Int = c, a: Float = 1f, ry: Float = r) = p.shape(listOf(round(x, y, r, ry, n = if (r < 2.5f) 13 else 37)), true, 0f, c, low, y - ry, y + ry, a)
    fun ring(x: Float, y: Float, r: Float, w: Float, c: Int, a: Float = 1f, ry: Float = r) = p.shape(listOf(round(x, y, r, ry)), true, w, c, c, 0f, 0f, a)
    /** A part of a ring. The angles are in degrees: 0 = right, 90 = down. */
    fun arc(x: Float, y: Float, r: Float, from: Float, to: Float, w: Float, c: Int, a: Float = 1f) = p.shape(listOf(round(x, y, r, r, from * PI / 180, to * PI / 180)), false, w, c, c, 0f, 0f, a)
    fun box(x: Float, y: Float, w: Float, h: Float, c: Int, low: Int = c, r: Float = 0f, a: Float = 1f, line: Float = 0f) {
        val k = minOf(r, w / 2, h / 2)
        val pts = if (k <= 0) floatArrayOf(x, y, x + w, y, x + w, y + h, x, y + h)
        else listOf(Triple(x + w - k, y + k, -90.0), Triple(x + w - k, y + h - k, 0.0), Triple(x + k, y + h - k, 90.0), Triple(x + k, y + k, 180.0)).flatMap { (cx, cy, d) -> round(cx, cy, k, k, d * PI / 180, (d + 90) * PI / 180, 7).toList() }.toFloatArray()
        p.shape(listOf(pts), true, line, c, low, y, y + h, a)
    }
    fun arrow(x: Float, y: Float, x2: Float, y2: Float, w: Float, c: Int, a: Float = 1f) {
        val d = hypot(x2 - x, y2 - y); if (d < 0.6f) return
        val ux = (x2 - x) / d; val uy = (y2 - y) / d; val k = minOf(w * 2.6f, d * 0.6f)
        lines(x, y, x2 - ux * k * 0.7f, y2 - uy * k * 0.7f, w = w, c = c, a = a)
        fill(x2, y2, x2 - ux * k - uy * k * 0.6f, y2 - uy * k + ux * k * 0.6f, x2 - ux * k + uy * k * 0.6f, y2 - uy * k - ux * k * 0.6f, c = c, a = a)
    }
    /** [align] -1 = it starts at x, 0 = x is the middle, 1 = it ends at x. */
    fun text(t: String, x: Float, y: Float, size: Float, c: Int = 0xFFFFFF, a: Float = 1f, align: Int = 0) = p.words(t, x, y, size, 0f, c, a, align)
}
