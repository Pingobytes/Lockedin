package com.lockedin.morning.ui.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.ui.theme.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lockedin.morning.learn.Ritual
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** A round box that draws its tick. */
@Composable
private fun Tick(done: Boolean) {
    val t by animateFloatAsState(if (done) 1f else 0f, tween(350), label = "tick")
    val ring = extra.muted
    val green = tone.Mint
    val paper = MaterialTheme.colorScheme.background
    Canvas(Modifier.size(28.dp)) {
        val w = size.width
        drawCircle(ring, w / 2 - 1.5.dp.toPx(), style = Stroke(2.dp.toPx()))
        if (t > 0f) {
            drawCircle(green, w / 2 * t)
            val path = Path().apply {
                moveTo(w * 0.26f, w * 0.52f)
                val a = (t * 2f).coerceAtMost(1f)
                lineTo(w * (0.26f + 0.17f * a), w * (0.52f + 0.17f * a))
                val b = (t * 2f - 1f).coerceAtLeast(0f)
                if (b > 0f) lineTo(w * (0.43f + 0.31f * b), w * (0.69f - 0.35f * b))
            }
            drawPath(path, paper, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** The list before a session that you start yourself. You can always skip it. Back closes it without a start. */
@Composable
fun RitualSheet(items: List<String>, onStart: () -> Unit, onClose: () -> Unit) =
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        var done by rememberSaveable { mutableStateOf(listOf<String>()) }
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing).padding(20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text("Before you start", style = MaterialTheme.typography.headlineLarge)
                Text("${items.count { it in done }} of ${items.size} done. Tap each one.", color = extra.muted, modifier = Modifier.padding(bottom = 16.dp))
                Group {
                    items.forEachIndexed { i, item ->
                        if (i > 0) GroupLine()
                        LineRow(null, item, lead = { Tick(item in done) }, onClick = { done = if (item in done) done - item else done + item })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            BigButton("Start studying", onClick = onStart)
            GhostButton("Skip", Modifier.padding(top = 10.dp), onClick = onStart)
        }
    }

/** The row on the study timer page. */
@Composable
fun RitualRow(onOpen: () -> Unit) {
    val r = watch { Ritual.state() }
    Group {
        LineRow(Icons.Rounded.Checklist, "Start ritual", if (r.shows) "On. ${if (r.items.size == 1) "1 step" else "${r.items.size} steps"} before you study" else "Off. A short list before you study",
            tint = tone.Mint, onClick = onOpen, end = { More() })
    }
}

@Composable
fun RitualScreen(onBack: () -> Unit, onStudy: () -> Unit) = GrowPage("Start ritual", onBack) { pad ->
    val r = watch { Ritual.state() }
    var text by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Desk(Modifier.fillMaxWidth().height(110.dp))
            SwitchRow("Show it before I study", r.on, "Only when you start a session on the study timer page.") { Ritual.save(r.copy(on = it)) }
            Spacer(Modifier.height(10.dp))
            Group {
                r.items.forEachIndexed { i, item ->
                    if (i > 0) GroupLine()
                    LineRow(null, item, lead = { Tick(true) }, end = {
                        IconButton(onClick = { Ritual.save(Ritual.remove(r, item)) }) { Icon(Icons.Rounded.Close, "Remove $item", tint = extra.muted) }
                    })
                }
                if (r.items.isEmpty()) LineRow(null, "No steps", "Add one below.")
            }
            if (r.items.size < Ritual.MAX_ITEMS) {
                OutlinedTextField(text, { text = it.replace("\n", "").take(Ritual.MAX_TEXT) }, Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true,
                    label = { Text("New step") }, placeholder = { Text("Headphones on") })
                TextButton(onClick = { Ritual.save(Ritual.add(r, text)); text = "" }, enabled = text.isNotBlank()) { Text("Add step") }
                val more = Ritual.SUGGESTED.filter { it !in r.items }
                if (more.isNotEmpty()) more.forEach { m -> TextButton(onClick = { Ritual.save(Ritual.add(r, m)) }) { Text("+ $m") } }
            } else Text("${Ritual.MAX_ITEMS} steps is the most.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(10.dp))
        BigButton("Go to the study timer", onClick = onStudy)
        if (r.items.isNotEmpty()) GhostButton("Try the list", Modifier.padding(top = 8.dp)) { preview = true }
    }
    if (preview) RitualSheet(r.items, onStart = { preview = false }) { preview = false }
}

/** A desk with a glass of water, a note with one goal and a phone on its face. */
@Composable
private fun Desk(modifier: Modifier) {
    val wood = extra.stroke
    val ink = extra.muted
    val water = tone.Sky
    val note = tone.Gold
    val phone = tone.Iris
    Canvas(modifier) {
        val h = size.height
        val cx = size.width / 2
        val base = h * 0.85f
        val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun at(x: Float, y: Float) = Offset(cx + h * x, base - h * y)
        drawLine(wood, at(-1.4f, 0f), at(1.4f, 0f), 5.dp.toPx(), StrokeCap.Round)
        // The glass.
        drawRect(water.copy(alpha = 0.55f), at(-0.86f, 0.32f), androidx.compose.ui.geometry.Size(h * 0.26f, h * 0.32f))
        drawPath(Path().apply { moveTo(at(-0.9f, 0.48f).x, at(-0.9f, 0.48f).y); lineTo(at(-0.86f, 0.02f).x, at(-0.86f, 0.02f).y); lineTo(at(-0.6f, 0.02f).x, at(-0.6f, 0.02f).y); lineTo(at(-0.56f, 0.48f).x, at(-0.56f, 0.48f).y) }, ink, style = line)
        // The note with one goal.
        drawRect(note, at(-0.25f, 0.66f), androidx.compose.ui.geometry.Size(h * 0.5f, h * 0.62f))
        for (i in 0..2) drawLine(NOTE_INK, at(-0.15f, 0.52f - i * 0.15f), at(if (i == 2) 0f else 0.15f, 0.52f - i * 0.15f), 3.dp.toPx(), StrokeCap.Round)
        // The phone, face down.
        drawRoundRect(phone, at(0.5f, 0.11f), androidx.compose.ui.geometry.Size(h * 0.62f, h * 0.09f), androidx.compose.ui.geometry.CornerRadius(h * 0.04f))
        drawCircle(ink, h * 0.035f, at(1.02f, 0.13f))
    }
}

/** Dark lines on the gold note, in both themes. */
private val NOTE_INK = androidx.compose.ui.graphics.Color(0xFF3A2E12)
