package com.lockedin.morning.ui.main

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val demoMap =
    """Sunlight | Cause | Evaporation | Water cycle, step 1
Evaporation | Cause | Water vapour | Water cycle, step 2
Cooling | Cause | Condensation | Water cycle, step 3
Water vapour | Needs | Condensation | Water cycle, step 3
Condensation | Cause | Droplets | Water cycle, step 4
Fog | Example | Suspended droplets | Field notes"""

@Composable
internal fun ConceptDesk() {
    val prefs = Workflows.local
    var text by remember { mutableStateOf(prefs.getString("conceptLinks", "").orEmpty()) }
    fun save(v: String) {
        text = v
        prefs.edit().putString("conceptLinks", v).apply()
    }
    val lines = remember(text) { text.lines().filter { it.isNotBlank() } }
    val model = remember(lines) { ConceptMap(lines.mapNotNull { ConceptMap.parse(it) }.distinct()) }
    var page by rememberSaveable { mutableStateOf("Build") }
    Choices(listOf("Build", "Explore", "Recall", "Glossary", "Argument"), page) { page = it }
    val terms = model.terms
    var focus by rememberSaveable { mutableStateOf("") }
    val goal = focus.takeIf { it in terms } ?: terms.firstOrNull().orEmpty()
    if (page == "Glossary") {
        Glossary()
        return
    }
    if (page == "Build") {
        DText(
            "Link evidence to a conclusion, an example to a category or a prerequisite to what needs it. Every link keeps its source."
        )
        var start by rememberSaveable { mutableStateOf("") }
        var end by rememberSaveable { mutableStateOf("") }
        var kind by rememberSaveable { mutableStateOf("Cause") }
        var source by rememberSaveable { mutableStateOf("") }
        DField("Supporting idea", start, 50) { start = it }
        Choices(ConceptMap.kinds, kind) { kind = it }
        if (kind == "Needs") DText("Read this as “needed for”.")
        DField("Target idea", end, 50) { end = it }
        DField("Page, lecture or observation", source, 100) { source = it }
        val line = listOf(start, kind, end, source).joinToString(" | ") { it.trim() }
        val fresh = ConceptMap.parse(line)
        BigButton(
            "Add link",
            enabled =
                fresh != null &&
                    fresh !in model.links &&
                    '\n' !in line &&
                    text.length + line.length < 12000,
        ) {
            save((text.trimEnd() + "\n" + line).trimStart())
            focus = end.trim()
            start = focus
            end = ""
        }
        if (text.isBlank())
            TextButton(
                onClick = {
                    save(demoMap)
                    focus = "Droplets"
                    page = "Explore"
                }
            ) {
                Text("Try the water cycle example")
            }
        DField("Edit map · one link per line", text, 12000) { save(it) }
        val invalid = lines.filter { ConceptMap.parse(it) == null }
        if (invalid.isNotEmpty())
            DText("Ignored · " + invalid.first() + "\nUse idea | type | target | source.")
        DText("${terms.size} concepts · ${model.links.size} links")
        if (model.circular.isNotEmpty())
            DText("Circular definitions · " + model.circular.joinToString())
        model.examplesOnly.forEach { field("general.$it", "What general rule explains $it?") }
        return
    }
    if (terms.isEmpty()) {
        DText("Add your first link in Build.")
        return
    }
    if (page == "Recall") {
        MapRecall(model)
        return
    }
    DText(
        if (page == "Argument") "Choose a conclusion and trace it back to evidence."
        else "Choose the topic you want to learn."
    )
    Choices(terms, goal) { focus = it }
    val links = model.links.filter { it.end == goal || it.start == goal }
    if (page == "Argument") {
        val supports = links.filter { it.end == goal }
        if (supports.isEmpty()) DText("No support recorded. Use Build to connect a source.")
        supports.forEach { l -> DLink(l.start, "${l.kind} · ${l.source}") { focus = l.start } }
        val steps =
            field("argument.$goal", "Steps leading to $goal · one per line", 1000)
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        if (steps.isNotEmpty()) {
            val gaps = model.gaps(if (steps.last() == goal) steps else steps + goal)
            DText(
                if (gaps.isEmpty()) "All steps have supporting links."
                else "Missing support\n" + gaps.joinToString("\n") { "${it.first} → ${it.second}" }
            )
        }
        val assumptions = model.links.filter { it.kind == "Assumption" }.map { it.start }.distinct()
        var hide by rememberSaveable { mutableStateOf("") }
        if (assumptions.isNotEmpty()) {
            DText("Remove an assumption temporarily")
            Choices(assumptions, hide) { hide = if (hide == it) "" else it }
            if (hide in assumptions)
                DText("Recheck these conclusions · " + model.affected(hide).joinToString())
        }
        model.links
            .filter { it.kind == "Contradiction" }
            .forEach { DText("Unresolved · $it\n${it.source}") }
        return
    }
    var known by remember {
        mutableStateOf(prefs.getStringSet("masteredIdeas", emptySet()).orEmpty().toSet())
    }
    DText("Select topics you know, including experience outside LockedIn.")
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        terms.forEach { t ->
            SelectChip(t, t in known) {
                known = if (t in known) known - t else known + t
                prefs.edit().putStringSet("masteredIdeas", known).apply()
            }
        }
    }
    val route = remember(model, goal, known) { model.plan(goal, known) }
    val chain = remember(model, goal, known) { model.shortest(goal, known) }
    if (known.isNotEmpty())
        DText(
            if (chain.isEmpty()) "No path to a known topic."
            else "Nearest familiar idea · " + chain.joinToString(" — ")
        )
    if (goal in known) DText("Already learned")
    if (route.blocked.isNotEmpty()) DText("Cycle blocks · " + route.blocked.joinToString())
    if (route.study.isNotEmpty()) {
        Text("Study order", style = MaterialTheme.typography.titleMedium)
        route.study.forEachIndexed { i, t ->
            Row(
                Modifier.fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer,
                        RoundedCornerShape(12.dp),
                    )
                    .padding(12.dp)
            ) {
                Text("${i+1}    $t", color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            if (i < route.study.lastIndex)
                Canvas(Modifier.height(14.dp).fillMaxWidth()) {
                    drawLine(
                        Color(0xFF73869C),
                        Offset(28.dp.toPx(), 0f),
                        Offset(28.dp.toPx(), size.height),
                        3f,
                    )
                }
        }
        if (route.blocked.isEmpty())
            RoutePdf(
                route.study,
                model.links.filter { it.end in route.study && it.start in route.study },
            )
    }
    Text("Connected ideas", style = MaterialTheme.typography.titleMedium)
    links.forEach { link ->
        DLink(link.toString(), link.source) {
            focus = if (goal == link.start) link.end else link.start
        }
        when (link.kind) {
            "Analogy" -> field("limit.$link", "Where does the analogy fail?")
            "Contrast" -> field("boundary.$link", "Which feature changes the result?")
        }
    }
}

