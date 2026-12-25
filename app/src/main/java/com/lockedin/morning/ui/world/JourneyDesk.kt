package com.lockedin.morning.ui.world

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.PictureFiles
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.DayStat
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.learn.world.Journey
import com.lockedin.morning.learn.world.Journey.World
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.*
import com.lockedin.morning.ui.make.AddPhoto
import com.lockedin.morning.ui.make.TapPhoto
import com.lockedin.morning.ui.puzzle.Verdict
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.BigButton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Facts(val days: List<DayStat>, val lessons: Int, val explained: Int, val noted: Int, val skills: List<SkillBook.Entry>) {
    val reviews = days.sumOf { it.reviews }
    val right = days.sumOf { it.reviewsRight }
    val focus = days.sumOf { it.focusMin }
    val mastered = SkillBook.stats(skills).count { it.achieved }
}

private val PAGES = listOf("Travel book", "Pond", "Deep sea", "Constellation", "Building scene", "Find the secret", "Workshop", "Mystery", "Short story", "Lost pages", "Discoveries", "Pip", "Expedition", "Field guide", "Old place", "Project land", "Old worlds")

@Composable
internal fun JourneyDesk() {
    val book = hold(Journey.shelf)
    var tab by rememberSaveable { mutableStateOf("Travel book") }
    val f by produceState<Facts?>(null) {
        value = withContext(Dispatchers.IO) { val v = App.db.videos().doneNow(); Facts(App.db.days().sinceNow(Time.daysAgo(120)), v.size, v.count { it.explainText.isNotBlank() }, v.count { it.notes.isNotBlank() }, SkillBook.all()) }
    }
    DText("These places grow when you learn. Nothing shrinks when you have a break.")
    Choices(PAGES, tab) { tab = it }
    val facts = f ?: return
    fun edit(change: World.() -> World) = book.edit { copy(now = now.change()) }
    val w = book.v.now
    when (tab) {
        "Travel book" -> Travel(w, facts, ::edit)
        "Pond" -> Pond(facts)
        "Deep sea" -> Sea(facts)
        "Constellation" -> Stars(w, ::edit)
        "Building scene" -> Builder(w, facts, ::edit)
        "Find the secret" -> Secret()
        "Workshop" -> Workshop(w, facts, ::edit)
        "Mystery" -> Mystery(w, false, ::edit)
        "Short story" -> Mystery(w, true, ::edit)
        "Lost pages" -> Pages(w, ::edit)
        "Discoveries" -> Discoveries()
        "Pip" -> Friend(w, ::edit)
        "Expedition" -> Expedition(w, ::edit)
        "Field guide" -> Guide(w, ::edit)
        "Old place" -> OldPlace(w, ::edit)
        "Project land" -> ProjectLand()
        else -> Archive(book)
    }
}

@Composable
private fun panel(says: String, ratio: Float, color: Color = Color(0xff102c3c)) = Modifier.fillMaxWidth().aspectRatio(ratio).clip(MaterialTheme.shapes.medium).background(color).semantics { contentDescription = says }

@Composable
private fun beat(): Float { if (!canMove()) return .3f
    var at by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) { androidx.compose.runtime.withFrameMillis { at = it % 9000 / 9000f }; kotlinx.coroutines.delay(com.lockedin.morning.core.Vault.pause()) } }
    return at }

@Composable
private fun Travel(w: World, f: Facts, edit: (World.() -> World) -> Unit) {
    Head("Where are you going?")
    var goal by remember { mutableStateOf(w.goal) }
    DField("Your goal. It stays when you change the subject.", goal, 200) { goal = it; edit { copy(goal = it) } }
    val month = Time.todayDate().withDayOfMonth(1)
    val days = f.days.filter { it.day >= month.toString() && (it.lessons > 0 || it.reviews > 0 || it.focusMin > 0) }
    val m = rememberTextMeasurer()
    Canvas(panel("Travel picture of this month with ${days.size} stops", 1.7f, Color(0xfff3dfb8))) {
        drawRect(Brush.verticalGradient(listOf(Color(0xfff7b267), Color(0xfff3dfb8))), size = Size(size.width, size.height * .5f))
        drawCircle(Color(0xfffff0c2), size.height * .1f, Offset(size.width * .78f, size.height * .24f))
        for (k in 0..2) { val p = Path(); p.moveTo(0f, size.height); for (i in 0..40) { val x = i / 40f; p.lineTo(x * size.width, size.height * (.42f + k * .16f + .07f * sin(x * (5 + k * 2) + k * 2 + month.monthValue))) }; p.lineTo(size.width, size.height); p.close(); drawPath(p, listOf(Color(0xff7a9e9f), Color(0xff4f7f6b), Color(0xff2f5d50))[k]) }
        fun at(i: Int): Offset { val x = .06f + .88f * i / 30f; return Offset(x * size.width, size.height * (.72f + .12f * sin(x * 9f))) }
        for (i in 0 until 30) drawLine(Color(0xfff3dfb8), at(i), at(i + 1), 7f, StrokeCap.Round)
        days.forEach { d -> val n = d.day.takeLast(2).toInt() - 1; val c = at(n); drawLine(Color(0xff3a1f1b), c, c - Offset(0f, 22.dp.toPx()), 5f); drawRect(if (d.lessons > 0) Color(0xffe4572e) else Color(0xffffd36e), c - Offset(0f, 22.dp.toPx()), Size(14.dp.toPx(), 9.dp.toPx())) }
        label(m, month.month.name.lowercase().replaceFirstChar { it.uppercase() }, Offset(size.width * .16f, size.height * .1f), Color(0xff3a1f1b), 20, true)
    }
    DText("Each flag is a day with learning. Red flags have a finished lesson.")
    Head("Highlights")
    var title by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    DField("Title", title, 60) { title = it }
    DField("What happened? What was it like?", text, 800) { text = it }
    BigButton("Add this page", enabled = title.isNotBlank() && text.isNotBlank()) { edit { copy(chapters = chapters + Journey.Chapter(title.trim(), text.trim(), Time.todayDate().toEpochDay())) }; title = ""; text = "" }
    w.chapters.withIndex().toList().asReversed().forEach { (i, c) ->
        key(c.day, c.title) {
            CardBox {
                Text(c.title, style = MaterialTheme.typography.titleMedium); DText("${java.time.LocalDate.ofEpochDay(c.day)}\n${c.text}")
                var note by remember { mutableStateOf(c.note) }
                DField("What would you do differently now?", note, 400) { t -> note = t; edit { copy(chapters = chapters.mapIndexed { k, o -> if (k == i) o.copy(note = t) else o }) } }
                Delete(c) { edit { copy(chapters = chapters.filterIndexed { k, _ -> k != i }) } }
            }
        }
    }
}

