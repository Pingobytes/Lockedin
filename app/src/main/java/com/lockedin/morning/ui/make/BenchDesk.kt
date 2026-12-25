package com.lockedin.morning.ui.make

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.PictureFiles
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.make.Bench
import com.lockedin.morning.learn.make.Bench.Put
import com.lockedin.morning.learn.make.Bench.V3
import com.lockedin.morning.learn.make.Geo
import com.lockedin.morning.learn.puzzle.Pt
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DLink
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.puzzle.Verdict
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.BigButton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val paper = Color(0xfffbf6ea)
private val ink = Color(0xff26324a)
private val card = Color(0xffc9a26d)
private val hot = Color(0xffd9583b)
private val cool = Color(0xff2f6fb5)
private val leaf = Color(0xff3b8f5a)

internal val BENCH_TABS = listOf("Plan", "Fold", "Lens", "Colours", "Icon", "Perspective", "Cutting", "Assembly", "Circuit", "Prototype", "Pattern", "Scale", "Signs", "Negative space", "Clearance")

@Composable
internal fun BenchDesk(tab: String) =
    when (tab) {
        "Plan" -> Plan()
        "Fold" -> Folding()
        "Lens" -> Lens()
        "Colours" -> Colours()
        "Icon" -> Icon()
        "Perspective" -> Perspective()
        "Cutting" -> Cutting()
        "Assembly" -> Assembly()
        "Circuit" -> CircuitTrace()
        "Prototype" -> Prototypes()
        "Pattern" -> Pattern()
        "Scale" -> Scale()
        "Signs" -> Signs()
        "Negative space" -> Negative()
        else -> Clearance()
    }

@Composable
private fun board(says: String, ratio: Float = 1f, color: Color = paper) = Modifier.fillMaxWidth().aspectRatio(ratio).clip(MaterialTheme.shapes.medium).background(color).semantics { contentDescription = says }

private fun path(l: List<Offset>, close: Boolean = true) = Path().apply { if (l.isEmpty()) return@apply; moveTo(l[0].x, l[0].y); l.drop(1).forEach { lineTo(it.x, it.y) }; if (close) close() }

@Composable
private fun Plan() {
    var pts by remember { mutableStateOf(emptyList<Pt>()) }
    var done by remember { mutableStateOf(false) }
    var known by remember { mutableIntStateOf(0) }
    var length by rememberSaveable { mutableStateOf("4") }
    val m = rememberTextMeasurer()
    DText(if (!done) "Tap the corners of your sketch in order. Then close the shape." else "Tap the side that you measured. Type its length.")
    val l = length.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    Canvas(board("Sketch with ${pts.size} corners").pointerInput(done) {
        detectTapGestures { o ->
            val p = Pt(o.x * 100.0 / size.width, o.y * 100.0 / size.height)
            if (!done) pts = pts + p else known = pts.indices.minBy { i -> val a = pts[i]; val b = pts[(i + 1) % pts.size]; Pt((a.x + b.x) / 2, (a.y + b.y) / 2).to(p) }
        }
    }) {
        val k = size.width / 100
        val q = pts.map { Offset((it.x * k).toFloat(), (it.y * k).toFloat()) }
        for (i in 1..9) { drawLine(cool.copy(alpha = .12f), Offset(i * 10 * k, 0f), Offset(i * 10 * k, size.height), 2f); drawLine(cool.copy(alpha = .12f), Offset(0f, i * 10 * k), Offset(size.width, i * 10 * k), 2f) }
        if (done) drawPath(path(q), cool.copy(alpha = .1f))
        for (i in q.indices) if (done || i < q.lastIndex) drawLine(if (done && i == known) hot else ink, q[i], q[(i + 1) % q.size], 7f, StrokeCap.Round)
        q.forEach { drawCircle(ink, 9f, it) }
        if (done && l != null) Bench.sides(pts, known, l).forEachIndexed { i, s -> val a = q[i]; val b = q[(i + 1) % q.size]; val c = Offset(q.map { it.x }.average().toFloat(), q.map { it.y }.average().toFloat()); val mid = (a + b) / 2f; val out = (mid - c).let { it / it.getDistance().coerceAtLeast(1f) }; label(m, "%.2f m".format(s), mid + out * 18.dp.toPx(), if (i == known) hot else ink, 12, true) }
    }
    if (!done) { BigButton("Close the shape", enabled = pts.size >= 3) { pts = Bench.square(pts); done = true; known = 0 }; Link("Undo", pts.isNotEmpty()) { pts = pts.dropLast(1) } }
    else { DField("Length of the red side in metres", length, 8) { length = it }; if (l != null) DText("Area: %.2f m². The app made nearly straight lines exactly straight.".format(Bench.area(pts, known, l))); Link("New sketch") { pts = emptyList(); done = false } }
}

/** Turns a point in space into a point on the screen. */
private fun eye(p: V3, turn: Double, tilt: Double): V3 {
    val a = V3(p.x * cos(turn) - p.y * sin(turn), p.x * sin(turn) + p.y * cos(turn), p.z)
    return V3(a.x, a.y * cos(tilt) - a.z * sin(tilt), a.y * sin(tilt) + a.z * cos(tilt))
}

