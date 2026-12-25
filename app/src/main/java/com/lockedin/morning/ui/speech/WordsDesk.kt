package com.lockedin.morning.ui.speech

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lockedin.morning.core.Mic
import com.lockedin.morning.learn.Atlas
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.puzzle.Pt
import com.lockedin.morning.learn.speech.Words
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.main.Voice
import com.lockedin.morning.ui.puzzle.Verdict
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.extra
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val paper = Color(0xfffff8e9)
private val ink = Color(0xff25324a)
private val red = Color(0xffd9583b)
private val groups = listOf(Color(0xff2f6fb5), Color(0xffc24b63), Color(0xff2f8a68))

@Composable
internal fun WordsDesk(tab: String) {
    val s = hold(Words.shelf)
    when (tab) {
        "Sounds" -> SoundPairs(s)
        "Gender" -> Gender(s)
        "Time line" -> TimeLine()
        "Pauses" -> Pauses()
        "Strokes" -> Strokes()
        "Expressions" -> Expressions(s)
        "Gestures" -> Gestures()
        else -> Avoided(s)
    }
}

@Composable
private fun SoundPairs(s: Held<Words.Book>) {
    val ctx = LocalContext.current
    val voice = remember { Voice(ctx) }
    DisposableEffect(Unit) { onDispose { voice.close() } }
    var lang by rememberSaveable { mutableStateOf("en") }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    Choices(listOf("English", "Spanish", "French", "German"), mapOf("en" to "English", "es" to "Spanish", "fr" to "French", "de" to "German")[lang]!!) { lang = mapOf("English" to "en", "Spanish" to "es", "French" to "fr", "German" to "de")[it]!! }
    key(lang, turn) {
        val r = remember { Random(System.nanoTime()) }
        val set = remember { Words.next(s.v.sounds, lang, r) }
        val pair = remember { set.pairs.random(r) }
        val first = remember { r.nextBoolean() }
        val word = if (first) pair.first else pair.second
        var pick by remember { mutableStateOf<Boolean?>(null) }
        DText("Listen. Which word do you hear? The sounds that you confuse most come back more often.")
        BigButton(if (voice.saying) "…" else "Play the word") { voice.say(word, lang, slow = false) }
        if (voice.problem.isNotEmpty()) DText(voice.problem)
        if (pick == null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(pair.first to true, pair.second to false).forEach { (w, f) -> BigButton(w, Modifier.weight(1f)) { pick = f; val o = s.v.sounds[set.name] ?: listOf(0, 0); val ok = f == first; s.edit { copy(sounds = sounds + (set.name to if (ok) listOf(o[0] + 1, o[1]) else listOf(o[0], o[1] + 1))) } } }
        } else {
            Verdict(pick == first, "It was “$word”.")
            Row { Link("Hear ${pair.first}") { voice.say(pair.first, lang, slow = true) }; Link("Hear ${pair.second}") { voice.say(pair.second, lang, slow = true) } }
            BigButton("Next") { turn++ }
        }
    }
    s.v.sounds.filterValues { it[1] > 0 }.entries.sortedByDescending { it.value[1] }.take(4).forEach { (k, v) -> DText("$k · ${v[1]} mistakes in ${v[0] + v[1]}") }
}

