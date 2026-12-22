package com.lockedin.morning.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Formula
import com.lockedin.morning.learn.Maths
import com.lockedin.morning.learn.Maths.Verdict
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** Shows "x^2" and "2^(x + 1)" with a raised power, and a real minus sign. */
internal fun raised(text: String): AnnotatedString = buildAnnotatedString {
    val t = text.replace('-', '−')
    val up = SpanStyle(baselineShift = BaselineShift(0.42f), fontSize = 0.66.em)
    var i = 0
    while (i < t.length) {
        if (t[i] != '^') { append(t[i]); i++; continue }
        i++
        if (i < t.length && t[i] == '(') {
            var depth = 0; var j = i
            while (j < t.length) { if (t[j] == '(') depth++ else if (t[j] == ')' && --depth == 0) break; j++ }
            withStyle(up) { append(t.substring(i + 1, j.coerceAtMost(t.length))) }
            i = j + 1
        } else {
            var j = i
            if (j < t.length && t[j] == '−') j++
            while (j < t.length && t[j].isDigit()) j++
            if (j == i && j < t.length) j++
            withStyle(up) { append(t.substring(i, j)) }
            i = j
        }
    }
}

private class Ink(val line: Color, val fill: Color, val mark: Color, val soft: Color, val words: TextStyle, val m: TextMeasurer)

private fun DrawScope.word(ink: Ink, t: String, at: Offset, color: Color = ink.line) {
    if (t.isEmpty()) return
    val r = ink.m.measure(t, ink.words)
    drawText(r, color, Offset((at.x - r.size.width / 2).coerceIn(0f, maxOf(0f, size.width - r.size.width)), (at.y - r.size.height / 2).coerceIn(0f, maxOf(0f, size.height - r.size.height))))
}

private fun DrawScope.triangle(f: Maths.Triangle, ink: Ink) {
    val pad = 34.dp.toPx()
    // The top corner of a free triangle is not above a corner of the base.
    val top = if (f.free) f.angle.filter { it.isDigit() }.toDouble().let { d -> (f.height / kotlin.math.tan(Math.toRadians(d))).toFloat() } else f.base
    val left = minOf(0f, top); val wide = maxOf(f.base, top) - left
    val s = minOf((size.width - pad * 2) / wide, (size.height - pad * 1.7f) / f.height)
    val x0 = (size.width - wide * s) / 2 - left * s; val y0 = size.height - pad * 0.95f
    val a = Offset(x0, y0); val b = Offset(x0 + f.base * s, y0); val c = Offset(x0 + top * s, y0 - f.height * s)
    val p = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }
    drawPath(p, ink.fill)
    drawPath(p, ink.line, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
    if (!f.free) { val q = 13.dp.toPx(); drawPath(Path().apply { moveTo(b.x - q, b.y); lineTo(b.x - q, b.y - q); lineTo(b.x, b.y - q) }, ink.line, style = Stroke(2.dp.toPx())) }
    if (f.angle.isNotEmpty()) {
        val turn = Math.toDegrees(kotlin.math.atan2((a.y - c.y).toDouble(), (c.x - a.x).toDouble())).toFloat()
        val r = minOf(26.dp.toPx(), f.base * s * 0.4f)
        drawArc(ink.mark, -turn, turn, false, Offset(a.x - r, a.y - r), Size(r * 2, r * 2), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        val half = Math.toRadians(turn / 2.0); val d = r + 22.dp.toPx()
        word(ink, f.angle, Offset(a.x + (d * kotlin.math.cos(half)).toFloat(), a.y - (d * kotlin.math.sin(half)).toFloat()), ink.mark)
    }
    fun tint(t: String) = if (t.any { it.isLetter() }) ink.mark else ink.line
    word(ink, f.bottom, Offset((a.x + b.x) / 2, a.y + 16.dp.toPx()), tint(f.bottom))
    word(ink, f.side, Offset((b.x + c.x) / 2 + 17.dp.toPx(), (b.y + c.y) / 2), tint(f.side))
    word(ink, f.long, Offset((a.x + c.x) / 2 - 16.dp.toPx(), (a.y + c.y) / 2 - 12.dp.toPx()), tint(f.long))
}

private fun DrawScope.sector(f: Maths.Sector, ink: Ink) {
    val r = size.height * 0.42f; val o = Offset(size.width / 2, size.height / 2)
    val box = Offset(o.x - r, o.y - r); val dim = Size(r * 2, r * 2)
    if (f.degrees < 360) drawCircle(ink.soft, r, o, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))))
    drawArc(ink.fill, -f.degrees, f.degrees, true, box, dim)
    if (f.degrees < 360) drawArc(ink.line, -f.degrees, f.degrees, true, box, dim, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
    else { drawCircle(ink.line, r, o, style = Stroke(3.dp.toPx())); drawLine(ink.line, o, Offset(o.x + r, o.y), 3.dp.toPx()); drawCircle(ink.line, 3.5.dp.toPx(), o) }
    word(ink, f.radius, Offset(o.x + r * 0.55f, o.y + 13.dp.toPx()), ink.mark)
    if (f.angle.isNotEmpty()) Math.toRadians(f.degrees / 2.0).let { t -> word(ink, f.angle, Offset(o.x + (r * 0.5f * kotlin.math.cos(t)).toFloat(), o.y - (r * 0.5f * kotlin.math.sin(t)).toFloat())) }
}

