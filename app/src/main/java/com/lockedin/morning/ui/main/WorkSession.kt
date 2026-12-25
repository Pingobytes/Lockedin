package com.lockedin.morning.ui.main

import android.hardware.input.InputManager
import android.view.InputDevice
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.core.PhoneCalendar
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.WorkBlock.Journal
import com.lockedin.morning.learn.WorkBlock.Run
import com.lockedin.morning.learn.WorkBlock.Task
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val JOURNAL = "work.sessions"

@Composable
internal fun WorkSession() {
    val prefs = Workflows.local
    var journal by remember {
        mutableStateOf(WorkBlock.read(prefs.getString(JOURNAL, "").orEmpty()))
    }
    val current = journal
    if (current == null) {
        DText("Could not open the session journal. The stored record is unchanged.")
        return
    }
    fun save(value: Journal) {
        prefs
            .edit()
            .putString(JOURNAL, WorkBlock.encode(value))
            .putBoolean("work.pending", value.active != null)
            .apply()
        journal = value
    }
    var tab by rememberSaveable { mutableStateOf("Start") }
    val run = current.active
    if (run != null) {
        LiveWork(run, { save(current.copy(active = it)) }) { done, score, note ->
            save(current.copy(active = done).end(Time.now(), score, note))
            tab = "Review"
        }
        return
    }
    Choices(listOf("Start", "Review"), tab) { tab = it }
    if (tab == "Review") {
        SessionReport(current) { save(current.copy(archive = emptyList())) }
        return
    }
    var now by remember { mutableLongStateOf(Time.now()) }
    if (current.restUntil > now) {
        LaunchedEffect(current.restUntil) {
            while (now < current.restUntil) {
                delay(1000)
                now = Time.now()
            }
        }
        Text("Reserved break · " + Time.clock(((current.restUntil - now + 999) / 1000).toInt()))
        DText("Your next work session can wait. This buffer leaves your phone unlocked.")
        TextButton(onClick = { save(current.copy(restUntil = 0)) }) { Text("End break early") }
        return
    }
    DText(
        "A voluntary work session with no app restrictions or XP. You can leave and reopen it at any time."
    )
    var goal by rememberSaveable { mutableStateOf("") }
    var stop by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("Writing") }
    var setting by rememberSaveable { mutableStateOf("Quiet") }
    var mode by rememberSaveable { mutableStateOf("Timed") }
    Choices(listOf("Timed", "Until delivered"), mode) { mode = it }
    DField("What will you produce?", goal, 180) { goal = it }
    DField("A good place to stop", stop, 180) { stop = it }
    Choices(listOf("Writing", "Reading", "Practice", "Design", "Other"), kind) { kind = it }
    val min =
        Dial("min.$kind", "Minimum useful minutes · $kind", current.minimum[kind] ?: 5, 1, 90) {}
    val length =
        if (mode == "Timed") Dial("length.$kind", "Session minutes", maxOf(25, min), 1, 180) {}
        else 0
    if (length > 0 && length < min) DText("Choose at least $min minutes for $kind.")
    if (mode == "Until delivered")
        DText("Finish when your result is ready. The minimum is a reference for review.")
    val reserve = Dial("session.buffer", "Break after this session · minutes", 5, 0, 30) {}
    DText("Where are you working?")
    Choices(listOf("Quiet", "Ambient noise", "Conversation", "Outdoors"), setting) { setting = it }
    val hide = checklist("session.hide", "Show elapsed time only when requested")
    val keyboard =
        android.os.Build.VERSION.SDK_INT >= 29 &&
            checklist("session.keys", "Pause if an external keyboard disconnects on this screen")
    DText(
        "While this page is open, a timed session checks in halfway if nothing is logged, then reserves the last minute for saving."
    )
    BigButton(
        "Start work",
        enabled = goal.isNotBlank() && stop.isNotBlank() && (length == 0 || length >= min),
    ) {
        save(
            current.begin(
                Task(goal.trim(), stop.trim(), kind, setting, length, reserve, hide, keyboard),
                Time.now(),
                min,
            )
        )
    }
}

@Composable
private fun KeyboardPause(enabled: Boolean, pause: () -> Unit) {
    val ctx = LocalContext.current
    val handler by rememberUpdatedState(pause)
    DisposableEffect(enabled, ctx) {
        val manager = if (enabled) ctx.getSystemService(InputManager::class.java) else null
        val keys = mutableSetOf<Int>()
        fun update(id: Int) {
            val device = manager?.getInputDevice(id)
            if (
                device != null &&
                    android.os.Build.VERSION.SDK_INT >= 29 &&
                    device.isExternal &&
                    !device.isVirtual &&
                    device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            )
                keys.add(id)
            else keys.remove(id)
        }
        val listener =
            object : InputManager.InputDeviceListener {
                override fun onInputDeviceAdded(deviceId: Int) = update(deviceId)

                override fun onInputDeviceChanged(deviceId: Int) = update(deviceId)

                override fun onInputDeviceRemoved(deviceId: Int) {
                    if (keys.remove(deviceId)) handler()
                }
            }
        manager?.inputDeviceIds?.forEach { update(it) }
        manager?.registerInputDeviceListener(listener, null)
        onDispose { manager?.unregisterInputDeviceListener(listener) }
    }
}

