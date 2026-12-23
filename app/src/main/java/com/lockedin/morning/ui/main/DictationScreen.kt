package com.lockedin.morning.ui.main

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Practice
import com.lockedin.morning.learn.Dictate
import com.lockedin.morning.learn.Dictate.Kind
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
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
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------- the sheet of paper

/** A sheet of a school notebook. It is light in both themes, like real paper. */
private object Sheet {
    val paper = Color(0xFFF6F9FE); val rule = Color(0xFFC5D6EC); val margin = Color(0xFFEBA3A3)
    val ink = Color(0xFF1C2C5B); val green = Color(0xFF0B7A4F); val red = Color(0xFFC8323A)
    val row = 46.dp; const val SIZE = 25
}

/** The paper, with a line every [Sheet.row]. */
@Composable
private fun Paper(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Sheet.paper).drawBehind {
        val step = Sheet.row.toPx(); var y = 12.dp.toPx() + step * 0.8f
        while (y < size.height) { drawLine(Sheet.rule, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += step }
        drawLine(Sheet.margin, Offset(34.dp.toPx(), 0f), Offset(34.dp.toPx(), size.height), 1.5.dp.toPx())
    }.padding(start = 46.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) { content() }

private val pen = TextStyle(color = Sheet.ink, fontSize = Sheet.SIZE.sp, fontWeight = FontWeight.Medium)

/** Your words after the check. A wrong word has a line through it, and the right one stands next to it in green. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Marked(r: Dictate.Result) = FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    val style = MaterialTheme.typography.bodyLarge.merge(pen)
    @Composable fun word(t: androidx.compose.ui.text.AnnotatedString, say: String) = Box(Modifier.height(Sheet.row).semantics(true) { contentDescription = say }, contentAlignment = Alignment.CenterStart) { androidx.compose.material3.Text(t, style = style) }
    r.marks.forEach { m ->
        val right = buildAnnotatedString { m.want.forEachIndexed { i, c -> withStyle(if (i in m.bad) SpanStyle(Sheet.green, fontWeight = FontWeight.Black, textDecoration = TextDecoration.Underline) else SpanStyle(Sheet.green)) { append(c) } } }
        when (m.kind) {
            Kind.RIGHT -> word(buildAnnotatedString { append(m.want) }, m.want)
            Kind.GONE -> word(right, "Missing: ${m.want}")
            else -> { word(buildAnnotatedString { withStyle(SpanStyle(Sheet.red, textDecoration = TextDecoration.LineThrough)) { append(m.typed) } }, "You wrote ${m.typed}"); word(right, "Right: ${m.want}") }
        }
    }
    r.extra.forEach { word(buildAnnotatedString { withStyle(SpanStyle(Sheet.red, textDecoration = TextDecoration.LineThrough)) { append(it) } }, "Too many: $it") }
}

/** The keyboard shows no word suggestions: they would give you the answer. */
@OptIn(ExperimentalComposeUiApi::class)
internal object NoHints : PlatformTextInputInterceptor {
    override suspend fun interceptStartInputMethod(request: PlatformTextInputMethodRequest, nextHandler: PlatformTextInputSession): Nothing =
        nextHandler.startInputMethod(PlatformTextInputMethodRequest { info: EditorInfo ->
            request.createInputConnection(info).also { info.inputType = (info.inputType or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) and InputType.TYPE_TEXT_FLAG_AUTO_CORRECT.inv() }
        })
}

// ---------------------------------------------------------------------- the pages

private val HELLO = mapOf("en-GB" to "Listen", "es-ES" to "Escucha", "fr-FR" to "Écoute", "de-DE" to "Hör zu", "it-IT" to "Ascolta", "pt-BR" to "Escute", "nl-NL" to "Luister")

@Composable
fun DictationScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Dictation", onBack) { pad ->
    val s = App.settings
    val miss = watch { Dictate.again() }; val own = watch { Dictate.own() }
    var edit by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf(s.dictOwn) }
    LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        item(key = "top") {
            // What this page does, in one picture.
            Paper(Modifier.semantics(true) {}) { Marked(remember { Dictate.check("It is necessary to sleep.", "It is neccesary to slep") }) }
            Text("Your phone says it. You write it. Each wrong letter gets a mark.", Modifier.padding(top = 12.dp), extra.muted, MaterialTheme.typography.bodyMedium)
            VoiceHint(Modifier.padding(top = 14.dp))
        }
        if (miss.isNotEmpty()) item(key = "again") {
            Spacer(Modifier.height(16.dp))
            BigButton(if (miss.size == 1) "Write your 1 mistake again" else "Write your ${miss.size} mistakes again") { onOpen("dictation/${Dictate.AGAIN}") }
        }
        item(key = "words") {
            SectionTitle("Spelling")
            Group {
                Dictate.WORDS.forEachIndexed { i, x -> if (i > 0) GroupLine(16.dp); LineRow(null, x.name, "${x.about}. ${x.lines.size} words", onClick = { onOpen("dictation/${x.id}") }, end = { More() }) }
                GroupLine(16.dp)
                LineRow(null, "Your list", if (own.isEmpty()) "Paste the words of your next spelling test" else if (own.size == 1) "1 word" else "${own.size} words", onClick = { edit = !edit })
            }
            if (edit) AppCard(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                OutlinedTextField(text, { text = it.take(8000) }, Modifier.fillMaxWidth(), minLines = 3, maxLines = 8, label = { Text("Your words") }, placeholder = { Text("One on each line, or with commas", color = extra.muted) })
                Spacer(Modifier.height(12.dp))
                val list = Dictate.split(text)
                BigButton(if (list.size == 1) "Practise 1 word" else "Practise ${list.size} words", enabled = list.isNotEmpty()) { s.dictOwn = list.joinToString("\n"); text = s.dictOwn; edit = false; onOpen("dictation/${Dictate.OWN}") }
                if (own.isNotEmpty()) { Spacer(Modifier.height(8.dp)); GhostButton("Delete the list") { s.dictOwn = ""; text = ""; edit = false } }
            }
        }
        item(key = "lang") {
            SectionTitle("Sentences")
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val ink = listOf(tone.Sky, tone.Gold, tone.Iris, tone.Rose, tone.Mint, tone.Flame, tone.Sky)
                Dictate.LANGUAGES.withIndex().chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { (i, l) ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(ink[i].copy(alpha = 0.16f)).clickable(role = Role.Button) { onOpen("dictation/${l.tag}") }.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(HELLO[l.tag] ?: l.name, color = ink[i], style = MaterialTheme.typography.headlineMedium)
                                Text(l.name, color = extra.muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Text("Your own sentences from Speaking practice are in these sets too.", Modifier.padding(top = 14.dp), extra.muted, MaterialTheme.typography.bodySmall)
        }
    }
}

