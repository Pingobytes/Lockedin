package com.lockedin.morning.ui.toolbox

import android.app.TimePickerDialog
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Affirm
import com.lockedin.morning.learn.Breathing
import com.lockedin.morning.learn.Caffeine
import com.lockedin.morning.learn.Grounding
import com.lockedin.morning.learn.Mood
import com.lockedin.morning.learn.Relax
import com.lockedin.morning.learn.SleepCalc
import com.lockedin.morning.learn.Tempo
import com.lockedin.morning.learn.WaterNeed
import com.lockedin.morning.learn.mmss
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.ceil

// ---------- Shared

/** A button that shows a time and opens the clock to change it. */
@Composable
private fun TimeButton(label: String, minutes: Int, set: (Int) -> Unit) {
    val ctx = LocalContext.current
    GhostButton("$label: ${Time.hhmm(minutes)}") {
        TimePickerDialog(ctx, { _, h, m -> set(h * 60 + m) }, minutes / 60 % 24, minutes % 60, android.text.format.DateFormat.is24HourFormat(ctx)).show()
    }
}

@Composable
private fun Note(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = extra.muted)

// ---------- Breathing pacer

@Composable
internal fun ColumnScope.BreatheTool() {
    val ctx = LocalContext.current
    var pick by rememberSaveable { mutableIntStateOf(0) }
    var running by rememberSaveable { mutableStateOf(false) }
    var elapsed by remember { mutableDoubleStateOf(0.0) }
    val p = Breathing.PATTERNS[pick]
    KeepAwake(running)
    LaunchedEffect(running, pick) {
        if (running) {
            val start = withFrameNanos { it }
            while (true) withFrameNanos { elapsed = (it - start) / 1e9 }
        }
    }
    val at = Breathing.at(p, elapsed)
    LaunchedEffect(at.phase, at.rounds, running) { if (running) Haptics.tick(ctx) }
    val started = running || elapsed > 0.0
    val phase = p.phases[at.phase]
    val ink = tone.Sky; val soft = tone.Sky.copy(alpha = 0.25f)

    Chips(Breathing.PATTERNS.map { it.name }, pick) { pick = it; running = false; elapsed = 0.0 }
    Box(Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f).align(Alignment.CenterHorizontally)
        .semantics { contentDescription = if (started) "${phase.word}, circle ${(at.level * 100).toInt()} percent full" else "Breathing circle, not started" },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val r = size.minDimension / 2 * (0.35f + 0.65f * (if (started) at.level.toFloat() else 0f))
            drawCircle(soft, size.minDimension / 2, center, style = Stroke(2.dp.toPx()))
            drawCircle(soft, r, center)
            drawCircle(ink, r, center, style = Stroke(4.dp.toPx()))
        }
        Text(if (started) phase.word else "Ready", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
    if (started) Text("${ceil(phase.secs - at.into).toInt().coerceAtLeast(1)} s", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Text("Rounds: ${at.rounds}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    BigButton(if (running) "Stop" else "Start") { if (running) running = false else { elapsed = 0.0; running = true } }
    Note("Breathe in a way that feels easy. If you feel dizzy, stop and breathe as you like. This is not medical advice.")
}

// ---------- 5-4-3-2-1 grounding

@Composable
internal fun ColumnScope.GroundTool() {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var ticked by rememberSaveable { mutableIntStateOf(0) }
    if (step >= Grounding.STEPS.size) {
        AppCard(Modifier.fillMaxWidth()) {
            Text("Done", style = MaterialTheme.typography.headlineMedium, color = tone.Mint)
            Text("Well done. Take one slow breath. Notice how you feel now.", style = MaterialTheme.typography.bodyLarge)
        }
        GhostButton("Start again") { step = 0; ticked = 0 }
        return
    }
    val s = Grounding.STEPS[step]
    Text("Step ${step + 1} of ${Grounding.STEPS.size}: ${s.sense}", style = MaterialTheme.typography.titleMedium, color = extra.muted)
    Text(s.hint, style = MaterialTheme.typography.bodyLarge)
    Box(Modifier.size(180.dp).align(Alignment.CenterHorizontally).clip(CircleShape).background(tone.Mint.copy(alpha = 0.22f))
        .clickable(onClickLabel = "Tick one") { ticked++; if (ticked >= s.count) { step++; ticked = 0 } }
        .semantics { contentDescription = "${s.count - ticked} left to find. Tap when you find one." },
        contentAlignment = Alignment.Center) {
        Text("${s.count - ticked}", fontSize = fixedSp(84.dp), color = tone.Mint)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        for (i in 0 until s.count) Box(Modifier.padding(4.dp).size(14.dp).clip(CircleShape).background(if (i < ticked) tone.Mint else extra.stroke))
    }
    Text("Tap the circle each time you find one.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = extra.muted, textAlign = TextAlign.Center)
}

// ---------- Muscle relax guide

@Composable
internal fun ColumnScope.RelaxTool() {
    val ctx = LocalContext.current
    var idx by rememberSaveable { mutableIntStateOf(0) }
    var left by rememberSaveable { mutableIntStateOf(Relax.STEPS[0].secs) }
    var running by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }
    KeepAwake(running)
    fun go(to: Int) { idx = to.coerceIn(0, Relax.STEPS.lastIndex); left = Relax.STEPS[idx].secs; finished = false }
    LaunchedEffect(running, idx) {
        if (!running) return@LaunchedEffect
        while (left > 0) { delay(1000); left-- }
        Haptics.tick(ctx)
        if (idx < Relax.STEPS.lastIndex) go(idx + 1) else { running = false; finished = true }
    }
    val s = Relax.STEPS[idx]
    val color = if (s.tense) tone.Flame else tone.Mint
    if (finished) {
        AppCard(Modifier.fillMaxWidth()) {
            Text("Done", style = MaterialTheme.typography.headlineMedium, color = tone.Mint)
            Text("Your whole body is now at rest. Breathe slowly for a moment.", style = MaterialTheme.typography.bodyLarge)
        }
        GhostButton("Start again") { go(0) }
        return
    }
    Text("Part ${idx / 2 + 1} of ${Relax.PARTS.size}: ${s.part}", style = MaterialTheme.typography.titleMedium, color = extra.muted)
    AppCard(Modifier.fillMaxWidth()) {
        Text(s.word, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, color = color, textAlign = TextAlign.Center)
        Text("$left", Modifier.fillMaxWidth(), fontSize = fixedSp(72.dp), color = color, textAlign = TextAlign.Center)
        Text(if (s.tense) Relax.HOW.getValue(s.part) else "Let go. Feel your ${s.part.lowercase()} get soft and heavy.",
            Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
    BigButton(if (running) "Pause" else if (idx == 0 && left == Relax.STEPS[0].secs) "Start" else "Resume") { running = !running }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton("Back", Modifier.weight(1f)) { go(idx - 1) }
        GhostButton("Next", Modifier.weight(1f)) { if (idx < Relax.STEPS.lastIndex) go(idx + 1) else { running = false; finished = true } }
    }
    Note("All 8 parts take about ${Relax.TOTAL / 60} minutes. Skip any part that hurts. Tense gently.")
}

// ---------- Worry time

@Composable
internal fun ColumnScope.WorryTool() {
    val total = 600
    // 0 = not started, 1 = writing, 2 = time is up, 3 = closed. The text is never saved: it is only in the state of this screen.
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var left by rememberSaveable { mutableIntStateOf(total) }
    var text by rememberSaveable { mutableStateOf("") }
    KeepAwake(stage == 1)
    LaunchedEffect(stage) {
        if (stage == 1) { while (left > 0) { delay(1000); left-- }; stage = 2 }
    }
    Text("Give your worries a time and a place. Write them in the box for 10 minutes, then close the box and let them wait.",
        style = MaterialTheme.typography.bodyLarge)
    when (stage) {
        0 -> BigButton("Start 10 minutes") { left = total; stage = 1 }
        3 -> {
            AppCard(Modifier.fillMaxWidth()) {
                Text("The box is closed.", style = MaterialTheme.typography.titleLarge, color = tone.Mint)
                Text("Your words are gone from this phone. Do something calm now.", style = MaterialTheme.typography.bodyLarge)
            }
            GhostButton("Open a new box") { left = total; stage = 0 }
        }
        else -> {
            Text(if (stage == 1) mmss(left) else "Time is up", Modifier.fillMaxWidth(), fontSize = fixedSp(48.dp),
                color = if (stage == 1) tone.Iris else tone.Gold, textAlign = TextAlign.Center)
            OutlinedTextField(text, { text = it.take(4000) }, Modifier.fillMaxWidth(), minLines = 6, readOnly = stage == 2,
                label = { Text("Write your worries here") })
            BigButton(if (stage == 1) "Close the box early" else "Close the box", color = if (stage == 2) MaterialTheme.colorScheme.primary else tone.Iris) {
                text = ""; stage = 3
            }
        }
    }
    Note("The app does not save what you write. When you close the box, it clears.")
}

// ---------- Mood check

@Composable
private fun moodColors() = listOf(tone.Rose, tone.Flame, tone.Gold, tone.Sky, tone.Mint)

private fun DrawScope.face(mood: Int, color: Color, ink: Color) {
    val w = size.width; val h = size.height
    drawCircle(color.copy(alpha = 0.3f), w / 2 * 0.92f, center)
    drawCircle(color, w / 2 * 0.92f, center, style = Stroke(w * 0.05f))
    drawCircle(ink, w * 0.045f, Offset(w * 0.35f, h * 0.4f))
    drawCircle(ink, w * 0.045f, Offset(w * 0.65f, h * 0.4f))
    val mouth = Path().apply {
        moveTo(w * 0.3f, h * 0.66f)
        quadraticTo(w * 0.5f, h * (0.66f + (mood - 3) * 0.12f), w * 0.7f, h * 0.66f)
    }
    drawPath(mouth, ink, style = Stroke(w * 0.055f, cap = StrokeCap.Round))
}

@Composable
private fun MoodFace(mood: Int, modifier: Modifier, picked: Boolean = false, onClick: (() -> Unit)? = null) {
    val ink = MaterialTheme.colorScheme.onSurface
    val color = moodColors()[mood - 1]
    val click = if (onClick != null) Modifier.clip(CircleShape).clickable(onClickLabel = "Log ${Mood.NAMES[mood - 1]}", onClick = onClick) else Modifier
    Canvas(modifier.then(click).semantics { contentDescription = Mood.NAMES[mood - 1] + if (picked) ", chosen" else "" }) {
        if (picked) drawCircle(ink, size.width / 2, center, style = Stroke(2.dp.toPx()))
        face(mood, color, ink)
    }
}

@Composable
internal fun ColumnScope.MoodTool() {
    val today = LocalDate.now()
    val log = Mood.parse(watch { App.settings.toolMood })
    val now = log[today]
    Text(if (now == null) "How do you feel today?" else "Today: ${Mood.NAMES[now - 1]}. Tap another face to change it.", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (m in 1..5) Column1(Modifier.weight(1f)) {
            MoodFace(m, Modifier.fillMaxWidth().aspectRatio(1f), picked = now == m) {
                App.settings.toolMood = Mood.format(Mood.set(log, today, m))
            }
            Text(Mood.NAMES[m - 1], style = MaterialTheme.typography.labelSmall, color = extra.muted, maxLines = 1)
        }
    }
    SectionTitle("Last 14 days")
    val colors = moodColors()
    val days = Mood.lastDays(log, today)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEachIndexed { i, m ->
            val d = today.minusDays((days.size - 1 - i).toLong())
            Box(Modifier.size(18.dp).clip(CircleShape).background(if (m == null) extra.stroke.copy(alpha = 0.5f) else colors[m - 1])
                .semantics { contentDescription = "$d: ${if (m == null) "no mood" else Mood.NAMES[m - 1]}" })
        }
    }
    SectionTitle("How often")
    val counts = Mood.counts(log)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (m in 1..5) Column1(Modifier.weight(1f)) {
            MoodFace(m, Modifier.size(36.dp))
            Text("${counts[m - 1]}", style = MaterialTheme.typography.titleMedium)
        }
    }
    Note("The app keeps your last 120 days on this phone. It is a log, not a test.")
}

/** A small centred column. */
@Composable
private fun Column1(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) =
    com.lockedin.morning.ui.theme.Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, content = content)

