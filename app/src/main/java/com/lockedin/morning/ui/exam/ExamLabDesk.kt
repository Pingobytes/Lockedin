package com.lockedin.morning.ui.exam

import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.PictureFiles
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Photo
import com.lockedin.morning.learn.PracticeDesk
import com.lockedin.morning.learn.SkillBook
import com.lockedin.morning.learn.exam.ExamLab
import com.lockedin.morning.learn.exam.ExamLab.Done
import com.lockedin.morning.learn.exam.ExamLab.Skill
import com.lockedin.morning.ui.focus.Bars
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.main.Voice
import com.lockedin.morning.ui.main.field
import com.lockedin.morning.ui.make.AddPhoto
import com.lockedin.morning.ui.make.photo
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.BigButton
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val blue = Color(0xff2f7fc1)
private val green = Color(0xff2e8b57)
private val orange = Color(0xffe07a4a)
private val grey = Color(0xffb8bec8)

@Composable
internal fun ExamLabDesk() {
    val b = hold(ExamLab.shelf)
    var tab by rememberSaveable { mutableStateOf("Syllabus") }
    Choices(listOf("Syllabus", "New school", "Support", "Slides", "Adaptive mock", "Choose a section", "Last mark", "Oral exam", "Handwriting", "Only with hints", "Second instruction", "Formulas", "New values"), tab) { tab = it }
    when (tab) {
        "Syllabus" -> Syllabi(b)
        "New school" -> Bridge(b)
        "Support" -> Supports(b)
        "Slides" -> Slides(b)
        "Adaptive mock" -> Adaptive()
        "Choose a section" -> Sections()
        "Last mark" -> LastMark()
        "Oral exam" -> Oral()
        "Handwriting" -> Hand(b)
        "Only with hints" -> Hinted()
        "Second instruction" -> Second()
        "Formulas" -> Formulas(b)
        else -> Fresh(b)
    }
}

private val states = listOf("New", "Shaky", "Known")
private val tints = listOf(grey, orange, green)

@Composable
private fun Picture(name: String, says: String) {
    val p = photo(name)
    if (p == null) DText("The photo is not on this phone.") else androidx.compose.foundation.Image(p.asImageBitmap(), says, Modifier.fillMaxWidth().aspectRatio(p.width / p.height.toFloat()).clip(MaterialTheme.shapes.medium))
}

@Composable
private fun Syllabi(b: Held<ExamLab.Book>) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var at by rememberSaveable { mutableStateOf(b.v.syllabi.lastOrNull()?.id ?: 0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf("") }
    var show by remember { mutableIntStateOf(-1) }
    fun put(s: ExamLab.Syllabus) = b.edit { copy(syllabi = syllabi.map { if (it.id == s.id) s else it }) }
    DText("Photograph each page of your syllabus. The phone reads the text and makes a list of skills. You correct the list.")
    if (b.v.syllabi.isNotEmpty()) Choices(b.v.syllabi.map { it.name }, b.v.syllabi.find { it.id == at }?.name.orEmpty()) { n -> at = b.v.syllabi.first { it.name == n }.id; show = -1 }
    DField("New syllabus", name, 60) { name = it }
    Link("Add this syllabus", name.isNotBlank() && b.v.syllabi.none { it.name == name.trim() }) { val id = Time.now(); b.edit { copy(syllabi = syllabi + ExamLab.Syllabus(id, name.trim())) }; at = id; name = "" }
    val s = b.v.syllabi.find { it.id == at } ?: return
    AddPhoto("Add a page") { f ->
        busy = "Reading the page…"
        scope.launch {
            val now = b.v.syllabi.find { it.id == s.id } ?: return@launch
            val page = now.photos.size
            put(now.copy(photos = now.photos + f))
            busy = try {
                val found = ExamLab.skills(Photo.text(ctx, Uri.fromFile(PictureFiles.file(ctx, f))), page)
                b.v.syllabi.find { it.id == s.id }?.let { x -> put(x.copy(skills = x.skills + found.filter { n -> x.skills.none { it.name.equals(n.name, true) } })) }
                "Found ${found.size} lines on page ${page + 1}."
            } catch (e: Exception) { e.message ?: "The phone could not read this page." }
        }
    }
    if (busy.isNotEmpty()) DText(busy)
    val done = s.skills.count { it.state == 2 }
    if (s.skills.isNotEmpty()) Text("$done of ${s.skills.size} skills known", style = MaterialTheme.typography.titleMedium)
    s.skills.groupBy { it.page }.toSortedMap().forEach { (page, l) ->
        Row { Head(if (page < 0) "Your own lines" else "Page ${page + 1}") }
        if (page in s.photos.indices) Link(if (show == page) "Hide the page" else "Show the page") { show = if (show == page) -1 else page }
        if (show == page && page in s.photos.indices) Picture(s.photos[page], "Page ${page + 1} of ${s.name}")
        l.forEach { k -> key(k.name) { SkillLine(k, { n -> put(s.copy(skills = s.skills.map { if (it === k) n else it })) }) { put(s.copy(skills = s.skills.filter { it !== k })) } } }
    }
    var own by rememberSaveable { mutableStateOf("") }
    DField("Add a skill by hand", own, 160) { own = it }
    Link("Add skill", own.isNotBlank()) { put(s.copy(skills = s.skills + Skill(own.trim(), -1))); own = "" }
    Delete(s.id, "Delete this syllabus") { s.photos.forEach { PictureFiles.delete(ctx, it) }; b.edit { copy(syllabi = syllabi.filter { it.id != s.id }) }; at = b.v.syllabi.lastOrNull()?.id ?: 0L }
}

