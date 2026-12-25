package com.lockedin.morning.ui.ease

import android.app.Activity
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lockedin.morning.core.Practice
import com.lockedin.morning.core.Reader
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.ease.Ease
import com.lockedin.morning.ui.kit.Link
import com.lockedin.morning.ui.kit.Tick
import com.lockedin.morning.ui.main.sharePng
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.video.Finder
import com.lockedin.morning.ui.video.GuideMark
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The question of a page. A screen reader can jump to it. */
internal val QuestionMark = SemanticsPropertyKey<Boolean>("Question")

/** The bar for selected text. */
private class Dock : TextToolbar {
    var copy by mutableStateOf<(() -> Unit)?>(null)
    var paste by mutableStateOf<(() -> Unit)?>(null)
    var cut by mutableStateOf<(() -> Unit)?>(null)
    var all by mutableStateOf<(() -> Unit)?>(null)
    var on by mutableStateOf(false)
    override val status get() = if (on) TextToolbarStatus.Shown else TextToolbarStatus.Hidden
    override fun hide() { on = false }
    override fun showMenu(rect: Rect, onCopyRequested: (() -> Unit)?, onPasteRequested: (() -> Unit)?, onCutRequested: (() -> Unit)?, onSelectAllRequested: (() -> Unit)?) { copy = onCopyRequested; paste = onPasteRequested; cut = onCutRequested; all = onSelectAllRequested; on = true }
}

private fun words(n: SemanticsNode): String = (n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + listOfNotNull(n.config.getOrNull(SemanticsProperties.EditableText)?.text)).joinToString(" ").trim()

private val yellow = Color(0xffffd54a)

/** Over all pages: ruler, focus line, panel, walkthrough, text bar, private screenshot and thumb button. It takes no touch that belongs to the page. */
@Composable
internal fun EaseLayer(open: (String) -> Unit, chip: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    val r = Ease.now
    if (Practice.on) { content(); return }
    com.lockedin.morning.ui.main.SendCheck()
    val view = LocalView.current; val ctx = LocalContext.current
    val find = remember(view) { Finder(view, all = false) }
    val density = LocalDensity.current
    val dock = remember { Dock() }
    var finger by remember { mutableFloatStateOf(-1f) }
    var panel by remember { mutableStateOf(false) }
    var tour by remember { mutableIntStateOf(-1) }
    var hide by remember { mutableStateOf<List<Rect>?>(null) }
    var report by remember { mutableStateOf<List<String>?>(null) }
    var drag by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(Size.Zero) }

    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                val p = e.changes.firstOrNull() ?: continue
                size = Size(this.size.width.toFloat(), this.size.height.toFloat())
                if (Ease.now.ruler) finger = p.position.y
                if (Ease.drawing > 0 && e.type == PointerEventType.Move && p.position.y > this.size.height - 90.dp.toPx()) bars(ctx, false)
                if (Ease.drawing > 0 && e.type == PointerEventType.Release) bars(ctx, true)
            }
        }
    }) {
        val scaled = if (r.text == 100) density else Density(density.density, density.fontScale * r.text / 100f)
        CompositionLocalProvider(LocalDensity provides scaled, LocalTextToolbar provides (if (r.dock) dock else LocalTextToolbar.current)) { content() }

        if (r.ruler && finger >= 0) Canvas(Modifier.fillMaxSize()) {
            val half = r.band * 14.dp.toPx() * density.fontScale; val a = finger - half; val b = finger + half
            drawRect(Color.Black.copy(alpha = .55f), size = Size(this.size.width, a.coerceAtLeast(0f)))
            if (b < this.size.height) drawRect(Color.Black.copy(alpha = .55f), Offset(0f, b), Size(this.size.width, this.size.height - b))
            drawLine(yellow, Offset(0f, b), Offset(this.size.width, b), 3.dp.toPx())
        }
        if (r.outline) FocusLine(find)
        JumpToQuestion(find)
        AutoTour { tour = 0 }
        EdgeLight()
        HintKey(find)

        Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().imePadding().padding(8.dp).semantics { set(GuideMark, true) }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chip()
            if (dock.on && r.dock) DockBar(dock, open)
            if (tour >= 0) Tour(find, tour, { tour = it }) { tour = -1 }
            hide?.let { l -> Hide(l, { hide = it }, { hide = null }) }
        }
        val hidden = hide
        if (hidden != null) Canvas(Modifier.fillMaxSize().padding(bottom = 150.dp).semantics { contentDescription = "Tap a part to hide it or to show it" }.pointerInput(Unit) {
            detectTapGestures { p ->
                val now = hide ?: return@detectTapGestures
                val old = now.filter { it.contains(p) }
                hide = if (old.isNotEmpty()) now - old.toSet() else find.parts(false).filter { words(it).isNotBlank() }.map { find.box(it) }.filter { it.contains(p) }.minByOrNull { it.width * it.height }?.let { now + it } ?: now
            }
        }) { hidden.forEach { drawRoundRect(Color(0xff30343f), it.topLeft - Offset(4f, 4f), Size(it.width + 8, it.height + 8), CornerRadius(12f)) } }

        if (drag) TapDrag { drag = false }
        if (r.steps && !drag && !panel) Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 60.dp, end = 8.dp).clip(RoundedCornerShape(14.dp)).background(extra.cardHigh).clickable { drag = true }.padding(12.dp).semantics { set(GuideMark, true) }) { Text("Drag with taps") }
        val showPanel = r.panel || Ease.timed > 0
        if (showPanel) Box(Modifier.align(Alignment.CenterEnd).semantics { set(GuideMark, true) }) {
            if (!panel) Box(Modifier.clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)).background(MaterialTheme.colorScheme.primary).clickable(onClickLabel = "Open the comfort panel") { panel = true }.size(44.dp, 56.dp).semantics { contentDescription = "Comfort panel" }, contentAlignment = Alignment.Center) { Text("Aa", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium) }
            else Panel({ panel = false }, { panel = false; tour = 0 }, { panel = false; hide = secrets(find) }, { panel = false; report = check(find, view, density.density) }, open)
        }
        report?.let { l -> Report(l) { report = null } }
        if (r.thumb.size == 2 && size.width > 0 && Ease.timed == 0) Thumb(r, size, open)
    }
    // Back closes the layers in the learner's order.
    val shown = buildList { if (dock.on && r.dock) add("Text bar"); if (tour >= 0) add("Walkthrough"); if (drag) add("Drag with taps"); if (panel) add("Comfort panel"); if (hide != null || report != null) add("Hidden parts"); if (r.ruler && finger >= 0) add("Reading ruler") }
    val first = r.back.firstOrNull { it in shown } ?: shown.firstOrNull()
    BackHandler(first != null) {
        when (first) { "Text bar" -> { dock.hide(); (ctx as? Activity)?.currentFocus?.clearFocus() }; "Walkthrough" -> tour = -1; "Drag with taps" -> drag = false; "Comfort panel" -> panel = false; "Hidden parts" -> { hide = null; report = null }; else -> finger = -1f }
    }
}

