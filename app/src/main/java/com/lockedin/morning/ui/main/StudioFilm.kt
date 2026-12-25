package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Studio
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import kotlin.math.*
import kotlinx.coroutines.delay

private val ice = Color(0xFFE4F3FF)
private val sea = Color(0xFF5CEACA)
private val melon = Color(0xFFFFBB77)
private val periwinkle = Color(0xFF9695FF)
private val accents = arrayOf(sea, melon, periwinkle, ice)
private val ink = Color(0xFF152151)

private fun DrawScope.tile(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float = 6f) =
    drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r))

private fun DrawScope.pen(a: Float, b: Float, x: Float, y: Float, c: Color, width: Float = 3f) =
    drawLine(c, Offset(a, b), Offset(x, y), width, StrokeCap.Round)

@Composable
internal fun StudioMark(modifier: Modifier) =
    Canvas(modifier) {
        val z = size.minDimension / 80
        scale(z, z, Offset.Zero) {
            rotate(-16f, Offset(40f, 40f)) {
                tile(6f, 13f, 54f, 44f, periwinkle, 11f)
                tile(12f, 21f, 56f, 44f, sea, 11f)
            }
            rotate(8f, Offset(40f, 40f)) {
                tile(17f, 20f, 56f, 44f, ice, 11f)
                drawPath(
                    Path().apply {
                        moveTo(39f, 32f)
                        lineTo(55f, 42f)
                        lineTo(39f, 52f)
                        close()
                    },
                    ink,
                )
            }
            drawCircle(melon, 5f, Offset(65f, 10f))
        }
    }

/** All coordinates are in a 320 by 128 stage. Time is read during draw, not by the library. */
private fun DrawScope.render(kind: Studio.Kind, step: Int, count: Int, progress: Float) {
    val t = progress.coerceIn(0f, 1f)
    fun ease(offset: Float): Float {
        val x = ((t - offset) / .42f).coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }
    val accent = accents[step % accents.size]
    repeat(16) { i ->
        val x = 10f + (i * 71 % 301)
        val y = 9f + (i * 43 % 103)
        drawCircle(
            ice.copy(alpha = .4f),
            if (i % 4 == 0) 2.1f else 1.2f,
            Offset(x, y + 2f * sin(t * 6.28f + i)),
        )
    }
    drawOval(Color(0x55040E35), Offset(88f, 110f), Size(144f, 12f))
    when (kind) {
        Studio.Kind.SOLVE -> {
            tile(84f, 12f, 152f, 100f, ice, 14f)
            tile(94f, 22f, 132f, 80f, ink, 9f)
            repeat(4) { i ->
                pen(106f, 36f + i * 17f, 214f, 36f + i * 17f, ice.copy(alpha = .13f), 1f)
            }
            repeat(count) { i ->
                val h =
                    (24f + 11f * i) *
                        when {
                            i < step -> 1f
                            i == step -> ease(.04f)
                            else -> .12f
                        }
                tile(107f + i * 28f, 94f - h, 18f, h, if (i == step) accent else periwinkle, 4f)
            }
            val p = ease(.22f)
            drawCircle(melon, 15f, Offset(234f, 87f - 26f * p))
            pen(227f, 87f - 26f * p, 241f, 87f - 26f * p, ink)
            pen(234f, 80f - 26f * p, 234f, 94f - 26f * p, ink)
        }
        Studio.Kind.SPRINT -> {
            tile(151f, 4f, 18f, 12f, melon)
            drawCircle(ice, 52f, center)
            drawCircle(ink, 45f, center)
            repeat(30) { i ->
                rotate(i * 12f) { pen(160f, 24f, 160f, if (i % 5 == 0) 30f else 26f, ice, 1.6f) }
            }
            val fraction = (step + ease(.15f)) / count
            drawArc(
                sea,
                -90f,
                fraction * 360f,
                false,
                Offset(128f, 32f),
                Size(64f, 64f),
                style = Stroke(5f, cap = StrokeCap.Round),
            )
            rotate(fraction * 360f) { pen(160f, 64f, 160f, 37f, melon, 4f) }
            drawCircle(melon, 5f)
        }
        Studio.Kind.CHECK -> {
            tile(106f, 12f, 108f, 102f, periwinkle, 10f)
            tile(112f, 17f, 96f, 90f, ice, 7f)
            tile(141f, 7f, 38f, 13f, melon)
            repeat(4) { i ->
                val y = 29f + i * 19f
                tile(122f, y, 13f, 13f, if (i <= step) ink else periwinkle, 3f)
                val f =
                    when {
                        i < step -> 1f
                        i == step -> ease(.12f)
                        else -> 0f
                    }
                if (f > 0) {
                    pen(125f, y + 6, 128f, y + 9, sea, 2f)
                    pen(128f, y + 9, 128f + 7 * f, y + 9 - 9 * f, sea, 2f)
                }
                tile(
                    143f,
                    y + 4,
                    if (i % 2 == 0) 53f else 40f,
                    5f,
                    if (i <= step) ink else periwinkle,
                )
            }
        }
        Studio.Kind.WRITE -> {
            rotate(-7f) { tile(100f, 18f, 120f, 94f, periwinkle, 10f) }
            tile(104f, 14f, 114f, 96f, ice, 10f)
            tile(116f, 27f, 52f, 7f, ink)
            repeat(6) { i ->
                val f =
                    if (i / 2 < step) 1f else if (i / 2 == step) ease(.06f + .32f * (i % 2)) else 0f
                tile(116f, 44f + i * 9, 86f, 4f, periwinkle.copy(alpha = .25f))
                if (f > 0) tile(116f, 44f + i * 9, (if (i % 2 == 0) 86 else 58) * f, 4f, ink)
            }
            val x = 117f + if (t < .41f) 86 * ease(.06f) else 58 * ease(.38f)
            val y = 44f + step * 18f + if (t < .41f) 0f else 9f
            pen(x, y, x + 31, y - 42, melon, 10f)
            pen(x, y, x + 4, y - 5, ink, 5f)
        }
        Studio.Kind.QUIZ -> {
            repeat(3) { i ->
                val x = 65f + 65 * i
                val y = 31f - if (i == step) ease(.04f) * 13 else 0f
                tile(x, y + 5, 58f, 76f, periwinkle, 10f)
                tile(x, y, 58f, 76f, if (i == step) sea else ice, 10f)
                if (i == 0) {
                    drawArc(
                        ink,
                        190f,
                        250f,
                        false,
                        Offset(x + 18, y + 18),
                        Size(22f, 20f),
                        style = Stroke(4f, cap = StrokeCap.Round),
                    )
                    pen(x + 30, y + 38, x + 30, y + 44, ink)
                    drawCircle(ink, 2.8f, Offset(x + 30, y + 53))
                } else if (i == 1) {
                    pen(x + 14, y + 38, x + 25, y + 49, ink, 5f)
                    pen(x + 25, y + 49, x + 44, y + 26, ink, 5f)
                } else
                    repeat(3) { j ->
                        tile(x + 12, y + 25 + j * 11, if (j == 2) 21f else 34f, 5f, ink)
                    }
            }
        }
    }
}

