package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import com.lockedin.morning.ui.theme.tone
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Genres
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.Lessons
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.Pic
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.Pill
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.SelectChip
import com.lockedin.morning.ui.theme.Thumb
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

@Composable
fun LearnScreen(pad: PaddingValues, onOpen: (String) -> Unit, onNote: () -> Unit, onPhoto: () -> Unit, onVideo: (String) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Path", "Queue", "Notes", "Genres", "Studio")
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            TabHeading("Learn", "Lessons, saved notes and creators") {
                HeaderButton(androidx.compose.material.icons.Icons.Rounded.Search, "Find anything") { onOpen("find") }
                HeaderButton(androidx.compose.material.icons.Icons.Rounded.Tune, "Lesson settings") { onOpen("settings/DAILY") }
            }
            Spacer(Modifier.height(12.dp))
            com.lockedin.morning.ui.theme.Tabs(tabs, tab) { tab = it }
        }
        val content = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = pad.calculateBottomPadding() + 24.dp)
        when (tab) {
            0 -> PathPane(content)
            1 -> UpNext(content, onOpen, onNote, onPhoto, onVideo)
            2 -> Library(content, onOpen, onNote, onPhoto, onVideo)
            3 -> GenresPane(content)
            else -> LazyColumn(contentPadding = content, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { ActionsLink(onOpen) }
                item { StudioLink(onOpen) }
                item { DLink("Studio videos", "Watch 500 silent walkthroughs or make a playlist") { onOpen("studio-videos") } }
                item { DLink("Offline video lessons", "Explore illustrated lessons and quizzes") { onOpen("explainers") } }
                item { OfflineMix() }
                item { DLink("Explore activities", "Study, play and discover new tools") { onOpen("discover/home") } }
            }
        }
    }
}

