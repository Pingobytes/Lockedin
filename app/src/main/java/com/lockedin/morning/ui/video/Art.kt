package com.lockedin.morning.ui.video

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.lockedin.morning.ui.main.Sky
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import kotlin.math.PI
import kotlin.math.sin

private val Ink = Color(0xFF14213A)
private val Glove = Color(0xFFFFF3DC)

/** The sky of the hour [min] behind the small phone, with hills. Each group of videos has its own hour. */
@Composable
internal fun Backdrop(min: Int) = Canvas(Modifier.fillMaxSize()) {
    val (top, low) = Sky.at(min)
    val deep = lerp(top, Color(0xFF0B1530), 0.35f)
    drawRect(Brush.verticalGradient(0f to deep, 0.3f to lerp(deep, low, 0.18f), 0.86f to low))
    if (Sky.night(min) > 0f) Sky.STARS.forEach { (x, y, a) -> drawCircle(Color.White.copy(alpha = a * 0.6f * Sky.night(min)), (if (a > 0.85f) 1.6f else 1f).dp.toPx(), Offset(x * size.width, y * size.height * 0.8f)) }
    val w = size.width; val h = size.height; val g = h * 0.84f
    fun hill(c: Color, vararg y: Float) = drawPath(Path().apply {
        moveTo(0f, g + y[0].dp.toPx()); cubicTo(w * 0.25f, g + y[1].dp.toPx(), w * 0.38f, g + y[2].dp.toPx(), w * 0.56f, g + y[3].dp.toPx())
        cubicTo(w * 0.74f, g + y[4].dp.toPx(), w * 0.86f, g + y[5].dp.toPx(), w, g + y[6].dp.toPx()); lineTo(w, h); lineTo(0f, h); close()
    }, c)
    hill(lerp(low, deep, 0.45f), 10f, -46f, 0f, 6f, 12f, -52f, -20f)
    hill(lerp(low, deep, 0.75f), 34f, 30f, -8f, 22f, 52f, 26f, 18f)
    hill(lerp(deep, Color(0xFF0B1530), 0.6f), 74f, 60f, 82f, 66f, 48f, 78f, 60f)
}

