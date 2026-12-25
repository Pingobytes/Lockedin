package com.lockedin.morning.ui.speech

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.VoiceClip
import com.lockedin.morning.learn.speech.Register
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlin.math.hypot

internal val REGISTER_TABS = listOf("Two registers", "Misunderstanding", "Mila", "Word gaps")

@Composable
internal fun RegisterDesk(tab: String) = when (tab) { "Two registers" -> Twice(); "Misunderstanding" -> Repairs(); "Mila" -> Mila(); else -> Gaps() }

@Composable
private fun Twice() {
    val s = hold(Register.shelf); val ctx = androidx.compose.ui.platform.LocalContext.current; var idea by rememberSaveable { mutableStateOf("") }
    Choices(Register.languages, s.v.lang) { v -> s.edit { copy(lang = v) } }; DText("Say one request two times: to a teacher and to a friend. Then compare your choices.")
    DField("What do you want to say? For example “ask for help”", idea, 80) { idea = it }; Link("Start", idea.isNotBlank()) { s.edit { copy(pairs = listOf(Register.Pair2(idea.trim())) + pairs) }; idea = "" }
    s.v.pairs.forEachIndexed { i, x -> fun set(n: Register.Pair2) = s.edit { copy(pairs = pairs.mapIndexed { j, o -> if (i == j) n else o }) }
        CardBox { Head(x.idea); VoiceBox("To a teacher or an office", x.formalClip) { set(x.copy(formalClip = it)) }; DField("What you said", x.formal, 300) { set(x.copy(formal = it)) }; VoiceBox("To a friend", x.casualClip) { set(x.copy(casualClip = it)) }; DField("What you said", x.casual, 300) { set(x.copy(casual = it)) }
            if (x.formal.isNotBlank() && x.casual.isNotBlank()) { Register.compare(x.formal, x.casual, s.v.lang).forEach { Text("· $it") }; if (x.formalClip.isNotEmpty() && x.casualClip.isNotEmpty()) DText("Play both clips. Is your voice different too?"); DField("Which choice would you change?", x.note, 300) { set(x.copy(note = it)) } }
            Delete(x.idea) { VoiceClip.delete(ctx, x.formalClip); VoiceClip.delete(ctx, x.casualClip); s.edit { copy(pairs = pairs - x) } } } }
}

@Composable
private fun Repairs() {
    val s = hold(Register.shelf); val lang = s.v.lang; var n by rememberSaveable { mutableIntStateOf(0) }; val m = Register.mixes[n % Register.mixes.size]
    Choices(Register.languages, lang) { v -> s.edit { copy(lang = v) } }; Choices(Register.mixes.map { it.scene }, m.scene) { v -> n = Register.mixes.indexOfFirst { it.scene == v } }
    key(lang, n) {
        val said = remember { mutableStateListOf<Pair<Boolean, String>>().apply { add(false to m.opener.getValue(lang)) } }; var t by remember { mutableStateOf("") }; var help by remember { mutableStateOf("") }; var done by remember { mutableStateOf(false) }; var tries by remember { mutableIntStateOf(0) }
        Text(m.task, style = MaterialTheme.typography.titleMedium); DText("The other person understands you wrongly. Repair it, and stay in $lang.")
        said.forEach { (me, x) -> Bubble(me, x) }; if (help.isNotEmpty()) Text(help, color = tone.Gold)
        if (!done) { DField("Your sentence in $lang", t, 200) { t = it }; Link("Say it", t.isNotBlank()) { val bad = Register.foreign(t, lang)
            if (bad.isNotEmpty()) help = "These words are not $lang: ${bad.joinToString(", ")}. Say it in a different way."
            else { said += true to t.trim(); val first = said.count { it.first } == 1; if (first) { said += false to m.wrong.getValue(lang); help = "" } else if (Register.repair(m, t, lang) == Register.Turn.FIXED) { said += false to m.right.getValue(lang); help = ""; done = true } else { tries++; said += false to m.wrong.getValue(lang); help = if (tries == 1) "Name the wrong part first, then the right one." else "A useful word is “${m.need.getValue(lang)[0]}”." }; t = "" } } }
        else { Text("You repaired it in $lang.", color = tone.Mint); Link("Next scene") { n++ } }
        DText("The check knows common words of four languages. It cannot judge your grammar.")
    }
}

@Composable private fun Bubble(me: Boolean, t: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = if (me) Arrangement.End else Arrangement.Start) { Text(t, Modifier.fillMaxWidth(.82f).clip(MaterialTheme.shapes.medium).background(if (me) MaterialTheme.colorScheme.primary.copy(alpha = .2f) else extra.card).padding(12.dp)) }

