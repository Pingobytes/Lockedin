package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Backpack
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.learn.Ask
import com.lockedin.morning.learn.Bag
import com.lockedin.morning.learn.Touch
import com.lockedin.morning.learn.WaitBuy
import com.lockedin.morning.learn.CheatSheet
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Find
import com.lockedin.morning.learn.Hard
import com.lockedin.morning.learn.Homework
import com.lockedin.morning.learn.Letter
import com.lockedin.morning.learn.Mine
import com.lockedin.morning.learn.Mistakes
import com.lockedin.morning.learn.Mnemonic
import com.lockedin.morning.learn.Palace
import com.lockedin.morning.learn.Parking
import com.lockedin.morning.learn.Pictures
import com.lockedin.morning.learn.Plans
import com.lockedin.morning.learn.Texts
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.runtime.collectAsState
import com.lockedin.morning.learn.Workflows
import kotlinx.coroutines.withContext

/** Rows of one group before "Show all". */
private const val FIRST = 5
/** Rows of one group at most. A longer list needs more words. */
private const val MOST = 100

/** The search field on the Study tab. A tap opens the search page. */
@Composable
fun FindBar(onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).background(extra.card)
        .border(1.dp, extra.stroke, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.width(12.dp))
    Text("Find anything", style = MaterialTheme.typography.bodyLarge, color = extra.muted)
}

private fun icon(k: Find.Kind): ImageVector = when (k) {
    Find.Kind.Tool -> Icons.Rounded.Build
    Find.Kind.Card -> Icons.Rounded.Style
    Find.Kind.Mistake -> Icons.Rounded.ReportProblem
    Find.Kind.Exam -> Icons.Rounded.School
    Find.Kind.Note -> Icons.Rounded.Description
    Find.Kind.Cheat -> Icons.Rounded.PushPin
    Find.Kind.Homework -> Icons.AutoMirrored.Rounded.Assignment
    Find.Kind.Thought -> Icons.Rounded.LocalParking
    Find.Kind.Question -> Icons.Rounded.QuestionAnswer
    Find.Kind.Text -> Icons.Rounded.FormatQuote
    Find.Kind.Plan -> Icons.AutoMirrored.Rounded.MenuBook
    Find.Kind.Palace -> Icons.Rounded.AccountBalance
    Find.Kind.Mnemonic -> Icons.Rounded.Lightbulb
    Find.Kind.Picture -> Icons.Rounded.Image
    Find.Kind.Letter -> Icons.Rounded.Favorite
    Find.Kind.Buy -> Icons.Rounded.HourglassBottom
    Find.Kind.Person -> Icons.Rounded.WavingHand
    Find.Kind.Bag -> Icons.Rounded.Backpack
    Find.Kind.Good -> Icons.Rounded.Star
    Find.Kind.Meal -> Icons.Rounded.Restaurant
    Find.Kind.Shopping -> Icons.Rounded.ShoppingCart
    Find.Kind.Chore -> Icons.Rounded.CleaningServices
    Find.Kind.Book -> Icons.Rounded.AutoStories
    Find.Kind.Quote -> Icons.Rounded.FormatQuote
    Find.Kind.Challenge -> Icons.Rounded.Flag
    Find.Kind.Spend -> Icons.Rounded.CreditCard
    Find.Kind.Goal -> Icons.Rounded.Savings
    Find.Kind.Bill -> Icons.Rounded.CalendarMonth
    Find.Kind.Care -> Icons.Rounded.Pets
    Find.Kind.Hobby -> Icons.Rounded.Palette
    Find.Kind.Trip -> Icons.Rounded.Luggage
    Find.Kind.KeyDate -> Icons.Rounded.Event
    Find.Kind.Upkeep -> Icons.Rounded.Build
    Find.Kind.Map -> Icons.Rounded.Psychology
    Find.Kind.Recording -> Icons.Rounded.Mic
    Find.Kind.Video -> Icons.Rounded.PlayCircleOutline
}

