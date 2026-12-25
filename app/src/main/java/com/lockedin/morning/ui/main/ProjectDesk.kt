package com.lockedin.morning.ui.main

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.ProjectBook.Attachment
import com.lockedin.morning.learn.ProjectBook.Booking
import com.lockedin.morning.learn.ProjectBook.Change
import com.lockedin.morning.learn.ProjectBook.Milestone
import com.lockedin.morning.learn.ProjectBook.Project
import com.lockedin.morning.learn.ProjectBook.Supply
import com.lockedin.morning.learn.ProjectBook.Trial
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private typealias SaveProject = (Project) -> Unit

@Composable
internal fun ProjectDesk() {
    val ctx = LocalContext.current
    val prefs = remember { com.lockedin.morning.App.ctx.getSharedPreferences("projects", 0) }
    var all by remember { mutableStateOf(emptyList<Project>()) }
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(prefs) {
        all =
            withContext(Dispatchers.IO) {
                prefs.all
                    .filterKeys { it.startsWith("project.") }
                    .values
                    .mapNotNull { ProjectBook.read(it.toString()) }
                    .map { project ->
                        val pictures =
                            project.files.filter {
                                it.viewpoint.isNotBlank() &&
                                    runCatching { workingCopy(ctx, it.id).isFile }
                                        .getOrDefault(false)
                            }
                        project.checkProof(pictures.map { it.id }.toSet())
                    }
                    .sortedBy { it.title }
            }
        ready = true
    }
    if (!ready) {
        DText("Opening projects…")
        return
    }
    var id by rememberSaveable { mutableStateOf(prefs.getString("last", "").orEmpty()) }
    var mode by rememberSaveable { mutableStateOf("Work") }
    fun switch(to: String) {
        id = to
        mode = "Work"
        prefs.edit().putString("last", to).apply()
    }
    fun save(p: Project) {
        prefs.edit().putString("project." + p.id, ProjectBook.encode(p)).apply()
        all = if (all.any { it.id == p.id }) all.map { if (it.id == p.id) p else it } else all + p
    }
    val p = all.find { it.id == id }
    if (p == null) {
        var name by rememberSaveable { mutableStateOf("") }
        DField("Project title", name, 100) { name = it }
        BigButton(
            "Create project",
            enabled = name.isNotBlank() && all.none { it.title.equals(name.trim(), true) },
        ) {
            val fresh = Project(name.trim())
            save(fresh)
            switch(fresh.id)
            name = ""
        }
        DText(
            "Records stay on this phone and in full backups. Working copies of files and photos stay on this phone only. Use Portfolio to review exactly what you export."
        )
        all.forEach { entry ->
            DLink(
                entry.title,
                buildString {
                    append("${entry.proved.size} of ${entry.plan.count{it.active}} steps")
                    if (entry.complete) append(" · essentials met")
                    if (entry.available) append(" · materials on hand")
                    if (entry.since > 0) append(" · timing")
                    if (entry.next.isNotBlank()) append("\nNext · " + entry.next)
                },
            ) {
                switch(entry.id)
            }
        }
        return
    }
    TextButton(onClick = { switch("") }) { Text("All projects · " + p.title) }
    Choices(
        listOf(
            "Work",
            "Milestones",
            "Review",
            "Trials",
            "Materials",
            "Equipment",
            "Files",
            "Portfolio",
        ),
        mode,
    ) {
        mode = it
    }
    key(p.id, mode) {
        when (mode) {
            "Work" -> {
                ProjectWork(p, ::save) { mode = it }
                var confirm by remember { mutableStateOf(false) }
                if (!confirm) TextButton(onClick = { confirm = true }) { Text("Delete project…") }
                else {
                    DText(
                        "Delete this project, its bookings and all local working copies? Original files and existing backups remain unchanged."
                    )
                    TextButton(onClick = { confirm = false }) { Text("Keep project") }
                    TextButton(
                        onClick = {
                            val cleared =
                                p.files.all { f ->
                                    runCatching {
                                            val file = workingCopy(ctx, f.id)
                                            !file.exists() || file.delete()
                                        }
                                        .getOrDefault(false)
                                }
                            if (cleared) {
                                prefs.edit().remove("project." + p.id).apply()
                                all = all.filterNot { it.id == p.id }
                                switch("")
                            } else toast(ctx, "Some working copies could not be removed.")
                        }
                    ) {
                        Text("Delete project and local copies")
                    }
                }
            }
            "Milestones" -> Milestones(p, ::save) { mode = it }
            "Review" -> ProjectReview(p, ::save)
            "Trials" -> Trials(p, ::save)
            "Materials" -> Materials(p, ::save)
            "Equipment" -> Equipment(p, all, ::save)
            "Files" -> ProjectFiles(p, ::save)
            "Portfolio" -> Portfolio(p)
        }
    }
}