@Composable
private fun SkillLine(k: Skill, put: (Skill) -> Unit, drop: () -> Unit) {
    var edit by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(k.name) }
    if (edit) {
        DField("Skill", text, 160) { text = it }
        Row { Link("Save", text.isNotBlank()) { edit = false; put(k.copy(name = text.trim())) }; Link("Remove") { drop() } }
    } else Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(tints[k.state].copy(alpha = .18f)).padding(start = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(k.name, Modifier.weight(1f).clickable(onClickLabel = "Edit") { edit = true }.padding(vertical = 12.dp))
        Link(states[k.state]) { put(k.copy(state = (k.state + 1) % 3)) }
    }
}

@Composable
private fun Bridge(b: Held<ExamLab.Book>) {
    val l = b.v.syllabi
    DText("Compare your old school system with the new one. Add a syllabus for each in the first tab. Mark what you know in the old one.")
    if (l.size < 2) { DText("The app needs two syllabi."); return }
    var old by rememberSaveable { mutableStateOf(l[l.size - 2].name) }
    var new by rememberSaveable { mutableStateOf(l.last().name) }
    Head("Old course"); Choices(l.map { it.name }, old) { old = it }
    Head("New course"); Choices(l.map { it.name }, new) { new = it }
    val o = l.find { it.name == old }; val n = l.find { it.name == new }
    if (o == null || n == null || o === n) { DText("Choose two different courses."); return }
    val r = remember(o, n) { ExamLab.bridge(o.skills, n.skills) }
    Bars(listOf(Triple("New for you", r.fresh.size.toFloat(), "${r.fresh.size}"), Triple("Seen before, not sure", r.shaky.size.toFloat(), "${r.shaky.size}"), Triple("Known", r.same.size.toFloat(), "${r.same.size}")))
    val todo = r.shaky + r.fresh
    if (todo.isEmpty()) DText("You already know all skills of the new course.")
    todo.take(40).forEach { k ->
        CardBox {
            Text(k.name, style = MaterialTheme.typography.titleMedium)
            DText(if (k in r.shaky) "You saw this in ${o.name}. Refresh it first." else "This was not in ${o.name}.")
            var say by rememberSaveable(k.name) { mutableStateOf("") }
            DField("Explain it in one sentence, without help", say, 400) { say = it }
            Row {
                fun put(st: Int) = b.edit { copy(syllabi = syllabi.map { s -> if (s.id == n.id) s.copy(skills = s.skills.map { if (it.name == k.name) it.copy(state = st) else it }) else if (s.id == o.id && st == 2) s.copy(skills = s.skills.map { if (ExamLab.alike(it.name, k.name) >= .6f) it.copy(state = 2) else it } + if (s.skills.none { ExamLab.alike(it.name, k.name) >= .6f }) listOf(Skill(k.name, -1, 2)) else emptyList()) else s }) }
                Link("I know it now", say.isNotBlank()) { put(2) }
                if (k.state != 1) Link("Still shaky") { put(1) }
            }
        }
    }
    DText("The app compares words. It cannot see that two different names mean the same thing. Also ask your new teacher about signs and units, for example a decimal comma or a decimal point.")
}

