package com.lockedin.morning.ui.main

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Genres
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.learn.*
import com.lockedin.morning.learn.quiz.MixUps
import com.lockedin.morning.ui.theme.*
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun DeskBar(simple: Boolean, open: (String) -> Unit, learn: () -> Unit) {
    val ctx = LocalContext.current
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { open("desk/home") }) { Text("Study desk") }
            TextButton(onClick = { App.settings.oneCard = !simple }) {
                Text(if (simple) "Full Today" else "One card")
            }
            TextButton(
                onClick = {
                    ctx.startActivity(
                        android.content.Intent(
                            ctx,
                            com.lockedin.morning.guard.PauseActivity::class.java,
                        )
                    )
                }
            ) {
                Text("Pause all")
            }
        }
        val pass = watch(App.lock) { App.lock.passStartedAt }
        if (pass > 0 && com.lockedin.morning.guard.Passes.active() != null)
            DLink("Finish app visit", "Change purpose or end early and keep unused time") {
                open("desk/passes")
            }
        if (Workflows.local.getBoolean("work.pending", false))
            DLink("Return to work session", "Continue, record progress or finish") {
                open("desk/session")
            }
        val maintenance = Workflows.local.getLong("habit.maintenance", 0L)
        if (maintenance in 1L..Time.todayDate().toEpochDay())
            DLink("Habit maintenance", "Check whether your routine still happens on its own") {
                open("desk/habit")
            }
        MorningNote()
        RuleBanner(open)
        ProfileLine()
        SafetyCards(open)
        DawnCards()
        val interrupted by Guard.interrupted.collectAsState()
        if (interrupted.isNotBlank()) {
            val lesson = savedLessons().find { it.video.id == interrupted }
            if (lesson != null) {
                DText("Your lesson was interrupted. Continue unlocked whenever you’re ready.")
                TextButton(onClick = { Guard.resumeVideo(ctx, lesson.video) }) {
                    Text("Resume " + lesson.video.title)
                }
                TextButton(onClick = { Guard.interrupted.value = "" }) { Text("Stay unlocked") }
            }
        }
        if (simple) {
            DText(
                if (!App.settings.enabled || App.settings.isPaused()) "Restrictions off"
                else if (Guard.lessonHolding()) "Lesson locked" else "No lesson lock active"
            )
            TextButton(onClick = learn) { Text("Choose another activity") }
        }
    }
}

internal val deskPages =
    linkedMapOf(
        "concept" to
            ("Concept map" to "Build and recall ideas, trace evidence and plan tomorrow’s study"),
        "repair" to
            ("Mistake notebook" to "Learn from missed cards, repair steps and retest corrections"),
        "reviewlab" to ("Card order and ideas" to "Rules for the order, spoken recall, evidence, near misses, maps and photos"),
        "reviews" to
            ("Review planner" to
                "Forecast time, spread overdue cards, pause a source or set an exam cap"),
        "session" to
            ("Work session" to "Set a stopping point, capture progress and compare focus ratings"),
        "quiet" to ("Quiet start" to "Return to your work without opening a feed"),
        "passes" to
            ("App passes" to
                "Finish an app visit, plan catch-up time, personalise prompts or check usage"),
        "rules" to
            ("Restriction check" to
                "Simulate a day, set temporary exceptions and try an observation week"),
        "group" to
            ("Group study" to
                "Private turns, votes, demonstrations, readings and meeting handover"),
        "creators" to
            ("Creator feeds" to
                "Follow a channel or series, check new lessons and save course editions"),
        "subjects" to
            ("Subject library" to
                "Custom genres, difficulty, teaching style, examples and equipment"),
        "vault" to ("Privacy and storage" to "What leaves the phone, profiles, exports, storage, sync and repair"),
        "data" to
            ("Data and privacy" to
                "Inspect backups, protect notes and control recent app previews"),
        "layout" to ("My workspace" to "Organise tabs, shortcuts, tools and searches"),
        "games" to
            ("Puzzle room" to "Bridges, mirrors, maps, witnesses, elections and more to solve"),
        "city" to
            ("Learning city" to "Build districts, collect work and compare independent attempts"),
        "field" to
            ("Field notebook" to
                "Observations, sampling squares, habitats and shadow measurements"),
        "language" to
            ("Language practice" to "Word order, vocabulary, translation and conversation"),
        "attention" to ("Attention log" to "What pulls you away, when, where and how you come back"),
        "proof" to ("Evidence of progress" to "How sure a skill is, new situations, questions and your own measure"),
        "way" to ("Find your way" to "Your way back, a map of the app, one inbox, page sets and undo"),
        "safety" to ("Locks and safety" to "Why a lock is on, its history, phone limits, notices and the exit"),
        "dawn" to ("Morning helpers" to "Leave by, alarm names, messages first, only listen and short tasks"),
        "series" to ("Series and limits" to "Next episodes, courses, copies, rules, limits and family picks"),
        "film" to ("Video desk" to "Questions, labels, corrections, your own videos and a scene check"),
        "comfort" to ("Comfort and access" to "Text size, ruler, focus, voice, vibration and reach of the thumb"),
        "world" to ("Journeys" to "A pond, a deep sea, stories, a building scene and Pip"),
        "prizes" to ("Marks and rewards" to "Marks for good work, own rewards and thank-you messages"),
        "design" to ("Design bench" to "Levers, towers, packaging, layouts and decisions"),
        "queue" to ("Queue planner" to "Projects, prerequisites, local lesson search and creators"),
        "projects" to
            ("Projects" to "Milestones, materials, experiments, working files and portfolios"),
        "coach" to
            ("Tutoring" to "Swap activities, work and feedback between a tutor and a learner"),
        "share" to
            ("Sharing" to "Send collections, see what left the phone and hide private lines"),
        "term" to
            ("Term plan" to "Courses, reading order, assessments, catch-up and campus travel"),
        "examlab" to ("Exam lab" to "Syllabus photos, adaptive mock, oral exam, formulas and new numbers"),
        "mock" to ("Mock paper" to "Plan marks, simulate exam conditions and re-mark answers"),
        "partner" to ("Partner work" to "Sessions, hints, voice notes and feedback with one person"),
        "room" to ("Wi-Fi room" to "Shared board, quiet signals, questions and predictions on several phones"),
        "pair" to ("Two learners" to "Compare private attempts together on one phone"),
        "habit" to
            ("Habit experiment" to "Try a new cue, add short efforts and review your routine"),
        "schedules" to ("Focus schedule" to "Try a week, skip a day or look through activity"),
        "plan" to ("Morning fit" to "Check tomorrow’s schedule and protect time to get ready"),
        "genres" to ("Subject rotation" to "Mix genres and choose a length for each"),
        "offline" to ("Offline check" to "Find lessons with local visuals and questions"),
        "questions" to
            ("My questions" to "Write questions with a source, practise them and allow other spellings"),
        "appeals" to ("Question review" to "Check disputed answers against the source"),
        "draft" to ("Assignment" to "Map a draft to its rubric and save the next step"),
        "explain" to ("Then and now" to "Compare explanations from two attempts"),
        "lab" to
            ("Motion lab" to "Ball drop, collisions, tactics, race splits and animated scenes"),
        "sport" to
            ("Team and sport" to "Practice log, match notes, line-ups, formations, rules and tournaments"),
        "motion" to ("Technique" to "Line up two local recordings and move through them together"),
        "access" to ("Emergency access" to "Configure or practise a private exit"),
    )