@Composable
private fun Pond(f: Facts) {
    val counts = listOf(f.reviews, f.days.sumOf { it.lessons }, f.focus, f.explained, f.skills.size, f.noted)
    val n = Journey.crowd(counts)
    val t = beat()
    Canvas(panel("Pond: " + Journey.POND.indices.joinToString { "${n[it]} ${Journey.POND[it].name}" }, 1.1f, Color(0xff16586b))) {
        drawRect(Brush.verticalGradient(listOf(Color(0xff2e8c92), Color(0xff0e3d4f))))
        fun spot(i: Int, k: Int) = Random(i * 100 + k).let { Offset((.08f + .84f * it.nextFloat()) * size.width, (.2f + .7f * it.nextFloat()) * size.height) }
        repeat(n[2]) { k -> val x = size.width * (.02f + (k * 37 % 96) / 100f); val h = size.height * (.16f + k % 4 * .04f); drawLine(Color(0xff8fbf6a), Offset(x, size.height), Offset(x + 14 * sin(t * 6.28f + k), size.height - h), 8f, StrokeCap.Round); drawLine(Color(0xff7a4a2b), Offset(x + 14 * sin(t * 6.28f + k), size.height - h), Offset(x + 14 * sin(t * 6.28f + k), size.height - h - 34), 15f, StrokeCap.Round) }
        repeat(n[1]) { k -> val c = spot(1, k); val x = (c.x + t * size.width * (1 + k % 2)) % (size.width * 1.1f); val s = 15.dp.toPx(); val col = listOf(Color(0xffff8f5a), Color(0xffffc857), Color(0xffe8e8e8))[k % 3]; drawOval(col, Offset(x - s, c.y - s * .4f), Size(s * 2, s * .8f)); drawPath(Path().apply { moveTo(x - s * .8f, c.y); lineTo(x - s * 1.7f, c.y - s * .5f); lineTo(x - s * 1.7f, c.y + s * .5f); close() }, col); drawCircle(Color.Black, 3f, Offset(x + s * .6f, c.y - 3)) }
        repeat(n[0]) { k -> val c = spot(0, k); val r = 19.dp.toPx(); drawArc(Color(0xff5da861), 20f + k * 40, 320f, true, c - Offset(r, r * .55f), Size(r * 2, r * 1.1f)); if (k % 3 == 0) drawCircle(Color(0xffffb5c9), r * .3f, c) }
        repeat(n[3]) { k -> val c = spot(0, k * 2 % maxOf(n[0], 1)) - Offset(0f, 9f); drawCircle(Color(0xffb4e35b), 8.dp.toPx(), c); drawCircle(Color.Black, 3f, c + Offset(-9f, -12f)); drawCircle(Color.Black, 3f, c + Offset(9f, -12f)) }
        repeat(n[4]) { k -> val c = spot(4, k) + Offset(40 * sin(t * 12.56f + k), -size.height * .1f); drawLine(Color(0xff9ce0ff), c, c + Offset(34f, 0f), 6f, StrokeCap.Round); for (s in listOf(-1f, 1f)) drawLine(Color.White.copy(alpha = .7f), c + Offset(8f, 0f), c + Offset(2f, 24f * s), 6f, StrokeCap.Round) }
        repeat(n[5]) { k -> val c = Offset(size.width * (.05f + (k * 29 % 90) / 100f), size.height * .96f); drawCircle(Color(0xffd8a47f), 7.dp.toPx(), c); drawCircle(Color(0xff8a5a3b), 4.dp.toPx(), c, style = Stroke(3f)) }
    }
    Journey.POND.forEachIndexed { i, s -> DText("${s.name}: ${n[i]} · one for each ${s.step} ${s.method} (you have ${counts[i]})") }
    DText("The pond uses the last 120 days for reviews, lessons and focus.")
}

@Composable
private fun Sea(f: Facts) {
    val groups = remember { Toons.all().groupBy { it.group } }
    var subject by rememberSaveable { mutableStateOf(groups.keys.first()) }
    var right by rememberSaveable(subject) { mutableIntStateOf(Workflows.local.getInt("sea.$subject", 0)) }
    var step by rememberSaveable(subject) { mutableIntStateOf(0) }
    var say by rememberSaveable { mutableStateOf("") }
    Choices(groups.keys.toList(), subject) { subject = it; say = "" }
    val zone = Journey.depth(right)
    val next = Journey.SEA.getOrNull(Journey.SEA.indexOf(zone) + 1)
    val m = rememberTextMeasurer()
    val t = beat()
    fun up() { right++; Workflows.local.edit().putInt("sea.$subject", right).apply() }
    Canvas(panel("You are in the zone ${zone.name}, ${zone.from} metres deep", .9f)) {
        Journey.SEA.forEachIndexed { i, z -> val y = size.height * i / Journey.SEA.size; drawRect(lerp(Color(0xff4cc3d9), Color(0xff020814), i / 4f), Offset(0f, y), Size(size.width, size.height / Journey.SEA.size + 1)); label(m, "${z.name} · ${z.from} m", Offset(size.width * .2f, y + 14.dp.toPx()), Color.White.copy(alpha = if (right >= z.needs) 1f else .4f), 12, right >= z.needs) }
        val i = Journey.SEA.indexOf(zone); val part = if (next == null) .5f else (right - zone.needs) / (next.needs - zone.needs).toFloat()
        val c = Offset(size.width * (.62f + .06f * sin(t * 6.28f)), size.height * (i + .3f + .6f * part) / Journey.SEA.size)
        drawPath(Path().apply { moveTo(c.x - 26.dp.toPx(), c.y); lineTo(0f, c.y - 40.dp.toPx()); lineTo(0f, c.y + 60.dp.toPx()); close() }, Color(0xffffe9a8).copy(alpha = .14f))
        drawOval(Color(0xffffc23d), c - Offset(27.dp.toPx(), 14.dp.toPx()), Size(54.dp.toPx(), 28.dp.toPx())); drawRect(Color(0xffffc23d), c - Offset(8.dp.toPx(), 23.dp.toPx()), Size(16.dp.toPx(), 23.dp.toPx())); drawCircle(Color(0xffbfefff), 7.dp.toPx(), c - Offset(10.dp.toPx(), 0f))
        repeat(9) { k -> val y = (k * 97 % 100 / 100f - t + 1) % 1f; drawCircle(Color.White.copy(alpha = .35f), 4f + k % 3 * 2, Offset(size.width * (.1f + k * 71 % 90 / 100f), y * size.height)) }
    }
    DText("${zone.about}. " + if (next == null) "This is the deepest zone." else "${next.needs - right} good answers to the ${next.name.lowercase()} zone.")
    if (zone.from >= 4000) {
        val l = groups.getValue(subject)
        val a = l[(step * 7) % l.size]; val b = l[(step * 7 + 1 + step % maxOf(1, l.size - 1)) % l.size]
        Text(if (zone.name == "Trench") "How do “${a.title}” and “${b.title}” belong together?" else "Explain “${a.title}” to somebody who never heard of it.", style = MaterialTheme.typography.titleMedium)
        DField("Your answer", say, 1000) { say = it }
        val words = say.split(' ').count { it.length > 1 }
        BigButton("Compare with the lesson", enabled = words >= 10) { up() ; step++; say = "" }
        DText("Write ten words or more. You judge this answer: " + a.about)
    } else {
        val q = remember(subject, step) { val all = groups.getValue(subject).flatMap { it.questions }; all.shuffled(Random(subject.hashCode() + step / all.size))[step % all.size] }
        var pick by remember(subject, step) { mutableStateOf<Int?>(null) }
        QuizChoices(q, pick) { pick = it; if (it == q.answer) up() }
        if (pick != null) BigButton("Swim on") { step++ }
    }
}