/** All your own things as one list. Each route is the screen that shows that thing. */
private val staticIndex by lazy {
    buildList<Find.Item> {
        deskPages.forEach{(key,v)-> add(Find.Item(Find.Kind.Tool,v.first,v.second,"desk/$key"))}
        com.lockedin.morning.ui.puzzle.puzzles.forEach { add(Find.Item(Find.Kind.Tool, it.name, it.goal, "desk/games-${it.id}")) }
        Sec.entries.forEach{sec-> add(Find.Item(Find.Kind.Tool,sec.title,"Settings · ${sec.group} ${sec.words}","settings/${sec.name}"))}
        com.lockedin.morning.actions.Actions.list.forEach{a->add(Find.Item(Find.Kind.Tool,a.title,"Actions · ${a.group}","actions/${a.id}"))}
    }
}
private val studioIndex = kotlinx.coroutines.sync.Mutex()
@Volatile private var cachedTools: List<Find.Item>?=null
private suspend fun toolIndex():List<Find.Item>{
    cachedTools?.let{return it}
    studioIndex.lock()
    try {
        return cachedTools ?: (staticIndex+com.lockedin.morning.learn.Studio.load().tools.map{tool->
            Find.Item(Find.Kind.Tool,tool.title,"Studio · ${tool.kind.title} · ${tool.topic} · ${tool.summary}","studio/${tool.id}")
        }).also{cachedTools=it}
    }finally{studioIndex.unlock()}
}

/** One part of the index. The part is made again only if its [mark] changed. */
private class FindPart(val name: String, val mark: suspend () -> Any, val make: suspend MutableList<Find.Item>.() -> Unit)

private fun MutableList<Find.Item>.put(kind: Find.Kind, title: String, body: String, route: String) = add(Find.Item(kind, title, body, route))

