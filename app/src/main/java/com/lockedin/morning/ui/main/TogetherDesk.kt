package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.PracticeDesk.Turn
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
private fun entry(label: String, value: String, set: (String) -> Unit) =
    DField(label, value, 2000, set)

@Composable
internal fun PairDesk() {
    val p = Workflows.local
    var first by remember { mutableStateOf(Turn()) }
    var second by remember { mutableStateOf(Turn()) }
    var page by remember { mutableIntStateOf(0) }
    var topics by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    val name = if (page <= 1) "A" else "B"
    val data = if (page == 1) first else second
    fun save(turn: Turn) {
        if (page == 1) first = turn else second = turn
    }
    when (page) {
        0 -> {
            DText(
                "Two learners, one phone. Take turns filling in your own page. Only the final recap can be saved. Leaving this screen clears the live round."
            )
            val old = p.getString("pair.recap", "").orEmpty()
            if (old.isNotBlank()) {
                Text("Last approved recap")
                DText(old)
                var gone by remember { mutableStateOf(false) }
                if (!gone)
                    TextButton(
                        onClick = {
                            p.edit().remove("pair.recap").apply()
                            gone = true
                        }
                    ) {
                        Text("Forget recap")
                    }
            }
            entry("Question to solve", question) { question = it }
            entry("Shared passage or problem", source) { source = it }
            entry("Expected concepts · one per line", topics) { topics = it }
            BigButton("Start with A", enabled = question.isNotBlank()) { page = 1 }
        }
        1,
        3 -> {
            Text("Learner $name", style = MaterialTheme.typography.headlineSmall)
            DText(question + "\n" + source)
            DText("Use one item per line for matching. Only offer times you are happy to share.")
            entry("I can teach", data.teach) { save(data.copy(teach = it)) }
            entry("I want help with", data.need) { save(data.copy(need = it)) }
            entry("Available slots · e.g. Tue 4pm", data.free) { save(data.copy(free = it)) }
            entry("Confusing concepts", data.concerns) { save(data.copy(concerns = it)) }
            entry("What counts as success?", data.criteria) { save(data.copy(criteria = it)) }
            entry("Predict your partner’s explanation", data.prediction) {
                save(data.copy(prediction = it))
            }
            entry("Independent notes on the passage", data.notes) { save(data.copy(notes = it)) }
            entry("Proposed solution · leave out names", data.approach) {
                save(data.copy(approach = it))
            }
            BigButton(
                if (page == 1) "Hide page and pass to B" else "Compare together",
                enabled = data.approach.isNotBlank(),
            ) {
                page++
            }
        }
        2 -> {
            Text("Ready for B", style = MaterialTheme.typography.headlineSmall)
            DText("A’s answers are hidden. Take the phone and work independently.")
            BigButton("I’m B") { page = 3 }
        }
        else -> {
            val pair = remember(first, second) { PracticeDesk.pair(first, second, topics) }
            val reverse = remember { kotlin.random.Random.nextBoolean() }
            var revealed by remember { mutableStateOf(false) }
            Text(question, style = MaterialTheme.typography.titleLarge)
            listOf(first, second)
                .let { if (reverse) it.reversed() else it }
                .forEachIndexed { i, t ->
                    AppCard(Modifier.fillMaxWidth()) {
                        Text(
                            if (!revealed) "Solution ${i+1}"
                            else if ((i == 1) == reverse) "A" else "B"
                        )
                        DText(t.approach)
                    }
                }
            if (!revealed) BigButton("Both ready to reveal authors") { revealed = true }
            if (!revealed) return
            fun List<String>.result() = joinToString().ifEmpty { "No exact match" }
            DText(
                "A can teach B · ${pair.fromA.result()}\nB can teach A · ${pair.fromB.result()}\nCommon times · ${pair.slots.result()}"
            )
            DText(
                "Both found difficult · ${pair.doubts.result()}\nMissing from both sets of notes · ${pair.gaps.joinToString().ifBlank{"None identified"}}"
            )
            Text("Predictions")
            DText("A · ${first.prediction}\nB · ${second.prediction}")
            Text("Annotations")
            DText("A · ${first.notes}\nB · ${second.notes}")
            DText(
                "A wants ${first.criteria}\nB wants ${second.criteria}\nShared · ${pair.agreed.result()}"
            )
            var criteria by remember { mutableStateOf(pair.agreed.joinToString("\n")) }
            entry("Agreed outcome", criteria) { criteria = it }
            var a by remember { mutableIntStateOf(0) }
            var b by remember { mutableIntStateOf(0) }
            var pause by remember { mutableStateOf(false) }
            TextButton(onClick = { pause = !pause }) {
                Text(if (pause) "Ready to continue" else "I need more thinking time")
            }
            if (pause) {
                Text("Thinking time · please wait")
                return
            }
            Row {
                TextButton(onClick = { a++ }) { Text("A taught · $a") }
                TextButton(onClick = { b++ }) { Text("B taught · $b") }
            }
            DText(
                when {
                    a == b -> "Equal teaching turns"
                    a > b -> "B can lead next"
                    else -> "A can lead next"
                }
            )
            var restatement by remember { mutableStateOf("") }
            entry("Repeat your partner’s idea in your own words", restatement) { restatement = it }
            if (restatement.isNotBlank()) {
                var comment by remember { mutableStateOf("") }
                entry("Feedback", comment) { comment = it }
            }
            var recap by remember { mutableStateOf("") }
            entry("What should we keep?", recap) { recap = it }
            val summary = "$question\n$criteria\n$recap"
            var okA by remember(summary) { mutableStateOf(false) }
            var okB by remember(summary) { mutableStateOf(false) }
            DText("Only this text will be saved\n$summary")
            Row {
                TextButton(onClick = { okA = !okA }) {
                    Text(if (okA) "✓ A agrees" else "Approve A")
                }
                TextButton(onClick = { okB = !okB }) {
                    Text(if (okB) "✓ B agrees" else "Approve B")
                }
            }
            BigButton("Save agreed recap", enabled = okA && okB && recap.isNotBlank()) {
                p.edit().putString("pair.recap", summary).apply()
                first = Turn()
                second = Turn()
                topics = ""
                question = ""
                source = ""
                page = 0
            }
        }
    }
}