@Composable
private fun Stars(w: World, edit: (World.() -> World) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var why by rememberSaveable { mutableStateOf("") }
    var a by remember { mutableIntStateOf(-1) }
    var b by remember { mutableIntStateOf(-1) }
    val m = rememberTextMeasurer()
    val now by rememberUpdatedState(w)
    val typed by rememberUpdatedState(name)
    DText("Type an idea and tap the sky. Then tap two stars and explain the link. Without an explanation, no line appears.")
    DField("New idea", name, 40) { name = it }
    Canvas(panel("Constellation with ${w.stars.size} ideas and ${w.lines.size} links", 1f, Color(0xff0c1330)).pointerInput(Unit) {
        detectTapGestures { o ->
            val hit = now.stars.indexOfFirst { (Offset(it.x * size.width, it.y * size.height) - o).getDistance() < 28.dp.toPx() }
            if (hit >= 0) { if (a < 0 || b >= 0) { a = hit; b = -1 } else if (hit != a) b = hit }
            else if (typed.isNotBlank()) { val s = Journey.Star(typed.trim(), o.x / size.width, o.y / size.height); edit { copy(stars = stars + s) }; name = "" }
        }
    }) {
        repeat(70) { i -> drawCircle(Color.White.copy(alpha = .25f), 1.5f + i % 2, Offset(size.width * (i * 71 % 101) / 101f, size.height * (i * 37 % 97) / 97f)) }
        fun at(i: Int) = Offset(w.stars[i].x * size.width, w.stars[i].y * size.height)
        w.lines.forEach { drawLine(Color(0xffffd36e), at(it.a), at(it.b), 4f) }
        w.stars.forEachIndexed { i, s -> drawCircle(Color.White.copy(alpha = .2f), 13.dp.toPx(), at(i)); drawCircle(if (i == a || i == b) Color(0xffff8f6b) else Color.White, 6.dp.toPx(), at(i)); label(m, s.name, at(i) + Offset(0f, 18.dp.toPx()), Color.White, 12, true) }
    }
    if (a in w.stars.indices && b in w.stars.indices) {
        DField("Why do “${w.stars[a].name}” and “${w.stars[b].name}” belong together?", why, 300) { why = it }
        BigButton("Draw the line", enabled = why.split(' ').count { it.isNotBlank() } >= 5) { val l = Journey.Line(a, b, why.trim()); edit { copy(lines = lines.filter { setOf(it.a, it.b) != setOf(l.a, l.b) } + l) }; why = ""; a = -1; b = -1 }
    } else if (a in w.stars.indices) { DText("“${w.stars[a].name}” is selected."); Delete(a, "Remove this star") { val k = a; edit { copy(stars = stars.filterIndexed { i, _ -> i != k }, lines = lines.filter { it.a != k && it.b != k }.map { it.copy(a = it.a - if (it.a > k) 1 else 0, b = it.b - if (it.b > k) 1 else 0) }) }; a = -1; b = -1 } }
    w.lines.forEach { DText("${w.stars[it.a].name} ↔ ${w.stars[it.b].name}: ${it.why}") }
}

private const val SIDE = 10
private val blocks = listOf(Color(0xff6fae55), Color(0xffa8703f), Color(0xff8d99a6), Color(0xff9adbe8), Color(0xff2f7fc1), Color(0xffffd35a))

private fun DrawScope.town(scene: Map<Int, Int>, mark: Int = -1) {
    drawRect(Brush.verticalGradient(listOf(Color(0xff9fd3ec), Color(0xffe9f4e2))))
    val k = size.width / SIDE
    scene.forEach { (c, b) ->
        val o = Offset(c % SIDE * k, c / SIDE * k)
        drawRect(blocks[b], o, Size(k + .5f, k + .5f))
        when (b) {
            0 -> repeat(4) { drawLine(Color(0xff4d8a38), o + Offset(k * (.15f + it * .23f), k * .4f), o + Offset(k * (.2f + it * .23f), 0f), 4f) }
            1 -> repeat(2) { drawLine(Color(0xff7d4f29), o + Offset(0f, k * (.33f + it * .33f)), o + Offset(k, k * (.33f + it * .33f)), 3f) }
            2 -> { drawLine(Color(0xff66727f), o + Offset(0f, k / 2), o + Offset(k, k / 2), 3f); drawLine(Color(0xff66727f), o + Offset(k * .5f, 0f), o + Offset(k * .5f, k / 2), 3f); drawLine(Color(0xff66727f), o + Offset(k * .25f, k / 2), o + Offset(k * .25f, k), 3f) }
            3 -> drawLine(Color.White, o + Offset(k * .2f, k * .7f), o + Offset(k * .7f, k * .2f), 5f)
            4 -> drawLine(Color(0xff9ed0f5), o + Offset(k * .15f, k * .4f), o + Offset(k * .6f, k * .4f), 4f)
            5 -> drawCircle(Color.White, k * .22f, o + Offset(k / 2, k / 2))
        }
    }
    if (mark >= 0) drawRect(Color(0xffd9583b), Offset(mark % SIDE * k, mark / SIDE * k), Size(k, k), style = Stroke(6f))
}

