package com.lockedin.morning.ui.main

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.MarkWork
import com.lockedin.morning.learn.MarkWork.Mark
import com.lockedin.morning.learn.Mine
import com.lockedin.morning.learn.Mistakes
import com.lockedin.morning.learn.Photo
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PAPER = Color(0xFFFBFAF4)
private val GRID = Color(0xFFD3E2F0)
private val PEN = Color(0xFF23418A)
private val RED = Color(0xFFD6362F)
private val GREEN = Color(0xFF1E8F5B)
private val SOFT = Color(0xFF7C8597)

/** A sheet of squared paper with a red line for the margin. It is paper in the dark theme too. */
@Composable
private fun Sheet(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 6.dp, bottomEnd = 26.dp)).background(PAPER).drawBehind {
        val step = 17.dp.toPx()
        var x = step; while (x < size.width) { drawLine(GRID, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
        var y = step; while (y < size.height) { drawLine(GRID, Offset(0f, y), Offset(size.width, y), 1f); y += step }
        drawLine(Color(0x66D6362F), Offset(46.dp.toPx(), 0f), Offset(46.dp.toPx(), size.height), 1.5.dp.toPx())
        // The corner is folded.
        val f = 26.dp.toPx()
        drawPath(Path().apply { moveTo(size.width - f, size.height); lineTo(size.width, size.height - f); lineTo(size.width - f * 0.95f, size.height - f * 0.95f); close() }, Color(0xFFDDD9C8))
    }.padding(vertical = 14.dp), content = content)

/** A tick as a teacher makes it. */
private fun DrawScope.tick(c: Color, w: Float) = drawPath(Path().apply { moveTo(size.width * 0.08f, size.height * 0.58f); quadraticTo(size.width * 0.28f, size.height * 0.66f, size.width * 0.36f, size.height * 0.92f); quadraticTo(size.width * 0.55f, size.height * 0.36f, size.width * 0.96f, size.height * 0.06f) }, c, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
private fun DrawScope.cross(c: Color, w: Float) { drawLine(c, Offset(size.width * 0.16f, size.height * 0.14f), Offset(size.width * 0.84f, size.height * 0.88f), w, StrokeCap.Round); drawLine(c, Offset(size.width * 0.86f, size.height * 0.18f), Offset(size.width * 0.18f, size.height * 0.84f), w, StrokeCap.Round) }
/** A ring that is drawn by hand: it goes round a little more than one time. */
private fun DrawScope.ring(c: Color, w: Float) = rotate(-2f) { drawArc(c, -200f, 395f, false, Offset(-2f, size.height * 0.02f), Size(size.width + 4f, size.height * 0.96f), style = Stroke(w, cap = StrokeCap.Round)) }

@Composable
private fun WorkLine(text: String, mark: Mark?) = Row(Modifier.fillMaxWidth().padding(end = 14.dp).semantics(true) {
    contentDescription = when (mark) { Mark.Ok -> "Right"; Mark.Wrong -> "Wrong"; Mark.After -> "Right, but it uses the wrong step"; Mark.Unsure -> "Not checked"; null -> "" }
}, verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.width(46.dp), contentAlignment = Alignment.Center) {
        when (mark) {
            Mark.Ok -> Canvas(Modifier.size(20.dp)) { tick(GREEN, 3.dp.toPx()) }
            Mark.Wrong -> Canvas(Modifier.size(17.dp)) { cross(RED, 3.dp.toPx()) }
            Mark.After -> Canvas(Modifier.size(18.dp)) { tick(SOFT.copy(alpha = 0.6f), 2.dp.toPx()) }
            Mark.Unsure -> androidx.compose.material3.Text("?", color = SOFT, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            null -> {}
        }
    }
    Box(Modifier.padding(start = 6.dp).then(if (mark == Mark.Wrong) Modifier.drawBehind { ring(RED, 2.5.dp.toPx()) } else Modifier).padding(horizontal = 12.dp, vertical = 8.dp)) {
        androidx.compose.material3.Text(raised(MarkWork.pretty(text)), color = if (mark == Mark.After) SOFT else PEN, fontSize = 22.sp, lineHeight = 28.sp, fontFamily = FontFamily.Cursive, fontWeight = FontWeight.Bold)
    }
}

/** Marks your own work from a photo or from typed steps. */
@Composable
fun MarkWorkScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Mark my work", onBack) { pad ->
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var question by rememberSaveable { mutableStateOf("") }
    var steps by rememberSaveable { mutableStateOf("") }
    var typing by rememberSaveable { mutableStateOf(false) }
    var result by remember { mutableStateOf<MarkWork.Result?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    LaunchedEffect(result == null, typing) { scroll.scrollTo(0) }
    LaunchedEffect(Unit) { if (!Ai.canSee()) Photo.prepare(ctx) }
    val see = remember { Ai.canSee() }

    fun work(text: String, f: suspend () -> Unit) {
        busy = text; error = null
        scope.launch {
            try { f() } catch (x: kotlinx.coroutines.CancellationException) { throw x }
            catch (x: Exception) { error = x.message ?: "This did not work. Try again." }
            finally { busy = null }
        }
    }
    fun read(uri: Uri) = work(if (see) "Reading your steps…" else "Reading your writing…") {
        try {
            if (see) {
                try {
                    val jpeg = Photo.jpeg(ctx, uri)
                    busy = "Checking each step…"
                    val r = withContext(Dispatchers.IO) { MarkWork.photo(question, jpeg) }
                    result = r; steps = r.steps.joinToString("\n") { it.text }; if (question.isBlank()) question = r.question
                    return@work
                } catch (x: kotlinx.coroutines.CancellationException) { throw x }
                catch (x: Exception) { note = "The AI did not answer: ${x.message?.lines()?.firstOrNull()?.take(140)}. The phone read the photo itself. Correct its text first." }
            } else note = "Your phone read this. It is not good at handwriting, so correct it first."
            steps = MarkWork.typed(Photo.words(ctx, uri).joinToString("\n") { l -> l.joinToString(" ") { it.text } }).joinToString("\n")
            typing = true
            if (steps.isBlank()) note = "I found no steps in this photo. Type them here."
        } finally { Photo.clear(ctx) }
    }
    fun check() {
        val lines = MarkWork.typed(steps)
        focus.clearFocus()
        work("Checking each step…") {
            note = null
            result = withContext(Dispatchers.IO) {
                val own = MarkWork.alone(question, lines)
                // The phone found the mistake or checked all of it: no AI is needed for the marks, only for the words.
                if (Ai.configured()) try { MarkWork.text(question, lines) } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (x: Exception) { if (own.sure == 0) throw x; own } else own
            }
        }
    }
    val camera = rememberCamera({ error = it }) { read(it) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) read(u) }

    Column(Modifier.padding(pad).imePadding().fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val r = result
        val b = busy
        when {
            b != null -> {
                Sheet { (MarkWork.typed(steps).take(5).ifEmpty { listOf("3(x − 2) = 9", "3x − 6 = 9", "3x = 15") }).forEach { WorkLine(it, null) } }
                Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp); Spacer(Modifier.width(12.dp)); Text(b) }
            }
            r != null -> Marked(r, onEdit = { typing = true; result = null }, onNew = { result = null; steps = ""; question = ""; typing = false; note = null }, onOpen = onOpen)
            typing -> {
                Text("One step on each line", style = MaterialTheme.typography.headlineSmall)
                note?.let { Text(it, color = tone.Gold, style = MaterialTheme.typography.bodyMedium) }
                OutlinedTextField(question, { question = it.take(400) }, Modifier.fillMaxWidth(), label = { Text("The question, if you want") }, shape = RoundedCornerShape(18.dp), maxLines = 4)
                OutlinedTextField(steps, { steps = it.take(3000) }, Modifier.fillMaxWidth(), minLines = 6, label = { Text("Your steps") }, shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("2x + 3 = 11\n2x = 8\nx = 4", color = extra.muted) }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false))
                Text("Write x^2 for x², 3/4 for a fraction and sqrt(5) for a root.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                error?.let { Text(it, color = tone.Gold, style = MaterialTheme.typography.bodyMedium) }
                BigButton("Check my steps", enabled = MarkWork.typed(steps).isNotEmpty()) { check() }
                GhostButton("Back to the photo") { typing = false; note = null; error = null }
                if (Ai.configured()) Text("${Ai.where("your steps")}.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
            }
            else -> {
                Sheet { WorkLine("2x + 3 = 11", Mark.Ok); WorkLine("2x = 14", Mark.Wrong); WorkLine("x = 7", Mark.After) }
                Text("Find the step that went wrong", style = MaterialTheme.typography.headlineSmall)
                Text("Photograph a maths or science answer on paper. You see the first wrong step, why it is wrong, and then a similar question to try.", color = extra.muted)
                OutlinedTextField(question, { question = it.take(400) }, Modifier.fillMaxWidth(), label = { Text("The question, if it is not on the paper") }, shape = RoundedCornerShape(18.dp), maxLines = 4)
                error?.let { Text(it, color = tone.Gold, style = MaterialTheme.typography.bodyMedium) }
                BigButton("📷 Photograph my work") { error = null; camera() }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("🖼️ Choose a picture", Modifier.weight(1f)) { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    GhostButton("Type it", Modifier.weight(0.6f)) { typing = true; error = null }
                }
                Text(if (see) { val who = Ai.seers().first(); if (Ai.stays()) "The AI on this phone reads the photo. It does not leave the phone." else "The photo goes to your AI ($who). For equations and sums, the phone then checks each step itself." }
                    else "With no AI, your phone reads the text and checks equations and sums itself. For handwriting and science, add a free AI key in Settings.",
                    style = MaterialTheme.typography.bodySmall, color = extra.muted)
            }
        }
    }
}

