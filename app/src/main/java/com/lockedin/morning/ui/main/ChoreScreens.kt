package com.lockedin.morning.ui.main

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Chores
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay

/** A house. With a low [tidy] it has a cobweb, clutter and a dull window. Each done chore takes some of that away. */
@Composable
private fun HouseArt(tidy: Float) {
    val t by animateFloatAsState(tidy.coerceIn(0f, 1f), tween(800), label = "tidy")
    val ink = MaterialTheme.colorScheme.onSurface
    val wall = tone.Sky.copy(alpha = 0.18f)
    val roof = tone.Flame
    val light = tone.Gold
    val grime = extra.muted
    val green = tone.Mint
    val clutter = listOf(tone.Rose, tone.Iris, tone.Gold, tone.Sky, tone.Mint, tone.Flame)
    Canvas(Modifier.fillMaxWidth().height(190.dp).semantics { contentDescription = "A house, ${(tidy * 100).toInt()} percent tidy" }) {
        val u = minOf(size.width / 220f, size.height / 150f)
        val left = (size.width - 220 * u) / 2
        fun at(x: Float, y: Float) = Offset(left + x * u, y * u)
        fun path(vararg p: Pair<Float, Float>) = Path().apply {
            moveTo(at(p[0].first, p[0].second).x, at(p[0].first, p[0].second).y)
            p.drop(1).forEach { lineTo(at(it.first, it.second).x, at(it.first, it.second).y) }
        }
        val line = Stroke(3.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(grime, at(8f, 138f), at(212f, 138f), 3f * u, StrokeCap.Round)
        drawRect(wall, at(50f, 62f), Size(120f * u, 76f * u))
        drawRect(ink, at(50f, 62f), Size(120f * u, 76f * u), style = line)
        val top = path(38f to 66f, 110f to 12f, 182f to 66f).apply { close() }
        drawPath(top, roof)
        drawPath(top, ink, style = line)
        // Door and window. The window gets brighter as the house gets tidier.
        drawRoundRect(ink, at(98f, 96f), Size(26f * u, 42f * u), CornerRadius(4f * u), style = line)
        drawCircle(ink, 2.5f * u, at(118f, 118f))
        for (x in listOf(62f, 134f)) {
            drawRect(grime.copy(alpha = 0.25f), at(x, 78f), Size(24f * u, 24f * u))
            drawRect(light.copy(alpha = t), at(x, 78f), Size(24f * u, 24f * u))
            drawRect(ink, at(x, 78f), Size(24f * u, 24f * u), style = line)
            drawLine(ink, at(x + 12f, 78f), at(x + 12f, 102f), 2f * u)
            drawLine(ink, at(x, 90f), at(x + 24f, 90f), 2f * u)
        }
        // Six things on the ground: they go one by one.
        val things = 6 - (t * 6).toInt()
        val spots = listOf(20f to 130f, 190f to 131f, 36f to 133f, 176f to 133f, 76f to 133f, 148f to 133f)
        spots.take(things).forEachIndexed { i, (x, y) ->
            if (i % 2 == 0) drawPath(path(x - 9 to y + 5, x - 4 to y - 7, x + 5 to y - 3, x + 9 to y + 5).apply { close() }, clutter[i])
            else drawRoundRect(clutter[i], at(x - 7, y - 6), Size(14f * u, 11f * u), CornerRadius(2f * u))
        }
        if (t < 0.5f) {
            // A cobweb under the roof.
            val web = grime.copy(alpha = 1f - t * 2)
            for (e in listOf(170f to 92f, 190f to 84f, 196f to 68f)) drawLine(web, at(170f, 63f), at(e.first, e.second), 1.5f * u)
            drawPath(path(170f to 82f, 182f to 76f, 186f to 65f), web, style = Stroke(1.5f * u))
        }
        if (t > 0.75f) {
            // A tidy house gets a plant.
            drawLine(green, at(196f, 138f), at(196f, 112f), 3f * u, StrokeCap.Round)
            drawCircle(green, 8f * u, at(196f, 108f))
            drawCircle(green, 6f * u, at(188f, 120f))
            drawCircle(green, 6f * u, at(204f, 122f))
        }
        if (t >= 1f) for ((x, y) in listOf(30f to 36f, 186f to 24f, 58f to 18f)) {
            drawLine(light, at(x - 7, y), at(x + 7, y), 3f * u, StrokeCap.Round)
            drawLine(light, at(x, y - 7), at(x, y + 7), 3f * u, StrokeCap.Round)
        }
    }
}

private fun every(days: Int) = Chores.EVERY.firstOrNull { it.first == days }?.second ?: "$days days"

private fun status(c: Chores.Chore, today: java.time.LocalDate): String {
    val late = c.late(today)
    val often = every(c.every)
    return when {
        late > 1 -> "$often · $late days late"
        late == 1L -> "$often · 1 day late"
        late == 0L -> "$often · due today"
        late == -1L -> "$often · due tomorrow"
        else -> "$often · due in ${-late} days"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoresScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Chores", onBack) {
    rememberNow(60_000)
    val all = watch { Chores.all() }
    val notify = watch { App.settings.choreNotify }
    val today = Time.todayDate()
    val due = Chores.due(all, today)
    val done = all.filter { it.doneOn(today) }
    val later = all.filter { !it.due(today) && !it.doneOn(today) }.sortedByDescending { it.late(today) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableIntStateOf(7) }

    HouseArt(if (all.isEmpty()) 0.6f else Chores.tidiness(all, today))
    Text(when {
        all.isEmpty() -> "Add your first chore"
        due.isEmpty() -> "All done for today"
        due.size == 1 -> "1 chore due today"
        else -> "${due.size} chores due today"
    }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    if (due.isNotEmpty()) BigButton("Ten minute tidy") { onOpen("tidy") }
    if (due.isNotEmpty()) Group {
        due.forEachIndexed { i, c ->
            if (i > 0) GroupLine(16.dp)
            LineRow(null, c.name, status(c, today), end = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { Chores.done(c.id) }) { Text("Done") }
                    IconButton(onClick = { Chores.change { Chores.remove(it, c.id) } }) { Icon(Icons.Rounded.Close, "Remove ${c.name}", tint = extra.muted) }
                }
            })
        }
    }
    if (adding || all.isEmpty()) {
        OutlinedTextField(name, { name = it.replace("\n", "").take(Chores.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Chore") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        Text("How often", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Chores.EVERY.forEach { (d, label) -> SelectChip(label, days == d) { days = d } }
        }
        BigButton("Save chore", enabled = name.isNotBlank() && all.size < Chores.MAX) { Chores.add(name, days); name = ""; adding = false }
        if (all.isNotEmpty()) GhostButton("Cancel") { adding = false }
    } else GhostButton("Add a chore") { adding = true }
    val ideas = Chores.IDEAS.filter { (n, _) -> all.none { it.name.equals(n, ignoreCase = true) } }
    if ((adding || all.isEmpty()) && ideas.isNotEmpty()) {
        Text("Or tap an idea", color = extra.muted, modifier = Modifier.fillMaxWidth())
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ideas.forEach { (n, d) -> SelectChip(n, false) { Chores.add(n, d); adding = true } }
        }
    }
    NoticeRow("Daily chore notice", "Once a day, never during a lock.", notify) { App.settings.choreNotify = it }
    if (done.isNotEmpty()) {
        SectionTitle("Done today")
        Group {
            done.forEachIndexed { i, c ->
                if (i > 0) GroupLine(16.dp)
                LineRow(null, c.name, faded = true, end = { TextButton(onClick = { Chores.change { Chores.undo(it, c.id, Time.todayDate()) } }) { Text("Undo") } })
            }
        }
    }
    if (later.isNotEmpty()) {
        SectionTitle("Later")
        Group {
            later.forEachIndexed { i, c ->
                if (i > 0) GroupLine(16.dp)
                LineRow(null, c.name, status(c, today), end = { IconButton(onClick = { Chores.change { Chores.remove(it, c.id) } }) { Icon(Icons.Rounded.Close, "Remove ${c.name}", tint = extra.muted) } })
            }
        }
    }
}

// ------------------------------------------------------------------ ten minute tidy

/** Kept while the app lives, so that a look at another page does not lose the timer. [end] is on the elapsedRealtime clock. */
private var tidyEnd by mutableLongStateOf(0L)
private var skipped by mutableStateOf(listOf<Long>())

@Composable
fun TidyScreen(onBack: () -> Unit) = LifePage("Ten minute tidy", onBack) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val all = watch { Chores.all() }
    var now by remember { mutableLongStateOf(Time.elapsed()) }
    val started = tidyEnd != 0L
    val left = if (started) (tidyEnd - now).coerceAtLeast(0) else Chores.TIDY_MS
    val going = started && left > 0
    val today = Time.todayDate()
    val c = Chores.next(all, today, skipped)

    DisposableEffect(going) { view.keepScreenOn = going; onDispose { view.keepScreenOn = false } }
    LaunchedEffect(tidyEnd) {
        now = Time.elapsed()
        if (tidyEnd <= now) return@LaunchedEffect
        while (now < tidyEnd) { delay(200); now = Time.elapsed() }
        val beeper = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, if (com.lockedin.morning.core.Practice.on) 0 else 90) }.getOrNull()
        Haptics.notice(ctx); com.lockedin.morning.core.Cue.play("Timer ends")
        runCatching { beeper?.startTone(ToneGenerator.TONE_PROP_ACK, 500); delay(700) }
        beeper?.release()
    }

    HouseArt(Chores.tidiness(all, today))
    Ring(left.toFloat() / Chores.TIDY_MS, Modifier.size(180.dp), color = tone.Mint, stroke = 14.dp) {
        Text(Time.clock(((left + 999) / 1000).toInt()), style = MaterialTheme.typography.displayMedium)
    }
    when {
        c == null -> {
            Text("Nothing is due. Nice work.", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            BigButton("Finish") { tidyEnd = 0; skipped = emptyList(); onBack() }
        }
        started && left == 0L -> {
            Text("Time is up", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            BigButton("Finish") { tidyEnd = 0; skipped = emptyList(); onBack() }
        }
        else -> {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (started) "Now" else "First", color = extra.muted)
                    Text(c.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                }
            }
            if (!started) BigButton("Start 10 minutes") { skipped = emptyList(); tidyEnd = Time.elapsed() + Chores.TIDY_MS }
            else {
                BigButton("Done") { Chores.done(c.id) }
                GhostButton("Skip") { skipped = skipped - c.id + c.id }
                TextButton(onClick = { tidyEnd = 0; skipped = emptyList() }) { Text("Stop") }
            }
        }
    }
}
