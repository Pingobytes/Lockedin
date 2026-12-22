package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.DatePicker
import com.lockedin.morning.ui.theme.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.AngleMath
import com.lockedin.morning.learn.GraphMath
import com.lockedin.morning.learn.Picks
import com.lockedin.morning.learn.WeekMath
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DayStyle
import java.util.Locale
import java.util.Random
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

// ---------- Angle finder

private const val ARM = 0.40f

@Composable
internal fun ColumnScope.ProtractorTool() {
    var a1 by rememberSaveable { mutableFloatStateOf(0f) }
    var a2 by rememberSaveable { mutableFloatStateOf(60f) }
    val diff = AngleMath.between(a1.toDouble(), a2.toDouble())
    val ink = MaterialTheme.colorScheme.onSurface; val sky = tone.Sky; val gold = tone.Gold; val line = extra.stroke

    Text("${GraphFmt.one(diff)}°", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
    Text("${"%.3f".format(Locale.US, AngleMath.radians(diff))} radians", color = extra.muted)
    Canvas(Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(extra.card)
        .semantics { contentDescription = "Angle finder. The angle is ${GraphFmt.one(diff)} degrees." }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val c = Offset(size.width / 2f, size.height / 2f)
                val len = size.width * ARM
                fun tip(a: Float) = Offset(c.x + len * cos(Math.toRadians(a.toDouble())).toFloat(), c.y - len * sin(Math.toRadians(a.toDouble())).toFloat())
                val first = (tip(a1) - down.position).getDistance() <= (tip(a2) - down.position).getDistance()
                fun move(p: Offset) {
                    if (hypot(p.x - c.x, p.y - c.y) < 8f) return
                    val a = AngleMath.of(c.x.toDouble(), c.y.toDouble(), p.x.toDouble(), p.y.toDouble()).toFloat()
                    if (first) a1 = a else a2 = a
                }
                move(down.position)
                drag(down.id) { change -> move(change.position); change.consume() }
            }
        }) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val ring = size.width * 0.46f; val len = size.width * ARM
        drawCircle(line, ring, c, style = Stroke(2.dp.toPx()))
        for (i in 0 until 24) {
            val r = Math.toRadians(i * 15.0); val long = i % 6 == 0; val mid = i % 3 == 0
            val inner = ring - (if (long) 16.dp.toPx() else if (mid) 11.dp.toPx() else 7.dp.toPx())
            drawLine(line, Offset(c.x + inner * cos(r).toFloat(), c.y - inner * sin(r).toFloat()), Offset(c.x + ring * cos(r).toFloat(), c.y - ring * sin(r).toFloat()), 2.dp.toPx())
        }
        // The shaded part: from arm 1, counter-clockwise, to arm 2. Compose angles run clockwise.
        val r = size.width * 0.18f
        drawArc(sky.copy(alpha = 0.25f), -(a1 + diff.toFloat()), diff.toFloat(), true, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r))
        drawArc(sky, -(a1 + diff.toFloat()), diff.toFloat(), false, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(3.dp.toPx()))
        for ((a, col) in listOf(a1 to ink, a2 to gold)) {
            val rad = Math.toRadians(a.toDouble())
            val t = Offset(c.x + len * cos(rad).toFloat(), c.y - len * sin(rad).toFloat())
            drawLine(col, c, t, 4.dp.toPx(), StrokeCap.Round)
            drawCircle(col, 12.dp.toPx(), t); drawCircle(Color.White.copy(alpha = 0.6f), 4.dp.toPx(), t)
        }
        drawCircle(ink, 6.dp.toPx(), c)
    }
    PhoneNote("Drag the end of an arm. The dark arm is arm 1. The gold arm is arm 2. The angle turns from arm 1 to arm 2, against the clock.")
    BigButton("Snap to 15° steps", color = tone.Sky) {
        a2 = AngleMath.norm(a1 + AngleMath.snap(diff)).toFloat()
    }
    GhostButton("Reset the arms") { a1 = 0f; a2 = 60f }
}

// ---------- Graph paper

private val POINT_FMT = { x: Double, y: Double -> "(${GraphMath.fmt(x)}, ${GraphMath.fmt(y)})" }