@Composable
internal fun Desk(page: String, back: () -> Unit, open: (String) -> Unit) {
    if (page == "games" || page.startsWith("games-")) {
        com.lockedin.morning.ui.puzzle.PuzzleRoom(page.substringAfter('-', ""), back, open)
        return
    }
    val prefs = Workflows.local
    LifePage(deskPages[page]?.first ?: "Study desk", back) {
        // Text, links and headings all start at the left edge.
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        when (page) {
            "concept" -> ConceptDesk()
            "repair" -> CorrectionDesk()
            "reviewlab" -> com.lockedin.morning.ui.review.ReviewLab()
            "reviews" -> ReviewPlanner()
            "session" -> WorkSession()
            "quiet" -> QuietStart(open)
            "passes" -> PassDesk()
            "rules" -> RulesDesk()
            "group" -> SeminarDesk()
            "creators" -> Creators()
            "subjects" -> SubjectDesk(open)
            "vault" -> VaultDesk(open)
            "data" -> DataDesk()
            "layout" -> Workspace(open)
            "city" -> CityDesk()
            "field" -> FieldDesk()
            "language" -> LanguageDesk()
            "design" -> DesignDesk()
            "queue" -> QueueDesk()
            "projects" -> ProjectDesk()
            "coach" -> com.lockedin.morning.ui.coach.CoachDesk()
            "attention" -> com.lockedin.morning.ui.focus.SlipDesk()
            "proof" -> com.lockedin.morning.ui.skill.ProofDesk()
            "partner" -> com.lockedin.morning.ui.pair.PartnerDesk()
            "room" -> com.lockedin.morning.ui.pair.RoomDesk()
            "prizes" -> com.lockedin.morning.ui.world.PrizeDesk()
            "way" -> com.lockedin.morning.ui.way.WayDesk(open)
            "safety" -> SafetyDesk()
            "dawn" -> DawnDesk()
            "series" -> com.lockedin.morning.ui.film.SeriesDesk()
            "film" -> com.lockedin.morning.ui.film.FilmDesk()
            "comfort" -> com.lockedin.morning.ui.ease.ComfortDesk()
            "world" -> com.lockedin.morning.ui.world.JourneyDesk()
            "share" -> com.lockedin.morning.ui.share.ShareDesk()
            "term" -> TermDesk()
            "examlab" -> com.lockedin.morning.ui.exam.ExamLabDesk()
            "mock" -> MockPaper()
            "pair" -> PairDesk()
            "habit" -> HabitDesk()
            "schedules" -> SchedulesDesk()
            "plan" -> MorningDesk()
            "genres" -> Rotation()
            "offline" -> OfflineCheck()
            "appeals" -> ReviewDesk()
            "questions" -> QuestionDesk()
            "draft" -> Assignment()
            "explain" -> CompareText()
            "lab" -> MotionDesk()
            "sport" -> com.lockedin.morning.ui.sport.SportDesk()
            "motion" -> Technique()
            "access" -> {
                EmergencySettings()
                Diagnostics()
                LocalPlaybackCheck()
                Text("Playback", style = MaterialTheme.typography.titleMedium)
                val player = Workflows.local
                if (checklist("doubleTap", "Double-tap the sides of unlocked videos")) {
                    Dial(
                        "doubleBack",
                        "Left · rewind seconds",
                        player.getInt("doubleBack", 10),
                        1,
                        60,
                    ) {
                        player.edit().putInt("doubleBack", it).apply()
                    }
                    Dial(
                        "doubleForward",
                        "Right · advance seconds",
                        player.getInt("doubleForward", 10),
                        1,
                        60,
                    ) {
                        player.edit().putInt("doubleForward", it).apply()
                    }
                }
                DText(
                    "Forward jumps stop at the furthest watched point. A pedal sending play/pause, rewind or fast-forward media keys also works when Android delivers those keys to the app."
                )
                checklist("equationRate", "Slow equation cues to 0.75× in supported online videos")
                checklist("pauseAudioChange", "Pause on audio device changes", true)
                checklist("clearPlayer", "Start with player controls hidden")
                DText("Tap the picture for playback controls. Emergency access stays visible.")
            }
            else -> {
                LaunchedEffect(Unit) { com.lockedin.morning.learn.way.Way.load() }
                if (!prefs.getString("next", "").isNullOrBlank()) {
                    DLink(
                        "Resume · " +
                            prefs.getString("assignment", "").orEmpty().ifBlank { "Assignment" },
                        "Done · " +
                            prefs.getString("done", "") +
                            "\nNext · " +
                            prefs.getString("next", ""),
                    ) {
                        open("desk/draft")
                    }
                }
                var search by rememberSaveable { mutableStateOf("") }
                DField("Find a tool", search) { search = it }
                val workspace = watch { App.settings.workspace }
                val pinned = watch { App.settings.deskPins }
                val basic =
                    listOf(
                        "access",
                        "plan",
                        "genres",
                        "queue",
                        "offline",
                        "term",
                        "projects",
                        "draft",
                        "mock",
                        "appeals",
                        "questions",
                        "explain",
                        "subjects",
                        "creators",
                        "group",
                        "coach",
                        "share",
                        "session",
                        "quiet",
                        "passes",
                        "rules",
                        "reviewlab",
                        "reviews",
                        "repair",
                        "concept",
                        "motion",
                        "sport",
                        "lab",
                        "games",
                        "city",
                        "schedules",
                        "habit",
                        "pair",
                        "language",
                        "field",
                        "design",
                        "vault",
                        "data",
                    )
                val preferred =
                    when (workspace) {
                        "Coach" -> listOf("pair", "motion", "lab", "mock", "appeals")
                        "Creator" -> listOf("design", "draft", "lab", "field", "language")
                        else -> emptyList()
                    }
                val ordered = (listOf("access", "layout") + pinned + preferred + basic + deskPages.keys).distinct()
                ordered
                    .mapNotNull { id -> deskPages[id]?.let { id to it } }
                    .filter { (id, info) -> (info.first + " " + info.second).contains(search, true) && com.lockedin.morning.learn.way.Way.allowed("desk/$id") }
                    .forEach { (key, info) -> DLink(info.first, info.second) { open("desk/$key") } }
                if ("Running pace".contains(search, true))
                    DLink("Running pace", "Adjust the speed inside a live race") {
                        open("studio/solve-running-pace")
                    }
            }
        }
        if (page.isNotEmpty()) com.lockedin.morning.ui.way.OftenNext("desk/$page", open)
    }
    }
}

