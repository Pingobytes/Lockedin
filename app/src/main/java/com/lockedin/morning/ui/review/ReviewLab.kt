package com.lockedin.morning.ui.review

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.CardKind
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.coach.Order
import com.lockedin.morning.learn.ease.Parts
import com.lockedin.morning.learn.film.Film
import com.lockedin.morning.ui.focus.Bars
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.*
import com.lockedin.morning.ui.make.AddPhoto
import com.lockedin.morning.ui.make.photo
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------- in the review itself

/** After a break of two weeks, the first look has no result for the schedule. */
@Composable
internal fun Reviewing(done: (Int, Int) -> Unit) {
    var probe by remember { mutableStateOf<Pair<Int, List<Card>>?>(null) }
    var step by rememberSaveable { mutableStateOf("load") }
    val marks = remember { mutableStateListOf<Pair<Card, Int>>() }
    LaunchedEffect(Unit) { if (step == "load") { val all = withContext(Dispatchers.IO) { App.db.cards().all() }; val n = Order.away(all, Time.now()); probe = n to Order.probe(all); step = if (n >= 14 && probe!!.second.size >= 3) "ask" else "go" } else if (step == "test" || step == "result") step = "go" }
    val p = probe
    when {
        step == "go" -> ReviewSession(limit = 30, controls = true, onFinish = done)
        p == null -> Text("Loading…", Modifier.padding(24.dp))
        step == "ask" -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            Text("Welcome back after ${p.first} days", style = MaterialTheme.typography.headlineSmall)
            Text("Try ${p.second.size} cards first. They only show what is still there. Nothing counts, and no card changes its date.")
            BigButton("Take a first look") { step = "test" }
            Link("Go straight to the review") { step = "go" }
        }
        step == "test" -> ReviewSession(limit = p.second.size, load = { p.second }, test = { c, r -> marks += c to r }) { _, _ -> step = "result" }
        else -> {
            val names by names()
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
                Text("${marks.count { it.second > Fsrs.AGAIN }} of ${marks.size} are still there", style = MaterialTheme.typography.headlineSmall)
                Bars(marks.groupBy { it.first.videoId }.map { (id, l) -> val n = l.count { it.second > Fsrs.AGAIN }; Triple(names[id] ?: "Other", n.toFloat() / l.size, "$n of ${l.size}") })
                Text("Start with the topic that has the lowest bar. A short review today is enough.")
                BigButton("Start the review") { step = "go" }
                Link("Stop here") { done(0, 0) }
            }
        }
    }
}

@Composable private fun names(): State<Map<String, String>> = produceState(emptyMap()) { value = withContext(Dispatchers.IO) { App.db.videos().cardTitles().associate { it.id to it.title } } }

/** "Why this card?" against the card after it, and against a card of your choice. */
@Composable
internal fun Before(now: Card, next: Card?) {
    val t = Time.now()
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (next != null) Text("Before “${next.front.take(60)}”: ${Order.why(now, next, t, Order.state)}", style = MaterialTheme.typography.bodySmall)
        if (Order.state.after[now.id] != null) Text("You recalled the definition of this card before, so this harder card can come now.", style = MaterialTheme.typography.bodySmall)
    }
}

/** A right choice with a reason that belongs to a different choice. */
@Composable
internal fun SayWhy(card: Card) {
    var open by remember(card.id) { mutableStateOf(false) }
    var text by remember(card.id) { mutableStateOf("") }
    if (!open) { Link("Say why it is right") { open = true }; return }
    DField("It is right because", text, 300) { text = it }
    val clash = remember(text) { if (text.trim().split(' ').size < 3) "" else Order.clash(card.optionList(), card.answer, text) }
    if (clash.isNotEmpty()) Text("$clash Read both again before you go on.", color = tone.Gold)
    else if (text.trim().split(' ').size >= 3) DText("Your reason and your answer do not disagree. This check compares words only.")
}

/** Older cards with the main words of the next lesson. */
@Composable
internal fun OlderFirst(id: String, words: List<String>) {
    var open by remember { mutableStateOf(false) }
    val cards by produceState(emptyList<Card>(), id, words) { value = withContext(Dispatchers.IO) { val w = CreatorFeed.keywords((App.db.videos().get(id)?.title.orEmpty()) + " " + words.joinToString(" ")); Order.before(App.db.cards().all(), w, id) } }
    if (cards.isEmpty()) return
    CardBox { Head("This lesson builds on older cards"); DText(cards.joinToString("\n") { "· " + it.front.take(80) }); Link(if (cards.size == 1) "Review it first" else "Review these ${cards.size} first") { open = true } }
    if (open) Dialog({ open = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize()) { Column(Modifier.systemBarsPadding()) { Link("Close") { open = false }; ReviewSession(cards.size, Modifier.weight(1f), load = { cards }) { _, _ -> open = false } } }
    }
}

/** Good questions of a quiz that failed as a whole. */
@Composable
internal fun KeptQuestions() {
    val h = hold(Rest.shelf); val scope = rememberCoroutineScope()
    if (h.v.isEmpty()) { DText("When a quiz has a bad question, the app keeps the good ones here. There are none now."); return }
    DText("These questions come from quizzes that were not complete. Keep a question as a card, or remove it.")
    h.v.forEach { q -> CardBox {
        Text(q.q, style = MaterialTheme.typography.titleSmall); DText(q.title)
        q.options.forEachIndexed { i, o -> Text((if (i == q.answer) "✓ " else "· ") + o, color = if (i == q.answer) tone.Mint else extra.muted) }
        Row { Link("Keep as a card") { h.set(h.v - q); scope.launch(Dispatchers.IO) { App.db.cards().insertAll(listOf(Card(videoId = q.video, kind = CardKind.MCQ, front = q.q, back = q.options[q.answer], options = q.options.joinToString("\n"), answer = q.answer, explain = q.explain, at = q.at))) } }
            Link("Remove") { h.set(h.v - q) } }
    } }
}

