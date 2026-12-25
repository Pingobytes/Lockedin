package com.lockedin.morning.ui.main

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lockedin.morning.App
import com.lockedin.morning.core.*
import com.lockedin.morning.data.Card
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.film.Series
import com.lockedin.morning.ui.focus.Bars
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------- small parts for other pages

/** The question before a request goes to an online AI. It sits over each screen of the app. */
@Composable
internal fun SendCheck() {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { Outbox.screens++ }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { Outbox.screens = (Outbox.screens - 1).coerceAtLeast(0) }
    val l = Outbox.open.collectAsState().value ?: return
    val keep = remember(l) { mutableStateListOf<Boolean>().apply { repeat(l.parts.size) { add(true) } } }
    var text by remember(l) { mutableStateOf(false) }
    AlertDialog({ l.answer.complete(null) }, title = { Text("Send this to ${l.to}?") }, text = {
        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
            Text("It holds:"); l.kinds.forEach { Text("· $it") }
            Link(if (text) "Hide the text" else "Read it and take out parts") { text = !text }
            if (text) l.parts.forEachIndexed { i, p -> if (p.isNotBlank()) Tick(p.trim(), keep[i]) { keep[i] = it } }
            if (keep.any { !it }) DText("${keep.count { !it }} parts stay on this phone. The answer can be less exact.")
        }
    }, confirmButton = { Link("Send") { l.answer.complete(keep.toList()) } }, dismissButton = { Link("Do not send") { l.answer.complete(null) } })
}

internal fun dataUse(id: String, sec: Int): String? = if (sec <= 0 || Toons.isToon(id) || com.lockedin.morning.core.Practice.on || !Vault.metered()) null else Vault.data(sec).let { "${it.first} to ${it.last} MB of mobile data" }

@Composable
internal fun DataLine(id: String) { val sec by produceState(0, id) { value = withContext(Dispatchers.IO) { App.db.videos().get(id)?.durationSec ?: 0 } }; dataUse(id, sec)?.let { Text("This video can use $it. The quality decides how much.", color = tone.Gold) } }

/** A drawing for a video whose small picture did not load. The same video always gets the same drawing. */
@Composable
internal fun NoThumb(id: String) {
    val a = listOf(tone.Sky, tone.Mint, tone.Gold, tone.Rose)
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Drawing, because the picture of the video is not here" }) {
        val r = kotlin.random.Random(id.hashCode()); val c = a[r.nextInt(4)]; val d = a[r.nextInt(4)]
        drawRect(c.copy(alpha = .25f)); repeat(4) { drawCircle(if (it % 2 == 0) c.copy(alpha = .4f) else d.copy(alpha = .4f), size.height * (.15f + r.nextFloat() * .3f), Offset(size.width * r.nextFloat(), size.height * r.nextFloat())) }
        val u = size.height * .16f; val p = androidx.compose.ui.graphics.Path().apply { moveTo(center.x - u * .7f, center.y - u); lineTo(center.x + u, center.y); lineTo(center.x - u * .7f, center.y + u); close() }; drawPath(p, Color.White.copy(alpha = .9f))
    }
}

/** The friends of the last good connection. */
@Composable
internal fun OldFriends() { val o = remember { Social.lastFriends() } ?: return
    Text("From the last connection, ${Vault.ago(o.second, Time.now())}:"); o.first.take(8).forEach { DText("${it.emoji} ${it.name} · ${it.weekXp} XP that week") } }

/** Shows on the desk when another profile is open. */
@Composable
internal fun ProfileLine() { if (Profiles.id.isEmpty()) return; val ctx = LocalContext.current
    CardBox { Head(Profiles.name); DText(if (Profiles.temp) "Nothing of this session stays after you close it." else "This profile closes at the end of the day."); Link(if (Profiles.temp) "End and delete this session" else "Back to the main profile") { runCatching { Profiles.open(ctx, "") }.onFailure { toast(ctx, it.message) } } } }

// ---------------------------------------------------------------------- the page

private class Box2(val s: Vault.State, val edit: ((Vault.State) -> Vault.State) -> Unit, val scope: CoroutineScope, val say: (String) -> Unit)

