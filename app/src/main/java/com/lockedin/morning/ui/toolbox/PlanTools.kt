package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import com.lockedin.morning.ui.theme.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.main.Confirm
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle


@Composable
private fun Note(text: String) = SupportingText(text, Modifier.fillMaxWidth())

private val MEDIUM_DATE: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

// ---------- Priority matrix

@Composable
private fun matrixColors(): List<Color> = listOf(tone.Flame, tone.Sky, tone.Gold, extra.muted)

@Composable
internal fun ColumnScope.MatrixTool() {
    val tasks = watch { Matrix.read(App.settings.toolMatrix) }
    fun save(l: List<Matrix.Task>) { App.settings.toolMatrix = Matrix.write(l) }
    var text by rememberSaveable { mutableStateOf("") }
    var clear by rememberSaveable { mutableStateOf(false) }
    val colors = matrixColors()
    val full = tasks.size >= Matrix.MAX

    OutlinedTextField(text, { text = it.replace("\n", " ").take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("New task") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    MutedText("Tap the box for this task:")
    for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (b in row * 2..row * 2 + 1) BigButton(Matrix.NAMES[b], Modifier.weight(1f), color = colors[b], enabled = text.isNotBlank() && !full, height = 48.dp) {
            save(Matrix.add(tasks, text, b)); text = ""
        }
    }
    if (full) Note("You have ${Matrix.MAX} tasks. Tap a task to remove it first.")

    for (row in 0..1) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (b in row * 2..row * 2 + 1) {
            val c = colors[b]
            AppCard(Modifier.weight(1f).fillMaxHeight(), color = c.copy(alpha = 0.16f), padding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(Matrix.NAMES[b], Modifier.weight(1f), fontWeight = FontWeight.Bold, color = c)
                    Text("${Matrix.count(tasks, b)}", style = MaterialTheme.typography.titleLarge, color = c)
                }
                Text(Matrix.HINTS[b], style = MaterialTheme.typography.labelSmall, color = extra.muted)
                val mine = Matrix.inBox(tasks, b)
                if (mine.isEmpty()) SupportingText("Empty")
                mine.forEach { t ->
                    Text("• ${t.text}", Modifier.fillMaxWidth().heightIn(min = 40.dp)
                        .clickable(role = Role.Button, onClickLabel = "Remove") { save(Matrix.remove(tasks, t)) }
                        .padding(vertical = 8.dp).semantics { contentDescription = "Remove task ${t.text}" }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    Note("Do now: urgent and important. Plan it: important, not urgent. Hand off: urgent, not important. Drop: neither. Tap a task to remove it. It is saved on your phone.")
    if (tasks.isNotEmpty()) GhostButton("Clear all") { clear = true }
    if (clear) Confirm("Clear all tasks?", "All ${tasks.size} tasks will go.", "Clear all", { clear = false }) { save(emptyList()); clear = false }
}

// ---------- Top three, 1-3-5

private fun todayDay(): Long = LocalDate.now().toEpochDay()

/** Slots for today: [titles] gives a heading before the slot numbers in [heads]. */
@Composable
private fun ColumnScope.SlotList(n: Int, read: () -> String, write: (String) -> Unit, heads: Map<Int, String>, hint: (Int) -> String, streak: Boolean) {
    val day = todayDay()
    val st = watch { Slots.read(read(), n, day) }
    fun cur() = Slots.read(read(), n, day)
    fun save(s: Slots.State) = write(Slots.write(s))

    FullCard {
        Text("${Slots.doneCount(st)} of $n done", style = MaterialTheme.typography.titleLarge, color = tone.Gold)
        LinearProgressIndicator(progress = { Slots.doneCount(st).toFloat() / n }, Modifier.fillMaxWidth(), color = tone.Gold)
        if (streak) {
            val s = Slots.streak(st, day)
            MutedText(if (s == 0) "No streak yet. Tick all $n to start one." else if (s == 1) "Streak: 1 day with all $n ticked" else "Streak: $s days in a row with all $n ticked")
        }
    }
    for (i in 0 until n) {
        heads[i]?.let { MediumTitle(it) }
        key(i, st.day) {
            var text by rememberSaveable { mutableStateOf(st.texts[i]) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Checkbox(st.done[i], { save(Slots.toggle(cur(), i)) }, enabled = text.isNotBlank(),
                    modifier = Modifier.semantics { contentDescription = "Done: ${hint(i)}" })
                OutlinedTextField(text, { v -> text = v.replace("\n", " ").take(60); save(Slots.setText(cur(), i, text)) }, Modifier.weight(1f),
                    singleLine = true, label = { Text(hint(i)) }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            }
        }
    }
    Note("Your list starts empty each new day. It is saved on your phone.")
}

@Composable
internal fun ColumnScope.Top3Tool() =
    SlotList(3, { App.settings.toolTop3 }, { App.settings.toolTop3 = it }, emptyMap(), { "Thing ${it + 1}" }, streak = true)

@Composable
internal fun ColumnScope.OneThreeFiveTool() =
    SlotList(9, { App.settings.toolOneThreeFive }, { App.settings.toolOneThreeFive = it },
        mapOf(0 to "1 big thing", 1 to "3 medium things", 4 to "5 small things"),
        { when { it == 0 -> "Big thing"; it < 4 -> "Medium thing $it"; else -> "Small thing ${it - 3}" } }, streak = false)

// ---------- Time blocks

private val BLOCK_COLOUR_NAMES = listOf("Blue", "Yellow", "Pink", "Green", "Purple", "Orange")

@Composable
internal fun ColumnScope.TimeBlockTool() {
    val day = todayDay()
    val blocks = watch { Blocks.read(App.settings.toolBlocks, day) }
    fun save(l: List<Blocks.Block>) { App.settings.toolBlocks = Blocks.write(l, day) }
    var first by rememberSaveable { mutableIntStateOf(-1) }
    var second by rememberSaveable { mutableIntStateOf(-1) }
    var name by rememberSaveable { mutableStateOf("") }
    var colour by rememberSaveable { mutableIntStateOf(0) }
    var msg by rememberSaveable { mutableStateOf("") }
    val colors = toolColors()
    val primary = MaterialTheme.colorScheme.primary

    FullCard {
        Text("${Blocks.hoursText(Blocks.hours(blocks))} hours planned", style = MaterialTheme.typography.titleLarge, color = tone.Sky)
        MutedText("${blocks.size} of ${Blocks.MAX} blocks")
    }
    MutedText(when {
        second >= 0 -> "Name the block below, then tap Add block."
        first >= 0 -> "Now tap the last slot of the block."
        else -> "Tap the first slot of a block."
    })

    val lo = if (first >= 0) minOf(first, if (second >= 0) second else first) else -1
    val hi = if (first >= 0) maxOf(first, if (second >= 0) second else first) else -1
    for (slot in 0 until Blocks.SLOTS) {
        val b = Blocks.blockAt(blocks, slot)
        val picked = slot in lo..hi && lo >= 0
        val bg = when {
            b != null -> colors[b.colour % colors.size].copy(alpha = 0.4f)
            picked -> primary.copy(alpha = 0.3f)
            else -> extra.card
        }
        val says = Blocks.time(slot) + when { b != null -> ", ${b.name}"; picked -> ", chosen"; else -> ", free" }
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 1.dp)
            .clickable(role = Role.Button) {
                msg = ""
                when {
                    first < 0 || second >= 0 -> {
                        if (b != null) msg = "That time is taken. Pick a free slot." else { first = slot; second = -1 }
                    }
                    else -> {
                        val s = minOf(first, slot); val e = maxOf(first, slot) + 1
                        if (blocks.any { it.start < e && s < it.end }) msg = "That range overlaps another block. Tap another end slot." else second = slot
                    }
                }
            }.semantics { contentDescription = says },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(Blocks.time(slot), Modifier.width(52.dp), style = MaterialTheme.typography.labelSmall, color = extra.muted, maxLines = 1)
            Box(Modifier.weight(1f).heightIn(min = 40.dp).clip(MaterialTheme.shapes.small).background(bg).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                if (b != null && b.start == slot) Text(b.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (msg.isNotEmpty()) Text(msg, color = tone.Rose)
    if (second >= 0) {
        val s = minOf(first, second); val e = maxOf(first, second) + 1
        MediumTitle("New block: ${Blocks.time(s)} to ${Blocks.time(e)}")
        OutlinedTextField(name, { name = it.replace("\n", " ").take(Blocks.NAME_MAX) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            colors.forEachIndexed { i, c ->
                Box(Modifier.size(44.dp).clip(CircleShape).background(c).border(if (i == colour) 4.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    .clickable(role = Role.RadioButton) { colour = i }
                    .semantics { contentDescription = "Colour ${BLOCK_COLOUR_NAMES[i]}" + if (i == colour) ", chosen" else "" })
            }
        }
        BigButton("Add block", color = tone.Sky) {
            val r = Blocks.add(blocks, first, second, name, colour)
            if (r.error != null) msg = r.error else { save(r.blocks); first = -1; second = -1; name = ""; msg = "" }
        }
    }
    if (first >= 0) GhostButton("Cancel this block") { first = -1; second = -1; msg = "" }

    if (blocks.isNotEmpty()) {
        MediumTitle("Today's blocks")
        blocks.forEachIndexed { i, b ->
            val c = colors[b.colour % colors.size]
            AppCard(Modifier.fillMaxWidth(), color = c.copy(alpha = 0.16f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, fontWeight = FontWeight.Bold)
                        MutedText("${Blocks.time(b.start)} to ${Blocks.time(b.end)} · ${Blocks.hoursText((b.end - b.start) / 2.0)} h")
                    }
                    IconButton({ save(blocks.filterIndexed { k, _ -> k != i }) }) { Icon(Icons.Rounded.Close, "Remove block ${b.name}") }
                }
            }
        }
    }
    Note("The blocks are for today only. They go away tomorrow. Blocks cannot overlap.")
}

// ---------- Weekly review

@Composable
internal fun ColumnScope.WeeklyTool() {
    val last = watch { Weekly.read(App.settings.toolWeekly) }
    val ans = remember0()
    var saved by rememberSaveable { mutableStateOf(false) }

    last?.let { r ->
        FullCard {
            Text("Last review", style = MaterialTheme.typography.titleMedium, color = tone.Iris)
            MutedText(MEDIUM_DATE.format(LocalDate.ofEpochDay(r.day)))
            Weekly.PROMPTS.forEachIndexed { i, p ->
                if (r.answers[i].isNotEmpty()) { Text(p, style = MaterialTheme.typography.labelLarge, color = extra.muted); Text(r.answers[i]) }
            }
        }
    }
    MediumTitle(if (last == null) "Your first review" else "New review")
    Weekly.PROMPTS.forEachIndexed { i, p ->
        OutlinedTextField(ans.get(i), { ans.set(i, it); saved = false }, Modifier.fillMaxWidth(), label = { Text(p) }, minLines = 2, maxLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    }
    BigButton("Save review", color = tone.Iris, enabled = ans.any()) {
        App.settings.toolWeekly = Weekly.write(Weekly.Review(todayDay(), ans.all()))
        ans.clear(); saved = true
    }
    if (saved) Text("Saved. Your new review replaced the last one.", color = tone.Mint)
    Note("Only your latest review is kept. It is saved on your phone.")
}

/** Seven answers that survive a turn of the screen. */
private class Answers(private val state: androidx.compose.runtime.MutableState<String>) {
    private fun list() = state.value.split('\u0001').let { l -> List(Weekly.PROMPTS.size) { l.getOrElse(it) { "" } } }
    fun get(i: Int) = list()[i]
    fun set(i: Int, v: String) { state.value = list().mapIndexed { k, x -> if (k == i) v.take(Weekly.ANSWER_MAX) else x }.joinToString("\u0001") }
    fun all() = list()
    fun any() = list().any { it.isNotBlank() }
    fun clear() { state.value = "" }
}

@Composable
private fun remember0(): Answers = Answers(rememberSaveable { mutableStateOf("") })

// ---------- Decision journal

@Composable
internal fun ColumnScope.DecisionLogTool() {
    val items = watch { DecisionJournal.read(App.settings.toolDecisions) }
    fun save(l: List<DecisionJournal.Item>) { App.settings.toolDecisions = DecisionJournal.write(l) }
    var what by rememberSaveable { mutableStateOf("") }
    var why by rememberSaveable { mutableStateOf("") }
    var expect by rememberSaveable { mutableStateOf("") }
    var after by rememberSaveable { mutableIntStateOf(2) }
    var open by rememberSaveable { mutableIntStateOf(-1) }
    var remove by rememberSaveable { mutableIntStateOf(-1) }
    val today = LocalDate.now()
    val check = DecisionJournal.later(today, DecisionJournal.AFTER[after].second)

    if (items.size < DecisionJournal.MAX) {
        MediumTitle("New decision")
        OutlinedTextField(what, { what = it.replace("\n", " ").take(80) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("What did you decide?") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        OutlinedTextField(why, { why = it.replace("\n", " ").take(160) }, Modifier.fillMaxWidth(), label = { Text("Why?") }, maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        OutlinedTextField(expect, { expect = it.replace("\n", " ").take(160) }, Modifier.fillMaxWidth(), label = { Text("What do you expect?") }, maxLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        MutedText("Check back in:")
        Chips(DecisionJournal.AFTER.map { it.first }, after) { after = it }
        MutedText("Check back on ${MEDIUM_DATE.format(check)}")
        BigButton("Add decision", color = tone.Rose, enabled = what.isNotBlank()) {
            save(DecisionJournal.add(items, what, why, expect, check)); what = ""; why = ""; expect = ""
        }
    } else Note("You have ${DecisionJournal.MAX} decisions. Remove one to add a new one.")

    if (items.isNotEmpty()) MediumTitle("Your decisions, by check date")
    items.forEachIndexed { i, x ->
        key(i, x.what, x.check) {
            val due = DecisionJournal.due(x, today)
            AppCard(Modifier.fillMaxWidth(), onClick = { open = if (open == i) -1 else i }) {
                MediumTitle(x.what)
                Text("Check back on ${MEDIUM_DATE.format(x.check)}", color = if (due) tone.Gold else extra.muted)
                if (due) Text("Time to check back. Tap to write the outcome.", color = tone.Gold, fontWeight = FontWeight.Bold)
                if (x.outcome.isNotEmpty()) Text("Outcome: ${x.outcome}", color = tone.Mint)
                if (open == i) {
                    if (x.why.isNotEmpty()) { Text("Why", style = MaterialTheme.typography.labelLarge, color = extra.muted); Text(x.why) }
                    if (x.expect.isNotEmpty()) { Text("Expected", style = MaterialTheme.typography.labelLarge, color = extra.muted); Text(x.expect) }
                    var out by rememberSaveable { mutableStateOf(x.outcome) }
                    OutlinedTextField(out, { out = it.replace("\n", " ").take(200) }, Modifier.fillMaxWidth(), label = { Text("What happened?") }, maxLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                    BigButton("Save outcome", color = tone.Rose) { save(DecisionJournal.setOutcome(items, i, out)); open = -1 }
                    GhostButton("Remove this decision") { remove = i }
                }
            }
        }
    }
    items.getOrNull(remove)?.let { x ->
        Confirm("Remove this decision?", "${x.what} will go.", "Remove", { remove = -1 }) { save(DecisionJournal.remove(items, remove)); remove = -1; open = -1 }
    }
    Note("Tap a decision to see it and to write what happened. It is saved on your phone.")
}

// ---------- Goal ladder

@Composable
internal fun ColumnScope.LadderTool() {
    val s = watch { GoalLadder.read(App.settings.toolLadder) }
    fun cur() = GoalLadder.read(App.settings.toolLadder)
    fun save(n: GoalLadder.State) { App.settings.toolLadder = GoalLadder.write(n) }
    var goal by rememberSaveable { mutableStateOf(s.goal) }
    val colors = toolColors()
    val all = GoalLadder.overall(s)

    OutlinedTextField(goal, { goal = it.replace("\n", " ").take(60); save(GoalLadder.setGoal(cur(), goal)) }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("My goal") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    FullCard {
        Text("${GoalLadder.percent(all)}% of all steps done", style = MaterialTheme.typography.titleLarge, color = tone.Gold)
        LinearProgressIndicator(progress = { all }, Modifier.fillMaxWidth(), color = tone.Gold)
        if (s.goal.isNotEmpty()) MutedText(s.goal)
    }
    s.milestones.forEachIndexed { m, ms ->
        val c = colors[m % colors.size]
        AppCard(Modifier.fillMaxWidth(), color = c.copy(alpha = 0.12f)) {
            Text("Milestone ${m + 1}: ${ms.name}", style = MaterialTheme.typography.titleMedium, color = c)
            LinearProgressIndicator(progress = { GoalLadder.progress(ms) }, Modifier.fillMaxWidth(), color = c)
            MutedText(if (ms.steps.isEmpty()) "No steps yet" else "${ms.steps.count { it.done }} of ${ms.steps.size} steps · ${GoalLadder.percent(GoalLadder.progress(ms))}%")
            ms.steps.forEachIndexed { i, st ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).heightIn(min = 48.dp).toggleable(st.done, role = Role.Checkbox) { save(GoalLadder.toggleStep(cur(), m, i)) },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Checkbox(st.done, null)
                        androidx.compose.material3.Text(st.text, color = if (st.done) extra.muted else MaterialTheme.colorScheme.onSurface,
                            textDecoration = if (st.done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                    }
                    IconButton({ save(GoalLadder.removeStep(cur(), m, i)) }) { Icon(Icons.Rounded.Close, "Remove step ${st.text}") }
                }
            }
            if (ms.steps.size < GoalLadder.MAX_STEPS) AddField("Add a step to ${ms.name}") { save(GoalLadder.addStep(cur(), m, it)) }
            GhostButton("Remove milestone ${ms.name}") { save(GoalLadder.removeMilestone(cur(), m)) }
        }
    }
    if (s.milestones.size < GoalLadder.MAX_MILESTONES) AddField("Add a milestone") { save(GoalLadder.addMilestone(cur(), it)) }
    else Note("You have ${GoalLadder.MAX_MILESTONES} milestones. Remove one to add a new one.")
    Note("Up to ${GoalLadder.MAX_MILESTONES} milestones, each with up to ${GoalLadder.MAX_STEPS} small steps. Tick a step when you finish it. It is saved on your phone.")
}

// ---------- Meeting cost

@Composable
internal fun ColumnScope.MeetCostTool() {
    var people by rememberSaveable { mutableIntStateOf(5) }
    var pay by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("30") }
    var sign by rememberSaveable { mutableStateOf("") }
    var running by rememberSaveable { mutableStateOf(false) }
    var base by rememberSaveable { mutableLongStateOf(0L) }
    var startedAt by rememberSaveable { mutableLongStateOf(0L) }
    var now by androidx.compose.runtime.remember { mutableLongStateOf(Time.elapsed()) }
    LaunchedEffect(running) { while (running) { now = Time.elapsed(); delay(200) } }

    val rate = MeetCost.parse(pay)
    val mins = MeetCost.parse(minutes)
    val elapsed = base + if (running) (now - startedAt).coerceAtLeast(0) else 0L
    val secs = elapsed / 1000
    val big = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(48.dp), lineHeight = fixedSp(54.dp), fontFeatureSettings = "tnum")

    Stepper("People", people, 1..500) { people = it }
    DecimalField(pay, "Average pay for one hour") { pay = it }
    OutlinedTextField(sign, { sign = it.replace("\n", "").take(4) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Currency sign (optional)") })

    MediumTitle("Cost of a planned meeting")
    DecimalField(minutes, "Minutes") { minutes = it }
    FullCard {
        if (rate == null || mins == null) MutedText("Type the pay and the minutes.")
        else {
            val total = MeetCost.cost(people, rate, mins)
            Text("$sign${MeetCost.money(total)}", style = big, color = tone.Gold)
            MutedText("$people people, ${MeetCost.money(rate)} an hour, ${minutes.trim()} minutes")
            MutedText("Each person: $sign${MeetCost.money(MeetCost.cost(1, rate, mins))}")
        }
    }

    MediumTitle("Live cost")
    FullCard {
        Text(MeetCost.clock(secs), style = big, color = tone.Sky)
        Text(if (rate == null) "Type the pay to see the cost." else "$sign${MeetCost.money(MeetCost.running(people, rate, secs))}",
            style = MaterialTheme.typography.headlineMedium, color = tone.Gold)
    }
    if (running) BigButton("Stop", color = tone.Rose) { base = elapsed; running = false }
    else BigButton(if (elapsed > 0) "Start again" else "Start", color = tone.Mint, enabled = rate != null) { startedAt = Time.elapsed(); now = startedAt; running = true }
    if (!running && elapsed > 0) GhostButton("Reset") { base = 0L }
    Note("The cost counts up each second. It is a guide, not an exact figure. Nothing is saved.")
}

// ---------- EventCountdowns

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.CountdownsTool() {
    val items = watch { EventCountdowns.read(App.settings.toolCountdowns) }
    fun save(l: List<EventCountdowns.Item>) { App.settings.toolCountdowns = EventCountdowns.write(l) }
    var name by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableLongStateOf(LocalDate.now().plusDays(7).toEpochDay()) }
    var pick by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val bands = listOf(tone.Rose, tone.Flame, tone.Gold, tone.Mint, extra.muted)

    items.forEachIndexed { i, x ->
        val d = EventCountdowns.daysLeft(x.date, today)
        val c = bands[EventCountdowns.band(d)]
        AppCard(Modifier.fillMaxWidth(), color = c.copy(alpha = 0.14f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    MediumTitle(x.name)
                    MutedText(MEDIUM_DATE.format(x.date))
                    if (d != 0L) Text(EventCountdowns.label(d), color = c, fontWeight = FontWeight.Bold)
                }
                Text(if (d == 0L) "today!" else "${kotlin.math.abs(d)}", style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(if (d == 0L) 30.dp else 44.dp), lineHeight = fixedSp(50.dp), fontFeatureSettings = "tnum"), color = c)
                IconButton({ save(EventCountdowns.remove(items, i)) }) { Icon(Icons.Rounded.Close, "Remove ${x.name}") }
            }
        }
    }
    if (items.isEmpty()) Note("No countdowns yet. Add an event below.")
    if (items.size < EventCountdowns.MAX) {
        MediumTitle("New countdown")
        OutlinedTextField(name, { name = it.replace("\n", " ").take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Event name") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        AppCard(Modifier.fillMaxWidth(), onClick = { pick = true }) {
            MutedText("Date")
            MediumTitle(MEDIUM_DATE.format(LocalDate.ofEpochDay(day)))
        }
        BigButton("Add countdown", color = tone.Rose, enabled = name.isNotBlank()) { save(EventCountdowns.add(items, name, LocalDate.ofEpochDay(day))); name = "" }
    } else Note("You have ${EventCountdowns.MAX} countdowns. Remove one to add a new one.")
    if (pick) {
        val state = rememberDatePickerState(initialSelectedDateMillis = LocalDate.ofEpochDay(day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog({ pick = false }, confirmButton = {
            TextAction("OK") {
                state.selectedDateMillis?.let { day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                pick = false
            }
        }, dismissButton = { TextAction("Cancel") { pick = false } }) { DatePicker(state) }
    }
    Note("Use this for any event. Birthdays have their own page, Dates to remember. It is saved on your phone.")
}

// ---------- Brain dump sorter

@Composable
internal fun ColumnScope.DumpTool() {
    val ctx = LocalContext.current
    var raw by rememberSaveable { mutableStateOf("") }
    var itemsText by rememberSaveable { mutableStateOf("") }
    var picks by rememberSaveable { mutableStateOf("") }          // one character per sorted thought: 0 to 3
    var copied by rememberSaveable { mutableStateOf(false) }
    val items = if (itemsText.isEmpty()) emptyList() else itemsText.split("\n")
    val choices = picks.map { it - '0' }
    val colors = listOf(tone.Mint, tone.Sky, tone.Gold, extra.muted)

    when {
        items.isEmpty() -> {
            OutlinedTextField(raw, { raw = it.take(3000) }, Modifier.fillMaxWidth(), minLines = 6, maxLines = 12, label = { Text("One thought on each line") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            val n = BrainDump.parse(raw).size
            MutedText(if (n == 0) "Type or paste your thoughts. Use a new line for each one." else "$n thoughts" + if (n >= BrainDump.MAX) " (the most is ${BrainDump.MAX})" else "")
            BigButton("Start sorting", color = tone.Mint, enabled = n > 0) { itemsText = BrainDump.parse(raw).joinToString("\n"); picks = ""; copied = false }
        }
        choices.size < items.size -> {
            val at = choices.size
            MutedText("Thought ${at + 1} of ${items.size}")
            LinearProgressIndicator(progress = { at.toFloat() / items.size }, Modifier.fillMaxWidth(), color = tone.Mint)
            FullCard { Text(items[at], style = MaterialTheme.typography.headlineSmall) }
            for (row in 0..1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (g in row * 2..row * 2 + 1) BigButton(BrainDump.GROUPS[g], Modifier.weight(1f), color = colors[g], height = 56.dp) { picks += ('0' + g) }
            }
            if (at > 0) GhostButton("Back one thought") { picks = picks.dropLast(1) }
            GhostButton("Start again") { itemsText = ""; picks = "" }
        }
        else -> {
            for (g in BrainDump.GROUPS.indices) {
                val mine = BrainDump.group(items, choices, g)
                AppCard(Modifier.fillMaxWidth(), color = colors[g].copy(alpha = 0.14f)) {
                    Text("${BrainDump.GROUPS[g]} (${mine.size})", style = MaterialTheme.typography.titleMedium, color = colors[g])
                    if (mine.isEmpty()) MutedText("Nothing here.") else mine.forEach { Text("• $it") }
                }
            }
            BigButton("Copy as text", color = tone.Mint) { copyText(ctx, "Brain dump", BrainDump.asText(items, choices)); copied = true }
            if (copied) Text("Copied.", color = tone.Mint)
            GhostButton("Back one thought") { picks = picks.dropLast(1); copied = false }
            GhostButton("Start again") { itemsText = ""; picks = ""; raw = ""; copied = false }
        }
    }
    Note("Do: do it soon. Delegate: ask someone else. Schedule: pick a time. Let go: drop it. Nothing is saved when you leave.")
}
