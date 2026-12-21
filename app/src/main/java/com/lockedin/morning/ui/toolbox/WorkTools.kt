package com.lockedin.morning.ui.toolbox

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.DebtPayoff
import com.lockedin.morning.learn.FxPairs
import com.lockedin.morning.learn.GoalDate
import com.lockedin.morning.learn.NetWorthSum
import com.lockedin.morning.learn.OvertimePay
import com.lockedin.morning.learn.PayRate
import com.lockedin.morning.learn.RentShare
import com.lockedin.morning.learn.StackedDiscount
import com.lockedin.morning.learn.SubList
import com.lockedin.morning.learn.Timesheet
import com.lockedin.morning.learn.cash
import com.lockedin.morning.learn.shortNumber
import com.lockedin.morning.learn.typedNumber
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Bar
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

// The "Money and work" tools. Every result is a guide only.

@Composable
private fun GuideLine() =
    Text("A guide only, not financial advice.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = extra.muted)

@Composable
private fun Line(label: String, value: String, color: Color = Color.Unspecified, big: Boolean = false) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), color = if (big) color else extra.muted)
        Text(value, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
    }

@Composable
private fun CloseButton(what: String, onClick: () -> Unit) =
    IconButton(onClick) { Icon(Icons.Rounded.Close, "Remove $what") }

private fun monthsText(m: Int): String {
    val y = m / 12; val r = m % 12
    fun unit(n: Int, one: String) = "$n $one" + if (n == 1) "" else "s"
    return when {
        m < 1 -> "0 months"
        y == 0 -> unit(r, "month")
        r == 0 -> unit(y, "year")
        else -> "${unit(y, "year")} ${unit(r, "month")}"
    }
}

// ---- 1. Pay converter ----