@Composable
internal fun VaultDesk(open: (String) -> Unit) {
    var state by remember { mutableStateOf(Vault.state) }; var note by remember { mutableStateOf("") }; val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf("What goes out") }
    Choices(listOf("What goes out", "Who opened it", "Permissions", "Profiles", "Export", "Backup copy", "Storage", "Downloads", "Sync", "Repair", "Speed"), tab) { tab = it; note = "" }
    val b = Box2(state, { f -> Vault.edit(f); state = Vault.state }, scope) { note = it }
    if (note.isNotEmpty()) Text(note, color = MaterialTheme.colorScheme.primary)
    when (tab) {
        "What goes out" -> Out(b)
        "Who opened it" -> Board(b)
        "Permissions" -> Rights(b)
        "Profiles" -> People(b)
        "Export" -> Exports(b)
        "Backup copy" -> Merge(b)
        "Storage" -> Store(b)
        "Downloads" -> Loads(b)
        "Sync" -> Sync(b)
        "Repair" -> Repair(b)
        else -> Speed(b)
    }
    Link("More about data and backups") { open("desk/data") }
}

private class Uses(val name: String, val sends: String, val on: () -> Boolean, val stays: String, val stops: String)
private val accounts = listOf(
    Uses("AI service", "The title and text of the lesson, your answers, a photo when you choose one, and the key of the service", { Ai.providerNames().any { it != Nano.NAME } }, "Quizzes from the text of the video, your cards, all old quizzes and the drawn lessons", "Marks for free answers, photo questions and new AI quizzes"),
    Uses("Friends", "Your chosen name, the emoji, XP, streak and level. No lesson names", { Social.on }, "All lessons, cards, locks and your own streak", "The league, duels, shared study and messages from a partner. The server deletes your entry when you leave"),
    Uses("Pro and online backup", "The licence key, and an encrypted copy of the library when the online backup is on", { Pro.active }, "The library on this phone and backup files", "The AI of the app and the online backup"),
    Uses("Home lists", "Chores, the shopping list and your name", { Household.now() != null }, "Your own chores on this phone", "Changes of the other people in your home"),
    Uses("YouTube", "The video that you open, like in a browser", { !Vault.closed }, "Cards, notes, texts and all drawn lessons", "New videos, captions and small pictures"),
)

@Composable
private fun Out(b: Box2) {
    val ctx = LocalContext.current
    CardBox { Head("Work only on this phone"); DText("The app makes no connection by itself: no videos, no AI service, no friends, no online backup. The drawn lessons, cards and notes work.")
        Tick("Only on this phone", b.s.local) { on -> b.edit { it.copy(local = on) }; if (!on) b.say("Connections are possible again.") } }
    CardBox { Head("Ask before a request to the AI"); DText("You see where it goes and what is in it. You can take out sentences. When no screen is open, the request waits. The public text of a YouTube video goes out without a question."); Tick("Ask me each time", b.s.ask) { on -> b.edit { it.copy(ask = on) } } }
    accounts.forEach { u -> var open by remember { mutableStateOf(false) }; CardBox { Head("${u.name} · ${if (u.on()) "connected" else "off"}"); DText("Sends: ${u.sends}"); Link(if (open) "Close" else "What happens if I disconnect it?") { open = !open }; if (open) { Text("Still works: ${u.stays}", color = tone.Mint); Text("Stops: ${u.stops}", color = tone.Gold) } } }
    CardBox { Head("Search of the phone"); DText("Lessons that you opened can show in the search and the long press menu of the launcher. Some launchers do not show them.")
        Tick("Show opened lessons there", b.s.recent) { on -> b.edit { it.copy(recent = on) }; if (!on) Hourly.forgetRecent(ctx) } }
    CardBox { Head("Texts that the AI made"); val l by remember { App.db.videos().done() }.collectAsState(emptyList()); val n = l.count { it.summary.isNotBlank() || it.takeaways.isNotBlank() }
        DText("$n lessons have a generated summary. Your notes and your explanations stay."); var sure by remember { mutableStateOf(false) }
        if (!sure) Link("Delete all generated summaries", n > 0) { sure = true } else Row { Link("Yes, delete them") { sure = false; b.scope.launch(Dispatchers.IO) { l.forEach { v -> App.db.videos().saveMaterial(v.id, "", "") } }; b.say("$n summaries are gone.") }; Link("No") { sure = false } }
        var one by remember { mutableStateOf(false) }; Link(if (one) "Close the list" else "Delete one summary") { one = !one }
        if (one) l.filter { it.summary.isNotBlank() }.take(15).forEach { v -> DLink(v.title, v.summary.take(80)) { b.scope.launch(Dispatchers.IO) { App.db.videos().saveMaterial(v.id, "", "") } } } }
}

@Composable
private fun Board(b: Box2) {
    DText("The app writes down which of its parts opened a lesson, a recording or an export. The list stays on this phone, with the last 400 entries.")
    Tick("Write this list", b.s.log) { on -> b.edit { it.copy(log = on) } }
    val l = remember(b.s.seen) { Vault.board(b.s.seen) }
    if (l.isEmpty()) DText("The list is empty.")
    l.take(40).forEach { (what, by, at) -> CardBox { Text(what); DText(by.joinToString(" · ") { "${it.first} ${it.second}×" }); DText(Vault.ago(at, Time.now())) } }
    if (l.isNotEmpty()) Link("Empty the list") { b.edit { it.copy(seen = emptyList()) } }
}

