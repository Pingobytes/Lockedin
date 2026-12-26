package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.way.Way
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.way.OftenNext

// Keep the full directory out of the Today shortcut bar’s class initializer.
internal val deskPages =
    linkedMapOf(
        "concept" to
            ("Concept map" to "Build and recall ideas, trace evidence and plan tomorrow’s study"),
        "repair" to
            ("Mistake notebook" to "Learn from missed cards, repair steps and retest corrections"),
        "reviewlab" to ("Card order and ideas" to "Rules for the order, spoken recall, evidence, near misses, maps and photos"),
        "reviews" to
            ("Review planner" to
                "Forecast time, spread overdue cards, pause a source or set an exam cap"),
        "session" to
            ("Work session" to "Set a stopping point, capture progress and compare focus ratings"),
        "quiet" to ("Quiet start" to "Return to your work without opening a feed"),
        "passes" to
            ("App passes" to
                "Finish an app visit, plan catch-up time, personalise prompts or check usage"),
        "rules" to
            ("Restriction check" to
                "Simulate a day, set temporary exceptions and try an observation week"),
        "group" to
            ("Group study" to
                "Private turns, votes, demonstrations, readings and meeting handover"),
        "creators" to
            ("Creator feeds" to
                "Follow a channel or series, check new lessons and save course editions"),
        "subjects" to
            ("Subject library" to
                "Custom genres, difficulty, teaching style, examples and equipment"),
        "vault" to ("Privacy and storage" to "What leaves the phone, profiles, exports, storage, sync and repair"),
        "data" to
            ("Data and privacy" to
                "Inspect backups, protect notes and control recent app previews"),
        "layout" to ("My workspace" to "Organise tabs, shortcuts, tools and searches"),
        "games" to
            ("Puzzle room" to "Bridges, mirrors, maps, witnesses, elections and more to solve"),
        "city" to
            ("Learning city" to "Build districts, collect work and compare independent attempts"),
        "field" to
            ("Field notebook" to
                "Observations, sampling squares, habitats and shadow measurements"),
        "language" to
            ("Language practice" to "Word order, vocabulary, translation and conversation"),
        "attention" to ("Attention log" to "What pulls you away, when, where and how you come back"),
        "proof" to ("Evidence of progress" to "How sure a skill is, new situations, questions and your own measure"),
        "way" to ("Find your way" to "Your way back, a map of the app, one inbox, page sets and undo"),
        "safety" to ("Locks and safety" to "Why a lock is on, its history, phone limits, notices and the exit"),
        "dawn" to ("Morning helpers" to "Leave by, alarm names, messages first, only listen and short tasks"),
        "series" to ("Series and limits" to "Next episodes, courses, copies, rules, limits and family picks"),
        "film" to ("Video desk" to "Questions, labels, corrections, your own videos and a scene check"),
        "comfort" to ("Comfort and access" to "Text size, ruler, focus, voice, vibration and reach of the thumb"),
        "world" to ("Journeys" to "A pond, a deep sea, stories, a building scene and Pip"),
        "prizes" to ("Marks and rewards" to "Marks for good work, own rewards and thank-you messages"),
        "design" to ("Design bench" to "Levers, towers, packaging, layouts and decisions"),
        "queue" to ("Queue planner" to "Projects, prerequisites, local lesson search and creators"),
        "projects" to
            ("Projects" to "Milestones, materials, experiments, working files and portfolios"),
        "coach" to
            ("Tutoring" to "Swap activities, work and feedback between a tutor and a learner"),
        "share" to
            ("Sharing" to "Send collections, see what left the phone and hide private lines"),
        "term" to
            ("Term plan" to "Courses, reading order, assessments, catch-up and campus travel"),
        "examlab" to ("Exam lab" to "Syllabus photos, adaptive mock, oral exam, formulas and new numbers"),
        "mock" to ("Mock paper" to "Plan marks, simulate exam conditions and re-mark answers"),
        "partner" to ("Partner work" to "Sessions, hints, voice notes and feedback with one person"),
        "room" to ("Wi-Fi room" to "Shared board, quiet signals, questions and predictions on several phones"),
        "pair" to ("Two learners" to "Compare private attempts together on one phone"),
        "habit" to
            ("Habit experiment" to "Try a new cue, add short efforts and review your routine"),
        "schedules" to ("Focus schedule" to "Try a week, skip a day or look through activity"),
        "plan" to ("Morning fit" to "Check tomorrow’s schedule and protect time to get ready"),
        "genres" to ("Subject rotation" to "Mix genres and choose a length for each"),
        "offline" to ("Offline check" to "Find lessons with local visuals and questions"),
        "questions" to
            ("My questions" to "Write questions with a source, practise them and allow other spellings"),
        "appeals" to ("Question review" to "Check disputed answers against the source"),
        "draft" to ("Assignment" to "Map a draft to its rubric and save the next step"),
        "explain" to ("Then and now" to "Compare explanations from two attempts"),
        "lab" to
            ("Motion lab" to "Ball drop, collisions, tactics, race splits and animated scenes"),
        "sport" to
            ("Team and sport" to "Practice log, match notes, line-ups, formations, rules and tournaments"),
        "motion" to ("Technique" to "Line up two local recordings and move through them together"),
        "access" to ("Emergency access" to "Configure or practise a private exit"),
    )

