package com.lockedin.morning.ui.main

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Mic
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Melody
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.learn.TalkCoach
import com.lockedin.morning.learn.TalkCoach.Mark
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

/** A small stage: one light, a speaker at a desk, and the heads of the class in front. */
@Composable
private fun Stage(modifier: Modifier) = Canvas(modifier.clip(RoundedCornerShape(24.dp)).semantics { contentDescription = "A speaker in front of a class" }) {
    val w = size.width; val h = size.height; val u = h / 180f; val x = w * 0.5f; val floor = h * 0.72f
    drawRect(Color(0xFF15304A)); for (i in 0..14) drawRect(if (i % 2 == 0) Color(0xFF1A3955) else Color(0xFF15304A), Offset(w * i / 15, 0f), Size(w / 15 + 1, floor))
    drawRect(Color(0xFF7B4B35), Offset(0f, floor), Size(w, h - floor)); drawRect(Color(0xFF945D42), Offset(0f, floor), Size(w, 5 * u))
    drawPath(Path().apply { moveTo(x - 14 * u, 0f); lineTo(x + 14 * u, 0f); lineTo(x + 86 * u, floor + 8 * u); lineTo(x - 86 * u, floor + 8 * u); close() }, Color(0xFFFFF0B8).copy(alpha = 0.18f)); drawOval(Color(0xFFFFF0B8).copy(alpha = 0.28f), Offset(x - 86 * u, floor), Size(172 * u, 18 * u))
    // The speaker, with one arm up.
    val head = Offset(x, h * 0.27f); val skin = Color(0xFFD79A6E)
    drawLine(Color(0xFFF2694B), Offset(x + 16 * u, h * 0.45f), Offset(x + 38 * u, h * 0.36f), 10 * u, StrokeCap.Round); drawCircle(skin, 6 * u, Offset(x + 42 * u, h * 0.335f))
    drawPath(Path().apply { moveTo(x - 24 * u, floor); lineTo(x - 22 * u, h * 0.46f); quadraticTo(x - 18 * u, h * 0.4f, x, h * 0.4f); quadraticTo(x + 18 * u, h * 0.4f, x + 22 * u, h * 0.46f); lineTo(x + 24 * u, floor); close() }, Color(0xFFF2694B))
    drawRect(skin, Offset(x - 5 * u, h * 0.34f), Size(10 * u, 13 * u)); drawCircle(skin, 17 * u, head); drawArc(Color(0xFF2A1A16), 170f, 200f, true, head - Offset(18.5f * u, 20 * u), Size(37 * u, 32 * u))
    for (d in listOf(-6f, 6f)) drawCircle(Color(0xFF2A1A16), 1.8f * u, head + Offset(d * u, 1 * u)); drawOval(Color(0xFF7A2F3A), head + Offset(-4 * u, 6 * u), Size(8 * u, 6 * u))
    drawPath(Path().apply { moveTo(x - 34 * u, h * 0.53f); lineTo(x + 34 * u, h * 0.53f); lineTo(x + 27 * u, floor + 6 * u); lineTo(x - 27 * u, floor + 6 * u); close() }, Color(0xFF5A3424)); drawRoundRect(Color(0xFFB57550), Offset(x - 38 * u, h * 0.5f), Size(76 * u, 7 * u), CornerRadius(3 * u))
    drawLine(Color(0xFFD9D3E8), Offset(x - 14 * u, h * 0.5f), Offset(x - 8 * u, h * 0.4f), 2 * u, StrokeCap.Round); drawCircle(Color(0xFF0E1C2B), 4.4f * u, Offset(x - 7.5f * u, h * 0.39f))
    val hair = listOf(Color(0xFF0E1C2B), Color(0xFF3B2219), Color(0xFF22303F), Color(0xFF52301F)); val n = (w / (44 * u)).toInt() + 1
    for (i in 0..n) { val a = Offset(i * 44 * u + 8 * u, h * (if (i % 2 == 0) 0.93f else 0.97f)); drawCircle(hair[i % 4], 17 * u, a); drawRoundRect(hair[i % 4], a + Offset(-24 * u, 14 * u), Size(48 * u, 40 * u), CornerRadius(16 * u)); if (i % 3 == 1) drawCircle(hair[i % 4], 7 * u, a - Offset(0f, 19 * u)) }
}

