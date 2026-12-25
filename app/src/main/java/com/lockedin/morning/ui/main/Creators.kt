package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.App
import com.lockedin.morning.core.Http
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.data.Genres
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.CreatorFeed.Source
import com.lockedin.morning.learn.CreatorFeed.Upload
import com.lockedin.morning.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun Creators() {
    val p = Workflows.local
    val day = Time.todayDate()
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val library = App.db.videos()
    val queued by remember { library.queue() }.collectAsState(emptyList())
    val done by remember { library.done() }.collectAsState(emptyList())
    var revision by remember { mutableIntStateOf(0) }
    val sources =
        remember(revision) {
            p.all
                .filterKeys { it.startsWith("creatorUC") }
                .values
                .mapNotNull { CreatorFeed.decode(it.toString()) }
                .sortedBy { it.name }
        }
    var page by rememberSaveable { mutableStateOf("Following") }
    var selected by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<Source?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun save(s: Source) {
        p.edit().putString("creator" + s.id, CreatorFeed.encode(s)).apply()
        revision++
    }
    fun refresh(ids: List<String>, looking: Boolean = false) {
        if (busy || ids.isEmpty()) return
        if (looking) preview = null
        busy = true
        scope.launch {
            try {
                var failures = 0
                for ((i, id) in ids.distinct().withIndex()) {
                    message = "Checking ${i+1} of ${ids.size}…"
                    val old = sources.find { it.id == id }
                    val result =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    require(CreatorFeed.identifier(id) == id)
                                    val xml =
                                        Http.get(
                                            "https://www.youtube.com/feeds/videos.xml?channel_id=$id",
                                            timeoutSec = 12,
                                        )
                                    CreatorFeed.update(id, xml, day, old)
                                }
                                .getOrNull()
                        }
                    if (result == null) {
                        failures++
                        if (old != null) save(old.copy(fails = old.fails + 1))
                    } else if (looking && old == null) preview = result
                    else {
                        save(result)
                        if (looking) {
                            selected = id
                            page = "Following"
                        }
                    }
                }
                message =
                    if (failures == 0)
                        if (looking && preview == null) "Already followed · refreshed"
                        else "Up to date"
                    else
                        "$failures feeds unavailable or missing usable metadata. Last good copies kept."
            } finally {
                busy = false
            }
        }
    }
    @Composable
    fun entry(s: Source, u: Upload) {
        val exists = queued.any { it.id == u.id } || done.any { it.id == u.id }
        AppCard {
            Text(u.title)
            DText("${s.name} · ${u.day}")
            if (exists) DText("Already in your library")
            else
                TextButton(
                    onClick = {
                        scope.launch {
                            val result =
                                library.insertIgnore(
                                    Video(
                                        u.id,
                                        u.title,
                                        s.name,
                                        genre = s.category,
                                        status = VideoStatus.QUEUED,
                                    )
                                )
                            toast(
                                ctx,
                                if (result < 0) "Already saved" else "Added to the lesson queue",
                            )
                        }
                    }
                ) {
                    Text("Add to lesson queue")
                }
        }
    }
    Choices(listOf("Following", "Discover", "Week", "Notices", "Connections"), page) {
        page = it
        message = ""
    }
    if (message.isNotEmpty()) DText(message)
    when (page) {
        "Discover" -> {
            DText(
                "Check recent titles before following. These picks are separate from automatic lessons. Only items you add go into the queue."
            )
            var query by rememberSaveable { mutableStateOf("") }
            DField("Channel name, UC identifier or /channel/ link", query, 250) {
                query = it
                preview = null
            }
            val id = CreatorFeed.identifier(query)
            if (id != null)
                TextButton(enabled = !busy, onClick = { refresh(listOf(id), true) }) {
                    Text("Preview this channel")
                }
            else if (query.isNotBlank())
                Genres.all()
                    .flatMap { it.channels }
                    .filter {
                        it.name.contains(query, true) && CreatorFeed.identifier(it.id) != null
                    }
                    .distinctBy { it.id }
                    .take(6)
                    .forEach { c ->
                        TextButton(enabled = !busy, onClick = { refresh(listOf(c.id), true) }) {
                            Text(c.name)
                        }
                    }
            preview?.let { s ->
                Text(s.name, style = MaterialTheme.typography.titleLarge)
                DText(s.recent.take(5).joinToString("\n") { it.title })
                var series by remember(s.id) { mutableStateOf("") }
                var category by remember(s.id) { mutableStateOf("") }
                var trial by remember(s.id) { mutableStateOf(false) }
                var old by remember(s.id) { mutableStateOf(false) }
                DField("Only titles containing · optional", series, 80) { series = it }
                DField("Subject", category, 45) { category = it }
                SelectChip("Include earlier uploads", old) { old = !old }
                SelectChip("Review this follow in one month", trial) { trial = !trial }
                BigButton("Follow", enabled = !busy && sources.none { it.id == s.id }) {
                    save(
                        s.copy(
                            series = series.trim(),
                            older = old,
                            category = category.trim(),
                            trial = if (trial) day.plusMonths(1) else null,
                        )
                    )
                    selected = s.id
                    page = "Following"
                    preview = null
                }
            }
        }
        "Week" -> {
            val goals = field("feedGoals", "Unfinished goals · leave blank for all titles")
            DText(
                "The last seven days of refreshed feeds. Matching uses words in titles. A queue entry needs internet and is checked for playback when opened."
            )
            val all = remember(sources, goals, day) { CreatorFeed.digest(sources, goals, day) }
            if (all.isEmpty()) DText("No matches yet. Refresh in Following or broaden your goals.")
            var amount by rememberSaveable { mutableIntStateOf(12) }
            all.take(amount).forEach { (s, u) -> entry(s, u) }
            if (all.size > amount) TextButton(onClick = { amount += 12 }) { Text("Show more") }
        }
        "Notices" -> {
            DText(
                "Announcements, syllabus updates and possible corrections from upload titles. Confirm details with the creator."
            )
            val items =
                sources
                    .flatMap { s -> s.recent.filter { it.notice }.map { s to it } }
                    .sortedByDescending { it.second.day }
            if (items.isEmpty()) DText("No matching announcements")
            items.forEach { (s, u) -> DText("${u.day} · ${s.name}\n${u.title}") }
        }
        "Connections" -> {
            val guest = field("guestCreator", "Guest educator’s name")
            if (guest.isNotBlank())
                sources.forEach { s ->
                    s.recent
                        .filter { !it.notice && it.title.contains(guest, true) }
                        .forEach { entry(s, it) }
                }
            DText("Creators connected by recurring title words")
            remember(sources) { CreatorFeed.related(sources) }
                .take(25)
                .forEach { (a, b, terms) ->
                    DLink("${a.name} ↔ ${b.name}", terms.joinToString()) {
                        selected = b.id
                        page = "Following"
                    }
                }
        }
        else -> {
            if (sources.isEmpty())
                DLink("Find a creator", "Preview recent uploads by name or channel ID") {
                    page = "Discover"
                }
            else {
                val eligible = sources.filterNot { it.held || it.due(day) }
                val failed = eligible.filter { it.fails > 0 }
                TextButton(
                    enabled = !busy && eligible.isNotEmpty(),
                    onClick = { refresh(eligible.map { it.id }) },
                ) {
                    Text("Refresh active feeds")
                }
                if (failed.isNotEmpty())
                    TextButton(enabled = !busy, onClick = { refresh(failed.map { it.id }) }) {
                        Text("Retry only failures · ${failed.size}")
                    }
                sources.forEach { s ->
                    DLink(
                        s.name,
                        buildList {
                                add("Updated ${s.last}")
                                if (s.due(day)) add("Trial ended · choose keep or remove")
                                else if (s.trial != null)
                                    add("Trial through ${s.trial.minusDays(1)}")
                                if (s.held) add("Held for review")
                                else if (s.fails > 0) add("Failed ${s.fails}/3")
                                if (s.drift()) add("Topics changed")
                                if (s.locked) add("Pinned edition")
                            }
                            .joinToString(" · "),
                    ) {
                        selected = s.id
                    }
                }
                val s = sources.find { it.id == selected } ?: return
                if (busy) return
                key(s.id) {
                    Text(s.name, style = MaterialTheme.typography.titleLarge)
                    DText(
                        "${s.id}\n${s.category} · ${s.series.ifEmpty{"All series"}}\nRecent topics · ${s.topics().joinToString()}"
                    )
                    if (s.drift()) {
                        DText(
                            "No current topic words match your original snapshot. Original · ${s.baseline.joinToString()}"
                        )
                        TextButton(onClick = { save(s.copy(baseline = s.topics())) }) {
                            Text("Accept these as the new topics")
                        }
                    }
                    if (s.trial != null)
                        TextButton(onClick = { save(s.copy(trial = null)) }) {
                            Text("Keep permanently")
                        }
                    TextButton(onClick = { refresh(listOf(s.id)) }) {
                        Text(if (s.held) "Test this held feed again" else "Check this feed")
                    }
                    if (s.edition.isEmpty())
                        TextButton(onClick = { save(s.copy(edition = s.recent)) }) {
                            Text("Save current episode order")
                        }
                    else {
                        DText(s.changes().joinToString("\n").ifBlank { "Episode order unchanged" })
                        SelectChip("Stay on saved edition", s.locked) {
                            save(s.copy(locked = !s.locked))
                        }
                        if (!s.locked)
                            TextButton(onClick = { save(s.copy(edition = s.recent)) }) {
                                Text("Adopt current edition")
                            }
                    }
                    SelectChip("Include older uploads", s.older) { save(s.copy(older = !s.older)) }
                    var remove by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = {
                            if (!remove) remove = true
                            else {
                                p.edit().remove("creator" + s.id).apply()
                                selected = ""
                                revision++
                            }
                        }
                    ) {
                        Text(if (remove) "Confirm unfollow · keep library" else "Unfollow")
                    }
                    val available = s.available(day)
                    if (available.isEmpty()) DText("No eligible lessons from this feed")
                    available.forEach { entry(s, it) }
                }
            }
        }
    }
}