@Composable
private fun Folding() {
    val w = 120.0
    val h = 80.0
    var folds by remember { mutableStateOf(emptyList<Bench.Fold>()) }
    var angles by remember { mutableStateOf(emptyList<Int>()) }
    var now by remember { mutableStateOf<Pair<Offset, Offset>?>(null) }
    var part by remember { mutableFloatStateOf(0f) }
    var turn by remember { mutableFloatStateOf(.5f) }
    var told by remember { mutableStateOf("Draw straight lines on the cardboard. Each line goes to the edge and becomes a fold.") }
    val m = rememberTextMeasurer()
    DText(told)
    Canvas(board("Sheet with ${folds.size} fold lines", 1.5f, card).pointerInput(Unit) {
        detectDragGestures(onDragStart = { now = it to it }, onDragEnd = {
            val k = size.width / w
            now?.let { (a, b) ->
                val f = Bench.through(Pt(a.x / k, a.y / k), Pt(b.x / k, b.y / k), w, h)
                told = when { f == null -> "This line is too short."; folds.size >= 6 -> "Six folds are the maximum."; folds.any { Bench.crosses(it, f) } -> "This line crosses another fold. One fold would stop the other one."; else -> { folds = folds + f; angles = angles + 90; "Move the slider to fold the cardboard." } }
            }
            now = null
        }) { c, _ -> c.consume(); now = now?.first?.let { it to c.position } }
    }) {
        val k = (size.width / w).toFloat()
        fun at(p: Pt) = Offset(p.x.toFloat() * k, p.y.toFloat() * k)
        folds.forEachIndexed { i, f -> drawLine(ink, at(f.a), at(f.b), 5f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(22f, 12f))); label(m, "${i + 1}", (at(f.a) + at(f.b)) / 2f, ink, 14, true) }
        now?.let { drawLine(hot, it.first, it.second, 5f) }
    }
    if (folds.isEmpty()) return
    Canvas(board("Folded cardboard", 1.2f)) {
        val panels = Bench.fold(w, h, folds, angles, part.toDouble()).map { p -> p.map { eye(it - V3(w / 2, h / 2, 0.0), (turn - .5) * 2 * PI, .95) } }
        val k = size.width / 170f
        panels.sortedBy { p -> p.sumOf { it.z } / p.size }.forEach { p ->
            val n = ((p[1] - p[0]) cross (p[2] - p[0])).let { it * (1 / it.len) }
            val o = p.map { center + Offset(it.x.toFloat() * k, it.y.toFloat() * k) }
            drawPath(path(o), lerp(Color(0xff8a6a40), Color(0xffe6c596), abs(n.z * .8 + n.y * .3).toFloat().coerceIn(0f, 1f)))
            drawPath(path(o), ink, style = Stroke(3f))
        }
    }
    DText("Fold"); Slider(part, { part = it })
    DText("Look from another side"); Slider(turn, { turn = it })
    folds.forEachIndexed { i, _ -> Fine("Fold ${i + 1}", angles[i], -170, 170, "°") { a -> angles = angles.mapIndexed { k, o -> if (k == i) a else o } } }
    Row { Link("Remove the last fold") { folds = folds.dropLast(1); angles = angles.dropLast(1) }; Link("New sheet") { folds = emptyList(); angles = emptyList(); part = 0f } }
    DText("The model does not check if two panels go through each other.")
}

private fun DrawScope.street() {
    drawRect(Color(0xffbcdcf0))
    val h = size.height
    val w = size.width
    drawCircle(Color(0xffffd479), h * .06f, Offset(w * .82f, h * .16f))
    drawPath(path(listOf(Offset(0f, h * .6f), Offset(w * .25f, h * .3f), Offset(w * .45f, h * .58f), Offset(w * .7f, h * .36f), Offset(w, h * .62f), Offset(w, h * .7f), Offset(0f, h * .7f))), Color(0xff8fb3a1))
    drawRect(Color(0xff7ba668), Offset(0f, h * .66f), Size(w, h * .34f))
    drawRect(Color(0xffd98c5f), Offset(w * .12f, h * .45f), Size(w * .2f, h * .28f)); drawPath(path(listOf(Offset(w * .1f, h * .46f), Offset(w * .22f, h * .32f), Offset(w * .34f, h * .46f))), Color(0xff8d4a3a))
    drawRect(Color(0xff54382c), Offset(w * .2f, h * .6f), Size(w * .05f, h * .13f))
    drawRect(Color(0xff6b4a33), Offset(w * .665f, h * .5f), Size(w * .02f, h * .24f)); drawCircle(Color(0xff3f7d4f), h * .13f, Offset(w * .675f, h * .45f))
    val x = w * .5f; val y = h * .6f
    drawCircle(Color(0xffe0ab84), h * .03f, Offset(x, y)); drawRect(Color(0xffc23b4e), Offset(x - w * .016f, y + h * .03f), Size(w * .032f, h * .1f)); drawRect(ink, Offset(x - w * .014f, y + h * .13f), Size(w * .011f, h * .1f)); drawRect(ink, Offset(x + w * .003f, y + h * .13f), Size(w * .011f, h * .1f))
}

@Composable
private fun Lens() {
    var c by remember { mutableStateOf(Offset(.5f, .6f)) }
    var mm by rememberSaveable { mutableIntStateOf(50) }
    val share = (24f / mm).coerceIn(.08f, 1f)
    val at = Offset(c.x.coerceIn(share / 2, 1 - share / 2), c.y.coerceIn(share / 2, 1 - share / 2))
    DText("Drag the frame. The lower picture is the view through the camera.")
    Canvas(board("Scene with a camera frame", 1.5f).pointerInput(Unit) { detectDragGestures { ch, _ -> ch.consume(); c = Offset(ch.position.x / size.width, ch.position.y / size.height) } }) {
        street()
        drawRect(hot, Offset((at.x - share / 2) * size.width, (at.y - share / 2) * size.height), Size(size.width * share, size.height * share), style = Stroke(7f))
    }
    Canvas(board("Camera view at $mm millimetres", 1.5f)) {
        withTransform({ translate(size.width / 2, size.height / 2); scale(1 / share, 1 / share, Offset.Zero); translate(-at.x * size.width, -at.y * size.height) }) { street() }
        for (i in 1..2) { drawLine(Color.White.copy(alpha = .55f), Offset(size.width * i / 3, 0f), Offset(size.width * i / 3, size.height), 2f); drawLine(Color.White.copy(alpha = .55f), Offset(0f, size.height * i / 3), Offset(size.width, size.height * i / 3), 2f) }
    }
    Fine("Focal length", mm, 24, 200, " mm") { mm = it }
    DText("${if (mm < 35) "Wide angle: much of the scene fits." else if (mm < 70) "Normal lens: near to what your eyes notice." else "Long lens: a small part fills the picture."} Angle of view: ${(2 * Math.toDegrees(kotlin.math.atan(18.0 / mm))).roundToInt()}°. The background keeps its size compared with the person, because you do not move the camera.")
}

private fun Int.c() = Color(0xff000000 or toLong())

