package com.lockedin.morning.ui.main

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.GuardService
import com.lockedin.morning.learn.Intervals
import com.lockedin.morning.learn.Moves
import com.lockedin.morning.learn.Outside
import com.lockedin.morning.learn.Sitting
import com.lockedin.morning.learn.Water
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)

@Composable
fun MoveScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Move", onBack) {
    val water = watch { Water.state() }
    val sit = watch { App.settings.sitNotify }
    MovingFigure(5, Modifier.fillMaxWidth().height(150.dp))
    Group {
        LineRow(Icons.Rounded.WaterDrop, "Water", "${water.on(Time.today())} of ${water.goal} glasses today", tint = tone.Sky, onClick = { onOpen("water") }, end = { More() })
        GroupLine()
        LineRow(Icons.Rounded.Timer, "Interval timer", "Work, rest, repeat", tint = tone.Rose, onClick = { onOpen("interval") }, end = { More() })
        GroupLine()
        LineRow(Icons.Rounded.WbSunny, "Outside time", "A timer and your week", tint = tone.Gold, onClick = { onOpen("outside") }, end = { More() })
        GroupLine()
        LineRow(Icons.AutoMirrored.Rounded.DirectionsWalk, "Sitting break", if (sit) "On" else "Off", tint = tone.Mint, onClick = { onOpen("sitting") }, end = { More() })
    }
}

// ------------------------------------------------------------------ water

