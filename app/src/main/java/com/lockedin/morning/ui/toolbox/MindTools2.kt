package com.lockedin.morning.ui.toolbox

import android.media.AudioTrack
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Cooldown
import com.lockedin.morning.learn.Journal
import com.lockedin.morning.learn.LetGo
import com.lockedin.morning.learn.Regret
import com.lockedin.morning.learn.TwoMin
import com.lockedin.morning.learn.mmss
import com.lockedin.morning.ui.main.shortDay
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Random
import kotlin.math.sin

// ---------- Cool-down

@Composable
internal fun ColumnScope.CooldownTool() {
    var started by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var left by rememberSaveable { mutableIntStateOf(Cooldown.STEPS[0].seconds) }
    var paused by rememberSaveable { mutableStateOf(false) }
    val running = started && !finished && !paused
    KeepAwake(running)
    LaunchedEffect(running, step) {
        while (running && left > 0) { delay(1000); left-- }
    }
    fun go(to: Int) { step = to; left = Cooldown.STEPS[to].seconds; paused = false }
    Text("For strong anger or stress. Follow the steps one by one. Take your time.", style = MaterialTheme.typography.bodyLarge)
    if (!started) {
        Text("${Cooldown.STEPS.size} steps, about ${Cooldown.totalSeconds() / 60 + 1} minutes.", style = MaterialTheme.typography.titleMedium)
        BigButton("Start") { started = true; finished = false; go(0) }
    } else if (finished) {
        AppCard(Modifier.fillMaxWidth()) {
            Text("You did it.", style = MaterialTheme.typography.titleLarge, color = tone.Mint)
            Text("Check how you feel now. If you still feel strong, do the steps again, or talk to someone you trust.", style = MaterialTheme.typography.bodyLarge)
        }
        GhostButton("Start again") { started = true; finished = false; go(0) }
    } else {
        val s = Cooldown.STEPS[step]
        Text(Cooldown.label(step), style = MaterialTheme.typography.labelLarge, color = extra.muted)
        AppCard(Modifier.fillMaxWidth()) {
            Text(s.title, style = MaterialTheme.typography.headlineSmall, color = tone.Sky)
            Text(s.text, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyLarge)
        }
        Text(if (left > 0) mmss(left) else "Time is up", Modifier.fillMaxWidth(), fontSize = fixedSp(48.dp),
            color = if (left > 0) tone.Sky else tone.Gold, textAlign = TextAlign.Center)
        LinearProgressIndicator({ 1f - left.toFloat() / s.seconds }, Modifier.fillMaxWidth())
        BigButton(if (Cooldown.isLast(step)) "Finish" else "Next") { if (Cooldown.isLast(step)) finished = true else go(Cooldown.next(step)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) GhostButton("Back", Modifier.weight(1f)) { go(Cooldown.back(step)) }
            if (left > 0) GhostButton(if (paused) "Resume" else "Pause", Modifier.weight(1f)) { paused = !paused }
        }
    }
    MindNote("The steps are a short pause, not a cure. Stay safe: if you might hurt yourself or someone else, get help now.")
    MindCrisis()
}

// ---------- Two-minute start

