package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Practice
import com.lockedin.morning.learn.Code
import com.lockedin.morning.learn.Py
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

// ---------------------------------------------------------------------- the code window. It is dark in both themes, so that the colours of the words stay the same.

private val CODE = Color(0xFFE8EEFB); private val NOTE = Color(0xFF8295B8); private val AMBER = Color(0xFFFFC66B); private val MINT = Color(0xFF8FE3BD); private val SKY = Color(0xFF8CC8FF); private val ROSE = Color(0xFFFFA9AC)
@Composable
private fun ground() = if (MaterialTheme.colorScheme.background.luminance() < 0.3f) Color(0xFF060B16) else Color(0xFF16233F)
private fun colour(p: Py.Paint) = when (p) { Py.Paint.WORD -> AMBER; Py.Paint.TEXT -> MINT; Py.Paint.NUMBER -> SKY; Py.Paint.CALL -> ROSE; else -> NOTE }
private fun painted(code: String): AnnotatedString = buildAnnotatedString {
    append(code); var from = 0
    code.split("\n").forEach { l -> Py.paint(l).forEach { (a, b, p) -> addStyle(SpanStyle(colour(p)), from + a, from + b) }; from += l.length + 1 }
}
private fun mono(size: Float = 15f) = TextStyle(fontFamily = FontFamily.Monospace, fontSize = size.sp, lineHeight = (size * 1.5f).sp, color = CODE)

/** A program with numbers in front of its lines. [at] = the line that runs now. [marks] = lines with a colour. With [onLine] you can tap a line. [slots] = empty places at the end. */
@Composable
private fun CodePane(lines: List<String>, modifier: Modifier = Modifier, at: Int = 0, marks: Map<Int, Color> = emptyMap(), slots: Int = 0, onLine: ((Int) -> Unit)? = null) =
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ground()).border(1.dp, Color(0xFF2A3B5E), RoundedCornerShape(20.dp)).padding(vertical = 12.dp)) {
        // The letters get smaller when a line is long, so that a line stays one line.
        val room = with(LocalDensity.current) { (maxWidth - 54.dp).toSp().value }; val size = (room / ((lines.maxOfOrNull { it.length } ?: 1).coerceAtLeast(1) * 0.605f)).coerceIn(11.5f, 15.5f)
        Column {
            (lines + List(slots) { "" }).forEachIndexed { i, l ->
                val c by animateColorAsState(marks[i + 1]?.copy(alpha = 0.26f) ?: if (at == i + 1) AMBER.copy(alpha = 0.24f) else Color.Transparent, label = "line")
                Row(Modifier.fillMaxWidth().background(c).then(if (onLine != null && i < lines.size && l.isNotEmpty()) Modifier.clickable(role = Role.Button) { onLine(i + 1) }.heightIn(min = 44.dp) else Modifier.heightIn(min = 27.dp)).semantics(true) {}, verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(4.dp).height(24.dp).background(marks[i + 1] ?: if (at == i + 1) AMBER else Color.Transparent))
                    Text("${i + 1}", Modifier.width(26.dp).semantics { contentDescription = "Line ${i + 1}" }, NOTE, textAlign = androidx.compose.ui.text.style.TextAlign.End, style = mono(12f))
                    Spacer(Modifier.width(12.dp))
                    if (i < lines.size) Text(remember(l) { painted(l) }, Modifier.weight(1f).padding(end = 10.dp), style = mono(size))
                    else Spacer(Modifier.padding(end = 40.dp).weight(1f).height(2.dp).background(Color(0xFF2A3B5E)))
                }
            }
        }
    }