// ---------------------------------------------------------------------- the page

private class Desk(val cards: List<Card>, val videos: List<Video>, val names: Map<String, String>, val s: Order.State, val edit: ((Order.State) -> Order.State) -> Unit) {
    fun name(id: String) = names[id] ?: videos.firstOrNull { it.id == id }?.title ?: "Other cards"
    val sources = cards.groupBy { it.videoId }.entries.sortedByDescending { it.value.size }.map { it.key }
    val notes by lazy { videos.filter { it.notes.isNotBlank() || Notes.isNote(it.id) }.map { Order.Note(it.id, it.title, it.notes, java.time.Instant.ofEpochMilli(if (it.completedAt > 0) it.completedAt else it.addedAt).atZone(Time.zone()).toLocalDate().toString()) } +
        Texts.all().map { Order.Note(it.id, it.title, it.text, java.time.Instant.ofEpochMilli(it.id.filter(Char::isDigit).toLongOrNull()?.takeIf { n -> n > 1_500_000_000_000 } ?: Time.now()).atZone(Time.zone()).toLocalDate().toString()) } }
}

@Composable
internal fun ReviewLab() {
    var loaded by remember { mutableStateOf<Triple<List<Card>, List<Video>, Map<String, String>>?>(null) }
    var state by remember { mutableStateOf(Order.state) }
    var tab by rememberSaveable { mutableStateOf("Order") }
    val cards by remember { App.db.cards().watchAll() }.collectAsState(null)
    LaunchedEffect(cards) { cards?.let { c -> loaded = withContext(Dispatchers.IO) { Triple(c, App.db.videos().doneNow(), App.db.videos().cardTitles().associate { it.id to it.title }) } } }
    Choices(listOf("Order", "Dates", "Speak", "Recognise", "Near miss", "Evidence", "Map", "Places", "Three views", "Real things", "Notes"), tab) { tab = it }
    val l = loaded ?: run { DText("Loading…"); return }
    val d = remember(l, state) { Desk(l.first, l.second, l.third, state) { f -> Order.edit(f); state = Order.state } }
    when (tab) {
        "Order" -> Rules(d)
        "Dates" -> Dates(d)
        "Speak" -> Speak(d)
        "Recognise" -> Recognise(d)
        "Near miss" -> NearMiss(d)
        "Evidence" -> Evidence(d)
        "Map" -> Rebuild(d)
        "Places" -> Places()
        "Three views" -> Views()
        "Real things" -> Things(d)
        else -> Topics(d)
    }
}

/** One card out of all: type some words of it. */
@Composable
private fun PickCard(d: Desk, label: String, chosen: Long, change: (Long) -> Unit) {
    var text by remember { mutableStateOf("") }
    d.cards.firstOrNull { it.id == chosen }?.let { Text("$label: ${it.front.take(90)}"); Link("Choose a different card") { change(0) }; return }
    DField("$label: some words of it", text, 60) { text = it }
    val hits = if (text.length < 2) d.cards.take(3) else d.cards.filter { text.lowercase() in (it.front + it.back).lowercase() }.take(6)
    hits.forEach { c -> DLink(c.front.take(80), d.name(c.videoId)) { text = ""; change(c.id) } }
    if (hits.isEmpty()) DText("No card has these words.")
}

