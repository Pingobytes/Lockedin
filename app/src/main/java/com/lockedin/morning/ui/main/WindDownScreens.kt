package com.lockedin.morning.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.guard.Noise
import com.lockedin.morning.guard.SleepSoundService
import com.lockedin.morning.learn.WindDown
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlin.math.sin

/** The night keeps its own dark blue in both themes. */
private val NIGHT = Color(0xFF1C2350)
private val MOON = Color(0xFFFFE3A3)

private fun DrawScope.nightSky() {
    drawRoundRect(NIGHT, cornerRadius = CornerRadius(20.dp.toPx()))
    listOf(0.08f to 0.22f, 0.2f to 0.5f, 0.34f to 0.16f, 0.52f to 0.3f, 0.66f to 0.12f, 0.9f to 0.46f, 0.94f to 0.18f)
        .forEachIndexed { i, (x, y) -> drawCircle(Color.White.copy(alpha = if (i % 2 == 0) 0.9f else 0.55f), (if (i % 3 == 0) 2.2f else 1.5f).dp.toPx(), Offset(size.width * x, size.height * y)) }
}

private fun DrawScope.moon(at: Offset, r: Float) {
    drawCircle(MOON.copy(alpha = 0.18f), r * 1.5f, at)
    drawCircle(MOON, r, at)
    drawCircle(NIGHT, r * 0.85f, at + Offset(r * 0.5f, -r * 0.3f))
}

/** A moon over hills, with one lit window. */
@Composable
private fun NightArt() = Canvas(Modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = "A moon over a quiet house" }) {
    nightSky()
    val w = size.width
    val h = size.height
    moon(Offset(w * 0.78f, h * 0.34f), h * 0.18f)
    drawPath(Path().apply { moveTo(0f, h * 0.82f); quadraticTo(w * 0.3f, h * 0.5f, w * 0.65f, h * 0.8f); quadraticTo(w * 0.85f, h * 0.68f, w, h * 0.74f); lineTo(w, h); lineTo(0f, h); close() }, Color(0xFF2E3870))
    val x = w * 0.26f
    val y = h * 0.54f
    val s = h * 0.24f
    drawRect(Color(0xFF0F1433), Offset(x, y), Size(s * 1.3f, s))
    drawPath(Path().apply { moveTo(x - s * 0.15f, y); lineTo(x + s * 0.65f, y - s * 0.6f); lineTo(x + s * 1.45f, y); close() }, Color(0xFF0F1433))
    drawRoundRect(MOON, Offset(x + s * 0.5f, y + s * 0.28f), Size(s * 0.34f, s * 0.34f), CornerRadius(2.dp.toPx()))
}

