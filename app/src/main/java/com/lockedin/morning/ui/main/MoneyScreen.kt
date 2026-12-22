package com.lockedin.morning.ui.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Money
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Tabs
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** [start]: 0 = spending, 1 = savings, 2 = bills. */
@Composable
fun MoneyScreen(start: Int, onBack: () -> Unit) = LifePage("Money", onBack) {
    var tab by rememberSaveable { mutableIntStateOf(start) }
    val state = watch { Money.state() }
    Tabs(listOf("Spending", "Savings", "Bills"), tab) { tab = it }
    when (tab) {
        0 -> Spending(state)
        1 -> Savings(state)
        else -> Bills(state)
    }
}

private fun money(v: Long) = WaitBuy.money(v, Locale.getDefault())
private fun parse(text: String) = WaitBuy.parse(text, WaitBuy.digits(Locale.getDefault()))

@Composable
private fun NameField(value: String, label: String, set: (String) -> Unit) =
    OutlinedTextField(value, { set(it.replace("\n", "").take(Money.MAX_NAME)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))

@Composable
private fun AmountField(value: String, label: String, set: (String) -> Unit) =
    OutlinedTextField(value, { set(it.take(14)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))

@Composable
private fun Remove(what: String, onClick: () -> Unit) = IconButton(onClick) { Icon(Icons.Rounded.Close, "Remove $what", tint = extra.muted) }

/** An envelope. The note inside is as high as the money that is left of the budget. Red and open when you are over. */
@Composable
private fun Envelope(left: Float?, over: Boolean, color: Color, modifier: Modifier) {
    val fill by animateFloatAsState(left?.coerceIn(0f, 1f) ?: 0f, tween(700), label = "envelope")
    val c = if (over) tone.Rose else color
    val paper = tone.Mint
    Canvas(modifier.semantics { contentDescription = if (left == null) "No budget" else if (over) "Over budget" else "${(left * 100).toInt()} percent left" }) {
        val w = size.width
        val h = size.height
        val top = h * 0.4f
        // The money slides down into the envelope as you spend it.
        if (fill > 0f) drawRoundRect(paper.copy(alpha = 0.8f), Offset(w * 0.18f, top - h * 0.36f * fill), Size(w * 0.64f, h * 0.45f), CornerRadius(w * 0.05f))
        val body = Path().apply { moveTo(w * 0.04f, top); lineTo(w * 0.5f, h * 0.68f); lineTo(w * 0.96f, top); lineTo(w * 0.96f, h * 0.95f); lineTo(w * 0.04f, h * 0.95f); close() }
        val line = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(body, c.copy(alpha = 0.3f))
        drawPath(body, c, style = line)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Spending(state: Money.State) {
    val now = YearMonth.from(Time.todayDate())
    var back by rememberSaveable { mutableIntStateOf(0) }
    val month = now.minusMonths(back.toLong())
    val list = Money.month(state, month)
    val total = Money.total(list)
    val by = Money.byCategory(list)
    var adding by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(Money.CATEGORIES[0]) }
    var note by rememberSaveable { mutableStateOf("") }
    var budgetFor by rememberSaveable { mutableStateOf<String?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }

    if (!adding) BigButton("Add spending") { adding = true; back = 0 }
    else {
        val v = parse(amount) ?: 0L
        AmountField(amount, "Amount") { amount = it }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Money.CATEGORIES.forEach { c -> SelectChip(c, category == c) { category = c } }
        }
        NameField(note, "Note (optional)") { note = it }
        BigButton("Save", enabled = v > 0) { Money.spend(v, category, note); amount = ""; note = ""; adding = false }
        GhostButton("Cancel") { adding = false }
    }

    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ back++ }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Month before") }
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.weight(1f), textAlign = TextAlign.Center, color = extra.muted)
            IconButton({ back-- }, enabled = back > 0) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Month after") }
        }
        Text(money(total), Modifier.fillMaxWidth(), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Text("spent", Modifier.fillMaxWidth(), color = extra.muted, textAlign = TextAlign.Center)
    }

    SectionTitle("Envelopes")
    Group {
        Money.CATEGORIES.forEachIndexed { i, c ->
            if (i > 0) GroupLine(16.dp)
            val spent = by[c] ?: 0L
            val budget = state.budgets[c] ?: 0L
            val over = budget > 0 && spent > budget
            Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Set the budget") { budgetFor = c }.semantics(mergeDescendants = true) {}.run { this }, verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(16.dp))
                Envelope(if (budget > 0) 1f - spent.toFloat() / budget else null, over, tone.Gold, Modifier.size(52.dp, 56.dp))
                Column(Modifier.weight(1f)) {
                    LineRow(null, c, when {
                        budget == 0L -> "${money(spent)} spent. Tap to set a budget."
                        over -> "${money(spent - budget)} over ${money(budget)}"
                        else -> "${money(budget - spent)} left of ${money(budget)}"
                    })
                }
            }
            if (budget > 0) Row { Spacer(Modifier.width(16.dp)); Bar(spent.toFloat() / budget, Modifier.weight(1f), if (over) tone.Rose else tone.Gold, 5.dp); Spacer(Modifier.width(16.dp)) }
        }
    }

    budgetFor?.let { c ->
        var text by remember(c) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { budgetFor = null },
            title = { Text("$c budget for a month") },
            text = { AmountField(text, "Amount") { text = it } },
            confirmButton = { TextButton(enabled = (parse(text) ?: 0L) > 0, onClick = { Money.change { Money.budget(it, c, parse(text) ?: 0L) }; budgetFor = null }) { Text("Save") } },
            dismissButton = {
                if (c in state.budgets) TextButton(onClick = { Money.change { Money.budget(it, c, 0) }; budgetFor = null }) { Text("Remove") }
                else TextButton(onClick = { budgetFor = null }) { Text("Cancel") }
            },
        )
    }

    if (list.isEmpty()) return Text("Nothing logged in this month. You type each thing yourself. There is no bank connection.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    SectionTitle("Log")
    val newest = list.asReversed()
    Group {
        newest.take(if (all) 200 else 8).forEachIndexed { i, x ->
            if (i > 0) GroupLine(16.dp)
            LineRow(null, x.note.ifEmpty { x.category }, "${x.category} · ${Time.parse(x.day)?.format(DateTimeFormatter.ofPattern("d MMM")) ?: x.day}", end = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(money(x.amount), style = MaterialTheme.typography.labelLarge)
                    Remove(x.note.ifEmpty { x.category }) { Money.change { Money.unspend(it, x.id) } }
                }
            })
        }
    }
    if (!all && newest.size > 8) GhostButton("Show more") { all = true }
}