@Composable
private fun Rules(d: Desk) {
    val s = d.s
    CardBox {
        Head("One card of each idea first")
        DText("When many cards ask for the same detail, the first one comes early and the others later.")
        Tick("Mix by ideas", s.concepts) { on -> d.edit { it.copy(concepts = on) } }
        if (s.concepts) { val n = remember(d.cards) { val due = d.cards.filter { it.state != 0 && !it.suspended && it.due <= Time.now() }.take(400); due.size to Order.groups(due).size }; DText("${n.first} due cards are about ${n.second} ideas.") }
    }
    CardBox {
        Head("A hard card waits for its definition")
        var hard by rememberSaveable { mutableLongStateOf(0) }; var first by rememberSaveable { mutableLongStateOf(0) }
        PickCard(d, "Problem card", hard) { hard = it }
        if (hard != 0L) PickCard(d, "Definition card", first) { first = it }
        Link("Connect them", hard != 0L && first != 0L && hard != first) { d.edit { it.copy(after = it.after + (hard to first)) }; hard = 0; first = 0 }
        s.after.forEach { (a, b) -> val x = d.cards.firstOrNull { it.id == a }; val y = d.cards.firstOrNull { it.id == b }
            Text("${x?.front?.take(60) ?: "Deleted card"} · ${if (Order.known(y)) "ready" else "waits for “${y?.front?.take(50) ?: "a deleted card"}”"}"); Link("Remove") { d.edit { it.copy(after = it.after - a) } } }
    }
    CardBox {
        Head("Keep an old skill alive")
        DText("Choose a small number of cards for each week. The other cards of this source wait.")
        PickSource(d, s.keep.keys) { id -> d.edit { it.copy(keep = it.keep + (id to 5)) } }
        s.keep.forEach { (id, n) -> Fine(d.name(id).take(40), n, 1, 50, " a week") { v -> d.edit { it.copy(keep = it.keep + (id to v)) } }; Link("Study it normally") { d.edit { it.copy(keep = it.keep - id) } } }
    }
    CardBox {
        Head("Wait for a large screen")
        DText("Cards with small drawings come only on a tablet or a wide window.")
        var c by rememberSaveable { mutableLongStateOf(0) }
        PickCard(d, "Card", c) { c = it }
        Link("Wait for a large screen", c != 0L) { d.edit { it.copy(big = it.big + c) }; c = 0 }
        s.big.forEach { id -> Text(d.cards.firstOrNull { it.id == id }?.front?.take(70) ?: "Deleted card"); Link("Show it here again") { d.edit { it.copy(big = it.big - id) } } }
    }
    CardBox {
        Head("New words wait for a text")
        DText("A new word comes when one of your texts, notes or captions has it.")
        PickSource(d, s.wait) { id -> d.edit { it.copy(wait = it.wait + id) } }
        val words by produceState<Set<String>?>(null, s.wait) { value = if (s.wait.isEmpty()) emptySet() else withContext(Dispatchers.IO) { Order.reading() } }
        s.wait.forEach { id -> val fresh = d.cards.filter { it.videoId == id && it.state == 0 }; val w = words
            Text(d.name(id)); if (w != null) { val n = fresh.count { c -> Film.words(c.front + " " + c.back).any { it in w } }; DText("$n of ${fresh.size} new words are in a text now.") }
            Link("Do not wait") { d.edit { it.copy(wait = it.wait - id) } } }
    }
    CardBox {
        Head("Compare two cards")
        var a by rememberSaveable { mutableLongStateOf(0) }; var b by rememberSaveable { mutableLongStateOf(0) }
        PickCard(d, "First card", a) { a = it }; if (a != 0L) PickCard(d, "Second card", b) { b = it }
        val x = d.cards.firstOrNull { it.id == a }; val y = d.cards.firstOrNull { it.id == b }
        if (x != null && y != null && a != b) { val front = listOf(x, y).sortedWith(compareBy({ it.state == 0 }, { it.due })); Text("“${front[0].front.take(60)}” comes first. ${Order.why(front[0], front[1], Time.now(), s)}") }
    }
}

@Composable
private fun PickSource(d: Desk, without: Set<String>, add: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Link(if (open) "Close the list" else "Choose a source") { open = !open }
    if (open) d.sources.filter { it !in without }.take(25).forEach { id -> DLink(d.name(id), "${d.cards.count { it.videoId == id }} cards") { open = false; add(id) } }
}

private val week = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

@Composable
private fun Dates(d: Desk) {
    val s = d.s
    CardBox {
        Head("Review day on a journey")
        DText("Keep the day of your home for some days. Then your new cards and your review day do not jump.")
        val here = Time.zone(); val ends = Order.ends(s, Time.now(), here)
        Text("The review day ends here on ${week[ends.dayOfWeek.value - 1]} at %d:%02d.".format(ends.hour, ends.minute))
        if (s.zone.isEmpty()) {
            var zone by rememberSaveable { mutableStateOf(here.id) }; var days by rememberSaveable { mutableIntStateOf(4) }
            DField("Time zone of your home", zone, 40) { zone = it }
            val ok = runCatching { java.time.ZoneId.of(zone.trim()) }.isSuccess
            if (!ok) java.time.ZoneId.getAvailableZoneIds().filter { zone.trim().length > 2 && zone.trim().replace(' ', '_').lowercase() in it.lowercase() }.sorted().take(5).forEach { z -> Link(z) { zone = z } }
            Fine("Keep it for", days, 1, 30, " days") { days = it }
            Link("Keep the day of my home", ok) { d.edit { it.copy(zone = zone.trim(), zoneUntil = Time.todayDate().plusDays(days.toLong() - 1).toString()) } }
        } else { Text(if (s.zoneUntil >= Time.today()) "${s.zone} counts until ${s.zoneUntil}." else "The local day counts again since ${s.zoneUntil}."); Link("Use the local day now") { d.edit { it.copy(zone = "", zoneUntil = "") } } }
    }
    CardBox {
        Head("A weekly mix of topics that look alike")
        DText("On this day the review starts with cards that change between the topics, also when they are not due.")
        Choices(listOf("Off") + week, if (s.mixDay == 0) "Off" else week[s.mixDay - 1]) { v -> d.edit { it.copy(mixDay = week.indexOf(v) + 1) } }
        if (s.mixDay > 0) { PickSource(d, s.mix) { id -> d.edit { it.copy(mix = it.mix + id) } }
            s.mix.forEach { id -> Row(verticalAlignment = Alignment.CenterVertically) { Text(d.name(id), Modifier.weight(1f)); Link("Remove") { d.edit { it.copy(mix = it.mix - id) } } } }
            if (s.mix.size < 2) DText("Choose two topics or more.") }
    }
    CardBox {
        Head("Rehearse at the hour of the assessment")
        DText("The app reminds you 7, 3 and 1 days before, up to one hour before that time.")
        var name by rememberSaveable { mutableStateOf("") }; var date by rememberSaveable { mutableStateOf("") }; var minute by rememberSaveable { mutableIntStateOf(600) }; var length by rememberSaveable { mutableIntStateOf(45) }
        DField("Assessment", name, 40) { name = it }; DField("Date, for example ${Time.todayDate().plusDays(10)}", date, 10) { date = it }
        Text("Start at %d:%02d".format(minute / 60, minute % 60)); Slider(minute.toFloat(), { minute = (it / 15).toInt() * 15 }, valueRange = 300f..1320f)
        Fine("Length", length, 5, 240, " min") { length = it }
        val r = Order.Rehearsal(name.trim(), date.trim(), minute, length); val days = Order.rehearsalDays(r, Time.todayDate())
        if (date.length == 10 && days.isEmpty()) DText("This date is not possible, or it is too near.")
        Link("Plan ${days.size} rehearsals", name.isNotBlank() && days.isNotEmpty()) { d.edit { it.copy(rehearsals = it.rehearsals + r) }; name = ""; date = "" }
        s.rehearsals.forEach { x -> Text("${x.name} · ${x.date} at %d:%02d".format(x.minute / 60, x.minute % 60)); DText(Order.rehearsalDays(x, Time.todayDate()).joinToString(", ").ifEmpty { "All rehearsals are over." }); Link("Delete") { d.edit { it.copy(rehearsals = it.rehearsals - x) } } }
    }
}

