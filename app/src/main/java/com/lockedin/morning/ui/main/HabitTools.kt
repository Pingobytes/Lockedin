package com.lockedin.morning.ui.main

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.room.withTransaction
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Habit
import com.lockedin.morning.data.HabitMark
import com.lockedin.morning.learn.HabitPattern
import com.lockedin.morning.learn.HabitPattern.Day
import com.lockedin.morning.learn.HabitPattern.Effort
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.ui.theme.*
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun CombinedHabitCue(habits: List<Habit>, marks: List<HabitMark>, today: LocalDate) {
    val pair =
        remember(habits, marks, today) { HabitPattern.pairing(habits, marks, today) } ?: return
    val a = pair.first
    val b = pair.second
    var dismissed by rememberSaveable(today.toString()) { mutableStateOf(false) }
    if (dismissed) return
    var open by rememberSaveable(a.id, b.id) { mutableStateOf(false) }
    var value by
        rememberSaveable(a.id, b.id, a.cue, b.cue) { mutableStateOf(a.cue.ifBlank { b.cue }) }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (!open) {
        DLink(
            "Try a shared cue",
            "${a.name} and ${b.name} were both checked on ${pair.both} of ${pair.either} days with either habit in the past month.",
        ) {
            open = true
        }
        return
    }
    Text("One start for both habits", style = MaterialTheme.typography.titleMedium)
    DText("${a.name} · ${a.cue.ifBlank{"No cue"}}\n${b.name} · ${b.cue.ifBlank{"No cue"}}")
    DField("After…", value, 60) { value = it }
    DText("This updates both cues. Each habit keeps its own schedule and check-ins.")
    if (error) DText("Could not save both cues. Reopen Habits and try again.")
    BigButton("Set both cues", enabled = value.isNotBlank()) {
        val text = value.trim()
        scope.launch {
            error =
                runCatching {
                        App.db.withTransaction {
                            val dao = App.db.grow()
                            val current = dao.habitsNow()
                            check(a in current && b in current)
                            dao.upsert(a.copy(cue = text))
                            dao.upsert(b.copy(cue = text))
                        }
                        dismissed = true
                    }
                    .isFailure
        }
    }
    TextButton(onClick = { dismissed = true }) { Text("Keep separate") }
}

private val prefs
    get() = Workflows.local

private fun storedEffort(id: String) =
    Effort(
        prefs.getInt("$id.seconds", prefs.getInt("$id.effort", 0) * 60),
        prefs.getLong("$id.start", 0L),
    )

internal fun stopHabit(id: String, limit: Int) =
    saveHabitEffort(id, storedEffort(id).stop(Time.now(), limit))

private fun saveHabitEffort(id: String, e: Effort) {
    prefs
        .edit()
        .putInt("$id.seconds", e.saved)
        .putInt("$id.effort", e.saved / 60)
        .putLong("$id.start", e.started)
        .apply()
}

@Composable
internal fun HabitEffort(id: String, limit: Int) {
    var effort by remember(id) { mutableStateOf(storedEffort(id)) }
    fun set(next: Effort) {
        effort = next
        saveHabitEffort(id, next)
    }
    var now by remember(id) { mutableLongStateOf(Time.now()) }
    val elapsed = effort.seconds(now, limit)
    val left = limit * 60 - elapsed
    val goal = prefs.getInt("habit.goal", 0).coerceIn(0, limit)
    val target = if (goal > 0) prefs.getInt("$id.target", goal) else 0
    LaunchedEffect(effort.started, limit) {
        if (effort.started == 0L) return@LaunchedEffect
        while (effort.seconds(Time.now(), limit) < limit * 60) {
            now = Time.now()
            delay(1000)
        }
        now = Time.now()
        set(effort.stop(now, limit))
    }
    DText("Today · ${Time.clock(elapsed)}" + if (target > 0) " of a $target min goal" else "")
    if (left == 0) DText("Stop here · effort limit reached")
    else if (effort.started > 0L)
        BigButton("Save this effort · ${Time.clock(left)} left") {
            set(effort.stop(Time.now(), limit))
        }
    else {
        BigButton("Start · up to ${Time.clock(left)}") {
            now = Time.now()
            set(effort.copy(started = now))
        }
        TextButton(onClick = { set(effort.add(1, limit)) }) { Text("Add one minute already done") }
    }
    var raised by remember(id) { mutableStateOf(prefs.contains("$id.target")) }
    if (raised && goal > 0) DText("Next goal · $goal min. Today’s target stays at $target min.")
    else if (HabitPattern.advance(goal, limit, elapsed, true) > goal && effort.started == 0L) {
        if (checklist("$id.manageable", "This goal feels manageable")) {
            TextButton(
                onClick = {
                    val next = HabitPattern.advance(goal, limit, effort.saved, true)
                    if (next > goal) {
                        prefs.edit().putInt("$id.target", goal).putInt("habit.goal", next).apply()
                        raised = true
                    }
                }
            ) {
                Text("Raise the next goal to ${goal+1} min")
            }
        }
    }
    DText("Choose a result to include today in your record.")
    val prompted = checklist("$id.prompted", "Needed a reminder")
    var status by remember(id) { mutableStateOf(prefs.getString(id, "").orEmpty()) }
    Choices(listOf("Usual", "Small", "Missed", "Skipped", "Rest"), status) {
        status = it
        set(effort.stop(Time.now(), limit))
        prefs.edit().putString(id, it).putBoolean("$id.prompted", prompted).apply()
    }
    if (status == "Small" || status == "Usual") field("$id.easy", "What made this easier?")
    if (status.isNotBlank() && status != "Rest") HabitContext(id, status)
}

