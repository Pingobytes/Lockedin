package com.lockedin.morning.ui.make

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.PictureFiles
import com.lockedin.morning.core.PlaceWatch
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.NightSky
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.learn.make.Geo
import com.lockedin.morning.learn.puzzle.Pt
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DLink
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.puzzle.Verdict
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.BigButton
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val land = Color(0xffe9efdc)
private val dark = Color(0xff22372b)
private val sunC = Color(0xffe58a00)
private val water = Color(0xff2374b8)
private val brick = Color(0xffb5533c)

internal val GEO_TABS = listOf("Places", "Photo series", "Ruler", "Sun path", "Garden light", "Drainage", "Find the oak", "Tour")

private fun day(n: Long) = LocalDate.ofEpochDay(n).toString()

@Composable
internal fun GeoDesk(tab: String) {
    val s = hold(Geo.shelf)
    when (tab) {
        "Places" -> Places(s)
        "Photo series" -> Series(s)
        "Ruler" -> Ruler()
        "Sun path" -> SunPath(s)
        "Garden light" -> Garden(s)
        "Drainage" -> Drainage()
        "Find the oak" -> Oak()
        else -> Tours(s)
    }
}

@Composable
private fun Places(s: Held<Geo.Book>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var what by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var told by remember { mutableStateOf("") }
    var exact by rememberSaveable { mutableStateOf(true) }
    fun add() { scope.launch { told = "Looking for your position…"; val l = PlaceWatch.here(ctx); if (l == null) told = "The phone found no position. Turn on the location and try again outside." else { s.edit { copy(seen = seen + Geo.Seen(Time.now(), what.trim(), l.latitude, l.longitude, Time.todayDate().toEpochDay(), note.trim())) }; told = "Saved on this phone."; what = ""; note = "" } } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { if (it.values.any { ok -> ok }) add() else told = "Allow the location to save a place." }
    DField("What did you see?", what, 80) { what = it }
    DField("Note", note, 300) { note = it }
    BigButton("Save it here", enabled = what.isNotBlank()) { if (PlaceWatch.canSee(ctx)) add() else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
    if (told.isNotEmpty()) DText(told)
    if (s.v.seen.isEmpty()) return
    Tick("Show the map as other people get it", !exact) { exact = !it }
    val all = if (exact) s.v.seen else s.v.seen.map(Geo::blur)
    val m = rememberTextMeasurer()
    val la = all.map { it.lat }
    val lo = all.map { it.lon }
    val mid = (la.max() + la.min()) / 2
    val spanY = maxOf(la.max() - la.min(), .002) * 1.4
    val spanX = maxOf((lo.max() - lo.min()) * cos(mid * PI / 180), .002) * 1.4
    val span = maxOf(spanX, spanY)
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(land).semantics { contentDescription = "Map with ${all.size} places" }) {
        for (i in 1..4) { drawLine(dark.copy(alpha = .1f), Offset(size.width * i / 5, 0f), Offset(size.width * i / 5, size.height), 2f); drawLine(dark.copy(alpha = .1f), Offset(0f, size.height * i / 5), Offset(size.width, size.height * i / 5), 2f) }
        all.forEach { p -> val at = Offset((.5f + ((p.lon - (lo.max() + lo.min()) / 2) * cos(mid * PI / 180) / span).toFloat()) * size.width, (.5f - ((p.lat - mid) / span).toFloat()) * size.height); if (!exact) drawCircle(water.copy(alpha = .2f), (.009 / span * size.width / 2).toFloat(), at); drawCircle(brick, 6.dp.toPx(), at); label(m, p.what, at + Offset(0f, 16.dp.toPx()), dark) }
        label(m, "N ↑", Offset(size.width - 20.dp.toPx(), 14.dp.toPx()), dark, 13, true)
        label(m, "Width: ${(span * 111).let { if (it < 1) "${(it * 1000).roundToInt()} m" else "%.1f km".format(it) }}", Offset(60.dp.toPx(), size.height - 12.dp.toPx()), dark)
    }
    DText("A shared list has places rounded to about 1 km, and no notes.")
    Send("Share the list", "Observation map") { s.v.seen.map(Geo::blur).joinToString("\n") { "${day(it.day)} · ${it.what} · near ${it.lat}, ${it.lon}" } }
    s.v.seen.asReversed().take(30).forEach { p -> CardBox { Text(p.what, style = MaterialTheme.typography.titleMedium); DText("${day(p.day)} · %.5f, %.5f".format(p.lat, p.lon) + if (p.note.isEmpty()) "" else "\n${p.note}"); Delete(p.id) { s.edit { copy(seen = seen - p) } } } }
}

@Composable
private fun Series(s: Held<Geo.Book>) {
    val ctx = LocalContext.current
    var open by rememberSaveable { mutableLongStateOf(0) }
    var title by rememberSaveable { mutableStateOf("") }
    val x = s.v.sites.find { it.id == open }
    fun put(n: Geo.Site) = s.edit { copy(sites = sites.map { if (it.id == n.id) n else it }) }
    if (x == null) {
        s.v.sites.forEach { DLink(it.title, "${it.shots.size} photos") { open = it.id } }
        DField("Place that changes, for example a tree or a building site", title, 60) { title = it }
        BigButton("Start a series", enabled = title.isNotBlank()) { val n = Geo.Site(Time.now(), title.trim()); s.edit { copy(sites = sites + n) }; open = n.id; title = "" }
        return
    }
    var ghost by remember { mutableStateOf(false) }
    var mark by rememberSaveable { mutableStateOf("") }
    fun keep(name: String) = put(x.copy(shots = x.shots + Geo.Shot(name, Time.todayDate().toEpochDay())))
    Link("‹ All series") { open = 0 }
    Text(x.title, style = MaterialTheme.typography.headlineSmall)
    if (ghost && x.shots.isNotEmpty()) { GhostCamera(x.shots.last().file, { keep(it); ghost = false }) { ghost = false }; return }
    if (x.shots.isNotEmpty()) BigButton("Photo from the same position") { ghost = true }
    AddPhoto(if (x.shots.isEmpty()) "Add the first photo." else "Or add a photo without the help picture.") { keep(it) }
    val names = Geo.landmarks(x)
    if (x.shots.isNotEmpty()) {
        DText("Type a landmark or choose one. Then tap it on each photo. The same landmark has the same number everywhere.")
        if (names.isNotEmpty()) Choices(names, mark) { mark = it }
        DField("Landmark", mark, 40) { mark = it }
    }
    x.shots.forEachIndexed { i, shot ->
        fun set(n: Geo.Shot) = put(x.copy(shots = x.shots.mapIndexed { k, o -> if (k == i) n else o }))
        CardBox {
            Text(day(shot.day), style = MaterialTheme.typography.titleMedium)
            PinPhoto(shot.file, shot.pins, names, "${x.title}, ${day(shot.day)}") { p -> if (mark.isNotBlank()) set(shot.copy(pins = shot.pins.filter { it.name != mark.trim() } + Geo.Pin(p.x, p.y, mark.trim(), shot.pins.find { it.name == mark.trim() }?.note.orEmpty()))) }
            shot.pins.sortedBy { names.indexOf(it.name) }.forEach { p -> key(p.name) { var note by remember { mutableStateOf(p.note) }; DField("${names.indexOf(p.name) + 1}. ${p.name}", note, 200) { t -> note = t; set(shot.copy(pins = shot.pins.map { if (it.name == p.name) it.copy(note = t) else it })) } } }
            (names - shot.pins.map { it.name }.toSet()).forEach { DText("Not marked here: $it") }
            Delete(shot.file, "Delete the photo") { PictureFiles.delete(ctx, shot.file); put(x.copy(shots = x.shots - shot)) }
        }
    }
    Delete(x.id, "Delete the series") { x.shots.forEach { PictureFiles.delete(ctx, it.file) }; s.edit { copy(sites = sites.filter { it.id != x.id }) }; open = 0 }
}

@Composable
private fun Ruler() {
    var file by rememberSaveable { mutableStateOf("") }
    var cm by rememberSaveable { mutableStateOf("10") }
    val taps = remember(file) { mutableStateListOf<Offset>() }
    DText("Photograph the object with a ruler next to it. Tap two marks on the ruler. Then tap the two ends of each thing that you want to measure.")
    AddPhoto("Photo with a ruler") { file = it }
    if (file.isEmpty()) return
    val b = photo(file) ?: return
    DField("Centimetres between the two ruler marks", cm, 8) { cm = it }
    val known = cm.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    fun px(i: Int) = Geo.dist(taps[i].x * b.width, taps[i].y * b.height, taps[i + 1].x * b.width, taps[i + 1].y * b.height)
    val per = if (taps.size >= 2 && known != null) Geo.length(known, px(0), 1f) else null
    val m = rememberTextMeasurer()
    TapPhoto(file, "Object with a ruler", { taps += it }) {
        fun at(o: Offset) = Offset(o.x * size.width, o.y * size.height)
        taps.chunked(2).forEachIndexed { i, l -> l.forEach { drawCircle(if (i == 0) sunC else water, 7.dp.toPx(), at(it)) }; if (l.size == 2) { drawLine(if (i == 0) sunC else water, at(l[0]), at(l[1]), 6f); if (per != null) label(m, if (i == 0) "$cm cm" else "%.1f cm".format(per * px(i * 2)), (at(l[0]) + at(l[1])) / 2f + Offset(0f, 16.dp.toPx()), Color.White, 14, true) } }
        if (per != null) { val bar = Geo.bar(per, b.width.toFloat()); val w = (bar / per / b.width * size.width).toFloat(); val o = Offset(20f, size.height - 30f); drawRect(Color.White, o - Offset(8f, 34f), Size(w + 16f, 54f)); drawLine(Color.Black, o, o + Offset(w, 0f), 8f); label(m, "${if (bar >= 1) bar.roundToInt() else bar} cm", o + Offset(w / 2, -20f), Color.Black, 11, true) }
    }
    if (per == null) DText(if (taps.size < 2) "Tap two ruler marks." else "The marks are too near each other, or the length is not a number.") else DText("The scale bar is correct for things at the same distance from the camera as the ruler.")
    Row { Link("Undo", taps.isNotEmpty()) { taps.removeAt(taps.lastIndex) }; Link("Start again") { taps.clear() } }
    Tracing(file, taps.isNotEmpty() && per != null, per)
}

/** A field drawing over the photo. The scale bar comes from the ruler. */
@Composable
private fun Tracing(file: String, ready: Boolean, per: Double?) {
    if (!ready || per == null) return
    var on by rememberSaveable { mutableStateOf(false) }
    Tick("Make a field drawing", on) { on = it }
    if (!on) return
    val b = photo(file) ?: return
    var hide by remember { mutableStateOf(false) }
    val lines = remember(file) { mutableStateListOf<List<Offset>>() }
    var now by remember { mutableStateOf(emptyList<Offset>()) }
    val m = rememberTextMeasurer()
    Tick("Hide the photo", hide) { hide = it }
    val img = remember(b) { androidx.compose.ui.graphics.painter.BitmapPainter(b.asImageBitmap()) }
    Canvas(Modifier.fillMaxWidth().aspectRatio(b.width / b.height.toFloat()).background(Color.White).semantics { contentDescription = "Field drawing with ${lines.size} lines" }.pointerInput(Unit) { detectDragGestures(onDragStart = { now = listOf(it) }, onDragEnd = { if (now.size > 1) lines += now; now = emptyList() }) { c, _ -> c.consume(); now = now + c.position } }) {
        if (!hide) with(img) { draw(size, .35f) }
        (lines + listOf(now)).filter { it.size > 1 }.forEach { l -> drawPath(Path().apply { moveTo(l[0].x, l[0].y); l.drop(1).forEach { lineTo(it.x, it.y) } }, Color.Black, style = Stroke(5f, cap = StrokeCap.Round)) }
        val bar = Geo.bar(per, b.width.toFloat()); val w = (bar / per / b.width * size.width).toFloat(); val o = Offset(20f, size.height - 26f); drawLine(Color.Black, o, o + Offset(w, 0f), 8f); label(m, "${if (bar >= 1) bar.roundToInt() else bar} cm", o + Offset(w / 2, -20f), Color.Black, 11, true)
    }
    Link("Undo the last line", lines.isNotEmpty()) { lines.removeAt(lines.lastIndex) }
}

@Composable
private fun City(s: Held<Geo.Book>) {
    var open by rememberSaveable { mutableStateOf(false) }
    val near = NightSky.CITIES.minBy { (it.lat - s.v.lat) * (it.lat - s.v.lat) + (it.lon - s.v.lon) * (it.lon - s.v.lon) }
    Link("Nearest city: ${near.name}") { open = !open }
    if (open) Choices(NightSky.CITIES.map { it.name }, near.name) { n -> NightSky.CITIES.first { it.name == n }.let { c -> s.edit { copy(lat = c.lat, lon = c.lon) } }; open = false }
}

@Composable
private fun SunPath(s: Held<Geo.Book>) {
    var az by rememberSaveable { mutableIntStateOf(180) }
    var alt by rememberSaveable { mutableIntStateOf(30) }
    val zone = ZoneId.systemDefault()
    val today = Time.todayDate()
    val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val notes = s.v.sun.filter { it.at >= start }
    val m = rememberTextMeasurer()
    val f = remember { DateTimeFormatter.ofPattern("HH:mm") }
    City(s)
    DText("⚠ Never look at the sun. Use the shadow of a stick: the sun is on the opposite side of the shadow.")
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.5f).clip(MaterialTheme.shapes.medium).background(Color(0xffdceefa)).semantics { contentDescription = "Path of the sun today with ${notes.size} of your notes" }) {
        fun at(a: Double, h: Double) = Offset((a / 360 * size.width).toFloat(), (size.height * (1 - h / 95) - 26.dp.toPx() * (1 - h / 95)).toFloat())
        val p = (0..96).map { Geo.sun(start + it * 900_000L, s.v.lat, s.v.lon) }
        p.zipWithNext().forEach { (a, b) -> if (a.alt > 0 && b.alt > 0 && kotlin.math.abs(a.az - b.az) < 90) drawLine(sunC, at(a.az, a.alt), at(b.az, b.alt), 6f, StrokeCap.Round) }
        p.withIndex().filter { it.index % 12 == 0 && it.value.alt > 2 }.forEach { (i, a) -> drawCircle(sunC, 9f, at(a.az, a.alt)); label(m, Instant.ofEpochMilli(start + i * 900_000L).atZone(zone).format(f), at(a.az, a.alt) - Offset(0f, 12.dp.toPx()), dark, 10) }
        notes.forEach { drawCircle(water, 6.dp.toPx(), at(it.az.toDouble(), it.alt.toDouble())) }
        listOf("N", "E", "S", "W", "N").forEachIndexed { i, t -> label(m, t, Offset(size.width * i / 4, size.height - 10.dp.toPx()), dark, 13, true) }
    }
    DText("Orange is the prediction. Blue dots are your measurements.")
    Fine("Direction of the sun", az, 0, 359, "°") { az = it }
    Fine("Height above the horizon", alt, 0, 90, "°") { alt = it }
    BigButton("Save this measurement for now") { s.edit { copy(sun = (sun + Geo.SunNote(Time.now(), az, alt)).takeLast(300)) } }
    notes.asReversed().forEach { n -> val (a, h) = Geo.off(n, s.v.lat, s.v.lon); DText("${Instant.ofEpochMilli(n.at).atZone(zone).format(f)} · ${n.az}°, ${n.alt}° high · off by ${kotlin.math.abs(a)}° and ${kotlin.math.abs(h)}°"); Link("Remove") { s.edit { copy(sun = sun - n) } } }
}

