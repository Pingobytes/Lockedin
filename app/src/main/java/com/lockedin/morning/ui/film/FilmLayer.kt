package com.lockedin.morning.ui.film

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.VoiceClip
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.CaptionTools
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.ease.Ease
import com.lockedin.morning.learn.film.Film
import com.lockedin.morning.ui.lock.PlayerState
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.make.AddPhoto
import com.lockedin.morning.ui.make.photo
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The extra things of one open video. The player keeps it while the page is open. */
@Stable
internal class FilmState(val id: String) {
    var info by mutableStateOf(Film.info(id))
    var lines by mutableStateOf(emptyList<Workflows.Cue>())
    /** The name of the picture that stays on the screen. */
    var pinned by mutableStateOf(Workflows.local.getString("film.pin.$id", "").orEmpty())
    var beside by mutableStateOf(false)
    var preview by mutableStateOf(-1)
    var word by mutableStateOf("")

    fun save(f: (Film.Info) -> Film.Info) { Film.put(id, f); info = Film.info(id) }
    fun pin(name: String) { pinned = name; Workflows.local.edit().putString("film.pin.$id", name).apply() }
    fun line(t: Double) = Film.now(lines, t, Ease.now.capHold)
    /** The words of the last minute, for a tool next to the video. */
    fun recent(t: Double) = lines.filter { it.sec > t - 60 && it.sec <= t }.joinToString(" ") { it.text }
}

@Composable
internal fun rememberFilm(id: String): FilmState {
    val f = remember(id) { FilmState(id) }
    LaunchedEffect(id) {
        withContext(Dispatchers.IO) {
            runCatching { f.lines = Film.captions(id) }
            runCatching { val n = Film.refresh(id); val l = Film.captions(id); withContext(Dispatchers.Main) { f.info = n; f.lines = l } }
        }
    }
    return f
}

/** Captions, the kept picture and the preview of a chapter. It lies over the video. */
@Composable
internal fun BoxScope.FilmLayer(f: FilmState, state: PlayerState, title: String, channel: String, controls: Boolean) {
    val r = Ease.now
    val rules = remember(channel, f.word) { Film.fixes.load()[channel].orEmpty() }
    if (r.captions && !state.drawn) {
        val line by remember(f, state) { derivedStateOf { f.line(state.current) } }
        line?.let { c ->
            val place = when (r.capPlace) { "Top" -> Alignment.TopCenter; "Left" -> Alignment.CenterStart; "Right" -> Alignment.CenterEnd; else -> Alignment.BottomCenter }
            val side = r.capPlace == "Left" || r.capPlace == "Right"
            FlowRow(Modifier.align(place).safeDrawingPadding().padding(start = 12.dp, end = 12.dp, top = if (r.capPlace == "Top") 84.dp else 12.dp, bottom = if (controls && !side) 250.dp else 28.dp)
                .then(if (side) Modifier.fillMaxWidth(.42f) else Modifier.widthIn(max = 620.dp)).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = r.capShade / 100f)).padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Film.fix(c.text, rules).split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { w ->
                    Text(w, Modifier.clickable(onClickLabel = "Save this word") { state.pause(); f.word = w.trim { !it.isLetterOrDigit() } }, color = Color.White, style = MaterialTheme.typography.bodyLarge.copy(fontSize = r.capSize.sp, lineHeight = (r.capSize * 1.35f).sp))
                }
            }
        }
    }
    val file = f.pinned
    if (file.isNotEmpty()) {
        val b = photo(file)
        var big by remember { mutableStateOf(false) }
        if (b != null) Box(Modifier.align(if (r.capPlace == "Right") Alignment.CenterStart else Alignment.CenterEnd).safeDrawingPadding().padding(10.dp).fillMaxWidth(if (big) .8f else .36f).clip(RoundedCornerShape(12.dp)).background(Color.White)
            .clickable(onClickLabel = if (big) "Make the picture small" else "Make the picture big") { big = !big }) {
            Image(b.asImageBitmap(), "The picture that you keep on the screen", Modifier.fillMaxWidth().heightIn(max = if (big) 460.dp else 190.dp), contentScale = ContentScale.Fit)
        }
    }
    val i = f.preview
    val parts = f.info.parts
    if (i in parts.indices) {
        val goal = remember(i, f.lines) { Film.goal(parts, i, f.lines, state.duration) }
        Panel(Modifier.align(Alignment.Center)) {
            Text(Time.clock(parts[i].sec) + " · " + parts[i].title, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(if (goal.isBlank()) "No goal is known for this chapter. Write one in More tools → Chapters." else "What you learn: $goal", color = Color.White.copy(alpha = .85f))
            Row {
                White("Go there", !App.lock.locking || parts[i].sec <= state.furthest) { state.seek(parts[i].sec.toDouble()); f.preview = -1 }
                White("Close") { f.preview = -1 }
            }
        }
    }
    if (f.word.isNotEmpty()) WordPanel(Modifier.align(Alignment.Center), f, state, title, channel)
}

