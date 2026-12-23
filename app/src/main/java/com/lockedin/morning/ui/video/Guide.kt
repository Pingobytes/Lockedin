package com.lockedin.morning.ui.video

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.Books
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Script
import com.lockedin.morning.learn.Texts
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Stage
import com.lockedin.morning.ui.theme.StageLayers
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * "Show me on my screen": the script of a mini video, but on your own page with your own data. The hand points at a
 * button, and you tap it. Nothing happens that you do not do yourself.
 */
object Guide {
    class Run(val video: Script.Video) {
        val moves = Script.moves(video)
        var at by mutableIntStateOf(0)
        /** The dialogs open inside the page while the guide is on, so that the hand can point at their buttons. */
        val stage = Stage()
        /** Where the finger left the glass. */
        internal var touched: (Offset) -> Unit = {}
    }

    var now by mutableStateOf<Run?>(null)
        private set

    fun stop() { now = null }

    /** Starts the guide of a video. The result is the page that it needs, or null if there is no such video. */
    suspend fun start(ctx: Context, id: String): String? {
        val v = withContext(Dispatchers.Default) { Videos.all(ctx) }.firstOrNull { it.id == id } ?: return null
        val r = page(v.open)
        now = if (r.second && Script.canShow(v)) Run(v) else null
        if (!r.second) toast(ctx, "Add one first. Then the app can show you.")
        return r.first
    }

    /** A video uses the exam, the text and the book of the practice person. This gives the page with yours. False = you have none. */
    fun page(route: String): Pair<String, Boolean> {
        val kind = route.substringBefore('/'); val id = route.substringAfter('/', "")
        return when {
            route.startsWith("scene/") || route.startsWith("@") -> "today" to true
            id == "bio" -> (Exams.coming().firstOrNull() ?: Exams.all().firstOrNull())?.let { "$kind/${it.id}" to true } ?: ("exam" to false)
            kind == "text" -> Texts.all().firstOrNull()?.let { "text/${it.id}" to true } ?: ("newtext" to false)
            kind == "book" -> Books.state().books.firstOrNull()?.let { "book/${it.id}" to true } ?: ("books" to false)
            else -> route to true
        }
    }
}

/** Sees each touch on the page below it, and takes none of them away. */
internal fun Modifier.guideTouch() = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            if (e.type == PointerEventType.Release) Guide.now?.touched?.invoke(e.changes.first().position)
        }
    }
}

/** The hand, the ring and the card with the text, on top of the app. [go] opens a page. */
@Composable
internal fun GuideLayer(run: Guide.Run, ownStage: Boolean, go: (String) -> Unit) {
    val view = LocalView.current
    val find = remember(view) { Finder(view, all = false) }
    val hand = remember(run) { Hand() }
    val scope = rememberCoroutineScope()
    var spot by remember(run) { mutableStateOf<Rect?>(null) }
    var lost by remember(run) { mutableStateOf(false) }
    val at = run.at
    val m = run.moves.getOrNull(at)

    fun next(from: Int, wait: Long = 0) { scope.launch { delay(wait); if (run.at == from) run.at = from + 1 } }

    LaunchedEffect(run, at) {
        spot = null; lost = false; hand.ring = null
        val a = m?.act
        if (a == null) { hand.shown.animateTo(0f, tween(200)); return@LaunchedEffect }
        if (a.verb == "open") { go(Guide.page(a.what).first); delay(600); next(at); return@LaunchedEffect }
        if (a.verb == "poke" || a.verb == "drag") {
            var r = Rect(0f, 0f, view.width.toFloat(), view.height.toFloat())
            if (a.value.isNotEmpty()) { repeat(40) { if (find.target(a) == null) delay(150) }; r = find.target(a)?.let(find::box) ?: r }
            val p = a.value.ifEmpty { a.what }.split(' ').mapNotNull { it.toFloatOrNull() }.chunked(2).filter { it.size == 2 }.map { Offset(r.left + r.width * it[0], r.top + r.height * it[1]) }
            p.firstOrNull()?.let { spot = Rect(it, 56f) }
            while (p.size > 1) for (q in p) { hand.shown.snapTo(1f); hand.at.animateTo(q, tween(520, easing = FastOutSlowInEasing)) }
            return@LaunchedEffect
        }
        val get = { if (a.verb == "back") find.match("Back", 1) else find.target(a) }
        val first = get()?.let(::typed)
        var gone = 0; var looked = false; var moved = false
        while (true) {
            val n = get()
            if (n == null) {
                gone++; spot = null
                if (gone == 7 && !looked) { looked = true; search(find, get) }
                if (gone > 9) {
                    lost = true
                    // You did this step already in another way: go on with the first of the next steps that is on the page.
                    val k = (at + 1..minOf(at + 2, run.moves.lastIndex)).firstOrNull { i -> run.moves[i].act?.let { it.verb in setOf("tap", "type", "slide") && find.target(it) != null } == true }
                    if (k != null && gone > 14) { run.at = k; return@LaunchedEffect }
                }
            } else {
                gone = 0; lost = false
                if (!moved && !find.seen(n)) { moved = true; bring(find, n, view.height) }
                spot = find.box(n)
                if (a.verb == "type" && first != null && typed(n).let { it != first && it.length >= minOf(3, a.value.length) } && !focused(n)) { next(at); return@LaunchedEffect }
            }
            delay(110)
        }
    }
    // The finger taps in the air above the button, again and again.
    LaunchedEffect(spot) {
        val r = spot
        hand.ring = r
        if (r == null) { hand.shown.animateTo(0f, tween(160)); return@LaunchedEffect }
        if (m?.act?.verb == "drag") return@LaunchedEffect
        val to = Offset(r.center.x, r.center.y + minOf(r.height * 0.18f, 14f))
        if (hand.at.value.x < 0) hand.at.snapTo(Offset(view.width * 0.8f, view.height.toFloat()))
        launch { hand.shown.animateTo(1f, tween(200)) }
        hand.at.animateTo(to, tween(420, easing = FastOutSlowInEasing))
        if (m?.act?.verb != "point") while (true) { delay(700); hand.press.animateTo(1f, tween(160)); hand.taps++; hand.press.animateTo(0f, tween(260)) }
    }
    run.touched = { p ->
        val a = m?.act?.verb
        if (a != null && a != "type" && a != "point" && a != "open" && spot?.inflate(34f)?.contains(p) == true) next(at, 380)
    }

    if (ownStage) {
        Box(Modifier.imePadding()) { StageLayers(run.stage) }
        BackHandler(run.stage.layers.isNotEmpty()) { run.stage.layers.lastOrNull()?.close?.invoke() }
    }
    Box(Modifier.fillMaxSize().semantics { this[GuideMark] = true }) {
        HandLayer(hand, Modifier.fillMaxSize())
        val low = (spot?.center?.y ?: 0f) < view.height * 0.5f
        // The bars of the phone and the keyboard stay free. This frame never changes: a card that gets its room when it moves would lie over the clock.
        Box(Modifier.fillMaxSize().statusBarsPadding().imePadding().navigationBarsPadding()) { Card(run, m, lost, Modifier.align(if (low) Alignment.BottomCenter else Alignment.TopCenter)) }
    }
}

