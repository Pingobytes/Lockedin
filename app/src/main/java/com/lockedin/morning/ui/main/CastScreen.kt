package com.lockedin.morning.ui.main

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.CastMaker
import com.lockedin.morning.core.CastService
import com.lockedin.morning.core.Human
import com.lockedin.morning.core.Listen
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.toast
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Cast
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.TalkCoach
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

// ---------------------------------------------------------------------- the studio

/** The studio is the same in both themes: a warm room with two people. The first person is orange, the second one blue. */
private object Studio {
    val wall = Color(0xFF2B2145); val foam = Color(0xFF362A57); val table = Color(0xFF8A5A3C); val edge = Color(0xFF6E442B)
    val one = Color(0xFFFF9D5C); val two = Color(0xFF7CC7FF); val metal = Color(0xFFD9D3E8); val dark = Color(0xFF1A1330); val red = Color(0xFFFF5A5A)
}
internal fun hosts(): Pair<Int, Int> = App.settings.castHosts.split(',').mapNotNull { it.toIntOrNull()?.takeIf { i -> i in Human.PEOPLE.indices } }.let { if (it.size == 2) it[0] to it[1] else 0 to 6 }
internal fun hostNames() = hosts().let { Human.PEOPLE[it.first].name to Human.PEOPLE[it.second].name }

/** One person at the table, who looks to the middle. [talk] from 0 to 1 opens the mouth. */
private fun DrawScope.person(x: Float, base: Float, u: Float, color: Color, look: Float, talk: Float, long: Boolean) {
    val head = Offset(x, base - 78 * u - talk * 2 * u)
    // Shoulders in a jumper.
    drawPath(Path().apply { moveTo(x - 44 * u, base); cubicTo(x - 42 * u, base - 40 * u, x - 22 * u, base - 44 * u, x, base - 44 * u); cubicTo(x + 22 * u, base - 44 * u, x + 42 * u, base - 40 * u, x + 44 * u, base); close() }, color)
    val skin = if (long) Color(0xFFF2C6A0) else Color(0xFFC98F66); val hair = if (long) Color(0xFF5B2E1F) else Color(0xFF231815)
    if (long) drawRoundRect(hair, head + Offset(-27 * u, -20 * u), Size(54 * u, 56 * u), CornerRadius(24 * u))
    drawRect(skin, head + Offset(-7 * u, 18 * u), Size(14 * u, 18 * u))
    drawCircle(skin, 24 * u, head)
    drawArc(hair, 180f, 180f, true, head + Offset(-25 * u, -28 * u), Size(50 * u, 44 * u))
    // Headphones.
    drawArc(Studio.dark, 190f, 160f, false, head + Offset(-28 * u, -31 * u), Size(56 * u, 56 * u), style = Stroke(5 * u, cap = StrokeCap.Round))
    drawRoundRect(Studio.dark, head + Offset(-look * 26 * u - 6 * u, -9 * u), Size(12 * u, 22 * u), CornerRadius(6 * u))
    val eye = head + Offset(look * 8 * u, -1 * u)
    drawCircle(Studio.dark, 2.4f * u, eye + Offset(-7 * u, 0f)); drawCircle(Studio.dark, 2.4f * u, eye + Offset(7 * u, 0f))
    val m = head + Offset(look * 9 * u, 11 * u)
    if (talk > 0.12f) drawOval(Color(0xFF7A2F3A), m + Offset(-5 * u, -3 * u - talk * 2 * u), Size(10 * u, (3 + 8 * talk) * u))
    else drawArc(Color(0xFF7A2F3A), 20f, 140f, false, m + Offset(-6 * u, -6 * u), Size(12 * u, 8 * u), style = Stroke(2 * u, cap = StrokeCap.Round))
}