@Composable
private fun UpNext(content: PaddingValues, onOpen: (String) -> Unit, onNote: () -> Unit, onPhoto: () -> Unit, onVideo: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val queue by remember { App.db.videos().queue() }.collectAsState(emptyList())
    val saved = savedLessons()
    var showAll by rememberSaveable { mutableStateOf(false) }
    var link by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<com.lockedin.morning.learn.YouTube.Candidate>?>(null) }
    val isLink = link.contains("youtu", ignoreCase = true) || link.startsWith("http")
    fun go() {
        if (link.isBlank() || busy) return
        if (isLink && !link.contains("youtu", ignoreCase = true)) {
            com.lockedin.morning.learn.Notes.shared.value = com.lockedin.morning.learn.Notes.Draft("", link.trim(), "Your notes")
            link = ""; onNote()
            return
        }
        busy = true
        scope.launch {
            if (isLink) {
                val n = Lessons.enqueue(link)
                if (n > 0) link = ""
                toast(ctx, if (n > 0) "Added $n to your queue" else "No new YouTube video in that link")
            } else {
                val s = App.settings
                results = try {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.lockedin.morning.learn.YouTube.searchTopic(link.trim(), 120, maxOf(s.maxMinutes, 20) * 60).take(15)
                    }
                } catch (_: Exception) { emptyList() }
            }
            busy = false
        }
    }
    LazyColumn(contentPadding = content, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (saved.isNotEmpty()) {
            item {
                SectionTitle("Continue watching",
                    action = if (saved.size < 2) null else if (showAll) "Show less" else "All ${saved.size}") { showAll = !showAll }
            }
            items(if (showAll) saved else saved.take(1), key = { "saved:${it.video.id}" }) { ContinueLesson(it) }
        }
        // Anchor by position so asynchronously loaded unfinished lessons appear at the top.
        item { OfflineMix() }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Text("Add a video", style = MaterialTheme.typography.titleMedium)
                Text("Search a topic, paste a YouTube link, or share a video to Locked In from the YouTube app. Queued videos come before your genres.",
                    style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search a topic or paste a link") }, singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { go() }, onDone = { go() }))
                Spacer(Modifier.height(10.dp))
                BigButton(when { busy -> if (isLink) "Adding…" else "Searching…"; isLink || link.isBlank() -> "Add to queue"; else -> "Search" },
                    enabled = link.isNotBlank() && !busy, height = 50.dp) { go() }
            }
        }
        item { Sources(onOpen, onNote, onPhoto) }
        results?.let { list ->
            item { SectionTitle(if (list.size == 1) "1 video found" else "${list.size} videos found", action = "Close") { results = null } }
            if (list.isEmpty()) item { Text("No videos found. Try other words.", color = extra.muted) }
            items(list, key = { "r" + it.id }) { c ->
                val queued = queue.any { it.id == c.id }
                val unfinished = saved.any { it.video.id == c.id }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(extra.card).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Thumb(c.id, Modifier.width(112.dp), corner = 12.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(c.channel + if (c.lengthSec > 0) ", " + Time.clock(c.lengthSec) else "", style = MaterialTheme.typography.bodySmall,
                            color = extra.muted, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Pill(if (queued) "Added" else if (unfinished) "Started" else "+ Add", filled = !queued && !unfinished, modifier = Modifier.clip(RoundedCornerShape(50)).clickable(enabled = !queued && !unfinished) {
                        scope.launch { Lessons.enqueueFound(c) }
                    })
                }
            }
        }
        if (queue.isEmpty()) item {
            Text("No queued videos. Your next automatic pick comes from your genres.", style = MaterialTheme.typography.bodyMedium, color = extra.muted,
                modifier = Modifier.padding(vertical = 12.dp))
        } else item { SectionTitle(if (queue.size == 1) "1 video in your queue" else "${queue.size} videos in your queue") }
        if (queue.isNotEmpty()) item {
            val known = queue.filter { it.durationSec > 0 }
            val duration = Time.clock(known.sumOf { it.durationSec })
            DText(when {
                known.isEmpty() -> "Tap a video to watch it now or change the order."
                known.size == queue.size -> "$duration of video · Tap to play or reorder"
                else -> "$duration plus ${queue.size - known.size} with unknown length"
            })
        }
        items(queue, key = { it.id }) { v ->
            val rank = if (v.id == queue.first().id) "Up next" else "Queued"
            VideoRow(v, sub = if (v.channel.isBlank()) rank else "$rank · ${v.channel}") { onVideo(v.id) }
        }
    }
}

/** Lessons that are not on YouTube: the drawn ones of the app, and the ones that you make from text or from photos of a book. */
@Composable
private fun Sources(onOpen: (String) -> Unit, onNote: () -> Unit, onPhoto: () -> Unit) = Group {
    LineRow(Icons.Rounded.Animation, "Explainer videos", "Short drawn lessons in science, maths and geography. They need no internet.", onClick = { onOpen("explainers") }, end = { More() })
    GroupLine()
    LineRow(Icons.Rounded.Description, "Make a lesson from your notes", "Text, a web page or a PDF becomes a quiz and flashcards.", onClick = onNote, end = { More() })
    GroupLine()
    LineRow(Icons.Rounded.PhotoCamera, "Make cards from a book page", "Photograph a page, and your phone reads it.", onClick = onPhoto, end = { More() })
}

