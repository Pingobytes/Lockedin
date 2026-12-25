package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.TermPlan.Unit as Event
import com.lockedin.morning.ui.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
internal fun TermDesk() {
    val p = Workflows.local
    val today = Time.todayDate()
    var rev by remember { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf("Plan") }
    var editing by rememberSaveable { mutableStateOf("") }
    var course by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf("") }
    val rows =
        remember(rev) {
            p.all
                .filterKeys { it.startsWith("term.event.") }
                .mapNotNull { (k, v) -> TermPlan.parse(k, v.toString()) }
                .sortedBy { it.begins }
        }
    val courses = rows.map { it.course }.distinct()
    val items = rows.filter { course.isBlank() || it.course == course }
    var moved by remember { mutableStateOf<Triple<Event, Event, List<com.lockedin.morning.learn.coach.Handin.Move>>?>(null) }
    fun edit(e: Event) {
        editing = e.id
        page = "Edit"
    }
    fun save(e: Event) {
        val old = rows.find { it.id == e.id }
        val update = p.edit().putString(e.id, e.json())
        notice = ""
        if (old != null && old.assessment && e.assessment && e.depart != old.depart) {
            val now = java.time.Instant.ofEpochMilli(Time.now()).atZone(Time.zone()).toLocalDateTime()
            moved = Triple(old, e, com.lockedin.morning.learn.coach.Handin.replan(rows, old, e, now))
        } else if (old != null && old.assessment && e.kind != old.kind)
            notice = "The kind of the assessment changed. Look at its preparation and at your partner."
        update.apply()
        course = e.course
        editing = ""
        rev++
        page = "Plan"
    }
    if (page == "Edit") {
        val old = rows.find { it.id == editing }
        key(editing) {
            EditEvent(
                old ?: Event("term.event." + UUID.randomUUID(), course, "", today),
                old != null,
                ::save,
                {
                    page = "Plan"
                    editing = ""
                },
                {
                    p.edit().remove(editing).apply()
                    editing = ""
                    course = ""
                    rev++
                    page = "Plan"
                },
            )
        }
        return
    }
    Choices(listOf("Plan", "Catch up", "Options", "Courses", "Handover", "Calendar"), page) {
        page = it
    }
    if (courses.isNotEmpty()) Choices(courses, course) { course = if (course == it) "" else it }
    TextButton(
        onClick = {
            editing = ""
            page = "Edit"
        }
    ) {
        Text("Add class or assessment")
    }
    if (notice.isNotBlank()) DText(notice)
    moved?.let { (a, b, l) -> MovedPlan(a, b, l) { yes ->
        if (yes) { p.edit().apply { l.forEach { m -> m.to?.let { putString(m.block.id, m.block.copy(date = it.toLocalDate(), start = it.toLocalTime()).json()) } } }.apply(); rev++ }
        moved = null
    } }
    if (page == "Calendar") {
        TermCalendarPage(rows) { rev++ }
        return
    }
    if (rows.isEmpty()) {
        DText(
            "Record classes, assessments or readings. Add marks and weightings to divide your study time, and mark absences to build a catch-up list."
        )
        return
    }
    val pending = TermPlan.needed(items)
    @Composable
    fun line(e: Event) {
        if (e.kind == "Revision" && e.id.startsWith("term.event.prep."))
            DText("Reserved study time")
        DLink(
            e.label,
            buildList {
                    add("${e.date} · ${e.start} · ${e.minutes} min · ${e.kind} · ${e.status}")
                    if (e.remote) add("Remote")
                    else if (e.place.isNotBlank() || e.travel > 0)
                        add(
                            "${e.place} · leave ${e.depart.format(DateTimeFormatter.ofPattern("EEE HH:mm"))}"
                        )
                    if (e.unavailable) add("Outside facility hours")
                    if (e.resources.isNotBlank()) add("Bring · ${e.resources}")
                    if (e.preparation.isNotBlank()) add("Prepare · ${e.preparation}")
                    if (e.followup.isNotBlank()) add("After · ${e.followup}")
                    if (e.kind == "Oral") add("Partner · ${e.partner.ifBlank{"Still needed"}}")
                }
                .joinToString("\n"),
        ) {
            edit(e)
        }
    }
    when (page) {
        "Plan" -> {
            val budget =
                Dial("term.budget", "Study minutes", p.getInt("term.budget", 90), 5, 480, 5) {
                    p.edit().putInt("term.budget", it).apply()
                }
            val assessments = pending.filter { it.assessment }
            val allocation = TermPlan.allocate(assessments, budget)
            if (assessments.isNotEmpty()) {
                Text("Revision allocation", style = MaterialTheme.typography.titleMedium)
                DText(
                    "Each share uses assessment weight × the gap between the latest mark and 100%."
                )
                assessments.forEach { e ->
                    val n = allocation[e.id] ?: 0
                    DText("${e.label} · $n min")
                    Bar(n.toFloat() / budget)
                }
            }
            TermPlan.carry(pending).forEach { (date, g) ->
                DText(
                    "$date · campus transfer\n" +
                        g.joinToString("\n") {
                            it.place + " · " + it.resources.ifEmpty { "No materials" }
                        }
                )
            }
            var limit by rememberSaveable { mutableIntStateOf(12) }
            for (optional in listOf(false, true)) {
                val list = pending.filter { it.elective == optional }
                if (list.isNotEmpty()) {
                    Text(
                        if (optional) "Electives" else "Required",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    list.take(limit).forEach { line(it) }
                    if (list.size > limit)
                        TextButton(onClick = { limit += 12 }) { Text("Show more") }
                }
            }
            if (pending.isEmpty())
                DText("No outstanding commitments. Browse the record in Courses.")
        }
        "Catch up" -> {
            val joined = field("term.start", "Joining date · YYYY-MM-DD", 10, today.toString())
            val date = runCatching { LocalDate.parse(joined) }.getOrNull()
            if (date == null) {
                DText("Enter a valid joining date.")
                return
            }
            val work = TermPlan.catchUp(items, date)
            DText(
                "${work.size} missed or earlier items · ${work.sumOf{it.minutes}} minutes. Mark prior credit as External to remove it from this plan."
            )
            val cap = Dial("term.recover", "Target minutes per day", 45, 10, 180, 5) {}
            var spent = 0
            work.forEach { e ->
                val first = date.plusDays((spent / cap).toLong())
                spent += e.minutes
                val last = date.plusDays(((spent - 1) / cap).toLong())
                DText("$first" + if (last != first) " through $last" else "")
                line(e)
            }
            Text("Same topic, different dates", style = MaterialTheme.typography.titleMedium)
            TermPlan.overlap(rows).forEach { g ->
                DText(g.joinToString("\n") { "${it.date} · ${it.label}" })
            }
        }
        "Options" -> {
            DText("Preview changes without removing any saved commitments.")
            val options = rows.filter { it.elective }.map { it.course }.distinct()
            var dropped by rememberSaveable { mutableStateOf("") }
            Choices(options, dropped) { dropped = if (it == dropped) "" else it }
            val kept = rows.filterNot { it.elective && it.course == dropped }
            val remaining = TermPlan.needed(kept)
            val freed = TermPlan.needed(rows).sumOf { it.minutes } - remaining.sumOf { it.minutes }
            DText("$freed minutes freed · ${remaining.count{it.assessment}} assessments remaining")
            Text("If you miss a revision session", style = MaterialTheme.typography.titleMedium)
            remaining
                .filter { it.kind == "Revision" }
                .forEach { r ->
                    val affected = TermPlan.firstAffected(kept, r)
                    DText(
                        "${r.date} · ${r.label} → " +
                            (affected?.let { "${it.date} · ${it.kind}" }
                                ?: "No later assessment with that topic")
                    )
                }
            Text("Alternative assignments", style = MaterialTheme.typography.titleMedium)
            kept
                .filter { it.requirement.isNotBlank() }
                .groupBy { it.group }
                .values
                .forEach { g ->
                    val done = g.firstOrNull { it.completed }
                    DText(
                        g.first().requirement +
                            " · " +
                            (if (done == null) "Complete one" else "Met by " + done.topic)
                    )
                    g.forEach { line(it) }
                }
        }
        "Courses" -> {
            if (course.isBlank()) {
                DText("Select a course above to see its record and marking rules.")
                return
            }
            field("term.mark.$course", "Marking conventions", 1500)
            field("term.refs.$course", "Permitted reference material", 1500)
            val due = items.filter { it.date <= today && it.kind in listOf("Class", "Practical") }
            DText(
                "Expected by today · ${due.size} classes\nCovered · ${due.count{it.completed}}\nAbsent · ${due.count{it.status=="Absent"}}"
            )
            val reading = items.filter { it.kind == "Reading" }.sortedBy { it.order }
            if (reading.isNotEmpty()) {
                Text("Teacher’s reading order", style = MaterialTheme.typography.titleMedium)
                reading.forEach {
                    DText("${it.order}. ${it.topic}")
                    line(it)
                }
            }
            items.filter { it.kind != "Reading" }.forEach { line(it) }
        }
        "Handover" -> {
            DText("Local preview. Check the evidence before showing anyone.")
            TermPlan.handover(items).forEach { DText(it) }
        }
    }
}

