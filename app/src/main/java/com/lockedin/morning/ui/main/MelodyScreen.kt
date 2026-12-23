package com.lockedin.morning.ui.main

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.CastMaker
import com.lockedin.morning.core.Clip
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Mic
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Reader
import com.lockedin.morning.learn.Melody
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.learn.Speak
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Asks for the microphone if you did not allow it yet, then does [go]. */
@Composable
internal fun rememberMic(no: () -> Unit, go: () -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) go() else no() }
    return { if (Practice.on || ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) go() else ask.launch(Manifest.permission.RECORD_AUDIO) }
}

@Composable
internal fun MicButton(on: Boolean, name: String, onClick: () -> Unit) {
    val c = if (on) tone.Rose else MaterialTheme.colorScheme.primary
    Box(Modifier.size(86.dp).clip(CircleShape).background(c).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) { Icon(if (on) Icons.Rounded.Stop else Icons.Rounded.Mic, if (on) "Stop" else name, Modifier.size(38.dp), tint = onColor(c)) }
}
@Composable
internal fun Side(icon: ImageVector, name: String, color: Color, enabled: Boolean, onClick: () -> Unit) = Column(Modifier.clip(RoundedCornerShape(16.dp)).clickable(enabled, role = Role.Button, onClick = onClick).padding(8.dp).heightIn(min = 76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(54.dp).clip(CircleShape).background(extra.card), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(26.dp), tint = if (enabled) color else extra.muted.copy(alpha = 0.5f)) }
    Text(name, Modifier.padding(top = 4.dp), if (enabled) MaterialTheme.colorScheme.onSurface else extra.muted, MaterialTheme.typography.labelMedium)
}

/** A voice as a line. It is high where the voice is high, and wide where the voice is loud. [to] = how much of it you see. */
private fun DrawScope.voice(p: FloatArray, loud: FloatArray?, n: Int, color: Color, to: Float, span: Float) {
    val last = (n * to).toInt(); var before = Offset.Unspecified
    for (i in 0 until minOf(p.size, last)) {
        val v = p[i]
        if (v.isNaN()) { before = Offset.Unspecified; continue }
        val here = Offset(size.width * (i + 0.5f) / n, size.height * (0.5f - (v / span).coerceIn(-1f, 1f) * 0.44f)); val wide = (3f + 7f * (loud?.getOrNull(i) ?: 0.4f)).dp.toPx()
        if (before == Offset.Unspecified) drawCircle(color, wide / 2, here) else drawLine(color, before, here, wide, StrokeCap.Round)
        before = here
    }
}

/** Where the voice starts and ends in the sound: the example starts at once, and the mark runs over the right word. */
private fun cut(a: ShortArray, l: Melody.Line): ShortArray {
    val from = l.loud.indexOfFirst { it > 0.12f }; val to = l.loud.indexOfLast { it > 0.12f }; if (from < 0) return a
    val step = Mic.RATE * Melody.STEP_MS / 1000
    return a.copyOfRange((from * step).coerceAtMost(a.size), ((to + 6) * step).coerceAtMost(a.size))
}

private enum class Now { REST, THEM, YOU, HEAR }

