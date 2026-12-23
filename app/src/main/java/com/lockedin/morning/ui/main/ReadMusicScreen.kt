package com.lockedin.morning.ui.main

import android.media.AudioTrack
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Practice
import com.lockedin.morning.learn.Staff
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
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import com.lockedin.morning.ui.toolbox.monoTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Plays the notes. The sound is made on the phone, there is no sound file. */
private class Piano {
    private val work = CoroutineScope(Dispatchers.Default)
    private var track: AudioTrack? = null
    fun play(groups: List<List<Int>>) {
        work.launch {
            val s = Staff.sound(groups)
            synchronized(this@Piano) {
                stop()
                try { track = monoTrack(Staff.RATE, s.size * 2, AudioTrack.MODE_STATIC).apply { write(s, 0, s.size); play() } } catch (_: Exception) { track = null }
            }
        }
    }
    fun play(a: Staff.Ask) = play(if (a.together) listOf(a.notes.map(Staff::midi)) else a.notes.map { listOf(Staff.midi(it)) })
    @Synchronized fun stop() { track?.let { try { it.stop() } catch (_: Exception) {}; try { it.release() } catch (_: Exception) {} }; track = null }
    fun close() { work.cancel(); stop() }
}
@Composable
private fun rememberPiano(): Piano { val p = remember { Piano() }; DisposableEffect(Unit) { onDispose { p.close() } }; androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { p.stop() }; return p }

// Paper and ink are the same in both themes: it is a sheet of music.
private const val PAPER = 0xF6F9FE; private const val INK = 0x1C2C5B
private fun rgb(c: Color) = c.toArgb() and 0xFFFFFF
private val BLUE = Color(0xFF1F4E96); private val GREEN = Color(0xFF0B8A57); private val RED = Color(0xFFC8323A)

@Composable
private fun StaffPicture(clef: Staff.Clef, notes: List<Int>, modifier: Modifier, together: Boolean = false, crop: Boolean = false, from: Float = 88f, name: String = "", colour: (Int) -> Color = { BLUE }) =
    Box(modifier.clip(RoundedCornerShape(24.dp)).semantics { if (name.isNotEmpty()) contentDescription = name }) { PenPicture(PAPER, PAPER, Modifier.fillMaxSize(), crop) { Staff.draw(it, clef, notes, INK, { i -> rgb(colour(i)) }, together, from) } }

@Composable
fun ReadMusicScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Read music", onBack) { pad ->
    val best = watch { Staff.best() }; val piano = rememberPiano()
    fun say(m: Staff.Mode) = best[m.id]?.let { "$it of 10" } ?: "New"
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        item(key = "top") {
            Box(Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClickLabel = "Play the notes") { piano.play((0..7).map { listOf(Staff.midi(it)) }) }) {
                StaffPicture(Staff.Clef.TREBLE, (0..7).toList(), Modifier.fillMaxSize(), crop = true, from = 54f, name = "The notes from C to the next C. Tap to hear them") { if (it == 0 || it == 7) Color(0xFFD98200) else BLUE }
            }
            Text("Tap the notes to hear them. Then learn to read them, and to know them by ear.", Modifier.padding(top = 12.dp), extra.muted, MaterialTheme.typography.bodyMedium)
        }
        Staff.Clef.entries.forEach { clef ->
            item(key = clef.name) {
                SectionTitle(clef.title)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Staff.MODES.filter { it.group == "Read" && it.clef == clef }.forEach { m ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(extra.card).clickable(role = Role.Button) { onOpen("readmusic/${m.id}") }) {
                            StaffPicture(clef, listOf(m.notes.first, m.notes.last), Modifier.fillMaxWidth().aspectRatio(1.05f), crop = true, from = 78f)
                            Column(Modifier.padding(10.dp)) { Text(m.title, style = MaterialTheme.typography.titleSmall); Text(m.about, color = extra.muted, style = MaterialTheme.typography.bodySmall); Text(say(m), color = if (m.id in best) tone.Mint else extra.muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp)) }
                        }
                    }
                }
            }
        }
        item(key = "ear") {
            SectionTitle("Train your ear")
            Group { Staff.MODES.filter { it.group == "Ear" }.forEachIndexed { i, m -> if (i > 0) GroupLine(16.dp); LineRow(null, m.title, if (m.id in best) "${m.about} Best: ${say(m)}" else m.about, onClick = { onOpen("readmusic/${m.id}") }, end = { More() }) } }
        }
    }
}

/** One octave of a piano. Only the white keys are answers. */
@Composable
private fun Keys(right: String?, wrong: String?, enabled: Boolean, onKey: (Int) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth().height(168.dp).clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))) {
    val w = maxWidth / 7
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Staff.LETTERS.forEachIndexed { i, l ->
            val c = when (l) { right -> Color(0xFF8FE3BD); wrong -> Color(0xFFFFA9AC); else -> Color(0xFFFBFCFF) }
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)).background(c).clickable(enabled = enabled, role = Role.Button) { onKey(i) }.border(1.dp, Color(0xFFB9C6DA), RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)), contentAlignment = Alignment.BottomCenter) {
                Text(l, color = Color(0xFF1C2C5B), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 12.dp))
            }
        }
    }
    listOf(1, 2, 4, 5, 6).forEach { k -> Spacer(Modifier.offset(x = w * k - w * 0.29f).width(w * 0.58f).height(96.dp).background(Color(0xFF16203A), RoundedCornerShape(bottomStart = 7.dp, bottomEnd = 7.dp))) }
}

