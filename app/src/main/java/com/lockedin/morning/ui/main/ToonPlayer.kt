package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Toon
import com.lockedin.morning.learn.Toons
import com.lockedin.morning.ui.lock.PlayerState
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Sans
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.video.Speaker
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** All explainer lessons. The first page that needs them reads the scripts, not on the main thread. */
@Composable
internal fun allToons(): List<Toon.Lesson> = produceState(Toons.now().orEmpty()) { if (value.isEmpty()) value = withContext(Dispatchers.Default) { Toons.all() } }.value

internal fun ink(c: Int) = Color(0xFF000000.toInt() or c)

/** Draws the shapes of a lesson. Words are measured one time, at 40 px, and then made bigger or smaller. */
private class Brushes(private val d: DrawScope, private val m: TextMeasurer, private val k: Float, private val at: Offset) : Toon.Pen {
    override fun shape(lines: List<FloatArray>, closed: Boolean, width: Float, top: Int, low: Int, y0: Float, y1: Float, a: Float) {
        val p = Path()
        for (l in lines) {
            p.moveTo(at.x + l[0] * k, at.y + l[1] * k)
            var i = 2
            while (i < l.size) { p.lineTo(at.x + l[i] * k, at.y + l[i + 1] * k); i += 2 }
            if (closed) p.close()
        }
        val style = if (width > 0) Stroke(width * k, cap = StrokeCap.Round, join = StrokeJoin.Round) else Fill
        if (top == low || y1 - y0 < 0.1f) d.drawPath(p, ink(top), a.coerceIn(0f, 1f), style)
        else d.drawPath(p, Brush.verticalGradient(listOf(ink(top), ink(low)), at.y + y0 * k, at.y + y1 * k), a.coerceIn(0f, 1f), style)
    }

    override fun words(t: String, x: Float, y: Float, size: Float, turn: Float, color: Int, a: Float, align: Int) {
        if (size <= 0.01f) return
        val px = with(d) { 40f.toSp() }
        val r = m.measure(t, TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = px), softWrap = false, maxLines = 1)
        val s = size * k / 40f
        d.withTransform({ translate(at.x + x * k, at.y + y * k); rotate(turn, Offset.Zero); scale(s, s, Offset.Zero) }) {
            drawText(r, ink(color), Offset(when (align) { -1 -> 0f; 1 -> -r.size.width.toFloat(); else -> -r.size.width / 2f }, -r.size.height / 2f), a.coerceIn(0f, 1f))
        }
    }
}

/** The picture of a lesson at the moment [at]. [crop] fills a wide box, and the top and bottom are cut off. */
@Composable
internal fun ToonPicture(l: Toon.Lesson, modifier: Modifier = Modifier, crop: Boolean = false, at: () -> Long = { l.poster }) = PenPicture(l.top, l.low, modifier, crop) { Toon.draw(l, at(), it) }

/**
 * A picture on the stage of a lesson (160 × 140), on a ground that goes from [top] to [low].
 * [still] = it does not move: it is painted one time and then only copied to the screen. Use it for small pictures next to one that moves.
 */
@Composable
internal fun PenPicture(top: Int, low: Int, modifier: Modifier = Modifier, crop: Boolean = false, still: Boolean = false, draw: (Toon.Pen) -> Unit) {
    val m = rememberTextMeasurer(24)
    val paint: DrawScope.() -> Unit = {
        drawRect(Brush.verticalGradient(listOf(ink(top), ink(low))))
        val k = (size.width / Toon.W).let { w -> (size.height / Toon.H).let { h -> if (crop) maxOf(w, h) else minOf(w, h) } }
        val o = Offset((size.width - Toon.W * k) / 2, (size.height - Toon.H * k) / 2)
        clipRect(maxOf(0f, o.x), maxOf(0f, o.y), minOf(size.width, o.x + Toon.W * k), minOf(size.height, o.y + Toon.H * k)) { draw(Brushes(this, m, k, o)) }
    }
    if (!still) Canvas(modifier.clearAndSetSemantics {}, paint)
    else Spacer(modifier.clearAndSetSemantics {}.drawWithCache {
        val image = ImageBitmap(ceil(size.width).toInt().coerceAtLeast(1), ceil(size.height).toInt().coerceAtLeast(1))
        CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(image), size, paint)
        onDrawBehind { drawImage(image) }
    })
}

/** Draws a lesson at three moments on a small grey picture (40 × 35 points each), to compare two versions of the app. */
@Composable
internal fun rememberScenePrint(): (Toon.Lesson) -> IntArray {
    val m = rememberTextMeasurer(24); val d = androidx.compose.ui.platform.LocalDensity.current
    return remember(m, d) { { l ->
        listOf(l.poster, l.ms / 3, l.ms * 9 / 10).flatMap { t ->
            val image = ImageBitmap(40, 35)
            CanvasDrawScope().draw(d, androidx.compose.ui.unit.LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), androidx.compose.ui.geometry.Size(40f, 35f)) { drawRect(Brush.verticalGradient(listOf(ink(l.top), ink(l.low)))); Toon.draw(l, t, Brushes(this, m, 40f / Toon.W, Offset.Zero)) }
            val px = IntArray(40 * 35); image.readPixels(px); px.map { ((it shr 16 and 255) * 3 + (it shr 8 and 255) * 6 + (it and 255)) / 10 }
        }.toIntArray()
    } }
}