@Composable
private fun Marked(r: MarkWork.Result, onEdit: () -> Unit, onNew: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var pick by remember { mutableStateOf(false) }
    var carded by remember(r) { mutableStateOf(false) }
    var noted by remember(r) { mutableStateOf(false) }
    if (r.question.isNotBlank()) Text(raised(MarkWork.pretty(r.question)), style = MaterialTheme.typography.titleMedium)
    Sheet { r.steps.forEach { WorkLine(it.text, it.mark) } }
    val sure = if (r.sure == 1) "The phone checked 1 step itself." else "The phone checked ${r.sure} steps itself."
    if (r.wrong >= 0) {
        AppCard(Modifier.fillMaxWidth()) {
            Text("Step ${r.wrong + 1} went wrong", style = MaterialTheme.typography.titleLarge, color = tone.Rose)
            if (r.why.isNotEmpty()) Text(raised(MarkWork.pretty(r.why)), modifier = Modifier.padding(top = 6.dp))
            if (r.proof.isNotEmpty()) Text(raised(MarkWork.pretty(r.proof)), color = if (r.why.isEmpty()) MaterialTheme.colorScheme.onSurface else extra.muted, modifier = Modifier.padding(top = 6.dp))
            if (r.fix.isNotEmpty()) {
                Text("How to fix it", style = MaterialTheme.typography.titleSmall, color = tone.Mint, modifier = Modifier.padding(top = 12.dp))
                Text(raised(MarkWork.pretty(r.fix)), modifier = Modifier.padding(top = 2.dp))
            }
            Text(listOfNotNull("The steps after it can be right in themselves (grey ticks), but they use the wrong step.".takeIf { r.steps.any { it.mark == Mark.After } }, sure.takeIf { r.sure > 0 }).joinToString(" "),
                style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(if (carded) "Card made" else "Make a card", Modifier.weight(1f)) {
                if (!carded) MarkWork.card(r)?.let { c -> carded = true; App.scope.launch { Mine.add(null, listOf(c)) }; Toast.makeText(ctx, "Saved. The card is in Review.", Toast.LENGTH_SHORT).show() }
            }
            val exams = remember { Exams.coming() }
            if (exams.isNotEmpty()) GhostButton(if (noted) "Noted" else "Add to my mistakes", Modifier.weight(1f)) { if (!noted) pick = true }
            if (pick) AlertDialog(onDismissRequest = { pick = false }, title = { Text("For which exam?") }, text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    exams.forEach { e -> SelectChip("${Exams.EMOJI} ${e.title}", false, Modifier.fillMaxWidth()) {
                        val at = r.steps[r.wrong].text
                        Mistakes.add(e.id, r.topic.ifEmpty { r.question.ifEmpty { at } }, "Not: $at" + if (r.fix.isNotEmpty()) "\n${r.fix}" else "", Mistakes.Why.Method)
                        noted = true; pick = false
                    } }
                }
            }, confirmButton = {}, dismissButton = { TextButton(onClick = { pick = false }) { Text("Cancel") } })
        }
    } else AppCard(Modifier.fillMaxWidth()) {
        val open = r.steps.count { it.mark == Mark.Unsure }
        Text(if (r.good && open <= 1) "Each step is right" else if (r.good) "I found no mistake" else "The phone cannot check this", style = MaterialTheme.typography.titleLarge, color = if (r.good) tone.Mint else tone.Gold)
        Text(when {
            r.good && open <= 1 -> if (r.sure > 0) "$sure Check that you copied the question correctly: the first line is where the work starts." else "${r.by} found no mistake."
            r.good -> "The steps with a question mark are not checked."
            else -> "It can check equations with one letter, and sums. For other work, add an AI in Settings, Daily lesson."
        }, color = extra.muted, modifier = Modifier.padding(top = 6.dp))
        if (!r.good && r.by.isEmpty()) TextButton(onClick = { onOpen("settings/DAILY") }) { Text("Open Settings") }
    }
    if (r.next.isNotEmpty()) Similar(r)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton("Correct the text", Modifier.weight(1f), onClick = onEdit)
        GhostButton("Mark other work", Modifier.weight(1f), color = MaterialTheme.colorScheme.primary, onClick = onNew)
    }
    if (r.by.isNotEmpty()) Text("${r.by} read this work. It can make mistakes. If a line is not what you wrote, correct the text.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

/** A new question of the same kind. Its answer comes from the phone when it is an equation or a sum. */
@Composable
private fun Similar(r: MarkWork.Result) {
    var q by remember(r) { mutableStateOf(r.next to r.answer) }
    val own = remember(r) { MarkWork.similar(r.steps.map { it.text }) != null }
    var yours by remember(q) { mutableStateOf("") }
    /** 1 right, 2 wrong, 3 only look. */
    var said by remember(q) { mutableStateOf(0) }
    val focus = LocalFocusManager.current
    fun check() { focus.clearFocus(); said = when (MarkWork.right(yours, q.second)) { true -> 1; false -> 2; null -> 3 } }
    AppCard(Modifier.fillMaxWidth()) {
        Text("Try a similar one", style = MaterialTheme.typography.titleMedium)
        Text(raised(MarkWork.pretty(q.first)), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 8.dp))
        if (said == 0 || said == 2) {
            OutlinedTextField(yours, { yours = it.take(120); said = 0 }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Your answer") }, shape = RoundedCornerShape(18.dp), isError = said == 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { if (yours.isNotBlank()) check() }))
            if (said == 2) Text("Not yet. Do it on paper, one step on each line.", color = tone.Rose, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("Check", Modifier.weight(1f), enabled = yours.isNotBlank(), height = 48.dp) { check() }
                GhostButton("Show the answer", Modifier.weight(1f)) { said = 3 }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (said == 1) { val c = tone.Mint; Canvas(Modifier.size(28.dp)) { tick(c, 4.dp.toPx()) }; Spacer(Modifier.width(12.dp)) }
                Text(raised(if (said == 1) "Right: ${MarkWork.pretty(q.second)}" else "The answer: ${MarkWork.pretty(q.second)}"), style = MaterialTheme.typography.titleMedium, color = if (said == 1) tone.Mint else MaterialTheme.colorScheme.onSurface)
            }
            if (own) GhostButton("Another one", Modifier.padding(top = 10.dp)) { MarkWork.similar(r.steps.map { it.text })?.let { q = it } }
        }
    }
}