@Composable
internal fun Dial(
    key: String,
    label: String,
    initial: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    clock: Boolean = false,
    save: (Int) -> Unit,
): Int {
    var n by rememberSaveable(key) { mutableIntStateOf(initial.coerceIn(min, max)) }
    Text(
        "$label   " + if (clock) Time.hhmm(n) else n.toString(),
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.titleSmall,
    )
    Slider(
        n.toFloat(),
        { n = ((it / step).roundToInt() * step).coerceIn(min, max) },
        valueRange = min.toFloat()..max.toFloat(),
        onValueChangeFinished = { save(n) },
    )
    return n
}

@Composable
private fun MorningDesk() {
    var tab by rememberSaveable { mutableStateOf("Budget") }
    Choices(listOf("Budget", "Roster", "Tomorrow", "Exceptions"), tab) { tab = it }
    if (tab != "Budget") {
        RosterDesk(tab)
        return
    }
    val p = Workflows.local
    val s = App.settings
    val day = Time.todayDate().plusDays(1)
    val classes = remember(day) { Timetable.all().filter { it.on(day.dayOfWeek.value - 1) } }
    val genre = Workflows.genre(day)
    val range = Workflows.range(day, genre)
    var special by rememberSaveable {
        mutableStateOf(p.getString("override", "") == day.toString())
    }
    var active by remember { mutableStateOf(s.smartMorning) }
    var skip by remember { mutableStateOf(p.getString("skip", "") == day.toString()) }
    val plan = MorningRoster.load()
    val pin = plan.pinned(day)
    val film = if (pin.isEmpty()) null else allToons().find { Toons.PREFIX + it.id == pin }
    val length = if (film == null) range.min else ((film.ms + 59999) / 60000).toInt()
    DText(
        "Tomorrow · ${day.dayOfWeek} · " +
            if (film != null) "${film.title} · ${Time.clock((film.ms/1000).toInt())}"
            else
                "${genre?.name?:"Usual subjects"} · ${range.label}. The estimate uses the shortest preferred video."
    )
    if (plan.pending(day)) DText("First task before automatic study · " + plan.note(day))
    Choices(listOf("Every day", "Tomorrow only"), if (special) "Tomorrow only" else "Every day") {
        special = it == "Tomorrow only"
        p.edit()
            .putString("override", if (special) day.toString() else "")
            .putInt("special", s.leaveBy)
            .apply()
    }
    val leave =
        Dial("leave$special", "Leave by", Workflows.leave(day), 0, 1439, 5, true) {
            if (special) p.edit().putInt("special", it).apply() else s.leaveBy = it
        }
    val start =
        Dial(
            "start",
            "Expected start",
            p.getInt("start", s.windowStartHour * 60),
            0,
            1439,
            5,
            true,
        ) {
            p.edit().putInt("start", it).apply()
        }
    val inbox =
        Dial(
            "inbox",
            "Free inbox minutes from ${Time.hhmm(s.windowStartHour*60)}",
            p.getInt("inbox", 0),
            0,
            60,
        ) {
            p.edit().putInt("inbox", it).apply()
        }
    val ready =
        Dial("ready", "Getting ready · min", p.getInt("ready", 0), 0, 60) {
            p.edit().putInt("ready", it).apply()
        }
    val walk =
        Dial("walk", "Walk · min", p.getInt("walk", 0), 0, 60) {
            p.edit().putInt("walk", it).apply()
        }
    val mean = p.getInt("average", 0)
    val auto = checklist("adaptiveQuiz", "Estimate from previous quiz times")
    val quiz =
        if (auto && mean > 0) (mean + 59) / 60
        else
            Dial("quiz", "Quiz · min", p.getInt("quiz", 1), 1, 30) {
                p.edit().putInt("quiz", it).apply()
            }
    if (mean > 0) DText("Your recent quiz time · ${Time.clock(mean)}")
    val earliest = maxOf(start, s.windowStartHour * 60 + inbox)
    val interval = plan.nextWindow(day, earliest, leave)
    val begin = interval?.first ?: earliest
    val end = interval?.let { it.last + 1 } ?: begin
    val b = Workflows.budget(begin, end, classes.map { it.start }, length, quiz, ready, walk)
    if (interval != null && !skip)
        DText("Available interval · ${Time.hhmm(begin)}–${Time.hhmm(end)}")
    val next = classes.filter { it.start in begin..end }.minByOrNull { it.start }
    if (next != null) DText("Earlier deadline · ${next.name} at ${Time.hhmm(next.start)}")
    AppCard(Modifier.fillMaxWidth()) {
        Text(
            if (skip) "Sleep-in planned"
            else if (interval == null) "No morning time available"
            else if (b.left >= 0) "${b.left} min spare" else "Short by ${-b.left} min",
            style = MaterialTheme.typography.headlineSmall,
        )
        DText(
            "${b.minutes} min available · ${b.video} video + $quiz quiz + $ready ready + $walk walk"
        )
        DText(
            "${minOf(b.capacity,b.video)} of ${b.video} video minutes fit. A short offline mix can fill smaller windows."
        )
    }
    DText(
        "The start time is an estimate. Locking uses the actual time. Changes to your walking, inbox and preparation times apply every day."
    )
    BigButton(if (active) "Update morning budget" else "Use morning budget") {
        if (!auto || mean == 0) p.edit().putInt("quiz", quiz).apply()
        s.smartMorning = true
        active = true
    }
    if (active)
        TextButton(
            onClick = {
                s.smartMorning = false
                active = false
            }
        ) {
            Text("Stop fitting lessons to departure")
        }
    TextButton(
        onClick = {
            skip = !skip
            p.edit().putString("skip", if (skip) day.toString() else "").apply()
        }
    ) {
        Text(if (skip) "Cancel tomorrow’s sleep-in" else "Skip tomorrow’s morning and lesson locks")
    }
}