/** The small picture of a saved lesson, in a list of videos. */
@Composable
internal fun ToonThumb(videoId: String) { allToons().firstOrNull { it.id == videoId.removePrefix(Toons.PREFIX).substringBefore('+') }?.let { ToonPicture(it, Modifier.fillMaxSize(), crop = true) } }

/** The clock of some lessons that play one after the other, and the voice that reads them. */
internal class ToonClock(val list: List<Toon.Lesson>, from: Long = 0) {
    var at by mutableLongStateOf(from)
    var playing by mutableStateOf(true)
    /** The voice of the phone, or null = no voice. */
    var voice: Speaker? = null
    val ms = list.sumOf { it.ms }
    val over get() = at >= ms
    private var said = ""
    private var held = 0L

    /** The lesson that plays, and the time in it. */
    fun spot(t: Long = at): Pair<Toon.Lesson, Long> {
        var left = t
        for (l in list) { if (left < l.ms || l === list.last()) return l to left.coerceAtMost(l.ms); left -= l.ms }
        error("no lesson")
    }
    private fun start(l: Toon.Lesson) = list.takeWhile { it !== l }.sumOf { it.ms }
    fun go(t: Long) { at = t.coerceIn(0, ms); said = "" }
    /** Goes to a sentence: 1 = the next one, -1 = the one before, 0 = the start of this one. */
    fun step(by: Int) {
        val (l, t) = spot(); val i = l.step(t)
        // In the first second of a sentence, "back" means the one before it.
        go(start(l) + when { by > 0 -> l.says.getOrNull(i + 1)?.at ?: l.ms; by < 0 && t - l.says[i].at < 1200 -> l.says[maxOf(0, i - 1)].at; else -> l.says[i].at })
    }

    /** One picture later. The next sentence waits for the voice, but not for long. */
    fun tick(dt: Long) {
        if (!playing || over) return
        val (l, t) = spot(); val i = l.step(t); val key = "${l.id}$i"
        if (key != said) { said = key; held = 0; voice?.say(l.says[i].text); l.says.getOrNull(i + 1)?.let { voice?.soon(it.text) } }
        if (voice?.busy == true && t + dt >= l.says[i].at + l.says[i].ms && held < 5000) { held += dt; return }
        at = (at + dt).coerceAtMost(ms)
    }
    fun quiet() { voice?.stop(); said = "" }
}

/** Moves the clock with the pictures of the screen, while the page is open. */
@Composable
internal fun RunClock(c: ToonClock, voice: Boolean, each: (Long) -> Unit = {}) {
    val ctx = LocalContext.current
    DisposableEffect(c, voice) {
        val v = if (voice && !Practice.on) Speaker(ctx) else null
        c.voice = v
        onDispose { c.voice = null; v?.close() }
    }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(c) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = 0L; var jump = Time.jump
            try {
                while (true) withFrameMillis { now ->
                    val dt = if (last == 0L) 0L else (now - last).coerceIn(0, 100); last = now
                    // A mini video moves the time forward.
                    if (Time.jump != jump) { c.go(c.at + Time.jump - jump); jump = Time.jump }
                    each(dt); c.tick(dt)
                }
            }
            finally { c.quiet() }
        }
    }
}
/** The sentence under the picture. */
@Composable
internal fun ToonWords(c: ToonClock, modifier: Modifier = Modifier) {
    val say by remember(c) { derivedStateOf { c.spot().let { (l, t) -> l.says.getOrNull(l.step(t))?.text.orEmpty() } } }
    Text(say, modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = Color.White, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
}

/** Short lessons in the place of the YouTube video of a morning lesson. [state] counts what you watched, as for a real one. */
@Composable
internal fun ToonLesson(videoId: String, state: PlayerState, modifier: Modifier) {
    val list = produceState(emptyList<Toon.Lesson>(), videoId) { value = withContext(Dispatchers.Default) { Toons.of(videoId) } }.value
    if (list.isEmpty()) { Box(modifier.background(Color.Black)); return }
    val c = remember(videoId, list) { ToonClock(list, ((minOf(state.current, state.furthest) - 3).coerceAtLeast(0.0) * 1000).toLong()) }
    LaunchedEffect(c) { state.drawn = true; state.duration = (c.ms / 1000).toInt(); state.current = c.at / 1000.0; state.playing = true; state.ready = true }
    var told by remember(c) { mutableStateOf(c.at / 1000.0) }
    var since by remember(c) { mutableLongStateOf(0L) }
    RunClock(c, App.settings.toonVoice) { dt ->
        // The buttons of the lesson page move the time of [state].
        if (state.current != told) { c.go((state.current * 1000).toLong()); told = state.current }
        if (c.playing != state.playing) { c.playing = state.playing; if (!c.playing) c.quiet() }
        since += dt
        if (since >= 1000 || c.over && !state.ended) { since = 0; state.practice(c.at / 1000.0, c.ms / 1000.0); told = state.current }
    }
    val l by remember(c) { derivedStateOf { c.spot().first } }
    Column(modifier.background(ink(l.low)), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        key(l) { ToonPicture(l, Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H)) { c.spot().let { (x, t) -> if (x === l) t else 0 } } }
        Spacer(Modifier.height(18.dp))
        ToonWords(c, Modifier.padding(horizontal = 24.dp).heightIn(min = 112.dp))
    }
}
