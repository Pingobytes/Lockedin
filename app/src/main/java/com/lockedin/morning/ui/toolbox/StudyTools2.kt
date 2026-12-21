package com.lockedin.morning.ui.toolbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Cite
import com.lockedin.morning.learn.Daily
import com.lockedin.morning.learn.Elements
import com.lockedin.morning.learn.Shapes
import com.lockedin.morning.learn.Vocab
import com.lockedin.morning.learn.WordGoal
import com.lockedin.morning.learn.Words
import com.lockedin.morning.learn.studyNum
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
import java.time.LocalDate

/** Study helpers: shape formulas, citations, writing goal, study words, periodic table. */

// ---------- Shape formulas

@Composable
internal fun ColumnScope.GeometryTool() {
    var shape by rememberSaveable { mutableIntStateOf(0) }
    var raw by rememberSaveable { mutableStateOf("") }
    val all = Shapes.Shape.values()
    val s = all[shape]
    val sizes = raw.split("\t").let { p -> List(5) { p.getOrElse(it) { "" } } }
    fun set(i: Int, v: String) { raw = sizes.mapIndexed { n, t -> if (n == i) v else t }.joinToString("\t") }
    Chips(all.map { it.title }, shape) { shape = it }
    s.sizes.forEachIndexed { i, label -> DecimalField(sizes[i], label) { set(i, it) } }
    val lines = Shapes.compute(s, s.sizes.indices.map { typedNumber(sizes[it]) })
    if (lines.isEmpty()) AppCard(Modifier.fillMaxWidth()) { Text("Type the sizes. Use numbers above 0.", color = extra.muted) }
    lines.forEach { l ->
        AppCard(Modifier.fillMaxWidth()) {
            StudyLine(l.label, studyNum(l.value, 3), tone.Mint, big = true)
            Text(l.formula, color = extra.muted)
        }
    }
    Text("Use one unit for all sizes. Areas are in square units. Volumes are in cubic units.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

// ---------- Citation helper

@Composable
private fun CiteCard(title: String, text: String, copied: Boolean, onCopy: () -> Unit) =
    AppCard(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = tone.Iris)
        Text(text.ifEmpty { "…" })
        GhostButton(if (copied) "Copied" else "Copy $title") { if (text.isNotEmpty()) onCopy() }
    }

@Composable
internal fun ColumnScope.CiteTool() {
    val ctx = LocalContext.current
    var raw by rememberSaveable { mutableStateOf("") }
    var copied by rememberSaveable { mutableStateOf("") }
    val f = raw.split("\t").let { p -> List(6) { p.getOrElse(it) { "" } } }
    fun set(i: Int, v: String) { raw = f.mapIndexed { n, t -> if (n == i) v else t }.joinToString("\t"); copied = "" }
    NameField(f[0], "Author (for example Jane Smith)") { set(0, it) }
    OutlinedTextField(f[1], { v -> set(1, v.filter { it.isDigit() }.take(4)) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Year") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    NameField(f[2], "Title of the page") { set(2, it) }
    NameField(f[3], "Site or publisher") { set(3, it) }
    NameField(f[4], "URL") { set(4, it) }
    NameField(f[5], "Date you read it (for example 5 March 2026)") { set(5, it) }
    var group by rememberSaveable { mutableStateOf(false) }
    SelectChip("The author is a group or a company", group) { group = !group; copied = "" }
    val src = Cite.Source(f[0], f[1], f[2], f[3], f[4], f[5], group)
    val ready = f[2].isNotBlank()
    val apa = if (ready) Cite.apa(src) else ""
    val mla = if (ready) Cite.mla(src) else ""
    if (!ready) Text("Type at least a title.", color = extra.muted)
    CiteCard("APA 7", apa, copied == "apa") { copyText(ctx, "APA 7 reference", apa); copied = "apa" }
    CiteCard("MLA 9", mla, copied == "mla") { copyText(ctx, "MLA 9 reference", mla); copied = "mla" }
    Text("Check your teacher's style guide. These are basic forms. In your document, put the APA title and the MLA site name in italics. APA does not need the date you read it.",
        style = MaterialTheme.typography.bodySmall, color = extra.muted)
}

// ---------- Writing goal

@Composable
internal fun ColumnScope.WordGoalTool() {
    val today = LocalDate.now().toEpochDay()
    val goal = WordGoal.decode(watch { App.settings.toolWordGoal })
    if (goal == null) {
        var target by rememberSaveable { mutableStateOf("") }
        var days by rememberSaveable { mutableStateOf("") }
        var done by rememberSaveable { mutableStateOf("") }
        WholeField(target, "Target words", max = 7) { target = it }
        WholeField(days, "Days left (today counts)", max = 3) { days = it }
        WholeField(done, "Words written so far", max = 7) { done = it }
        val t = target.toIntOrNull(); val d = days.toIntOrNull(); val w = done.toIntOrNull() ?: 0
        AppCard(Modifier.fillMaxWidth()) {
            if (t == null || t < 1 || d == null || d < 1) Text("Type the target and the days left.", color = extra.muted)
            else {
                StudyLine("Words each day", "${WordGoal.perDay(t, w, d)}", tone.Mint, big = true)
                StudyLine("Still to write", "${(t - w).coerceAtLeast(0)}")
            }
        }
        if (t != null && t >= 1 && d != null && d in 1..WordGoal.MAX_DAYS)
            BigButton("Save this goal") { App.settings.toolWordGoal = WordGoal.encode(WordGoal.Goal(t, d, today, w.coerceAtMost(9_999_999), emptyMap())) }
        Text("Saving keeps one goal on your phone. Then you can type your count each day.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        return
    }
    val left = WordGoal.daysLeft(goal, today)
    val written = WordGoal.written(goal)
    val need = WordGoal.todayTarget(goal, today)
    val count = WordGoal.todayCount(goal, today)
    var typed by rememberSaveable(today, goal.start) { mutableStateOf(if (count > 0) "$count" else "") }
    AppCard(Modifier.fillMaxWidth()) {
        StudyLine("Written", "$written of ${goal.target}", tone.Mint, big = true)
        Bar((written.toFloat() / goal.target).coerceIn(0f, 1f), Modifier.fillMaxWidth(), tone.Mint)
        Spacer(Modifier.height(4.dp))
        if (WordGoal.remaining(goal) == 0) Text("You reached your target. Well done!", color = tone.Mint)
        else if (left == 0) Text("The days are over. ${WordGoal.remaining(goal)} words are still to write.", color = tone.Rose)
        else {
            StudyLine("Days left", "$left")
            StudyLine("Words for today", "$need")
            val rest = (need - count).coerceAtLeast(0)
            Text(if (rest == 0) "You wrote enough today." else "$rest more words to write today.", color = extra.muted)
        }
    }
    WholeField(typed, "Words written today", max = 7) { v -> typed = v; App.settings.toolWordGoal = WordGoal.encode(WordGoal.withToday(goal, today, v.toIntOrNull() ?: 0)) }
    GhostButton("Delete this goal and start a new one") { App.settings.toolWordGoal = "" }
}

// ---------- Word of the day (study)

@Composable
internal fun ColumnScope.VocabTool() {
    val today = LocalDate.now()
    val list = Vocab.ALL
    val daily = Daily.index(today, list.size)
    var pick by rememberSaveable { mutableIntStateOf(-1) }
    val at = if (pick in list.indices) pick else daily
    val word = list[at]
    val favs = Words.read(watch { App.settings.toolVocabFav })
    val star = word.word in favs
    AppCard(Modifier.fillMaxWidth()) {
        Text(if (at == daily) "Study word of the day" else "Another word", style = MaterialTheme.typography.labelLarge, color = extra.muted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(word.word, Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, color = tone.Iris)
            IconButton({ App.settings.toolVocabFav = Words.write(if (star) favs - word.word else if (favs.size < Vocab.MAX_FAVS) listOf(word.word) + favs else favs) }) {
                Icon(if (star) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (star) "Remove ${word.word} from your stars" else "Star ${word.word}", tint = tone.Gold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(word.meaning, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("“${word.example}”", color = extra.muted)
    }
    if (!star && favs.size >= Vocab.MAX_FAVS) Text("You have ${Vocab.MAX_FAVS} stars. Remove one to add another.", style = MaterialTheme.typography.bodySmall, color = tone.Rose)
    BigButton("Another word") { pick = (list.indices - at).random() }
    if (at != daily) GhostButton("Back to today's word") { pick = -1 }
    if (favs.isNotEmpty()) SectionTitle("Your stars (${favs.size} of ${Vocab.MAX_FAVS})")
    favs.mapNotNull(Vocab::find).forEach { w ->
        AppCard(Modifier.fillMaxWidth(), onClick = { pick = list.indexOf(w) }) {
            Text(w.word, style = MaterialTheme.typography.titleMedium)
            Text(w.meaning, color = extra.muted)
        }
    }
}

// ---------- Periodic table

@Composable
internal fun ColumnScope.PeriodicTool() {
    var q by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableIntStateOf(0) }
    val hits = remember(q) { Elements.search(q) }
    val sel = Elements.ALL.getOrNull(open - 1)
    if (sel != null) AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(sel.symbol, style = MaterialTheme.typography.displayMedium, color = tone.Sky)
            com.lockedin.morning.ui.theme.Column(Modifier.weight(1f)) {
                Text(sel.name, style = MaterialTheme.typography.headlineSmall)
                Text("Atomic number ${sel.number}", color = extra.muted)
            }
        }
        StudyLine("Group name", sel.group)
        StudyLine("Period", "${sel.period}")
        StudyLine("Atomic mass", sel.mass ?: "Not given")
        if (sel.mass == null) Text("This element has no standard atomic mass.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        if (sel.number >= 109) Text("Its chemical properties are not known well. It is made in a lab.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        GhostButton("Close") { open = 0 }
    }
    OutlinedTextField(q, { q = it.take(20) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search by name, symbol or number") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) })
    if (hits.isEmpty()) Text("No element has that name.", color = extra.muted)
    Text("${hits.size} of ${Elements.ALL.size} elements. Tap one to open it.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    hits.forEach { e ->
        AppCard(Modifier.fillMaxWidth(), onClick = { open = e.number }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${e.number}", Modifier.weight(0.2f), color = extra.muted)
                Text(e.symbol, Modifier.weight(0.2f), style = MaterialTheme.typography.titleLarge, color = tone.Sky)
                com.lockedin.morning.ui.theme.Column(Modifier.weight(0.6f)) {
                    Text(e.name, style = MaterialTheme.typography.titleMedium)
                    Text(e.group, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
        }
    }
}
