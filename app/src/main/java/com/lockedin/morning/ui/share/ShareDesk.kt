package com.lockedin.morning.ui.share

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.toast
import com.lockedin.morning.data.Card
import com.lockedin.morning.guard.Dnd
import com.lockedin.morning.learn.Photo
import com.lockedin.morning.learn.Qr
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.learn.kit.Trail
import com.lockedin.morning.learn.quiz.Workshop
import com.lockedin.morning.learn.share.Sharing
import com.lockedin.morning.learn.share.Sharing.Collection
import com.lockedin.morning.learn.share.Sharing.Desk
import com.lockedin.morning.learn.share.Sharing.Piece
import com.lockedin.morning.learn.share.Sharing.Reach
import com.lockedin.morning.learn.share.Sharing.Right
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Bright
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.CodePicture
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DLink
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.extra
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val short = DateTimeFormatter.ofPattern("d MMM")

private fun day(n: Long) = LocalDate.ofEpochDay(n).format(short)

private fun today() = Time.todayDate().toEpochDay()

private fun lines(s: String) = s.lines().map { it.trim() }.filter { it.isNotEmpty() }

/** Shown under a public name field. The full name stays on this phone. */
@Composable
internal fun NicknameWarning(nick: String) {
    val ctx = LocalContext.current
    val full = remember { Sharing.shelf.load().full.ifBlank { runCatching { Settings.Global.getString(ctx.contentResolver, "device_name") }.getOrNull().orEmpty().substringBefore("'s ").substringBefore("’s ") } }
    if (Sharing.reveals(nick, full)) DText("⚠ This name shows your full name. Everybody in your groups can read it.")
}

@Composable
internal fun ShareDesk() {
    val s = hold(Sharing.shelf)
    LaunchedEffect(Unit) { if (s.v.account.isEmpty()) s.edit { copy(account = Sharing.id()) } }
    var tab by rememberSaveable { mutableStateOf("Mine") }
    var open by rememberSaveable { mutableStateOf("") }
    Choices(listOf("Mine", "Received", "Requests", "Check first", "History", "Settings"), tab) { tab = it; open = "" }
    when (tab) {
        "Mine" -> {
            val c = s.v.mine.find { it.id == open }
            if (c != null) { Link("‹ My collections") { open = "" }; Mine(s, c) { open = "" } } else MineList(s) { open = it }
        }
        "Received" -> {
            val c = s.v.copies.find { it.content.id == open }
            if (c != null) { Link("‹ Received") { open = "" }; CopyView(s, c) { open = "" } } else ReceivedList(s) { open = it }
        }
        "Requests" -> Requests(s)
        "Check first" -> CheckFirst(s)
        "History" -> History()
        else -> Prefs(s)
    }
}

private fun Held<Desk>.put(c: Collection) = edit { copy(mine = if (mine.any { it.id == c.id }) mine.map { if (it.id == c.id) c else it } else mine + c) }

// ---- My collections ----

