package com.lockedin.morning.ui.world

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path as APath
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.PictureFiles
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Mistakes
import com.lockedin.morning.learn.SkillBook
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.learn.world.Journey
import com.lockedin.morning.learn.world.Prizes
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.*
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.puzzle.puzzles
import com.lockedin.morning.ui.theme.BigButton
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Background, main and accent colour of each style. */
internal fun style(name: String): Triple<Color, Color, Color> =
    when (name) {
        "Lagoon" -> Triple(Color(0xffd9f1ee), Color(0xff0f6d78), Color(0xffff8f6b))
        "Ember" -> Triple(Color(0xff3a1f1b), Color(0xffffb36b), Color(0xffe4572e))
        "Meadow" -> Triple(Color(0xffeaf3d6), Color(0xff3c6e2f), Color(0xffd6a419))
        "Midnight" -> Triple(Color(0xff131a33), Color(0xffc9d6ff), Color(0xffffd36e))
        else -> Triple(Color(0xfffbf6ea), Color(0xff26324a), Color(0xffd9583b))
    }

/** The same prize always gives the same rosette. */
@Composable
internal fun Rosette(id: String, look: String, loud: Int, modifier: Modifier = Modifier) {
    val still = remember { !canMove() }
    val spin = if (loud >= 3 && !still) rememberInfiniteTransition(label = "prize").animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "turn").value else 0f
    val (bg, main, hot) = style(look)
    Canvas(modifier.clip(MaterialTheme.shapes.medium).background(bg).semantics { contentDescription = "Rosette of this mark" }) {
        val h = id.hashCode()
        val petals = 5 + Math.floorMod(h, 8)
        val r = size.minDimension * .36f
        rotate(spin) {
            for (ring in 0..1) for (i in 0 until petals) {
                val a = (i + ring * .5f) * 2 * Math.PI / petals
                val far = r * if (ring == 0) 1f else .62f
                drawLine(if (ring == 0) main else hot, center + Offset(cos(a).toFloat(), sin(a).toFloat()) * r * .25f, center + Offset(cos(a).toFloat(), sin(a).toFloat()) * far, r * (.16f + Math.floorMod(h shr 4, 4) * .05f), StrokeCap.Round)
            }
        }
        drawCircle(bg, r * .22f, center); drawCircle(hot, r * .14f, center)
        if (loud >= 2) for (i in 0 until 18) { val a = i * 2.399; val d = size.maxDimension * (.3f + (i * 37 % 100) / 400f); drawCircle(if (i % 2 == 0) hot else main, 3.dp.toPx(), center + Offset((cos(a) * d).toFloat(), (sin(a) * d * .5).toFloat())) }
    }
}

/** True when the phone allows movement. */
internal fun canMove() = !com.lockedin.morning.learn.ease.Ease.now.calm && !com.lockedin.morning.App.settings.lowMotion && android.animation.ValueAnimator.areAnimatorsEnabled()