/** The big round button. Rings go out from it while the phone speaks. */
@Composable
internal fun Loud(on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme.primary
    Box(Modifier.size(136.dp), contentAlignment = Alignment.Center) {
        if (on) { val t by rememberInfiniteTransition(label = "rings").animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart), label = "ring")
            Canvas(Modifier.fillMaxSize()) { repeat(3) { i -> val p = (t + i / 3f) % 1f; drawCircle(c.copy(alpha = 0.45f * (1 - p)), 40.dp.toPx() + 28.dp.toPx() * p, style = Stroke(2.5.dp.toPx())) } } }
        Box(Modifier.size(80.dp).clip(CircleShape).background(c).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Hear it", Modifier.size(38.dp), tint = MaterialTheme.colorScheme.onPrimary) }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DictationRoundScreen(id: String, onBack: () -> Unit) {
    val set = remember(id) { Dictate.set(id) }
    GrowPage(set?.name ?: "Dictation", onBack) { pad ->
        val ctx = LocalContext.current; val s = App.settings
        if (set == null || set.lines.isEmpty()) { Text(if (id == Dictate.AGAIN) "No mistakes are left." else "This list is empty.", Modifier.padding(pad).padding(20.dp)); return@GrowPage }
        val voice = remember { Voice(ctx.applicationContext) }
        DisposableEffect(Unit) { onDispose { voice.close() } }
        androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { voice.hush() }
        fun deal(all: List<Dictate.Line>) = if (Practice.on) all.take(Dictate.ROUND) else Dictate.round(Dictate.Set("", "", "", all))
        var lines by remember { mutableStateOf(deal(set.lines)) }
        var at by remember { mutableIntStateOf(0) }
        var typed by remember { mutableStateOf("") }
        var result by remember { mutableStateOf<Dictate.Result?>(null) }
        var marks by remember { mutableStateOf(emptyList<Boolean>()) }
        var prize by remember { mutableStateOf(false) }
        val focus = remember { FocusRequester() }
        val line = lines.getOrNull(at)
        val word = line != null && ' ' !in line.text
        LaunchedEffect(at, lines) { line?.let { delay(450); voice.say(it.say, it.tag); if (!Practice.on) try { focus.requestFocus() } catch (_: Exception) {} } }
        fun check() {
            val l = line ?: return; if (typed.isBlank() || result != null) return
            val r = Dictate.check(l.text, typed, l.tag); result = r; marks = marks + r.right
            s.dictMiss = Dictate.mark(s.dictMiss, l, r.right); s.dictDone++
            if (r.right) Haptics.tick(ctx)
        }
        fun next() {
            typed = ""; result = null; at++
            if (at == lines.size && lines.size >= 4 && marks.count { it } * 10 >= lines.size * 7) { prize = true; Progress.award(Dictate.XP) }
        }
        fun start(all: List<Dictate.Line>) { lines = deal(all); at = 0; typed = ""; result = null; marks = emptyList(); prize = false }
        Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RoundMarks(lines.indices.map { marks.getOrNull(it) }, at)
            if (line == null) { Over(lines, marks, prize, { start(it) }, { start(set.lines) }); return@Column }
            Spacer(Modifier.height(10.dp))
            Loud(voice.saying) { voice.say(line.say, line.tag) }
            Text("Slowly", Modifier.clip(CircleShape).clickable(role = Role.Button) { voice.say(line.text, line.tag, slow = true) }.padding(horizontal = 22.dp, vertical = 12.dp), MaterialTheme.colorScheme.primary, MaterialTheme.typography.labelLarge)
            if (voice.problem.isNotEmpty()) Text(voice.problem, Modifier.padding(vertical = 6.dp), tone.Gold, MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            val r = result
            Paper(Modifier.heightIn(min = if (word) 116.dp else 208.dp)) {
                if (r != null) Marked(r)
                else InterceptPlatformTextInput(NoHints) {
                    BasicTextField(typed, { t -> if ('\n' in t) check() else typed = t.take(300) }, Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Write what you hear" },
                        textStyle = MaterialTheme.typography.bodyLarge.merge(pen).copy(lineHeight = with(androidx.compose.ui.platform.LocalDensity.current) { Sheet.row.toSp() }, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)), cursorBrush = SolidColor(Sheet.ink),
                        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { check() }),
                        decorationBox = { field -> if (typed.isEmpty()) Box(Modifier.height(Sheet.row), contentAlignment = Alignment.CenterStart) { Text(if (word) "Write the word" else "Write the sentence", color = Sheet.ink.copy(alpha = 0.45f), style = MaterialTheme.typography.titleMedium) }; field() })
                }
            }
            if (r != null) Column(Modifier.fillMaxWidth().padding(top = 14.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
                Text(when { r.right -> "Right"; r.marks.none { it.kind == Kind.WRONG || it.kind == Kind.GONE } && r.extra.isEmpty() -> "Nearly right"; word -> "Not right yet"; else -> "${r.marks.count { it.kind == Kind.RIGHT }} of ${r.marks.size} words right" },
                    color = if (r.right) tone.Mint else tone.Gold, style = MaterialTheme.typography.headlineSmall)
                Text(when { r.right && line.more.isNotEmpty() -> line.more; r.right -> "No mistakes."; r.marks.any { it.bad.isNotEmpty() } -> "The letters with a line under them are the ones you missed."; else -> "You wrote more than you heard." }, color = extra.muted, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(16.dp))
            if (r == null) BigButton("Check", enabled = typed.isNotBlank()) { check() } else BigButton(if (at == lines.lastIndex) "See your result" else "Next") { next() }
            Spacer(Modifier.navigationBarsPadding().height(20.dp))
        }
    }
}

@Composable
private fun Over(lines: List<Dictate.Line>, marks: List<Boolean>, prize: Boolean, onMissed: (List<Dictate.Line>) -> Unit, onMore: () -> Unit) {
    val missed = lines.filterIndexed { i, _ -> marks.getOrNull(i) == false }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${marks.count { it }} of ${lines.size} right", style = MaterialTheme.typography.displaySmall)
        Text(if (missed.isEmpty()) "No mistakes." + if (prize) " You get ${Dictate.XP} points." else "" else (if (prize) "You get ${Dictate.XP} points. " else "") + "Your mistakes stay on the Dictation page until you write them right.", color = extra.muted, style = MaterialTheme.typography.bodyMedium)
        if (missed.isNotEmpty()) Paper { Column { missed.forEach { l -> Box(Modifier.heightIn(min = Sheet.row), contentAlignment = Alignment.CenterStart) { Text(l.text, color = Sheet.ink, style = MaterialTheme.typography.titleLarge) } } } }
        if (missed.isNotEmpty()) BigButton("Write these again") { onMissed(missed) }
        if (missed.isEmpty()) BigButton("Another round") { onMore() } else GhostButton("Another round") { onMore() }
        Spacer(Modifier.navigationBarsPadding().height(20.dp))
    }
}
