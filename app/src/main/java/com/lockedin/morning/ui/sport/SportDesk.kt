package com.lockedin.morning.ui.sport

import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.sport.Sport
import com.lockedin.morning.learn.sport.Sport.Go
import com.lockedin.morning.learn.sport.Sport.Match
import com.lockedin.morning.learn.sport.Sport.Moment
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DLink
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.puzzle.Verdict
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.extra
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private val turf = Color(0xff1f5b43)
private val chalk = Color(0xfff3f7ee)
private val amber = Color(0xffffc36b)
private val coral = Color(0xffff8a73)

@Composable
internal fun SportDesk() {
    val s = hold(Sport.shelf)
    var tab by rememberSaveable { mutableStateOf("Practice") }
    Choices(listOf("Practice", "Match", "Line-up", "Formation", "Read the body", "Rules", "At home", "Tournament"), tab) { tab = it }
    when (tab) {
        "Practice" -> Practice(s)
        "Match" -> Matches(s)
        "Line-up" -> LineUp(s)
        "Formation" -> Formation()
        "Read the body" -> ReadBody()
        "Rules" -> Rules()
        "At home" -> Sport.HOME.forEach { (skill, name, text) -> CardBox { Text(skill, color = extra.muted); Text(name, style = MaterialTheme.typography.titleMedium); Text(text) } }
        else -> Tournament()
    }
}