/** A jar that fills with coins up to [fill]. A full jar gets a lid. */
@Composable
private fun SavingsJar(fill: Float, modifier: Modifier) {
    val level by animateFloatAsState(fill.coerceIn(0f, 1f), tween(900), label = "jar")
    val ink = MaterialTheme.colorScheme.onSurface
    val gold = tone.Gold
    val glass = tone.Sky.copy(alpha = 0.12f)
    val edge = extra.card
    val lid = tone.Mint
    Canvas(modifier.semantics { contentDescription = "A jar, ${(fill * 100).toInt()} percent full" }) {
        val w = size.width
        val h = size.height
        val jar = Path().apply {
            moveTo(w * 0.28f, h * 0.12f); lineTo(w * 0.28f, h * 0.2f)
            cubicTo(w * 0.06f, h * 0.28f, w * 0.08f, h * 0.4f, w * 0.08f, h * 0.5f); lineTo(w * 0.08f, h * 0.86f)
            cubicTo(w * 0.08f, h * 0.98f, w * 0.2f, h * 0.97f, w * 0.3f, h * 0.97f); lineTo(w * 0.7f, h * 0.97f)
            cubicTo(w * 0.8f, h * 0.97f, w * 0.92f, h * 0.98f, w * 0.92f, h * 0.86f); lineTo(w * 0.92f, h * 0.5f)
            cubicTo(w * 0.92f, h * 0.4f, w * 0.94f, h * 0.28f, w * 0.72f, h * 0.2f); lineTo(w * 0.72f, h * 0.12f)
        }
        drawPath(jar, glass)
        clipPath(jar) {
            val top = h * (0.97f - 0.72f * level)
            val coinW = w * 0.24f
            val coinH = h * 0.07f
            var y = h * 0.97f - coinH
            var row = 0
            while (y >= top - coinH / 2 && level > 0f) {
                for (n in -1..4) {
                    val at = Offset(w * 0.08f + n * coinW * 0.92f + (row % 2) * coinW * 0.46f, y)
                    drawOval(gold, at, Size(coinW, coinH))
                    drawOval(edge, at, Size(coinW, coinH), style = Stroke(1.dp.toPx()))
                }
                y -= coinH * 0.75f; row++
            }
        }
        val line = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(jar, ink, style = line)
        if (fill >= 1f) drawRoundRect(lid, Offset(w * 0.22f, h * 0.02f), Size(w * 0.56f, h * 0.12f), CornerRadius(w * 0.05f))
        else drawLine(ink, Offset(w * 0.24f, h * 0.11f), Offset(w * 0.76f, h * 0.11f), 4.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun Savings(state: Money.State) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var moveFor by rememberSaveable { mutableLongStateOf(0L) }

    if (adding || state.goals.isEmpty()) {
        if (state.goals.isEmpty()) SavingsJar(0.4f, Modifier.size(110.dp, 130.dp))
        NameField(name, "What do you save for?") { name = it }
        AmountField(target, "Goal amount") { target = it }
        val v = parse(target) ?: 0L
        BigButton("Start saving", enabled = name.isNotBlank() && v > 0 && state.goals.size < Money.MAX_GOALS) { Money.addGoal(name, v); name = ""; target = ""; adding = false }
        if (state.goals.isNotEmpty()) GhostButton("Cancel") { adding = false }
    } else BigButton("New goal", enabled = state.goals.size < Money.MAX_GOALS) { adding = true }

    state.goals.forEach { g ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SavingsJar(g.fill, Modifier.size(76.dp, 92.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.name, style = MaterialTheme.typography.titleMedium)
                    Text("${money(g.saved)} of ${money(g.target)}", style = MaterialTheme.typography.bodyMedium)
                    Text(if (g.full) "Goal reached" else "${money(g.target - g.saved)} to go", style = MaterialTheme.typography.bodySmall, color = if (g.full) tone.Mint else extra.muted)
                }
                Remove(g.name) { Money.change { Money.removeGoal(it, g.id) } }
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("Add or take out") { moveFor = g.id }
        }
    }

    state.goals.firstOrNull { it.id == moveFor }?.let { g ->
        var text by remember(g.id) { mutableStateOf("") }
        val v = parse(text) ?: 0L
        AlertDialog(
            onDismissRequest = { moveFor = 0 },
            title = { Text(g.name) },
            text = { AmountField(text, "Amount") { text = it } },
            confirmButton = { TextButton(enabled = v > 0, onClick = { Money.change { Money.save(it, g.id, v) }; moveFor = 0 }) { Text("Add") } },
            dismissButton = { TextButton(enabled = v > 0 && g.saved > 0, onClick = { Money.change { Money.save(it, g.id, -v) }; moveFor = 0 }) { Text("Take out") } },
        )
    }
}

/** This month as dots, one for each day. Days with a bill are big, today has a ring. */
@Composable
private fun MonthDots(bills: List<Money.Bill>) {
    val today = Time.todayDate()
    val length = today.lengthOfMonth()
    val days = bills.map { minOf(it.day, length) }.toSet()
    val dot = extra.stroke
    val mark = tone.Rose
    val ring = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = "Bill days this month: " + days.sorted().joinToString(", ") }) {
        val col = size.width / 11f
        val row = size.height / 3f
        for (d in 1..length) {
            val c = Offset(((d - 1) % 11 + 0.5f) * col, ((d - 1) / 11 + 0.5f) * row)
            drawCircle(if (d in days) mark else dot, if (d in days) minOf(col, row) * 0.34f else minOf(col, row) * 0.14f, c)
            if (d == today.dayOfMonth) drawCircle(ring, minOf(col, row) * 0.45f, c, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun Bills(state: Money.State) {
    val today = Time.todayDate()
    val notify = watch { App.settings.billNotify }
    var adding by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf("") }

    AppCard(Modifier.fillMaxWidth()) {
        Text("Each month", color = extra.muted)
        Text(money(Money.billsTotal(state)), style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(10.dp))
        MonthDots(state.bills)
    }
    if (adding || state.bills.isEmpty()) {
        NameField(name, "Bill or subscription") { name = it }
        AmountField(amount, "Amount each month") { amount = it }
        OutlinedTextField(day, { day = it.filter { c -> c.isDigit() }.take(2) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Due day of the month (1 to 31)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        val d = day.toIntOrNull() ?: 0
        BigButton("Save bill", enabled = name.isNotBlank() && d in 1..31 && state.bills.size < Money.MAX_BILLS) {
            Money.addBill(name, parse(amount) ?: 0L, d); name = ""; amount = ""; day = ""; adding = false
        }
        if (state.bills.isNotEmpty()) GhostButton("Cancel") { adding = false }
    } else BigButton("Add a bill", enabled = state.bills.size < Money.MAX_BILLS) { adding = true }

    if (state.bills.isNotEmpty()) Group {
        Money.upcoming(state, today).forEachIndexed { i, b ->
            if (i > 0) GroupLine(16.dp)
            val next = b.next(today)
            val due = when (next) {
                today -> "Due today"
                today.plusDays(1) -> "Due tomorrow"
                else -> "Due ${next.format(DateTimeFormatter.ofPattern("d MMM"))}"
            }
            LineRow(null, b.name, due, end = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(money(b.amount), style = MaterialTheme.typography.labelLarge)
                    Remove(b.name) { Money.change { Money.removeBill(it, b.id) } }
                }
            })
        }
    }
    NoticeRow("Tell me the day before", "Names only, never during a lock.", notify) { App.settings.billNotify = it }
}
