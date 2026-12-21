package com.lockedin.morning.ui.main

import android.content.ClipboardManager
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.learn.FastRead
import com.lockedin.morning.learn.Notes
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Tall
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.text.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** A page of lines that runs into one bright word. */
@Composable
private fun ReadArt() {
    val line = extra.muted
    val focus = tone.Flame
    val guide = tone.Sky
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        val mid = size.width / 2
        val y = size.height / 2
        for (i in 0..3) {
            val from = 8.dp.toPx() + (i % 2) * 14.dp.toPx()
            val at = 22.dp.toPx() * (i + 1)
            drawLine(line.copy(alpha = 0.45f), Offset(from, at), Offset(mid - 70.dp.toPx() - (i % 3) * 8.dp.toPx(), at), 6.dp.toPx(), StrokeCap.Round)
            drawLine(line.copy(alpha = 0.2f), Offset(mid + 96.dp.toPx(), at), Offset(size.width - 8.dp.toPx() - (i % 3) * 12.dp.toPx(), at), 6.dp.toPx(), StrokeCap.Round)
        }
        drawRoundRect(line, Offset(mid - 40.dp.toPx(), y - 8.dp.toPx()), Size(30.dp.toPx(), 16.dp.toPx()), CornerRadius(8.dp.toPx()))
        drawRoundRect(focus, Offset(mid - 4.dp.toPx(), y - 12.dp.toPx()), Size(14.dp.toPx(), 24.dp.toPx()), CornerRadius(5.dp.toPx()))
        drawRoundRect(line, Offset(mid + 16.dp.toPx(), y - 8.dp.toPx()), Size(58.dp.toPx(), 16.dp.toPx()), CornerRadius(8.dp.toPx()))
        for (dy in listOf(-1, 1)) drawLine(guide, Offset(mid + 3.dp.toPx(), y + dy * 24.dp.toPx()), Offset(mid + 3.dp.toPx(), y + dy * 40.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
fun FastReadScreen(onBack: () -> Unit) {
    var reading by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = reading) { reading = false }
    GrowPage("Fast reader", { if (reading) reading = false else onBack() }) { pad ->
        val page = Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 20.dp)
        if (reading) Player(page) { reading = false } else Input(page) { reading = true }
    }
}

@Composable
private fun Input(modifier: Modifier, onStart: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf(App.settings.readerText) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val notes by produceState(emptyList<Pair<String, String>>()) {
        value = App.db.videos().doneNow().mapNotNull { v ->
            val t = v.notes.ifBlank { if (Notes.isNote(v.id)) "${v.summary}\n\n${v.takeaways}" else "" }.trim()
            if (t.length >= 80) v.title to t else null
        }.take(30)
    }
    fun use(t: String) { text = t.take(FastRead.MAX_TEXT); error = null }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true; error = null
            scope.launch {
                try { use(Notes.fromPdf(ctx, uri).text) }
                catch (x: kotlinx.coroutines.CancellationException) { throw x }
                catch (x: Exception) { error = x.message ?: "The PDF did not open." }
                finally { busy = false }
            }
        }
    }
    Column(modifier) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReadArt()
            Text("Read one word at a time", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(text, { use(it) }, Modifier.fillMaxWidth().heightIn(min = 130.dp, max = 220.dp), label = { Text("Paste or type your text") })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("Paste", Modifier.weight(1f)) {
                    val clip = ctx.getSystemService(ClipboardManager::class.java)?.primaryClip
                    val t = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(ctx)?.toString().orEmpty() else ""
                    if (t.isBlank()) error = "There is no text to paste. Copy some text first." else use(t)
                }
                GhostButton("Open a PDF", Modifier.weight(1f)) { if (!busy) pdf.launch(arrayOf("application/pdf")) }
            }
            if (busy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp); Text("Reading the PDF…", modifier = Modifier.padding(start = 12.dp))
            }
            error?.let { Text(it, color = tone.Rose) }
            if (notes.isNotEmpty()) SectionTitle("Read your notes again")
            notes.forEach { (title, body) ->
                AppCard(Modifier.fillMaxWidth(), onClick = { use(body) }) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val same = text == App.settings.readerText && App.settings.readerAt > 0
        BigButton(if (same) "Continue reading" else "Start reading", Modifier.padding(vertical = 12.dp), enabled = !busy && text.any { it.isLetterOrDigit() }) {
            if (text != App.settings.readerText) { App.settings.readerText = text; App.settings.readerAt = 0 }
            onStart()
        }
    }
}

