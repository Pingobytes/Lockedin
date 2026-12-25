package com.lockedin.morning.ui.film

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Genres
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.ease.Parts
import com.lockedin.morning.learn.film.Film
import com.lockedin.morning.learn.film.Series
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.ui.focus.Bars
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.lock.PlayerState
import com.lockedin.morning.ui.lock.YouTubePlayer
import com.lockedin.morning.ui.main.*
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** After a share from another app: why did you save this? Only this phone keeps the answer. */
internal object Reason { val ask = MutableStateFlow<List<String>>(emptyList()) }

@Composable
internal fun ReasonDialog() {
    val ids by Reason.ask.collectAsState()
    if (ids.isEmpty()) return
    var text by remember(ids) { mutableStateOf("") }
    AlertDialog({ Reason.ask.value = emptyList() }, title = { Text("Why do you save this?") },
        text = { Column { Text("Optional. Only this phone keeps it."); DField("My reason", text, 200) { text = it } } },
        confirmButton = { Link("Save", text.isNotBlank()) { Workflows.local.edit().apply { ids.forEach { putString("queue.$it.reason", text.trim()) } }.apply(); Reason.ask.value = emptyList() } },
        dismissButton = { Link("Skip") { Reason.ask.value = emptyList() } })
}

/** Before a video: its main words, your reason, and its worksheets. */
@Composable
internal fun FirstLook(id: String) {
    val ctx = LocalContext.current
    val words by produceState(emptyList<String>(), id) { value = withContext(Dispatchers.IO) { runCatching { Series.concepts(Film.captions(id), App.db.videos().get(id)?.title.orEmpty()) }.getOrDefault(emptyList()) } }
    val why = remember(id) { Workflows.local.getString("queue.$id.reason", "").orEmpty() }
    val sheets = remember(id) { Series.state.sheets.filter { it.video == id } }
    com.lockedin.morning.ui.review.OlderFirst(id, words)
    if (words.size < 3 && why.isBlank() && sheets.isEmpty()) return
    CardBox {
        if (words.size >= 3) { Head("Words of the first minute"); Text(words.joinToString(" · ")); DText("Which ones can you explain already?") }
        if (why.isNotBlank()) Text("You saved it because: $why")
        sheets.forEach { s -> Link("Open ${s.name}") { openSheet(ctx, s) } }
    }
}

private fun openSheet(ctx: android.content.Context, s: Series.Sheet) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }.onFailure { com.lockedin.morning.core.toast(ctx, "No app can open this file, or the file is gone") }
}

private class Library(val queue: List<Video>, val done: List<Video>, val state: Series.State, val change: ((Series.State) -> Series.State) -> Unit) {
    val groups = Series.groups(done + queue, Series::project)
    val all = done + queue
}

@Composable
internal fun SeriesDesk() {
    val queue by remember { App.db.videos().queue() }.collectAsState(null)
    val done by remember { App.db.videos().done() }.collectAsState(null)
    var state by remember { Series.refresh(); mutableStateOf(Series.state) }
    var tab by rememberSaveable { mutableStateOf("Series") }
    Choices(listOf("Series", "Next idea", "Copies", "Rules", "Limits", "Channels", "Playlists", "Together"), tab) { tab = it }
    val q = queue; val d = done
    if (q == null || d == null) { DText("Loading…"); return }
    val lib = remember(q, d, state) { Library(q, d, state) { f -> Series.edit(f); state = Series.state } }
    when (tab) {
        "Series" -> Courses(lib)
        "Next idea" -> Ideas(lib)
        "Copies" -> Copies(lib)
        "Rules" -> Rules(lib)
        "Limits" -> Limits(lib)
        "Channels" -> Channels(lib)
        "Playlists" -> Playlists(lib)
        else -> Together(lib)
    }
}

@Composable
private fun Add(title: String, videos: List<YouTube.Candidate>) {
    val scope = rememberCoroutineScope(); var added by remember(videos) { mutableStateOf(emptySet<String>()) }
    if (title.isNotEmpty()) DText(title)
    videos.forEach { c -> CardBox { Text(c.title); DText(c.channel + if (c.lengthSec > 0) " · ${YouTube.clock(c.lengthSec)}" else ""); Link(if (c.id in added) "In your queue" else "Add to queue", c.id !in added) { scope.launch { Lessons.enqueueFound(c); added = added + c.id } } } }
}

/** Searches YouTube when you tap. */
@Composable
private fun Search(label: String, words: String, skip: Set<String> = emptySet()) {
    val scope = rememberCoroutineScope(); var l by remember(words) { mutableStateOf<List<YouTube.Candidate>?>(null) }; var busy by remember(words) { mutableStateOf(false) }
    Link(if (busy) "Searching…" else label, !busy) { busy = true; scope.launch { l = withContext(Dispatchers.IO) { runCatching { YouTube.searchTopic(words, 60, 90 * 60).filter { it.id !in skip }.take(4) }.getOrDefault(emptyList()) }; busy = false } }
    l?.let { if (it.isEmpty()) DText("Nothing found. Check the internet connection.") else Add("", it) }
}

// ------------------------------------------------------------------ courses

