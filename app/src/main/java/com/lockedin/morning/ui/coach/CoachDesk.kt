package com.lockedin.morning.ui.coach

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.SkillBook
import com.lockedin.morning.learn.coach.Coaching
import com.lockedin.morning.learn.coach.Coaching.Activity
import com.lockedin.morning.learn.coach.Coaching.Feedback
import com.lockedin.morning.learn.coach.Coaching.Item
import com.lockedin.morning.learn.coach.Coaching.Learner
import com.lockedin.morning.learn.coach.Coaching.Tutor
import com.lockedin.morning.learn.coach.Coaching.Work
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.learn.kit.Shelf
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DLink
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.puzzle.Verdict
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.extra
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val tutorShelf = Shelf("coach.tutor", Tutor.serializer()) { Tutor() }
internal val learnerShelf = Shelf("coach.learner", Learner.serializer()) { Learner() }

private fun lines(s: String) = s.lines().map { it.trim() }.filter { it.isNotEmpty() }

private val short = DateTimeFormatter.ofPattern("EEE d MMM")

private fun day(n: Long) = LocalDate.ofEpochDay(n).format(short)

private fun today() = Time.todayDate().toEpochDay()

/** Tutoring in both directions. The two phones exchange text codes in any chat app. */
@Composable
internal fun CoachDesk() {
    var role by rememberSaveable { mutableStateOf(if (tutorShelf.load().activities.isNotEmpty()) "I teach" else "I learn") }
    Choices(listOf("I learn", "I teach"), role) { role = it }
    if (role == "I learn") LearnerSide() else TutorSide()
}

// ---- Learner ----

@Composable
private fun LearnerSide() {
    val s = hold(learnerShelf)
    var tab by rememberSaveable { mutableStateOf("Tasks") }
    var open by rememberSaveable { mutableStateOf("") }
    Choices(listOf("Tasks", "Feedback", "Report"), tab) { tab = it; open = "" }
    when (tab) {
        "Tasks" -> {
            val sheet = s.v.sheets.find { it.id == open }
            if (sheet != null) {
                val w = s.v.works.find { it.activity == sheet.id } ?: Work(sheet.id, sheet.title, s.v.name)
                Link("‹ All tasks") { open = "" }
                SheetView(sheet, w, s.v.feedback.filter { it.activity == sheet.id }) { n -> s.edit { copy(works = works.filter { it.activity != n.activity } + n) } }
                return
            }
            DField("Your name for the tutor", s.v.name, 40) { n -> s.edit { copy(name = n) } }
            s.v.sheets.forEach { a ->
                val n = s.v.works.find { it.activity == a.id }?.tries?.map { it.item }?.distinct()?.size ?: 0
                DLink(a.title, "$n of ${a.tasks.size} tried") { open = a.id }
            }
            if (s.v.sheets.isEmpty()) DText("Your tutor sends you a message with a code. Paste it here to open the tasks.")
            Receive("Code from your tutor") { p -> receive(p, s.v) { s.set(it) } }
        }
        "Feedback" -> FeedbackSide(s)
        else -> TeacherReport(s)
    }
}

private fun receive(p: Packs.Pack, l: Learner, save: (Learner) -> Unit): String? {
    Packs.read(p, "sheet", Coaching.Sheet.serializer())?.let { a -> save(l.copy(sheets = l.sheets.filter { it.id != a.id } + a)); return null }
    Packs.read(p, "feedback", Feedback.serializer())?.let { f -> save(l.copy(feedback = l.feedback + f)); return null }
    return "This code is not for a learner. Open it under “I teach”."
}

@Composable
private fun SheetView(a: Coaching.Sheet, w: Work, feedback: List<Feedback>, save: (Work) -> Unit) {
    Text(a.title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)
    a.tasks.forEach { t -> key(t.id) { TaskView(t, w, feedback, save) } }
    if (a.sections.isNotEmpty()) {
        Head("Which part do you want to hear again?")
        a.sections.forEach { p -> Tick(p, p in w.repeats) { on -> save(w.copy(repeats = if (on) w.repeats + p else w.repeats - p)) } }
    }
    Head("Ask a question")
    var ask by rememberSaveable { mutableStateOf("") }
    var private by rememberSaveable { mutableStateOf(false) }
    DField("Your question", ask) { ask = it }
    Tick("Only for the tutor, not for the class", private) { private = it }
    Link("Add the question", ask.isNotBlank()) { save(w.copy(asks = w.asks + Coaching.Ask(ask.trim(), private))); ask = "" }
    w.asks.forEach { q -> Row(verticalAlignment = Alignment.CenterVertically) { Text((if (q.private) "Private · " else "") + q.text, Modifier.weight(1f)); Link("Remove") { save(w.copy(asks = w.asks - q)) } } }
    Head("How do you want your feedback?")
    Choices(Coaching.FORMATS, w.format) { save(w.copy(format = if (w.format == it) "" else it)) }
    CardBox {
        Text("What your tutor gets", style = MaterialTheme.typography.titleSmall)
        val out = Coaching.send(w)
        DText("Name: ${w.name.ifBlank { "not given" }}\nTries: ${out.tries.size}, with ${out.tries.sumOf { it.hints }} hints\nHidden answers: ${out.tries.count { it.hidden }}\nQuestions: ${out.asks.size}")
        Send("Send to the tutor", "Work: ${a.title}") { "My work on “${a.title}”. Open it in LockedIn → Study desk → Tutoring.\n" + Packs.wrap("work", Work.serializer(), out) }
    }
}