@Composable
private fun MineList(s: Held<Desk>, open: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var from by rememberSaveable { mutableStateOf("") }
    val cards by produceState(emptyList<Card>()) { value = App.db.cards().all() }
    val titles by produceState(emptyMap<String, String>()) { value = App.db.videos().doneNow().associate { it.id to it.title } }
    s.v.mine.asReversed().forEach { DLink(it.title, "${it.pieces.size} parts · ${it.reach.label} · ${it.right.label}" + if (it.done) " · finished" else "") { open(it.id) } }
    Head("New collection from")
    Choices(listOf("My cards", "My questions", "My own text"), from) { from = if (from == it) "" else it }
    fun make(title: String, p: List<Piece>, kind: Sharing.Kind) {
        val c = Collection(Sharing.id(), title, s.v.name.ifBlank { "Me" }, p, kind = kind, reach = s.v.reach[kind] ?: Reach.Me, edits = listOf(Sharing.Edit(s.v.name.ifBlank { "Me" }, today(), "Created")))
        s.put(c)
        open(c.id)
    }
    when (from) {
        "My cards" -> cards.groupBy { it.videoId }.entries.toList().takeLast(30).asReversed().forEach { (v, l) ->
            DLink(titles[v] ?: l.first().front.take(60), "${l.size} cards") { make(titles[v] ?: "Cards", l.map { Piece(it.front, com.lockedin.morning.core.Sheet.answer(it)) }, Sharing.Kind.Deck) }
        }.also { if (cards.isEmpty()) DText("You have no cards yet.") }
        "My questions" -> Workshop.load().items.let { l -> if (l.isEmpty()) DText("Write questions in Study desk → My questions first.") else BigButton("Use my ${l.size} questions") { make("My questions", l.map { Piece(it.q, it.answers[0]) }, Sharing.Kind.Deck) } }
        "My own text" -> {
            var title by rememberSaveable { mutableStateOf("") }
            var text by rememberSaveable { mutableStateOf("") }
            var kind by rememberSaveable { mutableStateOf(Sharing.Kind.Reflection.label) }
            Choices(Sharing.Kind.entries.map { it.label }, kind) { kind = it }
            DField("Title", title, 80) { title = it }
            DField(if (kind == Sharing.Kind.Deck.label) "One card on each line: question = answer" else if (kind == Sharing.Kind.Drawing.label) "Describe the drawing, one part on each line" else "Your text", text, 20000) { text = it }
            BigButton("Create", enabled = title.isNotBlank() && text.isNotBlank()) {
                val k = Sharing.Kind.entries.first { it.label == kind }
                make(title.trim(), lines(text).map { if (k == Sharing.Kind.Deck && '=' in it) Piece(it.substringBefore('=').trim(), it.substringAfter('=').trim()) else Piece(it) }, k)
            }
        }
    }
}

@Composable
private fun Mine(s: Held<Desk>, c: Collection, gone: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf("Edit") }
    Text(c.title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)
    Choices(listOf("Edit", "Audience", "Preview", "Send"), tab) { tab = it }
    val s2 = s.v
    when (tab) {
        "Edit" -> {
            PieceEditor(c.pieces) { p -> s.put(c.copy(pieces = p, edits = noted(c, s2.name))) }
            var needs by remember { mutableStateOf(c.needs.joinToString("\n")) }
            DField("What must the receiver get themselves? For example a book. One on each line", needs, 1000) { needs = it; s.put(c.copy(needs = lines(it))) }
            Tick("This project is finished", c.done) { s.put(c.copy(done = it)) }
            if (c.done && c.right == Right.Remix) DText("⚠ People can still change copies and send proposals. Set the right to “View” under Audience if you want this to stop for new receivers.")
            Edits(c)
            Delete(c.id) { s.edit { copy(mine = mine.filter { it.id != c.id }, invites = invites.filter { it.collection != c.id }) }; gone() }
        }
        "Audience" -> Audience(s, c)
        "Preview" -> {
            DText("This is the same page that a receiver sees. The app made it from the code that you send.")
            val out = remember(c) { Packs.read(Packs.open(Packs.wrap("collection", Collection.serializer(), Sharing.outgoing(c)))!!, "collection", Collection.serializer())!! }
            CardBox { Contents(Sharing.Copy(out), "Preview", {}, null) }
            var big by remember { mutableStateOf(false) }
            BigButton("Show on a projector") { big = true }
            if (big) Projector(c) { big = false }
        }
        else -> SendCollection(s, c)
    }
}

private fun noted(c: Collection, name: String): List<Sharing.Edit> {
    val by = name.ifBlank { "Me" }
    val last = c.edits.lastOrNull()
    return if (last?.by == by && last.day == today() && last.what == "Changed") c.edits else c.edits + Sharing.Edit(by, today(), "Changed")
}

@Composable
private fun Edits(c: Collection) {
    if (c.edits.isEmpty()) return
    Head("History")
    DText("Made by ${c.by}\n" + c.edits.takeLast(12).joinToString("\n") { "${day(it.day)} · ${it.by} · ${it.what}" })
}

