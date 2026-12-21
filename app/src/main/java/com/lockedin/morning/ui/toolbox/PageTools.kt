package com.lockedin.morning.ui.toolbox

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Keep
import com.lockedin.morning.learn.Lines
import com.lockedin.morning.learn.Recipes
import com.lockedin.morning.ui.main.shortDay
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

// ---------- Recipe box

/** A pot with steam. [fill] is how much of the cooking is ticked off. */
@Composable
private fun Pot(fill: Float, says: String) {
    val pot = tone.Flame; val soup = tone.Gold; val steam = extra.muted
    Art(says) { u ->
        for (i in 0..2) {
            val x = 40f + i * 10f
            val p = Path().apply { moveTo(x * u, 16f * u); cubicTo((x - 5f) * u, 12f * u, (x + 5f) * u, 8f * u, x * u, 3f * u) }
            drawPath(p, steam.copy(alpha = 0.7f), style = Stroke(1.1f * u, cap = StrokeCap.Round))
        }
        block(u, 30f, 23f, 40f, 24f, pot.copy(alpha = 0.18f), 6f)
        if (fill > 0f) block(u, 32f, 45f - 20f * fill, 36f, 20f * fill, soup.copy(alpha = 0.7f), 4f)
        edge(u, 30f, 23f, 40f, 24f, pot, 6f)
        stick(u, 26f, 22f, 74f, 22f, pot, 2.4f); stick(u, 46f, 19f, 54f, 19f, pot, 2.4f)
        stick(u, 23f, 30f, 29f, 30f, pot, 2.4f); stick(u, 71f, 30f, 77f, 30f, pot, 2.4f)
    }
}

/** A line that you can tick off while you cook. */
@Composable
private fun Tick(text: String, on: Boolean, flip: () -> Unit) =
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { flip() }.heightIn(min = 48.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Checkbox(on, null)
        androidx.compose.material3.Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (on) extra.muted else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (on) TextDecoration.LineThrough else null)
    }

private fun servings(r: Keep.Rec) = r["serves"].toDoubleOrNull()?.toInt()?.coerceIn(1, 100) ?: 2

