package com.lockedin.morning.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Find
import com.lockedin.morning.learn.Toon
import com.lockedin.morning.learn.Toons
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SkyBar
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch

private fun seconds(l: Toon.Lesson) = "${l.ms / 1000} seconds"

/** All explainer videos: the next one large, then a shelf for each subject. */
@Composable
fun ExplainersScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Explainer videos", onBack) { pad ->
    val all = allToons()
    val seen = watch { Toons.seen() }
    var q by rememberSaveable { mutableStateOf("") }
    val words = Find.words(q)
    LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(bottom = 32.dp)) {
        if (all.isEmpty()) return@LazyColumn
        item(key = "top") {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (words.isEmpty()) {
                    val next = Toons.next(all, seen)
                    Hero(next ?: all.first(), if (next == null) "You watched all ${all.size}. Watch one again." else if (seen.isEmpty()) "Start here" else "Next. You watched ${all.count { it.id in seen }} of ${all.size}.") { onOpen("explainer/${it.id}") }
                }
                OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Search the lessons") }, leadingIcon = { Icon(Icons.Rounded.Search, null) })
            }
        }
        if (words.isNotEmpty()) {
            val hits = all.filter { l -> Find.plain("${l.title} ${l.group} ${l.about} ${l.says.joinToString(" ") { it.text }}").let { t -> words.all { it in t } } }
            if (hits.isEmpty()) item { Text("No lesson has these words.", Modifier.padding(20.dp), extra.muted) }
            hits.chunked(2).forEach { row ->
                item(key = "hit${row[0].id}") {
                    Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                        row.forEach { l -> Small(l, l.id in seen, Modifier.weight(1f)) { onOpen("explainer/${l.id}") } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            return@LazyColumn
        }
        all.groupBy { it.group }.forEach { (g, list) ->
            item(key = "g$g") {
                SectionTitle(g, Modifier.padding(horizontal = 20.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(list, key = { it.id }) { l -> Small(l, l.id in seen, Modifier.width(158.dp)) { onOpen("explainer/${l.id}") } }
                }
            }
        }
    }
}

@Composable
private fun PlayDot(size: Dp) = Box(Modifier.size(size).background(Color.White, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, Modifier.size(size * 0.62f), Color(0xFF14213A)) }

@Composable
private fun Hero(l: Toon.Lesson, note: String, onPlay: (Toon.Lesson) -> Unit) =
    Box(Modifier.fillMaxWidth().aspectRatio(1.32f).clip(RoundedCornerShape(26.dp)).clickable(role = Role.Button) { onPlay(l) }) {
        ToonPicture(l, Modifier.fillMaxSize(), crop = true)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.42f to Color.Transparent, 0.78f to ink(l.low).copy(alpha = 0.86f), 1f to ink(Toon.mix(l.low, 0, 0.35f)))))
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(note, color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall)
                Text(l.title, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Text("${l.group}, ${seconds(l)}", color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(12.dp))
            PlayDot(54.dp)
        }
    }

@Composable
private fun Small(l: Toon.Lesson, seen: Boolean, modifier: Modifier, onPlay: () -> Unit) =
    Column(modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onPlay).semantics(true) { if (seen) contentDescription = "Watched" }) {
        Box(Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H).clip(RoundedCornerShape(18.dp))) {
            ToonPicture(l, Modifier.fillMaxSize())
            if (seen) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).background(Color(0xFFFFD27A), CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, null, Modifier.size(17.dp), Color(0xFF14213A)) }
        }
        androidx.compose.material3.Text(l.title, Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(seconds(l), Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp), extra.muted, MaterialTheme.typography.bodySmall)
    }

