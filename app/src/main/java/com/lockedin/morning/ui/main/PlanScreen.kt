package com.lockedin.morning.ui.main

import com.lockedin.morning.ui.theme.*
import androidx.compose.foundation.layout.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Plans

private class Preset(val name: String, val first: Int, val last: Int, val per: Int)

private val PRESETS = Plans.BOOKS.run {
    fun i(n: String) = indexOfFirst { it.name == n }
    listOf(Preset("John", i("John"), i("John"), 1), Preset("Mark", i("Mark"), i("Mark"), 1), Preset("Proverbs", i("Proverbs"), i("Proverbs"), 1),
        Preset("Psalms", i("Psalms"), i("Psalms"), 2), Preset("New Testament", Plans.OLD_BOOKS, lastIndex, 2), Preset("Whole Bible", 0, lastIndex, 4))
}

private fun sessions(n: Int) = if (n == 1) "1 session" else "$n sessions"

/** Make a reading plan: a part of the Bible, or pages of any book. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(onBack: () -> Unit) = GrowPage("New reading plan", onBack) { pad ->
    var bible by rememberSaveable { mutableStateOf(true) }
    var first by rememberSaveable { mutableIntStateOf(PRESETS[0].first) }
    var last by rememberSaveable { mutableIntStateOf(PRESETS[0].last) }
    var chapters by rememberSaveable { mutableIntStateOf(1) }
    var allBooks by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableStateOf("1") }
    var to by rememberSaveable { mutableStateOf("") }
    var pages by rememberSaveable { mutableIntStateOf(10) }

    fun start(p: Plans.Plan) { App.settings.studySubject = p.key; onBack() }

    LazyColumn(Modifier.fillMaxSize().padding(pad).imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectChip("📖 Bible", bible) { bible = true }
                SelectChip("📘 Another book", !bible) { bible = false }
            }
        }
        if (bible) {
            item {
                SectionTitle("What to read")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRESETS.forEach { p -> SelectChip(p.name, first == p.first && last == p.last) { first = p.first; last = p.last; chapters = p.per } }
                    SelectChip(if (allBooks) "Fewer books" else "All 66 books", false) { allBooks = !allBooks }
                }
            }
            if (allBooks) for ((name, range) in listOf("Old Testament" to (0 until Plans.OLD_BOOKS), "New Testament" to (Plans.OLD_BOOKS until Plans.BOOKS.size))) item {
                SectionTitle(name)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    range.forEach { i -> SelectChip(Plans.BOOKS[i].name, first == i && last == i) { first = i; last = i; chapters = 1 } }
                }
            }
            item {
                val r = Plans.range(first, last)
                val name = PRESETS.firstOrNull { it.first == first && it.last == last }?.name ?: Plans.BOOKS[first].name
                val plan = Plans.Plan("", name, Plans.BIBLE, r.first, r.last, chapters)
                SectionTitle("How much")
                FullCard {
                    IntSlider("Chapters each session", chapters, 1..10, format = { "$it" }) { chapters = it }
                    Summary(plan)
                }
                VerticalGap(16.dp)
                BigButton("Start: $name") { start(Plans.add(name, Plans.BIBLE, r.first, r.last, chapters)) }
            }
        } else item {
            val a = from.toIntOrNull() ?: 0
            val b = to.toIntOrNull() ?: 0
            val ok = title.isNotBlank() && a >= 1 && b >= a
            OutlinedTextField(title, { title = it.replace("\n", "").take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Book, for example Biology") })
            VerticalGap(10.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val num = KeyboardOptions(keyboardType = KeyboardType.Number)
                OutlinedTextField(from, { from = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), singleLine = true, label = { Text("First page") }, keyboardOptions = num)
                OutlinedTextField(to, { to = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), singleLine = true, label = { Text("Last page") }, keyboardOptions = num,
                    isError = b in 1 until a)
            }
            VerticalGap(14.dp)
            FullCard {
                IntSlider("Pages each session", pages, 1..50, format = { "$it" }) { pages = it }
                if (ok) Summary(Plans.Plan("", title.trim(), Plans.PAGES, a, b, pages))
                else SupportingText("Type the name of the book and the last page.")
            }
            VerticalGap(16.dp)
            BigButton("Start the plan", enabled = ok) { start(Plans.add(title, Plans.PAGES, a, b, pages)) }
        }
    }
}

@Composable
private fun Summary(p: Plans.Plan) {
    Text("${sessions(p.sessions)}. The first one is ${p.next()}.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
    SupportingText("If you miss a day, the plan waits for you.", modifier = Modifier.padding(top = 2.dp))
}

/** One plan on the Study page. */
@Composable
fun PlanCard(p: Plans.Plan) {
    var open by remember { mutableStateOf(false) }
    AppCard(Modifier.fillMaxWidth(), onClick = { open = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(p.fraction, Modifier.size(48.dp), color = tone.Mint, stroke = 5.dp) { Text(if (p.done) "✓" else p.emoji, fontSize = 18.sp, color = tone.Mint) }
            HorizontalGap(14.dp)
            Column(Modifier.weight(1f)) {
                Text(p.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                SupportingText(if (p.done) "Finished" else "Next: ${p.part(p.pos, p.end())}, ${sessions(p.sessions)} left")
            }
        }
    }
    if (open) PlanDialog(p) { open = false }
}

@Composable
private fun PlanDialog(p: Plans.Plan, onClose: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(p.title) },
        text = {
            Column {
                Bar(p.fraction, color = tone.Mint)
                VerticalGap(14.dp)
                PlanPlace(p)
                VerticalGap(10.dp)
                IntSlider(if (p.kind == Plans.BIBLE) "Chapters each session" else "Pages each session", p.per, 1..(if (p.kind == Plans.BIBLE) 10 else 50), format = { "$it" }) { Plans.setPer(p.id, it) }
                if (!p.done) SupportingText("${sessions(p.sessions)} left")
            }
        },
        confirmButton = { TextAction("Done", onClick = onClose) },
        dismissButton = { TextButton(onClick = { if (sure) { Plans.remove(p.id); onClose() } else sure = true }) { Text(if (sure) "Tap again to delete" else "Delete plan", color = tone.Rose) } },
    )
}

/** "You read up to John 3", with − and + to correct it. */
@Composable
fun PlanPlace(plan: Plans.Plan) {
    val p = watch { Plans.byId(plan.id) } ?: return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GhostButton("−", Modifier.width(52.dp)) { Plans.setPlace(p.id, p.pos - 1) }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SupportingText("You read up to")
            Text(p.place()?.replaceFirstChar { it.uppercase() } ?: "Not started", style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
        GhostButton("+", Modifier.width(52.dp)) { Plans.setPlace(p.id, p.pos + 1) }
    }
    if (p.done) com.lockedin.morning.ui.theme.PicText("🎉 You finished ${p.title}", style = MaterialTheme.typography.titleMedium, color = tone.Mint, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
}