@Composable
private fun Rights(b: Box2) {
    val ctx = LocalContext.current; var days by rememberSaveable { mutableIntStateOf(30) }; val given = remember { Vault.given(ctx) }
    if (android.os.Build.VERSION.SDK_INT < 30) { DText("Android 11 or later can tell the app when it used a permission."); return }
    DText("The list started ${Vault.ago(b.s.since, Time.now())}. Before that day, the app does not know."); Fine("Not used for", days, 1, 180, " days") { days = it }
    val l = Vault.unused(given, b.s, Time.now(), days)
    if (l.isEmpty()) Text(if (Time.now() - b.s.since < days * 86_400_000L) "The list is too young for this answer." else "Each permission had a use in this time.", color = tone.Mint)
    l.forEach { (r, n) -> CardBox { Head(r.name); Text(if (n == null) "No use since the start of the list" else "Last use $n days ago"); DText("It is for: ${r.why}") } }
    given.forEach { p -> val r = Vault.rights.first { it.permission == p }; if (l.none { it.first == r }) DText("${r.name} · used ${Vault.ago(r.ops.mapNotNull { b.s.used[it] }.maxOrNull() ?: 0, Time.now())}") }
    Link("Open the permissions of the app") { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))) }
}

@Composable
private fun People(b: Box2) {
    val ctx = LocalContext.current; var book by remember { mutableStateOf(Profiles.book()) }; var ask by remember { mutableStateOf<String?>(null) }; var name by rememberSaveable { mutableStateOf("") }
    Text("Open now: ${Profiles.name}", style = MaterialTheme.typography.titleMedium)
    DText("Each profile has its own lessons, cards, notes, pictures and settings. The locks belong to the main profile. For this reason another profile closes at the end of the day, and you cannot change the profile during a lock.")
    fun name(id: String) = when (id) { "" -> "the main profile"; Profiles.TEMP -> "a temporary session"; else -> book.people.first { it.id == id }.name }
    if (Profiles.id.isNotEmpty()) BigButton(if (Profiles.temp) "End and delete this session" else "Back to the main profile") { ask = "" }
    else {
        CardBox { Head("Temporary session"); DText("Study with a copy of your library. When you close it, the app deletes the copy with all answers and times. Android itself can still show that the app was open."); Link("Start a temporary session") { ask = Profiles.TEMP } }
        CardBox { Head("People"); book.people.forEach { p -> Row(verticalAlignment = Alignment.CenterVertically) { Text(p.name, Modifier.weight(1f)); Link("Open") { ask = p.id }; Delete(p.id, "Delete") { Profiles.remove(ctx, p.id); book = Profiles.book() } } }
            DField("Name of a new person", name, 30) { name = it }; Link("Add this person", name.isNotBlank() && book.people.size < 6) { Profiles.add(name); name = ""; book = Profiles.book() } }
    }
    ask?.let { to -> val no = remember(to) { Profiles.refuse() }; val l = remember(to) { Profiles.unsaved() }
        AlertDialog({ ask = null }, title = { Text(if (no.isEmpty()) "Open ${name(to)}?" else "Not now") }, text = { Column { if (no.isNotEmpty()) Text(no) else { Text("The app starts again. Before that:"); l.forEach { Text("· $it") } } } },
            confirmButton = { if (no.isEmpty()) Link("Open") { ask = null; b.scope.launch(Dispatchers.IO) { runCatching { Profiles.open(ctx, to) }.onFailure { e -> withContext(Dispatchers.Main) { b.say(e.message ?: "It did not work.") } } } } }, dismissButton = { Link("Back") { ask = null } }) }
}