@Composable
internal fun ColumnScope.RecipesTool() {
    val pad = rememberPad(App.settings::toolRecipes, 200)
    var open by rememberSaveable { mutableLongStateOf(0L) }
    var ticked by rememberSaveable { mutableStateOf("") }
    var wanted by rememberSaveable { mutableIntStateOf(2) }
    val cook = pad.all.firstOrNull { it.id == open }
    if (cook == null) {
        Pot(0f, "A cooking pot")
        if (pad.all.isEmpty()) Nothing("Keep the recipes that you make again and again. Tick them off while you cook.")
        BigButton("Add a recipe", enabled = !pad.full) { pad.edit(Keep.Rec().with("serves" to "2")) }
        searched(pad.all, listOf("name", "ingredients"), "Find a recipe or an ingredient").forEach { r ->
            RecCard(pad, r, lines = listOf("${Recipes.lines(r["ingredients"]).size} ingredients · serves ${servings(r)}"),
                onClick = { open = r.id; ticked = ""; wanted = servings(r) }) {
                TextButton({ open = r.id; ticked = ""; wanted = servings(r) }) { Text("Cook") }
            }
        }
    } else {
        BackHandler { open = 0 }
        val ingredients = Recipes.lines(cook["ingredients"])
        val steps = Recipes.lines(cook["steps"])
        val done = ticked.split(",").filter { it.isNotEmpty() }.toSet()
        fun flip(key: String) { ticked = (if (key in done) done - key else done + key).joinToString(",") }
        val total = ingredients.size + steps.size
        Pot(if (total == 0) 0f else done.size.toFloat() / total, "Cooking pot. ${done.size} of $total ticked")
        Text(cook.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Stepper("Servings", wanted, 1..100) { wanted = it }
        val factor = wanted.toDouble() / servings(cook)
        if (total == 0) Nothing("No ingredients or steps yet. Tap Edit to add them.")
        if (ingredients.isNotEmpty()) {
            SectionTitle("Ingredients")
            AppCard(Modifier.fillMaxWidth()) { ingredients.forEachIndexed { i, l -> Tick(Recipes.scale(l, factor), "i$i" in done) { flip("i$i") } } }
        }
        if (steps.isNotEmpty()) {
            SectionTitle("Steps")
            AppCard(Modifier.fillMaxWidth()) { steps.forEachIndexed { i, l -> Tick("${i + 1}. $l", "s$i" in done) { flip("s$i") } } }
        }
        if (done.isNotEmpty()) GhostButton("Untick all") { ticked = "" }
        GhostButton("Edit") { ticked = ""; pad.edit(cook) }
        GhostButton("Back to all recipes") { open = 0 }
    }
    pad.Dialogs("recipe", listOf(
        Field.Line("name", "Name"), Field.Number("serves", "Serves how many?"),
        Field.Many("ingredients", "Ingredients, one on each line"), Field.Many("steps", "Steps, one on each line"),
    ))
}

// ---------- One line a day

private val MOODS = listOf("1" to "Bad", "2" to "Low", "3" to "Okay", "4" to "Good", "5" to "Great")

@Composable
private fun moodColor(mood: String): Color = when (mood) { "1" -> tone.Rose; "2" -> tone.Flame; "4" -> tone.Sky; "5" -> tone.Mint; else -> tone.Gold }

private fun moodName(mood: String) = MOODS.firstOrNull { it.first == mood }?.second ?: "Okay"

@Composable
internal fun ColumnScope.OneLineTool() {
    val pad = rememberPad(App.settings::toolLines, Lines.MAX)
    val today = LocalDate.now()
    var back by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.from(today).minusMonths(back.toLong())
    val locale = Locale.getDefault()
    fun write(day: LocalDate) = pad.edit(Lines.on(pad.all, day) ?: Keep.Rec().with("day" to day.toString(), "mood" to "3"))

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ back++ }, enabled = back < 1200) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Month before") }
        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleLarge)
        IconButton({ back-- }, enabled = back > 0) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month") }
    }
    val first = WeekFields.of(locale).firstDayOfWeek
    val lead = (month.atDay(1).dayOfWeek.value - first.value + 7) % 7
    AppCard(Modifier.fillMaxWidth()) {
        Row { for (i in 0..6) Text(first.plus(i.toLong()).getDisplayName(TextStyle.NARROW, locale), Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = fixedSp(12.dp), color = extra.muted) }
        (0 until lead + month.lengthOfMonth()).chunked(7).forEach { week ->
            Row {
                for (i in 0..6) {
                    val n = (week.getOrNull(i) ?: -1) - lead + 1
                    if (n < 1) Spacer(Modifier.weight(1f)) else {
                        val day = month.atDay(n)
                        val r = Lines.on(pad.all, day)
                        val dot = r?.let { moodColor(it["mood"]) }
                        Column(
                            Modifier.weight(1f).aspectRatio(0.85f).clip(RoundedCornerShape(8.dp))
                                .then(if (day == today) Modifier.border(1.dp, extra.muted, RoundedCornerShape(8.dp)) else Modifier)
                                .clickable(enabled = !day.isAfter(today)) { write(day) }
                                .semantics { contentDescription = shortDay(day) + (r?.let { ", ${moodName(it["mood"])}" } ?: ", no line") },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                        ) {
                            Text("$n", fontSize = fixedSp(12.dp), color = if (day.isAfter(today)) extra.stroke else MaterialTheme.colorScheme.onSurface)
                            Box(Modifier.size(9.dp).clip(CircleShape).background(dot ?: Color.Transparent))
                        }
                    }
                }
            }
        }
    }
    val now = Lines.on(pad.all, today)
    if (pad.all.isEmpty()) Nothing("One short line each day. In a year, you can read what you did on this day.")
    BigButton(if (now == null) "Write today's line" else "Change today's line", enabled = now != null || !pad.full) { write(today) }
    Lines.yearAgo(pad.all, today)?.let { r ->
        AppCard(Modifier.fillMaxWidth()) {
            Text("This day last year", style = MaterialTheme.typography.labelLarge, color = moodColor(r["mood"]))
            Text(r.name, style = MaterialTheme.typography.titleLarge)
        }
    }
    val sorted = pad.all.sortedByDescending { it["day"] }
    val hits = searched(sorted, listOf("name"), "Find a word in all lines")
    // Without a search: the lines of the month on the screen. With one: the newest hits.
    val shown = if (hits.size < sorted.size) hits.take(50) else sorted.filter { it["day"].startsWith(month.toString()) }
    shown.forEach { r ->
        val day = Keep.day(r["day"])
        RecCard(pad, r, lines = listOf(join(day?.let(::shortDay).orEmpty(), moodName(r["mood"])))) {
            Box(Modifier.padding(top = 18.dp, end = 4.dp).size(12.dp).clip(CircleShape).background(moodColor(r["mood"])))
        }
    }
    pad.Dialogs("line", listOf(Field.Line("name", "Your line", 140), Field.Pick("mood", "Mood", MOODS))) { r -> "the line of " + (Keep.day(r["day"])?.let(::shortDay) ?: "this day") }
}
