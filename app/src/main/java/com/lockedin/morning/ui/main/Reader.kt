package com.lockedin.morning.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun Reader(id: String, title: String) {
    val p = Workflows.local
    val ctx = LocalContext.current
    val lines by
        produceState<List<Workflows.Cue>?>(null, id) {
            value =
                withContext(Dispatchers.IO) {
                    runCatching { Workflows.lines(id) }.getOrDefault(emptyList())
                }
        }
    val all =
        lines
            ?: run {
                DText("Reading local copy…")
                return
            }
    if (all.isEmpty()) {
        DText("No saved transcript for this lesson.")
        return
    }
    var pos by
        rememberSaveable(id) { mutableIntStateOf(p.getInt("place.$id", 0).coerceIn(all.indices)) }
    var section by rememberSaveable(id) { mutableStateOf("Read") }
    var query by rememberSaveable(id) { mutableStateOf("") }
    var auto by rememberSaveable(id) { mutableStateOf(false) }
    if (pos !in all.indices) {
        LaunchedEffect(all) { pos = all.lastIndex }
        return
    }
    val cue = all[pos]
    val hide = cue.sec < 0
    val key = "line.$id.$pos"
    val stamp = if (hide) "Passage ${pos+1}" else Time.clock(cue.sec)
    val online = id.matches(Regex("[A-Za-z0-9_-]{11}"))
    val source =
        if (online) "https://www.youtube.com/watch?v=$id&t=${cue.sec.coerceAtLeast(0)}s"
        else "$title · $stamp"
    fun go(n: Int) {
        pos = n.coerceIn(all.indices)
        p.edit().putInt("place.$id", pos).apply()
    }
    var version by remember { mutableIntStateOf(0) }
    val words =
        remember(version) {
            p.getString("substitutions", "")
                .orEmpty()
                .lines()
                .mapNotNull {
                    val a = it.substringBefore("=").trim()
                    val b = it.substringAfter("=", "").trim()
                    if (a.isBlank() || b.isBlank()) null else a to b
                }
                .take(50)
        }
    val course = remember(id, version) { com.lockedin.morning.learn.film.Film.fixes.load()[com.lockedin.morning.learn.film.Film.info(id).channel].orEmpty() }
    fun corrected(s: String) =
        words.fold(com.lockedin.morning.learn.film.Film.fix(s, course)) { text, (a, b) -> text.replace(a, b, ignoreCase = true) }
    val text = CaptionTools.grouped(corrected(cue.text))
    var role by rememberSaveable(id) { mutableStateOf("") }
    var reveal by rememberSaveable(id, pos, role) { mutableStateOf(false) }
    val rehearsing = section == "Captions" && role.isNotBlank()
    fun prompt(s: String) =
        if (rehearsing && s.startsWith(role + ":", ignoreCase = true)) "$role · Your turn" else s
    val displayed = if (reveal) text else prompt(text)
    val sourceDir = remember(version) { p.getString("sourceDir.$id", "Auto") }
    val wpm = p.getInt("wpm", 140)
    LaunchedEffect(pos, auto, wpm) {
        if (auto) {
            delay((text.split(Regex("\\s+")).size * 60000L / wpm).coerceAtLeast(1800))
            if (pos == all.lastIndex) auto = false else go(pos + 1)
        }
    }
    DText("$stamp · ${pos+1} / ${all.size}")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = { go(pos - 1) }, enabled = pos > 0) { Text("Previous") }
        TextButton(onClick = { auto = !auto }) { Text(if (auto) "Stop" else "Auto read") }
        TextButton(onClick = { go(pos + 1) }, enabled = pos < all.lastIndex) { Text("Next") }
    }
    if (pos > 0) DText(prompt(corrected(all[pos - 1].text)))
    key(version) {
        val space = p.getInt("letter", 0)
        val height = p.getInt("line", 26)
        val width = p.getInt("width", 100)
        val stronger = p.getBoolean("contrast", false)
        SelectionContainer {
            Text(
                displayed,
                Modifier.fillMaxWidth(width / 100f)
                    .background(
                        if (stronger) Color.Black else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(10.dp),
                color = if (stronger) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        textDirection = direction(sourceDir),
                        letterSpacing = (space / 10f).sp,
                        lineHeight = height.sp,
                    ),
            )
        }
    }
    Choices(
        listOf("Read", "Find", "Annotate", "Language", "Display", "Captions", "Timeline"),
        section,
    ) {
        section = it
        auto = false
    }
    when (section) {
        "Read" -> {
            val description = p.getString("demo.$id.$pos", "").orEmpty()
            if (description.isNotBlank()) {
                var expanded by remember(pos) { mutableStateOf(false) }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide description" else "Describe the demonstration")
                }
                if (expanded) DText(description)
            }
            if (online)
                TextButton(
                    onClick = {
                        openSource(ctx, source)
                    }
                ) {
                    Text("Open source · $stamp")
                }
            else DText(source)
            if (!hide && Toons.isToon(id))
                DText("Local animation · open this lesson above to play.")
            checklist("lost.$key", "I lost the argument here")
            val confusing = all.indices.filter { p.getBoolean("lost.line.$id.$it", false) }
            if (confusing.isNotEmpty())
                TextButton(
                    onClick = { go(confusing.firstOrNull { it > pos } ?: confusing.first()) }
                ) {
                    Text("Next confusing passage · ${confusing.size}")
                }
            val bookmarks = p.getStringSet("marks.$id", emptySet()).orEmpty()
            bookmarks
                .mapNotNull { it.toIntOrNull() }
                .sorted()
                .forEach { sec ->
                    TextButton(
                        onClick = { go(all.indexOfLast { it.sec <= sec }.coerceAtLeast(0)) }
                    ) {
                        Text("Playback bookmark · ${Time.clock(sec)}")
                    }
                }
        }
        "Captions" -> {
            val roles =
                remember(all) {
                    all.mapNotNull {
                            it.text.substringBefore(':', "").trim().takeIf { n ->
                                n.length in 1..35 && n.none(Char::isDigit)
                            }
                        }
                        .distinct()
                        .take(12)
                }
            if (roles.isNotEmpty()) {
                DText("Hide one speaker for role practice")
                Choices(roles, role) { role = if (it == role) "" else it }
                if (rehearsing && prompt(text) != text)
                    TextButton(onClick = { reveal = !reveal }) {
                        Text(if (reveal) "Hide response" else "Reveal response")
                    }
            }
            if (!rehearsing) CaptionEditor(id, all, pos, version, { version++ })
        }
        "Timeline" -> PassageTimeline(id, all, pos) { go(it) }
        "Find" -> {
            DField("Phrase or speaker", query) { query = it }
            val names =
                remember(all) {
                    all.mapNotNull {
                            it.text.substringBefore(':', "").trim().takeIf { s ->
                                s.length in 2..32 && s.none(Char::isDigit)
                            }
                        }
                        .distinct()
                        .take(8)
                }
            Choices(names, query.removeSuffix(":")) { query = "$it:" }
            val vocab = field("reader.vocabulary", "Personal vocabulary · comma separated")
            val near =
                remember(vocab, query) {
                    SubjectShelf.terms(vocab).filter { CaptionTools.approx(query, it) }
                }
            if (near.isNotEmpty()) Choices(near, query) { query = it }
            val matches =
                remember(all, query, version, near) {
                    all.indices.filter {
                        query.isNotBlank() &&
                            (corrected(all[it].text).contains(query, true) ||
                                near.any { word -> all[it].text.contains(word, true) })
                    }
                }
            DText("${matches.size} matching passages")
            if (matches.isNotEmpty()) {
                Row {
                    TextButton(
                        onClick = { go(matches.lastOrNull { it < pos } ?: matches.last()) }
                    ) {
                        Text("Previous hit")
                    }
                    TextButton(
                        onClick = { go(matches.firstOrNull { it > pos } ?: matches.first()) }
                    ) {
                        Text("Next hit")
                    }
                }
            }
        }
        "Annotate" -> {
            field("note.$key", "Annotation")
            checklist("include.$key", "Include in excerpt")
            TextButton(
                onClick = {
                    val output =
                        all.mapIndexedNotNull { i, line ->
                            val k = "line.$id.$i"
                            val note = p.getString("note.$k", "").orEmpty()
                            if (p.getBoolean("include.$k", false) && note.isNotBlank()) {
                                val end = all.getOrNull(i + 1)?.sec
                                val range =
                                    if (line.sec < 0) "Passage ${i+1}"
                                    else
                                        Time.clock(line.sec) +
                                            (if (end != null) "–" + Time.clock(end) else "")
                                "$range · ${line.text}\n$note"
                            } else null
                        }
                    if (output.isNotEmpty()) {
                        val clipboard =
                            ctx.getSystemService(android.content.ClipboardManager::class.java)
                        val origin =
                            if (online) "$title\nhttps://www.youtube.com/watch?v=$id" else title
                        clipboard?.setPrimaryClip(
                            android.content.ClipData.newPlainText(
                                title,
                                origin + "\n\n" + output.joinToString("\n\n"),
                            )
                        )
                        toast(ctx, "Annotated passages copied")
                    } else toast(ctx, "Select at least one annotated passage")
                }
            ) {
                Text("Copy selected annotations and passages")
            }
        }
        "Language" -> {
            var hidden by
                rememberSaveable(key) {
                    mutableStateOf(!p.getString("translate.$key", "").isNullOrBlank())
                }
            if (hidden) {
                var attempt by rememberSaveable(key) { mutableStateOf("") }
                DField("Try translating this phrase", attempt) { attempt = it }
                TextButton(enabled = attempt.isNotBlank(), onClick = { hidden = false }) {
                    Text("Reveal translation")
                }
            } else {
                field("translate.$key", "Personal translation or idiom")
                TextButton(onClick = { hidden = true }) { Text("Test me") }
            }
            DText("Spelling check · select a word, then spell it from memory.")
            var target by remember(key) { mutableStateOf("") }
            val options =
                text.split(Regex("""[^\p{L}]+""")).filter { it.length > 3 }.distinct().take(10)
            Choices(options, target) { target = it }
            if (target != "") {
                var attempt by remember(target) { mutableStateOf("") }
                DField("Spelling", attempt) { attempt = it }
                if (attempt.isNotEmpty())
                    DText(
                        if (attempt.equals(target, true)) "Match"
                        else
                            "First difference at letter ${attempt.lowercase().commonPrefixWith(target.lowercase()).length+1} · $target"
                    )
                TextButton(
                    onClick = {
                        p.edit().putString("word.$key.$target", "$target · $source\n$text").apply()
                        toast(ctx, "Word and source saved")
                    }
                ) {
                    Text("Keep word and sentence")
                }
            }
            p.all
                .filterKeys { it.startsWith("word.line.$id.") }
                .values
                .forEach { DText(it.toString()) }
        }
        else -> {
            fun save(k: String, n: Int) {
                p.edit().putInt(k, n).apply()
                version++
            }
            Dial("width", "Paragraph width %", p.getInt("width", 100), 50, 100) {
                save("width", it)
            }
            Dial("letter", "Letter spacing · tenths of sp", p.getInt("letter", 0), 0, 30) {
                save("letter", it)
            }
            Dial("line", "Line height", p.getInt("line", 26), 22, 50) { save("line", it) }
            Dial("wpm", "Words per minute", wpm, 60, 360) { save("wpm", it) }
            TextButton(
                onClick = {
                    p.edit().putBoolean("contrast", !p.getBoolean("contrast", false)).apply()
                    version++
                }
            ) {
                Text("Toggle high contrast")
            }
            field("substitutions", "Reader corrections · one original=replacement per line", 1800)
            TextButton(onClick = { version++ }) { Text("Apply to all local reading copies") }
        }
    }
}

