package com.lockedin.morning.ui.skill

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.DayStat
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.SkillBook
import com.lockedin.morning.learn.SkillBook.Entry
import com.lockedin.morning.learn.skill.Proof
import com.lockedin.morning.learn.world.Prizes
import com.lockedin.morning.ui.focus.Bars
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.make.AddPhoto
import com.lockedin.morning.ui.make.TapPhoto
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.BigButton
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Counts the time on a page where the learner asks questions. */
@Composable
internal fun AskTime() = DisposableEffect(Unit) {
    val from = SystemClock.elapsedRealtime()
    onDispose { val sec = ((SystemClock.elapsedRealtime() - from) / 1000).toInt(); App.scope.launch(Dispatchers.IO) { Proof.asked(sec) } }
}

private class Stats(val days: List<DayStat>, val done: List<Video>)

@Composable
internal fun ProofDesk() {
    val b = hold(Proof.shelf)
    val all = remember { SkillBook.all() }
    val d by produceState<Stats?>(null) { value = withContext(Dispatchers.IO) { Stats(App.db.days().sinceNow(Time.daysAgo(180)), App.db.videos().doneNow()) } }
    var tab by rememberSaveable { mutableStateOf("Evidence") }
    DText("This page uses the attempts that you record in Learning city.")
    Choices(listOf("Evidence", "New situations", "Practice", "Methods", "Out in the world", "Questions", "Ask and watch", "Feedback", "Own measure", "Ways to learn", "One old moment", "Hard time"), tab) { tab = it }
    val x = d ?: return
    when (tab) {
        "Evidence" -> Evidence(all)
        "New situations" -> Situations(all)
        "Practice" -> Practised(b, all)
        "Methods" -> { val m = Proof.methods(all); if (m.isEmpty()) DText("Write the method in each attempt. After a first success without help, the app shows what came before it.") else { Head("Before the first success without help"); Bars(m.map { (n, k) -> Triple(n, k.toFloat(), "$k ${if (k == 1) "skill" else "skills"}") }); DText("The app looks at the last method in the 14 days before. This is a hint, not a proof.") } }
        "Out in the world" -> Outside(b, all)
        "Questions" -> Asks(b)
        "Ask and watch" -> Balance(b, x)
        "Feedback" -> Sources(b)
        "Own measure" -> Measures(b, x)
        "Ways to learn" -> Ways(all)
        "One old moment" -> Moment(b, all, x)
        else -> Hard(b, all)
    }
}

private val levels = listOf(Color(0xffb8bec8), Color(0xffe07a4a), Color(0xffe07a4a), Color(0xff2f7fc1), Color(0xff2e8b57))