@Composable
private fun Garden(s: Held<Geo.Book>) {
    var month by rememberSaveable { mutableIntStateOf(Time.todayDate().monthValue) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    City(s)
    Fine("Garden width and depth", s.v.garden.toInt(), 5, 60, " m") { g -> s.edit { copy(garden = g.toDouble()) } }
    Fine("Month", month, 1, 12) { month = it }
    val zone = NightSky.CITIES.minBy { (it.lat - s.v.lat) * (it.lat - s.v.lat) + (it.lon - s.v.lon) * (it.lon - s.v.lon) }.zone
    val start = LocalDate.of(Time.todayDate().year, month, 21).atStartOfDay(ZoneId.of(zone)).toInstant().toEpochMilli()
    val n = 20
    val light by produceState<List<Double>?>(null, s.v.houses, s.v.garden, start) { value = withContext(Dispatchers.Default) { Geo.light(n, s.v.garden, start, s.v.lat, s.v.lon, s.v.houses) } }
    val m = rememberTextMeasurer()
    val l = light
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).semantics { contentDescription = "Garden plan with hours of sun" }.pointerInput(at, s.v.garden) {
        detectTapGestures { o -> val k = s.v.garden / size.width; s.edit { copy(houses = houses.mapIndexed { i, b -> if (i == at) b.copy(x = o.x * k - b.w / 2, y = garden - o.y * k - b.d / 2) else b }) } }
    }) {
        val c = size.width / n
        val top = l?.max()?.coerceAtLeast(1.0) ?: 1.0
        l?.forEachIndexed { i, h -> drawRect(lerp(Color(0xff29455c), Color(0xffffdf6b), (h / top).toFloat()), Offset(i % n * c, i / n * c), Size(c + 1, c + 1)) }
        val k = (size.width / s.v.garden).toFloat()
        s.v.houses.forEachIndexed { i, b -> drawRect(brick, Offset((b.x * k).toFloat(), size.height - ((b.y + b.d) * k).toFloat()), Size((b.w * k).toFloat(), (b.d * k).toFloat())); if (i == at) drawRect(Color.White, Offset((b.x * k).toFloat(), size.height - ((b.y + b.d) * k).toFloat()), Size((b.w * k).toFloat(), (b.d * k).toFloat()), style = Stroke(5f)); label(m, "${b.h.toInt()} m", Offset(((b.x + b.w / 2) * k).toFloat(), size.height - ((b.y + b.d / 2) * k).toFloat()), Color.White, 12, true) }
        label(m, "N ↑", Offset(size.width - 20.dp.toPx(), 14.dp.toPx()), Color.White, 13, true)
    }
    if (l != null) DText("Sun on the 21st: from %.1f to %.1f hours. Yellow gets the most. %d%% of the ground gets 6 hours or more.".format(l.min(), l.max(), l.count { it >= 6 } * 100 / l.size))
    DText("Tap the plan to move the selected building.")
    s.v.houses.getOrNull(at)?.let { b ->
        fun set(x: Geo.House) = s.edit { copy(houses = houses.mapIndexed { i, o -> if (i == at) x else o }) }
        if (s.v.houses.size > 1) Choices(s.v.houses.indices.map { "Building ${it + 1}" }, "Building ${at + 1}") { at = it.substringAfter(' ').toInt() - 1 }
        Fine("Width", b.w.toInt(), 1, 40, " m") { set(b.copy(w = it.toDouble())) }
        Fine("Depth", b.d.toInt(), 1, 40, " m") { set(b.copy(d = it.toDouble())) }
        Fine("Height", b.h.toInt(), 1, 40, " m") { set(b.copy(h = it.toDouble())) }
        Link("Remove this building") { s.edit { copy(houses = houses.filterIndexed { i, _ -> i != at }) }; at = 0 }
    }
    Link("+ Add a building") { s.edit { copy(houses = houses + Geo.House(1.0, 1.0, 4.0, 4.0, 5.0)) }; at = s.v.houses.lastIndex }
    DText("Level ground, no clouds and no trees.")
}

