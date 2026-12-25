@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Column
import androidx.compose.ui.Alignment
import kotlinx.coroutines.*

@Composable
internal fun StudyCards(content: @Composable (List<Card>) -> Unit) {
    val cards by produceState<List<Card>?>(null) {
        value = withContext(Dispatchers.IO) {
            val exams = Exams.coming().filter { it.daysLeft(Time.todayDate()) <= 7 }
            Discovery.rank(App.db.cards().all(), exams.flatMap { it.notes }.toSet(), Time.now())
        }
    }
    cards?.let { content(it) } ?: DText("Finding your cards…")
}

@Composable
internal fun Knowledge(id: String, open: (String) -> Unit) {
    if (id == "search") { KnowledgeSearch(open); return }
    StudyCards { cards ->
        when (id) {
            "gaps" -> Gaps(cards, open)
            "history" -> History(cards)
            "confusion" -> {
                val weak = cards.filter { it.lapses >= 2 }.sortedByDescending { it.lapses }
                if (weak.isEmpty()) DLink("No repeated misses yet", "Try a short round") { open("discover/start") }
                else {
                    DText("These cards slipped at least twice. Learn the answer in pieces, then try again.")
                    var index by remember { mutableIntStateOf(0) }
                    val c = weak[index]
                    val answer = Hard.answer(c)
                    val pieces = Discovery.chunks(answer, 100)
                    key(c.id) {
                        var n by remember { mutableIntStateOf(1) }
                        var testing by remember { mutableStateOf(false) }
                        if (testing) {
                            QuickRound(listOf(c), id)
                            GhostButton("Review the explanation") { testing = false }
                        } else {
                            AppCard {
                                Text("${c.lapses} misses · ${index + 1} of ${weak.size}", color = extra.muted)
                                Text(c.front, style = MaterialTheme.typography.titleLarge)
                                pieces.take(n).forEach { Text(it, Modifier.padding(top = 10.dp)) }
                                if (n < pieces.size) GhostButton("Next piece") { n++ }
                                else if (c.explain.isNotBlank()) DText(c.explain)
                            }
                            AskOnce("Teach this more simply", "Explain in plain words with an analogy and a check question. ${c.front.take(800)} Answer: ${answer.take(1600)}")
                            val hints = remember(c) { Recall.builtIn(answer.take(3000)).take(3) }
                            hints.forEach { hint ->
                                var reveal by remember { mutableStateOf(false) }
                                DLink(hint.front, if (reveal) hint.back else "Show the missing part") { reveal = !reveal }
                            }
                            BigButton("Hide lesson and try again") { testing = true }
                        }
                        if (weak.size > 1) GhostButton("Next missed card") { index = (index + 1) % weak.size }
                    }
                }
            }
            else -> {
                if (cards.isEmpty()) {
                    DText("Your first study round uses illustrated lessons. Saved cards come first next time.")
                    DiscoveryFeedRound(open)
                    GhostButton("Try five questions") { open("discover/feed") }
                } else StudyNow(cards, open)
            }
        }
    }
}

