package com.lockedin.morning.ui.toolbox

import android.media.AudioTrack
import android.os.Process
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lockedin.morning.App
import com.lockedin.morning.learn.Countdowns
import com.lockedin.morning.learn.Metro
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Plays the clicks from its own thread. The sound stream keeps the time, not a delay. */
private class Clicker(@Volatile var bpm: Int, @Volatile var beats: Int) {
    @Volatile private var on = true
    /** Frames that the speaker has played. */
    @Volatile var played = 0L
        private set
    val written = ConcurrentLinkedQueue<Metro.Beat>()

    private val thread = Thread {
        var track: AudioTrack? = null
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            val min = AudioTrack.getMinBufferSize(Metro.RATE, android.media.AudioFormat.CHANNEL_OUT_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT)
            val t = monoTrack(Metro.RATE, maxOf(min, 4096), AudioTrack.MODE_STREAM)
            track = t
            val renderer = Metro.Renderer()
            val buf = ShortArray(512)
            t.play()
            while (on) {
                renderer.fill(buf, bpm, beats) { written.add(it) }
                if (t.write(buf, 0, buf.size) < 0) break
                played = t.playbackHeadPosition.toLong() and 0xffffffffL
                // Only the last few beats matter.
                while (written.size > 16) written.poll()
            }
        } catch (_: Exception) {
        } finally {
            runCatching { track?.pause(); track?.flush() }
            runCatching { track?.release() }
        }
    }.apply { isDaemon = true; start() }

    fun stop() { on = false }
}

/** [swing] is -1 (left) to 1 (right). The weight sits higher for a slow speed, like on a real one. */
@Composable
private fun Pendulum(swing: Float, bpm: Int, beats: Int, at: Int) {
    val ink = MaterialTheme.colorScheme.onSurface; val wood = tone.Flame; val gold = tone.Gold; val stroke = extra.stroke
    Canvas(Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "Metronome pendulum" }) {
        val w = size.width; val h = size.height
        val body = Path().apply { moveTo(w * 0.37f, h * 0.05f); lineTo(w * 0.63f, h * 0.05f); lineTo(w * 0.82f, h * 0.88f); lineTo(w * 0.18f, h * 0.88f); close() }
        drawPath(body, wood.copy(alpha = 0.18f))
        drawPath(body, wood, style = Stroke(3.dp.toPx()))
        for (i in 0..8) { val y = h * (0.16f + i * 0.06f); drawLine(stroke, Offset(w * 0.46f, y), Offset(w * 0.54f, y), 2.dp.toPx()) }
        val pivot = Offset(w / 2, h * 0.74f)
        rotate(swing * 28f, pivot) {
            drawLine(ink, pivot, Offset(w / 2, h * 0.08f), 4.dp.toPx(), StrokeCap.Round)
            val y = h * (0.14f + 0.42f * (bpm - Metro.MIN) / (Metro.MAX - Metro.MIN))
            drawRoundRect(gold, Offset(w / 2 - w * 0.06f, y), Size(w * 0.12f, h * 0.08f), CornerRadius(6.dp.toPx()))
        }
        drawCircle(ink, 7.dp.toPx(), pivot)
        val gap = w * 0.64f / beats
        for (i in 0 until beats) {
            val c = Offset(w * 0.18f + gap * (i + 0.5f), h * 0.95f)
            val r = if (i == 0) w * 0.028f else w * 0.02f
            drawCircle(if (i == at) gold else stroke, r, c)
        }
    }
}

