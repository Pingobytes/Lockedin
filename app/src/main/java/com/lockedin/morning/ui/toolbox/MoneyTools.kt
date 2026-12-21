package com.lockedin.morning.ui.toolbox

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.Deals
import com.lockedin.morning.learn.Percent
import com.lockedin.morning.learn.Split
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.learn.shortNumber
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import java.util.Locale

@Composable
internal fun ColumnScope.BillTool() {
    val locale = Locale.getDefault()
    val digits = WaitBuy.digits(locale)
    var total by rememberSaveable { mutableStateOf("") }
    var tip by rememberSaveable { mutableStateOf("0") }
    var up by rememberSaveable { mutableStateOf(false) }
    var people by rememberSaveable { mutableStateOf("1,1") }
    val shares = people.split(",").map { it.toIntOrNull() ?: 1 }
    fun set(l: List<Int>) { people = l.joinToString(",") }
    val cents = WaitBuy.parse(total, digits) ?: 0L
    val extraPct = (typedNumber(tip) ?: 0.0).coerceIn(0.0, 100.0)
    var unit = 1L
    repeat(digits) { unit *= 10 }
    val parts = Split.bill(cents, extraPct, shares, up, unit)
    val colors = toolColors()
    val empty = extra.stroke

    Canvas(Modifier.size(200.dp).semantics { contentDescription = "Pie of ${shares.size} shares" }) {
        var start = -90f
        val sum = shares.sum().toFloat()
        shares.forEachIndexed { i, s ->
            val sweep = 360f * s / sum
            drawArc(if (cents > 0) colors[i % colors.size] else empty, start, sweep - 1.5f, true)
            start += sweep
        }
    }
    DecimalField(total, "Bill total") { total = it }
    DecimalField(tip, "Tip %") { tip = it }
    Chips(listOf("0%", "5%", "10%", "15%", "20%"), listOf("0", "5", "10", "15", "20").indexOf(tip)) { tip = (it * 5).toString() }
    Stepper("People", shares.size, 1..20) { n -> set(List(n) { shares.getOrElse(it) { 1 } }) }
    SelectChip("Round each share up", up) { up = !up }
    if (cents > 0) {
        Text("To pay ${WaitBuy.money(parts.sum(), locale)}", style = MaterialTheme.typography.headlineMedium, color = tone.Gold)
        val spare = parts.sum() - Math.round(cents * (1 + extraPct / 100))
        if (spare > 0) Text("Rounding adds ${WaitBuy.money(spare, locale)}.", color = extra.muted)
    }
    SectionTitle("Shares")
    Text("Had more? Give that person 2 or 3 shares.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)
    shares.forEachIndexed { i, s ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(16.dp).clip(CircleShape).background(colors[i % colors.size]))
                Text("Person ${i + 1}", Modifier.weight(1f))
                Text(if (cents > 0) WaitBuy.money(parts[i], locale) else "–", style = MaterialTheme.typography.titleLarge)
            }
            Stepper("Shares", s, 1..9) { v -> set(shares.mapIndexed { j, o -> if (j == i) v else o }) }
        }
    }
}

@Composable
internal fun ColumnScope.BestPriceTool() {
    val locale = Locale.getDefault()
    val digits = WaitBuy.digits(locale)
    // One line for each item: "price;size;unit".
    var rows by rememberSaveable { mutableStateOf(";;G\n;;G") }
    val items = rows.split("\n").map { it.split(";") }
    fun set(i: Int, at: Int, v: String) {
        rows = items.mapIndexed { j, x -> (if (j == i) x.mapIndexed { k, o -> if (k == at) v else o } else x).joinToString(";") }.joinToString("\n")
    }
    val units = items.map { x -> Deals.Size.values().firstOrNull { it.name == x[2] } ?: Deals.Size.G }
    val kinds = items.indices.filter { items[it][0].isNotEmpty() && items[it][1].isNotEmpty() }.map { units[it].kind }.toSet()
    val mixed = kinds.size > 1
    val prices = items.mapIndexed { i, x -> Deals.unitPrice(WaitBuy.parse(x[0], digits), typedNumber(x[1].replace(',', '.')), units[i]) }
    val winners = if (mixed) emptySet() else Deals.winners(prices)
    val top = prices.filterNotNull().maxOrNull() ?: 1.0
    fun letter(i: Int) = ('A' + i).toString()
    fun shown(p: Double) = WaitBuy.money(Math.round(p), locale)

    val mint = tone.Mint; val sky = tone.Sky; val track = extra.stroke
    val grow by animateFloatAsState(if (prices.any { it != null }) 1f else 0f, tween(600), label = "grow")
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = "Unit price bars" }) {
        val cell = size.width / items.size
        prices.forEachIndexed { i, p ->
            val h = if (p == null || mixed) 6.dp.toPx() else (size.height * (p / top).toFloat() * grow).coerceAtLeast(6.dp.toPx())
            drawRoundRect(if (p == null || mixed) track else if (i in winners) mint else sky,
                Offset(cell * i + cell * 0.2f, size.height - h), Size(cell * 0.6f, h), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
        }
    }
    Row(Modifier.fillMaxWidth()) {
        items.indices.forEach { Text(letter(it), Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = if (it in winners) mint else extra.muted) }
    }
    Text(
        when {
            mixed -> "Use the same kind of size: all weight, all volume or all each."
            winners.size == 1 -> "Buy ${letter(winners.first())}: it is the cheapest ${Deals.perLabel(kinds.first())}."
            winners.size > 1 -> "It is a tie: ${winners.joinToString(" and ") { letter(it) }}."
            else -> "Type the price and size of 2 items."
        }, style = MaterialTheme.typography.titleMedium, color = if (winners.isNotEmpty()) mint else extra.muted,
    )
    items.forEachIndexed { i, x ->
        AppCard(Modifier.fillMaxWidth()) {
            Text("Item ${letter(i)}" + (prices[i]?.let { " · ${shown(it)} ${Deals.perLabel(units[i].kind)}" } ?: ""), style = MaterialTheme.typography.titleMedium)
            DecimalField(x[0], "Price") { set(i, 0, it) }
            DecimalField(x[1], "Size or number") { set(i, 1, it) }
            Chips(Deals.Size.values().map { it.label }, units[i].ordinal) { set(i, 2, Deals.Size.values()[it].name) }
        }
    }
    if (items.size < 4) GhostButton("Add an item") { rows += "\n;;${units.last().name}" }
    if (items.size > 2) TextButton({ rows = rows.substringBeforeLast("\n") }) { Text("Remove item ${letter(items.lastIndex)}") }
}