@Composable
private fun PieceEditor(pieces: List<Piece>, put: (List<Piece>) -> Unit) {
    var at by remember { mutableIntStateOf(-1) }
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    pieces.forEachIndexed { i, p ->
        if (i == at) CardBox {
            DField("Question or text", a, 2000) { a = it }
            DField("Answer", b, 1000) { b = it }
            Row { Link("Save", a.isNotBlank()) { put(pieces.mapIndexed { n, x -> if (n == i) Piece(a.trim(), b.trim()) else x }); at = -1 }; Link("Remove") { put(pieces.filterIndexed { n, _ -> n != i }); at = -1 }; Link("Cancel") { at = -1 } }
        } else DLink(p.a, p.b) { at = i; a = p.a; b = p.b }
    }
    Link("+ Add a part") { put(pieces + Piece("New part")); at = pieces.size; a = ""; b = "" }
}

@Composable
private fun Audience(s: Held<Desk>, c: Collection) {
    Head("Who can get it?")
    Choices(Reach.entries.map { it.label }, c.reach.label) { l -> s.put(c.copy(reach = Reach.entries.first { it.label == l })) }
    Head("What can they do?")
    Choices(Right.entries.map { it.label }, c.right.label) { l -> s.put(c.copy(right = Right.entries.first { it.label == l })) }
    DText(c.right.says + ". LockedIn follows this rule on the other phone. It cannot stop somebody who copies text by hand.")
    Head("Contributors")
    DText("Each contributor must agree to the exact content. If you change the content, you need a new yes from everybody.")
    var people by remember { mutableStateOf(c.people.joinToString("\n")) }
    DField("Names of the other contributors, one on each line", people, 500) { people = it; s.put(c.copy(people = lines(it))) }
    val open = Sharing.missing(c)
    c.people.forEach { DText((if (it in open) "○ " else "✓ ") + it + if (it in open) " has not agreed yet" else " agreed") }
    if (open.isNotEmpty()) Send("Ask for consent", "Consent: ${c.title}") { "Please check our work “${c.title}”. If you agree, send your answer back. Open it in LockedIn → Study desk → Sharing → Requests.\n" + Packs.wrap("agree", Collection.serializer(), Sharing.outgoing(c)) }
    if (c.reach == Reach.Invited) Invites(s, c)
}

@Composable
private fun Invites(s: Held<Desk>, c: Collection) {
    var max by rememberSaveable { mutableIntStateOf(5) }
    var days by rememberSaveable { mutableIntStateOf(7) }
    Head("Invitations")
    DText("An invitation has no content. The other person sends a request, your phone counts it, and then you send the content.")
    s.v.invites.filter { it.collection == c.id }.forEach { i ->
        CardBox {
            DText("${i.admitted.size} of ${i.max} places used · until ${day(i.until)}" + if (Sharing.live(i, today())) "" else " · closed")
            if (Sharing.live(i, today())) {
                Send("Send the invitation", "Invitation: ${c.title}") { "I invite you to “${c.title}”. Open this in LockedIn → Study desk → Sharing → Received.\n" + Packs.wrap("ticket", Sharing.Ticket.serializer(), Sharing.Ticket(i.id, c.title, c.by, c.pieces.size, c.right, i.until)) }
                Delete(i.id, "Withdraw") { s.edit { copy(invites = invites.map { if (it.id == i.id) it.copy(closed = true) else it }) } }
                DText("Withdraw stops new people and new updates. The ${i.admitted.size} people who already have a copy keep it.")
            }
        }
    }
    Fine("Places", max, 1, 100) { max = it }
    Fine("Open for", days, 1, 90, " days") { days = it }
    BigButton("Make an invitation") { s.edit { copy(invites = invites + Sharing.Invite(Sharing.id(), c.id, max, today() + days)) } }
}