/** A glass that fills. [level] is 0 to 1. */
@Composable
private fun GlassArt(level: Float, glasses: Int, goal: Int) {
    val fill by animateFloatAsState(level.coerceIn(0f, 1f), tween(700), label = "water")
    val water = tone.Sky
    val glass = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = "A glass, $glasses of $goal glasses today" }) {
        val h = size.height
        val top = h * 0.8f
        val bottom = h * 0.58f
        val x = size.width / 2
        fun shape() = Path().apply { moveTo(x - top / 2, 4f); lineTo(x + top / 2, 4f); lineTo(x + bottom / 2, h - 6f); lineTo(x - bottom / 2, h - 6f); close() }
        clipPath(shape()) {
            val y = h - 6f - (h - 22f) * fill
            if (fill > 0f) {
                drawPath(Path().apply {
                    moveTo(x - top / 2, y)
                    quadraticTo(x - top / 4, y - h * 0.05f, x, y)
                    quadraticTo(x + top / 4, y + h * 0.05f, x + top / 2, y)
                    lineTo(x + top / 2, h); lineTo(x - top / 2, h); close()
                }, water.copy(alpha = 0.8f))
                listOf(-0.12f to 0.3f, 0.08f to 0.55f, -0.02f to 0.78f).forEach { (dx, f) ->
                    val by = y + (h - y) * f
                    drawCircle(Color.White.copy(alpha = 0.55f), h * 0.018f, Offset(x + h * dx, by))
                }
            }
        }
        drawPath(shape(), glass, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** One bar for each of the last 14 days. The line is your number. */
@Composable
private fun Days(days: List<Float>, goal: Float, color: Color, label: String) {
    val base = extra.stroke
    val line = extra.muted
    Canvas(Modifier.fillMaxWidth().height(90.dp).semantics { contentDescription = label }) {
        val max = maxOf(goal, days.maxOrNull() ?: 0f, 1f)
        val step = size.width / days.size
        days.forEachIndexed { i, v ->
            val w = step * 0.6f
            val x = i * step + step * 0.2f
            drawRoundRect(base, Offset(x, size.height - 4.dp.toPx()), Size(w, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
            val bar = size.height * v / max
            if (v > 0) drawRoundRect(color.copy(alpha = if (v >= goal) 1f else 0.55f), Offset(x, size.height - bar), Size(w, bar), CornerRadius(4.dp.toPx()))
        }
        if (goal > 0) {
            val y = (size.height - size.height * goal / max).coerceAtLeast(1f)
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
    }
}

/** A row with a minus and a plus around a number. */
@Composable
private fun Stepper(label: String, value: String, less: () -> Unit, more: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
    TextButton(onClick = less, Modifier.semantics { contentDescription = "Less $label" }) { Text("−", style = MaterialTheme.typography.titleLarge) }
    Text(value, style = MaterialTheme.typography.titleMedium)
    TextButton(onClick = more, Modifier.semantics { contentDescription = "More $label" }) { Text("+", style = MaterialTheme.typography.titleLarge) }
}

@Composable
fun WaterScreen(onBack: () -> Unit) = LifePage("Water", onBack) {
    rememberNow(60_000)
    val water = watch { Water.state() }
    val s = App.settings
    val on = watch { s.waterNotify }
    val from = watch { s.waterFrom }
    val until = watch { s.waterUntil }
    val today = Time.today()
    val n = water.on(today)

    GlassArt(n.toFloat() / water.goal, n, water.goal)
    Text("$n of ${water.goal} glasses today", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    BigButton("Add a glass") { Water.save(Water.add(Water.state(), Time.today(), 1)) }
    if (n > 0) TextButton(onClick = { Water.save(Water.add(Water.state(), Time.today(), -1)) }) { Text("Take one away") }
    Stepper("Glasses a day", "${water.goal}", { Water.save(Water.goal(water, water.goal - 1)) }, { Water.save(Water.goal(water, water.goal + 1)) })
    SectionTitle("Last 14 days")
    val days = Water.last(water, Time.todayDate())
    Days(days.map { it.second.toFloat() }, water.goal.toFloat(), tone.Sky, "Glasses in the last 14 days: ${days.joinToString(", ") { "${it.second}" }}")
    NoticeRow("Water notices", "At most 3 a day, never during a lock", on) { s.waterNotify = it }
    if (on) {
        Stepper("From", Time.hhmm(from), { s.waterFrom = (from - 60).coerceIn(Water.FROM_TIMES) }, { s.waterFrom = (from + 60).coerceIn(Water.FROM_TIMES) })
        Stepper("Until", Time.hhmm(until), { s.waterUntil = (until - 60).coerceIn(Water.UNTIL_TIMES) }, { s.waterUntil = (until + 60).coerceIn(Water.UNTIL_TIMES) })
    }
}

// ------------------------------------------------------------------ interval timer

/** [start] is on the [SystemClock.elapsedRealtime] clock. [paused] is when you paused, or 0. */
private data class Run(val plan: Intervals.Plan, val start: Long, val paused: Long = 0) {
    fun elapsed() = (if (paused > 0) paused else Time.elapsed()) - start
}

/** Kept while the app lives, so that a look at another page does not lose the timer. */
private var run by mutableStateOf<Run?>(null)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntervalScreen(onBack: () -> Unit) = LifePage("Interval timer", onBack) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val s = App.settings
    val plan = Intervals.clean(Intervals.Plan(watch { s.intervalWork }, watch { s.intervalRest }, watch { s.intervalRounds }))
    val r = run
    var tick by remember { mutableLongStateOf(0L) }
    val at = r?.let { tick.let { _ -> Intervals.at(it.plan, r.elapsed()) } }
    val going = r != null && r.paused == 0L && at?.kind != Intervals.Kind.Done

    val beeper = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, if (com.lockedin.morning.core.Practice.on) 0 else 90) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { beeper?.release() } }
    DisposableEffect(going) { view.keepScreenOn = going; onDispose { view.keepScreenOn = false } }
    LaunchedEffect(r) {
        if (r == null || r.paused > 0) return@LaunchedEffect
        var last = Intervals.at(r.plan, r.elapsed()).let { it.kind to it.round }
        while (true) {
            val a = Intervals.at(r.plan, r.elapsed())
            if ((a.kind to a.round) != last) {
                last = a.kind to a.round
                runCatching {
                    beeper?.startTone(when (a.kind) { Intervals.Kind.Work -> ToneGenerator.TONE_PROP_BEEP2; Intervals.Kind.Done -> ToneGenerator.TONE_PROP_ACK; else -> ToneGenerator.TONE_PROP_BEEP }, 400)
                }
                Haptics.notice(ctx); com.lockedin.morning.core.Cue.play("Timer ends")
            }
            tick = Time.elapsed()
            if (a.kind == Intervals.Kind.Done) break
            delay(100)
        }
    }

    val color = when (at?.kind) { Intervals.Kind.Work -> tone.Rose; Intervals.Kind.Rest -> tone.Mint; else -> tone.Sky }
    val word = when (at?.kind) { null -> "Ready?"; Intervals.Kind.Ready -> "Get ready"; Intervals.Kind.Work -> "Work"; Intervals.Kind.Rest -> "Rest"; Intervals.Kind.Done -> "Done" }
    val sec = if (at == null) plan.work else ((at.leftMs + 999) / 1000).toInt()
    Ring(if (at == null) 1f else at.leftMs.toFloat() / at.ofMs, Modifier.size(240.dp), color = color, stroke = 16.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(word, style = MaterialTheme.typography.titleLarge, color = color)
            Text(Time.clock(sec), style = MaterialTheme.typography.displayLarge)
            val rounds = r?.plan?.rounds ?: plan.rounds
            Text(if (at == null) "$rounds rounds" else "Round ${at.round} of $rounds", color = extra.muted)
        }
    }
    if (r == null) {
        BigButton("Start") { run = Run(plan, Time.elapsed()) }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Intervals.PRESETS.forEach { (name, p) -> SelectChip("$name × ${p.rounds}", plan == p) { s.intervalWork = p.work; s.intervalRest = p.rest; s.intervalRounds = p.rounds } }
        }
        Stepper("Work", "${plan.work} s", { s.intervalWork = Intervals.clean(plan.copy(work = plan.work - 5)).work }, { s.intervalWork = Intervals.clean(plan.copy(work = plan.work + 5)).work })
        Stepper("Rest", "${plan.rest} s", { s.intervalRest = Intervals.clean(plan.copy(rest = plan.rest - 5)).rest }, { s.intervalRest = Intervals.clean(plan.copy(rest = plan.rest + 5)).rest })
        Stepper("Rounds", "${plan.rounds}", { s.intervalRounds = Intervals.clean(plan.copy(rounds = plan.rounds - 1)).rounds }, { s.intervalRounds = Intervals.clean(plan.copy(rounds = plan.rounds + 1)).rounds })
        Note("The screen stays on while the timer runs. Beeps use your media volume.")
    } else if (at?.kind == Intervals.Kind.Done) {
        BigButton("Finish") { run = null }
    } else {
        BigButton(if (r.paused > 0) "Resume" else "Pause") {
            val now = Time.elapsed()
            run = if (r.paused > 0) r.copy(start = r.start + now - r.paused, paused = 0) else r.copy(paused = now)
        }
        GhostButton("Stop") { run = null }
        if (at?.kind == Intervals.Kind.Rest) MovingFigure((at.round - 1) % Moves.ALL.size, Modifier.fillMaxWidth().height(150.dp))
        Note("The screen stays on. If you leave the app, the time still counts, but you may not hear the beeps.")
    }
}

// ------------------------------------------------------------------ outside

/** A sun and a tree. The sun turns while the timer runs. */
@Composable
private fun OutsideArt(turn: Float, on: Boolean) {
    val sun = tone.Gold
    val leaf = tone.Mint
    val sky = tone.Sky
    val trunk = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = if (on) "A shining sun and a tree" else "A sun and a tree" }) {
        val w = size.width
        val h = size.height
        drawRoundRect(sky.copy(alpha = 0.16f), cornerRadius = CornerRadius(20.dp.toPx()))
        val c = Offset(w * 0.74f, h * 0.32f)
        drawCircle(sun, h * 0.13f, c)
        for (i in 0 until 8) {
            val a = i * 0.785f + turn
            val d = Offset(cos(a), sin(a))
            drawLine(sun, c + d * (h * 0.18f), c + d * (h * if (on) 0.26f else 0.22f), 4.dp.toPx(), StrokeCap.Round)
        }
        drawPath(Path().apply { moveTo(0f, h * 0.82f); quadraticTo(w * 0.45f, h * 0.68f, w, h * 0.84f); lineTo(w, h); lineTo(0f, h); close() }, leaf.copy(alpha = 0.55f))
        val x = w * 0.28f
        drawLine(trunk, Offset(x, h * 0.82f), Offset(x, h * 0.48f), 7.dp.toPx(), StrokeCap.Round)
        drawLine(trunk, Offset(x, h * 0.64f), Offset(x + h * 0.1f, h * 0.54f), 4.dp.toPx(), StrokeCap.Round)
        drawCircle(leaf, h * 0.18f, Offset(x, h * 0.34f))
        drawCircle(leaf, h * 0.13f, Offset(x - h * 0.15f, h * 0.45f))
        drawCircle(leaf, h * 0.13f, Offset(x + h * 0.16f, h * 0.44f))
    }
}