@Composable
private fun TaskView(t: Coaching.Task, w: Work, feedback: List<Feedback>, save: (Work) -> Unit) {
    val tries = w.tries.filter { it.item == t.id }
    var typed by rememberSaveable { mutableStateOf("") }
    var why by rememberSaveable { mutableStateOf("") }
    var hide by rememberSaveable { mutableStateOf(false) }
    var hints by rememberSaveable { mutableIntStateOf(0) }
    var path by rememberSaveable { mutableIntStateOf(-1) }
    var steps by remember { mutableStateOf(emptySet<Int>()) }
    var again by rememberSaveable { mutableStateOf(tries.isEmpty()) }
    CardBox {
        Text(t.skill, color = extra.muted)
        Text(t.q, style = MaterialTheme.typography.titleMedium)
        tries.forEachIndexed { i, x -> DText("Try ${i + 1} · " + (if (x.path >= 0) "route ${x.path + 1}" else x.answer) + if (x.hidden) " (hidden from the tutor)" else "") }
        val last = tries.lastOrNull()
        if (last != null && !again) {
            val r = Coaching.reply(t, last.answer)
            if (r != null) Verdict(r.right, r.note.ifEmpty { if (r.right) "This is the answer of your tutor." else "Your tutor expected this mistake." })
            else if (last.path < 0) DText("The app cannot mark this answer by itself. Your tutor checks it.")
            feedback.flatMap { it.notes }.filter { it.item == t.id }.forEach { n ->
                DText(if (Coaching.open(n, w.tries)) "Tutor · ${n.text}" else "Your tutor left a note. It opens after your second try.")
            }
            Link("Try again") { again = true; typed = ""; steps = emptySet() }
            return@CardBox
        }
        t.hints.take(hints).forEach { DText("Hint · $it") }
        if (hints < t.hints.size) Link("Show hint ${hints + 1} of ${t.hints.size}") { hints++ }
        if (t.paths.isNotEmpty()) {
            DText("Each route gives the same credit. Choose one.")
            Choices(t.paths.indices.map { "Route ${it + 1}" }, if (path < 0) "" else "Route ${path + 1}") { path = it.substringAfter(' ').toInt() - 1; steps = emptySet() }
            t.paths.getOrNull(path)?.forEachIndexed { i, s -> Tick(s, i in steps) { on -> steps = if (on) steps + i else steps - i } }
        } else DField("Your answer", typed, 300) { typed = it }
        DField("How did you get there?", why, 1500) { why = it }
        if (t.paths.isEmpty()) Tick("Send my reasoning, but hide my answer", hide) { hide = it }
        BigButton("Save this try", enabled = if (t.paths.isEmpty()) typed.isNotBlank() && (!hide || why.isNotBlank()) else path >= 0 && steps.size == t.paths[path].size) {
            save(w.copy(tries = w.tries + Coaching.Try(t.id, typed.trim(), why.trim(), hide, hints, path, today())))
            again = false
        }
    }
}