@Composable
internal fun ColumnScope.TwoMinTool() {
    var task by rememberSaveable { mutableStateOf("") }
    // 0 = type a task, 1 = two minutes, 2 = keep going or stop, 3 = ten minutes, 4 = finished, 5 = stopped
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var endAt by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var sound by remember { mutableStateOf<AudioTrack?>(null) }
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
    val running = stage == 1 || stage == 3
    KeepAwake(running)
    LaunchedEffect(stage) {
        if (!running) return@LaunchedEffect
        while (true) {
            now = SystemClock.elapsedRealtime()
            if (endAt - now <= 0L) break
            delay(200)
        }
        ring()
        stage = if (stage == 1) 2 else 4
    }
    fun begin(seconds: Int, to: Int) { quiet(); now = SystemClock.elapsedRealtime(); endAt = now + seconds * 1000L; stage = to }
    val left = TwoMin.left(endAt, now)
    when (stage) {
        0 -> {
            Text("Is there a task you keep avoiding? Type it. Then do only the first 2 minutes.", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(task, { task = it.replace("\n", " ").take(80) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("The task I am avoiding") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            BigButton("Start 2 minutes", enabled = TwoMin.cleanTask(task).isNotEmpty()) { begin(TwoMin.START, 1) }
        }
        1, 3 -> {
            Text(TwoMin.cleanTask(task), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(if (stage == 1) "Do just the first 2 minutes." else "You are in the flow. Keep going.", Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Text(mmss(left), Modifier.fillMaxWidth(), fontSize = fixedSp(64.dp), color = tone.Gold, textAlign = TextAlign.Center)
            GhostButton("Stop") { quiet(); stage = 5 }
        }
        2 -> {
            AppCard(Modifier.fillMaxWidth()) {
                Text("2 minutes are done.", style = MaterialTheme.typography.titleLarge, color = tone.Mint)
                Text("Keep going or stop?", style = MaterialTheme.typography.headlineSmall)
            }
            BigButton("Keep going") { begin(TwoMin.KEEP, 3) }
            GhostButton("Stop") { quiet(); stage = 5 }
        }
        4 -> {
            AppCard(Modifier.fillMaxWidth()) { Text(TwoMin.DONE, style = MaterialTheme.typography.bodyLarge) }
            GhostButton("Start another task") { task = ""; stage = 0 }
        }
        else -> {
            AppCard(Modifier.fillMaxWidth()) { Text(TwoMin.KIND, style = MaterialTheme.typography.bodyLarge) }
            GhostButton("Start again") { stage = 0 }
        }
    }
    MindNote("A soft chime plays at the end of each timer. The screen stays on while the timer runs. The app does not save your task.")
}

// ---------- Choose well

@Composable
internal fun ColumnScope.RegretTool() {
    var answers by rememberSaveable { mutableStateOf(List(Regret.QUESTIONS.size) { -1 }) }
    Text("Think of a choice you face. Answer 8 quick questions. There is no score.", style = MaterialTheme.typography.bodyLarge)
    Regret.QUESTIONS.forEachIndexed { i, q ->
        AppCard(Modifier.fillMaxWidth()) {
            Text(q.text, style = MaterialTheme.typography.titleMedium)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("Yes", answers[i] == 1) { answers = answers.mapIndexed { k, a -> if (k == i) (if (a == 1) -1 else 1) else a } }
                SelectChip("No", answers[i] == 0) { answers = answers.mapIndexed { k, a -> if (k == i) (if (a == 0) -1 else 0) else a } }
            }
        }
    }
    val sum = Regret.summary(answers.map { if (it < 0) null else it == 1 })
    if (sum.toGo.size + sum.toWait.size > 0) {
        SectionTitle("What your answers show")
        AppCard(Modifier.fillMaxWidth()) {
            Text("Leaning toward going ahead: ${sum.toGo.size}", style = MaterialTheme.typography.titleMedium, color = tone.Mint)
            sum.toGo.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            Text("Leaning toward waiting or looking again: ${sum.toWait.size}", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleMedium, color = tone.Gold)
            sum.toWait.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            if (sum.unanswered > 0) Text("Not answered: ${sum.unanswered}", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
        Text("This is only a mirror. It does not decide for you. What do you notice?", style = MaterialTheme.typography.bodyLarge)
        GhostButton("Start again") { answers = List(Regret.QUESTIONS.size) { -1 } }
    }
    MindNote("This is a guide to think with, not advice. For big choices about money, health or the law, ask a qualified person. The app does not save your answers.")
    MindCrisis()
}

// ---------- Journal prompts

@Composable
internal fun ColumnScope.JournalTool() {
    val today = LocalDate.now()
    val entries = Journal.parse(watch { App.settings.toolJournal })
    val rng = remember { Random() }
    var theme by rememberSaveable { mutableIntStateOf(-1) }
    var prompt by rememberSaveable { mutableStateOf(Journal.pick(-1, "", rng)) }
    var text by rememberSaveable { mutableStateOf("") }
    var reading by rememberSaveable { mutableIntStateOf(-1) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    Chips(listOf("Any") + Journal.THEMES, theme + 1) { theme = it - 1; prompt = Journal.pick(theme, prompt, rng) }
    AppCard(Modifier.fillMaxWidth().heightIn(min = 100.dp)) {
        Text(prompt, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
    GhostButton("Another one") { prompt = Journal.pick(theme, prompt, rng) }
    OutlinedTextField(text, { text = it.take(Journal.TEXT_MAX) }, Modifier.fillMaxWidth(), minLines = 5, label = { Text("Write here") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    BigButton("Save entry", enabled = text.isNotBlank()) {
        App.settings.toolJournal = Journal.format(Journal.add(entries, today, prompt, text)); text = ""
    }
    SectionTitle("Your entries (${entries.size})")
    if (entries.isEmpty()) Nothing("No entries yet. Your journal is private.")
    entries.forEachIndexed { i, e ->
        AppCard(Modifier.fillMaxWidth(), onClick = { reading = i }) {
            Text(shortDay(e.day), style = MaterialTheme.typography.labelLarge, color = tone.Iris)
            Text(e.text, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
        }
    }
    val open = entries.getOrNull(reading)
    if (open != null && !confirm) AlertDialog(
        onDismissRequest = { reading = -1 },
        title = { Text(shortDay(open.day)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (open.prompt.isNotBlank()) Text(open.prompt, style = MaterialTheme.typography.labelLarge, color = extra.muted)
                Text(open.text, style = MaterialTheme.typography.bodyLarge)
            }
        },
        confirmButton = { TextButton({ reading = -1 }) { Text("Close") } },
        dismissButton = { TextButton({ confirm = true }) { Text("Delete") } },
    )
    if (open != null && confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete this entry?") },
        text = { Text("You cannot get it back.") },
        confirmButton = { TextButton({ App.settings.toolJournal = Journal.format(Journal.remove(entries, reading)); confirm = false; reading = -1 }) { Text("Delete") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Keep") } },
    )
    MindNote("Your journal stays on this phone. The app does not share it. It keeps your newest ${Journal.MAX} entries.")
    MindCrisis()
}

// ---------- Let it go

@Composable
internal fun ColumnScope.LetGoTool() {
    var text by rememberSaveable { mutableStateOf("") }
    var flying by remember { mutableStateOf<String?>(null) }
    var kind by remember { mutableStateOf("") }
    val p = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val rng = remember { Random() }
    Text("Type what bothers you. Then let it go. It fades away, and the app keeps nothing.", style = MaterialTheme.typography.bodyLarge)
    val f = flying
    if (f != null) {
        Box(Modifier.fillMaxWidth().heightIn(min = 200.dp), contentAlignment = Alignment.Center) {
            Text(f, Modifier.padding(16.dp).graphicsLayer {
                val t = p.value
                alpha = (1f - t).coerceIn(0f, 1f)
                translationY = -t * 260.dp.toPx()
                translationX = sin(t * 7.0).toFloat() * 36.dp.toPx()
                rotationZ = sin(t * 5.0).toFloat() * 8f
                scaleX = 1f - 0.35f * t; scaleY = 1f - 0.35f * t
            }, style = MaterialTheme.typography.titleLarge, maxLines = 6, textAlign = TextAlign.Center, color = tone.Sky)
        }
    } else {
        OutlinedTextField(text, { text = it.take(500) }, Modifier.fillMaxWidth(), minLines = 4, label = { Text("What bothers you?") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        BigButton("Let it go", enabled = text.isNotBlank(), color = tone.Sky) {
            flying = text.trim(); text = ""; kind = ""
            scope.launch {
                p.snapTo(0f); p.animateTo(1f, tween(3200, easing = FastOutSlowInEasing))
                flying = null; kind = LetGo.line(rng)
            }
        }
    }
    if (kind.isNotEmpty() && f == null) AppCard(Modifier.fillMaxWidth()) { Text(kind, style = MaterialTheme.typography.bodyLarge, color = tone.Mint) }
    MindNote("The app does not save what you type. It clears when you let it go.")
    MindCrisis()
}
