package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.DrawIt
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay

/** The sheet is white in light and dark mode, so the pens do not change. */
private val PENS = listOf(Color(0xFF14213A), Color(0xFF1B6CAF), Color(0xFFC02B3B), Color(0xFF0B7A4F))
private val PEN_NAMES = listOf("Black", "Blue", "Red", "Green")

/** [points] are x, y, x, y from 0 to 99. */
private fun DrawScope.stroke(colour: Int, points: List<Int>) {
    if (points.size < 2) return
    fun x(i: Int) = points[i] / 99f * size.width
    fun y(i: Int) = points[i] / 99f * size.height
    val w = size.width * 0.012f
    if (points.size < 4) { drawCircle(PENS[colour], w / 2, Offset(x(0), y(1))); return }
    val path = Path().apply {
        moveTo(x(0), y(1))
        for (i in 2 until points.size - 1 step 2) lineTo(x(i), y(i + 1))
    }
    drawPath(path, PENS[colour], style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A finished drawing on its white sheet. */
@Composable
private fun DrawnSheet(art: String, label: String, modifier: Modifier) {
    val lines = remember(art) { DrawIt.decode(art) }
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(Color.White).semantics { contentDescription = label }) {
        lines.forEach { stroke(it.colour, it.points) }
    }
}

/** A sand-timer. [left] goes from 1 (full on top) to 0. */
@Composable
private fun SandTimer(left: Float, modifier: Modifier) {
    val sand = tone.Gold
    val glass = extra.muted
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val mid = h / 2
        val pad = h * 0.07f
        val outline = Path().apply {
            moveTo(w * 0.15f, pad); lineTo(w * 0.85f, pad); lineTo(w * 0.53f, mid); lineTo(w * 0.85f, h - pad)
            lineTo(w * 0.15f, h - pad); lineTo(w * 0.47f, mid); close()
        }
        val room = mid - pad
        // Sand on top: a small triangle above the neck. Sand below: a heap that grows.
        val top = room * left.coerceIn(0f, 1f)
        drawPath(Path().apply { moveTo(w / 2, mid); lineTo(w / 2 - w * 0.35f * top / room, mid - top); lineTo(w / 2 + w * 0.35f * top / room, mid - top); close() }, sand)
        val heap = room * (1 - left.coerceIn(0f, 1f))
        val half = w * 0.35f - w * 0.32f * heap / room
        drawPath(Path().apply { moveTo(w * 0.15f, h - pad); lineTo(w * 0.85f, h - pad); lineTo(w / 2 + half, h - pad - heap); lineTo(w / 2 - half, h - pad - heap); close() }, sand)
        if (left > 0f && left < 1f) drawLine(sand, Offset(w / 2, mid), Offset(w / 2, h - pad - heap), w * 0.04f)
        drawPath(outline, glass, style = Stroke(w * 0.07f, join = StrokeJoin.Round, cap = StrokeCap.Round))
    }
}

private const val DRAW_START = 0
private const val DRAW_GO = 1
private const val DRAW_CHECK = 2

