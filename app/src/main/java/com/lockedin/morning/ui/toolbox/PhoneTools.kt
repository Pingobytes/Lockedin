package com.lockedin.morning.ui.toolbox

import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.lockedin.morning.App
import com.lockedin.morning.learn.Picks
import com.lockedin.morning.learn.TapTest
import com.lockedin.morning.learn.ToneMath
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay

@Composable
internal fun PhoneNote(text: String, color: Color = extra.muted) =
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = color)

// ---------- Tone generator

/** Plays a sine wave from its own thread. It releases the sound track when it stops, like the metronome. */
private class Sine(@Volatile var hz: Int) {
    @Volatile private var on = true

    init {
        Thread {
            var track: AudioTrack? = null
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
                val min = AudioTrack.getMinBufferSize(ToneMath.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val t = monoTrack(ToneMath.RATE, maxOf(min, 4096), AudioTrack.MODE_STREAM)
                track = t
                val buf = ShortArray(512)
                var phase = 0.0
                var gain = 0f // The first block fades in, so there is no click.
                t.play()
                while (on) {
                    phase = ToneMath.fill(buf, phase, hz.toDouble(), gain, 1f)
                    gain = 1f
                    if (t.write(buf, 0, buf.size) < 0) break
                }
            } catch (_: Exception) {
            } finally {
                runCatching { track?.pause(); track?.flush() }
                runCatching { track?.release() }
            }
        }.apply { isDaemon = true; start() }
    }

    fun stop() { on = false }
}

private val TONE_NOTES = listOf(60, 62, 64, 65, 67, 69, 71, 72)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.ToneTool() {
    var hz by rememberSaveable { mutableIntStateOf(440) }
    var playing by remember { mutableStateOf(false) }
    var voice by remember { mutableStateOf<Sine?>(null) }
    DisposableEffect(playing) {
        val v = if (playing) Sine(hz) else null
        voice = v
        onDispose { v?.stop(); voice = null }
    }
    // Stop when the app goes to the background.
    LifecycleResumeEffect(Unit) { onPauseOrDispose { playing = false } }
    fun set(v: Int) { hz = ToneMath.clamp(v); voice?.hz = hz }
    val midi = ToneMath.nearest(hz.toDouble())

    AppCard(Modifier.fillMaxWidth()) {
        Text("$hz Hz", Modifier.fillMaxWidth(), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Nearest note: ${ToneMath.noteName(midi)} (${GraphFmt.one(ToneMath.noteHz(midi))} Hz)", Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(ToneMath.label(hz), Modifier.fillMaxWidth(), color = extra.muted, textAlign = TextAlign.Center)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalIconButton({ set(hz - 1) }, enabled = hz > ToneMath.MIN) { Icon(Icons.Rounded.Remove, "Lower by 1 Hz") }
        Slider(ToneMath.toSlider(hz), { set(ToneMath.fromSlider(it)) }, Modifier.weight(1f).semantics { contentDescription = "Frequency, $hz Hz" })
        FilledTonalIconButton({ set(hz + 1) }, enabled = hz < ToneMath.MAX) { Icon(Icons.Rounded.Add, "Raise by 1 Hz") }
    }
    PhoneNote("From ${ToneMath.MIN} to ${ToneMath.MAX} Hz.")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (m in TONE_NOTES) {
            val f = ToneMath.noteHz(m).let { Math.round(it).toInt() }
            SelectChip(ToneMath.noteName(m), hz == f) { set(f) }
        }
    }
    BigButton(if (playing) "Stop" else "Play", color = if (playing) tone.Rose else tone.Sky) { playing = !playing }
    PhoneNote("Keep the volume low. A pure tone can sound harsh. Do not hold the phone near your ear.", extra.warning)
}

/** Short number text for the tools in this file. */
internal object GraphFmt {
    fun one(v: Double): String = "%.1f".format(java.util.Locale.US, v)
}

// ---------- Screen test

/** Hides the status and navigation bars of the full screen window, and shows them again when it closes. */
@Composable
private fun HideBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window == null) onDispose { }
        else {
            if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.also {
                it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
        }
    }
}

private val SCREEN_COLOURS = listOf("Black" to Color.Black, "White" to Color.White, "Red" to Color(0xFFFF0000),
    "Green" to Color(0xFF00FF00), "Blue" to Color(0xFF0000FF), "Grey" to Color(0xFF808080))