@Composable
internal fun PrizeDesk() {
    val b = hold(Prizes.shelf)
    var tab by rememberSaveable { mutableStateOf("Marks") }
    val today = remember { Time.todayDate().toEpochDay() }
    LaunchedEffect(Unit) {
        val mistakes = withContext(Dispatchers.IO) { (Exams.all().map { it.id } + "").flatMap { Mistakes.list(it) } }
        var n = b.v
        Prizes.oldMistakes(mistakes).forEach { n = Prizes.give(n, "old-${it.id}", "Old mistake, gone: ${it.topic}", "It was in your notebook for three weeks or more, and you solved it again.", today) }
        if (n != b.v) b.set(n)
    }
    DText("These marks are for things that you did well, not for time. They have no points and no ranking.")
    Choices(listOf("Marks", "Agreement", "Own reward", "Explain", "Connect", "Surprise", "Thank you", "Course", "Keepsake", "How it was made", "Settings"), tab) { tab = it }
    when (tab) {
        "Marks" -> Marks(b, today)
        "Agreement" -> Agreement(b, today)
        "Own reward" -> Goals(b, today)
        "Explain" -> Audiences(b, today)
        "Connect" -> Connect(b, today)
        "Surprise" -> Surprise(b)
        "Thank you" -> Tokens(b, today)
        "Course" -> Courses(b, today)
        "Keepsake" -> Keepsake(b)
        "How it was made" -> puzzles.filter { it.id in Prizes.MAKING }.forEach { p -> val won = com.lockedin.morning.learn.Workflows.local.getInt("puzzle.${p.id}", 0) > 0; CardBox { Text(p.name, style = MaterialTheme.typography.titleMedium); DText(if (won) Prizes.MAKING.getValue(p.id) else "Solve this puzzle one time. Then you can read how it was made.") } }
        else -> {
            Head("When do you see a new mark?")
            Choices(listOf("Immediately", "On Sunday"), if (b.v.weekly) "On Sunday" else "Immediately") { b.edit { copy(weekly = it == "On Sunday") } }
            Head("How loud is it?")
            Choices(Prizes.LOUD, Prizes.LOUD[b.v.loud]) { b.edit { copy(loud = Prizes.LOUD.indexOf(it)) } }
            if (b.v.loud > 0) Rosette("sample", b.v.style, b.v.loud, Modifier.fillMaxWidth().height(if (b.v.loud >= 3) 260.dp else 130.dp))
            val open = Prizes.styles(b.v.links)
            Head("Style")
            Choices(open, b.v.style) { b.edit { copy(style = it) } }
            if (open.size < Prizes.STYLES.size) DText("A connection between two different subjects opens the next style.")
        }
    }
}

@Composable
private fun Marks(b: Held<Prizes.Book>, today: Long) {
    val new = Prizes.waiting(b.v, today)
    val closed = b.v.prizes.count { !it.seen && Prizes.opens(it, b.v.weekly) > today }
    new.firstOrNull()?.let { p ->
        CardBox {
            if (b.v.loud > 0) Rosette(p.id, b.v.style, b.v.loud, Modifier.fillMaxWidth().height(if (b.v.loud >= 3) 260.dp else 130.dp))
            Text(p.title, style = MaterialTheme.typography.headlineSmall)
            DText(p.why)
            BigButton(if (new.size > 1) "Next of ${new.size}" else "Keep it") { b.edit { copy(prizes = prizes.map { if (it.id == p.id) it.copy(seen = true) else it }) } }
        }
    }
    if (closed > 0) DText("$closed ${if (closed == 1) "mark opens" else "marks open"} on Sunday.")
    if (b.v.prizes.isEmpty()) DText("No marks yet. Explain a topic to two different people, repair an old mistake or connect two subjects.")
    b.v.prizes.filter { it.seen }.asReversed().forEach { p ->
        key(p.id) {
            var open by remember { mutableStateOf(false) }
            CardBox {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Rosette(p.id, b.v.style, 0, Modifier.size(64.dp))
                    Column { Text(p.own.ifEmpty { p.title }, style = MaterialTheme.typography.titleMedium); DText((if (p.own.isEmpty()) "" else p.title + ". ") + p.why); if (p.meaning.isNotEmpty()) DText("Why it matters to me: ${p.meaning}") }
                }
                Row { Link(if (open) "Close" else "Give it your own name") { open = !open }; Link(if (b.v.widget == p.id) "✓ On the Study widget" else "Show on my home screen") { b.edit { copy(widget = if (widget == p.id) "" else p.id) } } }
                if (open) {
                    var meaning by remember { mutableStateOf(p.meaning) }
                    var name by remember { mutableStateOf(p.own) }
                    DField("Why did this matter to you?", meaning, 300) { meaning = it }
                    DField("Your name for it", name, 60) { name = it }
                    Link("Save", name.isNotBlank() && Prizes.words(meaning) >= 4) { b.edit { copy(prizes = prizes.map { if (it.id == p.id) it.copy(own = name.trim(), meaning = meaning.trim()) else it }) }; open = false }
                    if (Prizes.words(meaning) < 4) DText("Write four words or more. Then you can name it.")
                }
            }
        }
    }
    if (b.v.widget.isNotEmpty()) DText("The Study widget shows this mark when it has its full height and no exam is near. Only your phone shows it.")
}