@Composable
private fun Evidence(all: List<Entry>) {
    Proof.firstPractical(all)?.let { CardBox { Text("First practical problem without help", style = MaterialTheme.typography.titleMedium); DText("${it.date}: ${it.problem} (${it.topic})") } }
    if (all.isEmpty()) DText("No attempts yet.")
    val ink = MaterialTheme.colorScheme.onSurface
    all.groupBy { it.topic }.forEach { (t, raw) ->
        val l = raw.sortedBy { it.date }
        val s = Proof.strength(l)
        CardBox {
            Text(t, style = MaterialTheme.typography.titleMedium)
            val from = l.first().date.toEpochDay(); val span = (Time.todayDate().toEpochDay() - from).coerceAtLeast(1)
            Canvas(Modifier.fillMaxWidth().height(58.dp).semantics { contentDescription = "${l.count { it.solo }} successes without help and ${l.count { !it.solo }} other attempts" }) {
                drawLine(ink.copy(alpha = .2f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3f)
                val seen = mutableMapOf<String, Int>()
                l.forEach { e -> val x = 12.dp.toPx() + (size.width - 24.dp.toPx()) * (e.date.toEpochDay() - from) / span; val k = seen.getOrPut(e.problem.trim().lowercase()) { seen.size }; val c = Offset(x, size.height * (.2f + .6f * (k % 4) / 3f)); if (e.solo) drawCircle(levels[s.ordinal], 9.dp.toPx(), c) else drawCircle(ink.copy(alpha = .5f), 7.dp.toPx(), c, style = Stroke(4f)) }
            }
            Text(s.label, color = levels[s.ordinal])
            if (s == Proof.Strength.Same) DText("All success comes from one exercise. Try a different one before you trust it.")
            val (ok, bad) = Proof.lasts(l)
            if (ok != null) DText("It still worked after a break of $ok ${if (ok == 1) "day" else "days"}." + if (bad == null) "" else " It once failed after $bad ${if (bad == 1) "day" else "days"}.")
        }
    }
    if (all.isNotEmpty()) DText("Full circles are successes without help. Each height is a different exercise, and four heights repeat.")
}

@Composable
private fun Situations(all: List<Entry>) {
    val (old, new) = Proof.familiar(all)
    val a = Proof.share(old); val c = Proof.share(new)
    if (a == null || c == null) { DText("Write the situation in each attempt, for example “kitchen” or “exam paper”. The app needs an attempt in a known and in a new situation."); return }
    Bars(listOf(Triple("Familiar situation", a.toFloat(), "$a% without help, ${old.size} attempts"), Triple("New situation", c.toFloat(), "$c% without help, ${new.size} attempts")))
    DText(if (minOf(old.size, new.size) < 5) "Five attempts of each kind give a better picture." else if (a - c > 20) "You know the examples better than the idea. Practise with new situations." else "You can move this knowledge to new situations.")
}

@Composable
private fun Practised(b: Held<Proof.Book>, all: List<Entry>) {
    val today = Time.todayDate()
    if (all.isEmpty()) DText("No attempts yet.")
    all.groupBy { it.topic }.forEach { (t, l) ->
        CardBox {
            Text(t, style = MaterialTheme.typography.titleMedium)
            val plan = b.v.plan[t] ?: 0
            Fine("Planned practice days in a week", plan, 0, 7) { n -> b.edit { copy(plan = this.plan + (t to n)) } }
            val (did, want) = Proof.practised(l, plan, today)
            val right = Proof.share(l.filter { it.date > today.minusDays(28) })
            DText("Last four weeks: $did of $want practice days" + if (right == null) "." else " · $right% without help.")
            Text(Proof.verdict(did, want, right))
        }
    }
}

@Composable
private fun Outside(b: Held<Proof.Book>, all: List<Entry>) {
    var topic by rememberSaveable { mutableStateOf("") }
    var what by rememberSaveable { mutableStateOf("") }
    var who by rememberSaveable { mutableStateOf("") }
    var file by rememberSaveable { mutableStateOf("") }
    DText("You get a mark when you use a skill outside the app. It needs evidence: a photo, or a person who saw it.")
    if (all.isNotEmpty()) Choices(all.map { it.topic }.distinct(), topic) { topic = it }
    DField("Skill", topic, 60) { topic = it }
    DField("What did you do with it?", what, 400) { what = it }
    if (file.isEmpty()) AddPhoto("Photo of the result") { file = it } else TapPhoto(file, "Evidence", {}) {}
    DField("Or: who saw it?", who, 60) { who = it }
    BigButton("Save the evidence", enabled = topic.isNotBlank() && Prizes.words(what) >= 4 && (file.isNotEmpty() || who.isNotBlank())) {
        val day = Time.todayDate().toEpochDay(); val o = Proof.Outside(topic.trim(), what.trim(), file, who.trim(), day)
        b.edit { copy(outside = outside + o) }; Prizes.earn("out-$day-${what.hashCode()}", "Used for real: ${o.topic}", o.what); what = ""; who = ""; file = ""
    }
    b.v.outside.asReversed().forEach { o -> CardBox { Text(o.topic, style = MaterialTheme.typography.titleMedium); DText(o.what + if (o.witness.isEmpty()) "" else "\nSeen by ${o.witness}"); if (o.file.isNotEmpty()) TapPhoto(o.file, o.what, {}) {} } }
}

@Composable
private fun Asks(b: Held<Proof.Book>) {
    AskTime()
    var q by rememberSaveable { mutableStateOf("") }
    DField("A question that you want to answer later", q, 300) { q = it }
    BigButton("Save the question", enabled = q.isNotBlank()) { b.edit { copy(asks = asks + Proof.Ask(q.trim(), Time.todayDate().toEpochDay())) }; q = "" }
    Proof.answers(b.v.asks)?.let { (p, days) -> Text("$p% of your questions have a good answer.", style = MaterialTheme.typography.titleMedium); if (days != null) DText("This usually needs $days ${if (days == 1L) "day" else "days"}.") }
    b.v.asks.withIndex().sortedBy { it.value.state == 2 }.forEach { (i, a) ->
        key(a.day, a.text) {
            CardBox {
                Text(a.text, style = MaterialTheme.typography.titleMedium)
                var t by remember { mutableStateOf(a.answer) }
                fun put(n: Proof.Ask) = b.edit { copy(asks = asks.mapIndexed { k, o -> if (k == i) n else o }) }
                DField("Answer", t, 1000) { t = it; put(a.copy(answer = it)) }
                val names = listOf("Open", "Not enough yet", "Good answer")
                Choices(names, names[a.state]) { n -> val s = names.indexOf(n); if (s != 2 || t.isNotBlank()) put(a.copy(answer = t, state = s, done = if (s == 2) Time.todayDate().toEpochDay() else 0)) }
                Delete(a) { b.edit { copy(asks = asks.filterIndexed { k, _ -> k != i }) } }
            }
        }
    }
}

@Composable
private fun Balance(b: Held<Proof.Book>, x: Stats) {
    val from = Time.daysAgo(27)
    val ask = b.v.asking.filterKeys { it >= from }.values.sum() / 60
    val watch = x.days.filter { it.day >= from }.sumOf { it.watchSec } / 60
    if (ask + watch == 0) { DText("No time recorded in the last four weeks."); return }
    Bars(listOf(Triple("Asking questions", ask.toFloat(), "$ask min"), Triple("Watching explanations", watch.toFloat(), "$watch min")))
    DText("Last four weeks. The app counts the pages Ask, My questions and this question list. Time that you spend thinking away from the phone is not in it.")
}

@Composable
private fun Sources(b: Held<Proof.Book>) {
    var s by rememberSaveable { mutableStateOf("") }
    var w by rememberSaveable { mutableStateOf("") }
    val known = b.v.feedback.map { it.source }.distinct()
    if (known.isNotEmpty()) Choices(known, s) { s = it }
    DField("Who or what gave the feedback?", s, 60) { s = it }
    DField("What did it say?", w, 300) { w = it }
    BigButton("Add feedback", enabled = s.isNotBlank() && w.isNotBlank()) { b.edit { copy(feedback = feedback + Proof.Feedback(s.trim(), w.trim(), Time.todayDate().toEpochDay())) }; w = "" }
    val r = Proof.sources(b.v.feedback)
    if (r.isNotEmpty()) { Head("Feedback that led to a finished revision"); Bars(r.map { (n, k, of) -> Triple(n, k.toFloat() / of, "$k of $of") }) }
    b.v.feedback.withIndex().toList().asReversed().forEach { (i, f) -> CardBox { DText("${f.source}: ${f.what}"); Tick("My revision is finished", f.revised) { on -> b.edit { copy(feedback = feedback.mapIndexed { k, o -> if (k == i) o.copy(revised = on) else o }) } }; Delete(f) { b.edit { copy(feedback = feedback.filterIndexed { k, _ -> k != i }) } } } }
}

@Composable
private fun Measures(b: Held<Proof.Book>, x: Stats) {
    var name by rememberSaveable { mutableStateOf("") }
    var top by rememberSaveable { mutableStateOf("Reviews") }
    var per by rememberSaveable { mutableStateOf(Proof.PER[1]) }
    val today = Time.todayDate()
    val weeks = (5 downTo 0).map { w -> val a = today.minusDays(w * 7L + 6); x.days.filter { d -> Time.parse(d.day)?.let { it >= a && it < a.plusDays(7) } == true } }
    b.v.metrics.forEach { m ->
        CardBox {
            Text(m.name, style = MaterialTheme.typography.titleMedium); DText("${m.top}, ${m.per.lowercase()}")
            val mine = weeks.map { Proof.value(m, it) }; val xp = weeks.map { l -> l.sumOf { it.xp }.toDouble() }
            Lines(mine, xp)
            DText("Blue is your measure (now ${mine.last()?.let { "%.1f".format(it) } ?: "no data"}). Orange is XP (now ${xp.last().toInt()}). Each line has its own scale, so compare only the direction.")
            Delete(m) { b.edit { copy(metrics = metrics - m) } }
        }
    }
    Head("New measure")
    DText("What does success mean for you? Choose something that the app can count.")
    DField("Name", name, 40) { name = it }
    Choices(Proof.COUNTS.keys.toList(), top) { top = it }
    Choices(Proof.PER, per) { per = it }
    BigButton("Add", enabled = name.isNotBlank() && b.v.metrics.size < 6) { b.edit { copy(metrics = metrics + Proof.Metric(name.trim(), top, per)) }; name = "" }
}

@Composable
private fun Lines(a: List<Double?>, c: List<Double>) = Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "Six weeks. Measure: ${a.joinToString { it?.let { v -> "%.1f".format(v) } ?: "none" }}. XP: ${c.joinToString { it.toInt().toString() }}" }) {
    fun draw(l: List<Double?>, col: Color) { val max = l.filterNotNull().maxOrNull()?.takeIf { it > 0 } ?: return; val p = l.mapIndexed { i, v -> v?.let { Offset(12f + (size.width - 24f) * i / (l.size - 1), size.height - 10f - (size.height - 24f) * (it / max).toFloat()) } }; p.zipWithNext().forEach { (m, n) -> if (m != null && n != null) drawLine(col, m, n, 6f) }; p.filterNotNull().forEach { drawCircle(col, 8f, it) } }
    draw(c, Color(0xffe07a4a)); draw(a, Color(0xff2f7fc1))
}