internal val deskGroups = linkedMapOf(
    "Focus" to listOf("access", "rules", "safety", "session", "quiet", "passes", "attention", "schedules", "habit", "plan", "dawn"),
    "Study" to listOf("reviews", "repair", "reviewlab", "concept", "questions", "appeals", "explain", "proof", "language"),
    "Lessons" to listOf("genres", "queue", "offline", "subjects", "creators", "film", "series"),
    "School" to listOf("term", "projects", "draft", "examlab", "mock"),
    "Together" to listOf("group", "coach", "share", "partner", "room", "pair"),
    "Explore" to listOf("games", "city", "world", "prizes", "field", "design", "lab", "sport", "motion"),
    "Personal" to listOf("layout", "vault", "data", "comfort", "way"),
)

internal fun deskResults(group: String, query: String, pins: Set<String>, mode: String, hidden: Set<String>): List<String> {
    val preferred = when (mode) {
        "Coach" -> listOf("pair", "motion", "lab", "mock", "appeals")
        "Creator" -> listOf("design", "draft", "lab", "field", "language")
        else -> emptyList()
    }
    val order = when (group) {
        "Pinned" -> pins.toList()
        "All" -> (listOf("access") + pins + preferred + "layout" + deskGroups.values.flatten() + deskPages.keys).distinct()
        else -> deskGroups[group].orEmpty()
    }
    val words = query.trim().split(Regex("\\s+"))
    return order.filter { id ->
        val (title, detail) = deskPages[id] ?: return@filter false
        val text = "$title $detail"
        words.all { text.contains(it, ignoreCase = true) } && Way.allowed("desk/$id", hidden)
    }
}

@Composable
internal fun DeskDirectory(back: () -> Unit, open: (String) -> Unit) {
    val prefs = Workflows.local
    val s = App.settings
    val pins = watch { s.deskPins }
    val mode = watch { s.workspace }
    LaunchedEffect(Unit) { Way.load() }
    val hidden = Way.now.off
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    val filters = remember { listOf("All", "Pinned") + deskGroups.keys }
    val results = remember(filter, search, pins, mode, hidden) { deskResults(filter, search, pins, mode, hidden) }
    val running = filter in listOf("All", "Explore") && "Running pace".contains(search.trim(), true) &&
        Way.allowed("studio/solve-running-pace", hidden)
    val count = results.size + if (running) 1 else 0
    val scroll = rememberLazyListState()
    var last by remember { mutableStateOf(search to filter) }
    LaunchedEffect(search, filter) {
        if (last != (search to filter)) scroll.scrollToItem(0)
        last = search to filter
    }
    GrowPage("Study desk", back) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
            OutlinedTextField(search, { search = it.take(100) }, Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                label = { Text("Find a tool") }, singleLine = true, shape = MaterialTheme.shapes.medium,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = if (search.isEmpty()) null else ({
                    IconButton(onClick = { search = "" }) { Icon(Icons.Rounded.Close, "Clear search") }
                }))
            LazyRow(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters, key = { it }) { name ->
                    SelectChip(name, filter == name) { filter = name }
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = scroll,
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)) {
                if (filter == "All" && search.isBlank() && !prefs.getString("next", "").isNullOrBlank() && Way.allowed("desk/draft", hidden)) {
                    item("resume") {
                        DLink("Resume · " + prefs.getString("assignment", "").orEmpty().ifBlank { "Assignment" },
                            "Done · " + prefs.getString("done", "") + "\nNext · " + prefs.getString("next", "")) { open("desk/draft") }
                    }
                }
                item("count") {
                    Text("$count " + if (count == 1) "tool" else "tools", color = extra.muted, style = MaterialTheme.typography.labelLarge)
                }
                if (count == 0) item("empty") {
                    FullCard {
                        Text(if (filter == "Pinned" && pins.isEmpty()) "Pin a tool to keep it here." else "No matches in $filter.",
                            style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { search = ""; filter = "All" }) { Text("Show all tools") }
                    }
                }
                items(results, key = { it }, contentType = { "tool" }) { id ->
                    val (title, detail) = deskPages.getValue(id)
                    val pinned = id in pins
                    AppCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 16.dp, end = 5.dp, top = 13.dp, bottom = 13.dp),
                        onClick = { open("desk/$id") }) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(title, style = MaterialTheme.typography.titleMedium)
                                Text(detail, color = extra.muted, style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(onClick = {
                                Way.remember("a pin")
                                s.deskPins = if (pinned) pins - id else pins + id
                            }) {
                                Icon(if (pinned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    if (pinned) "Unpin $title" else "Pin $title",
                                    tint = if (pinned) MaterialTheme.colorScheme.primary else extra.muted)
                            }
                        }
                    }
                }
                if (running) item("pace") {
                    DLink("Running pace", "Adjust the speed inside a live race") { open("studio/solve-running-pace") }
                }
                item("next") { OftenNext("desk/home", open) }
            }
        }
    }
}
