package com.lockedin.morning.ui.toolbox

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lockedin.morning.App
import com.lockedin.morning.learn.Bearing
import com.lockedin.morning.learn.Spirit
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Listens to [sensor] while the page is in front. */
@Composable
private fun Sense(sm: SensorManager?, sensor: Sensor?, onAccuracy: (Int) -> Unit = {}, on: (FloatArray) -> Unit) {
    LifecycleResumeEffect(sensor) {
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) = on(e.values)
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = onAccuracy(accuracy)
        }
        if (sensor != null) sm?.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { sm?.unregisterListener(l) }
    }
}

@Composable
private fun rememberSensors(): SensorManager? {
    val ctx = LocalContext.current
    return remember { ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
}

@Composable
private fun Bubble(x: Float, y: Float, level: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface; val stroke = extra.stroke; val color = if (level) tone.Mint else tone.Gold
    Canvas(Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f)
        .semantics { contentDescription = if (level) "Level" else "Bubble off the middle" }) {
        val r = size.width / 2 - 3.dp.toPx()
        drawCircle(color.copy(alpha = 0.12f), r, center)
        drawCircle(stroke, r, center, style = Stroke(5.dp.toPx()))
        for (k in listOf(0.22f, 0.55f)) drawCircle(stroke, r * k, center, style = Stroke(1.5.dp.toPx()))
        drawLine(stroke, Offset(center.x - r, center.y), Offset(center.x + r, center.y), 1.5.dp.toPx())
        drawLine(stroke, Offset(center.x, center.y - r), Offset(center.x, center.y + r), 1.5.dp.toPx())
        // 20 degrees moves the bubble to the edge.
        var dx = x / 20f; var dy = -y / 20f
        val len = hypot(dx, dy)
        if (len > 1f) { dx /= len; dy /= len }
        val b = r * 0.18f
        val at = Offset(center.x + dx * (r - b), center.y + dy * (r - b))
        drawCircle(color.copy(alpha = 0.75f), b, at)
        drawCircle(ink, b, at, style = Stroke(2.dp.toPx()))
        drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f), b * 0.22f, Offset(at.x - b * 0.35f, at.y - b * 0.35f))
    }
}