@Composable
private fun SendCollection(s: Held<Desk>, c: Collection) {
    val open = Sharing.missing(c)
    if (c.reach == Reach.Me) { DText("The audience is “Only me”. Change it under Audience before you send this."); return }
    if (open.isNotEmpty()) { DText("You cannot send this yet. These people did not agree to this version: ${open.joinToString()}."); return }
    val risky = remember(c) { Sharing.names((c.pieces.flatMap { listOf(it.a, it.b) } + c.title).joinToString("\n"), Sharing.Known(listOf(s.v.full, s.v.name))) }
    var ok by remember(c) { mutableStateOf(false) }
    if (risky.isNotEmpty() && !ok) {
        Head("Does this show a person?")
        risky.take(20).forEach { DText("• $it") }
        BigButton("It is fine, continue") { ok = true }
        DText("If it is not fine, change the text under Edit.")
        return
    }
    val pack = remember(c) { Packs.wrap("collection", Collection.serializer(), Sharing.outgoing(c)) }
    if (c.reach == Reach.Invited) {
        DText("Only people with an accepted request get this. Accept them under Requests.")
        if (s.v.invites.none { i -> i.collection == c.id && i.admitted.isNotEmpty() }) return
    }
    if (c.needs.isNotEmpty()) DText("The receiver also sees this list: ${c.needs.joinToString()}.")
    Send("Send", c.title) { "“${c.title}” by ${c.by}. Open it in LockedIn → Study desk → Sharing → Received.\n$pack" }
    val code = remember(pack) { Qr.encode(pack) }
    var show by remember { mutableStateOf(false) }
    if (code == null) DText("This collection is too large for one QR code.")
    else {
        Link(if (show) "Hide the QR code" else "Show a QR code") { show = !show; if (show) Trail.sent(c.title, "QR code") }
        if (show) { Bright(); CodePicture(code); DText("The other person opens Sharing → Received and taps Scan. No internet is necessary.") }
    }
}

/** Full screen for a projector. Do Not Disturb hides messages while it is open. */
@Composable
private fun Projector(c: Collection, close: () -> Unit) {
    val ctx = LocalContext.current
    var at by rememberSaveable { mutableIntStateOf(0) }
    var answer by remember(at) { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val w = (ctx as? Activity)?.window
        w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Dnd.on(force = true)
        onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); Dnd.off() }
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding().padding(28.dp)) {
            val p = c.pieces.getOrNull(at)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(c.title, color = extra.muted)
                if (p != null) { Text(p.a, fontSize = 38.sp, lineHeight = 46.sp); if (answer && p.b.isNotEmpty()) Text(p.b, Modifier.padding(top = 24.dp), fontSize = 30.sp, lineHeight = 38.sp, color = MaterialTheme.colorScheme.primary) }
                if (!Dnd.allowed()) { DText("Messages can still appear, because LockedIn may not change Do Not Disturb."); Link("Allow it") { Dnd.ask(ctx) } }
            }
            Row { Link("Back", at > 0) { at-- }; if (p?.b?.isNotEmpty() == true) Link("Answer") { answer = true }; Link("Next", at < c.pieces.lastIndex) { at++ }; Link("Close", click = close) }
        }
    }
}

// ---- Received ----

@Composable
private fun ReceivedList(s: Held<Desk>, open: (String) -> Unit) {
    var look by remember { mutableStateOf<Collection?>(null) }
    var ticket by remember { mutableStateOf<Sharing.Ticket?>(null) }
    look?.let { c ->
        CardBox {
            Text("Look first", color = extra.muted)
            Text(c.title, style = MaterialTheme.typography.titleLarge)
            DText("By ${c.by} · ${c.pieces.size} parts · right: ${c.right.label}")
            c.pieces.take(3).forEach { DText("• ${it.a.take(160)}") }
            val links = c.pieces.flatMap { Regex("https?://\\S+").findAll(it.a + " " + it.b).map { m -> m.value }.toList() }
            if (links.isNotEmpty()) DText("It has ${links.size} web links. The app does not open them by itself.")
            if (c.needs.isNotEmpty()) DText("You need: ${c.needs.joinToString()}")
            DText("Nothing is saved yet.")
            Row { Link("Save it") { s.edit { copy(copies = Sharing.receive(copies, c)) }; look = null }; Link("Refuse") { look = null } }
        }
        return
    }
    ticket?.let { t ->
        CardBox {
            Text("Invitation from ${t.by}", style = MaterialTheme.typography.titleLarge)
            DText("${t.title} · ${t.pieces} parts · right: ${t.right.label} · until ${day(t.until)}")
            DText("Your request has your name (${s.v.name.ifBlank { "not set" }}) and a random account number.")
            Send("Send a request", "Request: ${t.title}") { "I want to join “${t.title}”. Open this in LockedIn → Study desk → Sharing → Requests.\n" + Packs.wrap("request", Sharing.Request.serializer(), Sharing.Request(t.invite, s.v.account, s.v.name)) }
            Link("Close") { ticket = null }
        }
    }
    s.v.copies.asReversed().forEach { DLink(it.content.title, "By ${it.content.by} · ${it.content.pieces.size} parts" + if (it.update != null) " · an update waits" else "") { open(it.content.id) } }
    if (s.v.copies.isEmpty() && ticket == null) DText("Paste or scan a code. You see what is in it before the app saves anything.")
    Receive("Code of a collection or an invitation") { p ->
        Packs.read(p, "collection", Collection.serializer())?.let { look = it; return@Receive null }
        Packs.read(p, "ticket", Sharing.Ticket.serializer())?.let { ticket = it; return@Receive null }
        "This code belongs under Requests or in Tutoring."
    }
}

