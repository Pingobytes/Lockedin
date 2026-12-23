package com.lockedin.morning.ui.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.core.Haptics
import com.lockedin.morning.core.Practice
import com.lockedin.morning.learn.Atlas
import com.lockedin.morning.ui.lock.OptionRow
import com.lockedin.morning.ui.lock.OptionState
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------- the map

/** The colours of the map. The sea is part of the picture, so it is blue in both themes. */
private class MapInk(val sea: Color, val land: Color, val far: Color, val line: Color, val word: Color)
@Composable
private fun mapInk() = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) MapInk(Color(0xFF0C2136), Color(0xFF3D5D78), Color(0xFF1C3650), Color(0xFF0C2136), Color(0xFFEDF2FA))
    else MapInk(Color(0xFFBFDCEE), Color(0xFFFFFFFF), Color(0xFFDDEAF2), Color(0xFF9DBDD2), Color(0xFF1B2A40))

/** The colours of a country in a question. They are bright in both themes: they lie on the white or blue map, not under words. */
private val Asked = Color(0xFFFFC22E); private val Hit = Color(0xFF35B87F); private val Miss = Color(0xFFE8575F)

private class Shape(val land: Atlas.Land, val path: Path)
private var shapes: List<Shape> = emptyList()
/** The world, or null while the phone still reads it. */
@Composable
private fun rememberWorld(): Atlas.World? = produceState(if (shapes.isEmpty()) null else Atlas.world()) {
    if (value == null) value = withContext(Dispatchers.Default) {
        val w = Atlas.world(); w.lands.forEach { it.x }
        shapes = w.lands.map { l -> Shape(l, pathOf(l.rings)) }; w
    }
}.value
private fun pathOf(rings: List<FloatArray>) = Path().apply {
    fillType = PathFillType.EvenOdd
    rings.forEach { r -> moveTo(r[0], r[1]); for (i in 2 until r.size step 2) lineTo(r[i], r[i + 1]); close() }
}

/** Where the map is: the middle in map units, and how much you zoomed in. */
private class View(val box: FloatArray) {
    var x by mutableFloatStateOf((box[0] + box[2]) / 2); var y by mutableFloatStateOf((box[1] + box[3]) / 2); var zoom by mutableFloatStateOf(1f)
    var w by mutableFloatStateOf(0f); var h by mutableFloatStateOf(0f)
    /** Pixels for one unit. */
    val k get() = minOf(w / (box[2] - box[0]), h / (box[3] - box[1])).coerceAtLeast(0.01f) * zoom
    fun put(nx: Float, ny: Float, z: Float) { zoom = z.coerceIn(1f, 24f); x = nx.coerceIn(box[0], box[2]); y = ny.coerceIn(box[1], box[3]) }
    /** A point of the map on the screen, and back. */
    fun at(l: Atlas.Land) = Offset((l.x - x) * k + w / 2, (l.y - y) * k + h / 2)
    fun mapX(px: Float) = (px - w / 2) / k + x
    fun mapY(py: Float) = (py - h / 2) / k + y
    fun by(centre: Offset, pan: Offset, z: Float) {
        val mx = mapX(centre.x); val my = mapY(centre.y); val nz = (zoom * z).coerceIn(1f, 24f); val nk = k / zoom * nz
        put(mx - (centre.x + pan.x - w / 2) / nk, my - (centre.y + pan.y - h / 2) / nk, nz)
    }
    /** Shows one country with some room around it. */
    suspend fun show(l: Atlas.Land, wide: Float = 5f) {
        val fit = (box[2] - box[0]) / maxOf(l.wide * wide, 16f); to(l.x, l.y, fit)
    }
    suspend fun to(nx: Float, ny: Float, z: Float) {
        val x0 = x; val y0 = y; val z0 = zoom; val end = z.coerceIn(1f, 24f)
        Animatable(0f).animateTo(1f, tween(650, easing = FastOutSlowInEasing)) { put(x0 + (nx - x0) * value, y0 + (ny - y0) * value, z0 + (end - z0) * value) }
    }
}

