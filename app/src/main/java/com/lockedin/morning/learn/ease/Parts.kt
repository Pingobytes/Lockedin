package com.lockedin.morning.learn.ease

import com.lockedin.morning.learn.Toon
import kotlin.math.abs
import kotlin.math.hypot

/** The named parts of a picture, and where they are. Places go from 0 to 1. */
internal object Parts {
    data class Part(val name: String, val x: Float, val y: Float)

    /** Where [b] is, seen from [a]. */
    private fun side(a: Part, b: Part): String {
        val dx = b.x - a.x; val dy = b.y - a.y
        val h = if (dx < 0) "left" else "right"; val v = if (dy < 0) "above" else "below"
        return when {
            hypot(dx, dy) < .06f -> "at the same place"
            abs(dx) > 2.2f * abs(dy) -> "to the $h of it"
            abs(dy) > 2.2f * abs(dx) -> "$v it"
            else -> "$v and to the $h of it"
        }
    }

    fun area(p: Part) = (if (p.y < .34f) "top" else if (p.y > .66f) "bottom" else "middle") + " " + (if (p.x < .34f) "left" else if (p.x > .66f) "right" else "centre")

    /** "Middle centre. Lung is above it." The nearest three parts are enough. */
    fun around(p: Part, all: List<Part>): String = area(p).replaceFirstChar(Char::uppercase) + "." +
        all.filter { it !== p }.sortedBy { hypot(it.x - p.x, it.y - p.y) }.take(3).joinToString("") { " ${it.name} is ${side(p, it)}." }

    /** The labels that a drawn lesson shows at the time [t], in reading order. */
    fun of(l: Toon.Lesson, t: Long): List<Part> {
        val out = mutableListOf<Part>()
        Toon.draw(l, t, object : Toon.Pen {
            override fun shape(lines: List<FloatArray>, closed: Boolean, width: Float, top: Int, low: Int, y0: Float, y1: Float, a: Float) {}
            override fun words(t: String, x: Float, y: Float, size: Float, turn: Float, color: Int, a: Float, align: Int) { if (a > .3f && t.isNotBlank()) out += Part(t.trim(), (x / Toon.W).coerceIn(0f, 1f), (y / Toon.H).coerceIn(0f, 1f)) }
        })
        return out.distinctBy { it.name }.sortedWith(compareBy({ (it.y * 6).toInt() }, { it.x }))
    }
}