@Composable
private fun Gender(s: Held<Words.Book>) {
    var lang by rememberSaveable { mutableStateOf("German") }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    Choices(Words.GENDER.keys.toList(), lang) { lang = it }
    key(lang, turn) {
        val (names, nouns) = Words.GENDER.getValue(lang)
        val words = remember { nouns.sortedByDescending { n -> s.v.gender["$lang ${n.word}"]?.get(1) ?: 0 }.take(4).filter { (s.v.gender["$lang ${it.word}"]?.get(1) ?: 0) > 0 }.let { hard -> hard + (nouns - hard.toSet()).shuffled().take(8 - hard.size) }.shuffled() }
        var at by remember { mutableIntStateOf(0) }
        var placed by remember { mutableStateOf(emptyMap<Int, List<Pair<String, Boolean>>>()) }
        var wrong by remember { mutableStateOf("") }
        val n = words.getOrNull(at)
        if (n != null) { DText("Where does this noun belong? Tap a group."); Text(n.word, style = MaterialTheme.typography.displaySmall) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            names.forEachIndexed { i, g ->
                com.lockedin.morning.ui.theme.AppCard(Modifier.weight(1f).heightIn(min = 190.dp), color = groups[i].copy(alpha = .16f), padding = PaddingValues(12.dp), onClick = {
                    if (n == null) return@AppCard
                    val ok = i == n.group
                    val k = "$lang ${n.word}"
                    val o = s.v.gender[k] ?: listOf(0, 0)
                    s.edit { copy(gender = gender + (k to if (ok) listOf(o[0] + 1, (o[1] - 1).coerceAtLeast(0)) else listOf(o[0], o[1] + 1))) }
                    placed = placed + (n.group to placed[n.group].orEmpty() + (n.word to ok))
                    wrong = if (ok) "" else "${names[n.group]} ${n.word}, not ${names[i]}"
                    at++
                }) {
                    Text(g, style = MaterialTheme.typography.headlineSmall, color = groups[i])
                    placed[i].orEmpty().forEach { (w, ok) -> Text((if (ok) "" else "↻ ") + w) }
                }
            }
        }
        if (wrong.isNotEmpty()) DText("The word went to its own group: $wrong.")
        if (n == null) BigButton("New words") { turn++ }
    }
}

@Composable
private fun TimeLine() {
    var event by rememberSaveable { mutableIntStateOf(0) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val e = Words.EVENTS[event]
    DText("Move the event along the time line. The verb changes with it.")
    CardBox { Text(Words.say(e, at), style = MaterialTheme.typography.headlineSmall); Text(Words.TENSES.getValue(at), color = MaterialTheme.colorScheme.primary) }
    val m = rememberTextMeasurer()
    val c = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = "Time line. The event is at: ${Words.TENSES[at]}" }.pointerInput(Unit) { detectDragGestures { ch, _ -> ch.consume(); at = (ch.position.x / size.width * 5 - .5f).roundToInt().coerceIn(0, 4) - 2 } }.pointerInput(Unit) { detectTapGestures { at = (it.x / size.width * 5).toInt().coerceIn(0, 4) - 2 } }) {
        val y = size.height * .42f
        drawLine(c.outline, Offset(12f, y), Offset(size.width - 12f, y), 6f, StrokeCap.Round)
        for (i in 0..4) { val x = size.width * (i + .5f) / 5; drawLine(c.outline, Offset(x, y - 14), Offset(x, y + 14), 5f); label(m, listOf("before\nthe past", "yesterday", "now", "tomorrow", "before\nFriday")[i], Offset(x, y + 34.dp.toPx()), c.onBackground) }
        drawCircle(c.primary, 13.dp.toPx(), Offset(size.width * (at + 2.5f) / 5, y))
    }
    Slider(at.toFloat(), { at = it.roundToInt() }, valueRange = -2f..2f, steps = 3)
    BigButton("Another event") { event = (event + 1) % Words.EVENTS.size }
}