@Composable
private fun ProjectWork(p: Project, save: SaveProject, open: (String) -> Unit) {
    var now by remember { mutableLongStateOf(Time.now()) }
    LaunchedEffect(p.since) {
        while (p.since > 0) {
            now = Time.now()
            delay(1000)
        }
    }
    val time = p.stop(now)
    val spent = time.firstSec + time.redoSec
    DText(
        "First pass · ${time.firstSec/60}m ${time.firstSec%60}s     Rework · ${time.redoSec/60}m ${time.redoSec%60}s"
    )
    if (spent > 0)
        DText(
            "${100*time.redoSec/spent}% rework · ${(p.limit*60-spent).coerceAtLeast(0)} seconds left to explore"
        )
    if (p.since > 0)
        BigButton(if (p.rework) "Stop rework" else "Stop first pass") { save(p.stop(Time.now())) }
    else if (spent < p.limit * 60) {
        Choices(listOf("Start first pass", "Start rework"), "") {
            save(p.copy(since = Time.now(), rework = it == "Start rework"))
        }
    }
    if (spent >= p.limit * 60)
        DText(
            "Exploration budget reached. Decide whether to extend it or stop. Running timers continue until you stop them."
        )
    var limit by rememberSaveable { mutableStateOf(p.limit.toString()) }
    var next by rememberSaveable { mutableStateOf(p.next) }
    var note by rememberSaveable { mutableStateOf(p.note) }
    DField("Exploration budget in minutes", limit, 5) { limit = it }
    DField("Next edit or demonstration", next) { next = it }
    DField("Private working note", note, 3000) { note = it }
    val cap = limit.toIntOrNull()
    val dirty = cap != p.limit || next != p.next || note != p.note
    TextButton(
        enabled = dirty && cap != null && cap in 1..99999,
        onClick = { save(p.copy(next = next, note = note, limit = cap!!)) },
    ) {
        Text(if (dirty) "Save handover" else "Handover saved")
    }
    if (dirty) DText("Save before switching views.")
    if (p.later.isNotEmpty()) {
        Text("Saved from work sessions", style = MaterialTheme.typography.titleMedium)
        p.later.forEach { action ->
            TextButton(onClick = { save(p.copy(later = p.later - action)) }) {
                Text("Done · " + action)
            }
        }
    }
    val waiting = p.plan.filter { it.active && !it.done && it.waiting.isNotBlank() }
    waiting.forEach { DText("${it.title} · waiting for ${it.waiting}") }
    if (p.plan.isEmpty())
        DLink(
            "Break this project into demonstrations",
            "Describe one result you can show, how long it needs and which skill it uses.",
        ) {
            open("Milestones")
        }
    if (p.stale.isNotEmpty())
        DLink(
            "${p.stale.size} estimates to revisit",
            "Scope changed since these estimates were made.",
        ) {
            open("Milestones")
        }
    if (p.complete) {
        DText("All essentials have evidence. Choose the next step.")
        Choices(listOf("Test again", "Keep refining", "Ready to show"), p.decision) {
            save(p.copy(decision = it))
        }
        if (p.decision == "Ready to show")
            DLink("Preview portfolio", "Check the public text before saving it.") {
                open("Portfolio")
            }
    }
    p.files
        .find { it.id == p.reference }
        ?.let { file ->
            DLink(file.name, file.instructions) { open("Files") }
            FilePreview(file)
        }
}

