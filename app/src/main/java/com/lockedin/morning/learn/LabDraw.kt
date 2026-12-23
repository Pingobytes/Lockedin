package com.lockedin.morning.learn

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The pictures of the science lab, on the stage of a [Toon]: 160 × 140. [t] is the time in seconds. */
object LabDraw {
    private const val GOLD = 0xFFD27A; private const val PALE = 0xDCE7F7; private const val ROSE = 0xFF8F9E; private const val MINT = 0x7BE0B8; private const val SKY = 0x86C8FF
    /** The colours behind an experiment: the top and the bottom. */
    fun ground(id: String): Pair<Int, Int> = when (id) {
        "pendulum" -> 0x4A2E5E to 0x1E1230; "fall" -> 0x1C3B66 to 0x0C1B33; "throw" -> 0x2F6F8F to 0x133A50; "circuit" -> 0x24304C to 0x0F1626
        "wave" -> 0x3E4E8C to 0x151E45; "lens" -> 0x3A3126 to 0x17120C; "gas" -> 0x5A2B2B to 0x210F14; else -> 0x1E5A57 to 0x0A2A2C
    }
    /** The ground of a place: the colour of its soil and of its sky. */
    private fun soil(place: Float) = when (place.toInt()) { 0 -> 0xC9CCD6 to 0x8B8F9E; 1 -> 0xD98358 to 0x9A4B2D; 2 -> 0x6FBF73 to 0x2F7D4B; else -> 0xE0B58A to 0xA8764E }

    fun draw(e: Lab.Exp, v: FloatArray, t: Float, pen: Toon.Pen) = Sketch(pen).run {
        when (e.id) {
            "pendulum" -> pendulum(v, t); "fall" -> fall(v, t); "throw" -> ball(v, t); "circuit" -> circuit(v, t)
            "wave" -> wave(v, t); "lens" -> lens(v, t); "gas" -> gas(v, t); else -> float(v, t)
        }
    }

    private fun Sketch.pendulum(v: FloatArray, t: Float) {
        val top = v[2]; val time = Lab.swing(v).toFloat(); val len = 22 + v[0] / 3f * 74; val r = 5.5f + 5.5f * (v[1] / 10f)
        // The wood that holds the string, and a scale behind it.
        box(26f, 10f, 108f, 7f, 0xB98254, 0x7C4E2E, r = 2.5f); dot(80f, 17f, 2.6f, GOLD)
        for (d in -30..30 step 5) { val a = d * PI.toFloat() / 180; val q = if (d % 15 == 0) 4f else 2f; lines(80 + sin(a) * (len + r + 5), 17 + cos(a) * (len + r + 5), 80 + sin(a) * (len + r + 5 + q), 17 + cos(a) * (len + r + 5 + q), w = 0.7f, c = PALE, a = if (abs(d) <= top) 0.85f else 0.3f) }
        if (v[3] != 2f) stars()
        // Where it was a moment ago.
        for (i in 5 downTo 0) {
            val g = top * cos(2 * PI * (t - i * 0.045f) / time).toFloat() * PI.toFloat() / 180; val x = 80 + sin(g) * len; val y = 17 + cos(g) * len
            if (i > 0) dot(x, y, r, ROSE, a = 0.07f)
            else { lines(80f, 17f, x, y, w = 0.9f, c = PALE); dot(x, y, r, 0xFFA3AE, 0xC23B5B); dot(x - r * 0.35f, y - r * 0.35f, r * 0.22f, 0xFFFFFF, a = 0.7f) }
        }
        lines(80f, 17f, 80f, 17 + len + r + 3, w = 0.5f, c = PALE, a = 0.25f)
        text(Lab.PLACES[v[3].toInt()], 14f, 131f, 7f, PALE, align = -1)
        text("${Lab.num(time.toDouble(), 1)} s", 146f, 131f, 9f, GOLD, align = 1)
    }

    /** The time in one round of a thing that lands after [long] seconds, and then waits a little. */
    private fun round(t: Float, long: Double, rest: Float = 1.3f) = (t % (long.toFloat() + rest)).coerceAtMost(long.toFloat())

