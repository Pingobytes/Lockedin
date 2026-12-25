package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.GuardService
import com.lockedin.morning.guard.PassPlan
import com.lockedin.morning.guard.PassPlan.Access
import com.lockedin.morning.guard.PassPlan.Config
import com.lockedin.morning.guard.PassPlan.Label
import com.lockedin.morning.guard.PassPlan.Record
import com.lockedin.morning.guard.PassPlan.Review
import com.lockedin.morning.guard.PassPlan.Window
import com.lockedin.morning.guard.PassReview
import com.lockedin.morning.guard.Passes
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay

private fun passName(k: String) = Guard.appName(App.ctx, k)

private fun stamp(at: Long) =
    Instant.ofEpochMilli(at).atZone(Time.zone()).let {
        "${it.toLocalDate()} · ${Time.hhmm(it.hour*60+it.minute)}"
    }

@Composable
internal fun PassDesk() {
    var tab by rememberSaveable { mutableStateOf("Now") }
    var cfg by remember { mutableStateOf(Passes.config()) }
    fun configure(next: Config) {
        Passes.configure(next)
        cfg = next
    }
    val access by Passes.liveWindows.collectAsState()
    val apps = watch { App.settings.gatedApps }
    val sites = watch { App.settings.gatedSites }
    val keys =
        remember(apps, sites, cfg) {
            (apps + sites.map { Guard.SITE + it } + cfg.later.keys + cfg.prompts.keys).sortedBy {
                passName(it)
            }
        }
    Choices(listOf("Now", "Gates", "Plan", "Later", "Report", "Experiment", "More"), tab) { tab = it }
    if (!GuardService.isRunning())
        DText(
            "Accessibility is disconnected. You can plan and preview. Live gates, usage tracking and countdown notices need the service."
        )
    when (tab) {
        "Now" -> {
            CurrentPass(cfg) { configure(it) }
            AccessSummary(access)
            DLink(
                "Plan a window",
                "Catch up, follow a live event, allow navigation or sign in during focus.",
            ) {
                tab = "Plan"
            }
        }
        "Gates" -> EditPrompt(keys, cfg, ::configure)
        "Later" -> DeferredTasks(keys, cfg, ::configure)
        "Report" -> VisitReport(cfg, ::configure)
        "Experiment" -> GateExperiment()
        "More" -> com.lockedin.morning.ui.focus.MorePasses(keys)
        "Plan" -> {
            AccessSummary(access)
            WindowEditor(keys, access, cfg)
        }
    }
}