@Composable
private fun EditEvent(
    old: Event,
    existing: Boolean,
    save: (Event) -> Unit,
    cancel: () -> Unit,
    remove: () -> Unit,
) {
    var course by rememberSaveable { mutableStateOf(old.course) }
    var topic by rememberSaveable { mutableStateOf(old.topic) }
    var kind by rememberSaveable { mutableStateOf(old.kind) }
    var date by rememberSaveable { mutableStateOf(old.date.toString()) }
    var time by rememberSaveable { mutableStateOf(old.start.toString()) }
    var duration by rememberSaveable { mutableStateOf(old.minutes.toString()) }
    var status by rememberSaveable { mutableStateOf(old.status) }
    var score by rememberSaveable { mutableStateOf(old.score.toString()) }
    var weight by rememberSaveable { mutableStateOf(old.weight.toString()) }
    var elective by rememberSaveable { mutableStateOf(old.elective) }
    var place by rememberSaveable { mutableStateOf(old.place) }
    var remote by rememberSaveable { mutableStateOf(old.remote) }
    var travel by rememberSaveable { mutableStateOf(old.travel.toString()) }
    var prep by rememberSaveable { mutableStateOf(old.preparation) }
    var follow by rememberSaveable { mutableStateOf(old.followup) }
    var materials by rememberSaveable { mutableStateOf(old.resources) }
    var evidence by rememberSaveable { mutableStateOf(old.evidence) }
    var partner by rememberSaveable { mutableStateOf(old.partner) }
    var group by rememberSaveable { mutableStateOf(old.requirement) }
    var order by rememberSaveable { mutableStateOf(old.order.toString()) }
    var opens by rememberSaveable { mutableStateOf(old.opens?.toString().orEmpty()) }
    var closes by rememberSaveable { mutableStateOf(old.closes?.toString().orEmpty()) }
    TextButton(onClick = cancel) { Text("Cancel") }
    DField("Course", course, 60) { course = it }
    DField("Topic or weekly objective", topic, 150) { topic = it }
    Choices(TermPlan.kinds, kind) { kind = it }
    DField("Date · YYYY-MM-DD", date, 10) { date = it }
    DField("Start · HH:MM", time, 5) { time = it }
    DField("Minutes", duration, 4) { duration = it }
    Choices(TermPlan.statuses, status) { status = it }
    SelectChip("Elective", elective) { elective = !elective }
    if (kind in listOf("Assessment", "Oral")) {
        DField("Assessment weight · 1–100", weight, 3) { weight = it }
        DField("Latest mark on this skill (%)", score, 3) { score = it }
        DField("Shared requirement · complete any one with this label", group, 100) { group = it }
    }
    if (kind == "Reading") DField("Teacher’s order", order, 4) { order = it }
    if (kind == "Oral") DField("Practice partner and agreed slot", partner) { partner = it }
    SelectChip("Remote attendance", remote) { remote = !remote }
    if (!remote) {
        DField("Campus or facility", place) { place = it }
        DField("Travel time in minutes", travel, 3) { travel = it }
        DField("Opens · optional HH:MM", opens, 5) { opens = it }
        DField("Closes · optional HH:MM", closes, 5) { closes = it }
    }
    DField("Materials needed", materials) { materials = it }
    DField("Preparation", prep) { prep = it }
    DField("Follow-up", follow) { follow = it }
    DField("Evidence or supporting document reference", evidence) { evidence = it }
    ProofFile(evidence) { evidence = it }
    val day = runCatching { LocalDate.parse(date) }.getOrNull()
    val start = TermPlan.time(time)
    val assessment = kind == "Oral" || kind == "Assessment"
    val problem =
        when {
            course.isBlank() || topic.isBlank() -> "Enter a course and topic."
            day == null || start == null || duration.toIntOrNull() !in 1..1440 ->
                "Check the date, start time and duration."
            assessment && (weight.toIntOrNull() !in 1..100 || score.toIntOrNull() !in 0..100) ->
                "Check the mark and weight."
            kind == "Reading" && order.toIntOrNull() !in 1..9999 -> "Give the reading a position."
            !remote &&
                (travel.toIntOrNull() !in 0..999 ||
                    listOf(opens, closes).any { it.isNotBlank() && TermPlan.time(it) == null }) ->
                "Check travel and opening hours."
            else -> ""
        }
    if (problem.isNotEmpty()) DText(problem)
    BigButton("Save to term plan", enabled = problem.isEmpty()) {
        save(
            old.copy(
                course = course.trim(),
                topic = topic.trim(),
                kind = kind,
                date = day!!,
                start = start!!,
                minutes = duration.toInt(),
                status = status,
                score = if (assessment) score.toInt() else 0,
                weight = if (assessment) weight.toInt() else 1,
                elective = elective,
                remote = remote,
                place = place,
                travel = travel.toIntOrNull() ?: 0,
                preparation = prep,
                followup = follow,
                resources = materials,
                evidence = evidence,
                partner = partner,
                requirement = if (assessment) group.trim() else "",
                order = order.toIntOrNull() ?: 1,
                opens = TermPlan.time(opens),
                closes = TermPlan.time(closes),
            )
        )
    }
    if (existing) {
        var confirm by remember { mutableStateOf(false) }
        TextButton(onClick = { if (confirm) remove() else confirm = true }) {
            Text(if (confirm) "Confirm removal" else "Remove entry")
        }
    }
}