@Composable
fun MelodyScreen(onBack: () -> Unit) = GrowPage("Say it like them", onBack) { pad ->
    val ctx = LocalContext.current; val s = App.settings; val scope = rememberCoroutineScope()
    val tag = watch { Speak.language(s.melodyLang).tag }; val lines = remember(tag) { Speak.lines(tag, s.speakOwn) }
    var at by rememberSaveable(tag) { mutableIntStateOf(0) }; val line = lines[at.coerceIn(lines.indices)]
    val words = remember(line) { Speak.pieces(line.text, tag) }
    val reader = remember { Reader(ctx.applicationContext) }; val clip = remember { Clip() }; val mic = remember { Mic(ctx.applicationContext) }
    var now by remember { mutableStateOf(Now.REST) }
    var them by remember { mutableStateOf<Melody.Line?>(null) }; var themSound by remember { mutableStateOf(ShortArray(0)) }; var yourSound by remember { mutableStateOf(ShortArray(0)) }
    var score by remember { mutableStateOf<Melody.Score?>(null) }; var live by remember { mutableStateOf(FloatArray(0)) }
    var problem by remember { mutableStateOf("") }; var mark by remember { mutableFloatStateOf(-1f) }
    val show = remember { Animatable(0f) }
    DisposableEffect(Unit) { onDispose { mic.stop(); clip.stop(); reader.close() } }
    fun quiet() { mic.stop(); clip.stop(); now = Now.REST; mark = -1f }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { quiet() }

    fun play(who: Now) { quiet(); if (Practice.on || (if (who == Now.THEM) themSound else yourSound).isNotEmpty()) { now = who; clip.play(if (who == Now.THEM) themSound else yourSound) } }
    LaunchedEffect(line, tag) {
        quiet(); them = null; score = null; live = FloatArray(0); problem = ""; themSound = ShortArray(0); yourSound = ShortArray(0)
        if (Practice.on) { delay(300); them = Melody.demo(0.62f); return@LaunchedEffect }
        val a = CastMaker.sentence(ctx.applicationContext, reader, line.text, tag)
        if (a == null) { problem = "The voice for ${languageName(tag)} is not on this phone. Add it in the phone settings: Text-to-speech."; return@LaunchedEffect }
        val l = withContext(Dispatchers.Default) { Melody.read(Melody.down(a, Mic.RATE)) }
        themSound = cut(a, l); them = Melody.trim(l); play(Now.THEM)
    }
    // The mark runs while a sound plays.
    LaunchedEffect(now) {
        if (now != Now.THEM && now != Now.HEAR) return@LaunchedEffect
        val from = withFrameNanos { it }; var seen = false
        while (true) { val t = withFrameNanos { it }; val p = if (Practice.on) ((t - from) / 1.8e9f).let { if (it >= 1f) -1f else it } else clip.at; if (p < 0 && (seen || t - from > 600_000_000L)) break; if (p >= 0) { seen = true; mark = p } }
        now = Now.REST; mark = -1f
    }
    fun judge(a: ShortArray, line2: Melody.Line? = null) = scope.launch {
        val t = them ?: return@launch
        val r = withContext(Dispatchers.Default) {
            if (line2 != null) return@withContext Melody.compare(t, line2, words)
            val l = Melody.read(Melody.down(a, Mic.RATE)); yourSound = cut(a, l); Melody.compare(t, Melody.trim(l), words)
        }
        if (r == null) { problem = "The phone did not hear a voice. Speak louder, near the phone."; return@launch }
        score = r; s.melodyDone++; if (r.all > s.melodyBest) s.melodyBest = r.all
        if (r.all >= 70) { Haptics.tick(ctx); Progress.award(1) }
        show.snapTo(0f); show.animateTo(1f, tween(900))
    }
    fun speak() {
        val t = them ?: return
        quiet(); score = null; problem = ""; live = FloatArray(0); now = Now.YOU
        if (Practice.on) { scope.launch { val d = Melody.demo(0.52f, 96, 3.9f); for (i in 1..24) { delay(80); live = d.pitch.copyOf(i * 4) }; now = Now.REST; judge(ShortArray(0), d) }; return }
        val all = ArrayList<ShortArray>(); val stream = Melody.Stream(); val long = t.ms / 50 * 2 + 60; var heard = 0; var still = 0; var low = 1f
        mic.start({ a ->
            all += a; stream.add(a, Mic.RATE); val v = Mic.level(a); low = minOf(low, v)
            if (v > maxOf(0.012f, low * 3.5f)) { heard++; still = 0 } else still++
            val p = stream.pitch.toFloatArray(); val from = p.indexOfFirst { !it.isNaN() }
            if (from >= 0) { val mid = p.filter { !it.isNaN() }.sorted().let { it[it.size / 2] }; live = FloatArray(p.size - from) { p[from + it] - mid } }
            // One second of rest after the voice = you said all of it.
            !(heard >= 5 && still >= 20) && all.size < long && !(heard < 3 && all.size > 120)
        }, { why ->
            scope.launch {
                if (now == Now.YOU) now = Now.REST
                if (why != null) { problem = why; return@launch }
                val sound = ShortArray(all.sumOf { it.size }); var k = 0; all.forEach { it.copyInto(sound, k); k += it.size }
                judge(sound)
            }
        })
    }
    val start = rememberMic({ problem = "Without the microphone, the app cannot hear you." }) { speak() }

    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Chips { Speak.LANGUAGES.forEach { l -> SelectChip(l.name, l.tag == tag) { s.melodyLang = l.tag } } }
            VoiceHint(Modifier.padding(top = 12.dp))
            Text(line.text, Modifier.fillMaxWidth().padding(top = 18.dp), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            if (line.meaning.isNotEmpty()) Text(line.meaning, Modifier.fillMaxWidth().padding(top = 4.dp), color = extra.muted, textAlign = TextAlign.Center)
            // The stage of the two voices.
            val gold = tone.Gold; val sky = tone.Sky; val slot = MaterialTheme.colorScheme.surfaceContainerHighest; val t = them; val r = score
            Column(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(24.dp)).background(extra.card).padding(14.dp)) {
                Canvas(Modifier.fillMaxWidth().height(190.dp).semantics { contentDescription = "The melody of the sentence" + if (r != null) " and your melody" else "" }) {
                    val n = t?.size ?: 90; val spots = Melody.spots(words, n)
                    spots.forEachIndexed { i, x -> if (i % 2 == 0) drawRoundRect(slot.copy(alpha = 0.5f), Offset(size.width * x.first / n, 0f), Size(size.width * (x.last + 1 - x.first) / n, size.height), CornerRadius(10.dp.toPx())) }
                    if (t == null) return@Canvas
                    val span = maxOf(4f, t.pitch.maxOf { if (it.isNaN()) 0f else kotlin.math.abs(it) } * 1.1f)
                    voice(t.pitch, t.loud, n, gold.copy(alpha = if (r != null || now == Now.YOU) 0.55f else 1f), 1f, span)
                    if (now == Now.YOU) voice(live, null, n, sky, 1f, span) else if (r != null) voice(r.yours, null, n, sky, show.value, span)
                    if (mark >= 0) drawLine(if (now == Now.HEAR) sky else gold, Offset(size.width * mark, 0f), Offset(size.width * mark, size.height), 2.dp.toPx())
                }
                Row(Modifier.padding(top = 6.dp)) { Melody.spots(words, 1000).forEachIndexed { i, x -> Text(words[i], Modifier.weight((x.last + 1 - x.first).toFloat()), color = extra.muted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Clip) } }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) { Key("Them", gold); Key("You", sky) }
            }
            Column(Modifier.fillMaxWidth().heightIn(min = 130.dp).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (problem.isNotEmpty()) Text(problem, color = tone.Gold, textAlign = TextAlign.Center)
                else if (r != null) {
                    Text(Melody.word(r.all), color = if (r.all >= 70) tone.Mint else tone.Gold, style = MaterialTheme.typography.headlineSmall)
                    Text(r.tip, Modifier.padding(top = 2.dp, bottom = 12.dp), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) { listOf("Melody" to r.melody, "Rhythm" to r.rhythm, "Speed" to r.speed).forEach { (n, v) -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Ring(v / 100f, Modifier.size(62.dp), color = if (v >= 70) tone.Mint else tone.Gold, stroke = 6.dp) { Text("$v", style = MaterialTheme.typography.titleMedium) }; Text(n, Modifier.padding(top = 4.dp), extra.muted, MaterialTheme.typography.labelMedium) } } }
                } else Text(when { now == Now.YOU -> "Say it now"; them == null -> "The voice gets ready…"; else -> "Listen to how the voice goes up and down. Then say it the same way." }, color = extra.muted, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Side(Icons.AutoMirrored.Rounded.VolumeUp, "Hear it", tone.Gold, them != null) { play(Now.THEM) }
            MicButton(now == Now.YOU, "Speak") { if (now == Now.YOU) mic.stop().also { now = Now.REST } else start() }
            Side(Icons.Rounded.Person, "Hear yourself", tone.Sky, score != null) { play(Now.HEAR) }
        }
        Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (at > 0) GhostButton("Back", Modifier.weight(1f)) { at-- }
            BigButton(if (at < lines.lastIndex) "Next" else "Start again", Modifier.weight(1f)) { if (at < lines.lastIndex) at++ else at = 0 }
        }
    }
}

@Composable
private fun Key(name: String, color: Color) = Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(22.dp, 6.dp).clip(CircleShape).background(color)) {}; Text(name, Modifier.padding(start = 8.dp), extra.muted, MaterialTheme.typography.labelMedium) }