@Composable
private fun Colours() {
    var seed by rememberSaveable { mutableIntStateOf(0) }
    var eyes by rememberSaveable { mutableStateOf(Bench.Eyes.Deutan) }
    key(seed) {
        var cs by remember { mutableStateOf(Bench.BROKEN[seed % Bench.BROKEN.size]) }
        var at by remember { mutableIntStateOf(0) }
        var pattern by remember { mutableStateOf(false) }
        val m = rememberTextMeasurer()
        val worst = remember(cs) { Bench.worst(cs) }
        DText("Some people cannot see the difference between these lines. Change the colours until every kind of vision can.")
        Choices(Bench.Eyes.entries.map { it.label }, eyes.label) { l -> eyes = Bench.Eyes.entries.first { it.label == l } }
        Canvas(board("Line chart as seen with: ${eyes.label}", 1.6f, Color.White)) {
            val y = listOf(listOf(.7f, .5f, .55f, .3f, .2f), listOf(.8f, .72f, .5f, .52f, .4f), listOf(.4f, .45f, .62f, .7f, .85f), listOf(.25f, .3f, .28f, .5f, .6f))
            y.forEachIndexed { i, l -> l.zipWithNext().forEachIndexed { k, (a, b) -> drawLine(Bench.seen(cs[i], eyes).c(), Offset(size.width * (.08f + k * .2f), a * size.height), Offset(size.width * (.28f + k * .2f), b * size.height), 11f, StrokeCap.Round, if (pattern) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f + i * 16f, 8f + i * 6f)) else null) }; label(m, "ABCD"[i].toString(), Offset(size.width * .93f, l.last() * size.height), Bench.seen(cs[i], eyes).c(), 15, true) }
        }
        Bench.Eyes.entries.forEach { e -> val (a, b, d) = worst.getValue(e); DText((if (d >= Bench.CLEAR) "✓ " else "○ ") + e.label + if (d >= Bench.CLEAR) "" else " · ${"ABCD"[a]} and ${"ABCD"[b]} look too similar") }
        Choices("ABCD".map { "Line $it" }, "Line ${"ABCD"[at]}") { at = "ABCD".indexOf(it.last()) }
        val hsl = com.lockedin.morning.learn.ColourMath.toHsl(cs[at])
        var hue by remember(at) { mutableFloatStateOf(hsl.h.toFloat()) }
        var light by remember(at) { mutableFloatStateOf(hsl.l.toFloat()) }
        fun set() { cs = cs.mapIndexed { i, o -> if (i == at) com.lockedin.morning.learn.ColourMath.fromHsl(hue.toDouble(), .72, light.toDouble()) else o } }
        DText("Colour"); Slider(hue, { hue = it; set() }, valueRange = 0f..359f)
        DText("Lightness"); Slider(light, { light = it; set() }, valueRange = .05f..0.9f)
        Tick("Also use a dash pattern", pattern) { pattern = it }
        if (worst.values.all { it.third >= Bench.CLEAR }) { Verdict(true, "Each line is clear for every kind of vision in this model. Different lightness helps most."); BigButton("Next chart") { seed++ } }
    }
}

@Composable
private fun Icon() {
    val n = 24
    var cells by remember { mutableStateOf(List(n * n) { false }) }
    var pen by remember { mutableStateOf(true) }
    var to by rememberSaveable { mutableIntStateOf(24) }
    var name by rememberSaveable { mutableStateOf("") }
    var guess by rememberSaveable { mutableStateOf("") }
    var test by rememberSaveable { mutableStateOf(false) }
    if (test) {
        DText("Show this to somebody. The icon has the size of a notification icon.")
        Row(Modifier.fillMaxWidth().background(Color(0xff20242c)).padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) { Canvas(Modifier.size(24.dp).semantics { contentDescription = "Small icon" }) { val s = Bench.shrink(cells, n, to); val k = size.width / to; s.forEachIndexed { i, a -> drawRect(Color.White.copy(alpha = a), Offset(i % to * k, i / to * k), Size(k + .5f, k + .5f)) } }; Text("New message", color = Color.White) }
        DField("What is it?", guess, 40) { guess = it }
        if (guess.isNotBlank()) DText("You wanted: $name")
        Link("Change the icon") { test = false; guess = "" }
        return
    }
    DText("Draw an icon. A notification icon has one colour, so only the shape stays.")
    Canvas(board("Drawing grid, 24 by 24").pointerInput(Unit) {
        detectTapGestures { o -> val i = (o.y * n / size.height).toInt() * n + (o.x * n / size.width).toInt(); if (i in cells.indices) cells = cells.mapIndexed { k, v -> if (k == i) !v else v } }
    }.pointerInput(Unit) { detectDragGestures { c, _ -> c.consume(); val x = (c.position.x * n / size.width).toInt(); val y = (c.position.y * n / size.height).toInt(); if (x in 0 until n && y in 0 until n && cells[y * n + x] != pen) cells = cells.mapIndexed { k, v -> if (k == y * n + x || k == y * n + x + 1 && x < n - 1) pen else v } } }) {
        val k = size.width / n
        cells.forEachIndexed { i, on -> if (on) drawRect(ink, Offset(i % n * k, i / n * k), Size(k + .5f, k + .5f)) }
        for (i in 1 until n) { drawLine(ink.copy(alpha = .08f), Offset(i * k, 0f), Offset(i * k, size.height)); drawLine(ink.copy(alpha = .08f), Offset(0f, i * k), Offset(size.width, i * k)) }
    }
    Choices(listOf("Draw", "Erase"), if (pen) "Draw" else "Erase") { pen = it == "Draw" }
    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { listOf(24, 16, 12).forEach { t -> Column { Canvas(Modifier.size(48.dp).background(Color(0xff20242c))) { val s = Bench.shrink(cells, n, t); val k = size.width / t; s.forEachIndexed { i, a -> drawRect(Color.White.copy(alpha = a), Offset(i % t * k, i / t * k), Size(k + .5f, k + .5f)) } }; Text("$t px") } } }
    if (cells.any { it }) { val b = Bench.blur(Bench.shrink(cells, n, 12)); DText(if (b > 45) "At 12 px, $b% of the shape turns grey. Use thicker parts and fewer details." else "At 12 px, only $b% of the shape turns grey. The shape stays clear.") }
    DField("What does it show?", name, 40) { name = it }
    BigButton("Test it at the real size", enabled = name.isNotBlank() && cells.any { it }) { test = true }
    Delete(text = "Clear") { cells = List(n * n) { false } }
}