// ---------- Sleep calculator

@Composable
internal fun ColumnScope.SleepCalcTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var wake by rememberSaveable { mutableIntStateOf(7 * 60) }
    var bed by rememberSaveable { mutableIntStateOf(23 * 60) }
    Chips(listOf("I wake up at", "I go to bed at"), mode) { mode = it }
    val options = if (mode == 0) {
        TimeButton("Wake time", wake) { wake = it }
        SleepCalc.bedtimes(wake)
    } else {
        TimeButton("Bedtime", bed) { bed = it }
        GhostButton("Use the time now") { val t = LocalTime.now(); bed = t.hour * 60 + t.minute }
        SleepCalc.wakeTimes(bed)
    }
    Text(if (mode == 0) "Go to bed at one of these times:" else "Wake up at one of these times:", style = MaterialTheme.typography.titleMedium)
    for (o in options) AppCard(Modifier.fillMaxWidth()) {
        Text(Time.hhmm(o.minute), style = MaterialTheme.typography.headlineMedium, color = tone.Iris)
        Text("${o.cycles} cycles, ${shortHours(o.hours)} hours of sleep", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
    }
    Note("A sleep cycle is about ${SleepCalc.CYCLE} minutes. The times add ${SleepCalc.SETTLE} minutes to fall asleep.")
    Note("This is a guide, not medical advice.")
}

