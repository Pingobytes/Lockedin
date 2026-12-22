package com.lockedin.morning.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lockedin.morning.App
import com.lockedin.morning.learn.Yours
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** The last row of Today, Study and Life: change what the page shows. */
@Composable
internal fun YoursFoot(page: Yours.Page, onOpen: (String) -> Unit) {
    val n = watch { Yours.count(page, App.settings.yoursHidden) }
    Group(Modifier.padding(top = 6.dp)) {
        LineRow(Icons.Rounded.Tune, "Make it yours", if (n == 0) "Choose what ${page.title} shows, and the order" else "$n hidden. They stay in Find anything",
            onClick = { onOpen("yours/${page.key}") }, end = { More() })
    }
}

/** Each part has its own colour, in the small phone and in the list. */
@Composable
private fun tint(p: Yours.Part): Color {
    val all = listOf(tone.Sky, tone.Mint, tone.Gold, tone.Iris, tone.Flame, tone.Rose)
    return all[Yours.PARTS.filter { it.page == p.page }.indexOf(p) % all.size]
}

/** Make it yours: choose the parts of a page, and drag them into your order. The small phone shows the result. */
@Composable
fun YoursScreen(start: String, onBack: () -> Unit) = GrowPage("Make it yours", onBack) { pad ->
    var at by rememberSaveable(start) { mutableIntStateOf(Yours.Page.entries.indexOfFirst { it.key == start }.coerceAtLeast(0)) }
    val page = Yours.Page.entries[at]
    val saved = watch { App.settings.yoursOrder }
    val hidden = watch { App.settings.yoursHidden }
    val list = rememberLazyListState()
    val buzz = LocalHapticFeedback.current
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    // While you drag, the new order is only here. It is saved when you let go.
    var live by remember { mutableStateOf<List<Yours.Part>?>(null) }
    var held by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    val parts = live ?: Yours.order(page, saved)
    val now by rememberUpdatedState(parts)

    fun drop() {
        live?.let { App.settings.yoursOrder = Yours.save(it, App.settings.yoursOrder) }
        live = null; held = null; dy = 0f
    }
    fun swap(id: String, step: Int) {
        val l = now.toMutableList(); val i = l.indexOfFirst { it.id == id }; val j = i + step
        if (i < 0 || j !in l.indices) return
        l.add(j, l.removeAt(i))
        // The list must not follow the first row when that row moves.
        list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        live = l
    }
    fun drag(id: String, by: Float) {
        dy += by
        val rows = list.layoutInfo.visibleItemsInfo
        val me = rows.firstOrNull { it.key == id } ?: return
        val top = me.offset + dy; val end = top + me.size
        val edge = 40f
        if (end > list.layoutInfo.viewportEndOffset - edge && by > 0) dy += list.dispatchRawDelta(14f)
        if (top < list.layoutInfo.viewportStartOffset + edge && by < 0) dy += list.dispatchRawDelta(-14f)
        val i = now.indexOfFirst { it.id == id }
        val next = now.getOrNull(i + 1)?.let { n -> rows.firstOrNull { it.key == n.id } }
        val prev = now.getOrNull(i - 1)?.let { n -> rows.firstOrNull { it.key == n.id } }
        if (next != null && end > next.offset + next.size / 2f) { dy -= next.offset + next.size - me.offset - me.size; swap(id, 1); buzz.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        else if (prev != null && top < prev.offset + prev.size / 2f) { dy += me.offset - prev.offset; swap(id, -1); buzz.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    var ask by remember { mutableStateOf<Yours.Preset?>(null) }
    fun use(p: Yours.Preset) { open = null; App.settings.yoursOrder = p.order(); App.settings.yoursHidden = p.hide }
    ask?.let { p -> Confirm("Use the set ${p.name}?", "It changes Today, Study and Life. Your own order and choices are replaced.", "Use it", { ask = null }) { use(p); ask = null } }

    LazyColumn(Modifier.fillMaxSize().padding(pad), list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item("tabs") { Tabs(Yours.Page.entries.map { it.title }, at) { open = null; at = it } }
        item("top") {
            val big = LocalDensity.current.fontScale >= 1.3f
            val chosen = Yours.preset(saved, hidden)
            val sets: @Composable () -> Unit = {
                Text("Start from a set", style = MaterialTheme.typography.titleMedium)
                Yours.PRESETS.forEach { p ->
                    SelectChip(p.name, chosen == p, Modifier.fillMaxWidth()) { if (chosen == null) ask = p else use(p) }
                }
            }
            val note = chosen?.note ?: "Your own set"
            if (big) Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Phone(page, parts, hidden); sets(); Text(note, style = MaterialTheme.typography.bodySmall, color = extra.muted)
            } else Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Phone(page, parts, hidden)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sets()
                    Text(note, Modifier.heightIn(min = 34.dp), style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
        }
        item("how") { Text("Drag the dots to change the order. Turn off what you do not use.", style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 6.dp)) }
        items(parts, key = { it.id }) { p ->
            val mine = held == p.id
            val lift by animateDpAsState(if (mine) 10.dp else 0.dp, label = "lift")
            val on = p.id !in hidden
            Column(
                Modifier.then(if (mine) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)).zIndex(if (mine) 1f else 0f)
                    .graphicsLayer { translationY = if (held == p.id) dy else 0f; shadowElevation = lift.toPx(); shape = RoundedCornerShape(20.dp) }
                    .fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (mine) extra.cardHigh else extra.card)
            ) {
                PartRow(p, on, hidden, open == p.id, onOpen = { open = if (open == p.id) null else p.id },
                    handle = Modifier.pointerInput(p.id, page) {
                        detectDragGestures(
                            onDragStart = { open = null; held = p.id; dy = 0f; live = now; buzz.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragEnd = { drop() }, onDragCancel = { drop() },
                        ) { change, by -> change.consume(); drag(p.id, by.y) }
                    }.semantics {
                        contentDescription = "Move ${p.name}"
                        customActions = listOf(
                            CustomAccessibilityAction("Move up") { swap(p.id, -1); drop(); true },
                            CustomAccessibilityAction("Move down") { swap(p.id, 1); drop(); true },
                        )
                    })
                AnimatedVisibility(open == p.id) {
                    Column(Modifier.padding(start = 44.dp, end = 12.dp, bottom = 10.dp)) {
                        p.items.forEach { i ->
                            val id = p.id(i); val shows = on && id !in hidden
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Checkbox) { App.settings.yoursHidden = Yours.set(id, !shows, App.settings.yoursHidden) }.heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(i.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (shows) MaterialTheme.colorScheme.onSurface else extra.muted)
                                Checkbox(shows, null, Modifier.padding(end = 14.dp).semantics { contentDescription = i.name })
                            }
                        }
                    }
                }
            }
        }
        item("end") { Text("Hidden things are not deleted. Find them in Find anything, and turn them on here.", style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 4.dp)) }
    }
}