@Composable
private fun Panel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.padding(20.dp).widthIn(max = 460.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xf0182236)).clickable(enabled = false) {}.padding(16.dp).heightIn(max = 420.dp).verticalScroll(rememberScrollState()), content = content)

@Composable internal fun White(text: String, enabled: Boolean = true, click: () -> Unit) =
    androidx.compose.material3.TextButton(onClick = click, enabled = enabled) { Text(text, color = Color.White.copy(alpha = if (enabled) 1f else .4f)) }

@Composable
private fun WordPanel(modifier: Modifier, f: FilmState, state: PlayerState, title: String, channel: String) {
    val at = state.current.toInt()
    val whole = remember(f.word) { val i = f.lines.indexOfLast { it.sec <= at }; if (i < 0) "" else CaptionTools.join(f.lines, i) }
    val ctx = LocalContext.current
    var right by remember(f.word) { mutableStateOf(f.word) }
    Panel(modifier) {
        Text(f.word, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Text(whole, color = Color.White.copy(alpha = .85f))
        White("Save the word, its sentence and ${Time.clock(at)}") {
            Workflows.local.edit().putString("word.line.${f.id}.t$at.${f.word}", "${f.word} · $title ${Time.clock(at)}\n$whole").apply()
            toast(ctx, "Saved. You find it in Offline check → Language."); f.word = ""
        }
        Text("Is the caption wrong? Correct it one time for all videos of ${channel.ifBlank { "this course" }}.", color = Color.White.copy(alpha = .85f))
        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).padding(4.dp)) { DField("Right word", right, 60) { right = it } }
            White("Correct", right.isNotBlank() && right != f.word) { correct(channel, f.word, right.trim()); f.word = "" } }
        White("Close") { f.word = "" }
    }
}

internal fun correct(channel: String, wrong: String, right: String) { val all = Film.fixes.load(); Film.fixes.save(all + (channel to (all[channel].orEmpty() + (wrong to right)))) }

/** The line of the time with a mark for each chapter. Tap = go there. Hold = see the goal first. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChapterMarks(f: FilmState, state: PlayerState, all: Int) {
    val parts = f.info.parts
    if (parts.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth().height(34.dp)) {
        parts.forEachIndexed { i, c ->
            val open = !App.lock.locking || c.sec <= state.furthest
            Box(Modifier.offset(x = (maxWidth - 34.dp) * (c.sec.toFloat() / all.coerceAtLeast(1)).coerceIn(0f, 1f)).size(34.dp).semantics { contentDescription = "Chapter ${c.title}" }
                .combinedClickable(onLongClickLabel = "See what it teaches", onLongClick = { f.preview = i }) { if (open) state.seek(c.sec.toDouble()) else f.preview = i }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (state.current >= c.sec) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = .75f)))
            }
        }
    }
}

/** Move the thumb left and right. The lower the thumb, the finer the step. One hand is enough. */
@Composable
internal fun FinePad(state: PlayerState) {
    var said by remember { mutableStateOf("") }
    Box(Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = .12f)).semantics { contentDescription = "Fine search. Move left or right. Lower is finer." }.pointerInput(state) {
        awaitEachGesture {
            val d = awaitFirstDown(); d.consume()
            var t = state.current; var x = d.position.x
            drag(d.id) { c ->
                val fine = when { c.position.y < size.height * .34f -> 60.0; c.position.y < size.height * .67f -> 15.0; else -> 3.0 }
                t = (t + (c.position.x - x) / size.width * fine * 4).coerceIn(0.0, state.furthest); x = c.position.x
                said = Time.clock(t.toInt()) + when (fine) { 60.0 -> " · big steps"; 15.0 -> " · small steps"; else -> " · very small steps" }
                c.consume()
            }
            state.seek(t)
        }
    }, contentAlignment = Alignment.Center) { Text(said.ifEmpty { "Move here to search. Lower is finer." }, color = Color.White) }
}

