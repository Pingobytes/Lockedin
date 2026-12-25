package com.lockedin.morning.ui.main

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.RoundTable.Followup
import com.lockedin.morning.learn.RoundTable.Turn
import com.lockedin.morning.ui.theme.*
import org.json.JSONArray

private fun lines(text: String) =
    text.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct().take(24)

@Composable
internal fun SeminarDesk() {
    var page by remember { mutableStateOf("Round") }
    Choices(listOf("Round", "Facilitate", "Decisions"), page) { page = it }
    when (page) {
        "Round" -> Round()
        "Facilitate" -> Facilitate()
        "Decisions" -> DecisionLog()
    }
}

@Composable
private fun Facilitate() {
    val names = lines(field("meeting.names", "Participants · one alias per line", 600)).take(8)
    if (names.size < 2) {
        DText("Enter between two and eight distinct aliases.")
        return
    }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val turns =
        remember(names) { mutableStateListOf<Int>().apply { repeat(names.size) { add(0) } } }
    Text("Round ${round+1}", style = MaterialTheme.typography.titleMedium)
    DText("Tap a name for each contribution. The group view hides individual counts.")
    var group by rememberSaveable { mutableStateOf(false) }
    if (!group)
        names.forEachIndexed { i, n ->
            TextButton(onClick = { turns[i]++ }) {
                Text("$n · ${RoundTable.role(i,round,names.size)}")
            }
        }
    DText(RoundTable.participation(turns))
    TextButton(onClick = { group = !group }) {
        Text(if (group) "Show facilitator controls" else "Group view")
    }
    if (group) return
    TextButton(onClick = { round++ }) { Text("Rotate duties") }
    val tasks = lines(field("meeting.tasks", "Parts of the problem · one per group", 1200))
    RoundTable.groups(names, tasks).forEach { (task, people) ->
        DText("$task · ${people.joinToString()}")
        field("breakout.$task", "Group finding")
    }
    if (tasks.size > names.size) DText("Unstaffed · " + tasks.drop(names.size).joinToString())
    val requests = field("meeting.demos", "Demo requests · one per person per line", 1500)
    RoundTable.cluster(requests.lines()).forEach { (topic, n) -> DText("$n × $topic") }
}

