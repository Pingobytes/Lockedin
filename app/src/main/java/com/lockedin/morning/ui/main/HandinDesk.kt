package com.lockedin.morning.ui.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.TermPlan
import com.lockedin.morning.learn.coach.Handin
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import java.io.File
import java.time.LocalDateTime

/** Codes from other people: a request for approval, an answer, or a meaning for a term. */
@Composable
private fun Codes(s: Held<Handin.State>) = Receive("Code from another person") { p ->
    Packs.read(p, "ask", Handin.Ask.serializer())?.let { a -> s.edit { copy(asked = asked.filterNot { it.task == a.task && it.stage == a.stage } + a) }; return@Receive null }
    Packs.read(p, "reply", Handin.Reply.serializer())?.let { r -> s.edit { copy(replies = replies.filterNot { it.task == r.task && it.stage == r.stage } + r) }; return@Receive null }
    Packs.read(p, "term", Handin.Term.serializer())?.let { t -> s.edit { copy(terms = if (terms.any { it.task == t.task && it.word.equals(t.word, true) }) terms.map { if (it.task == t.task && it.word.equals(t.word, true)) Handin.merge(it, t) else it } else terms + t) }; return@Receive null }
    "This code is for another page."
}

/** Each stage needs the answer of a person before the next one opens. */
@Composable
internal fun Approvals(task: String, stages: List<String>, draft: String) {
    val s = hold(Handin.shelf); val ctx = LocalContext.current; var me by rememberSaveable { mutableStateOf(App.settings.name) }
    val gates = Handin.gates(task, stages, draft, s.v.replies)
    CardBox { Head("Approval from another person"); DText("Send the draft of a stage. The other person approves it in their LockedIn app and sends a code back. A changed draft needs a new approval.")
        gates.forEach { (g, x) -> val r = s.v.replies.lastOrNull { it.task == task && it.stage == g }
            Text("$g · " + when (x) { Handin.Gate.OPEN -> "approved by ${r?.by} on ${r?.day}"; Handin.Gate.WAITS -> "waits for an answer"; Handin.Gate.NO -> "not approved by ${r?.by}"; Handin.Gate.CHANGED -> "the draft changed after the approval"; Handin.Gate.BLOCKED -> "opens after the stage before it" }, color = if (x == Handin.Gate.OPEN) tone.Mint else if (x == Handin.Gate.NO) tone.Rose else extra.muted)
            if (!r?.note.isNullOrBlank()) DText("“${r?.note}”")
            if (x != Handin.Gate.OPEN && x != Handin.Gate.BLOCKED && draft.isNotBlank()) Send("Ask for “$g”", "Approval of $task") { "Please check “$task”, stage “$g”. Open the code in LockedIn: Study desk, Assignment, Revision.\n" + Packs.wrap("ask", Handin.Ask.serializer(), Handin.Ask(task, g, Handin.mark(draft), draft.take(60_000))) } }
        if (stages.isEmpty()) DText("Write the stages above first."); BigButton("Hand in the draft", enabled = draft.isNotBlank() && gates.all { it.second == Handin.Gate.OPEN }) { sendText(ctx, draft, task) }
        if (gates.any { it.second != Handin.Gate.OPEN }) DText("The button opens when all stages are approved.") }
    Codes(s)
    s.v.asked.forEach { a -> CardBox { Head("Please check: ${a.task}"); DText("Stage: ${a.stage}"); var open by remember(a) { mutableStateOf(false) }; var note by remember(a) { mutableStateOf("") }; Link(if (open) "Close the text" else "Read the text") { open = !open }; if (open) Text(a.text); DField("Your name", me, 40) { me = it }; DField("Comment", note, 300) { note = it }
        if (me.isNotBlank()) listOf(true to "Approve", false to "Do not approve").forEach { (ok, t) -> Send(t, "Answer for ${a.task}") { "${if (ok) "Approved" else "Not approved"}: ${a.task}, ${a.stage}\n" + Packs.wrap("reply", Handin.Reply.serializer(), Handin.Reply(a.task, a.stage, a.mark, me.trim(), ok, Time.today(), note.trim())) } }
        Delete(a, "Remove") { s.edit { copy(asked = asked - a) } } } }
}