@Composable
private fun Pauses() {
    val ctx = LocalContext.current
    val mic = remember { Mic(ctx) }
    var text by rememberSaveable { mutableStateOf("When the rain stopped, we opened the door. The street was quiet, but the river was loud: it carried branches, leaves and one red boat.") }
    var on by remember { mutableStateOf(false) }
    val levels = remember { mutableStateListOf<Float>() }
    var error by remember { mutableStateOf("") }
    DisposableEffect(Unit) { onDispose { mic.stop() } }
    fun begin() {
        levels.clear(); error = ""; on = true
        val ui = android.os.Handler(android.os.Looper.getMainLooper())
        mic.start({ a -> val l = Mic.level(a); ui.post { levels += l }; levels.size < 2400 }) { why -> ui.post { on = false; if (why != null) error = why } }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) begin() else error = "Allow the microphone to measure your pauses." }
    DField("Text to read aloud", text, 1500) { text = it; levels.clear() }
    BigButton(if (on) "Stop" else "Read aloud") { if (on) mic.stop() else if (ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) begin() else ask.launch(android.Manifest.permission.RECORD_AUDIO) }
    DText("The app keeps only the loudness, in memory. It saves no sound.")
    if (error.isNotEmpty()) DText(error)
    if (on) DText("Listening · ${levels.size / 20} s")
    if (on || levels.size < 40) return
    val l = levels.toList()
    val pauses = remember(l) { Words.pauses(l) }
    val limit = maxOf(.004f, l.sorted()[l.size * 9 / 10] * .14f)
    val start = l.indexOfFirst { it > limit } * .05
    val end = l.indexOfLast { it > limit } * .05
    val (fits, more) = remember(l, text) { Words.align(Words.stops(text), pauses, start, end) }
    val c = MaterialTheme.colorScheme
    val good = extra.success
    Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "Loudness with ${pauses.size} pauses" }) {
        val top = l.max().coerceAtLeast(.01f)
        val w = size.width / l.size
        pauses.forEach { p -> drawRect((if (p in more) c.error else good).copy(alpha = .3f), Offset((p.from / .05 * w).toFloat(), 0f), Size(((p.to - p.from) / .05 * w).toFloat(), size.height)) }
        l.forEachIndexed { i, v -> val h = v / top * size.height; drawLine(c.primary, Offset(i * w, (size.height - h) / 2), Offset(i * w, (size.height + h) / 2), maxOf(1f, w)) }
    }
    fits.forEach { f -> DText((if (f.pause != null) "✓ " else "○ ") + "${f.stop.word}${f.stop.mark} " + (f.pause?.let { "pause of %.1f s".format(it.to - it.from) } ?: "no pause here")) }
    if (more.isNotEmpty()) DText("${more.size} ${if (more.size == 1) "pause has" else "pauses have"} no punctuation mark near it. The red areas show them.")
    DText("The app estimates the place in the text from your speaking time. It does not recognise words.")
}

