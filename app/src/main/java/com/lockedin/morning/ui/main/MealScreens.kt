package com.lockedin.morning.ui.main

import android.content.Intent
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.lockedin.morning.core.CookAlarms
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.CookTimers
import com.lockedin.morning.learn.Meals
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Ring
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val words = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

private fun dayName(d: LocalDate) = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)

/** Seven plates in a row and a half: a plate with food for each day that has a dinner. */
@Composable
private fun WeekPlates(filled: List<Boolean>, today: Int) {
    val plate = MaterialTheme.colorScheme.onSurface
    val empty = extra.stroke
    val mark = MaterialTheme.colorScheme.primary
    val food = listOf(tone.Flame, tone.Mint, tone.Gold, tone.Rose, tone.Sky, tone.Iris, tone.Flame)
    Canvas(Modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = "${filled.count { it }} of 7 dinners are planned" }) {
        val w = size.width / 4f
        val r = minOf(w * 0.4f, size.height * 0.22f)
        filled.forEachIndexed { i, on ->
            val c = if (i < 4) Offset(w * (i + 0.5f), size.height * 0.27f) else Offset(w * (i - 3f), size.height * 0.74f)
            drawCircle(if (on) plate.copy(alpha = 0.12f) else empty.copy(alpha = 0.25f), r, c)
            drawCircle(if (on) plate else empty, r, c, style = Stroke(3.dp.toPx()))
            drawCircle(empty, r * 0.66f, c, style = Stroke(1.5.dp.toPx()))
            if (on) {
                drawCircle(food[i], r * 0.3f, c + Offset(-r * 0.2f, -r * 0.08f))
                drawCircle(food[(i + 2) % 7], r * 0.22f, c + Offset(r * 0.24f, -r * 0.14f))
                drawCircle(food[(i + 4) % 7], r * 0.22f, c + Offset(r * 0.1f, r * 0.24f))
            }
            if (i == today) drawLine(mark, c + Offset(-r * 0.5f, r + 7.dp.toPx()), c + Offset(r * 0.5f, r + 7.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
        }
    }
}

// ------------------------------------------------------------------ the week

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealsScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Meals", onBack) {
    rememberNow(60_000)
    val state = watch { Meals.state() }
    val timers = watch { CookTimers.all() }
    val today = Time.todayDate()
    var ahead by rememberSaveable { mutableIntStateOf(0) }
    val days = Meals.days(today, ahead)
    var open by rememberSaveable { mutableStateOf("") }
    var typed by rememberSaveable { mutableStateOf("") }
    var none by rememberSaveable { mutableStateOf("") }
    fun edit(d: LocalDate) { open = d.toString(); typed = state.dinner(d); none = "" }

    WeekPlates(days.map { state.dinner(it).isNotEmpty() }, days.indexOf(today))
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        SelectChip("This week", ahead == 0) { ahead = 0; open = "" }
        SelectChip("Next week", ahead == 1) { ahead = 1; open = "" }
    }
    val free = days.firstOrNull { !it.isBefore(today) && state.dinner(it).isEmpty() }
    if (open.isEmpty() && free != null) BigButton(if (free == today) "Plan tonight" else "Plan ${dayName(free)}") { edit(free) }
    days.forEach { d ->
        val dinner = state.dinner(d)
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().clickable { if (open == d.toString()) open = "" else edit(d) }) {
                Text(if (d == today) "Tonight" else dayName(d), style = MaterialTheme.typography.labelLarge, color = if (d == today) MaterialTheme.colorScheme.primary else extra.muted)
                Text(dinner.ifEmpty { "Tap to plan" }, style = MaterialTheme.typography.titleMedium, color = if (dinner.isEmpty()) extra.muted else MaterialTheme.colorScheme.onSurface)
            }
            if (open == d.toString()) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(typed, { typed = it.replace("\n", "").take(Meals.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Dinner") }, keyboardOptions = words)
                Spacer(Modifier.height(10.dp))
                BigButton("Save") { Meals.plan(d, typed); open = "" }
                Spacer(Modifier.height(8.dp))
                GhostButton("Surprise me") {
                    val pick = Meals.surprise(state, d) { n -> (0 until n).random() }
                    if (pick != null) { Meals.plan(d, pick); typed = pick; none = "" }
                    else none = if (state.meals.isEmpty()) "Save some meals in My meals first." else "All your meals are used this week."
                }
                if (none.isNotEmpty()) Text(none, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                if (state.meals.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.meals.forEach { m -> SelectChip(m.name, dinner.equals(m.name, ignoreCase = true)) { Meals.plan(d, m.name); open = "" } }
                    }
                }
                if (dinner.isNotEmpty()) TextButton(onClick = { Meals.plan(d, ""); open = "" }) { Text("Clear this day") }
            }
        }
    }
    val need = state.shop.count { !it.done }
    Group {
        LineRow(Icons.Rounded.ShoppingCart, "Shopping list", if (need > 0) "$need to buy" else "Empty", tint = tone.Mint, onClick = { onOpen("shopping") }, end = { More() })
        GroupLine()
        LineRow(Icons.Rounded.MenuBook, "My meals", "${state.meals.size} saved", tint = tone.Gold, onClick = { onOpen("mymeals") }, end = { More() })
        GroupLine()
        val running = timers.count { !it.done(System.currentTimeMillis()) }
        LineRow(Icons.Rounded.Timer, "Cook timers", if (running > 0) "$running running" else "Several at once", tint = tone.Rose, onClick = { onOpen("cooktimers") }, end = { More() })
    }
}