@Composable
private fun Perspective() {
    var seed by rememberSaveable { mutableIntStateOf(1) }
    key(seed) {
        val v = remember { Bench.perspective(seed) }
        var ends by remember { mutableStateOf(listOf(v.a.first, v.a.second, v.b.first, v.b.second)) }
        var grab by remember { mutableIntStateOf(-1) }
        var show by remember { mutableStateOf(false) }
        DText("Drag the four dots. Extend each edge of the box until the two edges on one side meet. That point is a vanishing point.")
        Canvas(board("Box in perspective").pointerInput(Unit) {
            fun p(o: Offset) = Pt(o.x * 100.0 / size.width, o.y * 100.0 / size.height)
            detectDragGestures(onDragStart = { o -> grab = ends.indices.minBy { ends[it].to(p(o)) }.takeIf { ends[it].to(p(o)) < 14 } ?: -1 }, onDragEnd = { grab = -1 }) { c, _ ->
                c.consume()
                if (grab >= 0) {
                    // The dot moves only along its own edge line.
                    val a = if (grab % 2 == 0) v.top else v.bottom
                    val b = listOf(v.a.first, v.a.second, v.b.first, v.b.second)[grab]
                    val q = p(c.position)
                    val t = (((q.x - a.x) * (b.x - a.x) + (q.y - a.y) * (b.y - a.y)) / ((b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y))).coerceIn(1.0, 3.6)
                    ends = ends.toMutableList().also { it[grab] = Pt(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y)) }
                }
            }
        }) {
            val k = size.width / 100
            fun at(p: Pt) = Offset((p.x * k).toFloat(), (p.y * k).toFloat())
            drawPath(path(listOf(at(v.top), at(v.a.first), at(v.a.second), at(v.bottom))), cool.copy(alpha = .35f)); drawPath(path(listOf(at(v.top), at(v.b.first), at(v.b.second), at(v.bottom))), cool.copy(alpha = .16f))
            listOf(v.top to v.bottom, v.a.first to v.a.second, v.b.first to v.b.second).forEach { drawLine(ink, at(it.first), at(it.second), 6f) }
            ends.forEachIndexed { i, e -> drawLine(if (i < 2) hot else leaf, at(if (i % 2 == 0) v.top else v.bottom), at(e), 5f); drawCircle(if (i < 2) hot else leaf, 9.dp.toPx(), at(e)) }
            if (show) { drawLine(ink, at(Pt(0.0, v.left.y)), at(Pt(100.0, v.left.y)), 4f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(16f, 10f))); drawCircle(ink, 7.dp.toPx(), at(v.left)); drawCircle(ink, 7.dp.toPx(), at(v.right)) }
        }
        val left = ends[0].to(ends[1]) < 4
        val right = ends[2].to(ends[3]) < 4
        DText("Left point: ${if (left) "found" else "not yet"} · right point: ${if (right) "found" else "not yet"}")
        if (left && right) { LaunchedEffect(Unit) { show = true }; Verdict(true, "Both points lie on one level line. This line is the horizon: the height of your eyes."); BigButton("Next box") { seed++ } }
        else Link(if (show) "Hide the answer" else "Show the answer") { show = !show }
    }
}

@Composable
private fun Cutting() {
    var seed by rememberSaveable { mutableIntStateOf(1) }
    key(seed) {
        val w = 30
        val h = 14
        val parts = remember { Bench.parts(seed) }
        var puts by remember { mutableStateOf(List<Put?>(parts.size) { null }) }
        var at by remember { mutableIntStateOf(0) }
        var turned by remember { mutableStateOf(false) }
        var best by remember { mutableStateOf<List<Put>?>(null) }
        val m = rememberTextMeasurer()
        DText("Place all parts on the sheet. Start at the left, so that the rest stays in one large piece. Choose a part, then tap the sheet.")
        Choices(parts.mapIndexed { i, p -> "${p.name} ${p.w}×${p.h}" + if (puts[i] != null) " ✓" else "" }, parts[at].let { "${it.name} ${it.w}×${it.h}" + if (puts[at] != null) " ✓" else "" }) { t -> at = parts.indexOfFirst { it.name == t.take(1) }; turned = puts[at]?.turned ?: false }
        Tick("Turn the part", turned) { turned = it; puts = puts.mapIndexed { i, u -> if (i == at) u?.copy(turned = it) else u } }
        Canvas(board("Sheet with ${puts.count { it != null }} of ${parts.size} parts", w / h.toFloat(), Color(0xffe8d9bd)).pointerInput(at, turned) {
            fun set(o: Offset) { val (bw, bh) = Bench.box(parts[at], Put(0, 0, turned)); puts = puts.toMutableList().also { it[at] = Put((o.x * w / size.width - bw / 2f).roundToInt().coerceIn(0, w - bw), (o.y * h / size.height - bh / 2f).roundToInt().coerceIn(0, h - bh), turned) } }
            detectTapGestures { set(it) }
        }.pointerInput(at, turned) {
            detectDragGestures { c, _ -> c.consume(); val o = c.position; val (bw, bh) = Bench.box(parts[at], Put(0, 0, turned)); puts = puts.toMutableList().also { it[at] = Put((o.x * w / size.width - bw / 2f).roundToInt().coerceIn(0, w - bw), (o.y * h / size.height - bh / 2f).roundToInt().coerceIn(0, h - bh), turned) } }
        }) {
            val k = size.width / w
            for (i in 1 until w) drawLine(ink.copy(alpha = .08f), Offset(i * k, 0f), Offset(i * k, size.height)); for (i in 1 until h) drawLine(ink.copy(alpha = .08f), Offset(0f, i * k), Offset(size.width, i * k))
            (best ?: puts).forEachIndexed { i, u -> if (u != null) { val (bw, bh) = Bench.box(parts[i], u); drawRect((if (i == at && best == null) hot else listOf(cool, leaf)[i % 2]).copy(alpha = .75f), Offset(u.x * k, u.y * k), Size(bw * k, bh * k)); drawRect(ink, Offset(u.x * k, u.y * k), Size(bw * k, bh * k), style = Stroke(3f)); label(m, parts[i].name, Offset((u.x + bw / 2f) * k, (u.y + bh / 2f) * k), Color.White, 15, true) } }
            val used = Bench.used(parts, best ?: puts); drawLine(hot, Offset(used * k, 0f), Offset(used * k, size.height), 5f)
        }
        val wrong = Bench.problem(w, h, parts, puts)
        if (best != null) { DText("One good layout uses ${Bench.used(parts, best!!)} columns. You used ${Bench.used(parts, puts)}. The app tried 400 orders. This does not prove that it is the best one."); Row { Link("Back to my layout") { best = null }; Link("New parts") { seed++ } } }
        else if (wrong != null) DText(wrong)
        else if (puts.all { it != null }) { val u = Bench.used(parts, puts); DText("You use $u of $w columns. Scrap inside that part: ${100 - parts.sumOf { it.w * it.h } * 100 / (u * h)}%."); BigButton("Compare with the app") { best = Bench.pack(w, h, parts) } }
    }
}