private fun DrawScope.curve(f: Maths.Curve, ink: Ink, grow: Float) {
    val e = try { Formula.compile(f.formula) } catch (_: Exception) { return }
    fun y(x: Float) = e.at(x.toDouble()).toFloat()
    val n = 120; val xs = (0..n).map { f.from + (f.to - f.from) * it / n }; val ys = xs.map(::y)
    // A steep curve leaves the picture, so that the interesting part stays big.
    val mid = f.at?.let(::y) ?: if (f.area != null) 0f else ys.let { if (it[n / 2] < it[0]) it.min() else it.max() }
    val reach = ys.map { kotlin.math.abs(it - mid) }.sorted()[(n * 0.72f).toInt()].coerceAtLeast(1f)
    val low = if (f.area != null) -reach * 0.12f else mid - reach; val high = mid + reach
    fun px(x: Float) = (x - f.from) / (f.to - f.from) * size.width
    fun py(v: Float) = size.height * 0.94f - (v - low) / (high - low) * size.height * 0.88f
    clipRect {
        if (0f in low..high) drawLine(ink.soft, Offset(0f, py(0f)), Offset(size.width, py(0f)), 1.5.dp.toPx())
        if (0f in f.from..f.to) drawLine(ink.soft, Offset(px(0f), 0f), Offset(px(0f), size.height), 1.5.dp.toPx())
        f.area?.let { (a, b) ->
            val p = Path().apply { moveTo(px(a), py(0f)); for (i in 0..60) { val x = a + (b - a) * i / 60 * grow; lineTo(px(x), py(y(x))) }; lineTo(px(a + (b - a) * grow), py(0f)); close() }
            drawPath(p, ink.mark.copy(alpha = 0.3f))
        }
        val path = Path().apply { xs.forEachIndexed { i, x -> if (i == 0) moveTo(px(x), py(ys[i])) else lineTo(px(x), py(ys[i])) } }
        clipRect(right = size.width * grow) { drawPath(path, ink.line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        f.at?.let { a ->
            val h = 0.001f; val m = (y(a + h) - y(a - h)) / (2 * h); val w = (f.to - f.from) * 0.32f * grow
            drawLine(ink.mark, Offset(px(a - w), py(y(a) - m * w)), Offset(px(a + w), py(y(a) + m * w)), 2.5.dp.toPx(), StrokeCap.Round)
            drawCircle(ink.mark, 5.dp.toPx(), Offset(px(a), py(y(a))))
        }
    }
    f.area?.let { (a, b) -> for (v in listOf(a, b)) word(ink, Maths.num(v.toDouble()), Offset(px(v), py(0f) + 9.dp.toPx())) }
}

@Composable
private fun Picture(f: Maths.Figure) {
    val grow = remember(f) { Animatable(0f) }
    LaunchedEffect(f) { grow.animateTo(1f, tween(650)) }
    val ink = Ink(MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), tone.Flame, extra.muted.copy(alpha = 0.6f), MaterialTheme.typography.titleMedium, rememberTextMeasurer())
    Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = when (f) {
        is Maths.Triangle -> "A triangle. " + listOf(f.bottom, f.side, f.long, f.angle).filter { it.isNotEmpty() }.joinToString(", ")
        is Maths.Curve -> "The graph of ${f.formula}"; is Maths.Sector -> "A circle with radius ${f.radius}" } }) {
        when (f) { is Maths.Triangle -> triangle(f, ink); is Maths.Sector -> sector(f, ink); is Maths.Curve -> curve(f, ink, grow.value) }
    }
}

