package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.StudySession
import com.lockedin.morning.learn.MindMap
import com.lockedin.morning.learn.Recall
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.onColor
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import com.lockedin.morning.ui.text.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun branchColours(): List<Color> = listOf(tone.Sky, tone.Gold, tone.Mint, tone.Rose, tone.Iris, tone.Flame)

/** The shape of a map without words, for the list and the empty page. */
@Composable
private fun MapShape(m: MindMap.Map, modifier: Modifier) {
    val colours = branchColours()
    val centre = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val box = MindMap.Dim(40f, 18f)
        val at = MindMap.layout(m.copy(nodes = m.nodes.map { it.copy(dx = 0f, dy = 0f) }), (m.nodes.map { it.id } + 0).associateWith { box }, 26f, 8f)
        val w = at.values.maxOf { kotlin.math.abs(it.x) } * 2 + 44f
        val h = at.values.maxOf { kotlin.math.abs(it.y) } * 2 + 22f
        val s = minOf(size.width / w, size.height / h)
        fun o(id: Int) = at.getValue(id).let { Offset(size.width / 2 + it.x * s, size.height / 2 + it.y * s) }
        m.nodes.forEach { n ->
            val c = colours[n.colour]
            drawLine(c, o(n.parent), o(n.id), 2.dp.toPx(), StrokeCap.Round)
            drawCircle(c, minOf(9f * s, 7.dp.toPx()), o(n.id))
        }
        drawCircle(centre, minOf(16f * s, 11.dp.toPx()), o(0))
    }
}

private val SAMPLE = MindMap.Map(1, "Sample", listOf(1, 2, 3, 4, 5).map { MindMap.Node(it, 0, "x", it - 1) } +
    listOf(1, 1, 2, 3, 3, 4, 5).mapIndexed { i, p -> MindMap.Node(6 + i, p, "x", p - 1) })

@Composable
fun MindMapsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Mind maps", onBack) { pad ->
    val maps = watch { MindMap.all(App.settings.mindMaps) }
    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (maps.isEmpty()) {
                MapShape(SAMPLE, Modifier.fillMaxWidth().height(200.dp))
                Text("See how a topic fits together", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("Put the topic in the middle and add branches. Then make flashcards from your map.",
                    color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            } else maps.asReversed().forEach { m ->
                AppCard(Modifier.fillMaxWidth(), onClick = { onOpen("mindmap/${m.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MapShape(m, Modifier.size(width = 76.dp, height = 52.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${m.nodes.size} ${if (m.nodes.size == 1) "branch" else "branches"}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                        }
                        More()
                    }
                }
            }
        }
        if (maps.size < MindMap.MAX_MAPS) BigButton("New map", Modifier.padding(vertical = 14.dp)) { onOpen("mindmap/0") }
        else Text("You have ${MindMap.MAX_MAPS} maps. Delete one to make a new one.", color = extra.muted, modifier = Modifier.padding(vertical = 14.dp))
    }
}

private class MapLook(val face: Color, val ink: Color, val centre: Color, val onCentre: Color, val mark: Color, val colours: List<Color>)

