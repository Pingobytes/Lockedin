package com.lockedin.morning.ui.toolbox

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Daily
import com.lockedin.morning.learn.Days
import com.lockedin.morning.learn.Keep
import com.lockedin.morning.learn.Kind
import com.lockedin.morning.learn.Questions
import com.lockedin.morning.learn.Talk
import com.lockedin.morning.learn.WordList
import com.lockedin.morning.learn.Words
import com.lockedin.morning.ui.main.shortDay
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

private const val MAX_ENTRIES = 1500

/** A card with one text in the middle, as large as the phone font asks for. */
@Composable
internal fun BigCard(label: String, text: String, modifier: Modifier = Modifier) = AppCard(modifier.fillMaxWidth().heightIn(min = 140.dp)) {
    Text(label, Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, color = extra.muted, textAlign = TextAlign.Center)
    Spacer(Modifier.height(10.dp))
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
}

// ---------- Wins log

@Composable
internal fun ColumnScope.WinsTool() {
    val pad = rememberPad(App.settings::toolWins, MAX_ENTRIES)
    val today = LocalDate.now()
    var old by rememberSaveable { mutableLongStateOf(0L) }
    var more by rememberSaveable { mutableIntStateOf(30) }
    val n = pad.all.size
    val drop = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val glass = tone.Sky; val lid = tone.Gold; val balls = toolColors()
    Art("A jar with $n wins", 62f) { u ->
        // A full jar holds 60. After that, a full jar goes to the shelf.
        val jars = if (n == 0) 0 else (n - 1) / 60
        val inJar = n - jars * 60
        stick(u, 4f, 59f, 96f, 59f, lid.copy(alpha = 0.6f), 1.6f)
        for (i in 0 until minOf(jars, 6)) {
            val x = if (i % 2 == 0) 6f + (i / 2) * 9f else 86f - (i / 2) * 9f
            block(u, x, 47f, 8f, 11f, balls[i % balls.size].copy(alpha = 0.6f), 2f); block(u, x + 1.5f, 45f, 5f, 2f, lid)
        }
        block(u, 33f, 10f, 34f, 48f, glass.copy(alpha = 0.12f), 7f)
        for (i in 0 until inJar) {
            val x = 38f + (i % 5) * 6f + if ((i / 5) % 2 == 1) 1f else -1f
            val y = 54f - (i / 5) * 3.6f
            val fall = if (i == inJar - 1) (1f - drop.value) * (y - 6f) else 0f
            disc(u, x, y - fall, 2.8f, balls[(i + jars) % balls.size])
        }
        edge(u, 33f, 10f, 34f, 48f, glass, 7f)
        block(u, 37f, 5f, 26f, 5f, lid, 1.5f)
        stick(u, 37f, 17f, 37f, 34f, glass.copy(alpha = 0.6f), 1.2f)
    }
    Text(if (n == 1) "1 win in your jar" else "$n wins in your jar", style = MaterialTheme.typography.titleLarge)
    AddField("A small win today", !pad.full) {
        pad.put(Keep.Rec().with("name" to it, "day" to today.toString()))
        scope.launch { drop.snapTo(0f); drop.animateTo(1f, tween(700)) }
    }
    if (n == 0) Nothing("Got out of bed? Sent that message? Each small win counts.")
    else GhostButton("Read a random old win") {
        val before = pad.all.filter { it["day"] < today.toString() }.ifEmpty { pad.all }
        old = Keep.pick(before, old, java.util.Random())?.id ?: 0L
    }
    pad.all.firstOrNull { it.id == old }?.let { r -> BigCard(Keep.day(r["day"])?.let(::shortDay) ?: "A win", r.name) }
    var last = ""
    pad.all.sortedByDescending { it["day"] }.take(more).forEach { r ->
        if (r["day"] != last) { last = r["day"]; SectionTitle(if (last == today.toString()) "Today" else Keep.day(last)?.let(::shortDay) ?: "Some day") }
        RecCard(pad, r)
    }
    if (n > more) TextButton({ more += 30 }) { Text("Show more") }
    pad.Dialogs("win", listOf(Field.Line("name", "Your win"), Field.Day("day", "Day")))
}

// ---------- Kindness cards