/** Plays one lesson. The page has the colours of its picture. */
@Composable
fun ExplainerScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    DisposableEffect(Unit) { val me = Any(); SkyBar.hold(me, true); onDispose { SkyBar.leave(me) } }
    val all = allToons()
    val l = all.firstOrNull { it.id == id }
    if (l == null) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0F1836)).statusBarsPadding()) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
            if (all.isNotEmpty()) Text("This lesson is not in the app.", Modifier.align(Alignment.Center), Color.White)
        }
        return
    }
    var from by rememberSaveable(id) { mutableLongStateOf(0L) }
    val c = remember(l) { ToonClock(listOf(l), from) }
    var voice by remember { mutableStateOf(App.settings.toonVoice) }
    var new by rememberSaveable(id) { mutableStateOf(false) }
    val over by remember(c) { derivedStateOf { c.over } }
    RunClock(c, voice) { from = c.at }
    LaunchedEffect(over) { if (over) new = Toons.finished(l) || new }
    val view = LocalView.current
    DisposableEffect(c.playing && !over) { view.keepScreenOn = c.playing && !over; onDispose { view.keepScreenOn = false } }

    val deep = ink(Toon.mix(l.low, 0, 0.3f))
    val picture: @Composable (Modifier) -> Unit = { m ->
        Box(m.clip(RoundedCornerShape(26.dp)).semantics { contentDescription = "The picture of the lesson" }.clickable(remember { MutableInteractionSource() }, null, onClickLabel = if (c.playing) "Pause" else "Play") { if (over) c.go(0) else { c.playing = !c.playing; if (!c.playing) c.quiet() } }) {
            ToonPicture(l, Modifier.fillMaxSize()) { c.at }
            if (!c.playing && !over) Box(Modifier.align(Alignment.Center)) { PlayDot(64.dp) }
        }
    }
    val below: @Composable (Modifier) -> Unit = { m ->
        AnimatedContent(over, m, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "end") { end ->
            if (end) Ending(l, new, Toons.next(all, watch { Toons.seen() }, l.id), { c.go(0); c.playing = true }, onOpen) else Playing(l, c)
        }
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(ink(l.top), deep, 0.55f), deep))).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(l.title, color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text(l.group, color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
            }
            IconButton({ voice = !voice; App.settings.toonVoice = voice }) {
                Icon(if (voice) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, if (voice) "Turn the voice off" else "Turn the voice on", tint = Color.White)
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if (maxWidth > maxHeight) Row(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                picture(Modifier.fillMaxHeight().padding(bottom = 10.dp).aspectRatio(Toon.W / Toon.H, true))
                below(Modifier.weight(1f).fillMaxHeight())
            } else Column(Modifier.fillMaxSize()) {
                picture(Modifier.fillMaxWidth().padding(horizontal = 12.dp).aspectRatio(Toon.W / Toon.H))
                below(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

/** The sentence, a short bar for each sentence, and the buttons. */
@Composable
private fun Playing(l: Toon.Lesson, c: ToonClock) = Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    val now by remember(c) { derivedStateOf { l.step(c.at) } }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        l.says.forEachIndexed { i, s ->
            Box(Modifier.weight(s.ms.toFloat()).height(32.dp).semantics { contentDescription = "Sentence ${i + 1}" }.clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Go to sentence ${i + 1}") { c.go(s.at) }, contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)).drawFill { ((c.at - s.at) / s.ms.toFloat()).coerceIn(0f, 1f) })
            }
        }
    }
    Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        Column {
            ToonWords(c, Modifier.padding(vertical = 8.dp))
            val parts = remember(now) { l.says.getOrNull(now)?.let { runCatching { com.lockedin.morning.learn.ease.Parts.of(l, it.at + it.ms - 60L) }.getOrNull() }.orEmpty() }
            com.lockedin.morning.ui.ease.PartsList(parts)
        }
    }
    Row(Modifier.padding(bottom = 14.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        IconButton({ c.step(-1) }, Modifier.size(52.dp), enabled = now > 0 || c.at > 1200) { Icon(Icons.Rounded.SkipPrevious, "The sentence before", Modifier.size(32.dp), Color.White.copy(alpha = if (now > 0) 1f else 0.5f)) }
        IconButton({ c.playing = !c.playing; if (!c.playing) c.quiet() }, Modifier.size(68.dp).background(Color.White, CircleShape)) {
            Icon(if (c.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (c.playing) "Pause" else "Play", Modifier.size(40.dp), Color(0xFF14213A))
        }
        IconButton({ c.step(1) }, Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipNext, "The next sentence", Modifier.size(32.dp), Color.White) }
    }
}

/** A white bar over the first [part] of the box. It only draws again, it does not compose again. */
private fun Modifier.drawFill(part: () -> Float) = drawBehind { drawRect(Color.White, size = size.copy(width = size.width * part())) }

/** After the last sentence: what to remember, the quiz, and the next lesson. */
@Composable
private fun Ending(l: Toon.Lesson, new: Boolean, next: Toon.Lesson?, again: () -> Unit, onOpen: (String) -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Remember", color = Color.White, style = MaterialTheme.typography.headlineSmall)
        l.points.forEach { p ->
            Row {
                Icon(Icons.Rounded.Check, null, Modifier.padding(top = 2.dp).size(18.dp), Color(0xFFFFD27A))
                Spacer(Modifier.width(10.dp))
                Text(p, Modifier.weight(1f), Color.White, MaterialTheme.typography.bodyMedium)
            }
        }
        Text(if (new) "Its ${l.cards.size} cards are in Review now." else "Its cards are in Review.", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
        BigButton("Take the quiz", color = Color.White, textColor = Color(0xFF14213A)) { onOpen("quiz/${Toons.PREFIX}${l.id}") }
        if (next != null) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.13f)).clickable(role = Role.Button) { onOpen("explainer/${next.id}") }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(76.dp).aspectRatio(Toon.W / Toon.H).clip(RoundedCornerShape(12.dp))) { ToonPicture(next, Modifier.fillMaxSize()) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Next lesson", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                Text(next.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(28.dp), Color.White)
        }
        Row(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = again).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Replay, null, Modifier.size(20.dp), Color.White)
            Spacer(Modifier.width(8.dp))
            Text("Watch it again", color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
    }