@Composable
private fun Supports(b: Held<ExamLab.Book>) {
    var what by rememberSaveable { mutableStateOf("") }
    var tests by rememberSaveable { mutableStateOf("") }
    DText("A private list of the support that you asked for. It stays on this phone and in your own backup.")
    b.v.supports.forEach { s ->
        fun put(n: ExamLab.Support) = b.edit { copy(supports = supports.map { if (it === s) n else it }) }
        CardBox {
            Text(s.what, style = MaterialTheme.typography.titleMedium)
            DText("Asked on ${LocalDate.ofEpochDay(s.day)}")
            Choices(listOf("Asked", "Agreed", "Refused", "In use"), s.state) { put(s.copy(state = it)) }
            if (s.tests.isEmpty()) DText("Not linked to an assessment.") else s.tests.forEach { DText("• $it") }
            var note by remember(s.day) { mutableStateOf(s.note) }
            DField("Who agreed, and where is the letter?", note, 400) { note = it; put(s.copy(note = it)) }
            Delete(s.day) { b.edit { copy(supports = supports.filter { it !== s }) } }
        }
    }
    DField("Support, for example 25% more time", what, 120) { what = it }
    DField("Assessments, one per line", tests, 800) { tests = it }
    BigButton("Save", enabled = what.isNotBlank()) { b.edit { copy(supports = supports + ExamLab.Support(what.trim(), Time.todayDate().toEpochDay(), tests = PracticeDesk.items(tests))) }; what = ""; tests = "" }
    val by = b.v.supports.flatMap { s -> s.tests.map { it to s } }.groupBy({ it.first }, { it.second })
    if (by.isNotEmpty()) { Head("By assessment"); by.forEach { (t, l) -> DText("$t: " + l.joinToString { "${it.what} (${it.state.lowercase()})" }) } }
}

@Composable
private fun Slides(b: Held<ExamLab.Book>) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    var screen by rememberSaveable { mutableIntStateOf(15) }
    var far by rememberSaveable { mutableIntStateOf(10) }
    var busy by remember { mutableStateOf("") }
    DText("Add a picture of each slide. A screenshot of the full slide gives the best result. The app measures the letters.")
    Fine("Height of the picture on the wall", screen, 3, 60, " × 10 cm") { screen = it }
    Fine("Distance of the last row", far, 1, 40, " m") { far = it }
    AddPhoto("Add a slide") { f ->
        busy = "Reading the slide…"
        scope.launch {
            busy = try {
                val h = PictureFiles.load(ctx, f, 4000)?.let { p -> p.height.also { p.recycle() } } ?: 1
                val l = Photo.words(ctx, Uri.fromFile(PictureFiles.file(ctx, f))).map { w -> ExamLab.Line(w.joinToString(" ") { it.text }, w.map { it.h }.sorted()[w.size / 2] / h.toFloat()) }
                b.edit { copy(slides = slides + ExamLab.Slide(f, l)) }; if (l.isEmpty()) "I found no text on this slide." else ""
            } catch (e: Exception) { PictureFiles.delete(ctx, f); e.message ?: "The phone could not read this slide." }
        }
    }
    if (busy.isNotEmpty()) DText(busy)
    b.v.slides.forEachIndexed { i, s ->
        CardBox {
            val bad = s.lines.filter { ExamLab.angle(it.size, screen / 10f, far.toFloat()) < 20 }
            Text("Slide ${i + 1} · " + if (s.lines.isEmpty()) "no text" else if (bad.isEmpty()) "readable" else "${bad.size} of ${s.lines.size} lines too small", style = MaterialTheme.typography.titleMedium, color = if (bad.isEmpty()) green else orange)
            Picture(s.file, "Slide ${i + 1}")
            s.lines.minByOrNull { it.size }?.let { DText("The smallest text is readable up to ${"%.1f".format(ExamLab.farthest(it.size, screen / 10f))} m.") }
            bad.sortedBy { it.size }.take(6).forEach { l -> val a = ExamLab.angle(l.size, screen / 10f, far.toFloat()); DText("“${l.text.take(60)}” · make it ${"%.1f".format(20 / a)} times as large") }
            Delete(s.file) { PictureFiles.delete(ctx, s.file); b.edit { copy(slides = slides.filter { it !== s }) } }
        }
    }
    DText("The limit is a letter height of 20 arc minutes at the eye. That is about 6 cm at 10 m. A photo of the wall must show the full slide and nothing around it.")
}

@Composable
private fun Clock(sec: Int, total: Int) {
    Text(Time.clock(sec.coerceAtLeast(0)), style = MaterialTheme.typography.headlineMedium, color = if (sec < total / 10) orange else MaterialTheme.colorScheme.onSurface)
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(8.dp)) { drawRoundRect(ink.copy(alpha = .1f), cornerRadius = CornerRadius(9f)); drawRoundRect(blue, size = Size(size.width * (sec / total.toFloat()).coerceIn(0f, 1f), size.height), cornerRadius = CornerRadius(9f)) }
}