@Composable
private fun Exports(b: Box2) {
    val ctx = LocalContext.current; val all by remember { App.db.videos().done() }.collectAsState(emptyList()); val groups = remember(all) { all.groupBy { it.channel.ifBlank { "Own texts" } }.toList().sortedByDescending { it.second.size } }
    var course by rememberSaveable { mutableStateOf("") }; val out = remember(course) { mutableStateListOf<String>() }; var kind by remember { mutableStateOf("") }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { u -> if (u != null) b.scope.launch { val r = runCatching { withContext(Dispatchers.IO) {
        val l = if (course.isEmpty()) all else groups.first { it.first == course }.second; val c = App.db.cards().all()
        val t = if (kind == "table") Library.explained(l, c.filter { k -> l.any { it.id == k.videoId } }, if (course.isEmpty()) App.db.days().sinceNow("") else emptyList()) else Library.course(course, l, c.groupBy { it.videoId }, out.toSet(), Time.today())
        ctx.contentResolver.openOutputStream(u, "wt")!!.use { it.write(t.toByteArray()) }; Vault.saw("Export of a course", course.ifEmpty { "All data" }) } }; b.say(if (r.isSuccess) "The file is ready." else "The file could not be written.") } }
    CardBox { Head("Export one course"); if (course.isEmpty()) groups.take(12).forEach { (n, l) -> DLink(n, if (l.size == 1) "1 lesson" else "${l.size} lessons") { course = n } }
        else { Text(course); val l = groups.firstOrNull { it.first == course }?.second.orEmpty(); val own = l.filter { it.notes.isNotBlank() || it.explainText.isNotBlank() }
            if (own.isEmpty()) DText("This course has no personal texts.") else { DText("Choose whose personal texts go into the file:"); own.forEach { v -> Tick(v.title, v.id !in out) { on -> if (on) out.remove(v.id) else out.add(v.id) } } }
            Row { Link("Save as a text") { kind = "text"; save.launch("LockedIn-course.md") }; Link("Choose another") { course = "" } } } }
    CardBox { Head("Export with explanations"); DText("A table for a spreadsheet. Each line has a value and one sentence about what it means."); Link(if (course.isEmpty()) "Save all my data" else "Save the data of $course") { kind = "table"; save.launch("LockedIn-data.csv") } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { u -> if (u != null) { runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }; b.edit { it.copy(folder = u.toString(), exported = 0) } } }
    CardBox { Head("Planned export"); if (b.s.folder.isEmpty()) { DText("The app writes your notes into a folder that you choose, again and again."); Link("Choose the folder") { pick.launch(null) } }
        else { Fine("Every", b.s.every, 1, 60, " days") { v -> b.edit { it.copy(every = v) } }; DText(if (b.s.exported == 0L) "Not done yet" else "Last time ${Vault.ago(b.s.exported, Time.now())}")
            Row { Link("Do it now") { b.scope.launch { val r = runCatching { withContext(Dispatchers.IO) { Library.planned(ctx, true) } }; b.edit { it }; b.say(if (r.isSuccess) "The notes are in the folder." else "The folder did not accept the file.") } }; Link("Stop") { b.edit { it.copy(folder = "") } } }
            var list by remember { mutableStateOf(false) }; Link(if (list) "Close the list" else "Choose the notes") { list = !list }; if (list) all.filter { it.notes.isNotBlank() }.take(40).forEach { v -> Tick(v.title, v.id !in b.s.out) { on -> b.edit { s -> s.copy(out = if (on) s.out - v.id else s.out + v.id) } } } } }
}

@Composable
private fun Merge(b: Box2) {
    val ctx = LocalContext.current; var o by remember { mutableStateOf<Library.Other?>(null) }; var l by remember { mutableStateOf<List<Library.Clash>>(emptyList()) }; val take = remember { mutableStateListOf<Library.Clash>() }; var busy by remember { mutableStateOf(false) }; var need by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) b.scope.launch { busy = true
        runCatching { withContext(Dispatchers.IO) { val (n, f) = Fetch.unpacked({ ctx.contentResolver.openInputStream(u)!! }); val free = ctx.cacheDir.usableSpace; need = "The backup has $f files. It needs ${Vault.size(n)} without compression, and ${Vault.size(free)} are free."; check(free > Fetch.needs(0, n)) { "There is not enough free space. $need" }
            val x = Library.open(ctx, u); x to Library.clashes(App.db.videos().doneNow().map(Library::row), x.videos, App.db.cards().all(), x.cards) } }
            .onSuccess { o = it.first; l = it.second; take.clear(); b.say("") }.onFailure { b.say(it.message ?: "The file could not be read.") }; busy = false } }
    DText("Open a backup file next to your library. The app changes nothing until you choose."); Link("Open a backup file", !busy) { pick.launch(arrayOf("application/zip", "application/octet-stream")) }; if (busy) DText("Reading the file…"); if (need.isNotEmpty()) DText(need)
    val x = o ?: return
    CardBox { Head("Different texts · ${l.size}"); if (l.isEmpty()) DText("All texts are the same, or only one side has a text.")
        val kind = mapOf("explainText" to "your explanation", "takeaways" to "key points")
        l.take(30).forEach { c -> Text("${c.title.take(60)} · ${kind[c.field] ?: c.field}", style = MaterialTheme.typography.titleSmall); Tick("This phone: ${c.mine.take(160).ifBlank { "empty" }}", c !in take) { take.remove(c) }; Tick("Backup: ${c.theirs.take(160)}", c in take) { if (c !in take) take.add(c) } }
        if (l.size > 30) DText("Save these first. Then the next ones show."); if (l.isNotEmpty()) Link("Save my choice") { val t = take.toList(); b.scope.launch { withContext(Dispatchers.IO) { Library.take(t) }; l = l.drop(30); take.clear(); b.say("${t.size} texts came from the backup.") } } }
    CardBox { Head("Projects in the backup"); if (x.projects.isEmpty()) DText("There are no projects."); x.projects.forEach { p -> Text(p.title); DText("${p.plan.count { it.done }} of ${p.plan.size} steps done"); Link("Put a separate copy next to my projects") { val n = Library.copyOf(p, Time.today()); App.ctx.getSharedPreferences("projects", 0).edit().putString("project." + n.id, ProjectBook.encode(n)).apply(); b.say("“${n.title}” is in your projects. Your project did not change.") } } }
    CardBox { Head("Lessons that only the backup has"); Link("Add them with their cards") { b.scope.launch { val n = withContext(Dispatchers.IO) { Library.add(x) }; b.say("$n lessons are new.") } } }
}