@Composable
private fun Ways(all: List<Entry>) {
    val m = Proof.mix(all)
    if (m.isEmpty()) { DText("No attempts yet."); return }
    val cols = listOf(Color(0xff2f7fc1), Color(0xffe0a030), Color(0xff2e8b57))
    m.forEach { (t, p) -> DText("$t  ·  alone ${p[0]}%, with a partner ${p[1]}%, practical ${p[2]}%"); Canvas(Modifier.fillMaxWidth().height(26.dp).semantics { contentDescription = "Mix of $t" }) { var x = 0f; p.forEachIndexed { i, v -> val w = size.width * v / 100f; drawRect(cols[i], Offset(x, 0f), Size((w - 3).coerceAtLeast(0f), size.height)); x += w } } }
    DText("Blue: alone. Yellow: with a partner. Green: practical. Each line is a quarter of a year.")
}

@Composable
private fun Moment(b: Held<Proof.Book>, all: List<Entry>, x: Stats) {
    val today = Time.todayDate()
    var n by rememberSaveable { mutableIntStateOf(kotlin.random.Random.nextInt(1000)) }
    var now by rememberSaveable { mutableStateOf("") }
    val range = today.minusDays(200)..today.minusDays(60)
    val pool = remember(x) {
        all.filter { it.date in range }.map { Triple(it.topic + ": " + it.problem, it.date, it.work) } +
            x.done.map { it to (Time.parse(Time.dayOf(it.completedAt)) ?: today) }.filter { it.second in range }.map { (v, d) -> Triple(v.title, d, v.explainText.ifBlank { v.notes.ifBlank { v.summary } }) }
    }
    if (pool.isEmpty()) { DText("The app has no lesson or attempt from two to six months ago."); return }
    val (t, d, old) = pool[n % pool.size]
    CardBox { Text(t, style = MaterialTheme.typography.headlineSmall); DText("From $d") }
    var show by remember(n) { mutableStateOf(false) }
    DField("Explain it again today", now, 1500) { now = it }
    if (!show) BigButton("Compare", enabled = Prizes.words(now) >= 6) { show = true; b.edit { copy(again = (again + Proof.Again(t, today.toEpochDay(), old, now.trim())).takeLast(100)) } }
    else { CardBox { Text("Then", style = MaterialTheme.typography.titleMedium); DText(old.ifBlank { "You did not write an explanation at that time." }) }; CardBox { Text("Now", style = MaterialTheme.typography.titleMedium); DText(now) } }
    Link("A different moment") { n++; now = "" }
}

