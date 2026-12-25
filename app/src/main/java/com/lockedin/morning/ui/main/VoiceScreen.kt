package com.lockedin.morning.ui.main

import android.content.Intent
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Human
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Reader
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Settings, Voice: get the human voice, and choose who speaks. In a mini video all of it is a play: nothing loads and nothing is saved. */
@Composable
internal fun VoicePage() {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val play = Practice.on
    val real by Human.state.collectAsState()
    var mock by remember { mutableStateOf<Human.State>(Human.State.None) }
    LaunchedEffect(Unit) { if (!play) Human.look(ctx) }
    val st = if (play) mock else real
    val can = remember { play || Human.can(ctx) }
    var on by remember(st) { mutableStateOf(play || Human.wanted(ctx)) }
    var fault by remember(st) { mutableStateOf(!play && Human.fault(ctx)) }
    var who by remember { mutableIntStateOf(if (play) 0 else Human.who(ctx)) }
    var ask by remember { mutableStateOf("") }
    // What makes a sound now: -1 = nothing, 100 = the voice of Android, 101 = the example.
    var speaks by remember { mutableIntStateOf(-1) }

    val reader = remember { Reader(ctx.applicationContext, warm = false) }; val ui = remember { Handler(Looper.getMainLooper()) }
    var example by remember { mutableStateOf<MediaPlayer?>(null) }
    fun hush() { speaks = -1; reader.stop(); example?.release(); example = null }
    DisposableEffect(Unit) { onDispose { example?.release(); reader.close() } }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { hush() }
    fun say(id: Int, text: String) {
        hush(); speaks = id
        if (play) scope.launch { delay(1800); if (speaks == id) speaks = -1 } else reader.say(text) { ui.post { if (speaks == id) speaks = -1; fault = Human.fault(ctx) } }
    }
    fun example() {
        hush(); speaks = 101
        if (play) scope.launch { delay(2400); if (speaks == 101) speaks = -1 }
        else example = try { MediaPlayer().apply {
            setAudioAttributes(Reader.SPEECH); ctx.assets.openFd("human_voice.ogg").use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            setOnCompletionListener { hush() }; prepare(); start()
        } } catch (_: Exception) { speaks = -1; null }
    }
    fun get() { if (play) scope.launch { for (i in 0..50) { mock = Human.State.Getting(Human.BYTES * i / 50); delay(60) }; mock = Human.State.Ready } else Human.get(ctx) }

    val human = st is Human.State.Ready && on && !fault && can
    LaunchedEffect(human) { if (human && !play) Human.warm(ctx) }
    val far by animateFloatAsState(when { st is Human.State.Getting -> st.bytes / Human.BYTES.toFloat(); human || speaks == 101 -> 1f; else -> 0f }, tween(if (st is Human.State.Getting) 200 else 700), label = "far")
    val mb = Human.BYTES / 1_000_000

    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(28.dp)).background(extra.card).padding(bottom = 20.dp)) {
        Wave({ far }, speaks >= 0 || st is Human.State.Getting, Modifier.fillMaxWidth().height(176.dp).semantics { contentDescription = if (human) "A smooth sound wave" else "A sound wave with hard steps" })
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(when {
                st is Human.State.Getting -> "${st.bytes / 1_000_000} of $mb MB"
                human -> if (speaks >= 0) "${Human.PEOPLE[who].name} speaks" else "${Human.PEOPLE[who].name} is your voice"
                st is Human.State.Ready && !fault -> "The human voice is off"
                else -> "Your phone speaks like a robot"
            }, style = MaterialTheme.typography.headlineMedium)
            Text(when {
                !can -> "The human voice needs a phone with a 64-bit ARM chip. This phone has another one, so the app uses the best voice that Android has."
                st is Human.State.Getting -> "You can leave this page. If the internet stops, it goes on later from the same place."
                fault -> "The human voice stopped on this phone, so the voice of Android speaks."
                human -> "It works on your phone, without internet. No text leaves your phone."
                st is Human.State.Ready -> "The voice of Android speaks. Turn the human voice on again below."
                st is Human.State.Failed -> st.why
                else -> "Get a voice that sounds like a person. It is free, and it loads one time ($mb MB)."
            }, Modifier.padding(top = 4.dp), if (st is Human.State.Failed || fault) tone.Rose else extra.muted, MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            when {
                !can -> GhostButton("Open the voice settings of Android") { try { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }
                st is Human.State.Getting -> GhostButton("Stop") { if (play) mock = Human.State.None else Human.stopGetting() }
                fault -> BigButton("Repair it") { hush(); Human.repair(ctx) { fault = false; say(who, hello(who)) } }
                human -> BigButton(if (speaks == who) "Stop" else "Hear ${Human.PEOPLE[who].name}") { if (speaks == who) hush() else say(who, hello(who)) }
                st is Human.State.Ready -> {}
                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GhostButton(if (speaks == 100) "Stop" else "Hear the old one", Modifier.weight(1f)) { if (speaks == 100) hush() else say(100, "Hello. This is the voice of your phone. I can read your lessons.") }
                        GhostButton(if (speaks == 101) "Stop" else "Hear the new one", Modifier.weight(1f)) { if (speaks == 101) hush() else example() }
                    }
                    Spacer(Modifier.height(10.dp))
                    BigButton(if (st is Human.State.Failed) "Try again" else "Get the human voice") { hush(); if (!play && Human.metered(ctx)) ask = "data" else get() }
                }
            }
        }
    }

    if (can && st is Human.State.Ready) {
        if (human) {
            SectionTitle("Who speaks?", Modifier.padding(top = 8.dp, start = 4.dp))
            Human.PEOPLE.indices.chunked(5).let { (women, men) -> women.zip(men) }.forEach { pair ->
                Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.toList().forEach { i -> Person(i, i == who, i == speaks, Modifier.weight(1f)) { who = i; if (!play) Human.choose(ctx, i); say(i, hello(i)) } }
                }
            }
        }
        Group(Modifier.padding(top = 8.dp)) {
            Column(Modifier.padding(horizontal = 16.dp)) { SwitchRow("Human voice", on, "Podcasts, sleep stories, lessons, mini videos, Read aloud and the language pages, in ${com.lockedin.morning.core.SayText.LANGS.size} languages.") { hush(); on = it; if (!play) Human.want(ctx, it) } }
        }
        Spacer(Modifier.height(12.dp))
        GhostButton("Remove the voice ($mb MB)") { ask = "remove" }
    }
    Text("Voice by Supertone: Supertonic 3, Open RAIL-M licence. It runs with ONNX Runtime by Microsoft, MIT licence. This is the voice of a computer. Do not use it to copy a real person or to harm people.", Modifier.padding(top = 18.dp, start = 4.dp, end = 4.dp), extra.muted, MaterialTheme.typography.bodySmall)
    Text("Read the licence", Modifier.padding(start = 4.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { try { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(Human.LICENCE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }.padding(vertical = 12.dp),
        MaterialTheme.colorScheme.primary, MaterialTheme.typography.labelLarge)

    if (ask == "data") AlertDialog({ ask = "" }, { TextButton(onClick = { ask = ""; get() }) { Text("Get it now") } }, dismissButton = { TextButton(onClick = { ask = "" }) { Text("Wait") } },
        title = { Text("Use mobile data?") }, text = { Text("You are not on Wi-Fi. The voice is $mb MB.") })
    if (ask == "remove") AlertDialog({ ask = "" }, { TextButton(onClick = { ask = ""; hush(); if (play) mock = Human.State.None else Human.remove(ctx) }) { Text("Remove") } }, dismissButton = { TextButton(onClick = { ask = "" }) { Text("Keep it") } },
        title = { Text("Remove the human voice?") }, text = { Text("The app then speaks with the voice of Android. You can get the human voice again.") })
}

private fun hello(i: Int) = "Hello, I am ${Human.PEOPLE[i].name}. " + when (i) {
    0 -> "Take a breath. We have time."; 1 -> "Let us learn something new today!"; 2 -> "Here is what you learn today."; 3 -> "Five cards, two minutes. Ready?"; 4 -> "You did well yesterday."
    5 -> "Come on, one more round!"; 6 -> "Sit down, and listen."; 7 -> "Here are your lessons for today."; 8 -> "No rush. We go step by step."; else -> "Let me tell you a story."
}

/** One person: the print of the voice, the name, and how it sounds. */
@Composable
private fun Person(i: Int, chosen: Boolean, speaks: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = Human.PEOPLE[i]; val ink = listOf(tone.Rose, tone.Gold, tone.Sky, tone.Mint, tone.Iris)[i % 5]; val shape = RoundedCornerShape(20.dp)
    Row(modifier.clip(shape).background(if (chosen) ink.copy(alpha = 0.16f) else extra.card).border(1.5.dp, if (chosen) ink else Color.Transparent, shape).selectable(chosen, role = Role.RadioButton, onClick = onClick).heightIn(min = 76.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Print(i, p.woman, ink, speaks)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium)
            Text(p.about, color = extra.muted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A round sound wave. A high voice has many small waves, and a deep voice has a few big ones. */
@Composable
private fun Print(i: Int, high: Boolean, ink: Color, live: Boolean) {
    val t = clock(live); val path = remember { Path() }
    val loud by animateFloatAsState(if (live) 1f else 0.6f, tween(300), label = "loud")
    Canvas(Modifier.size(44.dp)) {
        val r = size.minDimension / 2; val waves = if (high) 11 + i % 5 * 2 else 5 + i % 5
        for (ring in 0..1) {
            path.rewind()
            for (k in 0..180) {
                val a = 2 * PI.toFloat() * k / 180
                val swell = (0.65f + 0.35f * sin(a * (2 + i % 3) + i + t.floatValue * 3)) * loud
                val d = r * (0.66f - ring * 0.24f) + r * 0.3f * swell * sin(a * waves + t.floatValue * (5 - ring * 9)) * (1 - ring * 0.45f)
                val x = center.x + d * cos(a); val y = center.y + d * sin(a)
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            if (ring == 0) drawPath(path, ink.copy(alpha = 0.22f))
            drawPath(path, ink.copy(alpha = 1f - ring * 0.4f), style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

/** Seconds, only while [live]. */
@Composable
private fun clock(live: Boolean) = remember { mutableFloatStateOf(0f) }.also { t ->
    LaunchedEffect(live) { if (live) { var last = 0L; while (true) { withFrameNanos { n -> if (last != 0L) t.floatValue += (n - last) / 1e9f; last = n }; kotlinx.coroutines.delay(com.lockedin.morning.core.Vault.pause()) } } }
}

/** The voice as a wave: smooth from the left up to [far], and with the hard steps of a robot after that. */
@Composable
private fun Wave(far: () -> Float, live: Boolean, modifier: Modifier, pen: Float = 1f) {
    val t = clock(live); val path = remember { Path() }
    val loud by animateFloatAsState(if (live) 1f else 0.7f, tween(400), label = "loud")
    val inks = listOf(tone.Iris, tone.Rose, MaterialTheme.colorScheme.primary); val grey = extra.muted
    Canvas(modifier) {
        val edge = size.width * far()
        if (edge < size.width) clipRect(left = edge) { steps(path, t.floatValue, loud, grey, pen) }
        if (edge > 0f) clipRect(right = edge) {
            inks.forEachIndexed { k, ink ->
                path.rewind()
                var x = 0f; val dx = 3.dp.toPx()
                while (x <= size.width + dx) { val y = center.y + lift(x / size.width, 2 - k, t.floatValue) * center.y * loud; if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y); x += dx }
                drawPath(path, ink.copy(alpha = if (k == 2) 1f else 0.7f), style = Stroke((if (k == 2) 4 else 2).dp.toPx() * pen, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        if (edge > 0f && edge < size.width) drawCircle(inks[2], 7.dp.toPx() * pen, Offset(edge, center.y + lift(far(), 0, t.floatValue) * center.y * loud))
    }
}

private fun DrawScope.steps(path: Path, t: Float, loud: Float, ink: Color, pen: Float) {
    val w = size.width / 26; val level = center.y / 9; val beat = (t * 5).toInt() / 5f
    path.rewind()
    for (i in 0..26) {
        val up = (lift((i + 0.5f) / 26, 0, beat) * center.y * loud / level).roundToInt() * level
        if (abs(up) > 1f) drawRect(ink.copy(alpha = 0.16f), Offset(i * w, minOf(center.y, center.y + up)), androidx.compose.ui.geometry.Size(w, abs(up)))
        if (i == 0) path.moveTo(0f, center.y + up) else path.lineTo(i * w, center.y + up)
        path.lineTo((i + 1) * w, center.y + up)
    }
    drawPath(path, ink, style = Stroke(3.dp.toPx() * pen, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
}

/** The height of line [k] at [u] (0 = left, 1 = right), from -1 to 1. */
private fun lift(u: Float, k: Int, t: Float) =
    sin(PI.toFloat() * u.coerceIn(0f, 1f)) * (0.55f * sin(u * (13 + k * 2.5f) - t * (4.2f + k)) + 0.35f * sin(u * (29 - k * 4) - t * (6.5f - k) + k)) * (0.9f - k * 0.2f)

/** A small row on the pages that speak: you can get a better voice. It goes away when you have it, or when you close it. */
@Composable
internal fun VoiceHint(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(!Practice.on && Human.hint(ctx)) }
    if (!show) return
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(extra.card).clickable(role = Role.Button) { MainActivity.openRoute.value = "settings/VOICE" }.padding(start = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Wave({ 0.5f }, false, Modifier.size(56.dp, 40.dp), 0.5f)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Does the voice sound like a robot?", style = MaterialTheme.typography.titleSmall)
            Text("Get a human voice. It is free.", color = extra.muted, style = MaterialTheme.typography.bodySmall)
        }
        IconButton(onClick = { Human.noHint(ctx); show = false }) { Icon(Icons.Rounded.Close, "Close this hint", tint = extra.muted) }
    }
}