@Composable
private fun Store(b: Box2) {
    val ctx = LocalContext.current; var turn by remember { mutableIntStateOf(0) }; val parts by produceState(emptyList<Vault.Part>(), turn) { value = withContext(Dispatchers.IO) { Vault.parts(ctx) } }; val all by remember { App.db.videos().done() }.collectAsState(emptyList())
    val total = parts.sumOf { it.bytes }.coerceAtLeast(1); if (parts.isEmpty()) { DText("Counting…"); return }
    Text("${Vault.size(total)} on this phone", style = MaterialTheme.typography.titleLarge)
    Bars(parts.filter { it.bytes > 0 }.sortedByDescending { it.bytes }.map { Triple(it.name, it.bytes.toFloat() / parts.maxOf { p -> p.bytes }, Vault.size(it.bytes)) })
    CardBox { Head("Limit"); DText("When the files are over the limit, the app deletes files that it can load or make again, the oldest first. Your own files and pinned courses stay."); Tick("Use a limit", b.s.budget > 0) { on -> b.edit { it.copy(budget = if (on) 500 else 0) } }
        if (b.s.budget > 0) { Fine("Limit", b.s.budget / 100, 1, 50, "00 MB") { v -> b.edit { it.copy(budget = v * 100) } }; Link("Clean up now") { b.scope.launch { withContext(Dispatchers.IO) { Vault.keepBudget(ctx) }; turn++; b.say("Done.") } } } }
    CardBox { Head("Important courses"); DText("Pin a course before you clear storage."); var list by remember { mutableStateOf(false) }; b.s.pinned.forEach { p -> Row(verticalAlignment = Alignment.CenterVertically) { Text("📌 ${all.firstOrNull { it.id == p }?.title ?: p}", Modifier.weight(1f)); Link("Unpin") { b.edit { it.copy(pinned = it.pinned - p) } } } }
        Link(if (list) "Close the list" else "Pin a course") { list = !list }; if (list) all.map { it.channel }.filter { it.isNotBlank() }.groupingBy { it }.eachCount().toList().sortedByDescending { it.second }.take(20).forEach { (c, n) -> if (c !in b.s.pinned) DLink(c, "$n lessons") { b.edit { it.copy(pinned = it.pinned + c) }; list = false } } }
    CardBox { Head("Clear storage"); val a = parts.filter { it.again }; a.forEach { DText("${it.name} · ${Vault.size(it.bytes)} · ${it.why}") }; var sure by remember { mutableStateOf(false) }
        if (!sure) Link("Delete these files, without pinned courses") { sure = true } else Row { Link("Yes, delete") { sure = false; b.scope.launch { val n = withContext(Dispatchers.IO) { val keep = Vault.pinnedIds(); a.flatMap { it.files }.filter { f -> keep.none { it == f.name.substringBeforeLast('.') } }.sumOf { val s = it.length(); if (it.delete()) s else 0 } }; turn++; b.say("${Vault.size(n)} are free now.") } }; Link("No") { sure = false } } }
    CardBox { Head("Files of other apps"); val s = remember(turn) { Series.state.sheets }; val far = s.count { "/courses/" !in it.uri }; DText("$far linked files are in another app or service. Copy them before you leave that service."); Link("Copy them into the course folders", far > 0) { b.scope.launch { val (n, bad) = withContext(Dispatchers.IO) { Library.copyLinks(ctx) }; turn++; b.say("$n files are copied." + if (bad.isEmpty()) "" else " Not possible: ${bad.joinToString(", ")}") } } }
    CardBox { Head("Sound of classes"); DText("Write or paste the text of a recording. Then the app can delete the sound after some days and keep the text."); Fine("Keep the sound after the text", b.s.soundDays, 0, 365, if (b.s.soundDays == 0) " · always" else " days") { v -> b.edit { it.copy(soundDays = v) } }
        var id by rememberSaveable { mutableLongStateOf(0) }; Recordings.load().list.take(12).forEach { r -> val at = b.s.written[r.id]; val there = remember(turn) { File(ctx.applicationContext.filesDir, "${Recordings.DIR}/${Recordings.fileName(r.id)}").exists() }
            DLink(r.title.ifBlank { "Recording" }, if (!there) "Only the text is here" else if (at == null) "No text yet" else if (b.s.soundDays == 0) "Text ready" else "Text ready. The sound goes on ${Time.dayOf(at + b.s.soundDays * 86_400_000L)}") { id = if (id == r.id) 0 else r.id }
            if (id == r.id) { var t by remember(id) { mutableStateOf(b.s.texts[id].orEmpty()) }; DField("Text", t, 20000) { t = it }; Row { MicButton { t = (t + " " + it).trim() }; Link("Save. The text is complete", t.isNotBlank()) { b.edit { it.copy(texts = it.texts + (r.id to t), written = if (there) it.written + (r.id to Time.now()) else it.written) }; id = 0 } } } } }
}