private fun minutes(s: Series.State, d: LocalDate): Int {
    val base = s.minutes.getOrNull(d.dayOfWeek.value - 1) ?: Workflows.range(d, Workflows.genre(d)).max
    // A chapter of an exam takes about 25 minutes of the same day.
    val exams = Exams.coming().filter { !it.past(d) }.sumOf { e -> if (e.open.isEmpty()) 0 else ((e.open.size + e.learnDays(d) - 1) / e.learnDays(d)).coerceAtMost(e.open.size) } * 25
    return (base - exams).coerceAtLeast(0)
}

@Composable
private fun Courses(lib: Library) {
    val s = lib.state; val scope = rememberCoroutineScope(); val today = Time.todayDate()
    val up = remember(lib) { Series.nextUp(lib.groups) }
    if (lib.groups.isEmpty()) DText("The app finds a series when a creator numbers the videos (Part 2, Lecture 5), or when videos have the same project name in the queue.")
    up.take(3).forEach { (g, v) -> CardBox { Head("Next in ${g.name}"); Text(v.title); DText("This video goes before your other saves.") } }
    var open by rememberSaveable { mutableStateOf("") }
    lib.groups.forEach { g ->
        val left = g.items.filter { it.status != VideoStatus.DONE }
        DLink(g.name, "${g.items.size - left.size} of ${g.items.size} watched") { open = if (open == g.name) "" else g.name }
        if (open == g.name) key(g.name) { Course(lib, g, left, today) }
    }
    if (lib.groups.isNotEmpty()) {
        Head("Free minutes for each day")
        DText("The app takes about 25 minutes from a day for each exam chapter that you must learn on that day.")
        var show by remember { mutableStateOf(false) }
        Link(if (show) "Close" else "Change the minutes") { show = !show }
        if (show) (1..7).forEach { i -> val d = java.time.DayOfWeek.of(i)
            val all = s.minutes.ifEmpty { (1..7).map { k -> val x = today.with(java.time.DayOfWeek.of(k)); Workflows.range(x, Workflows.genre(x)).max } }
            Fine(d.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH), all[i - 1], 0, 180, "min") { n -> lib.change { it.copy(minutes = all.toMutableList().apply { set(i - 1, n) }) } } }
    }
    val queueOnly = lib.queue
    if (queueOnly.size > 1) { Head("Move a full series"); Order(lib) { ids -> scope.launch { runCatching { QueuePlan.reorder(ids) } } } }
}