@Composable
private fun Assembly() {
    var kit by rememberSaveable { mutableIntStateOf(0) }
    val k = Bench.KITS[kit]
    Choices(Bench.KITS.map { it.name }, k.name) { n -> kit = Bench.KITS.indexOfFirst { it.name == n } }
    key(kit) {
        val mixed = remember { k.pieces.indices.shuffled() }
        var order by remember { mutableStateOf(emptyList<Int>()) }
        var told by remember { mutableStateOf("") }
        val m = rememberTextMeasurer()
        DText("Which part comes next? Tap it. The drawing shows the parts on one line, in your order.")
        Canvas(board("Assembly with ${order.size} of ${k.pieces.size} parts", 2.2f)) {
            drawLine(ink.copy(alpha = .4f), Offset(10f, size.height / 2), Offset(size.width - 10f, size.height / 2), 3f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 8f)))
            order.forEachIndexed { i, p -> val x = size.width * (i + .6f) / (k.pieces.size + .2f); val r = size.height * (.16f + p * 37 % 5 * .035f); drawOval(listOf(cool, card, leaf, hot)[p % 4], Offset(x - r * .35f, size.height / 2 - r), Size(r * .7f, r * 2)); drawOval(ink, Offset(x - r * .35f, size.height / 2 - r), Size(r * .7f, r * 2), style = Stroke(4f)); label(m, "${i + 1}", Offset(x, size.height / 2), Color.White, 14, true) }
        }
        order.forEachIndexed { i, p -> DText("${i + 1}. ${k.pieces[p].name}" + if (k.pieces[p].why.isEmpty()) "" else " · ${k.pieces[p].why}") }
        mixed.filter { it !in order }.forEach { p -> BigButton(k.pieces[p].name) { val need = k.pieces[p].after.filter { it !in order }; if (need.isEmpty()) { order = order + p; told = "" } else told = "Too early. First: ${need.joinToString { k.pieces[it].name.lowercase() }}. ${k.pieces[p].why}" } }
        if (told.isNotEmpty()) Verdict(false, told)
        if (order.size == k.pieces.size) { Verdict(true, "Every part had its place. To take it apart, go back in the opposite order."); BigButton("Next object") { kit = (kit + 1) % Bench.KITS.size } }
    }
}

@Composable
private fun CircuitTrace() {
    var seed by rememberSaveable { mutableIntStateOf(1) }
    key(seed) {
        val c = remember { Bench.circuit(seed) }
        var way by remember { mutableStateOf(listOf(0)) }
        var told by remember { mutableStateOf("") }
        val m = rememberTextMeasurer()
        val end = Bench.SIDE * Bench.SIDE - 1
        fun go(n: Int) { if (n == way.last() || way.last() == end) return; told = when (Bench.step(c, way, n)) { Bench.Step.Ok -> { if (n in way) "The current already went through this point." else { way = way + n; "" } }; Bench.Step.Back -> { way = way.dropLast(1); "" }; Bench.Step.OpenSwitch -> "This switch is open. No current can pass."; Bench.Step.NoWire -> "There is no wire here." } }
        DText("Trace the current from + to −. Tap the points one after the other. An open switch stops the current.")
        Canvas(board("Circuit with switches").pointerInput(Unit) { detectTapGestures { o -> val x = (o.x / size.width * Bench.SIDE).toInt().coerceIn(0, 3); val y = (o.y / size.height * Bench.SIDE).toInt().coerceIn(0, 3); go(y * Bench.SIDE + x) } }) {
            fun at(n: Int) = Offset(size.width * (n % Bench.SIDE + .5f) / Bench.SIDE, size.height * (n / Bench.SIDE + .5f) / Bench.SIDE)
            c.wires.forEachIndexed { i, w ->
                val a = at(w.a); val b = at(w.b); val d = b - a; val u = d / d.getDistance(); val on = way.zipWithNext().any { (p, q) -> setOf(p, q) == setOf(w.a, w.b) }
                val col = if (on) hot else ink
                if (w.open == null) drawLine(col, a, b, 7f) else {
                    val s = a + d * .32f; val e = a + d * .68f; val n = Offset(-u.y, u.x)
                    drawLine(col, a, s, 7f); drawLine(col, e, b, 7f); drawCircle(col, 6f, s); drawCircle(col, 6f, e)
                    drawLine(col, s, if (w.open) e + n * 24.dp.toPx() * .8f - u * 10f else e, 7f, StrokeCap.Round)
                }
                if (i == c.lamp) { val mid = (a + b) / 2f; val r = 13.dp.toPx(); drawCircle(if (way.last() == end) Color(0xffffd54a) else paper, r, mid); drawCircle(ink, r, mid, style = Stroke(5f)); val q = r * .7f; drawLine(ink, mid - Offset(q, q), mid + Offset(q, q), 4f); drawLine(ink, mid - Offset(q, -q), mid + Offset(q, -q), 4f) }
            }
            for (n in 0..end) drawCircle(if (n in way) hot else ink, 8f, at(n))
            label(m, "+", at(0) - Offset(22.dp.toPx(), 0f), hot, 24, true); label(m, "−", at(end) + Offset(22.dp.toPx(), 0f), cool, 24, true)
        }
        if (told.isNotEmpty()) DText(told)
        if (way.last() == end) { Verdict(true, "The way is closed, so the lamp is on."); BigButton("Next circuit") { seed++ } } else Link("Start again") { way = listOf(0); told = "" }
    }
}