/** Your notes library: every finished lesson, searchable, with export to Markdown and Anki. */
@Composable
private fun Library(content: PaddingValues, onOpen: (String) -> Unit, onNote: () -> Unit, onPhoto: () -> Unit, onVideo: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val done by remember { App.db.videos().done() }.collectAsState(emptyList())
    var q by rememberSaveable { mutableStateOf("") }
    fun say(s: String) = toast(ctx, s, true)
    val md = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) scope.launch {
            try { say("Saved ${kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.lockedin.morning.core.Export.markdown(ctx, uri) }} lessons") }
            catch (e: Exception) { say("Couldn't save: ${e.message}") }
        }
    }
    val anki = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            try { say("Saved ${kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.lockedin.morning.core.Export.anki(ctx, uri) }} cards. In Anki: File → Import.") }
            catch (e: Exception) { say("Couldn't save: ${e.message}") }
        }
    }
    val words = q.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val shown = if (words.isEmpty()) done else done.filter { v ->
        val hay = "${v.title} ${v.channel} ${v.summary} ${v.takeaways} ${v.notes}".lowercase()
        words.all { it in hay }
    }
    LazyColumn(contentPadding = content, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Sources(onOpen, onNote, onPhoto) }
        if (done.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No notes yet", style = MaterialTheme.typography.titleLarge)
                Text("Finished lessons land here with notes and flashcards.", style = MaterialTheme.typography.bodyMedium, color = extra.muted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        } else {
            item {
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("Search your notes") },
                    leadingIcon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Search, null) })
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.lockedin.morning.ui.theme.GhostButton("Export notes", Modifier.weight(1f)) { md.launch("LockedIn-notes-${Time.today()}.md") }
                    com.lockedin.morning.ui.theme.GhostButton("Cards for Anki", Modifier.weight(1f)) { anki.launch("LockedIn-cards-${Time.today()}.txt") }
                }
            }
            item { SectionTitle(if (words.isEmpty()) if (done.size == 1) "1 lesson or note" else "${done.size} lessons and notes" else "${shown.size} of ${done.size} match") }
        }
        items(shown, key = { it.id }) { v ->
            val score = if (v.quizTotal > 0) "${v.quizScore}/${v.quizTotal} right" else "no quiz"
            val snippet = v.summary.ifBlank { v.takeaways.lineSequence().firstOrNull { it.isNotBlank() } ?: "" }.ifBlank { if (com.lockedin.morning.learn.Recall.isStudy(v.id)) v.notes else "" }.trim()
            VideoRow(v, sub = if (snippet.isNotEmpty()) snippet else "${v.channel}, $score, ${Time.dayOf(v.completedAt)}") { onVideo(v.id) }
        }
    }
}