@Composable
private fun seconds(from: Long, run: Boolean): Int {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(from, run) { while (run) { now = SystemClock.elapsedRealtime(); delay(500) } }
    return ((now - from) / 1000).toInt().coerceAtLeast(0)
}

@Composable
private fun Adaptive() {
    val pool = ExamLab.items(field("lab.pool", "Questions: task | marks | topic | level 1 to 3 | answer", 12000, "Solve x + 4 = 9 | 2 | Algebra | 1 | 5\nSolve 3x − 5 = 16 | 3 | Algebra | 2 | 7\nSolve x² − 5x + 6 = 0 | 4 | Algebra | 3 | 2 and 3\nArea of a rectangle, 4 by 7 | 2 | Geometry | 1 | 28\nArea of a triangle, base 10, height 6 | 3 | Geometry | 2 | 30\nArea of a circle with radius 3, in terms of π | 4 | Geometry | 3 | 9π"))
    val weights = ExamLab.weights(field("lab.weights", "Topic weights of the real paper", 1000, "Algebra 60%\nGeometry 40%"))
    var marks by rememberSaveable { mutableIntStateOf(10) }
    var minutes by rememberSaveable { mutableIntStateOf(15) }
    var from by remember { mutableLongStateOf(0L) }
    var at by remember { mutableLongStateOf(0L) }
    val done = remember { mutableStateListOf<Done>() }
    var show by remember { mutableStateOf(false) }
    var given by remember { mutableStateOf("") }
    if (from == 0L) {
        Fine("Total marks", marks, 5, 100) { marks = it }
        Fine("Total time", minutes, 1, 180, " min") { minutes = it }
        val missing = weights.keys.filter { t -> pool.filter { it.topic.equals(t, true) }.sumOf { it.marks } < weights[t]!! * marks }
        if (missing.isNotEmpty()) DText("Too few questions for: ${missing.joinToString()}. The app cannot reach their weight.")
        BigButton("Start", enabled = weights.isNotEmpty() && pool.isNotEmpty()) { done.clear(); from = SystemClock.elapsedRealtime(); at = from; show = false; given = "" }
        return
    }
    val item = remember(done.size, from) { ExamLab.next(pool, weights, done, marks) }
    val used = seconds(from, item != null)
    val left = minutes * 60 - used
    if (item != null && left > 0) {
        com.lockedin.morning.ui.ease.Assessment()
        Clock(left, minutes * 60)
        DText("${done.sumOf { it.item.marks }} of $marks marks used · ${item.topic} · level ${item.level}")
        Text("${item.task}  [${item.marks}]", style = MaterialTheme.typography.titleLarge)
        DField("Answer", given, 4000) { given = it }
        if (!show) BigButton("Check") { show = true } else {
            DText("Model answer: ${item.answer.ifEmpty { "none. Use your notes." }}")
            DText("How many marks did you earn? The next level follows your mark.")
            Choices((0..item.marks).map { "$it" }, "") { m -> val t = SystemClock.elapsedRealtime(); done += Done(item, m.toInt(), ((t - at) / 1000).toInt()); at = t; show = false; given = "" }
        }
    } else {
        Text("${done.sumOf { it.got }} of ${done.sumOf { it.item.marks }} marks", style = MaterialTheme.typography.headlineMedium)
        DText(if (left <= 0) "The time is over." else if (done.sumOf { it.item.marks } < marks) "No more questions fit." else "All marks used, ${Time.clock(left)} left.")
        Bars(weights.map { (t, w) -> val l = done.filter { it.item.topic.equals(t, true) }; Triple(t, l.sumOf { it.item.marks }.toFloat(), "${l.sumOf { it.got }} of ${l.sumOf { it.item.marks }} marks, planned ${(w * marks).toInt()}, ${Time.clock(l.sumOf { it.sec })}") })
    }
    Delete(from, "End this exam") { from = 0L }
}