@Composable
private fun Speak(d: Desk) {
    DText("Spoken recall has its own dates. A card can be easy to write and hard to say.")
    val now = Time.now()
    val mine = d.s.spoken
    val due = remember(d.cards, d.s) { d.cards.filter { it.kind != CardKind.MCQ && !it.suspended && it.state != 0 && (mine[it.id]?.due ?: 0) <= now }.sortedByDescending { it.id in mine }.take(20) }
    Text("${mine.size} cards with spoken recall · ${due.size} for now")
    val c = due.firstOrNull() ?: run { Text("Nothing to say now. New cards come here after their first written review."); return }
    CardBox {
        DText(d.name(c.videoId)); Text(c.front, style = MaterialTheme.typography.titleLarge)
        var said by remember(c.id, mine) { mutableStateOf("") }; var show by remember(c.id, mine) { mutableStateOf(false) }
        if (!show) { Row(verticalAlignment = Alignment.CenterVertically) { MicButton { said = it; show = true }; Text("Say the answer") }; Link("I cannot speak now. Show the answer") { show = true } }
        else {
            if (said.isNotEmpty()) { val r = Typed.score(said, c.back); Text("You said: $said"); DText(if (r == Typed.RIGHT) "That is the answer." else if (r == Typed.CLOSE) "That is close." else "The words are different. Decide if the meaning is right.") }
            Text(c.back, style = MaterialTheme.typography.titleMedium, color = tone.Mint)
            Row { listOf("Forgot" to Fsrs.AGAIN, "Hard" to Fsrs.HARD, "Good" to Fsrs.GOOD, "Easy" to Fsrs.EASY).forEach { (t, g) -> Link(t) {
                val m = mine[c.id] ?: Order.Memory(); val n = Fsrs.review(Fsrs.Memory(m.stability, m.difficulty, m.state, m.reps, m.lapses, m.last), g, Time.now(), App.settings.desiredRetention / 100.0)
                d.edit { it.copy(spoken = it.spoken + (c.id to Order.Memory(n.memory.stability, n.memory.difficulty, n.memory.state, n.memory.reps, n.memory.lapses, Time.now(), n.due))) } } } }
        }
        if (c.id in mine) DText("Written: ${c.lapses} misses. Spoken: ${mine.getValue(c.id).lapses} misses.")
    }
}

@Composable
private fun Recognise(d: Desk) {
    DText("Choose a card that you forgot. The app finds out if the word is gone or the idea.")
    val bad = remember(d.cards) { d.cards.filter { it.lapses > 0 && it.kind != CardKind.MCQ }.sortedByDescending { it.lapses } }
    var at by rememberSaveable { mutableIntStateOf(0) }; var pick by remember(at) { mutableStateOf("") }
    if (bad.isEmpty()) { Text("You did not forget a card yet."); return }
    val c = bad[at % bad.size]; val opts = remember(c.id) { Order.recognise(c, d.cards.filter { it.kind != CardKind.MCQ }, c.id + c.lapses) }
    if (opts.size < 3) { Text("There are too few other cards for this test."); return }
    CardBox {
        Text(c.front, style = MaterialTheme.typography.titleLarge); DText("Which answer belongs to it?")
        Choices(opts, pick) { if (pick.isEmpty()) pick = it }
        if (pick.isNotEmpty()) {
            Text(if (pick == c.back) "You know the idea. Only the word was gone. Practise to say or write the answer." else "The idea itself is not clear. The right answer is “${c.back}”. Look at the lesson again before you practise the word.", color = if (pick == c.back) tone.Mint else tone.Gold)
            Link("Next card") { at++ }
        }
    }
}