@Composable
private fun Builder(w: World, f: Facts, edit: (World.() -> World) -> Unit) {
    var block by rememberSaveable { mutableIntStateOf(0) }
    var hide by remember { mutableStateOf(false) }
    val stock = Journey.stock(f.reviews, f.lessons, f.focus, f.mastered, w.scene)
    val left by rememberUpdatedState(stock)
    DText("You earn material with practice. Tap a square to build. Tap it again to take the block back.")
    Choices(Journey.BLOCKS.mapIndexed { i, b -> "$b ${stock[i].coerceAtLeast(0)}" }, "${Journey.BLOCKS[block]} ${stock[block].coerceAtLeast(0)}") { c -> block = Journey.BLOCKS.indexOf(c.substringBefore(' ')) }
    Canvas(panel("Your scene with ${w.scene.size} blocks", 1f, Color(0xff9fd3ec)).pointerInput(hide) {
        detectTapGestures { o ->
            val c = (o.y * SIDE / size.height).toInt().coerceIn(0, SIDE - 1) * SIDE + (o.x * SIDE / size.width).toInt().coerceIn(0, SIDE - 1)
            if (hide) edit { copy(secret = Journey.Secret(c, secret?.question.orEmpty(), secret?.answer.orEmpty())) }
            else edit { if (c in scene) copy(scene = scene - c) else if (left[block] > 0) copy(scene = scene + (c to block)) else this }
        }
    }) { town(w.scene, if (hide) w.secret?.cell ?: -1 else -1) }
    DText("Grass: 5 reviews. Wood: lessons. Stone: 20 minutes of focus. Glass: skills that you mastered. Water: 20 reviews. Light: lessons and skills.")
    Tick("Hide a puzzle for a friend", hide) { hide = it }
    if (hide) {
        DText("Tap the square that hides your puzzle.")
        var q by remember { mutableStateOf(w.secret?.question.orEmpty()) }
        var a by remember { mutableStateOf(w.secret?.answer.orEmpty()) }
        fun put() = edit { copy(secret = Journey.Secret(secret?.cell ?: -1, q, a)) }
        DField("Question", q, 200) { q = it; put() }
        DField("Answer, short", a, 60) { a = it; put() }
        val s = w.secret
        if (s != null && s.cell >= 0 && q.isNotBlank() && a.isNotBlank()) Send("Send the scene", "Scene with a puzzle") { "I hid a puzzle in my scene. Open it in LockedIn → Journeys → Find the secret:\n" + Packs.wrap("scene", Journey.Scene.serializer(), Journey.Scene(w.term, w.scene, s)) }
    }
}

@Composable
private fun Secret() {
    var s by remember { mutableStateOf<Journey.Scene?>(null) }
    var taps by remember { mutableIntStateOf(0) }
    var last by remember { mutableIntStateOf(-1) }
    var say by remember { mutableStateOf("") }
    val x = s
    if (x == null) { Receive("Code of a scene from a friend") { p -> val r = Packs.read(p, "scene", Journey.Scene.serializer())?.takeIf { it.secret.cell in 0 until SIDE * SIDE && it.scene.all { (c, b) -> c in 0 until SIDE * SIDE && b in blocks.indices } }; if (r == null) "This code has no scene." else { s = r; taps = 0; last = -1; say = ""; null } }; return }
    val found = last == x.secret.cell
    DText("One square hides a question. Tap to search. The app says how near you are.")
    Canvas(panel("Scene of a friend", 1f, Color(0xff9fd3ec)).pointerInput(x) { detectTapGestures { o -> if (last != x.secret.cell) { last = (o.y * SIDE / size.height).toInt().coerceIn(0, SIDE - 1) * SIDE + (o.x * SIDE / size.width).toInt().coerceIn(0, SIDE - 1); taps++ } } }) { town(x.scene, last) }
    if (!found) { if (last >= 0) { val d = maxOf(kotlin.math.abs(last % SIDE - x.secret.cell % SIDE), kotlin.math.abs(last / SIDE - x.secret.cell / SIDE)); DText(if (d <= 1) "Very near!" else if (d <= 3) "Warm." else "Cold.") } }
    else { Text(x.secret.question, style = MaterialTheme.typography.titleLarge); DField("Your answer", say, 60) { say = it }; if (Find.plain(say.trim()) == Find.plain(x.secret.answer.trim())) Verdict(true, "Right! You needed $taps taps.") else if (say.length >= x.secret.answer.length) DText("Not this one.") }
    Link("Close this scene") { s = null }
}

@Composable
private fun Workshop(w: World, f: Facts, edit: (World.() -> World) -> Unit) {
    var level by rememberSaveable { mutableIntStateOf((0 until Journey.LEVELS.size).firstOrNull { it !in w.built } ?: 0) }
    val l = Journey.LEVELS[level]
    key(level) {
        val open = (2 + f.mastered).coerceAtMost(Journey.TOOLS.size)
        var tool by remember { mutableIntStateOf(0) }
        var tools by remember { mutableStateOf(emptyMap<Int, Int>()) }
        var way by remember { mutableStateOf<List<Int>>(emptyList()) }
        val t = remember { Animatable(0f) }
        LaunchedEffect(way) { if (way.isNotEmpty()) { t.snapTo(0f); t.animateTo((way.size - 1).toFloat(), tween(way.size * 130, easing = LinearEasing)) } }
        Choices(Journey.LEVELS.indices.map { "Task ${it + 1}" + if (it in w.built) " ✓" else "" }, "Task ${level + 1}" + if (level in w.built) " ✓" else "") { level = it.substringAfter(' ').substringBefore(' ').toInt() - 1 }
        DText(l.say + " Tap a square to place a tool.")
        Choices(Journey.TOOLS.take(open), Journey.TOOLS[tool]) { tool = Journey.TOOLS.indexOf(it) }
        if (open < Journey.TOOLS.size) DText("Next tool: ${Journey.TOOLS[open]}. Master one more skill in Learning city to unlock it.")
        val m = rememberTextMeasurer()
        Canvas(panel("Construction puzzle with ${tools.size} tools", l.w / l.h.toFloat()).pointerInput(tool) { detectTapGestures { o -> val c = (o.y * l.h / size.height).toInt() * l.w + (o.x * l.w / size.width).toInt(); if (c !in l.walls && c != l.goal) { tools = if (c in tools) tools - c else tools + (c to tool); way = emptyList() } } }) {
            val k = size.width / l.w
            fun at(c: Int) = Offset((c % l.w + .5f) * k, (c / l.w + .5f) * k)
            for (i in 0 until l.w * l.h) drawCircle(Color.White.copy(alpha = .08f), 4f, at(i))
            l.walls.forEach { drawRect(Color(0xff8d99a6), at(it) - Offset(k / 2, k / 2), Size(k + 1, k * .4f)) }
            val g = at(l.goal); drawLine(Color.White, g + Offset(-k * .2f, k * .4f), g + Offset(-k * .2f, -k * .4f), 5f); drawRect(Color(0xff56efd1), g + Offset(-k * .2f, -k * .4f), Size(k * .5f, k * .3f))
            tools.forEach { (c, n) -> val p = at(c); when (n) {
                0 -> drawLine(Color(0xffffbe69), p + Offset(-k * .4f, -k * .3f), p + Offset(k * .4f, k * .4f), 9f, StrokeCap.Round)
                1 -> drawLine(Color(0xffffbe69), p + Offset(k * .4f, -k * .3f), p + Offset(-k * .4f, k * .4f), 9f, StrokeCap.Round)
                2 -> for (i in -1..1) drawLine(Color(0xff7cc4ff), p + Offset(i * k * .25f, k * .4f), p + Offset(i * k * .25f, -k * .1f), 6f, StrokeCap.Round)
                3 -> for (i in 0..3) drawLine(Color(0xffff859a), p + Offset(if (i % 2 == 0) -k * .25f else k * .25f, k * (.4f - i * .12f)), p + Offset(if (i % 2 == 0) k * .25f else -k * .25f, k * (.28f - i * .12f)), 6f, StrokeCap.Round)
                else -> label(m, "U", p, Color(0xffff859a), 22, true) } }
            val b = if (way.isEmpty()) at(l.start) else { val i = t.value.toInt().coerceAtMost(way.size - 1); val a = at(way[i]); val n = at(way[minOf(i + 1, way.size - 1)]); a + (n - a) * (t.value - i) }
            drawCircle(Color.White, k * .2f, b)
        }
        BigButton("Drop the ball") { way = emptyList(); way = Journey.roll(l, tools); if (Journey.solved(l, tools)) edit { copy(built = (built + level).distinct()) } }
        if (way.isNotEmpty() && t.value >= way.size - 1) { if (way.last() == l.goal) { Verdict(true, "The ball reaches the flag with ${tools.size} ${if (tools.size == 1) "tool" else "tools"}."); if (level < Journey.LEVELS.lastIndex) Link("Next task") { level++ } } else DText("The ball stops here. Change one tool and try again.") }
        DText("Ramps roll the ball to one side. A fan lifts it four squares. A spring lifts it two. A magnet stops its sideways movement.")
    }
}

