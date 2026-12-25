package com.lockedin.morning.ui.focus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.core.Usage
import com.lockedin.morning.data.DayStat
import com.lockedin.morning.data.StudySession
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.focus.Slips
import com.lockedin.morning.learn.focus.Slips.Slip
import com.lockedin.morning.ui.ease.hatch
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.main.Choices
import com.lockedin.morning.ui.main.DField
import com.lockedin.morning.ui.main.DText
import com.lockedin.morning.ui.puzzle.label
import com.lockedin.morning.ui.theme.BigButton
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Data(val sessions: List<StudySession>, val days: List<DayStat>, val uses: List<Slips.Use>, val opens: List<Long>, val names: Map<String, String>)

private val main = Color(0xff2f7fc1)
private val warm = Color(0xffe07a4a)

@Composable
internal fun SlipDesk() {
    val ctx = LocalContext.current
    val b = hold(Slips.shelf)
    var tab by rememberSaveable { mutableStateOf("Note") }
    val d by produceState<Data?>(null) {
        value = withContext(Dispatchers.IO) {
            val today = Time.todayDate()
            val spans = if (Usage.allowed(ctx)) (0L..6L).flatMap { Usage.spans(ctx, today.minusDays(it)) }.filter { it.pkg != ctx.packageName } else emptyList()
            val from = today.minusDays(60).toString()
            Data(App.db.study().between(from, today.toString()), App.db.days().sinceNow(from), spans.map { Slips.Use(it.pkg, it.from, it.to) }, App.db.events().since("gate_open", Time.now() - 30 * 86_400_000L).map { it.t }, spans.map { it.pkg }.distinct().associateWith { Guard.appName(ctx, it) })
        }
    }
    DText("Count what pulls you away. All data stays on this phone. A pattern here shows two things together. It does not prove a cause.")
    Choices(listOf("Note", "Week map", "Return", "My guess", "Apps", "Free time", "Places", "Morning", "Reminders", "Week without XP"), tab) { tab = it }
    val x = d ?: return DText("Reading your data…")
    when (tab) {
        "Note" -> Note(b)
        "Week map" -> WeekMap(b.v.slips)
        "Return" -> Returns(b.v.slips)
        "My guess" -> Guess(b)
        "Apps" -> Apps(x)
        "Free time" -> Free(x)
        "Places" -> Places(b, x)
        "Morning" -> Mornings(b, x)
        "Reminders" -> Reminders(b, x)
        else -> Quiet(b, x)
    }
}

@Composable
private fun Note(b: Held<Slips.Book>) {
    val last = b.v.slips.lastOrNull()?.takeIf { Time.now() - it.at < 3 * 3_600_000L && it.back == 0L }
    fun put(s: Slip) = b.edit { copy(slips = slips.dropLast(1) + s) }
    if (last == null) {
        DText("Tap when something pulls you away, or when you notice that you left your task.")
        Slips.KINDS.forEach { k -> BigButton(k) { b.edit { copy(slips = (slips + Slip(Time.now(), k, place = stays.lastOrNull { it.to == 0L }?.place.orEmpty())).takeLast(1000)) } } }
    } else {
        CardBox {
            Text("${last.kind} · ${Time.hhmm(Slips.hour(last.at, Time.zone()) * 60 + Instant.ofEpochMilli(last.at).atZone(Time.zone()).minute)}", style = MaterialTheme.typography.titleMedium)
            DText("Why did it work on you?")
            Choices(Slips.REASONS, last.reason) { put(last.copy(reason = it)) }
            if (last.left == 0L) BigButton("I decide to leave it now") { put(last.copy(left = Time.now())) }
            BigButton("I am back at my task") { val t = Time.now(); put(last.copy(back = t, left = if (last.left == 0L) t else last.left)) }
            Delete(last.at, "Remove this entry") { b.edit { copy(slips = slips.dropLast(1)) } }
        }
    }
    val today = b.v.slips.filter { Time.dayOf(it.at) == Time.today() }
    if (today.isNotEmpty()) DText("Today: ${today.size}. " + today.groupingBy { it.kind }.eachCount().entries.joinToString { "${it.key} ${it.value}" })
}