@Composable
private fun MapRecall(m: ConceptMap) {
    var mode by rememberSaveable { mutableStateOf("Middle step") }
    Choices(listOf("Middle step", "Rebuild", "Five ideas", "Sort"), mode) { mode = it }
    key(mode) {
        var attempt by rememberSaveable { mutableStateOf("") }
        var show by rememberSaveable { mutableStateOf(false) }
        var n by rememberSaveable { mutableIntStateOf(0) }
        when (mode) {
            "Middle step" -> {
                val chain =
                    remember(m) {
                        m.links
                            .mapNotNull { l ->
                                m.links
                                    .firstOrNull { r ->
                                        r.start == l.end &&
                                            r.end != l.start &&
                                            l.end in m.middle(l.start, r.end)
                                    }
                                    ?.let { l.start to it.end }
                            }
                            .distinct()
                    }
                if (chain.isEmpty()) {
                    DText("Add two consecutive supporting links in Build.")
                    return
                }
                val (a, c) = chain[n % chain.size]
                Text("$a → ? → $c")
                DField("Missing idea", attempt) {
                    attempt = it
                    show = false
                }
                if (show) {
                    val options = m.middle(a, c)
                    DText(
                        (if (options.any { it.equals(attempt.trim(), true) }) "Matched"
                        else "Compare") + " · " + options.joinToString()
                    )
                }
            }
            "Rebuild" -> {
                val options = m.links.map { it.end }.distinct()
                val current = options[n % options.size]
                val expected = m.links.filter { it.end == current }.map { it.start }.toSet()
                DText("Which ideas lead directly to $current?")
                val selected = attempt.lines().filter { it.isNotEmpty() }.toSet()
                m.terms.forEach { t ->
                    SelectChip(t, t in selected) {
                        attempt =
                            (if (t in selected) selected - t else selected + t).joinToString("\n")
                        show = false
                    }
                }
                if (show)
                    DText(
                        "Missing · " +
                            (expected - selected).joinToString().ifEmpty { "None" } +
                            "\nExtra · " +
                            (selected - expected).joinToString().ifEmpty { "None" }
                    )
            }
            "Five ideas" -> {
                val selected = attempt.lines().filter { it.isNotEmpty() }.toSet()
                DText("Choose five concepts for your shortest explanation. ${selected.size}/5")
                m.terms.forEach { t ->
                    SelectChip(t, t in selected) {
                        if (t in selected || selected.size < 5)
                            attempt =
                                (if (t in selected) selected - t else selected + t).joinToString(
                                    "\n"
                                )
                    }
                }
                if (selected.size == 5) {
                    val text =
                        field(
                            "five." + selected.sorted().joinToString("|"),
                            "Explain using these five concepts",
                            1200,
                        )
                    DText(
                        "Still to include · " +
                            selected
                                .filterNot { text.contains(it, true) }
                                .joinToString()
                                .ifEmpty { "None" }
                    )
                }
                return
            }
            else -> {
                val categories =
                    m.links
                        .groupBy { it.end }
                        .values
                        .filter { links ->
                            links.any { it.kind == "Example" } &&
                                links.any { it.kind == "Exception" }
                        }
                if (categories.isEmpty()) {
                    DText("Connect an Example and an Exception to one topic first.")
                    return
                }
                val group = categories[n % categories.size]
                val options =
                    group.filter { it.kind in setOf("Example", "Exception") }.sortedBy { it.start }
                val selected = attempt.lines().toSet()
                DText(
                    "Select examples. Leave exceptions unselected. The category appears after checking."
                )
                options.forEach { l ->
                    SelectChip(l.start, l.start in selected) {
                        attempt =
                            (if (l.start in selected) selected - l.start else selected + l.start)
                                .joinToString("\n")
                        show = false
                    }
                }
                if (show)
                    DText(
                        "${group.first().end} · ${options.count{(it.start in selected)==(it.kind=="Example")}}/${options.size}\n" +
                            options.joinToString("\n") { "${it.start} · ${it.kind}" }
                    )
            }
        }
        BigButton(if (show) "Next" else "Check") {
            if (show) {
                attempt = ""
                n++
            }
            show = !show
        }
    }
}