@Composable
private fun Mila() {
    var said by rememberSaveable { mutableStateOf(listOf<String>()) }; var t by remember { mutableStateOf("") }; var help by remember { mutableStateOf("") }; var ok by rememberSaveable { mutableIntStateOf(0) }
    DText("Mila is a teacher at work and your friend in the evening. She remembers your answers. Each turn changes the place, so change your way to speak.")
    said.forEachIndexed { i, x -> Register.line(i, said.take(i))?.let { DText(if (it.formal) "At school" else "At the party"); Bubble(false, it.say) }; Bubble(true, x) }
    val l = Register.line(said.size, said)
    if (l == null) { Text("$ok of ${said.size} answers had the right register at the first try.", color = tone.Mint); Link("Meet Mila again") { said = emptyList(); ok = 0 }; return }
    DText(if (l.formal) "At school · formal" else "At the party · casual"); Bubble(false, l.say); DField("Your answer", t, 200) { t = it; help = "" }; if (help.isNotEmpty()) Text(help, color = tone.Gold)
    Row { MicButton { t = it }; Link(if (help.isEmpty()) "Answer" else "Say it like this", t.isNotBlank()) { val h = Register.fit(t, l.formal); if (h.isNotEmpty() && help.isEmpty()) help = h else { if (h.isEmpty() && help.isEmpty()) ok++; said = said + t.trim(); t = ""; help = "" } } }
}

@Composable
private fun Gaps() {
    val s = hold(Register.shelf); var name by rememberSaveable { mutableStateOf("") }; var pick by rememberSaveable { mutableStateOf("") }; val l = s.v.places; val m = rememberTextMeasurer(); val ink = MaterialTheme.colorScheme.onSurface; val bad = tone.Rose; val good = tone.Mint
    DText("A large circle is a place where words were missing often. It gets green when you collect phrases. Drag the circles to make your own map.")
    var held by remember { mutableStateOf("") }; val now by rememberUpdatedState(l)
    if (l.isNotEmpty()) Canvas(Modifier.fillMaxWidth().aspectRatio(1.1f).clip(MaterialTheme.shapes.medium).background(extra.card).semantics { contentDescription = "Map. " + Register.need(l).joinToString(". ") { "${it.name}: ${it.stuck} times stuck, ${it.phrases.size} phrases" } }.pointerInput(Unit) {
        grab({ o -> val i = now.minByOrNull { hypot(it.x * size.width - o.x, it.y * size.height - o.y) }; (i != null && hypot(i.x * size.width - o.x, i.y * size.height - o.y) < (16 + 8 * i.stuck.coerceAtMost(7)).dp.toPx() + 12).also { if (it) { held = i!!.name; pick = held } } }) { d -> s.edit { copy(places = places.map { if (it.name == held) it.copy(x = (it.x + d.x / size.width).coerceIn(.08f, .92f), y = (it.y + d.y / size.height).coerceIn(.08f, .92f)) else it }) } }
    }.pointerInput(Unit) { detectTapGestures { o -> pick = now.minByOrNull { hypot(it.x * size.width - o.x, it.y * size.height - o.y) }?.name.orEmpty() } }) {
        l.forEach { p -> val at = Offset(p.x * size.width, p.y * size.height); val r = (16 + 8 * p.stuck.coerceAtMost(7)).dp.toPx(); val c = if (p.phrases.size >= p.stuck * 2) good else if (p.phrases.isEmpty()) bad else androidx.compose.ui.graphics.lerp(bad, good, p.phrases.size / (p.stuck * 2f)); drawCircle(c.copy(alpha = .4f), r, at); if (p.name == pick) drawCircle(ink, r, at, style = androidx.compose.ui.graphics.drawscope.Stroke(4f)); val t = m.measure(p.name, TextStyle(color = ink)); drawText(t, topLeft = Offset((at.x - t.size.width / 2).coerceIn(0f, (size.width - t.size.width).coerceAtLeast(0f)), at.y - t.size.height / 2)) } }
    if (l.size > 1) Text("Learn phrases for “${Register.need(l).first().name}” first.")
    if (l.isNotEmpty()) Choices(l.map { it.name }, pick) { pick = it }
    DField("New situation, for example “at the hairdresser”", name, 40) { name = it }; Link("Words were missing here", name.isNotBlank()) { val k = name.trim(); s.edit { copy(places = if (places.any { it.name.equals(k, true) }) places.map { if (it.name.equals(k, true)) it.copy(stuck = it.stuck + 1) else it } else places + Register.Place(k, x = .2f + .3f * (places.size % 3), y = .2f + .25f * (places.size / 3 % 4))) }; pick = k; name = "" }
    l.firstOrNull { it.name == pick }?.let { p -> fun set(n: Register.Place) = s.edit { copy(places = places.map { if (it.name == p.name) n else it }) }
        CardBox { Head(p.name); Row { Link("It happened again") { set(p.copy(stuck = p.stuck + 1)) }; Delete(p.name) { s.edit { copy(places = places - p) }; pick = "" } }; p.phrases.forEach { x -> Row { Text(x, Modifier.weight(1f)); Link("Remove") { set(p.copy(phrases = p.phrases - x)) } } }; var t by remember(p.name) { mutableStateOf("") }; DField("Phrase for this situation", t, 120) { t = it }; Link("Add", t.isNotBlank()) { set(p.copy(phrases = p.phrases + t.trim())); t = "" } } }
}