    private fun Sketch.fall(v: FloatArray, t: Float) {
        val (a, b) = soil(v[1]); val th = Lab.fall(v, false); val tf = Lab.fall(v, true)
        val now = round(t, minOf(tf, th + 5)).toDouble()
        if (v[1] != 2f) night() else { cloud(118f, 26f, 1f, 0.22f); cloud(46f, 44f, 0.7f, 0.15f) }
        if (v[2] > 0.5f) for (i in 0..6) { val y = 118 - (t * 9 + i * 17) % 112; lines(14f + i * 22, y, 14f + i * 22, y - 7, w = 0.7f, c = SKY, a = 0.35f) }
        fill(0f, 122f, 40f, 119.5f, 90f, 121.5f, 160f, 119f, 160f, 140f, 0f, 140f, c = a, low = b)
        // The tower with the scale.
        box(73f, 14f, 14f, 107f, 0x8FA3C4, 0x55678A, r = 1.5f); box(52f, 14f, 56f, 4f, 0xB6C6E0, 0x7F92B5, r = 1.5f)
        for (i in 0..4) { val y = 21 + i * 24.8f; lines(73f, y, 77f, y, w = 0.7f, c = 0x22304C); text(Lab.num(v[0] * (1 - i / 4.0)), 82f, y, 4.6f, 0x22304C) }
        fun y(d: Double) = 21 + (d / v[0]).toFloat().coerceIn(0f, 1f) * 97
        val hy = y(Lab.fallen(v, false, now)); val fy = y(Lab.fallen(v, true, now))
        // The hammer: it falls with its head down.
        box(58.6f, hy - 13, 2.6f, 12f, 0xD9A066, 0x9C6536, r = 1f); box(53.5f, hy - 4, 13f, 6f, 0xC7CFDC, 0x7C8798, r = 1.4f)
        val rock = if (v[2] > 0.5f && now < tf) sin(now * 3.2).toFloat() else 0f; val fx = 103 + rock * 4
val f = mutableListOf<Float>(); val g = -0.35f + rock * 0.25f; fun at(a: Float, b: Float) { f += fx + a * cos(g) - b * sin(g); f += fy + a * sin(g) + b * cos(g) }
        for (i in 0..14) (i / 14f).let { at(-8 + 18 * it, -3.6f * sin(PI.toFloat() * it.pow(0.8f)) - 1.5f * sin(PI.toFloat() * it)) }; for (i in 14 downTo 0) (i / 14f).let { at(-8 + 18 * it, 2.6f * sin(PI.toFloat() * it.pow(0.8f)) - 1.5f * sin(PI.toFloat() * it)) }
        fill(*f.toFloatArray(), c = 0xFFFFFF, low = 0xB9CDEB)
        for (i in 1..5) { f.clear(); at(-6f + i * 2.6f, -1.2f); at(-8.4f + i * 2.6f, if (i % 2 == 0) 1.4f else -3.6f); lines(*f.toFloatArray(), w = 0.45f, c = 0x8AA3CC) }
        f.clear(); at(-13f, 1.4f); at(-8f, 0f); at(0f, -1.6f); at(9f, -0.4f); lines(*f.toFloatArray(), w = 0.8f, c = 0x7089B5)
        if (now >= th) for (s in listOf(-1, 1)) lines(60f + s * 9, 119f, 60f + s * 13, 115.5f, w = 1f, c = GOLD)
        text("${Lab.num(minOf(now, th))} s", 32f, 131f, 8f, 0x14213A); text("${Lab.num(minOf(now, tf))} s", 128f, 131f, 8f, 0x14213A)
    }
    private fun Sketch.stars() { for (i in 1..30) dot((i * 0.7549f % 1f) * 156 + 2, (i * 0.5698f % 1f) * 108 + 3, 0.4f + i % 3 * 0.2f, 0xFFFFFF, a = 0.55f) }
    /** The sky of the Moon, Mars and Jupiter. */
    private fun Sketch.night() { box(0f, 0f, 160f, 140f, 0x070B18, a = 0.62f); stars() }
    private fun Sketch.cloud(x: Float, y: Float, k: Float, a: Float) { dot(x - 9 * k, y, 6 * k, 0xFFFFFF, a = a); dot(x, y - 3 * k, 8 * k, 0xFFFFFF, a = a); dot(x + 10 * k, y, 6 * k, 0xFFFFFF, a = a) }

