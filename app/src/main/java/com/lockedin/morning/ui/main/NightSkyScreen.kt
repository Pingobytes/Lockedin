package com.lockedin.morning.ui.main

import android.content.Context
import android.graphics.Paint
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.text.format.DateFormat
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.learn.NightSky
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** A direction: x to the east, y to the north, z up. */
private class V(val x: Float, val y: Float, val z: Float) {
    fun dot(o: V) = x * o.x + y * o.y + z * o.z
}

private fun v(p: NightSky.AltAz): V {
    val a = p.alt * PI / 180
    val z = p.az * PI / 180
    return V((cos(a) * sin(z)).toFloat(), (cos(a) * cos(z)).toFloat(), sin(a).toFloat())
}

private class Thing(val name: String, val at: NightSky.AltAz, val mag: Double, val color: Color, val planet: Boolean = false) { val dir = v(at) }
private class SkyNow(val things: List<Thing>, val moon: Thing, val lit: Float, val sun: V, val lines: List<Pair<String, List<V>>>, val best: Pair<NightSky.Figure, NightSky.AltAz>?)

/** Where you look: the middle of the map, what is to the right, what is up, and the angle from the middle to the edge. */
private class SkyLook(val right: V, val up: V, val front: V, val edge: Float)

private val TINT = mapOf('B' to Color(0xFFB7CBFF), 'A' to Color(0xFFE6EDFF), 'F' to Color(0xFFFFF8E9), 'G' to Color(0xFFFFEBA8), 'K' to Color(0xFFFFCB8C), 'M' to Color(0xFFFFA47A))
private val PLANET = mapOf("Mercury" to Color(0xFFC9C2B8), "Venus" to Color(0xFFFFF3C4), "Mars" to Color(0xFFFF8A65), "Jupiter" to Color(0xFFF2D3A8), "Saturn" to Color(0xFFE8CE7A))
private const val MOON = "Moon"

private fun sky(ms: Long, city: NightSky.City): SkyNow {
    val stars = NightSky.STARS.map { Thing(it.name, NightSky.star(it, ms, city), it.mag, TINT[it.type] ?: Color.White) }
    val planets = NightSky.PLANETS.map { p -> NightSky.planet(p, ms).let { Thing(p, NightSky.place(it, ms, city), it.mag, PLANET[p] ?: Color.White, planet = true) } }
    val moon = NightSky.moon(ms)
    val sun = NightSky.sun(ms)
    val at = stars.associateBy { it.name }
    val lines = NightSky.FIGURES.flatMap { f -> f.lines.map { l -> f.name to l.map { at.getValue(it.name).dir } } }
    return SkyNow(planets + stars.sortedBy { it.mag }, Thing(MOON, NightSky.place(moon.body, ms, city), -12.0, Color.White), moon.lit.toFloat(),
        v(NightSky.altAz(sun.ra, sun.dec, ms, city)), lines, NightSky.best(ms, city))
}

/** The place on the map, or null when it is not in view. [r] = the radius of the map. */
private fun project(d: V, look: SkyLook, r: Float, zoom: Float, pan: Offset): Offset? {
    val angle = acos(d.dot(look.front).coerceIn(-1f, 1f))
    if (angle > look.edge + 0.001f) return null
    val side = atan2(d.dot(look.up), d.dot(look.right))
    val k = angle / look.edge * r * zoom
    return Offset(r + pan.x + k * cos(side), r + pan.y - k * sin(side))
}

/** The Moon with its true phase. The lit side points along +x before [turn] (degrees, clockwise). */
private fun DrawScope.moonShape(at: Offset, r: Float, lit: Float, turn: Float) {
    drawCircle(Color(0xFF39415C), r, at)
    rotate(turn, at) {
        val path = Path().apply {
            arcTo(Rect(at.x - r, at.y - r, at.x + r, at.y + r), -90f, 180f, true)
            val w = r * abs(1 - 2 * lit)
            if (w > 0.5f) arcTo(Rect(at.x - w, at.y - r, at.x + w, at.y + r), 90f, if (lit > 0.5f) 180f else -180f, false)
            close()
        }
        drawPath(path, Color(0xFFF4F1DE))
    }
}

