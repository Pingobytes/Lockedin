package com.lockedin.morning.ui.pair

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.lockedin.morning.App
import com.lockedin.morning.core.CookAlarms
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.VoiceClip
import com.lockedin.morning.data.Video
import com.lockedin.morning.guard.Dnd
import com.lockedin.morning.learn.CookTimers
import com.lockedin.morning.learn.Timetable
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.learn.kit.Trail
import com.lockedin.morning.learn.pair.Partner
import com.lockedin.morning.learn.pair.Partner.Meet
import com.lockedin.morning.learn.pair.Partner.Plan
import com.lockedin.morning.learn.puzzle.Story
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.puzzle.Verdict
import com.lockedin.morning.ui.theme.BigButton
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun Long.at(): LocalDateTime = Instant.ofEpochMilli(this).atZone(Time.zone()).toLocalDateTime()
private fun LocalDateTime.ms() = atZone(Time.zone()).toInstant().toEpochMilli()
private fun LocalDateTime.say() = "${dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }} $dayOfMonth.$monthValue., ${Time.hhmm(hour * 60 + minute)}"

@Composable
internal fun PartnerDesk() {
    val b = hold(Partner.shelf)
    var tab by rememberSaveable { mutableStateOf("Sessions") }
    val today = Time.todayDate().toEpochDay()
    val due = b.v.later.count { it.due <= today }
    DText("Work with one person. You send codes through your own chat app, and each code holds only what you see before you send it.")
    if (due > 0 && tab != "Check later") Link("$due ${if (due == 1) "thing" else "things"} to check from a partner") { tab = "Check later" }
    Choices(listOf("Sessions", "Ask for a hint", "Voice notes", "Two halves", "Interview", "Check later", "Feedback draft", "Confusing moment", "Big title"), tab) { tab = it }
    when (tab) {
        "Sessions" -> Sessions(b)
        "Ask for a hint" -> Hints(b)
        "Voice notes" -> Voices(b)
        "Two halves" -> Halves()
        "Interview" -> Interview()
        "Check later" -> LaterList(b, today)
        "Feedback draft" -> Drafts(b)
        "Confusing moment" -> Moment()
        else -> BigTitle()
    }
}

