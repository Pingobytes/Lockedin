package com.lockedin.morning.ui.make

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.PictureFiles
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.make.Poses
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.*
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlin.math.hypot
import kotlinx.coroutines.delay

private val paper = Color(0xfff6f0e2)
private val ink = Color(0xff26303c)
private val pens = listOf(ink, Color(0xffb3492f), Color(0xff2f6f8f), Color(0xff4f7a3a))

private fun DrawScope.lines(l: List<Poses.Line>) = l.forEach { s ->
    val c = pens[s.color % pens.size]; val w = s.width * size.width / 360f
    if (s.dots.size == 2) drawCircle(c, w, Offset(s.dots[0] * size.width, s.dots[1] * size.height))
    else drawPath(Path().apply { moveTo(s.dots[0] * size.width, s.dots[1] * size.height); for (i in 2 until s.dots.size step 2) lineTo(s.dots[i] * size.width, s.dots[i + 1] * size.height) }, c, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A sheet of paper for one finger or a pen. */
@Composable
internal fun SketchPad(says: String, l: List<Poses.Line>, over: DrawScope.() -> Unit = {}, change: (List<Poses.Line>) -> Unit) {
    var now by remember { mutableStateOf(emptyList<Float>()) }; var color by remember { mutableIntStateOf(0) }; var thick by remember { mutableStateOf(false) }
    val all by rememberUpdatedState(l); val go by rememberUpdatedState(change)
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.25f).clip(MaterialTheme.shapes.medium).background(paper).semantics { contentDescription = "$says. ${l.size} lines" }.pointerInput(Unit) {
        fun p(o: Offset) = listOf((o.x / size.width).coerceIn(0f, 1f), (o.y / size.height).coerceIn(0f, 1f))
        detectDragGestures({ now = p(it) }, { if (now.size >= 4) go(all + Poses.Line(now, color, if (thick) 9f else 3f)); now = emptyList() }, { now = emptyList() }) { c, _ -> c.consume(); if (now.size < 1600) now = now + p(c.position) }
    }.pointerInput(Unit) { detectTapGestures { go(all + Poses.Line(listOf(it.x / size.width, it.y / size.height), color, if (thick) 9f else 3f)) } }) { lines(l); if (now.isNotEmpty()) lines(listOf(Poses.Line(now, color, if (thick) 9f else 3f))); over() }
    Row { Choices(listOf("Black", "Red", "Blue", "Green"), listOf("Black", "Red", "Blue", "Green")[color]) { color = listOf("Black", "Red", "Blue", "Green").indexOf(it) } }
    Row { Tick("Thick", thick) { thick = it }; Link("Undo", l.isNotEmpty()) { change(l.dropLast(1)) }; Link("Clear", l.isNotEmpty()) { change(emptyList()) } }
}
@Composable internal fun Sheet(says: String, l: List<Poses.Line>, m: Modifier = Modifier.fillMaxWidth(), over: DrawScope.() -> Unit = {}) = Canvas(m.aspectRatio(1.25f).clip(MaterialTheme.shapes.medium).background(paper).semantics { contentDescription = says }) { lines(l); over() }

private fun DrawScope.body(b: List<Float>, c: Color, w: Float) { fun p(i: Int) = Offset(b[i * 2] * size.width, b[i * 2 + 1] * size.height)
    Poses.bones.forEach { (i, j) -> if (i != 0) drawLine(c, p(i), p(j), w, StrokeCap.Round) }; drawLine(c, p(0), p(1), w, StrokeCap.Round); drawCircle(c, size.minDimension * .07f, p(0)) }