@Composable
private fun PartRow(p: Yours.Part, on: Boolean, hidden: Set<String>, open: Boolean, onOpen: () -> Unit, handle: Modifier) =
    Row(Modifier.fillMaxWidth().then(if (p.items.isEmpty()) Modifier else Modifier.clickable(onClickLabel = "Show the rows", onClick = onOpen)).padding(end = 14.dp).heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(handle.size(48.dp, 68.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.DragIndicator, null, tint = extra.muted) }
        Box(Modifier.size(6.dp, 34.dp).clip(CircleShape).background(if (on) tint(p) else extra.stroke))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(p.name, style = MaterialTheme.typography.titleMedium, color = if (on) MaterialTheme.colorScheme.onSurface else extra.muted)
            val n = p.items.count { p.id(it) !in hidden }
            Text(if (!on) "Hidden" else if (n < p.items.size) "$n of ${p.items.size} shown" else p.note, style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
        if (p.items.isNotEmpty()) {
            val turn by animateFloatAsState(if (open) 180f else 0f, label = "turn")
            Icon(Icons.Rounded.ExpandMore, if (open) "Close" else "Open", Modifier.padding(end = 10.dp).graphicsLayer { rotationZ = turn }, tint = extra.muted)
        }
        Switch(on, { App.settings.yoursHidden = Yours.set(p.id, it, App.settings.yoursHidden) }, Modifier.semantics { contentDescription = p.name })
    }

// ---------------------------------------------------------------------- the small phone

private val PHONE_W = 136.dp
private val PHONE_H = 268.dp

/** How tall a part is in the small phone. A part with many rows is taller, as on the real page. */
private fun tall(p: Yours.Part, hidden: Set<String>): Dp {
    val n = p.items.count { p.id(it) !in hidden }
    return when {
        p.page == Yours.Page.Life -> (8 + (n + 1) / 2 * 20).dp
        p.items.isNotEmpty() -> (10 + n * 9).dp
        p.key == "day" || p.key == "coming" || p.key == "memory" -> 46.dp
        p.key == "life" || p.key == "score" -> 34.dp
        else -> 28.dp
    }
}

@Composable
private fun Phone(page: Yours.Page, parts: List<Yours.Part>, hidden: Set<String>) {
    val shown = parts.filter { p -> p.id !in hidden && (p.items.isEmpty() || p.items.any { p.id(it) !in hidden }) }
    val top = if (page == Yours.Page.Today) 66.dp else if (page == Yours.Page.Study) 62.dp else 26.dp
    val gap = 6.dp
    val room = PHONE_H - top - 22.dp
    val need = shown.sumOf { (tall(it, hidden) + gap).value.toDouble() }.toFloat()
    val fit = if (need > room.value) room.value / need else 1f
    val names = shown.joinToString(", ") { it.name }
    Box(
        Modifier.size(PHONE_W, PHONE_H).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.background)
            .border(3.dp, extra.stroke, RoundedCornerShape(24.dp)).clearAndSetSemantics { contentDescription = "${page.title} shows: $names" }
    ) {
        Head(page)
        val spots = HashMap<String, Pair<Dp, Dp>>()
        var y = top
        for (p in shown) { val h = tall(p, hidden) * fit; spots[p.id] = y to h; y += (tall(p, hidden) + gap) * fit }
        for (p in Yours.PARTS) if (p.page == page) key(p.id) {
            val spot = spots[p.id]
            val soft = spring<Dp>(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)
            val py by animateDpAsState(spot?.first ?: (PHONE_H - 30.dp), soft, label = "y")
            val ph by animateDpAsState(spot?.second ?: 8.dp, soft, label = "h")
            val a by animateFloatAsState(if (spot != null) 1f else 0f, label = "a")
            Sketch(p, p.items.count { p.id(it) !in hidden }, tint(p), Modifier.graphicsLayer { translationY = py.toPx(); alpha = a }.padding(horizontal = 11.dp).fillMaxWidth().height(ph.coerceAtLeast(1.dp)))
        }
        // The bar at the bottom with the tabs.
        Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(20.dp).background(extra.card)) {
            val lit = if (page == Yours.Page.Study) 2 else 0
            repeat(5) { drawCircle(if (it == lit) Color.White.copy(alpha = 0f) else Color.Gray.copy(alpha = 0.5f), 2.5.dp.toPx(), Offset(size.width * (it + 1) / 6f, size.height * 0.45f)) }
        }
        val mark = MaterialTheme.colorScheme.primary
        Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(20.dp)) {
            val lit = if (page == Yours.Page.Study) 2 else 0
            drawRoundRect(mark, Offset(size.width * (lit + 1) / 6f - 7.dp.toPx(), size.height * 0.45f - 3.dp.toPx()), Size(14.dp.toPx(), 6.dp.toPx()), CornerRadius(3.dp.toPx()))
        }
    }
}

