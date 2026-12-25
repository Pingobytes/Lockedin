package com.lockedin.morning.ui.main

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Safety
import com.lockedin.morning.learn.*
import com.lockedin.morning.ui.kit.*
import com.lockedin.morning.ui.puzzle.Fine
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cards on Today: one question for a missed lesson, and a task for the minutes that you saved. */
@Composable
internal fun DawnCards() {
    val s = App.settings; val now = Time.minuteOfDay(); val today = Time.today()
    var v by remember { mutableIntStateOf(0) }
    val st = remember(v) { Dawn.state }
    val done = watch(App.lock) { App.lock.completedDay } == today
    if (s.onboarded && Dawn.missed(now, s.windowEndHour * 60, done, st.recallDay == today, s.enabled && s.lessonLock)) OneRecall { v++ }
    if (done && s.smartMorning && now < Workflows.leave(Time.todayDate())) {
        val left = Dawn.saved(now, Workflows.leave(Time.todayDate()), Workflows.reserve())
        val t = Dawn.fit(st.small, left, today)
        if (left >= 5 && t != null) CardBox { Head("You have $left free minutes"); Text("${t.name} takes ${t.minutes} min."); Row { Link("Done") { Dawn.edit { d -> d.copy(small = d.small.map { if (it == t) it.copy(done = today) else it }) }; v++ }; Link("Not today") { Dawn.edit { d -> d.copy(small = d.small.map { if (it == t) it.copy(done = today) else it }) }; v++ } } }
    }
}

/** In place of a missed lesson: one question about the last lesson. */
@Composable
private fun OneRecall(close: () -> Unit) {
    val q by produceState<Pair<String, Card>?>(null) { value = withContext(Dispatchers.IO) { runCatching { val last = App.db.videos().doneNow().firstOrNull { !it.id.startsWith("study-") } ?: return@runCatching null
        App.db.cards().all().filter { it.videoId == last.id && !it.suspended }.minByOrNull { it.stability }?.let { last.title to it } }.getOrNull() } }
    val (title, c) = q ?: return
    var show by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    CardBox {
        Head("No lesson this morning? One question is enough."); DText("From $title"); Text(c.front)
        if (!show) Link("Show the answer") { show = true } else { Text(com.lockedin.morning.core.Listen.answer(c)); Row { listOf("I knew it" to 3, "I did not know it" to 1).forEach { (t, r) -> Link(t) { Dawn.edit { it.copy(recallDay = Time.today()) }; scope.launch { Lessons.rate(c, r); close() } } } } }
        if (!show) Link("Not today") { Dawn.edit { it.copy(recallDay = Time.today()) }; close() }
    }
}

