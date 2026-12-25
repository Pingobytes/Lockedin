package com.lockedin.morning.ui.film

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lockedin.morning.App
import com.lockedin.morning.core.SoundPrint
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.VoiceClip
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.Toon
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.ease.Parts
import com.lockedin.morning.learn.film.Film
import com.lockedin.morning.learn.film.Skips
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.lock.PlayerState
import com.lockedin.morning.ui.lock.YouTubePlayer
import com.lockedin.morning.ui.main.*
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Keeps how the video looked today. The next visit compares it. */
internal fun leaveFilm(f: FilmState, sec: Int, title: String, channel: String) {
    val lines = f.lines; val day = Time.today()
    if (sec <= 0 || com.lockedin.morning.learn.Toons.isToon(f.id) || com.lockedin.morning.core.Practice.on) return
    App.scope.launch(Dispatchers.IO) { runCatching { Film.put(f.id) { it.copy(title = title.ifBlank { it.title }, channel = channel.ifBlank { it.channel }, sight = Film.sight(day, sec, it.chapters, lines)) } } }
}

/** Before the video starts: what is different since the last time. */
@Composable
internal fun FilmIntro(id: String) {
    val l by produceState(emptyList<String>(), id) {
        value = withContext(Dispatchers.IO) { runCatching {
            val old = Film.info(id).sight ?: return@runCatching emptyList()
            val n = Film.refresh(id, 86_400_000L)
            Film.changes(old, Film.sight(Time.today(), n.sec, n.chapters, Film.captions(id)))
        }.getOrDefault(emptyList()) }
    }
    val day = remember(id) { Film.info(id).sight?.day }
    FirstLook(id)
    com.lockedin.morning.ui.main.DataLine(id)
    if (l.isNotEmpty()) CardBox { Head("Changed since you watched it on $day"); l.forEach { Text(it) } }
}

/** Plays only the part of the video that shows the answer of a question. */
@Composable
internal fun Replay(video: String, at: String) {
    val from = remember(at) { Workflows.cues("[${at.trim('[', ']')}] x").firstOrNull()?.sec } ?: return
    if (video.isBlank() || com.lockedin.morning.learn.Recall.isStudy(video)) return
    var open by remember(video, at) { mutableStateOf(false) }
    val range = remember(video, from) { val c = Film.captions(video); val start = c.lastOrNull { it.sec <= from }?.sec ?: from
        // The part ends with the first full sentence after 12 seconds, and never later than 45 seconds.
        val end = c.firstOrNull { it.sec >= start + 12 && c.getOrNull(c.indexOf(it) - 1)?.text?.trim()?.lastOrNull() in listOf('.', '?', '!') }?.sec ?: (start + 30)
        start to minOf(end, start + 45) }
    Link(if (open) "Close the video" else "Show it in the video · ${Time.clock(range.first)}–${Time.clock(range.second)}") { open = !open }
    if (!open) return
    val s = remember(video, range) { PlayerState(range.second, range.first).apply { replay = true } }
    LaunchedEffect(s) { snapshotFlow { s.current }.collect { if (it >= range.second && s.playing) s.pause() } }
    YouTubePlayer(video, s, Modifier.fillMaxWidth().aspectRatio(if (com.lockedin.morning.learn.Toons.isToon(video)) 1f else 16f / 9f).clip(RoundedCornerShape(14.dp)))
    Row { Link(if (s.playing) "Pause" else "Play") { s.toggle() }; Link("From the start of this part") { s.seek(range.first.toDouble()); s.play() } }
}

@Composable
internal fun FilmDesk() {
    var tab by rememberSaveable { mutableStateOf("Questions") }
    Choices(listOf("Questions", "Label the picture", "Videos", "Corrections", "My own videos", "Scene check"), tab) { tab = it }
    when (tab) {
        "Questions" -> Questions()
        "Label the picture" -> LabelGame()
        "Videos" -> Videos()
        "Corrections" -> Corrections()
        "My own videos" -> OwnVideos()
        else -> SceneCheck()
    }
}

