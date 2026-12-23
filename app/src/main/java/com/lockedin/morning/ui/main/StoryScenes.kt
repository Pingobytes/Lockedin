package com.lockedin.morning.ui.main

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** The six pictures of the sleep stories. [t] = seconds: each picture moves very slowly. All sizes come from the height, so a small picture looks the same. */
internal fun DrawScope.storyScene(id: String, t: Float) = when (id) {
    "train" -> train(t); "lighthouse" -> lighthouse(t); "greenhouse" -> greenhouse(t); "boat" -> boat(t); "bakery" -> bakery(t); else -> snow(t)
}

private val LAMP = Color(0xFFFFD58A)
private fun wave(t: Float, sec: Float, move: Float = 0f) = sin((t / sec + move) * 2 * PI).toFloat()
/** Numbers from 0 to 1 that look like chance, but are always the same. */
private fun chance(i: Int, k: Int = 0) = abs(sin(i * 127.1f + k * 311.7f) * 43758.547f).let { it - it.toInt() }

private fun DrawScope.sky(top: Color, low: Color, stars: Int, t: Float) {
    drawRect(Brush.verticalGradient(listOf(top, low)))
    val u = size.height / 200f
    for (i in 0 until stars) drawCircle(Color.White.copy(alpha = 0.35f + 0.4f * abs(wave(t, 5f + i % 4, chance(i)))), (0.7f + chance(i, 1)) * u, Offset(chance(i, 2) * size.width, chance(i, 3) * size.height * 0.55f))
}
private fun DrawScope.moon(at: Offset, r: Float) { drawCircle(Color(0x22FFF3CF), r * 2.1f, at); drawCircle(Color(0x33FFF3CF), r * 1.5f, at); drawCircle(Color(0xFFFFF3CF), r, at); drawCircle(Color(0xFFEBDDB2), r * 0.2f, at + Offset(-r * 0.3f, r * 0.2f)); drawCircle(Color(0xFFEBDDB2), r * 0.13f, at + Offset(r * 0.35f, -r * 0.25f)) }
private fun DrawScope.hills(y: Float, high: Float, long: Float, move: Float, c: Color) = drawPath(Path().apply {
    moveTo(0f, size.height); var x = 0f; while (x <= size.width + 8f) { lineTo(x, y - high * (0.5f + 0.32f * sin((x + move) / long) + 0.18f * sin((x + move) / long * 2.3f + 1f))); x += 8f }; lineTo(size.width, size.height); close()
}, c)
private fun DrawScope.tree(x: Float, base: Float, h: Float, c: Color, snow: Boolean = false) { for (k in 0..2) { val w = h * (0.32f - k * 0.07f); val y = base - h * (0.16f + k * 0.24f)
    drawPath(Path().apply { moveTo(x - w, y); lineTo(x, y - h * 0.38f); lineTo(x + w, y); close() }, c); if (snow) drawPath(Path().apply { moveTo(x - w * 0.42f, y - h * 0.22f); lineTo(x, y - h * 0.38f); lineTo(x + w * 0.42f, y - h * 0.22f); close() }, Color(0xFFDCE8F7)) }
    drawRect(Color(0xFF2A2030), Offset(x - h * 0.03f, base - h * 0.16f), Size(h * 0.06f, h * 0.16f)) }