/** Questions from different lessons: own multiple-choice cards first, then the lessons in the app. */
@Composable
private fun locks(seed: Int): List<Ai.Mcq> {
    val l by produceState(emptyList<Ai.Mcq>(), seed) {
        value = withContext(Dispatchers.IO) {
            val own = App.db.cards().all().filter { !it.suspended && it.optionList().size in 2..6 && it.answer in it.optionList().indices }.groupBy { it.videoId }.values.shuffled(Random(seed)).take(3).map { c -> c.random(Random(seed)).let { Ai.Mcq(it.front, it.optionList(), it.answer, it.explain, it.at) } }
            own + Toons.all().groupBy { it.group }.values.shuffled(Random(seed)).map { it.random(Random(seed)).questions.random(Random(seed)) }
        }
    }
    return l
}

@Composable
private fun Mystery(w: World, short: Boolean, edit: (World.() -> World) -> Unit) {
    val all = Journey.STORIES.filter { it.short == short }
    var title by rememberSaveable(short) { mutableStateOf(all[0].title) }
    val s = all.first { it.title == title }
    var room by rememberSaveable(title) { mutableStateOf("start") }
    var path by rememberSaveable(title) { mutableStateOf("start") }
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt(1000)) }
    val q = locks(seed)
    Choices(all.map { it.title }, title) { title = it }
    DText(if (short) "A short adventure for one sitting. There is no daily task." else "Your question decides the way through the story. Each door needs an idea from a different lesson.")
    val r = s.rooms.getValue(room)
    val depth = path.split('>').size
    Canvas(panel("Corridor with ${r.doors.size} doors", 2f, Color(0xff171a2e))) {
        val c = Offset(size.width / 2, size.height * .45f)
        for (p in listOf(Offset.Zero, Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height))) drawLine(Color(0xff4a4e78), p, c, 3f)
        for (i in 1..4) { val k = i / 5f; drawRect(Color(0xff4a4e78).copy(alpha = .5f), c * (1 - k), Size(size.width * k, size.height * k), style = Stroke(2f)) }
        val n = maxOf(1, r.doors.size)
        repeat(n) { i -> val x = size.width * (i + 1) / (n + 1f); val dw = size.width * .1f; val dh = size.height * .55f; drawRect(if (r.doors.isEmpty()) Color(0xffffd36e) else listOf(Color(0xffd9583b), Color(0xff2f7fc1), Color(0xff3b8f5a))[(i + depth) % 3], Offset(x - dw / 2, size.height * .38f), Size(dw, dh)); drawCircle(Color.White, 6f, Offset(x + dw * .3f, size.height * .68f)) }
    }
    Text(r.text, style = MaterialTheme.typography.bodyLarge)
    if (r.doors.isEmpty()) {
        LaunchedEffect(room) { val e = "$title · $room"; if (e !in w.ends) edit { copy(ends = ends + e) } }
        val ends = s.rooms.keys.count { it.startsWith("end") }
        Verdict(true, "The end. You found ${w.ends.count { it.startsWith("$title ·") }.coerceAtLeast(1)} of $ends endings.")
        BigButton("Read it again with another question") { room = "start"; path = "start"; seed++ }
        return
    }
    val lock = q.getOrNull((depth - 1) % maxOf(1, q.size))
    var pick by rememberSaveable(path, seed) { mutableStateOf<Int?>(null) }
    if (r.lock && lock != null) { Head("The door is locked"); QuizChoices(lock, pick) { pick = it } }
    val free = !r.lock || lock == null || pick == lock.answer
    if (free) r.doors.forEach { d -> BigButton(d.text) { path += ">" + d.to; room = d.to } }
    else if (pick != null) BigButton("Try another lock") { seed++ }
}

@Composable
private fun Pages(w: World, edit: (World.() -> World) -> Unit) {
    var at by rememberSaveable { mutableIntStateOf(Journey.PAGES.indices.firstOrNull { it !in w.pages } ?: 0) }
    val p = Journey.PAGES[at]
    key(at) {
        val mixed = remember { Journey.mix(p.lines.size, at + 3) }
        var order by remember { mutableStateOf(emptyList<Int>()) }
        DText("The page is torn. Tap the sentences in the order of the argument: observation first, then the conclusion, then the test.")
        Text("${p.title}  ·  ${w.pages.size} of ${Journey.PAGES.size} pages found", style = MaterialTheme.typography.titleMedium)
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Color(0xfff1e3c0)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { p.lines.indices.forEach { i -> Text(order.getOrNull(i)?.let { p.lines[it] } ?: "· · ·", color = Color(0xff3a2a1a)) } }
        mixed.filter { it !in order }.forEach { i -> Link(p.lines[i]) { order = order + i } }
        if (order.isNotEmpty() && order.size < p.lines.size) Link("Take the last one back") { order = order.dropLast(1) }
        if (order.size == p.lines.size) {
            if (order == p.lines.indices.toList()) { LaunchedEffect(Unit) { edit { copy(pages = (pages + at).distinct()) } }; Verdict(true, "The argument holds together. The page is back in the book."); BigButton("Next page") { at = (at + 1) % Journey.PAGES.size } }
            else { val bad = order.indices.first { order[it] != it }; Verdict(false, "Line ${bad + 1} does not fit yet. What must the reader know first?"); Link("Take it from there") { order = order.take(bad) } }
        }
    }
}