@Composable
private fun FeedbackSide(s: Held<Learner>) {
    if (s.v.feedback.isEmpty()) DText("No feedback yet. Send your work first, then paste the reply of your tutor here.")
    s.v.feedback.asReversed().forEach { f ->
        val at = s.v.feedback.lastIndexOf(f)
        fun put(n: Feedback) = s.edit { copy(feedback = feedback.mapIndexed { i, x -> if (i == at) n else x }) }
        val tries = s.v.works.filter { it.activity == f.activity }.flatMap { it.tries }
        CardBox {
            Text("${f.title} · ${f.from}", style = MaterialTheme.typography.titleMedium)
            f.answers.forEach { DText("Answer · $it") }
            f.notes.forEach { n -> DText(if (Coaching.open(n, tries)) "• ${n.text}" else "• One note opens after your second try at question ${n.item}.") }
            f.seen.forEach { DText("${it.by} saw you use “${it.skill}” at ${it.place} on ${day(it.day)}.") }
            f.changes.forEach { c ->
                Text(c, style = MaterialTheme.typography.titleSmall)
                Choices(listOf("Accept", "Decline"), when (f.choices[c]) { true -> "Accept"; false -> "Decline"; null -> "" }) { put(f.copy(choices = f.choices + (c to (it == "Accept")))) }
            }
            if (f.choices.isNotEmpty()) DText("Your choice stays on this phone.")
            var plan by remember(at) { mutableStateOf(f.plan) }
            DField("Which suggestion will you try, and when?", plan, 300) { plan = it }
            if (plan.trim() != f.plan) Link("Save my plan") { put(f.copy(plan = plan.trim())) }
            else if (f.plan.isNotEmpty()) Send("Tell the tutor", "Thanks: ${f.title}") { "I read your feedback on “${f.title}”. I will try this: ${f.plan}" }
            Delete(at) { s.edit { copy(feedback = feedback.filterIndexed { i, _ -> i != at }) } }
        }
    }
    Receive("Code from your tutor") { p -> receive(p, s.v) { s.set(it) } }
    Head("Hand over to another tutor")
    DText("Tick each line that the new tutor can see. Nothing else goes into the message.")
    val all = remember(s.v) { Coaching.summary(s.v.works, s.v.feedback).distinct() }
    var chosen by remember { mutableStateOf(emptySet<String>()) }
    all.forEach { l -> Tick(l, l in chosen) { on -> chosen = if (on) chosen + l else chosen - l } }
    val ok = all.filter { it in chosen }
    if (ok.isNotEmpty()) Send("Send ${ok.size} ${if (ok.size == 1) "line" else "lines"}", "Tutor summary") { ok.joinToString("\n") + "\n" + Packs.wrap("handover", Coaching.Handover.serializer(), Coaching.Handover(s.v.name, "the learner", ok, today())) }
}

@Composable
private fun TeacherReport(s: Held<Learner>) {
    val all = remember { SkillBook.all() }
    val skills = all.map { it.topic }.distinct()
    DText("A report from the attempts that you saved in your Learning city. Each skill has its own dates.")
    if (skills.isEmpty()) DText("Save an attempt in Study desk → Learning city first.")
    var on by remember { mutableStateOf(emptyMap<String, Pair<Int, Int>>()) }
    skills.forEach { k ->
        Tick(k, k in on) { v -> on = if (v) on + (k to (90 to 0)) else on - k }
        on[k]?.let { (from, to) ->
            DText("From ${day(today() - from)} to ${day(today() - to)}")
            Fine("First day, days ago", from, 0, 365) { n -> on = on + (k to (n to minOf(to, n))) }
            Fine("Last day, days ago", to, 0, 365) { n -> on = on + (k to (maxOf(from, n) to n)) }
        }
    }
    if (on.isEmpty()) return
    val text = on.entries.joinToString("\n\n") { (k, r) ->
        val part = all.filter { it.topic == k && it.date.toEpochDay() in (today() - r.first)..(today() - r.second) }
        "$k (${day(today() - r.first)} to ${day(today() - r.second)})\n${part.size} attempts, ${SkillBook.percent(part)}" + part.takeLast(5).joinToString("") { "\n• ${it.date}: ${it.problem}, ${it.result.lowercase()}" }
    }
    CardBox { Text(text) }
    Send("Send the report", "Skill report") { (if (s.v.name.isBlank()) "" else "Learner: ${s.v.name}\n\n") + text }
}

// ---- Tutor ----

@Composable
private fun TutorSide() {
    val s = hold(tutorShelf)
    var tab by rememberSaveable { mutableStateOf("Activities") }
    var open by rememberSaveable { mutableStateOf("") }
    Choices(listOf("Activities", "Inbox", "Class", "Session", "Calendar", "Example"), tab) { tab = it; open = "" }
    when (tab) {
        "Activities" -> {
            val a = s.v.activities.find { it.id == open }
            if (a != null) { Link("‹ All activities") { open = "" }; ActivityView(s, a) { open = "" }; return }
            DField("Your name for learners", s.v.name, 40) { n -> s.edit { copy(name = n) } }
            BigButton("New activity") { val n = Activity(UUID.randomUUID().toString().take(8), "New activity"); s.edit { copy(activities = activities + n) }; open = n.id }
            s.v.activities.asReversed().forEach { DLink(it.title, "${it.items.size} questions · ${s.v.works.count { w -> w.activity == it.id }} replies") { open = it.id } }
        }
        "Inbox" -> Inbox(s)
        "Class" -> ClassView(s)
        "Session" -> SessionPlan(s)
        "Calendar" -> ReturnCalendar(s)
        else -> Example()
    }
}