@Composable
private fun Drainage() {
    var seed by rememberSaveable { mutableIntStateOf(1) }
    key(seed) {
        val slope = remember { Geo.Slope(seed) }
        val start = remember { Pt(.5, .12) }
        val water0 = remember { Geo.flow(slope, start) }
        var path by remember { mutableStateOf(emptyList<Pt>()) }
        var done by remember { mutableStateOf(false) }
        val grid = remember { List(41 * 41) { slope.at((it % 41) / 40.0, (it / 41) / 40.0) } }
        val m = rememberTextMeasurer()
        DText("Rain falls at the blue dot. Light ground is high, dark ground is low. Draw the path of the water with your finger.")
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).semantics { contentDescription = "Height map with contour lines" }.pointerInput(Unit) {
            detectDragGestures(onDragStart = { done = false; path = listOf(start) }, onDragEnd = { done = path.size > 4 }) { c, _ -> c.consume(); val p = Pt(c.position.x / size.width.toDouble(), c.position.y / size.height.toDouble()); if (p.to(path.last()) > .03) path = path + p }
        }) {
            val lo = grid.min(); val hi = grid.max(); val c = size.width / 40
            for (y in 0 until 40) for (x in 0 until 40) {
                val h = grid[y * 41 + x]
                drawRect(lerp(Color(0xff4c6b46), Color(0xfff3e6bd), ((h - lo) / (hi - lo)).toFloat()), Offset(x * c, y * c), Size(c + 1, c + 1))
                // A contour line lies where two neighbours are in different 2 m bands.
                val b = (h / 2).toInt()
                if ((grid[y * 41 + x + 1] / 2).toInt() != b) drawLine(dark.copy(alpha = .5f), Offset((x + 1) * c, y * c), Offset((x + 1) * c, (y + 1) * c), 2f)
                if ((grid[(y + 1) * 41 + x] / 2).toInt() != b) drawLine(dark.copy(alpha = .5f), Offset(x * c, (y + 1) * c), Offset((x + 1) * c, (y + 1) * c), 2f)
            }
            fun at(p: Pt) = Offset((p.x * size.width).toFloat(), (p.y * size.height).toFloat())
            val bad = if (done) Geo.uphill(slope, path).toSet() else emptySet()
            path.zipWithNext().forEachIndexed { i, (a, b) -> drawLine(if (i in bad) brick else Color.White, at(a), at(b), 9f, StrokeCap.Round) }
            if (done) water0.zipWithNext().forEach { (a, b) -> drawLine(water, at(a), at(b), 7f, StrokeCap.Round) }
            drawCircle(water, 9.dp.toPx(), at(start))
            label(m, "%.0f m".format(hi), at(grid.indexOf(hi).let { Pt(it % 41 / 40.0, it / 41 / 40.0) }), dark, 11, true)
            label(m, "%.0f m".format(lo), at(grid.indexOf(lo).let { Pt(it % 41 / 40.0, it / 41 / 40.0) }), Color.White, 11, true)
        }
        if (done) {
            val up = Geo.uphill(slope, path).size
            val off = Geo.apart(path, water0)
            Verdict(up == 0 && off < .07, (if (up > 0) "The red parts go uphill. Water cannot do that. " else "Your path always goes down. ") + if (off < .07) "It is very near the steepest path." else "The blue line shows the steepest way down.")
        }
        BigButton("New slope") { seed++ }
    }
}