/** Records a question while the video goes on. The mark stays for later. */
@Composable
internal fun AskButton(f: FilmState, state: PlayerState, title: String) {
    val ctx = LocalContext.current
    val v = remember { VoiceClip(ctx.applicationContext) }
    var from by remember { mutableIntStateOf(-1) }
    DisposableEffect(Unit) { onDispose { v.close() } }
    fun end() { val n = v.stop(); if (n == null) toast(ctx, "The question was too short.") else { Film.asks.save((Film.asks.load() + Film.Ask(f.id, title, from, n)).takeLast(200)); toast(ctx, "Question saved at ${Time.clock(from)}") }; from = -1 }
    fun begin() { from = state.current.toInt(); v.record { end() }?.let { toast(ctx, it); from = -1 } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) begin() }
    White(if (from >= 0) "■ Save question" else "● Ask") { if (from >= 0) end() else if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin() else ask.launch(Manifest.permission.RECORD_AUDIO) }
}

/** More tools for the open video. The page of the player shows them below its own buttons. */
@Composable
internal fun FilmTools(f: FilmState, state: PlayerState, title: String, channel: String) {
    var tab by remember { mutableStateOf("") }
    val tabs = listOf("Search", "Chapters", "Captions", "Picture", "Quiet parts", "Examples", "Numbers", "Lost")
    FlowRow { tabs.forEach { White((if (it == tab) "• " else "") + it) { tab = if (it == tab) "" else it } }; if (!App.lock.locking) White(if (f.beside) "• Exercise next to it" else "Exercise next to it") { f.beside = !f.beside } }
    fun jump(sec: Int) = state.seek(minOf(sec.toDouble(), if (App.lock.locking) state.furthest else Double.MAX_VALUE))
    Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
        when (tab) {
            "Search" -> FinePad(state)
            "Chapters" -> {
                val l = f.info.parts
                if (l.isEmpty()) Gray("The creator gave no chapters. Write your own.")
                l.forEach { c -> White(Time.clock(c.sec) + " · " + c.title) { jump(c.sec) } }
                var text by remember(f.info.own) { mutableStateOf(Film.text(l)) }
                Paper { DField("One chapter on each line: 2:05 Title | goal", text, 6000) { text = it } }
                Row { White("Add this place") { text = (text.lines().filter { it.isNotBlank() } + "${Time.clock(state.current.toInt())} New chapter").joinToString("\n") }
                    White("Save as mine") { f.save { i -> i.copy(own = Film.read(text).ifEmpty { null }) } }
                    if (f.info.own != null) White("Use the chapters of the creator") { f.save { it.copy(own = null) } } }
            }
            "Captions" -> {
                val r = Ease.now
                White(if (r.captions) "✓ Captions of LockedIn over the video" else "○ Captions of LockedIn over the video") { Ease.set(r.copy(captions = !r.captions)) }
                Row { listOf("Bottom", "Top", "Left", "Right").forEach { p -> White((if (r.capPlace == p) "• " else "") + p) { Ease.set(r.copy(capPlace = p)) } } }
                Row { White("Size −") { Ease.set(r.copy(capSize = (r.capSize - 2).coerceAtLeast(12))) }; White("Size +") { Ease.set(r.copy(capSize = (r.capSize + 2).coerceAtMost(40))) }
                    White("Lighter") { Ease.set(r.copy(capShade = (r.capShade - 15).coerceAtLeast(0))) }; White("Darker") { Ease.set(r.copy(capShade = (r.capShade + 15).coerceAtMost(100))) } }
                Row { White("Stays shorter") { Ease.set(r.copy(capHold = (r.capHold - 1).coerceAtLeast(0))) }; White("Stays longer") { Ease.set(r.copy(capHold = (r.capHold + 1).coerceAtMost(30))) }; Gray("${r.capHold} s in silence") }
                when (f.info.auto) {
                    true -> { Gray("A machine wrote these captions. Check these words. Tap a word when it is right.")
                        FlowRow { remember(f.lines) { Film.doubtful(f.lines) }.filter { it !in f.info.sure }.forEach { w -> White(w) { f.save { it.copy(sure = it.sure + w) } } } } }
                    false -> Gray("A person wrote these captions.")
                    null -> Gray("The app does not know who wrote the captions.")
                }
            }
            "Picture" -> {
                Gray("Keep a diagram on the screen while you listen to the next part.")
                if (f.pinned.isEmpty()) Paper { AddPhoto("Choose a picture") { f.pin(it) } } else White("Remove the picture from the screen") { f.pin("") }
            }
            "Quiet parts" -> { val l = remember(f.lines, state.duration) { Film.silent(f.lines, state.duration) }
                Gray(if (l.isEmpty()) "No part without speech for 6 seconds or more." else "The teacher says nothing here. The picture may show the example.")
                l.forEach { (s, n) -> White("${Time.clock(s)} · $n seconds") { jump(s) } } }
            "Examples" -> { val l = remember(f.lines, state.current.toInt() / 5) { Film.examples(f.lines, state.current.toInt()) }
                Gray("${l.size} different examples are still ahead."); l.forEach { White("${Time.clock(it.sec)} · ${it.text.take(70)}") { jump(it.sec) } } }
            "Numbers" -> Numbers(f, ::jump)
            "Lost" -> {
                White("I lost the argument here") {
                    val cues = Workflows.lines(f.id); val i = cues.indexOfLast { it.sec in 0..state.current.toInt() }
                    if (i >= 0) { val whole = f.lines.indexOfLast { it.sec <= state.current }.let { if (it < 0) "" else CaptionTools.join(f.lines, it) }
                        Workflows.local.edit().putBoolean("lost.line.${f.id}.$i", true).putString("lost.said.${f.id}.${state.current.toInt()}", whole).apply(); f.save { it.copy(title = title, channel = channel) } }
                }
                val said = Workflows.local.all.filterKeys { it.startsWith("lost.said.${f.id}.") }.mapNotNull { (k, v) -> k.substringAfterLast('.').toIntOrNull()?.to(v.toString()) }.sortedBy { it.first }
                said.forEach { (s, t) -> White("${Time.clock(s)} · $t") { jump(s) } }
            }
        }
    }
}