/** Key poses on a time line, before you draw the frames between them. */
@Composable
internal fun PoseLine() {
    val s = hold(Poses.shelf); val f = s.v.film; var at by rememberSaveable { mutableIntStateOf(0) }; var play by remember { mutableStateOf(false) }; var grab by remember { mutableIntStateOf(-1) }; var held by remember { mutableIntStateOf(0) }
    fun set(n: Poses.Film) = s.edit { copy(film = n) }
    val b = Poses.at(f, at.toFloat()) ?: Poses.stand; val key = f.keys.firstOrNull { it.frame == at }; val old = f.keys.lastOrNull { it.frame < at }?.body
    LaunchedEffect(play) { while (play) { delay(1000L / f.rate); at = (at + 1) % f.frames } }
    DField("Name of the film", f.name, 40) { set(f.copy(name = it)) }
    DText("Go to a frame, then drag a joint. This makes a key pose. The grey body is the pose before it.")
    val hot = MaterialTheme.colorScheme.primary; val now by rememberUpdatedState(b); val film by rememberUpdatedState(f); val frame by rememberUpdatedState(at)
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(paper).semantics { contentDescription = "Body at frame $at${if (key != null) ", key pose" else ""}" }.pointerInput(Unit) {
        grab({ o -> val far = { i: Int -> hypot(now[i * 2] * size.width - o.x, now[i * 2 + 1] * size.height - o.y) }; val i = Poses.joints.indices.minBy(far); (far(i) < 32.dp.toPx()).also { if (it) { play = false; grab = i; held = i } } }, { grab = -1 }) { d -> if (grab >= 0) { val n = now.toMutableList(); val whole = grab == 2
            for (i in Poses.joints.indices) if (i == grab || whole) { n[i * 2] = (n[i * 2] + d.x / size.width).coerceIn(.02f, .98f); n[i * 2 + 1] = (n[i * 2 + 1] + d.y / size.height).coerceIn(.02f, .98f) }; set(Poses.put(film, Poses.Key(frame, n, film.keys.firstOrNull { it.frame == frame }?.note.orEmpty()))) } }
    }) { if (old != null && !play) body(old, ink.copy(alpha = .16f), 9f); body(b, ink, 11f); if (!play) for (i in Poses.joints.indices) drawCircle(if (i == held) hot else ink.copy(alpha = .5f), if (i == held) 16f else 10f, Offset(b[i * 2] * size.width, b[i * 2 + 1] * size.height), style = Stroke(4f)) }
    Canvas(Modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = "Time line. Key poses at ${f.keys.joinToString { it.frame.toString() }}" }.pointerInput(Unit) { detectTapGestures { at = (it.x / size.width * film.frames).toInt().coerceIn(0, film.frames - 1) } }) {
        val k = size.width / f.frames; for (i in 0 until f.frames) drawLine(Color.Gray.copy(alpha = if (i % f.rate == 0) .9f else .35f), Offset((i + .5f) * k, if (i % f.rate == 0) 4f else size.height * .35f), Offset((i + .5f) * k, size.height - 4f), 2f)
        f.keys.forEach { drawCircle(hot, 9.dp.toPx(), Offset((it.frame + .5f) * k, size.height / 2)) }; drawLine(hot, Offset((at + .5f) * k, 0f), Offset((at + .5f) * k, size.height), 5f) }
    Slider(at.toFloat(), { at = it.toInt(); play = false }, valueRange = 0f..(f.frames - 1f)); Text("Frame ${at + 1} of ${f.frames} · ${"%.1f".format(at / f.rate.toFloat())} s${if (key != null) " · key pose" else ""}")
    Row { Link(if (play) "Stop" else "Play", f.keys.size > 1) { play = !play }; Link("Copy this pose here", f.keys.isNotEmpty() && key == null) { set(Poses.put(f, Poses.Key(at, b))) }; Link("Remove key", key != null) { set(f.copy(keys = f.keys - key!!)) } }
    if (key != null) DField("What happens in this pose?", key.note, 80) { t -> set(Poses.put(f, key.copy(note = t))) }
    // Without a drag: one joint in small steps.
    Choices(Poses.joints, Poses.joints[held]) { held = Poses.joints.indexOf(it) }
    Row { listOf("←" to (-.03f to 0f), "→" to (.03f to 0f), "↑" to (0f to -.03f), "↓" to (0f to .03f)).forEach { (t, d) -> Link(t) { val n = b.toMutableList(); n[held * 2] = (n[held * 2] + d.first).coerceIn(.02f, .98f); n[held * 2 + 1] = (n[held * 2 + 1] + d.second).coerceIn(.02f, .98f); set(Poses.put(f, Poses.Key(at, n, key?.note.orEmpty()))) } } }
    Fine("Length", f.frames / f.rate, 1, 20, " s") { v -> set(f.copy(frames = v * f.rate, keys = f.keys.filter { it.frame < v * f.rate })); at = at.coerceAtMost(v * f.rate - 1) }
    Choices(listOf("6", "8", "12", "15"), f.rate.toString()) { v -> val r = v.toInt(); val sec = f.frames / f.rate; set(f.copy(rate = r, frames = sec * r, keys = f.keys.map { it.copy(frame = it.frame * r / f.rate) }.distinctBy { it.frame })); at = 0 }; DText("Pictures in one second")
    if (f.keys.size > 1) CardBox { Head("Drawings between the poses"); Poses.gaps(f).forEach { Text(it) }; DText("Together ${f.frames} pictures, ${f.keys.size} of them are key poses.") }
    if (f.keys.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { f.keys.forEach { k -> Column(Modifier.width(96.dp)) { Canvas(Modifier.size(96.dp).background(paper).semantics { contentDescription = "Pose at frame ${k.frame}" }) { body(k.body, ink, 5f) }; DText("${k.frame + 1}. ${k.note}") } } }
}

