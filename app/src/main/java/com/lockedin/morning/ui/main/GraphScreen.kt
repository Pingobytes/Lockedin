package com.lockedin.morning.ui.main

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.Formula
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A scientific calculator and a function plotter in one page. */
@Composable
fun GraphScreen(onBack: () -> Unit) = GrowPage("Graph calculator", onBack) { pad ->
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.padding(pad).fillMaxSize().imePadding().padding(horizontal = 12.dp)) {
        Tabs(listOf("Calculate", "Graph"), tab) { tab = it }
        if (tab == 0) CalcPane() else GraphPane()
    }
}

// ---------- Calculate

private val KEYS = listOf(
    listOf("sin", "cos", "tan", "ln", "log", "mode"),
    listOf("(", ")", "^", "√", "π", "e"),
    listOf("7", "8", "9", "÷", "x!", "⌫"),
    listOf("4", "5", "6", "×", "%", "ans"),
    listOf("1", "2", "3", "−", "x²", "abs"),
    listOf("0", ".", ",", "+", "="),
)
private val WORDS = listOf("sin(", "cos(", "tan(", "abs(", "ln(", "log(", "ans")

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalcPane() {
    val ctx = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var done by rememberSaveable { mutableStateOf(false) }
    var degrees by rememberSaveable { mutableStateOf(true) }
    var error by rememberSaveable { mutableStateOf("") }
    var past by remember { mutableStateOf(Formula.history(App.settings.calcHistory)) }
    // After "=", "ans" is the result of this sum, so the grey line must keep the value from before.
    var ans by rememberSaveable { mutableStateOf(past.firstOrNull()?.result ?: 0.0) }
    var before by rememberSaveable { mutableStateOf(ans) }

    val live = remember(input, degrees, ans, before, done) {
        if (input.isEmpty()) "" else try { Formula.format(Formula.evaluate(Formula.close(input), degrees, if (done) before else ans)) }
        catch (x: Formula.Bad) { "" }
    }

    fun type(k: String) {
        error = ""
        if (k == "=") {
            if (input.isEmpty() || done) return
            val sum = Formula.close(input)
            try {
                val r = Formula.evaluate(sum, degrees, ans)
                before = ans; ans = r; input = sum; done = true
                past = (listOf(Formula.Past(sum, r)) + past).take(Formula.MAX_HISTORY)
                App.settings.calcHistory = Formula.historyJson(past)
            } catch (x: Formula.Bad) { error = x.message.orEmpty() }
            return
        }
        val add = when (k) { "sin", "cos", "tan", "ln", "log", "abs" -> "$k("; "√" -> "√("; "x!" -> "!"; "x²" -> "^2"; else -> k }
        // A number or a function starts a new sum. An operator goes on with the result.
        if (done) input = if (add.first() in "+−×÷^!%") "ans" else ""
        done = false
        if (input.length + add.length <= Formula.MAX_TEXT) input += add
    }
    fun back() {
        error = ""; done = false
        val word = (WORDS + "√(").firstOrNull { input.endsWith(it) }
        input = input.dropLast(word?.length ?: 1)
    }
    fun use(p: Formula.Past) {
        error = ""
        val v = Formula.format(p.result)
        input = if (done || input.isEmpty()) p.text else input + if (p.result < 0 || '×' in v) "($v)" else v
        done = false
    }

    Column(Modifier.fillMaxSize().padding(bottom = 8.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            if (past.isEmpty()) {
                if (input.isEmpty()) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    CurveArt()
                    Text("Type a sum with the keys.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            } else LazyColumn(Modifier.fillMaxWidth(), reverseLayout = true) {
                items(past) { p ->
                    Text("${p.text} = ${Formula.format(p.result)}",
                        Modifier.fillMaxWidth().clickable { use(p) }.padding(horizontal = 6.dp, vertical = 14.dp),
                        color = extra.muted, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        val scroll = rememberScrollState()
        androidx.compose.runtime.LaunchedEffect(input, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
        Box(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 6.dp)) {
            Text(input.ifEmpty { "0" }, fontSize = 26.sp, maxLines = 1)
        }
        Text(
            error.ifEmpty { if (live.isEmpty()) " " else "= $live" }, Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
            color = if (error.isNotEmpty()) tone.Rose else if (done) MaterialTheme.colorScheme.primary else extra.muted,
            fontSize = if (done) 26.sp else 18.sp, textAlign = TextAlign.End, maxLines = 2,
        )
        KEYS.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { k ->
                    val label = if (k == "mode") (if (degrees) "Deg" else "Rad") else k
                    val main = k == "="
                    val digit = k.length == 1 && (k[0].isDigit() || k == ".")
                    val bg = if (main) MaterialTheme.colorScheme.primary else if (digit) MaterialTheme.colorScheme.surfaceContainerHighest else extra.card
                    val says = when (k) { "⌫" -> "Delete. Hold to clear all"; "mode" -> if (degrees) "Degrees. Tap for radians" else "Radians. Tap for degrees"; else -> null }
                    Box(
                        Modifier.weight(if (main) 2f else 1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(bg)
                            .combinedClickable(
                                onLongClick = if (k == "⌫") ({ Haptics.tick(ctx); input = ""; done = false; error = "" }) else null,
                                onClick = { if (k == "mode") { degrees = !degrees; done = false } else if (k == "⌫") back() else type(k) },
                            ).then(if (says != null) Modifier.semantics { contentDescription = says } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, fontSize = if (digit) 20.sp else 16.sp, maxLines = 1,
                            color = if (main) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

/** Two axes and a wave. */
@Composable
private fun CurveArt() {
    val line = extra.stroke
    val wave = tone.Sky
    val dot = tone.Gold
    Canvas(Modifier.size(width = 160.dp, height = 80.dp)) {
        val mid = size.height / 2
        drawLine(line, Offset(0f, mid), Offset(size.width, mid), 2.dp.toPx())
        drawLine(line, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2.dp.toPx())
        val p = Path()
        for (i in 0..80) {
            val x = size.width * i / 80
            val y = mid - kotlin.math.sin((i - 40) / 80f * 4f * Math.PI.toFloat()) * size.height * 0.36f
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        drawPath(p, wave, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(dot, 5.dp.toPx(), Offset(size.width * 0.625f, mid - size.height * 0.36f))
    }
}

// ---------- Graph

private const val SPAN = 20.0

private class PlotLook(val ink: Int, val faint: Int, val back: Int, val curves: List<Int>)

/** [span] = how many units the width shows. One unit has the same length up and across. */
private fun drawPlot(
    c: android.graphics.Canvas, w: Float, h: Float, dp: Float, cx: Double, cy: Double, span: Double,
    curves: List<Formula.Expr?>, look: PlotLook, mark: Pair<Int, Double>?,
) {
    if (w <= 0f || h <= 0f) return
    val per = span / w
    val left = cx - span / 2
    val top = cy + h * per / 2
    fun px(x: Double) = ((x - left) / per).toFloat()
    fun py(y: Double) = ((top - y) / per).coerceIn(-h.toDouble(), 2.0 * h).toFloat()
    val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    pen.color = look.back
    c.drawRect(0f, 0f, w, h, pen)
    val step = Formula.niceStep(span, (w / (64 * dp)).toInt().coerceAtLeast(3))
    pen.textSize = 11 * dp
    val axisX = px(0.0).coerceIn(0f, w - 36 * dp)
    val axisY = py(0.0).coerceIn(14 * dp, h - 4 * dp)
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, strong: Boolean) {
        pen.color = if (strong) look.ink else look.faint
        pen.strokeWidth = if (strong) 1.5f * dp else dp
        c.drawLine(x0, y0, x1, y1, pen)
    }
    var i = Math.ceil(left / step).toLong()
    var n = 0
    while (i * step <= left + span && n++ < 200) {
        val x = px(i * step)
        line(x, 0f, x, h, i == 0L)
        pen.color = look.ink
        if (i != 0L) c.drawText(Formula.format(i * step, 6), x + 2 * dp, axisY - 3 * dp, pen)
        i++
    }
    i = Math.ceil((top - h * per) / step).toLong()
    n = 0
    while (i * step <= top && n++ < 200) {
        val y = py(i * step)
        line(0f, y, w, y, i == 0L)
        pen.color = look.ink
        if (i != 0L) c.drawText(Formula.format(i * step, 6), axisX + 3 * dp, y - 3 * dp, pen)
        i++
    }
    val path = android.graphics.Path()
    curves.forEachIndexed { k, f ->
        if (f == null) return@forEachIndexed
        path.reset()
        var lastX = 0.0
        var lastY = Double.NaN
        var at = 0f
        while (at <= w + 2f) {
            val x = left + at * per
            val y = f.at(x)
            if (y.isFinite()) {
                val join = lastY.isFinite() && (Math.abs(y - lastY) < 4 * per || !Formula.jumps(f::at, lastX, lastY, x, y))
                if (join) path.lineTo(px(x), py(y)) else path.moveTo(px(x), py(y))
            }
            lastX = x; lastY = y
            at += 2f
        }
        pen.color = look.curves[k]
        pen.style = Paint.Style.STROKE
        pen.strokeWidth = 2.5f * dp
        pen.strokeJoin = Paint.Join.ROUND
        c.drawPath(path, pen)
        pen.style = Paint.Style.FILL
    }
    val f = mark?.let { curves.getOrNull(it.first) } ?: return
    val y = f.at(mark.second)
    if (!y.isFinite()) return
    pen.color = look.curves[mark.first]
    c.drawCircle(px(mark.second), py(y), 6 * dp, pen)
    val words = "x ${Formula.format(mark.second, 5)}   y ${Formula.format(y, 5)}"
    pen.textSize = 13 * dp
    val wide = pen.measureText(words) + 16 * dp
    val bx = (px(mark.second) - wide / 2).coerceIn(0f, (w - wide).coerceAtLeast(0f))
    val by = if (py(y) > 44 * dp) py(y).coerceAtMost(h) - 40 * dp else py(y).coerceAtLeast(0f) + 14 * dp
    pen.color = look.ink
    c.drawRoundRect(bx, by, bx + wide, by + 26 * dp, 8 * dp, 8 * dp, pen)
    pen.color = look.back
    c.drawText(words, bx + 8 * dp, by + 18 * dp, pen)
}

private class Found(val zeros: List<String>, val highs: List<String>, val lows: List<String>, val crossings: List<String>)

private fun search(curves: List<Formula.Expr?>, at: Int, from: Double, to: Double): Found? {
    val f = curves.getOrNull(at) ?: return null
    fun point(x: Double) = "(${Formula.format(x, 5)}, ${Formula.format(f.at(x).let { if (Math.abs(it) < (to - from) * 1e-9) 0.0 else it }, 5)})"
    val cross = curves.indices.filter { it != at && curves[it] != null }.flatMap { k ->
        val g = curves[k]!!
        Formula.crossings(f::at, g::at, from, to).map { "${point(it)} with y${k + 1}" }
    }.take(6)
    return Found(
        Formula.zeros(f::at, from, to).map { "x = ${Formula.format(it, 5)}" },
        Formula.turns(f::at, from, to, true).map(::point),
        Formula.turns(f::at, from, to, false).map(::point),
        cross,
    )
}

@Composable
private fun GraphPane() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dp = LocalDensity.current.density
    val fields = remember {
        mutableStateListOf<TextFieldValue>().apply { addAll(Formula.graphs(App.settings.graphs).map { TextFieldValue(it, TextRange(it.length)) }) }
    }
    var focus by remember { mutableStateOf(-1) }
    var picked by rememberSaveable { mutableStateOf(0) }
    var cx by rememberSaveable { mutableStateOf(0.0) }
    var cy by rememberSaveable { mutableStateOf(0.0) }
    var span by rememberSaveable { mutableStateOf(SPAN) }
    var mark by rememberSaveable { mutableStateOf(-1) }
    var markX by rememberSaveable { mutableStateOf(0.0) }
    var wide by remember { mutableStateOf(0) }
    var high by remember { mutableStateOf(0) }

    val texts = fields.map { it.text }
    val compiled = remember(texts) {
        texts.map { t ->
            if (t.isBlank()) null to null
            else try { Formula.compile(t) to null } catch (x: Formula.Bad) { null to x.message }
        }
    }
    val curves = compiled.map { it.first }
    val shown = if (curves.getOrNull(picked) != null) picked else curves.indexOfFirst { it != null }
    val colours = listOf(tone.Sky, tone.Rose, tone.Mint, tone.Gold)
    val look = PlotLook(MaterialTheme.colorScheme.onSurface.toArgb(), extra.stroke.copy(alpha = 0.55f).toArgb(), extra.card.toArgb(), colours.map { it.toArgb() })

    fun save() { App.settings.graphs = Formula.graphsText(fields.map { it.text }) }
    fun change(i: Int, v: TextFieldValue) {
        val same = v.text == fields[i].text
        fields[i] = if (v.text.length <= Formula.MAX_TEXT) v else return
        if (!same) { picked = i; mark = -1; save() }
    }
    fun insert(s: String) {
        val i = if (focus in fields.indices) focus else 0
        val v = fields[i]
        val a = v.selection.min
        val t = v.text.substring(0, a) + s + v.text.substring(v.selection.max)
        change(i, TextFieldValue(t, TextRange(a + s.length)))
    }

    val found by produceState<Found?>(null, texts, shown, cx, cy, span, wide) {
        value = null
        if (shown < 0) return@produceState
        delay(250)
        // Own copies: a compiled formula is not for two threads at once.
        value = withContext(Dispatchers.Default) {
            val own = texts.map { t -> try { Formula.compile(t) } catch (_: Formula.Bad) { null } }
            search(own, shown, cx - span / 2, cx + span / 2)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val now = rememberUpdatedState(curves)
        Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp)).clipToBounds()) {
            Canvas(
                Modifier.fillMaxSize()
                    .semantics { contentDescription = "Graph. Drag to move, pinch to zoom, tap a curve to read a point." }
                    .pointerInput(Unit) {
                        detectTransformGestures { centre, pan, zoom, _ ->
                            val old = span / size.width
                            val next = (span / zoom).coerceIn(1e-4, 1e6)
                            val new = next / size.width
                            val dx = centre.x - size.width / 2.0
                            val dy = centre.y - size.height / 2.0
                            cx = (cx + dx * old - dx * new - pan.x * new).coerceIn(-1e7, 1e7)
                            cy = (cy - dy * old + dy * new + pan.y * new).coerceIn(-1e7, 1e7)
                            span = next
                        }
                    }
                    .pointerInput(Unit) {
                        fun hit(p: Offset) {
                            val per = span / size.width
                            val x = cx + (p.x - size.width / 2.0) * per
                            val y = cy - (p.y - size.height / 2.0) * per
                            val near = now.value.mapIndexedNotNull { i, f -> f?.let { i to Math.abs(it.at(x) - y) / per } }
                                .filter { it.second < 32 * density }.minByOrNull { it.second }
                            mark = near?.first ?: -1
                            markX = Formula.format(x, 4).toDoubleOrNull() ?: x
                            if (near != null) { picked = near.first; Haptics.tick(ctx) }
                        }
                        detectTapGestures(onLongPress = { hit(it) }, onTap = { hit(it) })
                    },
            ) {
                wide = size.width.toInt(); high = size.height.toInt()
                drawIntoCanvas { drawPlot(it.nativeCanvas, size.width, size.height, density, cx, cy, span, curves, look, if (mark >= 0) mark to markX else null) }
            }
            if (curves.all { it == null }) Column(Modifier.fillMaxSize().background(extra.card), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                CurveArt()
                Text("Type a function below, for example x^2 − 3.", color = extra.muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { GhostButton("Reset view") { cx = 0.0; cy = 0.0; span = SPAN; mark = -1 } }
            Box(Modifier.weight(1f)) {
                GhostButton("Share picture") {
                    val names = texts.mapIndexed { i, t -> i to t }.filter { curves[it.first] != null }
                    val side = 1080
                    val plot = if (wide > 0) side * high / wide else side
                    val scale = if (wide > 0) side * dp / wide else 3f
                    val b = Bitmap.createBitmap(side, plot + 70 * names.size + 30, Bitmap.Config.ARGB_8888)
                    val c = android.graphics.Canvas(b)
                    c.drawColor(look.back)
                    drawPlot(c, side.toFloat(), plot.toFloat(), scale, cx, cy, span, curves, look, if (mark >= 0) mark to markX else null)
                    val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 40f }
                    pen.color = look.back
                    c.drawRect(0f, plot.toFloat(), side.toFloat(), b.height.toFloat(), pen)
                    names.forEachIndexed { n, (i, t) -> pen.color = look.curves[i]; c.drawText("y${i + 1} = $t", 30f, plot + 60f + 70 * n, pen) }
                    scope.launch { sharePng(ctx, b, "graph", "Share graph") }
                }
            }
        }
        fields.forEachIndexed { i, v ->
            val wrong = compiled[i].second
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(7.dp)).background(colours[i]))
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    v, { change(i, it) }, Modifier.weight(1f).onFocusChanged { if (it.isFocused) focus = i }, singleLine = true,
                    prefix = { Text("y${i + 1} = ", color = extra.muted) }, isError = wrong != null,
                    supportingText = if (wrong != null) ({ Text(wrong) }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                )
                if (fields.size > 1) IconButton({ fields.removeAt(i); focus = -1; picked = 0; mark = -1; save() }) { Icon(Icons.Rounded.Close, "Remove y${i + 1}", tint = extra.muted) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("x", "^", "(", ")", "π", "√", "sin").forEach { k ->
                Box(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(extra.card).clickable { insert(if (k == "sin") "sin(" else k) },
                    contentAlignment = Alignment.Center) { Text(k, maxLines = 1) }
            }
        }
        if (fields.size < Formula.MAX_GRAPHS) GhostButton("Add a function") { fields.add(TextFieldValue("")); save() }
        val used = curves.indices.filter { curves[it] != null }
        if (used.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            used.forEach { i -> SelectChip("y${i + 1}", i == shown) { picked = i } }
        }
        if (shown >= 0) {
            val f = found
            if (f == null) Text("Looking for points…", color = extra.muted)
            else {
                Text("y${shown + 1} in this view. Angles are in radians.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Points("Zeros", f.zeros)
                Points("Highest points", f.highs)
                Points("Lowest points", f.lows)
                if (used.size > 1) Points("Crossings", f.crossings)
            }
        }
    }
}

@Composable
private fun Points(title: String, list: List<String>) = Column(Modifier.fillMaxWidth()) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    Text(if (list.isEmpty()) "None in this view" else list.joinToString("\n"), style = MaterialTheme.typography.bodyMedium, color = extra.muted)
}