@Composable
private fun Rotation() {
    val p = Workflows.local
    val genres = remember { Genres.selected() }
    if (genres.isEmpty()) {
        DText("Choose subjects in Learn → Genres first.")
        return
    }
    var id by rememberSaveable { mutableStateOf(genres.first().id) }
    var rotate by remember { mutableStateOf(p.getBoolean("rotate", false)) }
    var version by remember { mutableIntStateOf(0) }
    val g = genres.find { it.id == id } ?: genres.first()
    Choices(genres.map { it.name }, g.name) { id = genres.first { g -> g.name == it }.id }
    DText(
        "Weight controls a subject’s share of seven mornings. An assigned day takes priority. Queued videos keep their place."
    )
    Dial(g.id, "Weekly weight", p.getInt("weight.$id", 1), 0, 7) {
        p.edit().putInt("weight.$id", it).apply()
        version++
    }
    var weekend by rememberSaveable { mutableStateOf(false) }
    Choices(listOf("Weekday", "Weekend"), if (weekend) "Weekend" else "Weekday") {
        weekend = it == "Weekend"
    }
    val key = id + if (weekend) ".weekend" else ".weekday"
    val base =
        VideoRange.current(
            Time.todayDate()
                .with(if (weekend) java.time.DayOfWeek.SATURDAY else java.time.DayOfWeek.MONDAY)
        )
    var lo by rememberSaveable(key) { mutableStateOf(p.getInt("min.$key", base.min).toString()) }
    var hi by rememberSaveable(key) { mutableStateOf(p.getInt("max.$key", base.max).toString()) }
    DField("Shortest · minutes", lo, 3) { lo = it.filter(Char::isDigit) }
    DField("Longest · minutes", hi, 3) { hi = it.filter(Char::isDigit) }
    val low = lo.toIntOrNull() ?: 0
    val high = hi.toIntOrNull() ?: 0
    if (VideoRange.valid(low, high))
        BigButton("Use $low–$high min and enable rotation") {
            p.edit()
                .putInt("min.$key", low)
                .putInt("max.$key", high)
                .putBoolean("rotate", true)
                .apply()
            rotate = true
            version++
        }
    else DText("Choose 3 to 240 minutes, shortest first.")
    TextButton(
        onClick = {
            rotate = !rotate
            p.edit().putBoolean("rotate", rotate).apply()
            version++
        }
    ) {
        Text(if (rotate) "Pause weighted rotation" else "Enable weighted rotation")
    }
    DText("Tap a day to assign ${g.name}. Tap again to return it to the mix.")
    key(version) {
        repeat(7) { i ->
            val day = Time.todayDate().plusDays(i.toLong())
            val topic = Workflows.genre(day)
            val k = "day${day.dayOfWeek.value}"
            val fixed = p.getString(k, "")
            TextButton(
                onClick = {
                    p.edit().putString(k, if (fixed == id) "" else id).apply()
                    version++
                }
            ) {
                Text(
                    "${day.dayOfWeek.name.take(3)} · ${topic?.name?:"General"} · ${Workflows.range(day,topic).label}" +
                        if (fixed.isNullOrEmpty()) "" else " · pinned"
                )
            }
        }
    }
}

