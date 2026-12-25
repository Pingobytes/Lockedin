package com.lockedin.morning.ui.main

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.Practice
import com.lockedin.morning.guard.GateStudy
import com.lockedin.morning.guard.GateStudy.Outcome
import com.lockedin.morning.guard.GateTrials
import com.lockedin.morning.guard.GuardService
import com.lockedin.morning.ui.theme.*
import java.time.LocalDate
import java.util.Locale

private fun date(day: Long) = LocalDate.ofEpochDay(day)

private fun label(outcome: Outcome) =
    if (outcome == Outcome.LEAVE) "Leave rate" else "Minutes requested"

@Composable
internal fun GateExperiment() {
    if (Practice.on) {
        DText("Experiments are available outside practice mode.")
        return
    }
    var study by remember { mutableStateOf(GateTrials.current()) }
    var today by remember { mutableLongStateOf(GateTrials.today) }
    var connected by remember { mutableStateOf(GuardService.isRunning()) }
    fun refresh() {
        today = GateTrials.today
        connected = GuardService.isRunning()
        study = GateTrials.check()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }
    val test = study
    if (test == null) {
        var choice by rememberSaveable { mutableStateOf("") }
        val enabled = watch { App.settings.enabled && App.settings.gateEnabled }
        Text("Does a stopping cue help?", style = MaterialTheme.typography.titleLarge)
        DText(
            "For 14 days, alternate your usual gate with one extra question during the breathing pause."
        )
        AppCard { Text(GateStudy.CUE, style = MaterialTheme.typography.titleMedium) }
        DText("Choose one outcome before you start. Each weekday will see both versions.")
        Choices(Outcome.entries.map(::label), choice) { choice = it }
        val outcome = Outcome.entries.find { label(it) == choice }
        if (outcome != null)
            DText(
                if (outcome == Outcome.LEAVE) "How often you leave without a pass."
                else "Average time requested per decision. Leaving counts as zero minutes."
            )
        DText(
            "Stores daily decision totals, permission status and optional notes locally. The experiment works with pass history off. It never changes the pause length or emergency exit."
        )
        if (!connected || !enabled) DText("Live gates and accessibility must be on to start.")
        BigButton(
            "Start tomorrow · ${date(today+1)}",
            enabled = outcome != null && connected && enabled,
        ) {
            if (outcome != null) GateTrials.begin(outcome)
            refresh()
        }
        return
    }
    fun update(change: (GateStudy) -> GateStudy?) {
        GateTrials.change(test.id, change)
        refresh()
    }
    val result = remember(test, today) { test.compare(today) }
    val finished = today >= test.after
    val status =
        when {
            today < test.first -> "Starts ${date(test.first)}"
            finished -> "Complete · ${date(test.first)} to ${date(test.after-1)}"
            else ->
                "Day ${today-test.first+1} of 14 · " +
                    if (test.extra(today)) "Stopping cue" else "Usual gate"
        }
    Text(label(test.outcome), style = MaterialTheme.typography.titleLarge)
    DText(status)
    DText("Stopping cue · ${GateStudy.CUE}")
    var tab by rememberSaveable(test.id) { mutableStateOf("Results") }
    Choices(listOf("Results", "Days", "Prompt order"), tab) { tab = it }
    if (tab == "Days") {
        TrialDays(test, today) { whenDay, note, skip -> update { it.note(whenDay, note, skip) } }
    } else if (tab == "Prompt order") {
        DText(
            "Decisions in order each day. Includes completed choices on eligible days, even before a weekday match is available."
        )
        val titles = listOf("First three", "Fourth to sixth", "Seventh onward")
        test.groups().forEachIndexed { i, row ->
            Text(titles[i], style = MaterialTheme.typography.titleMedium)
            DText(
                if (row.total == 0) "No decisions recorded"
                else
                    "Left ${row.left} times · requested a pass ${row.total-row.left} times · ${row.left*100/row.total}% left"
            )
        }
    } else {
        if (test.days.values.any { it.changed })
            DText(
                "Usage access changed or accessibility disconnected. Affected days are excluded. Check Days for details."
            )
        DText(
            "${result.pairs} of 7 weekday pairs available. Each weekday counts equally. Missing, excluded and unfinished days are left out."
        )
        if (result.usual == null || result.extra == null) {
            DText(
                "Too little evidence to compare. At least three complete weekday pairs are needed."
            )
        } else {
            fun score(value: Double) =
                String.format(Locale.getDefault(), "%.1f", value) +
                    if (test.outcome == Outcome.LEAVE) "%" else " min"
            AppCard {
                Text(
                    "Usual gate · ${score(result.usual)}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Stopping cue · ${score(result.extra)}",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            DText(
                if (test.outcome == Outcome.LEAVE) "Share of decisions to leave without a pass."
                else
                    "Average requested minutes per decision, including zero for leaving. Actual usage can be shorter."
            )
        }
        if (finished) {
            val follow = test.followUp
            when {
                test.retained -> DText("The extra question is on. You can undo this anytime.")
                follow != null && today < follow ->
                    DText(
                        "Trying the extra question until ${date(follow)}. It switches off on the review date."
                    )
                follow != null -> {
                    DText("Review due. The extra question is off. Did it help you stop?")
                    BigButton("Keep the stopping cue") { update { it.keep(today) } }
                }
                result.pairs >= 3 ->
                    BigButton("Try the cue for 7 days · review ${date(today+7)}") {
                        update { it.tryCue(today) }
                    }
            }
            if (follow != null || test.retained)
                TextButton(onClick = { update { it.undo() } }) { Text("Return to the usual gate") }
        }
    }
    TextButton(onClick = { refresh() }) { Text("Refresh") }
    var confirm by remember(test.id) { mutableStateOf(false) }
    if (confirm)
        DText(
            "Deletes all experiment counts and notes and restores the usual gate. Your pass history stays unchanged."
        )
    TextButton(onClick = { if (confirm) update { null } else confirm = true }) {
        Text(if (confirm) "Confirm deletion" else "Stop and delete experiment")
    }
    if (confirm) TextButton(onClick = { confirm = false }) { Text("Cancel") }
}

@Composable
private fun TrialDays(test: GateStudy, today: Long, save: (Long, String, Boolean) -> Unit) {
    var chosen by
        rememberSaveable(test.id) { mutableLongStateOf(today.coerceIn(test.first, test.after - 1)) }
    val row = test.day(chosen)
    var note by rememberSaveable(chosen) { mutableStateOf(row.note) }
    var omit by rememberSaveable(chosen) { mutableStateOf(row.exclude) }
    val dirty = note.trim() != row.note || omit != row.exclude
    Text(
        "${date(chosen)} · " + if (test.extra(chosen)) "Stopping cue" else "Usual gate",
        style = MaterialTheme.typography.titleMedium,
    )
    DText(
        when {
            chosen > today -> "Planned day"
            row.all.total == 0 -> "No decisions recorded. Usage is unknown."
            else ->
                "Left ${row.all.left} of ${row.all.total} times · ${row.all.seconds/60} min ${row.all.seconds%60}s requested"
        }
    )
    if (row.changed) DText("Excluded because access changed or the service disconnected.")
    DField("What was different about this day?", note, 240) { note = it }
    Choices(listOf("Include", "Exclude event"), if (omit) "Exclude event" else "Include") {
        omit = it == "Exclude event"
    }
    DText("Exclude a planned event from this comparison. The entry stays here for review.")
    if (dirty) {
        BigButton("Save day") { save(chosen, note, omit) }
        TextButton(
            onClick = {
                note = row.note
                omit = row.exclude
            }
        ) {
            Text("Discard edits")
        }
    }
    TextButton(enabled = !dirty && chosen > test.first, onClick = { chosen-- }) {
        Text("Previous day")
    }
    TextButton(enabled = !dirty && chosen < test.after - 1, onClick = { chosen++ }) {
        Text("Next day")
    }
}
