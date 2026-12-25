package com.lockedin.morning.ui.way

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Homework
import com.lockedin.morning.learn.PracticeDesk
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.way.Way
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DLink
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.main.deskPages
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.AlertDialog
import com.lockedin.morning.ui.theme.extra
import java.time.Instant

private val tints = listOf(Color(0xff2f7fc1), Color(0xff2e8b57), Color(0xffb5682d), Color(0xff8059b5), Color(0xffb84a6b), Color(0xff4d7f86), Color(0xff8a7a2f), Color(0xff5868b8))

/** A name for people. */
internal fun pageName(route: String): String = Way.MAP.firstNotNullOfOrNull { (_, l) -> l.find { it.route == route }?.name } ?: when (val a = route.substringBefore('/')) {
    "desk" -> route.substringAfter('/').let { k -> if (k.startsWith("games-")) "Puzzle" else deskPages[k]?.first } ?: "Study desk"
    "video" -> "A lesson"; "text" -> "A text"; "settings" -> "Settings"; "find" -> "Search"; "review" -> "Study"; "exam" -> "An exam"; "tool" -> "A tool"; "studio" -> "Studio"; "actions" -> "Actions"; "saved-search" -> "Saved search"
    else -> a.replaceFirstChar(Char::uppercase)
}

@Composable
internal fun WayDesk(open: (String) -> Unit) {
    LaunchedEffect(Unit) { Way.load() }
    var tab by rememberSaveable { mutableStateOf("My way") }
    Choices(listOf("My way", "App map", "Inbox", "Page sets", "Undo", "Areas"), tab) { tab = it }
    when (tab) { "My way" -> Trail(open); "App map" -> AppMap(open); "Inbox" -> Todo(open); "Page sets" -> Sets(open); "Undo" -> Undo(); else -> Areas() }
}

@Composable
private fun Trail(open: (String) -> Unit) {
    val b = Way.now; val s = b.steps.filter { it.route != "desk/way" }
    DText("This is how you came here. The line starts at the last tab that you left.")
    if (s.isEmpty()) DText("Open some pages first.")
    s.forEachIndexed { i, x ->
        val task = x.route == b.task
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(14.dp)).clickable { open(x.route) }) {
            Canvas(Modifier.width(44.dp).fillMaxHeight()) {
                val c = Offset(size.width / 2, size.height / 2); val col = tints[0]
                if (i > 0) drawLine(col, Offset(c.x, 0f), c, 6f); if (i < s.lastIndex) drawLine(col, c, Offset(c.x, size.height), 6f)
                drawCircle(if (task) tints[2] else col, (if (task) 12 else 8).dp.toPx(), c)
            }
            Column(Modifier.padding(vertical = 12.dp)) { Text(pageName(x.route), style = MaterialTheme.typography.titleMedium); DText(listOfNotNull(if (task) "Your unfinished task" else null, x.why.ifEmpty { null }?.let { "Because of: $it" }).joinToString(" · ").ifEmpty { "Opened from the page before" }) }
        }
    }
    if (b.task.isNotEmpty()) Row { Link("Go to ${pageName(b.task)}") { open(b.task) }; Link("The task is finished") { Way.put(b.copy(task = "")) } }
    val pairs = b.next.entries.filter { it.value >= 3 }.sortedByDescending { it.value }.take(6)
    if (pairs.isNotEmpty()) { Head("Often together"); pairs.forEach { (k, n) -> val (x, y) = k.split('>'); DLink("${pageName(x)} → ${pageName(y)}", "$n times") { open(y) } } }
}

