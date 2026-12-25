package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.SubjectShelf.Lesson
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ShelfData(
    val items: List<Lesson>,
    val videos: Map<String, Video>,
    val deck: Set<String>,
    val recent: List<String>,
    val seenExamples: Set<String>,
)

private suspend fun shelfData(): ShelfData =
    withContext(Dispatchers.IO) {
        val p = Workflows.local.all
        val videos = App.db.videos().readiness().associateBy { it.id }
        val feeds =
            p.filterKeys { it.startsWith("creatorUC") }
                .values
                .mapNotNull { CreatorFeed.decode(it.toString()) }
        val day = Time.todayDate()
        val built =
            Toons.all().map {
                Lesson(
                    Toons.PREFIX + it.id,
                    it.title,
                    "LockedIn",
                    it.group,
                    mapOf(
                        "equipment" to "None",
                        "style" to "Demonstration",
                        "language" to "English",
                        "captions" to "English",
                    ),
                )
            }
        val saved = videos.values.map { Lesson(it.id, it.title, it.channel, it.genre) }
        val new =
            feeds.flatMap { s ->
                s.available(day).map { Lesson(it.id, it.title, s.name, s.category) }
            }
        val items =
            (built + saved + new)
                .distinctBy { it.id }
                .map { l ->
                    l.copy(
                        extra =
                            l.extra +
                                SubjectShelf.parse(p["subjectTag." + l.id]?.toString().orEmpty())
                    )
                }
        val deck =
            App.db
                .cards()
                .forActions()
                .flatMap { CreatorFeed.keywords(it.front + " " + Hard.answer(it)) }
                .toSet()
        val recent =
            videos.values.filter { it.completedAt > 0 && it.completedAt >= Time.now() - 604800000L }
        val ids = recent.map { it.id }.toSet()
        ShelfData(
            items,
            videos,
            deck,
            recent.map { it.channel },
            items
                .filter { it.id in ids }
                .map { it.tag("example").lowercase() }
                .filter { it.isNotBlank() }
                .toSet(),
        )
    }

@Composable
private fun TagEditor(l: Lesson, done: (Map<String, String>) -> Unit) {
    var m by remember(l) { mutableStateOf(l.extra) }
    fun put(k: String, v: String) {
        m = m + (k to v)
    }
    @Composable
    fun input(k: String, label: String) {
        DField(label, m[k].orEmpty(), 200) { put(k, it) }
    }
    @Composable
    fun choices(k: String, label: String, values: List<String>) {
        DText(label)
        Choices(values, m[k].orEmpty()) { put(k, if (m[k] == it) "" else it) }
    }
    Text(l.title, style = MaterialTheme.typography.titleMedium)
    DText("Enter only details you know. Blank fields are treated as unknown.")
    input("branches", "Paths · Science/Space, Physics/Gravity")
    input("topics", "Topics")
    choices("level", "Assumed knowledge", SubjectShelf.levels)
    choices("style", "Teaching style", SubjectShelf.formats)
    input("requires", "Prerequisite words · comma separated")
    input("example", "Worked example or demonstration name")
    input("equipment", "Equipment or software · None if unnecessary")
    input("language", "Teaching language")
    input("captions", "Caption language")
    choices("units", "Measurement system", listOf("Metric", "US customary", "Both"))
    input("practice", "Time spent solving on screen (%)")
    input("role", "Playing position")
    input("skill", "Sport skill")
    input("league", "Competition level")
    choices("season", "Best season", SubjectShelf.seasons)
    input("year", "Breakthrough year")
    input("place", "Local place")
    listOf(
            "small" to "Clear on a small screen",
            "mute" to "Understandable muted",
            "spoilerFree" to "Score hidden",
        )
        .forEach { (k, name) ->
            SelectChip(name, m[k] == "Yes") { put(k, if (m[k] == "Yes") "" else "Yes") }
        }
    val pct = m["practice"].orEmpty()
    BigButton("Save lesson details", enabled = pct.isBlank() || pct.toIntOrNull() in 0..100) {
        done(m)
    }
}