/** What the program printed. */
@Composable
private fun Output(text: String, title: String = "It prints", error: Py.Oops? = null, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.card).padding(horizontal = 16.dp, vertical = 12.dp)) {
    Text(title, color = extra.muted, style = MaterialTheme.typography.labelMedium)
    if (text.isNotEmpty() || error == null) Text(text.trimEnd('\n').ifEmpty { "Nothing" }, Modifier.padding(top = 2.dp), if (text.isEmpty()) extra.muted else MaterialTheme.colorScheme.onSurface, style = mono().copy(color = Color.Unspecified))
    if (error != null) {
        Text(if (error.kind == "Stopped") "It never stops" else "Line ${error.line}: ${error.kind}", Modifier.padding(top = 6.dp), tone.Rose, style = MaterialTheme.typography.titleSmall)
        Text(error.say, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The names of the program as boxes with their values. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Boxes(s: Py.Step, before: Py.Step?) {
    val old = before?.takeIf { it.where == s.where }?.vars?.toMap() ?: emptyMap()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        s.vars.forEach { (n, v) ->
            val new = old[n] != v
            Column(Modifier.semantics(true) {}) {
                Text(n, Modifier.padding(start = 4.dp, bottom = 3.dp), extra.muted, style = mono(13f).copy(color = Color.Unspecified))
                Box(Modifier.widthIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).background(extra.card).border(1.5.dp, if (new) tone.Gold else extra.stroke, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
                    Text(v, style = mono(15f).copy(color = MaterialTheme.colorScheme.onSurface))
                }
            }
        }
    }
}

/** Runs a program line by line: the line, what it did, the names and the output. */
@Composable
private fun Walk(lines: List<String>, run: Py.Run, modifier: Modifier, end: String, onEnd: () -> Unit) {
    var i by remember(run) { mutableIntStateOf(0) }
    val ctx = LocalContext.current; val s = run.steps.getOrNull(i); val last = i >= run.steps.lastIndex
    BackHandler(onBack = onEnd)
    Column(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CodePane(lines, at = s?.line ?: 0, marks = if (last && run.error != null) mapOf(run.error.line to tone.Rose) else emptyMap())
            Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
                Text("Step ${i + 1} of ${run.steps.size}" + if (s != null && s.where.isNotEmpty()) ", in ${s.where}()" else "", color = extra.muted, style = MaterialTheme.typography.labelMedium)
                Text(s?.note ?: "This program does nothing", style = MaterialTheme.typography.titleMedium)
            }
            if (s != null && s.vars.isNotEmpty()) Boxes(s, run.steps.getOrNull(i - 1))
            if (s != null && (s.out > 0 || last)) Output(run.out.take(s.out), error = if (last) run.error else null)
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(if (i == 0) "Close" else "Back", Modifier.weight(0.7f)) { if (i == 0) onEnd() else i-- }
            BigButton(if (last) end else "Next step", Modifier.weight(1.3f)) { if (last) onEnd() else { i++; Haptics.tick(ctx) } }
        }
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}

// ---------------------------------------------------------------------- all topics

private const val SHOW = "total = 0\nfor n in [2, 4, 6]:\n    total += n\nprint(total)"

@Composable
fun CodeScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Code puzzles", onBack) { pad ->
    val done = watch { Code.done() }; val all = Code.ALL.sumOf { it.puzzles.size }
    val next = Code.ALL.firstOrNull { Code.done(it, done) < it.puzzles.size } ?: Code.ALL.first()
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        item(key = "top") {
            // A small program that runs all the time.
            val run = remember { Py.run(SHOW) }; var i by remember { mutableIntStateOf(0) }
            LaunchedEffect(Unit) { while (true) { delay(if (i == run.steps.lastIndex) 2800 else 1150); i = (i + 1) % run.steps.size } }
            val s = run.steps[i]
            CodePane(SHOW.split("\n"), at = s.line)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 72.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                Boxes(s, run.steps.getOrNull(i - 1)); Text(s.note, Modifier.weight(1f).padding(bottom = 10.dp), extra.muted, MaterialTheme.typography.bodyMedium)
            }
            Text("Read a program and say what it does. Then watch it run, one line at a time. It is real Python.", Modifier.padding(top = 12.dp, bottom = 16.dp), style = MaterialTheme.typography.bodyLarge)
            BigButton(if (done.isEmpty()) "Start with ${next.title.lowercase()}" else if (done.size >= all) "Play ${next.title.lowercase()} again" else "Go on: ${next.title.lowercase()}") { onOpen("code/${next.id}") }
        }
        item(key = "topics") {
            SectionTitle(if (done.isEmpty()) "Topics" else "Topics: ${done.size} of $all solved")
            Group {
                Code.ALL.forEachIndexed { i, t ->
                    if (i > 0) GroupLine(16.dp); val n = Code.done(t, done)
                    LineRow(null, t.title, t.about, onClick = { onOpen("code/${t.id}") }, end = { Text("$n of ${t.puzzles.size}", color = if (n == t.puzzles.size) tone.Mint else extra.muted, style = MaterialTheme.typography.labelLarge) })
                }
            }
        }
        item(key = "own") { SectionTitle("Your own program"); Group { LineRow(Icons.Rounded.Keyboard, "Write and run code", "It runs on your phone, with no internet", onClick = { onOpen("owncode") }, end = { More() }) } }
    }
}

