package com.lockedin.morning.ui.video

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Script
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

/** What the finger, the camera and the ring do now. The player draws it. */
class Hand {
    val at = Animatable(Offset(-1f, -1f), Offset.VectorConverter)
    /** 0 = above the glass, 1 = on it. */
    val press = Animatable(0f)
    val shown = Animatable(0f)
    /** A ring around the thing that the text talks about. */
    var ring by mutableStateOf<Rect?>(null)
    /** Grows with each tap, for the wave on the glass. */
    var taps by mutableStateOf(0)
    val zoom = Animatable(1f)
    val look = Animatable(Offset.Zero, Offset.VectorConverter)
}

/**
 * Plays the script of one mini video on the real app: finds a button by its words, moves the finger there and touches the
 * glass. [fast] is for the check of all videos: no reading time and quick moves.
 */
class Director(private val glass: ViewGroup, private val hand: Hand, private val fast: Boolean, private val go: (String) -> Unit, private val back: () -> Unit,
               private val ask: suspend (String, String) -> Unit, private val note: (String, String) -> Unit) {
    var paused by mutableStateOf(false)
    /** What did not work, for the check of all videos. */
    val trouble = mutableListOf<String>()
    private val w get() = glass.width.toFloat()
    private val h get() = glass.height.toFloat()

    suspend fun nap(ms: Long, real: Boolean = false) {
        var left = if (fast && !real) ms / 8 else ms
        while (left > 0 || paused) { delay(minOf(left, 40L).coerceAtLeast(16L)); if (!paused) left -= 40 }
    }

    suspend fun play(steps: List<Script.Step>, onStep: suspend (Int) -> Unit, voice: suspend () -> Unit) {
        steps.forEachIndexed { i, s ->
            onStep(i)
            coroutineScope {
                launch { nap(Script.readMs(s.say)); if (!fast) voice() }
                launch {
                    if (s.say.isNotEmpty() && s.acts.isNotEmpty()) nap(850)
                    s.acts.forEach { a -> act(a) }
                    if (s.acts.isNotEmpty()) nap(500)
                }
            }
        }
        wide()
    }

    private suspend fun act(a: Script.Act) {
        hand.ring = null
        when (a.verb) {
            "tap" -> on(a)?.let { tap(it) }
            "hold" -> on(a)?.let { press(it, 750) }
            "type" -> type(a)
            "key" -> field(a.what, a.n)?.let { it.config.getOrNull(SemanticsActions.OnImeAction)?.action?.invoke(); nap(300) }
            "slide" -> slide(a)
            "scroll" -> when (a.what) { "down", "" -> swipe(0.55f); "up" -> swipe(-0.55f); "top" -> repeat(6) { swipe(-0.8f, quick = true) }; else -> find(a, scroll = true) }
            "point" -> find(a)?.let { n -> val r = box(n); lookAt(r.center); hand.ring = r; nap(1300) }
            "until" -> { var t = 0; while (match(a.what, a.n) == null && t++ < 120) nap(80, real = true); if (t >= 120) trouble += "until ${a.what}" }
            "poke" -> a.what.split(' ').mapNotNull { it.toFloatOrNull() }.let { if (it.size == 2) tap(Offset(w * it[0], h * it[1])) }
            "drag" -> drag(a.what)
            "wide" -> wide()
            "wait" -> nap(Script.span(a.what), real = true)
            "skip" -> { val ms = Script.span(a.what); Time.shift += ms; Time.jump += ms; nap(300, real = true) }
            "back" -> { back(); nap(450) }
            "open" -> { go(a.what); nap(900, real = true) }
            "ask" -> { ask(a.what, a.value); nap(900, real = true); on(Script.Act("tap", a.value))?.let { tap(it) } }
            "words" -> trouble += "WORDS " + parts(false).joinToString(" ¦ ") { n -> (words(n) + n.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()).filter { it.isNotBlank() }.joinToString("/") + (if (SemanticsActions.SetText in n.config) "[field]" else if (SemanticsActions.OnClick in n.config) "[tap]" else "") }.replace(Regex("( ¦ )+"), " ¦ ")
            "note" -> { note(a.what, a.value); nap(1800) }
            else -> trouble += "unknown: ${a.verb}"
        }
    }

    // ------------------------------------------------------------------ what is on the glass

    private fun root(): ViewRootForTest? {
        fun look(v: View): ViewRootForTest? = (v as? ViewRootForTest) ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { look(g.getChildAt(it)) } }
        return look(glass)
    }

    private fun flat(n: SemanticsNode, out: MutableList<SemanticsNode> = mutableListOf()): List<SemanticsNode> { out += n; n.children.forEach { flat(it, out) }; return out }

    /** All parts of the page, or of the dialog that is on top of it. */
    private fun parts(merged: Boolean): List<SemanticsNode> {
        val o = root()?.semanticsOwner ?: return emptyList()
        val all = flat(if (merged) o.rootSemanticsNode else o.unmergedRootSemanticsNode)
        val top = all.lastOrNull { SemanticsProperties.IsDialog in it.config } ?: return all
        return flat(top)
    }

    private fun words(n: SemanticsNode): List<String> = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    /** The place of a part, also if it is not on the screen. */
    private fun full(n: SemanticsNode) = n.positionInRoot.let { Rect(it.x, it.y, it.x + n.size.width, it.y + n.size.height) }
    private fun box(n: SemanticsNode) = n.boundsInRoot.takeIf { it.width > 1 && it.height > 1 } ?: full(n)

    private fun match(what: String, nth: Int): SemanticsNode? {
        val hits = parts(false).mapNotNull { n -> words(n).map { Script.fit(it, what) }.filter { it >= 0 }.minOrNull()?.let { n to it } }.filter { it.first.size.width > 0 }
        val best = hits.minOfOrNull { it.second } ?: return null
        return hits.filter { it.second == best }.map { it.first }.sortedWith(compareBy({ (full(it).top / 8).toInt() }, { full(it).left })).getOrNull(nth - 1)
    }

    private fun field(what: String, nth: Int): SemanticsNode? {
        val all = parts(true).filter { SemanticsActions.SetText in it.config }
        if (what.isEmpty()) return all.getOrNull(nth - 1)
        val hits = all.mapNotNull { n -> (words(n) + n.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()).map { Script.fit(it, what) }.filter { it >= 0 }.minOrNull()?.let { n to it } }
        val best = hits.minOfOrNull { it.second } ?: return null
        return hits.filter { it.second == best }.map { it.first }.getOrNull(nth - 1)
    }

    private fun seen(n: SemanticsNode): Boolean {
        val f = full(n); val b = n.boundsInRoot
        val tall = minOf(f.height, h * 0.5f); val wide = minOf(f.width, w * 0.5f)
        return b.height >= tall * 0.95f && b.width >= wide * 0.95f && b.center.y in h * 0.1f..h * 0.93f
    }

    /** Finds a part by its words. It waits a moment for a page that still loads, and scrolls if the part is further down. */
    private suspend fun find(a: Script.Act, scroll: Boolean = true, get: () -> SemanticsNode? = { match(a.what, a.n) }): SemanticsNode? {
        var n = get()
        var t = 0
        while (n == null && t++ < 12) { nap(100, real = true); n = get() }
        var turns = 0
        while (n == null && scroll && turns++ < 14) { if (!swipe(0.6f, quick = true)) break; n = get() }
        // Not below: look above.
        turns = 0
        while (n == null && scroll && turns++ < 24) { if (!swipe(-0.6f, quick = true)) break; n = get() }
        if (n == null) { trouble += "${a.verb} ${a.what}" + (if (a.n > 1) " #${a.n}" else "") + "   on the page: " + parts(false).flatMap { words(it) }.filter { it.isNotBlank() }.distinct().take(45).joinToString(" ¦ ") { it.take(40) }; return null }
        if (!seen(n)) { bring(n); n = get() ?: n }
        return n
    }

    /** Scrolls the lists around [n] until it is in the middle. */
    private suspend fun bring(n: SemanticsNode) {
        var p = n.parent
        while (p != null) {
            val c = p.config
            val act = c.getOrNull(SemanticsActions.ScrollBy)?.action
            if (act != null) {
                val f = full(n); val b = full(p)
                c.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)?.let { r ->
                    val by = (f.center.x - b.center.x).coerceIn(-r.value(), r.maxValue() - r.value())
                    if (abs(by) > 4 && (f.right > b.right - 8 || f.left < b.left + 8)) { act(by, 0f); nap(450, real = true) }
                }
                c.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.let { r ->
                    // A long list knows only that there is more, not how much: it stops by itself at the end.
                    val by = f.center.y - h * 0.45f
                    if (abs(by) > 4 && (if (by > 0) r.maxValue() - r.value() >= 1f else r.value() >= 1f)) flick(by, act)
                }
            }
            p = p.parent
        }
    }

    /** Moves the page by [by], and the finger with it. */
    private suspend fun flick(by: Float, act: (Float, Float) -> Boolean) = coroutineScope {
        val up = by > 0
        launch {
            if (fast) return@launch
            hand.at.animateTo(Offset(w * 0.82f, h * if (up) 0.68f else 0.4f), tween(220))
            hand.press.animateTo(1f, tween(80))
            hand.at.animateTo(Offset(w * 0.82f, h * if (up) 0.36f else 0.72f), tween(330, easing = FastOutSlowInEasing))
            hand.press.animateTo(0f, tween(100))
        }
        nap(300)
        act(0f, by)
        nap(560, real = true)
    }

    /** One page down ([part] of the height), or up. False if there is nothing more. */
    private suspend fun swipe(part: Float, quick: Boolean = false): Boolean {
        val n = parts(false).filter { SemanticsActions.ScrollBy in it.config && SemanticsProperties.VerticalScrollAxisRange in it.config }.maxByOrNull { it.size.height.toFloat() * it.size.width } ?: return false
        val r = n.config[SemanticsProperties.VerticalScrollAxisRange]
        val by = h * part
        if (if (by > 0) r.maxValue() - r.value() < 1f else r.value() < 1f) return false
        val act = n.config[SemanticsActions.ScrollBy].action ?: return false
        if (quick) { act(0f, by); nap(420, real = true) } else flick(by, act)
        return true
    }

    // ------------------------------------------------------------------ the finger

    private suspend fun on(a: Script.Act): Offset? = find(a)?.let { n ->
        val b = box(n)
        // The words of a wide row begin at the left: touch the words, not the empty part.
        Offset(b.center.x, b.center.y)
    }

    private suspend fun lookAt(p: Offset) {
        if (fast) return
        coroutineScope {
            launch { hand.look.animateTo(p, tween(520, easing = FastOutSlowInEasing)) }
            launch { hand.zoom.animateTo(1.16f, tween(520, easing = FastOutSlowInEasing)) }
        }
    }

    suspend fun wide() { hand.ring = null; if (!fast) hand.zoom.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }

    private val glide = CubicBezierEasing(0.3f, 0f, 0.15f, 1f)

    private suspend fun move(to: Offset) = coroutineScope {
        if (fast) { hand.at.snapTo(to); return@coroutineScope }
        if (hand.shown.value < 1f) { if (hand.at.value.x < 0) hand.at.snapTo(Offset(w * 0.9f, h * 1.05f)); launch { hand.shown.animateTo(1f, tween(180)) } }
        val far = (to - hand.at.value).let { hypot(it.x, it.y) }
        launch { lookAt(to) }
        hand.at.animateTo(to, tween((260 + far * 0.32f).toInt().coerceAtMost(720), easing = glide))
    }

    private suspend fun tap(p: Offset) = press(p, 70)

    private suspend fun press(p: Offset, ms: Long) {
        move(p)
        nap(80)
        if (!fast) hand.press.animateTo(1f, tween(90))
        hand.taps++
        val t = SystemClock.uptimeMillis()
        touch(t, MotionEvent.ACTION_DOWN, p)
        nap(ms, real = ms > 200)
        touch(t, MotionEvent.ACTION_UP, p)
        if (!fast) hand.press.animateTo(0f, tween(160))
        nap(420, real = true)
    }

    private fun touch(t: Long, what: Int, p: Offset) {
        val e = MotionEvent.obtain(t, SystemClock.uptimeMillis(), what, p.x.coerceIn(0f, w - 1), p.y.coerceIn(0f, h - 1), 0)
        e.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
        try { glass.dispatchTouchEvent(e) } catch (x: Exception) { trouble += "touch: $x" }
        e.recycle()
    }

    /** "x y x y … [seconds]": parts of the width and of the height, 0 to 1. The finger stays on the glass. */
    private suspend fun drag(path: String) {
        val v = path.split(' ').mapNotNull { it.toFloatOrNull() }
        if (v.size < 4) { trouble += "drag $path"; return }
        val sec = if (v.size % 2 == 1) v.last() else 0.7f
        val pts = v.dropLast(v.size % 2).chunked(2).map { Offset(w * it[0], h * it[1]) }
        line(pts, (sec * 1000).toLong())
    }

    private suspend fun line(pts: List<Offset>, ms: Long) {
        move(pts[0])
        if (!fast) hand.press.animateTo(1f, tween(90))
        val t = SystemClock.uptimeMillis()
        touch(t, MotionEvent.ACTION_DOWN, pts[0])
        nap(60, real = true)
        val long = pts.zipWithNext { a, b -> (b - a).let { hypot(it.x, it.y) } }
        val all = long.sum().coerceAtLeast(1f)
        val start = SystemClock.uptimeMillis(); val time = if (fast) minOf(ms, 350) else ms
        while (true) {
            val part = ((SystemClock.uptimeMillis() - start) / time.toFloat()).coerceAtMost(1f)
            var left = all * FastOutSlowInEasing.transform(part); var i = 0
            while (i < long.size - 1 && left > long[i]) left -= long[i++]
            val p = pts[i] + (pts[i + 1] - pts[i]) * (if (long[i] == 0f) 1f else (left / long[i]).coerceAtMost(1f))
            hand.at.snapTo(p); touch(t, MotionEvent.ACTION_MOVE, p)
            if (part >= 1f) break
            delay(12)
        }
        nap(60, real = true)
        touch(t, MotionEvent.ACTION_UP, pts.last())
        if (!fast) hand.press.animateTo(0f, tween(160))
        nap(320, real = true)
    }

    private suspend fun type(a: Script.Act) {
        val n = find(a) { field(a.what, a.n) } ?: return
        val b = box(n)
        move(Offset(b.left + minOf(b.width * 0.5f, 260f), b.center.y))
        if (!fast) { hand.press.animateTo(1f, tween(80)); hand.taps++; hand.press.animateTo(0f, tween(140)) }
        val set = { t: String -> (field(a.what, a.n)?.takeIf { it.id == n.id } ?: n).config.getOrNull(SemanticsActions.SetText)?.action?.invoke(AnnotatedString(t)) }
        val text = a.value.replace("\\n", "\n")
        if (text.isEmpty() || fast) set(text) else {
            val pause = (900L / text.length).coerceIn(14L, 55L)
            for (i in 1..text.length) { set(text.take(i)); nap(pause) }
        }
        nap(260, real = true)
    }

    /** A slider: by its words, or "#2" for the second one. The value is 0 to 1. */
    private suspend fun slide(a: Script.Act) {
        val get = {
            val all = parts(true).filter { SemanticsActions.SetProgress in it.config }
            if (a.what.isEmpty()) all.getOrNull(a.n - 1) else all.filter { x -> words(x).any { Script.fit(it, a.what) >= 0 } }.getOrNull(a.n - 1)
        }
        val n = find(a, get = get) ?: return
        val r = n.config[SemanticsProperties.ProgressBarRangeInfo]
        val b = box(n); val to = a.value.toFloatOrNull() ?: 0.5f
        val from = ((r.current - r.range.start) / (r.range.endInclusive - r.range.start)).coerceIn(0f, 1f)
        val pad = b.width * 0.03f
        fun x(p: Float) = b.left + pad + (b.width - 2 * pad) * p
        line(listOf(Offset(x(from), b.center.y), Offset(x(to), b.center.y)), 700)
    }
}