@Composable
private fun AppMap(open: (String) -> Unit) {
    var at by rememberSaveable { mutableIntStateOf(0) }
    val off = Way.now.off
    val all = Way.MAP.filter { it.first !in off }
    if (all.isEmpty()) return
    val (name, places) = all[at.coerceIn(all.indices)]
    DText("Tools for the same work, and the part of the app where each one is.")
    Choices(all.map { it.first }, name) { n -> at = all.indexOfFirst { it.first == n } }
    val m = rememberTextMeasurer(); val ink = MaterialTheme.colorScheme.onSurface; val areas = places.map { it.area }.distinct(); val card = extra.card
    Canvas(Modifier.fillMaxWidth().height((places.size * 62 + 20).dp).semantics { contentDescription = places.joinToString { "${it.name} in ${it.area}" } }) {
        val lx = size.width * .2f; val rx = size.width * .68f; val h = 62.dp.toPx()
        fun ay(i: Int) = size.height * (i + .5f) / areas.size
        places.forEachIndexed { i, p -> val k = areas.indexOf(p.area); val y = h * (i + .5f) + 10.dp.toPx(); drawPath(Path().apply { moveTo(lx, ay(k)); cubicTo(size.width * .42f, ay(k), size.width * .3f, y, rx - size.width * .28f, y) }, tints[k % tints.size], style = Stroke(6f)) }
        areas.forEachIndexed { k, a -> val y = ay(k); drawRoundRect(tints[k % tints.size], Offset(4f, y - 24.dp.toPx()), Size(lx * 1.75f, 48.dp.toPx()), CornerRadius(30f)); label(m, a, Offset(4f + lx * .875f, y), Color.White, 12, true) }
        places.forEachIndexed { i, p -> val y = h * (i + .5f) + 10.dp.toPx(); drawRoundRect(card, Offset(rx - size.width * .28f, y - 22.dp.toPx()), Size(size.width * .59f, 44.dp.toPx()), CornerRadius(26f)); label(m, p.name, Offset(rx, y), ink, 13) }
    }
    com.lockedin.morning.ui.ease.PartsList(areas.mapIndexed { k, a -> com.lockedin.morning.learn.ease.Parts.Part(a, .15f, (k + .5f) / areas.size) } + places.mapIndexed { i, p -> com.lockedin.morning.learn.ease.Parts.Part("${p.name} (${p.area})", .7f, (i + .5f) / places.size) })
    places.forEach { DLink(it.name, it.area) { open(it.route) } }
}

private class Task(val title: String, val detail: String, val route: String)

@Composable
private fun Todo(open: (String) -> Unit) {
    val p = Workflows.local
    val l by produceState<List<Task>?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { buildList {
            p.getString("next", "")?.takeIf { it.isNotBlank() }?.let { add(Task(p.getString("assignment", "").orEmpty().ifBlank { "Assignment" }, "Next: $it", "desk/draft")) }
            Homework.all().filter { it.open }.sortedBy { it.day }.forEach { add(Task(it.title, "Homework, ${it.dueIn(Time.todayDate())}", "homework")) }
            val id = p.getString("testId", "").orEmpty(); val paper = PracticeDesk.paper(p.getString("$id.raw", "").orEmpty())
            val open = paper.indices.count { p.getString("$id.score.$it", "").isNullOrBlank() }
            if (id.isNotEmpty() && open > 0) add(Task("Mock paper", "$open answers have no mark yet", "desk/mock"))
            com.lockedin.morning.learn.skill.Proof.shelf.load().asks.filter { it.state < 2 }.forEach { add(Task(it.text.take(80), "An open question", "desk/proof")) }
            com.lockedin.morning.learn.Parking.open().take(5).forEach { add(Task(it.text.take(80), "A parked thought", "parking")) }
            val appeals = p.all.keys.count { it.startsWith("appeal.") }; if (appeals > 0) add(Task("Question review", "$appeals quiz answers wait for a check", "desk/appeals"))
            val due = App.db.cards().all().count { !it.suspended && it.due <= Time.now() }; if (due > 0) add(Task("Review", if (due == 1) "1 card is new or due" else "$due cards are new or due", "cards"))
            com.lockedin.morning.learn.exam.ExamLab.shelf.load().let { b -> val s = b.syllabi.sumOf { x -> x.skills.count { it.state == 1 } }; if (s > 0) add(Task("Shaky skills", "$s skills in your syllabus are not sure", "desk/examlab")) }
        } }.getOrDefault(emptyList()) }
    }
    val x = l ?: return DText("Looking…")
    DText(if (x.isEmpty()) "Nothing is open. Well done." else "${x.size} open things from the whole app.")
    x.take(40).forEach { DLink(it.title, it.detail) { Way.because = "Your inbox"; open(it.route) } }
}

@Composable
private fun Sets(open: (String) -> Unit) {
    val b = Way.now
    val recent = b.steps.map { it.route }.filter { it != "desk/way" && it != "find" }.distinct().takeLast(8)
    var name by rememberSaveable { mutableStateOf("") }
    val pick = remember { mutableStateListOf<String>() }
    DText("Save the tools that you use together. An open set shows its pages in a bar at the bottom of the screen.")
    b.sets.forEach { (n, l) -> CardBox { Text(n, style = MaterialTheme.typography.titleMedium); DText(l.joinToString { pageName(it) }); Row { Link(if (b.set == n) "Close set" else "Open set") { Way.put(b.copy(set = if (b.set == n) "" else n)); if (b.set != n) open(l.first()) }; Delete(n) { Way.put(b.copy(sets = b.sets - n, set = if (b.set == n) "" else b.set)) } } } }
    Head("New set")
    val more = App.settings.deskPins.map { "desk/$it" }
    (recent + more).distinct().forEach { r -> Tick(pageName(r), r in pick) { if (it) pick += r else pick -= r } }
    if (recent.isEmpty() && more.isEmpty()) DText("Open the pages first, then come back.")
    DField("Name", name, 30) { name = it }
    Link("Save set", name.isNotBlank() && pick.size >= 2) { Way.put(b.copy(sets = b.sets + (name.trim() to pick.toList()))); name = ""; pick.clear() }
}