@Composable
internal fun field(key: String, label: String, max: Int = 500, initial: String = ""): String {
    val p = Workflows.local
    var value by remember(key) { mutableStateOf(p.getString(key, initial).orEmpty()) }
    DField(label, value, max) {
        value = it
        p.edit().putString(key, it).apply()
    }
    return value
}

@Composable
internal fun checklist(key: String, label: String, initial: Boolean = false): Boolean {
    val p = Workflows.local
    var done by remember(key) { mutableStateOf(p.getBoolean(key, initial)) }
    TextButton(
        onClick = {
            done = !done
            p.edit().putBoolean(key, done).apply()
        }
    ) {
        Text((if (done) "✓ " else "○ ") + label)
    }
    return done
}

@Composable
private fun Assignment() {
    val p = Workflows.local
    val title = field("assignment", "Assignment title")
    val done = field("done", "Last finished step")
    val next = field("next", "Next physical action")
    var phase by rememberSaveable { mutableStateOf(p.getString("phase", "Write") ?: "Write") }
    Choices(listOf("Write", "Evidence", "Submit", "Focus", "Revision"), phase) {
        phase = it
        p.edit().putString("phase", it).apply()
    }
    val draft = p.getString("draft", "").orEmpty()
    val criteria =
        p.getString("criteria", "")
            .orEmpty()
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    val paragraphs = draft.split(Regex("""\n\s*\n""")).map { it.trim() }.filter { it.isNotEmpty() }
    when (phase) {
        "Write" -> {
            val last =
                draft.substringAfterLast('.').substringAfterLast('?').substringAfterLast('!').trim()
            if (last.isNotEmpty()) DText("Continue here · …" + last.takeLast(160))
            field("brief", "Original assignment instructions", 3000)
            field("clarify", "Teacher’s clarification", 2000)
            field("criteria", "One marking criterion per line", 4000)
            val current = field("draft", "Draft · leave a blank line between paragraphs", 30000)
            val milestone = field("milestone", "Milestone name")
            val previous = p.getString("previous", "").orEmpty()
            if (previous.isNotEmpty()) {
                val old = previous.lines().filter { it.isNotBlank() }
                val now = current.lines().filter { it.isNotBlank() }
                DText(
                    "Since ${p.getString("signed","")} · ${(now-old.toSet()).size} new or changed lines, ${(old-now.toSet()).size} replaced or removed"
                )
                (now - old.toSet()).take(4).forEach { DText("+ " + it.take(140)) }
            }
            var signed by remember { mutableStateOf("") }
            if (current.isNotBlank() && milestone.isNotBlank())
                BigButton("Save milestone") {
                    p.edit().putString("previous", current).putString("signed", milestone).apply()
                    signed = "Saved $milestone"
                }
            if (signed.isNotEmpty()) DText(signed)
        }
        "Evidence" -> {
            if (criteria.isEmpty() || paragraphs.isEmpty()) {
                DText("Add criteria and paragraphs in Write first.")
                return
            }
            var criterion by remember { mutableIntStateOf(0) }
            var para by remember { mutableIntStateOf(-1) }
            var version by remember { mutableIntStateOf(0) }
            val suggestions =
                remember(criteria, paragraphs) {
                    criteria.map { Workflows.evidence(paragraphs, it) }
                }
            fun id(c: Int, i: Int) =
                "match." +
                    java.util.UUID.nameUUIDFromBytes(
                        (criteria[c] + "\u0000" + paragraphs[i]).toByteArray()
                    )
            val matches =
                remember(version, criteria, paragraphs) {
                    criteria.indices.map { c ->
                        paragraphs.indices.filter { i ->
                            p.getBoolean(id(c, i), i in suggestions[c])
                        }
                    }
                }
            DText(
                "Initial links use shared words. Check each one against your brief. Tap a criterion to highlight its paragraphs."
            )
            criteria.forEachIndexed { c, t ->
                TextButton(
                    onClick = {
                        criterion = c
                        para = -1
                    }
                ) {
                    Text((if (c == criterion) "▸ " else "") + t + " · " + matches[c].size)
                }
            }
            val missing = criteria.filterIndexed { i, _ -> matches[i].isEmpty() }
            DText(
                if (missing.isEmpty())
                    "All criteria have a link. Check that each claim is supported."
                else "Revise next\n" + missing.joinToString("\n") { "• $it" }
            )
            paragraphs.forEachIndexed { i, t ->
                val linked = i in matches[criterion]
                AppCard(Modifier.fillMaxWidth(), onClick = { para = i }) {
                    Text(
                        "Paragraph ${i+1}" + if (linked) " · supports selected criterion" else "",
                        color = if (linked) tone.Mint else extra.muted,
                    )
                    Text(
                        t,
                        color =
                            if (linked) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                    )
                    if (para == i)
                        DText(
                            "Addresses · " +
                                criteria
                                    .filterIndexed { c, _ -> i in matches[c] }
                                    .joinToString()
                                    .ifBlank { "No linked criteria" }
                        )
                    TextButton(
                        onClick = {
                            p.edit().putBoolean(id(criterion, i), !linked).apply()
                            version++
                        }
                    ) {
                        Text(if (linked) "Remove link" else "Link this paragraph")
                    }
                }
            }
        }
        "Revision" -> RevisionDesk(title, draft)
        "Submit" -> {
            val work = checklist("workDone", "Content finished")
            val required =
                field("required", "Submission requirements · one per line", 1600)
                    .lines()
                    .filter { it.isNotBlank() }
                    .distinct()
            val checked = required.map { checklist("require.$it", it) }.count { it }
            DText(
                "Writing ${if(work)"complete" else "in progress"} · Hand-in $checked / ${required.size}"
            )
            val filename = field("filename", "Submission filename")
            val old = field("former", "Previous assignment title")
            if (
                old.isNotBlank() &&
                    filename.replace('_', ' ').replace('-', ' ').contains(old, true) &&
                    !title.contains(old, true)
            )
                DText("Filename still mentions $old.")
            com.lockedin.morning.learn.coach.Handin.missing(draft, title, required.joinToString("\n")).forEach { DText(it) }
            val wanted =
                field("sources", "Evidence types requested · one per line", 1200).lines().filter {
                    it.isNotBlank()
                }
            val used = field("citations", "Sources used · include each type", 2400)
            wanted
                .filterNot { used.contains(it, true) }
                .forEach { DText("Check for missing evidence · $it") }
            field("aiDraft", "Written with AI · passages", 1200)
            field("aiEdit", "Edited with AI", 1200)
            field("aiSuggest", "Suggestions used", 1200)
        }
        else -> {
            DText("$title\nDone · $done\nNext · $next")
            field("goal", "Deliverable for this session")
            field("stop", "A good stopping point")
            var mode by rememberSaveable { mutableStateOf("Reading") }
            Choices(listOf("Reading", "Practice"), mode) { mode = it }
            field("work.$mode", "$mode notes", 3000)
            var history by remember { mutableStateOf(p.getString("recent", "").orEmpty()) }
            TextButton(
                onClick = {
                    history = (listOf("$mode · $next") + history.lines()).take(3).joinToString("\n")
                    p.edit().putString("recent", history).apply()
                }
            ) {
                Text("Remember this task change")
            }
            if (history.isNotBlank()) DText(history)
            DText("Count interruptions without recording what happened.")
            listOf("Distraction", "External", "Intentional", "Accidental").forEach { kind ->
                val k = Time.today() + kind
                var n by remember(k) { mutableIntStateOf(p.getInt(k, 0)) }
                TextButton(
                    onClick = {
                        n++
                        p.edit().putInt(k, n).apply()
                    }
                ) {
                    Text("$kind · $n    +1")
                }
            }
        }
    }
}

