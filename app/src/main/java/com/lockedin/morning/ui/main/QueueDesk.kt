package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.data.Genres
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun QueueDesk() {
    val p = Workflows.local
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val videos = App.db.videos()
    val queue by remember { videos.queue() }.collectAsState(emptyList())
    val done by remember { videos.done() }.collectAsState(emptyList())
    var view by rememberSaveable { mutableStateOf("Queue") }
    Choices(listOf("Queue", "Search", "Creators"), view) { view = it }
    if (view == "Search") {
        LocalSearch()
        return
    }
    if (view == "Creators") {
        CreatorsDesk()
        return
    }
    var version by remember { mutableIntStateOf(0) }
    var selected by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Everything") }
    val rules = remember(queue, done, version) { QueuePlan.rules(queue + done) }
    val projects = rules.values.map { it.project }.filter { it != "" }.distinct()
    var project by remember { mutableStateOf(p.getString("queue.active", "").orEmpty()) }
    val saved = p.getString("queue.snapshot", "").orEmpty()
    val finished = done.map { it.id }.toSet()
    val filled = done.mapNotNull { rules[it.id]?.let { r -> r.project to r.slot } }.toSet()
    val today = Time.todayDate()
    DText(
        "Automatic queue · " +
            project.ifBlank { "All projects" } +
            ". You can still open a video manually."
    )
    Choices(listOf("All projects") + projects, project.ifBlank { "All projects" }) {
        project = if (it == "All projects") "" else it
        p.edit().putString("queue.active", project).apply()
    }
    if (project.isNotEmpty()) {
        val target = field("criteria.$project", "Project completion criteria")
        val steps = PracticeDesk.items(target)
        val count = steps.count { checklist("project.$project.$it", it) }
        if (steps.isNotEmpty()) DText("$count of ${steps.size} outcomes met")
    }
    if (queue.isEmpty()) {
        DText(
            "Save videos from Learn or share a YouTube link to Locked In. Search works with built-in lessons too."
        )
        return
    }
    val ready = QueuePlan.eligible(queue, rules, finished, today, emptySet(), project)
    DText("${ready.size} eligible · " + (ready.firstOrNull()?.title ?: "No automatic queue pick"))
    Choices(
        listOf("Everything", "Incomplete details", "Reference", "Decision shelf", "Upcoming"),
        filter,
    ) {
        filter = it
    }
    val visible =
        queue.filter { v ->
            val r = rules.getValue(v.id)
            when (filter) {
                "Incomplete details" -> v.durationSec <= 0 || v.title.isBlank() || v.title == v.id
                "Reference" -> r.ref
                "Decision shelf" -> r.expire != null && r.expire >= today
                "Upcoming" -> r.date != null && r.date >= today
                else -> true
            }
        }
    fun reorder(ids: List<String>) {
        scope.launch {
            runCatching { QueuePlan.reorder(ids) }
                .onSuccess { toast(ctx, "Queue updated") }
                .onFailure { toast(ctx, "Could not update this queue") }
        }
    }
    TextButton(
        onClick = {
            p.edit().putString("queue.snapshot", queue.joinToString(",") { it.id }).apply()
            version++
            reorder(
                queue
                    .sortedBy { rules.getValue(it.id).materials.lowercase().ifBlank { "\uffff" } }
                    .map { it.id }
            )
        }
    ) {
        Text("Save order and group by equipment")
    }
    if (saved != "")
        TextButton(onClick = { reorder(saved.split(',')) }) { Text("Restore saved order") }
    visible.forEach { v ->
        key(v.id) {
            val r = rules.getValue(v.id)
            val k = "queue.${v.id}."
            val reasons = QueuePlan.reasons(r, today, finished, filled).toMutableList()
            if (project != "" && r.project != project) reasons.add("Different project")
            if (v.durationSec > 0 && v.durationSec !in Workflows.range().seconds)
                reasons.add(
                    "Outside preferred ${Workflows.range().label} · queue can override length"
                )
            if (!ChannelRules.current().allows(v.channel)) reasons.add("Muted for discovery")
            DLink(
                v.title.ifBlank { v.id },
                listOf(v.channel, r.project, r.materials, reasons.joinToString(" · "))
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
            ) {
                selected = if (selected == v.id) "" else v.id
                version++
            }
            if (selected == v.id) {
                field(k + "reason", "Why I saved it")
                field(k + "project", "Project name")
                field(k + "materials", "Equipment or materials")
                field(k + "slot", "Alternative group · one completion per group")
                checklist(k + "ref", "Keep out of automatic playback")
                val date = field(k + "date", "Only on · YYYY-MM-DD", 10)
                val expires = field(k + "expire", "Decision deadline · YYYY-MM-DD", 10)
                if (listOf(date, expires).any { it.isNotBlank() && Time.parse(it) == null })
                    DText("Use a valid date. Invalid dates are ignored.")
                DText(
                    "Wait for completion of · " +
                        (queue + done).find { it.id == r.after }?.title.orEmpty().ifBlank { "None" }
                )
                var find by remember { mutableStateOf("") }
                DField("Find prerequisite", find) { find = it }
                if (r.after.isNotBlank())
                    TextButton(
                        onClick = {
                            p.edit().remove(k + "after").apply()
                            version++
                        }
                    ) {
                        Text("Remove prerequisite")
                    }
                if (find.isNotBlank())
                    (queue + done)
                        .filter { it.id != v.id && it.title.contains(find, true) }
                        .take(6)
                        .forEach { prereq ->
                            TextButton(
                                onClick = {
                                    val seen = mutableSetOf(v.id)
                                    var node = prereq.id
                                    while (node != "" && seen.add(node)) node =
                                        rules[node]?.after.orEmpty()
                                    if (node != "")
                                        toast(ctx, "That would make a circular dependency")
                                    else {
                                        p.edit().putString(k + "after", prereq.id).apply()
                                        version++
                                        find = ""
                                    }
                                }
                            ) {
                                Text(prereq.title)
                            }
                        }
                TextButton(
                    onClick = {
                        version++
                        selected = ""
                    }
                ) {
                    Text("Refresh queue preview")
                }
                BigButton("Open without locking") {
                    Guard.startLesson(ctx, locking = false, requested = v.id)
                }
            }
        }
    }
}