private val parts = listOf(
    FindPart("tools", { 0 }) {
        val s = App.settings
        // All pages of Study and Life, also the ones that you hid on the page "Make it yours".
        com.lockedin.morning.learn.Yours.PARTS.forEach { p -> p.items.forEach { put(Find.Kind.Tool, it.name, "${p.page.title}, ${p.name}", it.key) } }
        com.lockedin.morning.learn.Discovery.tools.forEach {
            put(Find.Kind.Tool, it.title, it.detail, com.lockedin.morning.learn.Discovery.route(it.id))
        }
        put(Find.Kind.Tool, "Actions", "Local tools for your own data and notes", "actions")
        put(Find.Kind.Tool, "Studio", "Calculators, timers, checklists, templates and quizzes", "studio")
        addAll(toolIndex())
        put(Find.Kind.Tool, "Make it yours", "Choose and order what the pages show. Hide", "yours/today")
        put(Find.Kind.Tool, "Mini videos", "How each feature works. Tutorials, help", "videos")
        com.lockedin.morning.ui.video.Videos.all(App.ctx).forEach { put(Find.Kind.Video, it.title, it.place, "play/${it.id}") }
        com.lockedin.morning.ui.toolbox.Toolbox.ALL.forEach { put(Find.Kind.Tool, it.title, it.line, "tool/${it.id}") }
    },
    FindPart("cards", { App.db.cards().all().hashCode() }) {
        val s = App.settings
        App.db.cards().all().forEach { put(Find.Kind.Card, it.front, Hard.answer(it), "card/${it.id}") }
    },
    FindPart("exams", { App.settings.changes.value to Workflows.stamp() }) {
        val s = App.settings
        Exams.all().forEach { e ->
            put(Find.Kind.Exam, e.title, (e.chapters.map { it.name } + e.lesson).joinToString(", "), "exam/${e.id}")
            Mistakes.list(s.mistakes, e.id).forEach { put(Find.Kind.Mistake, it.topic, it.note, "mistakes/${e.id}") }
            CheatSheet.notesOf(s.cheatSheets, e.id).forEach { put(Find.Kind.Cheat, it.title.ifEmpty { it.body }, it.body, "cheatsheet/${e.id}") }
        }
    },
    FindPart("videos", { App.db.videos().doneNow().hashCode() }) {
        val s = App.settings
        App.db.videos().doneNow()
            // Sets that only hold cards have nothing to read.
            .filter { !it.id.startsWith(Mine.PREFIX) && (it.durationSec > 0 || (it.summary + it.takeaways + it.notes).isNotBlank()) }
            .forEach { put(Find.Kind.Note, it.title, listOf(it.summary, it.takeaways, it.notes).filter { t -> t.isNotBlank() }.joinToString("\n"), "video/${it.id}") }
    },
    FindPart("tasks", { App.settings.changes.value to Workflows.stamp() }) {
        val s = App.settings
        Homework.all().forEach { put(Find.Kind.Homework, it.title, it.subject, "homework") }
        // Only the open ones: the parking lot does not show the others.
        Parking.open().forEach { put(Find.Kind.Thought, it.text, "", "parking") }
        val exams = Exams.all().map { it.id }.toSet()
        Ask.all().forEach { put(Find.Kind.Question, it.text, it.answer, if (it.exam in exams) "ask/${it.exam}" else "ask") }
    },
    FindPart("texts", { App.settings.changes.value to Workflows.stamp() }) {
        val s = App.settings
        Texts.all().forEach { put(Find.Kind.Text, it.title, it.text, "text/${it.id}") }
        Plans.all().forEach { put(Find.Kind.Plan, it.title, "", "study") }
        Palace.all().forEach { h -> put(Find.Kind.Palace, h.name, h.items.joinToString(", ") { "${it.text} ${it.note}".trim() }, "palace/${h.id}") }
        Mnemonic.saved().forEach { put(Find.Kind.Mnemonic, it.sentence, it.items.joinToString(", "), "mnemonic") }
        Pictures.all().forEach { d -> put(Find.Kind.Picture, d.name.ifBlank { "Picture" }, d.boxes.map { it.word }.filter { it.isNotBlank() }.joinToString(", "), "picture/${d.id}") }
    },
    FindPart("people", { App.settings.changes.value to Workflows.stamp() }) {
        val s = App.settings
        Letter.clean(s.letter).takeIf { it.isNotEmpty() }?.let { put(Find.Kind.Letter, "Your letter", it, "letter") }
        WaitBuy.state().items.forEach { put(Find.Kind.Buy, it.name, "", "waitbuy") }
        Touch.all().forEach { put(Find.Kind.Person, it.name, it.every.label, "touch") }
        Bag.state().days.forEach { (d, l) -> put(Find.Kind.Bag, d.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH), l.joinToString(", "), "bag") }
    },
    FindPart("meals", { App.settings.changes.value to Workflows.stamp() }) {
        val s = App.settings
        val meals = com.lockedin.morning.learn.Meals.state()
        meals.meals.forEach { put(Find.Kind.Meal, it.name, it.ingredients.joinToString(", "), "mymeals") }
        meals.week.forEach { (d, name) -> put(Find.Kind.Meal, name, "Dinner $d", "meals") }
        meals.shop.forEach { put(Find.Kind.Shopping, it.name, if (it.done) "Ticked" else "", "shopping") }
        com.lockedin.morning.learn.Chores.all().forEach { put(Find.Kind.Chore, it.name, "", "chores") }
    },
    FindPart("books", { App.settings.changes.value to Workflows.stamp() }) {
        val s = App.settings
        com.lockedin.morning.learn.Books.state().books.forEach { b ->
            put(Find.Kind.Book, b.title, "${b.author} · ${b.shelf.label}", "book/${b.id}")
            b.quotes.forEach { put(Find.Kind.Quote, it.text, b.title, "book/${b.id}") }
        }
        com.lockedin.morning.learn.Challenges.all().forEach { put(Find.Kind.Challenge, it.text, "${it.length} days", "challenges") }
    },
    FindPart("money", { App.settings.changes.value to Workflows.stamp() }) {
        val s = App.settings
        val money = com.lockedin.morning.learn.Money.state()
        val locale = java.util.Locale.getDefault()
        money.spends.asReversed().forEach { put(Find.Kind.Spend, it.note.ifEmpty { it.category }, "${it.category} · ${WaitBuy.money(it.amount, locale)} · ${it.day}", "money") }
        money.goals.forEach { put(Find.Kind.Goal, it.name, "", "savings") }
        money.bills.forEach { put(Find.Kind.Bill, it.name, "Day ${it.day} of the month", "bills") }
    },
    FindPart("life", { App.settings.changes.value to Workflows.stamp() }) {
        val s = App.settings
        com.lockedin.morning.learn.Care.all().forEach { o -> put(Find.Kind.Care, o.name, (listOf(o.kind.label) + o.tasks.map { it.name }).joinToString(", "), "care") }
        com.lockedin.morning.learn.Hobbies.state().hobbies.forEach { put(Find.Kind.Hobby, it.name, it.kind.label, "hobbies") }
        com.lockedin.morning.learn.Trips.all().forEach { t -> put(Find.Kind.Trip, t.name, (listOf(t.type.label, t.start) + (t.pack + t.before).map { it.name }).joinToString(", "), "trips") }
        com.lockedin.morning.learn.KeyDates.all().forEach { e -> put(Find.Kind.KeyDate, e.name, (listOf(e.kind.label) + e.gifts).joinToString(", "), "dates") }
        com.lockedin.morning.learn.Upkeep.all().forEach { put(Find.Kind.Upkeep, it.name, com.lockedin.morning.learn.Upkeep.every(it.every, it.months), "upkeep") }
        com.lockedin.morning.learn.MindMap.all(App.settings.mindMaps).forEach { m -> put(Find.Kind.Map, m.title, m.nodes.joinToString(", ") { it.text }, "mindmap/${m.id}") }
        com.lockedin.morning.learn.Recordings.read(App.settings.recordings).list.forEach { r -> put(Find.Kind.Recording, r.title, r.marks.joinToString(", ") { it.text }, "recording/${r.id}") }
        com.lockedin.morning.learn.WindDown.good().forEach { (d, l) -> put(Find.Kind.Good, l.joinToString(", "), d, "good") }
    },
)

