package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Keep
import com.lockedin.morning.learn.Meter
import com.lockedin.morning.ui.main.shortDay
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** A drawing on a grid of 100 wide and [high] high, as wide as the page allows. */
@Composable
internal fun Art(says: String, high: Float = 50f, draw: DrawScope.(u: Float) -> Unit) =
    Canvas(Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(100f / high).semantics { contentDescription = says }) { draw(size.width / 100f) }

internal fun DrawScope.block(u: Float, x: Float, y: Float, w: Float, h: Float, color: Color, r: Float = 2f) =
    drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u))

internal fun DrawScope.edge(u: Float, x: Float, y: Float, w: Float, h: Float, color: Color, r: Float = 2f) =
    drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(r * u), style = Stroke(0.8f * u))

internal fun DrawScope.stick(u: Float, x1: Float, y1: Float, x2: Float, y2: Float, color: Color, w: Float = 1f) =
    drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), w * u, StrokeCap.Round)

internal fun DrawScope.disc(u: Float, x: Float, y: Float, r: Float, color: Color) = drawCircle(color, r * u, Offset(x * u, y * u))

// ---------- Where did I put it

@Composable
internal fun ColumnScope.StashTool() {
    val pad = rememberPad(App.settings::toolStash)
    val wood = tone.Gold; val ink = tone.Sky; val line = extra.stroke
    val things = toolColors()
    Art("A chest of drawers with ${pad.all.size} things") { u ->
        block(u, 12f, 6f, 52f, 40f, wood.copy(alpha = 0.18f), 3f); edge(u, 12f, 6f, 52f, 40f, wood, 3f)
        for (i in 0..2) { edge(u, 16f, 10f + i * 12f, 44f, 9f, wood); stick(u, 34f, 14.5f + i * 12f, 42f, 14.5f + i * 12f, wood, 1.6f) }
        stick(u, 17f, 46f, 17f, 49f, wood, 2f); stick(u, 59f, 46f, 59f, 49f, wood, 2f)
        for (i in 0 until minOf(pad.all.size, 6)) disc(u, 20f + (i % 2) * 6f, 14.5f + (i / 2) * 12f, 2f, things[i % things.size])
        drawCircle(ink.copy(alpha = 0.2f), 11f * u, Offset(75f * u, 24f * u))
        drawCircle(ink, 11f * u, Offset(75f * u, 24f * u), style = Stroke(2f * u))
        stick(u, 83f, 32f, 92f, 42f, ink, 3.4f)
        stick(u, 6f, 49f, 94f, 49f, line)
    }
    if (pad.all.isEmpty()) Nothing("Put your passport in a safe place? Write the place here, and find it in a moment.")
    BigButton("Add a thing", enabled = !pad.full) { pad.edit(Keep.Rec()) }
    searched(pad.all, listOf("name", "place"), "Find a thing or a place", 1).forEach { r ->
        RecCard(pad, r, lines = listOf(r["place"].let { if (it.isEmpty()) "" else "In: $it" }))
    }
    pad.Dialogs("thing", listOf(Field.Line("name", "Thing"), Field.Line("place", "Where is it?", 120)))
}

// ---------- Lent and borrowed

private fun DrawScope.person(u: Float, x: Float, color: Color) {
    disc(u, x, 17f, 6f, color)
    drawArc(color, 180f, 180f, true, Offset((x - 11f) * u, 26f * u), Size(22f * u, 26f * u))
}

