package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.lockedin.morning.learn.quiz.*
import com.lockedin.morning.ui.lock.OptionRow
import com.lockedin.morning.ui.lock.OptionState
import com.lockedin.morning.ui.puzzle.Verdict
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import kotlin.random.Random

/** The learner's own questions, their sources and spelling pairs. */
@Composable
internal fun QuestionDesk() {
    com.lockedin.morning.ui.skill.AskTime()
    var w by remember { mutableStateOf(Workshop.load()) }
    var tab by rememberSaveable { mutableStateOf(if (w.items.isEmpty()) "Questions" else "Practise") }
    fun save(n: Workshop) { w = n; n.save() }
    Choices(listOf("Practise", "Questions", "Sources", "Spelling", "Kept"), tab) { tab = it }
    when (tab) {
        "Practise" -> Practise(w, ::save) { tab = "Questions" }
        "Questions" -> Questions(w, ::save)
        "Sources" -> Sources(w, ::save)
        "Spelling" -> SpellingPairs(w, ::save)
        else -> com.lockedin.morning.ui.review.KeptQuestions()
    }
}

@Composable
private fun Practise(w: Workshop, save: (Workshop) -> Unit, write: () -> Unit) {
    val waiting = w.items.size - w.ready().size
    if (waiting > 0) DText("$waiting ${if (waiting == 1) "question waits" else "questions wait"}, because the source changed. Check them under Questions.")
    // The weakest questions come first. The order stays the same while you practise.
    val order = remember { w.ready().shuffled().sortedBy { it.right - 2 * it.wrong }.map { it.id } }
    var at by remember { mutableIntStateOf(0) }
    val hide = checklist("quiz.hideSkill", "Hide the skill label")
    checklist("quiz.mixups", "Use my mix-ups as wrong choices")
    val o = order.getOrNull(at)?.let { id -> w.items.find { it.id == id } }
    if (o == null) {
        DText(if (order.isEmpty()) "Write a question first." else "You answered all ${order.size} questions.")
        if (order.isEmpty()) BigButton("Write a question", onClick = write) else BigButton("Start again") { at = 0 }
        return
    }
    key(at) {
        var typed by remember { mutableStateOf("") }
        var mark by remember { mutableStateOf<Workshop.Mark?>(null) }
        var harder by remember { mutableStateOf(false) }
        var options by remember { mutableStateOf(emptyList<String>()) }
        fun answer(given: String) {
            typed = given
            val m = w.mark(o, given)
            mark = m
            // A close answer waits for your own decision.
            if (m != Workshop.Mark.Close) save(w.answered(o.id, m < Workshop.Mark.Unit))
            if (m == Workshop.Mark.Wrong) MixUps.note(o.answers[0], given)
        }
        DText("${at + 1} of ${order.size}" + if (hide) "" else " · " + Skill.of(o.q).label)
        Text(o.q, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)
        if (w.unproven(o)) DText("⚠ This answer has no source sentence. Check it before you trust it.")
        val m = mark
        if (m == null) {
            if (options.isEmpty()) {
                DField("Your answer", typed, 200) { typed = it }
                BigButton("Check", enabled = typed.isNotBlank()) { answer(typed) }
                if (w.items.size >= 3) TextButton(onClick = { options = w.options(o, MixUps.load(), Random.Default) }) { Text("Show choices") }
            } else options.forEach { OptionRow(it, OptionState.Idle) { answer(it) } }
        } else {
            DText("Your answer · $typed")
            val key = o.answers[0]
            when (m) {
                Workshop.Mark.Right -> Verdict(true, key)
                Workshop.Mark.Other -> Verdict(true, "Your source supports this answer too. The first answer is: $key.")
                Workshop.Mark.Converted -> Verdict(true, "The same amount in a different unit. The key is $key.")
                Workshop.Mark.Unit -> Verdict(false, "The number can be right, but the unit does not fit. The key is $key.")
                Workshop.Mark.Close -> Verdict(false, "Almost. The key is $key. Did you mean this?")
                Workshop.Mark.Wrong -> Verdict(false, "The key is $key.")
            }
            o.answers.forEachIndexed { i, a -> o.quotes.getOrNull(i)?.takeIf { it.isNotEmpty() }?.let { DText("$a · “$it”") } }
            if (m == Workshop.Mark.Close) Row {
                TextButton(onClick = { save(w.answered(o.id, true)); mark = Workshop.Mark.Right }) { Text("Yes, count it") }
                TextButton(onClick = { save(w.answered(o.id, false)); mark = Workshop.Mark.Wrong }) { Text("No") }
            } else {
                if (m < Workshop.Mark.Unit)
                    if (harder) Editor(w, Workshop.Own(w.nextId(), o.q, listOf(""), o.source, from = o.id), "Harder version of this question", { harder = false }) { save(it); harder = false }
                    else TextButton(onClick = { harder = true }) { Text("Write a harder version") }
                BigButton("Next") { at++ }
            }
        }
    }
}