@Composable
private fun Prototypes() {
    val s = hold(Geo.shelf)
    val ctx = LocalContext.current
    var open by rememberSaveable { mutableLongStateOf(0) }
    var title by rememberSaveable { mutableStateOf("") }
    val x = s.v.prototypes.find { it.id == open }
    fun put(n: Geo.Site) = s.edit { copy(prototypes = prototypes.map { if (it.id == n.id) n else it }) }
    if (x == null) {
        s.v.prototypes.forEach { DLink(it.title, "${it.shots.size} versions · ${it.shots.lastOrNull()?.pins?.count { p -> p.bad } ?: 0} open problems") { open = it.id } }
        DField("Name of the prototype", title, 60) { title = it }
        BigButton("New prototype", enabled = title.isNotBlank()) { val n = Geo.Site(Time.now(), title.trim()); s.edit { copy(prototypes = prototypes + n) }; open = n.id; title = "" }
        return
    }
    Link("‹ All prototypes") { open = 0 }
    Text(x.title, style = MaterialTheme.typography.headlineSmall)
    var need by rememberSaveable { mutableStateOf("") }
    var bad by rememberSaveable { mutableStateOf(true) }
    AddPhoto("Add a photo of version ${x.shots.size + 1}.") { f -> put(x.copy(shots = x.shots + Geo.Shot(f, Time.todayDate().toEpochDay()))) }
    val names = Geo.landmarks(x)
    if (x.shots.isNotEmpty()) { if (names.isNotEmpty()) Choices(names, need) { need = it }; DField("Design requirement, for example “holds 2 kg”", need, 60) { need = it }; Choices(listOf("Failed", "Passed"), if (bad) "Failed" else "Passed") { bad = it == "Failed" }; DText("Now tap the part on the photo.") }
    x.shots.withIndex().toList().asReversed().forEach { (i, shot) ->
        fun set(n: Geo.Shot) = put(x.copy(shots = x.shots.mapIndexed { k, o -> if (k == i) n else o }))
        CardBox {
            Text("Version ${i + 1}", style = MaterialTheme.typography.titleMedium)
            PinPhoto(shot.file, shot.pins, names, "${x.title}, version ${i + 1}") { p -> if (need.isNotBlank()) set(shot.copy(pins = shot.pins.filter { it.name != need.trim() } + Geo.Pin(p.x, p.y, need.trim(), bad = bad))) }
            shot.pins.forEach { p -> key(p.name) { var note by remember { mutableStateOf(p.note) }; DText("${names.indexOf(p.name) + 1}. ${p.name} · ${if (p.bad) "failed" else "passed"}"); DField("What happened?", note, 200) { t -> note = t; set(shot.copy(pins = shot.pins.map { if (it.name == p.name) it.copy(note = t) else it })) } } }
            Delete(shot.file, "Delete the photo") { PictureFiles.delete(ctx, shot.file); put(x.copy(shots = x.shots - shot)) }
        }
    }
    Delete(x.id, "Delete the prototype") { x.shots.forEach { PictureFiles.delete(ctx, it.file) }; s.edit { copy(prototypes = prototypes.filter { it.id != x.id }) }; open = 0 }
}

@Composable
private fun Pattern() {
    val n = 6
    var tile by remember { mutableStateOf(List(n * n) { (it % n + it / n) % 3 == 0 }) }
    var around by rememberSaveable { mutableIntStateOf(8) }
    var turn by remember { mutableFloatStateOf(0f) }
    var shape by rememberSaveable { mutableStateOf("Cylinder") }
    DText("Tap the squares to make one tile. The model shows how the tile repeats on a round object.")
    Canvas(Modifier.size(200.dp).background(paper).semantics { contentDescription = "Tile editor" }.pointerInput(Unit) { detectTapGestures { o -> val i = (o.y * n / size.height).toInt() * n + (o.x * n / size.width).toInt(); if (i in tile.indices) tile = tile.mapIndexed { k, v -> if (k == i) !v else v } } }) { val k = size.width / n; tile.forEachIndexed { i, on -> if (on) drawRect(cool, Offset(i % n * k, i / n * k), Size(k, k)); drawRect(ink.copy(alpha = .2f), Offset(i % n * k, i / n * k), Size(k, k), style = Stroke(1f)) } }
    Choices(listOf("Cylinder", "Ball", "Vase"), shape) { shape = it }
    Canvas(board("$shape with a repeated pattern", 1f)) {
        val rows = 96
        val cols = 96
        val r0 = size.width * .34f
        val h = size.height * .8f
        val top = size.height * .1f
        for (y in 0 until rows) {
            val v = (y + .5f) / rows
            val r = when (shape) { "Cylinder" -> r0; "Ball" -> r0 * 1.17f * cos(asin((2 * v - 1).toDouble())).toFloat(); else -> r0 * (.72f + .3f * sin(v * PI * 1.9 + .4).toFloat()) }
            for (x in 0 until cols) {
                val u = 2f * (x + .5f) / cols - 1
                val a = asin(u.toDouble())
                val tx = (((a / (2 * PI) + turn) * around * n) % (around * n) + around * n).toInt() % n
                // Rows on a ball follow the angle, so that the tiles keep their height.
                val ty = ((if (shape == "Ball") asin((2 * v - 1).toDouble()) / PI + .5 else v.toDouble()) * around / 2 * n).toInt() % n
                drawRect(lerp(Color.Black, if (tile[ty * n + tx]) cool else paper, (.45 + .55 * cos(a)).toFloat()), Offset(center.x + r * u - r / cols, top + h * y / rows), Size(2 * r / cols + 1, h / rows + 1))
            }
        }
    }
    DText("Turn the model"); Slider(turn, { turn = it })
    Fine("Tiles around", around, 2, 20) { around = it }
    DText("Whole tiles only: with a number that is not whole, the pattern breaks at the seam. On the ball, the tiles become narrow near the top.")
}