@Composable
internal fun ColumnScope.SalaryTool() {
    var amount by rememberSaveable { mutableStateOf("") }
    var per by rememberSaveable { mutableIntStateOf(0) }
    var hours by rememberSaveable { mutableStateOf("40") }
    var weeks by rememberSaveable { mutableStateOf("52") }
    val kind = PayRate.Per.values()[per]
    val r = typedNumber(amount)?.let { PayRate.convert(it, kind, typedNumber(hours) ?: 0.0, typedNumber(weeks) ?: 0.0) }
    Chips(PayRate.Per.values().map { it.label }, per) { per = it }
    DecimalField(amount, "Pay for one ${kind.name.lowercase()}") { amount = it }
    DecimalField(hours, "Hours per week") { hours = it }
    DecimalField(weeks, "Weeks per year") { weeks = it }
    if (r == null) {
        Text("Type your pay. Hours per week can be 1 to 168. Weeks per year can be 1 to 53.", color = extra.muted)
    } else AppCard(Modifier.fillMaxWidth()) {
        Line("Per hour", cash(r.hour), tone.Gold)
        Line("Per week", cash(r.week), tone.Sky)
        Line("Per month", cash(r.month), tone.Mint)
        Line("Per year", cash(r.year), tone.Iris)
    }
    Text("All amounts are before tax. A month is one twelfth of a year. Paid holiday and extra pay are not in these sums.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    GuideLine()
}

// ---- 2. Overtime pay ----

@Composable
internal fun ColumnScope.OvertimeTool() {
    var rate by rememberSaveable { mutableStateOf("") }
    var regular by rememberSaveable { mutableStateOf("40") }
    var over by rememberSaveable { mutableStateOf("") }
    var mult by rememberSaveable { mutableIntStateOf(1) }
    var custom by rememberSaveable { mutableStateOf("1.75") }
    val m = if (mult < OvertimePay.MULTIPLIERS.size) OvertimePay.MULTIPLIERS[mult] else typedNumber(custom)
    val pay = m?.let { x -> typedNumber(rate)?.let { OvertimePay.pay(it, typedNumber(regular) ?: 0.0, typedNumber(over) ?: 0.0, x) } }
    DecimalField(rate, "Base pay per hour") { rate = it }
    DecimalField(regular, "Regular hours") { regular = it }
    DecimalField(over, "Overtime hours") { over = it }
    Text("Overtime multiplier", color = extra.muted)
    Chips(OvertimePay.MULTIPLIERS.map { "×${shortNumber(it)}" } + "Custom", mult) { mult = it }
    if (mult >= OvertimePay.MULTIPLIERS.size) DecimalField(custom, "Custom multiplier (1 or more)") { custom = it }
    if (pay == null) Text("Type your base pay per hour.", color = extra.muted) else AppCard(Modifier.fillMaxWidth()) {
        Line("Regular pay", cash(pay.regular))
        Line("Overtime pay", cash(pay.overtime), tone.Flame)
        Line("Total", cash(pay.total), tone.Gold, big = true)
    }
    Text("Before tax. Your contract may use other rules for overtime.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    GuideLine()
}

// ---- 3. Hours worked ----

@Composable
internal fun ColumnScope.TimesheetTool() {
    val ctx = LocalContext.current
    val locale = Locale.getDefault()
    val monday = remember { Timesheet.monday(LocalDate.now()) }
    val sheet = watch { Timesheet.read(App.settings.toolTimesheet, monday) }
    fun current() = Timesheet.read(App.settings.toolTimesheet, monday)
    fun save(s: Timesheet.Sheet) { App.settings.toolTimesheet = Timesheet.write(s) }
    var rate by rememberSaveable { mutableStateOf(sheet.rate) }
    var brk by rememberSaveable { mutableIntStateOf(0) }
    val week = Timesheet.weekMinutes(sheet)
    val pay = Timesheet.pay(week, typedNumber(rate))
    val is24 = DateFormat.is24HourFormat(ctx)

    fun pick(day: Int) {
        TimePickerDialog(ctx, { _, h, m ->
            val start = h * 60 + m
            TimePickerDialog(ctx, { _, h2, m2 -> save(Timesheet.add(current(), day, Timesheet.Entry(start, h2 * 60 + m2, Timesheet.BREAKS[brk]))) }, h, m, is24)
                .apply { setTitle("End time") }.show()
        }, 9, 0, is24).apply { setTitle("Start time") }.show()
    }

    AppCard(Modifier.fillMaxWidth()) {
        Text("This week", color = extra.muted)
        Text(Timesheet.hm(week), style = MaterialTheme.typography.headlineMedium, color = tone.Sky, fontWeight = FontWeight.Bold)
        if (pay != null) Line("Pay before tax", cash(pay), tone.Gold)
    }
    DecimalField(rate, "Pay per hour (optional)") { rate = it; save(current().copy(rate = it)) }
    Text("Unpaid break for the next entry", color = extra.muted)
    Chips(Timesheet.BREAKS.map { if (it == 0) "None" else "$it min" }, brk) { brk = it }
    sheet.days.forEachIndexed { d, entries ->
        val date = monday.plusDays(d.toLong())
        val dayName = DayOfWeek.of(d + 1).getDisplayName(TextStyle.FULL, locale)
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$dayName ${date.format(DateTimeFormatter.ofPattern("d MMM", locale))}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (entries.isNotEmpty()) Text(Timesheet.hm(Timesheet.dayMinutes(entries)), color = tone.Sky, fontWeight = FontWeight.Bold)
            }
            entries.forEachIndexed { i, e ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${Timesheet.clock(e.start)} – ${Timesheet.clock(e.end)}" + (if (e.breakMin > 0) ", break ${e.breakMin} min" else "") + " · ${Timesheet.hm(Timesheet.minutes(e))}", Modifier.weight(1f))
                    CloseButton("entry ${i + 1} on $dayName") { save(Timesheet.remove(current(), d, i)) }
                }
            }
            if (entries.size < Timesheet.MAX_ENTRIES) TextButton({ pick(d) }) { Text("Add hours on $dayName") }
        }
    }
    Text("The app keeps this week only. A new week starts empty. A night shift that ends after midnight counts to the next day.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    GuideLine()
}

// ---- 4. Stacked discounts ----

