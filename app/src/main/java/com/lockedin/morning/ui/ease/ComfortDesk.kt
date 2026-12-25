package com.lockedin.morning.ui.ease

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Cue
import com.lockedin.morning.core.Reader
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.ease.Ease
import com.lockedin.morning.ui.focus.Bars
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.main.QuizChoices
import com.lockedin.morning.ui.puzzle.Fine

@Composable
internal fun ComfortDesk() {
    val r = Ease.now
    fun put(f: Ease.Rules.() -> Ease.Rules) = Ease.set(Ease.now.f())
    var tab by rememberSaveable { mutableStateOf("Read") }
    DText("These settings change all pages of the app. A change works at once.")
    Choices(listOf("Read", "Tap and focus", "Sound and touch", "Voice", "Movement", "Thumb", "Layers", "Check a page", "Tables"), tab) { tab = it }
    when (tab) {
        "Read" -> {
            Fine("Text size in this app", r.text / 10, 8, 18, "0%") { put { copy(text = it * 10) } }
            Fine("Size of formulas", r.maths / 10, 8, 20, "0%") { put { copy(maths = it * 10) } }
            com.lockedin.morning.ui.theme.Text("Example: the area is A = πr² and E = mc².", style = MaterialTheme.typography.titleMedium)
            Tick("Reading ruler that follows your finger", r.ruler) { put { copy(ruler = it) } }
            if (r.ruler) Fine("Height of the ruler", r.band, 1, 6, " lines") { put { copy(band = it) } }
            Tick("Simple words in instructions. Subject words stay.", r.plain) { put { copy(plain = it) } }
            if (r.plain) { var t by rememberSaveable { mutableStateOf(r.terms.joinToString()) }; DField("Words that must stay as they are, with commas", t, 400) { v -> t = v; put { copy(terms = v.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()) } }; DText("Example: evaluate the hypothesis and justify your answer.") }
            Tick("Patterns in charts, not only colours", r.patterns) { put { copy(patterns = it) } }
            if (r.patterns) Bars(listOf(Triple("Maths", 5f, "5 h"), Triple("Biology", 3f, "3 h"), Triple("History", 4f, "4 h")))
            Tick("A bar with actions when you select text", r.dock) { put { copy(dock = it) } }
        }
        "Tap and focus" -> {
            Fine("Wait before the next answer tap", r.tapWait / 100, 0, 20, " tenths of a second") { put { copy(tapWait = it * 100) } }
            DText("A quick double tap cannot answer the next question by accident.")
            Tick("Go to the explanation after an answer", r.follow) { put { copy(follow = it) } }
            Tick("Strong line around the part with the keyboard focus", r.outline) { put { copy(outline = it) } }
            Tick("Drag and draw with taps", r.steps) { put { copy(steps = it) } }
            if (r.steps) DText("Each page gets the button “Drag with taps”. Tap the start, tap the end, then tap Go.")
            Tick("Tour with one switch before a new exercise", r.tour) { put { copy(tour = it) } }
            DText("With a keyboard: Ctrl + H presses the hint button of a page. Tab and Enter work on all pages. For one switch, use Switch Access in the Android settings.")
            Head("Try it")
            var n by remember { mutableIntStateOf(0) }; var pick by remember(n) { mutableStateOf<Int?>(null) }
            val q = listOf(Ai.Mcq("Which one is a planet?", listOf("Mars", "The Moon", "The Sun"), 0, "Mars goes around the Sun.", ""), Ai.Mcq("Evaluate 6 + 4 = ?", listOf("8", "10", "12"), 1, "6 and 4 make 10.", ""))[n % 2]
            QuizChoices(q, pick) { pick = it }
            if (pick != null) Link("Next question") { n++ }
        }
        "Sound and touch" -> {
            DText("Choose what comes with each sound. The sound itself does not change.")
            Ease.SOUNDS.forEach { s ->
                Head(s)
                Choices(listOf("Only sound", "Vibrate", "Light", "Both"), when (r.cues[s]) { "vibrate" -> "Vibrate"; "light" -> "Light"; "both" -> "Both"; else -> "Only sound" }) { c -> put { copy(cues = if (c == "Only sound") cues - s else cues + (s to c.lowercase())) }; Cue.play(s) }
            }
            Tick("A different vibration for each stage of a lesson", r.stages) { put { copy(stages = it) } }
            if (r.stages) Row { listOf("Video", "Quiz", "Explain", "Done").forEach { s -> Link(s) { Cue.feel(s) } } }
        }
        "Voice" -> {
            var w by rememberSaveable { mutableStateOf("") }; var s by rememberSaveable { mutableStateOf("") }
            val ctx = LocalContext.current; val voice = remember { Reader(ctx.applicationContext) }
            DisposableEffect(Unit) { onDispose { voice.close() } }
            DText("If a voice says a name or a sign wrongly, write it the way it sounds. The app voice and your screen reader use it in this app.")
            r.say.forEach { (a, b) -> CardBox { Text("$a → $b"); Row { Link("Listen") { voice.say(a) }; Delete(a) { put { copy(say = say - a) } } } } }
            DField("Word or sign", w, 60) { w = it }; DField("Say it like this", s, 80) { s = it }
            Row { Link("Listen", s.isNotBlank()) { voice.say(s) }; Link("Save", w.isNotBlank() && s.isNotBlank()) { put { copy(say = say + (w.trim() to s.trim())) }; w = ""; s = "" } }
            Tick("Start answer timers only after the question is read", r.waitSpeech) { put { copy(waitSpeech = it) } }
        }
        "Movement" -> {
            Tick("No flashing", r.calm) { put { copy(calm = it) } }
            DText("Blinking signs and repeated movement change to steady marks. Online videos can still flash.")
            Fine("Pages slide at most", r.slide / 10, 0, 20, "0 dp") { put { copy(slide = it * 10) } }
        }
        "Thumb" -> Reach(r, ::put)
        "Layers" -> {
            Tick("Comfort panel at the side of each page", r.panel) { put { copy(panel = it) } }
            DText("The panel is always there in an exam with a time limit.")
            Tick("Show a picture before a setting changes", r.preview) { put { copy(preview = it) } }
            Tick("A way back to an unfinished task after some links", r.wayBack) { put { copy(wayBack = it) } }
            Head("Back closes these in this order")
            r.back.forEachIndexed { i, n -> Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Text("${i + 1} · $n", Modifier.weight(1f)); Link("Up", i > 0) { put { copy(back = back.toMutableList().apply { add(i - 1, removeAt(i)) }) } }; Link("Down", i < r.back.lastIndex) { put { copy(back = back.toMutableList().apply { add(i + 1, removeAt(i)) }) } } } }
        }
        "Check a page" -> {
            DText("The check finds text that is cut off, buttons that are too small and parts that lie on each other. It uses your text size and your screen.")
            DText("1. Turn on the comfort panel. 2. Open the page that you want to check. 3. Tap Aa, then “Check this page”.")
            Tick("Comfort panel", r.panel) { put { copy(panel = it) } }
            DText("“Private screenshot” in the same panel hides names, codes and typed text before you ask for help with a page.")
        }
        else -> Tables()
    }
}

