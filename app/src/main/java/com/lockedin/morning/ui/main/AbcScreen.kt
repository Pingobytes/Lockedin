package com.lockedin.morning.ui.main

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Practice
import com.lockedin.morning.learn.Abc
import com.lockedin.morning.learn.Abc.Do
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.random.Random

/** A letter in the font of the phone: the font of the app does not have these letters. */
@Composable
private fun Sign(t: String, size: TextUnit, color: Color = MaterialTheme.colorScheme.onSurface, modifier: Modifier = Modifier) =
    androidx.compose.material3.Text(t, modifier, color, fontSize = size, lineHeight = size * 1.2f, fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center, softWrap = false)

@Composable
private fun inkOf(id: String) = when (id) { "hiragana" -> tone.Rose; "katakana" -> tone.Sky; "hangul" -> tone.Iris; "cyrillic" -> tone.Gold; else -> tone.Mint }

@Composable
fun AbcScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Learn an alphabet", onBack) { pad ->
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "say") { Text("Trace each letter with your finger, hear it, then find it again. Five new letters take about 4 minutes.", Modifier.padding(bottom = 4.dp), extra.muted, MaterialTheme.typography.bodyMedium) }
        Abc.ALL.forEach { a ->
            item(key = a.id) {
                val n = watch { Abc.known(a.id).size }; val c = inkOf(a.id)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.copy(alpha = 0.15f)).clickable(role = Role.Button) { onOpen("abc/${a.id}") }) {
                    // Two big letters that go over the edge of the card.
                    Row(Modifier.align(Alignment.CenterEnd).offset(x = 14.dp)) { Sign(when (a.id) { "hiragana" -> "あ"; "katakana" -> "ネ"; "hangul" -> "한"; "cyrillic" -> "Яж"; else -> "Ωλ" }, 104.sp, c.copy(alpha = 0.85f), Modifier.semantics { contentDescription = "" }) }
                    Column(Modifier.padding(18.dp).widthIn(max = 190.dp).heightIn(min = 104.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(a.name, style = MaterialTheme.typography.headlineMedium)
                        Text(a.about, color = extra.muted, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Text(if (n == 0) "Start with the first ${if (a.row == 4) 4 else 5}" else "$n of ${a.letters.size} known", style = MaterialTheme.typography.labelLarge)
                        Bar(n / a.letters.size.toFloat(), color = c, height = 5.dp)
                    }
                }
            }
        }
    }
}