@Composable
fun MusicRoundScreen(id: String, onBack: () -> Unit) {
    val m = Staff.mode(id) ?: return GrowPage("Read music", onBack) { pad -> Text("This round is gone.", Modifier.padding(pad).padding(20.dp)) }
    GrowPage(if (m.group == "Read") "${m.clef.title}: ${m.title.lowercase()}" else m.title, onBack) { pad ->
        val ctx = LocalContext.current; val piano = rememberPiano()
        fun deal() = Staff.round(m, if (Practice.on) Random(5) else Random)
        var asks by remember { mutableStateOf(deal()) }
        var at by remember { mutableIntStateOf(0) }
        var pick by remember { mutableStateOf<String?>(null) }
        var marks by remember { mutableStateOf(emptyList<Boolean>()) }
        var prize by remember { mutableStateOf(false) }
        val ask = asks.getOrNull(at); val read = m.group == "Read"; val good = ask != null && pick == ask.answer
        LaunchedEffect(at, asks) { if (ask != null && !read) { delay(500); piano.play(ask) } }
        fun next() { pick = null; at++; if (at == asks.size) prize = Staff.finish(m, marks.count { it }) }
        fun choose(o: String) { if (ask == null || pick != null) return; pick = o; marks = marks + (o == ask.answer); if (o == ask.answer) Haptics.tick(ctx) }
        LaunchedEffect(pick) { if (pick != null && good) { delay(if (read) 1100 else 1900); next() } }
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            RoundMarks(asks.indices.map { marks.getOrNull(it) }, at)
            if (ask == null) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val right = marks.count { it }; val i = Staff.MODES.indexOf(m); val then = Staff.MODES.getOrNull(i + 1)?.takeIf { it.group == m.group && it.clef == m.clef }
                    Text("$right of ${asks.size} right", style = MaterialTheme.typography.displaySmall)
                    Text(if (prize) "You get ${Staff.XP} points." else "Get 7 of 10 right for ${Staff.XP} points.", color = extra.muted, style = MaterialTheme.typography.bodyMedium)
                    val missed = asks.filterIndexed { k, _ -> marks.getOrNull(k) == false }.distinctBy { it.say }
                    if (missed.isNotEmpty()) { SectionTitle("Look at these again"); missed.forEach { Text(it.say, style = MaterialTheme.typography.bodyLarge) } }
                    if (right >= 8 && then != null) Text("You are ready for the next step: ${then.title.lowercase()}.", style = MaterialTheme.typography.titleMedium)
                    BigButton("Another round") { asks = deal(); at = 0; marks = emptyList(); pick = null; prize = false }
                    GhostButton("All of Read music") { onBack() }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
                return@Column
            }
            Column(Modifier.fillMaxWidth().padding(vertical = 14.dp).heightIn(min = 72.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
                Text(when { pick == null -> if (read) "Which note is this?" else if (ask.together) "Is it major or minor?" else if (m.id == "pitch") "The second note is:" else "How big is the jump?"; good -> "Right"; else -> "It is ${ask.answer.let { if (read) it else it.lowercase() }}" },
                    color = if (pick == null) MaterialTheme.colorScheme.onSurface else if (good) tone.Mint else tone.Gold, style = MaterialTheme.typography.headlineSmall)
                Text(if (pick != null) ask.say else if (read) "Tap its key on the piano" else if (ask.together) "Major sounds bright. Minor sounds dark" else "Listen to both notes", color = extra.muted, style = MaterialTheme.typography.bodyMedium)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (read || pick != null) StaffPicture(if (read) m.clef else Staff.Clef.TREBLE, ask.notes, Modifier.fillMaxSize(), ask.together, name = "A note on the staff") { if (pick == null) BLUE else if (good) GREEN else RED }
                else Loud(true) { piano.play(ask) }
            }
            Spacer(Modifier.height(14.dp))
            if (read) Keys(if (pick != null) ask.answer else null, if (good) null else pick, pick == null) { k -> piano.play(listOf(listOf(Staff.midi(k + if (m.clef == Staff.Clef.BASS) -7 else 0)))); choose(Staff.LETTERS[k]) }
            else ask.options.chunked(if (ask.options.size == 3) 3 else 2).forEach { row ->
                Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { o ->
                        val c = when { pick == null -> null; o == ask.answer -> tone.Mint; o == pick -> tone.Rose; else -> null }
                        Box(Modifier.weight(1f).heightIn(min = 60.dp).clip(RoundedCornerShape(18.dp)).background(c?.copy(alpha = 0.2f) ?: extra.card).border(1.5.dp, c ?: extra.stroke, RoundedCornerShape(18.dp)).clickable(enabled = pick == null, role = Role.Button) { choose(o) }, contentAlignment = Alignment.Center) { Text(o, style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().heightIn(min = 54.dp)) { if (pick != null && !good) BigButton(if (at == asks.lastIndex) "See your result" else "Next") { next() } else if (!read && pick == null) GhostButton("Hear it again") { piano.play(ask) } }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}