@Composable
internal fun ColumnScope.ScreenTestTool() {
    var open by rememberSaveable { mutableStateOf(false) }
    Text("Look at the whole screen in 6 plain colours. A dead pixel stays dark on a bright colour, or bright on black.",
        style = MaterialTheme.typography.bodyLarge)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((name, c) in SCREEN_COLOURS) Box(Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(8.dp)).background(c)
            .border(1.dp, extra.stroke, RoundedCornerShape(8.dp)).semantics { contentDescription = name })
    }
    BigButton("Start the screen test", color = tone.Sky) { open = true }
    PhoneNote("Tap the screen for the next colour. Tap the X at the top left to exit.")

    if (open) FullScreen({ open = false }) {
        var at by rememberSaveable { mutableIntStateOf(0) }
        var label by remember { mutableStateOf(true) }
        val (name, c) = SCREEN_COLOURS[at]
        val ink = if (c.luminance() > 0.4f) Color.Black else Color.White
        HideBars()
        KeepAwake(true)
        LaunchedEffect(at) { label = true; delay(1500); label = false }
        Box(Modifier.fillMaxSize().background(c)
            .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Next colour") { at = (at + 1) % SCREEN_COLOURS.size })
        Box(Modifier.align(Alignment.TopStart).displayCutoutPadding().padding(12.dp).size(48.dp).clip(CircleShape)
            .background(ink.copy(alpha = 0.25f)).clickable(onClickLabel = "Exit the screen test") { open = false },
            contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, "Exit the screen test", tint = ink) }
        if (label) Text("$name, ${at + 1} of ${SCREEN_COLOURS.size}", Modifier.align(Alignment.BottomCenter).displayCutoutPadding().padding(24.dp),
            color = ink, style = MaterialTheme.typography.titleMedium)
    }
}

// ---------- Touch test

private class Trail(val color: Color) { val pts = ArrayList<Offset>() }

@Composable
internal fun ColumnScope.TouchTestTool() {
    val colors = toolColors()
    val trails = remember { ArrayList<Trail>() }
    var tick by remember { mutableIntStateOf(0) }
    var now by remember { mutableIntStateOf(0) }
    var most by remember { mutableIntStateOf(0) }
    var rings by remember { mutableStateOf(emptyList<Offset>()) }
    val paper = extra.card; val line = extra.stroke

    Text("Touch points now: $now", style = MaterialTheme.typography.titleLarge)
    Text("Most at one time: $most", color = extra.muted)
    Canvas(Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(16.dp)).background(paper).border(1.dp, line, RoundedCornerShape(16.dp))
        .semantics { contentDescription = "Touch area. Draw with one or more fingers." }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                val live = HashMap<Long, Trail>()
                while (true) {
                    val e = awaitPointerEvent()
                    for (c in e.changes) {
                        if (c.pressed) {
                            val key = c.id.value
                            val t = live.getOrPut(key) {
                                Trail(colors[(key % colors.size).toInt()]).also { trails.add(it); if (trails.size > 80) trails.removeAt(0) }
                            }
                            if (t.pts.size < 3000) t.pts.add(c.position)
                        } else live.remove(c.id.value)
                        c.consume()
                    }
                    val down = e.changes.filter { it.pressed }
                    now = down.size
                    if (now > most) most = now
                    rings = down.map { it.position }
                    tick++
                }
            }
        }) {
        tick.let { }
        for (t in trails.toList()) {
            if (t.pts.size == 1) drawCircle(t.color, 5.dp.toPx(), t.pts[0])
            else if (t.pts.size > 1) {
                val p = Path().apply { moveTo(t.pts[0].x, t.pts[0].y); for (i in 1 until t.pts.size) lineTo(t.pts[i].x, t.pts[i].y) }
                drawPath(p, t.color, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        for (r in rings) { drawCircle(Color.White.copy(alpha = 0.35f), 30.dp.toPx(), r); drawCircle(line, 30.dp.toPx(), r, style = Stroke(2.dp.toPx())) }
    }
    GhostButton("Clear") { trails.clear(); most = 0; now = 0; rings = emptyList(); tick++ }
    PhoneNote("Put 1 to 10 fingers on the box. Each touch point draws its own colour.")
}

// ---------- Sketch pad

private class Ink(val color: Color, val width: Float, val erase: Boolean) { val pts = ArrayList<Offset>() }

private val BRUSHES = listOf("Thin" to 3f, "Medium" to 8f, "Thick" to 18f)
private val PAINT_NAMES = listOf("Blue", "Gold", "Pink", "Green", "Purple", "Orange")

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.SketchTool() {
    val colors = toolColors()
    val inks = remember { ArrayList<Ink>() }
    var tick by remember { mutableIntStateOf(0) }
    var colorAt by rememberSaveable { mutableIntStateOf(0) }
    var sizeAt by rememberSaveable { mutableIntStateOf(1) }
    var eraser by rememberSaveable { mutableStateOf(false) }
    val paper = extra.card

    Canvas(Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(16.dp)).background(paper).border(1.dp, extra.stroke, RoundedCornerShape(16.dp))
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .semantics { contentDescription = "Drawing area" }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val w = BRUSHES[sizeAt].second.dp.toPx() * (if (eraser) 2f else 1f)
                val ink = Ink(colors[colorAt], w, eraser)
                ink.pts.add(down.position)
                inks.add(ink); if (inks.size > 200) inks.removeAt(0)
                tick++
                drag(down.id) { change ->
                    if (ink.pts.size < 4000) ink.pts.add(change.position)
                    change.consume(); tick++
                }
            }
        }) {
        tick.let { }
        for (k in inks.toList()) {
            val mode = if (k.erase) BlendMode.Clear else BlendMode.SrcOver
            if (k.pts.size == 1) drawCircle(k.color, k.width / 2, k.pts[0], blendMode = mode)
            else {
                val p = Path().apply { moveTo(k.pts[0].x, k.pts[0].y); for (i in 1 until k.pts.size) lineTo(k.pts[i].x, k.pts[i].y) }
                drawPath(p, k.color, style = Stroke(k.width, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = mode)
            }
        }
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEachIndexed { i, c ->
            val on = !eraser && colorAt == i
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = "Use ${PAINT_NAMES[i]}") { colorAt = i; eraser = false }
                .semantics { contentDescription = "${PAINT_NAMES[i]}${if (on) ", chosen" else ""}" }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(if (on) 38.dp else 30.dp).clip(CircleShape).background(c)
                    .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.onSurface else extra.stroke, CircleShape))
            }
        }
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BRUSHES.forEachIndexed { i, (n, _) -> SelectChip(n, sizeAt == i) { sizeAt = i } }
        SelectChip("Eraser", eraser) { eraser = !eraser }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton("Undo", Modifier.weight(1f)) { inks.removeLastOrNull(); tick++ }
        GhostButton("Clear", Modifier.weight(1f)) { inks.clear(); tick++ }
    }
    PhoneNote("Your drawing is not saved. It goes away when you leave this page.")
}