@Composable
private fun Round() {
    var mode by remember { mutableStateOf("Vote") }
    var size by remember { mutableIntStateOf(3) }
    var prompt by remember { mutableStateOf("") }
    var options by remember { mutableStateOf("") }
    var stage by remember { mutableStateOf("Setup") }
    val turns = remember { mutableStateListOf<Turn>() }
    var answer by remember { mutableStateOf(Turn("")) }
    var seal by remember { mutableStateOf(false) }
    val items = lines(options)
    val usesList = mode in listOf("Vote", "Readings", "Agenda", "Solutions", "Subjects")
    if (stage == "Setup") {
        DText(
            "Pass one phone between 3–8 people. Answers stay in memory and disappear when you leave Round. Anyone nearby may see the screen. Use temporary names and avoid identifying details."
        )
        Choices(
            listOf(
                "Vote",
                "Questions",
                "Estimates",
                "Evidence",
                "Agenda",
                "Readings",
                "Glossary",
                "Solutions",
                "Subjects",
                "Pace",
            ),
            mode,
        ) {
            mode = it
            options = ""
        }
        Choices((3..8).map { it.toString() }, size.toString()) { size = it.toInt() }
        DField("Question for the group", prompt, 500) { prompt = it }
        if (usesList)
            DField(
                when (mode) {
                    "Vote" -> "Assumptions to investigate · one per line"
                    "Readings" -> "Readings · one per line"
                    "Agenda" -> "Agenda topics · one per line"
                    "Subjects" -> "Required subject areas · one per line"
                    else -> "Agree on criteria · one per line"
                },
                options,
                1000,
            ) {
                options = it
            }
        BigButton(
            "Collect independent responses",
            enabled =
                prompt.isNotBlank() &&
                    (!usesList || items.size >= 2) &&
                    (mode != "Subjects" || items.size <= size),
        ) {
            stage = "Pass"
        }
        return
    }
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        val flag = WindowManager.LayoutParams.FLAG_SECURE
        val secure = activity?.window?.attributes?.flags?.and(flag) == flag
        activity?.window?.addFlags(flag)
        onDispose { if (!secure) activity?.window?.clearFlags(flag) }
    }
    fun reset() {
        stage = "Setup"
        answer = Turn("")
        turns.clear()
        seal = false
    }
    if (stage == "Hidden") {
        DText("Screen hidden")
        TextButton(onClick = { stage = "Results" }) { Text("Resume results") }
        TextButton(onClick = { reset() }) { Text("End and erase answers") }
        return
    }
    if (stage == "Pass") {
        DText("${turns.size} of $size responses sealed. Pass the phone to the next participant.")
        BigButton("Begin turn ${turns.size+1}") { stage = "Answer" }
    } else if (stage == "Answer") {
        Text(prompt, style = MaterialTheme.typography.titleMedium)
        val named = mode in setOf("Evidence", "Readings", "Glossary", "Subjects", "Solutions")
        if (named) DField("Temporary name", answer.alias, 32) { answer = answer.copy(alias = it) }
        var ready =
            !named ||
                (answer.alias.isNotBlank() && turns.none { it.alias.equals(answer.alias, true) })
        when (mode) {
            "Vote" -> {
                Choices(items, answer.vote) { answer = answer.copy(vote = it) }
                ready = answer.vote.isNotBlank()
            }
            "Questions" -> {
                DField("What is unclear?", answer.text) { answer = answer.copy(text = it) }
                ready = RoundTable.normalise(answer.text).isNotEmpty()
            }
            "Estimates" -> {
                DField(
                    "Estimated hours · 1 to 999",
                    answer.hours.takeIf { it > 0 }?.toString().orEmpty(),
                    3,
                ) {
                    answer = answer.copy(hours = it.toIntOrNull() ?: 0)
                }
                ready = answer.hours in 1..999
            }
            "Evidence" -> {
                DField("One sentence only", answer.text) { answer = answer.copy(text = it) }
                DField("Source or observation", answer.source) { answer = answer.copy(source = it) }
                ready = ready && RoundTable.single(answer.text) && answer.source.isNotBlank()
            }
            "Agenda" -> {
                DText("Pick one topic that deserves another discussion or accept the agenda.")
                Choices(items, answer.topic) { answer = answer.copy(topic = it, uncertain = true) }
                SelectChip("Ready to proceed", answer.vote == "yes" && !answer.uncertain) {
                    answer = answer.copy(vote = "yes", topic = "", uncertain = false)
                }
                ready = answer.uncertain || answer.vote == "yes"
            }
            "Readings" -> {
                DText("Choose readings you can cover.")
                items.forEach { t ->
                    SelectChip(t, t in answer.claims) {
                        answer =
                            answer.copy(
                                claims =
                                    if (t in answer.claims) answer.claims - t else answer.claims + t
                            )
                    }
                }
            }
            "Glossary" -> {
                DField("Proposed definition", answer.text) { answer = answer.copy(text = it) }
                DField("Example", answer.example) { answer = answer.copy(example = it) }
                ready = ready && answer.text.isNotBlank() && answer.example.isNotBlank()
            }
            "Subjects" -> {
                DText("Your assigned subject · ${items[turns.size%items.size]}")
                DField("How does it help solve this?", answer.text) {
                    answer = answer.copy(text = it)
                }
                ready = ready && answer.text.isNotBlank()
            }
            "Solutions" -> {
                DText("Agreed criteria · " + items.joinToString())
                DField("Independent solution", answer.proposal) {
                    answer = answer.copy(proposal = it)
                }
                ready = ready && answer.proposal.isNotBlank()
            }
            "Pace" -> {
                Choices(listOf("Slow down", "About right", "Speed up"), answer.vote) {
                    answer = answer.copy(vote = it)
                }
                ready = answer.vote.isNotBlank()
            }
        }
        if (mode !in listOf("Agenda", "Pace"))
            SelectChip("Request another discussion privately", answer.uncertain) {
                answer = answer.copy(uncertain = !answer.uncertain)
            }
        BigButton("Seal response", enabled = ready) {
            turns +=
                if (mode == "Subjects") answer.copy(subject = items[turns.size % items.size])
                else answer
            answer = Turn("")
            stage = if (turns.size == size) "Ready" else "Pass"
        }
    } else if (stage == "Ready") {
        DText("All $size responses received. Return the phone to the facilitator.")
        BigButton("Reveal group result") { stage = "Results" }
    } else if (stage == "Results") {
        TextButton(onClick = { stage = "Hidden" }) { Text("Hide results immediately") }
        Text(prompt, style = MaterialTheme.typography.titleMedium)
        if (turns.any { it.uncertain }) DText("Someone requested another discussion.")
        when (mode) {
            "Vote",
            "Pace" ->
                RoundTable.tally(turns, size)
                    .toList()
                    .sortedByDescending { it.second }
                    .forEach { (v, n) ->
                        DText("$n · $v")
                        Bar(n.toFloat() / size)
                    }
            "Questions" ->
                RoundTable.cluster(turns.map { it.text }).forEach { (q, n) -> DText("$n × $q") }
            "Estimates" ->
                RoundTable.range(turns)?.let { DText("Range · ${it.first}–${it.last} hours") }
            "Agenda" -> {
                val disputed = RoundTable.unresolved(items, turns)
                DText("Revisit · " + disputed.joinToString().ifBlank { "None" })
                disputed.forEach { topic ->
                    DText("$topic · ${turns.count{it.topic==topic}} requests")
                }
            }
            "Readings" -> {
                val unclaimed = RoundTable.unclaimed(items, turns)
                DText("Still free · " + unclaimed.joinToString().ifBlank { "None" })
                items
                    .filter { it !in unclaimed }
                    .forEach { t ->
                        DText("$t · " + turns.filter { t in it.claims }.joinToString { it.alias })
                    }
            }
            "Glossary" ->
                turns.forEach { t ->
                    DText("${t.alias} · ${t.text}\nExample · ${t.example}")
                    var review by remember { mutableStateOf("") }
                    Choices(listOf("Accept", "Revise", "Merge"), review) { review = it }
                }
            "Evidence" ->
                turns.forEachIndexed { i, t ->
                    DText("${i+1}. ${t.text}\n${t.alias} · ${t.source}")
                }
            "Subjects" -> turns.forEach { t -> DText("${t.subject} · ${t.alias}\n${t.text}") }
            "Solutions" -> {
                val points = remember { mutableStateMapOf<Pair<Int, String>, Boolean>() }
                turns.forEachIndexed { i, t ->
                    Text("${t.alias} · ${t.proposal}")
                    items.forEach { criterion ->
                        val key = i to criterion
                        SelectChip(criterion, points[key] == true) {
                            points[key] = points[key] != true
                        }
                    }
                    DText("${items.count{points[i to it]==true}}/${items.size} criteria met")
                }
            }
        }
    }
    TextButton(onClick = { if (seal) reset() else seal = true }) {
        Text(if (seal) "Confirm erase" else "End and erase responses")
    }
}