@Composable
private fun Practice(s: Held<Sport.Book>) {
    var skill by rememberSaveable { mutableStateOf(s.v.goes.lastOrNull()?.skill.orEmpty()) }
    var surface by rememberSaveable { mutableStateOf(s.v.goes.lastOrNull()?.surface ?: "Grass") }
    var choice by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var talk by rememberSaveable { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    val skills = s.v.goes.map { it.skill }.distinct()
    if (skills.isNotEmpty()) Choices(skills.takeLast(8), skill) { skill = it }
    DField("Skill", skill, 60) { skill = it }
    Choices(Sport.SURFACES, surface) { surface = it }
    var cue by remember { mutableStateOf(s.v.cue) }
    DField("One coaching cue, for example “look first”", cue, 60) { cue = it; s.edit { copy(cue = it.trim()) } }
    var flash by remember { mutableStateOf(false) }
    if (flash) {
        LaunchedEffect(Unit) { delay(2000); flash = false; ready = true }
        Box(Modifier.fillMaxWidth().height(150.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) { Text(s.v.cue, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimary, textAlign = TextAlign.Center) }
    } else if (!ready) BigButton("Next attempt", enabled = skill.isNotBlank()) { if (s.v.cue.isEmpty()) ready = true else flash = true }
    else {
        DField("Which decision did you make? Optional", choice, 80) { choice = it }
        DField("What did you notice? Optional", note, 200) { note = it }
        Tick("The team talk was clear", talk) { talk = it }
        fun save(good: Boolean) {
            s.edit { copy(goes = (goes + Go(Time.todayDate().toEpochDay(), skill.trim(), surface, good, cue, choice.trim(), talk, note.trim(), id = Time.now())).takeLast(1000)) }
            ready = false; note = ""; talk = false
        }
        BigButton("It worked") { save(true) }
        BigButton("Not yet", color = coral) { save(false) }
    }
    val mine = s.v.goes.filter { it.skill.equals(skill.trim(), true) }
    if (mine.isNotEmpty()) {
        Head("${mine[0].skill} on each surface")
        Sport.surfaces(s.v.goes, mine[0].skill).forEach { r -> DText("${r.name} · ${r.good} of ${r.of}" + if (r.of < 5) " · too few to compare" else ""); Bar(r.good / r.of.toFloat()) }
    }
    if (s.v.goes.size >= 3) { val (n, of) = Sport.talk(s.v.goes); DText("Clear team talk · $n of $of attempts. This does not change the technical result.") }
    Sport.weakChoice(s.v.goes)?.let { w ->
        CardBox { Text("Train one decision", style = MaterialTheme.typography.titleMedium); DText("“${w.name}” failed ${w.of - w.good} of ${w.of} times."); Sport.drill(w.name).forEachIndexed { i, t -> DText("${i + 1}. $t") } }
    }
    if (mine.isNotEmpty()) Head("Last attempts")
    mine.takeLast(12).asReversed().sortedByDescending { it.best }.forEach { g ->
        CardBox { DText((if (g.best) "★ Best example · " else "") + (if (g.good) "Worked" else "Not yet") + " · ${g.surface}" + listOf(g.choice, g.note).filter { it.isNotEmpty() }.joinToString("") { " · $it" }); if (g.good) Link(if (g.best) "Remove the star" else "Show this one to my coach") { s.edit { copy(goes = Sport.best(goes, g.id)) } } }
    }
}

@Composable
private fun Matches(s: Held<Sport.Book>) {
    var open by rememberSaveable { mutableLongStateOf(0) }
    val m = s.v.matches.find { it.id == open }
    fun put(n: Match) = s.edit { copy(matches = matches.map { if (it.id == n.id) n else it }) }
    if (m == null) {
        BigButton("New match") { val n = Match(Time.now(), "Match " + Time.todayDate()); s.edit { copy(matches = matches + n) }; open = n.id }
        s.v.matches.asReversed().forEach { DLink(it.title, "${it.moments.size} moments") { open = it.id } }
        return
    }
    var tab by rememberSaveable { mutableStateOf("Mark") }
    Link("‹ Matches") { open = 0 }
    Choices(listOf("Mark", "Watch again", "Debrief", "Gestures"), tab) { tab = it }
    when (tab) {
        "Mark" -> MarkPad(m, ::put)
        "Watch again" -> {
            val who = m.moments.map { it.who }.filter { it.isNotEmpty() }.distinct()
            var pick by rememberSaveable { mutableStateOf("Everybody") }
            Choices(listOf("Everybody") + who, pick) { pick = it }
            val name = if (pick == "Everybody") "" else pick
            val (n, of) = Sport.found(m, name)
            if (of > 0) DText("$n of $of moves into space got the ball within ${Sport.SOON} seconds.")
            m.moments.withIndex().filter { name.isEmpty() || it.value.who == name }.forEach { (i, x) -> MomentRow(m, i, x, ::put, false) }
            if (m.moments.isEmpty()) DText("Mark some moments first.")
        }
        "Debrief" -> {
            if (Sport.open(m)) { Head("Final score"); Text(m.score.ifBlank { "Not written down" }, style = MaterialTheme.typography.displaySmall); DText("${m.moments.count { it.ok == true }} good decisions, ${m.moments.count { it.ok == false }} to improve") }
            else {
                var score by remember { mutableStateOf("") }
                DText(if (m.score.isEmpty()) "Write the score one time. Then it hides until you judge each decision." else "The score is hidden. Judge each decision first. ${m.moments.count { it.ok == null }} left.")
                if (m.score.isEmpty()) { DField("Final score", score, 20) { score = it }; Link("Hide the score", score.isNotBlank()) { put(m.copy(score = score.trim())) } }
            }
            m.moments.forEachIndexed { i, x -> MomentRow(m, i, x, ::put, true) }
        }
        else -> {
            DText("Choose what each gesture means. The pad vibrates, so you can watch the match.")
            Sport.Mark.entries.forEach { k -> var t by remember(k) { mutableStateOf(m.tags[k].orEmpty()) }; DField(k.sign, t, 40) { t = it; put(m.copy(tags = m.tags + (k to it))) } }
            var title by remember { mutableStateOf(m.title) }
            DField("Name of the match", title, 60) { title = it; put(m.copy(title = it.ifBlank { "Match" })) }
            Delete(m.id) { s.edit { copy(matches = matches.filter { it.id != m.id }) }; open = 0 }
        }
    }
}

private fun clock(sec: Int) = "%d:%02d".format(sec / 60, sec % 60)

@Composable
private fun MomentRow(m: Match, i: Int, x: Moment, put: (Match) -> Unit, judge: Boolean) = CardBox {
    fun set(n: Moment) = put(m.copy(moments = m.moments.mapIndexed { k, o -> if (k == i) n else o }))
    Text("${clock(x.sec)} · ${x.tag}" + if (x.who.isEmpty()) "" else " · ${x.who}", style = MaterialTheme.typography.titleMedium)
    if (judge) Choices(listOf("Good decision", "Improve"), when (x.ok) { true -> "Good decision"; false -> "Improve"; null -> "" }) { set(x.copy(ok = it == "Good decision")) }
    else {
        var note by remember(i) { mutableStateOf(x.note) }
        var who by remember(i) { mutableStateOf(x.who) }
        DField("Position or player", who, 30) { who = it; set(x.copy(who = it.trim(), note = note)) }
        DField("Note", note, 200) { note = it; set(x.copy(note = it, who = who.trim())) }
        Delete(i) { put(m.copy(moments = m.moments.filterIndexed { k, _ -> k != i })) }
    }
}

@Composable
private fun MarkPad(m: Match, put: (Match) -> Unit) {
    val ctx = LocalContext.current
    var start by rememberSaveable { mutableLongStateOf(0) }
    var now by remember { mutableLongStateOf(Time.elapsed()) }
    var last by remember { mutableStateOf("") }
    var who by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(start) { while (start > 0) { now = Time.elapsed(); delay(500) } }
    if (start == 0L) { DText("Start the clock when the match starts. You can also start again for the second half."); BigButton("Start the clock") { start = Time.elapsed() - (m.moments.maxOfOrNull { it.sec } ?: 0) * 1000L }; return }
    val current by rememberUpdatedState(m)
    val name by rememberUpdatedState(who)
    fun add(k: Sport.Mark) {
        val tag = current.tags[k].orEmpty().ifBlank { k.sign }
        put(current.copy(moments = current.moments + Moment(((Time.elapsed() - start) / 1000).toInt(), tag, name.trim())))
        last = tag
        // One, two or three pulses, so that the hand knows which mark it made.
        val n = k.ordinal % 3 + 1
        runCatching { ctx.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(LongArray(n * 2) { if (it % 2 == 0) 70 else if (k.ordinal > 2) 180 else 40 }, -1)) }
    }
    Text(clock(((now - start) / 1000).toInt()), style = MaterialTheme.typography.displaySmall)
    DField("Position or player that you watch", who, 30) { who = it }
    val m2 = rememberTextMeasurer()
    Canvas(
        Modifier.fillMaxWidth().height(320.dp).clip(MaterialTheme.shapes.large).background(turf)
            .semantics { contentDescription = "Gesture pad"; customActions = Sport.Mark.entries.map { k -> CustomAccessibilityAction(m.tags[k].orEmpty().ifBlank { k.sign }) { add(k); true } } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var end = down.position
                    val up = withTimeoutOrNull(550) { while (true) { val e = awaitPointerEvent().changes.first(); e.consume(); end = e.position; if (!e.pressed) return@withTimeoutOrNull true }; @Suppress("UNREACHABLE_CODE") true }
                    val d = end - down.position
                    if (d.getDistance() > 60.dp.toPx()) add(if (abs(d.x) > abs(d.y)) (if (d.x > 0) Sport.Mark.Right else Sport.Mark.Left) else if (d.y < 0) Sport.Mark.Up else Sport.Mark.Down)
                    else if (up == null) add(Sport.Mark.Hold)
                    else { val second = withTimeoutOrNull(320) { awaitFirstDown() }; if (second != null) { second.consume(); add(Sport.Mark.Tap) } }
                    while (currentEvent.changes.any { it.pressed }) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
    ) {
        val c = center
        listOf(Offset(0f, -1f) to Sport.Mark.Up, Offset(1f, 0f) to Sport.Mark.Right, Offset(0f, 1f) to Sport.Mark.Down, Offset(-1f, 0f) to Sport.Mark.Left).forEach { (v, k) ->
            val e = c + Offset(v.x * size.width * .22f, v.y * size.height * .3f)
            drawLine(chalk.copy(alpha = .5f), c + v * 40f, e, 5f, StrokeCap.Round)
            label(m2, m.tags[k].orEmpty(), c + Offset(v.x * size.width * .36f, v.y * size.height * .42f), chalk)
        }
        label(m2, "2× ${m.tags[Sport.Mark.Tap]}\nHold: ${m.tags[Sport.Mark.Hold]}", c, amber)
    }
    DText(if (last.isEmpty()) "Swipe, double tap or hold anywhere on the pad." else "Marked · $last · ${m.moments.size} in total")
    if (m.moments.isNotEmpty()) Link("Undo the last mark") { put(m.copy(moments = m.moments.dropLast(1))); last = "" }
}

@Composable
private fun LineUp(s: Held<Sport.Book>) {
    var sec by rememberSaveable { mutableIntStateOf(s.v.shifts.maxOfOrNull { it.sec } ?: 0) }
    var run by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var places by remember { mutableStateOf(s.v.places.joinToString(", ")) }
    // A pretend match runs faster, so that a team can rehearse a full match in some minutes.
    var fast by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(run, fast) { while (run) { delay(if (fast) 50 else 1000); sec++ } }
    Text(clock(sec), style = MaterialTheme.typography.displaySmall)
    Row { Link(if (run) "Pause" else "Start") { run = !run }; Tick("20× speed", fast) { fast = it }; Delete(text = "Reset") { run = false; sec = 0; s.edit { copy(shifts = shifts.map { it.who }.distinct().map { Sport.Shift(0, it, Sport.BENCH) }) } } }
    DField("Positions, with a comma between them", places, 200) { places = it; s.edit { copy(places = it.split(',').map { p -> p.trim() }.filter { p -> p.isNotEmpty() && p != Sport.BENCH }.distinct()) } }
    val time = Sport.minutes(s.v.shifts, sec)
    time.forEach { (who, t) ->
        CardBox {
            val on = t.filterKeys { it != Sport.BENCH }.values.sum()
            Text("$who · ${clock(on)} on the field", style = MaterialTheme.typography.titleMedium)
            DText(t.entries.filter { it.value > 0 }.joinToString(" · ") { "${it.key} ${clock(it.value)}" })
            Choices(listOf(Sport.BENCH) + s.v.places, Sport.place(s.v.shifts, who)) { p -> s.edit { copy(shifts = Sport.swap(shifts, sec, who, p)) } }
            Delete(who, "Remove") { s.edit { copy(shifts = shifts.filter { it.who != who }) } }
        }
    }
    DField("Player", name, 30) { name = it }
    Link("Add the player", name.isNotBlank() && s.v.shifts.none { it.who.equals(name.trim(), true) }) { s.edit { copy(shifts = shifts + Sport.Shift(sec, name.trim(), Sport.BENCH)) }; name = "" }
}

private fun DrawScope.field() {
    drawRect(turf)
    val p = 10f
    drawRect(chalk, Offset(p, p), Size(size.width - 2 * p, size.height - 2 * p), style = Stroke(3f))
    drawLine(chalk, Offset(p, size.height / 2), Offset(size.width - p, size.height / 2), 3f)
    drawCircle(chalk, size.width * .13f, center, style = Stroke(3f))
    for (y in listOf(p, size.height - p - size.height * .14f)) drawRect(chalk, Offset(size.width * .25f, y), Size(size.width * .5f, size.height * .14f), style = Stroke(3f))
}

@Composable
private fun Formation() {
    var shape by rememberSaveable { mutableStateOf("4-4-2") }
    var seed by rememberSaveable { mutableIntStateOf(1) }
    Choices(Sport.SHAPES.keys.toList(), shape) { shape = it }
    key(shape, seed) {
        val gaps = remember { Sport.gaps(shape, seed) }
        var found by remember { mutableStateOf(emptySet<Int>()) }
        var misses by remember { mutableIntStateOf(0) }
        val m = rememberTextMeasurer()
        DText(if (found.size == 3) "Complete after $misses wrong taps." else "Three players are missing. Tap the gaps. Your goal is at the bottom.")
        Canvas(Modifier.fillMaxWidth().aspectRatio(.78f).clip(MaterialTheme.shapes.large).semantics { contentDescription = "Field with a $shape formation" }.pointerInput(Unit) {
            detectTapGestures { o -> val h = Sport.hit(shape, gaps - found, o.x * 100.0 / size.width, o.y * 100.0 / size.height); if (h != null) found = found + h else misses++ }
        }) {
            field()
            Sport.SHAPES.getValue(shape).forEachIndexed { i, s ->
                if (i in gaps && i !in found) return@forEachIndexed
                val at = Offset(s.x * size.width / 100, s.y * size.height / 100)
                drawCircle(if (i in gaps) amber else chalk, 13.dp.toPx(), at)
                if (i in found) label(m, s.name, at + Offset(0f, 24.dp.toPx()), amber)
            }
        }
        if (found.size == 3) BigButton("Next") { seed++ }
        else if (misses >= 3) (gaps - found).firstOrNull()?.let { DText("Hint · look for: ${Sport.SHAPES.getValue(shape)[it].name}") }
    }
}

@Composable
private fun ReadBody() {
    var seed by rememberSaveable { mutableIntStateOf(1) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    key(seed) {
        val b = remember { Sport.body(seed * 7919) }
        var pick by remember { mutableIntStateOf(-1) }
        val m = rememberTextMeasurer()
        DText("You see a player from above, just before the kick. Where does the ball go? Tap a zone.")
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.large).semantics { contentDescription = "Player from above with five target zones" }.pointerInput(Unit) {
            detectTapGestures { o ->
                if (pick >= 0) return@detectTapGestures
                val c = Offset(size.width / 2f, size.height * .78f)
                val a = Math.toDegrees(kotlin.math.atan2((o.x - c.x).toDouble(), (c.y - o.y).toDouble()))
                pick = ((a + 75) / 30).toInt().coerceIn(0, 4)
                if (pick == b.target) right++
            }
        }) {
            drawRect(turf)
            val c = Offset(size.width / 2, size.height * .78f)
            fun dir(a: Int, r: Float) = c + Offset(sin(Sport.degrees(a)).toFloat() * r, -cos(Sport.degrees(a)).toFloat() * r)
            for (z in 0..4) {
                val at = dir((z - 2) * 30, size.width * .6f)
                drawCircle(if (pick >= 0 && z == b.target) amber else if (z == pick) coral else chalk.copy(alpha = .25f), 24.dp.toPx(), at)
                label(m, "${z + 1}", at, if (pick >= 0 && z == b.target) turf else chalk, 15, true)
            }
            // Shoulders and hips turn together. The foot and the head have their own angle.
            rotate(b.hips.toFloat(), c) {
                drawOval(coral, c - Offset(46.dp.toPx(), 15.dp.toPx()), Size(92.dp.toPx(), 30.dp.toPx()))
                drawOval(Color(0xffa84c3d), c - Offset(27.dp.toPx(), 9.dp.toPx()), Size(54.dp.toPx(), 18.dp.toPx()))
            }
            rotate(b.foot.toFloat(), c + Offset(-28.dp.toPx(), 0f)) { drawOval(chalk, c + Offset(-36.dp.toPx(), -46.dp.toPx()), Size(16.dp.toPx(), 40.dp.toPx())) }
            rotate(b.head.toFloat(), c) { drawCircle(Color(0xff56382c), 14.dp.toPx(), c); drawCircle(Color(0xffe9b98f), 5.dp.toPx(), c - Offset(0f, 13.dp.toPx())) }
            drawCircle(Color.White, 8.dp.toPx(), c + Offset(16.dp.toPx(), -34.dp.toPx()))
            if (pick >= 0) drawLine(amber, c + Offset(16.dp.toPx(), -34.dp.toPx()), dir((b.target - 2) * 30, size.width * .53f), 6f, StrokeCap.Round)
        }
        if (pick >= 0) { Verdict(pick == b.target, "The hips and the standing foot point to zone ${b.target + 1}." + if (abs(b.head - b.hips) > 25) " The head looked somewhere else on purpose." else ""); DText("$right right so far"); BigButton("Next player") { seed++ } }
    }
}

@Composable
private fun Rules() {
    val order = rememberSaveable { Sport.CALLS.indices.shuffled().toIntArray() }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var pick by rememberSaveable { mutableIntStateOf(-1) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    val c = order.getOrNull(at)?.let { Sport.CALLS[it] }
    if (c == null) { DText("You made $right of ${order.size} calls correctly."); BigButton("Start again") { at = 0; right = 0; pick = -1 }; return }
    DText("${c.sport} · ${at + 1} of ${order.size}")
    Text(c.case, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)
    if (pick < 0) { DText("Make your call. The explanation comes after it."); c.options.forEachIndexed { i, o -> BigButton(o) { pick = i; if (i == c.right) right++ } } }
    else { Verdict(pick == c.right, "${c.options[c.right]}. ${c.why}"); DText("Standard rules. Your league or age group can have its own version."); BigButton("Next call") { at++; pick = -1 } }
}

@Composable
private fun Tournament() {
    var teams by rememberSaveable { mutableIntStateOf(8) }
    var minutes by rememberSaveable { mutableIntStateOf(20) }
    Fine("Teams", teams, 4, 16) { teams = it }
    Fine("Minutes for one match", minutes, 5, 120, " min") { minutes = it }
    val all = remember(teams) { Sport.formats(teams) }
    all.forEach { f ->
        CardBox {
            Text(f.name, style = MaterialTheme.typography.titleMedium)
            DText("${f.matches} matches · ${f.matches * minutes / 60} h ${f.matches * minutes % 60} min on one field\nEach team plays ${if (f.least == f.most) "${f.least}" else "${f.least} to ${f.most}"} matches")
            DText("The strongest team wins ${f.bestWins}% of the time")
            Bar(f.bestWins / 100f)
        }
    }
    DText("The app plays each format 1,500 times with the same $teams teams. Each team is a little stronger than the next one. Real teams differ.")
}