@Composable
internal fun ColumnScope.DiscountsTool() {
    var price by rememberSaveable { mutableStateOf("") }
    var steps by rememberSaveable { mutableIntStateOf(2) }
    var d1 by rememberSaveable { mutableStateOf("") }
    var d2 by rememberSaveable { mutableStateOf("") }
    var d3 by rememberSaveable { mutableStateOf("") }
    val list = listOf(d1, d2, d3).take(steps).map { (typedNumber(it) ?: 0.0) }
    val r = typedNumber(price)?.let { StackedDiscount.apply(it, list) }
    DecimalField(price, "Price") { price = it }
    DecimalField(d1, "First discount %") { d1 = it }
    if (steps >= 2) DecimalField(d2, "Second discount %") { d2 = it }
    if (steps >= 3) DecimalField(d3, "Third discount %") { d3 = it }
    if (steps < StackedDiscount.MAX_STEPS) GhostButton("Add another discount") { steps++ }
    if (steps > 1) TextButton({ steps--; if (steps < 3) d3 = ""; if (steps < 2) d2 = "" }) { Text("Remove the last discount") }
    if (r == null) Text("Type a price.", color = extra.muted) else AppCard(Modifier.fillMaxWidth()) {
        Line("You pay", cash(r.finalPrice), tone.Mint, big = true)
        Bar((r.finalPrice / (r.finalPrice + r.saved)).toFloat(), color = tone.Mint, height = 14.dp)
        Line("You save", cash(r.saved), tone.Gold)
        Line("Same as", "${shortNumber(Math.round(r.effectivePercent * 100) / 100.0)}% off", tone.Sky)
        Text("Each discount takes a share of the price that is left, so two discounts add up to less than their sum.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
    GuideLine()
}

// ---- 5. Currency by hand ----

@Composable
internal fun ColumnScope.FxTool() {
    val pairs = watch { FxPairs.read(App.settings.toolFx) }
    fun save(l: List<FxPairs.Pair>) { App.settings.toolFx = FxPairs.write(l) }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var rate by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    val rt = typedNumber(rate)?.takeIf { it > 0 }
    val amt = typedNumber(amount)
    val a = from.ifBlank { "First" }; val b = to.ifBlank { "Second" }

    Text("Type today's rate. The app does not look it up.", style = MaterialTheme.typography.titleMedium, color = tone.Gold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(from, { from = FxPairs.code(it) }, Modifier.weight(1f), singleLine = true, label = { Text("From, e.g. USD") },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
        OutlinedTextField(to, { to = FxPairs.code(it) }, Modifier.weight(1f), singleLine = true, label = { Text("To, e.g. EUR") },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
    }
    DecimalField(rate, "Rate: 1 $a is worth how many $b?") { rate = it }
    DecimalField(amount, "Amount") { amount = it }
    if (rt != null && amt != null) AppCard(Modifier.fillMaxWidth()) {
        Line("${cash(amt)} $a", "${cash(FxPairs.forward(amt, rt) ?: 0.0)} $b", tone.Mint, big = true)
        Line("${cash(amt)} $b", "${cash(FxPairs.backward(amt, rt) ?: 0.0)} $a", tone.Sky, big = true)
        Text("1 $b = ${shortNumber(1 / rt)} $a", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    } else Text("Type a rate and an amount.", color = extra.muted)
    GhostButton(if (pairs.any { it.from == from && it.to == to }) "Update this saved pair" else "Save this pair", Modifier.semantics { contentDescription = "Save this pair of money types with its rate" }) {
        if (rt != null && from.isNotBlank() && to.isNotBlank()) save(FxPairs.add(pairs, FxPairs.Pair(from, to, rt)))
    }
    if (pairs.isEmpty()) Text("Type both codes and a rate to save a pair. You can keep ${FxPairs.MAX}.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    else SectionTitle("Saved pairs")
    pairs.forEach { p ->
        AppCard(Modifier.fillMaxWidth(), onClick = { from = p.from; to = p.to; rate = shortNumber(p.rate) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${p.from} → ${p.to} · ${shortNumber(p.rate)}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                CloseButton("pair ${p.from} to ${p.to}") { save(pairs - p) }
            }
        }
    }
    if (pairs.isNotEmpty()) Text("Tap a pair to use it. Rates change, so type a fresh rate each time.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    GuideLine()
}

// ---- 6. Subscriptions ----

@Composable
internal fun ColumnScope.SubsTool() {
    val subs = watch { SubList.read(App.settings.toolSubs) }
    fun save(l: List<SubList.Sub>) { App.settings.toolSubs = SubList.write(l) }
    var name by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var cycle by rememberSaveable { mutableIntStateOf(1) }
    val p = typedNumber(price)
    val sorted = SubList.sorted(subs)
    val top = sorted.firstOrNull()?.monthly ?: 1.0

    AppCard(Modifier.fillMaxWidth()) {
        Line("Each month", cash(SubList.monthly(subs)), tone.Gold, big = true)
        Line("Each year", cash(SubList.yearly(subs)), tone.Sky)
        Text("${subs.size} of ${SubList.MAX} subscriptions", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    }
    OutlinedTextField(name, { name = it.replace("\n", "").take(SubList.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name") },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    DecimalField(price, "Price") { price = it }
    Text("How often do you pay?", color = extra.muted)
    Chips(SubList.Cycle.values().map { "Each ${it.label.lowercase()}" }, cycle) { cycle = it }
    BigButton("Add subscription", enabled = name.isNotBlank() && p != null && p > 0 && subs.size < SubList.MAX) {
        save(SubList.add(subs, SubList.Sub(name, p ?: 0.0, SubList.Cycle.values()[cycle]))); name = ""; price = ""
    }
    if (subs.size >= SubList.MAX) Text("The list is full. Remove one to add another.", color = extra.muted)
    if (sorted.isNotEmpty()) SectionTitle("Dearest first")
    sorted.forEach { s ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.name, style = MaterialTheme.typography.titleMedium)
                    Text("${cash(s.price)} each ${s.cycle.label.lowercase()} · ${cash(s.yearly)} a year", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
                Text(cash(s.monthly), color = tone.Gold, fontWeight = FontWeight.Bold)
                CloseButton(s.name) { save(subs - s) }
            }
            Bar((s.monthly / top).toFloat(), color = tone.Gold)
        }
    }
    if (sorted.isNotEmpty()) Text("The first number on the right is the cost of one month. A week counts as 52 a year.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    Text("This list stays on your phone.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    GuideLine()
}

// ---- 7. Rent splitter ----

private const val SEP = "\u001F"

@Composable
internal fun ColumnScope.RentTool() {
    val max = 8
    var total by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var count by rememberSaveable { mutableIntStateOf(2) }
    var names by rememberSaveable { mutableStateOf("") }
    var weights by rememberSaveable { mutableStateOf("") }
    fun at(src: String, i: Int) = src.split(SEP).getOrElse(i) { "" }
    fun put(src: String, i: Int, v: String) = List(max) { if (it == i) v else at(src, it) }.joinToString(SEP)
    val kind = RentShare.Mode.values()[mode]
    val colors = toolColors()
    val rent = typedNumber(total)?.takeIf { it > 0 }
    val w = List(count) { typedNumber(at(weights, it)) }
    val ready = rent != null && (kind == RentShare.Mode.Equal || w.all { it != null && it > 0 })
    val parts = if (ready) RentShare.split(Math.round(rent!! * 100), w.map { it ?: 1.0 }, kind) else emptyList()
    val sum = parts.sum().coerceAtLeast(1)

    DecimalField(total, "Total rent") { total = it }
    Chips(RentShare.Mode.values().map { it.label }, mode) { mode = it }
    Stepper("People", count, 2..max) { count = it }
    if (kind == RentShare.Mode.Income) Text("Type what each person earns in a month. Use the same unit for all.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    if (kind == RentShare.Mode.Room) Text("Type the size of each room, in the same unit for all.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    if (parts.isNotEmpty()) {
        Canvas(Modifier.fillMaxWidth().height(18.dp).clip(CircleShape).semantics { contentDescription = "Bar of the shares of the rent" }) {
            var x = 0f
            parts.forEachIndexed { i, c ->
                val wide = size.width * c / sum
                drawRect(colors[i % colors.size], Offset(x, 0f), androidx.compose.ui.geometry.Size(wide, size.height))
                x += wide
            }
        }
    }
    repeat(count) { i ->
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(16.dp).clip(CircleShape).background(colors[i % colors.size]))
                Text(at(names, i).ifBlank { "Person ${i + 1}" }, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (parts.isNotEmpty()) Text(cash(parts[i] / 100.0), style = MaterialTheme.typography.titleLarge, color = tone.Gold, fontWeight = FontWeight.Bold)
            }
            OutlinedTextField(at(names, i), { names = put(names, i, it.replace(SEP, "").take(24)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name (optional)") })
            if (kind != RentShare.Mode.Equal) DecimalField(at(weights, i), kind.weight) { weights = put(weights, i, it) }
            if (parts.isNotEmpty()) Text("${Math.round(parts[i] * 100.0 / sum)}% of the rent", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        }
    }
    if (rent == null) Text("Type the total rent.", color = extra.muted)
    else if (!ready) Text("Type a number above 0 for each person.", color = extra.muted)
    else Text("The shares add up to the full rent, to the cent.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    Text("This is a fair-share guide. Housemates can agree on any split they like.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    GuideLine()
}

// ---- 8. Net worth ----

@Composable
internal fun ColumnScope.NetWorthTool() {
    val lines = watch { NetWorthSum.read(App.settings.toolNetWorth) }
    fun save(l: List<NetWorthSum.Line>) { App.settings.toolNetWorth = NetWorthSum.write(l) }
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var debt by rememberSaveable { mutableIntStateOf(0) }
    val a = typedNumber(amount)
    val assets = NetWorthSum.assets(lines); val debts = NetWorthSum.debts(lines); val total = NetWorthSum.total(lines)

    AppCard(Modifier.fillMaxWidth()) {
        Line("Net worth", cash(total), if (total < 0) tone.Rose else tone.Mint, big = true)
        val mint = tone.Mint; val rose = tone.Rose
        if (assets + debts > 0) Canvas(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).semantics { contentDescription = "Assets compared with debts" }) {
            val share = (assets / (assets + debts)).toFloat()
            drawRect(mint, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, size.height))
            drawRect(rose, Offset(size.width * share, 0f), androidx.compose.ui.geometry.Size(size.width * (1 - share), size.height))
        }
        Line("Assets", cash(assets), tone.Mint)
        Line("Debts", cash(debts), tone.Rose)
    }
    Text("Your numbers stay on this phone. The app sends nothing.", style = MaterialTheme.typography.bodyMedium, color = tone.Sky)
    Chips(listOf("Asset: I own it", "Debt: I owe it"), debt) { debt = it }
    OutlinedTextField(name, { name = it.replace("\n", "").take(SubList.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (debt == 0) "Name, e.g. Savings" else "Name, e.g. Card") },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    DecimalField(amount, "Amount") { amount = it }
    BigButton(if (debt == 0) "Add asset" else "Add debt", enabled = name.isNotBlank() && a != null && a > 0 && lines.size < NetWorthSum.MAX) {
        save(NetWorthSum.add(lines, NetWorthSum.Line(debt == 1, name, a ?: 0.0))); name = ""; amount = ""
    }
    Text("${lines.size} of ${NetWorthSum.MAX} lines", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    for (isDebt in listOf(false, true)) {
        val group = lines.filter { it.debt == isDebt }
        if (group.isNotEmpty()) SectionTitle(if (isDebt) "Debts" else "Assets")
        group.forEach { l ->
            AppCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(cash(l.amount), color = if (isDebt) tone.Rose else tone.Mint, fontWeight = FontWeight.Bold)
                    CloseButton(l.name) { save(lines - l) }
                }
            }
        }
    }
    GuideLine()
}

// ---- 9. Debt payoff ----

@Composable
internal fun ColumnScope.PayoffTool() {
    var rows by rememberSaveable { mutableStateOf(";;\n;;") }
    var extraText by rememberSaveable { mutableStateOf("") }
    var pick by rememberSaveable { mutableIntStateOf(0) }
    val items = rows.split("\n").map { x -> List(3) { x.split(";").getOrElse(it) { "" } } }
    fun set(i: Int, at: Int, v: String) {
        rows = items.mapIndexed { j, x -> (if (j == i) x.mapIndexed { k, o -> if (k == at) v else o } else x).joinToString(";") }.joinToString("\n")
    }
    fun letter(i: Int) = "Debt ${'A' + i}"
    val ex = (typedNumber(extraText) ?: 0.0).coerceAtLeast(0.0)
    val valid = items.mapIndexedNotNull { i, x ->
        val b = typedNumber(x[0]); val r = typedNumber(x[1]); val m = typedNumber(x[2])
        if (b != null && b > 0 && r != null && r >= 0 && m != null && m >= 0) i to DebtPayoff.Debt(b, r, m) else null
    }
    val methods = DebtPayoff.Method.values()
    val results = if (valid.isEmpty()) emptyList() else methods.map { DebtPayoff.run(valid.map { it.second }, ex, it) }

    Text("Snowball pays the smallest debt first. Avalanche pays the highest rate first. Everything else gets its minimum.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    items.forEachIndexed { i, x ->
        AppCard(Modifier.fillMaxWidth()) {
            Text(letter(i), style = MaterialTheme.typography.titleMedium)
            DecimalField(x[0], "Balance") { set(i, 0, it) }
            DecimalField(x[1], "Yearly rate %") { set(i, 1, it) }
            DecimalField(x[2], "Minimum each month") { set(i, 2, it) }
        }
    }
    if (items.size < DebtPayoff.MAX_DEBTS) GhostButton("Add a debt") { rows += "\n;;" }
    if (items.size > 1) TextButton({ rows = rows.substringBeforeLast("\n") }) { Text("Remove ${letter(items.lastIndex)}") }
    DecimalField(extraText, "Extra each month (on top of the minimums)") { extraText = it }
    Text("Your pick", color = extra.muted)
    Chips(methods.map { it.label }, pick) { pick = it }
    if (results.isEmpty()) Text("Type a balance, a rate and a minimum for at least one debt.", color = extra.muted)
    results.forEachIndexed { k, res ->
        val best = results.minOf { it.interest }
        val chosen = k == pick
        AppCard(Modifier.fillMaxWidth(), color = if (chosen) extra.cardHigh else extra.card) {
            Text(methods[k].label + if (chosen) " · your pick" else "", style = MaterialTheme.typography.titleMedium, color = if (chosen) tone.Gold else Color.Unspecified)
            if (res.finished) {
                Line("Debt-free in", monthsText(res.months), tone.Mint, big = true)
                Line("Interest in total", cash(res.interest), tone.Rose)
                if (results.size == 2 && res.interest <= best + 0.005 && Math.abs(results[0].interest - results[1].interest) > 0.005) Text("Less interest", color = tone.Mint, style = MaterialTheme.typography.labelLarge)
                if (chosen && res.order.size > 1) Text("Order: " + res.order.joinToString(", then ") { letter(valid[it].first) }, style = MaterialTheme.typography.bodySmall, color = extra.muted)
            } else {
                Text("Not paid off in ${DebtPayoff.MAX_MONTHS} months (50 years). The payments are too small for the interest. Try a bigger minimum or extra amount.", color = tone.Rose)
                Line("Interest so far", cash(res.interest), tone.Rose)
            }
        }
    }
    Text("The sums use a fixed rate and the same payment each month. Real loans can differ, for example in fees and in the day that interest counts.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    GuideLine()
}

// ---- 10. Savings goal date ----

@Composable
internal fun ColumnScope.GoalDateTool() {
    val ctx = LocalContext.current
    val locale = Locale.getDefault()
    var goal by rememberSaveable { mutableStateOf("") }
    var saved by rememberSaveable { mutableStateOf("") }
    var monthly by rememberSaveable { mutableStateOf("") }
    var rate by rememberSaveable { mutableStateOf("0") }
    var target by rememberSaveable { mutableLongStateOf(0L) }
    val today = remember { LocalDate.now() }
    val g = typedNumber(goal)?.takeIf { it > 0 }
    val s = (typedNumber(saved) ?: 0.0).coerceAtLeast(0.0)
    val add = (typedNumber(monthly) ?: 0.0).coerceAtLeast(0.0)
    val pct = (typedNumber(rate) ?: 0.0).coerceIn(0.0, 100.0)
    val months = g?.let { GoalDate.months(it, s, add, pct) }
    val fmt = DateTimeFormatter.ofPattern("MMMM yyyy", locale)

    DecimalField(goal, "Goal amount") { goal = it }
    DecimalField(saved, "Already saved") { saved = it }
    DecimalField(monthly, "You add each month") { monthly = it }
    DecimalField(rate, "Yearly interest rate % (0 if none)") { rate = it }
    if (g == null) Text("Type your goal amount.", color = extra.muted) else AppCard(Modifier.fillMaxWidth()) {
        when {
            months == null -> Text("With these numbers you do not reach the goal in 100 years. Add more each month.", color = tone.Rose)
            months == 0 -> Text("You have already saved enough.", style = MaterialTheme.typography.titleLarge, color = tone.Mint)
            else -> {
                Text("You reach your goal in", color = extra.muted)
                Text(GoalDate.reach(YearMonth.from(today), months).format(fmt), style = MaterialTheme.typography.headlineMedium, color = tone.Mint, fontWeight = FontWeight.Bold)
                Text("That is in ${monthsText(months)}.", color = extra.muted)
                val points = remember(g, s, add, pct, months) {
                    val i = pct / 1200
                    val step = (months / 120).coerceAtLeast(1)
                    var b = s
                    val out = arrayListOf(b)
                    for (m in 1..months) { b = b * (1 + i) + add; if (m % step == 0 || m == months) out.add(b) }
                    out
                }
                val line = tone.Mint; val goalColor = tone.Gold; val track = extra.stroke
                Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "Line of your savings growing to the goal" }) {
                    val top = maxOf(g, points.max())
                    fun y(v: Double) = size.height - (v / top).toFloat() * (size.height - 6.dp.toPx()) - 3.dp.toPx()
                    drawLine(track, Offset(0f, size.height), Offset(size.width, size.height), 2.dp.toPx())
                    drawLine(goalColor, Offset(0f, y(g)), Offset(size.width, y(g)), 2.dp.toPx(), StrokeCap.Round)
                    val path = Path()
                    points.forEachIndexed { k, v ->
                        val x = size.width * k / (points.size - 1).coerceAtLeast(1)
                        if (k == 0) path.moveTo(x, y(v)) else path.lineTo(x, y(v))
                    }
                    drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
    if (g != null) {
        SectionTitle("Reach it by a date")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GhostButton(if (target == 0L) "Choose a date" else LocalDate.ofEpochDay(target).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)), Modifier.weight(1f)) {
                val d = if (target == 0L) today.plusYears(1) else LocalDate.ofEpochDay(target)
                DatePickerDialog(ctx, { _, y, m, day -> target = LocalDate.of(y, m + 1, day).toEpochDay() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
            }
            if (target != 0L) TextButton({ target = 0L }) { Text("Clear") }
        }
        if (target != 0L) {
            val n = GoalDate.monthsBetween(today, LocalDate.ofEpochDay(target))
            val need = GoalDate.monthlyNeeded(g, s, pct, n)
            AppCard(Modifier.fillMaxWidth()) {
                when {
                    need == null -> Text("Choose a date in a later month.", color = extra.muted)
                    need <= 0.0 -> Text("Your savings alone reach the goal by then. You do not need to add more.", color = tone.Mint)
                    else -> {
                        Text("Add each month for ${monthsText(n)}", color = extra.muted)
                        Text(cash(Math.ceil(need * 100) / 100), style = MaterialTheme.typography.headlineMedium, color = tone.Gold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    Text("Interest is added each month, then your deposit. Real accounts, fees and tax differ. Past gains do not promise future ones.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    GuideLine()
}