@Composable
internal fun ColumnScope.GridTool() {
    val density = LocalDensity.current.density
    val tm = rememberTextMeasurer()
    val labelSize = fixedSp(10.dp)
    var scale by remember { mutableFloatStateOf(0f) } // pixels for one unit
    var origin by remember { mutableStateOf(Offset.Zero) } // where (0, 0) is on the canvas
    var box by remember { mutableStateOf(IntSize.Zero) }
    val points = remember { mutableStateListOf<Pair<Double, Double>>() }
    val ink = MaterialTheme.colorScheme.onSurface; val muted = extra.muted; val line = extra.stroke; val gold = tone.Gold; val sky = tone.Sky

    Canvas(Modifier.fillMaxWidth().height(380.dp).clip(RoundedCornerShape(16.dp)).background(extra.card).border(1.dp, line, RoundedCornerShape(16.dp))
        .onSizeChanged {
            box = it
            if (scale == 0f) { scale = 40f * density; origin = Offset(it.width / 2f, it.height / 2f) }
        }
        .semantics { contentDescription = "Graph paper. ${points.size} points." }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                var moved = 0f; var multi = false
                val slop = viewConfiguration.touchSlop
                while (true) {
                    val e = awaitPointerEvent()
                    val down2 = e.changes.filter { it.pressed }
                    if (down2.size >= 2) {
                        multi = true
                        val z = e.calculateZoom(); val pan = e.calculatePan(); val mid = e.calculateCentroid()
                        val next = (scale * z).coerceIn(8f * density, 400f * density)
                        val k = next / scale
                        origin = Offset(mid.x + (origin.x - mid.x) * k + pan.x, mid.y + (origin.y - mid.y) * k + pan.y)
                        scale = next
                    } else if (down2.size == 1) {
                        val pan = e.calculatePan()
                        moved += pan.getDistance()
                        if (moved > slop) { multi = multi; origin += pan }
                    }
                    e.changes.forEach { it.consume() }
                    if (down2.isEmpty()) {
                        if (!multi && moved <= slop) {
                            val step = GraphMath.niceStep(48f * density / scale.toDouble()) / 2
                            val x = GraphMath.snap((down.position.x - origin.x) / scale.toDouble(), step)
                            val y = GraphMath.snap(-(down.position.y - origin.y) / scale.toDouble(), step)
                            points.add(x to y)
                            if (points.size > 30) points.removeAt(0)
                        }
                        break
                    }
                }
            }
        }) {
        if (scale == 0f) return@Canvas
        val w = size.width; val h = size.height
        val step = GraphMath.niceStep(48.dp.toPx() / scale.toDouble())
        val xMin = (0f - origin.x) / scale; val xMax = (w - origin.x) / scale
        val yMax = origin.y / scale; val yMin = (origin.y - h) / scale
        fun sx(x: Double) = origin.x + (x * scale).toFloat()
        fun sy(y: Double) = origin.y - (y * scale).toFloat()
        val style = TextStyle(color = muted, fontSize = labelSize)
        fun label(t: String, o: Offset, st: TextStyle) { if (o.x >= 0f && o.y >= 0f && o.x < w - 8f && o.y < h - 8f) drawText(tm, t, o, st) }
        val axisY = origin.y.coerceIn(4.dp.toPx(), h - 16.dp.toPx())
        val axisX = origin.x.coerceIn(4.dp.toPx(), w - 28.dp.toPx())
        for (i in floor(xMin / step).toInt()..ceil(xMax / step).toInt()) {
            val x = i * step; val px = sx(x)
            drawLine(if (i == 0) ink else line, Offset(px, 0f), Offset(px, h), if (i == 0) 2.dp.toPx() else 1.dp.toPx())
            if (i != 0) label( GraphMath.fmt(x), Offset(px + 2.dp.toPx(), axisY + 2.dp.toPx()), style)
        }
        for (i in floor(yMin / step).toInt()..ceil(yMax / step).toInt()) {
            val y = i * step; val py = sy(y)
            drawLine(if (i == 0) ink else line, Offset(0f, py), Offset(w, py), if (i == 0) 2.dp.toPx() else 1.dp.toPx())
            if (i != 0) label( GraphMath.fmt(y), Offset(axisX + 3.dp.toPx(), py - 13.dp.toPx()), style)
        }
        label( "0", Offset(sx(0.0) + 2.dp.toPx(), sy(0.0) + 2.dp.toPx()), style)
        for (i in 1 until points.size) drawLine(sky.copy(alpha = 0.7f), Offset(sx(points[i - 1].first), sy(points[i - 1].second)),
            Offset(sx(points[i].first), sy(points[i].second)), 2.dp.toPx(), StrokeCap.Round)
        points.forEachIndexed { i, p ->
            val last = i >= points.size - 2
            drawCircle(if (last) gold else sky, 6.dp.toPx(), Offset(sx(p.first), sy(p.second)))
            drawCircle(ink, 6.dp.toPx(), Offset(sx(p.first), sy(p.second)), style = Stroke(1.5f.dp.toPx()))
        }
    }
    val n = points.size
    if (n == 0) Text("Tap the paper to add a point.", style = MaterialTheme.typography.bodyLarge)
    else {
        val b = points[n - 1]
        Text("Last point: ${POINT_FMT(b.first, b.second)}", style = MaterialTheme.typography.titleMedium)
        if (n >= 2) {
            val a = points[n - 2]
            Text("Point before it: ${POINT_FMT(a.first, a.second)}")
            Text("Distance: ${GraphMath.fmt(GraphMath.distance(a.first, a.second, b.first, b.second))}", style = MaterialTheme.typography.titleMedium)
            val m = GraphMath.midpoint(a.first, a.second, b.first, b.second)
            Text("Midpoint: ${POINT_FMT(m.first, m.second)}")
        }
    }
    PhoneNote("Tap to add a point. Drag to move the paper. Pinch with two fingers to zoom. Points snap to half a square. Distance is in squares of the grid.")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton("Clear", Modifier.weight(1f)) { points.clear() }
        GhostButton("Centre the view", Modifier.weight(1f)) { scale = 40f * density; origin = Offset(box.width / 2f, box.height / 2f) }
    }
}