@Composable
internal fun DawnDesk() {
    var st by remember { mutableStateOf(Dawn.state) }
    fun put(f: (Dawn.State) -> Dawn.State) { Dawn.edit(f); st = Dawn.state }
    var tab by rememberSaveable { mutableStateOf("Leave by") }
    Choices(listOf("Leave by", "Alarm names", "Messages first", "Only listen", "Short tasks", "Free day"), tab) { tab = it }
    val ctx = LocalContext.current; val scope = rememberCoroutineScope()
    when (tab) {
        "Leave by" -> {
            DText("Say when you must leave, for example: I must leave at half past eight.")
            var text by rememberSaveable { mutableStateOf("") }
            DField("When must you leave?", text, 120) { text = it }
            MicButton { text = it }
            val now = Time.minuteOfDay(); val at = remember(text) { Dawn.time(text, now) }
            if (text.isNotBlank() && at == null) DText("The app did not find a time in this sentence.")
            if (at != null) {
                val free = at - now - Workflows.reserve(); val quiz = ((Workflows.quizMs() + 59_999) / 60_000).toInt(); val video = free - quiz
                CardBox { Head("Leave at ${Time.hhmm(at)}"); Text(if (free <= 0) "There is no time for a lesson." else if (video < 1) "$free min are too short for a lesson and a quiz." else "$video min for the lesson, $quiz min for the quiz, ${Workflows.reserve()} min to get ready and walk.")
                    val films = allToons()
                    val pick = remember(films, video) { if (video < 1) emptyList() else Discovery.fitWithin(films, Toons.seen(), video * 60_000L + 45_000, Time.todayDate().toEpochDay()) }
                    if (pick.isNotEmpty()) { DText("Drawn lessons that fit: " + pick.joinToString { it.title })
                        BigButton("Use this time today") { Workflows.local.edit().putString("override", Time.today()).putInt("special", at).apply(); App.settings.smartMorning = true; Guard.startLesson(ctx, locking = false, requested = Toons.PREFIX + pick.joinToString("+") { it.id }) } } }
            }
        }
        "Alarm names" -> {
            DText("Give an alarm a name in your clock app, for example Gym. When it rings, LockedIn uses the routine with this name. The app reads the name from the notification of the alarm.")
            if (!com.lockedin.morning.guard.Inbox.allowed(ctx)) Link("Allow the app to see notifications") { com.lockedin.morning.guard.Inbox.ask(ctx) }
            var name by rememberSaveable { mutableStateOf("") }; var first by rememberSaveable { mutableStateOf("") }; var lesson by rememberSaveable { mutableStateOf(true) }
            DField("Name of the alarm", name, 40) { name = it }; DField("First task (optional)", first, 120) { first = it }; Tick("Lesson on these mornings", lesson) { lesson = it }
            BigButton("Save", enabled = name.isNotBlank()) { put { d -> d.copy(wakes = d.wakes.filter { !it.label.equals(name.trim(), true) } + Dawn.Wake(name.trim(), first.trim(), lesson)) }; name = ""; first = "" }
            st.wakes.forEach { w -> CardBox { Text(w.label); DText(listOf(if (w.first.isBlank()) "" else "First: ${w.first}", if (w.lesson) "with a lesson" else "no lesson").filter { it.isNotEmpty() }.joinToString(" · ")); Delete(w) { put { d -> d.copy(wakes = d.wakes - w) } } } }
            if (st.rangDay == Time.today()) DText("Today “${st.rang}” rang.")
        }
        "Messages first" -> {
            val from = App.settings.windowStartHour * 60; var n by remember { mutableIntStateOf(Workflows.local.getInt("inbox", 0)) }
            DText("In this time no lock and no gate of LockedIn stops you. Read the messages of the night, then the morning starts.")
            Fine("Minutes from ${Time.hhmm(from)}", n, 0, 60, "min") { n = it; Workflows.local.edit().putInt("inbox", it).apply() }
            Tick("Keep all apps free in this time", st.inboxFree) { on -> put { it.copy(inboxFree = on) } }
            if (st.inboxFree && n > 0) DText("Free from ${Time.hhmm(from)} to ${Time.hhmm(from + n)}.")
        }
        "Only listen" -> {
            DText("A morning without a screen: the phone reads one drawn lesson aloud. There is no question. After it starts, the morning lock and the lesson of today are off. Put the phone away.")
            val films = allToons(); var id by rememberSaveable { mutableStateOf("") }
            val sorted = remember(films) { films.sortedBy { it.id in Toons.seen() }.take(8) }
            Choices(sorted.map { it.title }, sorted.firstOrNull { it.id == id }?.title ?: "") { t -> id = sorted.first { it.title == t }.id }
            BigButton("Listen now", enabled = sorted.any { it.id == id }) {
                val l = sorted.first { it.id == id }
                val cards = l.says.map { it.text }.filter { it.isNotBlank() }.chunked(2).map { Card(videoId = Toons.PREFIX + l.id, kind = "listen", front = it[0], back = it.getOrElse(1) { "." }) }
                com.lockedin.morning.core.Listen.start(ctx, cards); Dawn.edit { it.copy(heardDay = Time.today()) }; st = Dawn.state; App.lock.completedDay = Time.today(); com.lockedin.morning.guard.Morning.stop(); Progress.log("lesson_end", "Listened without a screen", l.title)
            }
            if (st.heardDay == Time.today()) { DText("Today you only listen."); Link("Stop the voice") { com.lockedin.morning.core.Listen.stop() } }
        }
        "Short tasks" -> {
            DText("If a lesson ends early, Today shows the task that fits into the saved minutes.")
            var name by rememberSaveable { mutableStateOf("") }; var min by rememberSaveable { mutableIntStateOf(10) }
            DField("Task", name, 80) { name = it }; Fine("Minutes", min, 2, 45, "min") { min = it }
            BigButton("Add", enabled = name.isNotBlank()) { put { it.copy(small = it.small + Dawn.Small(name.trim(), min)) }; name = "" }
            st.small.forEach { t -> Row { Tick("${t.name} · ${t.minutes} min", t.done == Time.today()) { on -> put { d -> d.copy(small = d.small.map { if (it == t) it.copy(done = if (on) Time.today() else "") else it }) } }; Delete(t) { put { it.copy(small = it.small - t) } } } }
            Head("Errand for tomorrow morning")
            var e by rememberSaveable { mutableStateOf("") }; DField("What do you have to do?", e, 120) { e = it }
            Link("Add to tomorrow", e.isNotBlank()) { Dawn.add(Time.todayDate().plusDays(1), e); e = "" }
            val note = remember(e, st) { MorningRoster.load().note(Time.todayDate().plusDays(1)) }; if (note.isNotBlank()) DText("Tomorrow first: $note")
        }
        else -> {
            DText("On a public holiday there is no lesson lock and no morning lock. The first reminder of a day has a button for it too.")
            var v by remember { mutableIntStateOf(0) }
            val t = Time.todayDate(); key(v) { listOf(t to "Today", t.plusDays(1) to "Tomorrow").forEach { (d, n) -> Tick("$n is a public holiday", Safety.isHoliday(d)) { on -> Safety.holiday(d, on); v++ } } }
        }
    }
}