private fun shortHours(h: Double) = if (h % 1.0 == 0.0) "${h.toInt()}" else "$h"

// ---------- Tap tempo

@Composable
internal fun ColumnScope.TapBpmTool() {
    var taps by remember { mutableStateOf(listOf<Long>()) }
    // After 3 s with no tap, start again.
    LaunchedEffect(taps.lastOrNull()) {
        if (taps.isNotEmpty()) { delay(Tempo.IDLE_MS); taps = emptyList() }
    }
    val bpm = Tempo.bpm(taps)
    AppCard(Modifier.fillMaxWidth()) {
        Text(if (bpm == null) "--" else "$bpm", Modifier.fillMaxWidth(), fontSize = fixedSp(72.dp), color = tone.Flame, textAlign = TextAlign.Center)
        Text(if (bpm == null) (if (taps.isEmpty()) "Tap the button in rhythm" else "Tap again") else "${Tempo.name(bpm)}, beats a minute",
            Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
    BigButton("Tap", color = tone.Flame, height = 150.dp) { taps = Tempo.add(taps, SystemClock.elapsedRealtime()) }
    Note("The BPM comes from your last ${Tempo.KEEP} taps. It starts again after 3 seconds with no tap.")
    Note("This is for music. It is not for health or heart rate.")
}

// ---------- Caffeine cutoff

@Composable
internal fun ColumnScope.CaffeineTool() {
    var bed by rememberSaveable { mutableIntStateOf(23 * 60) }
    var hours by rememberSaveable { mutableIntStateOf(Caffeine.DEFAULT_HOURS) }
    TimeButton("Bedtime", bed) { bed = it }
    Stepper("Hours before bed", hours, 1..14) { hours = it }
    AppCard(Modifier.fillMaxWidth()) {
        Text("Last caffeine at", style = MaterialTheme.typography.labelLarge, color = extra.muted)
        Text(Time.hhmm(Caffeine.stopAt(bed, hours)), style = MaterialTheme.typography.displaySmall, color = tone.Gold)
        Text("That is $hours hours before ${Time.hhmm(bed)}.", style = MaterialTheme.typography.bodyMedium)
    }
    SectionTitle("About how much caffeine")
    AppCard(Modifier.fillMaxWidth()) {
        for (d in Caffeine.DRINKS) Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(d.name, Modifier.weight(1f))
            Text("about ${d.mg} mg", color = extra.muted)
        }
    }
    Note("${Caffeine.DEFAULT_HOURS} hours is a common guide. It is not advice. Amounts differ by brand and size.")
}

// ---------- How much water

@Composable
internal fun ColumnScope.WaterNeedTool() {
    var weight by rememberSaveable { mutableStateOf("") }
    var pounds by rememberSaveable { mutableStateOf(false) }
    var level by rememberSaveable { mutableIntStateOf(1) }
    Chips(listOf("kg", "lb"), if (pounds) 1 else 0) { pounds = it == 1 }
    DecimalField(weight, if (pounds) "Weight in lb" else "Weight in kg") { weight = it }
    Text("How active are you?", style = MaterialTheme.typography.titleMedium)
    Chips(WaterNeed.Level.values().map { it.label }, level) { level = it }
    val w = typedNumber(weight)
    val range = w?.let { WaterNeed.range(WaterNeed.kg(it, pounds), WaterNeed.Level.values()[level]) }
    AppCard(Modifier.fillMaxWidth()) {
        if (range == null) Text(if (weight.isBlank()) "Type your weight." else "Type a weight from 20 to 300 kg.", color = extra.muted)
        else {
            Text("%.1f to %.1f litres a day".format(range.lowL, range.highL), style = MaterialTheme.typography.headlineSmall, color = tone.Sky)
            Text("About ${range.lowCups} to ${range.highCups} cups of ${WaterNeed.CUP_ML} ml", style = MaterialTheme.typography.bodyLarge)
        }
    }
    Note("A guide only. Ask a doctor about your needs.")
}

// ---------- Daily affirmation

@Composable
internal fun ColumnScope.AffirmTool() {
    val today = LocalDate.now()
    var more by rememberSaveable { mutableIntStateOf(0) }
    val favs = Affirm.read(watch { App.settings.toolAffirmFav })
    val i = Affirm.index(today, more)
    val full = favs.size >= Affirm.MAX_FAVS
    fun save(next: Set<Int>) { App.settings.toolAffirmFav = next.map { it.toString() }.toSet() }

    BigCard(if (more == 0) "Today's affirmation" else "Another one", Affirm.LINES[i])
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("Another one", Modifier.weight(1f)) { more++ }
        IconButton({ save(Affirm.toggle(favs, i)) }, Modifier.size(52.dp)) {
            Icon(if (i in favs) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                if (i in favs) "Remove from favourites" else "Save to favourites", tint = tone.Gold, modifier = Modifier.size(32.dp))
        }
    }
    if (full && i !in favs) Note("You have ${Affirm.MAX_FAVS} favourites. Remove one to save another.")
    SectionTitle("Your favourites (${favs.size})")
    if (favs.isEmpty()) Note("Tap the star to keep a sentence here.")
    for (f in favs.sorted()) AppCard(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Affirm.LINES[f], Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            IconButton({ save(favs - f) }) { Icon(Icons.Rounded.Close, "Remove from favourites: ${Affirm.LINES[f]}") }
        }
    }
    Spacer(Modifier.height(4.dp))
}