@Composable
internal fun ColumnScope.MetronomeTool() {
    val saved = remember { App.settings.toolMetro.split(",") }
    var bpm by rememberSaveable { mutableIntStateOf(Metro.clamp(saved.getOrNull(0)?.toIntOrNull() ?: 100)) }
    var sig by rememberSaveable { mutableIntStateOf((saved.getOrNull(1)?.toIntOrNull() ?: 2).coerceIn(Metro.SIGNATURES.indices)) }
    var running by remember { mutableStateOf(false) }
    var clicker by remember { mutableStateOf<Clicker?>(null) }
    var swing by remember { mutableFloatStateOf(0f) }
    var inBar by remember { mutableIntStateOf(-1) }
    var taps by remember { mutableStateOf(emptyList<Long>()) }
    val beats = Metro.SIGNATURES[sig].second
    fun set(v: Int) { bpm = Metro.clamp(v) }
    LaunchedEffect(bpm, sig) { delay(300); App.settings.toolMetro = "$bpm,$sig" }

    DisposableEffect(running) {
        val c = if (running) Clicker(bpm, beats) else null
        clicker = c
        onDispose { c?.stop(); clicker = null; swing = 0f; inBar = -1 }
    }
    // Stop when you leave the page or the app.
    LifecycleResumeEffect(Unit) { onPauseOrDispose { running = false; clicker?.stop() } }
    clicker?.let { it.bpm = bpm; it.beats = beats }
    KeepAwake(running)
    LaunchedEffect(clicker) {
        val c = clicker ?: return@LaunchedEffect
        var beat: Metro.Beat? = null
        while (true) withFrameNanos {
            val now = c.played
            while (true) { val n = c.written.peek() ?: break; if (n.frame > now) break; beat = c.written.poll() }
            beat?.let { b ->
                // The arm is at the end of its way on each click.
                val part = ((now - b.frame) / b.length).coerceIn(0.0, 1.0)
                swing = (cos(PI * part) * if (b.number % 2 == 0L) 1 else -1).toFloat()
                inBar = b.inBar
            }
        }
    }

    Pendulum(swing, bpm, beats, inBar)
    Text("$bpm BPM", style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(56.dp), lineHeight = fixedSp(62.dp)), textAlign = TextAlign.Center)
    Slider(bpm.toFloat(), { set(it.toInt()) }, Modifier.fillMaxWidth().semantics { contentDescription = "Speed" }, valueRange = Metro.MIN.toFloat()..Metro.MAX.toFloat())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(-5, -1, 1, 5).forEach { d -> GhostButton(if (d > 0) "+$d" else "$d", Modifier.weight(1f)) { set(bpm + d) } }
    }
    BigButton(if (running) "Stop" else "Start", color = if (running) tone.Rose else tone.Mint) { running = !running }
    GhostButton("Tap the speed") {
        taps = Metro.tap(taps, SystemClock.elapsedRealtime())
        Metro.tapBpm(taps)?.let(::set)
    }
    Text("Beats in a bar", color = extra.muted)
    Chips(Metro.SIGNATURES.map { it.first }, sig) { sig = it }
    Text("The first beat of each bar is higher and louder.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

/** Three soft bell notes. */
internal fun chime(): ShortArray {
    val rate = 32_000
    val notes = listOf(880.0, 1109.0, 1319.0)
    return ShortArray(rate * 2) { i ->
        var v = 0.0
        notes.forEachIndexed { n, hz ->
            val t = i.toDouble() / rate - n * 0.25
            if (t > 0) v += sin(2 * PI * hz * t) * exp(-t * 3.5) * minOf(1.0, t * 200)
        }
        (v / 3 * 0.8 * Short.MAX_VALUE).toInt().toShort()
    }
}

/** [sand] is the part still on top, 0 to 1. */
@Composable
private fun Glass(sand: Float, falling: Boolean, turn: Float, grain: Long, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface; val gold = tone.Gold; val wood = tone.Flame
    Canvas(modifier.semantics { contentDescription = "Hourglass, ${(sand * 100).toInt()} percent of the sand on top" }) {
        val w = size.width; val h = size.height; val mid = h / 2
        val top = h * 0.08f; val bottom = h * 0.92f; val neck = w * 0.025f; val wide = w * 0.34f; val cx = w / 2
        rotate(turn) {
            val glass = Path().apply {
                moveTo(cx - wide, top); lineTo(cx + wide, top)
                cubicTo(cx + wide, h * 0.32f, cx + neck, h * 0.42f, cx + neck, mid)
                cubicTo(cx + neck, h * 0.58f, cx + wide, h * 0.68f, cx + wide, bottom)
                lineTo(cx - wide, bottom)
                cubicTo(cx - wide, h * 0.68f, cx - neck, h * 0.58f, cx - neck, mid)
                cubicTo(cx - neck, h * 0.42f, cx - wide, h * 0.32f, cx - wide, top)
                close()
            }
            drawPath(glass, ink.copy(alpha = 0.05f))
            drawContext.canvas.save()
            drawContext.canvas.clipPath(glass)
            val surface = mid - (mid - top) * 0.82f * sand
            drawRect(gold, Offset(0f, surface), Size(w, mid - surface))
            val pile = (bottom - mid) * 0.82f * (1 - sand)
            val heap = Path().apply {
                moveTo(0f, bottom); lineTo(0f, bottom - pile * 0.6f)
                quadraticTo(cx, bottom - pile * 1.5f, w, bottom - pile * 0.6f)
                lineTo(w, bottom); close()
            }
            if (sand < 1f) drawPath(heap, gold)
            if (falling) {
                drawLine(gold, Offset(cx, mid), Offset(cx, bottom - pile), 2.5.dp.toPx())
                for (i in 0 until 6) {
                    val f = ((grain / 450f + i / 6f) % 1f)
                    drawCircle(gold, 2.dp.toPx(), Offset(cx + (if (i % 2 == 0) 4 else -4).dp.toPx() * f, mid + (bottom - pile - mid) * f))
                }
            }
            drawContext.canvas.restore()
            drawPath(glass, ink, style = Stroke(3.dp.toPx()))
            listOf(top - h * 0.05f, bottom).forEach { y -> drawRoundRect(wood, Offset(cx - w * 0.42f, y), Size(w * 0.84f, h * 0.05f), CornerRadius(8.dp.toPx())) }
        }
    }
}

private val PRESETS = listOf(1, 3, 5, 10, 25)

@Composable
internal fun ColumnScope.HourglassTool() {
    var pick by rememberSaveable { mutableIntStateOf(App.settings.toolHourglass) }
    var custom by rememberSaveable { mutableStateOf(pick !in PRESETS) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var total by rememberSaveable { mutableLongStateOf(0L) }
    var rung by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var sound by remember { mutableStateOf<AudioTrack?>(null) }
    val turn = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val on = startedAt != 0L
    val left = if (on) Countdowns.left(startedAt, total, now) else pick * 60_000L
    val running = on && left > 0
    fun quiet() { sound?.let { runCatching { it.release() } }; sound = null }
    fun flip() {
        quiet()
        total = pick * 60_000L
        now = SystemClock.elapsedRealtime()
        startedAt = now
        rung = false
        App.settings.toolHourglass = pick
        scope.launch { turn.snapTo(180f); turn.animateTo(360f, tween(500)); turn.snapTo(0f) }
    }
    LifecycleResumeEffect(Unit) {
        now = SystemClock.elapsedRealtime()
        onPauseOrDispose { quiet() }
    }
    LaunchedEffect(running) { while (running) { delay(50); now = SystemClock.elapsedRealtime() } }
    LaunchedEffect(on && left == 0L) {
        if (on && left == 0L && !rung) {
            rung = true
            // Not if you come back long after the end.
            if (SystemClock.elapsedRealtime() - startedAt - total < 5000) runCatching {
                val pcm = chime()
                val t = monoTrack(32_000, pcm.size * 2, AudioTrack.MODE_STATIC)
                t.write(pcm, 0, pcm.size)
                t.play()
                sound = t
            }
        }
    }
    KeepAwake(running)

    Glass(if (on) left.toFloat() / total else 1f, running, turn.value, now,
        Modifier.widthIn(max = 220.dp).fillMaxWidth().aspectRatio(0.72f).clickable(onClickLabel = "Flip the hourglass") { flip() })
    Text(if (on && left == 0L) "Time is up" else Countdowns.text(left),
        style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(52.dp), lineHeight = fixedSp(58.dp), fontFeatureSettings = "tnum"), textAlign = TextAlign.Center)
    BigButton(if (on) "Flip to start again" else "Start", color = tone.Gold) { flip() }
    if (on) GhostButton("Stop") { quiet(); startedAt = 0 }
    Chips(PRESETS.map { "$it min" } + "Custom", if (custom) PRESETS.size else PRESETS.indexOf(pick)) { i ->
        custom = i == PRESETS.size
        if (!custom) pick = PRESETS[i]
    }
    if (custom) Stepper("Minutes", pick, 1..180) { pick = it }
    Text("Tap the glass to flip it. The screen stays on. A soft chime plays at the end if this page is open.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)
}
