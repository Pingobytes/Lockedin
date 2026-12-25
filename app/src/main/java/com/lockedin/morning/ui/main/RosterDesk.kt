package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.lockedin.morning.App
import com.lockedin.morning.core.PhoneCalendar
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.MorningRoster.Busy
import com.lockedin.morning.learn.MorningRoster.Routine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay

@Composable
internal fun MorningNote() {
    val day = Time.todayDate()
    var plan by remember(day) { mutableStateOf(MorningRoster.load()) }
    val lunch = plan.lunch == day.toString()
    if (!plan.pending(day) && !lunch) return
    var minute by remember { mutableIntStateOf(Time.minuteOfDay()) }
    if (lunch && minute < 720) {
        LaunchedEffect(day) {
            while (minute < 720) {
                delay(60000)
                minute = Time.minuteOfDay()
            }
        }
        return
    }
    DText((if (lunch) "Lunch · " else "Before your lesson · ") + plan.note(day))
    if (!lunch)
        DText(
            "Automatic lesson starts are on hold. Mark done or move this to lunch to return to your saved schedule."
        )
    fun finish(later: Boolean) {
        plan =
            MorningRoster.load()
                .copy(handled = day.toString(), lunch = if (later) day.toString() else "")
        MorningRoster.save(plan)
    }
    TextButton(onClick = { finish(false) }) { Text("Mark done") }
    if (!lunch && minute < 720)
        TextButton(onClick = { finish(true) }) { Text("Move to lunch · noon") }
}

@Composable
private fun RoutineInputs(code: String, base: Routine): Routine {
    var name by rememberSaveable { mutableStateOf(base.name) }
    var from by rememberSaveable {
        mutableStateOf(LocalTime.of(base.from / 60, base.from % 60).toString())
    }
    var until by rememberSaveable {
        mutableStateOf(LocalTime.of(base.until / 60, base.until % 60).toString())
    }
    var first by rememberSaveable { mutableStateOf(base.first) }
    DField("$code · household or shift", name, 40) { name = it }
    DField("Earliest start · HH:mm", from, 5) { from = it }
    DField("Finish by · HH:mm", until, 5) { until = it }
    DField("First task on these mornings, optional", first, 180) { first = it }
    fun minute(text: String) =
        runCatching { LocalTime.parse(text).toSecondOfDay() / 60 }.getOrDefault(-1)
    return Routine(name.trim(), minute(from), minute(until), first.trim())
}