@Composable
fun VideoRow(v: Video, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(extra.card).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(v.id, Modifier.width(128.dp), corner = 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(v.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(sub, style = MaterialTheme.typography.bodySmall, color = extra.muted, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (v.durationSec > 0) Text(Time.clock(v.durationSec), style = MaterialTheme.typography.labelSmall, color = extra.muted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenresPane(content: PaddingValues) {
    val s = App.settings
    val selected = watch { s.genres }
    val rules = watch { com.lockedin.morning.learn.ChannelRules.current() }
    val channels = watch { Genres.channelNames() }
    var custom by rememberSaveable { mutableStateOf(s.customChannels) }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<List<String>?>(null) }
    val search = query.trim()
    val matches = Genres.all().filter { g ->
        g.name.contains(search, true) || g.about.contains(search, true) ||
            g.channels.any { it.name.contains(search, true) }
    }.sortedByDescending { it.id in selected }
    val changed = rules.preferred + rules.muted
    editing?.let { ChannelEditor("Your channels", it) { editing = null } }
    LazyColumn(contentPadding = content, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            AppCard(Modifier.fillMaxWidth()) {
                LessonLengths()
                Text(if (channels.isEmpty()) "Choose a genre or add a channel below for automatic picks."
                    else "${selected.size} genres · ${channels.size} active channels", color = extra.muted)
                if (changed.isNotEmpty()) TextButton(onClick = { editing = changed.sorted() }) {
                    Text("${rules.preferred.size} preferred · ${rules.muted.size} muted")
                }
            }
        }
        item {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Find a genre or channel") }, shape = RoundedCornerShape(14.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = if (query.isBlank()) null else { { TextButton(onClick = { query = "" }) { Text("Clear") } } })
        }
        if (matches.isEmpty()) item { DText("No matching genres. You can add your own channel below.") }
        items(matches, key = { it.id }) { g ->
            GenreItem(g, g.id in selected, rules) {
                s.genres = if (g.id in selected) selected - g.id else selected + g.id
                s.sp.edit().putLong("poolAt", 0L).apply()
            }
        }
        item {
            SectionTitle("Your own YouTubers")
            AppCard(Modifier.fillMaxWidth()) {
                Text("Channel names, separated by commas. Added on top of your genres.", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(custom, { custom = it }, Modifier.fillMaxWidth(), placeholder = { Text("Alex Hormozi, Veritasium") },
                    shape = RoundedCornerShape(14.dp))
                if (custom != s.customChannels) TextButton(onClick = {
                    s.customChannels = custom
                    s.sp.edit().putLong("poolAt", 0L).apply()
                }) { Text("Save") }
                else if (custom.isNotBlank()) TextButton(onClick = { editing = Genres.customChannels() }) { Text("Manage channels") }
            }
        }
        item { Box(Modifier.height(8.dp)) }
    }
}

@Composable
fun ScoreLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = tone.Mint)
    }
}

// ---------------------------------------------------------------------- learning path

/** Choose a learning path, or follow your current one on a map of units. */
@Composable
private fun PathPane(content: PaddingValues) {
    val ctx = LocalContext.current
    val path = watch { com.lockedin.morning.learn.Paths.current() }
    val unit = watch { App.settings.pathUnit }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var jumpTo by remember { mutableStateOf<Int?>(null) }
    if (path == null || choosing) {
        PathPicker(content, hasPath = path != null) { choosing = false }
        return
    }
    val done = unit >= path.units.size
    LazyColumn(contentPadding = content, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(path.title, style = MaterialTheme.typography.headlineMedium)
            Text(if (done) "You finished all ${path.units.size} units. Choose a new path to continue." else "Unit ${unit + 1} of ${path.units.size}: ${path.units[unit].title}", color = extra.muted, modifier = Modifier.padding(top = 2.dp, bottom = 14.dp))
            if (!done) BigButton("Learn this unit now") { com.lockedin.morning.guard.Guard.startLesson(ctx, locking = false) }
            Row {
                TextButton(onClick = { choosing = true }) { Text("Change path") }
                TextButton(onClick = { com.lockedin.morning.learn.Paths.stop() }) { Text("Stop path", color = tone.Rose) }
            }
        }
        item { UnitMap(path.units.map { it.title }, unit) { jumpTo = it } }
    }
    jumpTo?.let { i ->
        com.lockedin.morning.ui.theme.AlertDialog(
            onDismissRequest = { jumpTo = null },
            title = { Text("Go to unit ${i + 1}?") },
            text = { Text("\"${path.units[i].title}\" becomes your next lesson.") },
            confirmButton = { TextButton(onClick = { com.lockedin.morning.learn.Paths.goTo(i); jumpTo = null }) { Text("Go") } },
            dismissButton = { TextButton(onClick = { jumpTo = null }) { Text("Cancel") } },
        )
    }
}

/** The units as stops on a winding way. Tap one to jump to it. */
@Composable
private fun UnitMap(titles: List<String>, current: Int, onPick: (Int) -> Unit) {
    val xs = titles.indices.map { kotlin.math.sin(it * 1.05 + 0.5).toFloat() }
    val step = 104.dp; val swing = 92.dp
    Box(Modifier.fillMaxWidth().height(step * titles.size)) {
        Trail(xs, current, step, swing, Modifier.fillMaxSize())
        titles.forEachIndexed { i, t ->
            val now = i == current
            val size = if (now) 68.dp else 48.dp
            val on = if (i <= current) MaterialTheme.colorScheme.primary else extra.cardHigh
            val ink = if (i <= current) MaterialTheme.colorScheme.onPrimary else extra.muted
            Row(Modifier.fillMaxWidth().height(step).offset(y = step * i), verticalAlignment = Alignment.CenterVertically) {
                val right = xs[i] < 0
                val name: @Composable (Modifier) -> Unit = { m ->
                    Text(t, style = if (now) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall, color = if (i > current) extra.muted else MaterialTheme.colorScheme.onBackground,
                        textAlign = if (right) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End, maxLines = 3, modifier = m.padding(horizontal = 12.dp))
                }
                val dot: @Composable () -> Unit = {
                    Box(Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape).background(on).clickable(onClickLabel = "Go to unit ${i + 1}, $t") { onPick(i) }, contentAlignment = Alignment.Center) {
                        when {
                            i < current -> Icon(Icons.Rounded.Check, null, tint = ink)
                            now -> Icon(Icons.Rounded.PlayArrow, null, Modifier.size(34.dp), tint = ink)
                            else -> Text("${i + 1}", style = MaterialTheme.typography.titleMedium, color = ink)
                        }
                    }
                }
                // The stop has its centre on the way: half the page, plus the swing.
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val x = maxWidth / 2 + swing * xs[i]
                    if (right) Row(Modifier.padding(start = x - size / 2), verticalAlignment = Alignment.CenterVertically) { dot(); name(Modifier.weight(1f)) }
                    else Row(Modifier.width(x + size / 2), verticalAlignment = Alignment.CenterVertically) { name(Modifier.weight(1f)); dot() }
                }
            }
        }
    }
}