/** One index for all screens. It stays in memory, and only the changed parts are made again. */
internal object FindIndex {
    class State(val items: List<Find.Item> = emptyList(), val done: Boolean = false, val part: Int = 0)
    val state = kotlinx.coroutines.flow.MutableStateFlow(State())
    /** How many parts the last run made again. */
    @Volatile var fresh = 0
        private set
    private val gate = kotlinx.coroutines.sync.Mutex()
    private val marks = HashMap<String, Any>()
    private val store = LinkedHashMap<String, List<Find.Item>>()

    /** Lets the quiz of a lesson go first. */
    private suspend fun polite() { while (App.lock.active && App.lock.phase == com.lockedin.morning.guard.Guard.PHASE_QUIZ) kotlinx.coroutines.delay(1000) }

    suspend fun update() = withContext(Dispatchers.IO) {
        gate.lock()
        try {
            var n = 0
            if (store.isEmpty()) state.value = State(staticIndex)
            parts.forEachIndexed { i, p ->
                polite()
                val m = p.mark()
                if (marks[p.name] != m) { store[p.name] = buildList { p.make(this) }; marks[p.name] = m; n++; if (!state.value.done) state.value = State(store.values.flatten(), false, i + 1) }
            }
            fresh = n
            if (n > 0 || !state.value.done) state.value = State(store.values.flatten(), true, parts.size)
        } finally { gate.unlock() }
    }
    val size get() = parts.size
}

/** A magnifying glass over a few sheets. */
@Composable
private fun FindArt() {
    val sheet = extra.card
    val line = extra.stroke
    val glass = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(150.dp, 116.dp)) {
        val u = size.width / 150f
        for ((x, y) in listOf(8f to 20f, 30f to 8f)) {
            drawRoundRect(sheet, Offset(x * u, y * u), Size(78f * u, 96f * u), CornerRadius(10f * u))
            drawRoundRect(line, Offset(x * u, y * u), Size(78f * u, 96f * u), CornerRadius(10f * u), style = Stroke(2f * u))
        }
        for (i in 0..3) drawLine(line, Offset(42f * u, (28f + i * 16f) * u), Offset((if (i == 3) 74f else 96f) * u, (28f + i * 16f) * u), 4f * u, StrokeCap.Round)
        drawCircle(glass.copy(alpha = 0.14f), 28f * u, Offset(98f * u, 62f * u))
        drawCircle(glass, 28f * u, Offset(98f * u, 62f * u), style = Stroke(7f * u))
        drawLine(glass, Offset(119f * u, 83f * u), Offset(138f * u, 104f * u), 10f * u, StrokeCap.Round)
    }
}