@Composable
fun WindDownScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Wind down", onBack) {
    val playing by SleepSoundService.now.collectAsState()
    val good = watch { WindDown.good() }
    val steps = watch { WindDown.steps() }
    val tonight = good[WindDown.tonight().toString()] != null
    NightArt()
    Group {
        LineRow(Icons.Rounded.NightsStay, "Sleep sounds", if (playing != null) "Playing now" else "Rain or waves that fade out", tint = tone.Iris, onClick = { onOpen("sleepsound") }, end = { More() })
        GroupLine()
        LineRow(Icons.Rounded.Inventory2, "Empty your head", "Put worries in a box until morning", tint = tone.Sky, onClick = { onOpen("head") }, end = { More() })
        GroupLine()
        LineRow(Icons.Rounded.Star, "Three good things", if (tonight) "Done for tonight" else "Three short lines about today", tint = tone.Gold, onClick = { onOpen("good") }, end = { More() })
        GroupLine()
        LineRow(Icons.Rounded.Checklist, "Evening routine", if (steps.isEmpty()) "Your own steps, one at a time" else "${steps.size} ${if (steps.size == 1) "step" else "steps"}", tint = tone.Mint, onClick = { onOpen("routine") }, end = { More() })
    }
    Text("None of this locks your phone.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}

/** A moon over water. The waves get flat as the sound fades. */
@Composable
private fun SoundArt(level: Float) = Canvas(Modifier.fillMaxWidth().height(160.dp).semantics { contentDescription = "A moon over water, volume ${(level * 100).toInt()} percent" }) {
    nightSky()
    val w = size.width
    val h = size.height
    moon(Offset(w * 0.5f, h * 0.34f), h * 0.19f)
    for (row in 0..2) {
        val y = h * (0.66f + row * 0.11f)
        val amp = h * 0.05f * level
        val path = Path().apply {
            moveTo(w * 0.08f, y)
            for (i in 1..60) { val x = i / 60f; lineTo(w * (0.08f + 0.84f * x), y + amp * sin(x * 18f + row * 2f)) }
        }
        drawPath(path, Color(0xFF8FB8FF).copy(alpha = 0.9f - row * 0.25f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepSoundScreen(onBack: () -> Unit) = LifePage("Sleep sounds", onBack) {
    val ctx = LocalContext.current
    val playing by SleepSoundService.now.collectAsState()
    val kind = watch { App.settings.sleepSound }.ifEmpty { Noise.RAIN }
    val minutes = watch { App.settings.sleepMin }
    rememberNow(1000)
    val left = playing?.let { (it.end - SystemClock.elapsedRealtime()).coerceAtLeast(0) } ?: 0L
    fun start(k: String, m: Int) {
        if (!SleepSoundService.start(ctx, k, m)) Toast.makeText(ctx, "The sound could not start.", Toast.LENGTH_SHORT).show()
    }
    // The notification has the Stop button, so ask for it before the first sound. The sound starts with any answer.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start(kind, minutes) }

    SoundArt(playing?.let { WindDown.volume(left, it.total) } ?: 1f)
    Text(if (playing == null) "Stops after $minutes minutes" else "%d:%02d left".format(left / 60_000, left / 1000 % 60),
        style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    if (playing != null) BigButton("Stop") { SleepSoundService.stop(ctx) }
    else BigButton("Play") {
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ask.launch(Manifest.permission.POST_NOTIFICATIONS) else start(kind, minutes)
    }
    SectionTitle("Sound")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Noise.ALL.forEach { (k, e, name) -> SelectChip("$e $name", kind == k) { App.settings.sleepSound = k; if (playing != null) start(k, minutes) } }
    }
    SectionTitle("Timer")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WindDown.LENGTHS.forEach { m -> SelectChip("$m min", minutes == m) { App.settings.sleepMin = m; if (playing != null) start(kind, m) } }
    }
    Text("It plays with the screen off and gets quiet at the end. Your alarms are not changed.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
}

/** A box. [open] = 1 with the lid up and the paper slips above it, 0 when it is closed. */
@Composable
private fun BoxArt(open: Float, slips: Int, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val body = tone.Sky
    val paper = extra.card
    val line = extra.muted
    Canvas(modifier.semantics { contentDescription = if (open < 0.5f) "A closed box" else "An open box" }) {
        val u = minOf(size.width / 160f, size.height / 130f)
        val x0 = (size.width - 160 * u) / 2
        fun at(x: Float, y: Float) = Offset(x0 + x * u, y * u)
        val stroke = Stroke(4f * u, cap = StrokeCap.Round)
        // The slips sink into the box as the lid comes down.
        for (i in 0 until slips.coerceAtMost(3)) {
            val top = at(48f + i * 22f, 30f + (i % 2) * 8f + (1f - open) * 50f)
            rotate((i - 1) * 10f, top + Offset(10f * u, 14f * u)) {
                drawRoundRect(paper, top, Size(22f * u, 30f * u), CornerRadius(3f * u))
                drawRoundRect(line, top, Size(22f * u, 30f * u), CornerRadius(3f * u), style = Stroke(1.5f * u))
                for (l in 0..2) drawLine(line, top + Offset(5f * u, (8f + l * 7f) * u), top + Offset(17f * u, (8f + l * 7f) * u), 1.5f * u)
            }
        }
        // The front covers the slips.
        drawRoundRect(body, at(36f, 66f), Size(88f * u, 58f * u), CornerRadius(8f * u))
        drawRoundRect(ink, at(36f, 66f), Size(88f * u, 58f * u), CornerRadius(8f * u), style = stroke)
        rotate(-70f * open, at(30f, 66f)) {
            drawRoundRect(body, at(30f, 52f), Size(100f * u, 15f * u), CornerRadius(6f * u))
            drawRoundRect(ink, at(30f, 52f), Size(100f * u, 15f * u), CornerRadius(6f * u), style = stroke)
        }
        drawLine(ink, at(70f, 92f), at(90f, 92f), 4f * u, StrokeCap.Round)
    }
}

@Composable
fun HeadScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Empty your head", onBack) {
    var draft by rememberSaveable { mutableStateOf("") }
    var put by rememberSaveable { mutableStateOf(0) }
    val closed = put > 0 && draft.isEmpty()
    val open by animateFloatAsState(if (closed) 0f else 1f, tween(900), label = "lid")
    val n = WindDown.lines(draft).size

    BoxArt(open, if (closed) put else n, Modifier.fillMaxWidth().height(150.dp))
    Text(if (closed) "The box is closed" else "What is on your mind?", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    Text(if (closed) "$put ${if (put == 1) "thing waits" else "things wait"} in your parking lot. Look in the morning."
        else "Worries or things for tomorrow. One on each line.", style = MaterialTheme.typography.bodyMedium, color = extra.muted, textAlign = TextAlign.Center)
    OutlinedTextField(draft, { draft = it.take(2000) }, Modifier.fillMaxWidth(), minLines = 3,
        label = { Text("One on each line") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    BigButton("Close the box", enabled = n > 0) { put = WindDown.park(draft); draft = "" }
    TextButton(onClick = { onOpen("parking") }) { Text("Open the parking lot") }
}