@Composable
private fun CurrentPass(cfg: Config, save: (Config) -> Unit) {
    val l = App.lock
    val started = watch(l) { l.passStartedAt }
    var now by remember(started) { mutableLongStateOf(Time.now()) }
    var changed by remember { mutableIntStateOf(0) }
    val meter = remember(started, changed) { Passes.active() }
    val notice = rememberAskNotices()
    var suspended by remember(started) { mutableStateOf(Passes.suspended()) }
    suspended?.let { task ->
        DText(
            "Paused for focus · " +
                passName(task.key) +
                " · " +
                Time.clock(task.seconds) +
                ". Resume from its gate today, while Locked In is still running."
        )
        TextButton(
            onClick = {
                Passes.discard()
                suspended = null
            }
        ) {
            Text("Discard paused time")
        }
    }
    var receipt by remember { mutableStateOf("") }
    LaunchedEffect(started) {
        while (l.passUntil > Time.now()) {
            delay(1000)
            now = Time.now()
        }
    }
    val live = meter?.takeIf { it.end > now }
    if (live == null) {
        Text("No active task pass", style = MaterialTheme.typography.titleMedium)
        DText(
            receipt.ifBlank {
                "Choose a purpose at a gate to start a timed visit. Return here to finish it early."
            }
        )
    } else {
        val read = live.record("")
        Text(
            remember(read.key) { passName(read.key) } +
                " · " +
                Time.clock(((live.end - now + 999) / 1000).toInt()),
            style = MaterialTheme.typography.titleLarge,
        )
        DText(
            "${read.purpose}\nActive use · ${Time.clock(read.used)} of ${Time.clock(read.planned)}"
        )
        BigButton("Task complete · finish now") {
            Guard.endPass("Finished", started)
            receipt =
                "${Time.clock(read.used)} used · ${Time.clock(read.unspent)} of your intended time unused. The bank charges actual use."
            changed++
        }
        var purpose by rememberSaveable(started) { mutableStateOf("") }
        var confirm by remember(started) { mutableStateOf(false) }
        DField("Change purpose without adding time", purpose, 120) {
            purpose = it
            confirm = false
        }
        if (confirm)
            DText("You opened this for “${read.purpose}”. Does “$purpose” need to happen now?")
        TextButton(
            enabled = purpose.isNotBlank() && purpose.trim() != read.purpose,
            onClick = {
                if (cfg.secondThought && !confirm) confirm = true
                else {
                    Passes.updatePurpose(purpose.trim(), started)
                    purpose = ""
                    confirm = false
                    changed++
                }
            },
        ) {
            Text(if (confirm) "Yes, use the remaining time" else "Change purpose")
        }
        if (confirm)
            TextButton(
                onClick = {
                    confirm = false
                    purpose = ""
                }
            ) {
                Text("Keep the original purpose")
            }
    }
    VisitSwitch("Ask again when changing purpose", cfg.secondThought) {
        save(cfg.copy(secondThought = it))
    }
    VisitSwitch(
        "Pause the current task and cancel catch-up or event windows when starting focus",
        cfg.endOnFocus,
    ) {
        save(cfg.copy(endOnFocus = it))
    }
    VisitSwitch("Quiet countdown in the last minute", cfg.notify) {
        if (it) notice()
        save(cfg.copy(notify = it))
    }
    DText(
        "An optional notification counts down without covering your app. Tap it to return here. No task text appears in the notification."
    )
}