@Composable
fun TalkScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Talk coach", onBack) {
    val s = App.settings; val talks = watch { TalkCoach.read(s.talks) }
    var edit by rememberSaveable { mutableStateOf(false) }
    Stage(Modifier.fillMaxWidth().height(190.dp))
    Text("Practise a class talk alone. The phone keeps the time and shows your pace, your rests and how lively your voice is.", Modifier.fillMaxWidth(), extra.muted, MaterialTheme.typography.bodyLarge)
    if (edit || talks.isEmpty()) TalkEdit(null) { edit = false; if (it != null) onOpen("talk/${it.id}") } else BigButton("New talk") { edit = true }
    if (talks.isNotEmpty()) {
        SectionTitle("Your talks")
        Group { talks.forEachIndexed { i, t -> if (i > 0) GroupLine(16.dp); val r = t.runs.lastOrNull()
            LineRow(null, t.title, "${t.min} min, ${t.cards.size} ${if (t.cards.size == 1) "card" else "cards"}" + if (r != null) ". Last time ${TalkCoach.clock(r.sec)}" else ". Not practised yet", onClick = { onOpen("talk/${t.id}") }, end = { More() }) } }
    }
    Text("Your phone checks the sound at once and does not keep it.", Modifier.fillMaxWidth(), extra.muted, MaterialTheme.typography.bodySmall)
}

