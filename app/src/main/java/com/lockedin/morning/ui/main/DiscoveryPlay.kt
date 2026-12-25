@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lockedin.morning.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import kotlinx.coroutines.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
private fun Toon.Lesson.dailyQuestion(day: Long) = questions[Math.floorMod(day.toInt() + id.hashCode(),questions.size)]

@Composable
internal fun DiscoveryFeed(back: () -> Unit, open: (String) -> Unit) = GrowPage("Three-minute feed", back) { pad ->
    val all = allToons()
    val date = Time.dayOf(rememberNow(30_000))
    val day = java.time.LocalDate.parse(date).toEpochDay()
    val daily = remember(all, day) {
        all.filter { it.questions.isNotEmpty() }.shuffled(java.util.Random(day)).take(FeedRound.SIZE)
    }
    if (daily.isEmpty()) return@GrowPage
    // A changed prompt or option order invalidates only that question's old pick.
    val keys = remember(daily, day) { daily.map { lesson ->
        val q = lesson.dailyQuestion(day)
        "${lesson.id}.${listOf(q.q, q.options, q.answer).hashCode()}"
    } }
    val ctx = LocalContext.current
    var original by remember(date, keys) {
        mutableStateOf(FeedRound.read(Trail.get(FeedRound.KEY), date).forQuestions(keys))
    }
    val missed = original.mistakes(keys, daily.map { it.dailyQuestion(day).answer })
    var retry by remember(date, keys) { mutableStateOf(false) }
    val retrying = retry && missed.isNotEmpty()
    val order = if (retrying) missed else daily.indices.toList()
    val activeKeys = order.map(keys::get)
    var second by remember(date, keys) {
        mutableStateOf(FeedRound.read(Trail.get(FeedRound.RETRY), date).forQuestions(missed.map(keys::get)))
    }
    val round = if (retrying) second else original
    val scope = rememberCoroutineScope()
    key(date, retrying) {
        val pager = rememberPagerState(initialPage = round.next(activeKeys)) { order.size + 1 }
        VerticalPager(pager, Modifier.padding(pad).fillMaxSize()) { i ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
                if (i == order.size) {
                    val wrong = round.mistakes(activeKeys, order.map { daily[it].dailyQuestion(day).answer })
                    val total = round.answers.size
                    if (total < order.size) {
                        Text("$total of ${order.size} answered", style = MaterialTheme.typography.headlineMedium)
                        GhostButton("Try a skipped question") { scope.launch { pager.scrollToPage(round.next(activeKeys)) } }
                    } else {
                        ScoreRing(total - wrong.size, total, if (retrying) "Retry complete" else "Today’s five")
                        if (retrying) {
                            DText("First try · ${daily.size - missed.size} of ${daily.size} correct")
                            GhostButton("See first results") { retry = false }
                        } else {
                            DText("The next set arrives tomorrow.")
                            if (missed.isNotEmpty()) {
                                val resume = second.answers.size in 1 until missed.size
                                BigButton(if (resume) "Continue retry" else "Retry missed (${missed.size})") {
                                    if (!resume) {
                                        second = FeedRound(date)
                                        Trail.set(FeedRound.RETRY, "")
                                    }
                                    retry = true
                                }
                            }
                        }
                    }
                    GhostButton("Done", onClick = back)
                    return@Column
                }
                val l = daily[order[i]]
                val id = activeKeys[i]
                val topic = if (retrying) "Retry" else l.group
                Text("$topic   /   ${i + 1} of ${order.size}    ↑ Swipe", color = extra.muted)
                ToonPicture(l, Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(20.dp)))
                Text(l.title, style = MaterialTheme.typography.headlineSmall)
                DText(l.about)
                QuizChoices(l.dailyQuestion(day), round.answers[id]) { a ->
                    if (retrying) {
                        second = second.select(id, a)
                        Trail.set(FeedRound.RETRY, second.encode())
                    } else {
                        original = original.select(id, a)
                        Trail.set(FeedRound.KEY, original.encode())
                        if (original.answers.size == daily.size && Trail.finish("feed", 5)) {
                            android.widget.Toast.makeText(ctx, "+5 XP", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                BigButton(if (i == order.lastIndex) "Finish" else "Next") {
                    scope.launch { pager.animateScrollToPage(i + 1) }
                }
                if (id in round.answers) GhostButton("Watch the full lesson") { open("explainer/${l.id}") }
            }
        }
    }
}

@Composable
internal fun DiscoveryFeedRound(open: (String) -> Unit) {
    val all = allToons()
    val lesson = remember(all) { Discovery.mystery(all, Toons.seen(), Time.todayDate().toEpochDay()) } ?: return
    ToonPicture(lesson, Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(20.dp)))
    Text(lesson.title, style = MaterialTheme.typography.titleLarge)
    DText(lesson.about)
    lesson.questions.firstOrNull()?.let { q ->
        var picked by remember { mutableStateOf<Int?>(null) }
        QuizChoices(q, picked) { picked = it; if (it == q.answer) Trail.finish("mystery") }
    }
    BigButton("Watch the lesson") { open("explainer/${lesson.id}") }
}

@Composable
internal fun QuizChoices(q: Ai.Mcq, pick: Int?, choose: (Int) -> Unit) {
    com.lockedin.morning.ui.ease.QuestionText(q.q)
    q.options.forEachIndexed { i, option ->
        val correct = pick != null && i == q.answer
        val prefix = when { correct -> "✓  "; pick == i -> "✕  "; else -> "" }
        Text(prefix + option, Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(when { correct -> tone.Mint.copy(alpha = .24f); pick == i -> tone.Rose.copy(alpha = .24f); else -> extra.card })
            .clickable(enabled = pick == null) { if (com.lockedin.morning.learn.ease.Ease.tap()) { com.lockedin.morning.core.Cue.play(if (i == q.answer) "Right answer" else "Wrong answer"); choose(i) } }.padding(14.dp))
    }
    if (pick != null) com.lockedin.morning.ui.ease.AfterAnswer { DText(q.explain) }
}

private val projects = mapOf(
    "percent" to "Find two shop prices. Work out a 15% discount for each and explain which saves more.",
    "foodchain" to "Draw a local food chain with three organisms. Label where the energy comes from.",
    "angles" to "Sketch a doorway and two nearby objects. Label one acute, one right and one obtuse angle.",
    "moon" to "Sketch tonight’s moon, predict tomorrow’s shape and compare the two on your next visit.",
    "graph" to "Count the objects of three colours in your room. Draw a bar chart and explain the biggest difference.",
    "water" to "Find condensation on a cold glass. Draw the journey of one of those drops."
)

private data class Stop(val line: Int, val prompt: String, val result: String)
private val stops = mapOf(
    "circuit" to Stop(2, "What will happen to the bulb if one wire comes loose?", "A break stops current flowing around the loop. The bulb goes dark."),
    "water" to Stop(2, "What happens as rising water vapour cools?", "Vapour can condense into tiny droplets, forming a cloud."),
    "energy" to Stop(2, "Where will the car move fastest on a downhill track?", "Near the bottom, much of its gravitational potential energy has become motion."),
    "eclipse" to Stop(2, "What would you see from inside the Moon’s darkest shadow?", "The Moon covers the Sun’s bright disc during a total solar eclipse."),
    "sound" to Stop(2, "Would you hear the vibration across a vacuum?", "No. Sound requires particles to carry the disturbance.")
)

@Composable
private fun Film(all: List<Toon.Lesson>) {
    val list = all.filter { it.id in stops }
    var selected by remember { mutableIntStateOf(0) }
    Choices(list.map { it.title }, list[selected].title) { title -> selected = list.indexOfFirst { it.title == title } }
    val l = list[selected]
    key(l.id) {
        val stop = stops.getValue(l.id)
        val clock = remember { ToonClock(listOf(l)).apply { playing = false } }
        var paused by remember { mutableStateOf(false) }
        var answer by remember { mutableStateOf("") }
        var revealed by remember { mutableStateOf(false) }
        val cue = l.says.getOrNull(stop.line)?.at ?: l.ms / 3
        RunClock(clock, true) {
            if (!paused && clock.at >= cue) { paused = true; clock.playing = false; clock.quiet() }
        }
        ToonPicture(l, Modifier.fillMaxWidth().aspectRatio(Toon.W / Toon.H).clip(RoundedCornerShape(20.dp))) { clock.at }
        Bar(clock.at.toFloat() / l.ms)
        if (paused && !revealed) {
            Text(stop.prompt)
            DField("Your prediction", answer) { answer = it }
            BigButton("Compare", enabled = answer.isNotBlank()) { revealed = true }
        } else {
            if (revealed) AppCard { Text("You predicted · $answer"); Text(stop.result) }
            if (clock.over) {
                LaunchedEffect(l.id) { Toons.finished(l); Trail.finish("film") }
                Text("Film complete · saved to your lessons")
            } else {
                DText(l.says[l.step(clock.at)].text)
                BigButton(if (clock.playing) "Pause" else "Play") { clock.playing = !clock.playing; if (!clock.playing) clock.quiet() }
            }
        }
    }
}

@Composable
internal fun Adventure(id: String, open: (String) -> Unit) {
    val all = allToons()
    if (all.isEmpty()) { DText("Loading lessons…"); return }
    val today = Time.todayDate()
    val seed = today.toEpochDay()
    when (id) {
        "mystery" -> DiscoveryFeedRound(open)
        "film" -> Film(all)
        "mission" -> {
            val list = all.filter { it.id in projects }
            var selected by remember { mutableIntStateOf(Math.floorMod(seed.toInt(), list.size)) }
            val l = list[selected]
            val complete = watch { l.id in Trail.items("projects") }
            DLink(l.title, "Watch before you start") { open("explainer/${l.id}") }
            Text(projects.getValue(l.id), style = MaterialTheme.typography.titleLarge)
            var result by remember(l.id) { mutableStateOf("") }
            if (complete) Text("Mission completed ✓") else {
                DField("What did you discover?", result) { result = it }
                BigButton("Complete mission", enabled = result.trim().length >= 8) {
                    Trail.add("projects", l.id)
                    Trail.finish("mission")
                }
                DText("Only completion is saved. Your reflection is private and temporary.")
            }
            GhostButton("Another mission") { selected = (selected + 1) % list.size }
        }
        "tree", "map" -> AtlasOfSkills(all, id == "tree", open)
        else -> Rewards(id, all, open)
    }
}

@Composable
private fun AtlasOfSkills(all: List<Toon.Lesson>, tree: Boolean, open: (String) -> Unit) {
    val groups = all.groupBy { it.group }
    var subject by remember { mutableStateOf(groups.keys.first()) }
    val seen = watch { Toons.seen() }
    val mastered = watch { Trail.items("mastered") }
    val list = groups.getValue(subject)
    val colours = listOf(tone.Gold, tone.Mint, tone.Sky, tone.Iris, tone.Rose)
    var index by remember(subject) { mutableIntStateOf(0) }
    if (!tree) {
        DText("Tap a cluster to explore a subject. Each dot is a lesson. Lit dots show lessons watched or challenges passed.")
        Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF101D39))) {
            groups.entries.forEachIndexed { i, (name, nodes) ->
                val angle = i * 2 * Math.PI / groups.size
                val colour = colours[i % colours.size]
                val dx = kotlin.math.cos(angle).toFloat()
                val dy = kotlin.math.sin(angle).toFloat()
                Canvas(Modifier.fillMaxSize()) {
                    val x = center + Offset(dx * 100.dp.toPx(), dy * 81.dp.toPx())
                    drawLine(colour.copy(alpha = .4f), center, x, 1.dp.toPx())
                    nodes.forEachIndexed { j, node ->
                        val a = j * Math.PI * 2 / nodes.size
                        val pt = x + Offset(kotlin.math.cos(a).toFloat(), kotlin.math.sin(a).toFloat()) * 36.dp.toPx()
                        drawLine(colour.copy(alpha = .4f), x, pt)
                        drawCircle(if (node.id in seen || node.id in mastered) colour else Color(0xFF536381), 4.dp.toPx(), pt)
                    }
                }
                Text(name, Modifier.align(Alignment.Center).offset((dx * 100).dp,(dy * 81).dp)
                    .clip(RoundedCornerShape(16.dp)).background(if (name == subject) colour else Color(0xFF23385D))
                    .clickable { subject = name }.padding(6.dp), color = if (name == subject) Color.Black else Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    Choices(groups.keys.toList(), subject) { subject = it }
    if (tree) {
        DText("Pass each challenge to unlock the next. Later levels need more correct answers. Full lessons are always open.")
        val unlocked = list.takeWhile { it.id in mastered }.size
        list.forEachIndexed { i, l ->
            if (i <= unlocked) DLink("${i+1}. ${l.title}", if (l.id in mastered) "✓ Passed" else "Try challenge") { index = i }
            else DText("🔒  ${i+1}. ${l.title}")
        }
        val l = list[index]
        var run by remember(l.id) { mutableIntStateOf(0) }
        key(l.id, run) {
            val qs = l.questions.take(index + 1)
            var n by remember { mutableIntStateOf(0) }
            var pick by remember { mutableStateOf<Int?>(null) }
            Text(l.title, style = MaterialTheme.typography.titleLarge)
            GhostButton("Learn first") { open("explainer/${l.id}") }
            if (n == qs.size) Text("Challenge cleared ✓") else {
                Text("Question ${n+1} of ${qs.size}")
                QuizChoices(qs[n], pick) { pick = it }
                if (pick != null) {
                    if (pick != qs[n].answer) GhostButton("Try challenge again") { run++ }
                    else BigButton(if (n+1 == qs.size) "Finish level" else "Continue") {
                        n++; pick = null
                        if (n == qs.size) { Trail.add("mastered",l.id); Trail.finish("tree") }
                    }
                }
            }
        }
    } else {
        list.forEach { l -> DLink(l.title, when(l.id) { in mastered -> "Mastered"; in seen -> "Watched"; else -> l.about }) { open("explainer/${l.id}") } }
        SectionTitle("From your library")
        val videos by remember { App.db.videos().done() }.collectAsState(emptyList())
        val library = videos.filterNot { Toons.isToon(it.id) }.groupBy { it.genre.ifBlank { it.channel.ifBlank { "Notes" } } }
        var branch by remember { mutableStateOf("") }
        library.forEach { (name, entries) ->
            DLink(name, "${entries.size} lessons · tap to expand") { branch = if (name == branch) "" else name }
            if (branch == name) entries.take(50).forEach { v -> DLink(v.title, v.summary.take(120)) { open("video/${android.net.Uri.encode(v.id)}") } }
        }
        GhostButton("Search all sources") { open("discover/search") }
    }
}
