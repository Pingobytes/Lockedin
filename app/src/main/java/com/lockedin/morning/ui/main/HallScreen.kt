package com.lockedin.morning.ui.main

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Dnd
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.GuardService
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Hall
import com.lockedin.morning.learn.Paper
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.lock.WallClock
import com.lockedin.morning.ui.lock.rememberStudyStart
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** A row that opens the exam hall. */
@Composable
fun HallRow(onOpen: () -> Unit) = Group {
    LineRow(Icons.Rounded.Schedule, "Exam hall", "Practise a paper under real exam conditions", onClick = onOpen, end = { More() })
}

/** Set up an exam hall session. [id] = the exam, or empty. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HallScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Exam hall", onBack) { pad ->
    val ctx = LocalContext.current
    val s = App.settings
    val start = rememberStudyStart()
    val on = watch(App.lock) { App.lock.studyOn }
    val exams = watch { Exams.coming() }
    var subject by rememberSaveable { mutableStateOf(Exams.byId(id)?.key ?: chosenSubject()) }
    var minutes by rememberSaveable { mutableStateOf(s.hallMin) }
    var custom by rememberSaveable { mutableStateOf(if (s.hallMin in Hall.LENGTHS) "" else "${s.hallMin}") }
    var read by rememberSaveable { mutableStateOf(s.hallReadMin) }
    val length = if (custom.isEmpty()) minutes else custom.toIntOrNull() ?: 0
    val ok = length in Hall.MIN_MINUTES..Hall.MAX_MINUTES
    val log = watch(App.lock) { App.lock.hallLog }
    Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val now = java.time.LocalTime.now(Time.zone())
            WallClock(now.toSecondOfDay(), if (ok) (now.hour * 60 + now.minute + length + read) % 1440 else null, Modifier.size(180.dp))
            Spacer(Modifier.height(12.dp))
            Text("The phone locks and stays quiet for the whole paper. There is no pause and no break.", color = extra.muted, textAlign = TextAlign.Center)
        }
        if (log.isNotEmpty()) { Spacer(Modifier.height(16.dp)); HallLog(onMistakes = { onOpen("mistakes/$it") }) }
        if (on) {
            Spacer(Modifier.height(20.dp))
            BigButton("Back to your session") { Guard.open(ctx, Guard.SCREEN_STUDY) }
            return@Column
        }
        SectionTitle("Exam or subject")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val keys = (listOf(subject).filter { Exams.byKey(it) != null } + exams.map { it.key } + Study.SUBJECTS +
                s.studySubjects.split("\n").filter { it.isNotBlank() }).distinct()
            keys.forEach { k -> SelectChip(Exams.byKey(k)?.let { "${Exams.EMOJI} ${it.title}" } ?: Study.label(k), k == subject) { subject = k } }
        }
        SectionTitle("Writing time")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hall.LENGTHS.forEach { m -> SelectChip("$m min", custom.isEmpty() && minutes == m) { minutes = m; custom = "" } }
        }
        OutlinedTextField(custom, { custom = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth().padding(top = 10.dp), singleLine = true,
            label = { Text("Other length in minutes") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = !ok,
            supportingText = { Text("${Hall.MIN_MINUTES} to ${Hall.MAX_MINUTES}") })
        SectionTitle("Reading time")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hall.READING.forEach { m -> SelectChip(if (m == 0) "None" else "$m min", read == m) { read = m } }
        }
        Spacer(Modifier.height(20.dp))
        var dnd by remember { mutableStateOf(Dnd.allowed()) }
        androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { dnd = Dnd.allowed(); kotlinx.coroutines.delay(1000) } }
        Text(if (dnd) "Do Not Disturb turns on for the session." else "Do Not Disturb is not allowed yet, so notifications can still make a sound.",
            style = MaterialTheme.typography.bodySmall, color = extra.muted)
        if (!dnd) GhostButton("Allow Do Not Disturb", Modifier.padding(top = 8.dp)) { Dnd.ask(ctx) }
        Spacer(Modifier.height(16.dp))
        BigButton("Enter the exam hall", enabled = ok) {
            s.hallMin = length; s.hallReadMin = read
            start(Study.HALL, subject, length * 60, readSec = read * 60)
        }
        Text(if (GuardService.isRunning()) "You can still use Phone, Alarms, Emergency and Hold to exit." else "The accessibility service is off, so your phone is not locked. The clock still works.",
            style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 8.dp))
    }
}

/** After an exam hall session: save the past paper score of the exam, or log mistakes. */
@Composable
fun HallLog(onMistakes: (String) -> Unit) {
    val pending = watch(App.lock) { App.lock.hallLog }
    val e = remember(pending) { Exams.byId(pending.substringBefore('|')) } ?: return
    val parts = pending.split('|')
    val mins = parts.getOrNull(1)?.toIntOrNull() ?: 0
    // The third part is the saved percent, so that one paper is not saved two times.
    val saved = parts.getOrNull(2)
    var score by rememberSaveable(pending) { mutableStateOf("") }
    var outOf by rememberSaveable(pending) { mutableStateOf("") }
    val n = score.toIntOrNull(); val of = outOf.toIntOrNull()
    val ok = n != null && of != null && of in Paper.MIN_MARKS..Paper.MAX_MARKS && n in 0..of
    AppCard(Modifier.fillMaxWidth()) {
        if (saved == null) {
            Text("Mark your ${e.title} paper", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(score, { score = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), singleLine = true, label = { Text("Score") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = n != null && of != null && n > of)
                OutlinedTextField(outOf, { outOf = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), singleLine = true, label = { Text("Out of") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = of != null && of !in Paper.MIN_MARKS..Paper.MAX_MARKS)
            }
            Spacer(Modifier.height(10.dp))
            BigButton("Save the score", enabled = ok, height = 50.dp) {
                Paper.save(e.id, Paper.Attempt(Time.today(), mins, n!!, of!!))
                Progress.log("study", "Past paper: $n of $of in $mins min", e.title)
                App.lock.hallLog = "$pending|${Paper.percent(n, of)}"
            }
        } else Text("Saved: $saved%", style = MaterialTheme.typography.titleMedium, color = tone.Mint)
        Spacer(Modifier.height(8.dp))
        GhostButton("Log mistakes") { if (saved != null) App.lock.hallLog = ""; onMistakes(e.id) }
        GhostButton(if (saved == null) "Not now" else "Close", Modifier.padding(top = 8.dp), color = extra.muted) { App.lock.hallLog = "" }
    }
}

/** From the lock screen: open the mistake notebook of an exam in the app. */
internal fun openMistakes(ctx: android.content.Context, id: String) {
    ctx.startActivity(Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "mistakes/$id").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
