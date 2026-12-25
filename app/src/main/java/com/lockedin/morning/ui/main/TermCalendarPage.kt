package com.lockedin.morning.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.TermPlan.Unit as Event
import com.lockedin.morning.ui.theme.*
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun TermCalendarPage(rows: List<Event>, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = Workflows.local
    var importing by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }
    var review by remember { mutableStateOf<TermCalendar.Import?>(null) }
    val pick =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                scope.launch {
                    importing = true
                    review =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    requireNotNull(ctx.contentResolver.openInputStream(uri))
                                        .bufferedReader()
                                        .use { r ->
                                            val body = StringBuilder()
                                            val buf = CharArray(8192)
                                            while (true) {
                                                val n = r.read(buf)
                                                if (n < 0) break
                                                require(body.length + n <= 2000000)
                                                body.append(buf, 0, n)
                                            }
                                            TermCalendar.parse(body.toString(), Time.zone())
                                        }
                                }
                                .getOrNull()
                        }
                    report =
                        if (review == null)
                            "Could not read that calendar. Use a small iCalendar file."
                        else ""
                    importing = false
                }
        }
    DText(
        "Import individual events from an .ics file. All-day entries are treated as holidays and start deselected. Recurring and multi-day events are skipped. Existing records are kept. This only changes the term plan."
    )
    TextButton(
        enabled = !importing,
        onClick = {
            pick.launch(arrayOf("text/calendar", "application/ics", "application/octet-stream"))
        },
    ) {
        Text(if (importing) "Reading…" else "Preview term calendar")
    }
    if (report.isNotBlank()) DText(report)
    review?.let { r ->
        val fresh =
            remember(r, rows) {
                val ids = rows.map { it.id }.toSet()
                r.events.filter { it.id !in ids }
            }
        var selected by
            remember(r) {
                mutableStateOf(fresh.filter { it.kind != "Holiday" }.map { it.id }.toSet())
            }
        var limit by remember { mutableIntStateOf(20) }
        DText(
            "${r.skipped} skipped · ${r.events.size-fresh.size} already saved · ${fresh.size} available"
        )
        fresh
            .sortedByDescending { it.kind == "Holiday" }
            .take(limit)
            .forEach { event ->
                SelectChip("${event.date} · ${event.kind} · ${event.topic}", event.id in selected) {
                    selected =
                        if (event.id in selected) selected - event.id else selected + event.id
                }
            }
        if (limit < fresh.size) TextButton(onClick = { limit += 25 }) { Text("See more") }
        BigButton("Save ${selected.size} selected entries", enabled = selected.isNotEmpty()) {
            val edit = p.edit()
            fresh.filter { it.id in selected }.forEach { edit.putString(it.id, it.json()) }
            edit.apply()
            review = null
            report = "Calendar saved. Select Imported to edit the entries."
            refresh()
        }
        TextButton(onClick = { review = null }) { Text("Discard preview") }
        return
    }
    val now = Instant.ofEpochMilli(Time.now()).atZone(Time.zone()).toLocalDateTime()
    val assessments = TermPlan.needed(rows).filter { it.assessment && it.begins > now }
    Text("Reserve preparation time", style = MaterialTheme.typography.titleMedium)
    DText(
        "Pick an upcoming assessment. Search the preceding 14 days between 7 am and 10 pm, avoiding the commitments and travel in your term plan."
    )
    var id by rememberSaveable { mutableStateOf("") }
    assessments.forEach { e -> SelectChip("${e.date} · ${e.label}", id == e.id) { id = e.id } }
    val assessment = assessments.find { it.id == id } ?: return
    val minutes = Dial("term.preparation", "Uninterrupted minutes", 30, 5, 180, 5) {}
    val oral = assessment.kind == "Oral"
    val partner =
        if (oral) {
            if (assessment.partner.isBlank()) {
                DText("Edit the oral assessment and add a partner first.")
                return
            }
            val a = field("avail.start.$id", "Partner available from · YYYY-MM-DD HH:MM", 16)
            val b = field("avail.end.$id", "Until · YYYY-MM-DD HH:MM", 16)
            runCatching {
                    LocalDateTime.parse(a.replace(' ', 'T')) to
                        LocalDateTime.parse(b.replace(' ', 'T'))
                }
                .getOrNull() ?: return
        } else null
    val rid = "term.event.prep." + id.removePrefix("term.event.")
    val previous = rows.find { it.id == rid }
    val start =
        TermCalendar.slot(now, assessment.depart, minutes, rows.filterNot { it.id == rid }, partner)
    previous?.let { DText("Existing block · ${it.begins} for ${it.minutes} minutes") }
    if (start == null) {
        DText("No uninterrupted time found. Try a shorter session or change availability.")
        return
    }
    val reservation = TermCalendar.reserve(assessment, start, minutes)
    DText(
        "${reservation.preparation}\n${start.toLocalDate()} · ${start.toLocalTime()} – ${reservation.end.toLocalTime()}"
    )
    BigButton(if (previous == null) "Reserve in term plan" else "Replace this preparation block") {
        p.edit().putString(reservation.id, reservation.json()).apply()
        refresh()
        id = ""
        report = "Saved ${reservation.preparation} on ${reservation.date}."
    }
}