@Composable
private fun ActivityView(s: Held<Tutor>, a: Activity, gone: () -> Unit) {
    fun put(n: Activity) = s.edit { copy(activities = activities.map { if (it.id == n.id) n else it }) }
    var tab by rememberSaveable { mutableStateOf("Write") }
    Choices(listOf("Write", "Coach", "Small screen", "Second version", "Reflect"), tab) { tab = it }
    when (tab) {
        "Write" -> WriteActivity(a, ::put) { s.edit { copy(activities = activities.filter { it.id != a.id }) }; gone() }
        "Coach" -> CoachMode(a, ::put)
        "Small screen" -> SmallScreen(a)
        "Second version" -> {
            val bank = s.v.activities.filter { it.id != a.id }.flatMap { it.items }
            val v = remember(a, bank) { Coaching.parallel(a, bank) }
            DText("The app looks in your other activities. It takes a different question for each skill, and never one from this paper.")
            v.items.forEach { DText("${it.skill} · ${it.q}") }
            if (v.missing.isNotEmpty()) Verdict(false, "Write one more question for: ${v.missing.joinToString()}.")
            BigButton("Make version B", enabled = v.missing.isEmpty() && v.items.isNotEmpty()) {
                val n = a.copy(id = UUID.randomUUID().toString().take(8), title = a.title + " · B", items = v.items, help = emptyList(), reflection = "")
                s.edit { copy(activities = activities + n) }
                gone()
            }
        }
        else -> {
            val r = Coaching.reflect(a, s.v.works.filter { it.activity == a.id }.flatMap { it.asks })
            DText("Only on this phone. The app compares words, so read the questions yourself.")
            r.goals.forEach { (g, n) -> DText("$g · $n ${if (n == 1) "question" else "questions"}") }
            if (a.goals.isEmpty()) DText("Add goals under Write.")
            if (r.outside.isNotEmpty()) { Head("Questions outside your goals"); r.outside.forEach { DText("• $it") } }
            var text by remember { mutableStateOf(a.reflection) }
            DField("What will you teach in a different way?", text, 1500) { text = it; put(a.copy(reflection = it)) }
        }
    }
}

@Composable
private fun WriteActivity(a: Activity, put: (Activity) -> Unit, drop: () -> Unit) {
    var title by remember { mutableStateOf(a.title) }
    var sections by remember { mutableStateOf(a.sections.joinToString("\n")) }
    var goals by remember { mutableStateOf(a.goals.joinToString("\n")) }
    var links by remember { mutableStateOf(a.links.joinToString("\n")) }
    var edit by remember { mutableStateOf<Item?>(null) }
    edit?.let { e -> ItemEditor(e, { edit = null }) { n -> put(a.copy(items = if (a.items.any { it.id == n.id }) a.items.map { if (it.id == n.id) n else it } else a.items + n)); edit = null }; return }
    DField("Title", title, 80) { title = it; put(a.copy(title = it.ifBlank { "Untitled" })) }
    a.items.forEach { i ->
        CardBox {
            Text(i.q, style = MaterialTheme.typography.titleMedium)
            DText(listOfNotNull(i.skill, i.answer.takeIf { it.isNotBlank() }?.let { "answer: $it" }, i.paths.size.takeIf { it > 0 }?.let { "$it routes" }, i.fixes.size.takeIf { it > 0 }?.let { "$it corrections" }, i.hints.size.takeIf { it > 0 }?.let { "$it hints" }).joinToString(" · "))
            Row { Link("Change") { edit = i }; Delete(i.id) { put(a.copy(items = a.items - i)) } }
        }
    }
    Link("+ Add a question") { edit = Item((a.items.maxOfOrNull { it.id } ?: 0) + 1, "", "", "") }
    DField("Parts of the lesson, one on each line", sections, 1000) { sections = it; put(a.copy(sections = lines(it))) }
    DField("Goals, one on each line", goals, 1000) { goals = it; put(a.copy(goals = lines(it))) }
    DField("Web links that the lesson needs, one on each line", links, 2000) { links = it; put(a.copy(links = lines(it))) }
    LinkCheck(a.links)
    if (a.items.isNotEmpty()) CardBox {
        Text("Send to learners", style = MaterialTheme.typography.titleSmall)
        DText("The copy has no readable answers. Exact answers and your corrections open only when a learner types them. A determined person can still guess short answers.")
        Send("Send the activity", "Activity: ${a.title}") { "“${a.title}”. Open it in LockedIn → Study desk → Tutoring.\n" + Packs.wrap("sheet", Coaching.Sheet.serializer(), Coaching.sheet(a)) }
    }
    Delete(a.id, "Delete the activity", drop)
}