@Composable
private fun LocalSearch() {
    val ctx = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var omit by rememberSaveable { mutableStateOf("") }
    val list by
        produceState(emptyList<Toon.Lesson>()) {
            value = withContext(Dispatchers.IO) { Toons.all() }
        }
    DField("Question, named object or textbook passage", query, 2000) { query = it }
    DField("Avoid this analogy or assignment phrase", omit) { omit = it }
    val seen = Toons.seen()
    val options =
        remember(list, query, omit) {
            list
                .mapNotNull { film ->
                    val text =
                        film.title +
                            " " +
                            film.about +
                            " " +
                            film.says.joinToString(" ") { it.text }
                    if (omit != "" && text.contains(omit, true)) null
                    else {
                        val score = QueuePlan.matches(query, text)
                        if (query.isNotBlank() && score == 0) null else film to score
                    }
                }
                .sortedByDescending { it.second }
                .map { it.first }
        }
    val picks = linkedMapOf<Toon.Lesson, String>()
    options.firstOrNull()?.let {
        picks[it] = if (query.isBlank()) "Start here" else "Closest wording"
    }
    options.filter { it !in picks }.minByOrNull { it.ms }?.let { picks[it] = "Shortest remaining" }
    options.firstOrNull { it !in picks && it.id !in seen }?.let { picks[it] = "Unseen lesson" }
    val extra = options.filter { it !in picks }
    if (picks.isEmpty()) DText("No local match. Try fewer words.")
    var id by remember { mutableStateOf("") }
    (picks.keys + extra).forEach { f ->
        val video = Toons.PREFIX + f.id
        DLink(f.title, "${picks[f]?:f.group} · ${Time.clock((f.ms/1000L).toInt())}") {
            id = if (id == video) "" else video
        }
        if (id == video) {
            DText(f.says.firstOrNull()?.text ?: f.about)
            BigButton("Watch local lesson") {
                Guard.startLesson(ctx, locking = false, requested = video)
            }
        }
    }
}

@Composable
private fun CreatorsDesk() {
    val p = Workflows.local
    val ctx = LocalContext.current
    val names = remember { Genres.channelNames().distinct().sorted() }
    val saved by
        produceState(emptyList<com.lockedin.morning.data.Video>()) {
            value = withContext(Dispatchers.IO) { App.db.videos().readiness() }
        }
    val selected = remember { mutableStateListOf<String>() }
    var query by rememberSaveable { mutableStateOf("") }
    DField("Find followed channels", query) { query = it }
    DText(
        "Select creators to copy only their channel names. Recent topics come from your own library."
    )
    TextButton(
        enabled = selected.isNotEmpty(),
        onClick = {
            ctx.getSystemService(android.content.ClipboardManager::class.java)
                ?.setPrimaryClip(
                    android.content.ClipData.newPlainText(
                        "Subscriptions",
                        selected.joinToString("\n"),
                    )
                )
            toast(ctx, "Copied ${selected.size} creator names")
        },
    ) {
        Text("Copy selected · ${selected.size}")
    }
    var limit by remember(query) { mutableIntStateOf(12) }
    val matching = names.filter { it.contains(query, true) }
    matching.take(limit).forEach { name ->
        val titles = saved.filter { Genres.matches(it.channel, name) }.take(3).map { it.title }
        DLink(
            if (name in selected) "✓ $name" else name,
            titles.joinToString(" · ").ifBlank { "No saved videos" },
        ) {
            if (!selected.remove(name)) selected.add(name)
        }
    }
    if (matching.size > limit) TextButton(onClick = { limit += 12 }) { Text("More channels") }
    ChannelRules.current().muted.forEach { name ->
        val value = field("mute.review.$name", "Review $name · YYYY-MM-DD", 10)
        if (Time.parse(value)?.let { it <= Time.todayDate() } == true)
            TextButton(
                onClick = {
                    val rules = ChannelRules.current().change(name, ChannelChoice.NORMAL)
                    App.settings.mutedChannels = rules.muted
                    p.edit().remove("mute.review.$name").apply()
                    toast(ctx, "Channel unmuted")
                }
            ) {
                Text("Review due · unmute $name")
            }
    }
}
