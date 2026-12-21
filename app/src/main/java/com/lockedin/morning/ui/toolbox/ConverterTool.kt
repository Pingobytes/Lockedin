package com.lockedin.morning.ui.toolbox

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Units
import com.lockedin.morning.learn.shortNumber
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

/** A picture for each kind. The level moves with the size of the number (by its count of digits). */
@Composable
private fun UnitScene(kind: Units.Kind, value: Double) {
    // Temperature uses a straight scale from -40 to 120 °C.
    val to = if (kind == Units.Kind.Temperature) ((value + 40) / 160).toFloat() else (log10(abs(value) + 1) / 7).toFloat()
    val level by animateFloatAsState(to.coerceIn(0f, 1f), tween(500), label = "level")
    val sky = tone.Sky; val gold = tone.Gold; val rose = tone.Rose; val mint = tone.Mint; val ink = MaterialTheme.colorScheme.onSurface; val track = extra.stroke
    Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = "${kind.label} picture" }) {
        val w = size.width
        val h = size.height
        val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
        when (kind) {
            Units.Kind.Length -> {
                drawRoundRect(gold.copy(alpha = 0.3f), Offset(0f, h * 0.35f), Size(w, h * 0.35f), CornerRadius(8.dp.toPx()))
                for (i in 1..39) drawLine(ink, Offset(w * i / 40, h * 0.35f), Offset(w * i / 40, h * (if (i % 5 == 0) 0.55f else 0.45f)), 1.5.dp.toPx())
                val x = w * (0.02f + 0.96f * level)
                drawLine(rose, Offset(x, h * 0.15f), Offset(x, h * 0.85f), 4.dp.toPx(), StrokeCap.Round)
            }
            Units.Kind.Weight -> {
                val mid = Offset(w / 2, h * 0.9f)
                val r = h * 0.75f
                drawArc(track, 180f, 180f, false, Offset(mid.x - r, mid.y - r), Size(2 * r, 2 * r), style = Stroke(12.dp.toPx()))
                drawArc(mint, 180f, 180f * level, false, Offset(mid.x - r, mid.y - r), Size(2 * r, 2 * r), style = Stroke(12.dp.toPx()))
                val a = PI * (1 + level)
                drawLine(ink, mid, Offset(mid.x + r * 0.8f * cos(a).toFloat(), mid.y + r * 0.8f * sin(a).toFloat()), 5.dp.toPx(), StrokeCap.Round)
                drawCircle(ink, 7.dp.toPx(), mid)
            }
            Units.Kind.Temperature -> {
                val x = w / 2
                val wide = 18.dp.toPx()
                drawRoundRect(track, Offset(x - wide / 2, 4.dp.toPx()), Size(wide, h * 0.75f), CornerRadius(wide / 2))
                val c = if (value < 10) sky else rose
                val tall = h * 0.68f * level
                drawRect(c, Offset(x - wide / 4, h * 0.75f - tall), Size(wide / 2, tall + h * 0.05f))
                drawCircle(c, wide * 0.85f, Offset(x, h - wide))
                for (i in 0..8) drawLine(ink.copy(alpha = 0.5f), Offset(x + wide, h * 0.75f - h * 0.68f * i / 8), Offset(x + wide * 1.6f, h * 0.75f - h * 0.68f * i / 8), 2.dp.toPx())
            }
            Units.Kind.Volume -> {
                val left = w / 2 - h * 0.4f
                val wide = h * 0.8f
                val tall = (h - 8.dp.toPx()) * level
                drawRect(sky.copy(alpha = 0.6f), Offset(left, h - 4.dp.toPx() - tall), Size(wide, tall))
                drawPath(Path().apply { moveTo(left, 4.dp.toPx()); lineTo(left, h - 2.dp.toPx()); lineTo(left + wide, h - 2.dp.toPx()); lineTo(left + wide, 4.dp.toPx()) }, ink, style = line)
                for (i in 1..4) drawLine(ink, Offset(left + wide * 0.7f, h - h * i / 5), Offset(left + wide, h - h * i / 5), 2.dp.toPx())
            }
            Units.Kind.Speed -> {
                val y = h * 0.75f
                drawLine(track, Offset(0f, y), Offset(w, y), 6.dp.toPx(), StrokeCap.Round)
                val x = w * (0.2f + 0.65f * level)
                for (i in 0..2) drawLine(sky.copy(alpha = 0.7f), Offset(x - h * (0.6f + level), y - h * (0.18f + i * 0.14f)), Offset(x - h * 0.35f, y - h * (0.18f + i * 0.14f)), 4.dp.toPx(), StrokeCap.Round)
                drawRoundRect(gold, Offset(x - h * 0.3f, y - h * 0.38f), Size(h * 0.7f, h * 0.24f), CornerRadius(h * 0.1f))
                for (d in listOf(-0.15f, 0.25f)) drawCircle(ink, h * 0.09f, Offset(x + h * d, y - h * 0.11f))
            }
            Units.Kind.Data -> {
                val cell = w / 20
                for (i in 0 until 60) drawRoundRect(if (i < (level * 60).toInt()) mint else track,
                    Offset(cell * (i % 20) + 2.dp.toPx(), h * 0.15f + (i / 20) * h * 0.26f), Size(cell - 4.dp.toPx(), h * 0.2f), CornerRadius(3.dp.toPx()))
            }
        }
    }
}

@Composable
internal fun ColumnScope.ConverterTool() {
    var k by rememberSaveable { mutableIntStateOf(0) }
    val kind = Units.Kind.values()[k]
    var from by rememberSaveable { mutableIntStateOf(2) }
    var to by rememberSaveable { mutableIntStateOf(5) }
    var text by rememberSaveable { mutableStateOf("1") }
    // Which field you typed in: the other one is worked out.
    var side by rememberSaveable { mutableIntStateOf(0) }
    Chips(Units.Kind.values().map { it.label }, k) {
        k = it
        val (a, b) = listOf(2 to 5, 2 to 5, 0 to 1, 1 to 4, 0 to 1, 3 to 4)[it]
        from = a; to = b; text = "1"; side = 0
    }
    val a = kind.units[from]
    val b = kind.units[to]
    val typed = typedNumber(text)
    val first = if (side == 0) text else typed?.let { shortNumber(Units.convert(it, b, a)) } ?: ""
    val second = if (side == 1) text else typed?.let { shortNumber(Units.convert(it, a, b)) } ?: ""
    val base = typedNumber(first)?.let { it * a.factor + a.offset } ?: 0.0
    UnitScene(kind, base)
    DecimalField(first, a.name) { text = it; side = 0 }
    Chips(kind.units.map { it.name }, from) { from = it }
    // Not every number keyboard has a minus key.
    if (kind == Units.Kind.Temperature) TextButton({ text = if (text.startsWith("-")) text.drop(1) else "-$text" }) { Text("Plus or minus (±)") }
    SectionTitle("is")
    DecimalField(second, b.name) { text = it; side = 1 }
    Chips(kind.units.map { it.name }, to) { to = it }
    if (first.isNotEmpty() && second.isNotEmpty()) Text("$first ${a.name} = $second ${b.name}", style = MaterialTheme.typography.titleMedium)
}
