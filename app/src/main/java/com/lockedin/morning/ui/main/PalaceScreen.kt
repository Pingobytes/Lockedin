package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Palace
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

// ---------------------------------------------------------------- drawings

private data class Paint(val ink: Color, val main: Color, val soft: Color, val light: Color)

/** One place of the house, drawn in a square of 100 units at [at] with side [side]. */
private fun DrawScope.drawPlace(place: Palace.Place, at: Offset, side: Float, c: Paint) {
    val u = side / 100f
    fun o(x: Float, y: Float) = Offset(at.x + x * u, at.y + y * u)
    val pen = Stroke(3.5f * u, cap = StrokeCap.Round)
    fun box(x: Float, y: Float, w: Float, h: Float, fill: Color = c.soft, r: Float = 4f) {
        drawRoundRect(fill, o(x, y), Size(w * u, h * u), CornerRadius(r * u))
        drawRoundRect(c.ink, o(x, y), Size(w * u, h * u), CornerRadius(r * u), style = pen)
    }
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color = c.ink) = drawLine(color, o(x1, y1), o(x2, y2), 3.5f * u, StrokeCap.Round)
    fun dot(x: Float, y: Float, r: Float, color: Color = c.ink) = drawCircle(color, r * u, o(x, y))
    fun shape(fill: Color, vararg p: Pair<Float, Float>) {
        val path = Path()
        p.forEachIndexed { i, (x, y) -> o(x, y).let { if (i == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
        path.close()
        drawPath(path, fill)
        drawPath(path, c.ink, style = pen)
    }
    when (place) {
        Palace.Place.Door -> { box(26f, 8f, 48f, 84f, c.main); box(34f, 17f, 32f, 24f, c.light); box(34f, 50f, 32f, 32f, c.main); dot(64f, 52f, 4f); line(12f, 92f, 88f, 92f) }
        Palace.Place.Hook -> { box(14f, 14f, 72f, 12f); line(34f, 26f, 34f, 34f); line(66f, 26f, 66f, 34f)
            shape(c.main, 34f to 34f, 46f to 42f, 56f to 40f, 48f to 86f, 16f to 86f, 22f to 44f); line(34f, 44f, 33f, 82f); dot(66f, 40f, 7f, c.light); line(66f, 47f, 66f, 62f) }
        Palace.Place.Sofa -> { box(18f, 30f, 64f, 34f, c.main, 10f); box(8f, 46f, 16f, 32f, c.main, 8f); box(76f, 46f, 16f, 32f, c.main, 8f); box(24f, 56f, 52f, 22f, c.soft); line(50f, 56f, 50f, 78f); line(16f, 78f, 16f, 88f); line(84f, 78f, 84f, 88f) }
        Palace.Place.Tv -> { line(50f, 26f, 34f, 8f); line(50f, 26f, 68f, 10f); box(10f, 26f, 80f, 52f, c.soft, 8f); box(18f, 33f, 52f, 38f, c.main); dot(80f, 42f, 4f); dot(80f, 58f, 4f); line(28f, 78f, 22f, 92f); line(72f, 78f, 78f, 92f); line(26f, 58f, 40f, 44f, c.light) }
        Palace.Place.Window -> { box(18f, 12f, 64f, 68f, c.light); line(50f, 12f, 50f, 80f); line(18f, 46f, 82f, 46f); box(10f, 80f, 80f, 8f)
            shape(c.main, 6f to 8f, 30f to 8f, 24f to 46f, 8f to 76f); shape(c.main, 94f to 8f, 70f to 8f, 76f to 46f, 92f to 76f) }
        Palace.Place.Table -> { box(8f, 44f, 84f, 10f, c.main); line(18f, 54f, 14f, 90f); line(82f, 54f, 86f, 90f); box(38f, 22f, 16f, 22f, c.soft); line(54f, 28f, 62f, 34f); line(46f, 16f, 46f, 8f, c.main); dot(72f, 38f, 6f, c.main) }
        Palace.Place.Fridge -> { box(26f, 6f, 48f, 88f, c.soft, 8f); line(26f, 36f, 74f, 36f); line(35f, 16f, 35f, 28f); line(35f, 44f, 35f, 62f); box(52f, 48f, 12f, 12f, c.main, 2f); dot(60f, 20f, 5f, c.main) }
        Palace.Place.Stove -> { box(18f, 44f, 64f, 48f); box(28f, 58f, 44f, 26f, c.light); line(32f, 52f, 34f, 52f); line(49f, 52f, 51f, 52f); line(66f, 52f, 68f, 52f); box(32f, 26f, 36f, 18f, c.main); line(68f, 30f, 80f, 26f); line(42f, 18f, 42f, 8f, c.main); line(56f, 20f, 56f, 10f, c.main) }
        Palace.Place.Stairs -> { shape(c.main, 8f to 92f, 8f to 74f, 28f to 74f, 28f to 56f, 48f to 56f, 48f to 38f, 68f to 38f, 68f to 20f, 92f to 20f, 92f to 92f); line(12f, 52f, 72f, 4f); line(18f, 48f, 18f, 72f); line(68f, 8f, 68f, 20f) }
        Palace.Place.Bath -> { line(78f, 50f, 78f, 18f); line(78f, 18f, 64f, 18f); line(64f, 18f, 64f, 26f); dot(30f, 40f, 9f, c.light); dot(44f, 34f, 7f, c.light); dot(54f, 43f, 8f, c.light)
            shape(c.soft, 10f to 50f, 90f to 50f, 80f to 80f, 20f to 80f); box(6f, 46f, 88f, 8f, c.main); line(24f, 80f, 20f, 90f); line(76f, 80f, 80f, 90f) }
        Palace.Place.Bed -> { box(8f, 24f, 12f, 64f, c.main); box(20f, 52f, 72f, 22f); box(24f, 42f, 22f, 12f, c.light, 6f); box(46f, 48f, 46f, 20f, c.main, 6f); line(90f, 74f, 90f, 88f); line(58f, 24f, 68f, 24f); line(68f, 24f, 58f, 34f); line(58f, 34f, 68f, 34f) }
        Palace.Place.Desk -> { box(8f, 52f, 84f, 8f, c.main); line(16f, 60f, 16f, 92f); box(60f, 60f, 26f, 30f); line(68f, 70f, 78f, 70f); box(20f, 42f, 28f, 10f, c.light, 2f); line(72f, 52f, 72f, 26f); line(72f, 26f, 58f, 18f); shape(c.main, 46f to 30f, 66f to 12f, 66f to 30f) }
    }
}

@Composable
private fun paint(accent: Color = tone.Sky) = Paint(MaterialTheme.colorScheme.onSurface, accent, accent.copy(alpha = 0.3f), tone.Gold.copy(alpha = 0.55f))

@Composable
private fun PlaceArt(place: Palace.Place, modifier: Modifier, accent: Color = tone.Sky) {
    val p = paint(accent)
    Canvas(modifier.semantics { contentDescription = place.label }) {
        val side = minOf(size.width, size.height)
        drawPlace(place, Offset((size.width - side) / 2, (size.height - side) / 2), side, p)
    }
}

/** The walk as a winding path, three places in each row. [filled] places have an item. [here] is marked. */
@Composable
private fun RouteMap(filled: Int, here: Int = -1, modifier: Modifier = Modifier) {
    val on = paint()
    val off = paint(extra.muted)
    val path = tone.Gold
    val ring = tone.Mint
    val card = extra.card
    val count = filled.coerceIn(1, Palace.MAX_ITEMS)
    val rows = (count + 2) / 3
    Canvas(modifier.fillMaxWidth().aspectRatio(3f / rows).semantics { contentDescription = "Route through $count places" }) {
        val cell = size.width / 3
        // Snake order: left to right, then right to left.
        fun center(i: Int): Offset {
            val r = i / 3
            val col = if (r % 2 == 0) i % 3 else 2 - i % 3
            return Offset(cell * col + cell / 2, cell * r + cell / 2)
        }
        val dash = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 9.dp.toPx()))
        for (i in 1 until count) drawLine(path, center(i - 1), center(i), 4.dp.toPx(), StrokeCap.Round, dash)
        for (i in 0 until count) {
            val c = center(i)
            drawCircle(card, cell * 0.4f, c)
            if (i == here) drawCircle(ring, cell * 0.4f, c, style = Stroke(5.dp.toPx()))
            drawPlace(Palace.Place.values()[i], Offset(c.x - cell * 0.27f, c.y - cell * 0.27f), cell * 0.54f, if (here < 0 || i <= here) on else off)
        }
    }
}