@Composable
private fun Loads(b: Box2) {
    val ctx = LocalContext.current; var url by rememberSaveable { mutableStateOf("") }; var info by remember { mutableStateOf<Fetch.Item?>(null) }; var list by remember { mutableStateOf(Fetch.shelf.load()) }; var busy by remember { mutableStateOf("") }
    LaunchedEffect(busy) { while (busy.isNotEmpty()) { kotlinx.coroutines.delay(700); list = Fetch.shelf.load() }; list = Fetch.shelf.load() }
    CardBox { Head("Load a large file"); DText("Only for files that belong to you or that you may download. A stopped download goes on after the last part that is still right."); DField("Link", url, 600) { url = it; info = null }
        Link("Check the size", url.startsWith("https://")) { b.scope.launch { runCatching { withContext(Dispatchers.IO) { Fetch.ask(url.trim()) } }.onSuccess { info = it }.onFailure { b.say(it.message ?: "No answer.") } } }
        info?.let { i -> val free = ctx.filesDir.usableSpace; val zip = i.name.endsWith(".zip", true); val need = Fetch.needs(i.size.coerceAtLeast(0), if (zip) i.size * 2 else 0); Text("${i.name} · ${if (i.size < 0) "size unknown" else Vault.size(i.size)}"); DText("It needs about ${Vault.size(need)}${if (zip) ", with room to unpack it" else ""}. Free: ${Vault.size(free)}.")
            if (need > free) Text("There is not enough free space.", color = tone.Rose) else Row { Link("With charger and Wi-Fi") { Fetch.shelf.save(list.filter { it.url != i.url } + i.copy(later = true)); Fetch.plan(ctx); list = Fetch.shelf.load(); url = ""; info = null }; Link("Now") { Fetch.shelf.save(list.filter { it.url != i.url } + i.copy(later = false)); busy = i.url; url = ""; info = null; App.scope.launch { runCatching { Fetch.run(ctx.applicationContext, i.url) }; busy = "" } } } } }
    list.forEach { i -> CardBox { Text(i.name); DText(if (i.done) "Ready · ${Vault.size(i.size)}" else "${Vault.size(i.have)} of ${if (i.size < 0) "?" else Vault.size(i.size)}${if (i.later) " · waits for charger and Wi-Fi" else ""}"); if (i.error.isNotEmpty()) Text(i.error, color = tone.Gold)
        if (!i.done && i.size > 0) Bar((i.have.toFloat() / i.size).coerceIn(0f, 1f), Modifier.fillMaxWidth())
        if (i.done && i.name.endsWith(".zip", true)) { var n by remember(i.url) { mutableStateOf("") }; Link("How much space does it need unpacked?") { b.scope.launch { n = runCatching { withContext(Dispatchers.IO) { Fetch.unpacked({ Fetch.file(ctx, i).inputStream() }).let { "${it.second} files, ${Vault.size(it.first)}" } } }.getOrElse { it.message ?: "The archive is broken." } } }; if (n.isNotEmpty()) DText(n) }
        Row { if (!i.done) Link("Go on now", busy.isEmpty()) { busy = i.url; App.scope.launch { runCatching { Fetch.run(ctx.applicationContext, i.url) }; busy = "" } }; Delete(i.url) { Fetch.remove(ctx, i); list = Fetch.shelf.load() } } } }
    CardBox { Head("Text of the next lesson"); DText("Read it without the video. The app loads it in advance."); var v by remember { mutableStateOf<Pair<Video, String>?>(null) }; var open by remember { mutableStateOf(false) }; Link("Load it") { b.scope.launch { v = withContext(Dispatchers.IO) { runCatching { Hourly.nextText()?.let { it to Lessons.readTranscript(it.id) } }.getOrNull() }; if (v == null) b.say("The queue is empty, or there is no connection.") } }
        v?.let { (x, t) -> Text(x.title); if (t.isBlank()) DText("This lesson has no text.") else { DText("${t.split(' ').size} words, about ${maxOf(1, t.split(' ').size / 200)} min"); Link(if (open) "Close" else "Read") { open = !open }; if (open) t.chunked(1200).forEach { Text(it) } } } }
}