    private fun Sketch.ball(v: FloatArray, t: Float) {
        val (a, b) = soil(v[2]); val far = Lab.range(v).toFloat(); val high = Lab.peak(v).toFloat(); val long = Lab.flight(v)
        // The whole way must fit on the picture, and the flag too.
        val k = minOf(136f / maxOf(far, Lab.FLAG * 1.12f), 98f / maxOf(high, 1f)); val x0 = 12f; val y0 = 118f
        if (v[2].toInt() == 2) { cloud(120f, 20f, 1f, 0.25f); cloud(58f, 30f, 0.7f, 0.18f) } else night()
        fill(0f, 118f, 160f, 118f, 160f, 140f, 0f, 140f, c = a, low = b)
        val step = if (k > 2.2f) 10 else if (k > 0.8f) 20 else if (k > 0.33f) 50 else 100
        var m = 0; while (x0 + m * k < 156) { val x = x0 + m * k; lines(x, 118f, x, 121.5f, w = 0.8f, c = 0x14213A); text("$m", x, 126f, 5.5f, 0x14213A); m += step }
        val f = x0 + Lab.FLAG * k; lines(f, 118f, f, 103f, w = 1f, c = 0xFFFFFF); fill(f, 103f, f + 9, 106f, f, 109f, c = 0xFF7A8A, low = 0xD64560)
        val g = v[0] * PI / 180
        fun x(s: Double) = x0 + (v[1] * cos(g) * s).toFloat() * k
        fun y(s: Double) = y0 - 3 - ((v[1] * sin(g) * s) - Lab.pull(v[2]) * s * s / 2).toFloat().coerceAtLeast(0f) * k
        val now = round(t, long).toDouble()
        for (i in 0..26) { val s = long * i / 26; dot(x(s), y(s), if (s <= now) 1.1f else 0.7f, if (s <= now) GOLD else PALE, a = if (s <= now) 1f else 0.4f) }
        arrow(x0, y0 - 3, x0 + cos(g).toFloat() * (8 + v[1] * 0.7f), y0 - 3 - sin(g).toFloat() * (8 + v[1] * 0.7f), 1.6f, MINT)
        dot(x(now), y(now), 4f, 0xFFB27A, 0xE0662F); dot(x(now) - 1.3f, y(now) - 1.4f, 0.9f, 0xFFFFFF, a = 0.8f)
        text("${Lab.num(far.toDouble())} m", 148f, 134f, 8f, 0x14213A, align = 1); text(Lab.PLACES[v[2].toInt()], 12f, 134f, 6.5f, 0x14213A, align = -1)
    }

    private fun Sketch.bulb(x: Float, y: Float, power: Double, k: Float = 1f) {
        // An eye sees a light with four times the power as about two times as bright.
        val on = (power / 14.4).pow(0.5).toFloat().coerceIn(0f, 1f)
        for (i in 4 downTo 1) dot(x, y, (6 + i * 4.5f * (0.4f + on)) * k, GOLD, a = on * 0.13f)
        dot(x, y, 7f * k, Toon.mix(0x3B4866, 0xFFF0B8, on), Toon.mix(0x2C3854, 0xFFC24D, on)); ring(x, y, 7f * k, 0.8f, PALE, 0.8f)
        lines(x - 2.6f * k, y + 5 * k, x - 1.8f * k, y - 1.5f * k, x, y + 1 * k, x + 1.8f * k, y - 1.5f * k, x + 2.6f * k, y + 5 * k, w = 0.8f, c = Toon.mix(0x9AA9C6, 0xB5651D, on))
        box(x - 3 * k, y + 6.4f * k, 6 * k, 4 * k, 0xB6C3DA, 0x7E8CA8, r = 1f)
    }

