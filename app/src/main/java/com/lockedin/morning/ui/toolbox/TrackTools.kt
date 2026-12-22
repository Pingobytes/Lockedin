package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.DatePicker
import com.lockedin.morning.ui.theme.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.DateSums
import com.lockedin.morning.learn.Scoreboard
import com.lockedin.morning.learn.World
import com.lockedin.morning.ui.main.Confirm
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun Crown(on: Boolean) {
    val gold = tone.Gold
    Canvas(Modifier.size(34.dp, 26.dp).semantics { if (on) contentDescription = "Leads" }) {
        if (!on) return@Canvas
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(w * 0.1f, h * 0.85f); lineTo(0f, h * 0.2f); lineTo(w * 0.3f, h * 0.5f); lineTo(w * 0.5f, 0f)
            lineTo(w * 0.7f, h * 0.5f); lineTo(w, h * 0.2f); lineTo(w * 0.9f, h * 0.85f); close()
        }
        drawPath(p, gold)
        drawLine(gold, Offset(w * 0.12f, h), Offset(w * 0.88f, h), 3.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
internal fun ColumnScope.ScoreTool() {
    val board = watch { Scoreboard.read(App.settings.toolScore) }
    fun save(b: Scoreboard.Board) { App.settings.toolScore = Scoreboard.write(b) }
    var renaming by rememberSaveable { mutableIntStateOf(-1) }
    var reset by rememberSaveable { mutableStateOf(false) }
    var own by rememberSaveable { mutableStateOf("") }
    val colors = toolColors()
    val leaders = Scoreboard.leaders(board)

    board.players.forEachIndexed { i, p ->
        key(i) {
            AppCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, Modifier.weight(1f).clickable(onClickLabel = "Change the name") { renaming = i },
                        style = MaterialTheme.typography.titleLarge, color = colors[i % colors.size])
                    Crown(i in leaders)
                }
                Text("${p.score}", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 1,
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = fixedSp(60.dp), lineHeight = fixedSp(66.dp), fontFeatureSettings = "tnum"))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("−${board.step}", Modifier.weight(1f)) { save(Scoreboard.bump(board, i, -board.step)) }
                    BigButton("+${board.step}", Modifier.weight(2f), color = colors[i % colors.size]) { save(Scoreboard.bump(board, i, board.step)) }
                }
            }
        }
    }
    Stepper("Players", board.players.size, Scoreboard.MIN_PLAYERS..Scoreboard.MAX_PLAYERS) { save(Scoreboard.count(board, it)) }
    val steps = listOf(1, 2, 5, 10)
    Text("Points for each tap", color = extra.muted)
    Chips(steps.map { "$it" }, steps.indexOf(board.step)) { own = ""; save(board.copy(step = steps[it])) }
    OutlinedTextField(own, { v ->
        own = v.filter { it.isDigit() }.take(4)
        own.toIntOrNull()?.takeIf { it in 1..1000 }?.let { save(board.copy(step = it)) }
    }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Your own step, 1 to 1000") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    GhostButton("Reset the scores") { reset = true }
    Text("Tap a name to change it. The scores are saved.", style = MaterialTheme.typography.bodySmall, color = extra.muted)

    if (reset) Confirm("Reset the scores?", "All scores go back to 0. The names stay.", "Reset", { reset = false }) { save(Scoreboard.reset(board)) }
    board.players.getOrNull(renaming)?.let { p ->
        var name by remember(renaming) { mutableStateOf(p.name) }
        AlertDialog(
            onDismissRequest = { renaming = -1 },
            title = { Text("Name of the player") },
            text = { OutlinedTextField(name, { name = it.take(20) }, singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)) },
            confirmButton = { TextButton({ save(Scoreboard.rename(board, renaming, name)); renaming = -1 }) { Text("Save") } },
            dismissButton = { TextButton({ renaming = -1 }) { Text("Cancel") } },
        )
    }
}

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