// ---------------------------------------------------------------- the list of palaces

@Composable
fun PalacesScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Memory palace", onBack) { pad ->
    val houses = watch { Palace.all() }
    Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (houses.isEmpty()) {
                RouteMap(6)
                Text("Remember a list by walking through a house", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("Put one item at each place and picture something silly there. Later, walk the house in your head and find each item again.",
                    color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            } else houses.asReversed().forEach { h ->
                AppCard(Modifier.fillMaxWidth(), onClick = { onOpen("palace/${h.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlaceArt(Palace.Place.Door, Modifier.size(52.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(h.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${h.items.size} ${if (h.items.size == 1) "item" else "items"}" + if (h.best >= 0) ". Best: ${h.best}/${h.items.size}" else ". Not walked yet",
                                style = MaterialTheme.typography.bodySmall, color = extra.muted)
                        }
                        More()
                    }
                }
            }
        }
        if (houses.size < Palace.MAX_PALACES) BigButton("New palace", Modifier.padding(vertical = 14.dp)) { onOpen("palace/0") }
    }
}

// ---------------------------------------------------------------- one palace

private const val VIEW = 0
private const val EDIT = 1
private const val WALK = 2
private const val END = 3

/** The item words, then the picture notes. */
private val draftSaver = listSaver<List<Palace.Item>, String>(
    save = { list -> list.flatMap { listOf(it.text, it.note) } },
    restore = { flat -> flat.chunked(2).map { Palace.Item(it[0], it[1]) } },
)