@Composable
private fun Sections() {
    DText("Practise the choice in an exam with optional questions. Write one question per line, with its marks: question | marks.")
    val l = PracticeDesk.paper(field("lab.sec", "Optional questions", 6000, "Essay on trade routes | 20\nEssay on city walls | 20\nEssay on river floods | 20\nEssay on old maps | 20"))
    var need by rememberSaveable { mutableIntStateOf(2) }
    var best by rememberSaveable { mutableStateOf(false) }
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val picks = remember { mutableStateListOf<Int>() }
    val guess = remember { mutableStateMapOf<Int, Int>() }
    val real = remember { mutableStateMapOf<Int, Int>() }
    if (l.size < 2) { DText("Write two or more questions."); return }
    need = need.coerceIn(1, l.size)
    when (stage) {
        0 -> {
            Fine("Answer this many", need, 1, l.size) { need = it }
            Tick("The exam counts the best answers", best) { best = it }
            DText(if (best) "More answers can help, but they cost time." else "The exam counts only the first $need answers.")
            BigButton("Start with 2 minutes to choose") { picks.clear(); guess.clear(); real.clear(); stage = 1 }
        }
        1 -> {
            val from = rememberSaveable { SystemClock.elapsedRealtime() }
            Clock(120 - seconds(from, true), 120)
            DText("Estimate your marks. Then choose the questions in your order.")
            l.forEachIndexed { i, q ->
                CardBox {
                    Text("${i + 1} · ${q.task}", style = MaterialTheme.typography.titleMedium)
                    Fine("I expect", guess[i] ?: 0, 0, q.marks, " of ${q.marks}") { guess[i] = it }
                    Tick(if (i in picks) "Choice ${picks.indexOf(i) + 1}" else "Choose", i in picks) { if (it) picks += i else picks -= i }
                }
            }
            if (picks.size > need) DText("The rule asks for $need. You chose ${picks.size}." + if (best) "" else " The last ${picks.size - need} will not count.")
            BigButton("This is my choice", enabled = picks.size >= need) { stage = 2 }
        }
        else -> {
            DText("Write your answers on paper. Later, also try the questions that you did not choose. Then mark all of them.")
            l.forEachIndexed { i, q -> Fine("${i + 1} · ${q.task}" + if (i in picks) " (chosen)" else "", real[i] ?: 0, 0, q.marks) { real[i] = it } }
            if (real.size == l.size) {
                val m = l.indices.map { real[it] ?: 0 }
                val got = ExamLab.counted(picks, m, need, best); val top = m.sortedDescending().take(need).sum()
                Text("Your choice: $got. Best choice: $top.", style = MaterialTheme.typography.titleLarge)
                val off = l.indices.map { (guess[it] ?: 0) - m[it] }
                DText(if (got == top) "You chose well." else "The best questions were ${l.indices.sortedByDescending { m[it] }.take(need).joinToString { "${it + 1}" }}.")
                l.indices.maxByOrNull { kotlin.math.abs(off[it]) }?.takeIf { off[it] != 0 }?.let { DText("Largest wrong estimate: question ${it + 1}, ${kotlin.math.abs(off[it])} marks too ${if (off[it] > 0) "high" else "low"}.") }
            }
            Link("Start again") { stage = 0 }
        }
    }
}

@Composable
private fun LastMark() {
    DText("See where you kept writing after you had all your marks. Paste an answer. Then tap each sentence that earns a mark.")
    val text = field("lab.last", "Your answer", 8000)
    val s = remember(text) { ExamLab.sentences(text) }
    val on = remember(text) { mutableStateListOf<Int>() }
    if (s.isEmpty()) return
    val end = on.maxOrNull() ?: s.size
    CardBox {
        s.forEachIndexed { i, t ->
            Text((if (i in on) "✓ " else "") + t, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(if (i in on) green.copy(alpha = .22f) else if (i > end) orange.copy(alpha = .16f) else Color.Transparent).clickable { if (i in on) on -= i else on += i }.padding(8.dp), textDecoration = if (i > end) TextDecoration.LineThrough else null)
        }
    }
    if (on.isNotEmpty()) {
        val (after, all) = ExamLab.after(text, on.toSet())
        Text(if (after == 0) "You stopped at the right place." else "$after of $all words came after the last mark.", style = MaterialTheme.typography.titleMedium)
        if (after > 0) DText("At 20 words a minute, that is ${Time.clock(after * 3)} for another question. A short check of your answer is still useful.")
    }
}

