package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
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
                    AppCard(Modifier.fillMaxWidth()) {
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
