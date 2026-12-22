package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.ui.text.*
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.Manifest
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.core.PhoneCalendar
import com.lockedin.morning.learn.ExamDays
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Timetable
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** One day as a bar from the start to the end of your study time: grey = busy, a colour = study. */
@Composable
private fun DayBar(from: Int, to: Int, busy: List<Pair<Int, Int>>, classes: List<Pair<Int, Int>>, study: List<Pair<IntRange, Color>>, modifier: Modifier = Modifier) {
    val free = extra.cardHigh; val grey = extra.muted.copy(alpha = 0.55f); val school = extra.muted.copy(alpha = 0.30f)
    Canvas(modifier.fillMaxWidth().height(26.dp).clip(RoundedCornerShape(8.dp))) {
        drawRect(free)
        val span = (to - from).coerceAtLeast(1).toFloat()
        fun part(a: Int, b: Int, c: Color, inset: Float) { val x = ((a - from) / span).coerceIn(0f, 1f) * size.width; val y = ((b - from) / span).coerceIn(0f, 1f) * size.width; if (y > x) drawRoundRect(c, Offset(x + 1f, inset), Size((y - x - 2f).coerceAtLeast(2f), size.height - inset * 2), CornerRadius(5.dp.toPx())) }
        classes.forEach { (a, b) -> part(a, b, school, 0f) }
        busy.forEach { (a, b) -> part(a, b, grey, 0f) }
        study.forEach { (r, c) -> part(r.first, r.last, c, 0f) }
        // A small mark for each hour.
        var h = (from / 60 + 1) * 60
        while (h < to) { val x = (h - from) / span * size.width; drawLine(Color(0x33808A9C), Offset(x, size.height * 0.78f), Offset(x, size.height), 1.dp.toPx()); h += 60 }
    }
}

private fun hours(min: Int) = if (min < 60) "$min min" else if (min % 60 == 0) "${min / 60} h" else "${min / 60} h ${min % 60} min"
private fun name(d: LocalDate, today: LocalDate) = when (d) { today -> "Today"; today.plusDays(1) -> "Tomorrow"; else -> "${d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}" }