@Composable
private fun Milestones(p: Project, save: SaveProject, open: (String) -> Unit) {
    val ctx = LocalContext.current
    var chosen by rememberSaveable { mutableStateOf("") }
    val m = p.plan.find { it.id == chosen }
    if (m != null) {
        key(m.id) {
            Text(m.title, style = MaterialTheme.typography.titleMedium)
            var proof by rememberSaveable { mutableStateOf(m.proof) }
            var wait by rememberSaveable { mutableStateOf(m.waiting) }
            var costly by rememberSaveable { mutableStateOf(m.decision) }
            var ask by rememberSaveable { mutableStateOf(m.improvement) }
            var minutes by rememberSaveable { mutableStateOf(m.minutes.toString()) }
            DField("Public evidence · leave blank if unfinished", proof, 1200) { proof = it }
            DField("Minutes required", minutes, 5) { minutes = it }
            DField("Waiting on a response from", wait) { wait = it }
            DField("Decision costly to reverse after this step", costly) { costly = it }
            DField("Mentor’s request for the next check-in", ask) { ask = it }
            if (m.picture.isNotBlank())
                TextButton(onClick = { save(p.replace(m.copy(picture = ""))) }) {
                    Text("Detach result photo")
                }
            else
                p.files
                    .filter {
                        it.viewpoint.isNotBlank() &&
                            runCatching { workingCopy(ctx, it.id).isFile }.getOrDefault(false)
                    }
                    .forEach { photo ->
                        TextButton(onClick = { save(p.replace(m.copy(picture = photo.id))) }) {
                            Text("Mark complete with photo · " + photo.name)
                        }
                    }
            if (p.files.none { it.viewpoint.isNotBlank() })
                DText("Add a result photo in Files to use it as proof.")
            if (m.id in p.stale) DText("Scope changed. Check the minutes before confirming.")
            BigButton(
                "Confirm estimate and save",
                enabled = (minutes.toIntOrNull() ?: 0) in 1..99999,
            ) {
                save(
                    p.replace(
                        m.copy(
                            proof = proof.trim(),
                            waiting = wait,
                            decision = costly,
                            improvement = ask,
                            minutes = minutes.toInt(),
                            revision = p.changes.size,
                        )
                    )
                )
                chosen = ""
            }
            TextButton(onClick = { chosen = "" }) { Text("Back to milestones") }
            if (!m.core && !m.done)
                p.core
                    .filter { !it.done }
                    .forEach { core ->
                        TextButton(
                            onClick = {
                                save(p.trade(m.id, core.id))
                                chosen = ""
                            }
                        ) {
                            Text("Drop this step · give ${m.minutes} min to ${core.title}")
                        }
                    }
        }
        return
    }
    val active = p.plan.filter { it.active }
    DText(
        "${p.proved.size} / ${active.size} demonstrated · ${active.filter{!it.done}.sumOf{it.minutes}} min left"
    )
    active.forEachIndexed { i, a ->
        DLink(
            "${i+1} · ${a.title}",
            buildString {
                append(if (a.core) "Essential" else "Optional")
                append(" · ${a.minutes} min")
                if (a.done) append(" · evidence saved")
                if (a.id in p.stale) append(" · review estimate")
                if (a.waiting.isNotBlank() && !a.done) append("\nWaiting on " + a.waiting)
                if (a.improvement.isNotBlank()) append("\nNext check-in · " + a.improvement)
            },
        ) {
            chosen = a.id
        }
    }
    p.plan
        .filter { !it.active }
        .forEach { a ->
            DText(
                "${a.title} · ${a.minutes} minutes transferred to ${p.plan.find{it.id==a.tradedTo}?.title}"
            )
        }
    var title by rememberSaveable { mutableStateOf("") }
    var skill by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("20") }
    var kind by rememberSaveable { mutableStateOf("Essential") }
    DField("What will you demonstrate?", title, 120) { title = it }
    DField("Skill used", skill, 80) { skill = it }
    DField("Estimated minutes", minutes, 4) { minutes = it }
    Choices(listOf("Essential", "Optional"), kind) { kind = it }
    BigButton(
        "Add milestone",
        enabled =
            title.isNotBlank() &&
                active.none { it.title.equals(title.trim(), true) } &&
                (minutes.toIntOrNull() ?: 0) > 0,
    ) {
        save(
            p.copy(
                plan =
                    p.plan +
                        Milestone(
                            title.trim(),
                            minutes.toInt(),
                            kind == "Essential",
                            skill = skill,
                            revision = p.changes.size,
                        ),
                decision = "",
            )
        )
        title = ""
        skill = ""
    }
    if (p.complete) TextButton(onClick = { open("Work") }) { Text("Review prototype") }
}