@Composable
private fun NearMiss(d: Desk) {
    val scope = rememberCoroutineScope(); val ctx = androidx.compose.ui.platform.LocalContext.current
    CardBox {
        Head("Change one number"); DText("Type the calculation of your mistake. Tap the number that you used wrongly. Only this number changes.")
        var text by rememberSaveable { mutableStateOf("") }; var which by rememberSaveable { mutableIntStateOf(-1) }; var seed by rememberSaveable { mutableIntStateOf(0) }; var mine by remember(which, seed) { mutableStateOf("") }
        DField("Calculation, for example 6 * 4 / 2", text, 80) { text = it; which = -1 }
        val nums = Regex("\\d+(?:\\.\\d+)?").findAll(text).map { it.value }.toList()
        if (nums.isNotEmpty() && runCatching { Formula.evaluate(text) }.isSuccess) {
            Row { nums.take(6).forEachIndexed { i, n -> Tick(n, which == i) { which = i; seed = 0 } } }
            Order.near(text, which, seed)?.let { n -> Text("${n.text} = ?", style = MaterialTheme.typography.titleLarge); DField("Your answer", mine, 20) { mine = it }
                val v = mine.replace(',', '.').toDoubleOrNull()
                if (v != null && kotlin.math.abs(v - n.answer) < 1e-6 * maxOf(1.0, kotlin.math.abs(n.answer))) { Text("Right.", color = tone.Mint); Link("Change it again") { seed++ } }
                else if (v != null) DText("Not yet. Before the change the result was ${Formula.format(Formula.evaluate(text), 6)}.") }
        } else if (text.isNotBlank()) DText("The app cannot calculate this yet.")
    }
    CardBox {
        Head("When does the rule not apply?"); DText("Write the case where your correction is wrong. In 7 days it comes back as a card.")
        var rule by rememberSaveable { mutableStateOf("") }; var case by rememberSaveable { mutableStateOf("") }; var why by rememberSaveable { mutableStateOf("") }; var src by rememberSaveable { mutableStateOf(d.sources.firstOrNull().orEmpty()) }
        DField("The correction", rule, 200) { rule = it }; DField("A case where it does not apply", case, 200) { case = it }; DField("What is right there, and why", why, 300) { why = it }
        if (src.isEmpty()) DText("You need one lesson with cards first.") else Text("It joins the cards of ${d.name(src)}.")
        PickSource(d, setOf(src)) { src = it }
        Link("Test me in 7 days", listOf(rule, case, why, src).none { it.isBlank() }) {
            val c = Card(videoId = src, kind = CardKind.FLASH, front = "$case\nDoes this rule apply here: $rule?", back = "No. $why", state = Fsrs.REVIEW, stability = 7.0, difficulty = 6.0, reps = 1, lastReview = Time.now(), due = Time.now() + 7 * 86_400_000L)
            rule = ""; case = ""; why = ""; scope.launch(Dispatchers.IO) { App.db.cards().insertAll(listOf(c)) }; com.lockedin.morning.core.toast(ctx, "The card comes back in 7 days")
        }
    }
}

@Composable
private fun Evidence(d: Desk) {
    var claim by rememberSaveable { mutableStateOf("") }
    CardBox { Head("Test a claim"); DText("Write a claim that people disagree about. Then collect evidence from different sources."); DField("Claim", claim, 200) { claim = it }
        Link("Start", claim.isNotBlank()) { d.edit { it.copy(disputes = listOf(Order.Dispute(claim.trim())) + it.disputes) }; claim = "" } }
    d.s.disputes.forEachIndexed { i, x ->
        fun set(n: Order.Dispute?) = d.edit { s -> s.copy(disputes = s.disputes.mapIndexedNotNull { j, o -> if (i == j) n else o }) }
        CardBox {
            Text(x.claim, style = MaterialTheme.typography.titleMedium)
            listOf(true to "For", false to "Against").forEach { (side, t) -> val l = x.proofs.filter { it.supports == side }; Text("$t · ${l.size}", color = if (side) tone.Mint else tone.Rose); l.forEach { p -> Text("“${p.text}”"); DText(p.source); Link("Remove") { set(x.copy(proofs = x.proofs - p)) } } }
            if (x.open) {
                var q by remember(x.claim) { mutableStateOf("") }
                DField("Search your lessons and notes", q, 60) { q = it }
                val hits by produceState(emptyList<Pair<String, String>>(), q) { value = if (q.length < 3) emptyList() else withContext(Dispatchers.IO) { val w = Film.words(q)
                    d.videos.take(120).flatMap { v -> val t = v.summary + ". " + v.takeaways + ". " + v.notes + ". " + runCatching { Film.captions(v.id).joinToString(" ") { it.text } }.getOrDefault(""); t.split(Regex("(?<=[.!?])\\s+|\\n")).filter { s -> s.length in 20..260 && w.isNotEmpty() && Film.words(s).containsAll(w) }.take(2).map { v.title to it.trim() } }.take(8) } }
                hits.forEach { (t, s) -> Text("“$s”"); DText(t); Row { Link("Supports it") { set(x.copy(proofs = x.proofs + Order.Proof(t, s, true))) }; Link("Against it") { set(x.copy(proofs = x.proofs + Order.Proof(t, s, false))) } } }
                if (q.length >= 3 && hits.isEmpty()) DText("No sentence has all these words.")
                var own by remember(x.claim) { mutableStateOf("") }; var from by remember(x.claim) { mutableStateOf("") }
                DField("Or write evidence from a book", own, 260) { own = it }; if (own.isNotBlank()) DField("Source", from, 80) { from = it }
                if (own.isNotBlank() && from.isNotBlank()) Row { Link("Supports it") { set(x.copy(proofs = x.proofs + Order.Proof(from.trim(), own.trim(), true))); own = "" }; Link("Against it") { set(x.copy(proofs = x.proofs + Order.Proof(from.trim(), own.trim(), false))); own = "" } }
                val n = x.proofs.map { it.source }.distinct().size
                DText(if (n < 2) "Use evidence from two sources or more." else "Evidence from $n sources.")
                if (n >= 2) { var v by remember(x.claim) { mutableStateOf(x.verdict) }; DField("What does the evidence show, and how sure are you?", v, 300) { v = it }; Link("Close with this result", v.isNotBlank()) { set(x.copy(verdict = v.trim(), open = false)) } }
            } else { Text(x.verdict); Link("Open it again") { set(x.copy(open = true)) } }
            Delete(x.claim, "Delete the claim") { set(null) }
        }
    }
}

