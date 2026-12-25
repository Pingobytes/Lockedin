package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.Reasoning.Record
import com.lockedin.morning.ui.theme.*
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

private fun Record.encode(): String =
    JSONArray(
            listOf(
                day.toString(),
                task,
                attempt,
                rule,
                type,
                verb,
                fix,
                why,
                confident,
                prerequisite,
                question,
                alert,
                next,
                transfer,
                outcome,
            )
        )
        .toString()

private fun decodeRecord(s: Any?) =
    runCatching {
            with(JSONArray(s.toString())) {
                Record(
                    LocalDate.parse(getString(0)),
                    getString(1),
                    getString(2),
                    getString(3),
                    getString(4),
                    getString(5),
                    getString(6),
                    getString(7),
                    getBoolean(8),
                    getString(9),
                    getString(10),
                    getString(11),
                    getString(12),
                    getString(13),
                    getString(14),
                )
            }
        }
        .getOrNull()

@Composable
internal fun CorrectionDesk() {
    val p = Workflows.local
    val day = Time.todayDate()
    var rev by remember { mutableIntStateOf(0) }
    val entries =
        remember(rev) {
            p.all
                .filterKeys { it.startsWith("reason.") }
                .mapNotNull { (id, s) -> decodeRecord(s)?.let { id to it } }
                .sortedByDescending { it.first }
        }
    val rows = entries.map { it.second }
    fun save(id: String, r: Record) {
        p.edit().putString(id, r.encode()).apply()
        rev++
    }
    var page by rememberSaveable { mutableStateOf("Review") }
    var source by rememberSaveable { mutableStateOf("") }
    var solution by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf("") }
    val active = entries.firstOrNull { it.first == open }
    Choices(listOf("Review", "Record", "Patterns", "Mentor", "Repair", "Symbols"), page) {
        page = it
        open = ""
    }
    if (page == "Repair") {
        Repair()
        return
    }
    if (page == "Symbols") {
        val dict = field("reasonSymbols", "Symbol | meaning | where I confused it", 5000)
        var q by rememberSaveable { mutableStateOf("") }
        DField("Look up", q) { q = it }
        dict.lines().filter { it.isNotBlank() && it.contains(q, true) }.forEach { DText(it) }
        val sources = field("reasonConventions", "Quantity | convention | source", 4000)
        val conflicts = remember(sources) { Reasoning.conflicts(sources.lines()) }
        if (conflicts.isNotEmpty())
            DText("Possible convention conflicts\n" + conflicts.joinToString("\n"))
        return
    }
    if (page == "Record") {
        var task by rememberSaveable { mutableStateOf(source) }
        var wrong by rememberSaveable { mutableStateOf("") }
        var kind by rememberSaveable { mutableStateOf("") }
        var rule by rememberSaveable { mutableStateOf("") }
        var verb by rememberSaveable { mutableStateOf("") }
        var fix by rememberSaveable { mutableStateOf("") }
        var sure by rememberSaveable { mutableStateOf(false) }
        DField("Question", task, 1000) { task = it }
        DField("My answer", wrong) { wrong = it }
        DText("Predict the reason before checking")
        Choices(listOf("Knowledge", "Misread", "Input", "Time pressure"), kind) { kind = it }
        SelectChip("I felt sure", sure) { sure = !sure }
        if (kind.isNotEmpty()) {
            if (solution.isNotEmpty() && source == task) DText("Saved answer · $solution")
            DField("Rule I used", rule) { rule = it }
            DField("Instruction verb", verb, 50) { verb = it }
            DField("Correction or explanation that helped", fix) { fix = it }
        }
        BigButton(
            "Open for repair",
            enabled = task.isNotBlank() && wrong.isNotBlank() && kind.isNotEmpty(),
        ) {
            open = "reason." + Time.now()
            save(open, Record(day, task, wrong, rule, kind, verb, fix, confident = sure))
            source = ""
            solution = ""
            page = "Review"
        }
        return
    }
    if (page == "Mentor") {
        var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
        var presenting by rememberSaveable { mutableStateOf(false) }
        if (presenting) {
            Text("Questions for my mentor", style = MaterialTheme.typography.titleLarge)
            entries.filter { it.first in selected }.forEach { DText(it.second.mentor()) }
            TextButton(onClick = { presenting = false }) { Text("Finish showing") }
        } else {
            DText("Select which attempts and tentative fixes to show on this device.")
            entries.forEach { (k, r) ->
                SelectChip(r.task, k in selected) {
                    selected = if (k in selected) selected - k else selected + k
                }
            }
            BigButton("Preview selected", enabled = selected.isNotEmpty()) { presenting = true }
        }
        return
    }
    if (page == "Patterns") {
        DText("Reasons · " + rows.groupingBy { it.type }.eachCount().entries.joinToString())
        if (rows.size >= 3 && rows.take(3).all { it.confident }) {
            Text("Recalibrate", style = MaterialTheme.typography.titleMedium)
            val r = rows.first()
            DText(r.task)
            val proof =
                field("reset." + entries.first().first, "What evidence would change your answer?")
            if (proof.isNotBlank()) {
                DText("Compare against · " + r.fix)
                field("newCertainty." + entries.first().first, "How sure are you now and why?")
            }
        }
        rows
            .filter { it.verb.isNotBlank() }
            .groupBy { it.verb.trim().lowercase() }
            .forEach { (v, group) ->
                DText("$v · ${group.size}\n" + group.joinToString("\n") { it.task })
            }
        Reasoning.patterns(rows).forEach { (rule, group) ->
            AppCard {
                Text(rule, style = MaterialTheme.typography.titleMedium)
                group.take(2).forEach { DText("${it.task}\n${it.attempt} → ${it.fix}") }
                field("warning.$rule", "My warning sign for this pattern")
            }
        }
        return
    }
    if (active != null) {
        val (id, r) = active
        key(id) {
            DText("${r.day} · ${r.type} · ${r.verb}")
            Text(r.task, style = MaterialTheme.typography.titleMedium)
            DText("My answer · ${r.attempt}\nRule · ${r.rule}")
            DField("What helped", r.fix) { save(id, r.copy(fix = it)) }
            DField("Prerequisite I missed", r.prerequisite) { save(id, r.copy(prerequisite = it)) }
            DField("Question for my tutor", r.question) { save(id, r.copy(question = it)) }
            DField("Personal warning sign", r.alert) { save(id, r.copy(alert = it)) }
            DField("Why the tempting answer fails", r.why) { save(id, r.copy(why = it)) }
            if (r.resolved) {
                DField("Write a new case where this fix would fail", r.next) {
                    save(id, r.copy(next = it))
                }
                if (r.due(day) || r.outcome.isNotEmpty()) {
                    DText("Test the correction on a different example.")
                    DField("New example and my response", r.transfer) {
                        save(id, r.copy(transfer = it, outcome = ""))
                    }
                    if (r.transfer.isNotBlank() && r.transfer.trim() != r.task.trim())
                        Choices(listOf("Applied", "Need help"), r.outcome) {
                            save(id, r.copy(outcome = it))
                        }
                } else DText("Check transfer on ${r.day.plusDays(7)}")
            } else DText("This stays open until you record a fix and explain the trap.")
            TextButton(onClick = { open = "" }) { Text("Return to list") }
            var confirm by remember { mutableStateOf(false) }
            TextButton(
                onClick = {
                    if (confirm) {
                        p.edit().remove(id).apply()
                        rev++
                        open = ""
                    } else confirm = true
                }
            ) {
                Text(if (confirm) "Confirm deletion" else "Remove entry")
            }
        }
        return
    }
    var q by rememberSaveable { mutableStateOf("") }
    DField("Search attempts and corrections", q) { q = it }
    val due = entries.filter { it.second.due(day) }
    if (due.isNotEmpty()) {
        Text("One week later", style = MaterialTheme.typography.titleMedium)
        due.forEach { (k, r) ->
            DLink(r.task, r.next.ifBlank { "Try a different example" }) { open = k }
        }
    }
    entries
        .filter { it.second.matches(q) }
        .groupBy { it.second.resolved }
        .forEach { (closed, group) ->
            Text(
                if (closed) "Resolved" else "Still open",
                style = MaterialTheme.typography.titleMedium,
            )
            group.forEach { (k, r) ->
                DLink(r.task, "${r.attempt} → ${r.fix}\n${r.outcome.ifBlank{r.type}}") { open = k }
            }
        }
    val cards by
        produceState<List<Card>>(emptyList()) {
            value =
                withContext(Dispatchers.IO) {
                    App.db
                        .cards()
                        .forActions()
                        .filter { it.lapses > 0 }
                        .sortedByDescending { it.lapses }
                        .take(12)
                }
        }
    DText("Use Record to add a mistake, or choose a flashcard you previously missed.")
    cards
        .filter { it.front.contains(q, true) }
        .forEach { c ->
            DLink(c.front, "${c.lapses} misses · predict why") {
                source = c.front
                solution = Hard.answer(c)
                page = "Record"
            }
        }
}