private fun DrawScope.drawMap(v: View, ink: MapInk, region: String, names: androidx.compose.ui.text.TextMeasurer?, colour: (Atlas.Land) -> Color?, ring: Atlas.Land?, gold: Color) {
    drawRect(ink.sea)
    v.w = size.width; v.h = size.height
    val k = v.k; val left = v.mapX(0f); val right = v.mapX(size.width); val top = v.mapY(0f); val low = v.mapY(size.height)
    fun near(l: Atlas.Land) = region == Atlas.ALL || l.region == region
    withTransform({ translate(size.width / 2, size.height / 2); scale(k, k, Offset.Zero); translate(-v.x, -v.y) }) {
        for (s in shapes) if (!s.land.dot && s.land.box.let { it[2] > left && it[0] < right && it[3] > top && it[1] < low } || s.land.rings.size > 1)
            { drawPath(s.path, colour(s.land) ?: if (near(s.land)) ink.land else ink.far); drawPath(s.path, ink.line, style = Stroke(0.8.dp.toPx() / k)) }
    }
    for (s in shapes) {
        val l = s.land; val p = v.at(l)
        if (l.dot && (near(l) || l === ring)) { val c = colour(l) ?: ink.land; drawCircle(ink.line, 4.6.dp.toPx(), p); drawCircle(c, 3.6.dp.toPx(), p) }
    }
    // The names of the big countries come first. A name that would lie on another one waits until you come nearer.
    val taken = ArrayList<Rect>()
    if (names != null) for (s in shapes.sortedByDescending { it.land.wide }) if (near(s.land)) {
        val l = s.land; val p = v.at(l); if (p.x < 0 || p.y < 0 || p.x > size.width || p.y > size.height) continue
        val room = if (l.dot) 90.dp.toPx() else (l.box[2] - l.box[0]) * k
        if (l.dot && v.zoom < 5f || room < 34.dp.toPx()) continue
        val t = names.measure(l.name, androidx.compose.ui.text.TextStyle(color = ink.word, fontSize = 11.sp))
        if (t.size.width > room * 1.05f) continue
        val at = Rect(Offset(p.x - t.size.width / 2f, if (l.dot) p.y + 6.dp.toPx() else p.y - t.size.height / 2f), Size(t.size.width.toFloat(), t.size.height.toFloat()))
        if (taken.any { it.overlaps(at) }) continue
        taken += at; drawText(t, topLeft = at.topLeft)
    }
    // A small country gets a ring, or you would not see its colour.
    if (ring != null && (ring.dot || ring.wide * k < 26.dp.toPx())) drawCircle(gold, 17.dp.toPx(), v.at(ring), style = Stroke(2.5.dp.toPx()))
}

/** A small map that does not move. */
@Composable
private fun StillMap(region: Atlas.Region, modifier: Modifier, colour: (Atlas.Land) -> Color?) {
    val ink = mapInk(); val v = remember(region) { View(region.box) }; val ready = rememberWorld() != null; val gold = tone.Gold
    Canvas(modifier.clipToBounds()) { if (ready) drawMap(v, ink, region.id, null, colour, null, gold) else drawRect(ink.sea) }
}

/** The big map: move it, pinch it, tap a country. */
@Composable
private fun BigMap(w: Atlas.World, v: View, region: String, modifier: Modifier, names: Boolean = false, ring: Atlas.Land? = null, first: Atlas.Land? = null, marks: List<Atlas.Land> = emptyList(), colour: (Atlas.Land) -> Color?, onTap: (Atlas.Land?) -> Unit) {
    val ink = mapInk(); val m = rememberTextMeasurer(220); val gold = tone.Gold; val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onTap); val want by rememberUpdatedState(first)
    Box(modifier.clipToBounds().onSizeChanged { v.w = it.width.toFloat(); v.h = it.height.toFloat() }) {
        Canvas(Modifier.fillMaxSize()
            .pointerInput(v) { detectTransformGestures { c, pan, z, _ -> v.by(c, pan, z) } }
            .pointerInput(v) { detectTapGestures { p -> tap(w.at(v.mapX(p.x), v.mapY(p.y), 26.dp.toPx() / v.k, want)) } }) { drawMap(v, ink, region, if (names) m else null, colour, ring, gold) }
        // One place for each country, with its name. A screen reader uses them: the map itself has no words. They take no touches.
        marks.forEach { l -> Spacer(Modifier.offset { v.at(l).let { IntOffset((it.x - 9.dp.toPx()).toInt(), (it.y - 9.dp.toPx()).toInt()) } }.size(18.dp).semantics { contentDescription = l.name }) }
        Column(Modifier.align(Alignment.BottomEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZoomButton(Icons.Rounded.Add, "Zoom in") { scope.launch { v.to(v.x, v.y, v.zoom * 1.8f) } }
            ZoomButton(Icons.Rounded.Remove, "Zoom out") { scope.launch { v.to(v.x, v.y, v.zoom / 1.8f) } }
        }
    }
}