/** A microphone on an arm. It comes from the side of the person. */
private fun DrawScope.mic(at: Offset, from: Offset, u: Float, on: Boolean, color: Color) {
    val joint = Offset((at.x + from.x) / 2, minOf(at.y, from.y) - 14 * u)
    drawLine(Studio.metal, from, joint, 3 * u, StrokeCap.Round); drawLine(Studio.metal, joint, at, 3 * u, StrokeCap.Round); drawCircle(Studio.metal, 4 * u, joint)
    drawRoundRect(Studio.dark, at + Offset(-9 * u, -13 * u), Size(18 * u, 26 * u), CornerRadius(9 * u))
    drawRoundRect(if (on) color else Studio.metal, at + Offset(-9 * u, 3 * u), Size(18 * u, 4 * u), CornerRadius(2 * u))
}

/** [host] = who speaks now, or -1. [part] = how much of the sound wave on the wall is bright. */
@Composable
private fun StudioArt(host: Int, part: Float, making: Boolean, modifier: Modifier = Modifier) {
    val t = if (host >= 0 || making) com.lockedin.morning.ui.ease.steady(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), 0.3f).value else 0f
    val fill by animateFloatAsState(part, tween(500), label = "fill")
    val names = watch { hostNames() }; val women = watch { hosts() }.let { Human.PEOPLE[it.first].woman to Human.PEOPLE[it.second].woman }
    Canvas(modifier.fillMaxWidth().height(212.dp).clip(RoundedCornerShape(24.dp)).semantics { contentDescription = "${names.first} and ${names.second} in a studio" }) {
        val w = size.width; val h = size.height; val u = minOf(w / 360.dp.toPx(), 1.25f) * 1.dp.toPx()
        drawRect(Studio.wall)
        // Foam on the wall.
        val s = 30 * u; var y = 0f; var k = 0
        while (y < h) { var x = if (k % 2 == 0) 0f else -s / 2; while (x < w) { drawPath(Path().apply { moveTo(x + 3 * u, y + s - 3 * u); lineTo(x + s / 2, y + 5 * u); lineTo(x + s - 3 * u, y + s - 3 * u); close() }, Studio.foam); x += s }; y += s; k++ }
        // The lamp is on while the phone makes the sound.
        val lamp = Offset(w / 2, 26 * u); val glow = if (making) 0.6f + 0.4f * sin(t * 2 * PI).toFloat() else 0f
        if (making) drawCircle(Studio.red.copy(alpha = 0.25f * glow), 34 * u, lamp)
        drawRoundRect(if (making) Studio.red else Studio.foam, lamp + Offset(-30 * u, -11 * u), Size(60 * u, 22 * u), CornerRadius(7 * u)); drawCircle(if (making) Color.White else Studio.metal.copy(alpha = 0.5f), 4 * u, lamp)
        // The sound between them.
        val from = w * 0.36f; val wide = w * 0.28f; val n = 15; val mid = h * 0.47f
        for (i in 0 until n) {
            val live = if (host >= 0) 0.35f + 0.65f * abs(sin(t * 2 * PI * (1 + i % 3) + i * 1.3)).toFloat() else 0.3f + 0.12f * (i * 7 % 5)
            val hh = (10 + 34 * live * sin(PI * (i + 1) / (n + 1)).toFloat()) * u; val x = from + wide * (i + 0.5f) / n
            drawLine(if ((i + 0.5f) / n <= fill) (if (host == 1) Studio.two else Studio.one) else Studio.metal.copy(alpha = 0.28f), Offset(x, mid - hh / 2), Offset(x, mid + hh / 2), wide / n * 0.5f, StrokeCap.Round)
        }
        val base = h - 34 * u; val a = Offset(w * 0.2f, base); val b = Offset(w * 0.8f, base)
        val open = abs(sin(t * 2 * PI * 5) * sin(t * 2 * PI * 2 + 1)).toFloat()
        person(a.x, a.y, u, Studio.one, 1f, if (host == 0) open else 0f, women.first); person(b.x, b.y, u, Studio.two, -1f, if (host == 1) open else 0f, women.second)
        mic(Offset(a.x + 46 * u, base - 62 * u), Offset(a.x + 70 * u, base + 4 * u), u, host == 0, Studio.one); mic(Offset(b.x - 46 * u, base - 62 * u), Offset(b.x - 70 * u, base + 4 * u), u, host == 1, Studio.two)
        drawRect(Studio.table, Offset(0f, base), Size(w, h - base)); drawRect(Studio.edge, Offset(0f, base), Size(w, 4 * u))
    }
}