@Composable
internal fun SubjectDesk(open: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val p = Workflows.local
    var rev by remember { mutableIntStateOf(0) }
    val snapshot by produceState<ShelfData?>(null, rev) { value = shelfData() }
    val data =
        snapshot
            ?: run {
                DText("Reading saved material…")
                return
            }
    val pool = data.items
    var page by rememberSaveable { mutableStateOf("Browse") }
    var edit by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var settings by remember {
        mutableStateOf(SubjectShelf.parse(p.getString("subjectCurrent", "").orEmpty()))
    }
    fun update(m: Map<String, String>) {
        settings = m
        p.edit().putString("subjectCurrent", SubjectShelf.json(m)).apply()
    }
    fun set(k: String, v: String) = update(settings + (k to v))
    fun get(k: String) = settings[k].orEmpty()
    fun selected(k: String) = get(k) == "Yes"
    @Composable
    fun input(k: String, label: String) {
        DField(label, get(k), 200) { set(k, it) }
    }
    @Composable
    fun choose(k: String, values: List<String>) {
        Choices(values, get(k)) { set(k, if (get(k) == it) "" else it) }
    }
    @Composable
    fun toggle(k: String, label: String) {
        SelectChip(label, selected(k)) { set(k, if (selected(k)) "" else "Yes") }
    }
    val today = Time.todayDate()
    val filter =
        remember(settings, query, data, today) {
            SubjectShelf.Filter(
                query,
                SubjectShelf.terms(get("omit")),
                SubjectShelf.levels.indexOf(get("level")).takeIf { it >= 0 },
                if (selected("tools")) SubjectShelf.terms(get("equipment")) else null,
                selected("mute"),
                selected("small"),
                selected("spoilers"),
                get("style"),
                selected("onlyTools"),
                get("practice").toIntOrNull()?.takeIf { it in 0..100 },
                listOf(
                        "language",
                        "captions",
                        "units",
                        "role",
                        "league",
                        "skill",
                        "place",
                        "branches",
                    )
                    .associateWith { get(it) },
                SubjectShelf.terms(get("positive")),
                CreatorFeed.keywords(get("vocab")),
                if (selected("season")) SubjectShelf.season(today, selected("south")) else "",
                get("limit")
                    .toIntOrNull()
                    ?.takeIf { it > 0 }
                    ?.let { SubjectShelf.ceiling(data.recent, it) } ?: emptySet(),
                if (selected("newExample")) data.seenExamples else emptySet(),
            )
        }
    val sorted by
        produceState<List<Lesson>>(emptyList(), filter, pool, settings) {
            val historical = selected("history")
            val weekend = selected("weekend")
            val until = get("until")
            val anchor = pool.find { it.id == get("anchor") }
            val different = selected("another")
            val newContext = selected("context")
            val avoid = selected("bed") && Time.hour() >= 20
            value =
                withContext(Dispatchers.Default) {
                    if (
                        weekend && today.dayOfWeek.value < 6 ||
                            avoid ||
                            runCatching { LocalDate.parse(until) < today }.getOrDefault(false)
                    )
                        emptyList()
                    else {
                        val options =
                            if (anchor == null) pool
                            else
                                SubjectShelf.relatives(anchor, pool).filter {
                                    (!different ||
                                        it.difficulty >= 0 &&
                                            anchor.difficulty >= 0 &&
                                            it.difficulty != anchor.difficulty) &&
                                        (!newContext ||
                                            it.tag("place").isNotBlank() &&
                                                it.tag("place") != anchor.tag("place"))
                                }
                        val results = options.filter { filter.reasons(it).isEmpty() }
                        if (historical)
                            results
                                .filter { it.tag("year").toIntOrNull() != null }
                                .sortedBy { it.tag("year").toInt() }
                        else results.sortedByDescending { filter.score(it) }
                    }
                }
        }
    Choices(listOf("Browse", "Filter", "Collections", "Compare", "Label"), page) {
        page = it
        edit = ""
    }
    val subject = pool.find { it.id == edit }
    if (subject != null) {
        TextButton(onClick = { edit = "" }) { Text("Cancel editing") }
        TagEditor(subject) { m ->
            p.edit().putString("subjectTag." + subject.id, SubjectShelf.json(m)).apply()
            rev++
            edit = ""
        }
        return
    }
    if (page == "Filter") {
        DText(
            "These filters shape this shelf only. Add details in Label first. Strict filters skip unknown values."
        )
        input("positive", "Include any topic · comma separated")
        input("omit", "Exclude subtopics or themes")
        input("branches", "Subject path or branch")
        DText("Maximum difficulty")
        choose("level", SubjectShelf.levels)
        DText("Prefer a style")
        choose("style", SubjectShelf.formats)
        input("practice", "Preferred practice proportion (%)")
        input("language", "Teaching language")
        input("captions", "Caption language")
        input("vocab", "Match vocabulary from class")
        input("units", "Preferred unit system")
        toggle("tools", "Check equipment and software")
        if (selected("tools")) input("equipment", "Available tools · comma separated")
        toggle("onlyTools", "Practical work requiring tools")
        toggle("mute", "Watch on mute")
        toggle("small", "Small screen")
        toggle("newExample", "Hide examples seen in the past week")
        input("limit", "Maximum per creator in seven days")
        toggle("spoilers", "Only match analysis marked score hidden")
        input("role", "Playing position")
        input("skill", "Skill")
        input("league", "Competition level")
        input("place", "Local place")
        toggle("history", "Order historical breakthroughs by year")
        toggle("season", "Seasonal picks")
        if (selected("season")) toggle("south", "Southern hemisphere")
        toggle("weekend", "Weekend only")
        toggle("bed", "Hide after 8 pm")
        input("until", "Last date of interest · YYYY-MM-DD")
        toggle("another", "Different difficulty from the chosen lesson")
        toggle("context", "Apply the idea in a different place")
        BigButton("See ${sorted.size} matches") { page = "Browse" }
        TextButton(
            onClick = {
                update(emptyMap())
                query = ""
            }
        ) {
            Text("Clear all filters")
        }
        return
    }
    if (page == "Collections") {
        var name by rememberSaveable { mutableStateOf("") }
        DText(
            "Save filters under a subject name. Combine a saved collection’s inclusion and exclusion words with your current filters."
        )
        DField("Subject name", name, 60) { name = it }
        val keys = remember(rev) { p.all.keys.filter { it.startsWith("shelf.") }.sorted() }
        BigButton(
            if ("shelf." + name.trim() in keys) "Update collection" else "Save current filters",
            enabled = name.isNotBlank(),
        ) {
            p.edit().putString("shelf." + name.trim(), SubjectShelf.json(settings)).apply()
            rev++
            name = ""
        }
        keys.forEach { k ->
            val other = SubjectShelf.parse(p.getString(k, "").orEmpty())
            DLink(k.substringAfter('.'), other.values.filter { it.isNotEmpty() }.joinToString()) {
                update(other)
                page = "Browse"
                query = ""
            }
            Row {
                TextButton(
                    onClick = {
                        update(SubjectShelf.combine(settings, other))
                        toast(ctx, "Terms combined · save as a collection")
                    }
                ) {
                    Text("Combine terms")
                }
                TextButton(
                    onClick = {
                        p.edit().remove(k).apply()
                        rev++
                    }
                ) {
                    Text("Delete")
                }
            }
        }
        val required = field("subjectGoals", "Curriculum topics · comma separated")
        DText(
            "Missing from current results · " +
                SubjectShelf.gaps(SubjectShelf.terms(required), sorted).joinToString().ifBlank {
                    "None"
                }
        )
        DText("Narrow this collection using shared words")
        SubjectShelf.siblings(sorted).forEach { (t, n) ->
            TextButton(
                onClick = {
                    set("positive", t)
                    page = "Browse"
                }
            ) {
                Text("$t · $n lessons")
            }
        }
        return
    }
    if (page == "Compare") {
        val a = sorted.firstOrNull { it.difficulty == 0 }
        val b =
            sorted.firstOrNull {
                it.difficulty == 2 && (a == null || it.topics.intersect(a.topics).isNotEmpty())
            }
        if (a != null && b != null)
            Row(Modifier.fillMaxWidth()) {
                listOf(a, b).forEach { l ->
                    Column(Modifier.weight(1f).padding(6.dp)) {
                        Text(l.tag("level"))
                        Text(l.title)
                        DText(
                            l.creator +
                                "\n" +
                                data.videos[l.id]?.summary.orEmpty().ifBlank { l.tag("topics") }
                        )
                    }
                }
            }
        else
            DText(
                "Label one beginner and one expert explanation with a shared concept, then include both in your results."
            )
        return
    }
    DField("Search saved lessons, built-ins and feeds", query) { query = it }
    val label = page == "Label"
    var sample by rememberSaveable { mutableStateOf(false) }
    var amount by rememberSaveable { mutableIntStateOf(10) }
    var seeds by rememberSaveable { mutableStateOf(listOf<String>()) }
    val matches =
        if (label) pool.filter { it.text.contains(query, true) }
        else if (sample) SubjectShelf.sample(sorted) else sorted
    if (label) {
        DText(
            "Choose several examples to build a subject from their title words and tags, or tap a title to label it."
        )
        if (seeds.size >= 2)
            TextButton(
                onClick = {
                    val items = pool.filter { it.id in seeds }
                    val words =
                        SubjectShelf.siblings(items)
                            .map { it.first }
                            .ifEmpty { items.flatMap { it.topics }.distinct().take(12) }
                    update(mapOf("positive" to words.joinToString()))
                    page = "Collections"
                    query = ""
                }
            ) {
                Text("Build a subject from ${seeds.size} examples")
            }
    } else {
        DText(
            "${matches.size} ${if(matches.size==1)"match" else "matches"} · ${pool.size} lessons in the library and feeds"
        )
        SelectChip("Three different branches", sample) { sample = !sample }
        if (settings.isNotEmpty())
            TextButton(
                onClick = {
                    update(emptyMap())
                    query = ""
                }
            ) {
                Text("Clear shelf filters")
            }
    }
    matches.take(amount).forEach { l ->
        key(l.id) {
            AppCard {
                DLink(
                    l.title,
                    listOf(l.creator, l.paths.joinToString(" / "), l.tag("level"), l.tag("style"))
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                ) {
                    edit = l.id
                }
                if (label)
                    SelectChip("Use as example", l.id in seeds) {
                        seeds = if (l.id in seeds) seeds - l.id else seeds + l.id
                    }
                else {
                    if (l.tag("language").isNotBlank() || l.tag("captions").isNotBlank())
                        DText("Spoken · ${l.tag("language")}\nCaptions · ${l.tag("captions")}")
                    l.practice?.let {
                        DText("On-screen practice · $it%")
                        Bar(it / 100f)
                    }
                    val terms = SubjectShelf.terms(l.tag("requires"))
                    if (terms.isNotEmpty())
                        DText(
                            "Prerequisite words in recent cards · ${SubjectShelf.vocab(l,data.deck).size}/${terms.size}"
                        )
                    val video = data.videos[l.id]
                    if (Toons.isToon(l.id) || video?.status == VideoStatus.QUEUED)
                        TextButton(
                            onClick = {
                                if (!Guard.lessonActive())
                                    Guard.startLesson(ctx, locking = false, requested = l.id)
                                else toast(ctx, "Finish the current lesson first")
                            }
                        ) {
                            Text("Watch unlocked")
                        }
                    else if (video != null)
                        TextButton(onClick = { open("video/" + android.net.Uri.encode(l.id)) }) {
                            Text("Open saved lesson")
                        }
                    else
                        TextButton(
                            onClick = {
                                scope.launch {
                                    App.db
                                        .videos()
                                        .insertIgnore(
                                            Video(l.id, l.title, l.creator, genre = l.base)
                                        )
                                    rev++
                                    toast(ctx, "Added to the lesson queue")
                                }
                            }
                        ) {
                            Text("Add to queue")
                        }
                    TextButton(
                        onClick = {
                            update(mapOf("anchor" to l.id))
                            query = ""
                            sample = false
                        }
                    ) {
                        Text("Find related lessons")
                    }
                }
            }
        }
    }
    if (matches.size > amount) TextButton(onClick = { amount += 12 }) { Text("More lessons") }
}
