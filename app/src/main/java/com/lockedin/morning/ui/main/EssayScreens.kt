package com.lockedin.morning.ui.main

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.StudySession
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Essays
import com.lockedin.morning.learn.Essays.Essay
import com.lockedin.morning.learn.Recall
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun put(e: Essay) { App.settings.essays = Essays.put(App.settings.essays, e) }

@Composable
private fun Words(value: String, label: String, lines: Int = 1, max: Int = 600, hint: String? = null, set: (String) -> Unit) =
    OutlinedTextField(value, { set((if (lines == 1) it.replace("\n", "") else it).take(max)) }, Modifier.fillMaxWidth(), minLines = lines, singleLine = lines == 1, label = { Text(label) },
        placeholder = if (hint == null) null else ({ Text(hint, color = extra.muted) }), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

/** The essay as a page: each part is as high as its share of the words, and fills when its plan is ready. */
@Composable
private fun Shape(blocks: List<Essays.Block>, at: Int, small: Boolean = false, modifier: Modifier = Modifier, onPick: ((Int) -> Unit)? = null) {
    val total = blocks.sumOf { it.words }.coerceAtLeast(1)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (small) 2.dp else 5.dp)) {
        blocks.forEachIndexed { i, b ->
            val color = if (i == 0 || i == blocks.lastIndex) tone.Gold else tone.Sky
            val fill by animateFloatAsState(b.fill, label = "fill")
            val high = (if (small) 74 else 330) * b.words / total
            val shape = RoundedCornerShape(if (small) 3.dp else 10.dp)
            Row(Modifier.fillMaxWidth().heightIn(min = if (small) 5.dp else 48.dp).height(high.coerceAtLeast(if (small) 5 else 48).dp).clip(shape)
                .drawBehind { drawRect(color.copy(alpha = 0.16f)); drawRect(color.copy(alpha = 0.42f), size = Size(size.width * fill, size.height)) }
                .then(if (at == i) Modifier.border(2.dp, color, shape) else Modifier)
                .then(if (onPick != null) Modifier.clickable { onPick(i) } else Modifier).padding(horizontal = if (small) 0.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!small) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, style = MaterialTheme.typography.titleSmall)
                        if (high >= 44) Text(b.tip, style = MaterialTheme.typography.bodySmall, maxLines = if (high > 80) 2 else 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("${b.words}", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun EssaysScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) = LifePage("Essay planner", onBack) {
    val s = App.settings
    val list = watch { Essays.all(s.essays) }
    var ask by rememberSaveable { mutableStateOf("") }
    var words by rememberSaveable { mutableIntStateOf(800) }
    var adding by rememberSaveable { mutableStateOf(list.isEmpty()) }
    if (adding) AppCard(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("What is the question?", style = MaterialTheme.typography.titleLarge)
            Words(ask, "Essay question", lines = 2, max = 300, hint = "Was the war the main cause of the change?") { ask = it }
            Text("How many words?", style = MaterialTheme.typography.titleSmall)
            Chips { listOf(300, 500, 800, 1000, 1500, 2000, 3000).forEach { n -> SelectChip("$n", words == n) { words = n } } }
            BigButton("Plan this essay", enabled = ask.isNotBlank() && list.size < Essays.MAX) {
                val e = Essay(Time.now(), ask.trim(), target = words, paras = (1..(when { words <= 500 -> 2; words <= 1000 -> 3; words <= 1500 -> 4; else -> 5 })).map { Essays.Para(it) })
                put(e); ask = ""; adding = false; onOpen(e.id)
            }
        }
    }
    if (list.isNotEmpty()) SectionTitle("Your essays", action = if (adding) null else "New") { adding = true }
    list.asReversed().forEach { e ->
        AppCard(Modifier.fillMaxWidth(), onClick = { onOpen(e.id) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Shape(Essays.blocks(e), -1, small = true, modifier = Modifier.width(54.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.question, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    val n = Essays.words(e.draft)
                    Text(if (n == 0) "Plan ${(e.ready * 100).toInt()}% ready" else "$n of ${e.target} words", style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
fun EssayScreen(id: Long, onBack: () -> Unit, onWrite: () -> Unit) {
    val s = App.settings
    val e = watch { Essays.all(s.essays).firstOrNull { it.id == id } }
    if (e == null) { LaunchedEffect(Unit) { onBack() }; return }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var part by rememberSaveable { mutableIntStateOf(0) }
    var drop by remember { mutableStateOf(false) }
    if (drop) Confirm("Delete this essay?", "The plan, the quotes and the text go away. You cannot undo this. Cards that you made stay.", "Delete", { drop = false }) { s.essays = Essays.drop(s.essays, id); onBack() }
    LifePage("Essay", onBack) {
        Text(e.question, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
        Tabs(listOf("Plan", "Quotes", "Text"), tab) { tab = it }
        when (tab) {
            0 -> {
                Shape(Essays.blocks(e), part, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { part = it }
                Part(e, part.coerceIn(0, e.paras.size + 1)) { part = it }
                BigButton(if (e.draft.isBlank()) "Start to write" else "Write more", onClick = onWrite)
                TextButton({ drop = true }) { Text("Delete this essay", color = tone.Rose) }
            }
            1 -> Bank(e)
            else -> Checked(e, onWrite)
        }
    }
}

/** The fields of one part of the plan. */
@Composable
private fun Part(e: Essay, at: Int, go: (Int) -> Unit) = AppCard(Modifier.fillMaxWidth()) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (at) {
            0 -> {
                Text("Introduction", style = MaterialTheme.typography.titleLarge)
                Text("Give your answer to the question in one sentence. Each paragraph then proves it.", color = extra.muted)
                Words(e.thesis, "My answer", lines = 3) { put(e.copy(thesis = it)) }
            }
            e.paras.size + 1 -> {
                Text("Conclusion", style = MaterialTheme.typography.titleLarge)
                Text("Say your answer again in new words. Then say why it matters. Do not add new proof.", color = extra.muted)
                Words(e.close, "How I end", lines = 3) { put(e.copy(close = it)) }
            }
            else -> {
                val p = e.paras[at - 1]
                fun set(q: Essays.Para) = put(e.copy(paras = e.paras.map { if (it.id == p.id) q else it }))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Paragraph $at", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (e.paras.size > 1) TextButton({ put(e.copy(paras = e.paras.filter { it.id != p.id })); go(maxOf(0, at - 1)) }) { Text("Remove", color = tone.Rose) }
                }
                Words(p.point, "The idea", hint = "One reason why your answer is right") { set(p.copy(point = it)) }
                Text("The proof", style = MaterialTheme.typography.titleSmall)
                if (e.quotes.isEmpty()) Text("Add quotes and facts on the Quotes tab. Then choose them here.", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
                else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    e.quotes.forEach { q -> SelectChip("“${q.text.take(70)}${if (q.text.length > 70) "…" else ""}”", q.id in p.quotes, Modifier.fillMaxWidth()) { set(p.copy(quotes = if (q.id in p.quotes) p.quotes - q.id else p.quotes + q.id)) } }
                }
                Words(p.explain, "What the proof shows", lines = 2) { set(p.copy(explain = it)) }
                Words(p.link, "How this answers the question", lines = 2) { set(p.copy(link = it)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (at <= e.paras.size) GhostButton("Next part", Modifier.weight(1f)) { go(at + 1) }
            if (e.paras.size < Essays.MAX_PARAS) GhostButton("Add a paragraph", Modifier.weight(1f)) { put(Essays.addPara(e)); go(e.paras.size + 1) }
        }
    }
}

@Composable
private fun Bank(e: Essay) {
    var text by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableStateOf("") }
    var made by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AppCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Words(text, "Quote or fact", lines = 2, hint = "Type it word for word") { text = it }
            Words(from, "Where it is from", max = 80, hint = "Act 3, page 41") { from = it }
            BigButton("Add to the bank", enabled = text.isNotBlank()) { put(Essays.addQuote(e, text, from)); text = ""; made = null }
        }
    }
    if (e.quotes.isEmpty()) { Text("Collect your proof here first. Then the plan is quick.", color = extra.muted, modifier = Modifier.fillMaxWidth()); return }
    SectionTitle(if (e.quotes.size == 1) "1 quote" else "${e.quotes.size} quotes")
    e.quotes.forEach { q ->
        val places = e.paras.mapIndexedNotNull { i, p -> if (q.id in p.quotes) i + 1 else null }
        AppCard(Modifier.fillMaxWidth()) {
            Row {
                Column(Modifier.weight(1f)) {
                    Text("“${q.text}”", style = MaterialTheme.typography.titleMedium, lineHeight = 1.4.em)
                    Text(listOf(q.source, if (places.isEmpty()) "not used yet" else "in paragraph ${places.joinToString(" and ")}").filter { it.isNotEmpty() }.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall, color = if (places.isEmpty()) tone.Gold else extra.muted, modifier = Modifier.padding(top = 6.dp))
                }
                IconButton({ put(Essays.dropQuote(e, q.id)) }) { Icon(Icons.Rounded.Close, "Remove this quote", tint = extra.muted) }
            }
        }
    }
    val cards = Essays.cards(e)
    GhostButton(made ?: if (cards.size == 1) "Learn it by heart: make 1 card" else "Learn them by heart: make ${cards.size} cards") {
        if (made == null && cards.isNotEmpty()) scope.launch {
            val n = Recall.remake(StudySession(day = Time.today(), t = e.id, subject = "Essay ${e.question.take(60)}", kind = "essay", sec = 0, stops = 0, reached = true), Essays.text(e), cards)
            made = if (n == 0) "You have these cards already" else if (n == 1) "1 card made" else "$n cards made"
        }
    }
}

@Composable
private fun Checked(e: Essay, onWrite: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val notes = remember(e) { Essays.check(e) }
    var busy by remember { mutableStateOf(false) }
    var says by rememberSaveable { mutableStateOf("") }
    if (e.draft.isBlank()) {
        Text("You have no text yet. When you write, this page checks the length, the quotes, long sentences and words that come too often.", color = extra.muted, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        BigButton("Start to write", onClick = onWrite)
        return
    }
    val good = notes.count { it.good }
    SectionTitle("$good of ${notes.size} checks are good")
    Group { notes.sortedBy { it.good }.forEachIndexed { i, n -> if (i > 0) GroupLine(); LineRow(if (n.good) Icons.Rounded.Check else Icons.Rounded.Warning, n.title, n.text, tint = if (n.good) tone.Mint else tone.Gold) } }
    if (e.minutes > 0) Text("You wrote for ${e.minutes} minutes.", style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.fillMaxWidth())
    if (says.isNotEmpty()) AppCard(Modifier.fillMaxWidth()) { Text("What the AI thinks", style = MaterialTheme.typography.titleMedium); Text(says, lineHeight = 1.5.em, modifier = Modifier.padding(top = 8.dp)) }
    BigButton("Write more", onClick = onWrite)
    if (Ai.configured()) {
        if (busy) CircularProgressIndicator(Modifier.size(28.dp))
        else GhostButton("Ask the AI what to make better") {
            busy = true
            scope.launch { says = withContext(Dispatchers.IO) { try { Ai.ask(Essays.prompt(e)).trim() } catch (x: Exception) { "The AI did not answer: ${x.message}" } }; busy = false }
        }
        Text(Ai.where("the text of your essay") + ".", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
    GhostButton("Send the text to another app") { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Essays.text(e)), "Send the essay")) }
}

/** Only the text, the part that you write now, and the time. */
@Composable
fun EssayWriteScreen(id: Long, onBack: () -> Unit) {
    val s = App.settings
    val first = remember { Essays.all(s.essays).firstOrNull { it.id == id } }
    if (first == null) { LaunchedEffect(Unit) { onBack() }; return }
    val ctx = LocalContext.current
    var text by rememberSaveable { mutableStateOf(first.draft) }
    var minutes by rememberSaveable { mutableIntStateOf(0) }
    var start by rememberSaveable { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    val opened by rememberSaveable { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    var help by rememberSaveable { mutableStateOf(true) }
    val last by rememberUpdatedState(text)
    fun save(end: Boolean = false) { Essays.all(s.essays).firstOrNull { it.id == id }?.let { put(it.copy(draft = last, minutes = it.minutes + if (end) ((android.os.SystemClock.elapsedRealtime() - opened) / 60_000).toInt() else 0)) } }
    LaunchedEffect(Unit) { while (true) { now = android.os.SystemClock.elapsedRealtime(); delay(1000) } }
    LaunchedEffect(text) { delay(1200); if (text != first.draft) save() }
    DisposableEffect(Unit) { onDispose { if ((ctx as? android.app.Activity)?.isChangingConfigurations != true) save(end = true) } }
    BackHandler { onBack() }

    val e = first.copy(draft = text)
    val blocks = remember { Essays.blocks(first) }
    val n = Essays.words(text)
    val at = Essays.at(blocks, n)
    val sec = ((now - start) / 1000).toInt()
    val goal = Essays.pace(e.target, sec, minutes * 60)
    GrowPage(if (n == 1) "1 word" else "$n words", onBack) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 20.dp)) {
            // One strip for the whole essay: your words, and a mark where you should be now.
            val ink = MaterialTheme.colorScheme.onSurface
            val back = MaterialTheme.colorScheme.surfaceContainerHighest
            val (gold, sky) = tone.Gold to tone.Sky
            com.lockedin.morning.ui.theme.Box(Modifier.fillMaxWidth().height(22.dp).semantics { contentDescription = "$n of ${e.target} words. You are in: ${blocks[at].name}" }.drawBehind {
                val sum = blocks.sumOf { it.words }.toFloat(); val gap = 3.dp.toPx(); var from = 0; val h = 12.dp.toPx(); val y = (size.height - h) / 2
                blocks.forEachIndexed { i, b ->
                    val x = size.width * from / sum; val w = size.width * b.words / sum - gap
                    val c = if (i == 0 || i == blocks.lastIndex) gold else sky
                    drawRoundRect(back, androidx.compose.ui.geometry.Offset(x, y), Size(w, h), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                    val done = ((n - from).toFloat() / b.words).coerceIn(0f, 1f)
                    if (done > 0) drawRoundRect(c, androidx.compose.ui.geometry.Offset(x, y), Size(w * done, h), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                    from += b.words
                }
                if (minutes > 0) (size.width * (goal.toFloat() / e.target).coerceIn(0f, 1f)).let { x -> drawLine(ink, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 2.5.dp.toPx()) }
            })
            if (minutes == 0) Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Timed?", style = MaterialTheme.typography.bodyMedium, color = extra.muted)
                listOf(30, 45, 60).forEach { m -> SelectChip("$m min", false) { minutes = m; start = android.os.SystemClock.elapsedRealtime() } }
            } else {
                val left = minutes * 60 - sec
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(when { left <= 0 -> "The time is over. Read it once more."; left <= minutes * 6 -> "%d:%02d left. Read it again now.".format(left / 60, left % 60)
                        n + e.target / 20 < goal -> "%d:%02d left. Be a little quicker: %d words.".format(left / 60, left % 60, goal); else -> "%d:%02d left. You are on time.".format(left / 60, left % 60) },
                        style = MaterialTheme.typography.titleSmall, color = if (left <= 0) tone.Rose else if (n + e.target / 20 < goal) tone.Gold else tone.Mint, modifier = Modifier.weight(1f))
                    TextButton({ minutes = 0 }) { Text("Stop") }
                }
            }
            val b = blocks[at]
            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(extra.card).clickable { help = !help }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text("${b.name}, about ${b.words} words", style = MaterialTheme.typography.labelLarge, color = if (at == 0 || at == blocks.lastIndex) tone.Gold else tone.Sky)
                if (help) {
                    Text(b.tip, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    e.paras.getOrNull(at - 1)?.quotes?.mapNotNull(e::quote)?.forEach { q ->
                        val used = Essays.used(text, q)
                        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(enabled = !used) { text = (text.trimEnd() + " “${q.text}” ").take(Essays.MAX_DRAFT) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (used) Icons.Rounded.Check else Icons.Rounded.Warning, null, Modifier.size(16.dp), tint = if (used) tone.Mint else tone.Gold)
                            Spacer(Modifier.width(8.dp))
                            Text("“${q.text}”" + if (used) "" else "  Tap to add", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = extra.muted)
                        }
                    }
                }
            }
            BasicTextField(text, { text = it.take(Essays.MAX_DRAFT) }, Modifier.fillMaxWidth().weight(1f).padding(vertical = 12.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface, lineHeight = 1.6.em), cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                decorationBox = { field -> if (text.isEmpty()) Text("Write here. The app saves it by itself.", style = MaterialTheme.typography.bodyLarge, color = extra.muted); field() })
        }
    }
}
