package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.KeyDates
import com.lockedin.morning.learn.Upkeep
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.format.DateTimeFormatter

/** A ring that fills as the job comes due, with a picture of the job inside. */
@Composable
private fun DueRing(part: Float, pic: Upkeep.Pic, color: Color, modifier: Modifier) {
    val fill by animateFloatAsState(part, tween(800), label = "due")
    val track = extra.stroke
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(modifier.semantics { contentDescription = "${(part * 100).toInt()} percent of the way to due" }) {
        val u = size.minDimension / 100f
        val ring = Stroke(10f * u, cap = StrokeCap.Round)
        val box = Size(88f * u, 88f * u)
        drawArc(track, 0f, 360f, false, Offset(6f * u, 6f * u), box, style = Stroke(10f * u))
        drawArc(color, -90f, 360f * fill, false, Offset(6f * u, 6f * u), box, style = ring)
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(ink, at(x1, y1), at(x2, y2), 4f * u, StrokeCap.Round)
        fun circle(x: Float, y: Float, r: Float) = drawCircle(ink, r * u, at(x, y), style = Stroke(4f * u))
        fun box(x: Float, y: Float, w: Float, h: Float) = drawRoundRect(ink, at(x, y), Size(w * u, h * u), CornerRadius(4f * u), style = Stroke(4f * u))
        when (pic) {
            Upkeep.Pic.Alarm -> { circle(50f, 50f, 19f); circle(50f, 50f, 6f); line(28f, 28f, 33f, 33f); line(72f, 28f, 67f, 33f) }
            Upkeep.Pic.Oil -> { box(30f, 44f, 30f, 22f); line(60f, 50f, 74f, 38f); line(38f, 44f, 38f, 34f); line(32f, 34f, 46f, 34f); drawCircle(color, 4f * u, at(74f, 52f)) }
            Upkeep.Pic.Tyre -> { circle(50f, 50f, 23f); circle(50f, 50f, 9f); line(50f, 27f, 50f, 41f); line(50f, 59f, 50f, 73f); line(27f, 50f, 41f, 50f); line(59f, 50f, 73f, 50f) }
            Upkeep.Pic.Filter -> { box(30f, 30f, 40f, 40f); for (x in listOf(40f, 50f, 60f)) line(x, 36f, x, 64f) }
            Upkeep.Pic.Gutter -> { line(26f, 46f, 50f, 28f); line(50f, 28f, 74f, 46f); line(26f, 54f, 74f, 54f); line(68f, 54f, 68f, 72f) }
            Upkeep.Pic.Washer -> { box(30f, 26f, 40f, 48f); circle(50f, 55f, 12f); drawCircle(ink, 3f * u, at(39f, 34f)) }
            Upkeep.Pic.Car -> { box(26f, 46f, 48f, 18f); line(34f, 46f, 40f, 34f); line(40f, 34f, 60f, 34f); line(60f, 34f, 66f, 46f); circle(36f, 67f, 5f); circle(64f, 67f, 5f) }
            Upkeep.Pic.Tool -> { line(34f, 68f, 56f, 46f); circle(62f, 38f, 11f); drawCircle(color, 4f * u, at(66f, 33f)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpkeepScreen(onBack: () -> Unit) = LifePage("Car and home", onBack) {
    rememberNow(60_000)
    val today = Time.todayDate()
    val jobs = Upkeep.sorted(watch { Upkeep.all() }, today)
    val notify = watch { App.settings.upkeepNotify }
    // Form: 0 = closed, -1 = new, else the job to edit.
    var form by rememberSaveable { mutableLongStateOf(0L) }
    var removing by rememberSaveable { mutableLongStateOf(0L) }
    var name by rememberSaveable { mutableStateOf("") }
    var every by rememberSaveable { mutableStateOf("") }
    var months by rememberSaveable { mutableStateOf(true) }
    var last by rememberSaveable { mutableStateOf("") }
    var icon by rememberSaveable { mutableStateOf(Upkeep.Pic.Tool) }
    var pick by remember { mutableStateOf(false) }

    if (form != 0L) {
        BackHandler { form = 0 }
        val day = Time.parse(last)
        DueRing(0.7f, icon, tone.Gold, Modifier.size(100.dp))
        PlanField(name, "Job") { name = it }
        NumberField(every, "Every how many") { every = it }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("Days", !months) { months = false }
            SelectChip("Months", months) { months = true }
        }
        GhostButton(day?.let { "Last done ${shortDay(it)}" } ?: "Last done: pick a date") { pick = true }
        SelectChip("Not sure", day == null) { last = "" }
        val n = every.toIntOrNull() ?: 0
        BigButton("Save", enabled = name.isNotBlank() && n in 1..Upkeep.MAX_EVERY) {
            Upkeep.change { if (form == -1L) Upkeep.add(it, name, n, months, day, icon, Time.now()) else Upkeep.edit(it, form, name, n, months, day) }
            form = 0
        }
        GhostButton("Cancel") { form = 0 }
        if (pick) PlanDay(day ?: today, today.minusYears(10), today, { pick = false }) { last = it.toString() }
        return@LifePage
    }

    fun start(id: Long, n: String, e: String, m: Boolean, l: String, p: Upkeep.Pic) { form = id; name = n; every = e; months = m; last = l; icon = p }

    if (jobs.isEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(Upkeep.Pic.Alarm to 0.3f, Upkeep.Pic.Car to 0.65f, Upkeep.Pic.Washer to 0.9f).forEach { (p, f) -> DueRing(f, p, tone.Gold, Modifier.size(84.dp)) }
        }
        Text("Small jobs stop big repairs. Pick one below to start.", color = extra.muted)
    }

    jobs.forEach { j ->
        val left = j.left(today)
        val color = when { left <= 0 -> tone.Rose; j.part(today) >= 0.75f -> tone.Gold; else -> tone.Mint }
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DueRing(j.part(today), j.pic, color, Modifier.size(76.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(j.name, style = MaterialTheme.typography.titleMedium)
                    Text(when {
                        j.doneOn(today) -> "Done today"
                        j.last.isEmpty() -> "Due now"
                        left < 0 -> "${-left} ${if (left == -1L) "day" else "days"} late"
                        left == 0L -> "Due today"
                        else -> "Due ${KeyDates.inWords(left)}"
                    }, style = MaterialTheme.typography.bodyMedium, color = color)
                    Text(Upkeep.every(j.every, j.months), style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    Text(if (j.history.isEmpty()) "Last done: not sure" else "Done: " + j.history.asReversed().take(4).joinToString(", ") {
                        Time.parse(it)?.format(DateTimeFormatter.ofPattern("d MMM yy")) ?: it
                    }, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
            FlowRow(Modifier.fillMaxWidth()) {
                if (j.doneOn(today)) TextButton(onClick = { Upkeep.change { Upkeep.undo(it, j.id, Time.todayDate()) } }) { Text("Undo") }
                else TextButton(onClick = { Upkeep.change { Upkeep.done(it, j.id, Time.todayDate()) } }) { Text("Done today") }
                TextButton(onClick = { start(j.id, j.name, j.every.toString(), j.months, j.last, j.pic) }) { Text("Edit") }
                TextButton(onClick = { removing = j.id }) { Text("Remove") }
            }
        }
    }

    if (jobs.size < Upkeep.MAX) {
        SectionTitle("Add a job")
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Upkeep.PRESETS.filter { p -> jobs.none { it.name.equals(p.name, ignoreCase = true) } }.forEach { p ->
                SelectChip(p.name, false) { start(-1L, p.name, p.every.toString(), p.months, "", p.pic) }
            }
        }
        BigButton("Add your own") { start(-1L, "", "1", true, "", Upkeep.Pic.Tool) }
    }
    if (jobs.isNotEmpty()) NoticeRow("Tell me when a job is due", "Once each time, never during a lock.", notify) { App.settings.upkeepNotify = it }

    jobs.firstOrNull { it.id == removing }?.let { j ->
        Confirm("Remove ${j.name}?", "Its history goes too.", "Remove", { removing = 0 }) { Upkeep.change { Upkeep.remove(it, j.id) } }
    }
}