@Composable
private fun Undo() {
    val b = Way.now
    DText("Each change of tabs, pins and quick buttons keeps the state before it. Go back to any of the last 20.")
    val now = Way.look("")
    if (b.layouts.isEmpty()) DText("No change yet.")
    b.layouts.asReversed().forEach { l ->
        CardBox {
            Text("Before: ${l.what}", style = MaterialTheme.typography.titleMedium)
            DText(Instant.ofEpochMilli(l.at).atZone(Time.zone()).toLocalDateTime().toString().take(16).replace('T', ' ') + " · ${l.pins.size} pins, ${l.hidden.size} hidden tabs, ${l.mode}")
            Link("Restore", !Way.same(l, now)) { Way.remember("restore"); Way.restore(l) }
        }
    }
}

@Composable
private fun Areas() {
    val b = Way.now
    DText("Turn off areas that you never use. Their pages leave the Study desk, the map and the search. Your data stays.")
    Way.MAP.forEach { (n, l) -> CardBox { Tick(n, n !in b.off) { on -> Way.put(b.copy(off = if (on) b.off - n else b.off + n)) }; DText(l.joinToString { it.name }) } }
    DText("The emergency exit always works, also when “Focus” is off.")
}

/** The bar with the way back, the open set and the pages that often come next. */
@Composable
internal fun WayBar(route: String, open: (String) -> Unit) {
    val b = Way.now
    val back = if (com.lockedin.morning.learn.ease.Ease.now.wayBack) Way.back(b) else null
    val set = b.sets[b.set].orEmpty()
    if (back == null && set.isEmpty()) return
    Row(Modifier.clip(RoundedCornerShape(18.dp)).background(extra.cardHigh), verticalAlignment = Alignment.CenterVertically) {
        back?.let { (r, n) -> if (r != route) { Link("← ${pageName(r)} ($n steps back)") { open(r) }; Link("×") { Way.put(b.copy(task = "")) } } }
        set.take(4).forEach { r -> Link(if (r == route) "[${pageName(r).take(12)}]" else pageName(r).take(12)) { if (r != route) open(r) } }
        if (set.isNotEmpty()) Link("×") { Way.put(b.copy(set = "")) }
    }
}

/** Shortcuts at the end of a desk page. */
@Composable
internal fun OftenNext(route: String, open: (String) -> Unit) {
    val l = Way.often(Way.now, route)
    if (l.isEmpty()) return
    Head("Often next"); Row { l.forEach { r -> Link(pageName(r)) { Way.because = "You often open it after this page"; open(r) } } }
}

/** A link from outside arrives while the learner writes. */
@Composable
internal fun LeaveEditor(route: String, stay: () -> Unit, go: () -> Unit) = AlertDialog(
    stay, { Link("Open it") { go() } }, dismissButton = { Link("Stay here") { stay() } },
    title = { Text("Open ${pageName(route)}?") },
    text = { Column { LinkPreview(route); DText("You are writing now. Text that this page has not saved can be lost. Copy it first if you are not sure.") } },
)

@Composable
private fun LinkPreview(route: String) {
    val k = route.substringAfter("desk/", ""); val info = deskPages[k]
    val title by produceState(pageName(route), route) { if (route.startsWith("video/")) App.db.videos().get(route.substringAfter('/'))?.let { value = it.title } }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(extra.card).padding(16.dp)) { Column { Text(title, style = MaterialTheme.typography.titleMedium); DText(info?.second ?: Way.MAP.firstOrNull { (_, l) -> l.any { it.route == route } }?.let { "Area: ${it.first}" } ?: "A page of this app") } }
}

