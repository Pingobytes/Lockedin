package com.lockedin.morning.ui.main

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.actions.Action
import com.lockedin.morning.actions.Actions
import com.lockedin.morning.actions.Input
import com.lockedin.morning.actions.Source
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.NoteTitle
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.*

@Composable
internal fun ActionsLink(open: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF09393F), Color(0xFF095968))))
            .clickable { open("actions") }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Actions", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Text(
                "500 tools for your data, notes and projects",
                color = Color(0xFFC4F9EB),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Icon(
            Icons.Rounded.AutoAwesomeMotion,
            null,
            Modifier.padding(start = 10.dp).size(44.dp),
            tint = Color(0xFF82F4D2),
        )
    }
}

private val sections = listOf("Your history", "Writing", "Planning", "Analysis", "Making")
private val symbols =
    listOf(
        Icons.Rounded.Insights,
        Icons.Rounded.EditNote,
        Icons.Rounded.Event,
        Icons.Rounded.Functions,
        Icons.Rounded.Palette,
    )

@Composable
internal fun ActionsScreen(initial: String?, words: String = "", back: () -> Unit) {
    val catalog by
        produceState<List<Action>?>(null) {
            value = withContext(Dispatchers.Default) { Actions.list }
        }
    val prefs = remember { App.ctx.getSharedPreferences("actions", 0) }
    var pins by remember {
        mutableStateOf(prefs.getStringSet("pins", emptySet()).orEmpty().toSet())
    }
    var id by rememberSaveable { mutableStateOf(initial) }
    var direct by rememberSaveable { mutableStateOf(initial != null) }
    var group by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableIntStateOf(-1) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var carry by rememberSaveable { mutableStateOf(words) }
    val list = rememberLazyListState()
    val overview = rememberLazyListState()
    fun pin(key: String) {
        pins = if (key in pins) pins - key else pins + key
        prefs.edit().putStringSet("pins", pins).apply()
    }
    fun leave() {
        when {
            id != null && !direct -> id = null
            group.isNotEmpty() -> {
                group = ""
                query = ""
                list.requestScrollToItem(0)
            }
            else -> back()
        }
    }
    BackHandler(enabled = !direct && (id != null || group.isNotEmpty())) { leave() }
    GrowPage("Actions", ::leave) { pad ->
        val body = Modifier.fillMaxSize().padding(pad).imePadding()
        val all = catalog
        if (all == null) {
            Box(body, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@GrowPage
        }
        val selected = id?.let { Actions.byId[it] }
        if (selected != null) {
            key(selected.id) {
                Runner(selected, body, selected.id in pins, { pin(selected.id) }, carry) { result ->
                    carry = result
                    id = null
                    direct = false
                    category = -1
                    saved = false
                    query = ""
                    group = ""
                    overview.requestScrollToItem(0)
                }
            }
            return@GrowPage
        }
        val groups = remember(all) { all.groupBy { it.group } }
        val carrying = carry.isNotEmpty()
        val domains =
            remember(groups) { groups.keys.mapIndexed { index, g -> g to index / 5 }.toMap() }
        val rows =
            remember(query, category, group, pins, saved, carrying) {
                val keys = query.lowercase().split(" ").filter { it.isNotBlank() }
                all.filter { a ->
                    (!carrying || a.source == Source.EDITOR) &&
                        (if (group.isNotEmpty()) a.group == group
                        else category < 0 || category == domains[a.group]) &&
                        (!saved || a.id in pins) &&
                        keys.all { it in a.index }
                }
            }
        val browsing = group.isEmpty() && query.isBlank() && !saved
        val state = if (browsing) overview else list
        Column(body) {
            OutlinedTextField(
                query,
                {
                    query = it.take(90)
                    list.requestScrollToItem(0)
                },
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                placeholder = {
                    Text(
                        if (group.isNotBlank()) "Search $group"
                        else if (carrying || saved || category >= 0) "Search these actions"
                        else "Search all 500 actions"
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty())
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, "Clear search")
                        }
                },
            )
            if (group.isEmpty())
                Row(
                    Modifier.horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectChip("All", category < 0 && !saved) {
                        category = -1
                        saved = false
                        overview.requestScrollToItem(0)
                        list.requestScrollToItem(0)
                    }
                    SelectChip("Saved", saved) {
                        saved = true
                        category = -1
                        list.requestScrollToItem(0)
                    }
                    sections.forEachIndexed { i, name ->
                        if (i > 0 || !carrying)
                            SelectChip(name, category == i) {
                                saved = false
                                category = i
                                overview.requestScrollToItem(0)
                                list.requestScrollToItem(0)
                            }
                    }
                }
            else TextButton(onClick = ::leave) { Text("‹   $group   ·   ${rows.size}") }
            if (carry.isNotEmpty())
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Choose an action for this result",
                        Modifier.weight(1f),
                        color = extra.muted,
                    )
                    TextButton(onClick = { carry = "" }) { Text("Discard") }
                }
            LazyColumn(
                Modifier.weight(1f),
                state,
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 42.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                if (browsing) {
                    groups.forEach { (g, actions) ->
                        val idx = domains.getValue(g)
                        if (carrying && actions.first().source != Source.EDITOR) return@forEach
                        if (category >= 0 && category != idx) return@forEach
                        if (g == groups.keys.elementAt(idx * 5))
                            item(key = "title$idx") {
                                Text(
                                    sections[idx],
                                    Modifier.padding(top = 6.dp),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                        item(key = g, contentType = "group") {
                            AppCard(
                                Modifier.fillMaxWidth(),
                                onClick = {
                                    group = g
                                    list.requestScrollToItem(0)
                                },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val c =
                                        listOf(
                                            tone.Mint,
                                            tone.Iris,
                                            tone.Flame,
                                            tone.Sky,
                                            tone.Rose,
                                        )[idx]
                                    Icon(
                                        symbols[idx],
                                        null,
                                        Modifier.size(43.dp)
                                            .background(
                                                c.copy(alpha = .14f),
                                                RoundedCornerShape(14.dp),
                                            )
                                            .padding(9.dp),
                                        tint = c,
                                    )
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(g, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            actions.first().title,
                                            color = extra.muted,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    Text(actions.size.toString(), color = extra.muted)
                                    More()
                                }
                            }
                        }
                    }
                } else {
                    if (group.isBlank())
                        item {
                            Text(
                                if (rows.size == 1) "1 action" else "${rows.size} actions",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    if (rows.isEmpty())
                        item {
                            DText(
                                if (saved) "Tap a bookmark to save an action here."
                                else "No matches. Try fewer words or choose All."
                            )
                        }
                    items(rows, key = { it.id }, contentType = { "action" }) { a ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(extra.card)
                                .clickable { id = a.id }
                                .padding(start = 15.dp, top = 12.dp, bottom = 12.dp, end = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(a.title, style = MaterialTheme.typography.titleMedium)
                                if (group.isBlank())
                                    Text(
                                        a.group,
                                        color = extra.muted,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                            }
                            Bookmark(a.id in pins, a.title) { pin(a.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Bookmark(on: Boolean, title: String, tap: () -> Unit) =
    IconButton(onClick = tap) {
        Icon(
            if (on) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
            (if (on) "Unsave " else "Save ") + title,
            tint = if (on) MaterialTheme.colorScheme.primary else extra.muted,
        )
    }

private suspend fun readInput(source: Source, raw: String): Input {
    val db = App.db
    return when (source) {
        Source.EDITOR -> Input(raw)
        Source.LESSONS -> Input(raw, videos = db.videos().forActions())
        Source.CARDS -> Input(raw, cards = db.cards().forActions())
        Source.REVIEWS ->
            Input(
                raw,
                cards = db.cards().forActions(),
                logs = db.reviews().forActions(Time.daysAgo(89)).reversed(),
            )
        Source.SESSIONS -> Input(raw, sessions = db.study().recent().reversed())
        Source.DAYS -> Input(raw, days = db.days().sinceNow(Time.daysAgo(89)))
    }
}

private fun Input.countFor(source: Source) =
    when (source) {
        Source.EDITOR -> 1
        Source.LESSONS -> videos.size
        Source.CARDS -> cards.size
        Source.REVIEWS -> logs.size
        Source.SESSIONS -> sessions.size
        Source.DAYS -> days.size
    }

@Suppress("DEPRECATION")
@Composable
private fun Runner(
    a: Action,
    body: Modifier,
    pinned: Boolean,
    pin: () -> Unit,
    carry: String,
    reuse: (String) -> Unit,
) {
    val editor = a.source == Source.EDITOR
    val budget = a.budget
    var value by rememberSaveable {
        mutableStateOf(if (editor) carry else if (budget) a.example else "")
    }
    var output by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val focus = LocalFocusManager.current
    val scroll = rememberLazyListState()
    val export =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/octet-stream")
        ) { uri ->
            if (uri != null)
                scope.launch {
                    val result = output
                    notice =
                        withContext(Dispatchers.IO) {
                            try {
                                checkNotNull(ctx.contentResolver.openOutputStream(uri, "wt"))
                                    .bufferedWriter()
                                    .use { it.write(result) }
                                "Saved"
                            } catch (e: Exception) {
                                "Couldn’t save the file."
                            }
                        }
                }
        }
    fun update(v: String) {
        if (v.length > 12000) {
            notice = "Use up to 12,000 characters."
            return
        }
        value = v
        output = ""
        notice = ""
    }
    fun run() {
        focus.clearFocus()
        val entered = value
        if (budget && entered.toIntOrNull() !in 1..1440) {
            notice = "Choose 1 to 1440 minutes."
            return
        }
        loading = true
        notice = ""
        output = ""
        scope.launch {
            try {
                val (result, n) =
                    withContext(Dispatchers.Default) {
                        val input = readInput(a.source, entered)
                        val count = input.countFor(a.source)
                        val result = if (count == 0) "" else a.run(input)
                        result to count
                    }
                if (entered == value) {
                    val noMatch = result == "No matches in this input."
                    output = if (noMatch) "" else result
                    notice =
                        when {
                            noMatch && !editor -> "No matching records out of $n checked."
                            noMatch -> result
                            n == 0 -> "No records yet. This action uses your own history."
                            editor -> ""
                            else -> "Checked $n records on this device."
                        }
                }
                // Reveal the result on compact displays once the keyboard closes.
                if (output.isNotBlank()) {
                    withFrameNanos {}
                    scroll.scrollToItem(if (editor || budget) 3 else 2)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice =
                    if (
                        e is IllegalArgumentException &&
                            e !is NumberFormatException &&
                            e.message?.endsWith('.') == true &&
                            e.message != "Failed requirement."
                    )
                        e.message.orEmpty()
                    else "Check the input format and try again."
            } finally {
                loading = false
            }
        }
    }
    LazyColumn(
        body,
        state = scroll,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 48.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        a.group.uppercase(),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(a.title, style = MaterialTheme.typography.headlineSmall)
                }
                Bookmark(pinned, a.title, pin)
            }
        }
        item { DText(a.hint) }
        if (editor || budget)
            item {
                OutlinedTextField(
                    value,
                    ::update,
                    Modifier.fillMaxWidth(),
                    enabled = !loading,
                    label = { Text(if (editor) "Your input" else "Available minutes") },
                    minLines = if (editor) 4 else 1,
                    maxLines = if (editor) 10 else 1,
                    shape = RoundedCornerShape(18.dp),
                    textStyle =
                        if (a.group == "Pixel workshop")
                            MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace
                            )
                        else MaterialTheme.typography.bodyMedium,
                )
                if (editor)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        if (value.isEmpty())
                            TextButton(onClick = { update(a.example) }, enabled = !loading) {
                                Text("Try example")
                            }
                        else
                            TextButton(onClick = { update("") }, enabled = !loading) {
                                Text("Clear")
                            }
                        TextButton(
                            onClick = { picking = true },
                            enabled = !loading && value.isEmpty(),
                        ) {
                            Text("From notes")
                        }
                    }
            }
        item {
            BigButton(
                if (loading) "Working…" else if (editor) "Run action" else "Check my history",
                enabled = !loading && (!editor || value.isNotBlank()),
            ) {
                run()
            }
        }
        if (notice.isNotBlank()) item { DText(notice) }
        if (output.isNotBlank())
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Result",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (
                            output.length <= 12000 &&
                                output.lines().size <= 300 &&
                                !output.endsWith("… Result shortened.")
                        ) {
                            TextButton(onClick = { reuse(output) }) { Text("Next action →") }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        TextButton(
                            onClick = {
                                clip.setText(AnnotatedString(output))
                                notice = "Copied"
                            }
                        ) {
                            Text("Copy")
                        }
                        val complete = "… Result shortened." !in output
                        TextButton(
                            onClick = { export.launch("${a.id}.${a.extension}") },
                            enabled = complete,
                        ) {
                            Text("Save file")
                        }
                        if (editor && complete && output.length <= 12000)
                            TextButton(onClick = { update(output) }) { Text("Replace input") }
                    }
                    val mono =
                        a.group == "Pixel workshop" ||
                            a.group == "Table operations" ||
                            a.title.startsWith("Plot points")
                    SelectionContainer {
                        Text(
                            output,
                            if (mono) Modifier.horizontalScroll(rememberScrollState())
                            else Modifier,
                            style =
                                if (mono)
                                    MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    )
                                else MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
    }
    if (picking) {
        val notes by
            produceState<List<NoteTitle>?>(null) {
                this.value =
                    try {
                        App.db.videos().recentNoteTitles()
                    } catch (e: android.database.SQLException) {
                        notice = "Couldn’t read notes."
                        emptyList()
                    }
            }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Recent notes") },
            text = {
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    val titles = notes
                    if (titles == null) item { CircularProgressIndicator() }
                    else if (titles.isEmpty())
                        item { DText("Your saved lesson notes will appear here.") }
                    else
                        items(titles, key = { it.id }) { row ->
                            TextButton(
                                onClick = {
                                    picking = false
                                    scope.launch {
                                        val note = App.db.videos().get(row.id)?.notes
                                        if (!note.isNullOrBlank() && value.isEmpty()) update(note)
                                    }
                                }
                            ) {
                                Text(row.title)
                            }
                        }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Close") } },
        )
    }
}