@Composable
private fun Course(lib: Library, g: Series.Group, left: List<Video>, today: LocalDate) {
    val s = lib.state; val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val stop = s.stop[g.name]
    val until = g.items.indexOfFirst { it.id == stop }.let { if (it < 0) g.items.size else it + 1 }
    val todo = g.items.take(until).filter { it.status != VideoStatus.DONE }
    val end = remember(lib, stop) { Series.finish(todo.map { v -> if (v.durationSec > 0) v.durationSec else Film.info(v.id).sec.takeIf { it > 0 } ?: 900 }, today) { minutes(s, it) } }
    var sheetFor by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) {
        runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val name = runCatching { ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } }.getOrNull() ?: "Worksheet"
        lib.change { it.copy(sheets = it.sheets + Series.Sheet(sheetFor, name, u.toString())) } } }
    CardBox {
        Text(when { todo.isEmpty() -> "You are done with this course."; end == null -> "There are no free minutes for this course."; else -> "Earliest end: ${end.dayOfWeek.name.lowercase().replaceFirstChar(Char::uppercase)} $end" })
        val known = remember(lib) { lib.done.map { it.title } }
        if (g.items.none { it.status == VideoStatus.DONE }) Series.startAt(g.items, known)?.takeIf { it.id != g.items.first().id }?.let { v -> Text("Start at “${v.title}”. You finished lessons about the earlier topics.")
            Link("Skip the videos before it") { scope.launch { g.items.takeWhile { it.id != v.id }.forEach { App.db.videos().dismiss(it.id) } } } }
        Text("Where do you want to stop?")
        Choices(listOf("At the end") + g.items.mapIndexed { i, _ -> "After ${i + 1}" }, if (stop == null || until > g.items.size) "At the end" else "After $until") { c -> val n = c.removePrefix("After ").toIntOrNull(); lib.change { it.copy(stop = if (n == null) it.stop - g.name else it.stop + (g.name to g.items[n - 1].id)) } }
        val last = g.items.maxOf { it.completedAt }
        if (last > 0 && todo.isNotEmpty() && Time.now() - last > 21 * 86_400_000L) { Text("Your last video of this course was ${(Time.now() - last) / 86_400_000L} days ago."); CatchUp(g.items.filter { it.status == VideoStatus.DONE }) }
        val early = remember(g) { Series.assumes(g.items, Film::captions) }
        early.forEach { e -> Text("“${e.at.title}” uses a topic that comes later in “${e.later.title}”, at ${Time.clock(e.cue.sec)}: “${e.cue.text.take(140)}”") }
        if (early.isNotEmpty()) DText("Watch the later video first, or accept the open question.")
    }
    var chosen by rememberSaveable(g.name) { mutableStateOf("") }
    g.items.forEachIndexed { i, v ->
        DLink("${i + 1}. ${v.title}", listOf(if (v.status == VideoStatus.DONE) "watched" else if (i >= until) "after your stopping point" else "to watch", Workflows.local.getString("queue.${v.id}.reason", "").orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")) { chosen = if (chosen == v.id) "" else v.id }
        if (chosen == v.id) key(v.id) {
            Tick("I must see this one", v.id in s.must) { on -> lib.change { it.copy(must = if (on) it.must + v.id else it.must - v.id) } }
            s.sheets.filter { it.video == v.id }.forEach { sh -> Row { Link("Open ${sh.name}") { openSheet(ctx, sh) }; Delete(sh, "Remove") { lib.change { it.copy(sheets = it.sheets - sh) } } } }
            Link("Add a worksheet") { sheetFor = v.id; pick.launch(arrayOf("application/pdf", "image/*", "text/*", "application/*")) }
            Sessions(lib, v)
        }
    }
}

/** Splits a long video at its chapters. You can open one chapter again; the other chapters stay finished. */
@Composable
private fun Sessions(lib: Library, v: Video) {
    val s = lib.state
    val info by produceState(Film.info(v.id), v.id) { value = withContext(Dispatchers.IO) { runCatching { Film.refresh(v.id) }.getOrDefault(Film.info(v.id)) } }
    val sec = info.sec.takeIf { it > 0 } ?: v.durationSec
    val parts = info.parts
    if (parts.size < 2) { DText("This video has no chapters. You can write your own in the player: Chapters."); return }
    val min = s.session[v.id] ?: 20
    Fine("One session", min, 5, 90, "min") { n -> lib.change { it.copy(session = it.session + (v.id to n)) } }
    val plan = remember(parts, sec, min) { Series.sessions(parts, sec, min) }
    val fin = s.done[v.id] ?: emptySet()
    fun mark(n: Set<Int>) = lib.change { it.copy(done = it.done + (v.id to n)) }
    var play by remember(v.id) { mutableStateOf<IntRange?>(null) }
    val next = plan.firstOrNull { r -> r.any { it !in fin } }
    if (next == null) DText("All ${plan.size} sessions are finished.")
    plan.forEachIndexed { k, r ->
        val from = parts[r.first].sec; val to = Film.end(parts, r.last, sec)
        Text("Session ${k + 1} · ${(to - from + 30) / 60} min" + if (r == next) " · next" else "", style = MaterialTheme.typography.titleSmall)
        r.forEach { i -> Row(verticalAlignment = Alignment.CenterVertically) { Tick(parts[i].title, i in fin) { on -> mark(if (on) fin + i else fin - i) }; if (i in fin) Link("Open again") { mark(fin - i); play = i..i } } }
        if (r == next) Link("Watch this session") { play = r.first { it !in fin }..r.last }
    }
    play?.let { r -> val a = parts[r.first].sec; val b = Film.end(parts, r.last, sec)
        Segment(v.id, listOf(a to b), "“${parts[r.first].title}”" + if (r.last > r.first) " to “${parts[r.last].title}”" else "", { play = null }) { mark(fin + r); play = null } }
}

/** Plays parts of a video one after the other, then stops. */
@Composable
private fun Segment(video: String, parts: List<Pair<Int, Int>>, title: String, close: () -> Unit, end: () -> Unit) {
    var i by remember(video, parts) { mutableIntStateOf(0) }
    val (a, b) = parts[i.coerceAtMost(parts.lastIndex)]
    val s = remember(video, parts) { PlayerState(b, a).apply { replay = true } }
    LaunchedEffect(s, i) { snapshotFlow { s.current }.collect { if (it >= b && it < b + 5 && s.playing) { if (i < parts.lastIndex) { i++; s.seek(parts[i].first.toDouble()) } else { s.pause(); end() } } } }
    DText(title + if (parts.size > 1) " · part ${i + 1} of ${parts.size}" else "")
    YouTubePlayer(video, s, Modifier.fillMaxWidth().aspectRatio(if (Toons.isToon(video)) 1f else 16f / 9f).clip(RoundedCornerShape(14.dp)))
    Row { Link(if (s.playing) "Pause" else "Play") { s.toggle() }; Link("Finished") { end() }; Link("Close") { close() } }
}

/** A short video from your old videos: the sentence that says the aim of each chapter. */
@Composable
private fun CatchUp(done: List<Video>) {
    var on by remember { mutableStateOf(false) }; var k by remember { mutableIntStateOf(0) }
    val cuts by produceState<List<Pair<Video, List<Pair<Int, Int>>>>?>(null, done) { value = withContext(Dispatchers.IO) { done.sortedBy { it.completedAt }.takeLast(3).mapNotNull { v ->
        val c = Film.captions(v.id); val i = Film.info(v.id); val sec = maxOf(i.sec, v.durationSec, c.lastOrNull()?.sec ?: 0)
        val at = if (i.parts.size >= 2) i.parts.map { p -> c.firstOrNull { it.sec >= p.sec + 5 }?.sec ?: p.sec }.let { l -> if (l.size <= 4) l else List(4) { n -> l[n * (l.size - 1) / 3] } } else listOf(c.firstOrNull { it.sec > 15 }?.sec ?: 15, (sec - 60).coerceAtLeast(60))
        if (sec < 90) null else v to at.map { it to minOf(it + 20, sec) } } } }
    val l = cuts ?: return
    if (l.isEmpty()) return
    val total = l.sumOf { c -> c.second.sumOf { it.second - it.first } }
    if (!on) { Link("Watch a catch-up of ${total / 60 + 1} min") { k = 0; on = true }; return }
    val (v, p) = l[k.coerceAtMost(l.lastIndex)]
    key(k) { Segment(v.id, p, v.title, { on = false }) { if (k < l.lastIndex) k++ else on = false } }
}

/** Drag the handle to move one series, or one single video, up or down. */
@Composable
private fun Order(lib: Library, save: (List<String>) -> Unit) {
    val start = remember(lib.queue, lib.groups) { val seen = mutableSetOf<String>(); lib.queue.mapNotNull { v -> if (v.id in seen) null else { val g = lib.groups.firstOrNull { x -> x.items.any { it.id == v.id } }
        val l = if (g == null) listOf(v) else g.items.filter { a -> lib.queue.any { it.id == a.id } }; seen += l.map { it.id }; (g?.name ?: v.title) to l.map { it.id } } } }
    var order by remember(start) { mutableStateOf(start) }
    var held by remember { mutableIntStateOf(-1) }; var dy by remember { mutableFloatStateOf(0f) }; var h by remember { mutableIntStateOf(1) }
    fun move(i: Int, by: Int) { val names = order.associate { it.second to it.first }; order = Series.moveGroup(order.map { it.second }, i, by).map { names.getValue(it) to it }; save(order.flatMap { it.second }) }
    DText("Hold ≡ and move it. All videos of the series move together.")
    order.take(30).forEachIndexed { i, (name, ids) -> key(ids.first()) {
        Row(Modifier.fillMaxWidth().zIndex(if (held == i) 1f else 0f).graphicsLayer { translationY = if (held == i) dy else 0f }.onSizeChanged { h = it.height.coerceAtLeast(1) }.clip(RoundedCornerShape(12.dp)).background(if (held == i) extra.stroke else extra.card).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("≡", Modifier.semantics { contentDescription = "Move $name" }.pointerInput(order) { detectDragGesturesAfterLongPress({ held = i; dy = 0f }, { val by = (dy / h).roundToInt(); held = -1; dy = 0f; if (by != 0) move(i, by) }, { held = -1; dy = 0f }) { c, d -> c.consume(); dy += d.y } }.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f)) { Text(name); if (ids.size > 1) DText("${ids.size} videos") }
            Link("↑", i > 0) { move(i, -1) }; Link("↓", i < order.lastIndex) { move(i, 1) }
        }
    } }
}