@Composable
private fun Strokes() {
    var at by rememberSaveable { mutableIntStateOf(0) }
    val c = Words.SIGNS[at]
    Choices(Words.SIGNS.map { it.sign }, c.sign) { x -> at = Words.SIGNS.indexOfFirst { it.sign == x } }
    key(at) {
        var done by remember { mutableIntStateOf(0) }
        var fault by remember { mutableStateOf(Words.Fault.None) }
        var faults by remember { mutableIntStateOf(0) }
        val line = remember { mutableStateListOf<Offset>() }
        val m = rememberTextMeasurer()
        Text("${c.sign} · ${c.means}", style = MaterialTheme.typography.headlineSmall)
        DText(if (done == c.strokes.size) (if (faults == 0) "All strokes were right the first time." else "Finished with $faults corrections.") else "Draw stroke ${done + 1} of ${c.strokes.size}.")
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.large).background(paper).semantics { contentDescription = "Writing area for ${c.sign}" }.pointerInput(Unit) {
            detectDragGestures(onDragStart = { line.clear(); line += it }, onDragEnd = {
                if (done < c.strokes.size && line.size > 1) { fault = Words.stroke(c, done, line.map { Pt(it.x * 100.0 / size.width, it.y * 100.0 / size.height) }); if (fault == Words.Fault.None) done++ else faults++ }
                line.clear()
            }) { ch, _ -> ch.consume(); line += ch.position }
        }) {
            val k = size.width / 100
            drawLine(ink.copy(alpha = .15f), Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2f)
            drawLine(ink.copy(alpha = .15f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2f)
            fun path(l: List<Pt>) = Path().apply { moveTo(l[0].x.toFloat() * k, l[0].y.toFloat() * k); l.drop(1).forEach { lineTo(it.x.toFloat() * k, it.y.toFloat() * k) } }
            c.strokes.forEachIndexed { i, l ->
                drawPath(path(l), if (i < done) ink else ink.copy(alpha = .08f), style = Stroke(11.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                if (i < done || i == done && faults > 1) { val s = Offset(l[0].x.toFloat() * k, l[0].y.toFloat() * k); val e = Offset(l[1].x.toFloat() * k, l[1].y.toFloat() * k); val d = (e - s) / (e - s).getDistance(); drawCircle(red, 10.dp.toPx(), s); label(m, "${i + 1}", s, Color.White, 12, true); drawLine(red, s, s + d * 30.dp.toPx(), 4f); val n = Offset(-d.y, d.x); val tip = s + d * 34.dp.toPx(); drawLine(red, tip, tip - d * 14f + n * 9f, 4f); drawLine(red, tip, tip - d * 14f - n * 9f, 4f) }
            }
            for (i in 1 until line.size) drawLine(red, line[i - 1], line[i], 12f, StrokeCap.Round)
        }
        if (fault != Words.Fault.None) DText(when (fault) { Words.Fault.Direction -> "The place is right, but you started at the wrong end."; Words.Fault.Order -> "This stroke comes later."; else -> "This does not look like stroke ${done + 1}. Look at the pale shape." })
        if (done == c.strokes.size) BigButton("Next character") { at = (at + 1) % Words.SIGNS.size }
    }
}

@Composable
private fun Expressions(s: Held<Words.Book>) {
    var phrase by rememberSaveable { mutableStateOf("") }
    var means by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("") }
    var place by rememberSaveable { mutableStateOf("") }
    var spot by remember { mutableStateOf<Offset?>(null) }
    var open by remember { mutableStateOf<Words.Regional?>(null) }
    val world by produceState<Atlas.World?>(null) { value = withContext(Dispatchers.Default) { Atlas.world() } }
    val c = MaterialTheme.colorScheme
    DText("Add an expression from a video, a book or a person. Tap the map where people say it. Tap a dot to read it.")
    val w = world
    val frame = remember(w) { w?.let { Atlas.frame(it.lands.flatMap { l -> l.rings }) } }
    if (w == null || frame == null) DText("The map loads…")
    else {
        val paths = remember(w) { w.lands.flatMap { it.rings }.map { r -> Path().apply { moveTo(r[0], r[1]); for (i in 2 until r.size step 2) lineTo(r[i], r[i + 1]); close() } } }
        val wide = frame[2] - frame[0]
        val high = frame[3] - frame[1]
        Canvas(Modifier.fillMaxWidth().aspectRatio(wide / high).clip(MaterialTheme.shapes.medium).background(c.surfaceContainerHighest).semantics { contentDescription = "World map with ${s.v.regional.size} expressions" }.pointerInput(Unit) {
            detectTapGestures { o ->
                val p = Offset(o.x / size.width, o.y / size.height)
                val near = s.v.regional.minByOrNull { (Offset(it.x, it.y) - p).getDistance() }?.takeIf { (Offset(it.x, it.y) - p).getDistance() < .035f }
                if (near != null) { open = near; spot = null } else { spot = p; open = null }
            }
        }) {
            val k = size.width / wide
            drawContext.canvas.save(); drawContext.canvas.scale(k, k); drawContext.canvas.translate(-frame[0], -frame[1])
            paths.forEach { drawPath(it, c.onSurface.copy(alpha = .28f)) }
            drawContext.canvas.restore()
            s.v.regional.forEach { drawCircle(if (it == open) red else c.primary, 6.dp.toPx(), Offset(it.x * size.width, it.y * size.height)) }
            spot?.let { drawCircle(red, 8.dp.toPx(), Offset(it.x * size.width, it.y * size.height), style = Stroke(5f)) }
        }
    }
    open?.let { o -> CardBox { Text(o.phrase, style = MaterialTheme.typography.titleLarge); DText("${o.means}\n${o.place} · from: ${o.source}"); Delete(o) { s.edit { copy(regional = regional - o) }; open = null } } }
    spot?.let { p ->
        DField("Expression", phrase, 120) { phrase = it }
        DField("What it means", means, 200) { means = it }
        DField("Place", place, 60) { place = it }
        DField("Where did you find it?", source, 120) { source = it }
        BigButton("Put it on the map", enabled = phrase.isNotBlank() && source.isNotBlank()) { s.edit { copy(regional = regional + Words.Regional(phrase.trim(), means.trim(), source.trim(), p.x, p.y, place.trim())) }; phrase = ""; means = ""; spot = null }
    }
}