private fun bars(ctx: android.content.Context, show: Boolean) {
    val w = (ctx as? Activity)?.window ?: return
    WindowCompat.getInsetsController(w, w.decorView).apply { systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; if (show) show(WindowInsetsCompat.Type.navigationBars()) else hide(WindowInsetsCompat.Type.navigationBars()) }
}

/** A line around the part that has the keyboard focus. White and black together stay visible on each picture. */
@Composable
private fun FocusLine(find: Finder) {
    var at by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(find) { while (true) { at = runCatching { find.parts(false).lastOrNull { it.config.getOrNull(SemanticsProperties.Focused) == true }?.boundsInRoot }.getOrNull(); delay(120) } }
    val b = at ?: return
    Canvas(Modifier.fillMaxSize()) { val g = 5.dp.toPx(); listOf(Color.Black to 9.dp.toPx(), yellow to 5.dp.toPx(), Color.Black to 1.dp.toPx()).forEach { (c, w) -> drawRoundRect(c, Offset(b.left - g, b.top - g), Size(b.width + 2 * g, b.height + 2 * g), CornerRadius(14f), style = Stroke(w)) } }
}

/** A steady line around the screen for two seconds. It does not blink. */
@Composable
private fun EdgeLight() {
    val n = Ease.lights
    var on by remember { mutableStateOf(false) }
    val from = remember { n }
    LaunchedEffect(n) { if (n > from) { on = true; delay(2000) }; on = false }
    if (on) Box(Modifier.fillMaxSize().border(10.dp, yellow, RoundedCornerShape(28.dp)))
}