@Composable
internal fun ColumnScope.KindTool() {
    val today = LocalDate.now()
    val drawn = watch { App.settings.toolKindDrawn } == today.toString()
    val done = Days.read(watch { App.settings.toolKindDone })
    val flip = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val back = tone.Rose; val front = tone.Gold; val card = extra.card
    Art(if (drawn) "Today's kindness card" else "A deck of kindness cards", 56f) { u ->
        val wide = abs(1f - flip.value * 2f).coerceAtLeast(0.04f)
        val face = drawn && flip.value >= 0.5f
        if (!drawn) for (i in 2 downTo 1) rotate(i * 6f, Offset(50f * u, 50f * u)) { block(u, 35f, 6f, 30f, 44f, back.copy(alpha = 0.3f), 4f) }
        scale(wide, 1f, Offset(50f * u, 28f * u)) {
            block(u, 35f, 6f, 30f, 44f, card, 4f)
            block(u, 35f, 6f, 30f, 44f, (if (face) front else back).copy(alpha = if (face) 0.25f else 0.8f), 4f)
            edge(u, 35f, 6f, 30f, 44f, if (face) front else back, 4f)
            val c = if (face) back else card
            val heart = Path().apply {
                moveTo(50f * u, 37f * u)
                cubicTo(34f * u, 27f * u, 42f * u, 15f * u, 50f * u, 23f * u)
                cubicTo(58f * u, 15f * u, 66f * u, 27f * u, 50f * u, 37f * u)
            }
            drawPath(heart, c)
        }
    }
    if (!drawn) {
        BigButton("Draw today's card") {
            App.settings.toolKindDrawn = today.toString()
            scope.launch { flip.snapTo(0f); flip.animateTo(1f, tween(700)) }
        }
    } else {
        BigCard("Today's kind act", Kind.ACTS[Daily.index(today, Kind.ACTS.size)])
        if (today in done) {
            Text("Done. That was kind of you.", style = MaterialTheme.typography.titleMedium, color = tone.Mint)
            TextButton({ App.settings.toolKindDone = Days.write(done - today) }) { Text("Undo") }
        } else BigButton("I did it") { App.settings.toolKindDone = Days.write(done + today) }
    }
    Text("Kind acts done: ${done.size}", style = MaterialTheme.typography.titleLarge)
}

// ---------- Daily question