/** How far the video is: the sun on its way. A small mark for each step. */
@Composable
internal fun SunPath(part: () -> Float, steps: Int, modifier: Modifier) = Canvas(modifier) {
    val up = size.height - 12.dp.toPx(); val base = size.height - 5.dp.toPx()
    fun on(t: Float) = Offset(size.width * t, base - up * sin(PI * t).toFloat())
    fun way(b: Float) = Path().apply { val n = maxOf(2, (b * 70).toInt()); for (i in 0..n) on(b * i / n).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
    val p = part().coerceIn(0f, 1f)
    drawPath(way(1f), Color.White.copy(alpha = 0.3f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    if (p > 0.005f) drawPath(way(p), Color(0xFFFFD27A), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    for (i in 1 until steps) drawCircle(if (i / steps.toFloat() <= p) Color(0xFFFFD27A) else Color.White.copy(alpha = 0.75f), 2.6.dp.toPx(), on(i / steps.toFloat()))
    val c = on(p)
    drawCircle(Brush.radialGradient(listOf(Color(0x99FFC46B), Color.Transparent), c, 17.dp.toPx()), 17.dp.toPx(), c)
    drawCircle(Color(0xFFFFDF9E), 6.5.dp.toPx(), c)
}

/** The hand, its wave on the glass, and the ring around a part of the page. */
@Composable
internal fun HandLayer(hand: Hand, modifier: Modifier) {
    val wave = remember { Animatable(1f) }
    val glow = remember { Animatable(0f) }
    LaunchedEffect(hand.taps) { if (hand.taps > 0) { wave.snapTo(0f); wave.animateTo(1f, tween(520, easing = LinearOutSlowInEasing)) } }
    LaunchedEffect(hand.ring) { if (hand.ring != null) { glow.snapTo(0f); glow.animateTo(1f, tween(380)) } }
    Canvas(modifier) {
        hand.ring?.let { r -> ring(r, glow.value) }
        val p = hand.at.value
        if (hand.shown.value > 0f) {
            val v = wave.value
            if (v < 1f) {
                drawCircle(Color(0xFFFFB347).copy(alpha = 0.45f * (1 - v)), (8 + 30 * v).dp.toPx(), p)
                drawCircle(Color(0xFFFF9A3C).copy(alpha = 0.9f * (1 - v)), (8 + 30 * v).dp.toPx(), p, style = Stroke(2.dp.toPx()))
            }
            hand(p, hand.press.value, hand.shown.value)
        }
    }
}

/** A light around [r], and the rest of the page is a little darker. */
private fun DrawScope.ring(r: Rect, a: Float) {
    val m = 7.dp.toPx() + 10.dp.toPx() * (1 - a)
    val b = Rect(r.left - m, r.top - m, r.right + m, r.bottom + m).intersect(Rect(3f, 3f, size.width - 3f, size.height - 3f))
    val round = CornerRadius(14.dp.toPx())
    val hole = Path().apply { addRoundRect(RoundRect(b, round)) }
    val all = Path().apply { addRect(Rect(Offset.Zero, size)) }
    drawPath(Path().apply { op(all, hole, PathOperation.Difference) }, Color(0xFF0B1530).copy(alpha = 0.38f * a))
    drawPath(hole, Color(0xFFFFB347).copy(alpha = a), style = Stroke(3.dp.toPx()))
}

private val HAND: Path by lazy {
    fun part(l: Float, t: Float, r: Float, b: Float, c: Float) = Path().apply { addRoundRect(RoundRect(l, t, r, b, CornerRadius(c))) }
    val thumb = Path().apply { addRoundRect(RoundRect(-7f, -14f, 7f, 16f, CornerRadius(7f))) }.apply { transform(androidx.compose.ui.graphics.Matrix().apply { translate(-13f, 50f); rotateZ(-38f) }) }
    listOf(part(-8f, -3f, 8f, 48f, 8f), part(7f, 25f, 19.5f, 52f, 6.2f), part(17.5f, 28f, 30f, 54f, 6.2f), part(28f, 33f, 39f, 56f, 5.5f), part(-9f, 38f, 39f, 78f, 14f), thumb)
        .reduce { a, b -> Path().apply { op(a, b, PathOperation.Union) } }
}

/** A glove that points at [p]. [press] = 1: it is on the glass, so its shadow is close. */
private fun DrawScope.hand(p: Offset, press: Float, alpha: Float) {
    val u = 0.82f * 1.dp.toPx() * (1.06f - 0.1f * press)
    fun draw(dx: Float, dy: Float, body: DrawScope.() -> Unit) = translate(p.x + dx, p.y + dy) { rotate(-24f, Offset.Zero) { scale(u, u, Offset.Zero) { body() } } }
    val lift = (1 - press) * 7f + 1.5f
    draw(lift * u, lift * 1.5f * u) { drawPath(HAND, Color(0xFF0B1530).copy(alpha = 0.26f * alpha)) }
    draw(0f, 0f) {
        drawPath(HAND, Glove.copy(alpha = alpha))
        drawPath(HAND, Ink.copy(alpha = alpha), style = Stroke(2.6f, join = StrokeJoin.Round))
        // Between the fingers.
        listOf(8f, 18.8f, 29.3f).forEach { x -> drawLine(Ink.copy(alpha = alpha), Offset(x, 40f), Offset(x, 52f), 2.2f, StrokeCap.Round) }
        drawRoundRect(Color(0xFFFFB347).copy(alpha = alpha), Offset(-7f, 74f), Size(44f, 15f), CornerRadius(5f))
        drawRoundRect(Ink.copy(alpha = alpha), Offset(-7f, 74f), Size(44f, 15f), CornerRadius(5f), style = Stroke(2.6f))
    }
}

internal fun DrawScope.battery(c: Color) {
    val r = CornerRadius(3.dp.toPx())
    drawRoundRect(c, Offset(0f, 0.5f), Size(size.width * 0.9f, size.height - 1f), r, style = Stroke(1.4.dp.toPx()))
    drawRoundRect(c, Offset(2.4.dp.toPx(), 2.6.dp.toPx()), Size(size.width * 0.55f, size.height - 5.2.dp.toPx()), CornerRadius(1.5.dp.toPx()))
    drawRoundRect(c, Offset(size.width * 0.94f, size.height * 0.32f), Size(size.width * 0.06f, size.height * 0.36f), CornerRadius(1.dp.toPx()))
}

/** A notification of the app. */
@Composable
internal fun NoteCard(title: String, text: String, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(extra.card).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        AppBadge(Modifier.size(34.dp))
        Column(Modifier.weight(1f)) {
            com.lockedin.morning.ui.theme.PicText(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
            if (text.isNotEmpty()) Text(text, color = extra.muted, style = MaterialTheme.typography.bodySmall)
        }
    }

/** The picture of the app: the sun over the hills. */
@Composable
internal fun AppBadge(modifier: Modifier) = Canvas(modifier.clip(RoundedCornerShape(30))) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF2F66B3), Color(0xFFFFC58C))))
    drawCircle(Color(0xFFFFE9B8), size.width * 0.2f, Offset(size.width * 0.5f, size.height * 0.52f))
    drawPath(Path().apply { moveTo(0f, size.height * 0.72f); quadraticTo(size.width * 0.35f, size.height * 0.48f, size.width, size.height * 0.74f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, Color(0xFF14213A))
}