@Composable
internal fun RosterDesk(tab: String) {
    val today = Time.todayDate()
    val day = today.plusDays(1)
    var plan by remember(today) { mutableStateOf(MorningRoster.load()) }
    fun save(next: MorningRoster.Plan) {
        MorningRoster.save(next)
        plan = MorningRoster.load()
    }
    val settings = App.settings
    when (tab) {
        "Roster" -> {
            DText(
                "Limit your existing lesson window of ${Time.hhmm(settings.windowStartHour*60)} to ${Time.hhmm(settings.windowEndHour*60)}. This never turns on restrictions. Alarm and other app rules are separate."
            )
            var start by rememberSaveable { mutableStateOf(plan.anchor.ifBlank { day.toString() }) }
            var cycle by rememberSaveable {
                mutableStateOf(plan.cycle.ifBlank { "AAAAA--BBBBB--" })
            }
            DField("First day · YYYY-MM-DD", start, 10) { start = it }
            DField("Repeating days · A, B or – for off", cycle, 56) {
                cycle = it.uppercase().replace('–', '-').replace('—', '-').replace(" ", "")
            }
            val a = key("A") { RoutineInputs("A", plan.a) }
            val b = key("B") { RoutineInputs("B", plan.b) }
            val valid =
                runCatching { LocalDate.parse(start) }.isSuccess &&
                    cycle.isNotBlank() &&
                    cycle.all { it in "AB-" } &&
                    a.valid &&
                    b.valid
            val draft = plan.copy(anchor = start, cycle = cycle, a = a, b = b)
            if (valid) {
                DText("Next seven days · ${cycle.length}-day cycle")
                repeat(7) { n ->
                    val date = day.plusDays(n.toLong())
                    val row = draft.routine(date)
                    val desc =
                        if (row == null)
                            if (draft.code(date) == null) "Usual schedule" else "No lesson lock"
                        else {
                            val lo = maxOf(row.from, settings.windowStartHour * 60)
                            val hi = minOf(row.until, settings.windowEndHour * 60)
                            row.name +
                                " · " +
                                if (hi <= lo) "No overlap" else Time.hhmm(lo) + "–" + Time.hhmm(hi)
                        }
                    DText("$date · $desc")
                }
            } else DText("Use a valid date and a same-day time window for each routine.")
            BigButton(
                if (draft == plan) "Roster saved" else "Use this roster",
                enabled = valid && draft != plan,
            ) {
                save(draft)
            }
            if (plan.cycle.isNotBlank())
                TextButton(onClick = { save(plan.copy(anchor = "", cycle = "")) }) {
                    Text("Remove roster · restore usual lesson window")
                }
        }
        "Tomorrow" -> {
            DText(
                "$day · A first task holds automatic lessons until you mark it done or move it to lunch on Today."
            )
            var reminder by
                rememberSaveable(day.toString()) {
                    mutableStateOf(plan.reminders[day.toString()].orEmpty())
                }
            DField("Task before the lesson", reminder, 180) { reminder = it }
            TextButton(onClick = { save(plan.remind(day, reminder)) }) {
                Text(
                    if (reminder.isBlank()) "Clear tomorrow’s task"
                    else if (plan.reminders[day.toString()] == reminder.trim()) "Task saved"
                    else "Save task"
                )
            }
            val films = allToons()
            if (films.isEmpty()) DText("Loading offline lessons…")
            val selected = films.find { Toons.PREFIX + it.id == plan.pinned(day) }
            if (selected != null) {
                DText("First lesson · " + selected.title)
                TextButton(onClick = { save(plan.pin(day, "")) }) { Text("Use usual selection") }
            }
            DText(
                "Choose one offline lesson ahead of the queue. If it disappears, fails a recovery check or no longer fits, the usual picker takes over. This adds no lock."
            )
            var search by rememberSaveable { mutableStateOf("") }
            DField("Find an offline lesson", search) { search = it }
            val results =
                remember(films, search) {
                    films.filter { (it.title + " " + it.group).contains(search, true) }
                }
            if (films.isNotEmpty() && results.isEmpty())
                DText("No matching lessons. Try a shorter title or a subject.")
            var page by remember(search) { mutableIntStateOf(0) }
            results.drop(page * 6).take(6).forEach { film ->
                DLink(film.title, film.group + " · " + Time.clock((film.ms / 1000).toInt())) {
                    save(plan.pin(day, Toons.PREFIX + film.id))
                }
            }
            Row {
                TextButton(enabled = page > 0, onClick = { page-- }) { Text("Previous") }
                TextButton(enabled = (page + 1) * 6 < results.size, onClick = { page++ }) {
                    Text("More lessons")
                }
            }
        }
        else -> {
            DText(
                "Skip lesson locks during a calendar event. Only the date and times are saved here. If the event moves, replace the exception. Other restrictions stay as configured."
            )
            plan.busy
                .filter { it.day >= today.toString() }
                .forEach { slot ->
                    TextButton(onClick = { save(plan.copy(busy = plan.busy - slot)) }) {
                        Text(
                            "Remove · ${slot.day} · ${Time.hhmm(slot.from)}–${Time.hhmm(slot.until)}"
                        )
                    }
                }
            if (!PhoneCalendar.on) {
                DText("Connect a phone calendar in Calendar to choose a busy period.")
                return
            }
            LaunchedEffect(today) { PhoneCalendar.busy(today) }
            val events by PhoneCalendar.events.collectAsState()
            val slots =
                remember(events, today) {
                    (0L..6L)
                        .flatMap { n ->
                            val date = today.plusDays(n)
                            events[date].orEmpty().map { Busy(date.toString(), it.start, it.end) }
                        }
                        .distinct()
                }
            if (slots.isEmpty()) DText("No timed events in the next seven days.")
            slots
                .filter { it !in plan.busy }
                .forEach { slot ->
                    DLink(
                        slot.day + " · " + Time.hhmm(slot.from) + "–" + Time.hhmm(slot.until),
                        "Skip the lesson window during this event",
                    ) {
                        save(plan.copy(busy = plan.busy + slot))
                    }
                }
        }
    }
}