@Composable
fun OutsideScreen(onBack: () -> Unit) = LifePage("Outside time", onBack) {
    val state = watch { Outside.state() }
    val now = rememberNow(1000).coerceAtLeast(state.start)
    val on = state.start != 0L
    val week = Outside.week(state, Time.todayDate(), now, Time.zone())

    OutsideArt(if (on) (now / 1000 % 8) * 0.098f else 0f, on)
    Text(if (on) Time.clock((Outside.ran(state, now) / 1000).toInt()) else "${Time.hm(week.sum())} this week", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
    BigButton(if (on) "Stop" else "I'm outside") { Outside.toggle() }
    if (on) Text("${Time.hm(week.sum())} this week", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    SectionTitle("This week")
    Days(week.map { it / 60f }, 0f, tone.Gold, "Minutes outside, Monday to Sunday: ${week.joinToString(", ") { "${it / 60}" }}")
    Row(Modifier.fillMaxWidth()) { listOf("M", "T", "W", "T", "F", "S", "S").forEach { Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Note(it) } } }
    Note("You can close the app. The timer counts up to 12 hours. It does not use your location.")
}

// ------------------------------------------------------------------ sitting break

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SittingScreen(onBack: () -> Unit) = LifePage("Sitting break", onBack) {
    val ctx = LocalContext.current
    val s = App.settings
    val on = watch { s.sitNotify }
    val min = watch { s.sitMin }
    val now = rememberNow(3000)
    val running = remember(now) { GuardService.isRunning() }

    MovingFigure(0, Modifier.fillMaxWidth().height(170.dp))
    Text("A notice after a long time on the phone", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    if (!running) {
        Note("This needs the accessibility service, which is off.")
        BigButton("Turn on") { openAccessibility(ctx) }
    }
    NoticeRow("Sitting break", if (on) "After $min minutes with no break" else "Off", on) { s.sitNotify = it }
    if (on) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Sitting.MINUTES.forEach { m -> SelectChip("$m min", min == m) { s.sitMin = m } }
    }
    Note("A break is 5 minutes with the screen off or locked. It counts screen time only, not how you sit.")
    GhostButton("Break moves") { MainActivity.openRoute.value = "moves" }
}
