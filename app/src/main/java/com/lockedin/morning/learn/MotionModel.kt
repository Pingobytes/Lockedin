package com.lockedin.morning.learn

import kotlin.math.*

internal object MotionModel {
    const val IMPACT = 120
    const val END = 216

    data class State(val x: Double, val y: Double, val vx: Double, val vy: Double)

    // Positions in metres. A travels at 2 m/s toward B (1 kg); the centres meet at a distance of
    // 0.4 m.
    fun collision(frame: Int, mass: Double): State {
        require(mass in 0.25..4.0)
        val t = (frame.coerceIn(0, END) - IMPACT) / 60.0
        val va = if (t < 0) 2.0 else 2 * (mass - 1) / (mass + 1)
        val vb = if (t < 0) 0.0 else 4 * mass / (mass + 1)
        return State(4.0 + t * va, 4.4 + t * vb, va, vb)
    }

    data class Point(val x: Float, val y: Float) {
        init {
            require(x in 0f..1f && y in 0f..1f)
        }

        fun distance(p: Point) = hypot(x - p.x, y - p.y)
    }

    fun at(points: List<Point>, fraction: Float): Point {
        require(points.isNotEmpty())
        val t = fraction.coerceIn(0f, 1f) * (points.size - 1)
        val i = t.toInt().coerceAtMost(points.lastIndex)
        val a = points[i]
        val b = points.getOrElse(i + 1) { a }
        val z = t - i
        return Point((1 - z) * a.x + z * b.x, (1 - z) * a.y + z * b.y)
    }

    fun spread(points: List<Point>): Float {
        if (points.size < 2) return 0f
        val centre =
            Point(points.map { it.x }.average().toFloat(), points.map { it.y }.average().toFloat())
        return sqrt(points.map { it.distance(centre).toDouble().pow(2) }.average()).toFloat()
    }

    fun encode(points: List<Point>) = points.joinToString(";") { "${it.x},${it.y}" }

    @kotlinx.serialization.Serializable data class Trial(val name: String, val day: String, val points: String = "")
    val trials = com.lockedin.morning.learn.kit.Shelf("motion.trials", kotlinx.serialization.builtins.ListSerializer(Trial.serializer())) { emptyList() }

    fun decode(s: String) =
        s.split(';').take(512).mapNotNull { pair ->
            runCatching {
                    Point(pair.substringBefore(',').toFloat(), pair.substringAfter(',').toFloat())
                }
                .getOrNull()
        }
}