@Composable
internal fun ColumnScope.LevelTool() {
    val sm = rememberSensors()
    val sensor = remember { sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    if (sensor == null) { Text("This phone has no tilt sensor, so the level cannot work.", color = extra.muted); return }
    var gx by remember { mutableFloatStateOf(0f) }
    var gy by remember { mutableFloatStateOf(0f) }
    var gz by remember { mutableFloatStateOf(9.8f) }
    Sense(sm, sensor) { v -> gx += (v[0] - gx) * 0.2f; gy += (v[1] - gy) * 0.2f; gz += (v[2] - gz) * 0.2f }
    KeepAwake(true)
    val quarter = when (LocalView.current.display?.rotation) { Surface.ROTATION_90 -> 1; Surface.ROTATION_180 -> 2; Surface.ROTATION_270 -> 3; else -> 0 }
    val zero = watch { Spirit.read(App.settings.toolLevelZero) }
    val raw = Spirit.tilt(gx, gy, gz)
    val (x, y) = Spirit.onScreen(raw.first - zero.first, raw.second - zero.second, quarter)
    val level = Spirit.isLevel(x, y)

    Bubble(x, y, level)
    Text(if (level) "Level" else "Not level", style = MaterialTheme.typography.titleLarge, color = if (level) tone.Mint else extra.muted)
    Row(Modifier.fillMaxWidth()) {
        listOf("Left to right" to x, "Bottom to top" to y).forEach { (name, v) ->
            com.lockedin.morning.ui.theme.Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("%.1f°".format(v), style = MaterialTheme.typography.headlineMedium.copy(fontSize = fixedSp(32.dp), lineHeight = fixedSp(38.dp), fontFeatureSettings = "tnum"))
                Text(name, color = extra.muted, textAlign = TextAlign.Center)
            }
        }
    }
    BigButton("Set this as level") { App.settings.toolLevelZero = Spirit.write(raw.first, raw.second) }
    if (zero != 0f to 0f) GhostButton("Remove my setting") { App.settings.toolLevelZero = "" }
    Text("Put the phone flat on the surface. To set it, use a surface that you know is level.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

@Composable
private fun Rose(heading: Float) {
    val ink = MaterialTheme.colorScheme.onSurface; val stroke = extra.stroke; val red = tone.Rose; val gold = tone.Gold
    Canvas(Modifier.widthIn(max = 310.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "Compass rose" }) {
        val r = size.width / 2 - 3.dp.toPx()
        val c = center
        drawCircle(stroke, r, c, style = Stroke(5.dp.toPx()))
        rotate(-heading) {
            for (i in 0 until 72) rotate(i * 5f) {
                drawLine(if (i % 6 == 0) ink else stroke, Offset(c.x, c.y - r * 0.96f), Offset(c.x, c.y - r * (if (i % 6 == 0) 0.86f else 0.91f)), 2.dp.toPx())
            }
            // Eight points: the four short ones first.
            for ((deg, len) in listOf(45f to 0.42f, 135f to 0.42f, 225f to 0.42f, 315f to 0.42f, 90f to 0.64f, 180f to 0.64f, 270f to 0.64f, 0f to 0.64f)) rotate(deg) {
                val tip = Path().apply { moveTo(c.x, c.y - r * len); lineTo(c.x + r * 0.09f, c.y); lineTo(c.x - r * 0.09f, c.y); close() }
                val color = if (deg == 0f) red else gold
                drawPath(tip, color.copy(alpha = 0.3f))
                drawPath(tip, color, style = Stroke(2.dp.toPx()))
            }
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; textSize = r * 0.15f; typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            listOf("N", "E", "S", "W").forEachIndexed { i, s ->
                rotate(i * 90f) {
                    paint.color = (if (i == 0) red else ink).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(s, c.x, c.y - r * 0.69f, paint)
                }
            }
        }
        drawCircle(ink, 6.dp.toPx(), c)
        // The mark at the top: the way the phone points.
        drawLine(ink, Offset(c.x, 0f), Offset(c.x, r * 0.2f), 4.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
internal fun ColumnScope.CompassTool() {
    val sm = rememberSensors()
    val sensor = remember { sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: sm?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR) }
    if (sensor == null) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Rose(0f) }
        Text("This phone has no compass sensor, so the compass cannot work. The other tools still do.", color = extra.muted, textAlign = TextAlign.Center)
        return
    }
    var heading by remember { mutableFloatStateOf(0f) }
    var seen by remember { mutableStateOf(false) }
    var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    val view = LocalView.current
    val matrix = remember { FloatArray(9) }
    val turned = remember { FloatArray(9) }
    val out = remember { FloatArray(3) }
    Sense(sm, sensor, { accuracy = it }) { v ->
        SensorManager.getRotationMatrixFromVector(matrix, v.copyOf(minOf(v.size, 4)))
        val (ax, ay) = when (view.display?.rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(matrix, ax, ay, turned)
        SensorManager.getOrientation(turned, out)
        val deg = Math.toDegrees(out[0].toDouble()).toFloat()
        heading = if (seen) Bearing.ease(heading, deg, 0.25f) else deg
        seen = true
    }
    KeepAwake(true)
    val deg = Bearing.wrap(heading)
    Text(if (seen) "${deg.roundToInt() % 360}° ${Bearing.name(deg)}" else "Looking for north…",
        style = MaterialTheme.typography.headlineMedium.copy(fontSize = fixedSp(30.dp), lineHeight = fixedSp(36.dp), fontFeatureSettings = "tnum"), textAlign = TextAlign.Center)
    Rose(heading)
    if (accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW)
        Text("The sensor is not sure. Move the phone in a figure 8.", color = tone.Gold, textAlign = TextAlign.Center)
    Text("This is magnetic north, not true north. Hold the phone flat, away from metal and magnets.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}