/** All letters of one alphabet. */
@Composable
fun AbcSetScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val a = Abc.set(id) ?: return GrowPage("Learn an alphabet", onBack) { pad -> Text("This alphabet is gone.", Modifier.padding(pad).padding(20.dp)) }
    GrowPage(a.name, onBack) { pad ->
        val known = watch { Abc.known(a.id) }; val next = Abc.next(a, known); val c = inkOf(a.id)
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "go") {
                Column(Modifier.padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (next.isNotEmpty()) BigButton(if (known.isEmpty()) "Learn the first ${next.size}" else if (next.size == 1) "Learn the last one" else "Learn the next ${next.size}") { onOpen("abc/${a.id}/next") }
                    else Text("You know all ${a.letters.size} letters. Practise now and then, and they stay.", style = MaterialTheme.typography.titleMedium)
                    if (known.size >= 4) GhostButton("Practise the ${known.size} that you know") { onOpen("abc/${a.id}/mix") }
                    Text("Tap a letter to trace it.", color = extra.muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
            a.letters.withIndex().chunked(a.row).forEach { row ->
                item(key = row[0].index) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (i, l) ->
                            val on = l.sign in known
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) c.copy(alpha = 0.22f) else extra.card).clickable(role = Role.Button) { onOpen("abc/${a.id}/$i") }
                                .semantics(true) { stateDescription = if (on) "You know it" else "New" }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Sign(l.both, if (l.small.isEmpty()) 30.sp else 24.sp)
                                Text(l.sound, color = extra.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        }
                        repeat(a.row - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------- write a letter

/** The letter as the thin line that [Abc.check] needs, and the way to draw it big in the same place. */
private class Stencil(val sign: String, tag: String) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textLocale = Locale.forLanguageTag(tag); textSize = 1000f }
    private val r = Rect().also { paint.getTextBounds(sign, 0, sign.length, it) }
    /** The size of the font, if the side of the box is 1. A wide or high letter gets smaller, and a flat one stays flat. */
    private val size = minOf(0.8f, 0.72f * 1000f / maxOf(r.width(), r.height(), 1))
    fun draw(c: android.graphics.Canvas, side: Float, color: Int) {
        paint.textSize = side * size; paint.color = color
        val k = side * size / 1000f
        c.drawText(sign, side / 2 - r.exactCenterX() * k, side / 2 - r.exactCenterY() * k, paint)
    }
    val shape: Abc.Shape by lazy {
        val n = Abc.GRID; val b = Bitmap.createBitmap(n * 4, n * 4, Bitmap.Config.ARGB_8888); draw(android.graphics.Canvas(b), n * 4f, android.graphics.Color.BLACK)
        val px = IntArray(n * n * 16); b.getPixels(px, 0, n * 4, 0, 0, n * 4, n * 4); b.recycle()
        Abc.Shape(BooleanArray(n * n) { i -> var a = 0; for (y in 0..3) for (x in 0..3) a += px[(i / n * 4 + y) * n * 4 + i % n * 4 + x] ushr 24; a > 16 * 110 })
    }
}

/** The box to write in, with the thin cross of a school notebook. [grey] = the letter shows behind your line. */
@Composable
private fun WriteBox(g: Stencil, lines: MutableList<List<Offset>>, grey: Float, ink: Color, open: Boolean, name: String, onLift: () -> Unit) {
    val lift by rememberUpdatedState(onLift); val shown by animateFloatAsState(grey, tween(300), label = "grey")
    val on = MaterialTheme.colorScheme.onSurface; val thin = extra.stroke
    val now = remember(g) { mutableStateListOf<Offset>() }
    Canvas(Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp)).background(extra.card).border(1.dp, thin, RoundedCornerShape(26.dp)).semantics { contentDescription = name }
        .pointerInput(g, open) {
            if (open) awaitEachGesture {
                val d = awaitFirstDown(); d.consume(); now.clear(); now += d.position / size.width.toFloat()
                while (true) { val e = awaitPointerEvent(); val c = e.changes.firstOrNull { it.id == d.id } ?: break; c.consume(); if (!c.pressed) break; now += c.position / size.width.toFloat() }
                if (now.size > 1) { lines += now.toList(); now.clear(); lift() } else now.clear()
            }
        }) {
        val side = size.width; val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 7.dp.toPx()))
        drawLine(thin, Offset(side / 2, 0f), Offset(side / 2, side), 1.dp.toPx(), pathEffect = dash); drawLine(thin, Offset(0f, side / 2), Offset(side, side / 2), 1.dp.toPx(), pathEffect = dash)
        if (shown > 0.01f) drawIntoCanvas { g.draw(it.nativeCanvas, side, on.copy(alpha = 0.2f * shown).toArgb()) }
        (lines + listOf(now.toList())).forEach { l ->
            if (l.size > 1) drawPath(Path().apply { moveTo(l[0].x * side, l[0].y * side); for (i in 1 until l.size) { val a = l[i - 1]; val b = l[i]; quadraticTo(a.x * side, a.y * side, (a.x + b.x) / 2 * side, (a.y + b.y) / 2 * side) }; lineTo(l.last().x * side, l.last().y * side) },
                ink, style = Stroke(side * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
private fun flat(lines: List<List<Offset>>) = lines.map { l -> FloatArray(l.size * 2) { if (it % 2 == 0) l[it / 2].x else l[it / 2].y } }

// ---------------------------------------------------------------------- a lesson

/** [what] = "next" (new letters), "mix" (letters that you know) or the number of one letter. */
@Composable
fun AbcLessonScreen(id: String, what: String, onBack: () -> Unit) {
    val a = Abc.set(id) ?: return GrowPage("Learn an alphabet", onBack) { pad -> Text("This alphabet is gone.", Modifier.padding(pad).padding(20.dp)) }
    GrowPage(a.name, onBack) { pad ->
        val ctx = LocalContext.current
        fun dice() = if (Practice.on) Random(1) else Random
        fun deal(): List<Abc.Step> = when (what) { "next" -> Abc.lesson(a, Abc.next(a, Abc.known(a.id)), dice()); "mix" -> Abc.mix(a, Abc.known(a.id), dice()); else -> a.letters.getOrNull(what.toIntOrNull() ?: -1)?.let(Abc::one).orEmpty() }
        var steps by remember { mutableStateOf(deal()) }
        var at by remember { mutableIntStateOf(0) }
        var marks by remember { mutableStateOf(emptyMap<Int, Boolean>()) }
        val voice = remember { Voice(ctx.applicationContext) }
        DisposableEffect(Unit) { onDispose { voice.close() } }
        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { voice.hush() }
        if (steps.isEmpty()) { Text("You know all letters of this alphabet.", Modifier.padding(pad).padding(20.dp)); return@GrowPage }
        val step = steps.getOrNull(at)
        /** The first answer to a letter counts. After a mistake, the question comes back at the end, one time. */
        fun mark(right: Boolean) {
            val s = step ?: return; if (at in marks) return
            marks = marks + (at to right); if (right) Haptics.tick(ctx)
            if (s.what == Do.READ || s.what == Do.PICK) { if (right && s.what == Do.READ || !right) Abc.answer(a.id, s.letter.sign, right); if (!right && steps.count { it.what == s.what && it.letter === s.letter } == 1) steps = steps + Abc.Step(s.what, s.letter, s.options) }
        }
        fun next() { at++; if (at == steps.size && what.toIntOrNull() == null) Progress.award(Abc.XP) }
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RoundMarks(steps.indices.map { marks[it] }, at)
            if (step == null) { AbcOver(a, steps, what, { steps = deal(); at = 0; marks = emptyMap() }, onBack); return@Column }
            if (voice.problem.isNotEmpty()) Text(voice.problem, Modifier.padding(top = 10.dp), extra.muted, MaterialTheme.typography.bodySmall)
            androidx.compose.runtime.key(at) {
                if (step.what == Do.TRACE || step.what == Do.WRITE) Draw(a, step, voice, ::mark) { next() } else Choose(a, step, voice, ::mark) { next() }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Draw(a: Abc.Set, step: Abc.Step, voice: Voice, mark: (Boolean) -> Unit, next: () -> Unit) {
    val l = step.letter; val forms = if (step.what == Do.TRACE) l.forms else listOf(l.sign)
    var form by remember { mutableIntStateOf(0) }
    val g = remember(form) { Stencil(forms[form], a.tag) }
    val lines = remember(form) { mutableStateListOf<List<Offset>>() }
    // From memory: first without the grey letter. After a mistake, you trace it.
    var grey by remember(form) { mutableStateOf(step.what == Do.TRACE) }
    var good by remember(form) { mutableStateOf(false) }
    var hint by remember(form) { mutableStateOf("") }
    LaunchedEffect(Unit) { if (step.what == Do.TRACE) { delay(350); voice.say(l.voice, a.tag) } }
    // To read what you wrote from memory, the app compares it with each letter of the alphabet.
    val all by produceState<Map<String, Abc.Shape>?>(null) { if (step.what == Do.WRITE) value = withContext(Dispatchers.Default) { a.letters.associate { it.sign to Stencil(it.sign, a.tag).shape } } }
    fun good() { good = true; hint = ""; if (form == forms.lastIndex) mark(true) }
    fun traced() { val r = Abc.check(g.shape, flat(lines)); if (Abc.traced(r)) good() else if (r.cover >= 0.9f) hint = "Stay on the grey letter. Tap Clear and try again." }
    fun written() {
        val like = Abc.read(l.sign, all ?: return, flat(lines)) ?: return good()
        mark(false); grey = true; lines.clear()
        hint = (a.letter(like)?.let { "That looks more like ${it.sign}, ${it.sound}." } ?: "Not quite.") + " Trace the grey letter."
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
        Text(l.sound, style = MaterialTheme.typography.displaySmall)
        Text(when { good -> if (form == forms.lastIndex) "Good." else "Good. Now the small letter."; hint.isNotEmpty() -> hint; step.what == Do.WRITE -> "Write it from memory. The place and the size are free."; else -> l.hint }, Modifier.heightIn(min = 44.dp), if (good) tone.Mint else if (hint.isNotEmpty()) tone.Gold else extra.muted, MaterialTheme.typography.bodyLarge)
    }
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true).align(Alignment.TopCenter)) {
            WriteBox(g, lines, if (grey || good) 1f else 0f, if (good) tone.Mint else MaterialTheme.colorScheme.primary, !good, "Write ${l.sound} here") { if (grey) traced() }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton("Hear it", Modifier.weight(1f)) { voice.say(l.voice, a.tag) }
        GhostButton("Clear", Modifier.weight(1f)) { if (!good) { lines.clear(); hint = "" } }
    }
    Spacer(Modifier.height(10.dp))
    when {
        good -> BigButton(if (form == forms.lastIndex) "Next" else "The small letter") { if (form == forms.lastIndex) next() else form++ }
        grey -> GhostButton("Skip") { next() }
        else -> BigButton("Check", enabled = lines.isNotEmpty() && all != null) { written() }
    }
    Spacer(Modifier.navigationBarsPadding().height(16.dp))
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Choose(a: Abc.Set, step: Abc.Step, voice: Voice, mark: (Boolean) -> Unit, next: () -> Unit) {
    val l = step.letter; val read = step.what == Do.READ
    var pick by remember { mutableStateOf<Abc.Letter?>(null) }
    val right = pick === l
    LaunchedEffect(pick) { if (pick != null) { voice.say(l.voice, a.tag); if (right) { delay(1000); next() } } }
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (read) Sign(l.both, if (l.small.isEmpty()) 150.sp else 110.sp) else Text(l.sound, style = MaterialTheme.typography.displayLarge)
    }
    Column(Modifier.fillMaxWidth().heightIn(min = 76.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
        Text(if (pick == null) (if (!read) "Which letter is this?" else if (a.names) "What is the name of this letter?" else "Which sound does it make?") else if (right) "Right" else if (read) "It is ${l.sound}" else "It is this one", color = if (pick == null) MaterialTheme.colorScheme.onSurface else if (right) tone.Mint else tone.Gold, style = MaterialTheme.typography.titleLarge)
        if (pick != null) Text(l.hint, color = extra.muted, style = MaterialTheme.typography.bodyMedium)
    }
    step.options.chunked(2).forEach { row ->
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { o ->
                val c = when { pick == null -> null; o === l -> tone.Mint; o === pick -> tone.Rose; else -> null }
                Box(Modifier.weight(1f).heightIn(min = if (read) 64.dp else 84.dp).clip(RoundedCornerShape(18.dp)).background(c?.copy(alpha = 0.2f) ?: extra.card).border(1.5.dp, c ?: extra.stroke, RoundedCornerShape(18.dp))
                    .clickable(enabled = pick == null, role = Role.Button) { pick = o; mark(o === l) }, contentAlignment = Alignment.Center) {
                    if (read) Text(o.sound, style = MaterialTheme.typography.titleLarge) else Sign(o.both, if (o.small.isEmpty()) 44.sp else 34.sp)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Box(Modifier.fillMaxWidth().heightIn(min = 54.dp)) { if (pick != null && !right) BigButton("Next") { next() } }
    Spacer(Modifier.navigationBarsPadding().height(16.dp))
}

@Composable
private fun AbcOver(a: Abc.Set, steps: List<Abc.Step>, what: String, onMore: () -> Unit, onBack: () -> Unit) {
    val known = watch { Abc.known(a.id) }; val met = steps.map { it.letter }.distinct(); val c = inkOf(a.id)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val now = met.count { it.sign in known }
        Text(when { what.toIntOrNull() != null -> "You wrote ${met[0].sound}"; what == "next" -> if (now == 1) "You know 1 new letter" else "You know $now new letters"; else -> "$now of ${met.size} right" }, style = MaterialTheme.typography.displaySmall)
        Text("${known.size} of ${a.letters.size} letters of ${a.name}." + if (what.toIntOrNull() == null) " You get ${Abc.XP} points." else "", color = extra.muted, style = MaterialTheme.typography.bodyMedium)
        met.chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { l -> Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (l.sign in known) c.copy(alpha = 0.22f) else extra.card).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) { Sign(l.both, if (l.small.isEmpty()) 30.sp else 22.sp); Text(l.sound, color = extra.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1) } }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        val more = what == "mix" || what == "next" && Abc.next(a, known).isNotEmpty()
        if (more) BigButton(if (what == "mix") "10 more" else "Learn the next ${Abc.next(a, known).size}") { onMore() }
        if (more) GhostButton("All letters") { onBack() } else BigButton("All letters") { onBack() }
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}