/** The free hours of your calendar until each exam, with the study blocks in them. */
@Composable
fun CalendarPlanScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Plan until the exam", onBack) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = App.settings
    var allowed by remember { mutableStateOf(PhoneCalendar.allowed(ctx)) }
    var round by remember { mutableStateOf(0) }
    val on = watch { s.calOn } && allowed
    val events by PhoneCalendar.events.collectAsState()
    val off = watch { s.calOff }
    LaunchedEffect(on, off, round) { withContext(Dispatchers.IO) { PhoneCalendar.load(ctx) } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = PhoneCalendar.allowed(ctx); round++ }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        allowed = ok; if (ok) s.calOn = true else Toast.makeText(ctx, "The calendar is not allowed. You can allow it in the phone settings of LockedIn.", Toast.LENGTH_LONG).show()
    }

    val today = Time.todayDate()
    val now = Time.minuteOfDay() / 5 * 5
    val exams = watch { Exams.coming() }
    val classes = watch { Timetable.all() }
    val from = watch { s.planFrom }; val to = watch { s.planTo }; val most = watch { s.planMost }; val each = watch { s.calEach }
    val span = ((exams.maxOfOrNull { it.daysLeft(today) } ?: 7).coerceIn(7, 42))
    fun lessons(d: LocalDate) = classes.filter { it.on(d.dayOfWeek.value - 1) }.map { it.start to it.end }
    fun busy(d: LocalDate) = if (on) events[d].orEmpty().map { it.start to it.end } else emptyList()
    val out = remember(exams, classes, events, on, from, to, most, each, now, today) {
        ExamDays.plan((0 until span).map { today.plusDays(it.toLong()) }.map { ExamDays.Day(it, busy(it) + lessons(it)) }, exams.map { ExamDays.job(it, each) }, from, to, most, today, now)
    }
    val paint = listOf(tone.Gold, tone.Sky, tone.Mint, tone.Rose, tone.Iris)
    fun color(key: String) = paint[exams.indexOfFirst { it.key == key }.coerceAtLeast(0) % paint.size]

    if (!on) AppCard(Modifier.fillMaxWidth()) {
        Text("Your appointments count too", style = MaterialTheme.typography.titleLarge)
        Text("Football at 5, dinner at 7: the app reads your phone calendar and puts study only in the free hours. The events stay on your phone.", color = extra.muted, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        DayBar(960, 1260, listOf(1020 to 1095, 1140 to 1185), emptyList(), listOf((965..1010) to tone.Gold, (1105..1135) to tone.Sky, (1195..1240) to tone.Gold))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) { listOf("4pm", "Football", "Dinner", "9pm").forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = extra.muted) } }
        BigButton("Read my calendar", Modifier.padding(top = 12.dp)) { if (allowed) s.calOn = true else ask.launch(Manifest.permission.READ_CALENDAR) }
    }

    if (exams.isEmpty()) AppCard(Modifier.fillMaxWidth()) {
        Text("Add an exam first", style = MaterialTheme.typography.titleMedium)
        Text("Then you see the free hours before it, and the app puts its chapters in them.", color = extra.muted, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
        BigButton("Add an exam", height = 48.dp) { onOpen("exam") }
    } else {
        SectionTitle("Until each exam")
        exams.take(8).forEach { e ->
            val mine = out.blocks.filter { it.key == e.key }
            val room = out.free.filterKeys { it < e.day }.values.sum()
            AppCard(Modifier.fillMaxWidth(), onClick = { onOpen("exam/${e.id}") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val c = color(e.key)
                    Canvas(Modifier.size(14.dp)) { drawRoundRect(c, cornerRadius = CornerRadius(4.dp.toPx())) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.title, style = MaterialTheme.typography.titleMedium)
                        Text("${Exams.inDays(e.daysLeft(today)).replaceFirstChar { it.uppercase() }}. ${hours(room)} free before it, ${hours(mine.sumOf { it.min })} of study in ${mine.size} blocks.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                        out.short[e.key]?.let { Text("${hours(it)} do not fit. Raise the minutes for each day, or make the time for one chapter shorter.", style = MaterialTheme.typography.bodySmall, color = tone.Rose, modifier = Modifier.padding(top = 4.dp)) }
                    }
                }
            }
        }
    }

    SectionTitle("Day by day")
    var all by rememberSaveable { mutableStateOf(false) }
    val shown = (0 until span).map { today.plusDays(it.toLong()) }.let { if (all) it else it.take(8) }
    AppCard(Modifier.fillMaxWidth()) {
        shown.forEachIndexed { i, d ->
            val l = out.blocks.filter { it.day == d }
            val f = out.free[d] ?: 0
            Column(Modifier.padding(top = if (i == 0) 0.dp else 16.dp).semantics(true) {}) {
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name(d, today), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    val ex = exams.filter { it.day == d }
                    if (ex.isNotEmpty()) Text("${Exams.EMOJI} ${ex.joinToString(", ") { it.title }}", style = MaterialTheme.typography.labelLarge, color = tone.Rose)
                    else Text(if (f < 15) "No free time" else "${hours(f)} free", style = MaterialTheme.typography.labelMedium, color = extra.muted)
                }
                DayBar(from, to, busy(d), lessons(d), l.map { (it.start..it.end) to color(it.key) })
                l.forEach { b -> Text("${Time.hhmm(b.start)}  ${b.name}: ${b.what}, ${b.min} min", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
                val ev = if (on) events[d].orEmpty().filter { it.end > from && it.start < to } else emptyList()
                if (ev.isNotEmpty()) Text(ev.joinToString(", ") { "${it.title} ${Time.hhmm(it.start)}" }, style = MaterialTheme.typography.bodySmall, color = extra.muted, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (span > 8) TextButton(onClick = { all = !all }, Modifier.padding(top = 8.dp)) { Text(if (all) "Show less" else "Show all $span days") }
    }

    val cals = remember(on, round) { if (on) PhoneCalendar.calendars(ctx) else emptyList() }
    var pick by remember { mutableStateOf(false) }
    val written = watch { s.calMine }.split(",").count { it.isNotEmpty() }
    fun put(cal: Long) { scope.launch { val n = PhoneCalendar.put(ctx, cal, out.blocks); Toast.makeText(ctx, if (n == 0) "This calendar did not take the blocks. Choose another one." else if (n == 1) "1 block is in your calendar." else "$n blocks are in your calendar.", Toast.LENGTH_LONG).show() } }
    fun choose() { val w = cals.filter { it.write }; if (w.size == 1) put(w[0].id) else if (w.isEmpty()) Toast.makeText(ctx, "There is no calendar on this phone that the app can write in.", Toast.LENGTH_LONG).show() else pick = true }
    val askWrite = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) choose() }
    if (on && out.blocks.isNotEmpty()) {
        BigButton(if (written > 0) "Put the new plan in my calendar" else "Put them in my calendar") { if (PhoneCalendar.mayWrite(ctx)) choose() else askWrite.launch(Manifest.permission.WRITE_CALENDAR) }
        Text("Each block becomes an event, so your calendar app reminds you. The app changes only its own events.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    }
    if (written > 0 && PhoneCalendar.mayWrite(ctx)) GhostButton("Remove the study blocks") { scope.launch { val n = PhoneCalendar.clear(ctx); Toast.makeText(ctx, if (n == 1) "1 block removed." else "$n blocks removed.", Toast.LENGTH_SHORT).show() } }
    if (pick) AlertDialog(onDismissRequest = { pick = false }, title = { Text("In which calendar?") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { cals.filter { it.write }.take(12).forEach { c -> SelectChip(c.name, false, Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp)) { pick = false; put(c.id) } } }
    }, confirmButton = {}, dismissButton = { TextButton(onClick = { pick = false }) { Text("Cancel") } })

    SectionTitle("How the plan works")
    AppCard(Modifier.fillMaxWidth()) {
        IntSlider("Time for one chapter", each, 15..120, step = 15, format = { hours(it) }) { s.calEach = it }
        IntSlider("At most each day", most, 30..300, step = 15, format = { hours(it) }) { s.planMost = it }
    }
    Group { LineRow(Icons.Rounded.Schedule, "Study between ${Time.hhmm(from)} and ${Time.hhmm(to)}", "Change it on the Timetable page", onClick = { onOpen("timetable") }, end = { More() }) }
    if (on) {
        if (cals.isNotEmpty()) Group {
            cals.forEachIndexed { i, c ->
                if (i > 0) GroupLine()
                fun flip() { val k = c.id.toString(); s.calOff = if (k in s.calOff) s.calOff - k else s.calOff + k }
                LineRow(null, c.name, c.account.takeIf { it != c.name }, onClick = ::flip, lead = { Canvas(Modifier.size(14.dp)) { drawCircle(Color(c.color or 0xFF000000.toInt())) } }, end = { Switch(c.id.toString() !in off, { flip() }) })
            }
        } else Text("There is no calendar on this phone yet.", color = extra.muted)
        GhostButton("Stop reading my calendar") { s.calOn = false }
    }
}