    private fun Sketch.circuit(v: FloatArray, t: Float) {
        val n = v[1].toInt(); val i = Lab.current(v); val p = Lab.light(v); val row = v[2] < 0.5f
        // The way of the current: a wire around, with the battery at the bottom.
        fun way(xy: FloatArray, amp: Double) {
            lines(*xy, w = 1.6f, c = 0x8AA0C8)
            var all = 0f; for (j in 2 until xy.size step 2) all += abs(xy[j] - xy[j - 2]) + abs(xy[j + 1] - xy[j - 1])
            val gap = 9f; var s = (t * (5 + amp.toFloat() * 26)) % gap
            while (s < all) { var left = s; for (j in 2 until xy.size step 2) { val dx = xy[j] - xy[j - 2]; val dy = xy[j + 1] - xy[j - 1]; val l = abs(dx) + abs(dy); if (left <= l && l > 0) { dot(xy[j - 2] + dx * left / l, xy[j - 1] + dy * left / l, 1.15f, 0xFFE9A8); break }; left -= l }; s += gap }
        }
        if (row) {
            way(floatArrayOf(96f, 112f, 142f, 112f, 142f, 38f, 18f, 38f, 18f, 112f, 64f, 112f), i)
            for (j in 0 until n) { val x = 80 + (j - (n - 1) / 2f) * 30; box(x - 4, 36f, 8f, 4f, 0x24304C); bulb(x, 28f, p) }
        } else {
            val top = 26f; val gap = if (n > 3) 21f else 24f
            for (j in 0 until n) { val y = top + j * gap; val next = minOf(y + 11 + gap, top + 11 + (n - 1) * gap); way(floatArrayOf(142f, next, 142f, y + 11, 18f, y + 11, 18f, next), i / n) }
            way(floatArrayOf(96f, 118f, 142f, 118f, 142f, top + 11 + (n - 1) * gap), i); way(floatArrayOf(18f, top + 11 + (n - 1) * gap, 18f, 118f, 64f, 118f), i)
            for (j in 0 until n) bulb(80f, top + j * gap + 1, p, 0.82f)
        }
        val y = if (row) 112f else 118f
        box(64f, y - 7, 28f, 14f, 0x4C5C7E, 0x2B3854, r = 2.5f); box(82f, y - 7, 10f, 14f, 0xFFC96B, 0xE0913A, r = 2.5f); box(92f, y - 3, 4f, 6f, 0xC7CFDC, r = 1f)
        text("+", 87f, y - 0.3f, 9f, 0x3A2408); text("${Lab.num(v[0].toDouble())} V", 73f, y, 6f)
        text("${Lab.num(i, 2)} A", 150f, if (row) 131f else 133f, 9f, GOLD, align = 1)
    }

    private fun Sketch.wave(v: FloatArray, t: Float) {
        val m = 13.5f; val len = v[1] * m; val high = v[2] * 24; val mid = 74f
        fun y(x: Float) = mid - high * sin(2 * PI * (x / len - v[0] * t * 0.5f)).toFloat()
        dot(130f, 24f, 9f, 0xFFF0C8, a = 0.9f); for (i in 1..18) dot((i * 0.7549f % 1f) * 152 + 4, (i * 0.5698f % 1f) * 40 + 3, 0.5f, 0xFFFFFF, a = 0.6f)
        for ((k, c) in listOf(0 to (0x5FB4E8 to 0x1C4A8C), 1 to (0x3C8CD0 to 0x133468))) { val pts = mutableListOf<Float>(); var x = 0f
            while (x <= 160) { pts += x; pts += if (k == 0) y(x) else y(x) + 9 + 3 * sin(x * 0.09 + t).toFloat(); x += 2 }
            fill(*pts.toFloatArray(), 160f, 140f, 0f, 140f, c = c.first, low = c.second, a = if (k == 0) 1f else 0.75f) }
        // A cork goes only up and down. The arrow goes with one top.
        val cx = 80f; val cy = y(cx); dot(cx, cy - 2, 4.2f, 0xFFB27A, 0xD9602F); box(cx - 0.6f, cy - 12, 1.2f, 7f, 0xFFFFFF); fill(cx + 0.6f, cy - 12, cx + 7, cy - 10, cx + 0.6f, cy - 8, c = 0xFF7A8A)
        lines(cx, mid - high - 13, cx, mid + high, w = 0.5f, c = 0xFFFFFF, a = 0.3f)
        val first = ((0.25f + v[0] * t * 0.5f) % 1f) * len; var a = first; while (a < 12) a += len
        if (a + len < 156) { lines(a, 118f, a + len, 118f, w = 1f, c = GOLD); lines(a, 115f, a, 121f, w = 1f, c = GOLD); lines(a + len, 115f, a + len, 121f, w = 1f, c = GOLD); text("${Lab.num(v[1].toDouble())} m", a + len / 2, 125f, 7f, GOLD) }
        else text("One wave: ${Lab.num(v[1].toDouble())} m", 80f, 125f, 7f, GOLD)
        arrow(12f, 14f, 12 + 8 * v[0] * v[1] / 3, 14f, 1.8f, MINT); text("${Lab.num(v[0] * v[1].toDouble())} m/s", 12f, 23f, 7f, MINT, align = -1)
    }