@Composable
internal fun ColumnScope.QuestionTool() {
    val pad = rememberPad(App.settings::toolQuestions, MAX_ENTRIES)
    val today = LocalDate.now()
    val question = Questions.ALL[Daily.index(today, Questions.ALL.size)]
    val now = pad.all.firstOrNull { it["day"] == today.toString() }
    var text by rememberSaveable(today.toString(), now?.name) { mutableStateOf(now?.name.orEmpty()) }
    val glow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { glow.animateTo(1f, tween(1400)) }
    val a = tone.Iris; val b = tone.Gold
    Art("A thought bubble", 40f) { u ->
        disc(u, 50f, 17f, 14f * glow.value, a.copy(alpha = 0.2f))
        for ((x, y, r) in listOf(Triple(38f, 19f, 9f), Triple(50f, 13f, 11f), Triple(62f, 19f, 9f), Triple(50f, 22f, 10f))) disc(u, x, y, r * glow.value, a.copy(alpha = 0.35f))
        disc(u, 36f, 32f, 3f * glow.value, a.copy(alpha = 0.35f)); disc(u, 30f, 37f, 1.8f * glow.value, a.copy(alpha = 0.35f))
        // One spark for each answer, up to 12.
        for (i in 0 until minOf(pad.all.size, 12)) disc(u, if (i < 6) 6f + (i % 3) * 6f else 76f + (i % 3) * 8f, 6f + (i / 3 % 2) * 14f + (i % 3) * 3f, 1.4f, b)
    }
    BigCard("Today's question", question)
    OutlinedTextField(text, { text = it.take(2000) }, Modifier.fillMaxWidth(), minLines = 3, maxLines = 8, label = { Text("Your answer") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    BigButton(if (now == null) "Save" else "Save the change", enabled = text.isNotBlank() && text.trim() != now?.name && (now != null || !pad.full)) {
        pad.put((now ?: Keep.Rec()).with("name" to text, "day" to today.toString(), "q" to question))
    }
    val past = pad.all.filter { it["day"] != today.toString() }.sortedByDescending { it["day"] }
    if (past.isNotEmpty()) SectionTitle("Past answers")
    searched(past, listOf("name", "q"), "Find in your answers").take(50).forEach { r ->
        RecCard(pad, r, title = r["q"], lines = listOf(r.name, Keep.day(r["day"])?.let(::shortDay).orEmpty()))
    }
    pad.Dialogs("answer", listOf(Field.Many("name", "Your answer"))) { r -> "the answer of " + (Keep.day(r["day"])?.let(::shortDay) ?: "this day") }
}

// ---------- Conversation starters

@Composable
internal fun ColumnScope.TalkTool() {
    var group by rememberSaveable { mutableIntStateOf(0) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val seed by rememberSaveable { mutableLongStateOf(System.nanoTime()) }
    val (name, list) = Talk.GROUPS[group]
    val order = remember(group, seed) { list.shuffled(java.util.Random(seed + group)) }
    val slide = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    fun go(by: Int) = scope.launch {
        slide.animateTo(-by.toFloat(), tween(140))
        at = Math.floorMod(at + by, list.size)
        slide.snapTo(by.toFloat())
        slide.animateTo(0f, tween(180))
    }
    val swipe by rememberUpdatedState<(Int) -> Unit> { go(it) }
    Chips(Talk.GROUPS.map { it.first }, group) { group = it; at = 0 }
    val a = tone.Sky; val b = tone.Rose
    Art("Two speech bubbles", 34f) { u ->
        val bob = slide.value * 3f
        block(u, 18f, 3f + bob, 34f, 19f, a.copy(alpha = 0.85f), 9f); stick(u, 24f, 20f + bob, 20f, 29f, a.copy(alpha = 0.85f), 3f)
        block(u, 50f, 11f - bob, 32f, 18f, b.copy(alpha = 0.85f), 9f); stick(u, 76f, 27f - bob, 82f, 32f, b.copy(alpha = 0.85f), 3f)
        for (i in 0..2) { disc(u, 27f + i * 8f, 12.5f + bob, 2f, Color.White); disc(u, 58f + i * 8f, 20f - bob, 2f, Color.White) }
    }
    var pulled = 0f
    Box(Modifier.fillMaxWidth().graphicsLayer { translationX = slide.value * size.width * 0.5f; alpha = 1f - abs(slide.value) }
        .pointerInput(group) {
            detectHorizontalDragGestures(onDragStart = { pulled = 0f }, onDragEnd = { if (abs(pulled) > 60.dp.toPx()) swipe(if (pulled < 0) 1 else -1) }) { _, d -> pulled += d }
        }) {
        BigCard("$name · ${at + 1} of ${list.size}", order[at.coerceIn(order.indices)])
    }
    BigButton("Next question") { go(1) }
    GhostButton("Back one") { go(-1) }
    Text("You can also swipe the card.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

// ---------- Word of the day

@Composable
internal fun ColumnScope.WordTool() {
    val today = LocalDate.now()
    val word = WordList.ALL[Daily.index(today, WordList.ALL.size)]
    val saved = Words.read(watch { App.settings.toolWords })
    var open by rememberSaveable { mutableStateOf("") }
    val write = remember { Animatable(0f) }
    LaunchedEffect(Unit) { write.animateTo(1f, tween(1500)) }
    val a = tone.Mint; val ink = tone.Iris; val star = tone.Gold
    val fav = word.word in saved
    Art("An open book", 42f) { u ->
        block(u, 14f, 6f, 36f, 32f, a.copy(alpha = 0.18f), 3f); block(u, 50f, 6f, 36f, 32f, a.copy(alpha = 0.28f), 3f)
        edge(u, 14f, 6f, 72f, 32f, a, 3f); stick(u, 50f, 6f, 50f, 38f, a, 1f)
        for (i in 0..7) {
            val x = if (i < 4) 19f else 55f
            val y = 13f + (i % 4) * 6f
            val part = (write.value * 8 - i).coerceIn(0f, 1f)
            if (part > 0f) stick(u, x, y, x + (if (i % 4 == 3) 14f else 25f) * part, y, ink.copy(alpha = 0.7f), 1.2f)
        }
        if (fav) drawPath(Path().apply { moveTo(72f * u, 2f * u); lineTo(80f * u, 2f * u); lineTo(80f * u, 18f * u); lineTo(76f * u, 14f * u); lineTo(72f * u, 18f * u); close() }, star)
    }
    AppCard(Modifier.fillMaxWidth()) {
        Text(word.word, style = MaterialTheme.typography.headlineLarge, color = tone.Mint)
        Spacer(Modifier.height(8.dp))
        Text(word.meaning, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("“${word.example}”", color = extra.muted)
    }
    BigButton(if (fav) "Remove from favourites" else "Save to favourites") {
        App.settings.toolWords = Words.write(if (fav) saved - word.word else listOf(word.word) + saved)
    }
    if (saved.isNotEmpty()) SectionTitle("Your favourites")
    saved.mapNotNull(WordList::find).forEach { w ->
        val shown = open == w.word
        AppCard(Modifier.fillMaxWidth(), onClick = { open = if (shown) "" else w.word }) {
            Text(w.word, style = MaterialTheme.typography.titleMedium)
            if (shown) {
                Text(w.meaning)
                Text("“${w.example}”", color = extra.muted)
                TextButton({ App.settings.toolWords = Words.write(saved - w.word) }) { Text("Remove") }
            }
        }
    }
}
