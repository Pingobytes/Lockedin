package com.lockedin.morning.ui.main

import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.Style
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.background
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.JoinInner
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WbTwilight
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Guard
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Homework
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.AccessibilityNew
import com.lockedin.morning.learn.Plans
import com.lockedin.morning.learn.Practice
import com.lockedin.morning.learn.Texts
import com.lockedin.morning.learn.Yours
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.CoPresent
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.More
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.Stat
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.watch

/** The Study tab: your cards and the timer, what is coming up, the plan, and the ways to learn. */
@Composable
fun ReviewScreen(pad: PaddingValues, onOpen: (String) -> Unit) {
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var session by remember { mutableStateOf(0) }

    if (running) {
        BackHandler { running = false }
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(bottom = pad.calculateBottomPadding())) {
            com.lockedin.morning.ui.review.Reviewing { n, right ->
                running = false
                result = n to right
                session++
            }
        }
        return
    }

    val now = remember(session) { Time.now() }
    val due by remember(now) { App.db.cards().dueCount(now) }.collectAsState(0)
    val fresh by remember { App.db.cards().newCount() }.collectAsState(0)
    val total by remember { App.db.cards().total() }.collectAsState(0)
    val mature by remember { App.db.cards().mature() }.collectAsState(0)
    val retention by produceState<Int?>(null, session) {
        val from = Time.daysAgo(30)
        val n = App.db.reviews().countSince(from)
        value = if (n < 5) null else App.db.reviews().rightSince(from) * 100 / n
    }

    val date = Time.todayDate()
    val exams = watch { Exams.coming() }
    val tasks = watch { Homework.open() }
    val texts = watch { Texts.all() }
    val plans = watch { Plans.all().filter { !it.done } }
    val sessions by remember(date) { App.db.study().since(Time.format(Time.weekStart())) }.collectAsState(emptyList())
    val plan = planOf(sessions, minute())
    val done = watch(App.lock) { Study.todaySec() / 60 }
    val studyOn = watch(App.lock) { App.lock.studyOn }
    val waits = waits()
    val hidden = watch { App.settings.yoursHidden }
    val parts = watch { Yours.shown(Yours.Page.Study, App.settings.yoursOrder, App.settings.yoursHidden) }
    var add by remember { mutableStateOf(false) }
    val ctx = LocalContext.current

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = pad.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            TabHeading("Study", "$total cards · $done min today") {
                HeaderButton(Icons.Rounded.GridView, "Study desk") { onOpen("desk/home") }
                HeaderButton(Icons.Rounded.Add, "Quick add") { onOpen("add") }
            }
        }
        item { FindBar { onOpen("find") } }
        result?.let { (n, right) ->
            item { Banner(if (n == 0) "Nothing is due" else "$right of $n right", if (n == 0) "Your cards come back when it is time." else "+${right * 2 + (n - right)} XP. The others come back soon.", tone.Mint, null) {} }
        }
        if (waits.any && !studyOn) item { RoomCards(waits) }
        item {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Half("${due + fresh}", when { total == 0 -> "no cards yet"; due + fresh == 0 -> "cards are due"; fresh > 0 && due > 0 -> "cards, $fresh new"; fresh > 0 -> "new cards"; else -> "cards are due" },
                    if (due + fresh > 0) "Review" else "Review early", total > 0, due + fresh > 0) { result = null; running = true }
                Half("$done", "min studied today", if (studyOn) "See the timer" else "Set the timer", true, due + fresh == 0) { if (studyOn) Guard.open(ctx, Guard.SCREEN_STUDY) else onOpen("study") }
            }
        }
        if (total == 0) item { Text("Finish a lesson, write down what you studied or photograph a book page. Each makes cards.", style = MaterialTheme.typography.bodyMedium, color = extra.muted) }
        parts.forEach { part -> when (part.key) {
        "coming" -> item("coming") {
            SectionTitle("Coming up", action = "Week", onAction = { onOpen("week") }, second = "Add", onSecond = { add = true })
            ExamSeason(exams, date, onOpen)
            Group {
                val rows = (exams.map { it.day to it } + tasks.map { it.day to it }).sortedBy { it.first }
                if (rows.isEmpty()) LineRow(Icons.Rounded.EventNote, "Add an exam or homework", "The app divides the work over the days that are left.", onClick = { add = true }, end = { More() })
                rows.take(6).forEachIndexed { i, (_, x) ->
                    if (i > 0) GroupLine()
                    if (x is Exams.Exam) LineRow(Icons.Rounded.School, x.title, x.say(date), onClick = { onOpen("exam/${x.id}") }, end = { Days(x.daysLeft(date)) })
                    else if (x is Homework.Task) LineRow(Icons.AutoMirrored.Rounded.Assignment, x.title, listOf(x.subject, if (x.left > 0) "${x.left} min left" else "ready to hand in").filter { it.isNotEmpty() }.joinToString(", "), tint = tone.Flame, onClick = { onOpen("homework") }, end = { Days(x.daysLeft(date)) })
                }
                if (rows.size > 6) { GroupLine(); LineRow(null, "${rows.size - 6} more", onClick = { onOpen("homework") }, end = { More() }) }
            }
        }
        "plan" -> item("plan") {
            SectionTitle("Plan")
            Rows("study/plan", hidden, listOf(
                Entry("ask") {
                    val asks = watch { com.lockedin.morning.learn.Ask.all().count { !it.answered } }
                    LineRow(androidx.compose.material.icons.Icons.Rounded.QuestionAnswer, "Ask the teacher",
                        if (asks == 0) "Save questions for your next class" else if (asks == 1) "1 open question" else "$asks open questions",
                        onClick = { onOpen("ask") }, end = { More() })
                },
                Entry("timetable") {
                    val b = plan.blocks.firstOrNull()
                    LineRow(Icons.Rounded.CalendarMonth, "Timetable", b?.let { "Next: ${it.need.name.substringAfter(' ')} at ${Time.hhmm(it.start)}" } ?: "Your classes, and study around them", onClick = { onOpen("timetable") }, end = { More() })
                },
                Entry("calendarplan") {
                    LineRow(Icons.Rounded.EventNote, "Plan until the exam", if (watch { App.settings.calOn }) "Study blocks around your calendar" else "Your free hours before each exam", onClick = { onOpen("calendarplan") }, end = { More() })
                },
                Entry("hours") {
                    val best = watch { App.settings.bestHour }
                    LineRow(Icons.Rounded.WbTwilight, "Best hours", if (best >= 0) "You study best at ${Time.hhmm(best * 60)}" else "Find the hour at which you study best", onClick = { onOpen("hours") }, end = { More() })
                },
                Entry("plan") {
                    LineRow(Icons.AutoMirrored.Rounded.MenuBook, "Reading plans", plans.lastOrNull()?.let { "Next: ${it.next()}" } ?: "Read a book step by step", onClick = { onOpen(if (plans.isEmpty()) "plan" else "study") }, end = { More() })
                },
                Entry("moves") {
                    LineRow(Icons.Rounded.AccessibilityNew, "Break moves", "Stretches and a 20-second eye rest", onClick = { onOpen("moves") }, end = { More() })
                },
                Entry("guesstime") {
                    LineRow(Icons.Rounded.HourglassTop, "Guess the time", "Guess how long a task takes, then check", onClick = { onOpen("guesstime") }, end = { More() })
                },
                Entry("facedown") {
                    LineRow(Icons.Rounded.Smartphone, "Face down", "Lay the phone on its screen and count the time", onClick = { onOpen("facedown") }, end = { More() })
                },
                Entry("livetimer") {
                    LineRow(Icons.Rounded.Timer, "Live timer", if (watch { App.settings.liveTimer }) "On your lock screen while you study" else "It is off", onClick = { onOpen("livetimer") }, end = { More() })
                },
                Entry("ritual") {
                    val ritualOn = watch { com.lockedin.morning.learn.Ritual.state().shows }
                    LineRow(Icons.Rounded.Checklist, "Start ritual", if (ritualOn) "On. A short list before you study" else "Set a short list to do before you study", onClick = { onOpen("ritual") }, end = { More() })
                },
                Entry("wallpaper") {
                    LineRow(Icons.Rounded.Wallpaper, "Countdown wallpaper", "Days to your next exam, on your screen", onClick = { onOpen("wallpaper") }, end = { More() })
                },
            ))
        }
        "ways" -> item("ways") {
            SectionTitle("Ways to learn")
            Rows("study/ways", hidden, listOf(
                Entry("lab") {
                    val n = watch { com.lockedin.morning.learn.Lab.done().size }; val all = com.lockedin.morning.learn.Lab.ALL.sumOf { it.goals.size }
                    LineRow(Icons.Rounded.Science, "Science lab", if (n == 0) "8 experiments that you change with sliders" else "$n of $all tasks done", onClick = { onOpen("lab") }, end = { More() })
                },
                Entry("atlas") {
                    val n = watch { com.lockedin.morning.learn.Atlas.known().size }
                    LineRow(Icons.Rounded.Public, "Map practice", if (n == 0) "Find the countries and capitals on a real map" else "You know $n countries", onClick = { onOpen("atlas") }, end = { More() })
                },
                Entry("chem") {
                    val n = watch { com.lockedin.morning.learn.Chem.done().size }
                    LineRow(Icons.Rounded.Hub, "Chemistry", if (n == 0) "Build molecules and balance equations" else "$n of ${com.lockedin.morning.learn.Chem.MOLECULES.size + com.lockedin.morning.learn.Chem.EQUATIONS.size} done", onClick = { onOpen("chem") }, end = { More() })
                },
                Entry("code") {
                    val n = watch { com.lockedin.morning.learn.Code.done().size }
                    LineRow(Icons.Rounded.Code, "Code puzzles", if (n == 0) "Read Python, and watch each line run" else "$n of ${com.lockedin.morning.learn.Code.ALL.sumOf { it.puzzles.size }} solved", onClick = { onOpen("code") }, end = { More() })
                },
                Entry("explainers") {
                    val n = watch { com.lockedin.morning.learn.Toons.seen().size }
                    LineRow(Icons.Rounded.Animation, "Explainer videos", if (n == 0) "Short drawn lessons, with a quiz and cards" else "$n watched. Each has a quiz and cards", onClick = { onOpen("explainers") }, end = { More() })
                },
                Entry("podcast") {
                    LineRow(Icons.Rounded.Podcasts, "Study podcast", "Two people talk about your cards or notes", onClick = { onOpen("podcast") }, end = { More() })
                },
                Entry("bosses") {
                    val e = watch { com.lockedin.morning.learn.Exams.coming().firstOrNull() }
                    LineRow(Icons.Rounded.SportsMartialArts, "Exam boss", if (e == null) "Add an exam. Your study time beats its boss" else "${com.lockedin.morning.learn.Boss.form(e.title).boss} waits for you in ${e.title}", onClick = { onOpen("bosses") }, end = { More() })
                },
                Entry("markwork") {
                    LineRow(Icons.Rounded.Grading, "Mark my work", "A photo of your answer finds the step that went wrong", onClick = { onOpen("markwork") }, end = { More() })
                },
                Entry("maths") {
                    val m = watch { com.lockedin.morning.learn.Maths.read(App.settings.maths) }
                    LineRow(Icons.Rounded.Functions, "Maths practice", if (m.done == 0) "Endless questions, with every step explained" else "${m.right} of ${m.done} right so far",
                        onClick = { onOpen("maths") }, end = { More() })
                },
                Entry("abc") {
                    val n = watch { com.lockedin.morning.learn.Abc.ALL.sumOf { com.lockedin.morning.learn.Abc.known(it.id).size } }
                    LineRow(Icons.Rounded.Gesture, "Learn an alphabet", if (n == 0) "Trace Japanese, Korean, Russian or Greek letters" else "You know $n letters", onClick = { onOpen("abc") }, end = { More() })
                },
                Entry("readmusic") {
                    val n = watch { com.lockedin.morning.learn.Staff.best().size }
                    LineRow(Icons.Rounded.Piano, "Read music", if (n == 0) "Notes on a staff, and training for your ear" else "$n of ${com.lockedin.morning.learn.Staff.MODES.size} kinds of round played", onClick = { onOpen("readmusic") }, end = { More() })
                },
                Entry("dictation") {
                    val n = watch { com.lockedin.morning.learn.Dictate.again().size }
                    LineRow(Icons.Rounded.Hearing, "Dictation", if (n == 0) "Your phone says it, you write it, each letter is checked" else if (n == 1) "1 mistake to write again" else "$n mistakes to write again", onClick = { onOpen("dictation") }, end = { More() })
                },
                Entry("speak") {
                    LineRow(Icons.Rounded.Translate, "Speaking practice", "Say a sentence. Your phone shows which words were clear", onClick = { onOpen("speak") }, end = { More() })
                },
                Entry("melody") {
                    LineRow(Icons.Rounded.GraphicEq, "Say it like them", "Copy the melody of a sentence. You see both voices", onClick = { onOpen("melody") }, end = { More() })
                },
                Entry("numbers") {
                    LineRow(Icons.Rounded.Dialpad, "Numbers by ear", "Prices, times and phone numbers in 8 languages", onClick = { onOpen("numbers") }, end = { More() })
                },
                Entry("sprint") {
                    val best = watch { App.settings.sprintBest }
                    LineRow(Icons.Rounded.Bolt, "Sprint", if (best > 0) "60 seconds of your cards. Best: $best" else "60 seconds of your cards. How many can you get?", onClick = { onOpen("sprint") }, end = { More() })
                },
                Entry("match") {
                    val matchBest = watch { App.settings.matchBest }
                    LineRow(Icons.Rounded.Extension, "Match", if (matchBest > 0) "Pair questions and answers. Best: ${com.lockedin.morning.learn.Match.clock(matchBest)}" else "Pair questions and answers against the clock", onClick = { onOpen("match") }, end = { More() })
                },
                Entry("crossword") {
                    LineRow(Icons.Rounded.GridView, "Crossword", "Your own cards as a puzzle", onClick = { onOpen("crossword") }, end = { More() })
                },
                Entry("palaces") {
                    val palaces = watch { com.lockedin.morning.learn.Palace.all().size }
                    LineRow(Icons.Rounded.Home, "Memory palace", if (palaces == 0) "Put a list on a walk through a house" else if (palaces == 1) "1 palace" else "$palaces palaces", onClick = { onOpen("palaces") }, end = { More() })
                },
                Entry("mnemonic") {
                    LineRow(Icons.Rounded.AutoAwesome, "Mnemonic maker", "A silly sentence for the first letters of a list", onClick = { onOpen("mnemonic") }, end = { More() })
                },
                Entry("order") {
                    LineRow(Icons.Rounded.FormatListNumbered, "Put in order", "The steps of a thing, mixed up", onClick = { onOpen("order") }, end = { More() })
                },
                Entry("compare") {
                    LineRow(Icons.Rounded.JoinInner, "Compare two things", "What is the same, and what is different", onClick = { onOpen("compare") }, end = { More() })
                },
                Entry("filltable") {
                    LineRow(Icons.Rounded.TableChart, "Fill the table", "Verb forms, dates or formulas from memory", onClick = { onOpen("filltable") }, end = { More() })
                },
                Entry("drawit") {
                    LineRow(Icons.Rounded.Draw, "Draw it", "Draw a diagram from memory, then check its parts", onClick = { onOpen("drawit") }, end = { More() })
                },
                Entry("verbs") {
                    LineRow(Icons.Rounded.Translate, "Verb drills", "Spanish, French, German and Italian verbs", onClick = { onOpen("verbs") }, end = { More() })
                },
                Entry("pictures") {
                    val pictures = watch { com.lockedin.morning.learn.Pictures.all().size }
                    LineRow(Icons.Rounded.Image, "Label the picture", if (pictures == 0) "Hide the labels of a diagram, then name them" else if (pictures == 1) "1 picture" else "$pictures pictures",
                        onClick = { onOpen("pictures") }, end = { More() })
                },
                Entry("explain") {
                    LineRow(Icons.Rounded.RecordVoiceOver, "Explain it back", "Say a topic in your own words, and see what you left out", onClick = { onOpen("explain") }, end = { More() })
                },
                Entry("teach") {
                    LineRow(Icons.Rounded.Lightbulb, "Teach it back", "Explain it simply, answer student questions, then refine", onClick = { onOpen("teach") }, end = { More() })
                },
                Entry("test") {
                    val last = watch { Practice.scores("").lastOrNull() }
                    LineRow(Icons.Rounded.Quiz, "Practice test", last?.let { "Last score: ${it.percent}%" } ?: "Questions from your cards, with a score at the end", onClick = { onOpen("test") }, end = { More() })
                },
                Entry("listen") {
                    LineRow(Icons.Rounded.Headphones, "Read aloud", "Hear your cards, or walk and recall them", onClick = { onOpen("listen") }, end = { More() })
                },
                Entry("texts") {
                    val open = texts.count { it.learned.isEmpty() }
                    LineRow(Icons.Rounded.FormatQuote, "Learn by heart", if (texts.isEmpty()) "A verse, a poem or a definition" else "${texts.size - open} learned" + if (open > 0) ", $open in progress" else "", onClick = { onOpen("texts") }, end = { More() })
                },
                Entry("photo") {
                    LineRow(Icons.Rounded.PhotoCamera, "Cards from a book page", "Photograph it, and your phone reads the text", onClick = { onOpen("photo") }, end = { More() })
                },
                Entry("studybingo") {
                    LineRow(Icons.Rounded.Apps, "Study bingo", "Nine small study tasks. Three in a row is bingo", onClick = { onOpen("studybingo") }, end = { More() })
                },
            ))
        }
        "tools" -> item("tools") {
            SectionTitle("Study tools")
            Rows("study/tools", hidden, listOf(
                Entry("anki") {
                    LineRow(Icons.Rounded.Style, "Anki decks", "Open a ready-made deck and study it here", onClick = { onOpen("anki") }, end = { More() })
                },
                Entry("essays") {
                    val n = watch { com.lockedin.morning.learn.Essays.all(App.settings.essays).size }
                    LineRow(Icons.Rounded.EditNote, "Essay planner", if (n == 0) "Your answer, your quotes, then write against the clock" else if (n == 1) "1 essay" else "$n essays",
                        onClick = { onOpen("essays") }, end = { More() })
                },
                Entry("talk") {
                    LineRow(Icons.Rounded.CoPresent, "Talk coach", "Practise a class talk: time, pace, rests and voice", onClick = { onOpen("talk") }, end = { More() })
                },
                Entry("mindmaps") {
                    val maps = watch { com.lockedin.morning.learn.MindMap.all(App.settings.mindMaps).size }
                    LineRow(Icons.Rounded.Psychology, "Mind maps", if (maps == 0) "Draw a topic as branches, then make cards" else if (maps == 1) "1 map" else "$maps maps", onClick = { onOpen("mindmaps") }, end = { More() })
                },
                Entry("recorder") {
                    val taping by com.lockedin.morning.core.RecorderService.now.collectAsState()
                    LineRow(Icons.Rounded.Mic, "Class recorder", if (taping != null) "Recording now" else "Record a class and mark what matters", tint = if (taping != null) tone.Rose else MaterialTheme.colorScheme.primary, onClick = { onOpen("recorder") }, end = { More() })
                },
                Entry("fastread") {
                    LineRow(Icons.Rounded.Speed, "Fast reader", "One word at a time, at your speed", onClick = { onOpen("fastread") }, end = { More() })
                },
                Entry("graph") {
                    LineRow(Icons.Rounded.Calculate, "Graph calculator", "Sums, functions and their graphs", onClick = { onOpen("graph") }, end = { More() })
                },
                Entry("music") {
                    LineRow(Icons.Rounded.GraphicEq, "Focus music", "Your phone writes quiet music while you work", onClick = { onOpen("music") }, end = { More() })
                },
                Entry("studyfilm") {
                    LineRow(Icons.Rounded.Videocam, "Study film", if (watch { App.settings.filmNext }) "Your next session gets a film" else "A session as a film of 20 seconds", onClick = { onOpen("studyfilm") }, end = { More() })
                },
                Entry("deskclock") {
                    LineRow(Icons.Rounded.Schedule, "Desk clock", "A big clock for your desk", onClick = { onOpen("deskclock") }, end = { More() })
                },
            ))
        }
        "memory" -> if (total > 0) item("memory") {
            SectionTitle("Memory")
            AppCard(Modifier.fillMaxWidth()) {
                Row {
                    Stat("$total", "cards", Modifier.weight(1f))
                    Stat("$mature", "known well", Modifier.weight(1f), color = tone.Mint)
                    Stat(retention?.let { "$it%" } ?: "–", "right in 30 days", Modifier.weight(1f))
                }
                Forecast()
            }
            val hard by remember { App.db.cards().hard(com.lockedin.morning.learn.Hard.LAPSES) }.collectAsState(emptyList())
            val total by remember { App.db.cards().total() }.collectAsState(0)
            Group(Modifier.padding(top = 12.dp)) {
                LineRow(Icons.Rounded.Style, "All cards", if (total == 0) "Write your own cards" else "$total cards. Search, change or write new ones", onClick = { onOpen("cards") }, end = { More() })
                if (hard.isNotEmpty()) {
                    GroupLine()
                    LineRow(Icons.Rounded.Healing, "Hard cards", if (hard.size == 1) "1 card you keep forgetting. Make it easier." else "${hard.size} cards you keep forgetting. Make them easier.", tint = tone.Rose, onClick = { onOpen("hard") }, end = { More() })
                }
            }
        }
        } }
        item("yours") { YoursFoot(Yours.Page.Study, onOpen) }
    }
    if (add) AlertDialog(
        onDismissRequest = { add = false },
        title = { Text("What is coming up?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Homework") { add = false; onOpen("homework") }
                GhostButton("An exam") { add = false; onOpen("exam") }
            }
        },
        confirmButton = { TextButton(onClick = { add = false }) { Text("Cancel") } },
    )
}