@Composable
private fun TalkEdit(old: TalkCoach.Talk?, onDone: (TalkCoach.Talk?) -> Unit) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val s = App.settings
    var title by rememberSaveable { mutableStateOf(old?.title.orEmpty()) }; var text by rememberSaveable { mutableStateOf(old?.text.orEmpty()) }; var min by rememberSaveable { mutableIntStateOf(old?.min ?: 3) }
    OutlinedTextField(title, { title = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Title") }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
    OutlinedTextField(text, { text = it.take(TalkCoach.MAX_TEXT) }, Modifier.fillMaxWidth(), minLines = 5, maxLines = 12, label = { Text("What you want to say") }, placeholder = { Text("An empty line starts a new card.", color = extra.muted) })
    val words = TalkCoach.words(text)
    if (words > 0) Text("$words words. At a calm pace, that is ${TalkCoach.clock(TalkCoach.seconds(words))}.", color = extra.muted, style = MaterialTheme.typography.bodySmall)
    Text("How long must it be?", style = MaterialTheme.typography.titleSmall)
    Chips { listOf(1, 2, 3, 5, 10, 15).forEach { m -> SelectChip("$m min", min == m) { min = m } } }
    BigButton("Save", enabled = title.isNotBlank() && words > 0) { val t = TalkCoach.Talk(old?.id ?: "${Time.now()}", title.trim(), text.trim(), min, old?.runs.orEmpty()); s.talks = TalkCoach.write(TalkCoach.put(TalkCoach.read(s.talks), t)); onDone(t) }
    if (old != null) GhostButton("Cancel") { onDone(null) }
}

private enum class Part { READY, LIVE, REPORT }

@Composable
fun TalkRunScreen(id: String, onBack: () -> Unit) {
    val s = App.settings; val talk = watch { TalkCoach.read(s.talks).firstOrNull { it.id == id } }
    GrowPage(talk?.title ?: "Talk coach", onBack) { pad ->
        if (talk == null) { Text("This talk is not here any more.", Modifier.padding(pad).padding(20.dp)); return@GrowPage }
        val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val mic = remember { Mic(ctx.applicationContext) }; val view = LocalView.current
        val cards = remember(talk.text) { talk.cards }
        var part by remember { mutableStateOf(Part.READY) }; var card by remember { mutableIntStateOf(0) }; var sec by remember { mutableFloatStateOf(0f) }
        var heard by remember { mutableStateOf<TalkCoach.Heard?>(null) }; var spoken by remember { mutableIntStateOf(0) }; var problem by remember { mutableStateOf("") }
        var edit by remember { mutableStateOf(false) }; var ask by remember { mutableStateOf(false) }; val levels = remember { mutableStateListOf<Float>() }
        DisposableEffect(Unit) { onDispose { mic.stop() } }
        DisposableEffect(part) { view.keepScreenOn = part == Part.LIVE; onDispose { view.keepScreenOn = false } }
        fun report(loud: FloatArray, pitch: FloatArray) = scope.launch {
            val words = TalkCoach.words(cards.take(card + 1).joinToString(" ")); spoken = words
            val h = withContext(Dispatchers.Default) { TalkCoach.hear(loud, pitch, words) }
            if (h.sec < 5) { problem = "That was too short. Speak for at least five seconds."; part = Part.READY; return@launch }
            heard = h; part = Part.REPORT
            s.talks = TalkCoach.write(TalkCoach.put(TalkCoach.read(s.talks), talk.copy(runs = talk.runs + TalkCoach.Run(Time.today(), h.sec, h.pace, h.silent.size, h.lively))))
            if (h.sec >= 30) Progress.award(TalkCoach.XP)
        }
        fun level(v: Float) { levels.add(v); if (levels.size > Voice.BARS) levels.removeAt(0) }
        fun begin() {
            problem = ""; card = 0; sec = 0f; levels.clear(); part = Part.LIVE
            if (Practice.on) { scope.launch { while (part == Part.LIVE) { delay(80); sec += 0.9f; level(0.3f + 0.6f * abs(sin(sec * 1.7f))) } }; return }
            val stream = Melody.Stream(); var top = 0.02f
            mic.start({ a -> stream.add(a, Mic.RATE); val v = Mic.level(a); top = maxOf(top * 0.999f, v); scope.launch { sec += 0.05f; level((v / top).coerceIn(0f, 1f)) }; stream.loud.size < 40 * 60 * 1000 / Melody.STEP_MS },
                { why -> scope.launch { if (part != Part.LIVE) return@launch; if (why != null && stream.loud.isEmpty()) { problem = why; part = Part.READY } else report(stream.loud.toFloatArray(), stream.pitch.toFloatArray()) } })
        }
        fun finish() { if (Practice.on) { val n = (sec * 50).toInt(); report(FloatArray(n) { if (it % 260 in 0..44) 0.004f else 0.08f + 0.07f * abs(sin(it * 0.21f)) }, FloatArray(n) { 16f + 4.4f * sin(it * 0.045f) }) } else mic.stop() }
        val start = rememberMic({ problem = "Without the microphone, the app cannot hear you." }) { begin() }

        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            val target = talk.min * 60
            when {
                edit -> TalkEdit(talk) { edit = false }
                part == Part.REPORT && heard != null -> Report(heard!!, talk, spoken) { start() }
                else -> {
                    val on = part == Part.LIVE
                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val late = sec > target
                        Ring(if (late) 1f else sec / target, Modifier.size(96.dp), color = if (late) tone.Rose else if (sec > target * 0.85f) tone.Gold else tone.Mint, stroke = 8.dp) { Text(TalkCoach.clock(sec.toInt()), style = MaterialTheme.typography.titleLarge) }
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (!on) "${talk.min} min, ${talk.words} words" else if (late) "Time is over. Come to the end." else "${TalkCoach.clock((target - sec).toInt())} left", style = MaterialTheme.typography.titleMedium)
                            val c = MaterialTheme.colorScheme.primary; val off = MaterialTheme.colorScheme.surfaceContainerHighest
                            Canvas(Modifier.fillMaxWidth().height(48.dp).padding(top = 8.dp)) { val step = size.width / Voice.BARS; repeat(Voice.BARS) { i -> val v = levels.getOrNull(i - (Voice.BARS - levels.size)) ?: 0f; val hh = (size.height - step) * v.coerceAtLeast(0.06f); val x = step * (i + 0.5f); drawLine(if (v > 0.06f) c else off, Offset(x, (size.height - hh) / 2), Offset(x, (size.height + hh) / 2), step * 0.5f, StrokeCap.Round) } }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(24.dp)).background(extra.card).padding(20.dp)) {
                        Text("Card ${card + 1} of ${cards.size}", color = extra.muted, style = MaterialTheme.typography.labelLarge)
                        Text(cards.getOrElse(card) { "" }, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineSmall)
                    }
                    if (problem.isNotEmpty()) Text(problem, Modifier.padding(top = 10.dp), tone.Gold)
                    Spacer(Modifier.height(14.dp))
                    if (on) {
                        if (card < cards.lastIndex) BigButton("Next card") { card++ } else BigButton("I am done", color = tone.Mint) { finish() }
                        if (card < cards.lastIndex) { Spacer(Modifier.height(10.dp)); GhostButton("Finish here") { finish() } }
                    } else {
                        Text("Stand up. Put the phone at the height of your eyes. Speak to the back of the room.", Modifier.fillMaxWidth().padding(bottom = 14.dp), color = extra.muted, textAlign = TextAlign.Center)
                        BigButton("Start") { start() }
                        if (cards.size > 1) { Spacer(Modifier.height(10.dp)); GhostButton(if (card < cards.lastIndex) "See the next card" else "Back to the first card") { card = (card + 1) % cards.size } }
                        Row(Modifier.fillMaxWidth(), Arrangement.Center) { TextButton({ edit = true }) { Text("Change the talk") }; TextButton({ ask = true }) { Text("Delete it", color = extra.muted) } }
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(24.dp))
        }
        if (ask) AlertDialog({ ask = false }, title = { Text("Delete this talk?") }, text = { Text("Your text and the ${if (talk.runs.size == 1) "result" else "results"} go away.") },
            confirmButton = { TextButton({ ask = false; s.talks = TalkCoach.write(TalkCoach.read(s.talks).filter { it.id != id }); onBack() }) { Text("Delete") } }, dismissButton = { TextButton({ ask = false }) { Text("Keep it") } })
        LaunchedEffect(cards.size) { if (card > cards.lastIndex) card = 0 }
    }
}