/** A night train goes through the hills. The land moves, the train stays. */
private fun DrawScope.train(t: Float) {
    val h = size.height; val w = size.width; val u = h / 200f
    sky(Color(0xFF12193F), Color(0xFF3B3F7D), 40, t); moon(Offset(w * 0.8f, h * 0.22f), 13 * u)
    hills(h * 0.68f, 60 * u, 90 * u, t * 4 * u, Color(0xFF262C60)); hills(h * 0.78f, 40 * u, 60 * u, t * 11 * u, Color(0xFF1C2150))
    val rail = h * 0.86f; drawRect(Color(0xFF141737), Offset(0f, rail), Size(w, h - rail)); drawRect(Color(0xFF50558F), Offset(0f, rail), Size(w, 2 * u))
    val shake = abs(wave(t, 1.6f)) * 0.8f * u; val top = rail - 46 * u - shake; var x = -w * 0.06f; val car = 118 * u; var k = 0
    while (x < w * 0.72f) {
        val last = x + car >= w * 0.72f
        drawPath(Path().apply { moveTo(x + 4 * u, top); lineTo(x + car - (if (last) 26 else 4) * u, top); if (last) quadraticTo(x + car, top + 8 * u, x + car + 6 * u, rail - 8 * u) else lineTo(x + car - 4 * u, rail - 8 * u); lineTo(x + 4 * u, rail - 8 * u); close() }, Color(0xFFB9483F))
        drawRect(Color(0xFFE9D8B4), Offset(x + 4 * u, top + 30 * u), Size(car - (if (last) 0 else 8) * u, 3 * u))
        for (i in 0..3) if (!last || i < 3) { val a = Offset(x + (12 + i * 26) * u, top + 9 * u); val on = chance(k * 4 + i) > 0.25f; drawRoundRect(if (on) LAMP else Color(0xFF4A2A3A), a, Size(18 * u, 15 * u), CornerRadius(3 * u)); if (on) drawRect(LAMP.copy(alpha = 0.12f), Offset(a.x - 3 * u, rail + 2 * u), Size(24 * u, h - rail)) }
        for (i in listOf(22, 40, 78, 96)) { drawCircle(Color(0xFF0D0F26), 7 * u, Offset(x + i * u, rail - 6 * u)); drawCircle(Color(0xFF6F74A8), 2.4f * u, Offset(x + i * u, rail - 6 * u)) }
        x += car; k++
    }
    drawPath(Path().apply { val a = Offset(x + 2 * u, rail - 20 * u); moveTo(a.x, a.y); lineTo(w, a.y - 14 * u); lineTo(w, rail + 6 * u); close() }, LAMP.copy(alpha = 0.18f))
    // Things that go past in front.
    for (i in 0..1) { val gap = w + 80 * u; val px = gap - ((t * 70 * u + i * gap / 2) % gap) - 40 * u; drawRect(Color(0xFF0B0D22), Offset(px, h * 0.42f), Size(3 * u, h * 0.58f)); drawRect(Color(0xFF0B0D22), Offset(px - 10 * u, h * 0.46f), Size(23 * u, 2.4f * u)) }
}

