package com.lockedin.morning.ui.exam

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.PracticeDesk.Prompt
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.exam.ExamLab
import com.lockedin.morning.learn.exam.ExamLab.Slot
import com.lockedin.morning.learn.kit.kitJson
import com.lockedin.morning.ui.kit.Link
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.puzzle.label
import kotlinx.serialization.builtins.ListSerializer

private val inks = listOf(Color(0xff2f7fc1), Color(0xff2e8b57), Color(0xffb5682d), Color(0xff8059b5), Color(0xffb84a6b), Color(0xff4d7f86))
private val type = ListSerializer(Slot.serializer())

internal fun read(raw: String): List<Slot> = runCatching { kitJson.decodeFromString(type, raw) }.getOrDefault(emptyList())

/** The saved plan, if it still fits the paper. */
private fun load(rows: List<Prompt>, usable: Int): List<Slot> = read(Workflows.local.getString("paper.plan", "").orEmpty()).takeIf { l -> l.map { it.q }.sorted() == rows.indices.toList() } ?: ExamLab.plan(rows, usable)

internal fun planText(rows: List<Prompt>, usable: Int) = kitJson.encodeToString(type, load(rows, usable))

internal fun firstOf(raw: String) = read(raw).firstOrNull()?.q ?: 0

/** The plan before the exam: the order and the minutes of each question on one line of time. */
@Composable
internal fun TimePlan(rows: List<Prompt>, usable: Int) {
    if (rows.isEmpty()) return
    var plan by remember(rows, usable) { mutableStateOf(load(rows, usable)) }
    var at by remember(rows) { mutableIntStateOf(0) }
    fun put(l: List<Slot>) { plan = l; Workflows.local.edit().putString("paper.plan", kitJson.encodeToString(type, l)).apply() }
    val sum = plan.sumOf { it.sec }
    Text("Your timeline", style = MaterialTheme.typography.titleMedium)
    Line(plan.map { Triple(it.q, 0, it.sec) }.runningFold(Triple(0, 0, 0)) { a, b -> Triple(b.first, a.second + a.third, b.third) }.drop(1), maxOf(sum, usable), usable)
    Text(if (sum > usable) "You finish ${Time.clock(sum - usable)} too late." else "You finish at ${Time.clock(sum)}, ${Time.clock(usable - sum)} before the review time.")
    val i = at.coerceIn(plan.indices); val slot = plan[i]; val row = rows[slot.q]
    Row { plan.take(12).forEachIndexed { k, s -> Link(if (k == i) "[${s.q + 1}]" else "${s.q + 1}") { at = k } } }
    if (plan.size > 12) Row { Link("Earlier", i > 0) { at = i - 1 }; Link("Later", i < plan.lastIndex) { at = i + 1 } }
    Text("Question ${slot.q + 1} · ${row.marks} marks · ${Time.clock(slot.sec)}")
    DText(row.task.take(120))
    Slider(slot.sec / 30f, { v -> put(plan.mapIndexed { k, s -> if (k == i) s.copy(sec = Math.round(v) * 30) else s }) }, Modifier.semantics { contentDescription = "Time for question ${slot.q + 1}" }, valueRange = 1f..(usable / 30f).coerceAtLeast(2f))
    Row {
        Link("Do it sooner", i > 0) { put(plan.toMutableList().apply { add(i - 1, removeAt(i)) }); at = i - 1 }
        Link("Do it later", i < plan.lastIndex) { put(plan.toMutableList().apply { add(i + 1, removeAt(i)) }); at = i + 1 }
        Link("Reset") { put(ExamLab.plan(rows, usable)); at = 0 }
    }
    val parts = ExamLab.parts(row.task); val all = parts.sumOf { it.marks }
    if (parts.isNotEmpty()) { DText("Parts: " + parts.joinToString { "(${it.name}) ${it.marks} marks, ${Time.clock(slot.sec * it.marks / all.coerceAtLeast(1))}" }); if (all != row.marks) DText("The parts add up to $all marks, but the question has ${row.marks}.") }
}

/** Blocks: question, start and length in seconds. */
@Composable
private fun Line(l: List<Triple<Int, Int, Int>>, end: Int, mark: Int) {
    val m = rememberTextMeasurer(); val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height(64.dp).semantics { contentDescription = l.joinToString { "Question ${it.first + 1} from ${Time.clock(it.second)} for ${Time.clock(it.third)}" } }) {
        val k = size.width / end.coerceAtLeast(1); val h = 40.dp.toPx()
        l.forEach { (q, a, n) -> drawRoundRect(inks[q % inks.size], Offset(a * k + 1, 0f), Size((n * k - 2).coerceAtLeast(2f), h), CornerRadius(10f)); if (n * k > 14.dp.toPx()) label(m, "${q + 1}", Offset((a + n / 2f) * k, h / 2), Color.White, 13, true) }
        drawLine(ink, Offset((mark * k).coerceAtMost(size.width - 2), 0f), Offset((mark * k).coerceAtMost(size.width - 2), h + 8.dp.toPx()), 4f)
        label(m, Time.clock(mark), Offset((mark * k).coerceIn(20.dp.toPx(), size.width - 20.dp.toPx()), h + 16.dp.toPx()), ink, 11)
    }
}