// ---------------------------------------------------------------------- make one

private suspend fun lessons(): List<Video> = withContext(Dispatchers.IO) { App.db.videos().doneNow().filter { body(it).length >= Cast.MIN_TEXT }.take(40) }
private fun body(v: Video) = listOf(v.summary, v.notes).filter { it.isNotBlank() }.joinToString("\n\n")

@Composable
fun CastScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Study podcast", onBack) { pad ->
    val ctx = LocalContext.current; val s = App.settings; val scope = rememberCoroutineScope()
    val work by CastMaker.state.collectAsState(); val fresh by CastMaker.fresh.collectAsState()
    DisposableEffect(Unit) { CastMaker.watched = true; onDispose { CastMaker.watched = false } }
    val making = work?.takeIf { it.story.isEmpty() }
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(fresh) { val id = fresh; if (id != null && asked) { asked = false; CastMaker.fresh.value = null; if (CastMaker.byId(id)?.story == "") onOpen("podcast/$id") } }

    var from by rememberSaveable { mutableIntStateOf(0) }
    var source by rememberSaveable { mutableStateOf("") }
    var max by rememberSaveable { mutableIntStateOf(20) }
    var lesson by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var ai by rememberSaveable { mutableStateOf(false) }
    var pick by rememberSaveable { mutableIntStateOf(-1) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    val think = watch { s.castThink }; val names = watch { hostNames() }; val who = watch { hosts() }
    val exams = watch { Exams.coming().filter { it.notes.isNotEmpty() } }
    val list by produceState(emptyList<Video>()) { value = lessons() }
    val cards by produceState(emptyList<Pair<String, String>>(), source, max) { value = Listen.cards(source, max).map { it.front to Listen.answer(it) } }
    val done = watch { CastMaker.all(ctx) }.filter { it.story.isEmpty() }
    val chosen = list.firstOrNull { it.id == lesson } ?: list.firstOrNull()
    val name = when (from) { 0 -> exams.firstOrNull { it.id == source }?.title ?: "your cards"; 1 -> chosen?.title.orEmpty(); else -> title.ifBlank { "your notes" } }
    val talk = remember(from, cards, chosen, text, title, think, names) { when (from) {
        0 -> Cast.fromCards(name, cards, names, think)
        1 -> chosen?.let { Cast.fromText(it.title, body(it), it.takeaways.lines().filter { l -> l.isNotBlank() }, names) }.orEmpty()
        else -> if (text.length >= Cast.MIN_TEXT) Cast.fromText(name, text, emptyList(), names) else emptyList()
    } }
    fun make() {
        problem = ""
        scope.launch {
            var t = talk
            if (ai && from != 0 && Ai.configured()) {
                busy = true
                val own = if (from == 1) chosen?.let { body(it) }.orEmpty() else text
                val got = withContext(Dispatchers.IO) { try { Cast.fromAi(Ai.ask(Cast.prompt(name, own, names))) } catch (_: Exception) { null } }
                busy = false
                if (got == null) { problem = "Your AI did not write a talk of two people. Try again, or turn off the AI."; return@launch }
                t = got
            }
            asked = true
            CastMaker.start(ctx, name.replaceFirstChar { it.uppercase() }, t, who)
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        item(key = "studio") {
            StudioArt(if (making?.making == true) making.host else -1, making?.part ?: 0f, making?.making == true)
            if (work == null) {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(names.first to Studio.one, names.second to Studio.two).forEachIndexed { i, (n, c) -> Text(n + if (pick == i) "" else ", change", Modifier.clip(CircleShape).clickable(role = Role.Button) { pick = if (pick == i) -1 else i }.padding(horizontal = 14.dp, vertical = 12.dp),
                        MaterialTheme.colorScheme.onSurface, MaterialTheme.typography.labelLarge); if (i == 0) Spacer(Modifier.weight(1f)) }
                }
                if (pick >= 0) Chips(Modifier.padding(bottom = 8.dp)) { Human.PEOPLE.forEachIndexed { i, p ->
                    val other = if (pick == 0) who.second else who.first
                    if (i != other) SelectChip(p.name, i == if (pick == 0) who.first else who.second) { s.castHosts = if (pick == 0) "$i,${who.second}" else "${who.first},$i"; pick = -1 }
                } }
            }
        }
        val w = work
        if (w != null) item(key = "work") {
            Column(Modifier.padding(top = 14.dp)) {
                Text(if (w.error.isNotEmpty()) "It did not work" else if (w.story.isEmpty()) w.title else "A sleep story is first in line", style = MaterialTheme.typography.titleLarge)
                Text(w.error.ifEmpty { left(w) + " You can leave this page: a notification tells you when it is ready." }, Modifier.padding(top = 4.dp, bottom = 12.dp), extra.muted, MaterialTheme.typography.bodyMedium)
                if (w.making) com.lockedin.morning.ui.theme.Bar(w.part, color = if (w.host == 0) Studio.one else Studio.two)
                Spacer(Modifier.height(12.dp))
                GhostButton(if (w.making) "Cancel" else "Close") { CastMaker.stop() }
            }
        } else item(key = "make") {
            Column {
                VoiceHint(Modifier.padding(bottom = 12.dp))
                Tabs(listOf("Cards", "A lesson", "Your text"), from) { from = it; problem = "" }
                Spacer(Modifier.height(14.dp))
                when (from) {
                    0 -> {
                        Text("${names.first} asks. You think. ${names.second} answers.", color = extra.muted, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Chips { SelectChip("Review", source == "") { source = "" }; exams.forEach { e -> SelectChip(e.title, source == e.id) { source = e.id } } }
                        Text("How many cards", Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
                        Chips { listOf(10, 20, 40).forEach { n -> SelectChip("$n", max == n) { max = n } } }
                        Text("Time to think", Modifier.padding(top = 14.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
                        Chips { listOf(0, 4, 8).forEach { n -> SelectChip(if (n == 0) "None" else "$n seconds", think == n) { s.castThink = n } } }
                    }
                    1 -> if (list.isEmpty()) Text("Finish a lesson with a summary or notes first. Or use your own text.", color = extra.muted) else Group {
                        list.take(6).forEachIndexed { i, v -> if (i > 0) GroupLine(16.dp); val on = v.id == chosen?.id
                            LineRow(null, v.title, "${TalkCoach.words(body(v))} words of notes", onClick = { lesson = v.id }, end = { Dot(on) }) }
                    }
                    else -> {
                        OutlinedTextField(title, { title = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Title") }, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(text, { text = it.take(Cast.MAX_TEXT) }, Modifier.fillMaxWidth(), minLines = 5, maxLines = 10, label = { Text("Your notes") }, placeholder = { Text("Paste a page of your notes here", color = extra.muted) })
                        if (text.isNotEmpty() && text.length < Cast.MIN_TEXT) Text("${Cast.MIN_TEXT - text.length} more letters, then it is long enough.", Modifier.padding(top = 6.dp), extra.muted, MaterialTheme.typography.bodySmall)
                    }
                }
                if (from != 0 && Ai.configured()) { Spacer(Modifier.height(10.dp)); SwitchRow("Your AI writes the talk", ai, "It sounds more like two friends. " + Ai.where("your notes") + ".") { ai = it } }
                if (problem.isNotEmpty()) Text(problem, Modifier.padding(top = 10.dp), com.lockedin.morning.ui.theme.tone.Gold)
                Spacer(Modifier.height(16.dp))
                BigButton(when { busy -> "Your AI writes the talk…"; talk.isEmpty() -> "Make the podcast"; else -> "Make the podcast, about ${Cast.minutes(Cast.guess(talk))} min" }, enabled = talk.isNotEmpty() && !busy) { make() }
                if (from == 0 && cards.isEmpty()) Text("You have no cards here yet. Finish a lesson, or make cards in Study.", Modifier.padding(top = 8.dp), extra.muted, MaterialTheme.typography.bodySmall)
            }
        }
        if (done.isNotEmpty()) item(key = "yours") {
            SectionTitle("Your podcasts")
            val places = watch { CastService.places(s.castAt) }
            Group { done.forEachIndexed { i, e ->
                if (i > 0) GroupLine(16.dp)
                val p = places[e.id] ?: 0
                LineRow(null, e.title, "${Cast.minutes(e.ms)} min" + if (p > 0) ", ${Cast.minutes(e.ms - p)} left" else "", onClick = { onOpen("podcast/${e.id}") }, end = {
                    Ring(p / e.ms.coerceAtLeast(1).toFloat(), Modifier.size(42.dp), color = Studio.one, stroke = 3.dp) { Icon(Icons.Rounded.PlayArrow, "Open", Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary) }
                })
            } }
        }
    }
}
@Composable internal fun Dot(on: Boolean) { val c = MaterialTheme.colorScheme.primary; val o = extra.stroke; Canvas(Modifier.size(22.dp).semantics { contentDescription = if (on) "Chosen" else "" }) { drawCircle(if (on) c else o, size.minDimension / 2 - 2.dp.toPx(), style = Stroke(2.dp.toPx())); if (on) drawCircle(c, size.minDimension / 4) } }
internal fun left(w: CastMaker.State): String = "${(w.part * 100).toInt()}% ready." + when { w.left < 0 -> ""; w.left < 60 -> " Less than a minute left."; else -> " About ${(w.left + 59) / 60} min left." }

// ---------------------------------------------------------------------- the player

@Composable
fun CastPlayerScreen(id: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val e = remember(id) { CastMaker.byId(id) }
    GrowPage(e?.title ?: "Study podcast", onBack) { pad ->
        if (e == null) { Text("This podcast is not here any more.", Modifier.padding(pad).padding(20.dp)); return@GrowPage }
        val live by CastService.now.collectAsState(); val now = live?.takeIf { it.id == id }
        val turns by produceState(emptyList<Cast.Turn>()) { value = withContext(Dispatchers.IO) { CastMaker.turns(ctx, id) } }
        var drag by remember { mutableFloatStateOf(-1f) }
        val ms = now?.at ?: CastService.place(id); val on = now?.playing == true
        val at = Cast.turnAt(turns, ms); val host = turns.getOrNull(at)?.host ?: 0
        val list = rememberLazyListState(); var follow by remember { mutableStateOf(true) }
        var ask by remember { mutableStateOf(false) }; val speed = watch { App.settings.castSpeed }
        LaunchedEffect(at, turns.size) { if (follow && at >= 0 && turns.isNotEmpty()) list.animateScrollToItem((at - 1).coerceAtLeast(0)) }
        LaunchedEffect(list.isScrollInProgress) { if (!list.isScrollInProgress) { delay(5000); follow = true } }
        fun go(to: Int) { follow = true; if (now == null) CastService.play(ctx, e, to) else CastService.seek(to) }
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
            StudioArt(if (on) host else -1, ms / e.ms.coerceAtLeast(1).toFloat(), false)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, contentPadding = PaddingValues(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(turns) { i, t ->
                    val c = if (t.host == 0) Studio.one else Studio.two; val here = i == at
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (t.host == 0) Arrangement.Start else Arrangement.End) {
                        Text(t.text, Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp, 18.dp, if (t.host == 0) 18.dp else 4.dp, if (t.host == 0) 4.dp else 18.dp)).background(if (here) c else c.copy(alpha = 0.14f)).clickable(role = Role.Button, onClickLabel = "Play from here") { go(t.at) }.padding(horizontal = 14.dp, vertical = 10.dp),
                            if (here) Studio.dark else MaterialTheme.colorScheme.onSurface.copy(alpha = if (i < at) 0.6f else 0.95f), MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (turns.isNotEmpty()) PodcastQuestion(turns, at) { if (on) CastService.toggle() }
            Slider(if (drag >= 0) drag else ms / e.ms.coerceAtLeast(1).toFloat(), { drag = it }, Modifier.fillMaxWidth().height(36.dp).semantics { contentDescription = "Place in the podcast" }, onValueChangeFinished = { go((drag * e.ms).toInt()); drag = -1f })
            Row { Text(TalkCoach.clock((if (drag >= 0) (drag * e.ms).toInt() else ms) / 1000), color = extra.muted, style = MaterialTheme.typography.labelMedium); Spacer(Modifier.weight(1f)); Text(TalkCoach.clock(e.ms / 1000), color = extra.muted, style = MaterialTheme.typography.labelMedium) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                TextButton({ App.settings.castSpeed = CastService.SPEEDS.let { it[(it.indexOf(speed) + 1) % it.size] }; CastService.speed() }, Modifier.semantics { contentDescription = "Speed, now ${speed / 100f} times" }) { Text("${if (speed % 100 == 0) "${speed / 100}" else "${speed / 100f}"}×", style = MaterialTheme.typography.titleMedium) }
                Skip("15", false) { if (now != null) CastService.by(-15_000) }
                Box(Modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(role = Role.Button) { follow = true; if (now == null) CastService.play(ctx, e) else CastService.toggle() }, contentAlignment = Alignment.Center) {
                    Icon(if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (on) "Pause" else "Play", Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                Skip("15", true) { if (now != null) CastService.by(15_000) }
                Row { IconButton({ ask = true }) { Icon(Icons.Rounded.Delete, "Delete", tint = extra.muted) } }
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (Build.VERSION.SDK_INT >= 29) Act(Icons.Rounded.Download, "Save to Music", Modifier.weight(1f)) { toast(ctx, if (CastMaker.toMusic(ctx, e)) "Saved in Music → LockedIn." else "The phone could not save it.") }
                Act(Icons.Rounded.Share, "Share", Modifier.weight(1f)) { share(ctx, e) }
            }
            Spacer(Modifier.navigationBarsPadding().height(14.dp))
        }
        if (ask) AlertDialog({ ask = false }, title = { Text("Delete this podcast?") }, text = { Text("You can make it again from the same cards or notes.") },
            confirmButton = { TextButton({ ask = false; CastMaker.remove(ctx, id); onBack() }) { Text("Delete") } }, dismissButton = { TextButton({ ask = false }) { Text("Keep it") } })
    }
}

@Composable
internal fun Act(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, modifier: Modifier, onClick: () -> Unit) =
    Row(modifier.clip(RoundedCornerShape(14.dp)).background(extra.card).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 12.dp), Arrangement.Center, Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary); Text(name, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

/** An arrow that goes round a number: some seconds back or forward. */
@Composable
internal fun Skip(n: String, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme.onSurface
    Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = if (on) "Forward $n seconds" else "Back $n seconds", onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(34.dp).semantics { contentDescription = if (on) "Forward $n seconds" else "Back $n seconds" }) {
            val r = size.width / 2 - 2.dp.toPx(); val d = if (on) 1f else -1f
            drawArc(c, -90f + d * 24, d * 310f, false, center - Offset(r, r), Size(r * 2, r * 2), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
            val tip = center + Offset(d * 5.dp.toPx(), -r); val a = 4.5.dp.toPx()
            drawPath(Path().apply { moveTo(tip.x, tip.y); lineTo(tip.x - d * a * 1.5f, tip.y - a); lineTo(tip.x - d * a * 1.5f, tip.y + a); close() }, c)
        }
        Text(n, style = MaterialTheme.typography.labelSmall)
    }
}

private fun share(ctx: Context, e: Cast.Episode) {
    if (Practice.on) return
    App.scope.launch {
        try {
            val f = File(ctx.cacheDir, "share").apply { mkdirs() }.let { d -> File(d, CastMaker.name(e.title) + ".m4a") }
            CastMaker.file(ctx, e.id).copyTo(f, true)
            val u = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
            withContext(Dispatchers.Main) { ctx.startActivity(com.lockedin.morning.learn.kit.Trail.chooser(Intent(Intent.ACTION_SEND).setType("audio/mp4").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)) }
        } catch (_: Exception) {}
    }
}