@Composable
internal fun HabitDesk() {
    val prefs = Workflows.local
    var today by remember { mutableStateOf(Time.todayDate()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15000)
            today = Time.todayDate()
        }
    }
    var view by rememberSaveable {
        mutableStateOf(if (prefs.getString("habit.name", "").isNullOrBlank()) "Plan" else "Today")
    }
    Choices(listOf("Today", "Plan", "Record"), view) {
        view =
            if (it == "Today" && prefs.getString("habit.name", "").isNullOrBlank()) "Plan" else it
    }
    val name = prefs.getString("habit.name", "").orEmpty()
    val trial = prefs.getLong("habit.trial", 0)
    val active = today.toEpochDay() in trial until trial + 7
    val cue = prefs.getString(if (active) "habit.alt" else "habit.cue", "").orEmpty()
    val rest = prefs.getLong("habit.return", 0)
    val limit = prefs.getInt("effort", 10)
    if (view == "Plan") {
        val entered = field("habit.name", "Habit")
        field("habit.cue", "After which everyday event?")
        field("habit.small", "Small version for a difficult day")
        field("habit.backup", "Backup location")
        field("habit.requires", "Prerequisite")
        val top =
            Dial("effort", "Maximum daily effort in minutes", limit, 1, 120) {
                val change = prefs.edit().putInt("effort", it)
                if (prefs.getInt("habit.goal", 0) > it) change.putInt("habit.goal", it)
                change.apply()
            }
        val other = field("habit.alt", "Alternative cue to try")
        if (
            other.isNotBlank() &&
                entered.isNotBlank() &&
                prefs.getLong("habit.maintenance", 0) == 0L
        )
            TextButton(
                onClick = {
                    prefs.edit().putLong("habit.trial", today.toEpochDay()).apply()
                    view = "Today"
                }
            ) {
                Text("Try only the new cue for 7 days")
            }
        if (entered.isNotBlank() && prefs.getLong("habit.maintenance", 0) == 0L) {
            val days = Dial("season", "Seasonal pause · days", 30, 1, 365) {}
            TextButton(
                onClick = {
                    prefs
                        .edit()
                        .putLong("habit.return", today.plusDays(days.toLong()).toEpochDay())
                        .apply()
                    stopHabit("habit.$today", top)
                    view = "Today"
                }
            ) {
                Text("Pause until ${today.plusDays(days.toLong())}")
            }
        }
        val tiny = field("habit.first", "Very first physical step")
        if (tiny.isNotBlank()) checklist("habit.try.$tiny", "Rehearse now · $tiny")
        if (entered.isNotBlank()) HabitOptions(today, top) { view = "Today" }
        BigButton("Go to today", enabled = entered.isNotBlank()) { view = "Today" }
        return
    }
    val id = "habit.$today"
    if (view == "Today") {
        val maintenance = prefs.getLong("habit.maintenance", 0L)
        if (maintenance > 0L) {
            Text(name, style = MaterialTheme.typography.headlineMedium)
            Maintenance(today, maintenance) { view = "Record" }
            return
        }
        if (rest > today.toEpochDay()) {
            DText("Paused until ${LocalDate.ofEpochDay(rest)}. Your previous attempts are saved.")
            TextButton(
                onClick = {
                    prefs.edit().remove("habit.return").apply()
                    view = "Record"
                }
            ) {
                Text("Resume early")
            }
            return
        }
        Text(name, style = MaterialTheme.typography.headlineMedium)
        if (cue.isNotBlank())
            DText(
                "After $cue" +
                    if (active) " · cue experiment day ${today.toEpochDay()-trial+1}" else ""
            )
        val required = prefs.getString("habit.requires", "").orEmpty()
        if (required.isNotBlank() && !checklist("$id.ready", "Available · $required")) {
            LaunchedEffect(id) { stopHabit(id, limit) }
            DText("Paused until $required is available.")
            return
        }
        DText(
            "Small option · " +
                prefs.getString("habit.small", "") +
                "\nBackup · " +
                prefs.getString("habit.backup", "")
        )
        key(id) {
            HabitRoutine(id)
            HabitEffort(id, limit)
        }
    } else {
        val records =
            (0L..29L).mapNotNull { ago ->
                val day = today.minusDays(ago)
                val k = "habit.$day"
                val status = prefs.getString(k, null) ?: return@mapNotNull null
                PracticeDesk.Opportunity(
                    day,
                    status,
                    prefs.getBoolean("$k.prompted", false),
                    prefs.getInt("$k.effort", 0),
                )
            }
        DText(PracticeDesk.summary(records))
        HabitInsights(today)
        val retired = prefs.getString("habit.retiredNote", "").orEmpty()
        if (retired.isNotBlank()) DText("Private retirement note · $retired")
        fun rate(days: List<PracticeDesk.Opportunity>) =
            PracticeDesk.independence(days)?.let { "$it%" } ?: "No completions"
        DText(
            "Independent starts · last 7 days ${rate(records.filter{it.day>today.minusDays(7)})} · previous 7 days ${rate(records.filter{it.day in today.minusDays(13)..today.minusDays(7)})}"
        )
        records.forEach { r ->
            val note =
                when (r.status) {
                    "Skipped" -> prefs.getString("habit.${r.day}.reflection", "")
                    "Small",
                    "Usual" -> prefs.getString("habit.${r.day}.easy", "")
                    else -> null
                }.orEmpty()
            val seconds = prefs.getInt("habit.${r.day}.seconds", r.minutes * 60)
            val effort = if (seconds > 0) " · " + Time.clock(seconds) else ""
            DText("${r.day} · ${r.status}$effort" + if (note.isBlank()) "" else " · $note")
        }
    }
}