@Composable
private fun Sync(b: Box2) {
    val now by produceState<Vault.Sent?>(null) { value = withContext(Dispatchers.IO) { val d = App.db.days(); Vault.Sent(0, d.sinceNow(Time.format(Time.weekStart(0))).sumOf { Safe.fair(it.xp, it.day) }, runCatching { Progress.streak().days }.getOrDefault(0), d.totalXpNow()) } }
    val s = b.s.sent; CardBox { Head("Friends"); if (!Social.on) DText("Not connected.") else { Text(if (s.at == 0L) "The server has no numbers yet." else "Confirmed ${Vault.ago(s.at, Time.now())}"); now?.let { n -> listOf(Triple("XP of the week", s.weekXp, n.weekXp), Triple("Streak", s.streak, n.streak), Triple("All XP", s.total, n.total)).forEach { (t, a, c) -> Text("$t · server $a · this phone $c", color = if (a == c) extra.muted else tone.Gold) }
        DText(if (s.weekXp == n.weekXp && s.streak == n.streak && s.total == n.total) "Nothing waits." else "The yellow lines wait for the next connection.") } }
        if (!Vault.syncMay()) Text("Three tries failed. The app waits until your connection changes.", color = tone.Gold) else if (b.s.fails > 0) DText("${b.s.fails} tries failed on this connection.")
        if (Social.on) Link("Send now") { b.scope.launch { val e = runCatching { Social.syncNow(true) }.exceptionOrNull(); b.edit { it }; b.say(e?.message ?: "The server has the numbers.") } } }
    val duels = Duel.readPending(App.settings.duelPending).size; val home = Household.waiting(); CardBox { Head("Waiting changes"); Text("Home lists · $home"); Text("Duel results · $duels"); Text("Online backup · ${if (App.settings.cloudBackupAt == 0L) "never" else Vault.ago(App.settings.cloudBackupAt, Time.now())}") }
    Social.lastFriends()?.let { (l, at) -> CardBox { Head("Last answer of the server"); DText("${l.size} friends, ${Vault.ago(at, Time.now())}. The app shows them when the connection fails.") } }
}
private object Safe { fun fair(xp: Int, day: String) = com.lockedin.morning.guard.Safety.fair(xp, com.lockedin.morning.guard.Safety.state.lockXp[day] ?: 0) }

@Composable
private fun Repair(b: Box2) {
    val ctx = LocalContext.current; var turn by remember { mutableIntStateOf(0) }; val l by produceState<List<Vault.Broken>?>(null, turn) { value = null; value = withContext(Dispatchers.IO) { runCatching { Library.broken(ctx) }.getOrDefault(emptyList()) } }
    DText("Use this after a restore or a new phone. The app looks for pictures, sounds, linked files and lessons that are gone."); val x = l ?: run { DText("Checking…"); return }
    if (x.isEmpty()) { Text("Nothing is broken.", color = tone.Mint); return }; Text(if (x.size == 1) "1 thing needs repair" else "${x.size} things need repair"); Send("Send the list", "LockedIn repair list") { x.joinToString("\n") { "${it.kind}: ${it.title}. ${it.fix}." } }
    x.take(40).forEach { k -> CardBox { Head(k.kind); Text(k.title); DText(k.fix)
        when (k.kind) {
            "Cards" -> Row { Link("Make a lesson for them") { b.scope.launch { withContext(Dispatchers.IO) { App.db.videos().insertIgnore(Video(k.id, "Cards without a lesson", "Repair", status = 2, completedAt = Time.now())) }; turn++ } } }
            "Picture" -> { val p = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> if (u != null) b.scope.launch { val ok = withContext(Dispatchers.IO) { PictureFiles.import(ctx, u, k.id) }; b.say(if (ok) "The picture is back. Check the boxes." else "The photo could not be read."); turn++ } }; Row { Link("Choose the photo") { p.launch("image/*") }; Delete(k.id, "Remove the entry") { Pictures.all().firstOrNull { it.file == k.id }?.let { Pictures.delete(it.id) }; turn++ } } }
            "Recording" -> { val id = k.id.substringBefore('.').toLongOrNull() ?: 0; var t by remember(k.id) { mutableStateOf(b.s.texts[id].orEmpty()) }; DText("You can still write and read the notes."); DField("Notes", t, 20000) { t = it }; Link("Save the notes") { b.edit { it.copy(texts = it.texts + (id to t)) }; b.say("Saved.") } }
            else -> { val (v, n) = k.id.substringBefore('|') to k.id.substringAfter('|'); val p = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) { runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }; Series.edit { s -> s.copy(sheets = s.sheets.map { if (it.video == v && it.name == n) it.copy(uri = u.toString()) else it }) }; turn++ } }; Row { Link("Choose the file again") { p.launch(arrayOf("*/*")) }; Delete(k.id, "Remove the link") { Series.edit { s -> s.copy(sheets = s.sheets.filterNot { it.video == v && it.name == n }) }; turn++ } }
                NoteOf(v, b) }
        } } }
}
@Composable private fun NoteOf(id: String, b: Box2) { val v by remember(id) { App.db.videos().watch(id) }.collectAsState(null); val x = v ?: return; var t by remember(id, x.notes) { mutableStateOf(x.notes) }; DText("The notes of this lesson stay open:"); DField("Notes", t, 8000) { t = it }; Link("Save the notes", t != x.notes) { b.scope.launch(Dispatchers.IO) { App.db.videos().saveNotes(id, t) } } }