@Composable
internal fun ColumnScope.LentTool() {
    val pad = rememberPad(App.settings::toolLent)
    val today = LocalDate.now()
    val out = pad.all.filter { it["back"].isEmpty() }
    val lent = out.count { it["way"] != "borrowed" }
    val you = tone.Iris; val them = tone.Mint; val box = tone.Gold; val off = extra.stroke
    Art("$lent lent out, ${out.size - lent} borrowed") { u ->
        person(u, 16f, you); person(u, 84f, them)
        fun arrow(y: Float, to: Float, from: Float, color: Color) {
            stick(u, from, y, to, y, color, 1.6f)
            val d = if (to > from) -4f else 4f
            stick(u, to, y, to + d, y - 3f, color, 1.6f); stick(u, to, y, to + d, y + 3f, color, 1.6f)
        }
        arrow(12f, 68f, 32f, if (lent > 0) them else off)
        arrow(38f, 32f, 68f, if (out.size > lent) you else off)
        block(u, 42f, 18f, 16f, 14f, box.copy(alpha = 0.3f)); edge(u, 42f, 18f, 16f, 14f, box)
        stick(u, 50f, 18f, 50f, 32f, box); stick(u, 42f, 25f, 58f, 25f, box)
    }
    if (pad.all.isEmpty()) Nothing("Lent a book or borrowed a drill? Note it, so that it finds its way home.")
    else Text("You lent $lent and borrowed ${out.size - lent}.", style = MaterialTheme.typography.titleMedium)
    BigButton("Add an item", enabled = !pad.full) { pad.edit(Keep.Rec().with("way" to "lent", "date" to today.toString())) }
    val shown = searched(pad.all, listOf("name", "who"), "Find an item or a person")
    @Composable fun card(r: Keep.Rec) {
        val days = Keep.daysOut(r, today)
        val back = Keep.day(r["back"])
        val who = r["who"]
        val whom = if (r["way"] == "borrowed") "Borrowed" + (if (who.isEmpty()) "" else " from $who") else "Lent" + (if (who.isEmpty()) "" else " to $who")
        RecCard(pad, r, lines = listOf(
            whom,
            join(Keep.day(r["date"])?.let(::shortDay).orEmpty(), days?.let { if (it == 1L) "1 day out" else "$it days out" }.orEmpty()),
            back?.let { "Returned ${shortDay(it)}" }.orEmpty(),
        )) {
            TextButton({ pad.put(r.with("back" to if (back == null) today.toString() else "")) }) { Text(if (back == null) "Returned" else "Not returned") }
        }
    }
    shown.filter { it["back"].isEmpty() }.forEach { card(it) }
    val done = shown.filter { it["back"].isNotEmpty() }
    if (done.isNotEmpty()) { SectionTitle("Returned"); done.forEach { card(it) } }
    pad.Dialogs("item", listOf(
        Field.Line("name", "Item"), Field.Pick("way", "Which way?", listOf("lent" to "I lent it", "borrowed" to "I borrowed it")),
        Field.Line("who", "Person"), Field.Day("date", "Date"), Field.Day("back", "Returned"),
    ))
}

// ---------- Where I parked