@Composable
private fun CompareText() {
    val videos by remember { App.db.videos().done() }.collectAsState(emptyList())
    val options = videos.filter { it.explainText.isNotBlank() }
    val p = Workflows.local
    var id by rememberSaveable { mutableStateOf("") }
    val video = options.find { it.id == id }
    if (video == null) {
        if (options.isEmpty())
            DText(
                "Finish a lesson and explain it in your own words. Your first answer will be kept here."
            )
        val skills = options.filter { p.getBoolean("independent." + it.id, false) }
        if (skills.isNotEmpty()) {
            Text("Without hints", style = MaterialTheme.typography.titleMedium)
            Choices(skills.map { it.title }, "") { title ->
                id = skills.first { it.title == title }.id
            }
        }
        options.forEach { v -> DLink(v.title, "Explain it again") { id = v.id } }
    } else {
        val first = p.getString("first.$id", video.explainText).orEmpty()
        Text(video.title, style = MaterialTheme.typography.titleLarge)
        val passed =
            p.getString("success.$id", null)
                ?: video.explainText.takeIf { video.explainScore >= App.settings.passPercent }
        if (!passed.isNullOrBlank()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("First")
                    DText(first)
                }
                Column(Modifier.weight(1f)) {
                    Text("Latest passing explanation")
                    DText(passed)
                }
            }
        }
        val recent =
            field(
                "retry.$id",
                "Try explaining it again",
                5000,
                video.explainText.takeUnless { it == first }.orEmpty(),
            )
        if (recent.isNotBlank()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("First")
                    DText(first)
                }
                Column(Modifier.weight(1f)) {
                    Text("Latest")
                    DText(recent)
                }
            }
            field("better.$id", "Which detail is clearer now?")
            field("applied.$id", "Where have you used this? Add evidence.")
            checklist("independent.$id", "I can use this without hints")
        }
        TextButton(onClick = { id = "" }) { Text("Other lessons") }
    }
}

private data class Check(val id: String, val title: String, val local: Boolean, val detail: String)