private fun direction(label: String?) =
    when (label) {
        "RTL" -> androidx.compose.ui.text.style.TextDirection.Rtl
        "LTR" -> androidx.compose.ui.text.style.TextDirection.Ltr
        else -> androidx.compose.ui.text.style.TextDirection.Content
    }

@Composable
private fun CaptionEditor(
    id: String,
    all: List<Workflows.Cue>,
    pos: Int,
    version: Int,
    refresh: () -> Unit,
) {
    val p = Workflows.local
    val current = all[pos]
    DText("Continuous thought · " + CaptionTools.join(all, pos))
    val marks = field("drift.$id", "Two pairs of seconds · source=translation, one per line", 80)
    val times = CaptionTools.anchors(marks)
    if (times.size == 2 && (times[1].first <= times[0].first || times[1].second <= times[0].second))
        DText("Both times must increase. Using unadjusted times.")
    val translated = field("secondTrack.$id", "Second track · [0:15] text on each line", 20000)
    val other = remember(translated) { Workflows.cues(translated) }
    val second = CaptionTools.align(current.sec, times)
    val line = remember(other, second) { CaptionTools.nearest(other, second) }
    for ((k, label) in
        listOf("sourceDir" to "Source direction", "otherDir" to "Translation direction")) {
        DText(label)
        val direction = remember(version) { p.getString("$k.$id", "Auto").orEmpty() }
        Choices(listOf("Auto", "LTR", "RTL"), direction) {
            p.edit().putString("$k.$id", it).apply()
            refresh()
        }
    }
    if (line != null)
        Text(
            "${Time.clock(second)} → ${Time.clock(line.sec)}\n${line.text}",
            style =
                MaterialTheme.typography.bodyLarge.copy(
                    textDirection = direction(p.getString("otherDir.$id", "Auto"))
                ),
        )
    else if (current.sec < 0)
        DText("This source has no time codes. Use Language for line-by-line translation.")
    val visual = field("visual.$id.$pos", "On-screen values and units")
    if (CaptionTools.suspect(current.text, visual))
        DText(
            "Numbers differ between the caption and the visual. Check the units and decimal point."
        )
    field("demo.$id.$pos", "Describe the nonverbal demonstration")
    val replayed =
        remember(all) { all.filter { it.sec >= 0 && p.getInt("replay.$id.${it.sec}", 0) >= 2 } }
    if (replayed.isNotEmpty()) {
        DText("Words from passages replayed at least twice")
        val choices = replayed.flatMap { CreatorFeed.keywords(it.text) }.distinct().take(30)
        var word by rememberSaveable { mutableStateOf("") }
        Choices(choices, word) { word = it }
        if (word.isNotBlank()) field("pronounce.$word", "Pronunciation note · $word")
    }
}