/** One row that you can hide on the page "Make it yours". [key] is its key in [Yours.PARTS]. */
private class Entry(val key: String, val row: @Composable () -> Unit)

@Composable
private fun Rows(part: String, hidden: Set<String>, all: List<Entry>) = Group {
    all.filter { "$part/${it.key}" !in hidden }.forEachIndexed { i, e ->
        if (i > 0) GroupLine()
        androidx.compose.runtime.key(e.key) { e.row() }
    }
}

/** One of the two big tiles: a number, what it is, and the button. */
@Composable
private fun RowScope.Half(number: String, label: String, button: String, enabled: Boolean, strong: Boolean, onClick: () -> Unit) =
    AppCard(Modifier.weight(1f).fillMaxHeight(), padding = PaddingValues(16.dp)) {
        Text(number, style = MaterialTheme.typography.displaySmall, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = extra.muted)
        Spacer(Modifier.height(14.dp))
        Spacer(Modifier.weight(1f))
        if (strong) BigButton(button, enabled = enabled, height = 48.dp, onClick = onClick)
        else BigButton(button, enabled = enabled, height = 48.dp, color = extra.cardHigh, textColor = MaterialTheme.colorScheme.onSurface, onClick = onClick)
    }

/** How many days are left. Red when it is tomorrow or sooner. */
@Composable
internal fun Days(n: Int) = Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 40.dp)) {
    val c = if (n <= 1) tone.Rose else MaterialTheme.colorScheme.onSurface
    if (n < 0) Text("late", style = MaterialTheme.typography.titleSmall, color = c)
    else if (n == 0) Text("today", style = MaterialTheme.typography.titleSmall, color = c)
    else { Text("$n", style = MaterialTheme.typography.headlineSmall, color = c); Text(if (n == 1) "day" else "days", style = MaterialTheme.typography.labelSmall, color = extra.muted) }
}