@Composable
private fun OfflineCheck() {
    val ctx = LocalContext.current
    var filter by rememberSaveable { mutableStateOf("All") }
    var report by remember { mutableStateOf<List<Check>?>(null) }
    var version by remember { mutableIntStateOf(0) }
    LaunchedEffect(version) {
        report =
            withContext(Dispatchers.IO) {
                val rows = App.db.videos().readiness()
                val built = Toons.all()
                val seen = rows.map { it.id }.toSet()
                val tests =
                    rows.map { it.id to it.title } +
                        built
                            .filter { Toons.PREFIX + it.id !in seen }
                            .map { Toons.PREFIX + it.id to it.title }
                tests.map { (id, title) ->
                    runCatching {
                            val films = if (Toons.isToon(id)) Toons.of(id) else emptyList()
                            val visual =
                                films.isNotEmpty() &&
                                    films.size == id.removePrefix(Toons.PREFIX).split('+').size &&
                                    films.all { it.ms > 0 && it.errors.isEmpty() }
                            val quiz =
                                Lessons.loadPack(id)?.questions?.let { qs ->
                                    qs.isNotEmpty() && qs.all { it.answer in it.options.indices }
                                } == true
                            val text = visual || Lessons.readTranscript(id).isNotBlank()
                            Check(
                                id,
                                title,
                                visual && quiz,
                                "${if(visual)"Animation on device" else if(Notes.isNote(id))"Reading material" else "Video needs internet"} · ${if(quiz)"local quiz" else "quiz unavailable"} · ${if(text)"text saved" else "no text"}",
                            )
                        }
                        .getOrElse { Check(id, title, false, "Could not verify local files") }
                }
            }
    }
    val all = report
    if (all == null) {
        DText("Checking local lessons…")
        return
    }
    Text("${all.count{it.local}} ready offline", style = MaterialTheme.typography.headlineSmall)
    DText(
        "Checks saved videos and built-in animations. Reading materials are listed separately from playable lessons."
    )
    Choices(listOf("All", "Ready", "Other"), filter) { filter = it }
    var query by rememberSaveable { mutableStateOf("") }
    DField("Search lessons", query) { query = it }
    TextButton(onClick = { version++ }) { Text("Check again") }
    var limit by remember(filter, query) { mutableIntStateOf(12) }
    val rows =
        all.filter {
            it.title.contains(query, true) && (filter == "All" || it.local == (filter == "Ready"))
        }
    var inspect by remember { mutableStateOf("") }
    rows.take(limit).forEach { r ->
        DLink(r.title, r.detail) { inspect = if (inspect == r.id) "" else r.id }
        if (inspect == r.id) {
            if (r.local)
                BigButton("Play without locking") {
                    Guard.startLesson(ctx, locking = false, requested = r.id)
                }
            key(r.id) { Reader(r.id, r.title) }
        }
    }
    if (limit < rows.size) TextButton(onClick = { limit += 12 }) { Text("More lessons") }
}

@Composable
private fun ReviewDesk() {
    val p = Workflows.local
    checklist("recallFirst", "Try a free response before seeing quiz choices")
    checklist("quiz.reason", "Ask me to explain one right answer after each lesson quiz")
    checklist("quiz.hideSkill", "Hide the skill label of each question")
    val mix = checklist("quiz.mixups", "Use my mix-ups as wrong choices")
    if (mix) {
        var saved by remember { mutableIntStateOf(MixUps.load().size) }
        DText("Saved on this phone · $saved ${if (saved == 1) "mix-up" else "mix-ups"}")
        if (saved > 0) TextButton(onClick = { p.edit().remove("quiz.mixed").apply(); saved = 0 }) { Text("Delete my mix-ups") }
    }
    var reload by remember { mutableIntStateOf(0) }
    val cards =
        remember(reload) {
            p.all
                .filterKeys { it.startsWith("appeal.") }
                .mapNotNull { (k, v) ->
                    runCatching { k to org.json.JSONObject(v as String) }.getOrNull()
                }
        }
    if (cards.isEmpty())
        DText(
            "During a lesson quiz, tap Dispute answer, Wording clue or Not in my syllabus after answering. The question is removed from the score and saved here."
        )
    cards.forEach { (k, v) ->
        key(k) {
            val id = v.getString("video")
            val reason = v.getString("why")
            val source by
                produceState("", k) {
                    value =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                    if (Toons.isToon(id))
                                        Toons.of(id)
                                            .firstOrNull { lesson ->
                                                lesson.questions.any { it.q == v.getString("q") }
                                            }
                                            ?.says
                                            ?.joinToString(" ") { it.text }
                                            .orEmpty()
                                    else
                                        Workflows.passage(
                                            Lessons.readTranscript(id),
                                            v.optString("at"),
                                            v.getString("q"),
                                        )
                                }
                                .getOrDefault("")
                        }
                }
            AppCard(Modifier.fillMaxWidth()) {
                DText(v.getString("title") + " · " + v.getString("why"))
                Text(v.getString("q"), style = MaterialTheme.typography.titleMedium)
                DText(
                    "Your answer · ${v.getString("mine")}\nKey · ${v.getString("key")}\n${v.optString("explain")}"
                )
                Text("Source · " + v.optString("at"))
                DText(source.ifBlank { "No matching local passage. Check the original lesson." })
                field("finding.$k", "What did the source establish?")
                if (!p.getBoolean("reviewed.$k", false))
                    TextButton(
                        onClick = {
                            p.edit().putBoolean("reviewed.$k", true).apply()
                            reload++
                        }
                    ) {
                        Text(if (reason == com.lockedin.morning.ui.lock.GUESSED) "Mark checked" else "Mark checked · keep ungraded")
                    }
                else DText(if (reason == com.lockedin.morning.ui.lock.GUESSED) "Checked" else "Checked · excluded from score")
                if (reason == com.lockedin.morning.ui.lock.OUTSIDE) DText("This question stays out of later quizzes. Delete the report to allow it again.")
                TextButton(
                    onClick = {
                        if (reason == com.lockedin.morning.ui.lock.OUTSIDE) com.lockedin.morning.learn.quiz.Outside.remove(v.getString("q"))
                        p.edit().remove(k).remove("reviewed.$k").remove("finding.$k").apply()
                        reload++
                    }
                ) {
                    Text("Delete report")
                }
            }
        }
    }
}