@Composable
private fun ProjectReview(p: Project, save: SaveProject) {
    var view by rememberSaveable { mutableStateOf("Assumptions") }
    Choices(listOf("Assumptions", "Decisions", "Changes"), view) { view = it }
    when (view) {
        "Assumptions" -> {
            var claim by rememberSaveable { mutableStateOf("") }
            var result by rememberSaveable { mutableStateOf("") }
            DText("${p.claims.values.count{it.isBlank()}} still need evidence")
            p.claims.forEach { (idea, test) ->
                DLink(idea, test.ifBlank { "Untested · add a result" }) {
                    claim = idea
                    result = test
                }
            }
            DField("What are you assuming?", claim) { claim = it }
            DField("Test and evidence, if available", result) { result = it }
            BigButton(
                if (claim.trim() in p.claims) "Update evidence" else "Record assumption",
                enabled = claim.isNotBlank(),
            ) {
                save(p.copy(claims = p.claims + (claim.trim() to result.trim())))
                claim = ""
                result = ""
            }
        }
        "Decisions" -> {
            val risk = p.plan.filter { it.active && it.decision.isNotBlank() }
            if (risk.isEmpty())
                DText(
                    "Open a milestone to record a decision that will become expensive to reverse."
                )
            risk.forEach {
                DText(
                    (if (it.done) "Already committed · " else "Before ") +
                        it.title +
                        "\n" +
                        it.decision
                )
            }
        }
        else -> {
            var name by rememberSaveable { mutableStateOf("") }
            var before by rememberSaveable { mutableStateOf("") }
            var after by rememberSaveable { mutableStateOf("") }
            var affected by rememberSaveable { mutableStateOf("") }
            p.changes.forEach { c ->
                DText(
                    "${c.name} · ${c.before} → ${c.after}\n" +
                        p.plan.find { it.id == c.affected }?.title.orEmpty()
                )
            }
            DField("Constraint that changed", name) { name = it }
            DField("Original", before) { before = it }
            DField("New requirement", after) { after = it }
            val options = p.plan.filter { it.active && !it.done }
            if (options.isEmpty())
                DText("Add an unfinished milestone to link a change to an estimate.")
            else {
                DText("Which estimate needs review?")
                Choices(
                    options.map { it.title },
                    options.find { it.id == affected }?.title.orEmpty(),
                ) { label ->
                    affected = options.first { it.title == label }.id
                }
            }
            BigButton(
                "Flag changed scope",
                enabled =
                    name.isNotBlank() &&
                        before.isNotBlank() &&
                        after.isNotBlank() &&
                        before.trim() != after.trim() &&
                        options.any { it.id == affected },
            ) {
                save(p.copy(changes = p.changes + Change(name, before, after, affected)))
                name = ""
                before = ""
                after = ""
                affected = ""
            }
        }
    }
}

@Composable
private fun Trials(p: Project, save: SaveProject) {
    var name by rememberSaveable { mutableStateOf("") }
    var variable by rememberSaveable { mutableStateOf("") }
    var outcome by rememberSaveable { mutableStateOf("") }
    var mins by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("Failed") }
    var search by rememberSaveable { mutableStateOf("") }
    if (p.trials.isNotEmpty()) {
        val groups = remember(p.trials) { p.trials.groupBy { it.approach } }
        groups.forEach { (label, attempts) ->
            DText(
                "$label · ${attempts.count{it.passed}} of ${attempts.size} worked in ${attempts.sumOf{it.minutes}} min\nLatest · ${attempts.last().outcome}"
            )
        }
        if (groups.size >= 2) {
            DText("Choose an approach after comparing results")
            Choices(groups.keys.toList(), p.choice) { save(p.copy(choice = it)) }
        }
        DField("Search failures by changed variable", search) { search = it }
        p.trials
            .filter { !it.passed && it.variable.contains(search, true) }
            .forEach { DText("${it.approach} · ${it.variable} → ${it.outcome}") }
    }
    DField("Approach", name, 80) { name = it }
    DField("Variable changed", variable) { variable = it }
    DField("Observation", outcome) { outcome = it }
    DField("Trial minutes", mins, 4) { mins = it }
    Choices(listOf("Worked", "Failed"), status) { status = it }
    BigButton(
        "Record trial",
        enabled =
            name.isNotBlank() &&
                variable.isNotBlank() &&
                outcome.isNotBlank() &&
                (mins.toIntOrNull() ?: 0) > 0,
    ) {
        save(
            p.copy(
                trials =
                    p.trials +
                        Trial(name.trim(), variable, outcome, mins.toInt(), status == "Worked")
            )
        )
        outcome = ""
        variable = ""
        mins = ""
    }
}