// ---------- Keyboard test

@Composable
private fun PadKey(label: String, count: Int, modifier: Modifier, onTap: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var flash by remember { mutableStateOf(false) }
    LaunchedEffect(count) { if (count > 0) { flash = true; delay(160); flash = false } }
    val lit = pressed || flash
    val bg = if (lit) tone.Gold else extra.card
    val ink = if (lit) Color.Black else MaterialTheme.colorScheme.onSurface
    Column(modifier.heightIn(min = 78.dp).clip(RoundedCornerShape(16.dp)).background(bg).border(1.dp, extra.stroke, RoundedCornerShape(16.dp))
        .clickable(source, null, onClickLabel = "Tap key $label") { onTap() }.padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(label, color = ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(if (count == 1) "1 tap" else "$count taps", color = ink, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun ColumnScope.KeyboardTool() {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#")
    val counts = remember { mutableStateOf(List(12) { 0 }) }
    val best = watch { App.settings.toolTapBest }
    var phase by rememberSaveable { mutableIntStateOf(0) } // 0 waiting, 1 running, 2 done
    var taps by rememberSaveable { mutableIntStateOf(0) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var left by remember { mutableLongStateOf(TapTest.SECONDS * 1000L) }
    var fresh by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(phase) {
        if (phase == 1) {
            if (startedAt == 0L) startedAt = SystemClock.elapsedRealtime()
            while (true) {
                left = TapTest.SECONDS * 1000L - (SystemClock.elapsedRealtime() - startedAt)
                if (left <= 0) {
                    left = 0
                    fresh = TapTest.isBest(taps, App.settings.toolTapBest)
                    if (fresh) App.settings.toolTapBest = taps
                    phase = 2
                    break
                }
                delay(50)
            }
        }
    }

    SectionTitle("Keys")
    for (row in 0 until 4) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (col in 0 until 3) {
            val i = row * 3 + col
            PadKey(keys[i], counts.value[i], Modifier.weight(1f)) { counts.value = counts.value.toMutableList().also { it[i]++ } }
        }
    }
    GhostButton("Clear the counts") { counts.value = List(12) { 0 } }

    SectionTitle("Tap speed")
    Text("Tap as fast as you can for ${TapTest.SECONDS} seconds. The timer starts at your first tap.", style = MaterialTheme.typography.bodyLarge)
    Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp))
        .background(if (phase == 1) tone.Gold else extra.card).border(1.dp, extra.stroke, RoundedCornerShape(20.dp))
        .semantics { contentDescription = "Tap pad" }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                if (phase == 0) { taps = 1; startedAt = SystemClock.elapsedRealtime(); left = TapTest.SECONDS * 1000L; fresh = false; phase = 1 }
                else if (phase == 1) taps++
            }
        }, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (phase) {
                0 -> Text("Tap here to start", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                1 -> {
                    Text("$taps", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = Color.Black)
                    Text("${(left + 999) / 1000} s left", color = Color.Black)
                }
                else -> {
                    Text("$taps taps", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text("${GraphFmt.one(TapTest.perSecond(taps))} taps a second")
                }
            }
        }
    }
    if (phase == 2) {
        if (fresh) Text("New best score!", color = extra.success, style = MaterialTheme.typography.titleMedium)
        BigButton("Try again", color = tone.Sky) { phase = 0; taps = 0; startedAt = 0L; fresh = false }
    }
    Text(if (best > 0) "Best score: $best taps in ${TapTest.SECONDS} seconds" else "No best score yet.", color = extra.muted)
}