@Composable
private fun Hard(b: Held<Proof.Book>, all: List<Entry>) {
    var title by rememberSaveable { mutableStateOf("") }
    var words by rememberSaveable { mutableStateOf("") }
    var picks by remember { mutableStateOf(emptySet<String>()) }
    fun id(e: Entry) = "${e.date} · ${e.topic}: ${e.problem}"
    DText("Choose the work that stands for a difficult time. The app does not choose, and only you see it.")
    b.v.shows.asReversed().forEach { s -> CardBox { Text(s.title, style = MaterialTheme.typography.headlineSmall); DText(s.words); s.picks.forEach { p -> all.find { id(it) == p }?.let { Text(p, style = MaterialTheme.typography.titleSmall); DText(it.work) } ?: DText(p) }; Delete(s) { b.edit { copy(shows = shows - s) } } } }
    DField("Name of this time", title, 60) { title = it }
    DField("What was difficult, and what did you do anyway?", words, 800) { words = it }
    all.asReversed().take(40).forEach { e -> Tick(id(e), id(e) in picks) { on -> picks = if (on) picks + id(e) else picks - id(e) } }
    BigButton("Save the gallery", enabled = title.isNotBlank() && picks.isNotEmpty()) { b.edit { copy(shows = shows + Proof.Show(title.trim(), words.trim(), picks.toList())) }; title = ""; words = ""; picks = emptySet() }
}