@Composable
private fun Rebuild(d: Desk) {
    var text by rememberSaveable { mutableStateOf("") }; var map by remember { mutableStateOf<List<Order.Bond>>(emptyList()) }; var test by remember { mutableStateOf(false) }; var gone by remember { mutableStateOf(setOf<Int>()) }; var mine by remember { mutableStateOf(mapOf<Int, String>()) }
    DText("Paste a dense text or choose a lesson. The app takes two main words of each sentence and the words between them.")
    DField("Text", text, 6000) { text = it }
    var list by remember { mutableStateOf(false) }
    Link("Use the text of a lesson") { list = !list }
    if (list) d.videos.filter { it.notes.length + it.summary.length > 120 }.take(12).forEach { v -> Link(v.title) { text = (v.summary + "\n" + v.notes).take(6000); list = false } }
    Link("Make the map", text.length > 60) { map = Order.map(text); test = false; mine = emptyMap() }
    if (map.isEmpty()) return
    val m = rememberTextMeasurer(); val ink = MaterialTheme.colorScheme.onSurface; val line = MaterialTheme.colorScheme.primary; val fill = extra.card
    val nodes = map.flatMap { listOf(it.a, it.b) }.distinct()
    val hidden = if (test) gone.map { map[it].b }.toSet() else emptySet()
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = map.joinToString(". ") { if (it.b in hidden) "${it.a} ${it.link} unknown" else "${it.a} ${it.link} ${it.b}" } }) {
        val c = Offset(size.width / 2, size.height / 2); val r = size.minDimension * .38f
        fun at(n: String): Offset { val i = nodes.indexOf(n); val a = i * 2 * Math.PI / nodes.size - Math.PI / 2; return Offset(c.x + (r * Math.cos(a)).toFloat(), c.y + (r * Math.sin(a)).toFloat()) }
        map.forEach { b -> drawLine(line.copy(alpha = .6f), at(b.a), at(b.b), 2.dp.toPx()) }
        nodes.forEach { n -> val t = m.measure(if (n in hidden) "?" else n, TextStyle(color = ink)); val p = at(n); val w = Size(t.size.width + 16.dp.toPx(), t.size.height + 8.dp.toPx()); val o = Offset((p.x - w.width / 2).coerceIn(0f, size.width - w.width), p.y - w.height / 2)
            drawRoundRect(fill, o, w, androidx.compose.ui.geometry.CornerRadius(20f)); drawRoundRect(line, o, w, androidx.compose.ui.geometry.CornerRadius(20f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())); drawText(t, topLeft = Offset(o.x + 8.dp.toPx(), o.y + 4.dp.toPx())) }
    }
    if (!test) { map.forEach { b -> Row(verticalAlignment = Alignment.CenterVertically) { Text("${b.a} → ${b.link} → ${b.b}", Modifier.weight(1f)); Link("Remove") { map = map - b } } }; BigButton("Rebuild it from memory") { test = true; gone = map.indices.toSet(); mine = emptyMap() } }
    else {
        map.forEachIndexed { i, b -> Text("${b.a} → ${b.link} → ${if (i in gone) "?" else b.b}", color = if (i in gone) ink else tone.Mint); if (i in gone) DField("Missing word ${i + 1}", mine[i].orEmpty(), 40) { v -> mine = mine + (i to v); if (v.trim().lowercase() == b.b) gone = gone - i } }
        Text(if (gone.isEmpty()) "You rebuilt the complete map." else "${map.size - gone.size} of ${map.size} are back."); Link(if (gone.isEmpty()) "Do it again" else "Show the map") { if (gone.isEmpty()) gone = map.indices.toSet() else test = false; mine = emptyMap() }
    }
}