@Composable
private fun CopyView(s: Held<Desk>, c: Sharing.Copy, gone: () -> Unit) {
    fun put(n: Sharing.Copy) = s.edit { copy(copies = copies.map { if (it.content.id == n.content.id) n else it }) }
    var who by rememberSaveable { mutableStateOf(c.known.keys.firstOrNull() ?: "Me") }
    var add by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("Learn") }
    c.update?.let { u -> Head("A new version is here"); Compare(c.content.pieces, u.pieces); Row { Link("Use the new version") { put(Sharing.update(c)) }; Link("Keep my version") { put(c.copy(update = null)) } } }
    Choices(listOf("Learn") + (if (c.content.right == Right.Remix) listOf("Change") else emptyList()) + listOf("Report", "About"), tab) { tab = it }
    when (tab) {
        "Learn" -> {
            DText("Progress of")
            Choices((c.known.keys + "Me").toList().distinct(), who) { who = it }
            Row { DField("Another learner on this phone", add, 30) { add = it } }
            if (add.isNotBlank()) Link("Add ${add.trim()}") { put(c.copy(known = c.known + (add.trim() to emptySet()))); who = add.trim(); add = "" }
            Contents(c, who, { put(it) }, s.v)
        }
        "Change" -> {
            var pieces by remember { mutableStateOf(c.content.pieces) }
            var why by remember { mutableStateOf("") }
            PieceEditor(pieces) { pieces = it }
            if (pieces != c.content.pieces) {
                Head("Your proposal")
                Compare(c.content.pieces, pieces)
                DField("Why is this better?", why, 300) { why = it }
                Send("Send to ${c.content.by}", "Proposal: ${c.content.title}") { "A proposal for “${c.content.title}”. Open it in LockedIn → Study desk → Sharing → Requests.\n" + Packs.wrap("proposal", Sharing.Proposal.serializer(), Sharing.Proposal(c.content.copy(pieces = pieces), s.v.name.ifBlank { "A reader" }, s.v.account, why.trim())) }
                Link("Keep as my own collection") { s.put(c.content.copy(id = Sharing.id(), pieces = pieces, reach = Reach.Me, edits = c.content.edits + Sharing.Edit(s.v.name.ifBlank { "Me" }, today(), "Made an own version"))) }
            }
        }
        "Report" -> {
            var at by remember { mutableIntStateOf(-1) }
            var why by remember { mutableStateOf("") }
            var named by remember { mutableStateOf(false) }
            DText("Choose the part with the problem. The report has this part and your reason.")
            c.content.pieces.forEachIndexed { i, p -> Tick(p.a, i == at) { at = i } }
            Choices(Sharing.REASONS, why) { why = it }
            Tick("Add my name", named) { named = it }
            c.content.pieces.getOrNull(at)?.let { p -> if (why.isNotEmpty()) Send("Send the report", "Report: ${c.content.title}") { "A report about “${c.content.title}”. Open it in LockedIn → Study desk → Sharing → Requests.\n" + Packs.wrap("report", Sharing.Report.serializer(), Sharing.Report(c.content.id, c.content.title, p, why, s.v.account, if (named) s.v.name else "")) } }
        }
        else -> {
            DText("Your right · ${c.content.right.label}: ${c.content.right.says.lowercase()}")
            if (c.content.needs.isNotEmpty()) { Head("Get these yourself"); c.content.needs.forEach { n -> Tick(n, "got:$n" in c.known) { on -> put(c.copy(known = if (on) c.known + ("got:$n" to emptySet()) else c.known - "got:$n")) } } }
            Edits(c.content)
            Delete(c.content.id) { s.edit { copy(copies = copies.filter { it.content.id != c.content.id }) }; gone() }
        }
    }
}

