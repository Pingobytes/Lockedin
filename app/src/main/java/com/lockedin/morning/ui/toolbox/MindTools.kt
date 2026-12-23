package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Habits
import com.lockedin.morning.learn.Mind
import com.lockedin.morning.learn.SelfCare
import com.lockedin.morning.learn.Strengths
import com.lockedin.morning.learn.ThoughtRecord
import com.lockedin.morning.learn.Values
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.LocalDate
import java.util.Random

@Composable
internal fun MindNote(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

/** The line for tools about thoughts and feelings. */
@Composable
internal fun MindCrisis() = MindNote(Mind.CRISIS)

// ---------- Habit tracker

@Composable
internal fun ColumnScope.HabitTool() {
    val today = LocalDate.now()
    val habits = Habits.parse(watch { App.settings.toolHabits })
    var removing by rememberSaveable { mutableIntStateOf(-1) }
    fun save(list: List<Habits.Habit>) { App.settings.toolHabits = Habits.format(list, today) }
    AddField("New habit", habits.size < Habits.MAX) { save(Habits.add(habits, it)) }
    if (habits.isEmpty()) Nothing("Add a habit, for example: drink water, walk, read. Add up to ${Habits.MAX}.")
    habits.forEachIndexed { i, h ->
        val done = today in h.days
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(h.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                IconButton({ removing = i }) { Icon(Icons.Rounded.Close, "Remove habit ${h.name}") }
            }
            Text("Streak ${Habits.current(h.days, today)} · Best ${Habits.best(h.days)}", style = MaterialTheme.typography.bodyMedium, color = tone.Gold)
            val dots = Habits.lastDays(h.days, today)
            Row(Modifier.fillMaxWidth().heightIn(min = 30.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                dots.forEachIndexed { k, on ->
                    val d = today.minusDays((dots.size - 1 - k).toLong())
                    Box(Modifier.size(16.dp).clip(CircleShape).background(if (on) tone.Mint else extra.stroke.copy(alpha = 0.5f))
                        .semantics { contentDescription = "$d: ${if (on) "done" else "not done"}" })
                }
            }
            BigButton(if (done) "Done today. Tap to undo" else "Tick today", Modifier.padding(top = 10.dp), color = if (done) tone.Mint else MaterialTheme.colorScheme.primary) {
                save(Habits.toggle(habits, i, today))
            }
        }
    }
    // The dialog keeps its own habit. If it read the number again while it closes, the number would be -1 and the app would stop.
    val gone = removing
    habits.getOrNull(gone)?.let { h ->
        AlertDialog(
            onDismissRequest = { removing = -1 },
            title = { Text("Remove ${h.name}?") },
            text = { Text("Its streak and history go away.") },
            confirmButton = { TextButton({ save(Habits.remove(habits, gone)); removing = -1 }) { Text("Remove") } },
            dismissButton = { TextButton({ removing = -1 }) { Text("Keep") } },
        )
    }
    MindNote("The dots show the last 14 days. A streak does not break until a whole day passes with no tick. The app keeps ${Habits.DAYS} days on this phone.")
}

// ---------- Thought record

@Composable
internal fun ColumnScope.ThoughtTool() {
    val ctx = LocalContext.current
    val steps = ThoughtRecord.STEPS
    var at by rememberSaveable { mutableIntStateOf(0) }
    var answers by rememberSaveable { mutableStateOf(List(steps.size) { "" }) }
    var ratings by rememberSaveable { mutableStateOf(List(steps.size) { 5 }) }
    var copied by rememberSaveable { mutableStateOf(false) }
    if (at >= steps.size) {
        val text = ThoughtRecord.summary(answers, steps.mapIndexed { i, s -> if (s.rated) ratings[i] else -1 })
        SectionTitle("Your summary")
        AppCard(Modifier.fillMaxWidth()) { Text(text, style = MaterialTheme.typography.bodyLarge) }
        BigButton(if (copied) "Copied" else "Copy") { copyText(ctx, "Thought record", text, sensitive = true); copied = true }
        GhostButton("Back") { at = steps.size - 1 }
        GhostButton("Start again") { answers = List(steps.size) { "" }; ratings = List(steps.size) { 5 }; copied = false; at = 0 }
        MindNote("The app does not save this. When you leave, it is gone. Copy it if you want to keep it.")
        MindCrisis()
        return
    }
    val s = steps[at]
    Text("Step ${at + 1} of ${steps.size}", style = MaterialTheme.typography.labelLarge, color = extra.muted)
    Text(s.title, style = MaterialTheme.typography.headlineSmall, color = tone.Iris)
    Text(s.prompt, style = MaterialTheme.typography.bodyLarge)
    OutlinedTextField(answers[at], { v -> answers = answers.mapIndexed { i, a -> if (i == at) v.take(600) else a } }, Modifier.fillMaxWidth(),
        minLines = 3, label = { Text(if (s.rated) "The feeling" else s.title) })
    if (s.rated) {
        Text("How strong: ${ratings[at]} out of 10", style = MaterialTheme.typography.titleMedium)
        Slider(ratings[at].toFloat(), { v -> ratings = ratings.mapIndexed { i, r -> if (i == at) v.toInt() else r } }, valueRange = 0f..10f, steps = 9)
    }
    BigButton(if (at == steps.size - 1) "See the summary" else "Next") { at++ }
    if (at > 0) GhostButton("Back") { at-- }
    MindNote("The app does not save what you write here.")
    MindCrisis()
}

// ---------- Values picker

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.ValuesTool() {
    val saved = Values.parse(watch { App.settings.toolValues })
    // 0 = pick up to 10, 1 = narrow to 5, 2 = the final list
    var stage by rememberSaveable { mutableIntStateOf(if (saved.isNotEmpty()) 2 else 0) }
    var picked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    fun finish(list: List<String>) { App.settings.toolValues = Values.format(list); stage = 2 }
    when (stage) {
        0 -> {
            Text("Tap the values that matter to you. Pick up to ${Values.PICK_MAX}, and at least ${Values.TOP}.", style = MaterialTheme.typography.bodyLarge)
            Text("Picked ${picked.size} of ${Values.PICK_MAX}", style = MaterialTheme.typography.titleMedium, color = tone.Iris)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Values.NAMES.forEach { n -> SelectChip(n, n in picked) { picked = Values.toggle(picked, n) } }
            }
            BigButton(if (picked.size > Values.TOP) "Narrow down to ${Values.TOP}" else "Show my values", enabled = Values.canNarrow(picked)) {
                if (picked.size > Values.TOP) stage = 1 else finish(picked)
            }
            if (saved.isNotEmpty()) GhostButton("Cancel") { stage = 2 }
        }
        1 -> {
            Text("Tap a value to remove it. Keep your top ${Values.TOP}. Remove ${picked.size - Values.TOP} more.", style = MaterialTheme.typography.bodyLarge)
            WordChips(picked) { i ->
                picked = picked.filterIndexed { k, _ -> k != i }
                if (picked.size <= Values.TOP) finish(picked)
            }
            GhostButton("Back") { stage = 0 }
        }
        else -> {
            SectionTitle("Your top ${Values.TOP}")
            if (saved.isEmpty()) Nothing("You have no values saved yet.")
            saved.forEachIndexed { i, v ->
                AppCard(Modifier.fillMaxWidth()) {
                    Text("${i + 1}. $v", style = MaterialTheme.typography.titleLarge, color = tone.Iris)
                    Text(Values.prompt(v), style = MaterialTheme.typography.bodyLarge)
                }
            }
            BigButton("Pick again") { picked = saved; stage = 0 }
        }
    }
    MindNote("There are no right values. Your values stay on this phone.")
}