@Composable
private fun LinkCheck(links: List<String>) {
    if (links.isEmpty()) return
    val scope = rememberCoroutineScope()
    var out by remember(links) { mutableStateOf(emptyMap<String, String>()) }
    var busy by remember { mutableStateOf(false) }
    Link(if (busy) "Checking…" else "Check if the links still work", !busy) {
        busy = true
        scope.launch {
            links.forEach { l -> out = out + (l to withContext(Dispatchers.IO) { probe(l) }) }
            busy = false
        }
    }
    out.forEach { (l, r) -> DText("$l\n$r") }
}

internal fun probe(link: String): String =
    try {
        com.lockedin.morning.core.Vault.gate()
        val c = URL(if ("://" in link) link else "https://$link").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        // Some servers refuse HEAD, so ask for the page and read nothing.
        val code = c.responseCode
        c.disconnect()
        when (code) {
            in 200..399 -> "✓ Works"
            404, 410 -> "⚠ The page is gone"
            401, 403 -> "The site needs a sign-in. Check it yourself."
            else -> "⚠ The site answered with error $code"
        }
    } catch (e: Exception) {
        "⚠ No answer. Check the address and your connection."
    }

@Composable
private fun ItemEditor(start: Item, cancel: () -> Unit, done: (Item) -> Unit) {
    var skill by rememberSaveable { mutableStateOf(start.skill) }
    var needs by rememberSaveable { mutableStateOf(start.needs) }
    var q by rememberSaveable { mutableStateOf(start.q) }
    var answer by rememberSaveable { mutableStateOf(start.answer) }
    var hints by rememberSaveable { mutableStateOf(start.hints.joinToString("\n")) }
    var fixes by rememberSaveable { mutableStateOf(start.fixes.joinToString("\n") { "${it.wrong} = ${it.note}" }) }
    var more by rememberSaveable { mutableStateOf(start.extra) }
    var paths by rememberSaveable { mutableStateOf(start.paths.joinToString("\n\n") { it.joinToString("\n") }) }
    DField("Question or practical task", q) { q = it }
    DField("Skill", skill, 60) { skill = it }
    DField("Skill that it needs first", needs, 60) { needs = it }
    DField("Answer", answer, 200) { answer = it }
    DField("Hints, one on each line", hints, 1500) { hints = it }
    DField("Corrections: wrong answer = your note", fixes, 2000) { fixes = it }
    DField("Harder problem after the right answer", more, 600) { more = it }
    DField("Practical routes: one step on each line, an empty line between routes", paths, 3000) { paths = it }
    BigButton("Save", enabled = q.isNotBlank() && skill.isNotBlank() && (answer.isNotBlank() || paths.isNotBlank())) {
        done(
            start.copy(
                skill = skill.trim(), q = q.trim(), answer = answer.trim(), needs = needs.trim(), extra = more.trim(), hints = lines(hints),
                fixes = lines(fixes).filter { '=' in it }.map { Coaching.Fix(it.substringBefore('=').trim(), it.substringAfter('=').trim()) }.filter { it.wrong.isNotEmpty() && it.note.isNotEmpty() },
                paths = paths.split(Regex("\\n\\s*\\n")).map(::lines).filter { it.isNotEmpty() },
            )
        )
    }
    Link("Cancel", click = cancel)
}

/** The tutor sits next to the learner. The answer stays on the tutor's phone. */
@Composable
private fun CoachMode(a: Activity, put: (Activity) -> Unit) {
    var at by rememberSaveable { mutableIntStateOf(0) }
    var said by remember { mutableStateOf("") }
    val i = a.items.getOrNull(at)
    if (a.items.isEmpty()) { DText("Add questions under Write first."); return }
    if (i != null) {
        DText("Question ${at + 1} of ${a.items.size}. The learner’s copy does not show this answer.")
        Text(i.q, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)
        CardBox { Text("Only on your phone", color = extra.muted); Text(i.answer.ifBlank { i.paths.joinToString("\n") { it.joinToString(" → ") } }, style = MaterialTheme.typography.titleMedium); i.hints.forEach { DText("Hint · $it") }; i.fixes.forEach { DText("If “${it.wrong}” · ${it.note}") } }
        DField("What did you say?", said, 200) { said = it }
        DText("How much help did the learner need? Each tap saves one prompt.")
        Choices(Coaching.LEVELS, "") { l -> put(a.copy(help = a.help + Coaching.Prompt(i.id, Coaching.LEVELS.indexOf(l), said.trim(), today()))); said = "" }
        a.help.filter { it.item == i.id }.takeLast(5).forEach { DText("${day(it.day)} · ${Coaching.LEVELS[it.level]}" + if (it.text.isEmpty()) "" else " · ${it.text}") }
        Row { Link("Back", at > 0) { at-- }; Link(if (at == a.items.lastIndex) "Finish" else "Next") { at++ } }
    } else {
        Head("Help in this activity")
        a.items.forEach { x ->
            val p = a.help.filter { it.item == x.id }
            DText("${x.q}\n" + if (p.isEmpty()) "Not coached yet" else "${p.count { it.level > 0 }} prompts, most help: ${Coaching.LEVELS[p.maxOf { it.level }].lowercase()}, last time: ${Coaching.LEVELS[p.last().level].lowercase()}")
        }
        Link("Start again") { at = 0 }
    }
}