@Composable
private fun Contents(c: Sharing.Copy, who: String, put: (Sharing.Copy) -> Unit, desk: Desk?) {
    Text(c.content.title, style = MaterialTheme.typography.titleLarge)
    DText("By ${c.content.by}")
    c.content.fixes.forEach { DText("Correction · ${day(it.day)} · ${it.text}") }
    val known = c.known[who].orEmpty()
    if (desk != null) DText("$who knows ${known.size} of ${c.content.pieces.size}")
    c.content.pieces.forEachIndexed { i, p ->
        var show by remember(p, who) { mutableStateOf(p.b.isEmpty()) }
        var note by remember(p) { mutableStateOf(c.notes[i].orEmpty()) }
        CardBox {
            Text(p.a, style = MaterialTheme.typography.titleMedium)
            if (show) { if (p.b.isNotEmpty()) Text(p.b) } else Link("Show the answer") { show = true }
            if (desk != null && show) Tick("$who knows this", i in known) { on -> put(c.copy(known = c.known + (who to if (on) known + i else known - i))) }
            if (desk != null && c.content.right >= Right.Annotate) DField("My note", note, 300) { note = it; put(c.copy(notes = if (it.isBlank()) c.notes - i else c.notes + (i to it))) }
        }
    }
    if (c.content.needs.isNotEmpty()) DText("You must get these yourself: ${c.content.needs.joinToString()}")
}

@Composable
private fun Compare(old: List<Piece>, new: List<Piece>) = CardBox {
    val d = remember(old, new) { Sharing.diff(old, new) }
    DText("${d.count { it.mark == Sharing.Mark.Added }} added · ${d.count { it.mark == Sharing.Mark.Removed }} removed · ${d.count { it.mark == Sharing.Mark.Same }} the same")
    d.filter { it.mark != Sharing.Mark.Same }.forEach { l ->
        val add = l.mark == Sharing.Mark.Added
        val color = if (add) extra.success else extra.warning
        Text((if (add) "+ " else "− ") + l.piece.a + if (l.piece.b.isEmpty()) "" else "\n   ${l.piece.b}", Modifier.fillMaxWidth().background(color.copy(alpha = .14f)).padding(8.dp))
    }
}

// ---- Requests ----