@Composable
private fun Reach(r: Ease.Rules, put: (Ease.Rules.() -> Ease.Rules) -> Unit) {
    val points = remember { mutableStateListOf<Pair<Float, Float>>() }
    DText("Hold the phone as you usually do. Draw with your thumb in the box, everywhere that it reaches easily. The box stands for your screen.")
    val ink = MaterialTheme.colorScheme.onSurface; val main = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(26.dp)).background(ink.copy(alpha = .06f)).semantics { contentDescription = "Draw where your thumb reaches" }.pointerInput(Unit) { detectDragGestures { c, _ -> c.consume(); points += (c.position.x / size.width).coerceIn(0f, 1f) to (c.position.y / size.height).coerceIn(0f, 1f) } }) {
        points.forEach { drawCircle(main.copy(alpha = .16f), 34.dp.toPx(), Offset(it.first * size.width, it.second * size.height)) }
        (if (points.size < 5) r.thumb else Ease.reach(points)).takeIf { it.size == 2 }?.let { drawCircle(main, 30.dp.toPx(), Offset(it[0] * size.width, it[1] * size.height)); drawCircle(Color.White, 8.dp.toPx(), Offset(it[0] * size.width, it[1] * size.height)) }
    }
    Row { Link("Use this place", points.size >= 5) { put { copy(thumb = Ease.reach(points)) }; points.clear() }; Link("Clear", points.isNotEmpty()) { points.clear() }; Link("Turn off", r.thumb.isNotEmpty()) { put { copy(thumb = emptyList()) } } }
    Head("Buttons in your reach")
    val all = listOf("find", "study", "review", "learn", "add", "today", "ask", "newcard", "grow") + com.lockedin.morning.App.settings.deskPins.map { "desk/$it" }
    all.forEach { p -> Tick(padName(p), p in r.pads) { on -> put { copy(pads = if (on) (pads + p).takeLast(4) else pads - p) } } }
    DText("At most four buttons fit.")
}

/** Reads any table one column at a time. */
@Composable
internal fun ColumnTable(rows: List<List<String>>) {
    if (rows.isEmpty()) return
    var c by remember(rows) { mutableIntStateOf(1) }
    val head = rows[0]; val last = head.lastIndex
    if (last < 1) { rows.drop(1).forEach { Text(it.joinToString()) }; return }
    Row { Link("Previous column", c > 1) { c-- }; Link("Next column", c < last) { c++ } }
    Text("${head[c]} · column $c of $last", style = MaterialTheme.typography.titleMedium)
    rows.drop(1).forEach { r -> Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 6.dp)) { Text(r.getOrElse(0) { "" }, Modifier.weight(1f)); Text(r.getOrElse(c) { "" }.ifEmpty { "empty" }, Modifier.weight(1f)) } }
}

/** Splits lines from a sheet, a web page or a text. */
internal fun cells(text: String): List<List<String>> = text.lines().filter { it.isNotBlank() && !Regex("[|:\\- ]+").matches(it) }.map { l -> (if ('\t' in l) l.split('\t') else if ('|' in l) l.trim().trim('|').split('|') else if (';' in l) l.split(';') else l.split(',')).map { it.trim() } }

@Composable
private fun Tables() {
    var t by rememberSaveable { mutableStateOf("Planet | Moons | Size\nMars | 2 | small\nJupiter | many | very large") }
    DText("Paste a table from a page, a sheet or your own notes. Then read one column at a time, with the name of each row.")
    DField("Table", t, 8000) { t = it }
    ColumnTable(remember(t) { cells(t) })
}