@Composable
private fun Agreement(b: Held<Prizes.Book>, today: Long) {
    var now by remember { mutableIntStateOf(Time.minuteOfDay()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(10_000); now = Time.minuteOfDay() } }
    var len by rememberSaveable { mutableIntStateOf(30) }
    val stop = b.v.stop.takeIf { b.v.stopDay == today } ?: -1
    DText("Agree on an end before you start. The mark is for the stop, not for more time.")
    if (stop < 0) { Fine("I study for", len, 5, 180, " min") { len = it }; BigButton("Stop at ${Time.hhmm((now + len) % 1440)}", enabled = now + len < 1440) { b.edit { copy(stop = now + len, stopDay = today) } }; return }
    Text("Stop at ${Time.hhmm(stop)}", style = MaterialTheme.typography.headlineSmall)
    Canvas(Modifier.fillMaxWidth().height(90.dp).semantics { contentDescription = "Time to the agreed stop" }) {
        val left = ((stop - now).coerceIn(0, 60)) / 60f
        val (_, main, hot) = style("Paper")
        drawLine(main, Offset(10f, size.height * .7f), Offset(size.width - 10f, size.height * .7f), 6f)
        drawLine(hot, Offset(size.width - 20f, size.height * .15f), Offset(size.width - 20f, size.height * .85f), 10f)
        drawCircle(main, 14.dp.toPx(), Offset((size.width - 40f) * (1 - left), size.height * .7f - 14.dp.toPx()))
    }
    if (now > stop + 5) { DText("The agreed time is ${now - stop} minutes ago. This is not a problem. Make a new agreement when you want one."); Link("New agreement") { b.edit { copy(stop = -1) } } }
    else BigButton(if (now < stop - 10) "I stop now, earlier" else "I stop now") {
        val good = Prizes.kept(stop, now)
        b.edit { (if (good) Prizes.give(this, "stop-$today", "You stopped as agreed", "You said ${Time.hhmm(stop)} and stopped at ${Time.hhmm(now)}.", today) else this).copy(stop = -1) }
    }
}

@Composable
private fun Goals(b: Held<Prizes.Book>, today: Long) {
    b.v.goals.forEach { g ->
        CardBox {
            Text(g.reward, style = MaterialTheme.typography.titleMedium)
            Canvas(Modifier.fillMaxWidth().height(34.dp).semantics { contentDescription = "${g.done.size} of ${g.steps.size} parts" }) { val (_, main, hot) = style(b.v.style); val w = size.width / g.steps.size; g.steps.indices.forEach { i -> drawRoundRect(if (i in g.done) hot else main.copy(alpha = .15f), Offset(i * w + 3, 4f), Size(w - 6, size.height - 8), androidx.compose.ui.geometry.CornerRadius(10f)) } }
            g.steps.forEachIndexed { i, s -> Tick(s, i in g.done) { on -> b.edit { val n = g.copy(done = if (on) g.done + i else g.done - i); val c = copy(goals = goals.map { if (it.id == g.id) n else it }); if (n.done.size == n.steps.size) Prizes.give(c, "goal-${g.id}", "Earned: ${g.reward}", "All ${g.steps.size} parts are ready. Now enjoy it.", today) else c } } }
            Delete(g.id) { b.edit { copy(goals = goals.filter { it.id != g.id }) } }
        }
    }
    var reward by rememberSaveable { mutableStateOf("") }
    var steps by rememberSaveable { mutableStateOf("") }
    Head("New reward in parts")
    DField("What do you give yourself?", reward, 80) { reward = it }
    DField("Small milestones, one on each line", steps, 600) { steps = it }
    val l = steps.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(8)
    BigButton("Save", enabled = reward.isNotBlank() && l.size >= 2) { b.edit { copy(goals = goals + Prizes.Goal(Time.now(), reward.trim(), l)) }; reward = ""; steps = "" }
}