/** A 24 hour dial: noon at the top, the night half dark. */
@Composable
private fun DayDial(time: LocalDateTime, modifier: Modifier = Modifier.size(72.dp)) {
    val ink = MaterialTheme.colorScheme.onSurface; val day = tone.Gold; val night = tone.Iris
    val light = World.isDay(time.hour)
    Canvas(modifier.semantics { contentDescription = if (light) "Day there" else "Night there" }) {
        val r = size.width / 2
        val box = Size(r * 2, r * 2)
        drawArc(day.copy(alpha = 0.45f), 180f, 180f, true, size = box)
        drawArc(night.copy(alpha = 0.45f), 0f, 180f, true, size = box)
        drawCircle(ink, r - 1.dp.toPx(), center, style = Stroke(2.dp.toPx()))
        // Sun on top, moon below.
        drawCircle(day, r * 0.13f, Offset(r, r * 0.3f))
        drawCircle(ink, r * 0.12f, Offset(r, r * 1.7f))
        drawCircle(night, r * 0.11f, Offset(r * 1.07f, r * 1.65f))
        val a = ((time.hour + time.minute / 60f) / 24f) * 2 * PI + PI / 2
        drawLine(ink, center, Offset(r + r * 0.78f * cos(a).toFloat(), r + r * 0.78f * sin(a).toFloat()), 3.dp.toPx(), StrokeCap.Round)
        drawCircle(ink, 3.dp.toPx(), center)
    }
}

@Composable
internal fun ColumnScope.WorldClockTool() {
    val cities = watch { World.read(App.settings.toolCities) }
    val zones = remember { World.zones(ZoneId.getAvailableZoneIds()) }
    var q by rememberSaveable { mutableStateOf("") }
    var quarter by rememberSaveable { mutableIntStateOf(-1) }
    var clock by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { clock = LocalDateTime.now(); delay(1000) } }
    val mine = if (quarter < 0) clock else clock.toLocalDate().atStartOfDay().plusMinutes(quarter * 15L)
    val here = ZoneId.systemDefault()
    fun save(list: List<String>) { App.settings.toolCities = World.write(list) }

    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DayDial(mine)
            Column(Modifier.weight(1f)) {
                Text(if (quarter < 0) "Your time now" else "At my time", color = extra.muted)
                Text(CLOCK.format(mine), style = MaterialTheme.typography.headlineMedium)
            }
        }
        Slider((if (quarter < 0) mine.hour * 4 + mine.minute / 15 else quarter).toFloat(), { quarter = it.toInt() },
            Modifier.semantics { contentDescription = "Choose a time of today" }, valueRange = 0f..95f, steps = 94)
        if (quarter >= 0) TextButton({ quarter = -1 }) { Text("Back to now") }
    }
    cities.forEach { id ->
        key(id) {
            val t = World.at(mine, here, ZoneId.of(id))
            AppCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    DayDial(t.time)
                    Column(Modifier.weight(1f)) {
                        Text(World.city(id), style = MaterialTheme.typography.titleMedium)
                        Text(CLOCK.format(t.time), style = MaterialTheme.typography.headlineMedium)
                        Text("${World.day(t.dayShift)}, ${World.ahead(t.aheadMinutes).lowercase()}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    }
                }
                TextButton({ save(cities - id) }) { Text("Remove") }
            }
        }
    }
    if (cities.size < World.MAX) {
        OutlinedTextField(q, { q = it.take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Add a city") })
        val hits = World.search(zones, q).filter { it !in cities }
        if (q.isNotBlank() && hits.isEmpty()) Text("No city found. Try a big city in the same time zone.", color = extra.muted)
        hits.take(8).forEach { id -> GhostButton("${World.city(id)} (${id.substringBefore('/')})") { save(cities + id); q = "" } }
    }
}

private val LONG_DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRow(label: String, day: Long, set: (Long) -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth(), onClick = { open = true }) {
        Text(label, color = extra.muted)
        Text(LONG_DATE.format(LocalDate.ofEpochDay(day)), style = MaterialTheme.typography.titleMedium)
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = LocalDate.ofEpochDay(day).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog({ open = false }, confirmButton = {
            TextButton({
                state.selectedDateMillis?.let { set(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()) }
                open = false
            }) { Text("OK") }
        }, dismissButton = { TextButton({ open = false }) { Text("Cancel") } }) { DatePicker(state) }
    }
}