    private fun Sketch.candle(x: Float, y: Float, h: Float, a: Float, t: Float) {
        // [h] less than 0 = upside down. The flame moves a little.
        val s = h / 20f; val f = sin(t * 7) * 0.6f * abs(s); val w = abs(s)
        fill(x - 2.6f * w, y, x + 2.6f * w, y, x + 2.6f * w, y - 12 * s, x - 2.6f * w, y - 12 * s, c = if (s > 0) 0xF6E7D2 else 0xC9A98A, low = if (s > 0) 0xC9A98A else 0xF6E7D2, a = a)
        lines(x, y - 12 * s, x, y - 13.4f * s, w = 0.5f * w, c = 0x6B4A2E, a = a)
        // A drop: round below and a tip above.
        val drop = FloatArray(42) { i -> val q = (i / 2) / 20f * 2 * PI.toFloat(); if (i % 2 == 0) x + 2.3f * w * sin(q) * (1 - cos(q)) / 1.3f + f * (1 + cos(q)) / 2 else y - 16.4f * s - 3.6f * s * cos(q) }
        fill(*drop, c = if (s > 0) 0xFFD27A else 0xFF7A3D, low = if (s > 0) 0xFF7A3D else 0xFFD27A, a = a); dot(x, y - 14.8f * s, 1f * w, 0xFFF6D6, a = a, ry = 1.4f * w)
    }

    private fun Sketch.lens(v: FloatArray, t: Float) {
        // 1 cm is this long. The lens is at x = 88. A picture that does not fit is only shown by its light.
        val lx = 92f; val mid = 66f; val k = minOf(1.35f, 84f / v[0]); val ox = lx - v[0] * k; val f = v[1] * k; val high = 20f
        val pic = Lab.picture(v)?.toFloat(); val s = Lab.size(v)?.toFloat()
        lines(4f, mid, 156f, mid, w = 0.6f, c = PALE, a = 0.4f)
        for (q in listOf(-2, -1, 1, 2)) { val x = lx + q * f; if (x in 5f..155f) { dot(x, mid, 1.4f, SKY); text(if (abs(q) == 1) "F" else "2F", if (q > 0) x + 4 else x, if (q > 0) mid - 6 else mid + 7, 5.5f, SKY) } }
        // The three rays that you draw at school.
        val ty = mid - high; val end = 158f
        fun ray(y1: Float, slope: Float, c: Int) {
            lines(ox, ty, lx, y1, w = 0.9f, c = c, a = 0.9f); lines(lx, y1, end, y1 + slope * (end - lx), w = 0.9f, c = c, a = 0.9f)
            val q = (t * 0.45f) % 1f; val x = ox + (end - ox) * q; dot(x, if (x < lx) ty + (y1 - ty) * (x - ox) / (lx - ox) else y1 + slope * (x - lx), 1.6f, 0xFFFFFF)
            if (pic != null && pic < 0) lines(lx, y1, lx + pic * k, y1 + slope * pic * k, w = 0.6f, c = c, a = 0.4f)
        }
        ray(ty, high / f, GOLD); ray(mid, high / (lx - ox), ROSE)
        if (v[0] > v[1] * 1.15f) { val y = ty + high * (lx - ox) / (lx - ox - f); ray(y, 0f, MINT) }
        // The glass.
        val g = FloatArray(96) { i -> val q = (i / 2) / 48f * 2 * PI.toFloat(); if (i % 2 == 0) lx + 7.5f * (if (cos(q) < 0) -1 else 1) * abs(cos(q)).pow(1.35f) else mid + 48 * sin(q) }
        fill(*g, c = 0xBFE4FF, low = 0x6FA9D6, a = 0.45f); lines(*g, w = 0.8f, c = 0xE8F6FF, closed = true)
        candle(ox, mid, high, 1f, t)
        if (pic != null && s != null) { val x = lx + pic * k; val h = high * s; if (x in 6f..154f && abs(h) < 64) candle(x, mid, h, if (pic > 0) 0.85f else 0.5f, t) }
        val say = when { pic == null -> "no picture"; pic < 0 -> "a big picture, only for your eye"; lx + pic * k > 154 -> "the picture is farther away"; else -> null }
        text(say ?: "${Lab.num(abs(s!!.toDouble()))} ×", 150f, 131f, if (say == null) 9f else 7f, GOLD, align = 1)
    }

