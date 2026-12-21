package com.lockedin.morning.ui.toolbox

import android.media.AudioTrack
import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.learn.CircuitPlan
import com.lockedin.morning.learn.Fit
import com.lockedin.morning.learn.Plank
import com.lockedin.morning.learn.Stretches
import com.lockedin.morning.learn.WorkoutLog
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.main.stickFigure
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

// ---- 6. Plank timer ----

@Composable
internal fun ColumnScope.PlankTool() {
    val ctx = LocalContext.current
    var stage by rememberSaveable { mutableIntStateOf(0) } // 0 waiting, 1 get ready, 2 holding
    var count by rememberSaveable { mutableIntStateOf(Plank.GET_READY) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var last by rememberSaveable { mutableIntStateOf(-1) }
    var fresh by rememberSaveable { mutableStateOf(false) }
    val best = watch { App.settings.toolPlankBest }

    LaunchedEffect(stage) {
        if (stage == 1) {
            for (i in Plank.GET_READY downTo 1) { count = i; Haptics.tick(ctx); delay(1000) }
            startedAt = SystemClock.elapsedRealtime(); now = startedAt
            Haptics.tick(ctx)
            stage = 2
        } else if (stage == 2) {
            while (true) { now = SystemClock.elapsedRealtime(); delay(100) }
        }
    }
    KeepAwake(stage > 0)
    val held = if (stage == 2) ((now - startedAt) / 1000).toInt().coerceAtLeast(0) else 0

    val digits = MaterialTheme.typography.displayLarge.copy(fontSize = fixedSp(96.dp), lineHeight = fixedSp(106.dp), fontFeatureSettings = "tnum")
    AppCard(Modifier.fillMaxWidth()) {
        Text(
            when (stage) { 1 -> "Get ready"; 2 -> "Hold it"; else -> if (last >= 0) "Last hold" else "Ready when you are" },
            Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = extra.muted)
        Text(
            when (stage) { 1 -> "$count"; 2 -> Fit.clock(held.toDouble()); else -> Fit.clock(maxOf(last, 0).toDouble()) },
            Modifier.fillMaxWidth().semantics { contentDescription = if (stage == 1) "Starting in $count" else "Time ${Fit.clock(held.toDouble())}" },
            style = digits, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
            color = when (stage) { 1 -> tone.Gold; 2 -> tone.Mint; else -> MaterialTheme.colorScheme.onSurface })
        if (stage == 0 && fresh) Text("New best time!", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = tone.Gold, fontWeight = FontWeight.Bold)
    }
    when (stage) {
        0 -> BigButton("Start", color = tone.Mint) { fresh = false; count = Plank.GET_READY; stage = 1 }
        1 -> GhostButton("Cancel") { stage = 0 }
        else -> BigButton("Stop", color = tone.Rose) {
            val secs = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()
            last = secs
            if (Plank.isBest(secs, best)) { App.settings.toolPlankBest = secs; fresh = true }
            Haptics.tick(ctx)
            stage = 0
        }
    }
    AppCard(Modifier.fillMaxWidth()) {
        FitLine("Best time", if (best > 0) Fit.clock(best.toDouble()) else "None yet", tone.Gold, big = true)
    }
    if (best > 0 && stage == 0) GhostButton("Clear my best time") { App.settings.toolPlankBest = 0; fresh = false }
    Text("Tap Start. A 3, 2, 1 countdown gives you time to get in position. The screen stays on. Your best time stays on your phone. Stop if something hurts.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)
    FitGuide()
}

// ---- 7. Workout log ----

@Composable
internal fun ColumnScope.WorkoutTool() {
    val today = remember { LocalDate.now().toEpochDay() }
    val all = watch { WorkoutLog.read(App.settings.toolWorkout) }
    var name by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableIntStateOf(3) }
    var reps by rememberSaveable { mutableIntStateOf(10) }
    var weight by rememberSaveable { mutableStateOf("") }
    fun save(l: List<WorkoutLog.Entry>) { App.settings.toolWorkout = WorkoutLog.write(l) }
    val w = if (weight.isBlank()) 0.0 else typedNumber(weight)
    val entry = if (w != null) WorkoutLog.make(today, name, sets, reps, w) else null

    OutlinedTextField(name, { name = it.replace("\n", "").take(WorkoutLog.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Exercise name") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    val recent = remember(all) { all.asReversed().map { it.name }.distinct().take(6) }
    if (recent.isNotEmpty()) Chips(recent, -1) { name = recent[it] }
    Stepper("Sets", sets, 1..20) { sets = it }
    Stepper("Reps in each set", reps, 1..100) { reps = it }
    DecimalField(weight, "Weight (leave empty for body weight)") { weight = it }
    BigButton("Add to today", enabled = entry != null) {
        if (entry != null) { save(WorkoutLog.add(all, entry)); name = "" }
    }

    SectionTitle("Today")
    val todays = all.withIndex().filter { it.value.day == today }
    if (todays.isEmpty()) Text("Nothing logged today.", color = extra.muted)
    todays.forEach { (i, e) ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.lockedin.morning.ui.theme.Column(Modifier.weight(1f)) {
                    Text(e.name, style = MaterialTheme.typography.titleMedium)
                    Text("${e.sets} sets × ${e.reps} reps · " + if (e.weight > 0) com.lockedin.morning.learn.shortNumber(e.weight) else "body weight",
                        style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
                IconButton({ save(all.toMutableList().also { it.removeAt(i) }) }) { Icon(Icons.Rounded.Close, "Remove ${e.name}") }
            }
        }
    }

    SectionTitle("Last 14 days")
    val days = WorkoutLog.lastDays(all, today)
    val top = (days.maxOfOrNull { it.sets } ?: 0).coerceAtLeast(1)
    AppCard(Modifier.fillMaxWidth()) {
        days.forEachIndexed { i, d ->
            val date = LocalDate.ofEpochDay(d.day)
            val label = if (i == 0) "Today" else date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + date.dayOfMonth
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(label, Modifier.width(78.dp), style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Box(Modifier.weight(1f)) { Bar(d.sets.toFloat() / top, color = tone.Flame) }
                Text(if (d.exercises == 0) "–" else "${d.exercises} ex · ${d.sets} sets", Modifier.width(96.dp), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
            }
        }
    }
    Text("The log keeps your last ${WorkoutLog.MAX} entries. It stays on your phone.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    FitGuide()
}

// ---- 8. Circuit timer ----

@Composable
private fun StepBy(label: String, value: Int, range: IntRange, step: Int, set: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        FilledTonalIconButton({ set((value - step).coerceAtLeast(range.first)) }, enabled = value > range.first) { Icon(Icons.Rounded.Remove, "Less: $label") }
        Text("$value", Modifier.width(44.dp), textAlign = TextAlign.Center)
        FilledTonalIconButton({ set((value + step).coerceAtMost(range.last)) }, enabled = value < range.last) { Icon(Icons.Rounded.Add, "More: $label") }
    }

@Composable
internal fun ColumnScope.CircuitTool() {
    val ctx = LocalContext.current
    var work by rememberSaveable { mutableIntStateOf(40) }
    var rest by rememberSaveable { mutableIntStateOf(20) }
    var rounds by rememberSaveable { mutableIntStateOf(3) }
    var typed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var started by rememberSaveable { mutableStateOf(false) }
    var running by rememberSaveable { mutableStateOf(false) }
    var elapsed by rememberSaveable { mutableLongStateOf(0L) }
    var lastIndex by rememberSaveable { mutableIntStateOf(-1) }
    var sound by remember { mutableStateOf<AudioTrack?>(null) }

    val phases = remember(work, rest, rounds, typed) { CircuitPlan.build(work, rest, rounds, typed) }
    val pos = if (started) CircuitPlan.at(phases, elapsed) else null
    val done = started && pos == null

    fun quiet() { sound?.let { runCatching { it.release() } }; sound = null }
    fun ring() {
        quiet()
        sound = runCatching {
            val pcm = chime()
            val t = monoTrack(32_000, pcm.size * 2, AudioTrack.MODE_STATIC)
            t.write(pcm, 0, pcm.size)
            t.play()
            t
        }.getOrNull()
    }
    DisposableEffect(Unit) { onDispose { quiet() } }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var before = SystemClock.elapsedRealtime()
        while (true) {
            delay(100)
            val n = SystemClock.elapsedRealtime()
            elapsed += n - before
            before = n
        }
    }
    LaunchedEffect(pos?.index, started) {
        val i = pos?.index ?: return@LaunchedEffect
        if (started && i != lastIndex) {
            lastIndex = i
            Haptics.tick(ctx)
            if (i > 0) ring()
        }
    }
    LaunchedEffect(done) {
        if (done) { running = false; Haptics.tick(ctx); ring() }
    }
    KeepAwake(started && running)

    if (!started) {
        StepBy("Work seconds", work, 5..300, 5) { work = it }
        StepBy("Rest seconds", rest, 0..300, 5) { rest = it }
        StepBy("Rounds", rounds, 1..10, 1) { rounds = it }
        SectionTitle("Exercises")
        val shown = CircuitPlan.names(typed)
        if (typed.isEmpty()) Text("No names typed. The timer uses these 8 exercises:", color = extra.muted)
        WordChips(shown) { i -> if (typed.isEmpty()) typed = shown.toMutableList().also { it.removeAt(i) } else typed = typed.toMutableList().also { it.removeAt(i) } }
        AddField("Add an exercise", enabled = typed.size < CircuitPlan.MAX_NAMES) { typed = (if (typed.isEmpty()) emptyList() else typed) + it.trim().take(CircuitPlan.MAX_NAME) }
        if (typed.isNotEmpty()) GhostButton("Use the 8 standard exercises") { typed = emptyList() }
        val secs = CircuitPlan.totalSeconds(phases)
        AppCard(Modifier.fillMaxWidth()) {
            FitLine("Total time", Fit.clock(secs.toDouble()), tone.Flame, big = true)
            FitLine("Work phases", "${phases.count { it.kind == CircuitPlan.Kind.Work }}")
        }
        BigButton("Start", color = tone.Flame, enabled = phases.isNotEmpty()) { elapsed = 0; lastIndex = -1; started = true; running = true }
        Text("The plan starts with ${CircuitPlan.READY} seconds to get ready. A chime plays when a new part starts. The screen stays on while the timer runs.",
            style = MaterialTheme.typography.bodySmall, color = extra.muted)
    } else if (pos != null) {
        val ph = phases[pos.index]
        val left = ((pos.leftMs + 999) / 1000).toInt()
        val tint = when (ph.kind) { CircuitPlan.Kind.Work -> tone.Flame; CircuitPlan.Kind.Rest -> tone.Mint; CircuitPlan.Kind.Ready -> tone.Gold }
        val word = when (ph.kind) { CircuitPlan.Kind.Work -> "WORK"; CircuitPlan.Kind.Rest -> "REST"; CircuitPlan.Kind.Ready -> "GET READY" }
        AppCard(Modifier.fillMaxWidth(), color = tint.copy(alpha = 0.16f)) {
            Text(word, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = tint, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = fixedSp(44.dp), lineHeight = fixedSp(50.dp)))
            Text("$left", Modifier.fillMaxWidth().semantics { contentDescription = "$left seconds left" }, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = fixedSp(110.dp), lineHeight = fixedSp(120.dp), fontFeatureSettings = "tnum"))
            if (ph.kind == CircuitPlan.Kind.Work) Text(ph.name, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
            Bar(1f - pos.leftMs / (ph.seconds * 1000f), color = tint)
        }
        Text(if (ph.next != null) "Next: ${ph.next}" else "This is the last one.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium)
        if (ph.round > 0) Text("Round ${ph.round} of $rounds · exercise ${ph.exercise + 1} of ${CircuitPlan.names(typed).size}",
            Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = extra.muted)
        BigButton(if (running) "Pause" else "Resume", color = tint) { running = !running }
        GhostButton("Stop and go back") { running = false; started = false; quiet() }
    } else {
        AppCard(Modifier.fillMaxWidth(), color = tone.Mint.copy(alpha = 0.16f)) {
            Text("Well done!", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmall, color = tone.Mint, fontWeight = FontWeight.Bold)
            Text("You finished $rounds ${if (rounds == 1) "round" else "rounds"} in ${Fit.clock(CircuitPlan.totalSeconds(phases).toDouble())}.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        BigButton("Back to the setup") { started = false; elapsed = 0; quiet() }
    }
    FitGuide()
}

// ---- 9. Stretch routine ----

@Composable
private fun StretchFigure(step: Stretches.Step, modifier: Modifier) {
    val s = Stretches.ALL[step.index]
    val a = if (step.side == 2) Stretches.mirror(s.a) else s.a
    val b = if (step.side == 2) Stretches.mirror(s.b) else s.b
    val t by rememberInfiniteTransition(label = "stretch").animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "t")
    val body = MaterialTheme.colorScheme.onSurface
    val mint = tone.Mint
    val floor = extra.stroke
    Canvas(modifier.semantics { contentDescription = "A stick figure shows: ${s.name}" }) {
        val side = minOf(size.width, size.height)
        drawOval(floor, Offset(size.width / 2 - side * 0.3f, (size.height - side) / 2 + side * 0.9f), Size(side * 0.6f, side * 0.07f))
        stickFigure(com.lockedin.morning.learn.Moves.mix(a, b, t), body, mint)
    }
}

@Composable
internal fun ColumnScope.StretchTool() {
    val ctx = LocalContext.current
    val steps = remember { Stretches.steps() }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var left by rememberSaveable { mutableIntStateOf(Stretches.HOLD) }
    var running by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(running, at) {
        if (!running) return@LaunchedEffect
        while (left > 0) { delay(1000); left-- }
        Haptics.tick(ctx)
        if (at < steps.lastIndex) { at++; left = Stretches.HOLD } else { running = false; finished = true }
    }
    KeepAwake(running)

    if (finished) {
        AppCard(Modifier.fillMaxWidth(), color = tone.Mint.copy(alpha = 0.16f)) {
            Text("Well done!", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmall, color = tone.Mint, fontWeight = FontWeight.Bold)
            Text("You did all ${Stretches.ALL.size} stretches.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        BigButton("Start again") { at = 0; left = Stretches.HOLD; finished = false; running = true }
    } else {
        val step = steps[at]
        val s = Stretches.ALL[step.index]
        StretchFigure(step, Modifier.fillMaxWidth().height(260.dp))
        Text("Stretch ${step.index + 1} of ${Stretches.ALL.size}" + when (step.side) { 1 -> " · first side"; 2 -> " · other side"; else -> "" },
            Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = extra.muted)
        Text(s.name, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
        Text(s.how, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = extra.muted)
        if (step.side == 2) Text("Now do the same on the other side. The figure turns round.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = tone.Sky)
        Text("$left s", Modifier.fillMaxWidth().semantics { contentDescription = "$left seconds left" }, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(56.dp), lineHeight = fixedSp(62.dp), fontFeatureSettings = "tnum"), color = tone.Mint)
        Bar(1f - left / Stretches.HOLD.toFloat(), color = tone.Mint)
        BigButton(if (running) "Pause" else if (left == Stretches.HOLD && at == 0) "Start" else "Resume", color = tone.Mint) { running = !running }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Back", Modifier.weight(1f)) { if (at > 0) at--; left = Stretches.HOLD }
            GhostButton("Next", Modifier.weight(1f)) {
                if (at < steps.lastIndex) { at++; left = Stretches.HOLD } else { running = false; finished = true }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics { contentDescription = "Step ${at + 1} of ${steps.size}" },
            horizontalArrangement = Arrangement.Center) {
            steps.indices.forEach { i ->
                Box(Modifier.padding(horizontal = 2.dp).height(6.dp).weight(1f).clip(RoundedCornerShape(3.dp))
                    .background(if (i == at) tone.Mint else if (i < at) tone.Mint.copy(alpha = 0.4f) else extra.stroke))
            }
        }
    }
    Text("Each stretch lasts ${Stretches.HOLD} seconds. Most stretches have two sides. The whole routine takes about ${(Stretches.totalSeconds() + 59) / 60} minutes. Stop if something hurts.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)
    FitGuide()
}