@Composable
fun FindScreen(onBack: () -> Unit, onOpen: (String) -> Unit, initial:String="") = GrowPage("Find anything", onBack) { pad ->
    var q by rememberSaveable { mutableStateOf(initial.take(60)) }
    var all by rememberSaveable { mutableStateOf("") } // The group that shows all its rows.
    var generation by remember {mutableStateOf(0)}
    var issue by remember{mutableStateOf(false)}
    LaunchedEffect(generation) {
        issue=false
        try {FindIndex.update()} catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(_:Exception){issue=true}
    }
    val shared by FindIndex.state.collectAsState()
    val items: List<Find.Item>? = shared.items.takeIf { it.isNotEmpty() }
    var kind by rememberSaveable { mutableStateOf("") }
    val off = com.lockedin.morning.learn.way.Way.now.off
    val groups by produceState(emptyList<Find.Group>(), shared, q, off) {
        val source = shared.items
        val query = q
        value = if (query.isBlank()) emptyList()
            else withContext(Dispatchers.Default) {
                val hits = Find.search(source, query).map { g -> Find.Group(g.kind, g.items.filter { com.lockedin.morning.learn.way.Way.allowed(it.route, off) }) }.filter { it.items.isNotEmpty() }
                val wish = com.lockedin.morning.learn.way.Way.wish(query)
                if (wish.isEmpty()) hits else listOf(Find.Group(Find.Kind.Tool, (wish + hits.firstOrNull { it.kind == Find.Kind.Tool }?.items.orEmpty()).distinctBy { it.route + it.title })) + hits.filter { it.kind != Find.Kind.Tool }
            }
    }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    fun keep() { com.lockedin.morning.learn.way.Way.load(); com.lockedin.morning.learn.way.Way.put(com.lockedin.morning.learn.way.Way.now.copy(query = q, filter = kind, scroll = list.firstVisibleItemIndex)) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (q.isNotBlank()) keep() } }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    // The keyboard opens only for a new search, not when you come back from a result.
    LaunchedEffect(Unit) { if (q.isEmpty()) focus.requestFocus() }
    Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
        OutlinedTextField(
            q, { q = it.take(60); all = "" }, Modifier.fillMaxWidth().padding(horizontal = 20.dp).focusRequester(focus),
            singleLine = true, shape = RoundedCornerShape(16.dp), placeholder = { Text("Cards, mistakes, exams, notes…") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = if (q.isEmpty()) null else ({ IconButton(onClick = { q = "" }) { Icon(Icons.Rounded.Close, "Clear") } }),
        )
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item {
                if(!shared.done || issue)TextButton(onClick={generation++}){Text(if(issue)"Search interrupted · retry" else "Reading your things, ${shared.part} of ${FindIndex.size}. You can search the pages now.")}
                val way = com.lockedin.morning.learn.way.Way.now
                if(q.isBlank() && way.query.isNotBlank()) TextButton(onClick={ q=way.query; kind=way.filter; scope.launch { kotlinx.coroutines.delay(500); list.scrollToItem(way.scroll) } }) { Text("Continue your last search: “${way.query}”" + if (way.filter.isEmpty()) "" else " in ${way.filter}") }
                if(q.isNotBlank()) PinSearch(q)
                if(groups.size>1 || kind.isNotEmpty()) Choices(listOf("All")+groups.map{it.kind.label}, kind.ifEmpty{"All"}) { kind = if (it=="All") "" else it }
            }
            if (groups.isEmpty() && items != null) item {
                Column(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FindArt()
                    Spacer(Modifier.height(16.dp))
                    Text(if (q.isBlank()) "Search your own things" else "Nothing found", style = MaterialTheme.typography.titleMedium)
                    Text(if (q.isBlank()) "Type a word to begin." else "Try a shorter word.", style = MaterialTheme.typography.bodyMedium, color = extra.muted, textAlign = TextAlign.Center)
                }
            }
            groups.filter { kind.isEmpty() || it.kind.label == kind }.forEach { g ->
                item(key = g.kind.name) {
                    val more = all == g.kind.name
                    SectionTitle("${g.kind.label} · ${g.items.size}")
                    Group {
                        g.items.take(if (more) MOST else FIRST).forEachIndexed { i, x ->
                            if (i > 0) GroupLine()
                            LineRow(icon(g.kind), Find.snippet(x.title, q), Find.snippet(x.body, q).ifEmpty { null }, onClick = { com.lockedin.morning.learn.way.Way.because = "Search for “$q”"; keep(); onOpen(x.route) }, end = { More() })
                        }
                    }
                    if (!more && g.items.size > FIRST) TextButton(onClick = { all = g.kind.name }) { Text("Show all ${g.items.size}") }
                    if (more && g.items.size > MOST) Text("Type more to see the others.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                }
            }
        }
    }
}