@Composable
private fun Materials(p: Project, save: SaveProject) {
    var name by rememberSaveable { mutableStateOf("") }
    var estimate by rememberSaveable { mutableStateOf("") }
    var used by rememberSaveable { mutableStateOf("0") }
    var stock by rememberSaveable { mutableStateOf("0") }
    if (p.available) DText("Recorded stock covers all remaining material needs.")
    p.supplies.forEach { s ->
        DLink(
            s.name,
            "Used ${s.used} of ${s.estimate} · ${s.stock} on hand · ${s.missing} missing" +
                if (s.used > s.estimate) " · over by ${s.used-s.estimate}" else "",
        ) {
            name = s.name
            estimate = s.estimate.toString()
            used = s.used.toString()
            stock = s.stock.toString()
        }
    }
    val item = p.supplies.find { it.name.equals(name.trim(), true) }
    DField("Material and unit", name, 100) { name = it }
    if (item == null) DField("Initial estimate", estimate, 8) { estimate = it }
    else DText("Original estimate · ${item.estimate}")
    DField("Total consumed", used, 8) { used = it }
    DField("Unused stock on hand", stock, 8) { stock = it }
    BigButton(
        if (item == null) "Add material" else "Update counts",
        enabled =
            name.isNotBlank() &&
                (item?.estimate ?: estimate.toIntOrNull() ?: 0) > 0 &&
                (used.toIntOrNull() ?: -1) >= 0 &&
                (stock.toIntOrNull() ?: -1) >= 0,
    ) {
        val fresh =
            Supply(name.trim(), item?.estimate ?: estimate.toInt(), used.toInt(), stock.toInt())
        save(p.copy(supplies = p.supplies.filterNot { it == item } + fresh))
        name = ""
        estimate = ""
        used = "0"
        stock = "0"
    }
}

@Composable
private fun Equipment(p: Project, all: List<Project>, save: SaveProject) {
    var item by rememberSaveable { mutableStateOf("") }
    var team by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(Time.todayDate().toString() + "T09:00") }
    var mins by rememberSaveable { mutableStateOf("30") }
    DText(
        "Shared across projects on this phone. Use one name for each physical item. Times are local."
    )
    val rows =
        remember(all) {
            all.flatMap { owner -> owner.bookings.map { owner to it } }.sortedBy { it.second.date }
        }
    rows.forEach { (owner, b) ->
        DText("${b.item} · ${b.team} / ${owner.title}\n${b.date} until ${b.end}")
        if (owner.id == p.id)
            TextButton(onClick = { save(p.copy(bookings = p.bookings - b)) }) {
                Text("Release booking")
            }
    }
    DField("Equipment", item, 80) { item = it }
    DField("Team", team, 80) { team = it }
    DField("Start · YYYY-MM-DDTHH:mm", date, 16) { date = it }
    DField("Minutes", mins, 4) { mins = it }
    val start = runCatching { LocalDateTime.parse(date) }.getOrNull()
    val b =
        if (start != null && (mins.toIntOrNull() ?: 0) > 0)
            Booking(item.trim(), team.trim(), start.toString(), mins.toInt())
        else null
    val clash = if (b == null) null else rows.firstOrNull { it.second.conflicts(b) }
    if (clash != null) DText("Already booked by ${clash.second.team} until ${clash.second.end}.")
    BigButton(
        "Book equipment",
        enabled = clash == null && b != null && item.isNotBlank() && team.isNotBlank(),
    ) {
        save(p.copy(bookings = p.bookings + b!!))
        item = ""
    }
}