@Composable
private fun Sessions(b: Held<Partner.Book>) {
    val ctx = LocalContext.current
    Receive("Code from your partner") { p ->
        val m = Packs.read(p, "meet", Meet.serializer()); val w = Packs.read(p, "word", Partner.Word.serializer())
        when {
            m != null -> if (b.v.plans.any { it.meet.id == m.id }) "You already have this session." else { b.edit { copy(plans = plans + Plan(m, false)) }; null }
            w != null -> if (b.v.plans.none { it.meet.id == w.id }) "This phone does not know the session." else { b.edit { copy(plans = plans.map { if (it.meet.id != w.id) it else if (w.at > 0) it.copy(meet = it.meet.copy(at = w.at), state = 0) else it.copy(other = if (w.happened) 1 else 2) }) }; null }
            else -> "This is a different kind of code."
        }
    }
    b.v.plans.sortedByDescending { it.meet.at }.take(20).forEach { p ->
        key(p.meet.id) {
            CardBox {
                Text(p.meet.question.ifEmpty { "Study session" }, style = MaterialTheme.typography.titleMedium)
                DText("${p.meet.at.at().say()} · ${p.meet.minutes} min" + if (p.own) "" else " · with ${p.meet.host}")
                val task = if (p.own) p.meet.mine else p.meet.yours; val theirs = if (p.own) p.meet.yours else p.meet.mine
                if (task.isNotEmpty()) DText("Your task: $task\nTheir task: $theirs")
                if (p.meet.check > 0) DText("Meet again at ${Time.hhmm(p.meet.check.at().let { it.hour * 60 + it.minute })} and put both parts together.")
                fun put(n: Plan) = b.edit { copy(plans = plans.map { if (it.meet.id == p.meet.id) n else it }) }
                if (p.state == 0) {
                    if (p.own) Send("Send the invitation", "Study invitation") { "Study with me? “${p.meet.question}” · ${p.meet.at.at().say()}, ${p.meet.minutes} min. Open in LockedIn → Partner work:\n" + Packs.wrap("meet", Meet.serializer(), p.meet) }
                    val left = (p.meet.check - Time.now()) / 60_000
                    if (left in 1..600) Link("Remind me at the checkpoint") { CookTimers.add(CookTimers.all(), "Checkpoint", left.toInt().coerceAtLeast(1), Time.now())?.let { l -> CookTimers.save(l); CookAlarms.set(ctx, l.last()) } }
                    Row { Link("It happened") { put(p.copy(state = 1)) }; Link("It did not") { put(p.copy(state = 2)) } }
                    Link("I cannot come. Find a new time") {
                        val plans = b.v.plans.filter { it.state == 0 && it.meet.id != p.meet.id }.map { it.meet.at.at() }
                        Partner.nextSlot(maxOf(p.meet.at.at(), LocalDateTime.now().minusDays(1)), p.meet.minutes, { d -> Timetable.all().filter { it.on(d.dayOfWeek.value - 1) }.map { it.start..it.end } }, plans)?.let { n -> val move = n.ms() - p.meet.at; put(p.copy(meet = p.meet.copy(at = n.ms(), check = if (p.meet.check > 0) p.meet.check + move else 0), state = 3)) }
                    }
                } else if (p.state == 3) {
                    DText("New time: ${p.meet.at.at().say()}. Your timetable is free then. Your partner sees only the new time, not a reason.")
                    Send("Send the new time", "New time") { "New time for our session: ${p.meet.at.at().say()}\n" + Packs.wrap("word", Partner.Word.serializer(), Partner.Word(p.meet.id, at = p.meet.at)) }
                    Link("Keep it") { put(p.copy(state = 0)) }
                } else {
                    DText(if (p.state == 1) "The session happened." else "The session did not happen.")
                    Send("Tell my partner only this", "Session answer") { (if (p.state == 1) "Our session happened." else "Our session did not happen.") + "\n" + Packs.wrap("word", Partner.Word.serializer(), Partner.Word(p.meet.id, p.state == 1)) }
                }
                if (p.other > 0) DText(if (p.other == 1) "Your partner says: it happened." else "Your partner says: it did not happen.")
                Delete(p.meet.id) { b.edit { copy(plans = plans.filter { it.meet.id != p.meet.id }) } }
            }
        }
    }
    Head("Invite somebody")
    var q by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableIntStateOf(1) }
    var hour by rememberSaveable { mutableIntStateOf(17) }
    var min by rememberSaveable { mutableIntStateOf(45) }
    var mine by rememberSaveable { mutableStateOf("") }
    var yours by rememberSaveable { mutableStateOf("") }
    var check by rememberSaveable { mutableIntStateOf(0) }
    DField("The exact question that you want to solve", q, 200) { q = it }
    DField("Your name", name, 30) { name = it }
    Fine("Days from now", days, 0, 14) { days = it }
    Fine("Hour", hour, 6, 22, ":00") { hour = it }
    Fine("Length", min, 10, 180, " min") { min = it }
    DText("If you split the work, write both parts and choose when you meet in between.")
    DField("Your part", mine, 150) { mine = it }
    DField("Your partner’s part", yours, 150) { yours = it }
    if (mine.isNotBlank() && yours.isNotBlank()) Fine("Checkpoint after", check, 0, min, " min") { check = it }
    val at = Time.todayDate().plusDays(days.toLong()).atTime(hour, 0)
    if (at.isBefore(LocalDateTime.now())) DText("This time is in the past.")
    BigButton("Save the session", enabled = q.isNotBlank() && !at.isBefore(LocalDateTime.now())) { val m = Meet(UUID.randomUUID().toString(), name.trim().ifEmpty { "a friend" }, q.trim(), at.ms(), min, mine.trim(), yours.trim(), if (mine.isNotBlank() && yours.isNotBlank() && check > 0) at.ms() + check * 60_000L else 0); b.edit { copy(plans = plans + Plan(m, true)) }; q = ""; mine = ""; yours = "" }
}