// ---------- Strengths spotter

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.StrengthsTool() {
    val picked = Strengths.parse(watch { App.settings.toolStrengths })
    fun toggle(n: String) { App.settings.toolStrengths = Strengths.format(Strengths.toggle(picked, n)) }
    Text("Tap each strength that sounds like you. Pick up to ${Strengths.MAX}.", style = MaterialTheme.typography.bodyLarge)
    SectionTitle("Your top picks (${picked.size} of ${Strengths.MAX})")
    if (picked.isEmpty()) Nothing("Nothing yet. Tap a strength below.")
    else FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        picked.forEach { n -> SelectChip(n, true) { toggle(n) } }
    }
    SectionTitle("All ${Strengths.ALL.size} strengths")
    Strengths.ALL.forEach { (name, text) ->
        val on = name in picked
        AppCard(Modifier.fillMaxWidth().semantics { contentDescription = "$name${if (on) ", picked" else ""}" },
            color = if (on) tone.Iris.copy(alpha = 0.18f) else extra.card, onClick = { toggle(name) }) {
            Text(if (on) "✓ $name" else name, style = MaterialTheme.typography.titleMedium, color = if (on) tone.Iris else MaterialTheme.colorScheme.onSurface)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = extra.muted)
        }
    }
    MindNote("This is a guide to think about, not a test. Your picks stay on this phone.")
}

// ---------- Self-care menu

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.SelfCareTool() {
    val today = LocalDate.now()
    val done = SelfCare.parse(watch { App.settings.toolSelfCare }, today)
    var group by rememberSaveable { mutableIntStateOf(0) }
    var idea by rememberSaveable { mutableIntStateOf(-1) }
    fun flip(id: Int) { App.settings.toolSelfCare = SelfCare.format(if (id in done) done - id else done + id, today) }
    Text("Done today: ${done.size} of ${SelfCare.COUNT}", style = MaterialTheme.typography.titleLarge, color = tone.Mint)
    BigButton("Pick one for me") { idea = SelfCare.pick(done, Random()) ?: -1 }
    if (idea in 0 until SelfCare.COUNT) AppCard(Modifier.fillMaxWidth(), color = tone.Gold.copy(alpha = 0.18f)) {
        Text("Try this: ${SelfCare.text(idea)}", style = MaterialTheme.typography.titleMedium)
        if (idea !in done) GhostButton("I did it", Modifier.padding(top = 8.dp)) { flip(idea); idea = -1 }
    }
    else if (done.size == SelfCare.COUNT) Nothing("You ticked every idea. Well done. Rest now.")
    Chips(SelfCare.GROUPS.map { g -> "${g.first} ${done.count { it / SelfCare.PER == SelfCare.GROUPS.indexOf(g) }}/${SelfCare.PER}" }, group) { group = it }
    SelfCare.GROUPS[group].second.forEachIndexed { i, text ->
        val id = SelfCare.id(group, i)
        val on = id in done
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(on, role = Role.Checkbox, onValueChange = { flip(id) }),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Checkbox(on, null)
            Text(text, style = MaterialTheme.typography.bodyLarge, color = if (on) extra.muted else MaterialTheme.colorScheme.onSurface)
        }
    }
    MindNote("Your ticks reset each day. Self-care is not a test. Small steps count.")
}