@Composable
private fun Discoveries() {
    var name by rememberSaveable { mutableStateOf("Newton") }
    val m = rememberTextMeasurer()
    val row = remember {
        val out = mutableMapOf<String, Int>()
        val by = Journey.MINDS.associateBy { it.name }
        fun r(n: String): Int { val k = (by.getValue(n).from.keys.maxOfOrNull { r(it) } ?: -1) + 1; out[n] = k; return k }
        Journey.MINDS.forEach { r(it.name) }
        out
    }
    val rows = remember { Journey.MINDS.groupBy { row.getValue(it.name) }.toSortedMap() }
    fun DrawScope.spot(n: String): Offset { val r = row.getValue(n); val l = rows.getValue(r); return Offset(size.width * (l.indexOfFirst { it.name == n } + .5f) / l.size, size.height * (r + .5f) / rows.size) }
    DText("Lines go from an idea to the people who used it. Tap a name.")
    Canvas(panel("Family tree of ${Journey.MINDS.size} discoveries", .72f).pointerInput(Unit) { detectTapGestures { o -> val r = (o.y * rows.size / size.height).toInt().coerceIn(0, rows.size - 1); val l = rows.getValue(r); name = l[(o.x * l.size / size.width).toInt().coerceIn(0, l.size - 1)].name } }) {
        Journey.MINDS.forEach { x -> x.from.keys.forEach { f -> val on = x.name == name || f == name; val a = spot(f); val b = spot(x.name); drawPath(Path().apply { moveTo(a.x, a.y); cubicTo(a.x, (a.y + b.y) / 2, b.x, (a.y + b.y) / 2, b.x, b.y) }, if (on) Color(0xffffbe69) else Color(0xff3d6478), style = Stroke(if (on) 7f else 3f)) } }
        Journey.MINDS.forEach { x -> val c = spot(x.name); drawCircle(if (x.name == name) Color(0xffffbe69) else Color(0xff56efd1), 9.dp.toPx(), c); label(m, x.name.substringAfterLast(' ').ifEmpty { x.name }, c + Offset(0f, 17.dp.toPx()), Color.White, 10, true) }
    }
    val x = Journey.MINDS.first { it.name == name }
    CardBox { Text("${x.name}, ${x.year}", style = MaterialTheme.typography.headlineSmall); DText(x.made); x.from.forEach { (n, why) -> Link("← $n") { name = n }; DText(why) }; Journey.MINDS.filter { name in it.from }.forEach { n -> Link("→ ${n.name}") { name = n.name }; DText(n.from.getValue(name)) } }
    DText("This is a small selection. Many other people worked on each step.")
}

@Composable
private fun Friend(w: World, edit: (World.() -> World) -> Unit) {
    val ctx = LocalContext.current
    val t = beat()
    val hat = w.hat
    Canvas(panel("Pip" + if (hat.any { '#' in it }) " with your hat" else "", 1.7f, Color(0xff122043))) {
        val u = size.height / 190f; val c = Offset(size.width / 2, size.height * .6f + 8 * sin(t * 12.56f) * u); val col = Color(0xff62e5c5)
        drawCircle(col, 44 * u, c); drawCircle(Color(0xff10203d), 34 * u, c + Offset(0f, 3 * u)); for (s in listOf(-1, 1)) { drawCircle(Color.White, 6 * u, c + Offset(13f * s * u, 0f)); drawCircle(col, 3 * u, c + Offset(13f * s * u, 1f)) }; drawArc(col, 20f, 140f, false, c + Offset(-8 * u, 8 * u), Size(16 * u, 10 * u), style = Stroke(3 * u))
        val k = 5.2f * u; hat.forEachIndexed { y, l -> l.forEachIndexed { x, ch -> if (ch == '#') drawRect(Color(0xffff8f6b), Offset(c.x + (x - hat[0].length / 2f) * k, c.y - 38 * u + (y - hat.size) * k), Size(k + .5f, k + .5f)) } }
    }
    val left = Journey.BELIEFS.indices.filter { it !in w.taught }
    Head("Pip believes something")
    if (left.isEmpty()) { DText("You corrected all of Pip’s wrong ideas."); Link("Start again") { edit { copy(taught = emptyList()) } } }
    else {
        val i = left.first(); val b = Journey.BELIEFS[i]
        key(i) {
            var pick by remember { mutableIntStateOf(-1) }
            CardBox { Text("“${b.says}”", style = MaterialTheme.typography.titleMedium); DText("Which answer helps Pip to understand?"); val order = remember { b.teach.indices.shuffled(Random(i)) }; order.forEach { k -> Link(b.teach[k]) { pick = k } }; if (pick == b.right) { Verdict(true, "Pip: “${b.after}”"); BigButton("Next idea") { edit { copy(taught = taught + i) } } } else if (pick >= 0) DText("Pip: “Hm. This is maybe true, but I still think the same.”") }
        }
    }
    Head("Your unfinished project")
    Tick("Pip may ask about my projects", w.invited) { edit { copy(invited = it) } }
    if (w.invited) {
        val open = remember { com.lockedin.morning.App.ctx.getSharedPreferences("projects", 0).all.filterKeys { it.startsWith("project.") }.values.mapNotNull { ProjectBook.read(it.toString()) }.filter { !it.complete } }
        var n by rememberSaveable { mutableIntStateOf(0) }
        if (open.isEmpty()) DText("You have no unfinished project.")
        else { val p = open[n % open.size]; val step = p.plan.firstOrNull { it.active && !it.done }; DText("Pip: “" + listOf("How is “${p.title}”? ${step?.let { "I am curious about “${it.title}”." } ?: "What is its first step?"}", "What would be the smallest next thing for “${p.title}”?", "Who will be happy when “${p.title}” is finished?")[n / open.size % 3] + "”"); Link("Ask me something else") { n++ } }
    }
    Head("Pixel hat")
    DText("Paste pixel art from Actions → Pixel workshop. Use # for colour and . for empty. The maximum is 16 × 12.")
    var art by remember { mutableStateOf(hat.joinToString("\n")) }
    DField("Pixel art", art, 400) { art = it }
    val rows = art.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val ok = rows.isNotEmpty() && rows.size <= 12 && rows[0].length <= 16 && rows.all { r -> r.length == rows[0].length && r.all { it == '#' || it == '.' } } && rows.any { '#' in it }
    Row { Link("Paste") { art = ctx.getSystemService(android.content.ClipboardManager::class.java)?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.take(400).orEmpty() }; Link("Wear it", ok) { edit { copy(hat = rows) } }; Link("Take it off", hat.isNotEmpty()) { edit { copy(hat = emptyList()) } } }
    if (art.isNotBlank() && !ok) DText("Each row must have the same width and only # and .")
}