/** Bars for the next 14 days: how many cards come back on each day. Late cards count for today. */
@Composable
private fun Forecast() {
    val date = Time.todayDate()
    val until = remember(date) { date.plusDays(14).atStartOfDay(Time.zone()).toInstant().toEpochMilli() }
    val dues by remember(until) { App.db.cards().dueBefore(until) }.collectAsState(emptyList())
    if (dues.isEmpty()) return
    val days = remember(dues, date) {
        val n = IntArray(14)
        dues.forEach { t ->
            val d = java.time.Instant.ofEpochMilli(t).atZone(Time.zone()).toLocalDate()
            n[java.time.temporal.ChronoUnit.DAYS.between(date, d).toInt().coerceIn(0, 13)]++
        }
        n.toList()
    }
    val most = days.max().coerceAtLeast(1)
    val bar = MaterialTheme.colorScheme.primary; val rest = extra.muted.copy(alpha = 0.35f)
    val week = days.take(7).sum()
    Spacer(Modifier.height(18.dp))
    Text("Coming back", style = MaterialTheme.typography.titleSmall)
    Text(if (week == 1) "1 card in the next 7 days" else "$week cards in the next 7 days", style = MaterialTheme.typography.bodySmall, color = extra.muted)
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.fillMaxWidth().height(86.dp).semantics { contentDescription = "Cards due: " + days.take(7).mapIndexed { i, n -> "${date.plusDays(i.toLong()).dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())} $n" }.joinToString(", ") },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom,
    ) {
        days.forEachIndexed { i, n ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (i == 0 || i == days.indexOf(most)) Text("$n", style = MaterialTheme.typography.labelSmall, color = if (i == 0) bar else extra.muted, maxLines = 1)
                Box(Modifier.fillMaxWidth().height((52f * n / most).coerceAtLeast(3f).dp).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(if (n == 0) rest else if (i < 7) bar else bar.copy(alpha = 0.5f)))
                Text(date.plusDays(i.toLong()).dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()), style = MaterialTheme.typography.labelSmall, color = if (i == 0) MaterialTheme.colorScheme.onSurface else extra.muted, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