@Composable
private fun Oak() {
    var seed by rememberSaveable { mutableIntStateOf(1) }
    var exact by rememberSaveable { mutableStateOf(false) }
    Tick("Clues in degrees", exact) { exact = it }
    key(seed, exact) {
        val f = remember { Geo.find(seed, exact) }
        var tap by remember { mutableStateOf<Pt?>(null) }
        val m = rememberTextMeasurer()
        Text(f.clue, style = MaterialTheme.typography.titleMedium)
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium).background(land).semantics { contentDescription = "Blank map with ${f.known.joinToString(" and ") { it.first }}" }.pointerInput(Unit) { detectTapGestures { if (tap == null) tap = Pt(it.x * 100.0 / size.width, 100 - it.y * 100.0 / size.height) } }) {
            fun at(p: Pt) = Offset((p.x / 100 * size.width).toFloat(), ((100 - p.y) / 100 * size.height).toFloat())
            f.known.forEach { (n, p) -> drawCircle(dark, 7.dp.toPx(), at(p)); label(m, n, at(p) + Offset(0f, 16.dp.toPx()), dark, 13, true) }
            tap?.let { t -> drawCircle(brick, 7.dp.toPx(), at(t)); drawCircle(Color(0xff2f8a4c), 11.dp.toPx(), at(f.target), style = Stroke(6f)); f.known.forEach { drawLine(dark.copy(alpha = .4f), at(it.second), at(f.target), 3f) } }
            val o = Offset(20f, size.height - 24f); val w = size.width * .2f; drawLine(dark, o, o + Offset(w, 0f), 7f); label(m, "${20 * f.metres} m", o + Offset(w / 2, -20f), dark, 12, true)
            label(m, "N ↑", Offset(size.width - 20.dp.toPx(), 14.dp.toPx()), dark, 13, true)
        }
        val t = tap
        if (t == null) DText("Tap the place of the oak. Use the scale bar.") else { val off = t.to(f.target); Verdict(off <= 7, "You are ${(off * f.metres).roundToInt()} m away from the oak."); BigButton("Next place") { seed++ } }
    }
}

