package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.DatePicker
import com.lockedin.morning.ui.theme.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Animals
import com.lockedin.morning.learn.Body
import com.lockedin.morning.learn.BigSeconds
import com.lockedin.morning.learn.Braille
import com.lockedin.morning.learn.FDisc
import com.lockedin.morning.learn.FPoly
import com.lockedin.morning.learn.FRect
import com.lockedin.morning.learn.FStar
import com.lockedin.morning.learn.FlagSpec
import com.lockedin.morning.learn.Flags
import com.lockedin.morning.learn.History
import com.lockedin.morning.learn.Idioms
import com.lockedin.morning.learn.Nato
import com.lockedin.morning.learn.Planets
import com.lockedin.morning.learn.Prefixes
import com.lockedin.morning.learn.WhyItWorks
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.random.Random

// ---------- Shared parts

@Composable
private fun Note(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

@Composable
private fun SearchBox(q: String, label: String, set: (String) -> Unit) =
    OutlinedTextField(q, { set(it.take(30)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) })

@Composable
private fun FactRow(label: String, value: String) =
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(0.4f), color = extra.muted)
        Text(value, Modifier.weight(0.6f))
    }

// ---------- Planets

/** Left edge and radius of each planet in a row. The sizes are to the same scale, and no circle is smaller than [minR]. */
private fun planetSpots(width: Float, gap: Float, minR: Float): List<Pair<Float, Float>> {
    var x = 0f
    return Planets.radii(width, gap).map { r ->
        val rr = max(r, minR)
        (x to rr).also { x += 2 * rr + gap }
    }
}