    private fun Sketch.gas(v: FloatArray, t: Float) {
        val hot = (v[0] + 50) / 300f; val w = 22 + (v[1] - 1) / 4f * 76; val x0 = 14f; val y0 = 34f; val h = 62f; val push = (Lab.pressure(v) / 445).toFloat().coerceIn(0f, 1f)
        val c = Toon.mix(0x7FC4FF, 0xFF6B5A, hot)
        box(x0, y0, w, h, Toon.mix(0x20354F, 0x6B2A26, hot), Toon.mix(0x162436, 0x401A1C, hot))
        // The parts fly straight and come back from the walls. Hot parts are faster.
        val speed = 26 * sqrt((v[0] + 273) / 293); fun back(p: Float, room: Float): Float { val m = ((p % (2 * room)) + 2 * room) % (2 * room); return if (m < room) m else 2 * room - m }
        for (i in 0 until 26) { val g = i * 2.39996f; val x = x0 + 3 + back(i * 37f + cos(g) * speed * t, w - 6); val y = y0 + 3 + back(i * 23f + sin(g) * speed * t, h - 6)
            lines(x - cos(g) * 2.2f * hot, y - sin(g) * 2.2f * hot, x, y, w = 1f, c = c, a = 0.3f); dot(x, y, 1.9f, Toon.mix(c, 0xFFFFFF, 0.3f), c) }
        box(x0, y0, w, h, PALE, line = 1.8f)
        // The piston.
        box(x0 + w, y0 - 2, 6f, h + 4, 0xC7CFDC, 0x7C8798, r = 1f); box(x0 + w + 6, y0 + h / 2 - 3, 146 - x0 - w - 6, 6f, 0xA9B6CC, 0x68768F); box(144f, y0 + h / 2 - 12, 5f, 24f, 0xC7CFDC, 0x7C8798, r = 1.5f)
        for (i in 0..2) arrow(x0 + w - 3 - 14 * push, y0 + 12 + i * 19, x0 + w - 1, y0 + 12 + i * 19, 0.6f + 1.8f * push, 0xFFFFFF, 0.9f)
        // The fire or the ice below.
        if (v[0] > 30) for (i in 0..4) { val x = x0 + w * (i + 0.5f) / 5; val q = (4 + 9 * hot) * (0.85f + 0.15f * sin(t * 9 + i * 2)); fill(x - 3.4f, 112f, x + 3.4f, 112f, x + 1, 112 - q, c = 0xFFD27A, low = 0xFF6B3D) }
        else if (v[0] < 0) for (i in 0..4) { val x = x0 + w * (i + 0.5f) / 5; box(x - 3.2f, 101f, 6.4f, 6.4f, 0xDFF3FF, 0x8CC7EE, r = 1f) }
        // The clock of the pressure.
        ring(132f, 20f, 13f, 1.2f, PALE); arc(132f, 20f, 9.5f, 135f, 405f, 1.6f, PALE, 0.35f); arc(132f, 20f, 9.5f, 135f, 135 + 270 * push, 1.8f, GOLD)
        val g = (135 + 270 * push) * PI.toFloat() / 180; lines(132f, 20f, 132 + cos(g) * 8, 20 + sin(g) * 8, w = 1.2f, c = 0xFFFFFF); dot(132f, 20f, 1.6f, 0xFFFFFF)
        text("${Lab.num(Lab.pressure(v), 0)} kPa", 148f, 129f, 8.5f, GOLD, align = 1); text("${Lab.num(v[0].toDouble(), 0)} °C", 14f, 129f, 8.5f, c, align = -1)
    }