@Composable
private fun Questions() {
    val h = hold(Film.asks); val ctx = LocalContext.current
    val v = remember { VoiceClip(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { v.quiet() } }
    val open = h.v.filter { !it.done }
    DText(if (h.v.isEmpty()) "Tap ● Ask in the player and say your question. The video goes on. Your question waits here." else "${open.size} open questions")
    (open + h.v.filter { it.done }).forEach { q -> key(q.video, q.sec, q.voice) {
        fun change(n: Film.Ask) = h.set(h.v.map { if (it == q) n else it })
        CardBox {
            Text("${q.title} · ${Time.clock(q.sec)}", style = MaterialTheme.typography.titleMedium)
            Row { Link("▶ Hear the question") { v.play(q.voice) }; Link(if (q.done) "Open again" else "Answered") { change(q.copy(done = !q.done)) } }
            DField("The question or its answer in words", q.text, 600) { change(q.copy(text = it)) }
            Replay(q.video, Time.clock(q.sec))
            Delete(q.voice) { VoiceClip.delete(ctx, q.voice); h.set(h.v - q) }
        }
    } }
}

/** Hides the labels that the learner did not name yet, and puts a number there. */
private class Mask(val pen: Toon.Pen, val solved: Set<String>, val order: List<String>) : Toon.Pen {
    override fun shape(lines: List<FloatArray>, closed: Boolean, width: Float, top: Int, low: Int, y0: Float, y1: Float, a: Float) = pen.shape(lines, closed, width, top, low, y0, y1, a)
    override fun words(t: String, x: Float, y: Float, size: Float, turn: Float, color: Int, a: Float, align: Int) { val i = order.indexOf(t.trim()); pen.words(if (i < 0 || t.trim() in solved) t else "?${i + 1}", x, y, size, if (i < 0) turn else 0f, color, a, align) }
}

@Composable
private fun LabelGame() {
    val all = allToons()
    val fit = remember(all) { all.map { l -> l to l.says.flatMap { Parts.of(l, it.at + it.ms - 60) }.map { it.name }.filter { n -> n.any(Char::isLetter) }.distinct() }.filter { it.second.size >= 3 } }
    if (fit.isEmpty()) { DText("Loading the drawn lessons…"); return }
    var id by rememberSaveable { mutableStateOf("") }
    val pick = fit.firstOrNull { it.first.id == id }
    if (pick == null) { DText("The picture moves. When a part gets its place, you name it."); fit.forEach { (l, n) -> DLink(l.title, "${n.size} labels") { id = l.id } }; return }
    val (l, names) = pick
    var t by remember(id) { mutableLongStateOf(0L) }
    var solved by remember(id) { mutableStateOf(emptySet<String>()) }
    var wrong by remember(id) { mutableIntStateOf(0) }; var said by remember(id) { mutableStateOf("") }
    val now = remember(t / 200, solved) { Parts.of(l, t).firstOrNull { it.name in names && it.name !in solved } }
    LaunchedEffect(id, now, t >= l.ms) { while (now == null && t < l.ms) { delay(40); t = (t + 40).coerceAtMost(l.ms) } }
    Link("Other lessons") { id = "" }
    PenPicture(l.top, l.low, Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H).clip(RoundedCornerShape(20.dp))) { p -> Toon.draw(l, t, Mask(p, solved, names)) }
    Text(l.says.getOrNull(l.step(t))?.text.orEmpty().let { s -> names.filter { it !in solved }.fold(s) { a, n -> a.replace(n, "…", true) } })
    if (now != null) {
        Head("What is ?${names.indexOf(now.name) + 1}")
        val o = remember(now) { (names.filter { it != now.name }.shuffled().take(3) + now.name).shuffled() }
        Choices(o, "") { c -> if (c == now.name) { solved = solved + c; said = "Right." } else { wrong++; said = "No. Look at the place and the shape." } }
        if (said.isNotEmpty()) DText(said)
    } else if (t >= l.ms) { DText("${solved.size} labels named, $wrong wrong tries."); BigButton("Again") { t = 0; solved = emptySet(); wrong = 0; said = "" } }
}

