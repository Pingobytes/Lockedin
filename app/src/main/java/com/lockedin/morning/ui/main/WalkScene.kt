package com.lockedin.morning.ui.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone

/** A path over two hills. The walker is as far along it as you are in the walk. */
@Composable
fun WalkScene(progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "walk")
    val hill = tone.Mint; val sun = tone.Gold; val flag = tone.Rose
    val road = extra.muted; val me = androidx.compose.material3.MaterialTheme.colorScheme.primary
    Canvas(modifier.semantics { contentDescription = "Walking path, ${(progress.coerceIn(0f, 1f) * 100).toInt()} percent done" }) {
        val w = size.width; val h = size.height; val d = 1.dp.toPx()
        drawCircle(sun, h * 0.11f, Offset(w * 0.8f, h * 0.19f))
        fun land(y0: Float, c1: Float, c2: Float, y1: Float, alpha: Float) = drawPath(Path().apply {
            moveTo(0f, h * y0); cubicTo(w * 0.3f, h * c1, w * 0.65f, h * c2, w, h * y1); lineTo(w, h); lineTo(0f, h); close()
        }, hill.copy(alpha = alpha))
        land(0.62f, 0.2f, 0.75f, 0.42f, 0.16f)
        land(0.78f, 0.95f, 0.45f, 0.66f, 0.2f)
        val path = Path().apply { moveTo(w * 0.05f, h * 0.9f); cubicTo(w * 0.35f, h * 0.55f, w * 0.6f, h * 1.02f, w * 0.93f, h * 0.7f) }
        drawPath(path, road.copy(alpha = 0.6f), style = Stroke(3 * d, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * d, 8 * d))))
        val measure = PathMeasure().apply { setPath(path, false) }
        val walked = Path()
        measure.getSegment(0f, measure.length * p, walked, true)
        drawPath(walked, me, style = Stroke(4 * d, cap = StrokeCap.Round))
        // The flag at the end.
        val end = Offset(w * 0.93f, h * 0.7f); val top = end.y - h * 0.34f
        drawLine(road, end, Offset(end.x, top), 2.5f * d, StrokeCap.Round)
        drawPath(Path().apply { moveTo(end.x, top); lineTo(end.x + h * 0.16f, top + h * 0.07f); lineTo(end.x, top + h * 0.14f); close() }, flag)
        // The walker.
        val at = measure.getPosition(measure.length * p)
        val u = h * 0.01f
        fun limb(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(me, Offset(at.x + x1 * u, at.y + y1 * u), Offset(at.x + x2 * u, at.y + y2 * u), 4.5f * u, StrokeCap.Round)
        limb(0f, -14f, -7f, -2f); limb(0f, -14f, 6f, -8f); limb(6f, -8f, 8f, -2f)
        limb(0f, -14f, 2f, -28f)
        limb(2f, -26f, -7f, -18f); limb(2f, -26f, 10f, -19f)
        drawCircle(me, 6f * u, Offset(at.x + 4f * u, at.y - 37f * u))
    }
}