@Composable
private fun SkyMap(sky: SkyNow, look: SkyLook, pointing: Boolean, zoom: Float, pan: Offset, picked: String,
                onMove: (zoom: Float, pan: Offset, turn: Float) -> Unit, onPick: (String) -> Unit) {
    val latest by rememberUpdatedState(sky to look)
    val z by rememberUpdatedState(zoom)
    val p by rememberUpdatedState(pan)
    val move by rememberUpdatedState(onMove)
    val pick by rememberUpdatedState(onPick)
    val gold = tone.Gold
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    val up = sky.things.count { it.at.alt > 0 && (it.planet || it.mag < 2) }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f)
        .semantics { contentDescription = "Star map. $up bright stars and planets are up." }
        .pointerInput(Unit) {
            awaitEachGesture {
                val r = size.width / 2f
                val middle = Offset(r, r)
                val down = awaitFirstDown()
                // The corners stay free, so that the page can scroll there.
                if ((down.position - middle).getDistance() > r) return@awaitEachGesture
                var moved = false
                var far = Offset.Zero
                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) break
                    val shift = event.calculatePan()
                    val grow = event.calculateZoom()
                    far += shift
                    if (pressed.size > 1 || far.getDistance() > viewConfiguration.touchSlop) moved = true
                    if (!moved) continue
                    val nz = (z * grow).coerceIn(1f, 6f)
                    var turn = 0f
                    var np = p
                    if (nz > 1.01f) {
                        // Zoom around the fingers, and drag to move.
                        val c = event.calculateCentroid() - middle
                        if (c.x.isFinite()) np = c - (c - p) * (nz / z) + shift
                        val most = r * (nz - 1)
                        if (np.getDistance() > most) np *= most / np.getDistance()
                    } else {
                        np = Offset.Zero
                        val one = pressed.singleOrNull()
                        if (one != null) {
                            val a = one.previousPosition - middle
                            val b = one.position - middle
                            turn = atan2(-b.y, b.x) - atan2(-a.y, a.x)
                        }
                    }
                    move(nz, np, turn)
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
                if (!moved) {
                    val (s, l) = latest
                    val reach = 24.dp.toPx()
                    val near = (s.things + s.moon).filter { it.at.alt > 0 }.mapNotNull { t ->
                        val at = project(t.dir, l, r, z, p) ?: return@mapNotNull null
                        val d = (at - down.position).getDistance()
                        if (d > reach) null else t.name to d + t.mag.toFloat().coerceAtLeast(-2f) * 3.dp.toPx()
                    }.minByOrNull { it.second }
                    pick(near?.first.orEmpty())
                }
            }
        }) {
        val r = size.width / 2
        val disc = Path().apply { addOval(Rect(center, r)) }
        fun on(d: V) = project(d, look, r, zoom, pan)
        // A name that would lie on another name does not show. The brightest things come first.
        val used = ArrayList<Rect>()
        fun label(s: String, at: Offset, color: Color, big: Boolean = false) = drawIntoCanvas {
            paint.color = color.toArgb()
            paint.textSize = (if (big) 14.dp else 11.dp).toPx()
            paint.isFakeBoldText = big
            val half = paint.measureText(s) / 2
            val box = Rect(at.x - half, at.y - paint.textSize, at.x + half, at.y + 2.dp.toPx())
            if (!big && s != MOON && used.any { u -> u.overlaps(box) }) return@drawIntoCanvas
            used += box
            it.nativeCanvas.drawText(s, at.x, at.y, paint)
        }
        clipPath(disc) {
            drawCircle(Brush.radialGradient(listOf(Color(0xFF080F2A), Color(0xFF1B2A5C)), center, r), r, center)
            sky.lines.forEach { (name, line) ->
                val best = name == sky.best?.first?.name
                for (i in 1 until line.size) {
                    if (line[i].z < 0 || line[i - 1].z < 0) continue
                    val a = on(line[i - 1]) ?: continue
                    val b = on(line[i]) ?: continue
                    drawLine(if (best) gold.copy(alpha = 0.75f) else Color(0x557F9CE0), a, b, (if (best) 1.8f else 1.2f).dp.toPx(), StrokeCap.Round)
                }
            }
            sky.things.forEach { t ->
                if (t.at.alt <= 0) return@forEach
                val at = on(t.dir) ?: return@forEach
                if (t.planet) {
                    // Too faint to see without a telescope is still shown, but small.
                    drawCircle(t.color.copy(alpha = 0.25f), 8.dp.toPx(), at)
                    drawCircle(t.color, 4.dp.toPx(), at)
                    label(t.name, at + Offset(0f, 18.dp.toPx()), t.color)
                } else {
                    val size = (3.6 - t.mag * 0.7).toFloat().coerceIn(1.1f, 4.6f).dp.toPx()
                    if (t.mag < 1) drawCircle(t.color.copy(alpha = 0.18f), size * 2.4f, at)
                    drawCircle(t.color, size, at)
                    if ((if (zoom > 2) 2.6 else 1.0) > t.mag || t.name == "Polaris") label(t.name, at + Offset(0f, size + 12.dp.toPx()), Color(0xFFAFBEE8))
                }
                if (t.name == picked) drawCircle(gold, 11.dp.toPx(), at, style = Stroke(1.5.dp.toPx()))
            }
            if (sky.moon.at.alt > 0) on(sky.moon.dir)?.let { at ->
                // The lit side faces the Sun.
                val m = sky.moon.dir
                val s = sky.sun
                val d = m.dot(s)
                val tx = s.x - d * m.x; val ty = s.y - d * m.y; val tz = s.z - d * m.z
                val len = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-4f)
                val x = m.x + 0.02f * tx / len; val y = m.y + 0.02f * ty / len; val zz = m.z + 0.02f * tz / len
                val n = sqrt(x * x + y * y + zz * zz)
                val to = project(V(x / n, y / n, zz / n), SkyLook(look.right, look.up, look.front, PI.toFloat()), r, zoom, pan) ?: at
                moonShape(at, 9.dp.toPx(), sky.lit, (atan2(to.y - at.y, to.x - at.x) * 180 / PI).toFloat())
                label(MOON, at + Offset(0f, 22.dp.toPx()), Color(0xFFF4F1DE))
                if (picked == MOON) drawCircle(gold, 14.dp.toPx(), at, style = Stroke(1.5.dp.toPx()))
            }
            // When you point the phone, the horizon is a line in the picture.
            if (pointing) {
                var last: Offset? = null
                for (az in 0..360 step 5) {
                    val at = on(v(NightSky.AltAz(0.0, az.toDouble())))
                    val from = last
                    if (at != null && from != null) drawLine(Color(0xFF6F8A5A), from, at, 2.dp.toPx())
                    last = at
                }
            }
            listOf("N" to 0.0, "E" to 90.0, "S" to 180.0, "W" to 270.0).forEach { (s, az) ->
                val at = on(v(NightSky.AltAz(if (pointing) 0.0 else 7.0, az))) ?: return@forEach
                label(s, at + Offset(0f, 5.dp.toPx()), gold, big = true)
            }
        }
        drawCircle(Color(0xFF3B4C86), r - 1.dp.toPx(), center, style = Stroke(2.dp.toPx()))
        if (pointing) {
            drawCircle(gold.copy(alpha = 0.7f), 14.dp.toPx(), center, style = Stroke(1.dp.toPx()))
            drawCircle(gold.copy(alpha = 0.7f), 1.5.dp.toPx(), center)
        }
    }
}

