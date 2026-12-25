package com.lockedin.morning.ui.main

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Studio
import com.lockedin.morning.learn.Studio.Kind
import com.lockedin.morning.learn.Studio.Tool
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Text

private val store get() = App.ctx.getSharedPreferences("studio", 0)
private fun readSet(key: String) = store.getStringSet(key, emptySet()).orEmpty().toSet()
private fun change(key: String, id: String, add: Boolean) {
    val set = readSet(key)
    if ((id in set) == add) return
    store.edit().putStringSet(key, if (add) set + id else set - id).apply()
}

@Composable
private fun membership(key: String): Set<String> {
    var set by remember(key) { mutableStateOf(readSet(key)) }
    DisposableEffect(key) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, k ->
            if (k == key) set = readSet(key)
        }
        store.registerOnSharedPreferenceChangeListener(listener)
        onDispose { store.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return set
}

@Composable
internal fun StudioLink(open: (String) -> Unit) {
    val finished = membership("done").size
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
        .background(Brush.horizontalGradient(listOf(Color(0xFF172554), Color(0xFF363882))))
        .clickable { open("studio") }.padding(horizontal = 17.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Studio", color = Color.White, style = MaterialTheme.typography.titleLarge)
            Text(if (finished == 0) "500 activities with video guides" else "$finished of 500 completed",
                color = Color(0xFFCCDAFF), style = MaterialTheme.typography.bodySmall)
        }
        StudioMark(Modifier.size(64.dp))
    }
}

