package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
internal fun MockPaper() {
    var stage by rememberSaveable { mutableStateOf("Plan") }
    val p = Workflows.local
    var test by rememberSaveable { mutableStateOf(p.getString("testId", "").orEmpty()) }
    val paper = remember(stage, test) { PracticeDesk.paper(p.getString("$test.raw", "").orEmpty()) }
    var minutes by rememberSaveable { mutableIntStateOf(30) }
    var reading by rememberSaveable { mutableIntStateOf(2) }
    var reserve by rememberSaveable { mutableIntStateOf(3) }
    var extra by rememberSaveable { mutableIntStateOf(0) }
    var start by rememberSaveable { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(Time.elapsed()) }
    var q by rememberSaveable { mutableIntStateOf(0) }
    val total = (minutes + extra) * 60
    val elapsed = ((now - start) / 1000).toInt().coerceAtLeast(0)
    val time = (total - elapsed).coerceIn(0, total)
    var aid by rememberSaveable { mutableStateOf(true) }
    var show by rememberSaveable { mutableStateOf(false) }
    fun to(index: Int) {
        val used = p.getInt("$test.sec.$q", 0)
        val from = p.getLong("$test.from", Time.elapsed())
        val sec = ((Time.elapsed() - from) / 1000).toInt().coerceAtLeast(0)
        p.edit().putInt("$test.sec.$q", used + sec).putLong("$test.from", Time.elapsed()).apply()
        q = index
    }
    fun finish() {
        to(q)
        p.edit().putInt("$test.last", q).putInt("$test.end", elapsed.coerceAtMost(total)).apply()
        stage = "Debrief"
    }
    when (stage) {
        "Plan" -> {
            DText(
                "One question per line. Separate the question, marks, question type and optional model answer with |. You mark your work after the test."
            )
            val raw =
                field(
                    "paper",
                    "Practice paper",
                    12000,
                    "What evidence would distinguish these claims? | 3 | Evidence\nDescribe one weakness and propose a fix. | 2 | Evaluation",
                )
            val rows = remember(raw) { PracticeDesk.paper(raw) }
            field("sheet", "Allowed reference sheet", 4000)
            minutes = Dial("duration", "Writing minutes", minutes, 2, 180) {}
            reading = Dial("reading", "Reading minutes", reading, 0, 30) {}
            extra = Dial("extra", "Extra minutes for this attempt", extra, 0, 60) {}
            reserve =
                Dial(
                        "review",
                        "Review minutes",
                        reserve.coerceAtMost(total / 60 - 1),
                        0,
                        (total / 60 - 1).coerceAtLeast(1),
                    ) {}
                    .coerceAtMost(total / 60 - 1)
            com.lockedin.morning.ui.exam.TimePlan(rows, total - reserve * 60)
            if (test.isNotBlank() && !p.getString("$test.raw", "").isNullOrBlank()) {
                TextButton(onClick = { stage = "Mark" }) { Text("Open last attempt") }
            }
            BigButton("Begin unlocked practice", enabled = rows.isNotEmpty()) {
                test = "exam." + Time.now()
                start = Time.elapsed()
                now = start
                q = com.lockedin.morning.ui.exam.firstOf(p.getString("$test.plan", "").orEmpty())
                aid = true
                show = false
                p.edit()
                    .putString("paper", raw)
                    .putString("testId", test)
                    .putString("$test.raw", raw)
                    .putString("$test.plan", com.lockedin.morning.ui.exam.planText(rows, total - reserve * 60))
                    .putLong("$test.zero", start + reading * 60000L)
                    .putLong("$test.from", start)
                    .apply()
                stage = if (reading > 0) "Read" else "Write"
            }
        }
        "Read",
        "Write" -> {
            com.lockedin.morning.ui.ease.Assessment()
            if (paper.isEmpty() || q !in paper.indices) {
                TextButton(onClick = { stage = "Plan" }) { Text("Return to plan") }
                return
            }
            val read = stage == "Read"
            val item = paper[q]
            LaunchedEffect(stage, start) {
                while (true) {
                    now = Time.elapsed()
                    if (read && now - start >= reading * 60000L) {
                        start += reading * 60000L
                        p.edit().putLong("$test.from", start).apply()
                        stage = "Write"
                        break
                    }
                    if (!read && now - start >= total * 1000L) {
                        finish()
                        break
                    }
                    delay(300)
                }
            }
            val flagged = paper.indices.filter { p.getBoolean("$test.flag.$it", false) }
            val hide = checklist("paper.hide", "Hide countdown")
            if (!hide)
                Text(
                    "$stage · ${Time.clock(if(read)(reading*60-elapsed).coerceAtLeast(0) else time)}",
                    style = MaterialTheme.typography.headlineMedium,
                )
            if (!read && time <= reserve * 60) {
                DText("Review period · ${flagged.size} flagged")
                if (flagged.isNotEmpty())
                    TextButton(
                        onClick = { to(flagged.firstOrNull { it > q } ?: flagged.first()) }
                    ) {
                        Text("Next flag")
                    }
            }
            Text("${q+1} / ${paper.size} · ${item.marks} marks · ${item.kind}")
            Text(item.task, style = MaterialTheme.typography.titleLarge)
            com.lockedin.morning.ui.exam.MarkBudget(item, if (read) "" else p.getString("$test.answer.$q", "").orEmpty())
            if (!read) {
                com.lockedin.morning.ui.exam.PlanNow(p.getString("$test.plan", "").orEmpty(), q, elapsed)
                com.lockedin.morning.ui.exam.LoggedAnswer(test, q, elapsed)
                checklist("$test.guess.$q", "This is a guess")
            }
            field("$test.note.$q", "Planning notes", 1200)
            checklist("$test.flag.$q", "Revisit during review")
            if (aid && !p.getString("sheet", "").isNullOrBlank()) {
                TextButton(onClick = { show = !show }) {
                    Text(if (show) "Close sheet" else "Reference sheet")
                }
                if (show) DText(p.getString("sheet", "").orEmpty())
                TextButton(onClick = { aid = false }) { Text("Simulate losing this aid") }
            }
            Row {
                TextButton(enabled = q > 0, onClick = { if (read) q-- else to(q - 1) }) {
                    Text("Previous")
                }
                TextButton(
                    enabled = q < paper.lastIndex,
                    onClick = { if (read) q++ else to(q + 1) },
                ) {
                    Text("Next")
                }
            }
            if (read)
                BigButton("Start writing") {
                    start = Time.elapsed()
                    now = start
                    q = com.lockedin.morning.ui.exam.firstOf(p.getString("$test.plan", "").orEmpty())
                    p.edit().putLong("$test.from", start).putLong("$test.zero", start).apply()
                    stage = "Write"
                }
            else TextButton(onClick = { finish() }) { Text("Finish now") }
        }
        "Debrief" -> {
            Text("Before checking solutions", style = MaterialTheme.typography.headlineSmall)
            val unanswered =
                paper.indices.filter { p.getString("$test.answer.$it", "").isNullOrBlank() }
            DText(
                "${paper.size-unanswered.size} attempted · ${paper.indices.count{p.getBoolean("$test.guess.$it",false)}} guesses · ${paper.indices.count{p.getBoolean("$test.flag.$it",false)}} flagged"
            )
            com.lockedin.morning.ui.exam.PauseReplay(test, paper)
            field("$test.debrief", "Where did time go? What would you change?")
            if (q in paper.indices) {
                Text("Untimed retry · " + paper[q].task)
                field("$test.retry.$q", "Try the final question again", 4000)
            }
            BigButton("Check answers") { stage = "Mark" }
        }
        else -> {
            var blind by remember { mutableStateOf(false) }
            var version by remember { mutableIntStateOf(0) }
            val scores =
                remember(version) {
                    paper.indices.map { i ->
                        p.getString("$test.score.$i", "")?.toIntOrNull()?.takeIf {
                            it in 0..paper[i].marks
                        }
                    }
                }
            val range = PracticeDesk.range(paper, scores)
            val sum = paper.sumOf { it.marks }
            TextButton(onClick = { blind = !blind }) {
                Text(if (blind) "Show scores" else "Blind re-mark")
            }
            if (!blind) {
                Text(
                    "${range.first}–${range.last} out of $sum",
                    style = MaterialTheme.typography.headlineMedium,
                )
                paper.indices
                    .groupBy { paper[it].kind }
                    .forEach { (kind, idx) ->
                        val marked = idx.filter { scores[it] != null }
                        val sec = marked.sumOf { p.getInt("$test.sec.$it", 0) }
                        if (sec > 0)
                            DText(
                                "$kind · ${(marked.sumOf{scores[it]?:0}*600.0/sec).roundToInt()/10.0} marks/min"
                            )
                    }
            }
            paper.forEachIndexed { i, item ->
                key(i, blind) {
                    val k = "$test.score.$i"
                    val guess = p.getBoolean("$test.guess.$i", false)
                    val retry = p.getString("$test.retry.$i", "").orEmpty()
                    AppCard(Modifier.fillMaxWidth()) {
                        Text("${i+1} · ${item.task} · ${item.marks} marks")
                        DText(
                            "${Time.clock(p.getInt("$test.sec.$i",0))} · " +
                                if (p.getString("$test.answer.$i", "").isNullOrBlank()) "Unanswered"
                                else if (guess) "Guess" else "Confident"
                        )
                        var reveal by remember { mutableStateOf(false) }
                        if (!reveal) {
                            field("$test.retry.$i", "Untimed attempt", 4000)
                            TextButton(onClick = { reveal = true }) { Text("Compare answers") }
                        } else {
                            DText("Original · " + p.getString("$test.answer.$i", ""))
                            if (retry.isNotBlank()) DText("Untimed · $retry")
                            if (item.solution.isNotBlank()) DText("Model · ${item.solution}")
                            var score by remember {
                                mutableStateOf(if (blind) "" else p.getString(k, "").orEmpty())
                            }
                            DField("Mark / ${item.marks}", score, 3) {
                                if (it.isEmpty() || it.toIntOrNull() in 0..item.marks) {
                                    score = it
                                    p.edit().putString(k, it).apply()
                                    version++
                                }
                            }
                            if ((score.toIntOrNull() ?: item.marks) < item.marks) {
                                var reason by remember {
                                    mutableStateOf(p.getString("$k.why", "").orEmpty())
                                }
                                Choices(listOf("Content", "Working", "Presentation"), reason) {
                                    reason = it
                                    p.edit().putString("$k.why", it).apply()
                                }
                            }
                        }
                    }
                }
            }
            BigButton("Return to plan") { stage = "Plan" }
        }
    }
}