@Composable internal fun Gray(text: String) = Text(text, color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium)
@Composable private fun Paper(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(6.dp), content = content)

@Composable
private fun Numbers(f: FilmState, jump: (Int) -> Unit) {
    val drawn = remember(f.id) { runCatching { drawnClash(f.id) }.getOrDefault(emptyList()) }
    drawn.forEach { (s, t) -> White("${Time.clock(s)} · $t") { jump(s) } }
    val l = remember(f.lines) { Film.risky(f.lines) }
    if (l.isEmpty() && drawn.isEmpty()) Gray("No number looks unclear.")
    var at by remember { mutableIntStateOf(-1) }
    l.forEachIndexed { i, (c, why) ->
        White("${Time.clock(c.sec)} · $why") { at = if (at == i) -1 else i; jump(c.sec) }
        if (at == i) {
            var shown by remember(i) { mutableStateOf("") }
            Gray(c.text); Paper { DField("What does the screen show? For example 5 km", shown, 60) { shown = it } }
            if (shown.isNotBlank()) Gray(Film.clash(c.text, shown).ifEmpty { "No problem found." })
        }
    }
}

/** Lessons that the app draws: compares the spoken numbers with the labels of the picture. */
private fun drawnClash(id: String): List<Pair<Int, String>> {
    if (!com.lockedin.morning.learn.Toons.isToon(id)) return emptyList()
    var from = 0L
    return com.lockedin.morning.learn.Toons.of(id).flatMap { l ->
        val start = from; from += l.ms
        l.says.mapNotNull { s -> Film.clash(s.text, com.lockedin.morning.learn.ease.Parts.of(l, s.at + s.ms - 60).joinToString(" · ") { it.name }).takeIf { it.isNotEmpty() }?.let { ((start + s.at) / 1000).toInt() to it } }
    }
}