@Composable
private fun Requests(s: Held<Desk>) {
    var told by remember { mutableStateOf("") }
    var admitted by remember { mutableStateOf<Collection?>(null) }
    var agree by remember { mutableStateOf<Collection?>(null) }
    if (told.isNotEmpty()) DText(told)
    admitted?.let { c -> Send("Send “${c.title}”", c.title) { "“${c.title}”. Open it in LockedIn → Study desk → Sharing → Received.\n" + Packs.wrap("collection", Collection.serializer(), Sharing.outgoing(c)) } }
    agree?.let { c ->
        CardBox {
            Text("Do you agree that ${c.by} publishes this?", style = MaterialTheme.typography.titleMedium)
            Text(c.title)
            c.pieces.forEach { DText("• ${it.a}" + if (it.b.isEmpty()) "" else " — ${it.b}") }
            DText("Your yes counts only for exactly this content.")
            Send("Yes, send my consent", "Consent: ${c.title}") { "I agree to “${c.title}”. Open this in LockedIn → Study desk → Sharing → Requests.\n" + Packs.wrap("consent", Sharing.Consent.serializer(), Sharing.Consent(c.id, s.v.name, Sharing.print(c))) }
            Link("Close") { agree = null }
        }
    }
    s.v.proposals.forEach { p ->
        val c = s.v.mine.find { it.id == p.content.id }
        CardBox {
            Text("${p.by} proposes a change to “${p.content.title}”", style = MaterialTheme.typography.titleMedium)
            if (p.why.isNotEmpty()) DText(p.why)
            if (c != null) Compare(c.pieces, p.content.pieces)
            Row {
                Link("Accept", c != null) { s.put(Sharing.accept(c!!, p, today())); s.edit { copy(proposals = proposals - p) } }
                Link("Decline") { s.edit { copy(proposals = proposals - p) } }
                Delete(p, "Block") { s.edit { copy(proposals = proposals.filter { it.account != p.account }, blocked = blocked + (p.account to p.by)) } }
            }
        }
    }
    s.v.reports.forEach { r ->
        var text by remember(r) { mutableStateOf("") }
        CardBox {
            Text("Report · ${r.title}", style = MaterialTheme.typography.titleMedium)
            Text(r.piece.a); DText(r.piece.b)
            DText(r.reason + if (r.name.isEmpty()) " · without a name" else " · from ${r.name}")
            DField("Correction for all readers", text, 400) { text = it }
            Row {
                Link("Publish the correction", text.isNotBlank() && s.v.mine.any { it.id == r.collection }) { s.put(Sharing.correct(s.v.mine.first { it.id == r.collection }, r, text.trim(), today())); s.edit { copy(reports = reports - r) } }
                Link("Close the report") { s.edit { copy(reports = reports - r) } }
            }
            DText("The correction does not say that there was a report.")
        }
    }
    if (s.v.proposals.isEmpty() && s.v.reports.isEmpty()) DText("Requests to join, proposals, reports and consent from other people arrive here.")
    Receive("Code from another person") { p ->
        told = ""
        admitted = null
        Packs.read(p, "request", Sharing.Request.serializer())?.let { r ->
            val (i, a) = Sharing.admit(s.v.invites.find { it.id == r.invite }, r, today(), s.v.blocked.keys)
            if (i != null) s.edit { copy(invites = invites.map { if (it.id == i.id) i else it }) }
            told = "${r.name.ifBlank { "Somebody" }}: ${a.says}"
            if (a == Sharing.Answer.Yes) admitted = s.v.mine.find { it.id == i?.collection }
            return@Receive null
        }
        Packs.read(p, "proposal", Sharing.Proposal.serializer())?.let { x ->
            if (x.account in s.v.blocked) return@Receive "You blocked this account."
            if (s.v.mine.find { it.id == x.content.id }?.right != Right.Remix) return@Receive "You do not accept changes to this collection."
            s.edit { copy(proposals = proposals.filter { !(it.account == x.account && it.content.id == x.content.id) } + x) }
            return@Receive null
        }
        Packs.read(p, "report", Sharing.Report.serializer())?.let { x -> if (x.account in s.v.blocked) return@Receive "You blocked this account."; s.edit { copy(reports = reports + x) }; return@Receive null }
        Packs.read(p, "agree", Collection.serializer())?.let { agree = it; return@Receive null }
        Packs.read(p, "consent", Sharing.Consent.serializer())?.let { x ->
            val c = s.v.mine.find { it.id == x.collection } ?: return@Receive "This consent is for a collection that is not on this phone."
            if (x.print != Sharing.print(c)) return@Receive "The content changed after ${x.name} agreed. Ask again."
            val name = c.people.find { it.equals(x.name, true) } ?: return@Receive "“${x.name}” is not in the list of contributors."
            s.put(c.copy(consent = c.consent + (name to x.print)))
            told = "$name agreed to “${c.title}”."
            return@Receive null
        }
        "This code belongs under Received or in Tutoring."
    }
}

// ---- Checks, history and settings ----