@Composable
private fun Expedition(w: World, edit: (World.() -> World) -> Unit) {
    var goal by rememberSaveable { mutableStateOf("") }
    var who by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf(Journey.ROLES[0]) }
    DText("Each person brings a different kind of knowledge. The team can leave with two people and three kinds.")
    Receive("Code of an expedition") { p -> val t = Packs.read(p, "trip", Journey.Trip.serializer()); if (t == null) "This code has no expedition." else { edit { val old = trips.find { it.id == t.id }; copy(trips = if (old == null) trips + t else trips.map { if (it.id == t.id) Journey.join(it, t) else it }) }; null } }
    DField("New expedition: where to, and why?", goal, 120) { goal = it }
    Link("Start it", goal.isNotBlank()) { edit { copy(trips = trips + Journey.Trip(java.util.UUID.randomUUID().toString(), goal.trim())) }; goal = "" }
    w.trips.asReversed().forEach { t ->
        CardBox {
            Text(t.goal, style = MaterialTheme.typography.titleMedium)
            val m = rememberTextMeasurer()
            Canvas(panel("Boat with ${t.offers.map { it.role }.distinct().size} kinds of knowledge", 2.4f, Color(0xff9fd3ec))) {
                drawRect(Color(0xff2f7fc1), Offset(0f, size.height * .72f), Size(size.width, size.height * .3f)); val x = size.width * (if (Journey.ready(t)) .62f else .3f); val y = size.height * .72f
                drawPath(Path().apply { moveTo(x - 90.dp.toPx(), y - 18.dp.toPx()); lineTo(x + 90.dp.toPx(), y - 18.dp.toPx()); lineTo(x + 66.dp.toPx(), y + 14.dp.toPx()); lineTo(x - 66.dp.toPx(), y + 14.dp.toPx()); close() }, Color(0xff7d4f29))
                Journey.ROLES.forEachIndexed { i, r -> val on = t.offers.any { it.role == r }; val c = Offset(x + (i - 2) * 32.dp.toPx(), y - 32.dp.toPx()); drawCircle(if (on) blocks[i] else Color.White.copy(alpha = .5f), 12.dp.toPx(), c); label(m, r.take(1), c, if (on) Color.Black else Color.Gray, 13, true) }
            }
            t.offers.forEach { DText("${it.who} · ${it.role.substringBefore(':')}: ${it.text}") }
            if (Journey.ready(t)) Verdict(true, "The team is complete. You can leave.")
            Head("Your part")
            DField("Your name", who, 30) { who = it }
            Choices(Journey.ROLES, role) { role = it }
            DField("What do you know about it?", text, 500) { text = it }
            Link("Add my part", who.isNotBlank() && text.split(' ').size >= 5) { edit { copy(trips = trips.map { if (it.id == t.id) Journey.join(Journey.Trip(it.id, it.goal, listOf(Journey.Offer(who.trim(), role, text.trim()))), it) else it }) }; text = "" }
            Send("Send to the team", "Expedition") { "Join my expedition “${t.goal}” in LockedIn:\n" + Packs.wrap("trip", Journey.Trip.serializer(), t) }
            Delete(t.id) { edit { copy(trips = trips.filter { it.id != t.id }) } }
        }
    }
}

@Composable
private fun Guide(w: World, edit: (World.() -> World) -> Unit) {
    val ctx = LocalContext.current
    var idea by rememberSaveable { mutableStateOf("") }
    DText("Collect real examples from your day. An idea that you photographed is easier to remember.")
    DField("Idea, for example “lever” or “symmetry”", idea, 60) { idea = it }
    if (idea.isNotBlank()) AddPhoto("Add a photo of “$idea”.") { f -> edit { copy(finds = finds + Journey.Find(f, idea.trim(), "", Time.todayDate().toEpochDay())) }; idea = "" }
    DText("${w.finds.map { it.idea.lowercase() }.distinct().size} ideas in your guide")
    w.finds.asReversed().forEach { x ->
        key(x.file) {
            CardBox {
                TapPhoto(x.file, x.idea, {}) {}
                Text(x.idea, style = MaterialTheme.typography.titleMedium)
                var note by remember { mutableStateOf(x.note) }
                DField("Where do you see the idea in this photo?", note, 300) { t -> note = t; edit { copy(finds = finds.map { if (it.file == x.file) it.copy(note = t) else it }) } }
                Delete(x.file) { PictureFiles.delete(ctx, x.file); edit { copy(finds = finds.filter { it.file != x.file }) } }
            }
        }
    }
}

@Composable
private fun OldPlace(w: World, edit: (World.() -> World) -> Unit) {
    val p = w.place
    if (p == null) {
        var name by rememberSaveable { mutableStateOf("") }
        var text by rememberSaveable { mutableStateOf("") }
        DText("Rebuild a historical place from a source. Each part of the building needs a sentence that supports it.")
        DField("Name of the place", name, 80) { name = it }
        DField("Paste the text of your source", text, 20_000) { text = it }
        BigButton("Start", enabled = name.isNotBlank() && Journey.sentences(text).isNotEmpty()) { edit { copy(place = Journey.Place(name.trim(), text.trim())) } }
        return
    }
    fun n(part: String) = p.facts.find { it.part == part }?.value ?: 0
    Text(p.name, style = MaterialTheme.typography.headlineSmall)
    Canvas(panel("${p.name}: " + p.facts.joinToString { "${it.value} ${it.part}" }, 1.4f, Color(0xffcfe3ee))) {
        val stone = Color(0xffd9c39a); val dark = Color(0xff8f7850); val ground = size.height * .88f
        drawRect(Color(0xffa9b77c), Offset(0f, ground), Size(size.width, size.height - ground))
        val x = size.width * .2f; val ww = size.width * .6f; val floors = n("Floors").coerceAtLeast(1); val fh = size.height * .5f / maxOf(floors, 2)
        repeat(n("Towers")) { i -> val tx = if (n("Towers") == 1) size.width / 2 else x - 20 + (ww + 40) * i / (n("Towers") - 1); drawRect(dark, Offset(tx - 16.dp.toPx(), ground - fh * floors - 58.dp.toPx()), Size(32.dp.toPx(), fh * floors + 58.dp.toPx())) }
        if (n("Dome") > 0) drawArc(Color(0xff5f8f8b), 180f, 180f, true, Offset(size.width / 2 - ww * .2f, ground - fh * floors - ww * .2f), Size(ww * .4f, ww * .4f))
        if (p.facts.isNotEmpty()) repeat(floors) { i -> drawRect(stone, Offset(x, ground - fh * (i + 1)), Size(ww, fh - 3)) }
        repeat(n("Columns")) { i -> val cx = x + ww * (i + .5f) / n("Columns"); drawRect(Color(0xfff3e6c8), Offset(cx - 5.dp.toPx(), ground - fh * floors), Size(10.dp.toPx(), fh * floors)); drawRect(dark, Offset(cx - 8.dp.toPx(), ground - fh * floors - 4), Size(16.dp.toPx(), 9f)) }
        fun open(count: Int, y: Float, h: Float, arch: Boolean) = repeat(count) { i -> val cx = x + ww * (i + .5f) / count; val dw = minOf(ww / count * .5f, 22.dp.toPx()); drawRect(Color(0xff3a2a1a), Offset(cx - dw / 2, y - h), Size(dw, h)); if (arch) drawCircle(Color(0xff3a2a1a), dw / 2, Offset(cx, y - h)) }
        open(n("Arches"), ground - if (floors > 1) fh * (floors - 1) + 6 else 0f, fh * .5f, true); open(n("Doors"), ground, fh * .55f, false)
    }
    var s by rememberSaveable { mutableStateOf("") }
    var part by rememberSaveable { mutableStateOf(Journey.PARTS[0].first) }
    var many by rememberSaveable { mutableIntStateOf(1) }
    p.facts.forEach { f -> DText("${f.value} × ${f.part}: “${f.sentence}”"); Link("Remove") { edit { copy(place = p.copy(facts = p.facts - f)) } } }
    Head("Add a part")
    Choices(Journey.PARTS.map { it.first }, part) { part = it }
    com.lockedin.morning.ui.puzzle.Fine("How many", many.coerceAtMost(Journey.PARTS.first { it.first == part }.second), 1, Journey.PARTS.first { it.first == part }.second) { many = it }
    DText("Which sentence says this?")
    Choices(Journey.sentences(p.source).take(40), s) { s = it }
    if (s.isNotEmpty() && !Journey.supports(s, part)) DText("This sentence does not name ${part.lowercase()}. Choose a different sentence, or leave this part out.")
    BigButton("Build it", enabled = s.isNotEmpty() && Journey.supports(s, part)) { edit { copy(place = p.copy(facts = p.facts.filter { it.part != part } + Journey.Fact(part, many.coerceAtMost(Journey.PARTS.first { it.first == part }.second), s))) }; s = "" }
    DText("Parts without a sentence stay empty. This is honest: the source does not say it.")
    Delete(p.name, "Remove this place") { edit { copy(place = null) } }
}