/** A beam goes round over a dark sea. */
private fun DrawScope.lighthouse(t: Float) {
    val h = size.height; val w = size.width; val u = h / 200f; val sea = h * 0.7f
    sky(Color(0xFF0C1C36), Color(0xFF2F5C7C), 34, t)
    val x = w * 0.68f; val lamp = Offset(x, h * 0.25f); val turn = t / 14f * 2 * PI.toFloat(); val side = sin(turn.toDouble()).toFloat(); val front = sin(turn + PI / 2).toFloat()
    val long = w * 0.95f * side; val wide = (14 + 20 * abs(front)) * u
    drawPath(Path().apply { moveTo(lamp.x, lamp.y); lineTo(lamp.x + long, lamp.y - wide + 12 * u); lineTo(lamp.x + long, lamp.y + wide + 12 * u); close() }, Color(0xFFFFF0B8).copy(alpha = 0.10f + 0.16f * abs(side)))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1C4460), Color(0xFF0A1C30)), sea, h), Offset(0f, sea), Size(w, h - sea))
    for (r in 0..4) { val y = sea + (7 + r * 11) * u; for (i in 0..7) { val a = ((chance(i, r) * w + t * (3 + r) * u) % (w + 40 * u)) - 20 * u; drawLine(Color.White.copy(alpha = 0.10f + 0.08f * abs(wave(t, 6f, chance(i, r)))), Offset(a, y), Offset(a + (14 + 10 * r) * u, y), 1.6f * u, StrokeCap.Round) } }
    drawPath(Path().apply { moveTo(w * 0.46f, h * 0.86f); cubicTo(w * 0.52f, h * 0.7f, w * 0.6f, h * 0.66f, x, h * 0.66f); cubicTo(w * 0.82f, h * 0.66f, w * 0.9f, h * 0.74f, w, h * 0.78f); lineTo(w, h); lineTo(w * 0.42f, h); close() }, Color(0xFF16222E))
    val low = h * 0.67f; val top = h * 0.32f; fun half(y: Float) = (9 + 7 * (y - top) / (low - top)) * u
    drawPath(Path().apply { moveTo(x - half(top), top); lineTo(x + half(top), top); lineTo(x + half(low), low); lineTo(x - half(low), low); close() }, Color(0xFFEDE6DA))
    for (k in 0..2) { val a = top + (low - top) * (0.12f + k * 0.32f); val b = a + (low - top) * 0.14f; drawPath(Path().apply { moveTo(x - half(a), a); lineTo(x + half(a), a); lineTo(x + half(b), b); lineTo(x - half(b), b); close() }, Color(0xFFC4473D)) }
    drawRect(Color(0xFF24303C), Offset(x - 13 * u, top - 3 * u), Size(26 * u, 4 * u)); drawRoundRect(LAMP, Offset(x - 7 * u, lamp.y - 7 * u), Size(14 * u, 18 * u), CornerRadius(3 * u))
    drawCircle(LAMP.copy(alpha = 0.18f + 0.3f * front.coerceAtLeast(0f)), (18 + 12 * front.coerceAtLeast(0f)) * u, lamp)
    drawPath(Path().apply { moveTo(x - 10 * u, lamp.y - 7 * u); lineTo(x, lamp.y - 19 * u); lineTo(x + 10 * u, lamp.y - 7 * u); close() }, Color(0xFFC4473D))
    drawRoundRect(LAMP.copy(alpha = 0.85f), Offset(x - 3 * u, low - 38 * u), Size(6 * u, 9 * u), CornerRadius(3 * u))
    // The cat looks at the sea.
    val c = Offset(w * 0.57f, h * 0.715f); val cat = Color(0xFF0B1118)
    drawPath(Path().apply { moveTo(c.x + 9 * u, c.y); quadraticTo(c.x + (20 + 2 * wave(t, 4f)) * u, c.y - 2 * u, c.x + 17 * u, c.y - (11 + 2 * wave(t, 4f)) * u) }, cat, style = Stroke(2.6f * u, cap = StrokeCap.Round))
    drawOval(cat, c - Offset(8 * u, 16 * u), Size(18 * u, 18 * u)); drawCircle(cat, 6 * u, c - Offset(4 * u, 18 * u))
    for (d in listOf(-8.6f, -2.2f)) drawPath(Path().apply { moveTo(c.x + d * u, c.y - 20 * u); lineTo(c.x + (d + 1.4f) * u, c.y - 28 * u); lineTo(c.x + (d + 5) * u, c.y - 22 * u); close() }, cat)
    drawCircle(LAMP, 1.1f * u, c - Offset(7 * u, 18.5f * u))
}

/** Rain falls on a glass house with a warm light in it. */
private fun DrawScope.greenhouse(t: Float) {
    val h = size.height; val w = size.width; val u = h / 200f; val ground = h * 0.84f
    sky(Color(0xFF0E2431), Color(0xFF245049), 30, t); hills(h * 0.72f, 34 * u, 70 * u, 40f, Color(0xFF17383A)); drawRect(Color(0xFF10282A), Offset(0f, ground), Size(w, h - ground))
    val c = w / 2; val half = minOf(w * 0.36f, 135 * u); val wall = h * 0.46f; val roof = h * 0.2f
    val house = Path().apply { moveTo(c - half, ground); lineTo(c - half, wall); lineTo(c, roof); lineTo(c + half, wall); lineTo(c + half, ground); close() }
    drawCircle(Brush.radialGradient(listOf(Color(0x55FFE1A0), Color(0x00FFE1A0)), Offset(c, h * 0.6f), half * 1.7f), half * 1.7f, Offset(c, h * 0.6f)); drawPath(house, Color(0xFFF6D98E).copy(alpha = 0.62f))
    for (i in 0..8) { // plants
        val x = c - half * 0.86f + half * 1.72f * i / 8; val tall = (34 + 40 * chance(i, 5)) * u; val sway = wave(t, 7f, i * 0.13f) * 2.5f * u; val g = if (i % 3 == 0) Color(0xFF2F7D55) else if (i % 3 == 1) Color(0xFF3F9A5E) else Color(0xFF1F6148)
        drawLine(g, Offset(x, ground), Offset(x + sway, ground - tall), 2.4f * u, StrokeCap.Round)
        for (k in 1..4) { val y = ground - tall * k / 4.3f; val s = sway * k / 4; for (d in listOf(-1f, 1f)) rotate(d * (32 + k * 5), Offset(x + s, y)) { drawOval(g, Offset(x + s - 3.6f * u, y - 17 * u), Size(7.2f * u, 17 * u)) } }
        if (i % 3 == 2) drawCircle(if (i % 2 == 0) Color(0xFFF08A7A) else Color(0xFFF7C1D9), 5 * u, Offset(x + sway, ground - tall))
    }
    val frame = Stroke(2.6f * u); val bar = Color(0xFFE8F2EA)
    drawPath(house, bar, style = frame); drawLine(bar, Offset(c - half, wall), Offset(c + half, wall), 2.2f * u)
    for (i in 1..5) { val x = c - half + 2 * half * i / 6; drawLine(bar.copy(alpha = 0.75f), Offset(x, ground), Offset(x, wall), 1.6f * u); drawLine(bar.copy(alpha = 0.6f), Offset(x, wall), Offset(c + (x - c) * 0.12f, roof + 4 * u), 1.4f * u) }
    // Rain: thin lines in front, and small rings on the ground.
    for (i in 0..46) { val y = (chance(i, 1) + t * (0.55f + 0.2f * chance(i, 2))) % 1.1f - 0.05f; val x = chance(i, 3) * w * 1.1f - y * 14 * u; drawLine(Color(0xFFCFE6F2).copy(alpha = 0.34f), Offset(x, y * h), Offset(x - 2.2f * u, y * h + 13 * u), 1.1f * u, StrokeCap.Round) }
    for (i in 0..8) { val p = (t * 0.7f + chance(i)) % 1f; val a = Offset(chance(i, 7) * w, ground + (8 + 20 * chance(i, 8)) * u); drawOval(Color(0xFFCFE6F2).copy(alpha = 0.4f * (1 - p)), a - Offset(12 * u * p, 3.4f * u * p), Size(24 * u * p, 6.8f * u * p), style = Stroke(1.2f * u)) }
}