@Composable
internal fun StudioFilm(
    t: Studio.Tool,
    inputs: List<String> = t.example,
    onEnd: () -> Unit = {},
    close: () -> Unit,
) {
    val finished by rememberUpdatedState(onEnd)
    val base = inputs.firstOrNull()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
    val km = inputs.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
    val race = t.id == "solve-running-pace" && base in 0.01..10000.0 && km in 0.001..10000.0
    var speed by rememberSaveable(t.id) { mutableFloatStateOf(1f) }
    val values =
        remember(inputs, speed) {
            if (race)
                listOf(
                    (base / speed)
                        .toBigDecimal()
                        .setScale(3, java.math.RoundingMode.HALF_UP)
                        .stripTrailingZeros()
                        .toPlainString(),
                    inputs[1],
                )
            else inputs
        }
    val scenes = remember(t, values) { t.scenes(values) }
    val ends = remember(scenes) { t.timeline(scenes) }
    val length = ends.last()
    var at by rememberSaveable { mutableLongStateOf(0L) }
    var playing by rememberSaveable { mutableStateOf(true) }
    val prefs = remember { com.lockedin.morning.App.ctx.getSharedPreferences("studio", 0) }
    var rate by remember { mutableIntStateOf(prefs.getInt("rate", 2).coerceIn(1, 4)) }
    val life by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val still = LowMotion.current
    LaunchedEffect(playing, rate, life, still, length) {
        at = at.coerceIn(0L, length)
        if (!playing || life != Lifecycle.State.RESUMED) return@LaunchedEffect
        val start = Time.elapsed()
        val offset = at
        while (at < length) {
            delay(if (still) 200L else 40L)
            at = (offset + (Time.elapsed() - start) * rate / 2).coerceAtMost(length)
        }
        playing = false
        finished()
    }
    val complete by remember(length) { derivedStateOf { at == length } }
    val seconds by remember(length) { derivedStateOf { ((length - at + 999) / 1000).toInt() } }
    val stage by
        remember(ends) {
            derivedStateOf { ends.indexOfLast { it <= at }.coerceAtMost(scenes.lastIndex) }
        }
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(ink, Color(0xFF293776))))
            .padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "WALKTHROUGH     ${stage+1} / ${scenes.size}",
                color = sea,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(Time.clock(seconds), color = ice, style = MaterialTheme.typography.labelMedium)
        }
        Canvas(Modifier.fillMaxWidth().aspectRatio(2.5f)) {
            val z = size.width / 320
            scale(z, z, Offset.Zero) {
                // The animation stage uses its own centre, independent of screen density.
                inset(0f, 0f, size.width - 320f, size.height - 128f) {
                    if (race)
                        raceScene(
                            km,
                            base,
                            speed.toDouble(),
                            if (still) 1.0 else at.toDouble() / length,
                        )
                    else
                        render(
                            t.kind,
                            stage,
                            scenes.size,
                            if (still) 1f
                            else (at - ends[stage]).toFloat() / (ends[stage + 1] - ends[stage]),
                        )
                }
            }
        }
        if (race) {
            Text(
                "$km km · finish ${Time.clock((base*60/speed).roundToInt())} · ${(km*600*speed/base).roundToInt()/10.0} km/h",
                color = sea,
            )
            Slider(speed, { speed = it }, valueRange = 0.5f..2f, steps = 29)
            Text(
                "Orange runs at your original pace. Mint runs at ${(speed*100).roundToInt()}%.",
                color = ice,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            scenes[stage],
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.heightIn(min = 50.dp),
        )
        FilmScrubber(length, { at }) {
            playing = false
            at = it
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    if (at == length) at = 0
                    playing = !playing
                }
            ) {
                Text(
                    if (playing) "Pause" else if (complete) "Replay" else "Play",
                    color = Color.White,
                )
            }
            TextButton(
                onClick = {
                    rate = rate % 4 + 1
                    prefs.edit().putInt("rate", rate).apply()
                }
            ) {
                Text(
                    when (rate) {
                        1 -> "0.5×"
                        2 -> "1×"
                        3 -> "1.5×"
                        else -> "2×"
                    },
                    color = sea,
                )
            }
            TextButton(onClick = close) { Text("Close", color = Color.White) }
        }
    }
}