@Composable
private fun Gestures() {
    var clip by rememberSaveable { mutableStateOf("") }
    var guess by rememberSaveable { mutableStateOf("") }
    var clues by rememberSaveable { mutableStateOf("") }
    var sound by rememberSaveable { mutableStateOf(false) }
    var real by rememberSaveable { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u: Uri? -> if (u != null) { clip = u.toString(); guess = ""; clues = ""; sound = false; real = "" } }
    DText("Choose a short clip of two people who talk. It plays without sound. Use only the hands, faces and bodies to follow it.")
    BigButton(if (clip.isEmpty()) "Choose a clip" else "Choose another clip") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
    if (clip.isEmpty()) return
    var turn by remember { mutableIntStateOf(0) }
    key(clip, sound, turn) { AndroidView({ c -> VideoView(c).apply { setVideoURI(Uri.parse(clip)); setOnPreparedListener { p -> val v = if (sound) 1f else 0f; p.setVolume(v, v); start() } } }, Modifier.fillMaxWidth().heightIn(max = 420.dp)) }
    Link("Play again") { turn++ }
    if (!sound) {
        DField("What happens in this conversation?", guess, 600) { guess = it }
        DField("Which gestures told you that?", clues, 600) { clues = it }
        BigButton("Now play it with sound", enabled = guess.isNotBlank() && clues.isNotBlank()) { sound = true }
    } else { DText("Your guess · $guess\nGestures · $clues"); DField("What did they really say? Which gesture did you read wrongly?", real, 600) { real = it } }
}

@Composable
private fun Avoided(s: Held<Words.Book>) {
    val texts = remember { Workflows.local.all.filterKeys { it.startsWith("lang.entry.") || it == "lang.formal" || it == "lang.casual" }.values.map { it.toString() } }
    var extraText by rememberSaveable { mutableStateOf("") }
    var ask by remember { mutableStateOf<Words.Structure?>(null) }
    val all = texts + extraText
    val words = all.sumOf { t -> t.split(Regex("\\s+")).count { it.isNotBlank() } }
    DText("English structures in your diary and in the text below. A structure that you recognise but never use is a good next goal.")
    DField("More of your own text", extraText, 20000) { extraText = it }
    DText("$words words" + if (words < 150) ". Write at least 150 words for a fair result." else "")
    val uses = Words.uses(all, s.v.known)
    Words.avoided(uses, words).forEach { u -> Verdict(false, "You know “${u.s.label}”, but you did not use it. Write one sentence with it today.") }
    uses.forEach { u -> CardBox { Text(u.s.label, style = MaterialTheme.typography.titleMedium); DText("Used ${u.times} times · " + when (u.knows) { true -> "you recognise it"; false -> "not recognised yet"; null -> "not checked" }); if (ask == u.s) { Text(u.s.ask); u.s.options.forEachIndexed { i, o -> Link(o) { s.edit { copy(known = known + (u.s.name to (i == u.s.right))) }; ask = null } } } else if (u.knows != true) Link("Check if I recognise it") { ask = u.s } } }
    DText("The search finds common forms. It can miss unusual ones.")
}