// ------------------------------------------------------------------ saved meals

/** A pot with steam. */
@Composable
private fun PotArt() {
    val ink = MaterialTheme.colorScheme.onSurface
    val body = tone.Flame
    val steam = extra.muted
    Canvas(Modifier.size(150.dp, 110.dp).semantics { contentDescription = "A pot on the stove" }) {
        val u = size.width / 150f
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        for (i in 0..2) {
            val x = 55f + i * 20f
            drawPath(Path().apply { moveTo(x * u, 36f * u); cubicTo((x - 9) * u, 26f * u, (x + 9) * u, 18f * u, x * u, 6f * u) }, steam, style = Stroke(3f * u, cap = StrokeCap.Round))
        }
        drawRoundRect(body, at(30f, 52f), Size(90f * u, 50f * u), CornerRadius(12f * u))
        drawRoundRect(ink, at(24f, 44f), Size(102f * u, 10f * u), CornerRadius(5f * u))
        drawLine(ink, at(66f, 42f), at(84f, 42f), 6f * u, StrokeCap.Round)
        drawLine(ink, at(30f, 66f), at(14f, 62f), 7f * u, StrokeCap.Round)
        drawLine(ink, at(120f, 66f), at(136f, 62f), 7f * u, StrokeCap.Round)
    }
}