@Composable
private fun ZoomButton(icon: ImageVector, name: String, onClick: () -> Unit) =
    Box(Modifier.size(44.dp).shadow(3.dp, CircleShape).background(extra.card).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, name, Modifier.size(22.dp)) }

/** The more ways you know a country, the greener it is. */
@Composable
private fun knownInk(known: Map<String, Int>): (Atlas.Land) -> Color? {
    val from = mapInk().land; val to = tone.Mint
    return { l -> (known[l.code] ?: 0).countOneBits().let { if (it == 0) null else lerp(from, to, 0.4f + 0.15f * it) } }
}

// ---------------------------------------------------------------------- the pages

@Composable
fun AtlasScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = GrowPage("Map practice", onBack) { pad ->
    val known = watch { Atlas.known() }; val w = rememberWorld(); val green = knownInk(known)
    fun say(r: Atlas.Region) = if (w == null) "" else "${Atlas.count(w, r.id, known)} of ${w.of(r.id).size} known"
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item(key = "world") {
            val r = Atlas.REGIONS[0]
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(mapInk().sea).clickable(role = Role.Button) { onOpen("atlas/${r.id}") }) {
                StillMap(r, Modifier.fillMaxWidth().aspectRatio((r.box[2] - r.box[0]) / (r.box[3] - r.box[1])), green)
                Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 16.dp), verticalAlignment = Alignment.Bottom) {
                    Text(r.name, Modifier.weight(1f), mapInk().word, MaterialTheme.typography.headlineMedium)
                    Text(say(r), color = mapInk().word, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item(key = "say") { Text("Choose a part of the world. The countries that you know turn green.", Modifier.padding(vertical = 2.dp), extra.muted, MaterialTheme.typography.bodyMedium) }
        Atlas.REGIONS.drop(1).chunked(2).forEach { row ->
            item(key = row[0].id) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { r ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(extra.card).clickable(role = Role.Button) { onOpen("atlas/${r.id}") }) {
                            StillMap(r, Modifier.fillMaxWidth().aspectRatio(1.15f), green)
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(r.name, style = MaterialTheme.typography.titleSmall)
                                Text(say(r), color = extra.muted, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(5.dp))
                                Bar(if (w == null) 0f else Atlas.count(w, r.id, known) / w.of(r.id).size.toFloat(), color = tone.Mint, height = 5.dp)
                            }
                        }
                    }
                }
            }
        }
        item(key = "from") { Text("The borders are from Natural Earth. Some borders in the world are in dispute.", Modifier.padding(top = 6.dp), extra.muted, MaterialTheme.typography.bodySmall) }
    }
}