@Composable
private fun Portfolio(p: Project) {
    val ctx = LocalContext.current
    val output = remember(p) { p.portfolio() }
    val scope = rememberCoroutineScope()
    val export =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) {
            uri ->
            if (uri != null)
                scope.launch {
                    val ok =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    requireNotNull(ctx.contentResolver.openOutputStream(uri, "wt"))
                                        .bufferedWriter()
                                        .use { it.write(output) }
                                }
                                .isSuccess
                        }
                    toast(ctx, if (ok) "Portfolio saved" else "Could not save portfolio")
                }
        }
    if (p.proved.isEmpty()) {
        DText("Save proof for a milestone to build your reel and portfolio.")
        return
    }
    Text("Demonstration reel · ${p.proved.size*10} seconds")
    p.reel().forEach { DText(it) }
    Text("Text portfolio preview")
    DText(
        "Only the text below is exported. Check it for personal details. Working notes, local photos and mentor comments stay private."
    )
    AppCard(Modifier.fillMaxWidth()) { Text(output) }
    BigButton("Save text portfolio") { export.launch("Portfolio.txt") }
    if (p.complete) p.followUp()?.let { DText("Next project · " + it) }
}

private fun workingCopy(ctx: android.content.Context, id: String): File {
    require(id.matches(Regex("[0-9a-f-]{36}")))
    return File(File(ctx.noBackupFilesDir, "project-files"), id)
}

@Composable
private fun ProjectFiles(p: Project, save: SaveProject) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var instructions by rememberSaveable { mutableStateOf("") }
    var angle by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                scope.launch {
                    busy = true
                    val item =
                        Attachment(
                            ProjectBook.key(),
                            name.trim(),
                            instructions,
                            viewpoint = if (photo) angle.trim() else "",
                        )
                    val result =
                        withContext(Dispatchers.IO) {
                            val file = workingCopy(ctx, item.id)
                            runCatching {
                                    file.parentFile!!.mkdirs()
                                    requireNotNull(ctx.contentResolver.openInputStream(uri)).use {
                                        input ->
                                        file.outputStream().buffered().use { out ->
                                            var total = 0
                                            val buffer = ByteArray(8192)
                                            while (true) {
                                                val size = input.read(buffer)
                                                if (size < 0) break
                                                total += size
                                                require(
                                                    total <=
                                                        if (photo) 12 * 1024 * 1024 else 256 * 1024
                                                )
                                                out.write(buffer, 0, size)
                                            }
                                            require(total > 0)
                                        }
                                    }
                                    if (photo) require(previewImage(file) != null)
                                    else
                                        require(
                                            ProjectBook.paragraphs(file.readText()).isNotEmpty()
                                        )
                                }
                                .onFailure { file.delete() }
                                .isSuccess
                        }
                    if (result) {
                        save(p.copy(files = p.files + item, reference = item.id))
                        name = ""
                        instructions = ""
                        status = "Working copy saved."
                    } else
                        status =
                            "Could not read that file. Choose a readable photo up to 12 MiB or plain text up to 256 KiB."
                    busy = false
                }
        }
    DText("Private working copies stay on this phone. The original file is unchanged.")
    if (busy) {
        DText("Copying…")
        return
    }
    if (status.isNotEmpty()) DText(status)
    val file = p.files.find { it.id == p.reference }
    if (file != null)
        key(file.id) {
            Text(file.name)
            DText(file.instructions)
            FilePreview(file) { updated ->
                save(p.copy(files = p.files.map { if (it.id == updated.id) updated else it }))
            }
            if (file.viewpoint.isNotBlank()) {
                val same = p.files.filter { it.viewpoint.equals(file.viewpoint, true) }
                DText(
                    "Viewpoint · ${file.viewpoint} · revision ${same.indexOf(file)+1} of ${same.size}"
                )
                same.getOrNull(same.indexOf(file) - 1)?.let { prior ->
                    var compare by remember { mutableStateOf(false) }
                    TextButton(onClick = { compare = !compare }) {
                        Text("Compare previous revision · " + prior.name)
                    }
                    if (compare) FilePreview(prior)
                }
                var issue by rememberSaveable { mutableStateOf(file.issue) }
                DField("Open design issue", issue) { issue = it }
                TextButton(
                    onClick = {
                        save(
                            p.copy(
                                files =
                                    p.files.map {
                                        if (it.id == file.id) it.copy(issue = issue) else it
                                    }
                            )
                        )
                    }
                ) {
                    Text("Save issue")
                }
            }
            var confirm by remember { mutableStateOf(false) }
            val used = p.plan.any { it.picture == file.id }
            if (used) DText("Used as proof. Detach it from the milestone before deleting.")
            else
                TextButton(
                    onClick = {
                        if (!confirm) confirm = true
                        else {
                            val path = workingCopy(ctx, file.id)
                            if (!path.exists() || path.delete())
                                save(p.copy(reference = "", files = p.files - file))
                            else status = "Could not delete local copy."
                        }
                    }
                ) {
                    Text(if (confirm) "Confirm deleting local copy" else "Remove working copy")
                }
        }
    p.files.forEach { f ->
        DLink(f.name, if (f.viewpoint.isEmpty()) "Paragraph ${f.paragraph}" else f.viewpoint) {
            save(p.copy(reference = f.id))
        }
    }
    Text("Add a working copy")
    Choices(
        listOf("Text file", "Photo or drawing"),
        if (photo) "Photo or drawing" else "Text file",
    ) {
        photo = it != "Text file"
    }
    DField("Short file name", name, 100) { name = it }
    DField("How to reopen and continue", instructions) { instructions = it }
    if (photo) DField("Viewpoint · reuse for later revisions", angle, 80) { angle = it }
    BigButton(
        "Choose file",
        enabled = name.isNotBlank() && instructions.isNotBlank() && (!photo || angle.isNotBlank()),
    ) {
        picker.launch(arrayOf(if (photo) "image/*" else "text/plain"))
    }
}