@Composable
private fun Questions(w: Workshop, save: (Workshop) -> Unit) {
    var edit by remember { mutableStateOf<Workshop.Own?>(null) }
    val e = edit
    if (e != null) {
        Editor(w, e, if (w.items.any { it.id == e.id }) "Change the question" else "New question", { edit = null }) { save(it); edit = null }
        return
    }
    BigButton("Write a question") { edit = Workshop.Own(w.nextId(), "", listOf("")) }
    if (w.items.isEmpty()) DText("Write a question and its answer. Add a source, and the app shows the sentence that proves the answer.")
    var gone by remember { mutableLongStateOf(0) }
    w.items.asReversed().forEach { o ->
        val changes = w.changes(o)
        AppCard(Modifier.fillMaxWidth()) {
            Text(o.q, style = MaterialTheme.typography.titleMedium)
            DText(o.answers.joinToString(" / ") + " · " + Skill.of(o.q).label + " · ${o.right} right, ${o.wrong} wrong")
            w.items.find { it.id == o.from }?.let { DText("Harder version of: ${it.q}") }
            if (w.unproven(o)) DText("⚠ No source sentence for the main answer")
            (o.answers.drop(1) - w.credited(o).toSet()).forEach { DText("“$it” gets no credit yet, because the source does not name it.") }
            changes.forEach { c ->
                Text("The source changed. Is “${c.answer}” still right?", style = MaterialTheme.typography.titleSmall)
                DText("Before · ${c.before}\nNow · ${c.now.ifEmpty { "This sentence is gone." }}")
            }
            Row {
                if (changes.isNotEmpty()) TextButton(onClick = { save(w.put(o)) }) { Text("Still right") }
                TextButton(onClick = { edit = o }) { Text("Change") }
                TextButton(onClick = { if (gone == o.id) save(w.drop(o.id)) else gone = o.id }) { Text(if (gone == o.id) "Tap again to delete" else "Delete") }
            }
        }
    }
}

@Composable
private fun Editor(w: Workshop, start: Workshop.Own, title: String, cancel: () -> Unit, done: (Workshop) -> Unit) {
    var q by rememberSaveable(start.id) { mutableStateOf(start.q) }
    var a by rememberSaveable(start.id) { mutableStateOf(start.answers.joinToString("\n")) }
    var source by rememberSaveable(start.id) { mutableLongStateOf(start.source) }
    var exact by rememberSaveable(start.id) { mutableStateOf(start.exactUnit) }
    Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    DField("Question", q) { q = it }
    DField("Answers, one on each line", a, 600) { a = it }
    DText("The first answer always counts. Each extra answer counts only when the source names it.")
    if (w.sources.isNotEmpty()) {
        val names = listOf("No source") + w.sources.mapIndexed { i, s -> "${i + 1}. ${s.title}" }
        Choices(names, names[w.sources.indexOfFirst { it.id == source } + 1]) { n -> source = names.indexOf(n).let { if (it == 0) 0L else w.sources[it - 1].id } }
    } else DText("You can add a source text under Sources.")
    val lines = a.lines().filter { it.isNotBlank() }
    if (lines.any { (Units.read(it)?.unit ?: "") != "" }) TextButton(onClick = { exact = !exact }) { Text((if (exact) "✓ " else "○ ") + "The answer must use this unit") }
    BigButton("Save", enabled = q.isNotBlank() && lines.isNotEmpty() && (start.from == 0L || q.trim() != start.q || start.answers[0].isNotEmpty())) {
        done(w.put(start.copy(q = q, answers = lines, source = source, exactUnit = exact)))
    }
    TextButton(onClick = cancel) { Text("Cancel") }
}

@Composable
private fun Sources(w: Workshop, save: (Workshop) -> Unit) {
    var id by rememberSaveable { mutableLongStateOf(0) }
    var title by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var gone by remember { mutableLongStateOf(0) }
    var open by rememberSaveable { mutableStateOf(false) }
    if (open) {
        DField("Title", title, 80) { title = it }
        DField("Text", text, 20000) { text = it }
        BigButton("Save", enabled = title.isNotBlank() && text.isNotBlank()) {
            // A new source can prove answers that had no sentence, but only questions without old quotes change by themselves.
            save(w.put(Workshop.Source(if (id == 0L) w.nextId() else id, title.trim(), text.trim())))
            open = false
        }
        TextButton(onClick = { open = false }) { Text("Cancel") }
        return
    }
    BigButton("Add a source") { id = 0; title = ""; text = ""; open = true }
    DText("Paste a text that you trust. If you change it later, the app finds the questions that depended on the old sentence.")
    w.sources.forEach { s ->
        val used = w.items.filter { it.source == s.id }
        val changed = used.count { w.changes(it).isNotEmpty() }
        AppCard(Modifier.fillMaxWidth()) {
            Text(s.title, style = MaterialTheme.typography.titleMedium)
            DText("${used.size} ${if (used.size == 1) "question" else "questions"}" + if (changed > 0) " · $changed to check" else "")
            Row {
                TextButton(onClick = { id = s.id; title = s.title; text = s.text; open = true }) { Text("Change") }
                TextButton(onClick = { if (gone == s.id) save(w.drop(s.id)) else gone = s.id }) { Text(if (gone == s.id) "Tap again to delete" else "Delete") }
            }
        }
    }
}

@Composable
private fun SpellingPairs(w: Workshop, save: (Workshop) -> Unit) {
    var line by rememberSaveable { mutableStateOf("") }
    DText("Words in one line count as the same word. This works here and when you type answers in your card reviews.")
    DField("For example: colour = color", line, 120) { line = it }
    BigButton("Add", enabled = Spelling.group(line) != null) { save(w.copy(spelling = w.spelling + listOf(Spelling.group(line)!!))); line = "" }
    val more = Spelling.common.filter { g -> w.spelling.none { old -> old.any { it.equals(g[0], true) } } }
    if (more.isNotEmpty()) TextButton(onClick = { save(w.copy(spelling = w.spelling + more)) }) { Text("Add ${more.size} common British and American pairs") }
    w.spelling.forEach { g -> TextButton(onClick = { save(w.copy(spelling = w.spelling - listOf(g).toSet())) }) { Text(g.joinToString(" = ") + "   ✕ Remove") } }
}