@Composable
private fun WeekMap(all: List<Slip>) {
    val from = Time.todayDate().minusDays(6)
    val l = all.map { it to Instant.ofEpochMilli(it.at).atZone(Time.zone()).toLocalDate() }.filter { it.second >= from }
    if (l.isEmpty()) { DText("There are no notes for the last seven days."); return }
    val rows = (Slips.REASONS + "No reason").filter { r -> l.any { (it.first.reason.ifEmpty { "No reason" }) == r } }
    fun n(r: String, d: LocalDate) = l.count { it.first.reason.ifEmpty { "No reason" } == r && it.second == d }
    val max = rows.maxOf { r -> (0L..6L).maxOf { n(r, from.plusDays(it)) } }.coerceAtLeast(1)
    val m = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.fillMaxWidth().height((rows.size * 46 + 28).dp).semantics { contentDescription = rows.joinToString(". ") { r -> "$r: " + (0L..6L).joinToString { "${from.plusDays(it).dayOfWeek.name.take(3).lowercase()} ${n(r, from.plusDays(it))}" } } }) {
        val h = 46.dp.toPx(); val x0 = size.width * .32f; val w = (size.width - x0) / 7
        rows.forEachIndexed { y, r ->
            label(m, r, Offset(x0 / 2, h * (y + .5f)), ink, 11)
            for (i in 0L..6L) { val k = n(r, from.plusDays(i)); drawRoundRect(if (k == 0) ink.copy(alpha = .06f) else main.copy(alpha = .3f + .7f * k / max), Offset(x0 + i * w + 3, y * h + 3), Size(w - 6, h - 6), CornerRadius(12f)); if (k > 0) label(m, "$k", Offset(x0 + (i + .5f) * w, h * (y + .5f)), Color.White, 14, true) }
        }
        for (i in 0L..6L) label(m, from.plusDays(i).dayOfWeek.name.take(2), Offset(x0 + (i + .5f) * w, rows.size * h + 12.dp.toPx()), ink, 11)
    }
    val top = l.map { it.first.reason }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount().maxByOrNull { it.value }
    if (top != null) DText("Most common reason: ${top.key.lowercase()} (${top.value} times).")
}

private fun mins(ms: Long) = if (ms < 60_000) "${ms / 1000} s" else "%.0f min".format(ms / 60_000.0)

/** Bars with a direct label. */
@Composable
internal fun Bars(rows: List<Triple<String, Float, String>>) {
    val m = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurface
    val max = rows.maxOfOrNull { it.second }?.coerceAtLeast(.001f) ?: return
    rows.forEachIndexed { i, (name, v, text) ->
        DText("$name  ·  $text")
        Canvas(Modifier.fillMaxWidth().height(16.dp).semantics { contentDescription = "$name $text" }) { drawRoundRect(ink.copy(alpha = .08f), size = size, cornerRadius = CornerRadius(8f)); drawRoundRect(main, size = Size((size.width * v / max).coerceAtLeast(4f), size.height), cornerRadius = CornerRadius(8f)); hatch(i, Offset.Zero, Size((size.width * v / max).coerceAtLeast(4f), size.height)) }
    }
}

@Composable
private fun Returns(l: List<Slip>) {
    val r = Slips.returns(l)
    Head("Time until you are back at your task")
    if (r.isEmpty()) DText("The app needs three notes of the same kind with “I am back”.") else Bars(r.entries.sortedByDescending { it.value }.map { Triple(it.key, it.value.toFloat(), "${mins(it.value)}, ${l.count { s -> s.kind == it.key && s.back > s.at }} notes") })
    Head("From noticing to leaving")
    val g = Slips.gap(l)
    DText(if (g == null) "Tap “I decide to leave it now” when you leave a distraction." else "Usually ${mins(g)}. A shorter time shows that you decide sooner. The number of distractions can stay the same.")
}

@Composable
private fun Guess(b: Held<Slips.Book>) {
    val today = Time.today()
    val fixed = b.v.guessDay == today
    var pick by remember(b.v) { mutableStateOf(if (fixed) b.v.guess else emptyList()) }
    DText("Choose the hours in which you expect distractions today. Compare them in the evening.")
    @OptIn(ExperimentalLayoutApi::class) FlowRow { (6..23).forEach { h -> Tick("$h:00", h in pick) { on -> if (!fixed) pick = if (on) pick + h else pick - h } } }
    if (!fixed) { BigButton("Keep this guess for today", enabled = pick.isNotEmpty()) { b.edit { copy(guess = pick, guessDay = today) } }; return }
    val real = b.v.slips.filter { Time.dayOf(it.at) == today }.map { Slips.hour(it.at, Time.zone()) }
    val (hit, calm, surprise) = Slips.compare(b.v.guess, real)
    DText(if (real.isEmpty()) "No notes today yet." else "As expected: ${hit.joinToString { "$it:00" }.ifEmpty { "none" }}\nCalmer than expected: ${calm.joinToString { "$it:00" }.ifEmpty { "none" }}\nA surprise: ${surprise.joinToString { "$it:00" }.ifEmpty { "none" }}")
}

@Composable
private fun NeedUse() { val ctx = LocalContext.current; DText("This page needs the usage access of Android. The records stay on the phone."); BigButton("Open the setting") { Usage.ask(ctx) } }