private fun previewImage(file: File): android.graphics.Bitmap? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, opts)
    if (opts.outWidth !in 1..32768 || opts.outHeight !in 1..32768) return null
    opts.inJustDecodeBounds = false
    while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > 1024) opts.inSampleSize *= 2
    return BitmapFactory.decodeFile(file.path, opts)
}

@Composable
private fun FilePreview(file: Attachment, change: ((Attachment) -> Unit)? = null) {
    val ctx = LocalContext.current
    val source = remember(file.id) { runCatching { workingCopy(ctx, file.id) }.getOrNull() }
    if (source == null || !source.isFile) {
        DText("Working copy unavailable on this phone.")
        return
    }
    if (file.viewpoint.isNotBlank()) {
        val image by
            produceState<android.graphics.Bitmap?>(null, file.id) {
                value = withContext(Dispatchers.IO) { previewImage(source) }
            }
        image?.let {
            Image(it.asImageBitmap(), file.name, Modifier.fillMaxWidth().heightIn(max = 260.dp))
        }
        if (file.issue.isNotBlank()) DText("Open · " + file.issue)
    } else {
        val paragraphs by
            produceState<List<String>?>(null, file.id) {
                value =
                    withContext(Dispatchers.IO) {
                        runCatching { ProjectBook.paragraphs(source.readText()) }
                            .getOrDefault(emptyList())
                    }
            }
        val rows = paragraphs ?: return
        if (rows.isEmpty()) {
            DText("No readable paragraphs.")
            return
        }
        val at = file.paragraph.coerceIn(1, rows.size)
        DText("Paragraph $at of ${rows.size}")
        Text(rows[at - 1])
        if (change != null)
            Row {
                TextButton(enabled = at > 1, onClick = { change(file.copy(paragraph = at - 1)) }) {
                    Text("Previous")
                }
                TextButton(
                    enabled = at < rows.size,
                    onClick = { change(file.copy(paragraph = at + 1)) },
                ) {
                    Text("Next paragraph")
                }
            }
    }
}

/** Check availability only. No project or document text is exposed on the app gate. */
internal suspend fun hasProjectDocument(ctx: android.content.Context): Boolean =
    withContext(Dispatchers.IO) {
        if (com.lockedin.morning.core.Practice.on) return@withContext false
        val prefs = com.lockedin.morning.App.ctx.getSharedPreferences("projects", 0)
        val id = prefs.getString("last", "").orEmpty()
        if (id.isBlank()) return@withContext false
        val project =
            ProjectBook.read(prefs.getString("project." + id, "").orEmpty())
                ?: return@withContext false
        val item =
            project.files.find { it.id == project.reference && it.viewpoint.isBlank() }
                ?: return@withContext false
        runCatching { workingCopy(ctx, item.id).isFile }.getOrDefault(false)
    }