@Composable
private fun Hints(b: Held<Partner.Book>) {
    var problem by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableIntStateOf(0) }
    DText("Say how much help you want. Your partner cannot send more than this.")
    DField("Problem", problem, 500) { problem = it }
    DField("What did you try?", tried, 500) { tried = it }
    Choices(Partner.LEVELS, Partner.LEVELS[level]) { level = Partner.LEVELS.indexOf(it) }
    BigButton("Save my request", enabled = problem.isNotBlank()) { b.edit { copy(asks = asks + Partner.HintAsk("me-" + UUID.randomUUID(), problem.trim(), tried.trim(), level)) }; problem = ""; tried = "" }
    Receive("Code: a request or a hint") { p ->
        val a = Packs.read(p, "hintask", Partner.HintAsk.serializer()); val h = Packs.read(p, "hint", Partner.Hint.serializer())
        when {
            a != null && a.level in Partner.LEVELS.indices -> { b.edit { copy(asks = (asks + a.copy(from = "partner")).distinctBy { it.id }) }; null }
            h != null -> { val ask = b.v.asks.find { it.id == h.id && it.from.isEmpty() }; if (ask == null) "This hint belongs to another phone." else if (!Partner.fits(ask, h)) "This hint says more than you asked for. The app did not open it." else { b.edit { copy(hints = (hints + h).distinct()) }; null } }
            else -> "This is a different kind of code."
        }
    }
    b.v.asks.asReversed().forEach { a ->
        key(a.id) {
            CardBox {
                Text(a.problem, style = MaterialTheme.typography.titleMedium)
                DText((if (a.tried.isEmpty()) "" else "Tried: ${a.tried}\n") + "Wanted: ${Partner.LEVELS[a.level].lowercase()}")
                if (a.from.isEmpty()) {
                    Send("Send the request", "Hint request") { "I need ${Partner.LEVELS[a.level].lowercase()} for: ${a.problem}\n" + Packs.wrap("hintask", Partner.HintAsk.serializer(), a) }
                    b.v.hints.filter { it.id == a.id }.forEach { var open by remember { mutableStateOf(false) }; if (open) Text(it.text) else Link("Open the hint: ${Partner.LEVELS[it.level].lowercase()}") { open = true } }
                } else {
                    var t by rememberSaveable { mutableStateOf("") }
                    var l by rememberSaveable { mutableIntStateOf(a.level) }
                    Choices(Partner.LEVELS.take(a.level + 1), Partner.LEVELS[l]) { l = Partner.LEVELS.indexOf(it) }
                    DField("Your hint", t, 800) { t = it }
                    if (t.isNotBlank()) Send("Send the hint", "Hint") { "A hint for “${a.problem.take(60)}”. Open it in LockedIn:\n" + Packs.wrap("hint", Partner.Hint.serializer(), Partner.Hint(a.id, l, t.trim())) }
                }
                Delete(a.id) { b.edit { copy(asks = asks.filter { it.id != a.id }, hints = hints.filter { it.id != a.id }) } }
            }
        }
    }
}