@Composable
private fun Places() {
    val all = allToons(); var id by rememberSaveable { mutableStateOf("") }; var more by rememberSaveable { mutableIntStateOf(0) }
    val good = remember(all) { all.filter { Parts.of(it, it.poster).size in 3..8 } }
    if (good.isEmpty()) { DText("Loading the drawings…"); return }
    val l = good.firstOrNull { it.id == id }
    if (l == null) { DText("Choose a drawing. Put its labels where you think they are. Then compare."); good.drop(more * 8).take(8).forEach { t -> DLink(t.title, "${Parts.of(t, t.poster).size} labels") { id = t.id } }; Link("More drawings") { more = if ((more + 1) * 8 < good.size) more + 1 else 0 }; return }
    val parts = remember(l) { Parts.of(l, l.poster) }
    var mine by remember(l) { mutableStateOf(parts.shuffled(kotlin.random.Random(l.id.hashCode())).mapIndexed { i, p -> p.name to Offset(.2f + .6f * (i % 2), .1f + .8f * (i / 2) / ((parts.size + 1) / 2)) }.toMap()) }
    var show by remember(l) { mutableStateOf(false) }; var held by remember(l) { mutableStateOf("") }
    val m = rememberTextMeasurer(); val ink = MaterialTheme.colorScheme.onSurface; val a = MaterialTheme.colorScheme.primary; val b = tone.Mint
    Head(l.title)
    Canvas(Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H.toFloat()).background(extra.card, MaterialTheme.shapes.medium).semantics { contentDescription = mine.entries.joinToString(". ") { "${it.key} at ${Parts.area(Parts.Part(it.key, it.value.x, it.value.y))}" } }.pointerInput(l) {
        detectDragGestures({ p -> held = mine.minByOrNull { hypot(it.value.x * size.width - p.x, it.value.y * size.height - p.y) }?.key.orEmpty() }) { c, g -> c.consume(); mine[held]?.let { o -> mine = mine + (held to Offset((o.x + g.x / size.width).coerceIn(.05f, .95f), (o.y + g.y / size.height).coerceIn(.05f, .95f))) } }
    }) {
        fun put(t: String, o: Offset, c: Color) { val k = m.measure(t, TextStyle(color = c)); drawText(k, topLeft = Offset((o.x * size.width - k.size.width / 2).coerceIn(0f, (size.width - k.size.width).coerceAtLeast(0f)), o.y * size.height - k.size.height / 2)) }
        if (show) parts.forEach { p -> mine[p.name]?.let { o -> drawLine(b.copy(alpha = .7f), Offset(o.x * size.width, o.y * size.height), Offset(p.x * size.width, p.y * size.height), 2.dp.toPx()) }; drawCircle(b, 5.dp.toPx(), Offset(p.x * size.width, p.y * size.height)) }
        mine.forEach { (n, o) -> put(n, o, if (n == held) a else ink) }
    }
    // Without a drag: choose a label, then an area.
    Choices(parts.map { it.name }, held) { held = it }
    if (held.isNotEmpty()) Row { listOf("←" to Offset(-.08f, 0f), "→" to Offset(.08f, 0f), "↑" to Offset(0f, -.08f), "↓" to Offset(0f, .08f)).forEach { (t, g) -> Link(t) { mine[held]?.let { o -> mine = mine + (held to Offset((o.x + g.x).coerceIn(.05f, .95f), (o.y + g.y).coerceIn(.05f, .95f))) } } } }
    if (!show) BigButton("Compare") { show = true }
    else {
        ToonPicture(l, Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H.toFloat()))
        val wrong = Order.swaps(parts.associate { it.name to (it.x to it.y) }, mine.mapValues { it.value.x to it.value.y })
        Text(if (wrong.isEmpty()) "All parts are in the right order." else "${wrong.size} differences in the arrangement", color = if (wrong.isEmpty()) tone.Mint else tone.Gold); wrong.take(6).forEach { DText(it) }
        DText("The green points show the expected places."); Link("Try again") { show = false }
    }
    Link("Choose a different drawing") { id = "" }
}

private class Idea(val name: String, val equation: String, val min: Float, val max: Float, val unit: String, val value: (Float) -> Double, val say: (Float, Double) -> String, val draw: DrawScope.(Float, Double, Color, Color) -> Unit)
private fun n(v: Number) = Formula.format(v.toDouble(), 3)
private val ideas = listOf(
    Idea("Area of a rectangle", "A = a × 4", 1f, 12f, "cm", { it * 4.0 }, { a, v -> "One side is ${n(a)} cm and the other side stays 4 cm. There are 4 rows, and each row has ${n(a)} squares. Together this is ${n(v)} cm². If you double the side, the area doubles too." }) { a, _, c, g -> val u = size.width / 13; drawRect(c.copy(alpha = .3f), Offset(u / 2, size.height / 2 - 2 * u), Size(a * u, 4 * u)); for (i in 0..a.toInt()) drawLine(g, Offset(u / 2 + i * u, size.height / 2 - 2 * u), Offset(u / 2 + i * u, size.height / 2 + 2 * u)); for (i in 0..4) drawLine(g, Offset(u / 2, size.height / 2 + (i - 2) * u), Offset(u / 2 + a * u, size.height / 2 + (i - 2) * u)) },
    Idea("Area of a square", "A = a²", 1f, 10f, "cm", { it.toDouble() * it }, { a, v -> "Both sides are ${n(a)} cm, so both grow together. The area is ${n(v)} cm². If you double the side, the area is four times as large." }) { a, _, c, g -> val u = size.height / 11; drawRect(c.copy(alpha = .3f), Offset(size.width / 2 - a * u / 2, size.height / 2 - a * u / 2), Size(a * u, a * u)); drawRect(g, Offset(size.width / 2 - a * u / 2, size.height / 2 - a * u / 2), Size(a * u, a * u), style = androidx.compose.ui.graphics.drawscope.Stroke(4f)) },
    Idea("Circle", "C = 2 × π × r", 1f, 10f, "cm", { it * 2 * Math.PI }, { a, v -> "The radius is ${n(a)} cm. The way around the circle is ${n(v)} cm. This is always a little more than 6 times the radius." }) { a, _, c, g -> val u = size.height / 21; drawCircle(c.copy(alpha = .3f), a * u); drawCircle(g, a * u, style = androidx.compose.ui.graphics.drawscope.Stroke(4f)); drawLine(g, center, Offset(center.x + a * u, center.y), 4f) },
    Idea("Lever", "F = 20 × a ÷ 2", .5f, 6f, "m", { 20.0 * it / 2 }, { a, v -> "You push with 20 N at ${n(a)} m from the pivot. The load is 2 m from it. The lever holds a load of ${n(v)} N. A longer arm lifts more with the same push." }) { a, v, c, g -> val u = size.width / 10; val p = Offset(3 * u, size.height / 2); drawLine(g, Offset(p.x - 2 * u, p.y), Offset(p.x + a * u, p.y), 8f); drawCircle(g, 12f, p); val h = (v / 60 * size.height * .4).toFloat(); drawRect(c, Offset(p.x - 2.4f * u, p.y - h), Size(.8f * u, h)); drawLine(c, Offset(p.x + a * u, p.y - 70f), Offset(p.x + a * u, p.y - 8f), 8f) },
    Idea("Speed and way", "s = v × 3", 0f, 12f, "m/s", { it * 3.0 }, { a, v -> "You move for 3 seconds at ${n(a)} m/s. In each second you go ${n(a)} m, so after 3 seconds you are ${n(v)} m away." }) { a, _, c, g -> val u = size.width / 38; drawLine(g, Offset(u, size.height * .6f), Offset(37 * u, size.height * .6f), 4f); for (i in 0..3) drawCircle(if (i == 3) c else c.copy(alpha = .4f), 14f, Offset(u + i * a * u, size.height * .6f - 20f)) },
    Idea("Halving", "N = 100 × 0.5^t", 0f, 6f, "steps", { 100 * Math.pow(.5, it.toDouble()) }, { a, v -> "At the start there are 100 parts. In each step, half of the rest goes away. After ${n(a)} steps, ${n(v)} parts are left. The loss gets smaller, but the share is always one half." }) { a, _, c, g -> var last: Offset? = null; for (i in 0..60) { val t = i / 10f; val o = Offset(size.width * (.05f + .9f * t / 6), size.height * (.95f - .85f * Math.pow(.5, t.toDouble()).toFloat())); last?.let { drawLine(g, it, o, 4f) }; last = o }; drawCircle(c, 14f, Offset(size.width * (.05f + .9f * a / 6), size.height * (.95f - .85f * Math.pow(.5, a.toDouble()).toFloat()))) },
)