@Composable
internal fun ColumnScope.ParkedTool() {
    val pad = rememberPad(App.settings::toolParked, 1)
    val car = pad.all.firstOrNull()
    val minutes = car?.get("meter")?.toDoubleOrNull()?.toInt()?.coerceIn(0, 10_000) ?: 0
    val at = car?.get("at")?.toLongOrNull() ?: 0L
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(at, minutes) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val left = Meter.left(at, minutes, now)
    val paint = tone.Sky; val line = extra.stroke; val glass = extra.card
    val meter = if (left == null) line else if (left <= 0) tone.Rose else if (left < 10 * 60_000) tone.Flame else tone.Mint
    val part = if (left == null) 0f else (left / (minutes * 60_000f)).coerceIn(0f, 1f)
    Art(if (car == null) "Empty parking bays" else "Your car in a parking bay" + (left?.let { ", meter ${Meter.text(it)}" } ?: ""), 60f) { u ->
        for (i in 0..3) stick(u, 6f + i * 20f, 8f, 6f + i * 20f, 52f, line, 1.2f)
        stick(u, 6f, 8f, 66f, 8f, line, 1.2f)
        if (car != null) {
            for (y in listOf(20f, 38f)) { block(u, 28f, y, 4f, 8f, line, 1f); block(u, 40f, y, 4f, 8f, line, 1f) }
            block(u, 30f, 16f, 12f, 33f, paint, 5f)
            block(u, 32f, 24f, 8f, 7f, glass, 2f); block(u, 32f, 40f, 8f, 4f, glass, 1.5f)
        }
        // The meter: a dial that empties.
        stick(u, 83f, 36f, 83f, 54f, line, 3f)
        drawCircle(line, 12f * u, Offset(83f * u, 24f * u), style = Stroke(3f * u))
        drawArc(meter, -90f, if (left != null && left <= 0) 360f else 360f * part, false, Offset(71f * u, 12f * u), Size(24f * u, 24f * u), style = Stroke(3f * u))
        stick(u, 83f, 24f, 83f, 17f, meter, 1.4f); disc(u, 83f, 24f, 1.6f, meter)
    }
    if (car == null) {
        Nothing("Note the level, zone or row when you park. No map and no location: you type it.")
        BigButton("I parked here") { pad.edit(Keep.Rec().with("name" to "your car", "at" to System.currentTimeMillis().toString())) }
    } else {
        Text(join(car["level"].let { if (it.isEmpty()) "" else "Level $it" }, car["zone"].let { if (it.isEmpty()) "" else "Zone $it" },
            car["row"].let { if (it.isEmpty()) "" else "Row $it" }).ifEmpty { "Parked" }, style = MaterialTheme.typography.headlineMedium)
        if (car["note"].isNotEmpty()) Text(car["note"])
        val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
        Text("Parked at ${time.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))}", color = extra.muted)
        if (left != null) {
            Text(if (left > 0) Meter.text(left) else "Meter over by ${Meter.text(left)}", style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"), color = meter)
            Text("The time shows here only. The app sends no notice.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
        GhostButton("Edit") { pad.edit(car) }
        GhostButton("I'm back at the car", color = tone.Rose) { pad.askRemove(car) }
    }
    pad.Dialogs("parking", listOf(
        Field.Line("level", "Level", 12), Field.Line("zone", "Zone", 12), Field.Line("row", "Row or bay", 12),
        Field.Line("note", "Note", 120), Field.Number("meter", "Meter minutes (optional)"),
    ), "This clears your parking note.") { "the parking note" }
}

// ---------- Clothing sizes

private val SIZES = listOf("shoes" to "Shoes", "tops" to "Tops", "pants" to "Pants", "dress" to "Dress", "ring" to "Ring", "hat" to "Hat", "other" to "Other")

@Composable
internal fun ColumnScope.SizesTool() {
    val pad = rememberPad(App.settings::toolSizes, 50)
    val shirt = tone.Iris; val wire = MaterialTheme.colorScheme.onSurface; val tape = tone.Gold
    Art("A shirt on a hanger and a tape measure") { u ->
        fun path(vararg p: Float) = Path().apply { moveTo(p[0] * u, p[1] * u); for (i in 2 until p.size step 2) lineTo(p[i] * u, p[i + 1] * u); close() }
        drawArc(wire, 150f, 240f, false, Offset(46f * u, 1f * u), Size(8f * u, 7f * u), style = Stroke(0.9f * u, cap = StrokeCap.Round))
        stick(u, 50f, 8f, 32f, 15f, wire, 0.9f); stick(u, 50f, 8f, 68f, 15f, wire, 0.9f)
        val t = path(40f, 12f, 45f, 11f, 50f, 15f, 55f, 11f, 60f, 12f, 74f, 19f, 69f, 27f, 63f, 24f, 63f, 39f, 37f, 39f, 37f, 24f, 31f, 27f, 26f, 19f)
        drawPath(t, shirt.copy(alpha = 0.3f)); drawPath(t, shirt, style = Stroke(0.9f * u))
        block(u, 8f, 42f, 84f, 7f, tape.copy(alpha = 0.3f), 1.5f); edge(u, 8f, 42f, 84f, 7f, tape, 1.5f)
        for (i in 1..27) stick(u, 8f + i * 3f, 42f, 8f + i * 3f, if (i % 5 == 0) 46.5f else 44.5f, tape, 0.6f)
    }
    if (pad.all.isEmpty()) Nothing("Keep your sizes and the sizes of people that you buy for. Then you have them in the shop.")
    if (pad.all.none { it.name.equals("Me", true) }) BigButton("Add my sizes") { pad.edit(Keep.Rec().with("name" to "Me")) }
    GhostButton("Add a person") { pad.edit(Keep.Rec()) }
    searched(pad.all.sortedBy { if (it.name.equals("Me", true)) "" else it.name.lowercase() }, listOf("name"), "Find a person").forEach { r ->
        RecCard(pad, r, lines = SIZES.map { (key, label) -> if (r[key].isEmpty()) "" else "$label: ${r[key]}" })
    }
    pad.Dialogs("sizes", listOf(Field.Line("name", "Person", 40)) + SIZES.map { (key, label) -> Field.Line(key, label, 40) })
}