// ------------------------------------------------------------------ ideas

@Composable
private fun Ideas(lib: Library) {
    val last = lib.done.firstOrNull { !it.id.startsWith("study-") }
    if (last == null) DText("Finish one lesson. Then the app can suggest the next one.")
    else key(last.id) {
        val cues = remember { Film.captions(last.id) }
        val seen = remember { visualOf(last, cues) }
        val skip = remember(lib) { lib.all.map { it.id }.toSet() }
        CardBox {
            Head("After “${last.title}”")
            if (cues.isEmpty()) DText("The app has no captions of this lesson.")
            else if (seen < .3) { Text("The teacher mostly talked. A picture can show the same idea."); val toon = remember { allNear(last) }; toon.forEach { Text("Drawn lesson: ${it.title}") }; Search("Find a visual demonstration", last.title + " animation demonstration", skip) }
            else Text("This lesson showed many things on the screen.")
        }
        CardBox {
            Head("When is it not true?")
            var idea by rememberSaveable { mutableStateOf(Series.concepts(cues, last.title).take(2).joinToString(" ")) }
            DField("The idea", idea, 80) { idea = it }
            val w = Film.words(idea)
            val hits = remember(idea) { Series.counter(w, cues).take(4).map { last.id to it } }
            hits.forEach { (v, c) -> Text("${Time.clock(c.sec)} ${c.text}"); Replay(v, Time.clock(c.sec)) }
            if (hits.isEmpty()) DText("The teacher named no exception for these words.")
            if (w.isNotEmpty()) Search("Find a counterexample", "$idea counterexample exception when it fails", skip)
        }
        CardBox {
            Head("The same skill in a new place")
            val far = remember { val own = Genres.genreOf(last.channel)?.id; Genres.all().filter { it.id != own }.map { it.name } }
            var place by rememberSaveable { mutableStateOf(far.getOrElse((Time.todayDate().dayOfYear) % far.size.coerceAtLeast(1)) { "daily life" }) }
            Choices(far.take(10), place) { place = it }
            val skill = Series.concepts(cues, last.title).take(2).ifEmpty { CreatorFeed.keywords(last.title).take(3) }.joinToString(" ")
            Search("Find “$skill” in $place", "$skill used in $place real example", skip)
        }
    }
    Head("Find a thing that a video shows")
    var thing by rememberSaveable { mutableStateOf("") }
    DField("An object or a demonstration, for example pendulum", thing, 60) { thing = it }
    if (thing.trim().length > 2) {
        val toons = allToons()
        val hits by produceState<List<Triple<String, String, Int>>?>(null, thing, toons) { kotlinx.coroutines.delay(300); value = withContext(Dispatchers.Default) {
            val w = Film.words(thing).ifEmpty { setOf(thing.trim().lowercase()) }
            val drawn = toons.flatMap { l -> l.says.mapNotNull { a -> Parts.of(l, a.at + a.ms - 60).firstOrNull { p -> w.all { it in p.name.lowercase() } }?.let { p -> Triple(Toons.PREFIX + l.id, "${l.title}: “${p.name}” in the drawing", (a.at / 1000).toInt()) } }.take(1) }
            drawn.take(8) + lib.all.take(150).flatMap { v -> val c = Film.captions(v.id); (Series.shown(c).filter { x -> w.all { it in x.text.lowercase() } }.ifEmpty { Film.sentences(c).filter { x -> w.all { it in x.text.lowercase() } }.take(1) }).take(2).map { Triple(v.id, "${v.title}: ${it.text.take(150)}", it.sec) } }.take(12) } }
        val l = hits
        if (l == null) DText("Searching…") else if (l.isEmpty()) DText("No saved lesson shows or names it.") else l.forEach { (id, t, at) -> CardBox { Text(t); Replay(id, Time.clock(at)) } }
        Search("Search YouTube", "$thing demonstration")
    }
}

