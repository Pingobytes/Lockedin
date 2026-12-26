package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.GuessTime
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlin.math.ceil

/** A stopwatch. [turn] is the part of a minute that the hand shows. */
@Composable
private fun Stopwatch(turn: Float, label: String) {
    val ink = MaterialTheme.colorScheme.onSurface
    val face = extra.card
    val hand = tone.Flame
    val arc = tone.Sky
    val gold = tone.Gold
    Canvas(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = label }) {
        val r = size.height * 0.38f
        val c = Offset(size.width / 2, size.height * 0.56f)
        val pen = Stroke(r * 0.09f, cap = StrokeCap.Round)
        drawLine(ink, Offset(c.x, c.y - r * 1.3f), Offset(c.x, c.y - r), r * 0.14f, StrokeCap.Round)
        drawLine(ink, Offset(c.x - r * 0.16f, c.y - r * 1.32f), Offset(c.x + r * 0.16f, c.y - r * 1.32f), r * 0.12f, StrokeCap.Round)
        drawLine(ink, Offset(c.x + r * 0.72f, c.y - r * 0.72f), Offset(c.x + r * 0.9f, c.y - r * 0.9f), r * 0.14f, StrokeCap.Round)
        drawCircle(face, r, c)
        drawArc(arc.copy(alpha = 0.3f), -90f, 360f * turn, true, Offset(c.x - r * 0.82f, c.y - r * 0.82f), Size(r * 1.64f, r * 1.64f))
        drawCircle(ink, r, c, style = pen)
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val d = Offset(kotlin.math.sin(a).toFloat(), -kotlin.math.cos(a).toFloat())
            drawLine(ink, c + d * (r * 0.72f), c + d * (r * 0.82f), r * 0.04f, StrokeCap.Round)
        }
        val a = Math.toRadians(turn * 360.0)
        drawLine(hand, c, c + Offset(kotlin.math.sin(a).toFloat(), -kotlin.math.cos(a).toFloat()) * (r * 0.68f), r * 0.08f, StrokeCap.Round)
        drawCircle(hand, r * 0.09f, c)
        // Small thought bubbles with the guess.
        drawCircle(gold, r * 0.07f, Offset(c.x - r * 1.25f, c.y - r * 0.2f))
        drawCircle(gold, r * 0.12f, Offset(c.x - r * 1.5f, c.y - r * 0.55f))
        drawCircle(gold.copy(alpha = 0.35f), r * 0.34f, Offset(c.x - r * 1.9f, c.y - r * 1.05f))
        drawArc(gold, 180f, 250f, false, Offset(c.x - r * 2.02f, c.y - r * 1.24f), Size(r * 0.24f, r * 0.22f), style = pen)
        drawLine(gold, Offset(c.x - r * 1.9f, c.y - r * 1.02f), Offset(c.x - r * 1.9f, c.y - r * 0.96f), r * 0.09f, StrokeCap.Round)
        drawCircle(gold, r * 0.045f, Offset(c.x - r * 1.9f, c.y - r * 0.83f))
    }
}

/** Guess and real time as two bars on one scale. */
@Composable
private fun Bars(d: GuessTime.Done) {
    val top = maxOf(d.guess.toFloat(), d.minutes)
    val real = Time.clock(d.real.toInt())
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("You guessed ${d.guess} min", style = MaterialTheme.typography.labelLarge)
        Strip(d.guess / top, tone.Sky)
        Text("It took $real", style = MaterialTheme.typography.labelLarge)
        Strip(d.minutes / top, tone.Flame)
    }
}

@Composable
private fun Strip(part: Float, colour: Color) {
    val track = extra.stroke
    Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(track, size = size, cornerRadius = round)
        drawRoundRect(colour, size = Size(maxOf(size.width * part.coerceIn(0f, 1f), size.height), size.height), cornerRadius = round)
    }
}