@Composable
private fun Repair() {
    var mode by rememberSaveable { mutableStateOf("Steps") }
    Choices(listOf("Steps", "Units", "Dates", "Worked example", "Recognition"), mode) { mode = it }
    when (mode) {
        "Steps" -> {
            val reference = field("referenceSteps", "Expected steps · one per line", 1200)
            val trial = field("trialSteps", "My steps · one per line", 1200)
            if (reference.isNotBlank() && trial.isNotBlank())
                key(reference, trial) {
                    var answer by rememberSaveable { mutableStateOf(trial) }
                    val at = Reasoning.firstError(reference.lines(), answer.lines())
                    if (at == null) DText("All lines match.")
                    else {
                        DText(
                            "First difference · line ${at+1}\n" +
                                answer.lines().getOrNull(at).orEmpty()
                        )
                        var retry by rememberSaveable(at) { mutableStateOf("") }
                        DField("Retry from this line onwards", retry, 1200) { retry = it }
                        TextButton(
                            onClick = {
                                answer =
                                    (answer.lines().take(at) +
                                            if (retry.isEmpty()) emptyList() else retry.lines())
                                        .joinToString("\n")
                            }
                        ) {
                            Text("Check new ending")
                        }
                    }
                }
        }
        "Units" -> {
            DText(
                "Conversions only. End each line with a space and a unit of time, distance, area, mass or speed. For example, 10 m/s and 36 km/h."
            )
            val text = field("unitLines", "Conversion lines", 1000)
            if (text.isNotBlank()) {
                val n = Reasoning.unitMismatch(text)
                DText(
                    if (n == null) "Dimensions match. Values have not been checked."
                    else "Line ${n+1} changes dimension or uses an unknown unit."
                )
            }
        }
        "Dates" -> {
            val initial = field("mistakeDate", "Recalled year", 8).toIntOrNull()
            val correct = field("actualDate", "Correct year", 8).toIntOrNull()
            val events =
                field("datedLines", "Year | event", 1400).lines().mapNotNull { l ->
                    l.substringBefore('|').trim().toIntOrNull()?.let { it to l.substringAfter('|') }
                }
            if (initial != null && correct != null) {
                DText("Off by ${kotlin.math.abs(initial.toLong()-correct)} years")
                Reasoning.chronology(
                        initial,
                        correct,
                        events + listOf(initial to "Recalled", correct to "Actual"),
                    )
                    .forEach { DText("${it.first}   ${it.second}") }
            }
        }
        "Worked example" -> {
            var length by rememberSaveable { mutableIntStateOf(6) }
            var response by rememberSaveable(length) { mutableStateOf("") }
            Text("Sam’s rectangle")
            DText("Sides $length cm and 4 cm\nArea = $length + 4 = ${length+4} cm²")
            DField("Repair the area in cm²", response, 8) { response = it }
            if (response.toIntOrNull() == length * 4) {
                DText("Yes. There are 4 rows of $length squares.")
                TextButton(onClick = { length = if (length >= 12) 3 else length + 1 }) {
                    Text("Change only the length")
                }
            } else if (response.isNotEmpty()) DText("Check how many squares fit in each row.")
        }
        "Recognition" -> {
            val word = field("lostWord", "Word")
            val definition = field("lostMeaning", "Meaning")
            val other = field("otherMeaning", "Plausible alternative")
            if (
                setOf(word, definition, other).size == 3 &&
                    listOf(word, definition, other).none { it.isBlank() }
            ) {
                var quiz by rememberSaveable(word, definition, other) { mutableStateOf(false) }
                if (!quiz) TextButton(onClick = { quiz = true }) { Text("Start recognition") }
                else {
                    DText("$word · Choose its meaning.")
                    var choice by rememberSaveable { mutableStateOf("") }
                    Choices(listOf(definition, other).sorted(), choice) { choice = it }
                    if (choice.isNotEmpty())
                        DText(
                            if (choice == definition)
                                "You recognised the idea. Practise recalling its name."
                            else "Revisit the concept before practising the word."
                        )
                }
            }
        }
    }
}
