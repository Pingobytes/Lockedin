package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.DatePicker
import com.lockedin.morning.ui.theme.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.CallTime
import com.lockedin.morning.learn.DaysAway
import com.lockedin.morning.learn.Emergency
import com.lockedin.morning.learn.JetLag
import com.lockedin.morning.learn.Luggage
import com.lockedin.morning.learn.Phrases
import com.lockedin.morning.learn.PinShape
import com.lockedin.morning.learn.Plugs
import com.lockedin.morning.learn.RoadTrip
import com.lockedin.morning.learn.TipCalc
import com.lockedin.morning.learn.TipGuide
import com.lockedin.morning.learn.TravelCities
import com.lockedin.morning.learn.TravelLog
import com.lockedin.morning.learn.offsetLabel
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
private val WEEKDAY = DateTimeFormatter.ofPattern("EEE d MMM")

@Composable
private fun Note(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

/** A date that opens a date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickRow(label: String, date: LocalDate, set: (LocalDate) -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth(), onClick = { open = true }) {
        Text(label, color = extra.muted)
        Text(DATE.format(date), style = MaterialTheme.typography.titleMedium)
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
private fun SearchBox(q: String, label: String, set: (String) -> Unit) =
    OutlinedTextField(q, { set(it.take(30)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) })

// ---------- Travel phrases

@Composable
internal fun ColumnScope.PhrasesTool() {
    var lang by rememberSaveable { mutableIntStateOf(0) }
    var q by rememberSaveable { mutableStateOf("") }
    var big by rememberSaveable { mutableStateOf("") }
    val l = Phrases.ALL[lang]
    Chips(Phrases.ALL.map { it.name }, lang) { lang = it }
    SearchBox(q, "Search the phrases") { q = it }
    if (l.note.isNotEmpty()) Note(l.note)
    val hits = Phrases.search(l, q)
    if (hits.isEmpty()) Text("No phrase found.", color = extra.muted)
    hits.forEach { (phrase, word) ->
        key(phrase) {
            AppCard(Modifier.fillMaxWidth(), onClick = { big = phrase }) {
                Text(phrase, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Text(word, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
    Note("Tap a phrase to show it in big letters. Japanese and Mandarin show in Latin letters, so a local may not read them. Show the screen and point.")
    // The words of its own: the page still draws one time after a tap closes it, and then [big] is empty.
    val shown = big
    if (shown in Phrases.KEYS) FullScreen({ big = "" }) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().clickable(onClickLabel = "Close") { big = "" }.padding(24.dp),
            contentAlignment = Alignment.Center) {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(shown, style = MaterialTheme.typography.titleMedium, color = extra.muted, textAlign = TextAlign.Center)
                Text(l.say(shown), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("${l.name} · tap to close", color = extra.muted, textAlign = TextAlign.Center)
            }
        }
    }
}

// ---------- Time difference

private fun cityZone(i: Int): ZoneId = ZoneId.of(TravelCities.ALL[i].zone)

@Composable
private fun CityPicker(label: String, at: Int, set: (Int) -> Unit) {
    var open by rememberSaveable(label) { mutableStateOf(false) }
    var q by rememberSaveable(label) { mutableStateOf("") }
    val c = TravelCities.ALL[at]
    AppCard(Modifier.fillMaxWidth(), onClick = { open = !open }) {
        Text(label, color = extra.muted)
        Text(c.name, style = MaterialTheme.typography.titleLarge)
        Text("${c.offsetText}. ${c.note}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        Text(if (open) "Tap to close the list" else "Tap to change the city", style = MaterialTheme.typography.bodySmall, color = tone.Sky)
    }
    if (open) {
        SearchBox(q, "Search a city") { q = it }
        val hits = TravelCities.search(q)
        if (hits.isEmpty()) Text("No city found.", color = extra.muted)
        hits.take(8).forEach { h -> GhostButton("${h.name} (${h.offsetText})") { set(TravelCities.ALL.indexOf(h)); open = false; q = "" } }
        if (hits.size > 8) Note("${hits.size - 8} more. Type more letters to find a city.")
    }
}

@Composable
internal fun ColumnScope.TimeDiffTool() {
    var home by rememberSaveable { mutableIntStateOf(TravelCities.indexOfZone(ZoneId.systemDefault().id) ?: 0) }
    var away by rememberSaveable { mutableIntStateOf(TravelCities.indexOfZone(if (home == TravelCities.indexOfZone("Asia/Tokyo")) "America/New_York" else "Asia/Tokyo") ?: 1) }
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(20_000); now = Instant.now() } }
    val hz = cityZone(home)
    val az = cityZone(away)
    val diff = CallTime.diff(now, hz, az)
    val day = now.atZone(hz).toLocalDate()
    val slots = CallTime.overlap(day, hz, az)
    val windows = CallTime.windows(slots)
    val homeNow = CallTime.minuteOfDay(now, hz)

    CityPicker("Home", home) { home = it }
    CityPicker("Away", away) { away = it }
    SwapButton { val t = home; home = away; away = t }

    GameFacts("Home now" to CallTime.clock(homeNow), "Away now" to CallTime.clock(CallTime.minuteOfDay(now, az)))
    Text("${TravelCities.ALL[away].name} is ${CallTime.diffText(diff).lowercase()} ${TravelCities.ALL[home].name}.", style = MaterialTheme.typography.titleMedium)

    SectionTitle("When to call")
    val summary = if (windows.isEmpty()) "No hours when both are awake today."
    else "Both awake: " + windows.joinToString(", ") { (a, b) -> "${CallTime.clock(a)}-${CallTime.clock(b)} in ${TravelCities.ALL[home].name}" }
    OverlapBar(slots, homeNow, summary, tone.Mint, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
    if (windows.isEmpty()) Text("No shared hours between 8:00 and 22:00. Try an early or a late call.", color = extra.muted)
    windows.forEach { (a, b) ->
        val from = CallTime.awayClock(day, hz, az, a)
        val to = CallTime.awayClock(day, hz, az, b)
        Text("${TravelCities.ALL[home].name} ${CallTime.clock(a)}-${CallTime.clock(b)} is ${TravelCities.ALL[away].name} ${CallTime.clock(from)}-${CallTime.clock(to)}")
    }
    Note("Awake means 8:00 to 22:00 in each city. The bar shows the 24 hours of today in ${TravelCities.ALL[home].name}. The line is now. A guide only: the offset may change with daylight saving.")
}

@Composable
private fun SwapButton(onClick: () -> Unit) = GhostButton("Swap home and away", onClick = onClick)

@Composable
private fun OverlapBar(slots: BooleanArray, nowMinute: Int, description: String, on: Color, track: Color, ink: Color) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(30.dp)) {
            val w = size.width / slots.size
            drawRoundRect(track, Offset.Zero, size, CornerRadius(8.dp.toPx()))
            slots.forEachIndexed { i, ok -> if (ok) drawRect(on, Offset(i * w, 0f), Size(w + 0.5f, size.height)) }
            for (h in listOf(6, 12, 18)) drawLine(ink.copy(alpha = 0.25f), Offset(size.width * h / 24f, 0f), Offset(size.width * h / 24f, size.height), 1.dp.toPx())
            val x = size.width * nowMinute / 1440f
            drawLine(ink, Offset(x, 0f), Offset(x, size.height), 3.dp.toPx(), StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "06", "12", "18", "24").forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = extra.muted) }
        }
    }
}

// ---------- Jet lag helper

@Composable
private fun OffsetStepper(label: String, minutes: Int, set: (Int) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        FilledTonalIconButton({ set(minutes - 30) }, enabled = minutes > -720) { Icon(Icons.Rounded.Remove, "Less: $label") }
        Text("UTC" + offsetLabel(minutes))
        FilledTonalIconButton({ set(minutes + 30) }, enabled = minutes < 840) { Icon(Icons.Rounded.Add, "More: $label") }
    }

@Composable
internal fun ColumnScope.JetLagTool() {
    var from by rememberSaveable { mutableIntStateOf(0) }
    var to by rememberSaveable { mutableIntStateOf(540) }
    var date by rememberSaveable { mutableLongStateOf(LocalDate.now().plusDays(7).toEpochDay()) }
    val flight = LocalDate.ofEpochDay(date)

    OffsetStepper("Leaving from", from) { from = it }
    OffsetStepper("Arriving in", to) { to = it }
    Note("Use the UTC offset of each place, for example UTC+1 for Paris in winter. Each tap is 30 minutes. Check the offsets for your dates.")
    DatePickRow("Flight date", flight) { date = it.toEpochDay() }

    val diff = JetLag.diff(from, to)
    val dir = JetLag.direction(diff)
    AppCard(Modifier.fillMaxWidth()) {
        if (diff == 0) {
            Text("No time difference", style = MaterialTheme.typography.headlineMedium, color = tone.Mint)
            Text("Both places have the same time. You need no plan.")
        } else {
            Text("${JetLag.hoursText(JetLag.hours(diff))} difference", style = MaterialTheme.typography.headlineMedium, color = tone.Sky)
            Text("You fly $dir. The clock at arrival is ${JetLag.hoursText(JetLag.hours(diff))} ${if (diff > 0) "ahead" else "behind"}.")
        }
    }
    if (diff != 0) {
        SectionTitle("Shift your sleep, 1 hour a day")
        JetLag.plan(diff, flight).forEach { d ->
            AppCard(Modifier.fillMaxWidth()) {
                val when_ = if (d.offset == 0) "Flight day" else "${-d.offset} ${if (d.offset == -1) "day" else "days"} before"
                Text("$when_ · ${WEEKDAY.format(d.date)}", style = MaterialTheme.typography.titleMedium)
                Text(JetLag.advice(diff, d.shiftHours))
            }
        }
        val left = JetLag.left(diff)
        Text(if (left > 0) "After the plan, ${JetLag.hoursText(left)} are left. Use the local time when you land." else "After the plan, no shift is left. Use the local time when you land.")
    }
    Note("A guide only. Bodies differ. If you have a health need or take medicine at set times, ask a doctor.")
}

// ---------- Plug types

@Composable
private fun PlugDrawing(pins: List<PinShape>, ink: Color, face: Color) {
    Canvas(Modifier.size(132.dp).semantics { contentDescription = "Pin layout of the plug, seen from the front" }) {
        val u = size.minDimension / 100f
        drawCircle(face, 48 * u, center)
        pins.forEach { p ->
            when (p) {
                is PinShape.Flat -> drawLine(ink, Offset(p.x1 * u, p.y1 * u), Offset(p.x2 * u, p.y2 * u), 7 * u, StrokeCap.Round)
                is PinShape.Round -> drawCircle(ink, p.r * u, Offset(p.x * u, p.y * u))
                is PinShape.Hole -> drawCircle(ink, p.r * u, Offset(p.x * u, p.y * u), style = Stroke(2.5f * u))
            }
        }
    }
}

@Composable
internal fun ColumnScope.PlugsTool() {
    var at by rememberSaveable { mutableIntStateOf(6) }
    var q by rememberSaveable { mutableStateOf("") }
    val type = Plugs.TYPES[at]
    Chips(Plugs.TYPES.map { it.letter.toString() }, at) { at = it }
    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val pins = type.pins
            if (pins != null) PlugDrawing(pins, MaterialTheme.colorScheme.onSurface, MaterialTheme.colorScheme.surfaceContainerHighest)
            Column(Modifier.weight(1f)) {
                Text("Type ${type.letter}", style = MaterialTheme.typography.headlineMedium)
                Text(type.text)
            }
        }
        val where = Plugs.COUNTRIES.filter { type.letter in it.letterList }.joinToString(", ") { it.name }
        Text(if (where.isEmpty()) "Not in the list below." else "In the list below: $where", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
    SectionTitle("Countries")
    SearchBox(q, "Search a country or a letter") { q = it }
    val hits = Plugs.search(q)
    if (hits.isEmpty()) Text("No country found.", color = extra.muted)
    hits.forEach { c ->
        key(c.name) {
            AppCard(Modifier.fillMaxWidth()) {
                Text(c.name, style = MaterialTheme.typography.titleMedium)
                Text("Plug ${c.letters.replace("/", " / ")} · ${c.power}", color = extra.muted)
            }
        }
    }
    Note("Check before you go. Some places use more than one plug, and the power can differ in parts of a country. Read the label on your charger: many chargers take 100-240 V.")
}

// ---------- Luggage weight

@Composable
internal fun ColumnScope.LuggageTool() {
    val saved = watch { App.settings.toolLuggageLimit }
    val limit = typedNumber(saved)?.takeIf { it > 0 } ?: 23.0
    var custom by rememberSaveable { mutableStateOf(Luggage.LIMITS.none { it.toString() == saved }) }
    var items by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var weight by rememberSaveable { mutableStateOf("") }
    var pounds by rememberSaveable { mutableStateOf(false) }
    val list = Luggage.decode(items)
    val total = Luggage.total(list)
    val left = Luggage.left(limit, total)

    Text("Weight limit", style = MaterialTheme.typography.titleMedium)
    Chips(Luggage.LIMITS.map { "$it kg" } + "Custom", if (custom) Luggage.LIMITS.size else Luggage.LIMITS.indexOf(limit.toInt())) {
        if (it == Luggage.LIMITS.size) custom = true else { custom = false; App.settings.toolLuggageLimit = Luggage.LIMITS[it].toString() }
    }
    if (custom) DecimalField(saved, "Limit in kg") { App.settings.toolLuggageLimit = it }

    AppCard(Modifier.fillMaxWidth()) {
        Text(Luggage.kgText(total) + " of " + Luggage.kgText(limit), style = MaterialTheme.typography.headlineSmall)
        Text(Luggage.lbText(total) + " of " + Luggage.lbText(limit), color = extra.muted)
        Bar(Luggage.fraction(limit, total), color = if (left < 0) tone.Rose else if (left < limit * 0.1) tone.Gold else tone.Mint, height = 12.dp)
        Text(if (left >= 0) "${Luggage.kgText(left)} left (${Luggage.lbText(left)})" else "Over by ${Luggage.kgText(-left)} (${Luggage.lbText(-left)})",
            style = MaterialTheme.typography.titleMedium, color = if (left < 0) tone.Rose else tone.Mint)
    }

    SectionTitle("Add an item")
    OutlinedTextField(name, { name = it.replace("\n", "").take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Item") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    DecimalField(weight, if (pounds) "Weight in lb" else "Weight in kg") { weight = it }
    Chips(listOf("kg", "lb"), if (pounds) 1 else 0) { pounds = it == 1 }
    val w = typedNumber(weight)
    BigButton("Add to the list", enabled = w != null && w > 0 && list.size < Luggage.MAX) {
        if (w != null) {
            items = Luggage.encode(list + Luggage.Item(name.trim().ifEmpty { "Item" }, Luggage.toKg(w, pounds)))
            name = ""; weight = ""
        }
    }
    list.forEachIndexed { i, it ->
        key(i) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(it.name, fontWeight = FontWeight.Bold)
                    Text("${Luggage.kgText(it.kg)} · ${Luggage.lbText(it.kg)}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
                IconButton({ items = Luggage.encode(list.filterIndexed { k, _ -> k != i }) }) { Icon(Icons.Rounded.Close, "Remove ${it.name}") }
            }
        }
    }
    Note("Only the limit is saved. The list goes when you leave this page. Check the limit of your airline before you go.")
}

// ---------- Tipping guide

@Composable
internal fun ColumnScope.TipGuideTool() {
    var bill by rememberSaveable { mutableStateOf("") }
    var pct by rememberSaveable { mutableIntStateOf(15) }
    var q by rememberSaveable { mutableStateOf("") }
    val b = typedNumber(bill)?.takeIf { it >= 0 }

    DecimalField(bill, "Bill") { bill = it }
    Chips(TipCalc.PERCENTS.map { "$it%" }, TipCalc.PERCENTS.indexOf(pct)) { pct = TipCalc.PERCENTS[it] }
    Stepper("Tip percent", pct, 0..50) { pct = it }
    AppCard(Modifier.fillMaxWidth()) {
        if (b == null) Text("Type the bill to see the tip.", color = extra.muted)
        else {
            Text("Tip ${TipCalc.money(TipCalc.tip(b, pct.toDouble()))}", style = MaterialTheme.typography.headlineSmall, color = tone.Gold)
            Text("Total ${TipCalc.money(TipCalc.total(b, pct.toDouble()))}", style = MaterialTheme.typography.titleMedium)
        }
    }

    SectionTitle("Tipping by country")
    SearchBox(q, "Search a country") { q = it }
    val hits = TipGuide.search(q)
    if (hits.isEmpty()) Text("No country found.", color = extra.muted)
    hits.forEach { c ->
        key(c.name) {
            AppCard(Modifier.fillMaxWidth()) {
                Text(c.name, style = MaterialTheme.typography.titleMedium)
                Text(c.line, color = extra.muted)
            }
        }
    }
    Note("Customs change. Check before you go.")
}

// ---------- Road trip planner

@Composable
internal fun ColumnScope.RoadTripTool() {
    var legsText by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var km by rememberSaveable { mutableStateOf("") }
    var speed by rememberSaveable { mutableStateOf("90") }
    var every by rememberSaveable { mutableIntStateOf(2) }
    var stop by rememberSaveable { mutableIntStateOf(15) }
    var hour by rememberSaveable { mutableIntStateOf(8) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    val legs = RoadTrip.decode(legsText)

    OutlinedTextField(name, { name = it.replace("\n", "").take(30) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Leg name, for example Leeds to York") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DecimalField(km, "Distance (km)", Modifier.weight(1f)) { km = it }
        DecimalField(speed, "Speed (km/h)", Modifier.weight(1f)) { speed = it }
    }
    val k = typedNumber(km)
    val s = typedNumber(speed)
    BigButton("Add the leg", enabled = k != null && k > 0 && s != null && s > 0 && legs.size < RoadTrip.MAX_LEGS) {
        if (k != null && s != null) {
            legsText = RoadTrip.encode(legs + RoadTrip.Leg(name.trim().ifEmpty { "Leg ${legs.size + 1}" }, k, s))
            name = ""; km = ""
        }
    }
    legs.forEachIndexed { i, leg ->
        key(i) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(leg.name, fontWeight = FontWeight.Bold)
                    Text("${com.lockedin.morning.learn.shortNumber(leg.km)} km at ${com.lockedin.morning.learn.shortNumber(leg.speed)} km/h: ${RoadTrip.duration(leg.minutes)}",
                        style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
                IconButton({ legsText = RoadTrip.encode(legs.filterIndexed { n, _ -> n != i }) }) { Icon(Icons.Rounded.Close, "Remove ${leg.name}") }
            }
        }
    }

    val total = RoadTrip.totalMinutes(legs)
    if (legs.isNotEmpty()) {
        GameFacts("Distance" to "${com.lockedin.morning.learn.shortNumber(RoadTrip.totalKm(legs))} km", "Drive time" to RoadTrip.duration(total))
    }

    SectionTitle("Stops and arrival")
    Stepper("Stop every (hours of driving)", every, 1..8) { every = it }
    Text("Length of each stop", style = MaterialTheme.typography.titleSmall)
    val stops = listOf(0, 10, 15, 20, 30)
    Chips(stops.map { "$it min" }, stops.indexOf(stop)) { stop = stops[it] }
    Stepper("Start hour", hour, 0..23) { hour = it }
    val mins = listOf(0, 15, 30, 45)
    Chips(mins.map { ":" + it.toString().padStart(2, '0') }, mins.indexOf(minute)) { minute = mins[it] }
    Text("Start at ${RoadTrip.clock(hour * 60 + minute)}", style = MaterialTheme.typography.titleMedium)

    val rows = RoadTrip.schedule(total, every, stop, hour * 60 + minute)
    if (rows.isEmpty()) Text("Add a leg to see the stops.", color = extra.muted)
    rows.forEach { r ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.label, style = MaterialTheme.typography.titleMedium, color = if (r.label == "Arrive") tone.Mint else MaterialTheme.colorScheme.onSurface)
                    Text("After ${RoadTrip.duration(r.driveMinutes)} of driving", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
                Text(RoadTrip.clock(r.clockMinutes) + if (r.dayShift > 0) " (+${r.dayShift} day${if (r.dayShift > 1) "s" else ""})" else "", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
    Note("A guide only. Roads, traffic and weather change the time. Rest when you feel tired, and do not drive tired.")
}

// ---------- Travel journal

@Composable
internal fun ColumnScope.TripLogTool() {
    val list = watch { TravelLog.parse(App.settings.toolTravelLog) }
    var date by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var place by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    fun save(l: List<TravelLog.Entry>) { App.settings.toolTravelLog = TravelLog.format(l) }

    DatePickRow("Date", LocalDate.ofEpochDay(date)) { date = it.toEpochDay() }
    OutlinedTextField(place, { place = it.replace("\n", "").take(TravelLog.PLACE_MAX) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Place") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
    OutlinedTextField(text, { text = it.replace("\n", "").take(TravelLog.TEXT_MAX) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("One line about the day") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    BigButton("Add to my journal", enabled = text.isNotBlank()) {
        save(TravelLog.add(list, LocalDate.ofEpochDay(date), place, text))
        text = ""
    }
    if (list.isEmpty()) Text("Your entries show here, newest first.", color = extra.muted)
    else Text("${list.size} of ${TravelLog.MAX} entries", style = MaterialTheme.typography.titleMedium)
    list.forEachIndexed { i, e ->
        key(i) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(if (e.place.isEmpty()) e.text else e.place, fontWeight = FontWeight.Bold)
                    if (e.place.isNotEmpty()) Text(e.text)
                    Text(runCatching { DATE.format(LocalDate.parse(e.date)) }.getOrDefault(e.date), style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
                IconButton({ save(list.filterIndexed { k, _ -> k != i }) }) { Icon(Icons.Rounded.Close, "Delete the entry of ${e.date}") }
            }
        }
    }
    Note("Your travel journal stays on this phone. It keeps the last ${TravelLog.MAX} entries.")
}

// ---------- Days away

@Composable
internal fun ColumnScope.DaysAwayTool() {
    var dep by rememberSaveable { mutableLongStateOf(LocalDate.now().plusDays(30).toEpochDay()) }
    var ret by rememberSaveable { mutableLongStateOf(LocalDate.now().plusDays(37).toEpochDay()) }
    val d = LocalDate.ofEpochDay(dep)
    val r = LocalDate.ofEpochDay(ret)
    DatePickRow("Departure", d) { dep = it.toEpochDay(); if (ret < dep) ret = dep }
    DatePickRow("Return", r) { ret = it.toEpochDay() }
    val trip = DaysAway.trip(d, r, LocalDate.now())
    if (trip == null) {
        Text("The return date is before the departure date. Change one of them.", color = tone.Rose)
    } else {
        AppCard(Modifier.fillMaxWidth()) {
            Text(DaysAway.countdown(trip), style = MaterialTheme.typography.headlineSmall, color = tone.Sky)
        }
        GameFacts("Nights" to "${trip.nights}", "Days" to "${trip.days}")
        Text("Your trip in numbers: ${DaysAway.inNumbers(trip)}.", style = MaterialTheme.typography.titleMedium)
        Note("Days count the day you leave and the day you return. Nothing is saved.")
    }
}

// ---------- Emergency numbers

@Composable
internal fun ColumnScope.EmergencyTool() {
    var q by rememberSaveable { mutableStateOf("") }
    AppCard(Modifier.fillMaxWidth()) {
        Text("112", style = MaterialTheme.typography.displaySmall, color = tone.Rose)
        Text(Emergency.NOTE)
    }
    SearchBox(q, "Search a country") { q = it }
    val hits = Emergency.search(q)
    if (hits.isEmpty()) Text("No country found.", color = extra.muted)
    hits.forEach { c ->
        key(c.name) {
            AppCard(Modifier.fillMaxWidth()) {
                Text(c.name, style = MaterialTheme.typography.titleMedium)
                Text(c.numbers, style = MaterialTheme.typography.titleLarge, color = tone.Rose)
            }
        }
    }
    Note("Check before you go. Numbers can change. Call the number for the place where you are.")
}