// Read the high-frequency clock inside the slider and drawing pass. Captions only change at cuts.
@Composable
private fun FilmScrubber(duration: Long, position: () -> Long, seek: (Long) -> Unit) {
    Slider(
        value = position().toFloat(),
        onValueChange = { seek(it.toLong()) },
        valueRange = 0f..duration.toFloat(),
        colors =
            androidx.compose.material3.SliderDefaults.colors(
                thumbColor = sea,
                activeTrackColor = sea,
                inactiveTrackColor = periwinkle,
            ),
    )
}

private fun DrawScope.raceScene(km: Double, base: Double, speed: Double, fraction: Double) {
    val seconds = base * 60 * fraction * 2
    for (i in 0..1) {
        val y = 54f + i * 60f
        val c = if (i == 0) melon else sea
        val mins = if (i == 0) base else base / speed
        val progress =
            (com.lockedin.morning.learn.Workflows.paceDistance(km, mins, seconds) / km).toFloat()
        val x = 18f + 281f * progress
        pen(12f, y, 307f, y, ice.copy(alpha = .24f), 1f)
        for (j in 0..10) pen(
            18f + j * 28.1f,
            y - 4f,
            18f + j * 28.1f,
            y + 2f,
            ice.copy(alpha = .36f),
            1f,
        )
        for (j in 1..6) {
            val earlier =
                com.lockedin.morning.learn.Workflows.paceDistance(
                    km,
                    mins,
                    seconds - j * base * 1.7,
                )
            drawCircle(
                c.copy(alpha = (7 - j) * .08f),
                3f,
                Offset(18f + 281f * (earlier / km).toFloat(), y - 10f),
            )
        }
        val stride = sin(progress * PI * 24).toFloat()
        val hip = y - 16f - abs(stride) * 2
        drawCircle(c, 4.7f, Offset(x + 4f, hip - 19f))
        pen(x, hip, x + 3f, hip - 12f, c, 5f)
        for (side in listOf(-1f, 1f)) {
            val a = stride * side
            pen(x, hip, x + 6 * a + 2f, hip + 7f, c)
            pen(x + 6 * a + 2f, hip + 7f, x + 10 * a - 1f, y - 1f, c)
            pen(x + 3f, hip - 11f, x - 6 * a + 2, hip - 6f, c)
            pen(x - 6 * a + 2, hip - 6f, x - 10 * a + 5f, hip - 10f, c)
        }
    }
    for (j in 0..22) tile(302f + (j % 2) * 4, 5f + j * 5, 4f, 5f, ice, 0f)
}