@Composable
private fun Player(modifier: Modifier, onDone: () -> Unit) {
    val tokens = remember { FastRead.split(App.settings.readerText) }
    val mean = remember(tokens) { FastRead.meanWeight(tokens) }
    if (tokens.isEmpty()) {
        Column(modifier) { Text("There are no words in this text."); GhostButton("Back", onClick = onDone) }
        return
    }
    var at by rememberSaveable { mutableStateOf(App.settings.readerAt.coerceIn(0, tokens.lastIndex)) }
    var wpm by rememberSaveable { mutableStateOf(App.settings.readerWpm.coerceIn(FastRead.MIN_WPM, FastRead.MAX_WPM)) }
    var playing by remember { mutableStateOf(false) }
    var ended by rememberSaveable { mutableStateOf(false) }
    var words by rememberSaveable { mutableStateOf(0) }
    var spent by rememberSaveable { mutableStateOf(0L) }

    val view = LocalView.current
    DisposableEffect(playing) { view.keepScreenOn = playing; onDispose { view.keepScreenOn = false } }
    DisposableEffect(Unit) { onDispose { App.settings.readerAt = if (ended) 0 else at } }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(playing, owner) {
        if (!playing) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var since = 0
            var last = SystemClock.elapsedRealtime()
            try {
                while (playing) {
                    delay(FastRead.millis(tokens[at], wpm, mean, since++))
                    val now = SystemClock.elapsedRealtime()
                    spent += now - last; last = now
                    words++
                    if (at < tokens.lastIndex) at++ else { ended = true; playing = false }
                }
            } finally {
                App.settings.readerAt = if (ended) 0 else at
            }
        }
    }

    if (ended) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReadArt()
            Text("$words words", style = MaterialTheme.typography.displayMedium, color = tone.Mint)
            val min = (spent / 60_000.0).roundToInt()
            Text(if (min < 1) "In less than 1 minute." else "In $min ${if (min == 1) "minute" else "minutes"}.", style = MaterialTheme.typography.titleMedium)
            Text("Fast reading helps you to go through easy text. For hard text, slow down.", color = extra.muted, textAlign = TextAlign.Center)
            BigButton("Read again") { at = 0; words = 0; spent = 0; ended = false }
            GhostButton("Done", onClick = onDone)
        }
        return
    }

    fun toggle() { playing = !playing }
    Column(modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val measure = rememberTextMeasurer()
        val ink = MaterialTheme.colorScheme.onSurface
        val flame = tone.Flame
        val guide = extra.muted
        val big = MaterialTheme.typography.displayMedium.copy(fontFamily = Tall, fontSize = 52.sp, lineHeight = 64.sp, color = ink)
        val word = tokens[at].text
        Canvas(
            Modifier.fillMaxWidth().height(170.dp).clickable(onClickLabel = if (playing) "Pause" else "Play") { toggle() }
                .semantics { contentDescription = word },
        ) {
            val i = FastRead.focus(word)
            val end = if (word[i].isHighSurrogate() && i + 1 < word.length) i + 2 else i + 1
            val t = measure.measure(buildAnnotatedString {
                append(word.substring(0, i))
                withStyle(SpanStyle(color = flame)) { append(word.substring(i, end)) }
                append(word.substring(end))
            }, big, softWrap = false, maxLines = 1)
            // The focus letter is always at this x. A wide word gets smaller around it.
            val x = size.width * 0.4f
            val mid = t.getBoundingBox(i).center.x
            val y = size.height / 2
            val s = minOf(1f, x / mid.coerceAtLeast(1f), (size.width - x) / (t.size.width - mid).coerceAtLeast(1f))
            for (d in listOf(-1, 1)) {
                drawLine(guide.copy(alpha = 0.5f), Offset(0f, y + d * 70.dp.toPx()), Offset(size.width, y + d * 70.dp.toPx()), 1.dp.toPx())
                drawLine(flame, Offset(x, y + d * 70.dp.toPx()), Offset(x, y + d * 54.dp.toPx()), 2.dp.toPx())
            }
            scale(s, s, Offset(x, y)) { drawText(t, topLeft = Offset(x - mid, y - t.size.height / 2f)) }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 96.dp), contentAlignment = Alignment.Center) {
            if (!playing) {
                val mark = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                val around = FastRead.sentence(tokens, at)
                BasicText(buildAnnotatedString {
                    for (k in around) {
                        if (k == at) withStyle(SpanStyle(background = mark)) { append(tokens[k].text) } else append(tokens[k].text)
                        append(' ')
                    }
                }, style = MaterialTheme.typography.bodyLarge.copy(color = ink, textAlign = TextAlign.Center))
            }
        }
        Bar((at + 1f) / tokens.size)
        val left = FastRead.minutesLeft(tokens.size, at, wpm)
        Text("$left ${if (left == 1) "minute" else "minutes"} left", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GhostButton("Back 10", Modifier.weight(1f)) { at = maxOf(0, at - 10) }
            BigButton(if (playing) "Pause" else "Play", Modifier.weight(1f)) { toggle() }
            GhostButton("Skip 10", Modifier.weight(1f)) { at = minOf(tokens.lastIndex, at + 10) }
        }
        Text("$wpm words a minute", style = MaterialTheme.typography.titleMedium)
        Slider(
            wpm.toFloat(), { wpm = (it / 25).roundToInt() * 25 },
            Modifier.fillMaxWidth().semantics { contentDescription = "Speed" },
            valueRange = FastRead.MIN_WPM.toFloat()..FastRead.MAX_WPM.toFloat(), steps = 23,
            onValueChangeFinished = { App.settings.readerWpm = wpm },
        )
    }
}