/** Draw a thing from memory in 60 seconds, then tick what is in your drawing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawItScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(DRAW_START) }
    var topic by rememberSaveable { mutableStateOf("") }
    var list by rememberSaveable { mutableStateOf("") }
    var art by rememberSaveable { mutableStateOf("") }
    var pen by rememberSaveable { mutableStateOf(0) }
    var left by rememberSaveable { mutableStateOf(DrawIt.SECONDS * 1000L) }
    var ticked by rememberSaveable { mutableStateOf(intArrayOf()) }
    var error by rememberSaveable { mutableStateOf("") }
    var stop by rememberSaveable { mutableStateOf(false) }
    var open by rememberSaveable { mutableStateOf(0L) }
    var ask by rememberSaveable { mutableStateOf(false) }
    var live by remember { mutableStateOf(emptyList<Int>()) }
    val saved = watch { DrawIt.all(App.settings.drawIts) }
    val words = remember(list) { DrawIt.words(list) }

    fun start() {
        if (topic.isBlank()) { error = "Type a topic, or tap a ready one."; return }
        art = ""; live = emptyList(); pen = 0; left = DrawIt.SECONDS * 1000L; ticked = intArrayOf(); error = ""
        mode = DRAW_GO
    }

    fun finish() {
        // Keeps the stroke that your finger still draws when the time ends.
        art = DrawIt.add(art, pen, live)
        live = emptyList()
        mode = DRAW_CHECK
    }

    BackHandler(mode != DRAW_START) { stop = true }
    fun back() {
        if (mode == DRAW_START) onBack() else stop = true
    }

    // The sand runs only while this page is in front of you.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(mode, owner) {
        if (mode != DRAW_GO) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = Time.elapsed()
            while (mode == DRAW_GO) {
                delay(100)
                val now = Time.elapsed()
                left = (left - (now - last)).coerceAtLeast(0)
                last = now
                if (left == 0L) { Haptics.notice(ctx); finish() }
            }
        }
    }

    key(mode) {
        when (mode) {
            DRAW_GO -> GrowPage("Draw it", ::back) { pad ->
                com.lockedin.morning.ui.ease.DrawingPage()
                Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SandTimer(left / (DrawIt.SECONDS * 1000f), Modifier.size(width = 32.dp, height = 48.dp))
                        Text("${(left + 999) / 1000} s", Modifier.padding(horizontal = 10.dp), style = MaterialTheme.typography.titleLarge,
                            color = if (left <= 10_000) tone.Rose else MaterialTheme.colorScheme.onSurface)
                        Text(topic, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val lines = remember(art) { DrawIt.decode(art) }
                        Canvas(
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.White).clipToBounds()
                                .semantics { contentDescription = "Drawing sheet. Draw with your finger." }
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown()
                                        down.consume()
                                        fun add(p: Offset) {
                                            live = live + listOf((p.x / size.width * 99).toInt().coerceIn(0, 99), (p.y / size.height * 99).toInt().coerceIn(0, 99))
                                        }
                                        live = emptyList()
                                        add(down.position)
                                        drag(down.id) { add(it.position); it.consume() }
                                        art = DrawIt.add(art, pen, live)
                                        live = emptyList()
                                    }
                                },
                        ) {
                            lines.forEach { stroke(it.colour, it.points) }
                            stroke(pen, live)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        PENS.forEachIndexed { i, c ->
                            Box(Modifier.size(48.dp).clip(CircleShape).selectable(pen == i, role = Role.RadioButton) { pen = i }
                                .semantics { contentDescription = PEN_NAMES[i] }.border(3.dp, if (pen == i) MaterialTheme.colorScheme.primary else extra.stroke, CircleShape),
                                contentAlignment = Alignment.Center) { Box(Modifier.size(30.dp).clip(CircleShape).background(c).border(1.dp, Color.White, CircleShape)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton("Undo", Modifier.weight(1f)) { art = DrawIt.undo(art) }
                        GhostButton("Clear", Modifier.weight(1f)) { art = "" }
                        BigButton("Done", Modifier.weight(1f), height = 52.dp) { finish() }
                    }
                }
            }
            DRAW_CHECK -> LifePage("Check it", ::back) {
                Text(topic, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                DrawnSheet(art, "Your drawing", Modifier.fillMaxWidth())
                if (words.isEmpty()) Text("Compare your drawing with your book. What is missing?", color = extra.muted, textAlign = TextAlign.Center)
                else {
                    Text("Tick what you drew and labelled.", color = extra.muted)
                    words.forEachIndexed { i, w ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(i in ticked, role = Role.Checkbox) { on ->
                            ticked = if (on) ticked + i else ticked.filter { it != i }.toIntArray()
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(i in ticked, null)
                            Text(w, Modifier.weight(1f).padding(start = 12.dp))
                        }
                    }
                    Text("${ticked.size} of ${words.size}", style = MaterialTheme.typography.headlineMedium, color = tone.Mint)
                }
                BigButton("Save drawing") {
                    App.settings.drawIts = DrawIt.save(App.settings.drawIts, topic, words, ticked.toList(), art)
                    toast(ctx, "Drawing saved.")
                    mode = DRAW_START
                }
            }
            else -> LifePage("Draw it", ::back) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SandTimer(0.6f, Modifier.size(width = 56.dp, height = 90.dp))
                    Canvas(Modifier.padding(start = 20.dp).size(110.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)
                        .semantics { contentDescription = "A sand-timer next to a drawing of a cell" }) {
                        // A cell, as you would sketch it: wall, nucleus, two small parts and a label line.
                        stroke(3, listOf(12, 20, 50, 12, 86, 22, 90, 60, 80, 86, 40, 90, 14, 78, 10, 45, 12, 20))
                        stroke(2, listOf(34, 42, 46, 36, 54, 46, 46, 56, 34, 52, 34, 42))
                        stroke(1, listOf(58, 62, 74, 58, 78, 70, 64, 76, 58, 62))
                        stroke(0, listOf(46, 36, 70, 26, 80, 26))
                    }
                }
                Text("Draw it from memory in ${DrawIt.SECONDS} seconds. Then check what you forgot.", color = extra.muted, textAlign = TextAlign.Center)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrawIt.READY.forEach { r ->
                        SelectChip(r.short, topic == r.topic, Modifier.heightIn(min = 48.dp)) { topic = r.topic; list = r.words.joinToString("\n"); error = "" }
                    }
                }
                OutlinedTextField(topic, { topic = it.take(DrawIt.MAX_TOPIC); error = "" }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Topic") })
                OutlinedTextField(list, { list = it.take(DrawIt.MAX_WORDS * (DrawIt.MAX_WORD + 1)) }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 8,
                    label = { Text("Words to draw, one on each line") })
                Text("The word list is hidden while you draw. You can leave it empty.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                if (error.isNotEmpty()) Text(error, color = tone.Rose)
                BigButton("Start drawing") { start() }
                if (saved.isNotEmpty()) {
                    SectionTitle("My drawings")
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        saved.asReversed().forEach { d ->
                            Column(Modifier.width(96.dp).clickable { open = d.id; ask = false }, horizontalAlignment = Alignment.CenterHorizontally) {
                                DrawnSheet(d.art, "Drawing of ${d.topic}", Modifier.width(96.dp))
                                Text(d.score?.let { "$it %" } ?: d.topic, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Text("The app keeps your last ${DrawIt.MAX_SAVED} drawings.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
        }
    }

    if (stop && mode != DRAW_START) AlertDialog(
        onDismissRequest = { stop = false },
        title = { Text("Throw away this drawing?") },
        confirmButton = { TextButton(onClick = { stop = false; mode = DRAW_START }) { Text("Throw away") } },
        dismissButton = { TextButton(onClick = { stop = false }) { Text("Keep it") } },
    )

    // "Delete" asks first: the second tap deletes.
    fun drop(drawing: Long) {
        if (!ask) { ask = true; return }
        App.settings.drawIts = DrawIt.delete(App.settings.drawIts, drawing)
        open = 0L
    }
    fun close() {
        if (ask) ask = false else open = 0L
    }
    val big = saved.firstOrNull { it.id == open }
    if (big != null) AlertDialog(
        onDismissRequest = { open = 0L },
        title = { Text(if (ask) "Delete this drawing?" else big.topic) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DrawnSheet(big.art, "Drawing of ${big.topic}", Modifier.fillMaxWidth())
                if (big.words.isNotEmpty()) {
                    val missed = big.words.filterIndexed { i, _ -> i !in big.ticked }
                    Text("${big.ticked.size} of ${big.words.size}" + if (missed.isEmpty()) ". Nothing missing." else ". Missing: ${missed.joinToString(", ")}",
                        maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        confirmButton = { TextButton(onClick = { drop(big.id) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { close() }) { Text(if (ask) "Keep it" else "Close") } },
    )
}