@Composable
private fun DecisionLog() {
    val p = Workflows.local
    var version by remember { mutableIntStateOf(0) }
    val log =
        remember(version) {
            p.all
                .filterKeys { it.startsWith("minutes.") }
                .toSortedMap()
                .mapNotNull { (id, json) ->
                    runCatching {
                            val a = JSONArray(json.toString())
                            id to Followup(a.getString(0), a.getString(1), a.getString(2))
                        }
                        .getOrNull()
                }
        }
    var question by rememberSaveable { mutableStateOf("") }
    var decision by rememberSaveable { mutableStateOf("") }
    var owner by rememberSaveable { mutableStateOf("") }
    var id by rememberSaveable { mutableStateOf("") }
    DText(
        "Only entries written here persist. Leave the decision blank to carry the question forward."
    )
    DField("Question", question) { question = it }
    DField("What the group decided", decision) { decision = it }
    DField("Volunteer", owner, 50) { owner = it }
    BigButton(if (id.isBlank()) "Record" else "Update decision", enabled = question.isNotBlank()) {
        p.edit()
            .putString(
                id.ifBlank { "minutes." + Time.now() },
                JSONArray(listOf(question, decision, owner)).toString(),
            )
            .apply()
        id = ""
        question = ""
        decision = ""
        owner = ""
        version++
    }
    val rows = log.map { it.second }
    Text("For anyone who missed it", style = MaterialTheme.typography.titleMedium)
    RoundTable.notes(rows).forEach { DText(it) }
    Text("Next meeting", style = MaterialTheme.typography.titleMedium)
    RoundTable.handover(rows).forEach { DText(it) }
    log.forEach { (k, v) ->
        DLink(v.question, "Edit entry") {
            question = v.question
            decision = v.decision
            owner = v.owner
            id = k
        }
    }
    if (id.isNotBlank())
        TextButton(
            onClick = {
                p.edit().remove(id).apply()
                version++
                id = ""
                question = ""
                decision = ""
                owner = ""
            }
        ) {
            Text("Delete selected entry")
        }
}