/** What each page always shows: the sky on Today, the cards and the timer on Study, the title on Life. */
@Composable
private fun Head(page: Yours.Page) {
    val ink = MaterialTheme.colorScheme.onSurface; val card = extra.card; val sun = tone.Gold; val sky = tone.Sky; val main = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(66.dp)) {
        val u = 1.dp.toPx()
        fun bar(x: Float, y: Float, w: Float, h: Float, c: Color) = drawRoundRect(c, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(minOf(h / 2, 6f) * u))
        when (page) {
            Yours.Page.Today -> {
                drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(sky.copy(alpha = 0.75f), sky.copy(alpha = 0.12f)), endY = 58 * u), size = Size(size.width, 58 * u))
                drawArc(ink.copy(alpha = 0.35f), 200f, 140f, false, Offset(14 * u, 24 * u), Size(size.width - 28 * u, 70 * u), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * u))
                drawCircle(sun, 7 * u, Offset(size.width * 0.66f, 26 * u))
                bar(14f, 14f, 44f, 6f, ink.copy(alpha = 0.85f))
            }
            Yours.Page.Study -> {
                bar(13f, 14f, 34f, 6f, ink.copy(alpha = 0.85f))
                for (x in listOf(11f, 71f)) { bar(x, 27f, 54f, 30f, card); bar(x + 6, 32f, 14f, 6f, ink.copy(alpha = 0.6f)); bar(x + 6, 45f, 42f, 7f, if (x < 20f) main else ink.copy(alpha = 0.2f)) }
            }
            Yours.Page.Life -> bar(13f, 14f, 28f, 6f, ink.copy(alpha = 0.85f))
        }
    }
}

