@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lockedin.morning.ui.main

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Column
import kotlinx.coroutines.*

@Composable
internal fun DiscoveryBar(open: (String) -> Unit) = AppCard(padding = PaddingValues(12.dp)) {
    val day = Time.dayOf(rememberNow(30_000))
    val round = watch { Trail.get(QuickStudy.KEY) }.let { QuickStudy.read(it,day) }
    val progress = watch { Trail.get(FeedRound.KEY) }.let { FeedRound.read(it,day).answers.size }
    val ongoing = round != null && !round.finished && (round.done > 0 || round.retry)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BigButton(if (ongoing) "Resume study" else "Study now", Modifier.weight(1f)) { open("discover/start") }
        GhostButton("Explore", Modifier.weight(1f)) { open("discover/home") }
    }
    if (progress in 1 until FeedRound.SIZE) {
        Text("Continue feed  ·  $progress of ${FeedRound.SIZE} answered", Modifier.fillMaxWidth()
            .clickable { open("discover/feed") }.padding(top = 14.dp, bottom = 6.dp),
            color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun DiscoveryScreen(id: String, back: () -> Unit, open: (String) -> Unit) {
    val tool = Discovery.tools.find { it.id == id }
    if (tool == null && id != "home") { LifePage("Explore", back) { Library(open) }; return }
    LaunchedEffect(id) { if (tool != null) Trail.visit(id) }
    if (id == "feed") { DiscoveryFeed(back, open); return }
    LifePage(tool?.title ?: "Explore", back) {
        when (id) {
            "home" -> Library(open)
            "oral", "interest", "debate", "language", "job" -> Conversation(id, open)
            "command", "radio", "book" -> AudioLab(id, open)
            "morning", "exit", "forecast", "adaptive", "recovery", "intent" -> PhoneLab(id)
            "film", "mission", "mystery", "tree", "map", "pet", "world", "season", "return" -> Adventure(id, open)
            else -> Knowledge(id, open)
        }
    }
}

@Composable
internal fun DText(s: String) = Text(if (com.lockedin.morning.learn.ease.Ease.now.plain) com.lockedin.morning.learn.ease.Ease.plain(s, com.lockedin.morning.learn.ease.Ease.now.terms) ?: s else s, Modifier.fillMaxWidth(), color = extra.muted)

@Composable
internal fun DField(label: String, text: String, max: Int = 500, change: (String) -> Unit) {
    // Android can close a page in the background. The cursor and the open field come back with the page.
    var v by rememberSaveable(stateSaver = androidx.compose.ui.text.input.TextFieldValue.Saver) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(text)) }
    var open by rememberSaveable { mutableStateOf(false) }
    val again = remember { open }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { if (again) runCatching { focus.requestFocus() } }
    val shown = if (v.text == text) v else androidx.compose.ui.text.input.TextFieldValue(text, androidx.compose.ui.text.TextRange(minOf(v.selection.end, text.length)))
    androidx.compose.material3.OutlinedTextField(shown, { n -> val cut = if (n.text.length > max) n.copy(text = n.text.take(max)) else n; val new = cut.text != text; v = cut; if (new) change(cut.text) },
        Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { open = it.isFocused },
        label = { Text(label) }, maxLines = if (max > 500) 7 else 3, shape = RoundedCornerShape(16.dp))
}

@Composable
internal fun Choices(names: List<String>, chosen: String, select: (String) -> Unit) =
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        names.forEach { name -> SelectChip(name, chosen == name) { select(name) } }
    }

@Composable
internal fun DLink(title: String, detail: String, click: () -> Unit) =
    AppCard(Modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(15.dp), onClick = click) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = extra.muted)
            }
            More()
        }
    }

@Composable
private fun Library(open: (String) -> Unit) {
    DLink("Study desk","Plan lessons, track projects, rehearse exits and explore Motion lab"){open("desk/home")}
    var filter by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val fav = watch { if (App.settings.adaptLibrary && Trail.items("visits").size >= 4) Trail.favourites() else emptyList() }
    val adapt = watch { App.settings.adaptLibrary }
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(!adapt || fav.size < 4) }
    if (filter.isBlank()) ActionsLink(open)
    DField("Find an activity", filter) { filter = it }
    @Composable fun links(items: List<Discovery.Tool>) {
        Group {
            items.forEachIndexed { i, t ->
                if (i > 0) GroupLine(16.dp)
                Column(Modifier.fillMaxWidth().clickable {
                    open(Discovery.route(t.id))
                }.padding(16.dp)) {
                    Text(t.title, style = MaterialTheme.typography.titleMedium)
                    Text(t.detail, color = extra.muted)
                }
            }
        }
    }
    if (filter.isNotBlank()) {
        val hits = Discovery.tools.filter { (it.title + " " + it.detail).contains(filter.trim(), true) }
        if (hits.isEmpty()) DText("No activities match.") else links(hits)
    } else {
        if (fav.isNotEmpty()) {
            SectionTitle("Often used")
            links(fav)
            GhostButton(if (expanded) "Collapse library" else "All 30 activities") { expanded = !expanded }
        }
        if (expanded || fav.isEmpty()) Discovery.groups.forEach { (title, items) ->
            SectionTitle(title)
            links(items)
        }
    }
}