private fun DrawScope.stamp(k: Poses.Stamp) { val x = k.x * size.width; val y = k.y * size.height; val r = size.width * .07f; val c = ink.copy(alpha = .75f)
    when (k.kind) {
        "Layers" -> for (i in -2..2) drawLine(c, Offset(x - r, y + i * r * .35f), Offset(x + r, y + i * r * .35f), 4f)
        "Large crystals" -> for (i in 0..3) { val a = Offset(x + (i % 2 * 2 - 1) * r * .5f, y + (i / 2 * 2 - 1) * r * .5f); drawPath(Path().apply { moveTo(a.x, a.y - r * .45f); lineTo(a.x + r * .4f, a.y); lineTo(a.x + r * .1f, a.y + r * .45f); lineTo(a.x - r * .4f, a.y + r * .1f); close() }, c, style = Stroke(4f)) }
        "Fine grains" -> for (i in 0..24) drawCircle(c, 3f, Offset(x + ((i * 37 % 25) / 12.5f - 1) * r, y + ((i * 53 % 25) / 12.5f - 1) * r))
        "Holes" -> for (i in 0..5) drawCircle(c, r * (.12f + i % 3 * .07f), Offset(x + ((i * 5 % 6) / 2.5f - 1) * r, y + ((i * 7 % 6) / 2.5f - 1) * r), style = Stroke(4f))
        "Round pebbles" -> for (i in 0..5) drawOval(c, Offset(x + ((i % 3) - 1.4f) * r * .75f, y + (i / 3 - .8f) * r), Size(r * .6f, r * .42f), style = Stroke(4f))
        "Wavy bands" -> for (i in -1..1) drawPath(Path().apply { moveTo(x - r, y + i * r * .5f); cubicTo(x - r * .4f, y + i * r * .5f - r * .6f, x + r * .4f, y + i * r * .5f + r * .6f, x + r, y + i * r * .5f) }, c, style = Stroke(5f))
        else -> for (i in 0..3) drawArc(c, 200f, 140f, false, Offset(x - r * (.3f + i * .2f), y - r * (.3f + i * .2f)), Size(r * (.6f + i * .4f), r * (.6f + i * .4f)), style = Stroke(4f))
    } }

/** Rock sketches of one walk, with a question at the start and an answer at the end. */
@Composable
internal fun RockWalk() {
    val s = hold(Poses.shelf); var l by remember { mutableStateOf(emptyList<Poses.Line>()) }; var st by remember { mutableStateOf(emptyList<Poses.Stamp>()) }; var place by rememberSaveable { mutableStateOf("") }; var note by rememberSaveable { mutableStateOf("") }; var guess by rememberSaveable { mutableStateOf("") }; var kind by remember { mutableStateOf("") }
    DField("Question for this walk, for example “Was there a sea here?”", s.v.question, 120) { s.edit { copy(question = it) } }
    CardBox { Head("Stop ${s.v.rocks.size + 1}"); DText("Draw the outline of the rock. Then choose a texture and tap where you see it."); SketchPad("Sketch of the rock", l, { st.forEach { stamp(it) }; val w = size.width * .2f; drawLine(ink, Offset(size.width * .75f, size.height * .93f), Offset(size.width * .75f + w, size.height * .93f), 5f) }) { n ->
            // A tap with a texture puts the texture there and draws no dot.
            val d = n.lastOrNull()?.dots; if (kind.isNotEmpty() && n.size > l.size && d?.size == 2) st = st + Poses.Stamp(kind, d[0], d[1]) else l = n }
        Choices(Poses.textures, kind) { kind = if (kind == it) "" else it }; if (st.isNotEmpty()) Link("Remove the last texture") { st = st.dropLast(1) }
        DField("Place", place, 60) { place = it }; DField("Colour, hardness, how long is the line at the bottom?", note, 300) { note = it }
        DField("Your own idea about this rock", guess, 120) { guess = it }; if (st.isNotEmpty() && guess.isNotBlank()) Text(Poses.clue(st.map { it.kind })) else if (st.isNotEmpty()) DText("Write your idea first. Then the app gives a clue.")
        Link("Keep this stop", l.isNotEmpty() && st.isNotEmpty() && place.isNotBlank()) { s.edit { copy(rocks = rocks + Poses.Rock(Time.today(), place.trim(), l, st, note, guess)) }; l = emptyList(); st = emptyList(); place = ""; note = ""; guess = ""; kind = "" } }
    s.v.rocks.forEachIndexed { i, r -> CardBox { Head("${i + 1}. ${r.place}"); Sheet("Sketch of ${r.place}: ${r.stamps.map { it.kind }.distinct().joinToString()}", r.lines) { r.stamps.forEach { stamp(it) } }; if (r.note.isNotBlank()) Text(r.note); if (r.guess.isNotBlank()) Text("Your idea: ${r.guess}"); DText(Poses.clue(r.stamps.map { it.kind })); Delete(r) { s.edit { copy(rocks = rocks - r) } } } }
    if (s.v.rocks.size > 1) CardBox { Head(s.v.question.ifBlank { "What do the stops tell together?" }); Poses.walk(s.v.rocks).forEach { Text(it) }; DText("Textures are clues. A geologist also tests hardness and minerals.") }
}