/** A small boat on a quiet lake under a big moon. */
private fun DrawScope.boat(t: Float) {
    val h = size.height; val w = size.width; val u = h / 200f; val lake = h * 0.56f
    sky(Color(0xFF1B1546), Color(0xFF6B4A86), 38, t); val m = Offset(w * 0.32f, h * 0.24f); moon(m, 19 * u)
    hills(lake + 2 * u, 52 * u, 80 * u, 20f, Color(0xFF33285F)); hills(lake + 3 * u, 26 * u, 46 * u, 200f, Color(0xFF261E4E))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF50407A), Color(0xFF171238)), lake, h), Offset(0f, lake), Size(w, h - lake))
    for (i in 0..12) { val y = lake + (4 + i * 6.4f) * u; val half = (5 + i * 2.2f + 4 * wave(t, 4f + i % 3, i * 0.17f)) * u; drawLine(Color(0xFFFFF3CF).copy(alpha = 0.55f - i * 0.035f), Offset(m.x - half, y), Offset(m.x + half, y), 2.4f * u, StrokeCap.Round) }
    val x = w * 0.62f + wave(t, 26f) * 16 * u; val y = h * 0.74f + wave(t, 5.5f) * 1.6f * u
    for (r in 1..3) drawOval(Color.White.copy(alpha = 0.16f / r), Offset(x - (44 + r * 13) * u, y + (9 - r * 1.5f) * u), Size((88 + r * 26) * u, (9 + r * 5) * u), style = Stroke(1.4f * u))
    rotate(wave(t, 5.5f, 0.2f) * 1.6f, Offset(x, y)) {
        drawPath(Path().apply { moveTo(x - 46 * u, y - 7 * u); quadraticTo(x, y + 1 * u, x + 46 * u, y - 9 * u); quadraticTo(x + 34 * u, y + 15 * u, x, y + 15 * u); quadraticTo(x - 34 * u, y + 15 * u, x - 46 * u, y - 7 * u); close() }, Color(0xFF8C5438))
        drawPath(Path().apply { moveTo(x - 46 * u, y - 7 * u); quadraticTo(x, y + 1 * u, x + 46 * u, y - 9 * u) }, Color(0xFFD9A06C), style = Stroke(3 * u, cap = StrokeCap.Round))
        drawLine(Color(0xFF5E3524), Offset(x + 30 * u, y - 6 * u), Offset(x + 30 * u, y - 34 * u), 2.4f * u, StrokeCap.Round); drawLine(Color(0xFF5E3524), Offset(x + 30 * u, y - 34 * u), Offset(x + 20 * u, y - 36 * u), 2 * u, StrokeCap.Round)
        val l = Offset(x + 20 * u, y - 28 * u); drawCircle(LAMP.copy(alpha = 0.2f + 0.05f * wave(t, 3f)), 20 * u, l); drawRoundRect(LAMP, l - Offset(4 * u, 6 * u), Size(8 * u, 11 * u), CornerRadius(3 * u))
        drawLine(Color(0xFFD9A06C), Offset(x - 12 * u, y - 5 * u), Offset(x - 50 * u, y + 17 * u), 2.4f * u, StrokeCap.Round)
    }
}