@Composable
private fun Speed(b: Box2) {
    val ctx = LocalContext.current; val small = remember { Vault.isSmall(ctx) }
    CardBox { Head("The last start"); if (b.s.phases.isEmpty()) DText("The next start fills this list."); val m = b.s.phases.filter { !it.first.startsWith("Until") }; b.s.phases.lastOrNull()?.takeIf { it.first.startsWith("Until") }?.let { Text("${it.second / 1000f} seconds until the first screen", style = MaterialTheme.typography.titleMedium) }
        if (m.isNotEmpty()) Bars(m.sortedByDescending { it.second }.map { Triple(it.first, it.second.toFloat() / m.maxOf { x -> x.second }.coerceAtLeast(1), "${it.second} ms") }); m.maxByOrNull { it.second }?.takeIf { it.second > 100 }?.let { Text("“${it.first}” took the most time.", color = tone.Gold) } }
    CardBox { Head("Moving pictures"); var run by remember { mutableStateOf(false) }; var found by remember { mutableStateOf("") }; var t by remember { mutableFloatStateOf(0f) }; val frames = remember { mutableListOf<Float>() }
        DText("The test draws many shapes for 4 seconds and measures each picture. It needs no large screen."); val a = tone.Sky; val c = tone.Rose
        if (run) { Canvas(Modifier.fillMaxWidth().height(150.dp)) { repeat(260) { i -> val x = (i * 37 % 100) / 100f; val y = ((i * 53 % 100) / 100f + t * (1 + i % 3)) % 1f; drawRoundRect(if (i % 2 == 0) a.copy(alpha = .5f) else c.copy(alpha = .5f), Offset(x * size.width, y * size.height), Size(26f, 26f), CornerRadius(8f)) } }
            LaunchedEffect(Unit) { frames.clear(); val hz = ctx.display?.refreshRate ?: 60f; var last = 0L; val end = System.nanoTime() + 4_000_000_000; while (System.nanoTime() < end) withFrameNanos { n -> if (last != 0L) frames += (n - last) / 1e6f; last = n; t = n % 4_000_000_000 / 4e9f }; found = Vault.level(frames.drop(10), 1000 / hz); run = false } }
        else Link("Start the test") { run = true }
        if (found.isNotEmpty()) { Text("Recommendation: ${mapOf("Full" to "all movement", "Less" to "fewer pictures in a second", "Still" to "no movement")[found]}"); Link("Use it") { val f = found; b.edit { it.copy(detail = f) }; App.settings.lowMotion = f == "Still"; found = "" } }
        Choices(listOf("Full", "Less", "Still"), b.s.detail.ifEmpty { if (App.settings.lowMotion) "Still" else "Full" }) { v -> b.edit { it.copy(detail = v) }; App.settings.lowMotion = v == "Still" }
        Tick("Save the battery: draw decorations slowly after 20 minutes, or when the phone saves energy", b.s.saver) { on -> b.edit { it.copy(saver = on) } }
        Tick("Play previews by themselves", b.s.previews) { on -> b.edit { it.copy(previews = on) } }; if (small && b.s.previews) DText("This phone has little memory. Previews that stand still make the app faster.") }
}