// ---------------------------------------------------------------------- the puzzles of a topic

@Composable
fun CodeTopicScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val t = Code.byId(id) ?: return GrowPage("Code puzzles", onBack) { pad -> Text("This topic is gone.", Modifier.padding(pad).padding(20.dp)) }
    GrowPage(t.title, onBack) { pad ->
        val ctx = LocalContext.current
        fun deal() = Code.done().let { d -> t.puzzles.filter { it.id !in d }.ifEmpty { t.puzzles } }
        var round by remember { mutableStateOf(deal()) }
        var at by remember { mutableIntStateOf(0) }
        var marks by remember { mutableStateOf(emptyList<Boolean>()) }
        var prize by remember { mutableStateOf(false) }
        val p = round.getOrNull(at)
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
            RoundMarks(round.indices.map { marks.getOrNull(it) }, at)
            if (p == null) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val left = t.puzzles.size - Code.done(t); val then = Code.ALL.getOrNull(Code.ALL.indexOf(t) + 1)
                    Text("${marks.count { it }} of ${round.size} right", style = MaterialTheme.typography.displaySmall)
                    Text(if (prize) "You solved all of ${t.title.lowercase()} and get ${Code.XP * 2} points." else if (left == 0) "You solved all of this topic." else "$left to solve. The last one gives ${Code.XP * 2} points.", color = extra.muted, style = MaterialTheme.typography.bodyMedium)
                    val missed = round.filterIndexed { k, _ -> marks.getOrNull(k) == false }
                    if (missed.isNotEmpty()) { SectionTitle("Remember"); missed.forEach { Text(it.why, style = MaterialTheme.typography.bodyLarge) } }
                    if (left > 0) BigButton(if (left == 1) "Try the last one" else "Try the $left again") { round = deal(); at = 0; marks = emptyList() }
                    if (then != null) (if (left > 0) GhostButton("Next: ${then.title.lowercase()}") { onOpen("code/${then.id}") } else BigButton("Next: ${then.title.lowercase()}") { onOpen("code/${then.id}") })
                    GhostButton("All topics", onClick = onBack)
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
                return@Column
            }
            key(p.id, round) { Puzzle(p, at == round.lastIndex, { good -> marks = marks + good; if (good) { Haptics.tick(ctx); if (Code.solved(p)) prize = true } }) { at++ } }
        }
    }
}