@Composable
private fun Donut(part: Float, color: Color, says: String) {
    val level by animateFloatAsState(part.coerceIn(0f, 1f), tween(600), label = "donut")
    val track = extra.stroke
    Canvas(Modifier.size(170.dp).semantics { contentDescription = says }) {
        val w = 24.dp.toPx()
        val at = Offset(w / 2, w / 2)
        val s = Size(size.width - w, size.height - w)
        drawArc(track, 0f, 360f, false, at, s, style = Stroke(w))
        drawArc(color, -90f, 360f * level, false, at, s, style = Stroke(w))
    }
}

@Composable
internal fun ColumnScope.PercentTool() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var x by rememberSaveable { mutableStateOf("") }
    var y by rememberSaveable { mutableStateOf("") }
    Chips(listOf("X% of Y", "X is what % of Y", "% change", "Discount"), mode) { mode = it; x = ""; y = "" }
    val a = typedNumber(x)
    val b = typedNumber(y)
    val labels = listOf("Percent (X)" to "Number (Y)", "Part (X)" to "Whole (Y)", "Old number" to "New number", "Price" to "Percent off")[mode]
    var answer = "?"
    var note = "Type both numbers."
    if (a != null && b != null) when (mode) {
        0 -> { answer = shortNumber(Percent.of(a, b)); note = "${shortNumber(a)}% of ${shortNumber(b)}" }
        1 -> Percent.what(a, b)?.let { answer = "${shortNumber(it)}%"; note = "${shortNumber(a)} of ${shortNumber(b)}" } ?: run { note = "The whole cannot be 0." }
        2 -> Percent.change(a, b)?.let { answer = "${shortNumber(abs(it))}%"; note = if (it > 0) "Up" else if (it < 0) "Down" else "No change" } ?: run { note = "The old number cannot be 0." }
        else -> { answer = shortNumber(Percent.discounted(a, b)); note = "You pay this. You save ${shortNumber(Percent.of(b, a))}." }
    }
    if (mode == 2) {
        // Two bars: before and after.
        val old = tone.Sky; val new = if ((b ?: 0.0) >= (a ?: 0.0)) tone.Mint else tone.Rose
        val top = maxOf(abs(a ?: 0.0), abs(b ?: 0.0)).coerceAtLeast(1e-9)
        Text("Before", color = extra.muted)
        Bar((abs(a ?: 0.0) / top).toFloat(), Modifier.fillMaxWidth(), old, 24.dp)
        Text("After", color = extra.muted)
        Bar((abs(b ?: 0.0) / top).toFloat(), Modifier.fillMaxWidth(), new, 24.dp)
    } else {
        val part = when (mode) { 0 -> a ?: 0.0; 1 -> if (a != null && b != null) Percent.what(a, b) ?: 0.0 else 0.0; else -> b ?: 0.0 }
        Donut((part / 100).toFloat(), tone.Iris, "$answer. $note")
    }
    Text(answer, style = MaterialTheme.typography.displaySmall, color = tone.Gold)
    Text(note, color = extra.muted)
    DecimalField(x, labels.first) { x = it }
    DecimalField(y, labels.second) { y = it }
}

private fun abs(v: Double) = kotlin.math.abs(v)