@Composable
private fun PathPicker(content: PaddingValues, hasPath: Boolean, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val hasAi = remember { com.lockedin.morning.learn.Ai.configured() }
    LazyColumn(contentPadding = content, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Pick a learning path", style = MaterialTheme.typography.titleLarge)
            Text("Your daily lessons follow the path in order, one unit a day. You can stop or change it at any time.",
                style = MaterialTheme.typography.bodySmall, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
            if (hasPath) TextButton(onClick = onDone) { Text("Keep my current path") }
        }
        item {
            val saved = remember { com.lockedin.morning.learn.Paths.library() }
            if (saved.isNotEmpty()) {
                SectionTitle("Your saved paths")
                Group {
                    saved.forEachIndexed { i, (p, u) ->
                        if (i > 0) GroupLine()
                        LineRow(null, p.title, if (u >= p.units.size) "Finished" else "Continue at unit ${u + 1} of ${p.units.size}", onClick = { com.lockedin.morning.learn.Paths.resume(p.id); onDone() }, lead = { Pic(p.emoji) }, end = { More() })
                    }
                }
            } else if (!com.lockedin.morning.core.Pro.active) {
                ProHint("Pro saves every path you start, with your place in each one.")
            }
        }
        item {
            Group {
                com.lockedin.morning.learn.Paths.BUILT_IN.forEachIndexed { i, p ->
                    if (i > 0) GroupLine()
                    LineRow(null, p.title, "${p.about} ${p.units.size} units.", onClick = { com.lockedin.morning.learn.Paths.choose(p); onDone() }, lead = { Pic(p.emoji) }, end = { More() })
                }
            }
        }
        item {
            SectionTitle("Make your own")
            AppCard(Modifier.fillMaxWidth()) {
                Text("Any topic: Spanish, chess, photography, Roman history…", style = MaterialTheme.typography.bodySmall, color = extra.muted)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(topic, { topic = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("What do you want to learn?") })
                Spacer(Modifier.height(10.dp))
                BigButton(if (busy) "Writing your path…" else "Create with AI", enabled = hasAi && topic.isNotBlank() && !busy, height = 50.dp) {
                    busy = true; error = null
                    scope.launch {
                        try {
                            val p = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.lockedin.morning.learn.Paths.generate(topic.trim()) }
                            com.lockedin.morning.learn.Paths.choose(p); onDone()
                        } catch (e: Exception) { error = e.message ?: "Something went wrong" }
                        busy = false
                    }
                }
                if (!hasAi) Text("Needs a free AI key (Settings → Daily lesson), Pro, or a phone with its own AI.", style = MaterialTheme.typography.bodySmall,
                    color = extra.muted, modifier = Modifier.padding(top = 8.dp))
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = tone.Rose, modifier = Modifier.padding(top = 8.dp)) }
            }
        }
    }
}