/** Before and after a setting, on a small drawn phone. */
@Composable
internal fun SettingPreview(title: String, desc: String?, on: Boolean, apply: () -> Unit, close: () -> Unit) {
    val t = (title + " " + desc.orEmpty()).lowercase()
    val kind = when { Regex("widget|home screen").containsMatchIn(t) -> "widget"; Regex("lock|lesson|morning|night|gate").containsMatchIn(t) -> "lock"; Regex("remind|notif|notice|recap|tell").containsMatchIn(t) -> "notice"; Regex("card|review|quiz|answer|type").containsMatchIn(t) -> "card"; Regex("timer|break|study|sound|focus").containsMatchIn(t) -> "timer"; Regex("dark|black|colou?r|theme|sky").containsMatchIn(t) -> "look"; else -> "page" }
    AlertDialog(close, { Link(if (on) "Turn off" else "Turn on") { apply() } }, dismissButton = { Link("Cancel") { close() } }, title = { Text(title) }, text = {
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { listOf(false, true).forEach { v -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Phone(kind, v); Text(if (v) "On" else "Off", color = if (v == on) tints[1] else extra.muted) } } }
            Text(when (kind) { "widget" -> "It changes your home screen."; "lock" -> "It changes the full screen that you see before other apps."; "notice" -> "It changes your notifications."; "card" -> "It changes cards and quizzes."; "timer" -> "It changes the study timer."; "look" -> "It changes the colours of all pages."; else -> "It changes a page in the app." })
            if (desc != null) DText(desc)
        }
    })
}

@Composable
private fun Phone(kind: String, on: Boolean) {
    val m = rememberTextMeasurer(); val ink = MaterialTheme.colorScheme.onSurface; val main = MaterialTheme.colorScheme.primary; val mute = extra.stroke
    Canvas(Modifier.size(110.dp, 200.dp)) {
        val dark = kind == "look" && on
        drawRoundRect(if (dark) Color(0xff10141f) else ink.copy(alpha = .06f), cornerRadius = CornerRadius(34f)); drawRoundRect(ink, cornerRadius = CornerRadius(34f), style = Stroke(5f))
        val w = size.width; val h = size.height
        fun line(y: Float, k: Float = .7f) = drawLine(mute, Offset(w * .15f, h * y), Offset(w * (.15f + k), h * y), 9f)
        when (kind) {
            "widget" -> { for (i in 0..7) drawRoundRect(mute, Offset(w * (.14f + (i % 4) * .19f), h * (.62f + (i / 4) * .14f)), Size(w * .14f, w * .14f), CornerRadius(8f)); if (on) { drawRoundRect(main, Offset(w * .12f, h * .15f), Size(w * .76f, h * .3f), CornerRadius(20f)); label(m, "LockedIn", Offset(w / 2, h * .3f), Color.White, 11, true) } }
            "lock" -> if (on) { drawRoundRect(main.copy(alpha = .9f), Offset(8f, 8f), Size(w - 16, h - 16), CornerRadius(30f)); label(m, "Lesson first", Offset(w / 2, h * .42f), Color.White, 12, true); drawRoundRect(Color.White, Offset(w * .25f, h * .08f), Size(w * .5f, h * .07f), CornerRadius(12f)); label(m, "Exit", Offset(w / 2, h * .115f), main, 9) } else { for (i in 0..11) drawRoundRect(mute, Offset(w * (.14f + (i % 4) * .19f), h * (.3f + (i / 4) * .16f)), Size(w * .14f, w * .14f), CornerRadius(8f)) }
            "notice" -> { line(.5f); line(.58f, .5f); if (on) { drawRoundRect(main, Offset(w * .08f, h * .08f), Size(w * .84f, h * .17f), CornerRadius(16f)); label(m, "Reminder", Offset(w / 2, h * .165f), Color.White, 11, true) } }
            "card" -> { drawRoundRect(mute, Offset(w * .12f, h * .18f), Size(w * .76f, h * .36f), CornerRadius(16f)); label(m, "?", Offset(w / 2, h * .36f), ink, 26, true); if (on) { drawRoundRect(main, Offset(w * .12f, h * .62f), Size(w * .76f, h * .12f), CornerRadius(12f)); label(m, "Change", Offset(w / 2, h * .68f), Color.White, 10, true) } else line(.68f) }
            "timer" -> { drawCircle(mute, w * .3f, Offset(w / 2, h * .4f), style = Stroke(12f)); if (on) drawArc(main, -90f, 250f, false, Offset(w * .2f, h * .4f - w * .3f), Size(w * .6f, w * .6f), style = Stroke(12f)); label(m, "25:00", Offset(w / 2, h * .4f), ink, 12, true) }
            else -> { line(.15f, .4f); drawRoundRect(if (on) main else mute, Offset(w * .12f, h * .22f), Size(w * .76f, h * .22f), CornerRadius(16f)); line(.55f); line(.63f, .5f); line(.71f, .6f) }
        }
    }
}