@Composable
private fun Scale() {
    var w by rememberSaveable { mutableStateOf("30") }
    var h by rememberSaveable { mutableStateOf("40") }
    var d by rememberSaveable { mutableStateOf("20") }
    var pick by rememberSaveable { mutableStateOf("") }
    var turn by remember { mutableFloatStateOf(.3f) }
    DField("Width of your design in cm", w, 6) { w = it }
    DField("Height in cm", h, 6) { h = it }
    DField("Depth in cm", d, 6) { d = it }
    val v = listOf(w, h, d).map { it.replace(',', '.').toDoubleOrNull()?.takeIf { x -> x in .5..2000.0 } }
    if (v.any { it == null }) { DText("Type three sizes from 0.5 to 2,000 cm."); return }
    val (a, b, c) = v.map { it!! }
    val auto = Bench.beside(b)
    val thing = Bench.THINGS.find { it.first == pick } ?: auto
    Choices(Bench.THINGS.map { it.first }, thing.first) { pick = it }
    val m = rememberTextMeasurer()
    Canvas(board("Your design beside: ${thing.first}", 1.1f)) {
        val t = turn * PI / 2
        val wide = a * cos(t) + c * sin(t)
        val k = minOf(size.width * .86f / (wide + thing.second + maxOf(wide, thing.second) * .25), size.height * .78f / maxOf(b, thing.third)).toFloat()
        val floor = size.height * .88f
        drawLine(ink, Offset(0f, floor), Offset(size.width, floor), 4f)
        val x = size.width * .07f
        val f = (a * cos(t)).toFloat() * k; val s = (c * sin(t)).toFloat() * k; val bh = (b * k).toFloat()
        drawRect(cool, Offset(x, floor - bh), Size(f, bh)); drawRect(lerp(cool, Color.Black, .3f), Offset(x + f, floor - bh), Size(s, bh))
        label(m, "$h cm", Offset(x + (f + s) / 2, floor - bh - 10.dp.toPx()), ink, 12, true)
        val ox = size.width * .93f - (thing.second * k).toFloat(); val tw = (thing.second * k).toFloat(); val th = (thing.third * k).toFloat()
        if (thing.first.startsWith("Adult")) { val r = th * .07f; drawCircle(ink, r, Offset(ox + tw / 2, floor - th + r)); drawRoundRect(ink, Offset(ox + tw * .2f, floor - th * .84f), Size(tw * .6f, th * .42f), androidx.compose.ui.geometry.CornerRadius(r)); drawRect(ink, Offset(ox + tw * .24f, floor - th * .45f), Size(tw * .22f, th * .45f)); drawRect(ink, Offset(ox + tw * .54f, floor - th * .45f), Size(tw * .22f, th * .45f)) }
        else if (thing.first == "Car") { drawRoundRect(ink, Offset(ox, floor - th * .62f), Size(tw, th * .45f), androidx.compose.ui.geometry.CornerRadius(th * .12f)); drawRoundRect(ink, Offset(ox + tw * .22f, floor - th), Size(tw * .5f, th * .5f), androidx.compose.ui.geometry.CornerRadius(th * .15f)); for (q in listOf(.2f, .8f)) drawCircle(Color(0xff555555), th * .22f, Offset(ox + tw * q, floor - th * .22f)) }
        else if (thing.first == "Chair") { drawRect(ink, Offset(ox, floor - th), Size(tw * .1f, th)); drawRect(ink, Offset(ox, floor - th * .53f), Size(tw, th * .07f)); drawRect(ink, Offset(ox + tw * .9f, floor - th * .5f), Size(tw * .1f, th * .5f)) }
        else drawRoundRect(ink, Offset(ox, floor - th), Size(tw, th), androidx.compose.ui.geometry.CornerRadius(minOf(tw, th) * .06f), style = Stroke(6f))
        label(m, thing.first, Offset(ox + tw / 2, floor + 12.dp.toPx()), ink, 12, true); label(m, "Your design", Offset(x + (f + s) / 2, floor + 12.dp.toPx()), ink, 12, true)
    }
    DText("Turn your design"); Slider(turn, { turn = it })
    DText("Both objects have the same scale. Your design is %.1f times as high as this object.".format(b / thing.third))
}

@Composable
private fun Signs() {
    var hall by rememberSaveable { mutableIntStateOf(0) }
    key(hall) {
        val h = Bench.HALLS[hall]
        var signs by remember { mutableStateOf(emptyMap<Pair<Int, Int>, Int>()) }
        var walk by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
        var plain by remember { mutableStateOf<Bench.Visits?>(null) }
        var out by remember { mutableStateOf<Bench.Visits?>(null) }
        val t = remember { Animatable(0f) }
        LaunchedEffect(walk) { if (walk.size > 1) { t.snapTo(0f); t.animateTo((walk.size - 1).toFloat(), tween(walk.size * 170, easing = androidx.compose.animation.core.LinearEasing)) } }
        val m = rememberTextMeasurer()
        DText("A visitor enters at E and wants to reach T. Tap a cell to add an arrow. Tap again to turn it, and after four taps it goes away.")
        Canvas(board("Building plan with ${signs.size} signs", h[0].length / h.size.toFloat()).pointerInput(Unit) { detectTapGestures { o -> val p = (o.y * h.size / size.height).toInt() to (o.x * h[0].length / size.width).toInt(); if (h.getOrNull(p.first)?.getOrNull(p.second) == '.' || h.getOrNull(p.first)?.getOrNull(p.second) == 'E') { val d = signs[p]; signs = if (d == null) signs + (p to 0) else if (d == 3) signs - p else signs + (p to d + 1); out = null } } }) {
            val k = size.width / h[0].length
            h.forEachIndexed { y, l -> l.forEachIndexed { x, c -> if (c == '#') drawRect(ink, Offset(x * k, y * k), Size(k + 1, k + 1)) else if (c != '.') label(m, c.toString(), Offset((x + .5f) * k, (y + .5f) * k), if (c == 'E') leaf else hot, 20, true) } }
            signs.forEach { (p, d) -> val c = Offset((p.second + .5f) * k, (p.first + .5f) * k); val v = listOf(Offset(0f, -1f), Offset(1f, 0f), Offset(0f, 1f), Offset(-1f, 0f))[d]; val n = Offset(-v.y, v.x); drawCircle(cool, k * .36f, c); drawLine(Color.White, c - v * k * .2f, c + v * k * .2f, 6f); drawLine(Color.White, c + v * k * .22f, c + n * k * .13f, 6f); drawLine(Color.White, c + v * k * .22f, c - n * k * .13f, 6f) }
            if (walk.size > 1) { val i = t.value.toInt().coerceAtMost(walk.size - 2); val f = t.value - i; val a = walk[i]; val b = walk[i + 1]; drawCircle(hot, k * .22f, Offset((a.second + (b.second - a.second) * f + .5f) * k, (a.first + (b.first - a.first) * f + .5f) * k)) }
        }
        BigButton("Send 100 visitors") { if (plain == null) plain = Bench.visitors(h, emptyMap()); out = Bench.visitors(h, signs); walk = Bench.visit(h, signs, 7).orEmpty() }
        val o = out
        if (o != null) { val best = Bench.shortest(h); DText("${o.found} of 100 visitors arrived. They needed ${o.steps} steps on average. The shortest way has $best steps. Without signs: ${plain?.found} arrived in ${plain?.steps} steps."); if (o.found == 100 && o.steps == best) { Verdict(true, "Every visitor takes the shortest way. You used ${signs.size} signs. Can you do it with fewer?"); BigButton("Next building") { hall = (hall + 1) % Bench.HALLS.size } } }
    }
}