@Composable
private fun StudyNow(cards: List<Card>, open: (String) -> Unit) {
    val today = Time.dayOf(rememberNow(30_000))
    val byId = remember(cards) { cards.associateBy { it.id } }
    val exams = remember(today) { Exams.coming().filter { it.daysLeft(Time.todayDate()) <= 7 } }
    var round by remember(today, cards) {
        val saved = QuickStudy.read(Trail.get(QuickStudy.KEY), today)?.reconcile(byId.keys)
        val preferred = Trail.get("studyMinutes").toIntOrNull() ?: 5
        val budget = Discovery.morningMinutes() ?: 15
        mutableStateOf(saved ?: QuickStudy.plan(today, cards, minOf(preferred, budget)))
    }
    var show by remember(round) { mutableStateOf(false) }
    var awarded by remember(today) { mutableStateOf(false) }
    val first = remember(today, round.retry, cards) {
        if (round.retry) QuickStudy.read(Trail.get(QuickStudy.FIRST), today)?.reconcile(byId.keys) else null
    }
    fun update(next: QuickStudy) {
        if (next.retry && !round.retry) Trail.set(QuickStudy.FIRST, round.encode())
        if (!next.retry && round.retry) Trail.set(QuickStudy.FIRST, "")
        round = next
        Trail.set(QuickStudy.KEY, next.encode())
    }
    if (round.finished) {
        ScoreRing(round.right, round.ids.size, if (round.retry) "Retry complete" else "Round complete")
        if (first != null) DText("First try · ${first.right} of ${first.ids.size} recalled")
        if (awarded) Pill("+3 XP today", color = tone.Mint)
        val misses = round.missed
        if (misses.isNotEmpty()) {
            DText("Practise just the cards you missed. Your review dates stay the same.")
            BigButton("Retry missed (${misses.size})") { awarded = false; update(round.redo()) }
        }
        GhostButton("Start another round") {
            awarded = false
            update(QuickStudy.plan(today, cards, round.minutes, first ?: round))
        }
        GhostButton("Try the illustrated feed") { open("discover/feed") }
        return
    }
    val c = byId.getValue(round.ids[round.done])
    val exam = exams.firstOrNull { c.videoId in it.notes }
    val why = when {
        round.retry -> "Missed last round"
        exam != null -> "${exam.title} · ${exam.date}"
        c.state != 0 && c.due <= Time.now() -> "Due for review"
        c.lapses >= 2 -> "Missed ${c.lapses} times"
        c.state == 0 -> "New card"
        else -> "Extra practice"
    }
    if (round.done == 0 && !round.retry) {
        IntSlider("Available time", round.minutes, 1..15, format = { "$it min" }) {
            if (it != round.minutes) {
                Trail.set("studyMinutes",it.toString())
                update(QuickStudy.plan(today, cards, it))
            }
        }
        DText("Up to two cards per minute. Upcoming exams and due cards come first.")
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Card ${round.done+1} of ${round.ids.size}",Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text("${round.right} recalled",color = extra.muted)
    }
    Bar(round.done.toFloat() / round.ids.size)
    AppCard(Modifier.fillMaxWidth()) {
        Text(why, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        Text(c.front, Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleLarge)
        if (show) {
            Text(Hard.answer(c),style = MaterialTheme.typography.titleMedium)
            if (c.explain.isNotBlank()) DText(c.explain)
        }
    }
    fun mark(got: Boolean) {
        val next = round.answer(c.id, got)
        if (next == round) return
        update(next)
        if (next.finished && !next.retry) awarded = Trail.finish("start")
    }
    if (show) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton("Missed", Modifier.weight(1f)) { mark(false) }
        BigButton("Got it", Modifier.weight(1f)) { mark(true) }
    } else BigButton("Reveal answer") { show = true }
    DText("Progress saves for today. Practice leaves your review schedule unchanged.")
    if (round.done > 0 || round.retry) GhostButton("Restart with a new mix") {
        update(QuickStudy.plan(today, cards, round.minutes, first ?: round))
    }
}

@Composable
internal fun ScoreRing(right: Int, total: Int, title: String) {
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Ring(right.toFloat()/total.coerceAtLeast(1), Modifier.size(94.dp), color = tone.Mint, stroke = 8.dp) {
                Text("$right / $total", style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(if (right == total) "All correct" else "${total - right} to practise", color = extra.muted)
            }
        }
    }
}

@Composable
private fun QuickRound(cards: List<Card>, id: String) {
    var at by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(0) }
    var show by remember { mutableStateOf(false) }
    var xp by remember { mutableStateOf(false) }
    val c = cards.getOrNull(at)
    if (c == null) {
        Text("$right of ${cards.size} recalled" + if (xp) "  ·  +3 XP" else "", style = MaterialTheme.typography.titleLarge)
        return
    }
    Bar(at.toFloat() / cards.size)
    AppCard(Modifier.fillMaxWidth()) {
        Text("Practice  ·  ${at + 1} of ${cards.size}", color = extra.muted)
        Text(c.front, Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleLarge)
        if (show) {
            Text(Hard.answer(c))
            if (c.explain.isNotBlank()) DText(c.explain)
        }
    }
    fun mark(got: Boolean) {
        if (got) right++
        at++
        show = false
        if (at == cards.size) xp = Trail.finish(id)
    }
    if (show) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GhostButton("Missed", Modifier.weight(1f)) { mark(false) }
        BigButton("Got it", Modifier.weight(1f)) { mark(true) }
    } else BigButton("Reveal answer") { show = true }
    DText("Extra practice leaves your review schedule unchanged.")
}

@Composable
internal fun ImportText(accept: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            status = "Reading…"
            try {
                val text = withContext(Dispatchers.IO) {
                    val resolver = ctx.contentResolver
                    if (resolver.getType(uri) == "application/pdf") Notes.fromPdf(ctx, uri).text
                    else resolver.openInputStream(uri)?.bufferedReader()?.use {
                        val buffer = CharArray(120001)
                        var n = 0
                        while (n < buffer.size) {
                            val read = it.read(buffer, n, buffer.size - n)
                            if (read <= 0) break
                            n += read
                        }
                        String(buffer, 0, n)
                    }.orEmpty()
                }
                require(text.isNotBlank())
                accept(text.take(120000))
                status = if (text.length > 120000) "Using the first 120,000 characters." else "Imported ${text.length} characters."
            } catch (e: Exception) { status = "Couldn’t read this document. Try pasting the text." }
        }
    }
    GhostButton("Import PDF or text") { picker.launch(arrayOf("application/pdf","text/plain")) }
    if (status.isNotBlank()) DText(status)
}