/** The bakery at midnight: one warm window in a blue street. */
private fun DrawScope.bakery(t: Float) {
    val h = size.height; val w = size.width; val u = h / 200f; val street = h * 0.86f
    sky(Color(0xFF162447), Color(0xFF3E4F86), 18, t)
    var x = -10 * u; var i = 0; while (x < w) { val wide = (50 + 26 * chance(i, 3)) * u; val top = h * (0.24f + 0.16f * chance(i, 4)); val c = if (i % 2 == 0) Color(0xFF24325F) else Color(0xFF1D2A52)
        drawRect(c, Offset(x, top), Size(wide, street - top)); drawPath(Path().apply { moveTo(x - 3 * u, top); lineTo(x + wide / 2, top - 18 * u); lineTo(x + wide + 3 * u, top); close() }, Color(0xFF172247)); x += wide; i++ }
    drawRect(Color(0xFF121B3A), Offset(0f, street), Size(w, h - street))
    val c = w * 0.5f; val half = minOf(w * 0.3f, 110 * u); val top = h * 0.3f; val win = h * 0.47f
    drawRect(Color(0xFF7A3E34), Offset(c - half, top), Size(half * 2, street - top)); drawRect(Color(0xFF5B2B27), Offset(c - half - 4 * u, top - 6 * u), Size(half * 2 + 8 * u, 8 * u))
    val glass = Size(half * 1.25f, street - win - 14 * u); val g = Offset(c - half * 0.88f, win)
    drawRect(LAMP, g, glass); drawRect(Color(0xFFFFEFC4), g, Size(glass.width, glass.height * 0.4f))
    for (k in 0..1) { val y = g.y + glass.height * (0.5f + 0.46f * k); drawRect(Color(0xFF8C5438), Offset(g.x, y), Size(glass.width, 3 * u)); val n = (glass.width / (21 * u)).toInt()
        for (b in 0 until n) { val a = Offset(g.x + glass.width * (b + 0.5f) / n, y); if (k == 0) { drawOval(Color(0xFFC77B3C), a - Offset(8.5f * u, 11 * u), Size(17 * u, 11 * u)); for (d in -1..1) drawLine(Color(0xFFF0B878), a + Offset((d * 4 - 1.5f) * u, -9 * u), a + Offset((d * 4 + 1.5f) * u, -4 * u), 1.5f * u, StrokeCap.Round) }
            else { drawArc(Color(0xFFD98F4A), 180f, 180f, true, a - Offset(8 * u, 8 * u), Size(16 * u, 16 * u)) } } }
    for (k in 0..2) { val sx = g.x + glass.width * (0.25f + 0.25f * k); drawPath(Path().apply { val low = g.y + glass.height * 0.36f; moveTo(sx, low); for (s in 1..8) lineTo(sx + sin(s * 0.9f - t * 0.9f + k) * 2.6f * u, low - s * 2.9f * u) }, Color.White.copy(alpha = 0.55f), style = Stroke(1.8f * u, cap = StrokeCap.Round)) }
    val door = Offset(c + half * 0.5f, win); drawRect(Color(0xFF3B201F), door, Size(half * 0.38f, street - win)); drawRect(LAMP.copy(alpha = 0.8f), door + Offset(3 * u, 4 * u), Size(half * 0.38f - 6 * u, (street - win) * 0.45f))
    val sun = c - half * 0.98f; val aw = half * 1.96f; val n = 10; for (k in 0 until n) { val a = sun + aw * k / n; drawPath(Path().apply { moveTo(a, win - 18 * u); lineTo(a + aw / n, win - 18 * u); lineTo(a + aw / n, win - 2 * u); quadraticTo(a + aw / n / 2, win + 6 * u, a, win - 2 * u); close() }, if (k % 2 == 0) Color(0xFFF3E6D0) else Color(0xFFD0574A)) }
    drawPath(Path().apply { moveTo(g.x, street); lineTo(g.x + glass.width, street); lineTo(g.x + glass.width + 26 * u, h); lineTo(g.x - 26 * u, h); close() }, LAMP.copy(alpha = 0.2f))
    drawLine(Color(0xFF0D142C), Offset(w * 0.1f, street), Offset(w * 0.1f, h * 0.42f), 3 * u, StrokeCap.Round); drawCircle(LAMP.copy(alpha = 0.22f), 18 * u, Offset(w * 0.1f, h * 0.41f)); drawCircle(LAMP, 6 * u, Offset(w * 0.1f, h * 0.41f))
}