@Composable
private fun Negative() {
    val names = Bench.SHAPES.keys.toList()
    var at by rememberSaveable { mutableIntStateOf(0) }
    key(at) {
        val shape = Bench.SHAPES.getValue(names[at % names.size])
        var line by remember { mutableStateOf(emptyList<Pt>()) }
        var done by remember { mutableStateOf(false) }
        // Only pieces of the space around the object show. The object itself has no outline.
        val strips = remember { (0 until 100).filter { it % 12 < 7 } }
        DText(if (done) "The dark shape is the object." else "The blue pieces are the space around an object. Draw the outline of the object in one line.")
        Canvas(board("Space around a hidden object").pointerInput(Unit) { detectDragGestures(onDragStart = { if (!done) line = emptyList() }, onDragEnd = { done = line.size > 8 }) { c, _ -> c.consume(); if (!done) line = line + Pt(c.position.x * 100.0 / size.width, c.position.y * 100.0 / size.height) } }) {
            val k = size.width / 100
            val p = path(shape.map { Offset((it.x * k).toFloat(), (it.y * k).toFloat()) })
            val hole = Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(0f, 0f, size.width, size.height)); addPath(p) }
            strips.groupBy { it / 12 }.values.forEach { g -> clipRect(top = g.first() * k, bottom = (g.last() + 1) * k) { drawPath(hole, cool.copy(alpha = .75f)) } }
            if (done) drawPath(p, ink.copy(alpha = .85f))
            line.zipWithNext().forEach { (a, b) -> drawLine(hot, Offset((a.x * k).toFloat(), (a.y * k).toFloat()), Offset((b.x * k).toFloat(), (b.y * k).toFloat()), 8f, StrokeCap.Round) }
        }
        if (done) { val s = Bench.overlap(shape, line); Verdict(s >= 70, "${names[at % names.size]}. Your outline covers $s% of it."); Row { Link("Try again") { done = false; line = emptyList() }; Link("Next object") { at++ } } }
    }
}

@Composable
private fun Clearance() {
    var move by remember { mutableStateOf(Bench.Block("Drawer", 0, 6, 4, 14, 18, 8)) }
    var to by remember { mutableStateOf(Triple(40, 0, 0)) }
    var wall by remember { mutableStateOf(Bench.Block("Pipe", 30, 0, 10, 6, 30, 6)) }
    var t by remember { mutableFloatStateOf(0f) }
    val m = rememberTextMeasurer()
    val hit = remember(move, to, wall) { Bench.crash(move, to, listOf(wall)) }
    DText("Move the blue part on its planned way. The app checks the three directions together. A crash needs an overlap in both views.")
    listOf("From above" to true, "From the side" to false).forEach { (name, up) ->
        DText(name)
        Canvas(board("$name. ${if (hit == null) "No crash" else "Crash"}", 2f)) {
            val k = size.width / 70f
            fun r(b: Bench.Block, dx: Float, dy: Float, dz: Float) = if (up) Rect(Offset((b.x + dx + 4) * k, (b.y + dy + 2) * k), Size(b.w * k, b.d * k)) else Rect(Offset((b.x + dx + 4) * k, size.height - (b.z + b.h + dz + 2) * k), Size(b.w * k, b.h * k))
            val a = r(move, 0f, 0f, 0f); drawRect(cool.copy(alpha = .15f), a.topLeft, a.size)
            val e = r(move, to.first.toFloat(), to.second.toFloat(), to.third.toFloat()); drawRect(cool.copy(alpha = .15f), e.topLeft, e.size); drawLine(cool, a.center, e.center, 4f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 8f)))
            val w = r(wall, 0f, 0f, 0f); drawRect(card, w.topLeft, w.size); label(m, wall.name, w.center, ink, 12, true)
            val n = r(move, to.first * t, to.second * t, to.third * t); drawRect((if (hit != null && t * 100 >= hit.first) hot else cool).copy(alpha = .8f), n.topLeft, n.size); label(m, move.name, n.center, Color.White, 12, true)
        }
    }
    Slider(t, { t = it })
    if (hit == null) Verdict(true, "The part reaches its place without a crash.") else { Verdict(false, "The part hits the ${hit.second.lowercase()} after ${hit.first}% of the way."); Link("Go to the crash") { t = hit.first / 100f } }
    Head("The way of the part")
    Fine("To the right", to.first, -4, 48, " cm") { to = to.copy(first = it) }
    Fine("Away from you", to.second, -6, 16, " cm") { to = to.copy(second = it) }
    Fine("Up", to.third, -4, 20, " cm") { to = to.copy(third = it) }
    Head("Sizes")
    Fine("Part height", move.h, 2, 24, " cm") { move = move.copy(h = it) }
    Fine("Part depth", move.d, 2, 28, " cm") { move = move.copy(d = it) }
    Fine("Pipe starts at height", wall.z, 0, 24, " cm") { wall = wall.copy(z = it) }
    Fine("Pipe starts at depth", wall.y, 0, 28, " cm") { wall = wall.copy(y = it) }
}