/** Follows the direction of the back of the phone. */
@Composable
private fun rememberPointing(on: Boolean, city: NightSky.City, sm: SensorManager?, sensor: Sensor?): SkyLook? {
    var look by remember { mutableStateOf<SkyLook?>(null) }
    val view = LocalView.current
    LifecycleResumeEffect(on, city) {
        // The sensor gives magnetic north. The map uses true north.
        val off = GeomagneticField(city.lat.toFloat(), city.lon.toFloat(), 0f, System.currentTimeMillis()).declination * PI / 180
        val m = FloatArray(9)
        val smooth = FloatArray(9)
        var seen = false
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(m, e.values.copyOf(minOf(e.values.size, 4)))
                for (i in 0 until 9) smooth[i] = if (seen) smooth[i] * 0.8f + m[i] * 0.2f else m[i]
                seen = true
                fun axis(i: Int, sign: Float): V {
                    val x = smooth[i] * sign; val y = smooth[i + 3] * sign; val z = smooth[i + 6] * sign
                    val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-4f)
                    return V(((x * cos(off) + y * sin(off)) / len).toFloat(), ((y * cos(off) - x * sin(off)) / len).toFloat(), z / len)
                }
                val (right, up) = when (view.display?.rotation) {
                    Surface.ROTATION_90 -> axis(1, 1f) to axis(0, -1f)
                    Surface.ROTATION_180 -> axis(0, -1f) to axis(1, -1f)
                    Surface.ROTATION_270 -> axis(1, -1f) to axis(0, 1f)
                    else -> axis(0, 1f) to axis(1, 1f)
                }
                look = SkyLook(right, up, axis(2, -1f), (55 * PI / 180).toFloat())
            }
        }
        if (on && sensor != null) {
            sm?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            view.keepScreenOn = true
        }
        onPauseOrDispose { sm?.unregisterListener(listener); view.keepScreenOn = false; look = null }
    }
    return look
}