@Composable
internal fun ExitPracticeButton() {
    var practice by remember { mutableStateOf(false) }
    GhostButton("Practise emergency exits") { practice = true }
    if (practice) androidx.compose.ui.window.Dialog(onDismissRequest = { practice = false }) {
        AppCard {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PhoneLab("exit")
                GhostButton("Close practice") { practice = false }
            }
        }
    }
}

@Composable
private fun PhoneLab(id: String) {
    val s = App.settings
    when (id) {
        "adaptive" -> {
            SwitchRow("Show frequent activities first", watch { s.adaptLibrary }, "Uses your last 40 visits to Explore, Study and Life activities on this phone. All activities remain searchable.") { s.adaptLibrary = it }
            val n = watch { Trail.items("visits").size }
            GhostButton("Clear $n visits") { Trail.set("visits", "") }
        }
        "intent" -> {
            SwitchRow("Ask after three minutes", watch { s.checkPurpose }, "During an active gate pass, see your original reason again. Leave early or use the time left.") { s.checkPurpose = it }
            DText("Applies to new timed passes through the mindful gate. Emergency passes are exempt.")
        }
        "morning" -> {
            SwitchRow("Fit my locked lesson", watch { s.smartMorning }, "Use short offline lessons when time is tight. After your leave time, lessons stay unlocked for the rest of the day.") { s.smartMorning = it }
            IntSlider("Leave by", watch { s.leaveBy }, 0..1435, 5, { Time.hhmm(it) }) { s.leaveBy = it }
            val minute = rememberNow(15_000) / 60_000
            val mins = key(minute) { watch { Discovery.morningMinutes() } }
            DText(if (mins == null) "No more deadlines today." else "$mins min available now. We reserve 45 seconds for the quiz. The lesson lock ends at the deadline even if you’re still studying.")
        }
        "recovery" -> {
            DText("If a video fails or stops moving for 18 seconds, tap Unlock now, retry from your saved place or switch to an offline lesson. A deliberate pause keeps your place.")
            DText("Hold to exit stays visible over the video. If the lesson or quiz fails to load or takes over 18 seconds, you can unlock immediately.")
        }
        "forecast" -> {
            val hours by produceState<List<Int>?>(null) {
                value = App.db.events().since("gate_open", Time.now() - 28L * 86400000).map {
                    java.time.Instant.ofEpochMilli(it.t).atZone(Time.zone()).hour
                }
            }
            DText("Most likely times to open a distracting app, based on the last 28 days of gate passes.")
            hours?.let { h ->
                if (h.isEmpty()) DText("No timed passes yet. Come back after using the mindful gate.")
                for ((hour, n) in Discovery.forecast(h)) AppCard {
                    Text("${Time.hhmm(hour * 60)} – ${Time.hhmm(((hour + 1) % 24) * 60)}   ·   $n of ${h.size} opens")
                    Bar(n.toFloat() / h.size)
                }
            }
        }
        "exit" -> {
            val locks = listOf("Lesson","Morning","Night","Study","Exam hall","Focus","Daily limit","Gate","Time up")
            var name by remember { mutableStateOf(locks.first()) }
            var dialog by remember { mutableStateOf(false) }
            var tried by androidx.compose.runtime.saveable.rememberSaveable {
                mutableStateOf(arrayListOf<String>())
            }
            val strict = name !in listOf("Gate", "Time up")
            val modes = mapOf("Hold only" to "hold", "Type" to "type", "Wait" to "wait")
            var mode by remember { mutableStateOf(modes.entries.firstOrNull { it.value == s.exitMode }?.key ?: "Hold only") }
            DText("Simulation only. Practise your selected exit gesture. Three short taps also exit. No lock, pause or history entry is created.")
            Choices(locks, name) { name = it }
            if (strict) {
                Text("Try an exit mode", style = MaterialTheme.typography.titleMedium)
                Choices(modes.keys.toList(), mode) { mode = it }
                if (mode != "Hold only") DText("Choose Real emergency to skip the extra step. Practice won’t change your settings.")
            }
            AppCard(Modifier.fillMaxWidth(), color = Color(0xFF172849)) {
                HoldToExit(Modifier.align(if(s.exitLeft)Alignment.Start else Alignment.End),urgent={
                    if(name !in tried) tried=ArrayList(tried+name)
                }) { dialog = true }
                Text("$name  ·  practice", color = Color.White)
            }
            Text("${tried.size} of ${locks.size} practised")
            if (name in tried) Text("You got out safely.")
            if (dialog) ExitDialog("practice · $name", strict = strict,
                lesson = name == "Lesson", practiceMode = modes.getValue(mode), onDismiss = { dialog = false }) {
                dialog = false
                if (name !in tried) tried = ArrayList(tried + name)
            }
        }
    }
}