@Composable
private fun VisitSwitch(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        androidx.compose.material3.Switch(
            checked = on,
            onCheckedChange = change,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
private fun KeyChooser(keys: List<String>, pick: (String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    DField("Find a gated app or site", search, 80) { search = it }
    val options =
        remember(keys, search) {
            keys.filter { it.contains(search, true) || passName(it).contains(search, true) }
        }
    if (options.isEmpty()) DText("No matches. Check your distracting apps and sites in Settings.")
    options.take(18).forEach { k ->
        DLink(passName(k), if (Guard.isSite(k)) "Website" else k) { pick(k) }
    }
    if (options.size > 18) DText("Narrow the search to see more results.")
}

@Composable
private fun EditPrompt(keys: List<String>, cfg: Config, save: (Config) -> Unit) {
    var selected by rememberSaveable { mutableStateOf("") }
    if (selected.isEmpty()) {
        if (cfg.prompts.values.any { it.archived })
            DText(
                "Archived · " +
                    cfg.prompts.filterValues { it.archived }.keys.joinToString { passName(it) }
            )
        KeyChooser(keys) { selected = it }
        return
    }
    val current = cfg.prompt(selected)
    var question by rememberSaveable(selected) { mutableStateOf(current.question) }
    var reminder by rememberSaveable(selected) { mutableStateOf(current.reminder) }
    TextButton(onClick = { selected = "" }) { Text("Choose another · " + passName(selected)) }
    DField("Your gate question", question, 120) { question = it }
    DField("What were you doing before this?", reminder, 160) { reminder = it }
    Text("Preview", style = MaterialTheme.typography.titleMedium)
    if (reminder.isNotBlank()) DText(reminder)
    DText(question.ifBlank { "What do you want to do on ${passName(selected)}?" })
    val draft = current.copy(question = question.trim(), reminder = reminder.trim())
    BigButton(if (current == draft) "Saved" else "Save prompt", enabled = current != draft) {
        save(cfg.copy(prompts = cfg.prompts + (selected to draft)))
    }
    DText(
        "Archiving skips this gate and keeps usage statistics. Focus blocks, site rules and daily limits are separate."
    )
    TextButton(
        onClick = {
            save(
                cfg.copy(
                    prompts = cfg.prompts + (selected to current.copy(archived = !current.archived))
                )
            )
        }
    ) {
        Text(if (current.archived) "Restore gate" else "Archive gate")
    }
}

@Composable
private fun DeferredTasks(keys: List<String>, cfg: Config, save: (Config) -> Unit) {
    DText(
        "Combine low-priority tasks into your next visit. Saved tasks also appear on the app’s gate. Remove one when you finish it."
    )
    var selected by rememberSaveable { mutableStateOf("") }
    var task by rememberSaveable { mutableStateOf("") }
    cfg.later.forEach { (k, items) ->
        Text(passName(k), style = MaterialTheme.typography.titleMedium)
        items.forEach { item ->
            TextButton(onClick = { save(cfg.remove(k, item)) }) { Text("Done · $item") }
        }
    }
    if (selected.isEmpty()) KeyChooser(keys) { selected = it }
    else {
        TextButton(onClick = { selected = "" }) { Text("Change app · " + passName(selected)) }
        DField("Save for later", task, 120) { task = it }
        val items = cfg.later[selected].orEmpty()
        if (items.size >= 10) DText("Complete one of the ten saved tasks to add another.")
        BigButton(
            "Add to visit",
            enabled = task.isNotBlank() && task.trim() !in items && items.size < 10,
        ) {
            save(cfg.defer(selected, task))
            task = ""
        }
    }
}

@Composable
private fun VisitReport(cfg: Config, save: (Config) -> Unit) {
    VisitSwitch("Keep pass history on this device", cfg.keepHistory) {
        save(cfg.copy(keepHistory = it))
    }
    DText(
        "When enabled, the most recent 60 visits include your purpose and an estimate of foreground time. Includes full ZIP backups. The app never needs message contents."
    )
    var report by remember { mutableStateOf(Passes.report()) }
    var today by remember { mutableStateOf(Time.todayDate()) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        report = Passes.report()
        today = Time.todayDate()
    }
    if (
        report.history.isEmpty() &&
            report.reopens.isEmpty() &&
            report.reviews.isEmpty() &&
            !cfg.keepHistory
    ) {
        DText("No recorded visits yet.")
        return
    }
    val zone = Time.zone()
    val week = remember(report, today, zone) { PassReview(report, today, zone) }
    var tab by rememberSaveable { mutableStateOf("Yesterday") }
    Choices(listOf("Yesterday", "Week", "Visits", "Projects"), tab) { tab = it }
    fun change(row: Record, label: Label) {
        report = Passes.editReport { it.label(row, label) }
    }
    fun review(day: LocalDate, edit: (Review) -> Review) {
        report =
            Passes.editReport { current ->
                current.review(day, edit(current.reviews[day.toString()] ?: Review()))
            }
    }
    when (tab) {
        "Yesterday" -> {
            val day = week.days.first()
            key(day.date) { Yesterday(day, { edit -> review(day.date, edit) }, ::change) }
        }
        "Week" -> ReviewWeek(week, ::review)
        "Visits" -> {
            report.reopens.forEach { (key, count) ->
                DText("${passName(key)} · $count returns within 30 seconds of backing out")
            }
            week.shortHabits.forEach { (pkg, n) ->
                DText(
                    "${passName(pkg)} · $n visits labelled out of habit with 1–10 seconds of active use"
                )
            }
            var page by rememberSaveable { mutableIntStateOf(0) }
            val at = page.coerceAtMost((report.history.size - 1).coerceAtLeast(0) / 10)
            val entries = report.history.drop(at * 10).take(10)
            if (entries.isEmpty()) DText("No visits recorded.")
            if (at > 0) TextButton(onClick = { page = at - 1 }) { Text("Newer visits") }
            entries.forEach { entry -> VisitLabel(entry, ::change) }
            if ((at + 1) * 10 < report.history.size)
                TextButton(onClick = { page = at + 1 }) { Text("Older visits") }
        }
        "Projects" -> {
            val groups = report.history.filter { it.project.isNotBlank() }.groupBy { it.project }
            if (groups.isEmpty()) DText("Use Plan → Project to group future visits.")
            groups.forEach { (name, rows) ->
                DText(
                    "$name · ${Time.clock(rows.sumOf{it.used})} active across ${rows.distinctBy{it.key}.size} apps or sites"
                )
            }
        }
    }
    var erase by remember { mutableStateOf(false) }
    TextButton(
        onClick = {
            if (!erase) erase = true
            else {
                Passes.erase()
                report = Passes.report()
                erase = false
            }
        }
    ) {
        Text(if (erase) "Confirm clearing pass records" else "Clear pass history")
    }
}

@Composable
private fun AccessSummary(access: Access) {
    var now by remember(access) { mutableLongStateOf(Time.now()) }
    val entries = listOfNotNull(access.catchUp, access.event, access.authentication, access.project)
    LaunchedEffect(access) {
        while (entries.any { it.end > now }) {
            delay(1000)
            now = Time.now()
        }
    }
    if (access.trip.isNotEmpty())
        TextButton(onClick = { Passes.setAccess(access.copy(trip = "")) }) {
            Text("End trip · " + passName(access.trip))
        }
    entries
        .filter { it.end > now }
        .forEach { slot ->
            val label =
                if (slot.active(now))
                    Time.clock(((slot.end - now + 999) / 1000).toInt()) + " remaining"
                else "Starts " + stamp(slot.start)
            AppCard(Modifier.fillMaxWidth()) {
                Text(slot.title.ifBlank { slot.kind } + " · " + label)
                DText(
                    remember(slot.keys) { slot.keys.joinToString { passName(it) } } +
                        "\nEnds " +
                        stamp(slot.end)
                )
                TextButton(
                    onClick = {
                        Passes.setAccess(
                            when (slot) {
                                access.catchUp -> access.copy(catchUp = null)
                                access.event -> access.copy(event = null)
                                access.project -> access.copy(project = null)
                                else -> access.copy(authentication = null)
                            }
                        )
                    }
                ) {
                    Text("End " + slot.kind)
                }
            }
        }
}

@Composable
private fun WindowEditor(keys: List<String>, access: Access, cfg: Config) {
    var mode by rememberSaveable { mutableStateOf("Catch-up") }
    Choices(listOf("Catch-up", "Event", "Trip", "Sign in", "Project"), mode) { mode = it }
    key(mode) {
        if (mode == "Trip" || mode == "Sign in") {
            val auth = mode == "Sign in"
            DText(
                if (auth)
                    "Allow one authenticator through gates and focus for two minutes. No codes or account details are read."
                else
                    "Choose one mapping app. The trip lets it through focus and app gates until you end the trip above."
            )
            DText("Daily limits and lesson, morning, night and study locks still apply.")
            var choose by remember { mutableStateOf(false) }
            var target by rememberSaveable { mutableStateOf("") }
            TextButton(onClick = { choose = true }) {
                Text(if (target.isEmpty()) "Choose one installed app" else passName(target))
            }
            if (choose)
                AppPicker(
                    "Choose one app",
                    setOfNotNull(target.takeIf { it.isNotBlank() }),
                    { picked ->
                        target = picked.singleOrNull().orEmpty()
                        if (target.isEmpty()) toast(App.ctx, "Select exactly one app")
                    },
                ) {
                    choose = false
                }
            BigButton(
                if (auth) "Allow for two minutes" else "Start trip",
                enabled = target.isNotBlank(),
            ) {
                val now = Time.now()
                Passes.setAccess(
                    if (auth)
                        access.copy(
                            authentication = Window("Sign in", setOf(target), now, now + 120000)
                        )
                    else access.copy(trip = target)
                )
                target = ""
            }
        } else TimedWindow(mode, keys, access, cfg)
    }
}

@Composable
private fun TimedWindow(mode: String, keys: List<String>, access: Access, cfg: Config) {
    val project = mode == "Project"
    val group = mode == "Catch-up"
    val eligible =
        keys.filter { key ->
            if (Guard.isSite(key)) key.removePrefix(Guard.SITE) in App.settings.gatedSites
            else key in App.settings.gatedApps
        }
    var members by remember {
        mutableStateOf(if (group) cfg.later.keys.intersect(eligible.toSet()) else emptySet())
    }
    val today = Time.todayDate()
    var day by rememberSaveable { mutableStateOf(today.toString()) }
    var start by rememberSaveable {
        mutableStateOf(
            if (mode == "Event") "18:00"
            else LocalTime.ofSecondOfDay(Time.minuteOfDay() * 60L).toString()
        )
    }
    var end by rememberSaveable {
        mutableStateOf(
            if (mode == "Event") "20:00"
            else LocalTime.ofSecondOfDay(minOf(1439, Time.minuteOfDay() + 15) * 60L).toString()
        )
    }
    var name by rememberSaveable { mutableStateOf("") }
    DText(
        when (mode) {
            "Catch-up" ->
                "One shared timer across the selected apps. Switching apps never resets the end time."
            "Event" ->
                "Choose one gate to skip for a live event. The exception expires on the same day."
            else -> "Group visits in Report by a project name. This grants no extra access."
        }
    )
    if (!project)
        DText(
            "This skips the selected opening prompts. Usage still counts. Focus and daily limits take priority."
        )
    if (project) {
        if (!cfg.keepHistory) DText("Turn on pass history in Report to include visits.")
        DField("Project label", name, 60) { name = it }
    }
    Choices(listOf(today.toString(), today.plusDays(1).toString()), day) { day = it }
    DField("Start · HH:mm", start, 5) { start = it }
    DField("End · HH:mm", end, 5) { end = it }
    val date = LocalDate.parse(day)
    val chosen = members.intersect(eligible.toSet())
    val slot =
        PassPlan.window(mode, chosen, date, start, end, Time.zone(), Time.now())
            ?.copy(title = name.trim())
    if (chosen.isNotEmpty()) {
        DText(chosen.joinToString { passName(it) })
        if (slot == null) DText("Use 24-hour times. End later on the same day and in the future.")
        else DText("${(slot.end-slot.start)/60000} min · ends ${stamp(slot.end)}")
    }
    val existing =
        when (mode) {
            "Catch-up" -> access.catchUp
            "Event" -> access.event
            else -> access.project
        }
    val updating = existing != null && existing.end > Time.now()
    BigButton(
        if (updating) "Replace $mode window" else "Save $mode window",
        enabled = slot != null && (!project || name.isNotBlank() && cfg.keepHistory),
    ) {
        if (slot != null && slot.end > Time.now())
            Passes.setAccess(
                when (mode) {
                    "Catch-up" -> access.copy(catchUp = slot)
                    "Event" -> access.copy(event = slot)
                    else -> access.copy(project = slot)
                }
            )
    }
    if (eligible.isEmpty()) DText("Add distracting apps or sites in Settings.")
    eligible.forEach { k ->
        VisitSwitch(passName(k), k in chosen) { on ->
            members = if (!on) members - k else if (mode == "Event") setOf(k) else members + k
        }
    }
}

@Composable
internal fun QuietStart(open: (String) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val project by produceState(false) { value = hasProjectDocument(ctx) }
    Text("Take a moment", style = MaterialTheme.typography.headlineLarge)
    DText("Choose what to do next. Opening this screen does not start a pass.")
    if (project)
        DLink("Resume document", "Open your last saved paragraph in Projects") {
            open("desk/projects")
        }
    DLink("Work session", "Settle on one task or return to your current session") {
        open("desk/session")
    }
    DLink("App passes", "Finish an active visit or review tasks for later") { open("desk/passes") }
    TextButton(onClick = { Guard.goHome(ctx) }) { Text("Phone home screen") }
}

@Composable
private fun VisitLabel(entry: Record, change: (Record, Label) -> Unit) {
    var open by remember(entry.start, entry.key) { mutableStateOf(false) }
    val name = remember(entry.key) { passName(entry.key) }
    DLink(
        "$name · ${entry.label.title}",
        "${stamp(entry.start)} · ${entry.purpose}\nPlanned ${Time.clock(entry.planned)} · active ${Time.clock(entry.used)} · ${entry.result}",
    ) {
        open = !open
    }
    if (open)
        Choices(Label.entries.map { it.title }, entry.label.title) { title ->
            change(entry, Label.entries.first { it.title == title })
            open = false
        }
}

@Composable
private fun Yesterday(
    day: PassReview.Day,
    edit: ((Review) -> Review) -> Unit,
    change: (Record, Label) -> Unit,
) {
    val estimate = day.review.estimate
    var skip by rememberSaveable { mutableStateOf(false) }
    Text(day.date.toString(), style = MaterialTheme.typography.titleMedium)
    if (day.incomplete)
        DText("Older visits may have rolled off the report. No comparison for this date.")
    else if (day.rows.isEmpty()) {
        VerifyZero(day, edit)
        return
    } else if (estimate == null && !skip) {
        DText(
            "Before looking at the report, how many minutes of discretionary passes did you use yesterday?"
        )
        var guess by rememberSaveable { mutableStateOf("") }
        DField("Your estimate in minutes", guess, 4) { guess = it.filter(Char::isDigit) }
        val minutes = guess.toIntOrNull()
        BigButton(
            "Save estimate and reveal visits",
            enabled = minutes != null && minutes in 0..1440,
        ) {
            if (minutes != null) edit { it.copy(estimate = minutes) }
        }
        TextButton(onClick = { skip = true }) { Text("Show visits without estimating") }
        return
    }
    if (estimate != null) DText("Your estimate · $estimate min")
    DText("Necessary · ${Time.clock(day.necessary)}\nDiscretionary · ${Time.clock(day.choice)}")
    if (day.canCompare && estimate != null) {
        val diff = day.choice - estimate * 60
        DText(
            when {
                diff > 0 -> "${Time.clock(diff)} more than estimated"
                diff < 0 -> "${Time.clock(-diff)} less than estimated"
                else -> "Your estimate matched the recorded time."
            }
        )
    }
    DText(
        "Only recorded passes starting that day count. Tap a visit to label it. Out of habit counts as discretionary."
    )
    if (day.unlabelled > 0) DText("Still to label · ${day.unlabelled}")
    var shown by rememberSaveable { mutableIntStateOf(8) }
    day.rows.take(shown).forEach { VisitLabel(it, change) }
    if (day.rows.size > shown) TextButton(onClick = { shown += 8 }) { Text("Show more visits") }
}

@Composable
private fun VerifyZero(day: PassReview.Day, edit: ((Review) -> Review) -> Unit) {
    if (day.incomplete || day.rows.isNotEmpty()) return
    DText(
        if (day.review.zero) "You confirmed no passes."
        else "No visits recorded. This day is unknown until you confirm it."
    )
    TextButton(onClick = { edit { it.copy(zero = !it.zero) } }) {
        Text(if (day.review.zero) "Undo confirmation" else "Confirm I used no passes")
    }
}

@Composable
private fun ReviewWeek(week: PassReview, edit: (LocalDate, (Review) -> Review) -> Unit) {
    val average = week.average
    Text("Last seven full days", style = MaterialTheme.typography.titleMedium)
    DText(
        if (average == null) "Three eligible days are needed to show an average."
        else "Average active pass time · ${Time.clock(average)} across ${week.baseline.size} days"
    )
    DText(
        "Only recorded passes count. Days with missing history and events you exclude stay out of the average."
    )
    week.typicalMinute?.let {
        DText(
            "Repeated switching usually began around ${Time.hhmm(it)}. Median first switch on ${week.switches.size} days with four consecutive passes changing apps or sites within ten minutes."
        )
    }
    var selected by rememberSaveable { mutableStateOf("") }
    week.days.forEach { day ->
        val date = day.date.toString()
        val status =
            when {
                day.incomplete -> "History limit reached"
                !day.known -> "No data"
                day.rows.isEmpty() -> "Confirmed zero"
                else -> Time.clock(day.total)
            }
        DLink(
            date,
            status + if (day.review.event.isBlank()) "" else " · Excluded · ${day.review.event}",
        ) {
            selected = if (selected == date) "" else date
        }
        if (selected == date)
            key(date) {
                VerifyZero(day) { action -> edit(day.date, action) }
                var reason by
                    rememberSaveable(day.review.event) { mutableStateOf(day.review.event) }
                DField("Planned event to leave out", reason, 100) { reason = it }
                TextButton(
                    enabled = reason.isNotBlank() && reason.trim() != day.review.event,
                    onClick = { edit(day.date) { it.copy(event = reason) } },
                ) {
                    Text("Exclude this day")
                }
                if (day.review.event.isNotEmpty())
                    TextButton(onClick = { edit(day.date) { it.copy(event = "") } }) {
                        Text("Remove event and include again")
                    }
            }
    }
}