@Composable
private fun Apps(x: Data) {
    if (x.uses.isEmpty()) { NeedUse(); return }
    val week = Time.now() - 7 * 86_400_000L
    val s = x.sessions.filter { it.t >= week }.map { it.t..(it.t + it.sec * 1000L) to it.reached }
    val r = Slips.before(x.uses, s)
    Head("Open during study sessions that ended early")
    if (s.size < 3) DText("The app needs three study sessions in the last seven days. You have ${s.size}.")
    else if (r.isEmpty()) DText("No app was open in two or more sessions.")
    else Bars(r.entries.sortedByDescending { it.value.second * 100 / it.value.first }.take(8).map { (a, n) -> Triple(x.names[a] ?: a, n.second.toFloat() / n.first, "${n.second} of ${n.first} sessions ended early") })
    val all = s.count { !it.second }
    if (s.size >= 3) DText("For comparison: $all of ${s.size} sessions ended early in total.")
    Head("Open and closed within ten seconds")
    val f = Slips.flicks(x.uses)
    if (f.isEmpty()) DText("No app did this five times or more in seven days.") else Bars(f.take(8).map { Triple(x.names[it.first] ?: it.first, it.second.toFloat(), "${it.second} times") })
}

@Composable
private fun Free(x: Data) {
    if (x.uses.isEmpty()) { NeedUse(); return }
    val day = Usage.start(Time.todayDate())
    val from = day + 8 * 3_600_000L
    val to = minOf(Time.now(), day + 22 * 3_600_000L)
    if (to - from < 3_600_000L) { DText("Come back after 9:00. This page counts from 8:00 to 22:00."); return }
    val uses = x.uses.filter { it.to > from }
    val (now, without) = Slips.cost(uses, from, to)
    val ink = MaterialTheme.colorScheme.onSurface
    DText("Free spans of 25 minutes or more today: ${now.first}, together ${now.second} min.")
    Canvas(Modifier.fillMaxWidth().height(56.dp).semantics { contentDescription = "Day line with ${uses.size} visits" }) { drawRoundRect(main.copy(alpha = .25f), size = size, cornerRadius = CornerRadius(12f)); uses.forEach { u -> val a = ((maxOf(u.from, from) - from).toFloat() / (to - from)) * size.width; val e = ((minOf(u.to, to) - from).toFloat() / (to - from)) * size.width; drawRect(if (u.to - u.from < 180_000) warm else ink.copy(alpha = .5f), Offset(a, 0f), Size((e - a).coerceAtLeast(3f), size.height)) } }
    DText("Orange: ${uses.count { it.to - it.from < 180_000 }} visits under three minutes. Without them, you would have ${without.first} free spans with ${without.second} min.")
    if (without.second > now.second) Text("Short visits cut ${without.second - now.second} min out of your free spans.", style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Places(b: Held<Slips.Book>, x: Data) {
    val now = b.v.stays.lastOrNull { it.to == 0L }
    var name by rememberSaveable { mutableStateOf("") }
    DText("Name the place where you study. The app does not read your location.")
    if (now == null) {
        val old = b.v.stays.map { it.place }.distinct()
        if (old.isNotEmpty()) Choices(old, name) { name = it }
        DField("Place", name, 40) { name = it }
        BigButton("I am here now", enabled = name.isNotBlank()) { b.edit { copy(stays = (stays + Slips.Stay(name.trim(), Time.now())).takeLast(300)) } }
    } else BigButton("I leave: ${now.place}") { b.edit { copy(stays = stays.map { if (it == now) it.copy(to = Time.now()) else it }) } }
    val r = Slips.rates(b.v.slips, b.v.stays, x.sessions.map { it.t..(it.t + it.sec * 1000L) }, Time.now())
    if (r.isEmpty()) DText("The app needs one hour of study sessions in a place.") else Bars(r.entries.sortedBy { it.value.second }.map { (p, v) -> Triple(p, v.second.toFloat(), "%.1f interruptions in each hour, %.1f h of study".format(v.second, v.first)) })
}

@Composable
private fun Mornings(b: Held<Slips.Book>, x: Data) {
    val habits by produceState(emptyList<com.lockedin.morning.data.Habit>() to emptyList<com.lockedin.morning.data.HabitMark>()) { value = withContext(Dispatchers.IO) { App.db.grow().habitsNow() to App.db.grow().marksNow(Time.daysAgo(60)) } }
    var id by rememberSaveable { mutableLongStateOf(-1) }
    Head("Days with and without a morning habit")
    if (habits.first.isEmpty()) DText("Add your morning routine as a habit first.")
    else {
        Choices(habits.first.map { it.name }, habits.first.find { it.id == id }?.name.orEmpty()) { n -> id = habits.first.first { it.name == n }.id }
        val done = habits.second.filter { it.habitId == id && it.done }.mapNotNull { Time.parse(it.day) }.toSet()
        if (id >= 0) listOf<Triple<String, String, (DayStat) -> Int>>(Triple("Minutes in distracting apps", "min") { it.distractSec / 60 }, Triple("Minutes of focus", "min") { it.focusMin }).forEach { (t, u, f) ->
            val s = Slips.routine(x.days.filter { it.day < Time.today() }.mapNotNull { d -> Time.parse(d.day)?.let { it to f(d) } }.toMap(), done)
            if (s == null) DText("$t: the app needs three days with and three days without the habit, on workdays or on weekends.") else { DText(t); Bars(listOf(Triple("With the habit, ${s.nWith} days", s.with.toFloat(), "%.0f $u".format(s.with)), Triple("Without, ${s.nWithout} days", s.without.toFloat(), "%.0f $u".format(s.without)))) }
        }
        DText("The app compares workdays only with workdays, and weekends only with weekends.")
    }
    Head("Short and long morning lessons")
    Watch(b)
    val q = Slips.queue(b.v.dawns)
    if (q == null) DText("${b.v.dawns.size} mornings recorded. The app needs three short and three long ones.") else Bars(listOf(Triple("Shorter lessons, ${q.first.second} mornings", q.first.first.toFloat(), "${q.first.first}% finished before you leave"), Triple("Longer lessons, ${q.second.second} mornings", q.second.first.toFloat(), "${q.second.first}% finished before you leave")))
}

@Composable
private fun Watch(b: Held<Slips.Book>) = Tick("Record times of lessons, reminders and earned minutes", b.v.watch) { b.edit { copy(watch = it) } }

@Composable
private fun Reminders(b: Held<Slips.Book>, x: Data) {
    Watch(b)
    val since = Time.now() - 6 * 86_400_000L
    val wake = 6 * 16 * 3_600_000L
    Head("After a reminder of this app")
    if (x.uses.isEmpty()) NeedUse()
    else {
        val g = b.v.marks.filter { it.kind != "earn" && it.at >= since }.groupBy { it.kind }.mapNotNull { (k, l) -> Slips.after(l.map { it.at }, x.uses.filter { it.from >= since }, wake)?.let { Triple(k, it, l.size) } }
        if (g.isEmpty()) DText("The app needs five reminders of the same kind in six days.")
        g.forEach { (k, v, n) -> DText(k); Bars(listOf(Triple("Ten minutes after it", v.first.toFloat(), "%.1f app openings, $n reminders".format(v.first)), Triple("Usual ten minutes", v.second.toFloat(), "%.1f app openings".format(v.second)))); if (v.first > v.second * 1.5) DText("More openings than usual follow this reminder. Try a week without it.") }
    }
    Head("After you earn minutes")
    val p = Slips.spentAtOnce(b.v.marks.filter { it.kind == "earn" }.map { it.at }, x.opens)
    DText(if (p == null) "The app needs five times when you earned minutes." else "In $p% of the cases, you opened a gated app within ten minutes.")
}

@Composable
private fun Quiet(b: Held<Slips.Book>, x: Data) {
    val today = Time.todayDate()
    val from = Time.parse(b.v.quietFrom)
    fun set(d: String) { b.edit { copy(quietFrom = d) }; Slips.quietChanged() }
    DText("For seven days, the app gives no XP. Your lessons, cards and streak stay. Then you see which habits continue without points.")
    if (from == null || today >= from.plusDays(7)) BigButton("Start seven days without XP") { set(today.toString()) }
    else { Text("Day ${today.toEpochDay() - from.toEpochDay() + 1} of 7", style = MaterialTheme.typography.headlineSmall); BigButton("Stop now") { set("") } }
    if (from != null) {
        val len = (today.toEpochDay() - from.toEpochDay() + 1).coerceIn(1, 7)
        fun sum(a: LocalDate, f: (DayStat) -> Int) = x.days.filter { Time.parse(it.day)?.let { d -> d >= a && d < a.plusDays(len) } == true }.sumOf(f)
        listOf<Pair<String, (DayStat) -> Int>>("Lessons" to { it.lessons }, "Reviews" to { it.reviews }, "Focus minutes" to { it.focusMin }).forEach { (n, f) -> val old = sum(from.minusDays(7), f); val new = sum(from, f); DText(n); Bars(listOf(Triple("Week with XP", old.toFloat(), "$old"), Triple("Week without XP", new.toFloat(), "$new"))) }
        DText("The app compares the first $len ${if (len == 1L) "day" else "days"} of both weeks.")
    }
}