@Composable
private fun CheckFirst(s: Held<Desk>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var hidden by remember(text) { mutableStateOf<Set<Int>?>(null) }
    Head("Text or transcript")
    DField("Paste the text", text, 50_000) { text = it }
    val all = remember(text) { text.lines().filter { it.isNotBlank() }.let { l -> if (l.size == 1) l[0].split(Regex("(?<=[.!?])\\s+")) else l } }
    val risky = remember(all, s.v.full) { all.mapIndexedNotNull { i, l -> i.takeIf { Sharing.names(l, Sharing.Known(listOf(s.v.full, s.v.name))).isNotEmpty() } }.toSet() }
    val now = hidden ?: risky
    if (all.isNotEmpty()) {
        DText("Tick each line that you want to hide. The app already ticked ${risky.size} lines that can name a person.")
        all.forEachIndexed { i, l -> Tick(l, i in now) { on -> hidden = if (on) now + i else now - i } }
        Head("What the receiver sees")
        val out = Sharing.redact(all, now)
        CardBox { Text(out) }
        Send("Send this version", "Checked text") { out }
    }
    Head("Photo")
    DText("The app makes a new copy without the place, the time and the camera data. Your own photo does not change.")
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val f = withContext(Dispatchers.IO) { File(File(ctx.cacheDir, "share").apply { mkdirs() }, "photo.jpg").also { it.writeBytes(Photo.jpeg(ctx, uri, 3000)) } }
                val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
                ctx.startActivity(Trail.chooser(Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = android.content.ClipData.newRawUri("", u) }, "Photo without location"))
            } catch (e: Exception) { toast(ctx, "Could not read this photo.") }
        }
    }
    BigButton("Choose a photo and send a clean copy") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
private fun History() {
    val h = hold(Trail.shelf)
    DText("Everything that you gave to the share sheet, the clipboard or a QR code. Android does not tell the app which contact or app you choose after that.")
    val f = remember { DateTimeFormatter.ofPattern("d MMM HH:mm") }
    h.v.asReversed().forEach { DText("${java.time.Instant.ofEpochMilli(it.at).atZone(java.time.ZoneId.systemDefault()).format(f)} · ${it.what} · ${it.route}") }
    if (h.v.isEmpty()) DText("Nothing yet.") else Delete(text = "Clear the history") { h.set(emptyList()) }
}

@Composable
private fun Prefs(s: Held<Desk>) {
    var name by remember { mutableStateOf(s.v.name) }
    var full by remember { mutableStateOf(s.v.full) }
    DField("Name that other people see", name, 40) { name = it; s.edit { copy(name = it.trim()) } }
    DField("Your full name, only for the warning below", full, 80) { full = it; s.edit { copy(full = it.trim()) } }
    if (Sharing.reveals(name, full)) DText("⚠ This public name shows your full name.")
    Head("First audience for new items")
    Sharing.Kind.entries.forEach { k -> DText(k.label); Choices(Reach.entries.map { it.label }, (s.v.reach[k] ?: Reach.Me).label) { l -> s.edit { copy(reach = reach + (k to Reach.entries.first { it.label == l })) } } }
    Head("Open access")
    val today = today()
    val open = s.v.mine.filter { it.right == Right.Remix && it.reach != Reach.Me }
    open.forEach { c ->
        CardBox {
            Text(c.title + if (c.done) " · finished" else "", style = MaterialTheme.typography.titleMedium)
            DText("People can change copies and send proposals. ${s.v.invites.count { it.collection == c.id && Sharing.live(it, today) }} open invitations.")
            Link("Stop this") { s.put(c.copy(right = Right.View)); s.edit { copy(invites = invites.map { if (it.collection == c.id) it.copy(closed = true) else it }) } }
        }
    }
    if (open.isEmpty()) DText("No shared collection accepts changes.")
    Head("Blocked accounts")
    s.v.blocked.forEach { (id, n) -> Row { Text("$n · $id", Modifier.weight(1f)); Link("Unblock") { s.edit { copy(blocked = blocked - id) } } } }
    if (s.v.blocked.isEmpty()) DText("Nobody. You can block an account when it sends you a proposal.")
}