private fun visualOf(v: Video, c: List<Workflows.Cue>) = if (Toons.isToon(v.id)) 1.0 else Series.visual(c, v.durationSec)
private fun allNear(v: Video): List<Toon.Lesson> { val w = CreatorFeed.keywords(v.title + " " + v.summary); return Toons.all().map { it to (CreatorFeed.keywords(it.title) intersect w).size }.filter { it.second > 0 }.sortedByDescending { it.second }.take(2).map { it.first } }

// ------------------------------------------------------------------ copies

@Composable
private fun Copies(lib: Library) {
    val scope = rememberCoroutineScope()
    var got by remember { mutableIntStateOf(0) }; var busy by remember { mutableStateOf(false) }
    val sights by produceState(emptyMap<String, Film.Sight>(), lib, got) { value = withContext(Dispatchers.IO) { lib.queue.mapNotNull { v -> val c = Film.captions(v.id); val i = Film.info(v.id); if (c.isEmpty()) null else v.id to Film.sight("", maxOf(i.sec, v.durationSec), i.chapters, c) }.toMap() } }
    val name = remember(lib) { lib.queue.associateBy { it.id } }
    DText("The app compares the captions of the videos in your queue. It knows ${sights.size} of ${lib.queue.size}.")
    if (lib.queue.isNotEmpty()) Link(if (busy) "Reading captions…" else "Read the captions of the queue", !busy) { busy = true; scope.launch { withContext(Dispatchers.IO) { lib.queue.take(30).forEach { runCatching { Film.refresh(it.id, 86_400_000L) } } }; busy = false; got++ } }
    Series.copies(sights).forEach { c -> val a = name[c.clip] ?: return@forEach; val b = name[c.full] ?: return@forEach
        CardBox { Text("“${a.title}” repeats ${(c.part * 100).roundToInt()} % of itself from “${b.title}”."); DText(if (a.channel.equals(b.channel, true)) "Both are from ${a.channel}. The longer one is the full lecture." else "The longer one, from ${b.channel}, is probably the original.")
            Link("Remove the clip") { scope.launch { App.db.videos().dismiss(a.id) } } } }
    if (sights.isNotEmpty()) {
        Head("What you save when you remove a video")
        lib.queue.filter { it.id in sights }.take(20).forEach { v -> val (all, same) = Series.saves(v.id, sights)
            Text("${v.title}\n" + if (same == 0) "Removing it saves ${YouTube.clock(all)}. No other video has these parts." else "It is ${YouTube.clock(all)} long. ${YouTube.clock(same)} of that is also in another video, so you lose ${YouTube.clock(all - same)} of new content.") }
    }
    val new = remember(lib) { val src = Series.sources(); lib.queue.mapNotNull { v -> val u = src.filter { it.name.equals(v.channel, true) }.flatMap { it.recent }.map { Triple(it.id, it.title, Film.info(it.id).sec) }; Series.revised(v, maxOf(v.durationSec, Film.info(v.id).sec), u)?.let { v to it } } }
    if (new.isNotEmpty()) Head("There is a newer, longer version")
    new.forEach { (v, n) -> CardBox { Text("${v.title}\n→ ${n.second}" + if (n.third > 0) " · ${YouTube.clock(n.third)}" else ""); Link("Use the new one") { scope.launch { Lessons.enqueueFound(YouTube.Candidate(n.first, n.second, v.channel, n.third)); App.db.videos().dismiss(v.id) } } } }
    val gone = remember(lib) { lib.all.filter { Film.info(it.id).gone > 0 } }
    Head("Videos that are gone")
    if (gone.isEmpty()) DText("None that the app knows.")
    Link(if (busy) "Checking…" else "Check the queue now", !busy) { busy = true; scope.launch { withContext(Dispatchers.IO) { lib.queue.take(30).forEach { runCatching { Film.refresh(it.id, 0) } } }; busy = false; lib.change { it.copy() } ; got++ } }
    gone.forEach { v -> CardBox { Text(v.title); val near = allNear(v); if (near.isNotEmpty()) Text("Drawn lesson: " + near.joinToString { it.title }); Search("Find a comparable lesson", v.title, setOf(v.id)); if (v.status == VideoStatus.QUEUED) Link("Remove from the queue") { scope.launch { App.db.videos().dismiss(v.id) } } } }
}