@Composable
fun MyMealsScreen(onBack: () -> Unit) = LifePage("My meals", onBack) {
    val state = watch { Meals.state() }
    var editing by rememberSaveable { mutableLongStateOf(-1L) } // -1 = none, 0 = a new meal.
    var name by rememberSaveable { mutableStateOf("") }
    var list by rememberSaveable { mutableStateOf("") }
    PotArt()
    if (editing >= 0 || state.meals.isEmpty()) {
        OutlinedTextField(name, { name = it.replace("\n", "").take(Meals.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Meal name") }, keyboardOptions = words)
        OutlinedTextField(list, { list = it.take(800) }, Modifier.fillMaxWidth(), minLines = 3, label = { Text("Ingredients, one on each line") }, keyboardOptions = words)
        BigButton("Save meal", enabled = name.isNotBlank()) {
            Meals.saveMeal(editing.coerceAtLeast(0), name, Meals.ingredients(list)); editing = -1; name = ""; list = ""
        }
        if (state.meals.isNotEmpty()) GhostButton("Cancel") { editing = -1; name = ""; list = "" }
    } else BigButton("Add a meal", enabled = state.meals.size < Meals.MAX_MEALS) { editing = 0; name = ""; list = "" }
    if (state.meals.isNotEmpty()) Group {
        state.meals.sortedBy { it.name.lowercase() }.forEachIndexed { i, m ->
            if (i > 0) GroupLine(16.dp)
            LineRow(null, m.name, m.ingredients.joinToString(", ").ifEmpty { "No ingredients" },
                onClick = { editing = m.id; name = m.name; list = m.ingredients.joinToString("\n") },
                end = { IconButton(onClick = { Meals.change { Meals.removeMeal(it, m.id) }; if (editing == m.id) { editing = -1; name = ""; list = "" } }) { Icon(Icons.Rounded.Close, "Remove ${m.name}", tint = extra.muted) } })
        }
    }
}

// ------------------------------------------------------------------ shopping

/** A basket that holds more things as the list grows. */
@Composable
private fun Basket(need: Int, got: Int) {
    val ink = MaterialTheme.colorScheme.onSurface
    val weave = tone.Gold
    val food = listOf(tone.Mint, tone.Rose, tone.Flame, tone.Sky, tone.Iris)
    Canvas(Modifier.size(170.dp, 110.dp).semantics { contentDescription = "A basket. $need to buy, $got ticked" }) {
        val u = size.width / 170f
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        for (i in 0 until minOf(got, 10)) drawCircle(food[i % 5], 13f * u, at(45f + (i % 5) * 20f, 52f - (i / 5) * 17f))
        drawArc(ink, 180f, 180f, false, at(45f, 8f), Size(80f * u, 90f * u), style = Stroke(5f * u, cap = StrokeCap.Round))
        drawPath(Path().apply { moveTo(20f * u, 54f * u); lineTo(150f * u, 54f * u); lineTo(132f * u, 104f * u); lineTo(38f * u, 104f * u); close() }, weave)
        for (i in 1..4) drawLine(ink.copy(alpha = 0.35f), at(20f + i * 26f, 58f), at(38f + i * 19f, 101f), 3f * u)
        drawLine(ink, at(16f, 54f), at(154f, 54f), 8f * u, StrokeCap.Round)
    }
}

@Composable
fun ShoppingScreen(onBack: () -> Unit, onOpen: (String) -> Unit) = LifePage("Shopping list", onBack) {
    val ctx = LocalContext.current
    val state = watch { Meals.state() }
    var item by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val got = state.shop.count { it.done }
    fun add() { if (item.isNotBlank()) { Meals.addShop(Meals.ingredients(item)); item = ""; note = "" } }

    Basket(state.shop.size - got, got)
    val home = watch { com.lockedin.morning.core.Household.now() }
    Group { LineRow(Icons.Rounded.Groups, home?.let { "The list of ${it.name}" } ?: "Share a list with your home", home?.let { if (it.toBuy > 0) "${it.toBuy} to buy" else "Nothing to buy" } ?: "When one person ticks the milk, it is ticked for all.", tint = tone.Iris, onClick = { onOpen("household") }, end = { More() }) }
    OutlinedTextField(item, { item = it.replace("\n", "").take(200) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Add an item") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }))
    BigButton("Add", enabled = item.isNotBlank() && state.shop.size < Meals.MAX_SHOP) { add() }
    GhostButton("Add this week's ingredients") {
        val names = Meals.weekIngredients(state, Time.todayDate())
        Meals.addShop(names)
        note = if (names.isEmpty()) "No ingredients yet. Plan dinners from My meals with ingredients." else "This week's ingredients are on the list."
    }
    if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    if (state.shop.isNotEmpty()) Group {
        state.shop.sortedBy { it.done }.forEachIndexed { i, x ->
            if (i > 0) GroupLine(16.dp)
            Row(Modifier.fillMaxWidth().toggleable(x.done, role = Role.Checkbox) { _ -> Meals.change { Meals.tick(it, x.id) } }, verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(14.dp))
                Icon(if (x.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (x.done) tone.Mint else extra.muted)
                Spacer(Modifier.width(12.dp))
                androidx.compose.material3.Text(x.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    color = if (x.done) extra.muted else MaterialTheme.colorScheme.onSurface, textDecoration = if (x.done) TextDecoration.LineThrough else null)
                IconButton(onClick = { Meals.change { Meals.removeShop(it, x.id) } }) { Icon(Icons.Rounded.Close, "Remove ${x.name}", tint = extra.muted) }
            }
        }
    }
    if (got > 0) GhostButton("Clear ticked") { Meals.change { Meals.clearTicked(it) } }
    val text = Meals.shareText(state.shop)
    if (text.isNotEmpty()) GhostButton("Share the list") {
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share the list"))
    }
}

// ------------------------------------------------------------------ cook timers

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookTimersScreen(onBack: () -> Unit) = LifePage("Cook timers", onBack) {
    val ctx = LocalContext.current
    val timers = watch { CookTimers.all() }
    val now = rememberNow(500)
    var name by rememberSaveable { mutableStateOf("") }
    var min by rememberSaveable { mutableIntStateOf(10) }
    val exact = rememberNow(3000).let { CookAlarms.exact(ctx) }

    if (timers.isEmpty()) PotArt()
    timers.sortedBy { it.end }.forEach { t ->
        val done = t.done(now)
        AppCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(if (done) 1f else t.leftMs(now).toFloat() / t.length, Modifier.size(72.dp), color = if (done) tone.Mint else tone.Flame, stroke = 8.dp) {
                    if (done) Icon(Icons.Rounded.CheckCircle, "Done", tint = tone.Mint)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.name, style = MaterialTheme.typography.titleMedium)
                    Text(if (done) "Ready" else Time.clock(((t.leftMs(now) + 999) / 1000).toInt()), style = MaterialTheme.typography.headlineMedium)
                }
                IconButton(onClick = { CookAlarms.cancel(ctx, t.id); CookTimers.save(CookTimers.all().filter { it.id != t.id }) }) {
                    Icon(Icons.Rounded.Close, "Remove ${t.name}", tint = extra.muted)
                }
            }
        }
    }
    val ask = rememberAskNotices()
    OutlinedTextField(name, { name = it.replace("\n", "").take(CookTimers.MAX_NAME) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Name, for example Rice") }, keyboardOptions = words)
    BigButton("Start $min min", enabled = timers.size < CookTimers.MAX) {
        CookTimers.add(CookTimers.all(), name, min, System.currentTimeMillis())?.let { list ->
            CookTimers.save(list); CookAlarms.set(ctx, list.last()); name = ""; ask()
        }
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CookTimers.MINUTES.forEach { m -> SelectChip("$m min", min == m) { min = m } }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Minutes", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { min = (min - 1).coerceIn(CookTimers.LENGTHS) }, Modifier.semantics { contentDescription = "One minute less" }) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text("$min", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { min = (min + 1).coerceIn(CookTimers.LENGTHS) }, Modifier.semantics { contentDescription = "One minute more" }) { Text("+", style = MaterialTheme.typography.titleLarge) }
    }
    Text("Timers go on when the app is closed. The sound is your notification sound.", style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
    if (!exact) {
        Text("With the app closed, Android can ring some minutes late. Let the app run in the background to ring on time.",
            style = MaterialTheme.typography.bodySmall, color = extra.muted, textAlign = TextAlign.Center)
        GhostButton("Ring on time") { requestBattery(ctx) }
    }
}