@Composable
private fun Gaps(cards: List<Card>, open: (String) -> Unit) {
    var syllabus by remember { mutableStateOf(Trail.get("syllabus")) }
    ImportText { syllabus = it }
    DField("One topic per line", syllabus, 120000) { syllabus = it }
    DText("Checks the first 100 topics by keyword. A match counts as strong when every matching card has at least 21 days of stability.")
    BigButton("Check and save topics") { Trail.set("syllabus", syllabus.lineSequence().map { it.trim().take(160) }.filter { it.isNotEmpty() }.distinct().take(100).joinToString("\n")) }
    val topics = watch { Trail.get("syllabus") }
    val results by produceState(emptyList<Pair<String,List<Card>>>(), topics, cards) {
        value = withContext(Dispatchers.Default) {
            val bank = cards.map { it to Find.plain(it.front + " " + Hard.answer(it)) }
            topics.lines().filter { it.isNotBlank() }.map { topic ->
                val words = Find.words(topic)
                topic to bank.filter { (_, body) -> words.all { it in body } }.map { it.first }
            }.sortedBy { it.second.size }
        }
    }
    results.forEach { (topic, matches) ->
        val weak = matches.minByOrNull { it.stability }
        DLink(topic, when {
            weak == null -> "No matching cards · create one"
            matches.all { it.state == 2 && it.stability >= 21 } -> "Strong · ${matches.size} cards"
            else -> "Needs practice · ${matches.size} cards"
        }) { open(if (weak == null) "newcard" else "card/${weak.id}") }
    }
    if (topics.isNotEmpty()) GhostButton("Forget topics") { Trail.set("syllabus",""); syllabus = "" }
}

@Composable
private fun History(cards: List<Card>) {
    var months by remember { mutableIntStateOf(6) }
    Choices(listOf("1","3","6","12"), months.toString()) { months = it.toInt() }
    val date = Time.todayDate().minusMonths(months.toLong())
    val days by remember(date) { App.db.days().since(date.minusDays(27).toString()) }.collectAsState(emptyList())
    fun score(until: java.time.LocalDate): String {
        val window = days.filter { it.day >= until.minusDays(27).toString() && it.day <= until.toString() }
        val n = window.sumOf { it.reviews }
        return if (n == 0) "No reviews" else "${100L * window.sumOf { it.reviewsRight } / n}% recalled · $n reviews"
    }
    DText("Months back · comparing 28 days ending on each date")
    AppCard(Modifier.fillMaxWidth()) {
        Text("$date   ${score(date)}")
        Text("Today   ${score(Time.todayDate())}")
    }
    key(months) {
        val old = cards.filter { Time.dayOf(it.createdAt) <= date.toString() }.take(10)
        if (old.isEmpty()) DText("No saved cards from that far back.") else QuickRound(old, "history")
    }
}

private data class Source(val title: String, val text: String, val link: String)

@Composable
private fun KnowledgeSearch(open: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    DField("Ask about your library", query) { query = it }
    val sources by produceState<List<Source>?>(null) {
        value = withContext(Dispatchers.IO) {
            buildList {
                App.db.videos().doneNow().forEach { v ->
                    add(Source(v.title, listOf(v.summary,v.takeaways,v.notes,v.explainText).joinToString(" "), "video/${android.net.Uri.encode(v.id)}"))
                }
                App.db.cards().all().forEach { add(Source(it.front, Hard.answer(it) + " " + it.explain, "card/${it.id}")) }
                com.lockedin.morning.core.CastMaker.all(ctx).filter { it.story.isEmpty() }.forEach { e ->
                    add(Source(e.title, com.lockedin.morning.core.CastMaker.turns(ctx, e.id).joinToString(" ") { it.text }, "podcast/${e.id}"))
                }
            }
        }
    }
    if (sources == null) { DText("Indexing your library on this phone…"); return }
    if (query.isBlank()) { DText("Search ${sources?.size} sources. Tap any result to open the original."); return }
    val hits by produceState(emptyList<Source>(), query, sources) {
        value = emptyList()
        delay(180)
        value = withContext(Dispatchers.Default) {
            sources.orEmpty().asSequence().filter { Discovery.matches(query, it.title + " " + it.text) }
                .take(25).map { it.copy(text = Find.snippet(it.text, query, 260)) }.toList()
        }
    }
    if (hits.isEmpty()) DText("No matches. Try fewer keywords.") else {
        val evidence = hits.take(5).mapIndexed { i, s -> "[${i+1}] ${s.title.take(140)} ${s.text}" }.joinToString("\n")
        key(query, evidence) { AskOnce("Answer with sources", "Answer only from the excerpts. Cite [numbers]. Say if evidence is missing. Question: $query\n$evidence", evidence) }
        hits.forEachIndexed { i, s -> DLink("[${i+1}] ${s.title}", s.text) { open(s.link) } }
    }
}