@Composable
private fun Head(title: String, sub: String, colour: Color? = null) = Column(Modifier.fillMaxWidth().padding(vertical = 14.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
    Text(title, color = colour ?: MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall)
    if (sub.isNotEmpty()) Text(sub, Modifier.padding(top = 3.dp), if (colour == null) extra.muted else MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.bodyMedium)
}

/** One puzzle. [onAnswer] comes one time, with true if the first answer was right. */
@Composable
private fun Puzzle(p: Code.Puzzle, last: Boolean, onAnswer: (Boolean) -> Unit, onNext: () -> Unit) {
    var good by remember { mutableStateOf<Boolean?>(null) }
    var open by remember { mutableStateOf(true) }
    var walk by remember { mutableStateOf(false) }
    val seed = remember { if (Practice.on) Random(3) else Random }
    // All of this stays here, so that it is still there after "Watch it run".
    val options = remember { p.options.shuffled(seed) }; var pick by remember { mutableStateOf<String?>(null) }; var tapped by remember { mutableIntStateOf(0) }
    val lines = remember { if (p.sort == Code.Sort.ORDER) Code.mixed(p, seed) else emptyList() }; var used by remember { mutableStateOf(emptyList<Int>()) }; var run by remember { mutableStateOf<Py.Run?>(null) }; var tries by remember { mutableIntStateOf(0) }
    fun answer(right: Boolean) { if (good == null) { good = right; onAnswer(right) } }
    val code = if (p.sort == Code.Sort.BUG) p.fixed else p.text
    if (walk) return Walk(code.split("\n"), remember { Py.run(code) }, Modifier.fillMaxSize().padding(top = 14.dp), "Close") { walk = false }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            val told = if (open) null else good
            Head(if (told == null) p.sort.ask else if (told) "Right" else if (p.sort == Code.Sort.ORDER) "This is one way to do it" else "Not this one", if (told == null) p.goal else p.why, told?.let { if (it) tone.Mint else tone.Gold })
            when (p.sort) {
                Code.Sort.PRINT -> {
                    CodePane(p.code); Spacer(Modifier.height(14.dp))
                    options.chunked(2).forEach { row ->
                        Row(Modifier.padding(bottom = 10.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { o ->
                                val c = when { pick == null -> null; o == p.options[0] -> tone.Mint; o == pick -> tone.Rose; else -> null }
                                Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp).clip(RoundedCornerShape(18.dp)).background(c?.copy(alpha = 0.2f) ?: extra.card).border(1.5.dp, c ?: extra.stroke, RoundedCornerShape(18.dp))
                                    .clickable(enabled = pick == null, role = Role.Button) { pick = o; open = false; answer(o == p.options[0]) }.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) { Text(o, style = mono(16f).copy(color = MaterialTheme.colorScheme.onSurface)) }
                            }
                        }
                    }
                }
                Code.Sort.BUG -> {
                    if (tapped == 0) { CodePane(p.code, onLine = { tapped = it; open = false; answer(it == p.bug) }); Spacer(Modifier.height(14.dp)); val r = remember { Py.run(p.text) }; Output(r.out.lines().let { if (r.error != null && it.size > 4) it.take(4).joinToString("\n") + "\n…" else r.out }, "Now it prints", r.error) }
                    else {
                        CodePane(p.fixed.split("\n"), marks = if (tapped == p.bug) mapOf(p.bug to tone.Mint) else mapOf(p.bug to tone.Mint, tapped to tone.Rose))
                        Spacer(Modifier.height(14.dp)); Output(Py.run(p.fixed).out, "With line ${p.bug} repaired, it prints")
                    }
                }
                Code.Sort.ORDER -> {
                    CodePane(if (open || used.isNotEmpty() && run?.error == null && run?.out == Py.run(p.text).out) used.map { lines[it] } else p.code, slots = if (open) (p.code.size - used.size).coerceAtLeast(0) else 0, onLine = if (open) { n -> used = used.filterIndexed { i, _ -> i != n - 1 }; run = null } else null)
                    run?.let { r -> Spacer(Modifier.height(12.dp)); Output(r.out, "Your program prints", r.error) }
                    if (open) {
                        Spacer(Modifier.height(14.dp))
                        lines.indices.filter { it !in used }.forEach { i ->
                            Box(Modifier.padding(bottom = 8.dp).fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(12.dp)).background(ground()).border(1.dp, Color(0xFF2A3B5E), RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Put it in the program") { used = used + i; run = null }.padding(horizontal = 14.dp, vertical = 9.dp), contentAlignment = Alignment.CenterStart) {
                                Text(remember(i) { painted(lines[i]) }, style = mono(14f))
                            }
                        }
                        if (used.isNotEmpty() && run == null) BigButton("Run it", Modifier.padding(top = 6.dp)) {
                            val mine = used.map { lines[it] }; val ok = Code.builds(p, mine); run = Py.run(mine.joinToString("\n")); tries++
                            // Lines are missing: that is no mistake yet.
                            if (ok) { answer(tries == 1); good = true; open = false } else if (used.size >= p.code.size) answer(false)
                        }
                        if (run != null) Text("Tap a line in the program to take it out.", Modifier.padding(top = 4.dp), extra.muted, MaterialTheme.typography.bodyMedium)
                        if (tries >= 2) GhostButton("Show the answer", Modifier.padding(top = 10.dp)) { answer(false); good = false; open = false; used = emptyList(); run = null }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (!open) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("Watch it run", Modifier.weight(1f)) { walk = true }
            BigButton(if (last) "Your result" else "Next", Modifier.weight(1f), onClick = onNext)
        }
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}

// ---------------------------------------------------------------------- your own program

private val PyPaint = VisualTransformation { TransformedText(painted(it.text), OffsetMapping.Identity) }
private val KEYS = listOf("Tab" to "    ", ":" to ":", "(" to "(", ")" to ")", "\"" to "\"", "=" to "=", "[" to "[", "]" to "]", "+" to "+", "-" to "-", "*" to "*", "/" to "/", "%" to "%", "<" to "<", ">" to ">", "#" to "# ")

/** A new line starts with the same spaces as the line above, and with four more after a colon. Curly quotes become straight ones. */
private fun typed(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    val t = new.text.replace('“', '"').replace('”', '"').replace('‘', '\'').replace('’', '\'').take(4000); val c = new.selection.start.coerceAtMost(t.length)
    if (t.length == old.text.length + 1 && c > 0 && t[c - 1] == '\n' && new.selection.collapsed) {
        val line = t.substring(0, c - 1).substringAfterLast('\n'); val pad = line.takeWhile { it == ' ' } + if (line.trimEnd().endsWith(":")) "    " else ""
        if (pad.isNotEmpty()) return TextFieldValue(t.substring(0, c) + pad + t.substring(c), TextRange(c + pad.length))
    }
    return if (t == new.text) new else TextFieldValue(t, TextRange(c))
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun OwnCodeScreen(onBack: () -> Unit) = GrowPage("Your own program", onBack) { pad ->
    var text by remember { mutableStateOf(TextFieldValue(App.settings.codeOwn.ifEmpty { Code.SAMPLES[0].second })) }
    var mine by remember { mutableStateOf("") }
    var go by remember { mutableStateOf<String?>(null) }
    var walk by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun save() { if (App.settings.codeOwn != text.text) App.settings.codeOwn = text.text }
    LaunchedEffect(text.text) { delay(700); save() }
    DisposableEffect(Unit) { onDispose { save() } }
    val run by produceState<Py.Run?>(null, go) { value = null; go?.let { value = withContext(Dispatchers.Default) { Py.run(it) } } }
    fun put(s: String) { val a = text.selection.min; text = TextFieldValue(text.text.replaceRange(a, text.selection.max, s), TextRange(a + s.length)) }
    val r = run
    if (go != null && r != null && walk && r.steps.isNotEmpty()) return@GrowPage Walk(go!!.split("\n"), r, Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp), "Close") { walk = false }
    if (go != null) BackHandler { go = null }
    Column(Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 20.dp)) {
        if (go == null) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fun load(s: String) { if (text.text.isNotBlank() && Code.SAMPLES.none { it.second == text.text }) mine = text.text; text = TextFieldValue(s, TextRange(s.length)) }
                if (mine.isNotEmpty() && mine != text.text) SelectChip("Get mine back", true) { text = TextFieldValue(mine, TextRange(mine.length)); mine = "" }
                SelectChip("Empty", text.text.isEmpty()) { load("") }
                Code.SAMPLES.forEach { (n, s) -> SelectChip(n, s == text.text) { load(s) } }
            }
            Row(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ground()).border(1.dp, Color(0xFF2A3B5E), RoundedCornerShape(20.dp)).verticalScroll(rememberScrollState()).padding(vertical = 14.dp)) {
                Text((1..text.text.count { it == '\n' } + 1).joinToString("\n"), Modifier.width(34.dp).semantics { contentDescription = "Line numbers" }, NOTE, textAlign = androidx.compose.ui.text.style.TextAlign.End, style = mono(15f))
                InterceptPlatformTextInput(NoHints) {
                    BasicTextField(text, { text = typed(text, it) }, Modifier.weight(1f).padding(start = 12.dp).horizontalScroll(rememberScrollState()).heightIn(min = 220.dp).widthIn(min = 260.dp).semantics { contentDescription = "Your program" },
                        textStyle = mono(15f), cursorBrush = SolidColor(AMBER), visualTransformation = PyPaint, keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false))
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KEYS.forEach { (n, s) -> Box(Modifier.heightIn(min = 44.dp).widthIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).background(extra.card).clickable(role = Role.Button) { put(s) }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) { Text(n, style = mono(16f).copy(color = MaterialTheme.colorScheme.onSurface)) } }
            }
            BigButton("Run it") { focus.clearFocus(); save(); walk = false; go = text.text }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (r == null) Text("It runs…", color = extra.muted, style = MaterialTheme.typography.bodyLarge)
                else { Output(r.out, error = r.error); CodePane(go!!.trimEnd().split("\n"), marks = r.error?.let { mapOf(it.line to tone.Rose) } ?: emptyMap()) }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Change it", Modifier.weight(1f)) { go = null }
                if (r != null && r.steps.isNotEmpty()) BigButton("Watch it run", Modifier.weight(1f)) { walk = true }
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}