@Composable
internal fun ColumnScope.PlanetsTool() {
    var at by rememberSaveable { mutableIntStateOf(2) }
    val p = Planets.ALL[at]
    AppCard(Modifier.fillMaxWidth()) {
        val ring = MaterialTheme.colorScheme.onSurface
        Canvas(
            Modifier.fillMaxWidth().height(128.dp)
                .semantics { contentDescription = "The eight planets in a row, to the same scale. Tap a planet to see its card." }
                .pointerInput(Unit) {
                    detectTapGestures { o ->
                        val spots = planetSpots(size.width.toFloat(), 6.dp.toPx(), 1.5.dp.toPx())
                        val i = spots.indexOfLast { (x, _) -> o.x >= x - 3.dp.toPx() }
                        if (i >= 0) at = i
                    }
                },
        ) {
            val spots = planetSpots(size.width, 6.dp.toPx(), 1.5.dp.toPx())
            Planets.ALL.forEachIndexed { i, pl ->
                val (x, r) = spots[i]
                val c = Offset(x + r, size.height - 10.dp.toPx() - r)
                drawCircle(Color(pl.color), r, c)
                if (i == at) drawCircle(ring, r + 4.dp.toPx(), c, style = Stroke(2.dp.toPx()))
            }
        }
        Text("Tap a planet, or pick one below. The sizes are to the same scale.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
    Chips(Planets.ALL.map { it.name }, at) { at = it }
    AppCard(Modifier.fillMaxWidth()) {
        Text(p.name, style = MaterialTheme.typography.headlineSmall, color = tone.Sky)
        Text(p.fact, Modifier.padding(top = 4.dp, bottom = 8.dp), style = MaterialTheme.typography.bodyLarge)
        FactRow("From the Sun", "Planet number ${p.order} of 8")
        FactRow("Across", p.diameter)
        FactRow("One day", p.day)
        FactRow("One year", p.year)
        FactRow("Moons", p.moons)
    }
    Note("The sizes and times are rounded. A year is one trip round the Sun. A day is one turn of the planet.")
}

// ---------- Animal facts

@Composable
internal fun ColumnScope.AnimalsTool() {
    var q by rememberSaveable { mutableStateOf("") }
    var g by rememberSaveable { mutableIntStateOf(0) }
    Chips(listOf("All") + Animals.GROUPS, g) { g = it }
    SearchBox(q, "Search the animals") { q = it }
    val hits = Animals.search(q, if (g == 0) null else Animals.GROUPS[g - 1])
    Text(if (hits.size == 1) "1 animal" else "${hits.size} animals", color = extra.muted)
    if (hits.isEmpty()) Text("No animal found.", color = extra.muted)
    hits.forEach { a ->
        key(a.name) {
            AppCard(Modifier.fillMaxWidth()) {
                Text(a.name, style = MaterialTheme.typography.titleMedium)
                Text(a.fact, style = MaterialTheme.typography.bodyLarge)
                Text(a.group, style = MaterialTheme.typography.labelMedium, color = extra.muted)
            }
        }
    }
    Note("Sizes, speeds and ages are rounded.")
}

// ---------- Human body facts

@Composable
internal fun ColumnScope.BodyTool() {
    var q by rememberSaveable { mutableStateOf("") }
    var g by rememberSaveable { mutableIntStateOf(0) }
    var pick by rememberSaveable { mutableIntStateOf(Random.nextInt(Body.ALL.size)) }
    AppCard(Modifier.fillMaxWidth()) {
        Text("Did you know?", style = MaterialTheme.typography.labelLarge, color = extra.muted)
        Text(Body.ALL[pick].text, Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
        Text(Body.ALL[pick].group, style = MaterialTheme.typography.labelMedium, color = tone.Rose)
    }
    BigButton("Another fact", Modifier.fillMaxWidth()) {
        var n = Random.nextInt(Body.ALL.size)
        if (n == pick) n = (n + 1) % Body.ALL.size
        pick = n
    }
    SectionTitle("All the facts")
    Chips(listOf("All") + Body.GROUPS, g) { g = it }
    SearchBox(q, "Search the facts") { q = it }
    val hits = Body.search(q, if (g == 0) null else Body.GROUPS[g - 1])
    Text(if (hits.size == 1) "1 fact" else "${hits.size} facts", color = extra.muted)
    if (hits.isEmpty()) Text("No fact found.", color = extra.muted)
    hits.forEach { f ->
        key(f.text) {
            AppCard(Modifier.fillMaxWidth()) {
                Text(f.text, style = MaterialTheme.typography.bodyLarge)
                Text(f.group, style = MaterialTheme.typography.labelMedium, color = extra.muted)
            }
        }
    }
    Note("Numbers are rounded, and bodies differ. This is for fun and learning. It is not medical advice.")
}

// ---------- Phonetic alphabet

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.NatoTool() {
    var text by rememberSaveable { mutableStateOf("") }
    var q by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(text, { text = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Type a word or a code") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None))
    val spelled = Nato.spell(text)
    AppCard(Modifier.fillMaxWidth()) {
        if (spelled.isEmpty()) Text("Type letters or digits. The code word for each one shows here.", color = extra.muted)
        else {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                spelled.forEach { s ->
                    Column(Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, extra.stroke, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.symbol.toString(), style = MaterialTheme.typography.titleLarge, color = tone.Sky, fontWeight = FontWeight.Bold)
                        Text(s.say, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Text("Say it: " + spelled.joinToString(" ") { it.say }, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodyLarge)
        }
    }
    Note("Spaces and other signs are skipped. Digits are said as on the radio: Tree, Fower, Fife and Niner.")
    SectionTitle("The table")
    SearchBox(q, "Search a letter or a word") { q = it }
    val rows = Nato.search(q)
    if (rows.isEmpty()) Text("Nothing found.", color = extra.muted)
    rows.forEach { s ->
        key(s.symbol) {
            AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(s.symbol.toString(), Modifier.widthIn(min = 28.dp), style = MaterialTheme.typography.headlineSmall, color = tone.Sky, fontWeight = FontWeight.Bold)
                    Text(if (s.say == s.word) s.word else "${s.word} (say ${s.say})", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

// ---------- Braille

@Composable
private fun BrailleCell(dots: String, label: String, width: Dp = 34.dp) {
    val on = MaterialTheme.colorScheme.onSurface
    val off = extra.stroke
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.size(width, width * 1.5f).clip(RoundedCornerShape(8.dp)).border(1.dp, off, RoundedCornerShape(8.dp))
                .semantics { contentDescription = if (dots.isEmpty()) "Empty braille cell for $label" else "Braille cell for $label, dots $dots" },
        ) {
            val r = size.width * 0.13f
            for (d in 1..6) {
                val col = if (d <= 3) 0 else 1
                val row = (d - 1) % 3
                val c = Offset(size.width * (0.3f + 0.4f * col), size.height * (0.2f + 0.3f * row))
                if (d.digitToChar() in dots) drawCircle(on, r, c) else drawCircle(off, r * 0.45f, c)
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = extra.muted, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.BrailleTool() {
    var text by rememberSaveable { mutableStateOf("") }
    var q by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(text, { text = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Type some text") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None))
    val cells = Braille.encode(text)
    AppCard(Modifier.fillMaxWidth()) {
        if (cells.isEmpty()) Text("Type letters or digits. The braille cells show here.", color = extra.muted)
        else FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            cells.forEachIndexed { i, c -> key(i) { BrailleCell(c.dots, c.label) } }
        }
    }
    Note("Dots 1, 2 and 3 are on the left, from the top. Dots 4, 5 and 6 are on the right. A number starts with the number sign (#). Capital letters and punctuation are not shown.")
    SectionTitle("The alphabet")
    SearchBox(q, "Search a letter or a digit") { q = it }
    val hits = Braille.search(q)
    if (hits.isEmpty()) Text("Nothing found.", color = extra.muted)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        hits.forEach { (c, d) -> key(c) { BrailleCell(d, c.toString(), 38.dp) } }
    }
    Note("A digit uses the cell of a letter from a to j, after the number sign. 1 is like a, and 0 is like j.")
}

// ---------- Metric prefixes and big numbers

@Composable
internal fun ColumnScope.PrefixesTool() {
    var value by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableIntStateOf(6) }
    var secs by rememberSaveable { mutableStateOf("") }
    SectionTitle("Convert")
    DecimalField(value, "A number") { value = it }
    Text("This number is in:", color = extra.muted)
    Chips(Prefixes.ALL.map { it.name }, from) { from = it }
    val f = Prefixes.ALL[from]
    AppCard(Modifier.fillMaxWidth()) {
        if (value.isBlank()) Text("Type a number. It shows in every other prefix.", color = extra.muted)
        else if (Prefixes.convert(value, f, f) == null) Text("Type a number with digits only.", color = extra.muted)
        else Prefixes.ALL.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (p.symbol.isEmpty()) p.name else "${p.name} (${p.symbol})", Modifier.weight(0.4f), color = extra.muted)
                Text(Prefixes.convert(value, f, p) ?: "", Modifier.weight(0.6f), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
    Note("This works for any unit, such as metres, grams or seconds. Very long answers show in short form.")

    SectionTitle("How big is a million?")
    BigSeconds.EXAMPLES.forEach { (name, s) ->
        AppCard(Modifier.fillMaxWidth()) {
            Text("$name seconds", style = MaterialTheme.typography.labelLarge, color = extra.muted)
            Text("about " + BigSeconds.plain(s), style = MaterialTheme.typography.titleLarge, color = tone.Gold)
        }
    }
    DecimalField(secs, "Try your own number of seconds") { secs = it }
    secs.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 }?.let {
        Text("about " + BigSeconds.plain(it), style = MaterialTheme.typography.titleMedium)
    }
    Note("A year here is 365.25 days. The times are rounded.")

    SectionTitle("The prefixes")
    Prefixes.ALL.forEach { p ->
        key(p.name) {
            AppCard(Modifier.fillMaxWidth()) {
                Text(if (p.symbol.isEmpty()) "Base unit" else "${p.name} (${p.symbol})", style = MaterialTheme.typography.titleMedium)
                Text(if (p.power == 0) "10⁰ = 1" else "10^${p.power}", color = tone.Gold)
                Text(p.example, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

// ---------- Why it works

@Composable
internal fun ColumnScope.WhyTool() {
    var q by rememberSaveable { mutableStateOf("") }
    var pick by rememberSaveable { mutableIntStateOf(-1) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("Random", Modifier.weight(1f)) {
            var n = Random.nextInt(WhyItWorks.ALL.size)
            if (n == pick) n = (n + 1) % WhyItWorks.ALL.size
            pick = n
        }
        if (pick >= 0) GhostButton("Show all", Modifier.weight(1f)) { pick = -1; q = "" }
    }
    if (pick < 0) SearchBox(q, "Search the questions") { q = it }
    val hits = if (pick >= 0) listOf(WhyItWorks.ALL[pick]) else WhyItWorks.search(q)
    if (hits.isEmpty()) Text("Nothing found.", color = extra.muted)
    hits.forEach { w ->
        key(w.question) {
            AppCard(Modifier.fillMaxWidth()) {
                Text(w.question, style = MaterialTheme.typography.titleMedium, color = tone.Sky)
                Text(w.answer, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    Note("Short explanations. Real science has more detail.")
}

// ---------- On this day

private val DAY_LONG = DateTimeFormatter.ofPattern("d MMMM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.HistoryTool() {
    val today = LocalDate.now()
    var epoch by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var open by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(epoch)
    AppCard(Modifier.fillMaxWidth(), onClick = { open = true }) {
        Text(if (date == today) "Today" else "Chosen day", color = extra.muted)
        Text(DAY_LONG.format(date), style = MaterialTheme.typography.titleLarge)
        Text("Tap to pick another day", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
    if (date != today) GhostButton("Back to today", Modifier.fillMaxWidth()) { epoch = today.toEpochDay() }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog({ open = false }, confirmButton = {
            TextButton({
                state.selectedDateMillis?.let { epoch = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                open = false
            }) { Text("OK") }
        }, dismissButton = { TextButton({ open = false }) { Text("Cancel") } }) { DatePicker(state) }
    }
    val found = History.on(date)
    val shown = LocalDate.of(2024, found.month, found.day)
    if (!found.exact) Note("This day has no events in the list. Here is the next day that has some: ${DAY_LONG.format(shown)}.")
    found.events.forEach { e ->
        key(e.year to e.text) {
            AppCard(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(e.year.toString(), Modifier.widthIn(min = 56.dp), style = MaterialTheme.typography.titleLarge, color = tone.Gold, fontWeight = FontWeight.Bold)
                    Text(e.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
    Note("A short list of well-known events. It is not complete. Old dates are given as people usually write them today.")
}

// ---------- Idioms

@Composable
private fun IdiomCard(i: Int, favs: Set<Int>, full: Boolean, save: (Set<Int>) -> Unit, big: Boolean = false) {
    val idiom = Idioms.ALL[i]
    val kept = i in favs
    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 18.dp, top = 12.dp, bottom = 8.dp, end = 6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(idiom.phrase, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium, color = tone.Iris)
                Text(idiom.meaning, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
                androidx.compose.material3.Text("Example: ${idiom.example}", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = extra.muted, fontStyle = FontStyle.Italic)
            }
            IconButton({ save(Idioms.toggle(favs, i)) }, enabled = kept || !full) {
                Icon(if (kept) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    if (kept) "Remove from favourites: ${idiom.phrase}" else "Save to favourites: ${idiom.phrase}", tint = tone.Gold)
            }
        }
    }
}

@Composable
internal fun ColumnScope.IdiomsTool() {
    val today = LocalDate.now()
    var more by rememberSaveable { mutableIntStateOf(0) }
    var q by rememberSaveable { mutableStateOf("") }
    val favs = Idioms.read(watch { App.settings.toolIdiomFav })
    val full = favs.size >= Idioms.MAX_FAVS
    fun save(next: Set<Int>) { App.settings.toolIdiomFav = next.map { it.toString() }.toSet() }
    val i = Idioms.today(today, more)

    Text(if (more == 0) "Idiom of the day" else "Another idiom", style = MaterialTheme.typography.labelLarge, color = extra.muted)
    IdiomCard(i, favs, full, ::save, big = true)
    BigButton("Another idiom", Modifier.fillMaxWidth()) { more++ }
    if (full) Note("You have ${Idioms.MAX_FAVS} favourites. Remove one to save another.")

    SectionTitle("Search")
    SearchBox(q, "Search the ${Idioms.ALL.size} idioms") { q = it }
    if (q.isBlank()) Note("Type a word to search. For example: cat, happy or start.")
    else {
        val hits = Idioms.search(q)
        if (hits.isEmpty()) Text("No idiom found.", color = extra.muted)
        hits.forEach { h -> key(h) { IdiomCard(h, favs, full, ::save) } }
    }

    SectionTitle("Your favourites (${favs.size})")
    if (favs.isEmpty()) Note("Tap the star to keep an idiom here. Your favourite idioms stay on your phone.")
    favs.sorted().forEach { f -> key(f) { IdiomCard(f, favs, full, ::save) } }
    Spacer(Modifier.height(4.dp))
}

// ---------- Flag colours

@Composable
internal fun FlagView(spec: FlagSpec, modifier: Modifier = Modifier) {
    val line = extra.stroke
    Canvas(modifier.aspectRatio(spec.w / spec.h).clip(RoundedCornerShape(4.dp)).border(1.dp, line, RoundedCornerShape(4.dp))) {
        val k = size.width / spec.w
        spec.shapes.forEach { s ->
            val c = Color(s.color)
            when (s) {
                // The extra half pixel hides thin gaps between bands. A shape that comes later is drawn over it.
                is FRect -> drawRect(c, Offset(s.x * k, s.y * k), Size(s.w * k + 0.5f, s.h * k + 0.5f))
                is FDisc -> drawCircle(c, s.r * k, Offset(s.cx * k, s.cy * k))
                is FPoly -> drawPath(Path().apply { poly(s.points, k) }, c)
                is FStar -> drawPath(Path().apply { poly(s.points(), k) }, c)
            }
        }
    }
}

private fun Path.poly(points: List<Pair<Float, Float>>, k: Float) {
    points.forEachIndexed { n, (x, y) -> if (n == 0) moveTo(x * k, y * k) else lineTo(x * k, y * k) }
    close()
}

@Composable
internal fun ColumnScope.FlagsTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    Chips(listOf("Flags", "Quiz"), mode) { mode = it }
    if (mode == 0) FlagList() else FlagQuiz()
}

@Composable
private fun ColumnScope.FlagList() {
    var q by rememberSaveable { mutableStateOf("") }
    SearchBox(q, "Search a country or a colour") { q = it }
    val hits = Flags.search(q)
    Text("${hits.size} countries", color = extra.muted)
    if (hits.isEmpty()) Text("No country found.", color = extra.muted)
    hits.forEach { f ->
        key(f.name) {
            AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.width(96.dp)) {
                        val spec = f.spec
                        if (spec != null) FlagView(spec, Modifier.fillMaxWidth())
                        else Text("Not drawn", style = MaterialTheme.typography.labelMedium, color = extra.muted)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.titleMedium)
                        Text(f.colours.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = extra.muted)
                    }
                }
            }
        }
    }
    Note("The drawings are simple flags that can be drawn exactly. Peru and Bolivia show the plain flag. The official state flag of a country can have a badge. Flags with a badge, stars or a crescent show colours only.")
}

@Composable
private fun ColumnScope.FlagQuiz() {
    var seed by rememberSaveable { mutableLongStateOf(Random.nextLong()) }
    var asked by rememberSaveable { mutableIntStateOf(0) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableStateOf("") }
    val question = remember(seed) { Flags.question(Random(seed)) }
    val answered = picked.isNotEmpty()
    GameScore(right, asked)
    AppCard(Modifier.fillMaxWidth()) {
        Text("Which country is this flag?", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        FlagView(question.answer.spec!!, Modifier.widthIn(max = 260.dp).fillMaxWidth().align(Alignment.CenterHorizontally))
    }
    question.choices.forEach { c ->
        val color = when {
            !answered -> MaterialTheme.colorScheme.primary
            c.name == question.answer.name -> tone.Mint
            c.name == picked -> tone.Rose
            else -> extra.stroke
        }
        BigButton(c.name, Modifier.fillMaxWidth(), color = color, enabled = !answered) {
            picked = c.name
            asked++
            if (c.name == question.answer.name) right++
        }
    }
    if (answered) {
        Text(if (picked == question.answer.name) "Yes! That is ${question.answer.name}." else "No. This is the flag of ${question.answer.name}.",
            Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        BigButton("Next flag", Modifier.fillMaxWidth()) { picked = ""; seed = Random.nextLong() }
    }
    if (asked > 0) GhostButton("Start again", Modifier.fillMaxWidth()) { asked = 0; right = 0; picked = ""; seed = Random.nextLong() }
}

@Composable
private fun GameScore(right: Int, asked: Int) =
    Text("Score: $right of $asked", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, color = tone.Gold)