/** The learner's view in the size of a small phone: 320 × 533 dp, with a larger text size if you want. */
@Composable
private fun SmallScreen(a: Activity) {
    var big by rememberSaveable { mutableStateOf(false) }
    Tick("Large text (130%)", big) { big = it }
    if (a.items.isEmpty()) { DText("Add questions under Write first."); return }
    val sheet = remember(a) { Coaching.sheet(a) }
    var w by remember { mutableStateOf(Work(a.id, a.title, "Preview")) }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val fit = minOf(1f, maxWidth.value / 326f)
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density * fit, if (big) 1.3f else 1f)) {
            Column(Modifier.border(3.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.large).padding(3.dp).size(320.dp, 533.dp).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SheetView(sheet, w, emptyList()) { w = it }
            }
        }
    }
    DText("Answers in this preview are not saved.")
}

@Composable
private fun Inbox(s: Held<Tutor>) {
    var open by rememberSaveable { mutableIntStateOf(-1) }
    val w = s.v.works.getOrNull(open)
    if (w != null) { Link("‹ Inbox") { open = -1 }; Reply(s, w) { open = -1 }; return }
    if (s.v.works.isEmpty()) DText("Learners send you a message with a code. Paste it here.")
    s.v.works.forEachIndexed { i, x -> DLink("${x.name.ifBlank { "No name" }} · ${x.title}", "${x.tries.size} tries · ${x.asks.size} questions" + (if (x.asks.any { it.private }) " · one is private" else "") + if (x.format.isEmpty()) "" else " · wants: ${x.format.lowercase()}") { open = i } }
    s.v.received.forEach { h -> CardBox { Text("Summary of ${h.name.ifBlank { "a learner" }}", style = MaterialTheme.typography.titleMedium); h.lines.forEach { DText("• $it") }; Delete(h) { s.edit { copy(received = received - h) } } } }
    Receive("Code from a learner") { p ->
        Packs.read(p, "work", Work.serializer())?.let { n -> s.edit { copy(works = works.filter { !(it.activity == n.activity && it.name == n.name) } + n) }; return@Receive null }
        Packs.read(p, "handover", Coaching.Handover.serializer())?.let { h -> s.edit { copy(received = received + h) }; return@Receive null }
        "This code is not for a tutor. Open it under “I learn”."
    }
}