private fun typed(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
private fun focused(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Focused) == true

/** Looks further down for a part, and goes back up if it is not there. */
private suspend fun search(f: Finder, get: () -> SemanticsNode?) {
    var gone = 0f
    repeat(10) {
        val l = f.list() ?: return
        val r = l.config[SemanticsProperties.VerticalScrollAxisRange]
        if (get() != null) return
        if (r.maxValue() - r.value() < 1f) { l.config[SemanticsActions.ScrollBy].action?.invoke(0f, -gone); delay(300); return }
        val by = l.size.height * 0.6f
        l.config[SemanticsActions.ScrollBy].action?.invoke(0f, by); gone += by
        delay(330)
    }
}

/** Scrolls the lists around [n] until you see it. */
private suspend fun bring(f: Finder, n: SemanticsNode, high: Int) {
    var p = n.parent
    while (p != null) {
        val act = p.config.getOrNull(SemanticsActions.ScrollBy)?.action
        if (act != null) {
            val a = f.full(n); val b = f.full(p)
            if (SemanticsProperties.HorizontalScrollAxisRange in p.config && (a.right > b.right || a.left < b.left)) act(a.center.x - b.center.x, 0f)
            if (SemanticsProperties.VerticalScrollAxisRange in p.config) { val by = a.center.y - high * 0.42f; if (abs(by) > 8) act(0f, by) }
            delay(380)
        }
        p = p.parent
    }
}

/** What to do now. */
@Composable
private fun Card(run: Guide.Run, m: Script.Move?, lost: Boolean, modifier: Modifier) =
    Surface(modifier.padding(12.dp).widthIn(max = 520.dp).fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 12.dp) {
        val a = m?.act
        Column(Modifier.padding(start = 18.dp, top = 6.dp, end = 6.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(run.video.title, Modifier.weight(1f), extra.muted, MaterialTheme.typography.bodySmall)
                IconButton({ Guide.stop() }) { Icon(Icons.Rounded.Close, "Stop showing me", tint = extra.muted) }
            }
            AnimatedContent(m, Modifier.padding(end = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(90)) }, label = "move") { x ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(x?.say?.ifEmpty { null } ?: if (x == null) "Done. You did it on your own page." else "Now you.", style = MaterialTheme.typography.titleMedium)
                    val task = x?.act?.let(Script::task).orEmpty()
                    if (task.isNotEmpty()) Text(if (x === m && lost) "\u201C${x?.act?.what.orEmpty()}\u201D is not on your page now. Use your own, or tap Next." else task,
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    val n = run.moves.size
                    // One part for each step. A long video gets one bar.
                    if (n <= 14) repeat(n) { i -> Spacer(Modifier.weight(1f, false).widthIn(max = 18.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(if (i < run.at) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) }
                    else Text("${minOf(run.at + 1, n)} of $n", color = extra.muted, style = MaterialTheme.typography.labelMedium)
                }
                if (run.at > 0 && m != null) TextButton({ run.at-- }) { Text("Back") }
                TextButton({ if (m == null) Guide.stop() else run.at++ }) { Text(if (m == null) "Close" else if (a == null || lost || a.verb == "type" || a.verb == "point") "Next" else "Skip") }
            }
        }
    }