/** A small drawing of a part: rows, tiles, a ring, bars or a timer. */
@Composable
private fun Sketch(p: Yours.Part, n: Int, tint: Color, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f); val card = extra.card
    Canvas(modifier) {
        val u = 1.dp.toPx(); val w = size.width; val h = size.height
        fun bar(x: Float, y: Float, bw: Float, bh: Float, c: Color) = drawRoundRect(c, Offset(x, y), Size(bw, bh), CornerRadius(minOf(bh / 2, 4 * u)))
        fun rows(count: Int, end: Boolean = false) {
            drawRoundRect(card, size = size, cornerRadius = CornerRadius(7 * u))
            val step = (h - 6 * u) / count.coerceAtLeast(1)
            repeat(count) { i ->
                val y = 3 * u + step * (i + 0.5f)
                drawCircle(tint, minOf(2.4f * u, step * 0.36f), Offset(9 * u, y))
                bar(17 * u, y - 1.4f * u, w * ((if (end) 0.3f else 0.4f) + 0.12f * (i * 7 % 4)), minOf(2.8f * u, step * 0.6f), ink)
                if (end) bar(w - 14 * u, y - 2.4f * u, 7 * u, 4.8f * u, tint.copy(alpha = 0.6f))
            }
        }
        fun tiles(count: Int, per: Int) {
            val lines = (count + per - 1) / per; val g = 4 * u
            val tw = (w - g * (per - 1)) / per; val th = (h - g * (lines - 1)) / lines.coerceAtLeast(1)
            repeat(count) { i ->
                val x = (i % per) * (tw + g); val y = (i / per) * (th + g)
                drawRoundRect(card, Offset(x, y), Size(tw, th), CornerRadius(5 * u))
                if (per == 2) { drawCircle(tint, minOf(3.4f * u, th * 0.3f), Offset(x + 8 * u, y + th / 2)); bar(x + 15 * u, y + th / 2 - 1.4f * u, tw * 0.45f, 2.8f * u, ink) }
                else { drawCircle(tint, minOf(4.5f * u, th * 0.25f), Offset(x + tw / 2, y + th * 0.4f)); bar(x + tw * 0.25f, y + th * 0.76f, tw * 0.5f, 2.2f * u, ink) }
            }
        }
        when {
            p.page == Yours.Page.Life -> tiles(n, 2)
            p.items.isNotEmpty() -> rows(n)
            p.key == "life" -> tiles(4, 4)
            p.key == "score" -> {
                drawRoundRect(card, size = size, cornerRadius = CornerRadius(7 * u))
                val r = minOf(h * 0.34f, 12 * u)
                drawCircle(ink, r, Offset(18 * u, h / 2), style = androidx.compose.ui.graphics.drawscope.Stroke(3 * u))
                drawArc(tint, -90f, 250f, false, Offset(18 * u - r, h / 2 - r), Size(2 * r, 2 * r), style = androidx.compose.ui.graphics.drawscope.Stroke(3 * u))
                bar(38 * u, h * 0.32f, w * 0.38f, 3 * u, ink); bar(38 * u, h * 0.58f, w * 0.26f, 3 * u, ink)
            }
            p.key == "idea" -> { drawRoundRect(tint.copy(alpha = 0.28f), size = size, cornerRadius = CornerRadius(7 * u)); drawCircle(tint, minOf(5 * u, h * 0.24f), Offset(14 * u, h / 2)); bar(26 * u, h * 0.32f, w * 0.52f, 3 * u, ink); bar(26 * u, h * 0.58f, w * 0.38f, 3 * u, ink) }
            p.key == "focus" -> { drawRoundRect(card, size = size, cornerRadius = CornerRadius(7 * u)); bar(8 * u, h * 0.26f, w * 0.3f, 3 * u, ink); repeat(3) { bar(8 * u + it * (w - 12 * u) / 3, h * 0.5f, (w - 24 * u) / 3, minOf(8 * u, h * 0.34f), if (it == 1) tint else tint.copy(alpha = 0.35f)) } }
            p.key == "memory" -> { drawRoundRect(card, size = size, cornerRadius = CornerRadius(7 * u)); repeat(9) { i -> val b = h * (0.2f + 0.09f * (i * 5 % 7)); bar(8 * u + i * (w - 16 * u) / 9, h - 5 * u - b, (w - 16 * u) / 9 - 3 * u, b, if (i == 0) tint else tint.copy(alpha = 0.45f)) } }
            else -> rows(3, p.key == "coming")
        }
    }
}