@Composable
private fun PassageTimeline(id: String, all: List<Workflows.Cue>, pos: Int, go: (Int) -> Unit) {
    val p = Workflows.local
    var rev by remember { mutableIntStateOf(0) }
    val understood =
        remember(rev, all) {
            p.getStringSet("understood.$id", emptySet())
                .orEmpty()
                .mapNotNull { it.toIntOrNull() }
                .filter { it in all.indices }
                .toSet()
        }
    val tint = MaterialTheme.colorScheme.primary
    val faint = MaterialTheme.colorScheme.surfaceVariant
    val cursor = MaterialTheme.colorScheme.tertiary
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        drawRect(faint)
        val w = size.width / all.size
        understood.forEach { i ->
            drawRect(
                tint,
                androidx.compose.ui.geometry.Offset(i * w, 0f),
                androidx.compose.ui.geometry.Size(w.coerceAtLeast(1f), size.height),
            )
        }
        drawRect(
            cursor,
            androidx.compose.ui.geometry.Offset(pos * w, 0f),
            androidx.compose.ui.geometry.Size(w.coerceAtLeast(3f), size.height),
        )
    }
    DText("${understood.size} of ${all.size} passages understood")
    SelectChip("I understand this passage", pos in understood) {
        val next = if (pos in understood) understood - pos else understood + pos
        p.edit().putStringSet("understood.$id", next.map { it.toString() }.toSet()).apply()
        rev++
    }
    val total =
        Dial("steps.$id", "Practical steps · 0 hides counter", p.getInt("steps.$id", 0), 0, 50) { n
            ->
            p.edit()
                .putInt("steps.$id", n)
                .putInt("stepCount.$id", minOf(n, p.getInt("stepCount.$id", 0)))
                .apply()
        }
    if (total > 0) DText("Open Compare during playback to tick off the practical steps.")
    val breaks = remember(all) { CaptionTools.stops(all) }
    val start = breaks.lastOrNull { it <= pos } ?: 0
    var amount by rememberSaveable { mutableIntStateOf(10) }
    field("chapter.$id.$start", "Personal chapter heading or corrected start")
    DText("Sections from timing gaps and transitions")
    breaks.take(amount).forEachIndexed { i, at ->
        val line = all[at]
        val label = p.getString("chapter.$id.$at", "").orEmpty().ifBlank { line.text.take(60) }
        DLink("${i+1} · $label", if (line.sec < 0) "Passage ${at+1}" else Time.clock(line.sec)) {
            go(at)
        }
    }
    if (breaks.size > amount) TextButton(onClick = { amount += 10 }) { Text("More sections") }
}