/** The marks of each part beside the answer. */
@Composable
internal fun MarkBudget(q: Prompt, answer: String) {
    val l = ExamLab.parts(q.task)
    if (l.isEmpty()) return
    // The learner starts a part with its letter: "(a) …" or "a) …".
    val starts = l.map { Regex("(?m)^\\s*\\(?${it.name}\\)").find(answer)?.range?.first ?: -1 }
    l.forEachIndexed { i, p ->
        val end = starts.filter { it > starts[i] }.minOrNull() ?: answer.length
        val words = if (starts[i] < 0) 0 else answer.substring(starts[i], end).split(Regex("\\s+")).count { w -> w.any { it.isLetterOrDigit() } } - 1
        Row(Modifier.fillMaxWidth()) { Text("(${p.name}) ${p.marks} ${if (p.marks == 1) "mark" else "marks"}", Modifier.weight(1f), color = if (starts[i] >= 0) inks[1] else MaterialTheme.colorScheme.onSurface); Text(if (answer.isBlank()) "" else if (starts[i] < 0) "not started" else "$words words") }
    }
    if (answer.isBlank()) DText("Start each part with its letter, for example (${l[0].name}).")
}

@Composable
internal fun PlanNow(raw: String, q: Int, sec: Int) {
    val l = read(raw); val i = l.indexOfFirst { it.q == q }
    if (i < 0) return
    val end = l.take(i + 1).sumOf { it.sec }
    DText("Your plan: finish this at ${Time.clock(end)}" + (if (sec > end) ". You are ${Time.clock(sec - end)} late." else ".") + (l.getOrNull(i + 1)?.let { " Then question ${it.q + 1}." } ?: " This is the last one."))
}

/** The answer field. It also saves when you type, so that the replay can show the pauses. */
@Composable
internal fun LoggedAnswer(test: String, q: Int, sec: Int) {
    val p = Workflows.local; val k = "$test.answer.$q"
    var v by remember(k) { mutableStateOf(p.getString(k, "").orEmpty()) }
    val now by rememberUpdatedState(sec)
    DField("Answer", v, 4000) {
        v = it
        val old = p.getString("$test.log", "").orEmpty()
        val last = old.substringAfterLast(';').substringBeforeLast(',')
        // One entry for each second is enough.
        val base = if (last == "$now,$q") old.substringBeforeLast(';', "") else old
        p.edit().putString(k, it).putString("$test.log", (if (base.isEmpty()) "" else "$base;") + "$now,$q,${it.length}").apply()
    }
}

@Composable
internal fun PauseReplay(test: String, paper: List<Prompt>) {
    val p = Workflows.local
    val log = remember(test) { ExamLab.log(p.getString("$test.log", "").orEmpty()) }
    val end = maxOf(p.getInt("$test.end", 0), log.lastOrNull()?.sec ?: 0)
    if (log.isEmpty() || end == 0) return
    val pauses = remember(test) { ExamLab.pauses(log, end) }
    var at by remember(test) { mutableIntStateOf(end) }
    val m = rememberTextMeasurer(); val ink = MaterialTheme.colorScheme.onSurface
    Text("Replay", style = MaterialTheme.typography.titleMedium)
    Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "Letters over time. Pauses: " + pauses.joinToString { "${it.sec} seconds at ${Time.clock(it.from)}" } }) {
        val k = size.width / end; val h = size.height - 18.dp.toPx()
        pauses.forEach { drawRect(Color(0xffe07a4a).copy(alpha = .28f), Offset(it.from * k, 0f), Size(it.sec * k, h)) }
        val top = log.groupBy { it.q }.mapValues { (_, l) -> l.maxOf { it.len }.coerceAtLeast(1) }
        log.filter { it.sec <= at }.zipWithNext().forEach { (a, b) -> if (a.q == b.q) drawLine(inks[a.q % inks.size], Offset(a.sec * k, h - h * .9f * a.len / top[a.q]!!), Offset(b.sec * k, h - h * .9f * b.len / top[b.q]!!), 5f) else label(m, "${b.q + 1}", Offset(b.sec * k, 9.dp.toPx()), ink, 12, true) }
        drawLine(ink, Offset(at * k, 0f), Offset(at * k, h), 3f); label(m, Time.clock(at), Offset((at * k).coerceIn(18.dp.toPx(), size.width - 18.dp.toPx()), h + 9.dp.toPx()), ink, 11)
    }
    Slider(at.toFloat(), { at = it.toInt() }, Modifier.semantics { contentDescription = "Moment in the exam" }, valueRange = 0f..end.toFloat())
    log.lastOrNull { it.sec <= at }?.let { s -> DText("${Time.clock(at)} · question ${s.q + 1} · ${s.len} letters" + (pauses.find { at in it.from..it.to }?.let { " · in a pause of ${Time.clock(it.sec)}" } ?: "")) }
    val by = pauses.groupBy { it.q }.mapValues { (_, l) -> l.sumOf { it.sec } }.entries.sortedByDescending { it.value }
    if (by.isEmpty()) DText("You had no pause of 20 seconds or more.") else { DText("The orange parts are pauses of 20 seconds or more. A pause can be good thinking time."); by.take(3).forEach { (q, s) -> DText("Before question ${q + 1}: ${Time.clock(s)}" + (paper.getOrNull(q)?.let { " · ${it.marks} marks" } ?: "")) } }
}