/** The whole talk as 60 bars. A long rest is a gap with a gold point in it. */
@Composable
private fun Report(h: TalkCoach.Heard, talk: TalkCoach.Talk, words: Int, again: () -> Unit) = Column(Modifier.fillMaxWidth()) {
    val target = talk.min * 60; val notes = remember(h) { TalkCoach.notes(h, talk.min, words) }; val good = notes.count { it.mark == Mark.GOOD }
    Text(when { good == notes.size -> "Ready for the class"; good >= notes.size / 2 -> "Nearly there"; else -> "A good first try" }, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.headlineMedium)
    val bar = tone.Sky; val rest = tone.Gold; val end = tone.Rose
    Canvas(Modifier.fillMaxWidth().padding(top = 14.dp).height(110.dp).semantics { contentDescription = "How loud you were, over the ${h.sec} seconds of the talk" }) {
        val long = maxOf(h.sec, target).toFloat(); val wide = size.width * h.sec / long; val step = wide / h.loud.size; val mid = size.height / 2
        h.loud.forEachIndexed { i, v -> val t = (i + 0.5f) * h.sec / h.loud.size; val quiet = h.silent.any { t in it.first..(it.first + it.second) && it.second >= 1f }
            if (quiet) drawCircle(rest, step * 0.32f, Offset(step * (i + 0.5f), mid)) else { val hh = (size.height * 0.92f * v).coerceAtLeast(step * 0.6f); drawLine(bar, Offset(step * (i + 0.5f), mid - hh / 2), Offset(step * (i + 0.5f), mid + hh / 2), step * 0.6f, StrokeCap.Round) } }
        val x = size.width * target / long; drawLine(end, Offset(x.coerceAtMost(size.width - 1.dp.toPx()), 0f), Offset(x.coerceAtMost(size.width - 1.dp.toPx()), size.height), 2.dp.toPx())
    }
    Row(Modifier.padding(top = 6.dp)) { Text("0:00", color = extra.muted, style = MaterialTheme.typography.labelMedium); Spacer(Modifier.weight(1f)); Text("Red line: ${talk.min} min", color = extra.muted, style = MaterialTheme.typography.labelMedium) }
    notes.forEach { n ->
        val c = when (n.mark) { Mark.GOOD -> tone.Mint; Mark.NEARLY -> tone.Gold; Mark.WORK -> tone.Rose }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            Box(Modifier.padding(top = 7.dp).size(12.dp).clip(CircleShape).background(c)) {}
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) { Row { Text(n.name, Modifier.weight(1f), extra.muted, MaterialTheme.typography.titleSmall); Text(n.value, color = c, style = MaterialTheme.typography.titleMedium) }; Text(n.text, style = MaterialTheme.typography.bodyLarge) }
        }
    }
    if (talk.runs.size > 1) { SectionTitle("Your tries"); val line = tone.Mint; val band = extra.stroke; val runs = talk.runs.takeLast(8)
        Canvas(Modifier.fillMaxWidth().height(84.dp).semantics { contentDescription = "Time of each try: " + runs.joinToString { TalkCoach.clock(it.sec) } }) {
            val top = maxOf(runs.maxOf { it.sec }, target) * 1.15f; fun y(v: Float) = size.height * (1 - v / top)
            drawRect(band.copy(alpha = 0.5f), Offset(0f, y(target * 1.1f)), Size(size.width, y(target * 0.9f) - y(target * 1.1f)))
            var b = Offset.Unspecified; runs.forEachIndexed { i, r -> val a = Offset(size.width * (i + 0.5f) / runs.size, y(r.sec.toFloat())); if (b != Offset.Unspecified) drawLine(line, b, a, 3.dp.toPx(), StrokeCap.Round); drawCircle(line, 5.dp.toPx(), a); b = a }
        }
        Text("The band is your time, ${talk.min} min.", color = extra.muted, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(18.dp)); BigButton("Try again") { again() }
}