/** For a screen reader: a button at the start of the page that goes to the question. */
@Composable
private fun BoxScope.JumpToQuestion(find: Finder) {
    val ctx = LocalContext.current
    val touch = remember(Ease.questions) { ctx.getSystemService(android.view.accessibility.AccessibilityManager::class.java)?.isTouchExplorationEnabled == true }
    if (!touch || Ease.questions == 0) return
    Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().semantics { set(GuideMark, true); traversalIndex = -10f }.clip(RoundedCornerShape(12.dp)).background(extra.cardHigh).clickable { find.parts(false).firstOrNull { QuestionMark in it.config }?.config?.getOrNull(SemanticsActions.RequestFocus)?.action?.invoke() }.padding(12.dp)) { Text("Go to the question") }
}

/** The tour starts by itself on a new page with a question. It comes one time for each kind of page. */
@Composable
private fun AutoTour(start: () -> Unit) {
    val n = Ease.questions
    LaunchedEffect(n > 0) { val k = com.lockedin.morning.learn.way.Way.now.steps.lastOrNull()?.route?.substringBefore('/') ?: "lesson"; if (n > 0 && Ease.now.tour && Ease.timed == 0 && k !in Ease.now.toured) { delay(700); Ease.set(Ease.now.copy(toured = Ease.now.toured + k)); start() } }
}

/** Ctrl + H presses the hint button of the page. */
@Composable
private fun HintKey(find: Finder) {
    val n = Ease.hints; val from = remember { n }; val ctx = LocalContext.current
    LaunchedEffect(n) {
        if (n <= from) return@LaunchedEffect
        val b = find.parts(true).firstOrNull { SemanticsActions.OnClick in it.config && Regex("(?i)\\b(hint|clue|tip)\\b").containsMatchIn(words(it)) && SemanticsProperties.Disabled !in it.config }
        if (b == null) toast(ctx, "This page has no hint") else b.config[SemanticsActions.OnClick].action?.invoke()
    }
}