@Composable
private fun TourMap(t: Geo.Tour, at: Int, tap: (Offset) -> Unit) {
    val m = rememberTextMeasurer()
    val go by rememberUpdatedState(tap)
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.2f).clip(MaterialTheme.shapes.medium).background(land).semantics { contentDescription = "Tour map with ${t.stops.size} stops" }.pointerInput(Unit) { detectTapGestures { go(Offset(it.x / size.width, it.y / size.height)) } }) {
        fun p(s: Geo.Stop) = Offset(s.x * size.width, s.y * size.height)
        t.stops.zipWithNext().forEach { (a, b) -> drawLine(sunC, p(a), p(b), 6f, StrokeCap.Round) }
        t.stops.forEachIndexed { i, s -> drawCircle(if (i == at) brick else dark, 13.dp.toPx(), p(s)); label(m, "${i + 1}", p(s), Color.White, 13, true); label(m, s.title, p(s) + Offset(0f, 22.dp.toPx()), dark) }
    }
}

@Composable
private fun Tours(s: Held<Geo.Book>) {
    var watch by remember { mutableStateOf<Geo.Tour?>(null) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    watch?.let { t ->
        var seen by remember(at) { mutableStateOf(false) }
        Link("‹ Tours") { watch = null }
        Text(t.title, style = MaterialTheme.typography.headlineSmall)
        TourMap(t, at) { o -> t.stops.indices.minByOrNull { (Offset(t.stops[it].x, t.stops[it].y) - o).getDistance() }?.let { at = it } }
        t.stops.getOrNull(at)?.let { x -> CardBox { Text("${at + 1}. ${x.title}", style = MaterialTheme.typography.titleLarge); if (x.ask.isNotEmpty() && !seen) { Text(x.ask); Link("Show what we found") { seen = true } } else Text(x.text) } }
        Row { Link("Back", at > 0) { at-- }; Link("Next stop", at < t.stops.lastIndex) { at++ } }
        return
    }
    val t = s.v.tour
    fun put(n: Geo.Tour) = s.edit { copy(tour = n) }
    s.v.got.forEach { g -> DLink(g.title, "${g.stops.size} stops from a classmate") { at = 0; watch = g } }
    Head("My tour")
    var title by remember { mutableStateOf(t.title) }
    DField("Title", title, 60) { title = it; put(t.copy(title = it.ifBlank { "My investigation" })) }
    DText("Tap the map to add a stop.")
    TourMap(t, -1) { o -> put(t.copy(stops = t.stops + Geo.Stop(o.x, o.y, "Stop ${t.stops.size + 1}", ""))) }
    t.stops.forEachIndexed { i, x ->
        fun set(n: Geo.Stop) = put(t.copy(stops = t.stops.mapIndexed { k, o -> if (k == i) n else o }))
        key(x.x, x.y) { CardBox { var a by remember { mutableStateOf(x.title) }; var b by remember { mutableStateOf(x.text) }; var q by remember { mutableStateOf(x.ask) }
            DField("${i + 1}. Name", a, 40) { a = it; set(x.copy(title = it)) }; DField("What did you find here?", b, 800) { b = it; set(x.copy(text = it)) }; DField("Question before the answer. Optional", q, 200) { q = it; set(x.copy(ask = it)) }; Link("Remove") { put(t.copy(stops = t.stops - x)) } } }
    }
    if (t.stops.size >= 2) { BigButton("Walk through my tour") { at = 0; watch = t }; Send("Send to classmates", "Tour: ${t.title}") { "A map tour: ${t.title}. Open it in LockedIn → Study desk → Field notebook → Tour.\n" + Packs.wrap("tour", Geo.Tour.serializer(), t) } }
    Receive("Tour from a classmate") { p -> Packs.read(p, "tour", Geo.Tour.serializer())?.let { s.edit { copy(got = got.filter { g -> g.title != it.title } + it) }; return@Receive null }; "This code is not a map tour." }
}