@Composable
private fun Oral() {
    val ctx = LocalContext.current
    val v = remember { Voice(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { v.close() } }
    val topic = field("lab.oral", "Topic of your oral exam", 200)
    val talk = remember { mutableStateListOf<Pair<Boolean, String>>() }
    var on by remember { mutableStateOf(false) }
    var said by remember { mutableIntStateOf(0) }
    fun hear() { v.listen(java.util.Locale.getDefault().toLanguageTag()) { w -> talk += false to w.first(); said++ } }
    // The end of a phrase is a natural pause. The examiner speaks at each second one, so that you also finish some thoughts.
    LaunchedEffect(said) {
        if (!on || said == 0) return@LaunchedEffect
        if (said % 2 == 0) { val q = ExamLab.interrupt(talk.filter { !it.first }.takeLast(2).joinToString(" ") { it.second }, said / 2 - 1); talk += true to q; v.say(q, "en-GB"); delay(400); while (v.saying) delay(200) }
        if (on) hear()
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok -> if (ok) { on = true; hear() } else v.problem = "Without the microphone, the examiner cannot hear you." }
    DText("Speak about your topic. The examiner waits for a pause and then asks you to explain something. Answer, and then go back to your point.")
    if (!on) BigButton("Start to speak", enabled = topic.isNotBlank()) { talk.clear(); said = 0; ask.launch(android.Manifest.permission.RECORD_AUDIO) }
    else {
        Text(if (v.saying) "The examiner speaks" else if (v.listening) "Listening…" else "Paused", style = MaterialTheme.typography.titleLarge)
        val ink = MaterialTheme.colorScheme.onSurface
        Canvas(Modifier.fillMaxWidth().height(56.dp)) { val st = size.width / Voice.BARS; repeat(Voice.BARS) { i -> val h = size.height * (v.levels.getOrNull(i) ?: 0f).coerceAtLeast(.04f); drawLine(if (v.listening) blue else ink.copy(alpha = .3f), Offset(st * (i + .5f), (size.height - h) / 2), Offset(st * (i + .5f), (size.height + h) / 2), st * .5f) } }
        Row { if (!v.listening && !v.saying) Link("Continue") { hear() }; Link("End") { on = false; v.stop(); v.hush() } }
    }
    if (v.problem.isNotEmpty()) DText(v.problem)
    talk.forEach { (ex, t) -> Text(if (ex) "Examiner: $t" else "You: $t", Modifier.fillMaxWidth(), color = if (ex) blue else MaterialTheme.colorScheme.onSurface) }
    if (!on && talk.any { it.first }) { DText("Look at each answer. Did it start with the point, and did you return to your topic?"); field("lab.oral.note", "What do you want to say better?", 800) }
}

@Composable
private fun Hand(b: Held<ExamLab.Book>) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    val l = PracticeDesk.paper(field("lab.hand", "Questions: task | marks | type | model answer", 8000))
    var note by remember { mutableStateOf("") }
    DText("Write your answers on paper, with the question number at the top of each page. Then photograph the pages.")
    if (l.isEmpty()) return
    AddPhoto("Add a page") { f ->
        note = "Looking for the question number…"
        scope.launch {
            val n = runCatching { ExamLab.numberOf(Photo.words(ctx, Uri.fromFile(PictureFiles.file(ctx, f))).map { w -> w.joinToString(" ") { it.text } }, l.size) }.getOrNull()
            b.edit { copy(pages = pages + ExamLab.Page(f, n ?: 0)) }
            note = if (n == null) "I could not read a number. Choose the question below the photo." else "This page belongs to question $n. Correct it if this is wrong."
        }
    }
    if (note.isNotEmpty()) DText(note)
    fun put(p: ExamLab.Page, n: ExamLab.Page) = b.edit { copy(pages = pages.map { if (it === p) n else it }) }
    @Composable fun Page(p: ExamLab.Page) = key(p.file) {
        Picture(p.file, "Handwritten page")
        Choices(l.indices.map { "${it + 1}" }, "${p.question}") { put(p, p.copy(question = it.toInt())) }
        Delete(p.file, "Delete the photo") { PictureFiles.delete(ctx, p.file); b.edit { copy(pages = pages.filter { it !== p }) } }
    }
    val free = b.v.pages.filter { it.question !in 1..l.size }
    if (free.isNotEmpty()) { Head("Pages without a question"); free.forEach { Page(it) } }
    l.forEachIndexed { i, q ->
        val mine = b.v.pages.filter { it.question == i + 1 }
        CardBox {
            Text("${i + 1} · ${q.task}  [${q.marks}]", style = MaterialTheme.typography.titleMedium)
            if (mine.isEmpty()) DText("No page yet.") else {
                mine.forEach { Page(it) }
                if (q.solution.isNotEmpty()) { var see by remember { mutableStateOf(false) }; Link(if (see) "Hide the model answer" else "Show the model answer") { see = !see }; if (see) DText(q.solution) }
                Fine("Mark", mine.first().marks.coerceAtLeast(0), 0, q.marks) { m -> put(mine.first(), mine.first().copy(marks = m)) }
            }
        }
    }
    val m = (1..l.size).mapNotNull { n -> b.v.pages.firstOrNull { it.question == n && it.marks >= 0 } }
    if (m.isNotEmpty()) Text("${m.sumOf { it.marks }} marks from ${m.size} marked questions", style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Hinted() {
    val l = remember { ExamLab.hinted(SkillBook.all()).shuffled().take(8) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val results = remember { mutableStateListOf<String>() }
    DText("This exam uses only skills that worked with help and never alone. The attempts come from Learning city.")
    if (l.isEmpty()) { DText("There is no such skill now. That is good news, or you need to record more attempts."); return }
    if (at >= l.size) {
        Text("${results.count { it == "Unaided" }} of ${l.size} worked alone", style = MaterialTheme.typography.headlineSmall)
        l.zip(results).forEach { (e, r) -> DText("${e.topic}: ${if (r == "Unaided") "alone" else "not yet"}") }
        return
    }
    val e = l[at]
    Text("${at + 1} of ${l.size} · ${e.topic}", style = MaterialTheme.typography.labelLarge)
    Text(e.problem, style = MaterialTheme.typography.titleLarge)
    var work by remember(at) { mutableStateOf("") }
    var see by remember(at) { mutableStateOf(false) }
    DField("Your answer, without help", work, 4000) { work = it }
    if (!see) BigButton("I am ready", enabled = work.isNotBlank()) { see = true } else {
        DText("Your earlier work with help: ${e.work.ifEmpty { "not saved" }}")
        fun put(r: String) { SkillBook.add(e.copy(date = Time.todayDate(), work = work, result = r, mode = "Mini exam", change = false, reflection = "")); results += r; at++ }
        BigButton("It is correct") { put("Unaided") }
        BigButton("Not yet") { put("Still learning") }
    }
}

@Composable
private fun Second() {
    DText("Many questions have two instructions. The app looks for a sign of each one in your answer.")
    val t = field("lab.two.q", "Question", 1000, "Describe the change in the graph and explain why it happens.")
    val a = field("lab.two.a", "Your answer", 4000)
    val o = ExamLab.orders(t); val m = remember(t, a) { ExamLab.missed(t, a) }
    o.forEachIndexed { i, p ->
        val miss = p in m
        Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background((if (a.isBlank()) grey else if (miss) orange else green).copy(alpha = .2f)).padding(12.dp)) { Text("${i + 1} · $p" + if (a.isBlank()) "" else if (miss) "\nNo sign of this part in your answer" else "\nFound a sign") }
    }
    if (a.isNotBlank() && m.isEmpty() && o.size > 1) DText("Each part has a sign in your answer. The app does not check if it is correct.")
    Head("In your last mock paper")
    val p = com.lockedin.morning.learn.Workflows.local
    val id = p.getString("testId", "").orEmpty()
    val rows = remember(id) { PracticeDesk.paper(p.getString("$id.raw", "").orEmpty()).mapIndexed { i, q -> q to p.getString("$id.answer.$i", "").orEmpty() }.filter { it.second.isNotBlank() }.map { (q, x) -> q to ExamLab.missed(q.task, x) }.filter { it.second.isNotEmpty() } }
    if (id.isEmpty()) DText("No mock paper yet.") else if (rows.isEmpty()) DText("Nothing found.") else rows.forEach { (q, x) -> CardBox { Text(q.task); DText("Look again: ${x.joinToString(" / ")}") } }
}

@Composable
private fun Formulas(b: Held<ExamLab.Book>) {
    var n by rememberSaveable { mutableStateOf("") }; var f by rememberSaveable { mutableStateOf("") }; var c by rememberSaveable { mutableStateOf("") }
    DText("Write your formula sheet once, with words that tell you when a formula helps. Then the app shows which formulas you forgot.")
    b.v.tools.forEach { t -> Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Text("${t.name}: ${t.formula}\n${t.clues}", Modifier.weight(1f)); Delete(t.name) { b.edit { copy(tools = tools.filter { it !== t }) } } } }
    DField("Name", n, 60) { n = it }; DField("Formula, for example V = I * R", f, 120) { f = it }; DField("Clue words, with commas", c, 200) { c = it }
    Link("Add formula", n.isNotBlank() && '=' in f && c.isNotBlank()) { b.edit { copy(tools = tools.filter { it.name != n.trim() } + ExamLab.Tool(n.trim(), f.trim(), c.trim())) }; n = ""; f = ""; c = "" }
    if (b.v.tools.isEmpty()) return
    Head("Check an answer")
    val t = field("lab.for.q", "Question", 1000); val a = field("lab.for.a", "Your work", 4000)
    val u = remember(t, a, b.v.tools) { if (a.isBlank()) emptyList() else ExamLab.unused(b.v.tools, t, a) }
    if (a.isNotBlank()) { if (u.isEmpty()) DText("No unused formula fits this question.") else u.forEach { CardBox { Text(it.name, style = MaterialTheme.typography.titleMedium); Text(it.formula, style = MaterialTheme.typography.headlineSmall); DText("Its clue words are in the question, but it is not in your work.") } } }
    val p = com.lockedin.morning.learn.Workflows.local; val id = p.getString("testId", "").orEmpty()
    if (id.isNotEmpty()) {
        Head("In your last mock paper")
        val rows = remember(id, b.v.tools) { PracticeDesk.paper(p.getString("$id.raw", "").orEmpty()).mapIndexed { i, q -> Triple(i, q, ExamLab.unused(b.v.tools, q.task, p.getString("$id.answer.$i", "").orEmpty())) }.filter { it.third.isNotEmpty() } }
        if (rows.isEmpty()) DText("No unused formula found.") else rows.forEach { (i, q, l) -> val lost = p.getString("$id.score.$i", "")?.toIntOrNull()?.let { q.marks - it }; DText("Question ${i + 1}: ${l.joinToString { "${it.name} (${it.formula})" }}" + if (lost != null && lost > 0) " · $lost marks lost here" else "") }
    }
}

@Composable
private fun Fresh(b: Held<ExamLab.Book>) {
    var task by rememberSaveable { mutableStateOf("") }; var sol by rememberSaveable { mutableStateOf("") }; var crit by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf("") }
    DText("Try a question again with new numbers. The marking points stay the same.")
    b.v.variants.find { it.task == open }?.let { x -> Again(b, x); Link("Back to the list") { open = "" }; return }
    b.v.variants.forEach { x -> CardBox { Text(x.task); if (x.tries.isNotEmpty()) DText("Marks so far: ${x.tries.joinToString()} of ${x.points.size}"); Row { Link("New numbers") { open = x.task }; Delete(x.task) { b.edit { copy(variants = variants.filter { it !== x }) } } } } }
    Head("Add a question")
    DField("Question with numbers", task, 1000) { task = it }
    val v = ExamLab.values(task)
    if (v.isNotEmpty()) DText(v.mapIndexed { i, d -> "${'a' + i} = ${com.lockedin.morning.learn.Formula.format(d)}" }.joinToString())
    DField("How to get the answer, for example a/b", sol, 200) { sol = it }
    val ans = if (sol.isBlank()) null else ExamLab.answer(sol, v)
    if (sol.isNotBlank()) DText(if (ans == null) "The app cannot use this yet." else "Answer: ${com.lockedin.morning.learn.Formula.format(ans, 6)}")
    DField("Marking points, one per line", crit, 1500) { crit = it }
    BigButton("Save", enabled = ans != null && v.isNotEmpty() && crit.isNotBlank()) { b.edit { copy(variants = variants.filter { it.task != task } + ExamLab.Variant(task, sol, PracticeDesk.items(crit))) }; task = ""; sol = ""; crit = "" }
}