@Composable
private fun DockBar(d: Dock, open: (String) -> Unit) {
    val ctx = LocalContext.current
    val voice = remember { Reader(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { voice.close() } }
    fun text(f: (String) -> Unit) { d.copy?.invoke(); val t = ctx.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty(); d.hide(); if (t.isNotBlank()) f(t) }
    Row(Modifier.clip(RoundedCornerShape(18.dp)).background(extra.cardHigh).horizontalScroll(rememberScrollState())) {
        if (d.copy != null) {
            Link("Copy") { d.copy?.invoke(); d.hide() }
            Link("Read aloud") { d.copy?.invoke(); val t = ctx.getSystemService(ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty(); voice.say(t) }
            Link("Make a card") { text { com.lockedin.morning.learn.Mine.incoming.value = it; open("newcard") } }
            Link("Make a lesson") { text { com.lockedin.morning.learn.Notes.shared.value = com.lockedin.morning.learn.Notes.Draft("", it, "Selected text"); open("note") } }
        }
        d.cut?.let { c -> Link("Cut") { c(); d.hide() } }
        d.paste?.let { p -> Link("Paste") { p(); d.hide() } }
        d.all?.let { a -> Link("Select all") { a() } }
    }
}

/** Shows each control of a page in order. One switch (a tap, Space or Enter) goes to the next one. */
@Composable
private fun Tour(find: Finder, at: Int, go: (Int) -> Unit, end: () -> Unit) {
    val ctx = LocalContext.current
    val voice = remember { Reader(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { voice.close() } }
    val l = remember { find.parts(true).filter { (SemanticsActions.OnClick in it.config || SemanticsActions.SetText in it.config || SemanticsActions.SetProgress in it.config) && it.size.width > 0 } }
    if (at >= l.size) { LaunchedEffect(Unit) { toast(ctx, if (l.isEmpty()) "This page has no controls" else "You saw all ${l.size} controls. Now start."); end() }; return }
    val n = l[at]
    val kind = when { SemanticsActions.SetText in n.config -> "A text field"; SemanticsActions.SetProgress in n.config -> "A slider"; else -> n.config.getOrNull(SemanticsProperties.Role)?.toString()?.let { if (it == "Switch" || it == "Checkbox") "A switch" else "A button" } ?: "A button" }
    val say = "$kind: ${words(n).take(80).ifBlank { "without a name" }}"
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    var box by remember { mutableStateOf<Rect?>(null) }
    LaunchedEffect(at) { box = runCatching { n.boundsInRoot.takeIf { it.height > 1 } }.getOrNull(); voice.say(say); runCatching { focus.requestFocus() } }
    Column(Modifier.clip(RoundedCornerShape(18.dp)).background(extra.cardHigh).padding(14.dp)) {
        Text("${at + 1} of ${l.size} · $say"); Text(if (box == null) "This one is lower on the page." else "Nothing happens now. This is only a tour.", color = extra.muted)
        Row { androidx.compose.material3.Button({ go(at + 1) }, Modifier.focusRequester(focus)) { Text("Next") }; Link("Stop") { end() } }
    }
    box?.let { b -> androidx.compose.ui.window.Popup(Alignment.TopStart) { Canvas(Modifier.fillMaxSize()) { drawRoundRect(yellow, b.topLeft, b.size, CornerRadius(16f), style = Stroke(6.dp.toPx())) } } }
}

/** True while a text field with text has the focus. */
internal fun writing(view: View): Boolean = !Practice.on && runCatching { Finder(view, all = false).parts(false).any { it.config.getOrNull(SemanticsProperties.Focused) == true && SemanticsActions.SetText in it.config && (it.config.getOrNull(SemanticsProperties.EditableText)?.text?.length ?: 0) >= 10 } }.getOrDefault(false)

/** Fields and texts that look private. */
private fun secrets(find: Finder): List<Rect> = find.parts(false).filter { n -> SemanticsActions.SetText in n.config && !n.config.getOrNull(SemanticsProperties.EditableText)?.text.isNullOrBlank() || Ease.private(words(n)) }.map { find.box(it) }

@Composable
private fun Hide(l: List<Rect>, set: (List<Rect>) -> Unit, end: () -> Unit) {
    val ctx = LocalContext.current; val view = LocalView.current; val scope = rememberCoroutineScope()
    var shot by remember { mutableStateOf(false) }
    if (!shot) Column(Modifier.clip(RoundedCornerShape(18.dp)).background(extra.cardHigh).padding(12.dp)) {
        Text("${l.size} parts are hidden. Tap a part to hide or show it. Look at everything before you send the picture.")
        Row { Link("Make a picture") { shot = true }; Link("Show all", l.isNotEmpty()) { set(emptyList()) }; Link("Close") { end() } }
    }
    LaunchedEffect(shot) {
        if (!shot) return@LaunchedEffect
        delay(250)
        val w = (ctx as? Activity)?.window
        if (w == null) { shot = false; return@LaunchedEffect }
        val b = Bitmap.createBitmap(view.width.coerceAtLeast(1), view.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        runCatching { PixelCopy.request(w, b, { r -> scope.launch { if (r == PixelCopy.SUCCESS) sharePng(ctx, b, "screen", "Share this screen") else toast(ctx, "Android did not allow a picture of this page"); end() } }, Handler(Looper.getMainLooper())) }.onFailure { toast(ctx, "This page is protected"); end() }
    }
}

private fun check(find: Finder, view: View, density: Float): List<String> {
    val l = find.parts(true)
    val cut = find.parts(false).filter { n -> SemanticsActions.GetTextLayoutResult in n.config }.filter { n -> val out = mutableListOf<TextLayoutResult>(); runCatching { n.config[SemanticsActions.GetTextLayoutResult].action?.invoke(out) }; out.firstOrNull()?.hasVisualOverflow == true }
    val boxes = l.filter { it.size.width > 0 && it.boundsInRoot.height > 1 }.map { n -> val f = find.full(n); Ease.Box(words(n), f.left, f.top, f.right, f.bottom, SemanticsActions.OnClick in n.config, false) } + cut.map { n -> val f = find.full(n); Ease.Box(words(n), f.left, f.top, f.right, f.bottom, false, true) }
    return Ease.clipped(boxes, view.width.toFloat(), 48 * density)
}

@Composable
private fun Report(l: List<String>, end: () -> Unit) = Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .5f)).clickable(onClick = end).semantics { set(GuideMark, true) }, contentAlignment = Alignment.Center) {
    Column(Modifier.padding(24.dp).clip(RoundedCornerShape(22.dp)).background(extra.card).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (l.isEmpty()) "This page fits your settings" else "${l.size} problems on this page", style = MaterialTheme.typography.titleLarge)
        l.take(20).forEach { Text("• $it") }
        Text("The check looks at the part of the page that you see now, with your text size and screen.", color = extra.muted)
        Link("Close") { end() }
    }
}