@Composable
private fun Voices(b: Held<Partner.Book>) {
    val ctx = LocalContext.current
    var about by rememberSaveable { mutableStateOf("") }
    var want by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(b.v.voices) { b.v.voices.filter { Partner.expired(it) }.takeIf { it.isNotEmpty() }?.let { l -> l.forEach { VoiceClip.delete(ctx, it.file) }; b.edit { copy(voices = voices - l.toSet(), gone = (gone + l.map { it.id }).distinct().takeLast(200)) } } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        val v = b.v.voices.find { it.id == want }
        if (u != null && v != null) { val data = runCatching { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull(); val n = "voice-in-${v.id}.m4a"; if (data != null && data.size in 29..8_000_000 && VoiceClip.open(ctx, n, data, Base64.getDecoder().decode(v.key))) { b.edit { copy(voices = voices.map { if (it.id == v.id) it.copy(file = n) else it }) }; error = "" } else error = "This file does not belong to this voice note." }
    }
    DText("Each of you records an answer when there is time. When both have finished the exercise, both apps delete the sound. The file in your chat app stays there, but nobody can open it in LockedIn again.")
    DField("Exercise", about, 100) { about = it }
    BigButton("New voice note", enabled = about.isNotBlank()) { val k = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }; b.edit { copy(voices = voices + Partner.Voice(UUID.randomUUID().toString(), Base64.getEncoder().encodeToString(k), about.trim())) }; about = "" }
    Receive("Code of a voice note") { p ->
        val v = Packs.read(p, "voice", Partner.Voice.serializer()); val d = Packs.read(p, "voicedone", Partner.Word.serializer())
        when {
            v != null -> if (v.id in b.v.gone) "This voice note is finished. It does not open again." else if (runCatching { Base64.getDecoder().decode(v.key).size }.getOrNull() != 16) "The code is damaged." else { b.edit { copy(voices = (voices + v.copy(file = "", mine = false, meDone = false, themDone = false)).distinctBy { it.id }) }; null }
            d != null -> if (b.v.voices.none { it.about.isNotEmpty() && d.id == it.id }) "This phone does not know the note." else { b.edit { copy(voices = voices.map { if (it.id == d.id) it.copy(themDone = true) else it }) }; null }
            else -> "This is a different kind of code."
        }
    }
    if (error.isNotEmpty()) DText(error)
    b.v.voices.asReversed().forEach { v ->
        key(v.id) {
            CardBox {
                Text(v.about, style = MaterialTheme.typography.titleMedium)
                if (v.mine) {
                    VoiceBox("Your answer", v.file) { f -> b.edit { copy(voices = voices.map { if (it.id == v.id) it.copy(file = f) else it }) } }
                    if (v.file.isNotEmpty()) {
                        Send("1. Send the code", "Voice note code") { "Voice note for “${v.about}”. Code for LockedIn:\n" + Packs.wrap("voice", Partner.Voice.serializer(), v.copy(file = "")) }
                        Link("2. Send the file") { runCatching { val f = File(File(ctx.cacheDir, "share").apply { mkdirs() }, "voice-${v.id.take(8)}.locked"); f.writeBytes(VoiceClip.seal(ctx, v.file, Base64.getDecoder().decode(v.key))); val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f); ctx.startActivity(Trail.chooser(Intent(Intent.ACTION_SEND).setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Voice note")) }.onFailure { error = "Could not send the file." } }
                    }
                } else if (v.file.isEmpty()) Link("Choose the file that you received") { want = v.id; pick.launch(arrayOf("*/*")) }
                else { val clip = remember { VoiceClip(ctx.applicationContext) }; DisposableEffect(Unit) { onDispose { clip.close() } }; Link("▶ Play") { clip.play(v.file) } }
                Tick("I finished the exercise", v.meDone) { on -> b.edit { copy(voices = voices.map { if (it.id == v.id) it.copy(meDone = on) else it }) } }
                if (v.meDone) Send("Tell my partner", "Voice note finished") { "I finished “${v.about}”.\n" + Packs.wrap("voicedone", Partner.Word.serializer(), Partner.Word(v.id, true)) }
                Delete(v.id) { VoiceClip.delete(ctx, v.file); b.edit { copy(voices = voices.filter { it.id != v.id }) } }
            }
        }
    }
}

@Composable
private fun Halves() {
    var seed by rememberSaveable { mutableIntStateOf(1) }
    var side by rememberSaveable { mutableStateOf("") }
    DText("Both phones use the same number. Each person sees only a part of the facts. Talk to each other, and do not show your screen.")
    Fine("Number", seed, 1, 60) { seed = it; side = "" }
    Choices(listOf("I am A", "I am B"), side) { side = it }
    if (side.isEmpty()) return
    key(seed, side) {
        val l = remember { Story.make(seed) }
        val (a, c) = remember { Partner.halves(l.facts, seed) }
        val mine = (if (side == "I am A") a else c) + if ((seed % 2 == 0) == (side == "I am A")) listOf(l.extra) else emptyList()
        CardBox { DText(l.intro); mine.forEach { Text("• ${it.text}") }; Text(l.ask, style = MaterialTheme.typography.titleMedium) }
        var t by rememberSaveable { mutableStateOf("") }
        DField("Your common answer with its unit", t, 40) { t = it }
        var seen by remember { mutableStateOf(false) }
        BigButton("Check", enabled = t.isNotBlank()) { seen = true }
        if (seen) { val m = Story.mark(l, 0, t); Verdict(m.answer, if (m.answer) "Right. ${l.methods[0].text}." else "Not yet. Ask your partner for each number and for its meaning.") }
    }
}

@Composable
private fun Interview() {
    var min by rememberSaveable { mutableIntStateOf(10) }
    var names by rememberSaveable { mutableStateOf("") }
    var from by rememberSaveable { mutableLongStateOf(0) }
    var now by remember { mutableLongStateOf(Time.now()) }
    var q by rememberSaveable { mutableIntStateOf(0) }
    var notes by rememberSaveable { mutableStateOf("") }
    val ctx = LocalContext.current
    LaunchedEffect(from) { while (from > 0) { now = Time.now(); delay(500) } }
    val p = names.split(',', ' ').map { it.trim() }.filter { it.isNotEmpty() }.let { if (it.size >= 2) it else listOf("A", "B") }
    if (from == 0L) { DText("One person asks and one person answers. In the middle, you swap."); DField("Two names", names, 60) { names = it }; Fine("Full time", min, 4, 60, " min") { min = it }; BigButton("Start") { from = Time.now(); q = 0 }; return }
    val full = min * 60_000L; val t = now - from; val half = if (t < full / 2) 0 else 1
    LaunchedEffect(half, t >= full) { if (t > 1500) runCatching { ctx.getSystemService(android.os.Vibrator::class.java)?.vibrate(android.os.VibrationEffect.createOneShot(400, 160)) } }
    if (t >= full) { Text("Finished", style = MaterialTheme.typography.headlineSmall); DText("Tell each other one strong answer and one answer to improve."); DField("Notes", notes, 800) { notes = it }; BigButton("New interview") { from = 0 }; return }
    val left = (full / 2 * (half + 1) - t) / 1000
    Text("${p[half]} asks · ${p[1 - half]} answers", style = MaterialTheme.typography.headlineSmall)
    Text("%d:%02d".format(left / 60, left % 60) + if (half == 0) " to the swap" else " to the end", fontSize = 32.sp, fontWeight = FontWeight.Bold)
    val questions = listOf("What did you do yourself in this project?", "Tell me about a mistake and what you changed after it.", "Explain your topic to a person who does not know it.", "Which result surprised you?", "How do you decide when two tasks are urgent?", "What would you do with one more week?", "Where could you be wrong?", "What do you want to learn here?", "How did you help somebody else?", "What was the hardest decision?")
    CardBox { Text(questions[(q + half * 5) % questions.size], style = MaterialTheme.typography.titleLarge) }
    BigButton("Next question") { q++ }
    Link("Swap now", half == 0) { from = Time.now() - full / 2 }
    DField("Notes for ${p[1 - half]}", notes, 800) { notes = it }
}

@Composable
private fun LaterList(b: Held<Partner.Book>, today: Long) {
    var text by rememberSaveable { mutableStateOf("") }
    var q by rememberSaveable { mutableStateOf("") }
    var who by rememberSaveable { mutableStateOf("") }
    val (due, wait) = b.v.later.partition { it.due <= today }
    due.forEach { l ->
        key(l.text, l.step) {
            var show by remember { mutableStateOf(false) }
            CardBox { DText("From ${l.who}"); Text(l.question, style = MaterialTheme.typography.titleMedium); if (!show) BigButton("Show the explanation") { show = true } else { Text(l.text); Row { listOf(true to "I still knew it", false to "Not any more").forEach { (ok, s) -> Link(s) { b.edit { copy(later = later.flatMap { if (it == l) listOfNotNull(Partner.answered(l, ok, today)) else listOf(it) }) } } } } } }
        }
    }
    Head("Something that a partner explained")
    DText("The app asks you after 2, 7 and 21 days if you still know it.")
    DField("What did you understand?", text, 600) { text = it }
    DField("Question for later", q, 200) { q = it }
    DField("Who explained it?", who, 40) { who = it }
    BigButton("Check this later", enabled = text.isNotBlank() && q.isNotBlank()) { b.edit { copy(later = later + Partner.Later(text.trim(), q.trim(), who.trim().ifEmpty { "a partner" }, today + Partner.STEPS[0])) }; text = ""; q = "" }
    wait.sortedBy { it.due }.forEach { DText("In ${it.due - today} days: ${it.question}"); Delete(it) { b.edit { copy(later = later - it) } } }
}

@Composable
private fun Drafts(b: Held<Partner.Book>) {
    var about by rememberSaveable { mutableStateOf("") }
    DText("Write everything first. This page is private. Then choose which parts leave the phone.")
    b.v.drafts.asReversed().forEach { d ->
        key(d.id) {
            fun put(n: Partner.Draft) = b.edit { copy(drafts = drafts.map { if (it.id == d.id) n else it }) }
            CardBox {
                Text(d.about, style = MaterialTheme.typography.titleMedium)
                d.parts.forEachIndexed { i, p -> Tick(p.text, p.share) { on -> put(d.copy(parts = d.parts.mapIndexed { k, o -> if (k == i) o.copy(share = on) else o })) } }
                var t by rememberSaveable { mutableStateOf("") }
                DField("One more thought", t, 500) { t = it }
                Link("Add", t.isNotBlank()) { put(d.copy(parts = d.parts + Partner.Part(t.trim()))); t = "" }
                val out = d.parts.filter { it.share }
                if (out.isNotEmpty()) { DText("These ${out.size} of ${d.parts.size} parts go out:\n" + out.joinToString("\n") { "• ${it.text}" }); Send("Send these parts", "Feedback") { "Feedback on ${d.about}:\n" + out.joinToString("\n") { "• ${it.text}" } } }
                Delete(d.id) { b.edit { copy(drafts = drafts.filter { it.id != d.id }) } }
            }
        }
    }
    DField("Feedback on what?", about, 100) { about = it }
    BigButton("New draft", enabled = about.isNotBlank()) { b.edit { copy(drafts = drafts + Partner.Draft(Time.now(), about.trim())) }; about = "" }
}

@Composable
private fun Moment() {
    val l by produceState(emptyList<Video>()) { value = withContext(Dispatchers.IO) { App.db.videos().doneNow().filter { it.id.length == 11 }.take(15) } }
    var id by rememberSaveable { mutableStateOf("") }
    var at by rememberSaveable { mutableStateOf("") }
    DText("Send only the place in the video that confused you. Your partner does not see your score, notes or watch time.")
    if (l.isEmpty()) DText("Finish a video lesson first, or paste the link below.")
    Choices(l.map { it.title.take(50) }, l.find { it.id == id }?.title?.take(50).orEmpty()) { t -> id = l.first { it.title.take(50) == t }.id }
    var link by rememberSaveable { mutableStateOf("") }
    DField("Or a YouTube link", link, 200) { link = it; Regex("(?:v=|youtu\\.be/|shorts/)([A-Za-z0-9_-]{11})").find(it)?.let { m -> id = m.groupValues[1] } }
    DField("Time, for example 12:34", at, 8) { at = it }
    val s = Partner.seconds(at)
    if (at.isNotBlank() && s == null) DText("Write the time as minutes and seconds, for example 4:05.")
    if (id.isNotEmpty() && s != null && at.isNotBlank()) { val t = "https://youtu.be/$id?t=$s"; DText(t); Send("Send this moment", "Confusing moment") { t } }
}

/** One title on the full screen. No status bar, and no notifications if the phone allows it. */
@Composable
internal fun BigTitle(start: String = "") {
    val ctx = LocalContext.current
    var t by rememberSaveable { mutableStateOf(start) }
    var on by rememberSaveable { mutableStateOf(false) }
    DText("Put a second phone or tablet on the desk. It shows only your task.")
    DField("Title", t, 80) { t = it }
    if (!Dnd.allowed()) { DText("Without Do Not Disturb, a notification can still appear on top."); Link("Allow Do Not Disturb") { Dnd.ask(ctx) } }
    BigButton("Show on the full screen", enabled = t.isNotBlank()) { on = true }
    if (on) Dialog({ on = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        DisposableEffect(view) {
            Dnd.on(true)
            val w = (view.parent as? DialogWindowProvider)?.window
            w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); w?.let { WindowCompat.getInsetsController(it, view).hide(WindowInsetsCompat.Type.systemBars()) }
            onDispose { Dnd.off() }
        }
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).clickable(onClickLabel = "Close") { on = false }.padding(28.dp), contentAlignment = Alignment.Center) {
            val size = (maxWidth.value / t.split(' ').maxOf { it.length }.coerceAtLeast(5) * 1.5f).coerceIn(28f, 120f)
            Text(t, color = Color.White, fontSize = size.sp, lineHeight = (size * 1.15f).sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("Tap to close", Modifier.align(Alignment.BottomCenter), color = Color.White.copy(alpha = .35f))
        }
    }
}