@Composable
private fun Reply(s: Held<Tutor>, w: Work, close: () -> Unit) {
    val a = s.v.activities.find { it.id == w.activity }
    Text("${w.name.ifBlank { "Learner" }} · ${w.title}", Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)
    if (w.format.isNotEmpty()) DText("Wants feedback as: ${w.format.lowercase()}")
    var notes by remember { mutableStateOf(emptyMap<Int, String>()) }
    var later by remember { mutableStateOf(emptySet<Int>()) }
    w.tries.groupBy { it.item }.forEach { (id, tries) ->
        val i = a?.items?.find { it.id == id }
        CardBox {
            Text(i?.q ?: "Question $id", style = MaterialTheme.typography.titleMedium)
            i?.answer?.takeIf { it.isNotBlank() }?.let { DText("Key · $it") }
            tries.forEachIndexed { n, t ->
                DText("Try ${n + 1} · " + (if (t.hidden) "answer hidden by the learner" else if (t.path >= 0) "route ${t.path + 1}" else t.answer) + when (i?.let { Coaching.right(it, t) }) { true -> " ✓"; false -> " ✗"; null -> "" })
                if (t.why.isNotBlank()) DText("Reasoning · ${t.why}")
            }
            val used = tries.maxOf { it.hints }
            DText(if (used == 0) "No hints used" else "Hints already used:\n" + (i?.hints?.take(used)?.joinToString("\n") { "• $it" } ?: "$used"))
            DField("Your note", notes[id].orEmpty(), 1000) { notes = notes + (id to it) }
            Tick("Show the note after the second try", id in later) { later = if (it) later + id else later - id }
        }
    }
    if (w.asks.isNotEmpty()) Head("Questions")
    var answers by remember { mutableStateOf(emptyMap<Int, String>()) }
    w.asks.forEachIndexed { n, q -> DField((if (q.private) "Private · " else "") + q.text, answers[n].orEmpty(), 800) { answers = answers + (n to it) } }
    var changes by rememberSaveable { mutableStateOf("") }
    DField("Suggested changes to the plan, one on each line", changes, 1000) { changes = it }
    Head("A skill that you saw in real use")
    var skill by rememberSaveable { mutableStateOf("") }
    var place by rememberSaveable { mutableStateOf("") }
    DField("Skill", skill, 60) { skill = it }
    DField("Where did you see it?", place, 100) { place = it }
    Send("Send the feedback", "Feedback: ${w.title}") {
        val f = Feedback(
            w.activity, w.title, s.v.name.ifBlank { "Tutor" }, w.name,
            notes.filterValues { it.isNotBlank() }.map { Coaching.Note(it.key, it.value.trim(), it.key in later) }, lines(changes),
            if (skill.isBlank() || place.isBlank()) emptyList() else listOf(Coaching.Seen(skill.trim(), place.trim(), s.v.name.ifBlank { "Your tutor" }, today())),
            answers.filterValues { it.isNotBlank() }.map { "${w.asks[it.key].text} — ${it.value.trim()}" },
        )
        "Feedback on “${w.title}”. Open it in LockedIn → Study desk → Tutoring.\n" + Packs.wrap("feedback", Feedback.serializer(), f)
    }
    Delete(w, "Remove from the inbox") { s.edit { copy(works = works - w) }; close() }
}

@Composable
private fun ClassView(s: Held<Tutor>) {
    val names = s.v.activities.map { it.title }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val a = s.v.activities.getOrNull(at) ?: s.v.activities.firstOrNull()
    if (a == null) { DText("Make an activity first."); return }
    Choices(names, a.title) { at = names.indexOf(it) }
    val works = s.v.works.filter { it.activity == a.id }
    Head("Skills with gaps")
    val gaps = Coaching.gaps(a, works)
    if (works.map { it.name }.distinct().size < Coaching.CROWD) DText("This view needs replies from at least ${Coaching.CROWD} learners. It never shows names.")
    gaps.forEach { g ->
        DText("${g.skill} · ${g.wrong} of ${g.of} not right yet" + if (g.wrong > 0 && g.needs.isNotEmpty()) "\nCheck this first: ${g.needs}" else "")
        Bar(g.wrong / g.of.toFloat(), color = extra.warning)
    }
    if (a.sections.isNotEmpty()) {
        Head("Pace")
        val pace = Coaching.pace(a, works)
        pace.forEach { (p, n) -> DText("$p · $n asked to hear it again"); Bar(n / works.size.coerceAtLeast(1).toFloat(), color = if (n * 3 >= works.size && n > 0) extra.warning else MaterialTheme.colorScheme.primary) }
    }
    Head("Questions from the class")
    val topics = Coaching.topics(works.flatMap { it.asks })
    val answered = s.v.answers.flatMap { it.questions }.toSet()
    val hidden = works.flatMap { it.asks }.count { it.private }
    if (hidden > 0) DText("$hidden private ${if (hidden == 1) "question is" else "questions are"} only in the inbox.")
    if (topics.isEmpty()) DText("No open questions.")
    topics.forEach { t ->
        val waiting = t.asks.map { it.text }.filter { it !in answered }
        if (waiting.isNotEmpty()) key(t.key) {
            var on by remember { mutableStateOf(waiting.toSet()) }
            var text by remember { mutableStateOf("") }
            CardBox {
                Text(t.key.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleSmall)
                waiting.forEach { q -> Tick(q, q in on) { v -> on = if (v) on + q else on - q } }
                DField("One answer for the ticked questions", text, 1500) { text = it }
                Link("Save the answer", text.isNotBlank() && on.isNotEmpty()) { s.edit { copy(answers = answers + Coaching.Reply2(on.toList(), text.trim(), today())) } }
            }
        }
    }
    s.v.answers.filter { r -> works.any { w -> w.asks.any { it.text in r.questions } } }.forEach { r ->
        CardBox { DText("This answer closed ${r.questions.size} ${if (r.questions.size == 1) "question" else "related questions"}."); Text(r.text); Row { Send("Send to the class", "Class answer") { r.questions.joinToString("\n") { "Q: $it" } + "\n\n" + r.text } ; Delete(r) { s.edit { copy(answers = answers - r) } } } }
    }
}

