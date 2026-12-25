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
import kotlinx.coroutines.*
import com.lockedin.morning.core.Reader
@Composable
internal fun AudioLab(id: String, open: (String) -> Unit) {
    when (id) {
        "book" -> BookPlayer()
        "radio" -> Radio()
        else -> Commands(open)
    }
}

private data class Segment(val name: String, val words: String, val rest: Long = 250L)

@Composable
private fun Radio() {
    var mix by remember { mutableIntStateOf(0) }
    val queue by produceState<List<Segment>>(emptyList(),mix) {
        value = withContext(Dispatchers.IO) {
            val random = java.util.Random(Time.todayDate().toEpochDay() + mix)
            val updates = try { Brief.lines(Brief.facts()).map { it.text } } catch (_: Exception) { emptyList() }
            val lessons = App.db.videos().doneNow().filter { it.takeaways.isNotBlank() || it.summary.isNotBlank() }.shuffled(random)
            val cards = App.db.cards().dueReviews(Time.now(),12).ifEmpty { App.db.cards().newCards(12) }
            val facts = Toons.all().shuffled(random)
            buildList {
                repeat(12) { i ->
                    updates.getOrNull(i)?.let { add(Segment("Today",it)) }
                    lessons.getOrNull(i)?.let { add(Segment(it.title,it.takeaways.ifBlank { it.summary }.take(600))) }
                    val l = facts[i % facts.size]
                    add(Segment(l.title, l.points.firstOrNull() ?: l.about))
                    val c = cards.getOrNull(i)
                    val q = l.questions.first()
                    add(Segment("Recall", c?.front ?: q.q, 4000))
                    add(Segment("Answer", c?.let(Hard::answer) ?: q.options[q.answer]))
                }
            }
        }
    }
    DText("A mix of your briefing, saved lessons, quick facts and questions. Listen in private. Pauses when you leave this page.")
    if (queue.isNotEmpty()) key(queue) { Player(queue, null) }
    GhostButton("Shuffle mix") { mix++ }
}

@Composable
private fun BookPlayer() {
    var text by remember { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    if (!reading) {
        ImportText { text = it }
        DField("Paste your document",text,120000) { text = it }
        DText("Chapters and revision questions are made locally. Reopen the same document to return to saved places. The document itself isn’t saved.")
        BigButton("Create chapters", enabled = text.isNotBlank()) { reading = true }
    } else {
        val key = remember(text) { "book.${text.length}.${text.hashCode()}" }
        val chapters = remember(text) { Discovery.chunks(text).mapIndexed { i, s -> Segment("Chapter ${i+1}",s) } }
        Player(chapters,key)
        GhostButton("Change document") { reading = false }
    }
}

@Composable
private fun Player(parts: List<Segment>, book: String?) {
    val ctx = LocalContext.current
    val reader = remember { Reader(ctx) }
    var n by remember { mutableIntStateOf(if (book == null) 0 else Trail.get("$book.at").toIntOrNull()?.coerceIn(parts.indices) ?: 0) }
    var playing by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    var complete by remember { mutableStateOf(false) }
    var repeatMix by remember { mutableStateOf(false) }
    val part = parts[n]
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _,e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) { playing = false; reader.stop() }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); reader.close() }
    }
    LaunchedEffect(n,playing) {
        if (book != null) Trail.set("$book.at",n.toString())
        if (!playing) { reader.stop(); return@LaunchedEffect }
        problem = ""
        val done = CompletableDeferred<Reader.End>()
        reader.say(part.words) { done.complete(it) }
        parts.getOrNull(n+1)?.let { reader.soon(it.words) }
        if (done.await() != Reader.End.DONE) {
            playing = false; problem = "Couldn’t read this part. Check Settings → Voice."
        } else {
            delay(part.rest)
            if (n < parts.lastIndex) n++ else {
                Trail.finish(if (book == null) "radio" else "book")
                if (repeatMix) n = 0 else { playing = false; complete = true }
            }
        }
    }
    fun jump(to: Int) { complete = false; n = to.coerceIn(parts.indices) }
    Text("${part.name}   ·   ${n+1} / ${parts.size}", style = MaterialTheme.typography.titleMedium)
    Bar((n+1f)/parts.size)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GhostButton("Back",Modifier.weight(1f)) { jump(n-1) }
        BigButton(if (playing) "Pause" else if (complete) "Replay" else "Play",Modifier.weight(1f)) {
            if (complete) jump(0)
            playing = !playing
        }
        GhostButton("Next",Modifier.weight(1f)) { jump(n+1) }
    }
    if (problem.isNotEmpty()) DText(problem)
    if (book == null) SwitchRow("Repeat continuously", repeatMix) { repeatMix = it }
    AppCard(Modifier.fillMaxWidth()) { Text(part.words) }
    if (book != null) {
        val marks = watch { Trail.items(book) }
        val here = n.toString()
        GhostButton(if (here in marks) "Remove bookmark" else "Bookmark chapter") {
            if (here in marks) Trail.set(book, (marks - here).joinToString("|")) else Trail.add(book, here,30)
        }
        Choices(marks.map { ((it.toIntOrNull() ?: 0)+1).toString() }, (n+1).toString()) { jump(it.toInt()-1) }
        if (parts.size > 1) IntSlider("Chapter",n+1,1..parts.size) { jump(it-1) }
        key(n) {
            val questions = remember { Recall.builtIn(part.words) }
            var show by remember { mutableStateOf(false) }
            GhostButton(if (show) "Hide questions" else "Review chapter") { playing = false; show = !show }
            if (show) {
                if (questions.isEmpty()) DText("What was the main point? Give an example from this chapter.")
                questions.take(4).forEach { q ->
                    var reveal by remember { mutableStateOf(false) }
                    DLink(q.front,if (reveal) q.back else "Reveal answer") { reveal = !reveal }
                }
            }
        }
    }
}