// ---------- Week numbers and calendar

private val LONG_DATE = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDate(label: String, date: LocalDate, set: (LocalDate) -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth(), onClick = { open = true }) {
        Text(label, color = extra.muted)
        Text(LONG_DATE.format(date), style = MaterialTheme.typography.titleMedium)
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog({ open = false }, confirmButton = {
            TextButton({
                state.selectedDateMillis?.let { set(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                open = false
            }) { Text("OK") }
        }, dismissButton = { TextButton({ open = false }) { Text("Cancel") } }) { DatePicker(state) }
    }
}

@Composable
private fun Stat(big: String, small: String, modifier: Modifier) = AppCard(modifier) {
    Text(big, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(small, style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

@Composable
internal fun ColumnScope.WeekNumbersTool() {
    val today = remember { LocalDate.now() }
    var picked by rememberSaveable { mutableStateOf(today.toString()) }
    val date = remember(picked) { runCatching { LocalDate.parse(picked) }.getOrDefault(today) }

    Text(LONG_DATE.format(today), style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("${WeekMath.isoWeek(today)}", "ISO week", Modifier.weight(1f))
        Stat("${WeekMath.dayOfYear(today)}", "Day of the year", Modifier.weight(1f))
        Stat("${WeekMath.daysLeft(today)}", "Days left", Modifier.weight(1f))
    }
    PhoneNote("ISO weeks start on Monday. Week 1 is the week with the first Thursday of the year.")

    SectionTitle("Pick a date")
    PickDate("Date", date) { picked = it.toString() }
    AppCard(Modifier.fillMaxWidth()) {
        Text(WeekMath.text(date), style = MaterialTheme.typography.titleLarge)
        Text("Day ${WeekMath.dayOfYear(date)} of ${date.lengthOfYear()}, ${WeekMath.daysLeft(date)} days left in ${date.year}", color = extra.muted)
    }
    if (picked != today.toString()) GhostButton("Back to today") { picked = today.toString() }

    SectionTitle("Weeks at the start of each month, ${date.year}")
    val starts = WeekMath.monthStarts(date.year)
    AppCard(Modifier.fillMaxWidth()) {
        for (m in 1..12) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(java.time.Month.of(m).getDisplayName(DayStyle.FULL, Locale.getDefault()) + " 1")
            Text("Week ${starts[m - 1]}", fontWeight = FontWeight.Bold)
        }
    }
    PhoneNote("A week number of 52 or 53 in January means the day is still in the last week of the year before.")
}

@Composable
private fun MonthBox(year: Int, month: Int, mondayFirst: Boolean, today: LocalDate, chosen: LocalDate?, modifier: Modifier, pick: (LocalDate) -> Unit) {
    val cell = fixedSp(11.dp)
    val ink = MaterialTheme.colorScheme.onSurface
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(extra.card).padding(6.dp)) {
        Text(java.time.Month.of(month).getDisplayName(DayStyle.FULL, Locale.getDefault()), Modifier.padding(start = 2.dp, bottom = 3.dp),
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth()) {
            for (d in WeekMath.weekdays(mondayFirst)) Text(DayOfWeek.of(d).getDisplayName(DayStyle.NARROW, Locale.getDefault()), Modifier.weight(1f),
                fontSize = cell, color = extra.muted, textAlign = TextAlign.Center)
        }
        for (week in WeekMath.month(year, month, mondayFirst)) Row(Modifier.fillMaxWidth()) {
            for (day in week) {
                if (day == null) { Box(Modifier.weight(1f).height(24.dp)); continue }
                val date = LocalDate.of(year, month, day)
                val isToday = date == today; val isChosen = date == chosen
                Box(Modifier.weight(1f).height(24.dp).padding(1.dp).clip(CircleShape)
                    .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .then(if (isChosen) Modifier.border(BorderStroke(2.dp, tone.Gold), CircleShape) else Modifier)
                    .clickable(onClickLabel = "Show ${LONG_DATE.format(date)}") { pick(date) }
                    .semantics { contentDescription = LONG_DATE.format(date) + if (isToday) ", today" else "" },
                    contentAlignment = Alignment.Center) {
                    Text("$day", fontSize = cell, color = if (isToday) MaterialTheme.colorScheme.onPrimary else ink,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.CalendarTool() {
    val today = remember { LocalDate.now() }
    val start = watch { App.settings.toolWeekStart }
    val mondayFirst = start != 1
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    var chosen by rememberSaveable { mutableStateOf("") }
    val date = remember(chosen) { runCatching { LocalDate.parse(chosen) }.getOrNull() }
    fun go(by: Int) { year = (year + by).coerceIn(1900, 2200); chosen = "" }

    Chips(listOf("Week starts Monday", "Week starts Sunday"), if (mondayFirst) 0 else 1) { App.settings.toolWeekStart = it }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton({ go(-1) }, enabled = year > 1900) { Icon(Icons.Rounded.ChevronLeft, "Previous year") }
        Text("$year", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        FilledTonalIconButton({ go(1) }, enabled = year < 2200) { Icon(Icons.Rounded.ChevronRight, "Next year") }
    }
    if (year != today.year) GhostButton("Back to ${today.year}") { year = today.year; chosen = "" }
    if (date != null) AppCard(Modifier.fillMaxWidth()) {
        Text(LONG_DATE.format(date), style = MaterialTheme.typography.titleMedium)
        Text("Day ${WeekMath.dayOfYear(date)} of ${date.lengthOfYear()}. ${WeekMath.text(date)}.", color = extra.muted)
    } else Text("Tap a date to see its weekday and day of the year.", color = extra.muted)

    var dragX by remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(Modifier.fillMaxWidth().pointerInput(Unit) {
        detectHorizontalDragGestures(onDragStart = { dragX = 0f }, onDragEnd = {
            if (dragX < -120f) go(1) else if (dragX > 120f) go(-1)
        }) { change, dx -> dragX += dx; change.consume() }
    }) {
        val cols = if (maxWidth >= 600.dp) 3 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in 0 until 12 / cols) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (c in 0 until cols) MonthBox(year, row * cols + c + 1, mondayFirst, today, date, Modifier.weight(1f)) { chosen = it.toString() }
            }
        }
    }
    PhoneNote("Swipe left or right on the calendar, or use the arrows, to change the year.")
}

// ---------- Random numbers

private fun digits(s: String) = s.filterIndexed { i, ch -> ch.isDigit() || (i == 0 && ch == '-') }.take(8)

@Composable
private fun NumberField(value: String, label: String, modifier: Modifier, set: (String) -> Unit) =
    OutlinedTextField(value, { set(digits(it)) }, modifier, singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))

@Composable
internal fun ColumnScope.RandomTool() {
    val rnd = remember { Random() }
    var minText by rememberSaveable { mutableStateOf("1") }
    var maxText by rememberSaveable { mutableStateOf("100") }
    var countText by rememberSaveable { mutableStateOf("1") }
    var noRepeat by rememberSaveable { mutableStateOf(true) }
    var result by remember { mutableStateOf(emptyList<Int>()) }
    var note by remember { mutableStateOf("") }
    var pickN by rememberSaveable { mutableIntStateOf(6) }
    var pickM by rememberSaveable { mutableIntStateOf(49) }
    var lotto by remember { mutableStateOf(emptyList<Int>()) }
    var deck by remember { mutableStateOf(emptyList<String>()) }
    var drawn by remember { mutableStateOf(emptyList<String>()) }
    var showDeck by rememberSaveable { mutableStateOf(false) }

    SectionTitle("Random numbers")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(minText, "Min", Modifier.weight(1f)) { minText = it }
        NumberField(maxText, "Max", Modifier.weight(1f)) { maxText = it }
        NumberField(countText, "Count", Modifier.weight(1f)) { countText = it }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("No repeats", Modifier.weight(1f))
        Switch(noRepeat, { noRepeat = it }, Modifier.semantics { contentDescription = "No repeats" })
    }
    BigButton("Make numbers", color = tone.Sky) {
        val lo = minText.toIntOrNull(); val hi = maxText.toIntOrNull(); val n = countText.toIntOrNull() ?: 1
        when {
            lo == null || hi == null -> { note = "Type a whole number in Min and in Max."; result = emptyList() }
            lo > hi -> { note = "Min must not be more than Max."; result = emptyList() }
            lo < -Picks.LIMIT || hi > Picks.LIMIT -> { note = "Use numbers from -${Picks.LIMIT} to ${Picks.LIMIT}."; result = emptyList() }
            else -> {
                val k = n.coerceIn(1, Picks.MAX_COUNT)
                val size = Picks.size(lo, hi)
                result = Picks.numbers(lo, hi, k, noRepeat, rnd)
                note = when {
                    n > Picks.MAX_COUNT -> "The most you can ask for is ${Picks.MAX_COUNT}."
                    noRepeat && k > size -> "Only $size different numbers fit between $lo and $hi."
                    else -> ""
                }
            }
        }
    }
    if (note.isNotEmpty()) PhoneNote(note, extra.warning)
    if (result.isNotEmpty()) AppCard(Modifier.fillMaxWidth()) {
        Text(result.joinToString(", "), Modifier.fillMaxWidth(), style = if (result.size == 1) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }

    SectionTitle("Lottery-style pick")
    Stepper("Choose", pickN, 1..10) { pickN = it.coerceAtMost(pickM) }
    Stepper("Out of", pickM, 2..60) { pickM = it; if (pickN > it) pickN = it }
    BigButton("Pick numbers", color = tone.Gold) { lotto = Picks.lottery(pickN, pickM, rnd) }
    if (lotto.isNotEmpty()) AppCard(Modifier.fillMaxWidth()) {
        Text(lotto.joinToString("  "), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
    PhoneNote("For fun only. Every set of numbers has the same chance in a real lottery.")

    SectionTitle("Pick a card")
    BigButton("Shuffle the deck", color = tone.Iris) { deck = Picks.shuffledDeck(rnd); drawn = emptyList() }
    if (deck.isNotEmpty()) {
        val left = deck.size - drawn.size
        BigButton("Draw a card", color = tone.Rose, enabled = left > 0) { drawn = drawn + deck[drawn.size] }
        if (drawn.isNotEmpty()) AppCard(Modifier.fillMaxWidth()) {
            Text(drawn.last(), Modifier.fillMaxWidth(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            if (drawn.size > 1) Text("Before: " + drawn.dropLast(1).asReversed().joinToString(" "), color = extra.muted)
        }
        Text("Cards left: $left of ${deck.size}", color = extra.muted)
        GhostButton(if (showDeck) "Hide the whole deck" else "Show the whole deck") { showDeck = !showDeck }
        if (showDeck) AppCard(Modifier.fillMaxWidth()) { Text(deck.joinToString("  ")) }
    } else PhoneNote("A standard deck of 52 cards. ♠ spades, ♥ hearts, ♦ diamonds, ♣ clubs.")
}