    private fun Sketch.float(v: FloatArray, t: Float) {
        val thing = v[0].toInt(); val liquid = v[1].toInt(); val under = Lab.under(v).toFloat(); val sinks = Lab.density(v).let { (a, b) -> a > b }
        val (top, low) = listOf(0xE7D8F5 to 0xA58BC9, 0x6FC3F0 to 0x2469A8, 0xDDE3EC to 0x7F8A9C)[liquid]
        val line = 58f; val s = 26f
        // It drops in, goes up and down, and rests. A thing that sinks goes to the floor.
        val q = t % 6f; val rest = if (sinks) 118 - s else line - s + s * under
        val y = if (q < 0.5f) 6 + (line - s - 6) * (q / 0.5f).let { it * it } else if (sinks) (line - s + (rest - line + s) * ((q - 0.5f) / 1.4f).coerceAtMost(1f).let { it * it * (3 - 2 * it) })
            else rest + (line - s - rest) * kotlin.math.exp(-(q - 0.5f) * 1.5f) * cos((q - 0.5f) * 5f)
        val swell = { x: Float -> line + sin(x * 0.12f + t * 2) * 0.8f }
        fun water(a: Float) { val pts = mutableListOf<Float>(); var x = 24f; while (x <= 136) { pts += x; pts += swell(x); x += 4 }; fill(*pts.toFloatArray(), 136f, 119f, 24f, 119f, c = top, low = low, a = a) }
        water(1f)
        val x = 80 - s / 2
        when (thing) {
            0 -> { box(x, y, s, s, 0xE0B07A, 0xB07C46, r = 3f); for (i in 0..8) dot(x + 4 + i * 7 % 19, y + 4 + i * 11 % 19, 0.9f, 0x8A5A2C, a = 0.7f) }
            1 -> { box(x, y, s, s, 0xB97A45, 0x7F4C26, r = 2f); for (i in 0..3) lines(x + 2, y + 5 + i * 5.4f, x + s - 2, y + 5 + i * 5.4f, w = 0.7f, c = 0x5E3617, a = 0.7f) }
            2 -> { box(x, y, s, s, 0xF2FBFF, 0xAEDDF5, r = 4f); lines(x + 5, y + 10, x + 10, y + 5, w = 1.4f, c = 0xFFFFFF); lines(x + 8, y + 19, x + 14, y + 13, w = 0.7f, c = 0x7DB9DA) }
            3 -> { box(x, y, s, s, 0x9AA5B5, 0x545F70, r = 1.5f); for (a in listOf(4f, s - 4)) for (b in listOf(4f, s - 4)) dot(x + a, y + b, 1.3f, 0x394250) }
            else -> { fill(x + 4, y + 4, x + s - 4, y + 4, x + s, y + s, x, y + s, c = 0xFFE08A, low = 0xD99A1E); lines(x + 7, y + 8, x + 13, y + 8, w = 1.2f, c = 0xFFFFFF, a = 0.8f) }
        }
        water(0.42f)
        lines(24f, 38f, 24f, 119f, 136f, 119f, 136f, 38f, w = 2.4f, c = 0xE3F1FA); lines(30f, 48f, 30f, 108f, w = 1.2f, c = 0xFFFFFF, a = 0.35f)
        if (q in 0.45f..0.9f) for (i in -2..2) if (i != 0) dot(80 + i * 9f, line - 10 * sin(((q - 0.45f) / 0.45f) * PI.toFloat()) + abs(i), 1.4f, top)
        text(if (sinks) "It sinks" else "It floats", 80f, 131f, 9f, if (sinks) ROSE else MINT)
    }
}