/** Sketches, failed versions and the result of a project in one line. */
@Composable
internal fun SketchBook() {
    val s = hold(Poses.shelf); val ctx = LocalContext.current; var open by rememberSaveable { mutableStateOf("") }; var name by rememberSaveable { mutableStateOf("") }; val w = s.v.works.firstOrNull { it.name == open }
    if (w == null) { s.v.works.forEach { DLink(it.name, "${it.steps.count { x -> x.kind == "Sketch" }} sketches · ${it.steps.count { x -> x.kind == "Failed" }} failed · ${it.steps.count { x -> x.kind == "Final" }} final") { open = it.name } }; DField("Name of the project", name, 50) { name = it }; Link("New project", name.isNotBlank() && s.v.works.none { it.name == name.trim() }) { s.edit { copy(works = works + Poses.Work(name.trim())) }; open = name.trim(); name = "" }; return }
    fun set(n: List<Poses.Step>) = s.edit { copy(works = works.map { if (it.name == w.name) it.copy(steps = n) else it }) }
    Link("All projects") { open = "" }; Text(w.name, style = MaterialTheme.typography.headlineSmall)
    val col = mapOf("Sketch" to tone.Sky, "Failed" to tone.Rose, "Final" to tone.Mint)
    if (w.steps.isEmpty()) DText("Add the first sketch below. The line grows from left to right.")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { w.steps.forEachIndexed { i, x -> Column(Modifier.width(210.dp)) { Text("${i + 1}. ${x.kind}", color = col[x.kind] ?: tone.Sky, style = MaterialTheme.typography.titleSmall)
            if (x.photo.isNotEmpty()) photo(x.photo)?.let { androidx.compose.foundation.Image(it.asImageBitmap(), "${x.kind}: ${x.text}", Modifier.fillMaxWidth().aspectRatio(1.25f).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop) } else Sheet("${x.kind}: ${x.text}", x.lines); Text(x.text); DText(x.day)
            Row { Link("←", i > 0) { set(w.steps.toMutableList().apply { add(i - 1, removeAt(i)) }) }; Link("→", i < w.steps.lastIndex) { set(w.steps.toMutableList().apply { add(i + 1, removeAt(i)) }) }; Delete(x) { if (x.photo.isNotEmpty()) PictureFiles.delete(ctx, x.photo); set(w.steps - x) } } }
        if (i < w.steps.lastIndex) Canvas(Modifier.width(26.dp).height(120.dp)) { val y = size.height * .6f; drawLine(Color.Gray, Offset(0f, y), Offset(size.width, y), 5f); drawLine(Color.Gray, Offset(size.width - 16f, y - 14f), Offset(size.width, y), 5f); drawLine(Color.Gray, Offset(size.width - 16f, y + 14f), Offset(size.width, y), 5f) } } }
    CardBox { Head("Next step"); var kind by rememberSaveable { mutableStateOf("Sketch") }; var text by rememberSaveable { mutableStateOf("") }; var l by remember { mutableStateOf(emptyList<Poses.Line>()) }
        Choices(listOf("Sketch", "Failed", "Final"), kind) { kind = it }; DField(when (kind) { "Failed" -> "What failed, and what did you learn?"; "Final" -> "What is it now, and why this way?"; else -> "Idea of this sketch" }, text, 200) { text = it }
        SketchPad("New drawing", l) { l = it }; Link("Add the drawing", l.isNotEmpty() && text.isNotBlank()) { set(w.steps + Poses.Step(kind, text.trim(), l, day = Time.today())); l = emptyList(); text = "" }
        if (text.isNotBlank()) AddPhoto("Or add a photo") { f -> set(w.steps + Poses.Step(kind, text.trim(), photo = f, day = Time.today())); text = "" } }
    Delete(w.name, "Delete the project") { w.steps.filter { it.photo.isNotEmpty() }.forEach { PictureFiles.delete(ctx, it.photo) }; s.edit { copy(works = works - w) }; open = "" }
}