@Composable
private fun Again(b: Held<ExamLab.Book>, x: ExamLab.Variant) {
    var round by rememberSaveable { mutableIntStateOf(Random.nextInt(1_000_000)) }
    val v = remember(round) { ExamLab.fresh(ExamLab.values(x.task), Random(round)) }
    var given by remember(round) { mutableStateOf("") }; var see by remember(round) { mutableStateOf(false) }
    val got = remember(round) { mutableStateListOf<Int>() }
    Text(ExamLab.fill(x.task, v), style = MaterialTheme.typography.titleLarge)
    DField("Your working. Put the final number on the last line.", given, 3000) { given = it }
    if (!see) { BigButton("Check", enabled = given.isNotBlank()) { see = true }; return }
    val right = ExamLab.answer(x.solution, v)
    val last = Regex("""-?\d+(?:[.,]\d+)?""").findAll(given.trim().lines().last()).lastOrNull()?.value.orEmpty()
    if (right == null) DText("There is no answer for these numbers. Take new ones.") else com.lockedin.morning.ui.puzzle.Verdict(ExamLab.near(last, right), "The answer is ${com.lockedin.morning.learn.Formula.format(right, 6)}.")
    Head("The same marking points")
    x.points.forEachIndexed { i, p -> Tick(p, i in got) { if (it) got += i else got -= i } }
    BigButton("Save ${got.size} of ${x.points.size} and take new numbers") { b.edit { copy(variants = variants.map { if (it.task == x.task) it.copy(tries = (it.tries + got.size).takeLast(20)) else it }) }; round = Random.nextInt(1_000_000) }
}