@Composable
internal fun StudioScreen(id: String?, back: () -> Unit, videos: Boolean = false, open: (String) -> Unit) {
    var watching by rememberSaveable { mutableStateOf(videos) }
    fun leave() { if (watching && !videos) watching = false else back() }
    androidx.activity.compose.BackHandler(enabled = watching) { leave() }
    val library by produceState<Studio.Catalog?>(null) { value = Studio.load() }
    val catalog = library
    val item = catalog?.byId?.get(id)
    val pins = membership("pins")
    val done = membership("done")
    GrowPage(if (watching) "Studio videos" else item?.kind?.title ?: "Studio", ::leave) { pad ->
        val body = Modifier.fillMaxSize().padding(pad).imePadding()
        when {
            catalog == null -> Box(body, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            id == null -> Browser(catalog, pins, done, body, open, watching) { watching = it }
            item == null -> Text("This activity isn’t available.", body.padding(20.dp))
            else -> key(item.id) { Workbench(item, pins, done, body, open, catalog) }
        }
    }
}

@Composable
private fun Browser(catalog: Studio.Catalog, pins: Set<String>, done: Set<String>, body: Modifier, open: (String) -> Unit, watching: Boolean, watch: (Boolean) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(-1) }
    var pinned by rememberSaveable { mutableStateOf(false) }
    var fresh by rememberSaveable { mutableStateOf(false) }
    val kind = Kind.entries.getOrNull(tab)
    val rows = remember(query, kind, pinned, fresh, pins, done) {
        catalog.filter(query, kind, if (pinned) pins else null, if (fresh) done else null)
    }
    val last = catalog.byId[store.getString("last", "")]
    val list = rememberLazyListState()
    fun filter(action: () -> Unit) {
        action()
        list.requestScrollToItem(0)
    }
    if (watching && rows.isNotEmpty()) {
        Playlist(rows, body, open) { watch(false) }
        return
    }
    Column(body) {
        OutlinedTextField(query, { filter { query = it } }, Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            singleLine = true, shape = RoundedCornerShape(18.dp), placeholder = { Text("Search 500 activities") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) }, trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { filter { query = "" } }) { Icon(Icons.Rounded.Close, "Clear search") }
            })
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip("All", tab == -1) { filter { tab = -1 } }
            Kind.entries.forEach { k -> SelectChip(k.title, k == kind) { filter { tab = k.ordinal } } }
        }
        LazyColumn(Modifier.weight(1f), state = list, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (query.isBlank() && !pinned && !fresh) item {
                val pool = if (kind == null) catalog.tools else catalog.groups.getValue(kind)
                val index = Math.floorMod(Time.todayDate().toEpochDay().toInt(), pool.size)
                val resume = last?.takeIf { it in pool && it.id !in done }
                val pick = resume ?: pool.indices.asSequence().map { pool[(index + it) % pool.size] }
                    .firstOrNull { it.id !in done } ?: pool[index]
                val progress = pool.count { it.id in done }
                AppCard(Modifier.fillMaxWidth(), color = Color(0xFF172554), onClick = { open("studio/${pick.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (resume == null) "TODAY’S PICK" else "CONTINUE", color = Brand.Mint, style = MaterialTheme.typography.labelMedium)
                            Text(pick.title, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                            Text("$progress / ${pool.size} complete", color = Color(0xFFDDE5FF), style = MaterialTheme.typography.bodySmall)
                        }
                        StudioMark(Modifier.size(76.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Bar(progress.toFloat() / pool.size, color = Brand.Mint)
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip("Saved", pinned) { filter { pinned = !pinned } }
                    SelectChip("Unfinished", fresh) { filter { fresh = !fresh } }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { watch(true) }, enabled = rows.isNotEmpty()) {
                        Icon(Icons.Rounded.PlayCircle, if (rows.size == 1) "Watch 1 guide" else "Watch ${rows.size} guides", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (rows.isNotEmpty()) item {
                Text("${rows.size} " + if (rows.size == 1) "result" else "results",
                    color = extra.muted, style = MaterialTheme.typography.bodySmall)
            }
            if (rows.isEmpty()) item {
                DLink("No matches", "Tap to clear all filters") { filter { tab = -1; query = ""; pinned = false; fresh = false } }
            }
            items(rows, key = { it.id }, contentType = { "tool" }) { t ->
                val saved = t.id in pins
                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(extra.card)
                    .clickable { open("studio/${t.id}") }.padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    val symbol = when (t.kind) {
                        Kind.SOLVE -> Icons.Rounded.Calculate
                        Kind.SPRINT -> Icons.Rounded.Timer
                        Kind.CHECK -> Icons.Rounded.Checklist
                        Kind.WRITE -> Icons.Rounded.Edit
                        Kind.QUIZ -> Icons.Rounded.Quiz
                    }
                    val color = when (t.kind) {
                        Kind.SOLVE -> tone.Sky
                        Kind.SPRINT -> tone.Flame
                        Kind.CHECK -> tone.Mint
                        Kind.WRITE -> tone.Iris
                        Kind.QUIZ -> tone.Rose
                    }
                    Icon(if (t.id in done) Icons.Rounded.CheckCircle else symbol,
                        if (t.id in done) "Completed" else t.kind.title,
                        Modifier.size(42.dp).background(color.copy(alpha = .12f), RoundedCornerShape(13.dp)).padding(9.dp), tint = color)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.titleMedium)
                        Text(t.topic, style = MaterialTheme.typography.bodySmall, color = extra.muted)
                    }
                    IconButton(onClick = { change("pins", t.id, !saved) }) {
                        Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            if (saved) "Unsave ${t.title}" else "Save ${t.title}", tint = if (saved) color else extra.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun Playlist(rows: List<Tool>, body: Modifier, open: (String) -> Unit, close: () -> Unit) {
    var current by rememberSaveable { mutableStateOf(rows.first().id) }
    var autoplay by rememberSaveable { mutableStateOf(false) }
    val index = rows.indexOfFirst { it.id == current }.coerceAtLeast(0)
    val t = rows[index]
    val list = rememberLazyListState()
    fun select(i: Int) {
        current = rows[i].id
        list.requestScrollToItem(0)
    }
    LazyColumn(body, state = list, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("${t.topic}   ·   ${index + 1} of ${rows.size}", color = extra.muted)
            Text(t.title, style = MaterialTheme.typography.headlineSmall)
        }
        item {
            key(t.id) {
                StudioFilm(t, onEnd = {
                    if (autoplay && index < rows.lastIndex) select(index + 1)
                }, close = close)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(enabled = index > 0, onClick = { select(index - 1) }) { Text("Previous") }
                SelectChip("Autoplay", autoplay) { autoplay = !autoplay }
                TextButton(enabled = index < rows.lastIndex, onClick = { select(index + 1) }) { Text("Next") }
            }
            BigButton(t.kind.verb) { open("studio/${t.id}") }
        }
        item { Text("In this playlist", style = MaterialTheme.typography.titleMedium) }
        items(rows, key = { it.id }) { entry ->
            Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(extra.card)
                .clickable { select(rows.indexOf(entry)) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (entry == t) Icons.Rounded.PlayCircle else Icons.Rounded.PlayArrow, if (entry == t) "Current" else null,
                    tint = MaterialTheme.colorScheme.primary)
                Text(entry.title, Modifier.padding(start = 10.dp).weight(1f))
            }
        }
    }
}

@Composable
private fun Workbench(t: Tool, pins: Set<String>, done: Set<String>, body: Modifier, open: (String) -> Unit, catalog: Studio.Catalog) {
    val finished = t.id in done
    val saved = t.id in pins
    var film by rememberSaveable { mutableStateOf(false) }
    // Share calculator inputs with its film. Draft text stays exclusively in the editor.
    var numbers by rememberSaveable { mutableStateOf(ArrayList(t.example)) }
    androidx.activity.compose.BackHandler(enabled = film) { film = false }
    LaunchedEffect(t.id) { store.edit().putString("last", t.id).apply() }
    val same = catalog.groups.getValue(t.kind)
    val idx = same.indexOf(t)
    val next = same.indices.asSequence().map { same[(idx + it + 1) % same.size] }.firstOrNull { it.id !in done && it != t }
    val list = rememberLazyListState()
    LazyColumn(body, state = list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 44.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t.topic.uppercase(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    Text(t.title, style = MaterialTheme.typography.headlineMedium)
                }
                IconButton(onClick = { change("pins", t.id, !saved) }) {
                    Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (saved) "Unsave" else "Save")
                }
            }
        }
        item {
            if (film) StudioFilm(t, inputs = numbers) { film = false }
            else {
                val invalid = t.kind == Kind.SOLVE && t.calculate(numbers) == null
                GhostButton(if (invalid) "Watch example" else "Watch walkthrough") { film = true }
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                val mark: (Boolean) -> Unit = { change("done", t.id, it) }
                when (t.kind) {
                    Kind.SOLVE -> Calculator(t, numbers, finished, mark) {
                        if(t.id!="solve-running-pace") film = false
                        numbers = it
                    }
                    Kind.SPRINT -> Sprint(t, mark)
                    Kind.CHECK -> Checklist(t, mark)
                    Kind.WRITE -> Draft(t, mark)
                    Kind.QUIZ -> Quiz(t, mark)
                }
            }
        }
        if (finished) item {
            Text("✓  Completed", color = tone.Mint, style = MaterialTheme.typography.titleMedium)
            if (next != null) DLink("Up next", next.title) { open("studio/${next.id}") }
        }
    }
}


@Composable
private fun Calculator(t: Tool, values: List<String>, finished: Boolean, mark: (Boolean) -> Unit, update: (ArrayList<String>) -> Unit) {
    var recorded by rememberSaveable { mutableStateOf(false) }
    val result = remember(values) { t.calculate(values) }
    Text("Enter your values", style = MaterialTheme.typography.titleMedium)
    t.labels.forEachIndexed { i, label ->
        OutlinedTextField(values[i], { text ->
            update(ArrayList(values).apply { set(i, text.take(15)) })
            recorded = false
        }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text(label) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
    }
    Text(result ?: "Check the numbers and any zero divisors.", Modifier.padding(vertical = 14.dp),
        style = if (result == null) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.headlineSmall,
        color = if (result == null) tone.Rose else MaterialTheme.colorScheme.primary)
    if (result != null) Text(remember(values) { t.working(values) }, Modifier.padding(bottom = 14.dp),
        color = extra.muted, style = MaterialTheme.typography.bodyMedium)
    BigButton(if (recorded) "Result copied" else "Copy result", enabled = result != null,
        onClick = copyAction("${t.title}\n" + t.labels.zip(values).joinToString("\n") { "${it.first}  ${it.second}" } + "\n$result") {
            recorded = true
            mark(true)
        })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { update(ArrayList(t.example)); recorded = false }) { Text("Restore example") }
        if (!finished) TextButton(enabled = result != null, onClick = { mark(true) }) { Text("Done") }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun copyAction(text: String, after: () -> Unit): () -> Unit {
    val clipboard = LocalClipboardManager.current
    return { clipboard.setText(AnnotatedString(text)); after() }
}

@Composable
private fun Checklist(t: Tool, mark: (Boolean) -> Unit) {
    var mask by remember { mutableIntStateOf(store.getInt(t.id, 0)) }
    fun set(value: Int) {
        mask = value
        store.edit().putInt(t.id, value).apply()
        mark(value.countOneBits() == t.fields.size)
    }
    Text("${mask.countOneBits()} of ${t.fields.size} checked", style = MaterialTheme.typography.titleMedium)
    Bar(mask.countOneBits().toFloat() / t.fields.size, Modifier.padding(vertical = 12.dp), color = tone.Mint)
    t.fields.forEachIndexed { i, line ->
        val bit = 1 shl i
        val on = mask and bit != 0
        Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { set(mask xor bit) }.heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Tick(on, line)
            Text(line, Modifier.padding(start = 12.dp), color = if (on) tone.Mint else MaterialTheme.colorScheme.onSurface)
        }
    }
    TextButton(onClick = { set(0) }, enabled = mask != 0) { Text("Reset checklist") }
}

@Composable
private fun Draft(t: Tool, mark: (Boolean) -> Unit) {
    var values by rememberSaveable { mutableStateOf(ArrayList(t.fields.indices.map { store.getString("${t.id}.$it", "").orEmpty() })) }
    var status by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    DText("Save a private draft on this device or copy it to another app.")
    t.fields.forEachIndexed { i, prompt ->
        OutlinedTextField(values[i], { text ->
            values = ArrayList(values).apply { set(i, text.take(1200)) }
            confirm = false
            status = ""
        }, Modifier.fillMaxWidth().padding(top = 10.dp), label = { Text(prompt) }, minLines = 2, maxLines = 8)
    }
    val content = values.any { it.isNotBlank() }
    Spacer(Modifier.height(12.dp))
    BigButton("Save draft", enabled = content) {
        store.edit().apply { values.forEachIndexed { i, value -> putString("${t.id}.$i", value) } }.apply()
        mark(values.all { it.isNotBlank() })
        confirm = false
        status = "Saved on this device"
    }
    Row {
        TextButton(enabled = content, onClick = copyAction(t.document(values)) { status = "Copied" }) { Text("Copy") }
        TextButton(onClick = {
            if (!confirm) confirm = true else {
                store.edit().apply { values.indices.forEach { remove("${t.id}.$it") } }.apply()
                values = ArrayList(t.fields.map { "" })
                confirm = false
                status = "Draft cleared"
                mark(false)
            }
        }) { Text(if (confirm) "Confirm delete" else "Delete draft") }
    }
    if (status.isNotBlank()) DText(status)
}

@Composable
private fun Quiz(t: Tool, mark: (Boolean) -> Unit) {
    val options = remember(t) { t.options }
    var choice by rememberSaveable { mutableIntStateOf(-1) }
    val correct = options.getOrNull(choice) == t.fields[1]
    Text(t.fields.first(), style = MaterialTheme.typography.titleLarge)
    options.forEachIndexed { i, answer ->
        val selected = i == choice
        val color = if (!selected) extra.cardHigh else if (correct) tone.Mint else tone.Rose
        Text((if (!selected) "" else if (correct) "✓  " else "×  ") + answer,
            Modifier.fillMaxWidth().padding(top = 12.dp).clip(MaterialTheme.shapes.medium)
                .background(color.copy(alpha = if (selected) .17f else 1f)).clickable(enabled = choice < 0) {
                    choice = i
                    if (answer == t.fields[1]) mark(true)
                }.padding(16.dp), style = MaterialTheme.typography.titleMedium)
    }
    if (choice >= 0) {
        Spacer(Modifier.height(14.dp))
        Text(if (correct) "Correct" else "Try again", color = if (correct) tone.Mint else tone.Rose)
        DText(t.fields.last())
        if (!correct) TextButton(onClick = { choice = -1 }) { Text("Retry") }
    }
}

@Composable
private fun Sprint(t: Tool, mark: (Boolean) -> Unit) {
    var minutes by remember { mutableIntStateOf(store.getInt("${t.id}.m", 5)) }
    var since by remember { mutableLongStateOf(store.getLong("${t.id}.s", 0L)) }
    var kept by remember { mutableLongStateOf(store.getLong("${t.id}.k", 0L)) }
    val length = minutes * 60_000L
    fun save() {
        store.edit().putInt("${t.id}.m", minutes).putLong("${t.id}.s", since).putLong("${t.id}.k", kept).apply()
    }
    val now = if (since > 0L) rememberNow(500) else 0L
    val elapsed = (kept + if (since > 0L) now - since else 0L).coerceIn(0L, length)
    val phase = Studio.phase(elapsed, length)
    LaunchedEffect(phase) {
        if (phase == 3) { kept = length; since = 0L; save(); mark(true) }
    }
    if (kept == 0L && since == 0L) IntSlider("Session", minutes, 1..60, format = { "$it min" }) { minutes = it; save() }
    val left = ((length - elapsed + 999) / 1000).toInt()
    Text(if (phase == 3) "Complete" else Time.clock(left), style = MaterialTheme.typography.displaySmall)
    Bar(elapsed.toFloat() / length, Modifier.padding(vertical = 12.dp), color = tone.Mint)
    t.fields.forEachIndexed { i, action ->
        val duration = minutes * if (i == 1) 36 else 12
        Text((if (phase > i) "✓  " else "") + Time.clock(duration) + "   " + action, Modifier.padding(vertical = 7.dp),
            style = MaterialTheme.typography.titleMedium, color = if (phase == i) MaterialTheme.colorScheme.primary else extra.muted)
    }
    Spacer(Modifier.height(12.dp))
    if (phase != 3) BigButton(if (since != 0L) "Pause" else if (kept > 0) "Resume" else "Start timer") {
        if (since > 0) { kept = (kept + Time.now() - since).coerceIn(0L, length); since = 0L } else since = Time.now()
        save()
    }
    if (kept > 0 || since > 0) TextButton(onClick = { kept = 0L; since = 0L; save() }) { Text("Reset timer") }
    DText("Silent timer. Come back here to see the remaining time.")
}