/** Draws the map in its own units, the centre at (0, 0). The screen and the shared picture use it. */
private fun DrawScope.drawMap(
    m: MindMap.Map, at: Map<Int, MindMap.Pt>, sizes: Map<Int, MindMap.Dim>, words: Map<Int, TextLayoutResult>, look: MapLook, unit: Float, selected: Int,
) {
    m.nodes.forEach { n ->
        val a = at[n.parent] ?: return@forEach
        val b = at[n.id] ?: return@forEach
        val side = if (b.x >= a.x) 1 else -1
        val from = Offset(a.x + side * sizes.getValue(n.parent).w / 2, a.y)
        val to = Offset(b.x - side * sizes.getValue(n.id).w / 2, b.y)
        val mid = (from.x + to.x) / 2
        var depth = 1
        var up = n.parent
        while (up != 0) { depth++; up = m.node(up)?.parent ?: 0 }
        val thick = (if (depth == 1) 7f else if (depth == 2) 4.5f else 2.5f) * unit
        drawPath(Path().apply { moveTo(from.x, from.y); cubicTo(mid, from.y, mid, to.y, to.x, to.y) }, look.colours[n.colour], style = Stroke(thick, cap = StrokeCap.Round))
    }
    (listOf(0) + m.nodes.map { it.id }).forEach { id ->
        val p = at[id] ?: return@forEach
        val s = sizes.getValue(id)
        val t = words.getValue(id)
        val colour = m.node(id)?.let { look.colours[it.colour] } ?: look.centre
        val corner = Offset(p.x - s.w / 2, p.y - s.h / 2)
        val box = Size(s.w, s.h)
        val round = CornerRadius(14f * unit)
        drawRoundRect(if (id == 0) look.centre else look.face, corner, box, round)
        if (id != 0) drawRoundRect(colour, corner, box, round, style = Stroke(2f * unit))
        if (id == selected) drawRoundRect(look.mark, Offset(corner.x - 4f * unit, corner.y - 4f * unit), Size(s.w + 8f * unit, s.h + 8f * unit), CornerRadius(17f * unit), style = Stroke(3f * unit))
        drawText(t, color = if (id == 0) look.onCentre else look.ink, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
    }
}

/** The corners of all boxes: left, top, right, bottom. */
private fun bounds(at: Map<Int, MindMap.Pt>, sizes: Map<Int, MindMap.Dim>): FloatArray {
    val b = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
    at.forEach { (id, p) ->
        val s = sizes.getValue(id)
        b[0] = minOf(b[0], p.x - s.w / 2); b[1] = minOf(b[1], p.y - s.h / 2)
        b[2] = maxOf(b[2], p.x + s.w / 2); b[3] = maxOf(b[3], p.y + s.h / 2)
    }
    return b
}

private const val NONE = 0
private const val ADD = 1
private const val RENAME = 2
private const val DROP = 3

@Composable
fun MindMapScreen(startId: Long, onBack: () -> Unit) {
    var id by rememberSaveable { mutableStateOf(startId) }
    val saved = watch { MindMap.all(App.settings.mindMaps).firstOrNull { it.id == id } }
    var title by rememberSaveable { mutableStateOf("") }

    GrowPage(saved?.title ?: "New map", onBack) { pad ->
        if (saved == null) {
            Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (id != 0L) { Text("This map is gone."); return@Column }
                MapShape(SAMPLE, Modifier.fillMaxWidth().height(180.dp))
                Text("What is the topic in the middle?", style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(title, { title = it.replace("\n", "").take(MindMap.MAX_TEXT) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Topic, for example The heart") })
                BigButton("Start map", enabled = title.isNotBlank()) {
                    val (json, newId) = MindMap.create(App.settings.mindMaps, title)
                    if (newId != 0L) { App.settings.mindMaps = json; id = newId }
                }
            }
            return@GrowPage
        }
        Editor(saved, Modifier.fillMaxSize().padding(pad), onBack)
    }
}

@Composable
private fun Editor(map: MindMap.Map, modifier: Modifier, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val unit = density.density
    var selected by rememberSaveable { mutableStateOf(0) }
    var zoom by rememberSaveable { mutableStateOf(1f) }
    var panX by rememberSaveable { mutableStateOf(0f) }
    var panY by rememberSaveable { mutableStateOf(0f) }
    var fitted by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf(NONE) }
    var typed by rememberSaveable { mutableStateOf("") }
    var undo by remember { mutableStateOf<MindMap.Map?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var view by remember { mutableStateOf(IntSize.Zero) }
    val sel = if (selected == 0 || map.node(selected) != null) selected else 0

    fun save(m: MindMap.Map) { App.settings.mindMaps = MindMap.put(App.settings.mindMaps, m) }
    fun change(m: MindMap.Map) { undo = null; save(m) }

    val measure = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center)
    val head = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center)
    val texts = listOf(map.title) + map.nodes.map { it.text }
    val words = remember(texts, map.nodes.map { it.id }, density, style) {
        (listOf(0) + map.nodes.map { it.id }).associateWith { measure.measure(map.text(it), if (it == 0) head else style, constraints = Constraints(maxWidth = (150 * unit).toInt())) }
    }
    val sizes = words.mapValues { (_, t) -> MindMap.Dim(maxOf(t.size.width + 24 * unit, 56 * unit), maxOf(t.size.height + 16 * unit, 40 * unit)) }
    val shown = if (drag == Offset.Zero) map else MindMap.move(map, sel, drag.x / unit, drag.y / unit)
    val at = MindMap.layout(shown, sizes, 34 * unit, 12 * unit, unit)
    val primary = MaterialTheme.colorScheme.primary
    val look = MapLook(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface, primary, onColor(primary),
        MaterialTheme.colorScheme.onSurface, branchColours())
    val paper = MaterialTheme.colorScheme.background

    fun fit() {
        if (view == IntSize.Zero) return
        val b = bounds(at, sizes)
        zoom = minOf((view.width - 24 * unit) / (b[2] - b[0]), (view.height - 24 * unit) / (b[3] - b[1])).coerceIn(0.2f, 1.2f)
        panX = -(b[0] + b[2]) / 2 * zoom
        panY = -(b[1] + b[3]) / 2 * zoom
    }
    LaunchedEffect(view) { if (!fitted && view != IntSize.Zero) { fit(); fitted = true } }
    // A new branch that is outside the picture makes the map smaller, so that you see it.
    var count by remember { mutableStateOf(map.nodes.size) }
    LaunchedEffect(map.nodes.size) {
        val more = map.nodes.size > count
        count = map.nodes.size
        if (!more || view == IntSize.Zero) return@LaunchedEffect
        val b = bounds(at, sizes)
        if (b[0] * zoom + panX < -view.width / 2f || b[2] * zoom + panX > view.width / 2f || b[1] * zoom + panY < -view.height / 2f || b[3] * zoom + panY > view.height / 2f) fit()
    }

    // The gesture code lives longer than one frame, so it reads the newest values here.
    val now = rememberUpdatedState(Triple(at, sizes, sel))
    val latest = rememberUpdatedState(map)

    Column(modifier) {
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            Canvas(
                Modifier.fillMaxSize().onSizeChanged { view = it }
                    .semantics { contentDescription = "Mind map. Selected: ${map.text(sel)}. " + MindMap.outline(map) }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            val (pos, dims, chosen) = now.value
                            val world = (down.position - Offset(size.width / 2f + panX, size.height / 2f + panY)) / zoom
                            val hit = pos.entries.firstOrNull { (k, p) ->
                                val s = dims.getValue(k)
                                kotlin.math.abs(world.x - p.x) <= s.w / 2 && kotlin.math.abs(world.y - p.y) <= s.h / 2
                            }?.key
                            var moved = Offset.Zero
                            var far = false
                            var many = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val down2 = e.changes.count { it.pressed }
                                if (down2 == 0) break
                                if (down2 > 1) {
                                    many = true; drag = Offset.Zero
                                    val c = e.calculateCentroid(useCurrent = false) - Offset(size.width / 2f, size.height / 2f)
                                    val z = (zoom * e.calculateZoom()).coerceIn(0.2f, 3f)
                                    val k = z / zoom
                                    val pan = e.calculatePan()
                                    panX = c.x - (c.x - panX) * k + pan.x
                                    panY = c.y - (c.y - panY) * k + pan.y
                                    zoom = z
                                } else {
                                    val step = e.calculatePan()
                                    moved += step
                                    if (!far && moved.getDistance() > viewConfiguration.touchSlop) { far = true; if (!many) { if (hit != null && hit != 0 && hit == chosen) drag = moved / zoom else { panX += moved.x; panY += moved.y } } }
                                    else if (far) {
                                        if (!many && hit != null && hit != 0 && hit == chosen) drag += step / zoom else { panX += step.x; panY += step.y }
                                    }
                                }
                                e.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                            if (drag != Offset.Zero) {
                                undo = null
                                save(MindMap.move(latest.value, chosen, drag.x / unit, drag.y / unit))
                                drag = Offset.Zero
                            } else if (!far && !many) selected = hit ?: 0
                        }
                    },
            ) {
                withTransform({ translate(size.width / 2 + panX, size.height / 2 + panY); scale(zoom, zoom, Offset.Zero) }) {
                    drawMap(shown, at, sizes, words, look, unit, sel)
                }
            }
            GhostButton("Fit", Modifier.align(Alignment.TopEnd).padding(8.dp).width(72.dp).background(paper, RoundedCornerShape(14.dp))) { fit() }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            undo?.let { old ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Deleted.", color = extra.muted, modifier = Modifier.weight(1f))
                    TextButton(onClick = { save(old); undo = null }) { Text("Undo") }
                }
            }
            var list by rememberSaveable { mutableStateOf(false) }
            com.lockedin.morning.ui.kit.Link(if (list) "Hide the parts" else "Read the map part by part") { list = !list }
            if (list) {
                val b = bounds(at, sizes)
                com.lockedin.morning.ui.ease.PartsList(at.entries.sortedBy { it.key }.map { (k, v) -> com.lockedin.morning.learn.ease.Parts.Part(map.text(k), (v.x - b[0]) / (b[2] - b[0]).coerceAtLeast(1f), (v.y - b[1]) / (b[3] - b[1]).coerceAtLeast(1f)) }, open = true)
            }
            Text(if (map.nodes.size >= MindMap.MAX_NODES) "This map is full (${MindMap.MAX_NODES} branches)." else "Selected: ${map.text(sel)}",
                style = MaterialTheme.typography.labelLarge, color = extra.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BigButton("Add", Modifier.weight(1f), enabled = map.nodes.size < MindMap.MAX_NODES, height = 52.dp) { typed = ""; dialog = ADD }
                GhostButton("Edit", Modifier.weight(1f)) { typed = map.text(sel); dialog = RENAME }
                if (map.node(sel)?.parent == 0) GhostButton("Colour", Modifier.weight(1f)) { change(MindMap.recolour(map, sel)) }
                GhostButton("Delete", Modifier.weight(1f), color = tone.Rose) {
                    val below = map.branch(sel).size - 1
                    if (sel == 0 || below > 0) dialog = DROP
                    else { undo = map; save(MindMap.delete(map, sel)); selected = 0 }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GhostButton("Make cards", Modifier.weight(1f)) {
                    val cards = MindMap.cards(map).map { Recall.QA(it.first, it.second) }
                    val row = StudySession(day = Time.today(), t = Time.now(), subject = "🧠 ${map.title}", kind = "photo", sec = 0, stops = 0, reached = false)
                    val text = MindMap.outline(map)
                    // The save also finishes when a lock closes this screen.
                    App.scope.launch {
                        val n = if (cards.isEmpty()) 0 else Recall.remake(row, text, cards)
                        val say = when {
                            cards.isEmpty() -> "Add a branch first."
                            n == 0 -> "You have these cards already."
                            n == 1 -> "1 card saved. It is in Review."
                            else -> "$n cards saved. They are in Review."
                        }
                        withContext(Dispatchers.Main) { toast(ctx, say, true) }
                    }
                }
                GhostButton("Share picture", Modifier.weight(1f)) {
                    scope.launch {
                        val picture = try {
                            withContext(Dispatchers.Default) {
                                val b = bounds(at, sizes)
                                val pad = 24 * unit
                                val w = b[2] - b[0] + pad * 2
                                val h = b[3] - b[1] + pad * 2
                                val s = minOf(2000f / maxOf(w, h), 1.5f)
                                val image = ImageBitmap((w * s).toInt().coerceIn(1, 2000), (h * s).toInt().coerceIn(1, 2000))
                                CanvasDrawScope().draw(density, LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
                                    drawRect(paper)
                                    withTransform({ scale(s, s, Offset.Zero); translate(pad - b[0], pad - b[1]) }) { drawMap(map, at, sizes, words, look, unit, -1) }
                                }
                                image.asAndroidBitmap()
                            }
                        } catch (_: OutOfMemoryError) { null }
                        if (picture == null) toast(ctx, "The phone has too little memory for the picture.")
                        else sharePng(ctx, picture, "mindmap", "Share mind map")
                    }
                }
            }
        }
    }

    if (dialog == ADD || dialog == RENAME) {
        fun done() {
            if (typed.isBlank()) return
            change(if (dialog == ADD) MindMap.add(map, sel, typed) else MindMap.rename(map, sel, typed))
            dialog = NONE
        }
        AlertDialog(
            onDismissRequest = { dialog = NONE },
            title = { Text(if (dialog == ADD) "New branch from ${map.text(sel)}" else "Change the words", maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                val focus = remember { FocusRequester() }
                // The end of the words, not the start.
                var field by remember { mutableStateOf(TextFieldValue(typed, TextRange(typed.length))) }
                OutlinedTextField(field, { v -> field = v.copy(text = v.text.replace("\n", "").take(MindMap.MAX_TEXT)); typed = field.text }, Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { done() })
                LaunchedEffect(Unit) { delay(100); try { focus.requestFocus() } catch (_: IllegalStateException) {} }
            },
            confirmButton = { TextButton(enabled = typed.isNotBlank(), onClick = ::done) { Text(if (dialog == ADD) "Add" else "Save") } },
            dismissButton = { TextButton(onClick = { dialog = NONE }) { Text("Cancel") } },
        )
    }
    if (dialog == DROP) {
        val below = map.branch(sel).size - 1
        AlertDialog(
            onDismissRequest = { dialog = NONE },
            title = { Text(if (sel == 0) "Delete this map?" else "Delete this branch?") },
            text = { Text(if (sel == 0) "The whole map goes away." else "$below more ${if (below == 1) "branch goes" else "branches go"} with it.") },
            confirmButton = {
                TextButton(onClick = {
                    dialog = NONE
                    if (sel == 0) { onBack(); App.settings.mindMaps = MindMap.remove(App.settings.mindMaps, map.id) }
                    else { undo = map; save(MindMap.delete(map, sel)); selected = 0 }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { dialog = NONE }) { Text("Keep") } },
        )
    }
}