/** The same object with less material. The app blocks a plan above the limit. */
@Composable
internal fun Redesign() {
    val s = hold(Poses.shelf); val i = s.v.item; val t = Poses.things.first { it.name == i.name }; val all = Poses.used(t, emptyMap()); val now = Poses.used(t, i.sizes); val limit = all * i.limit / 100; val weak = Poses.weak(t, i.sizes)
    Choices(Poses.things.map { it.name }, i.name) { v -> s.edit { copy(item = Poses.Item(v, limit = i.limit)) } }
    Text("Rule: ${t.rule}"); Fine("You may use", i.limit, 30, 95, " % of the material") { v -> s.edit { copy(item = i.copy(limit = v)) } }
    val c = if (now <= limit) tone.Mint else tone.Rose; val g = extra.stroke
    Canvas(Modifier.fillMaxWidth().height(34.dp).semantics { contentDescription = "${Math.round(now / all * 100)} percent of the old material" }) { drawRect(g, size = size); drawRect(c, size = Size((size.width * now / all).toFloat().coerceAtMost(size.width), size.height)); val x = size.width * i.limit / 100; drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 6f) }
    Text("${Math.round(now)} cm³ of ${Math.round(limit)} cm³", color = c)
    Canvas(Modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = "Parts of the ${t.name} from the side, old in grey and new in colour" }) { val n = t.bits.size; val k = size.width / n; t.bits.forEachIndexed { j, b -> val v = i.sizes[b.name] ?: b.size; val u = minOf(k * .8f / b.size[1], size.height * .9f / b.size[0]); fun box(z: List<Float>, col: Color, fill: Boolean) { val sz = Size(z[1] * u, z[0] * u); val o = Offset(k * (j + .5f) - sz.width / 2, size.height - sz.height); if (fill) drawRect(col, o, sz) else drawRect(col, o, sz, style = Stroke(4f)) }; box(v, c.copy(alpha = .55f), true); box(b.size, Color.Gray, false) } }
    t.bits.forEach { b -> val v = i.sizes[b.name] ?: b.size; CardBox { Text("${b.name}${if (b.count > 1) " · ${b.count} pieces" else ""}"); listOf("Length", "Width", "Thickness").forEachIndexed { k, n -> Text("$n ${"%.1f".format(v[k])} cm"); Slider(v[k], { x -> val r = Math.round(x * 10) / 10f; s.edit { copy(item = i.copy(sizes = i.sizes + (b.name to v.toMutableList().also { it[k] = r }))) } }, valueRange = 0f..b.size[k] * 1.3f) } } }
    weak.forEach { Text(it, color = tone.Gold) }
    val ok = now <= limit && weak.isEmpty(); Text(if (now > limit) "This plan is over the limit. Take away ${Math.round(now - limit)} cm³." else if (weak.isEmpty()) "It fits the limit and keeps the function. You saved ${100 - Math.round(now / all * 100)} %." else "It fits the limit, but it does not work.", color = if (ok) tone.Mint else tone.Rose)
    DText("The model counts solid material and simple minimum sizes. Test a real object with a small load first.")
    var said by remember(i.name) { mutableStateOf(false) }; Link(if (said) "It is in Sketch line" else "Put this plan into a project", ok && !said) { val text = t.bits.joinToString("; ") { b -> "${b.name} ${(i.sizes[b.name] ?: b.size).joinToString(" × ")} cm" }; s.edit { val n = "${t.name} with ${i.limit} %"; val step = Poses.Step("Sketch", text, day = Time.today()); copy(works = if (works.any { it.name == n }) works.map { if (it.name == n) it.copy(steps = it.steps + step) else it } else works + Poses.Work(n, listOf(step))) }; said = true }
}