@Composable
private fun Audiences(b: Held<Prizes.Book>, today: Long) {
    var topic by rememberSaveable { mutableStateOf("") }
    var who by rememberSaveable { mutableStateOf("A child") }
    var text by rememberSaveable { mutableStateOf("") }
    DText("Explain one topic to two different kinds of people. Ask each person to say it back to you.")
    DField("Topic", topic, 80) { topic = it }
    Choices(listOf("A child", "A friend from another subject", "A parent or grandparent", "An expert"), who) { who = it }
    DField("How did you explain it to this person?", text, 1000) { text = it }
    Row { listOf(true to "They could say it back", false to "Not yet").forEach { (ok, l) -> Link(l, topic.isNotBlank() && Prizes.words(text) >= 8) { b.edit { val c = copy(talks = talks + Prizes.Talk(topic.trim(), who, text.trim(), ok, today)); Prizes.twoAudiences(c.talks).fold(c) { a, t -> Prizes.give(a, "two-$t", "Two audiences: $t", "Two different kinds of people understood your explanation.", today) } }; text = "" } } }
    b.v.talks.groupBy { it.topic.lowercase() }.values.forEach { l -> CardBox { Text(l[0].topic, style = MaterialTheme.typography.titleMedium); l.forEach { DText("${if (it.understood) "✓" else "○"} ${it.audience}: ${it.text}") } } }
}

@Composable
private fun Connect(b: Held<Prizes.Book>, today: Long) {
    val subjects = listOf("Maths", "Physics", "Biology", "Chemistry", "History", "Geography", "Language", "Music", "Art", "Sport", "Economics", "Computing")
    var x by rememberSaveable { mutableStateOf("Biology") }
    var y by rememberSaveable { mutableStateOf("Computing") }
    var why by rememberSaveable { mutableStateOf("") }
    DText("Name one idea that lives in two subjects. A real connection opens a new style for your marks and scenes.")
    Choices(subjects, x) { x = it }
    Choices(subjects - x, y) { y = it }
    DField("What is the same in both?", why, 400) { why = it }
    if (Prizes.words(why) < 8) DText("Write eight words or more.")
    BigButton("Connect", enabled = x != y && Prizes.words(why) >= 8 && b.v.links.none { it.why.equals(why.trim(), true) }) {
        b.edit { val before = Prizes.styles(links).size; val c = copy(links = links + Prizes.Link(x, y, why.trim())); val now = Prizes.styles(c.links); if (now.size > before) Prizes.give(c, "style-${now.last()}", "New style: ${now.last()}", "You connected $x and $y.", today).copy(style = now.last()) else c }
        why = ""
    }
    b.v.links.asReversed().forEach { l -> DText("${l.a} ↔ ${l.b}: ${l.why}") }
}

@Composable
private fun Surprise(b: Held<Prizes.Book>) {
    val hard = remember { Prizes.onceHard(SkillBook.all()) }
    if (hard.isEmpty()) { DText("Record your attempts in Learning city. When a skill was hard first and works alone later, it can come back here as a surprise."); return }
    val s = b.v.surprise.takeIf { it in hard }
    if (s == null) { DText("One skill that was hard for you waits in this box."); BigButton("Open the box") { b.edit { copy(surprise = hard.random()) } }; return }
    val twist = remember(s) { listOf("Do it one time with your other hand or without paper.", "Explain each step aloud while you do it.", "Use an example from your kitchen or your street.", "Do it backwards: start with the result.", "Make a version with a mistake and let somebody find it.").random() }
    CardBox { Text(s, style = MaterialTheme.typography.headlineSmall); val e = SkillBook.all().filter { it.topic == s }; DText("On ${e.first { !it.solo }.date} this was still hard: ${e.first { !it.solo }.problem}"); DText("Today’s challenge: $twist") }
    Row { Link("Done") { b.edit { Prizes.give(this, "surprise-$s", "Back to an old mountain: $s", "It was hard once. Today you did it as a challenge.", Time.todayDate().toEpochDay()).copy(surprise = "") } }; Link("Not today") { b.edit { copy(surprise = "") } } }
}