@Composable
private fun pick(key: String, options: List<String>) {
    var value by remember(key) { mutableStateOf(prefs.getString(key, "").orEmpty()) }
    Choices(options, value) {
        value = if (value == it) "" else it
        prefs.edit().putString(key, value).apply()
    }
}

@Composable
private fun HabitContext(id: String, status: String) {
    val missed = status == "Skipped" || status == "Missed"
    val recent = remember(id, status) { habitDays(Time.todayDate()) }
    if (status == "Skipped" && HabitPattern.reflect(recent)) {
        field("$id.reflection", "What would make this fit better? (optional)", 240)
    }
    var show by rememberSaveable(id) { mutableStateOf(false) }
    TextButton(onClick = { show = !show }) {
        Text(if (show) "Hide daily details" else "Add daily details")
    }
    if (!show) return
    if (missed) {
        field("$id.displaced", "Which habit took its place, if any?", 80)
        pick("$id.slot", listOf("Morning", "Afternoon", "Evening"))
        field("$id.chain", "What came just before? e.g. Dinner > TV", 180)
    } else {
        DText("Other planned commitments today")
        pick("$id.load", listOf("0–2", "3+"))
        DText("How did this go?")
        pick("$id.ease", listOf("Easy", "Okay", "Hard"))
    }
    if (checklist("$id.dismissed", "Dismissed a reminder") && !missed)
        checklist("$id.voluntary", "Later started on my own")
}

internal fun habitDays(today: LocalDate) =
    (0L..29L).mapNotNull { ago ->
        val date = today.minusDays(ago)
        val id = "habit.$date"
        val status = prefs.getString(id, null) ?: return@mapNotNull null
        fun text(key: String) = prefs.getString("$id.$key", "").orEmpty()
        Day(
            date,
            status,
            text("load"),
            text("ease"),
            text("displaced"),
            text("slot"),
            text("chain"),
            prefs.getBoolean("$id.dismissed", false),
            prefs.getBoolean("$id.voluntary", false),
        )
    }

@Composable
internal fun HabitInsights(today: LocalDate) {
    val rows = remember(today) { habitDays(today) }
    val weeks = HabitPattern.weeks(rows, today)
    if (weeks != null)
        DText(
            "At least ${weeks.min()} completions per week for four full weeks · ${weeks.reversed().joinToString(" / ")}. Unlogged days add nothing."
        )
    else
        DText("Log an opportunity in each of four full weeks to see the weekly pace you sustained.")
    HabitPattern.workload(rows)?.let { (light, busy) ->
        DText(
            "Rated easy · $light with up to two other commitments, $busy with three or more." +
                if (light.higher(busy)) " You rated this easier more often on lighter days." else ""
        )
    }
    HabitPattern.displaced(rows)?.let {
        DText("You marked ${it.key} as taking this time slot on ${it.value} days.")
    }
    HabitPattern.preceding(rows)?.let {
        DText("Before ${it.value} missed or skipped days · ${it.key}")
    }
    val ratio = HabitPattern.dismissals(rows)
    if (ratio.outOf > 0)
        DText(
            "Started independently after dismissing a reminder on $ratio recorded dismissal days."
        )
}