@Composable
fun NightSkyScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val saved = watch { App.settings.skyCity }
    val city = remember(saved) { NightSky.city(saved, ZoneId.systemDefault()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { now = System.currentTimeMillis(); delay(60_000 - now % 60_000) }
        }
    }
    var ahead by rememberSaveable { mutableFloatStateOf(0f) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var panX by rememberSaveable { mutableFloatStateOf(0f) }
    var panY by rememberSaveable { mutableFloatStateOf(0f) }
    var turn by rememberSaveable { mutableFloatStateOf(0f) }
    var picked by rememberSaveable { mutableStateOf("") }
    var pointing by rememberSaveable { mutableStateOf(false) }
    var cities by rememberSaveable { mutableStateOf(false) }

    val time = now + ahead.roundToInt() * 60_000L
    val sky = remember(time, city) { sky(time, city) }
    val sm = remember { ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val sensor = remember { sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: sm?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR) }
    val held = rememberPointing(pointing, city, sm, sensor)
    // Without a phone direction: the whole sky from below. Up is north until you turn it.
    val look = (if (pointing) held else null)
        ?: SkyLook(V(-cos(turn), sin(turn), 0f), V(sin(turn), cos(turn), 0f), V(0f, 0f, 1f), (PI / 2).toFloat())

    val h24 = DateFormat.is24HourFormat(ctx)
    val clock = remember(h24, city) { DateTimeFormatter.ofPattern(if (h24) "H:mm" else "h:mm a").withZone(ZoneId.of(city.zone)) }
    fun at(ms: Long) = clock.format(Instant.ofEpochMilli(ms))

    LifePage("Night sky", onBack) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SelectChip(city.name, true) { cities = true }
            Spacer(Modifier.weight(1f))
            Text(if (ahead < 1) "Now, ${at(time)}" else "At ${at(time)}", style = MaterialTheme.typography.titleMedium)
        }
        SkyMap(sky, look, pointing && held != null, zoom, Offset(panX, panY), picked, { z, p, t -> zoom = z; panX = p.x; panY = p.y; if (!pointing) turn -= t }) { picked = it }
        val chosen = if (picked == MOON) sky.moon else sky.things.firstOrNull { it.name == picked }
        Text(if (chosen == null) "Tap a star or a planet for its name. Pinch to zoom, drag to turn." else "${chosen.name}. ${NightSky.where(chosen.at)}",
            style = MaterialTheme.typography.bodyMedium, color = if (chosen == null) extra.muted else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Slider(ahead, { ahead = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Hours from now" }, valueRange = 0f..720f)
        Row(Modifier.fillMaxWidth()) {
            Text("Now", Modifier.weight(1f).clickable { ahead = 0f }.padding(vertical = 4.dp), color = extra.muted, style = MaterialTheme.typography.labelMedium)
            Text("+12 hours", color = extra.muted, style = MaterialTheme.typography.labelMedium)
        }
        GhostButton(if (pointing) "Show the whole sky" else "Point your phone") {
            pointing = !pointing
            zoom = 1f; panX = 0f; panY = 0f
        }
        if (pointing) Text(if (sensor == null) "This phone has no direction sensor. Use the map: hold it above you, with N to the north."
            else "Hold the phone up to the sky. If the direction looks wrong, move the phone in a figure 8.",
            color = if (sensor == null) tone.Gold else extra.muted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        Tonight(sky, city, now, time, ::at)
    }

    if (cities) AlertDialog(
        onDismissRequest = { cities = false }, title = { Text("Your city") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(NightSky.CITIES, key = { it.name }) { c ->
                    Text(c.name, Modifier.fillMaxWidth().clickable { App.settings.skyCity = c.name; cities = false }.padding(vertical = 14.dp),
                        color = if (c.name == city.name) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = { TextButton({ cities = false }) { Text("Close") } },
    )
}

@Composable
private fun Tonight(sky: SkyNow, city: NightSky.City, now: Long, time: Long, at: (Long) -> String) {
    val noon = remember(now, city) { NightSky.noon(now, city) }
    val facts by produceState<Pair<NightSky.Night, List<NightSky.Seen>>?>(null, noon, city) {
        value = withContext(Dispatchers.Default) { NightSky.night(noon, city).let { it to NightSky.planetsOf(it, noon, city) } }
    }
    val f = facts ?: return
    val (night, planets) = f
    SectionTitle("Tonight")
    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Sunset", color = extra.muted, style = MaterialTheme.typography.labelMedium)
                Text(night.sunset?.let(at) ?: "No sunset", style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f)) {
                Text("Dark from", color = extra.muted, style = MaterialTheme.typography.labelMedium)
                Text(night.dark?.let(at) ?: "Not fully dark", style = MaterialTheme.typography.titleLarge)
            }
        }
        night.sunrise?.let { Text("Sunrise at ${at(it)}", color = extra.muted, style = MaterialTheme.typography.bodySmall) }
    }
    val moon = remember(time) { NightSky.moon(time) }
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(56.dp).semantics { contentDescription = "${moon.name}, ${(moon.lit * 100).roundToInt()} percent lit" }) {
                // South of the equator you see the Moon the other way round.
                moonShape(center, size.width / 2, moon.lit.toFloat(), if (moon.waxing == (city.lat >= 0)) 0f else 180f)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(moon.name, style = MaterialTheme.typography.titleMedium)
                Text("${(moon.lit * 100).roundToInt()}% lit. ${NightSky.where(sky.moon.at)}", color = extra.muted)
            }
        }
    }
    AppCard(Modifier.fillMaxWidth()) {
        Text("Planets you can see", style = MaterialTheme.typography.titleMedium)
        if (planets.isEmpty()) Text("No planet is easy to see tonight.", color = extra.muted)
        planets.forEach { Text("${it.name}: ${at(it.from)} to ${at(it.to)}") }
    }
    // In daylight, show the best one for when it gets dark.
    val dark = remember(time, city) { NightSky.sun(time).let { NightSky.altAz(it.ra, it.dec, time, city).alt } < -6 }
    val later = night.dark ?: night.sunset?.plus(3_600_000L) ?: time
    val best = if (dark) sky.best else remember(later, city) { NightSky.best(later, city) }
    if (best != null) AppCard(Modifier.fillMaxWidth()) {
        Text(if (dark) "Find this: ${best.first.name}" else "Find this after dark: ${best.first.name}", style = MaterialTheme.typography.titleMedium)
        Text("${NightSky.where(best.second)} ${best.first.find}", color = extra.muted)
    }
}