private val KINDS = mapOf("thanks" to "Thank you for an explanation", "question" to "Your question made my lesson better", "accepted" to "I accept your correction")

@Composable
private fun Tokens(b: Held<Prizes.Book>, today: Long) {
    var kind by rememberSaveable { mutableStateOf("thanks") }
    var text by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableStateOf("") }
    DText("Send one private message to the person who helped you. It goes as a code through your own chat app. Nobody else sees it.")
    Choices(KINDS.values.toList(), KINDS.getValue(kind)) { l -> kind = KINDS.entries.first { it.value == l }.key }
    DField(if (kind == "thanks") "What did the explanation do for you?" else if (kind == "question") "Which question, and what did you change?" else "Which correction was right?", text, 400) { text = it }
    DField("Your name, if you want", from, 40) { from = it }
    if (text.isNotBlank()) { val t = remember(kind, text, from) { Prizes.Token("t" + (text + kind + from).hashCode().toUInt(), kind, text.trim(), from.trim()) }; Send("Send", "Message") { b.edit { copy(sent = (sent + t).distinctBy { it.id }) }; "${KINDS.getValue(kind)} (open with LockedIn): " + Packs.wrap("token", Prizes.Token.serializer(), t) } }
    Head("Your inbox")
    Receive("Code that you received") { p ->
        val t = Packs.read(p, "token", Prizes.Token.serializer())
        when {
            t == null || t.kind !in KINDS -> "This is a different kind of code."
            b.v.sent.any { it.id == t.id } -> "You wrote this message. Only the other person can receive it."
            else -> { b.edit { val c = copy(tokens = (tokens + t).distinctBy { it.id }); val who = t.from.ifEmpty { "Somebody" }; when (t.kind) { "question" -> Prizes.give(c, t.id, "A question that made a lesson better", "$who changed a lesson because of you: ${t.text}", today); "accepted" -> Prizes.give(c, t.id, "A careful correction", "$who accepted it: ${t.text}", today); else -> c } }; null }
        }
    }
    b.v.tokens.asReversed().forEach { t -> CardBox { Text(KINDS.getValue(t.kind), style = MaterialTheme.typography.titleMedium); DText(t.text + if (t.from.isEmpty()) "" else "\n${t.from}"); Delete(t.id) { b.edit { copy(tokens = tokens - t) } } } }
}

@Composable
private fun Courses(b: Held<Prizes.Book>, today: Long) {
    var name by rememberSaveable { mutableStateOf("") }
    var proof by rememberSaveable { mutableStateOf("") }
    DText("A permanent record of a finished course. It has no duration, no date and no comparison with other people.")
    DField("Course", name, 80) { name = it }
    DField("What can you do now that you could not do before?", proof, 400) { proof = it }
    BigButton("Save the record", enabled = name.isNotBlank() && Prizes.words(proof) >= 5 && b.v.courses.none { it.name.equals(name.trim(), true) }) { b.edit { Prizes.give(copy(courses = courses + Prizes.Course(name.trim(), proof.trim())), "course-${name.trim().lowercase()}", "Finished: ${name.trim()}", proof.trim(), today) }; name = ""; proof = "" }
    b.v.courses.forEach { c -> CardBox { Rosette(c.name, b.v.style, 0, Modifier.fillMaxWidth().height(110.dp)); Text(c.name, style = MaterialTheme.typography.headlineSmall); DText("Finished. ${c.proof}") } }
}