@Composable
private fun Glossary() {
    val data = field("glossary", "Term | subject | period or year | meaning", 8000)
    val rows =
        data
            .lines()
            .map { it.split('|').map(String::trim) }
            .filter { it.size == 4 && it.none(String::isBlank) }
    var term by rememberSaveable { mutableStateOf("") }
    Choices(rows.map { it[0] }.distinct(), term) { term = it }
    rows
        .filter { it[0] == term }
        .sortedBy { it[2].toIntOrNull() ?: Int.MAX_VALUE }
        .forEach { r ->
            key(r) {
                Text("${r[2]} · ${r[1]}")
                var stage by rememberSaveable { mutableIntStateOf(0) }
                if (stage != 1) DText(r[3])
                if (stage != 0) field("plain.$r", "In everyday language")
                if (stage == 1) field("formal.$r", "Recover the formal definition")
                if (stage == 2)
                    DText("Your definition · " + Workflows.local.getString("formal.$r", ""))
                TextButton(onClick = { stage = (stage + 1) % 3 }) {
                    Text(listOf("Hide and translate", "Compare versions", "Reset")[stage])
                }
            }
        }
}

@Composable
private fun RoutePdf(steps: List<String>, links: List<ConceptMap.Link>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val lines =
        steps.mapIndexed { i, t ->
            "${i+1}.  $t    ←    " +
                links
                    .filter { it.end == t }
                    .map { steps.indexOf(it.start) + 1 }
                    .distinct()
                    .joinToString()
                    .ifEmpty { "Start" }
        }
    val save =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/pdf")
        ) { uri: Uri? ->
            if (uri != null)
                scope.launch {
                    val ok =
                        withContext(Dispatchers.IO) {
                            runCatching { writePlan(ctx, uri, lines) }.isSuccess
                        }
                    toast(ctx, if (ok) "Study map saved" else "Could not write this PDF")
                }
        }
    if (lines.size <= 30)
        TextButton(onClick = { save.launch("Tomorrow.pdf") }) {
            Text("Save tomorrow’s map · one page")
        }
    else DText("Select a smaller goal to fit one page (30 steps).")
}

private fun writePlan(ctx: Context, uri: Uri, lines: List<String>) {
    val doc = PdfDocument()
    try {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val ink = Paint(Paint.ANTI_ALIAS_FLAG)
        ink.textSize = 21f
        page.canvas.drawText("Tomorrow   /   Study map", 36f, 48f, ink)
        ink.textSize = 12f
        page.canvas.drawText("Arrows point back to the steps you need first.", 36f, 74f, ink)
        lines.forEachIndexed { i, line ->
            ink.textSize = 14f
            ink.textSize *= minOf(1f, 520f / ink.measureText(line))
            page.canvas.drawText(line, 36f, 112f + i * 23f, ink)
        }
        doc.finishPage(page)
        requireNotNull(ctx.contentResolver.openOutputStream(uri)).use { doc.writeTo(it) }
    } finally {
        doc.close()
    }
}