@Composable
internal fun HabitOptions(today: LocalDate, limit: Int, done: () -> Unit) {
    var more by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { more = !more }) {
        Text(if (more) "Hide routine options" else "Routine, wake time and maintenance")
    }
    if (!more) return
    val goal = prefs.getInt("habit.goal", 0)
    if (goal == 0) {
        TextButton(
            onClick = {
                prefs.edit().putInt("habit.goal", 1).apply()
                done()
            }
        ) {
            Text("Build up from one minute a day")
        }
    } else {
        DText(
            "Daily goal · ${minOf(goal,limit)} min. Increase only after you meet it and mark it manageable."
        )
        TextButton(
            onClick = {
                prefs.edit().remove("habit.goal").apply()
                done()
            }
        ) {
            Text("Stop tracking a daily goal")
        }
    }
    if (checklist("habit.anchor", "Anchor to local wake time")) {
        val offset = prefs.getInt("habit.offset", 30)
        Dial("habit.offset", "Minutes after waking", offset, 0, 720, 5) {
            prefs.edit().putInt("habit.offset", it).apply()
        }
        DText("Today uses your sleep setting unless you adjust your wake time here for the day.")
    }
    val steps = field("habit.order", "Routine steps, one per line", 600)
    val order = sequenceOfSteps(steps)
    if (order.size >= 2) {
        DText("Limited equipment · move a step to the front. This keeps the usual order intact.")
        var alternate by remember(steps) { mutableStateOf(limitedSteps(order)) }
        alternate.forEachIndexed { i, label ->
            TextButton(
                onClick = {
                    val next = listOf(label) + (alternate - label)
                    prefs.edit().putString("habit.limited", next.joinToString("\n")).apply()
                    alternate = next
                }
            ) {
                Text("${i+1}. $label")
            }
        }
    }
    if (prefs.getLong("habit.maintenance", 0) > 0L) {
        DText("Resume this habit from Today to change the maintenance date.")
        return
    }
    Text("Retire a routine", style = MaterialTheme.typography.titleMedium)
    DText("Keep your record. The next check appears in Study desk when it’s due.")
    field("habit.retiredNote", "Private note about why this no longer fits", 240)
    val days = Dial("maintenance", "Check again in days", 30, 1, 365) {}
    TextButton(
        onClick = {
            prefs
                .edit()
                .putLong("habit.maintenance", today.plusDays(days.toLong()).toEpochDay())
                .remove("habit.return")
                .apply()
            val id = "habit.$today"
            stopHabit(id, limit)
            done()
        }
    ) {
        Text("Mark automatic · check on ${today.plusDays(days.toLong())}")
    }
}

private fun sequenceOfSteps(s: String) =
    s.lines().map { it.trim() }.filter { it.isNotEmpty() }.distinct()

private fun limitedSteps(order: List<String>): List<String> {
    val previous = sequenceOfSteps(prefs.getString("habit.limited", "").orEmpty())
    return HabitPattern.limitedOrder(order, previous)
}

@Composable
internal fun HabitRoutine(id: String) {
    if (prefs.getBoolean("habit.anchor", false)) {
        val wake = App.settings.wakeAt.takeIf { it in 0..1439 } ?: 420
        val chosen =
            Dial(
                "$id.wake",
                "Local wake time today",
                prefs.getInt("$id.wake", wake),
                0,
                1439,
                1,
                true,
            ) {
                prefs.edit().putInt("$id.wake", it).apply()
            }
        HabitPattern.afterWake(chosen, prefs.getInt("habit.offset", 30))?.let { (time, next) ->
            DText(
                "Start at " +
                    Time.hhmm(time.toSecondOfDay() / 60) +
                    if (next) " tomorrow" else " today"
            )
        }
    }
    val normal = sequenceOfSteps(prefs.getString("habit.order", "").orEmpty())
    if (normal.isEmpty()) return
    val steps =
        if (normal.size > 1 && checklist("$id.limited", "Limited equipment today"))
            limitedSteps(normal)
        else normal
    steps.forEach { step -> key(step) { checklist("$id.step.$step", step) } }
}

@Composable
internal fun Maintenance(today: LocalDate, check: Long, done: () -> Unit) {
    val due = today.toEpochDay() >= check
    DText(
        if (due) "Maintenance check · does this still happen on its own?"
        else "Automatic · next check on ${LocalDate.ofEpochDay(check)}"
    )
    val note = prefs.getString("habit.retiredNote", "").orEmpty()
    if (note.isNotBlank()) DText(note)
    if (due)
        TextButton(
            onClick = {
                prefs.edit().putLong("habit.maintenance", today.plusDays(30).toEpochDay()).apply()
                done()
            }
        ) {
            Text("Still automatic · check in 30 days")
        }
    TextButton(
        onClick = {
            prefs.edit().remove("habit.maintenance").apply()
            done()
        }
    ) {
        Text("Resume tracking now")
    }
}