/** A tear-off calendar page. */
@Composable
private fun Leaf(date: LocalDate) {
    val ink = MaterialTheme.colorScheme.onSurface; val red = tone.Rose; val card = extra.card; val paper = MaterialTheme.colorScheme.background
    val month = DateTimeFormatter.ofPattern("MMM yyyy").format(date)
    val week = DateTimeFormatter.ofPattern("EEEE").format(date)
    Canvas(Modifier.widthIn(max = 180.dp).fillMaxWidth().aspectRatio(1f).semantics { contentDescription = LONG_DATE.format(date) }) {
        val w = size.width
        val round = CornerRadius(w * 0.09f)
        drawRoundRect(card, Offset(w * 0.04f, w * 0.08f), Size(w * 0.92f, w * 0.9f), round)
        drawRoundRect(red, Offset(w * 0.04f, w * 0.08f), Size(w * 0.92f, w * 0.26f), round)
        drawRoundRect(ink, Offset(w * 0.04f, w * 0.08f), Size(w * 0.92f, w * 0.9f), round, style = Stroke(3.dp.toPx()))
        for (x in listOf(0.3f, 0.7f)) drawLine(ink, Offset(w * x, w * 0.02f), Offset(w * x, w * 0.15f), 6.dp.toPx(), StrokeCap.Round)
        val paint = android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
        fun text(s: String, y: Float, px: Float, color: androidx.compose.ui.graphics.Color) {
            paint.textSize = w * px; paint.color = color.toArgb()
            drawContext.canvas.nativeCanvas.drawText(s, w / 2, w * y, paint)
        }
        text(month, 0.28f, 0.11f, paper)
        text("${date.dayOfMonth}", 0.72f, 0.36f, ink)
        text(week, 0.9f, 0.1f, ink)
    }
}

@Composable
private fun Answer(big: String, more: String) = AppCard(Modifier.fillMaxWidth()) {
    Text(big, style = MaterialTheme.typography.headlineMedium, color = tone.Gold)
    Spacer(Modifier.height(4.dp))
    Text(more)
}

@Composable
internal fun ColumnScope.DatesTool() {
    val today = LocalDate.now()
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var a by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var b by rememberSaveable { mutableLongStateOf(today.plusDays(30).toEpochDay()) }
    var birth by rememberSaveable { mutableLongStateOf(today.minusYears(20).toEpochDay()) }
    var amount by rememberSaveable { mutableStateOf("10") }
    var unit by rememberSaveable { mutableIntStateOf(0) }
    var back by rememberSaveable { mutableIntStateOf(0) }
    Chips(listOf("Days between", "Add or take away", "Age", "Day of the week"), mode) { mode = it }
    val from = LocalDate.ofEpochDay(a)
    when (mode) {
        0 -> {
            val to = LocalDate.ofEpochDay(b)
            Leaf(to)
            DateRow("First date", a) { a = it }
            DateRow("Second date", b) { b = it }
            val days = DateSums.days(from, to)
            Answer(if (days == 1L) "1 day" else "$days days", "${DateSums.weeks(days)}. ${DateSums.span(from, to)}.")
        }
        1 -> {
            val n = (amount.toLongOrNull() ?: 0) * if (back == 1) -1 else 1
            val result = DateSums.add(from, n, DateSums.Unit.values()[unit])
            Leaf(result)
            DateRow("Start date", a) { a = it }
            Chips(listOf("Add", "Take away"), back) { back = it }
            OutlinedTextField(amount, { v -> amount = v.filter { it.isDigit() }.take(5) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("How many") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Chips(DateSums.Unit.values().map { it.title }, unit) { unit = it }
            Answer(LONG_DATE.format(result), "${DateSums.days(from, result)} days from the start date.")
        }
        2 -> {
            val born = LocalDate.ofEpochDay(birth)
            Leaf(born)
            DateRow("Date of birth", birth) { birth = it }
            if (born > today) Answer("Not born yet", "Choose a date before today.") else {
                val next = DateSums.nextBirthday(born, today)
                val wait = DateSums.days(today, next)
                Answer("${DateSums.age(born, today)} years old",
                    "${DateSums.span(born, today)}. ${DateSums.days(born, today)} days in all. " +
                        if (wait == 0L) "Happy birthday!" else "Next birthday in $wait days.")
            }
        }
        else -> {
            Leaf(from)
            DateRow("Date", a) { a = it }
            val days = DateSums.days(today, from)
            Answer(DateTimeFormatter.ofPattern("EEEE").format(from),
                if (days == 0L) "That is today." else if (from > today) "$days days from today." else "$days days ago.")
        }
    }
}