@Composable
private fun Panel(close: () -> Unit, tour: () -> Unit, hide: () -> Unit, check: () -> Unit, open: (String) -> Unit) {
    val r = Ease.now
    Column(Modifier.width(280.dp).heightIn(max = 460.dp).clip(RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp)).background(extra.cardHigh).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Comfort", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); Link("Close") { close() } }
        Text("Text ${r.text}%"); Slider(r.text.toFloat(), { Ease.set(Ease.now.copy(text = (it / 10).roundToInt() * 10)) }, Modifier.semantics { contentDescription = "Text size" }, valueRange = 80f..180f)
        Text("Formulas ${r.maths}%"); Slider(r.maths.toFloat(), { Ease.set(Ease.now.copy(maths = (it / 10).roundToInt() * 10)) }, Modifier.semantics { contentDescription = "Formula size" }, valueRange = 80f..200f)
        Tick("Reading ruler", r.ruler) { Ease.set(r.copy(ruler = it)) }
        if (r.ruler) { Text("${r.band} lines"); Slider(r.band.toFloat(), { Ease.set(Ease.now.copy(band = it.roundToInt())) }, Modifier.semantics { contentDescription = "Height of the ruler" }, valueRange = 1f..6f) }
        Tick("Line around the focus", r.outline) { Ease.set(r.copy(outline = it)) }
        Tick("Simple words", r.plain) { Ease.set(r.copy(plain = it)) }
        Tick("No flashing", r.calm) { Ease.set(r.copy(calm = it)) }
        Link("Tour of this page with one switch") { tour() }; if (Ease.timed == 0) Link("Search or change a setting") { close(); open("find") }
        if (Ease.timed == 0) { Link("Private screenshot") { hide() }; Link("Check this page") { check() }; Link("All comfort settings") { close(); open("desk/comfort") } }
    }
}

/** The round button in the reach of the thumb. */
@Composable
private fun Thumb(r: Ease.Rules, size: Size, open: (String) -> Unit) {
    var on by remember { mutableStateOf(false) }
    val x = r.thumb[0] * size.width; val y = r.thumb[1] * size.height
    val d = LocalDensity.current
    @Composable fun Dot(dx: Float, dy: Float, text: String, says: String, big: Boolean, click: () -> Unit) {
        val s = if (big) 60.dp else 56.dp
        Box(Modifier.offset { val h = with(d) { s.toPx() / 2 }; IntOffset((x + dx - h).coerceIn(0f, size.width - 2 * h).roundToInt(), (y + dy - h).coerceIn(0f, size.height - 2 * h).roundToInt()) }.size(s).clip(CircleShape).background(if (big) MaterialTheme.colorScheme.primary.copy(alpha = .85f) else extra.cardHigh).clickable { click() }.semantics { contentDescription = says; set(GuideMark, true) }, contentAlignment = Alignment.Center) { Text(text, color = if (big) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
    }
    val g = with(d) { 84.dp.toPx() }
    // The buttons open away from the nearest side.
    val side = if (r.thumb[0] > .5f) -1 else 1
    if (on) r.pads.take(4).forEachIndexed { i, p -> val a = Math.toRadians(-100.0 + i * 50); Dot((side * g * kotlin.math.cos(a)).toFloat(), (g * kotlin.math.sin(a)).toFloat(), padName(p).take(8), padName(p), false) { on = false; open(p) } }
    Dot(0f, 0f, if (on) "×" else "•••", if (on) "Close the quick buttons" else "Quick buttons", true) { on = !on }
}

internal fun padName(route: String) = when (route) { "find" -> "Search"; "study" -> "Study"; "review" -> "Review"; "learn" -> "Learn"; "add" -> "Add"; "today" -> "Today"; "desk" -> "Desk"; "ask" -> "Ask"; "newcard" -> "Card"; "grow" -> "Grow"; else -> com.lockedin.morning.ui.main.deskPages[route.removePrefix("desk/")]?.first ?: route }

/** A page with a time limit: the comfort panel stays at hand. */
@Composable
internal fun Assessment() = DisposableEffect(Unit) { Ease.timed++; onDispose { Ease.timed-- } }

/** A page that is full of drawing: the bar at the bottom goes away while the finger draws near it. */
@Composable
internal fun DrawingPage() = DisposableEffect(Unit) { Ease.drawing++; onDispose { Ease.drawing-- } }