@Composable
private fun SessionPlan(s: Held<Tutor>) {
    var minutes by rememberSaveable { mutableIntStateOf(45) }
    val asks = s.v.works.flatMap { it.asks }
    val private = asks.count { it.private }
    DText("A plan from the questions that learners sent before the session. You can change each part.")
    if (private > 0) DText("$private private ${if (private == 1) "question stays" else "questions stay"} out of the plan.")
    Fine("Session length", minutes, 15, 180, " min") { minutes = it }
    BigButton(if (s.v.plan.isEmpty()) "Make a plan" else "Make a new plan") { s.edit { copy(plan = Coaching.plan(Coaching.topics(asks), minutes)) } }
    fun put(l: List<Coaching.Part>) = s.edit { copy(plan = l) }
    s.v.plan.forEachIndexed { i, p ->
        CardBox {
            DField("Part ${i + 1}", p.title, 80) { t -> put(s.v.plan.mapIndexed { n, x -> if (n == i) x.copy(title = t) else x }) }
            p.questions.forEach { DText("• $it") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Link("−") { put(s.v.plan.mapIndexed { n, x -> if (n == i) x.copy(minutes = (x.minutes - 1).coerceAtLeast(0)) else x }) }
                Text("${p.minutes} min", textAlign = TextAlign.Center)
                Link("+") { put(s.v.plan.mapIndexed { n, x -> if (n == i) x.copy(minutes = x.minutes + 1) else x }) }
                Link("Up", i > 0) { put(s.v.plan.toMutableList().also { it.add(i - 1, it.removeAt(i)) }) }
                Link("Remove") { put(s.v.plan.filterIndexed { n, _ -> n != i }) }
            }
        }
    }
    if (s.v.plan.isNotEmpty()) { DText("Total: ${s.v.plan.sumOf { it.minutes }} minutes"); Link("+ Add a part") { put(s.v.plan + Coaching.Part("New part", 5)) } }
}

@Composable
private fun ReturnCalendar(s: Held<Tutor>) {
    var name by rememberSaveable { mutableStateOf("") }
    var due by rememberSaveable { mutableIntStateOf(7) }
    var papers by rememberSaveable { mutableIntStateOf(20) }
    var each by rememberSaveable { mutableIntStateOf(10) }
    var daily by rememberSaveable { mutableIntStateOf(90) }
    DText("Gives each assessment its own return day, so that learners do not get all feedback at once.")
    Fine("Marking time on a weekday", daily, 15, 300, " min") { daily = it }
    Coaching.returns(s.v.papers, daily).forEach { r ->
        CardBox { Text("${r.day.format(short)} · ${r.paper.name}", style = MaterialTheme.typography.titleMedium); DText("Due ${day(r.paper.due)} · ${r.paper.papers} papers · ${r.paper.papers * r.paper.minutes} minutes of marking"); Delete(r.paper) { s.edit { copy(papers = this.papers - r.paper) } } }
    }
    Head("Add an assessment")
    DField("Name", name, 60) { name = it }
    Fine("Due in", due, 0, 120, " days") { due = it }
    DText(day(today() + due))
    Fine("Papers", papers, 1, 200) { papers = it }
    Fine("Minutes for one paper", each, 1, 60, " min") { each = it }
    BigButton("Add", enabled = name.isNotBlank()) { s.edit { copy(papers = this.papers + Coaching.Paper(name.trim(), today() + due, papers, each)) }; name = "" }
}

/** Shares a line of thought without the people in it. */
@Composable
private fun Example() {
    var text by rememberSaveable { mutableStateOf("") }
    var keep by remember { mutableStateOf(emptyMap<Int, Boolean>()) }
    DText("Write how you solved a problem. The app marks sentences that can name a person, a place or contact details. You decide what stays.")
    DField("Your reasoning, with examples", text, 5000) { text = it; keep = emptyMap() }
    val parts = remember(text) { Coaching.personal(text) }
    parts.forEachIndexed { i, (l, own) -> val on = keep[i] ?: !own; Tick(l + if (own) "  ⚠ personal?" else "", on) { keep = keep + (i to it) } }
    val out = parts.filterIndexed { i, (_, own) -> keep[i] ?: !own }.joinToString(" ") { it.first }
    if (out.isNotEmpty()) { Head("Your message"); CardBox { Text(out) }; Send("Send", "Reasoning example") { out } }
}