private data class SpokenCard(val title: String, val front: String, val back: String, val detail: String)

@Composable
private fun Commands(open: (String) -> Unit) {
    val lessons = allToons()
    if (lessons.isEmpty()) return
    StudyCards { cards ->
        var source by remember { mutableStateOf(if (cards.isEmpty()) "Explainers" else "My cards") }
        if (cards.isNotEmpty()) Choices(listOf("My cards", "Explainers"),source) { source = it }
        val deck = remember(source, lessons, cards) {
            if (source == "My cards") cards.take(50).mapIndexed { i, c ->
                SpokenCard("My cards · ${i+1}", c.front, Hard.answer(c), c.explain)
            } else lessons.flatMap { l -> l.cards.map { SpokenCard(l.title, it.front, it.back, l.points.joinToString(" ")) } }
        }
        if (deck.isNotEmpty()) key(source) { CommandRound(deck, source == "My cards", open) }
    }
}

@Composable
private fun CommandRound(deck: List<SpokenCard>, own: Boolean, open: (String) -> Unit) {
    val voice = rememberSpeaker()
    var index by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(false) }
    var turn by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val card = deck[index]
    var saving by remember { mutableStateOf(false) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _,e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { active = false; voice.stop(); voice.hush() }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    fun runCommand(raw: String) {
        message = raw
        when (Discovery.command(raw)) {
            "stop" -> { active = false; voice.hush(); voice.stop() }
            "repeat" -> voice.say(card.front,"en-GB")
            "answer" -> voice.say(card.back,"en-GB")
            "next" -> {
                index = (index+1) % deck.size
                voice.say(deck[index].front,"en-GB")
            }
            "explain" -> voice.say("${card.back}. ${card.detail.ifBlank { "No extra explanation on this card." }}","en-GB")
            "save" -> if (!saving) scope.launch {
                saving = true
                try {
                    val existing = own || App.db.cards().ofVideos(listOf(Mine.id(null))).any { it.front == card.front && it.back == card.back }
                    if (!existing) Mine.add(null,listOf(Mine.QA(card.front,card.back)))
                    message = if (existing) "Already in your cards" else "Card saved"
                    if (active) voice.say(message,"en-GB")
                } finally { saving = false }
            }
            else -> { active = false; message = "Didn’t recognise “$raw”. Tap to try again." }
        }
        turn++
    }
    val request = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) { voice.problem = ""; active = true; runCommand("repeat") } else message = "Allow the microphone for hands-free study."
    }
    LaunchedEffect(active,turn,voice.listening,voice.saying,voice.problem) {
        if (active && voice.problem.isNotEmpty()) active = false
        if (active && !voice.listening && !voice.saying) {
            delay(450)
            voice.listen("en-GB") { runCommand(it.firstOrNull().orEmpty()) }
        }
    }
    Text(card.title, style = MaterialTheme.typography.titleLarge)
    Text(card.front)
    DText("After each prompt the microphone listens for one command and reopens after the response. Android speech recognition may send speech off your phone. Say Stop or leave to end.")
    BigButton(if (active) "Stop listening" else "Start hands-free", enabled = voice.canHear) {
        if (active) runCommand("stop") else request.launch(android.Manifest.permission.RECORD_AUDIO)
    }
    if (voice.listening) Text("Listening…")
    if (voice.problem.isNotEmpty()) DText(voice.problem)
    if (message.isNotEmpty()) DText(message)
    Choices(listOf("Repeat","Answer","Next question","Explain that","Make a card","Stop"),"") { voice.stop(); runCommand(it) }
    GhostButton("Open cards") { runCommand("stop"); open("cards") }
}