/** Snow falls on a small house in the wood. */
private fun DrawScope.snow(t: Float) {
    val h = size.height; val w = size.width; val u = h / 200f; val ground = h * 0.74f
    sky(Color(0xFF16264B), Color(0xFF5C7AA8), 16, t); hills(h * 0.66f, 46 * u, 74 * u, 10f, Color(0xFF7D97BE)); hills(ground + 4 * u, 14 * u, 90 * u, 60f, Color(0xFFC3D3E8))
    for (i in 0..8) { val x = w * (0.04f + 0.115f * i) + chance(i, 2) * 10 * u; if (x < w * 0.36f || x > w * 0.68f) tree(x, ground + (4 + 8 * chance(i, 6)) * u, (66 + 34 * chance(i, 5)) * u, Color(0xFF20405A), true) }
    val x = w * 0.52f; val base = ground + 14 * u
    drawRect(Color(0xFF6B4330), Offset(x - 38 * u, base - 40 * u), Size(76 * u, 40 * u)); for (k in 1..4) drawLine(Color(0xFF543223), Offset(x - 38 * u, base - k * 8 * u), Offset(x + 38 * u, base - k * 8 * u), 1.4f * u)
    drawRect(Color(0xFF54413C), Offset(x + 17 * u, base - 80 * u), Size(11 * u, 26 * u)); drawRect(Color.White, Offset(x + 15 * u, base - 83 * u), Size(15 * u, 5 * u))
    drawPath(Path().apply { moveTo(x - 50 * u, base - 37 * u); lineTo(x, base - 74 * u); lineTo(x + 50 * u, base - 37 * u); lineTo(x + 44 * u, base - 33 * u); lineTo(x - 44 * u, base - 33 * u); close() }, Color(0xFFF3F7FD))
    for (d in listOf(-26f, 10f)) { val a = Offset(x + d * u, base - 28 * u); drawCircle(LAMP.copy(alpha = 0.22f), 19 * u, a + Offset(8 * u, 7 * u)); drawRect(LAMP, a, Size(16 * u, 14 * u)); drawLine(Color(0xFF543223), a + Offset(8 * u, 0f), a + Offset(8 * u, 14 * u), 1.6f * u); drawLine(Color(0xFF543223), a + Offset(0f, 7 * u), a + Offset(16 * u, 7 * u), 1.6f * u) }
    drawRect(Color(0xFF3E2419), Offset(x - 6 * u, base - 24 * u), Size(12 * u, 24 * u))
    for (k in 0..5) { val p = ((t / 9f + k / 6f) % 1f); drawCircle(Color.White.copy(alpha = 0.26f * (1 - p)), (4 + 11 * p) * u, Offset(x + 22 * u + sin(p * 5 + k) * 6 * u + p * 20 * u, base - (86 + 60 * p) * u)) }
    drawPath(Path().apply { moveTo(0f, h); lineTo(0f, ground + 16 * u); cubicTo(w * 0.3f, ground + 6 * u, w * 0.6f, ground + 24 * u, w, ground + 10 * u); lineTo(w, h); close() }, Color(0xFFE9F0FA))
    for (i in 0..54) { val fall = (chance(i, 1) + t * (0.035f + 0.03f * chance(i, 2))) % 1f; val a = Offset((chance(i, 3) * w + wave(t, 7f, chance(i, 4)) * 9 * u), fall * h); drawCircle(Color.White.copy(alpha = 0.85f), (0.9f + 1.5f * chance(i, 5)) * u, a) }
}