@Composable
private fun ProjectLand() {
    val ctx = LocalContext.current
    val all = remember { com.lockedin.morning.App.ctx.getSharedPreferences("projects", 0).all.filterKeys { it.startsWith("project.") }.values.mapNotNull { ProjectBook.read(it.toString()) }.sortedBy { it.title } }
    var id by rememberSaveable { mutableStateOf(com.lockedin.morning.App.ctx.getSharedPreferences("projects", 0).getString("last", "").orEmpty()) }
    val p = all.find { it.id == id } ?: all.firstOrNull()
    if (p == null) { DText("Create a project in the study desk first. Then its land appears here."); return }
    Choices(all.map { it.title }, p.title) { t -> id = all.first { it.title == t }.id }
    val write = p.claims.values.count { it.isNotBlank() } + if (p.note.isBlank()) 0 else 1
    val test = p.trials.size
    val build = p.files.size + p.supplies.count { it.used > 0 }
    val done = p.plan.count { it.done }
    val sum = (write + test + build + done).coerceAtLeast(1)
    Canvas(panel("Land of ${p.title}: $done finished steps, $test tests, $build files and supplies, $write claims and notes", 1.4f, Color(0xffbfe0ee))) {
        val ground = size.height * .6f; drawRect(Color(0xff86b66a), Offset(0f, ground), Size(size.width, size.height))
        drawRect(Color(0xff3f8fc4), Offset(size.width * (1 - .45f * write / sum), ground), Size(size.width, size.height * .4f))
        val r = Random(p.id.hashCode())
        repeat(done.coerceAtMost(20)) { val c = Offset(size.width * r.nextFloat() * .55f, ground + size.height * .3f * r.nextFloat()); drawRect(Color(0xff6b4a33), c, Size(9f, 40f)); drawCircle(Color(0xff2f7d43), 15.dp.toPx(), c) }
        repeat(test.coerceAtMost(8)) { i -> val x = size.width * (.1f + i * .11f); val h = size.height * (.16f + i % 3 * .07f); drawPath(Path().apply { moveTo(x - h * .7f, ground); lineTo(x, ground - h); lineTo(x + h * .7f, ground); close() }, Color(0xff8d99a6)); drawPath(Path().apply { moveTo(x - h * .2f, ground - h * .72f); lineTo(x, ground - h); lineTo(x + h * .2f, ground - h * .72f); close() }, Color.White) }
        repeat(build.coerceAtMost(10)) { i -> val x = size.width * (.06f + i * .085f); drawRect(Color(0xffd98c5f), Offset(x, size.height * .84f), Size(16.dp.toPx(), 14.dp.toPx())); drawPath(Path().apply { moveTo(x - 4, size.height * .84f); lineTo(x + 8.dp.toPx(), size.height * .84f - 10.dp.toPx()); lineTo(x + 16.dp.toPx() + 4, size.height * .84f); close() }, Color(0xff8d4a3a)) }
    }
    DText("Trees: $done finished steps. Mountains: $test tests. Houses: $build files and used supplies. Lake: $write claims and notes.")
}

@Composable
private fun Archive(b: Held<Journey.Book>) {
    var name by rememberSaveable { mutableStateOf("") }
    var at by rememberSaveable { mutableIntStateOf(-1) }
    DText("When a new term starts, keep this world and begin a new one. You can visit an old world, but it does not change again. Photos stay in it.")
    DField("Name of the new term", name, 40) { name = it }
    var sure by remember { mutableStateOf(false) }
    BigButton(if (sure) "Tap again to start $name" else "Start a new world", enabled = name.isNotBlank()) { if (sure) { b.set(Journey.newTerm(b.v, name.trim())); name = ""; sure = false } else sure = true }
    b.v.old.forEachIndexed { i, w ->
        DLink(w.term, "${w.scene.size} blocks · ${w.stars.size} stars · ${w.chapters.size} pages · ${w.finds.size} finds") { at = if (at == i) -1 else i }
        if (at == i) {
            if (w.goal.isNotBlank()) DText("Goal: ${w.goal}")
            Canvas(panel("Old scene", 1f, Color(0xff9fd3ec))) { town(w.scene) }
            w.chapters.forEach { DText("${it.title}: ${it.text}" + if (it.note.isBlank()) "" else "\nLater: ${it.note}") }
            w.lines.forEach { DText("${w.stars[it.a].name} ↔ ${w.stars[it.b].name}: ${it.why}") }
            w.finds.forEach { f -> TapPhoto(f.file, f.idea, {}) {}; DText("${f.idea}: ${f.note}") }
        }
    }
}