/** One part of the world: look around, then choose a way to practise. */
@Composable
fun RegionScreen(id: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val r = Atlas.region(id)
    GrowPage(r.name, onBack) { pad ->
        val known = watch { Atlas.known() }; val w = rememberWorld() ?: return@GrowPage
        val v = remember(id) { View(r.box) }; var on by remember(id) { mutableStateOf<Atlas.Land?>(null) }
        val green = knownInk(known)
        Column(Modifier.fillMaxSize().padding(pad)) {
            BigMap(w, v, r.id, Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)), names = true, ring = on, marks = w.of(r.id), colour = { if (it === on) Asked else green(it) }) { on = it }
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 14.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val l = on
                Column(Modifier.fillMaxWidth().semantics(true) { liveRegion = LiveRegionMode.Polite }) {
                    Text(l?.name ?: "Look around", style = MaterialTheme.typography.titleLarge)
                    val next = remember(l) { l?.let { c -> w.next(c).map { it.name } }.orEmpty() }
                    Text(when { l == null -> "Tap a country to see its name. Pinch the map to come nearer."; l.note.isNotEmpty() -> "${l.note}."
                        else -> listOfNotNull(l.capital.ifEmpty { null }?.let { "Capital: $it." }, if (next.isEmpty()) null else "Next to " + (if (next.size > 5) next.take(5).joinToString() + " and ${next.size - 5} more" else list(next)) + ".").joinToString(" ").ifEmpty { "No capital in this list." } },
                        color = extra.muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.heightIn(min = 44.dp))
                }
                Atlas.Way.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { way ->
                            val pool = remember(way) { Atlas.pool(w, r.id, way) }; val n = pool.count { (known[it.code] ?: 0) and way.bit != 0 }
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(extra.card).clickable(role = Role.Button) { onOpen("atlas/${r.id}/${way.id}") }.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(way.title, style = MaterialTheme.typography.titleMedium)
                                Text("$n of ${pool.size}", color = extra.muted, style = MaterialTheme.typography.bodySmall)
                                Bar(n / pool.size.coerceAtLeast(1).toFloat(), color = tone.Mint, height = 5.dp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
private fun list(l: List<String>) = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString() + " and " + l.last()

/** Ten questions on the map. */
@Composable
fun RoundScreen(id: String, wayId: String, onBack: () -> Unit) {
    val r = Atlas.region(id); val way = Atlas.way(wayId)
    // The map shows which part of the world it is, so a long title can do without it.
    GrowPage("${r.name}: ${way.title.lowercase()}".takeIf { it.length < 23 } ?: way.title, onBack) { pad ->
        val w = rememberWorld() ?: return@GrowPage
        val ctx = LocalContext.current; val v = remember { View(r.box) }
        fun dice() = if (Practice.on) Random(4) else Random
        var asks by remember { mutableStateOf(Atlas.round(w, r.id, way, r = dice())) }
        var at by remember { mutableIntStateOf(0) }
        // What you tapped on this question. The last one can be the right one.
        var picks by remember { mutableStateOf(emptyList<Atlas.Land>()) }
        var marks by remember { mutableStateOf(emptyMap<Atlas.Land, Boolean>()) }
        var prize by remember { mutableStateOf(false) }
        fun again(only: List<String>) { asks = Atlas.round(w, r.id, way, only = only, r = dice()); at = 0; picks = emptyList(); marks = emptyMap(); prize = false }
        val mint = tone.Mint; val rose = tone.Rose
        val ask = asks.getOrNull(at)
        val over = ask != null && (ask.land in picks || picks.size >= if (way.taps) 2 else 1)
        val good = ask != null && picks.firstOrNull() === ask.land
        fun pick(l: Atlas.Land) {
            if (ask == null || over || l in picks) return
            picks = picks + l
            if (picks.size == 1) { marks = marks + (ask.land to (l === ask.land)); Atlas.answer(ask.land, way, l === ask.land) }
            if (l === ask.land) Haptics.tick(ctx)
        }
        fun next() { picks = emptyList(); at++; if (at == asks.size) prize = Atlas.finish(marks.values.count { it }, asks.size) }
        LaunchedEffect(at, asks) {
            if (ask == null) v.to((r.box[0] + r.box[2]) / 2, (r.box[1] + r.box[3]) / 2, 1f) else if (way == Atlas.Way.Name) v.show(ask.land)
        }
        LaunchedEffect(over) { if (over && ask != null) { if (good) { delay(1100); next() } else if (way.taps) v.show(ask.land) } }
        Column(Modifier.fillMaxSize().padding(pad)) {
            RoundMarks(asks.map { marks[it.land] }, at, Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp))
            if (ask != null) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
                    val wrong = picks.lastOrNull { it !== ask.land }
                    Text(when (way) { Atlas.Way.Find -> ask.land.name; Atlas.Way.Capital -> ask.land.capital; Atlas.Way.Name -> "Which country is yellow?"; Atlas.Way.Shape -> "Which country is this?" }, style = MaterialTheme.typography.headlineMedium)
                    Text(when {
                        over && good -> if (way == Atlas.Way.Capital || ask.land.capital.isEmpty()) "Right. ${ask.land.name}." else "Right. Its capital is ${ask.land.capital}."
                        over && ask.land in picks -> "Found it. ${ask.land.name}."
                        over -> if (way.taps) "${ask.land.name} is here." else "It is ${ask.land.name}."
                        wrong != null -> "That is ${wrong.name}. Try one more time."
                        way == Atlas.Way.Find -> "Tap this country on the map"; way == Atlas.Way.Capital -> "Tap the country with this capital"; else -> "Choose the name"
                    }, color = if (over) (if (good) mint else rose) else if (wrong != null) rose else extra.muted, style = MaterialTheme.typography.bodyMedium)
                }
                if (way == Atlas.Way.Shape) Outline(ask.land, if (!over) Asked else if (good) Hit else Miss, Modifier.fillMaxWidth().weight(1f))
                else BigMap(w, v, r.id, Modifier.fillMaxWidth().weight(1f), ring = if (over || !way.taps) ask.land else null, first = ask.land, marks = if (way.taps) w.of(r.id) else emptyList(), colour = { l ->
                    when { l === ask.land && (over || !way.taps) -> if (over && good) Hit else Asked; l in picks -> Miss; else -> null } }) { if (way.taps && it != null && it.asked) pick(it) }
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 14.dp).navigationBarsPadding()) {
                    ask.options.forEach { o -> OptionRow(o.name, when { !over -> OptionState.Idle; o === ask.land -> OptionState.Right; o in picks -> OptionState.Wrong; else -> OptionState.Faded }) { pick(o) } }
                    if (over && !good) BigButton(if (at == asks.lastIndex) "See your result" else "Next") { next() }
                    Spacer(Modifier.height(12.dp))
                }
            } else {
                val right = marks.values.count { it }; val missed = marks.filterValues { !it }.keys.toList()
                BigMap(w, v, r.id, Modifier.fillMaxWidth().weight(1f), names = true, colour = { l -> marks[l]?.let { if (it) Hit else Miss } }) {}
                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("$right of ${asks.size} right", style = MaterialTheme.typography.headlineLarge)
                    Text(if (prize) "You get ${Atlas.XP} points for this round." else if (missed.isEmpty()) "No mistakes." else "Get 7 of 10 right for ${Atlas.XP} points. The round starts with the ones you do not know.", color = extra.muted, style = MaterialTheme.typography.bodyMedium)
                    if (missed.isNotEmpty()) {
                        SectionTitle("Look at these again")
                        missed.forEach { l -> Row { Text(l.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text(l.capital, color = extra.muted, style = MaterialTheme.typography.bodyMedium) } }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (missed.isNotEmpty()) BigButton("Practise the ${if (missed.size == 1) "one" else "${missed.size}"} you missed") { again(missed.map { it.code }) }
                    if (missed.isEmpty()) BigButton("10 more") { again(emptyList()) } else GhostButton("10 more") { again(emptyList()) }
                    Spacer(Modifier.navigationBarsPadding().height(16.dp))
                }
            }
        }
    }
}