@Composable
private fun SchedulesDesk() {
    val prefs = Workflows.local
    var changed by remember { mutableIntStateOf(0) }
    DText("Trials and days off only affect scheduled focus. Your regular timetable stays intact.")
    val schedules = com.lockedin.morning.guard.Schedules.all() + Timetable.schedules()
    if (schedules.isEmpty()) DText("No focus schedules or classes yet.")
    key(changed) {
        schedules.forEach { f ->
            val skip = "skip.schedule." + f.id
            val trial = "expire.schedule." + f.id
            val todayOff = prefs.getString(skip, "") == Time.today()
            val expiry = prefs.getLong(trial, 0L)
            AppCard(Modifier.fillMaxWidth()) {
                Text(f.name + " · " + Time.hhmm(f.startMin) + " – " + Time.hhmm(f.endMin))
                DText(com.lockedin.morning.guard.Schedules.daysLabel(f.days))
                if (!f.on) DText("Schedule switched off")
                if (expiry > 0)
                    DText(
                        if (expiry > Time.now()) "Trial ends ${Time.dayOf(expiry)}"
                        else "Trial ended · schedule off"
                    )
                TextButton(
                    onClick = {
                        prefs.edit().putString(skip, if (todayOff) "" else Time.today()).apply()
                        changed++
                    }
                ) {
                    Text(if (todayOff) "Undo today’s exception" else "Skip today")
                }
                TextButton(
                    onClick = {
                        if (expiry > 0) prefs.edit().remove(trial).apply()
                        else prefs.edit().putLong(trial, Time.now() + 7 * 86400000L).apply()
                        changed++
                    }
                ) {
                    Text(
                        if (expiry > 0) "Restore regular schedule"
                        else "Stop automatically after one week"
                    )
                }
            }
        }
    }
    val events by remember { App.db.events().recent(250) }.collectAsState(emptyList())
    var phrase by rememberSaveable { mutableStateOf("") }
    Text("What did you want to do?", style = MaterialTheme.typography.titleMedium)
    Choices(com.lockedin.morning.learn.way.Way.GOALS, phrase) { phrase = if (phrase == it) "" else it }
    DField("Search recent activity", phrase) { phrase = it }
    Choices(
        listOf("All activity", "Recovery", "Exits", "Focus"),
        when (phrase) {
            "recovery" -> "Recovery"
            "exit" -> "Exits"
            "focus" -> "Focus"
            else -> "All activity"
        },
    ) {
        phrase =
            when (it) {
                "All activity" -> ""
                "Exits" -> "exit"
                else -> it.lowercase()
            }
    }
    events
        .filter { (it.kind + " " + it.text + " " + it.detail).contains(phrase, true) || com.lockedin.morning.learn.way.Way.fits(it.kind + " " + it.text + " " + it.detail, phrase) }
        .take(30)
        .forEach {
            DText(
                Time.dayOf(it.t) +
                    " · " +
                    com.lockedin.morning.guard.Rescue.time(it.t) +
                    " · " +
                    it.text +
                    " " +
                    it.detail
            )
        }
}

@Composable
private fun Diagnostics() {
    val log = com.lockedin.morning.guard.RecoveryLog
    val strokes by log.keyTest.collectAsState()
    var since by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    var elapsed by remember { mutableStateOf(false) }
    LaunchedEffect(since) {
        elapsed = false
        kotlinx.coroutines.delay(10000)
        elapsed = true
    }
    Text("Keyboard or switch test", style = MaterialTheme.typography.titleMedium)
    DText(
        when {
            strokes > since -> "F12 arrived. No restrictions changed during this test."
            elapsed ->
                "F12 has not arrived. If you pressed it, check the device mapping. Keep the touch exit available."
            else -> "Press F12 now to check whether Android delivers it to this app."
        }
    )
    TextButton(onClick = { since = android.os.SystemClock.elapsedRealtime() }) {
        Text("Restart shortcut test")
    }
    val recording by log.recording.collectAsState()
    val lines by log.trace.collectAsState()
    DText(
        "Diagnostics store only screen names and timing in memory, up to 100 changes. No screenshots or typed text."
    )
    TextButton(onClick = { log.toggle() }) {
        Text(if (recording) "Stop diagnostic recording" else "Record screen changes")
    }
    if (lines.isNotEmpty()) {
        DText(lines.joinToString("\n"))
        TextButton(onClick = { log.trace.value = emptyList() }) { Text("Clear trace") }
    }
    var held by remember { mutableStateOf(log.held()) }
    held.forEach { id ->
        val title by produceState(id, id) { value = App.db.videos().get(id)?.title ?: id }
        TextButton(
            onClick = {
                log.restore(id)
                held = log.held()
            }
        ) {
            Text("Allow after repeated failures · $title")
        }
    }
}