@Composable
private fun Views() {
    var name by rememberSaveable { mutableStateOf(ideas[0].name) }; val i = ideas.first { it.name == name }; var a by remember(name) { mutableFloatStateOf((i.min + i.max) / 2) }
    DText("One idea in three forms. Move the slider and all three change together."); Choices(ideas.map { it.name }, name) { name = it }
    val v = i.value(a); val c = MaterialTheme.colorScheme.primary; val g = MaterialTheme.colorScheme.onSurface
    CardBox { Head("Equation"); Text(i.equation, style = MaterialTheme.typography.headlineSmall); Text("${n(a)} ${i.unit} gives ${n(v)}", color = c) }
    CardBox { Head("Diagram"); Canvas(Modifier.fillMaxWidth().height(190.dp).semantics { contentDescription = i.say(a, v) }) { i.draw(this, a, v, c, g) } }
    Slider(a, { a = Math.round(it * 2) / 2f }, valueRange = i.min..i.max)
    CardBox { Head("Paragraph"); Text(i.say(a, v)) }
}

@Composable
private fun Things(d: Desk) {
    var idea by rememberSaveable { mutableStateOf("") }; var note by rememberSaveable { mutableStateOf("") }
    CardBox { Head("A real object for an idea"); DText("For example: a pair of scissors for the lever."); DField("Principle", idea, 60) { idea = it }; DField("Where do you see it in the object?", note, 200) { note = it }
        if (idea.isNotBlank()) AddPhoto("Add the photo") { f -> d.edit { it.copy(things = listOf(Order.Thing(idea.trim(), f, note.trim())) + it.things) }; idea = ""; note = "" } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    d.s.things.forEach { t -> CardBox { Text(t.principle, style = MaterialTheme.typography.titleMedium); photo(t.photo)?.let { b -> androidx.compose.foundation.Image(b.asImageBitmap(), "Photo for ${t.principle}", Modifier.fillMaxWidth().aspectRatio(b.width / b.height.toFloat())) }; if (t.note.isNotBlank()) Text(t.note)
        Delete(t.photo) { d.edit { it.copy(things = it.things - t) }; com.lockedin.morning.core.PictureFiles.delete(ctx, t.photo) } } }
}

@Composable
private fun Topics(d: Desk) {
    CardBox {
        Head("When did two topics meet?"); var a by rememberSaveable { mutableStateOf("") }; var b by rememberSaveable { mutableStateOf("") }
        DField("First topic", a, 40) { a = it }; DField("Second topic", b, 40) { b = it }
        if (a.length > 2 && b.length > 2) { val n = Order.together(d.notes, a, b); if (n == null) DText("No note has both topics yet.") else { Text("First together on ${n.day}"); DText(n.title); val before = d.notes.count { it.day < n.day }; DText("$before of your notes are older than this one.") } }
    }
    CardBox {
        Head("Notes without a connection"); val course = remember(d) { d.videos.take(8) }; val words = remember(course) { course.flatMap { CreatorFeed.keywords(it.title + " " + it.summary) }.toSet() }
        DText("These notes stand alone, but share words with your last ${course.size} lessons.")
        val linked = remember(d) { d.notes.filter { n -> d.notes.any { o -> o.id != n.id && n.title.length > 5 && n.title in o.text } }.map { it.id }.toSet() + course.map { it.id } }
        val l = remember(d) { Order.orphans(d.notes, linked, words).take(10) }
        if (l.isEmpty()) DText("No such note was found."); val ctx = androidx.compose.ui.platform.LocalContext.current; val scope = rememberCoroutineScope()
        l.forEach { (n, w) -> Text(n.title); DText("Shared: ${w.take(5).joinToString(", ")}"); val t = course.maxByOrNull { v -> (CreatorFeed.keywords(v.title + " " + v.summary) intersect w).size }
            if (t != null) Link("Connect it to “${t.title.take(40)}”") { scope.launch(Dispatchers.IO) { App.db.videos().get(t.id)?.let { v -> App.db.videos().saveNotes(v.id, (v.notes + "\nSee also: ${n.title}").trim()) } }; com.lockedin.morning.core.toast(ctx, "The link is in the notes of that lesson") } }
    }
}