/** One mark for each question of a round: green = right, red = wrong, gold = now. */
@Composable
internal fun RoundMarks(results: List<Boolean?>, at: Int, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth().semantics(true) { contentDescription = "Question ${minOf(at + 1, results.size)} of ${results.size}" }, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        results.forEachIndexed { i, r -> Spacer(Modifier.weight(1f).height(5.dp).background(when { r == true -> tone.Mint; r == false -> tone.Rose; i == at -> tone.Gold; else -> extra.stroke }, CircleShape)) }
    }

/** Only the outline of a country, big. */
@Composable
private fun Outline(l: Atlas.Land, colour: Color, modifier: Modifier) {
    val ink = mapInk(); val path = remember(l) { pathOf(l.near) }; val b = remember(l) { Atlas.frame(l.near) }
    Canvas(modifier.background(ink.sea)) {
        val k = minOf(size.width * 0.8f / (b[2] - b[0]), size.height * 0.84f / (b[3] - b[1]))
        withTransform({ translate(size.width / 2, size.height / 2); scale(k, k, Offset.Zero); translate(-(b[0] + b[2]) / 2, -(b[1] + b[3]) / 2) }) {
            drawPath(path, Brush.verticalGradient(listOf(colour, lerp(colour, ink.sea, 0.35f)), b[1], b[3]))
            drawPath(path, ink.word.copy(alpha = 0.55f), style = Stroke(1.4.dp.toPx() / k))
        }
    }
}