private val KEYS = listOf("x", "^", "(", ")", "√", "/", ",", "−", "+")

@Composable
fun MathsScreen(onBack: () -> Unit) = GrowPage("Maths practice", onBack) { pad ->
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 20.dp)) {
        Tabs(listOf("Practice", "Topics"), tab) { tab = it }
        if (tab == 0) Practice() else Topics { tab = 0 }
    }
}

@Composable
private fun Practice() {
    val s = App.settings
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val state = watch { Maths.read(s.maths) }
    val chosen = watch { s.mathsTopics }
    var task by remember(chosen) { mutableStateOf(Maths.next(Maths.read(s.maths), chosen, null)) }
    var typed by remember(task) { mutableStateOf(TextFieldValue("")) }
    var shown by remember(task) { mutableStateOf(0) }
    var said by remember(task) { mutableStateOf<Verdict?>(null) }
    var over by remember(task) { mutableStateOf(false) }
    var level by remember(task) { mutableStateOf(state.skill(task.topic).level) }
    val scroll = rememberScrollState()

    fun end(right: Boolean) {
        val today = Time.today()
        val before = Maths.read(s.maths)
        val after = Maths.after(before, task.topic, right, today)
        s.maths = Maths.write(after)
        level = after.skill(task.topic).level
        if (right && after.today <= Maths.XP_A_DAY) Progress.award(1)
        over = true
    }
    fun check() {
        if (over || typed.text.isBlank()) return
        val v = Maths.check(task, typed.text)
        // The first wrong answer gives a first step. The second one shows the way.
        said = v
        if (v == Verdict.RIGHT) { Haptics.tick(ctx); end(shown == 0) }
        else if (v == Verdict.WRONG) { if (shown == 0) shown = 1 else { shown = task.steps.size; end(false) } }
    }
    LaunchedEffect(shown, over) { if (shown > 0 || over) scroll.animateScrollTo(scroll.maxValue) }

    val t = Maths.topic(task.topic)!!
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${t.title}, level $level", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                Text(if (state.day == Time.today()) "${state.today} today" else "0 today", style = MaterialTheme.typography.labelLarge, color = extra.muted)
            }
            Text(task.ask, style = MaterialTheme.typography.titleMedium)
            Text(raised(task.show), style = MaterialTheme.typography.displaySmall, lineHeight = 1.25.em)
            task.figure?.let { Picture(it) }
            if (!over) {
                OutlinedTextField(typed, { typed = it.copy(text = it.text.replace("\n", "").take(80)); if (said != Verdict.WRONG) said = null }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Your answer") }, supportingText = if (task.tip.isEmpty()) null else ({ Text(task.tip) }),
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { check() }))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KEYS.forEach { key ->
                        com.lockedin.morning.ui.theme.Box(Modifier.weight(1f).height(44.dp).clip(MaterialTheme.shapes.small).clickable {
                            val a = typed.selection.min; val b = typed.selection.max
                            typed = TextFieldValue(typed.text.replaceRange(a, b, key), TextRange(a + 1))
                        }.semantics { contentDescription = "Type $key" }, contentAlignment = Alignment.Center) { Text(key, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
            val (line, tint) = when {
                over && said == Verdict.RIGHT -> (if (shown == 0) "Right" else "Right, with some help") to tone.Mint
                over -> "The answer is ${task.solution}" to tone.Flame
                said == Verdict.WRONG -> "Not yet. Here is the first step." to tone.Flame
                said == Verdict.NOT_FINISHED -> (when (task.kind) { Maths.Kind.NUMBERS, Maths.Kind.PAIR -> "Type both numbers, with a comma between them."; Maths.Kind.FACTORS -> "The value is right. Now write it with brackets."; else -> "The value is right, but you can make it shorter." }) to tone.Gold
                said == Verdict.UNREADABLE -> "The app cannot read this. ${task.tip.ifEmpty { "Type only the number." }}" to tone.Gold
                else -> "" to tone.Gold
            }
            if (line.isNotEmpty()) Text(raised(line), style = MaterialTheme.typography.titleLarge, color = tint)
            val steps = if (over) task.steps.size else shown
            if (steps > 0) AppCard(Modifier.fillMaxWidth()) {
                task.steps.take(steps).forEachIndexed { i, st ->
                    Row(Modifier.padding(vertical = 6.dp)) {
                        Text("${i + 1}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(26.dp))
                        Text(raised(st), style = MaterialTheme.typography.bodyLarge, lineHeight = 1.4.em)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (over) BigButton("Next question") { task = Maths.next(Maths.read(s.maths), chosen, task.topic) }
            else {
                GhostButton(if (shown == 0) "Show a step" else if (shown < task.steps.size) "One more step" else "I see it", Modifier.weight(1f)) { if (shown < task.steps.size) shown++; if (shown == task.steps.size) end(false) }
                BigButton("Check", Modifier.weight(1f), enabled = typed.text.isNotBlank()) { check() }
            }
        }
    }
}

/** All kinds of questions. The ring shows how well you know one. Tap to choose what you practise. */
@Composable
private fun Topics(onStart: () -> Unit) {
    val s = App.settings
    val state = watch { Maths.read(s.maths) }
    val chosen = watch { s.mathsTopics }
    val colours = listOf(tone.Sky, tone.Gold, tone.Rose, tone.Mint)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(if (state.done == 0) "Choose what you want to practise. With no choice, you get all of them." else "${state.right} of ${state.done} right so far. What you get wrong comes back more often.",
                style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 14.dp))
            Maths.Area.entries.forEach { area ->
                val list = Maths.TOPICS.filter { it.area == area }
                val all = list.all { it.id in chosen }
                SectionTitle(area.title, action = if (all) "None" else "All") { s.mathsTopics = if (all) chosen - list.map { it.id }.toSet() else chosen + list.map { it.id } }
                list.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        row.forEach { t ->
                            val on = t.id in chosen; val k = state.skill(t.id)
                            Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable { s.mathsTopics = if (on) chosen - t.id else chosen + t.id }.padding(vertical = 8.dp, horizontal = 2.dp)
                                .semantics { stateDescription = if (on) "Chosen" else "Not chosen" }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Ring(k.strength, Modifier.size(56.dp), color = colours[area.ordinal], stroke = 5.dp) {
                                    if (on) Icon(Icons.Rounded.Check, null, Modifier.size(24.dp), tint = colours[area.ordinal]) else Text(if (k.last.isEmpty()) "–" else "${k.level}", style = MaterialTheme.typography.titleMedium, color = extra.muted)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(t.title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, color = if (on) MaterialTheme.colorScheme.onSurface else extra.muted)
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        BigButton(if (chosen.isEmpty()) "Practise all" else if (chosen.size == 1) "Practise 1 topic" else "Practise ${chosen.size} topics", Modifier.padding(vertical = 12.dp), onClick = onStart)
    }
}
