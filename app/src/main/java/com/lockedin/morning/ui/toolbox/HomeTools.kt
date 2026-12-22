package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Coffee
import com.lockedin.morning.learn.Fridge
import com.lockedin.morning.learn.Laundry
import com.lockedin.morning.learn.Pans
import com.lockedin.morning.learn.Room
import com.lockedin.morning.learn.Scaler
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
private fun Note(text: String) = Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

private fun one(x: Double) = String.format(Locale.getDefault(), "%.1f", x)
private fun two(x: Double) = String.format(Locale.getDefault(), "%.2f", x)

// ---------- Fridge dates

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.FridgeTool() {
    val today = LocalDate.now()
    var name by rememberSaveable { mutableStateOf("") }
    var opened by rememberSaveable { mutableStateOf(false) }
    var date by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var keeps by rememberSaveable { mutableIntStateOf(3) }
    var picking by remember { mutableStateOf(false) }
    val items = Fridge.read(watch { App.settings.toolFridge })
    val full = items.size >= Fridge.MAX
    fun save(next: List<Fridge.Item>) { App.settings.toolFridge = Fridge.write(next) }
    val fmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())
    fun show(day: Long) = LocalDate.ofEpochDay(day).format(fmt)

    WordField(name, "Food, for example milk") { name = it }
    Chips(listOf("This is the last day", "This is the day I opened it"), if (opened) 1 else 0) { opened = it == 1 }
    GhostButton("${if (opened) "Opened" else "Last day"}: ${show(date)}. Change the day") { picking = true }
    if (opened) Stepper("Keeps for (days)", keeps, 1..60) { keeps = it }
    if (opened) Note("It is good until ${show(date + keeps)}.")
    BigButton("Add to the fridge", enabled = name.isNotBlank() && !full) {
        save(Fridge.add(items, name, if (opened) date + keeps else date))
        name = ""
    }
    if (full) Note("The list has ${Fridge.MAX} foods. Remove one to add another.")

    SectionTitle("In the fridge (${items.size})")
    if (items.isEmpty()) Note("Nothing yet. Add a food above.")
    val now = today.toEpochDay()
    for (food in Fridge.sorted(items, now)) {
        val left = Fridge.daysLeft(food, now)
        val color = when (Fridge.state(left)) { Fridge.State.Expired -> tone.Rose; Fridge.State.Soon -> tone.Gold; Fridge.State.Ok -> tone.Mint }
        AppCard(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, top = 6.dp, bottom = 6.dp, end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(14.dp).clip(CircleShape).background(color))
                Column(Modifier.weight(1f)) {
                    Text(food.name, style = MaterialTheme.typography.titleMedium)
                    Text("${Fridge.label(left)} · ${show(food.day)}", style = MaterialTheme.typography.bodySmall, color = color)
                }
                IconButton({ save(items - food) }) { Icon(Icons.Rounded.Close, "Remove ${food.name}") }
            }
        }
    }
    Note("Guide only. Red is out of date. Gold is the last 3 days. Green is fine. The date on the pack comes first. If food looks or smells bad, throw it away.")

    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = today.year - 1..today.year + 3,
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(enabled = state.selectedDateMillis != null, onClick = {
                    state.selectedDateMillis?.let { date = Math.floorDiv(it, 86_400_000L) }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

// ---------- Coffee ratio

@Composable
internal fun ColumnScope.CoffeeTool() {
    var brew by rememberSaveable { mutableIntStateOf(0) }
    var byCups by rememberSaveable { mutableStateOf(true) }
    var text by rememberSaveable { mutableStateOf("2") }
    val b = Coffee.BREWS[brew]
    val n = typedNumber(text)?.takeIf { it > 0 && it < 100_000 }
    val water = n?.let { if (byCups) Coffee.waterFromCups(it) else it }
    val coffee = water?.let { Coffee.grams(it, b.water) }

    Chips(Coffee.BREWS.map { "${it.name} 1:${it.water}" }, brew) { brew = it }
    Chips(listOf("Cups of water", "Grams of water"), if (byCups) 0 else 1) { byCups = it == 0; text = if (byCups) "2" else "500" }
    DecimalField(text, if (byCups) "Cups (1 cup is 240 ml)" else "Water in grams (1 g is 1 ml)") { text = it }

    val bean = tone.Flame; val wet = tone.Sky
    val part = 1f / (1 + b.water)
    Canvas(Modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = "Bar: 1 part coffee to ${b.water} parts water" }) {
        val r = CornerRadius(12.dp.toPx())
        drawRoundRect(wet, Offset.Zero, size, r)
        drawRoundRect(bean, Offset.Zero, Size(max(size.width * part, 14.dp.toPx()), size.height), r)
    }
    Text("1 part coffee, ${b.water} parts water. ${b.grind}.", color = extra.muted, style = MaterialTheme.typography.bodySmall)
    if (coffee != null && water != null) {
        AppCard(Modifier.fillMaxWidth()) {
            Text("${one(coffee)} g of coffee", style = MaterialTheme.typography.headlineMedium, color = tone.Gold)
            Text("for ${Scaler.tidy(water)} g of water. That is about ${Scaler.tidy(coffee / 5)} level tablespoons.")
        }
        Text("Golden ratio: 55 g of coffee for each litre of water, about 1:18. For this water that is ${one(Coffee.golden(water))} g.",
            style = MaterialTheme.typography.bodyMedium, color = tone.Mint)
    } else Note("Type a number above 0.")
    if (b.note.isNotEmpty()) Note(b.note)
    Note("Guide only. Taste it. Use a little more coffee for a stronger cup, or a little less for a lighter cup.")
}

// ---------- Baking pan sizes

@Composable
internal fun ColumnScope.PanTool() {
    var from by rememberSaveable { mutableIntStateOf(2) }
    var to by rememberSaveable { mutableIntStateOf(8) }
    val a = Pans.ALL[from]; val b = Pans.ALL[to]
    val f = Pans.scale(a, b)
    val sky = tone.Sky; val gold = tone.Gold

    SectionTitle("Pan in the recipe")
    Chips(Pans.ALL.map { it.label }, from) { from = it }
    SectionTitle("Pan you will use")
    Chips(Pans.ALL.map { it.label }, to) { to = it }

    Canvas(Modifier.fillMaxWidth().height(170.dp).semantics { contentDescription = "The two pans drawn to the same scale" }) {
        fun w(p: Pans.Pan) = (if (p.shape == Pans.Shape.Round) p.a else p.a).toFloat()
        fun h(p: Pans.Pan) = (if (p.shape == Pans.Shape.Round) p.a else p.b).toFloat()
        val gap = 3f
        val s = min(size.width / (w(a) + w(b) + gap), size.height / max(h(a), h(b)))
        var x = 0f
        val used = (w(a) + w(b) + gap) * s
        x = (size.width - used) / 2
        for ((p, c) in listOf(a to sky, b to gold)) {
            val pw = w(p) * s; val ph = h(p) * s
            val top = (size.height - ph) / 2
            if (p.shape == Pans.Shape.Round) {
                drawCircle(c.copy(alpha = 0.25f), pw / 2, Offset(x + pw / 2, size.height / 2))
                drawCircle(c, pw / 2, Offset(x + pw / 2, size.height / 2), style = Stroke(3.dp.toPx()))
            } else {
                drawRoundRect(c.copy(alpha = 0.25f), Offset(x, top), Size(pw, ph), CornerRadius(8.dp.toPx()))
                drawRoundRect(c, Offset(x, top), Size(pw, ph), CornerRadius(8.dp.toPx()), style = Stroke(3.dp.toPx()))
            }
            x += pw + gap * s
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Text("Recipe pan", color = sky, fontWeight = FontWeight.Bold)
        Text("Your pan", color = gold, fontWeight = FontWeight.Bold)
    }
    AppCard(Modifier.fillMaxWidth()) {
        if (abs(f - 1) < 0.03) {
            Text("About the same size", style = MaterialTheme.typography.headlineSmall, color = tone.Mint)
            Text("Use the recipe as it is.")
        } else {
            Text("Multiply the recipe by ${two(f)}", style = MaterialTheme.typography.headlineSmall, color = tone.Gold)
            Text("That is about ${Scaler.tidy(f)} times. " + if (f > 1) "Your pan is bigger." else "Your pan is smaller.")
        }
        Text("Area: ${one(a.area)} sq in (${Math.round(a.area * 6.4516)} sq cm) and ${one(b.area)} sq in (${Math.round(b.area * 6.4516)} sq cm).",
            style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
    Note("Guide only. Keep the batter about as deep as in the recipe. A bigger pan can bake sooner, so look early. A smaller pan can need longer.")
}

// ---------- Paint and area

@Composable
internal fun ColumnScope.PaintTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var len by rememberSaveable { mutableStateOf("") }
    var wid by rememberSaveable { mutableStateOf("") }
    var hei by rememberSaveable { mutableStateOf("2.4") }
    var doors by rememberSaveable { mutableIntStateOf(1) }
    var windows by rememberSaveable { mutableIntStateOf(1) }
    var coats by rememberSaveable { mutableIntStateOf(Room.COATS) }
    var cover by rememberSaveable { mutableStateOf(Room.COVERAGE.toInt().toString()) }
    var tileW by rememberSaveable { mutableStateOf("30") }
    var tileH by rememberSaveable { mutableStateOf("30") }
    var spare by rememberSaveable { mutableIntStateOf(Room.SPARE) }
    val l = typedNumber(len)?.takeIf { it > 0 && it < 1000 }
    val w = typedNumber(wid)?.takeIf { it > 0 && it < 1000 }

    Chips(listOf("Paint for walls", "Floor and tiles"), mode) { mode = it }
    DecimalField(len, "Room length (m)") { len = it }
    DecimalField(wid, "Room width (m)") { wid = it }
    if (mode == 0) {
        DecimalField(hei, "Room height (m)") { hei = it }
        Stepper("Doors", doors, 0..10) { doors = it }
        Stepper("Windows", windows, 0..20) { windows = it }
        Stepper("Coats of paint", coats, 1..4) { coats = it }
        DecimalField(cover, "Paint covers (sq m for each litre)") { cover = it }
        val h = typedNumber(hei)?.takeIf { it > 0 && it < 100 }
        val c = typedNumber(cover)?.takeIf { it > 0 }
        if (l != null && w != null && h != null && c != null) {
            val area = Room.wallArea(l, w, h, doors, windows)
            val litres = Room.litres(area, coats, c)
            AppCard(Modifier.fillMaxWidth()) {
                Text("${one(area)} sq m of wall", style = MaterialTheme.typography.titleLarge, color = tone.Sky)
                Text("${two(litres)} litres for $coats coats", style = MaterialTheme.typography.headlineSmall, color = tone.Gold)
                Text("Buy about ${one(Room.toBuy(litres))} litres.", color = tone.Mint)
            }
        } else Note("Type the length, width and height. The cover is on the paint tin.")
        Note("A door counts as ${Room.DOOR_M2} sq m and a window as ${Room.WINDOW_M2} sq m. The ceiling is not in the sum. Guide only: check the tin, because rough walls take more paint.")
    } else {
        DecimalField(tileW, "Tile length (cm)") { tileW = it }
        DecimalField(tileH, "Tile width (cm)") { tileH = it }
        Stepper("Spare tiles (%)", spare, 0..30) { spare = it }
        val tw = typedNumber(tileW); val th = typedNumber(tileH)
        if (l != null && w != null) {
            val area = Room.floorArea(l, w)
            val plain = Room.tilesNoSpare(area, tw ?: 0.0, th ?: 0.0)
            val buy = Room.tiles(area, tw ?: 0.0, th ?: 0.0, spare)
            AppCard(Modifier.fillMaxWidth()) {
                Text("${one(area)} sq m of floor", style = MaterialTheme.typography.titleLarge, color = tone.Sky)
                if (plain != null && buy != null) {
                    Text("$buy tiles to buy", style = MaterialTheme.typography.headlineSmall, color = tone.Gold)
                    Text("$plain tiles fill the floor. The other ${buy - plain} are the $spare% spare.", color = tone.Mint)
                } else Text("Type the size of one tile.", color = extra.muted)
            }
        } else Note("Type the length and width of the floor.")
        Note("Guide only. Gaps, cuts and the pattern change the count. Buy the spare tiles in the same batch.")
    }
}

// ---------- Laundry symbols

@Composable
private fun CareSymbol(s: Laundry.Symbol, modifier: Modifier = Modifier.size(64.dp)) {
    val ink = MaterialTheme.colorScheme.onSurface
    val measurer = rememberTextMeasurer()
    Canvas(modifier.semantics { contentDescription = "Symbol: ${s.name}" }) {
        val u = size.minDimension / 48f
        val line = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun seg(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = 2.4f) = drawLine(ink, p(x1, y1), p(x2, y2), w * u, StrokeCap.Round)
        fun dot(x: Float, y: Float) = drawCircle(ink, 1.9f * u, p(x, y))
        fun word(t: String, cx: Float, cy: Float, sizeU: Float) {
            val r = measurer.measure(t, TextStyle(color = ink, fontSize = (sizeU * u).toSp(), fontWeight = FontWeight.Bold))
            drawText(r, topLeft = Offset(cx * u - r.size.width / 2f, cy * u - r.size.height / 2f))
        }
        fun tub() {
            val path = Path().apply {
                moveTo(p(5f, 15f).x, p(5f, 15f).y)
                quadraticTo(p(14.5f, 9f).x, p(14.5f, 9f).y, p(24f, 15f).x, p(24f, 15f).y)
                quadraticTo(p(33.5f, 21f).x, p(33.5f, 21f).y, p(43f, 15f).x, p(43f, 15f).y)
                lineTo(p(39f, 37f).x, p(39f, 37f).y)
                lineTo(p(9f, 37f).x, p(9f, 37f).y)
                close()
            }
            drawPath(path, ink, style = line)
        }
        when (s.shape) {
            Laundry.Shape.Tub -> {
                tub()
                if (s.number > 0) word("${s.number}", 24f, 28f, 11f)
                if (s.bars >= 1) seg(9f, 41f, 39f, 41f)
                if (s.bars >= 2) seg(9f, 45f, 39f, 45f)
            }
            Laundry.Shape.HandTub -> {
                tub()
                drawRoundRect(ink, p(17f, 24f), Size(14f * u, 9f * u), CornerRadius(2f * u), style = Stroke(2f * u))
                for (x in listOf(18.5f, 22f, 25.5f, 29f)) seg(x, 24f, x, 18f, 2f)
                seg(31f, 29f, 35f, 25f, 2f)
            }
            Laundry.Shape.Triangle -> {
                val path = Path().apply {
                    moveTo(p(24f, 6f).x, p(24f, 6f).y); lineTo(p(43f, 41f).x, p(43f, 41f).y); lineTo(p(5f, 41f).x, p(5f, 41f).y); close()
                }
                drawPath(path, ink, style = line)
                if (s.mark == Laundry.Mark.Slashes) { seg(17f, 26f, 29f, 38f); seg(24f, 26f, 35f, 37f) }
            }
            Laundry.Shape.TumbleSquare, Laundry.Shape.DrySquare -> {
                drawRect(ink, p(8f, 8f), Size(32f * u, 32f * u), style = line)
                if (s.shape == Laundry.Shape.TumbleSquare) {
                    drawCircle(ink, 12f * u, p(24f, 24f), style = line)
                    when (s.dots) { 1 -> dot(24f, 24f); 2 -> { dot(19.5f, 24f); dot(28.5f, 24f) } }
                } else when (s.mark) {
                    Laundry.Mark.Line -> seg(24f, 13f, 24f, 35f)
                    Laundry.Mark.Drip -> for (x in listOf(17f, 24f, 31f)) seg(x, 13f, x, 35f)
                    Laundry.Mark.Flat -> seg(14f, 24f, 34f, 24f)
                    else -> {}
                }
            }
            Laundry.Shape.Iron -> {
                val path = Path().apply {
                    moveTo(p(5f, 37f).x, p(5f, 37f).y)
                    lineTo(p(43f, 37f).x, p(43f, 37f).y)
                    lineTo(p(43f, 28f).x, p(43f, 28f).y)
                    quadraticTo(p(43f, 17f).x, p(43f, 17f).y, p(32f, 17f).x, p(32f, 17f).y)
                    lineTo(p(22f, 17f).x, p(22f, 17f).y)
                    close()
                }
                drawPath(path, ink, style = line)
                when (s.dots) {
                    1 -> dot(28f, 29f)
                    2 -> { dot(23f, 29f); dot(33f, 29f) }
                    3 -> { dot(19f, 29f); dot(27f, 29f); dot(35f, 29f) }
                }
            }
            Laundry.Shape.Circle -> {
                drawCircle(ink, 16f * u, p(24f, 24f), style = line)
                if (s.letter.isNotEmpty()) word(s.letter, 24f, 24f, 20f)
            }
        }
        if (s.cross) { seg(7f, 7f, 41f, 41f, 3.2f); seg(41f, 7f, 7f, 41f, 3.2f) }
    }
}

@Composable
internal fun ColumnScope.LaundryTool() {
    var q by rememberSaveable { mutableStateOf("") }
    val hits = Laundry.find(q)
    OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search, for example iron or bleach") })
    Text(if (q.isBlank()) "${Laundry.ALL.size} symbols" else "${hits.size} found", color = extra.muted, style = MaterialTheme.typography.bodySmall)
    if (hits.isEmpty()) Note("Nothing found. Try one word, like wash or dry.")
    for (g in Laundry.Group.values()) {
        val rows = hits.filter { it.group == g }
        if (rows.isEmpty()) continue
        SectionTitle(g.title)
        for (s in rows) AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CareSymbol(s)
                Column(Modifier.weight(1f)) {
                    Text(s.name, style = MaterialTheme.typography.titleMedium)
                    Text(s.meaning)
                }
            }
        }
    }
    Note("Guide only. A cross over a symbol means do not. More dots or a bigger number mean more heat. A line below a symbol means a gentler cycle. The label in your clothes is the rule.")
}