// ------------------------------------------------------------------ rules and limits

@Composable
private fun Rules(lib: Library) {
    var words by rememberSaveable { mutableStateOf("") }; var channel by rememberSaveable { mutableStateOf("") }; var project by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope(); var said by remember { mutableStateOf("") }
    DText("A rule adds new uploads of the creators that you follow. All words must be in the title. The app looks one time each day.")
    DField("Words in the title", words, 80) { words = it }
    DField("Only this creator (optional)", channel, 80) { channel = it }
    DField("Project name in the queue (optional)", project, 60) { project = it }
    val rule = Series.Rule(words.trim(), channel.trim(), project.trim())
    val now = remember(words, channel) { val t = Time.todayDate(); Series.sources().flatMap { s -> s.available(t).filter { Series.match(rule, it.title, s.name) }.map { it.title } } }
    if (words.isNotBlank()) DText(if (now.isEmpty()) "No upload matches now." else "Matches now: " + now.take(3).joinToString())
    BigButton("Save the rule", enabled = CreatorFeed.keywords(words).isNotEmpty()) { lib.change { it.copy(rules = it.rules + rule) }; words = ""; channel = ""; project = "" }
    lib.state.rules.forEach { r -> CardBox { Text(r.words + if (r.channel.isBlank()) "" else " · ${r.channel}"); if (r.project.isNotBlank()) DText("Project: ${r.project}"); Delete(r) { lib.change { it.copy(rules = it.rules - r) } } } }
    if (lib.state.rules.isNotEmpty()) Link("Use the rules now") { scope.launch { val n = withContext(Dispatchers.IO) { Series.sources().flatMap { Series.admit(it, Time.todayDate()) } }; said = if (n.isEmpty()) "Nothing new." else "Added: " + n.joinToString() } }
    if (said.isNotEmpty()) DText(said)
    val lose = remember(lib) { val g = Genres.selected(); val t = Time.todayDate()
        Series.losers(g.map { it.name }, g.map { Workflows.local.getInt("weight.${it.id}", 1).coerceAtLeast(0) }, List(28) { Workflows.genre(t.plusDays(it.toLong()))?.name }) }
    if (Genres.selected().size > 1 && Workflows.genre(Time.todayDate()) != null) { Head("Topics that lose against your rules"); DText("For the next 28 days, with your weekday choices, weights and the wildcard day.")
        if (lose.isEmpty()) DText("Each topic gets its share.") else { Bars(lose.map { (n, fair, real) -> Triple("$n · $real of $fair days", real / fair.coerceAtLeast(1).toFloat(), "") }); DText("To give a topic more days, change its weight or free a fixed weekday in Genres.") } }
}