/** A group chooses one meaning. It is agreed when all people chose the same one. */
@Composable
internal fun Meanings(task: String) {
    val s = hold(Handin.shelf); var me by rememberSaveable { mutableStateOf(App.settings.name) }; var word by rememberSaveable { mutableStateOf("") }
    Head("One meaning for the group"); DField("Your name", me, 40) { me = it }; DField("Disputed term", word, 60) { word = it }; Link("Add the term", word.isNotBlank()) { s.edit { copy(terms = terms + Handin.Term(task, word.trim(), 3)) }; word = "" }
    s.v.terms.filter { it.task == task }.forEach { t -> fun set(n: Handin.Term?) = s.edit { copy(terms = terms.mapNotNull { if (it == t) n else it }) }
        CardBox { Head(t.word); com.lockedin.morning.ui.puzzle.Fine("People in the group", t.people, 2, 12) { v -> set(t.copy(people = v)) }
            t.options.forEach { o -> val n = t.votes.filterValues { it == o }.keys; Tick(o, t.votes[me.trim()] == o) { on -> if (me.isNotBlank()) set(t.copy(votes = if (on) t.votes + (me.trim() to o) else t.votes - me.trim())) }; if (n.isNotEmpty()) DText("Chosen by ${n.joinToString()}") }
            var x by remember(t.word) { mutableStateOf("") }; DField("Another meaning", x, 200) { x = it }; Link("Suggest it", x.isNotBlank()) { set(t.copy(options = (t.options + x.trim()).distinct())); x = "" }
            val a = Handin.agreed(t); Text(if (a != null) "Agreed: $a" else "${t.votes.size} of ${t.people} people chose. ${t.votes.values.distinct().size} meanings are open.", color = if (a != null) tone.Mint else tone.Gold)
            Send("Send to the group", "Meaning of ${t.word}") { "Which meaning of “${t.word}” do we use? Open the code in LockedIn, choose, and send it back.\n" + Packs.wrap("term", Handin.Term.serializer(), t) }; Delete(t.word) { set(null) } } }
    Codes(s)
}

/** The preparation that a moved assessment touches, before the plan changes. */
@Composable
internal fun MovedPlan(old: TermPlan.Unit, new: TermPlan.Unit, moves: List<Handin.Move>, done: (Boolean) -> Unit) {
    CardBox { Head("“${new.topic}” moved to ${new.date}"); DText("Only the preparation of this assessment changes.")
        moves.forEach { m -> Text("${m.block.topic} · ${m.block.date} ${m.block.start} → ${m.to?.let { "${it.toLocalDate()} ${it.toLocalTime()}" } ?: "no free place"}", color = if (m.to == null) tone.Rose else tone.Mint) }
        if (moves.isEmpty()) DText("No block must move.")
        if (new.kind == "Oral" || new.partner.isNotBlank()) { DText("Your partner needs the new time: ${new.partner}"); Send("Write to the partner", "New time") { Handin.partner(new, moves.firstNotNullOfOrNull { it.to }) } }
        Row { if (moves.any { it.to != null }) Link("Change the plan") { done(true) }; Link(if (moves.any { it.to != null }) "Leave it as it is" else "OK") { done(false) } } }
}

/** A photo or a file as proof of work that you did somewhere else. The text holds the name of the copy. */
@Composable
internal fun ProofFile(text: String, change: (String) -> Unit) {
    val ctx = LocalContext.current; val dir = remember { File(ctx.applicationContext.filesDir, "own").apply { mkdirs() } }; val name = Regex("\\[file:([^\\]]+)\\]").find(text)?.groupValues?.get(1)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) runCatching {
        val n = Time.now().toString(36) + "-" + (ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "document").filter { it.isLetterOrDigit() || it in "._-" }.takeLast(50)
        val f = File(dir, n); ctx.contentResolver.openInputStream(u)!!.use { i -> f.outputStream().use { o -> val b = ByteArray(65536); var all = 0L; while (true) { val r = i.read(b); if (r < 0) break; all += r; check(all <= 20_000_000) { "The file is larger than 20 MB." }; o.write(b, 0, r) } } }
        name?.let { File(dir, it).delete() }; change((text.replace(Regex("\\s*\\[file:[^\\]]+\\]"), "") + " [file:$n]").trim()) }.onFailure { com.lockedin.morning.core.toast(ctx, it.message ?: "The file could not be copied.") } }
    if (name == null) Link("Attach a certificate or a photo") { pick.launch(arrayOf("application/pdf", "image/*")) }
    else { DText("Attached: ${name.substringAfter('-')}" + if (File(dir, name).exists()) "" else " · the file is not on this phone"); Row { Link("Replace") { pick.launch(arrayOf("application/pdf", "image/*")) }; Delete(name, "Remove the file") { File(dir, name).delete(); change(text.replace(Regex("\\s*\\[file:[^\\]]+\\]"), "")) } } }
}