@Composable
private fun Keepsake(b: Held<Prizes.Book>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val finds = remember { Journey.shelf.load().now.finds }
    val notes by produceState(emptyList<com.lockedin.morning.data.Video>()) { value = withContext(Dispatchers.IO) { App.db.videos().doneNow().filter { it.notes.isNotBlank() }.take(20) } }
    var lines by remember { mutableStateOf(emptyList<List<Offset>>()) }
    var title by rememberSaveable { mutableStateOf("") }
    var pick by rememberSaveable { mutableStateOf("") }
    var own by rememberSaveable { mutableStateOf("") }
    var pic by rememberSaveable { mutableStateOf("") }
    val (bg, main, hot) = style(b.v.style)
    DField("Title, for example the name of the course", title, 60) { title = it }
    DText("Draw something that belongs to it.")
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.5f).clip(MaterialTheme.shapes.medium).background(bg).semantics { contentDescription = "Drawing area" }.pointerInput(Unit) { detectDragGestures(onDragStart = { lines = lines + listOf(listOf(Offset(it.x / size.width, it.y / size.height))) }) { c, _ -> c.consume(); lines = lines.dropLast(1) + listOf(lines.last() + Offset(c.position.x / size.width, c.position.y / size.height)) } }) {
        lines.forEach { l -> l.zipWithNext().forEach { (a, q) -> drawLine(main, Offset(a.x * size.width, a.y * size.height), Offset(q.x * size.width, q.y * size.height), 8f, StrokeCap.Round) } }
    }
    Link("Undo", lines.isNotEmpty()) { lines = lines.dropLast(1) }
    if (notes.isNotEmpty()) { DText("Take a sentence from your notes, or write one."); Choices(notes.map { it.title.take(40) }, pick) { p -> pick = p; own = notes.first { it.title.take(40) == p }.notes.trim().take(300) } }
    DField("Your words", own, 300) { own = it }
    if (finds.isNotEmpty()) { DText("Photo from your field guide"); Choices(listOf("No photo") + finds.map { it.idea }, pic.ifEmpty { "No photo" }) { pic = if (it == "No photo") "" else it } }
    BigButton("Make the picture", enabled = title.isNotBlank() && (lines.isNotEmpty() || own.isNotBlank())) {
        scope.launch {
            val bmp = withContext(Dispatchers.Default) {
                val w = 1080; val h = 1500
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { out ->
                    val c = android.graphics.Canvas(out); c.drawColor(bg.toArgb())
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = main.toArgb(); style = Paint.Style.STROKE; strokeWidth = 14f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                    finds.find { it.idea == pic }?.let { f -> PictureFiles.load(ctx, f.file, 900) }?.let { b -> val k = minOf(960f / b.width, 600f / b.height); c.drawBitmap(b, null, android.graphics.RectF(60f, 60f, 60 + b.width * k, 60 + b.height * k), null) }
                    lines.forEach { l -> val q = APath(); l.forEachIndexed { i, o -> if (i == 0) q.moveTo(60 + o.x * 960, 60 + o.y * 640) else q.lineTo(60 + o.x * 960, 60 + o.y * 640) }; c.drawPath(q, p) }
                    p.style = Paint.Style.FILL; p.color = hot.toArgb(); c.drawRect(60f, 760f, 260f, 772f, p)
                    val t = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = main.toArgb(); textSize = 76f; typeface = android.graphics.Typeface.DEFAULT_BOLD }
                    fun put(s: String, y: Float): Float { val l = android.text.StaticLayout.Builder.obtain(s, 0, s.length, t, 960).build(); c.save(); c.translate(60f, y); l.draw(c); c.restore(); return y + l.height }
                    val y = put(title.trim(), 800f); t.textSize = 42f; t.typeface = android.graphics.Typeface.DEFAULT; put(own.trim(), y + 30)
                }
            }
            sharePng(ctx, bmp, "keepsake", "Keepsake")
        }
    }
}