@Composable
private fun Videos() {
    var v by remember { mutableIntStateOf(0) }
    val l = remember(v) { Film.shelf.load().values.sortedByDescending { it.checked } }
    val scope = rememberCoroutineScope(); var said by remember { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf("") }
    DText("The app keeps chapters, caption languages and changes for the videos that you open.")
    if (said.isNotEmpty()) DText(said)
    l.take(60).forEach { i ->
        DLink(i.title.ifBlank { i.id }, listOf(i.channel, if (i.gone > 0) "gone" else "", "${i.parts.size} chapters", when (i.auto) { true -> "machine captions"; false -> "captions by a person"; null -> "no captions known" }).filter { it.isNotBlank() }.joinToString(" · ")) { open = if (open == i.id) "" else i.id }
        if (open == i.id) CardBox {
            i.parts.forEachIndexed { k, c -> val lines = remember(i.id) { Film.captions(i.id) }; Text("${Time.clock(c.sec)} ${c.title}"); Film.goal(i.parts, k, lines, i.sec).takeIf { it.isNotBlank() }?.let { Text(it, color = extra.muted) } }
            if (i.langs.isNotEmpty()) Text("Captions: " + i.langs.joinToString { java.util.Locale(it).displayLanguage })
            Link("Look for changes now") { said = "Looking…"; scope.launch { val old = i.sight; val n = withContext(Dispatchers.IO) { Film.refresh(i.id, 0) }; val c = if (old == null) emptyList() else withContext(Dispatchers.IO) { Film.changes(old, Film.sight(Time.today(), n.sec, n.chapters, Film.captions(i.id))) }
                said = when { n.checked == i.checked -> "The app could not reach YouTube."; n.gone > 0 -> "This video is gone."; old == null -> "Watch it one time first. Then the app can compare."; c.isEmpty() -> "No change since ${old.day}."; else -> c.joinToString(" ") }; v++ } }
        }
    }
}

@Composable
private fun Corrections() {
    val h = hold(Film.fixes)
    var ch by rememberSaveable { mutableStateOf("") }; var a by rememberSaveable { mutableStateOf("") }; var b by rememberSaveable { mutableStateOf("") }
    DText("One correction changes the captions of all videos of a channel. It also changes the reading copy.")
    val names = remember { (Film.shelf.load().values.map { it.channel } + h.v.keys).filter { it.isNotBlank() }.distinct().take(20) }
    Choices(names, ch) { ch = it }
    DField("Channel or course", ch, 80) { ch = it }; DField("Wrong text", a, 60) { a = it }; DField("Right text", b, 60) { b = it }
    BigButton("Save the correction", enabled = ch.isNotBlank() && a.isNotBlank() && b.isNotBlank()) { h.set(h.v + (ch to (h.v[ch].orEmpty() + (a.trim() to b.trim())))); a = ""; b = "" }
    h.v.forEach { (c, m) -> if (m.isNotEmpty()) { Head(c); m.forEach { (x, y) -> Row { Text("$x → $y", Modifier.weight(1f)); Delete("$c$x") { h.set(h.v + (c to (m - x))) } } } } }
}

@Composable
private fun OwnVideos() {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val h = hold(Skips.shelf)
    var series by rememberSaveable { mutableStateOf("") }; var open by rememberSaveable { mutableStateOf("") }; var said by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { l ->
        val now = l.map { u -> runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = runCatching { ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } }.getOrNull() ?: "Video"
            Skips.Own(u.toString(), name.substringBeforeLast('.'), series.ifBlank { "My videos" }) }
        h.set((h.v + now).distinctBy { it.uri }.takeLast(200))
    }
    DText("Videos on this phone, for example your own recordings of a course. The app plays them and jumps over the same introduction each time.")
    DField("Course name for the next videos", series, 60) { series = it }
    BigButton("Add videos from this phone") { pick.launch(arrayOf("video/*")) }
    if (said.isNotEmpty()) DText(said)
    h.v.groupBy { it.series }.forEach { (name, list) ->
        Head(name)
        if (list.size >= 2) Link("Find the introduction that repeats") {
            said = "Listening to ${list.size} videos…"
            scope.launch {
                val prints = withContext(Dispatchers.IO) { list.take(12).map { o -> o to runCatching { SoundPrint.read(ctx, Uri.parse(o.uri)) }.getOrDefault(FloatArray(0)) } }
                val found = withContext(Dispatchers.Default) { Skips.find(prints) }
                h.set(h.v.map { o -> found[o.uri]?.let { o.copy(from = it.first, to = it.second) } ?: o })
                said = if (found.isEmpty()) "No introduction of 4 seconds or more repeats. You can mark it by hand." else "Found in ${found.size} videos."
            }
        }
        list.forEach { o -> key(o.uri) {
            DLink(o.name, if (o.to > o.from) "Skips ${Time.clock(o.from)}–${Time.clock(o.to)}" else "No skip") { open = if (open == o.uri) "" else o.uri }
            if (open == o.uri) CardBox {
                OwnPlayer(o)
                Fine("Skip from", o.from, 0, 600, " s") { n -> h.set(h.v.map { if (it.uri == o.uri) it.copy(from = n) else it }) }
                Fine("Skip to", o.to, 0, 900, " s") { n -> h.set(h.v.map { if (it.uri == o.uri) it.copy(to = n) else it }) }
                Link("Use this skip for all videos of $name") { h.set(h.v.map { if (it.series == name) it.copy(from = o.from, to = o.to) else it }) }
                Delete(o.uri, "Remove from this list") { h.set(h.v.filter { it.uri != o.uri }) }
            }
        } }
    }
}