@Composable
private fun Limits(lib: Library) {
    val s = lib.state
    Head("One creator"); DText("The largest part of the lessons of seven days that one creator can have.")
    Choices(listOf("No limit", "25 %", "34 %", "50 %"), if (s.share == 0) "No limit" else "${s.share} %") { c -> lib.change { it.copy(share = c.removeSuffix(" %").toIntOrNull() ?: 0) } }
    val week = remember(lib) { lib.done.filter { it.completedAt > Time.now() - 7 * 86_400_000L } }
    if (week.isNotEmpty()) Bars(week.groupBy { it.channel.ifBlank { "Other" } }.entries.sortedByDescending { it.value.size }.take(6).map { (n, l) -> Triple(n, l.size / week.size.toFloat(), "${l.size}") })
    DText("If only one creator has a new video, that creator still comes. Your own queue has no limit.")
    Head("Themes that upset you"); DText("These words count in all genres. The app looks at titles and summaries, so it can miss a theme.")
    DField("Words, with commas", s.themes, 300) { t -> lib.change { it.copy(themes = t) } }
    if (s.themes.isNotBlank()) { Fine("Lessons in seven days", s.themeMax, 0, 7) { n -> lib.change { it.copy(themeMax = n) } }
        val t = s.themes.split(',').map { it.trim().lowercase() }.filter { it.length > 2 }; DText("${week.count { v -> t.any { it in (v.title + " " + v.summary).lowercase() } }} in the last seven days.") }
    Head("Wildcard day"); DText("One day each week, the lesson comes from a genre that you did not choose. The genre changes each week.")
    val days = listOf("Off", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    Choices(days, days[s.wild]) { d -> lib.change { it.copy(wild = days.indexOf(d)) } }
    if (s.wild > 0) { val t = Time.todayDate(); val d = (0L..6L).map(t::plusDays).first { it.dayOfWeek.value == s.wild }; Series.wild(Genres.all(), Genres.selected().toSet(), d)?.let { DText("On $d: ${it.name}") } }
    if (s.moves.isNotEmpty()) Head("Genre changes that wait for you")
    s.moves.forEach { m -> val n = { id: String -> Genres.all().firstOrNull { it.id == id }?.name ?: id }
        CardBox { Text("${m.channel}: ${n(m.from)} → ${n(m.to)}"); Row { Link("Move it") { lib.change { it.copy(moves = it.moves - m, approved = it.approved - m.channel) }; Genres.reload() }; Link("Keep it in ${n(m.from)}") { lib.change { it.copy(moves = it.moves - m, approved = it.approved + (m.channel to m.from)) }; Genres.reload() } } } }
    if (s.moves.isEmpty()) DText("When the channel list moves one of your channels to a different genre, the app asks you here first.")
}

// ------------------------------------------------------------------ channels and playlists

@Composable
private fun Channels(lib: Library) {
    val scope = rememberCoroutineScope(); var v by remember { mutableIntStateOf(0) }; var busy by remember { mutableStateOf("") }
    val all = remember(v) { Series.sources() }; val today = Time.todayDate()
    if (all.isEmpty()) { DText("Follow a creator first: Desk → Creators."); return }
    val codes = listOf("en", "de", "es", "fr", "it", "nl", "pl", "pt", "ru", "tr", "ar", "hi", "ja", "ko", "zh")
    val lang = lib.state.lang.ifBlank { java.util.Locale.getDefault().language }
    val name = { c: String -> java.util.Locale(c).getDisplayLanguage(java.util.Locale.ENGLISH) }
    Head("Language of the captions"); Choices((listOf(java.util.Locale.getDefault().language) + codes).distinct().map(name), name(lang)) { n -> lib.change { it.copy(lang = codes.firstOrNull { c -> name(c) == n } ?: "") } }
    Link(busy.ifEmpty { "Check the channels" }, busy.isEmpty()) { scope.launch { withContext(Dispatchers.IO) { all.forEachIndexed { i, s -> busy = "Checking ${i + 1} of ${all.size}…"; s.recent.take(5).forEach { runCatching { Film.refresh(it.id, 86_400_000L) } } } }; busy = ""; v++ } }
    val info = remember(v) { Film.shelf.load() }
    val done = remember(lib) { lib.done }
    val fixes = remember(lib, v) { Series.corrections(done, all) }
    all.forEach { s ->
        val k = s.recent.mapNotNull { info[it.id] }.filter { it.checked > 0 }
        val here = k.filter { it.gone == 0L }; val with = here.count { i -> i.langs.any { it.startsWith(lang) } }
        val idle = s.recent.maxOf { it.day }.until(today, java.time.temporal.ChronoUnit.DAYS)
        CardBox {
            Text(s.name, style = MaterialTheme.typography.titleMedium)
            Text(buildList {
                add(if (k.isEmpty()) "Not checked yet" else if (with > 0) "Captions in ${name(lang)}: $with of ${here.size} checked videos" else "No captions in ${name(lang)} in ${here.size} checked videos")
                if (k.any { it.gone > 0 }) add("${k.count { it.gone > 0 }} videos are gone")
                add(if (s.fails > 0) "The last ${s.fails} refreshes failed" else "Last refresh ${s.last}")
                add(if (idle > 90) "No new video for $idle days" else "Last video ${idle} days ago")
            }.joinToString("\n"))
            s.recent.filter { it.notice }.take(3).forEach { u -> Text((if (Regex("(?i)syllabus|course update").containsMatchIn(u.title)) "Syllabus: " else if (Regex("(?i)correction|errata").containsMatchIn(u.title)) "Correction: " else "News: ") + u.title) }
            fixes.filter { it.second in s.recent }.forEach { (old, u) -> Text("You watched “${old.title}”. The creator published “${u.title}”."); Add("", listOf(YouTube.Candidate(u.id, u.title, s.name, 0))) }
            if (idle > 90 || s.held) { val t = s.topics()
                val near = all.filter { it.id != s.id && !it.held && it.recent.maxOf { u -> u.day } > today.minusDays(60) }.map { it to (it.topics() intersect t) }.filter { it.second.isNotEmpty() }.maxByOrNull { it.second.size }
                if (near != null) Text("Replacement: ${near.first.name}, also about ${near.second.joinToString()}") else Genres.genreOf(s.name)?.channels?.filter { c -> !Genres.matches(c.name, s.name) }?.take(3)?.let { l -> if (l.isNotEmpty()) Text("Other creators in the same genre: " + l.joinToString { it.name }) }
                Search("Find a new teacher for this subject", t.take(3).joinToString(" ")) }
        }
    }
}

@Composable
private fun Playlists(lib: Library) {
    val scope = rememberCoroutineScope(); var link by rememberSaveable { mutableStateOf("") }; var said by remember { mutableStateOf("") }
    val id = Regex("(?:list=|^)((?:PL|UU|OL|FL)[\\w-]{10,60})").find(link.trim())?.groupValues?.get(1)
    DText("Save the order of a public playlist on the day that you start. Later the app shows what changed. It reads the first 100 videos.")
    DField("Link of the playlist", link, 300) { link = it }
    BigButton("Join this course", enabled = id != null) { val p = id ?: return@BigButton; said = "Loading…"; scope.launch {
        val r = withContext(Dispatchers.IO) { runCatching { YouTube.playlist(p) }.getOrNull() }
        if (r == null || r.second.isEmpty()) said = "The app could not read this playlist." else { lib.change { s -> s.copy(lists = s.lists.filter { it.id != p } + Series.PlayList(p, r.first.ifBlank { "Playlist" }, Time.today(), r.second.map { Series.Item(it.id, it.title, it.channel, it.lengthSec) })) }; link = ""; said = "Saved ${r.second.size} videos." } } }
    if (said.isNotEmpty()) DText(said)
    lib.state.lists.forEach { l -> CardBox {
        Text(l.title, style = MaterialTheme.typography.titleMedium); DText("${l.items.size} videos on ${l.day}" + if (l.checked.isNotEmpty()) " · checked ${l.checked}" else "")
        val c = Series.listChanges(l); if (l.checked.isNotEmpty()) (c.ifEmpty { listOf("The order is the same.") }).take(12).forEach { Text(it) }
        Row { Link("Compare now") { said = "Comparing…"; scope.launch { val n = withContext(Dispatchers.IO) { Series.check(l) }; said = if (n == null) "No answer from YouTube." else ""; lib.change { it } } }
            if (c.isNotEmpty()) Link("Use the new order") { lib.change { s -> s.copy(lists = s.lists.map { if (it.id == l.id) it.copy(items = it.now, now = emptyList(), day = Time.today(), checked = "") else it }) } } }
        Link("Add all to the queue") { scope.launch { l.items.forEach { i -> Lessons.enqueueFound(YouTube.Candidate(i.id, i.title, i.channel, i.sec)) }; Workflows.local.edit().apply { l.items.forEach { putString("queue.${it.id}.project", l.title.take(60)) } }.apply(); said = "Added ${l.items.size} videos." } }
        Delete(l.id) { lib.change { s -> s.copy(lists = s.lists - l) } }
    } }
}

// ------------------------------------------------------------------ together

@Composable
private fun Together(lib: Library) {
    val scope = rememberCoroutineScope(); val s = lib.state
    var name by rememberSaveable { mutableStateOf("") }
    var topics by rememberSaveable { mutableStateOf("") }
    var other by remember { mutableStateOf<Series.Picks?>(null) }
    val mine = remember(lib) { lib.queue.take(60).map { Series.Item(it.id, it.title, it.channel, it.durationSec, it.id in s.must) } }
    Head("One queue for two people")
    DText("Mark the videos that you must see in Series, or here. The code has titles of your queue only. It has no history.")
    mine.take(12).forEach { i -> Tick(i.title, i.must) { on -> lib.change { it.copy(must = if (on) it.must + i.id else it.must - i.id) } } }
    DField("Your name", name, 30) { name = it }
    if (mine.isNotEmpty() && name.isNotBlank()) Send("Send my queue", "Lesson queue") { "LockedIn queue of $name\n" + Packs.wrap("queue", Series.Picks.serializer(), Series.Picks(name, emptyList(), mine)) }
    Receive("Code of the other person") { p -> val r = Packs.read(p, "queue", Series.Picks.serializer()) ?: Packs.read(p, "family", Series.Picks.serializer())
        if (r == null) "This code is for a different page." else { if (p.kind == "queue") other = r else lib.change { x -> x.copy(family = x.family.filter { it.name != r.name } + r) }; null } }
    other?.let { o -> val all = Series.merge(mine, o.videos)
        CardBox { Head("${o.name} and you: ${all.size} videos"); DText("★ = one of you must see it. These come first."); all.forEach { Text((if (it.must) "★ " else "") + it.title) }
            Link("Use this queue") { scope.launch { all.forEach { Lessons.enqueueFound(YouTube.Candidate(it.id, it.title, it.channel, it.sec)) }; lib.change { x -> x.copy(must = x.must + all.filter { it.must }.map { it.id }) }; QueuePlan.reorder(all.map { it.id }); other = null } } } }
    Head("Family interests")
    DText("Each person sends topics. The app suggests lessons for them. Nobody sees what the others watched.")
    DField("Topics that I like, with commas", topics, 200) { topics = it }
    if (topics.isNotBlank() && name.isNotBlank()) Send("Send my topics", "Family topics") { "LockedIn topics of $name\n" + Packs.wrap("family", Series.Picks.serializer(), Series.Picks(name, topics.split(',').map { it.trim() }.filter { it.isNotEmpty() }, emptyList())) }
    s.family.forEach { f -> CardBox { Text(f.name, style = MaterialTheme.typography.titleMedium); f.topics.forEach { t -> Search("Lessons about $t", t, lib.all.map { it.id }.toSet()) }; Delete(f.name, "Remove") { lib.change { it.copy(family = it.family - f) } } } }
}