@Composable
private fun LiveWork(run: Run, save: (Run) -> Unit, finish: (Run, Int?, String) -> Unit) {
    var now by remember { mutableLongStateOf(Time.now()) }
    var wrapping by rememberSaveable { mutableStateOf(false) }
    var resumeAfter by rememberSaveable { mutableStateOf(false) }
    var visible by rememberSaveable { mutableStateOf(!run.task.hideClock) }
    var dock by rememberSaveable { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var progress by rememberSaveable { mutableStateOf("") }
    var decisions by rememberSaveable { mutableStateOf(run.notes) }
    val end = run.finished(now)
    LaunchedEffect(run.start, run.paused, run.extra) {
        now = Time.now()
        while (!run.paused && !run.finished(now)) {
            delay(1000)
            now = Time.now()
        }
    }
    KeyboardPause(run.task.keyboard && !end && !run.paused && !wrapping) {
        save(run.pause(Time.now()).copy(notes = decisions))
        status = "Keyboard disconnected. Resume when you’re ready."
    }
    if (wrapping || end) {
        var score by rememberSaveable { mutableStateOf("") }
        var worked by rememberSaveable { mutableStateOf("") }
        Text("How focused did you feel?", style = MaterialTheme.typography.titleLarge)
        DText("Optional · 1 means distracted, 5 means completely focused.")
        Choices(listOf("1", "2", "3", "4", "5"), score) { score = if (score == it) "" else it }
        DField("What worked?", worked) { worked = it }
        DField("Final output, if any", progress, 200) { progress = it }
        DField("Unresolved decisions", decisions) { decisions = it }
        BigButton("Finish and show result") {
            val saved = run.withOutput(progress).copy(notes = decisions)
            finish(saved, score.toIntOrNull(), worked)
        }
        if (!end)
            TextButton(
                onClick = {
                    wrapping = false
                    if (resumeAfter) save(run.resume(Time.now()))
                }
            ) {
                Text("Return to work")
            }
        return
    }
    Row {
        TextButton(
            onClick = {
                val at = Time.now()
                save(if (run.paused) run.resume(at) else run.pause(at).copy(notes = decisions))
                status = ""
            }
        ) {
            Text(if (run.paused) "Resume" else "Pause")
        }
        TextButton(
            onClick = {
                wrapping = true
                resumeAfter = !run.paused
                save(run.pause(Time.now()).copy(notes = decisions))
            }
        ) {
            Text(if (run.task.timed) "Finish early" else "Delivered")
        }
        TextButton(onClick = { dock = !dock }) { Text(if (dock) "Details" else "Stand view") }
    }
    Text(
        run.task.goal,
        style =
            if (dock) MaterialTheme.typography.headlineLarge
            else MaterialTheme.typography.titleLarge,
    )
    DText("Stop when · " + run.task.stop)
    if (run.task.hideClock)
        TextButton(onClick = { visible = !visible }) {
            Text(if (visible) "Hide time" else "Show time")
        }
    if (visible) {
        val clock = if (run.task.timed) run.left(now) else run.elapsed(now)
        Text(
            Time.clock((clock / 1000).toInt().coerceAtLeast(0)),
            style = MaterialTheme.typography.displayMedium,
        )
    }
    if (run.paused) DText("Paused")
    if (status.isNotBlank()) DText(status)
    if (run.check(now)) {
        DText("Halfway through. What’s the smallest step you can record?")
        TextButton(onClick = { save(run.copy(checked = true)) }) { Text("I’m still working") }
    }
    if (run.closing(now)) {
        Text("Save your work", style = MaterialTheme.typography.titleMedium)
        DText("Use the closing minute to save files and note any open decisions.")
    }
    if (dock && !run.closing(now) && !run.check(now)) return
    if (run.steps.size >= 80) DText("All 80 steps are saved. Add a final output when you finish.")
    else {
        DField("One completed step", progress, 200) { progress = it }
        BigButton("Record progress", enabled = progress.isNotBlank() && run.steps.size < 80) {
            save(run.log(progress).copy(notes = decisions))
            progress = ""
        }
    }
    if (run.steps.isNotEmpty())
        DText("Recorded · ${run.steps.size}\n" + run.steps.takeLast(4).joinToString("\n"))
    DField("Unresolved decisions", decisions) { decisions = it }
    if (decisions != run.notes)
        TextButton(onClick = { save(run.copy(notes = decisions)) }) { Text("Save decisions") }
    if (run.task.timed && run.extra == 0 && !run.paused) ExtensionCheck(run, save)
    TextButton(
        onClick = {
            save(run.restart(Time.now()).copy(notes = decisions))
            status = "Fresh start · recorded steps kept."
        }
    ) {
        Text("Restart this round · keep completed work")
    }
    ParkAction()
}

@Composable
private fun ExtensionCheck(run: Run, save: (Run) -> Unit) {
    val ctx = LocalContext.current
    val on = PhoneCalendar.on
    var through by remember(run.start) { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    if (!on) {
        DText("Five-minute extensions need a connected calendar to check the next commitment.")
        return
    }
    val finish = run.start + run.length - run.banked
    val allowed = through?.let { it >= finish + 5 * WorkBlock.MIN } == true
    if (error.isNotEmpty()) DText(error)
    val live by rememberUpdatedState(run)
    TextButton(
        enabled = !busy,
        onClick = {
            busy = true
            val add = allowed
            scope.launch {
                val start = Time.now()
                val bound = PhoneCalendar.freeThrough(ctx, start, finish + 5 * WorkBlock.MIN)
                through = bound
                val fits = bound != null && bound >= finish + 5 * WorkBlock.MIN
                error =
                    when {
                        bound == null -> "Calendar unavailable. No extra time added."
                        !fits ->
                            "A timed commitment overlaps this session or the next five minutes."
                        else -> ""
                    }
                if (add && fits && live.start == run.start) save(live.extend(Time.now(), bound))
                busy = false
            }
        },
    ) {
        Text(
            if (busy) "Checking…"
            else if (allowed) "Add five minutes" else "Check calendar for extra time"
        )
    }
}

@Composable
private fun ParkAction() {
    var show by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    TextButton(onClick = { show = !show }) {
        Text(if (show) "Close project picker" else "Park a thought in a project")
    }
    if (message.isNotEmpty()) DText(message)
    if (!show) return
    val ctx = LocalContext.current
    val prefs = remember { com.lockedin.morning.App.ctx.getSharedPreferences("projects", 0) }
    val projects by
        produceState<List<ProjectBook.Project>?>(null) {
            value =
                withContext(Dispatchers.IO) {
                    prefs.all
                        .filterKeys { it.startsWith("project.") }
                        .values
                        .mapNotNull { ProjectBook.read(it.toString()) }
                        .sortedBy { it.title }
                }
        }
    val items = projects ?: return
    if (items.isEmpty()) {
        DText("Create a project in Study desk to save actions there.")
        return
    }
    var action by rememberSaveable { mutableStateOf("") }
    DField("What should happen later?", action, 200) { action = it }
    items.forEach { p ->
        TextButton(
            enabled = action.isNotBlank(),
            onClick = {
                val key = "project." + p.id
                val latest = ProjectBook.read(prefs.getString(key, "").orEmpty())
                if (latest == null) message = "This project is no longer available."
                else {
                    val pending = (latest.later + action.trim()).distinct()
                    prefs
                        .edit()
                        .putString(key, ProjectBook.encode(latest.copy(later = pending)))
                        .apply()
                    action = ""
                    show = false
                    message = "Saved in ${latest.title} · Work"
                }
            },
        ) {
            Text("Save in " + p.title)
        }
    }
}

@Composable
private fun SessionReport(journal: Journal, clear: () -> Unit) {
    val entries = journal.archive
    if (entries.isEmpty()) {
        DText("Complete a work session to compare the goal and output here.")
        return
    }
    var index by remember { mutableIntStateOf(0) }
    val row = entries.getOrNull(index) ?: entries.first()
    Row {
        TextButton(enabled = index > 0, onClick = { index-- }) { Text("Newer") }
        TextButton(enabled = index < entries.lastIndex, onClick = { index++ }) { Text("Older") }
    }
    Text(row.task.goal, style = MaterialTheme.typography.titleLarge)
    DText("Stopping point · " + row.task.stop)
    DText("Recorded output\n" + row.steps.joinToString("\n").ifBlank { "No steps logged." })
    DText(
        "${row.task.kind} · ${Time.clock((row.duration/1000).toInt())} across ${row.rounds} " +
            if (row.rounds == 1) "round" else "rounds"
    )
    if (row.task.minimumMinutes > 0)
        DText("Minimum for this session · ${row.task.minimumMinutes} min")
    if (row.worked.isNotBlank()) DText("What worked · " + row.worked)
    if (row.notes.isNotBlank()) DText("Unresolved · " + row.notes)
    DText("${row.task.setting} · " + (row.rating?.let { "$it / 5" } ?: "Unrated"))
    val ratings = remember(entries) { journal.ratings() }
    if (ratings.isNotEmpty()) {
        Text("Your focus ratings", style = MaterialTheme.typography.titleMedium)
        ratings.forEach { (setting, stats) ->
            DText(
                "$setting · ${String.format(Locale.ROOT,"%.1f",stats.second)} / 5 from ${stats.first} " +
                    if (stats.first == 1) "session" else "sessions"
            )
        }
    }
    var confirm by remember { mutableStateOf(false) }
    TextButton(onClick = { if (!confirm) confirm = true else clear() }) {
        Text(if (confirm) "Confirm clearing all session reviews" else "Clear session reviews")
    }
}