@Composable
private fun OwnPlayer(o: Skips.Own) {
    var view by remember { mutableStateOf<VideoView?>(null) }
    var at by remember { mutableIntStateOf(0) }; var all by remember { mutableIntStateOf(0) }; var error by remember { mutableStateOf(false) }; var jumped by remember { mutableStateOf(false) }
    if (error) { DText("This video is not on this phone or has a format that Android cannot play. Your notes stay."); return }
    AndroidView({ VideoView(it).apply { setOnErrorListener { _, _, _ -> error = true; true }; setOnPreparedListener { p -> all = p.duration / 1000; seekTo(1) }; setVideoURI(Uri.parse(o.uri)); view = this } }, Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black))
    DisposableEffect(Unit) { onDispose { view?.stopPlayback() } }
    LaunchedEffect(view, o.from, o.to) { while (true) { delay(250); val v = view ?: continue; at = v.currentPosition / 1000; if (v.isPlaying && Skips.inside(o, at) && !jumped) { v.seekTo(o.to * 1000); jumped = true } else if (at < o.from) jumped = false } }
    Row { Link("Play or pause") { view?.let { if (it.isPlaying) it.pause() else it.start() } }; Link("−10 s") { view?.let { it.seekTo((it.currentPosition - 10_000).coerceAtLeast(0)) } }; Link("+10 s") { view?.let { it.seekTo(it.currentPosition + 10_000) } }; Text("${Time.clock(at)} / ${Time.clock(all)}") }
    if (jumped) Link("Watch the introduction") { view?.seekTo(o.from * 1000) }
}

/** Draws all lessons again and compares them with the pictures of the version before. */
@Composable
private fun SceneCheck() {
    val ctx = LocalContext.current; val all = allToons(); val paint = rememberScenePrint(); val scope = rememberCoroutineScope()
    val file = remember { java.io.File(ctx.applicationContext.filesDir, "scenes.txt") }
    var bad by remember { mutableStateOf<List<Pair<Toon.Lesson, Int>>?>(null) }; var part by remember { mutableIntStateOf(-1) }; var mark by remember { mutableStateOf("") }
    val version = remember { ctx.packageManager.getPackageInfo(ctx.packageName, 0).let { if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt() else @Suppress("DEPRECATION") it.versionCode } }
    DText("A new version of the app can change how a lesson looks. This check draws each lesson at three moments and compares it with the saved pictures.")
    fun run(keep: Boolean) = scope.launch {
        val old = withContext(Dispatchers.IO) { if (file.exists()) Skips.prints(file.readText()) else emptyMap() }
        val new = LinkedHashMap<String, IntArray>(); val out = mutableListOf<Pair<Toon.Lesson, Int>>()
        all.forEachIndexed { i, l -> part = i; val p = paint(l); new[l.id] = p; old[l.id]?.let { o -> val d = Skips.apart(o, p); if (d >= 4) out += l to d }; delay(1) }
        part = -1; bad = out
        if (old.isEmpty() || keep) { withContext(Dispatchers.IO) { file.writeText(Skips.text(version, new)) }; mark = "These pictures are now the reference (version $version)." } else mark = "Compared with version ${withContext(Dispatchers.IO) { file.readText().lineSequence().first() }}."
    }
    BigButton(if (part >= 0) "Checking ${part + 1} of ${all.size}" else "Check all scenes", enabled = part < 0 && all.isNotEmpty()) { run(false) }
    if (mark.isNotEmpty()) DText(mark)
    bad?.let { l -> DText(if (l.isEmpty()) "No scene looks different." else "${l.size} scenes look different.")
        l.forEach { (t, d) -> Head("${t.title} · $d% different"); ToonPicture(t, Modifier.fillMaxWidth(.6f).aspectRatio(Toon.W / Toon.H).clip(RoundedCornerShape(14.dp))) }
        if (l.isNotEmpty()) Link("All is good. Use the new pictures as the reference") { run(true) } }
}