/** Guess across, real time up. A dot above the line took longer than the guess. */
@Composable
private fun Chart(done: List<GuessTime.Done>) {
    val max = (ceil(done.maxOf { maxOf(it.guess.toFloat(), it.minutes) } / 10f) * 10).toInt().coerceAtLeast(10)
    val axis = extra.muted
    val grid = extra.stroke
    val over = tone.Flame
    val under = tone.Mint
    Column(Modifier.fillMaxWidth()) {
        Text("Real time, up to $max min", style = MaterialTheme.typography.labelMedium, color = extra.muted)
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.3f).semantics { contentDescription = "Chart of ${done.size} tasks: guess across, real time up" }) {
            val pad = 6.dp.toPx()
            val w = size.width - pad * 2
            val h = size.height - pad * 2
            fun at(x: Float, y: Float) = Offset(pad + w * x / max, pad + h * (1 - y / max))
            for (i in 1..4) {
                drawLine(grid, at(0f, max * i / 4f), at(max.toFloat(), max * i / 4f), 1.dp.toPx())
                drawLine(grid, at(max * i / 4f, 0f), at(max * i / 4f, max.toFloat()), 1.dp.toPx())
            }
            drawLine(axis, at(0f, 0f), at(max.toFloat(), 0f), 2.dp.toPx(), StrokeCap.Round)
            drawLine(axis, at(0f, 0f), at(0f, max.toFloat()), 2.dp.toPx(), StrokeCap.Round)
            drawLine(axis, at(0f, 0f), at(max.toFloat(), max.toFloat()), 2.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 8.dp.toPx())))
            done.forEach { drawCircle(if (it.minutes > it.guess) over else under, 5.dp.toPx(), at(it.guess.toFloat(), it.minutes)) }
        }
        Text("Guess, up to $max min", Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, color = extra.muted, textAlign = TextAlign.End)
        SupportingText("Dashed line: a right guess. Dot above it: it took longer.")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GuessTimeScreen(onBack: () -> Unit) {
    val state = watch { GuessTime.state() }
    val now = rememberLive { Time.now() }
    var name by rememberSaveable { mutableStateOf("") }
    var guess by rememberSaveable { mutableStateOf("") }
    var last by rememberSaveable { mutableStateOf(0L) }
    var drop by rememberSaveable { mutableStateOf(0L) }
    val running = state.running
    val factor = GuessTime.factor(state.done)

    LifePage("Guess the time", onBack) {
        if (running != null) {
            val sec = running.seconds(now)
            Text(running.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Stopwatch((sec % 60) / 60f, "A stopwatch that runs")
            Text(Time.clock(sec.toInt()), style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
            Text("Your guess: ${running.guess} min. The clock runs also when you close this page.", color = extra.muted, textAlign = TextAlign.Center)
            BigButton("Done") { GuessTime.finish(); last = GuessTime.state().done.lastOrNull()?.id ?: 0L }
            TextAction("Stop without saving") { GuessTime.cancel() }
        } else {
            val result = state.done.firstOrNull { it.id == last }
            if (result != null) FullCard {
                Text(result.name, style = MaterialTheme.typography.titleLarge)
                VerticalGap(10.dp)
                Bars(result)
            }
            if (state.done.isEmpty()) {
                Stopwatch(0.3f, "A stopwatch and a question mark")
                Text("How long does it really take?", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text("Guess first, then time it. After ${GuessTime.NEED} tasks you see your factor.", color = extra.muted, textAlign = TextAlign.Center)
            }
            OutlinedTextField(name, { name = it.replace("\n", "").take(GuessTime.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Task") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            MediumTitle("Your guess in minutes")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 25, 40, 60).forEach { m -> SelectChip("$m min", guess == "$m", Modifier.heightIn(min = 48.dp)) { guess = "$m" } }
            }
            NumberField(guess, "Or your own number") { guess = it }
            val minutes = guess.toIntOrNull()?.takeIf { it in 1..GuessTime.MAX_GUESS }
            if (factor != null && minutes != null) Text("Plan ${GuessTime.plan(minutes, factor)} min for this.", color = tone.Gold, style = MaterialTheme.typography.titleMedium)
            BigButton("Start", enabled = name.isNotBlank() && minutes != null) {
                GuessTime.start(name, minutes!!); name = ""; guess = ""; last = 0L
            }
            if (state.done.isNotEmpty() && factor == null) {
                val more = GuessTime.NEED - state.done.size
                MutedText("$more more ${if (more == 1) "task" else "tasks"} to see your factor.")
            }
            if (factor != null) {
                SectionTitle("Your factor")
                Text("${GuessTime.times(factor)}×", style = MaterialTheme.typography.displayMedium, color = tone.Flame)
                Text("Your tasks take ${GuessTime.times(factor)} times your guess. You say 20 min: plan ${GuessTime.plan(20, factor)}.", textAlign = TextAlign.Center)
                Chart(state.done)
            }
            if (state.done.isNotEmpty()) SectionTitle("Your tasks")
            state.done.asReversed().forEach { d ->
                FullCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            SupportingText("Guess ${d.guess} min, took ${Time.clock(d.real.toInt())}")
                        }
                        IconButton(onClick = { drop = d.id }, Modifier.size(48.dp)) { Icon(Icons.Rounded.Delete, "Delete ${d.name}", tint = extra.muted) }
                    }
                }
            }
        }
    }
    state.done.firstOrNull { it.id == drop }?.let { d ->
        Confirm("Delete this task?", "\"${d.name}\" leaves the list and the chart.", "Delete", { drop = 0L }) { GuessTime.remove(d.id) }
    }
}