@Composable
fun PalaceScreen(startId: Long, onBack: () -> Unit) {
    var id by rememberSaveable { mutableStateOf(startId) }
    val house = watch { Palace.byId(id) }
    var mode by rememberSaveable { mutableStateOf(if (startId == 0L) EDIT else VIEW) }
    var name by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable(stateSaver = draftSaver) { mutableStateOf(List(3) { Palace.Item("") }) }
    var backwards by rememberSaveable { mutableStateOf(false) }
    var at by rememberSaveable { mutableStateOf(0) }
    var shown by rememberSaveable { mutableStateOf(false) }
    var right by rememberSaveable { mutableStateOf(0) }
    var missed by rememberSaveable { mutableStateOf(intArrayOf()) }
    var ask by remember { mutableStateOf(false) }

    fun leave() { if (mode == VIEW || house == null) onBack() else mode = VIEW }
    BackHandler(enabled = mode != VIEW && house != null) { mode = VIEW }

    fun walk(back: Boolean) { backwards = back; at = 0; right = 0; missed = intArrayOf(); shown = false; mode = WALK }
    fun edit(h: Palace.House) { name = h.name; draft = h.items; mode = EDIT }

    GrowPage(if (mode == EDIT) (if (id == 0L) "New palace" else "Change palace") else house?.name ?: "Memory palace", ::leave) { pad ->
        val page = Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 20.dp)
        if (mode != EDIT && house == null) {
            Text("This palace is gone.", page)
            return@GrowPage
        }
        when (mode) {
            EDIT -> Column(page) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it.take(Palace.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name of the list") })
                    Text("Put one item at each place. Then picture it there, as silly as you can.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    draft.forEachIndexed { i, item ->
                        val place = Palace.Place.values()[i]
                        fun change(x: Palace.Item) { draft = draft.toMutableList().also { it[i] = x } }
                        AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PlaceArt(place, Modifier.size(56.dp))
                                Spacer(Modifier.width(12.dp))
                                OutlinedTextField(item.text, { change(item.copy(text = it.take(Palace.MAX_ITEM))) }, Modifier.weight(1f), singleLine = true,
                                    label = { Text("${i + 1}. ${place.label}") })
                            }
                            if (item.text.isNotBlank()) {
                                Text(place.prompt(item.text), style = MaterialTheme.typography.bodySmall, color = tone.Gold, modifier = Modifier.padding(top = 8.dp))
                                OutlinedTextField(item.note, { change(item.copy(note = it.take(Palace.MAX_NOTE))) }, Modifier.fillMaxWidth().padding(top = 4.dp),
                                    label = { Text("Your picture (optional)") })
                            }
                        }
                    }
                    if (draft.size < Palace.MAX_ITEMS) GhostButton("Add a place") { draft = draft + Palace.Item("") }
                    if (house != null) TextButton(onClick = { ask = true }) { Text("Delete this palace", color = tone.Rose) }
                    Spacer(Modifier.height(4.dp))
                }
                // Empty places are left out, so the items move up to the first places.
                BigButton("Save", Modifier.padding(vertical = 12.dp), enabled = Palace.clean(draft).isNotEmpty()) {
                    val saved = Palace.save(id, name, draft)
                    if (saved != 0L) { id = saved; mode = VIEW }
                }
            }
            VIEW -> Column(page) {
                val h = house!!
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    RouteMap(h.items.size)
                    SectionTitle("The walk", action = "Change", onAction = { edit(h) })
                    h.items.forEachIndexed { i, item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            PlaceArt(Palace.Place.values()[i], Modifier.size(44.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.text, style = MaterialTheme.typography.titleMedium)
                                Text(Palace.Place.values()[i].label + if (item.note.isNotEmpty()) ". ${item.note}" else "", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                            }
                        }
                    }
                    val bests = listOfNotNull(if (h.best >= 0) "Forwards ${h.best}/${h.items.size}" else null, if (h.bestBack >= 0) "Backwards ${h.bestBack}/${h.items.size}" else null)
                    if (bests.isNotEmpty()) Text("Best: ${bests.joinToString(", ")}", color = tone.Gold, modifier = Modifier.padding(vertical = 8.dp))
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("Forwards", !backwards, Modifier.weight(1f)) { backwards = false }
                    SelectChip("Backwards", backwards, Modifier.weight(1f)) { backwards = true }
                }
                BigButton("Walk the route", Modifier.padding(vertical = 12.dp)) { walk(backwards) }
            }
            WALK -> Column(page, horizontalAlignment = Alignment.CenterHorizontally) {
                val h = house!!
                val order = Palace.order(h.items.size, backwards)
                val stop = order.getOrNull(at) ?: order.last()
                val place = Palace.Place.values()[stop]
                val item = h.items[stop]
                fun answer(got: Boolean) {
                    if (got) right++ else missed += stop
                    shown = false
                    if (at + 1 >= order.size) { Palace.record(h.id, backwards, right); mode = END } else at++
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Stop ${at + 1} of ${order.size}" + if (backwards) ", backwards" else "", style = MaterialTheme.typography.labelLarge, color = extra.muted)
                    Steps(order.size, at)
                    PlaceArt(place, Modifier.fillMaxWidth().height(220.dp).padding(8.dp))
                    Text(place.label, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(14.dp))
                    if (shown) {
                        Text(item.text, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
                        if (item.note.isNotEmpty()) Text(item.note, color = extra.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                    } else Text("What did you put here?", color = extra.muted)
                }
                Box(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                    if (!shown) BigButton("Show it") { shown = true }
                    else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton("Missed", Modifier.weight(1f), color = tone.Rose) { answer(false) }
                        BigButton("Got it", Modifier.weight(1f), color = tone.Mint) { answer(true) }
                    }
                }
            }
            else -> Column(page, horizontalAlignment = Alignment.CenterHorizontally) {
                val h = house!!
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$right/${h.items.size}", style = MaterialTheme.typography.displayMedium, color = tone.Mint)
                    Text(if (missed.isEmpty()) "You found every item" else "Walk it again to find the rest", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Text("Best ${if (backwards) "backwards" else "forwards"}: ${if (backwards) h.bestBack else h.best}/${h.items.size}", color = tone.Gold, modifier = Modifier.padding(vertical = 6.dp))
                    missed.forEach { i ->
                        val item = h.items.getOrNull(i) ?: return@forEach
                        AppCard(Modifier.fillMaxWidth().padding(top = 10.dp), padding = PaddingValues(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PlaceArt(Palace.Place.values()[i], Modifier.size(52.dp), tone.Rose)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.text, style = MaterialTheme.typography.titleMedium)
                                    Text(item.note.ifEmpty { Palace.Place.values()[i].prompt(item.text) }, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                                }
                            }
                        }
                    }
                }
                Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("Walk again") { walk(backwards) }
                    GhostButton("Done") { mode = VIEW }
                }
            }
        }
    }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("Delete this palace?") },
        text = { Text("Its items and best scores go away.") },
        confirmButton = { TextButton(onClick = { ask = false; Palace.remove(id); onBack() }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Keep") } },
    )
}

/** One dot for each stop. */
@Composable
private fun Steps(size: Int, at: Int) {
    val done = tone.Mint
    val off = extra.stroke
    Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(14.dp)) {
        val gap = minOf(this.size.width / size, 26.dp.toPx())
        val x = (this.size.width - gap * (size - 1)) / 2
        val y = this.size.height / 2
        if (size > 1) drawLine(off, Offset(x, y), Offset(x + gap * (size - 1), y), 2.dp.toPx())
        for (i in 0 until size) drawCircle(if (i <= at) done else off, (if (i == at) 6.dp else 4.dp).toPx(), Offset(x + gap * i, y))
    }
}
