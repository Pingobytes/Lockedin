package com.lockedin.morning.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Key/value storage on top of SharedPreferences. The property name is the key.
 * [changes] ticks on every write, so Compose screens can re-read values.
 */
abstract class KvStore(ctx: Context, file: String) {
    val sp: SharedPreferences = ctx.applicationContext.getSharedPreferences(file, Context.MODE_PRIVATE)
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> _changes.value++ }

    init {
        // SharedPreferences keeps listeners only weakly. Hold a strong reference here,
        // or the listener can be garbage-collected and screens stop updating.
        HELD.add(listener)
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    /** Tells observers that a value changed (also covers writes made from any thread). */
    protected fun touched() { _changes.value = _changes.value + 1 }

    private companion object {
        val HELD = java.util.Collections.synchronizedList(mutableListOf<SharedPreferences.OnSharedPreferenceChangeListener>())
    }

    protected fun str(def: String) = object : ReadWriteProperty<Any?, String> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getString(property.name, def) ?: def
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) { sp.edit().putString(property.name, value).apply(); touched() }
    }

    protected fun int(def: Int) = object : ReadWriteProperty<Any?, Int> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getInt(property.name, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) { sp.edit().putInt(property.name, value).apply(); touched() }
    }

    protected fun long(def: Long) = object : ReadWriteProperty<Any?, Long> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getLong(property.name, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Long) { sp.edit().putLong(property.name, value).apply(); touched() }
    }

    protected fun bool(def: Boolean) = object : ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: KProperty<*>) = sp.getBoolean(property.name, def)
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) { sp.edit().putBoolean(property.name, value).apply(); touched() }
    }

    protected fun strSet(def: String) = object : ReadWriteProperty<Any?, Set<String>> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): Set<String> =
            (sp.getString(property.name, def) ?: def).split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Set<String>) {
            sp.edit().putString(property.name, value.joinToString(",")).apply()
            touched()
        }
    }
}

/** Everything you can change in Settings. */
class Settings(ctx: Context) : KvStore(ctx, "settings") {
    // ---------- General
    var onboarded by bool(false)
    /** The build whose "What's new" popup was last closed. 0 = never. */
    var smartMorning by bool(false)
    var leaveBy by int(8 * 60)
    var adaptLibrary by bool(true)
    var lowMotion by bool(false)
    var checkPurpose by bool(false)
    var seenBuild by int(0)

    // Pro (see core/Pro.kt). proUntil: 0 = none, Long.MAX_VALUE = lifetime.
    var proKey by str("")
    var proKind by str("")
    var proUntil by long(0L)
    var proChecked by long(0L)
    /** Signed licence token from li-license (LIP1.payload.signature). Pro is on only with a valid one. */
    var proToken by str("")
    /** When the user last opened a Stripe checkout; the app looks for the purchase for 3 days. */
    var proBuyAt by long(0L)
    var cloudBackupAt by long(0L)
    /** Off after "Delete my server data", so that the daily backup does not upload it again. */
    var cloudBackupOn by bool(true)
    /** "solid" or "clear" (Pro). */
    var widgetStyle by str("solid")
    /** Saved learning paths (Pro): JSON list of {path, unit}. */
    var pathLibrary by str("[]")
    /** system | light | dark | black */
    var themeMode by str("system")
    /** dawn | iris | ocean | forest | sunset | rose | teal | gold | dynamic */
    var accent by str("dawn")
    var name by str("")
    /** Master switch. Off = no lesson lock, no gate, no focus blocking. */
    var returnDates by str("")
    var ruleReview by str("")
    var previousRules by str("")
    var changedRules by str("")
    var observeUntil by long(0L)
    var observedOpens by int(0)
    var holidayUntil by long(0L)
    var confirmNight by bool(false)
    var consentNight by long(0L)
    var travel by bool(false)
    var tempThrough by long(0L)
    var tempEssentials by strSet("")
    var enabled by bool(true)
    /** "Pause Locked In" until this time. */
    var pausedUntil by long(0L)
    /** XP per day for the daily goal (Casual 20, Regular 50, Serious 100, Intense 150). */
    var dailyXpGoal by int(50)

    /** Daily time limits: "key=minutes;key=minutes". A key is an app package or "site:host". */
    var appLimits by str("")
    /** Length of a focus session from the Quick Settings tile or the app shortcut. */
    var tileFocusMin by int(25)

    // ---------- Friends (see core/Social.kt)
    var socialOn by bool(false)
    var socialSecret by str("")
    var socialCode by str("")
    var socialId by str("")
    var socialEmoji by str("🙂")
    var socialName by str("")
    /** The ID of this app at Firebase, and what our server knows about it (see core/Push.kt). */
    var pushId by str("")
    var pushSent by str("")
    /** Card duel results that the server does not have yet, as JSON (see learn/Duel.kt). */
    var duelPending by str("")
    /** Tell friends with a notification when they cheer you. */
    var cheerNotify by bool(true)
    /** Once a day at most: you dropped places in your league. */
    var leagueNotify by bool(true)
    /** 9pm: a one-line recap of the day. */
    var dailyRecap by bool(true)
    var scheduleHeadsUp by bool(true)
    var focusDnd by bool(false)

    // ---------- Build 122: new pages (each one is JSON or a plain value; see the file in learn/ with the same name)
    /** The crossword that you work on now, and how many you finished. */
    var crossword by str("")
    var crosswordsDone by int(0)
    var mindMaps by str("")
    /** Fast reader: the text, the word you are at, and the words a minute. */
    var readerText by str("")
    var readerAt by int(0)
    var readerWpm by int(250)
    /** Graph calculator: the functions and the last results. */
    var graphs by str("")
    var calcHistory by str("")
    /** Night sky: the name of your city. */
    var skyCity by str("")
    /** Class recorder: the list of recordings. The sound files are in files/recordings. */
    var recordings by str("")
    /** Desk clock: tall | round | words, and the seconds. */
    var deskStyle by str("tall")
    var deskSeconds by bool(true)
    /** Photo a day: the lines under the photos, and the evening notice. */
    var photoLines by str("")
    var photoNotice by bool(false)
    /** Focus music: the mood, and the minutes. */
    var musicMood by str("")
    var musicMinutes by int(25)

    // ---------- Build 126: new pages (JSON; see the file in learn/ with the same name)
    var orderLists by str("")
    var compares by str("")
    var fillTables by str("")
    var drawIts by str("")
    /** The explainer videos that you watched, and if the voice of the phone reads them. */
    var toonSeen by str("")
    var toonVoice by bool(true)
    /** Exam bosses: the life that you saw last, and the day that you beat one. A line is "exam=value". */
    var bossSeen by str("")
    var bossWon by str("")
    var labDone by str("")
    /** Map practice: for each country, the ways that were right the last time. See Atlas.known. */
    var atlas by str("")
    /** Dictation: your own list, your mistakes (language, text, sentence), and how many you wrote. */
    var dictOwn by str("")
    var dictMiss by str("")
    var dictDone by int(0)
    /** Learn an alphabet: the letters that you know. See Abc.known. */
    var abcKnown by str("")
    /** Read music: the best round of each kind. See Staff.best. */
    var musicBest by str("")
    /** Code puzzles: the ones that you solved, and your own program. See Code.done. */
    var codeDone by str("")
    var codeOwn by str("")
    /** Chemistry: the equations and molecules that you did. See Chem.done. */
    var chemDone by str("")
    var verbDrills by str("")
    var capsules by str("")
    var guessTimes by str("")
    var studyBingo by str("")

    // ---------- Daily lesson (the lock)
    var lessonLock by bool(true)
    var windowStartHour by int(5)
    var windowEndHour by int(13)
    var alarmBufferMin by int(120)
    var minMinutes by int(15)
    var maxMinutes by int(30)
    var weekendLength by bool(false)
    var weekendMin by int(5)
    var weekendMax by int(15)
    var preferredChannels by strSet("")
    var mutedChannels by strSet("")
    var videosPerSession by int(1)
    var quizQuestions by int(6)
    var passPercent by int(70)
    var breakMinutes by int(15)
    /** Safety: the lock lets go after this many minutes of screen-on lock time. */
    var maxLockMin by int(150)
    var genres by strSet("study,educational")
    var customChannels by str("")

    // ---------- Morning lock (see guard/Morning.kt): the whole phone, for the first minutes of the day
    var morningLock by bool(false)
    var morningMin by int(20)
    var morningFromMin by int(5 * 60)
    var morningUntilMin by int(12 * 60)
    /** Apps that still open during the morning lock, for example a health app. */
    var morningAllowed by strSet("")

    /** How you can end the morning lock early: "" (you cannot) | steps | code */
    var morningProof by str("")
    /** The barcode you saved for [morningProof] = code, for example on your toothpaste. */
    var morningCode by str("")
    /** Habit ids on the morning lock screen. Empty = the first 3 habits of the day. */
    var routineHabits by strSet("")

    // ---------- Night lock (see guard/Night.kt): the whole phone, from bedtime to your alarm. Shares [morningAllowed].
    var nightLock by bool(false)
    var nightFromMin by int(22 * 60 + 30)
    var nightUntilMin by int(7 * 60)

    /** What you asked for in the setup: sleep, scroll, learn, focus, habits. */
    var helpWith by strSet("")

    // ---------- Work / school hours (no lock, no gate)
    var workEnabled by bool(false)
    var workStartMin by int(9 * 60)
    var workEndMin by int(17 * 60)
    var workWeekdaysOnly by bool(true)
    /** Days the quiet hours apply. Bit 0 = Monday … bit 6 = Sunday. -1 = not set yet (use workWeekdaysOnly). */
    var workDays by int(-1)
    fun workDayMask(): Int = if (workDays >= 0) workDays else if (workWeekdaysOnly) 0b0011111 else 0b1111111

    // ---------- Focus schedules (JSON list, see guard/Schedules.kt)
    var focusSchedules by str("[]")

    // ---------- Study mode (see guard/Study.kt)
    /** Ask for it every day, at [studyAtMin], on [studyDays] (bit 0 = Monday). */
    var studyDaily by bool(false)
    var studyMin by int(20)
    var studyDays by int(0b1111111)
    var studyAtMin by int(19 * 60)
    /** At that time the phone locks until you start. Off = only a reminder. */
    var studyLock by bool(true)
    /** silent | timer */
    var studyKind by str("silent")
    var studySubject by str("📚 Textbook")
    /** Your own subjects, one per line. */
    var studySubjects by str("")
    /** Reading plans (JSON list, see learn/Plans.kt). [studySubject] can be the key of one. */
    var studyPlans by str("[]")
    /** Exams with their chapters (JSON list, see learn/Exams.kt). [studySubject] can be the key of one. */
    var exams by str("[]")
    /** How well it hears voices: 0 = only loud ones close by, 1 = normal, 2 = also quiet ones. */
    var studySense by int(1)
    /** Seconds of quiet before the timer runs again. */
    var studyQuietSec by int(5)
    var studyBuzz by bool(true)
    var studyScreenOn by bool(true)
    /** Apps that open during study, for example a Bible or a textbook app. */
    var studyAllowed by strSet("")
    /** Notices for study invites and group rooms. */
    var studyInvites by bool(true)
    /** A break after this many minutes of study. 0 = no breaks. */
    var studyEvery by int(0)
    /** The timer in the status bar, on the lock screen and in the notification list (guard/LiveTimer.kt). */
    var liveTimer by bool(true)
    /** Study film (core/StudyFilm.kt): film the next session, and with which camera. */
    var filmNext by bool(false)
    var filmFront by bool(true)
    /** The apps on the calm home screen (ui/main/HomeActivity.kt). Empty = the usual ones of the phone. */
    var homeApps by str("")
    /** Quiet inbox (guard/Inbox.kt): hold notifications back while you study, and also in a focus session. */
    var inboxOn by bool(false)
    var inboxFocus by bool(false)
    var inboxCodes by bool(true)
    /** Names of people that come through (one on each line), and apps. */
    var inboxPeople by str("")
    var inboxApps by strSet("")
    /** How many it held back so far. */
    var inboxCount by int(0)
    /** The sound during study (see guard/Noise.kt), or empty. */
    var studySound by str("")
    /** Minutes a week for each subject (JSON, see learn/Subjects.kt). */
    var subjectGoals by str("{}")
    /** Texts to learn by heart, and scores of practice tests (JSON, see learn/Texts.kt and learn/Practice.kt). */
    var texts by str("[]")
    var tests by str("[]")
    /** The timetable (JSON, see learn/Timetable.kt), and between which times the study plan of a day may be. */
    var classes by str("[]")
    var classBlock by bool(false)
    var planFrom by int(16 * 60)
    var planTo by int(21 * 60)
    /** Minutes of study a day, at most. */
    var planMost by int(120)
    /** The shared home: the last lists from the server, and the changes that it does not have yet. */
    var homeSaved by str("")
    var homeOps by str("")
    /** Your phone calendar: its events take time in the study plan. [calOff]: calendars that do not count. [calMine]: the events that this app made. */
    var calOn by bool(false)
    var calOff by strSet("")
    var calMine by str("")
    /** Minutes for one chapter, for the plan until the exam. */
    var calEach by int(45)
    var planTell by bool(true)
    /** Homework (JSON, see learn/Homework.kt). */
    var homework by str("[]")
    /** The hour at which you study best, or -1 (see learn/Hours.kt). The plan puts hard work there, if [planPeak]. */
    var bestHour by int(-1)
    var planPeak by bool(true)
    /** The topics that you explained today: the day, then the ids. */
    var explained by str("")
    /** Teach it back: lines of "score:id=best" and "day:yyyy-MM-dd=id1,id2". */
    var taught by str("")
    /** The exams that you warmed up for today: the day, then the ids. */
    var warmedUp by str("")
    /** The exams that you crammed for today: the day, then the ids. */
    var crammed by str("")
    /** The last blurt result of each exam: lines of "id=percent". */
    var blurts by str("")
    /** The exam-day kit of each exam, as JSON: {"examId": {"items": [...], "done": [...]}}. Empty = the default items, nothing ticked. */
    var kits by str("")
    /** The exam morning plan of each exam, as JSON: [{"id": examId, "s": start, "t": travel, "e": early, "r": review, "b": breakfast, "y": ready}], all in minutes. The oldest are first. */
    var mornings by str("")
    /** Spaced re-reads of exam chapters, as JSON: [{"id": examId, "c": {"Chapter 1": ["2026-12-10"]}}]. */
    var rereads by str("")
    /** Grade goal plans for exams, as JSON: [{"id": examId, "t": target, "i": [{"n": name, "w": weight, "m": mark}]}]. */
    var grades by str("")
    /** Per-exam cheat sheets, as JSON: [{"id": examId, "n": [{"t": title, "b": body, "k": kind, "p": pinned}]}]. */
    var cheatSheets by str("")
    /** The mistake notebook of each exam, as JSON: [{"id": examId, "e": [{"i": id, "t": topic, "n": note, "w": why, "d": day, "f": fixed}]}]. */
    var mistakes by str("")
    /** Traffic lights of the chapters of each exam, as JSON (see learn/Lights.kt). */
    var lights by str("")
    /** A chapter that you chose for the next study session (see Exams.picked). */
    var studyChapter by str("")
    /** Questions for the teacher, as JSON (see learn/Ask.kt). */
    var questions by str("")
    /** Thoughts that you parked during study, as JSON (see learn/Parking.kt). */
    var parked by str("")
    /** Your letter to yourself (see learn/Letter.kt). */
    var letter by str("")
    /** Exam hall: the last writing time and reading time, in minutes. */
    var hallMin by int(60)
    var hallReadMin by int(0)
    /** Guess and result of each exam, as JSON: {"examId": [{"d": date, "k": kind, "g": guess, "r": real}]}. */
    var guesses by str("")
    /** Sleep check: your wake time in minutes of the day (-1 = not set), and the hours of sleep you want. */
    var wakeAt by int(-1)
    var sleepHours by int(8)
    /** The most cards that you got in one sprint. */
    var sprintBest by int(0)
    /** The best time of the match game in milliseconds. 0 = none. */
    var matchBest by long(0L)
    /** Your memory palaces, as JSON (see learn/Palace.kt). */
    var palaces by str("")
    /** Your saved memory sentences, as JSON (see learn/Mnemonic.kt). */
    var mnemonics by str("")
    /** Reward jar: the reward, the size and the earned rewards, as JSON (see learn/Jar.kt). */
    var jar by str("")
    /** Countdown wallpaper: the look, where it goes (0 home, 1 lock, 2 both), the daily update and the day of the last one. */
    var wallpaperLook by int(0)
    var wallpaperTarget by int(1)
    var wallpaperDaily by bool(false)
    var wallpaperDay by str("")
    /** Face down: your total and best time, as JSON (see learn/FaceDown.kt). */
    var faceDown by str("")
    /** Start ritual: on or off, and your list, as JSON (see learn/Ritual.kt). */
    var ritual by str("")
    /** Instead of that: your small things and when you did one, as JSON (see learn/Instead.kt). */
    var instead by str("")
    /** Life: the things that wait, the people, and the lists for the bag, as JSON (see learn/WaitBuy.kt, Touch.kt, Bag.kt). */
    var waitBuy by str("")
    var keepTouch by str("")
    var bag by str("")
    /** Their notices, all off until you turn them on, and the minute of the day for the bag. */
    var waitNotify by bool(false)
    var touchNotify by bool(false)
    var bagNotify by bool(false)
    var bagAt by int(20 * 60)
    /** Wind down (see learn/WindDown.kt): three good things and the routine steps as JSON, the sleep sound, and the notice. */
    var goodThings by str("")
    var routine by str("")
    var sleepSound by str("")
    var sleepMin by int(30)

    /** Podcasts and sleep stories (see learn/Cast.kt): the finished files as JSON, where you stopped ("id:ms,..."), the speed in percent, and the two people. */
    var casts by str("[]")
    var castAt by str("")
    var castSpeed by int(100)
    var castHosts by str("0,6")
    var castThink by int(4)
    var storyWho by int(9)
    var storySound by str("rain")
    var storyAfter by int(10)
    /** Morning briefing: say it one time each morning when you open the app, and the last day it did. */
    var briefAuto by bool(false)
    var briefDay by str("")
    /** Say it like them, numbers by ear, and the talk coach. */
    var melodyLang by str("es-ES")
    var melodyBest by int(0)
    var melodyDone by int(0)
    var numbersLang by str("es-ES")
    var numbersBest by str("")
    var talks by str("[]")
    var routineNotify by bool(false)
    var routineAt by int(21 * 60 + 30)
    /** Move (see learn/Water.kt, Intervals.kt, Outside.kt, Sitting.kt). The notices are off until you turn them on. */
    var water by str("")
    var waterNotify by bool(false)
    var waterFrom by int(9 * 60)
    var waterUntil by int(20 * 60)
    var intervalWork by int(30)
    var intervalRest by int(15)
    var intervalRounds by int(8)
    var outside by str("")
    var sitNotify by bool(false)
    var sitMin by int(45)
    /** Meals, cook timers and chores, as JSON (see learn/Meals.kt, CookTimers.kt, Chores.kt). The chore notice is off until you turn it on. */
    var meals by str("")
    var cookTimers by str("")
    var chores by str("")
    /** Money, care and hobbies, as JSON (see learn/Money.kt, Care.kt, Hobbies.kt). Their notices are off until you turn them on. */
    var money by str("")
    var care by str("")
    var hobbies by str("")
    var billNotify by bool(false)
    var careNotify by bool(false)
    var choreNotify by bool(false)
    /** Trips, dates to remember and upkeep, as JSON (see learn/Trips.kt, KeyDates.kt, Upkeep.kt). Their notices are off until you turn them on. */
    var trips by str("")
    var keyDates by str("")
    var upkeep by str("")
    var tripNotify by bool(false)
    /** The Toolbox (see ui/toolbox): favourite tool ids, and what the tools save, as JSON (see learn/ToolData.kt). */
    var toolFavs by strSet("")
    /** Tools whose "How to use" steps were opened once, so the next visit starts closed. */
    var toolSeen by strSet("")
    var wheelOptions by str("")
    var teamNames by str("")
    var decisions by str("")
    var tallies by str("")
    var stopwatch by str("")
    /** The "Remember it" tools: lists of records, as JSON (see learn/Keep.kt). */
    var toolStash by str("")
    var toolLent by str("")
    var toolParked by str("")
    var toolSizes by str("")
    var toolWatch by str("")
    var toolPlaces by str("")
    var toolRecipes by str("")
    var toolWishes by str("")
    var toolBucket by str("")
    var toolLines by str("")
    /** The Family tools: star chart goals, reward jar, reading log and allowance, as text lines (see learn/FamilyKit.kt). */
    var toolStars by str("")
    var toolRewardJar by str("")
    var toolReadLog by str("")
    var toolAllowance by str("")

    /** The "A better day" tools. Sets of days are "2026-12-20,..." (see learn/DayTools.kt). */
    /** The "Calm and body" tools: "2026-12-20:4,..." (last 120 days) and a set of favourite sentence numbers. */
    var toolMood by str("")
    var toolAffirmFav by strSet("")
    /** The "Know it" tools: kept idioms, as numbers of places in the list (up to 30). */
    var toolIdiomFav by strSet("")
    /** The "Kitchen and home" tools: saved dinner idea numbers (up to 20), and fridge foods as "name;day" lines (up to 60). */
    var toolDinnerFav by strSet("")
    /** The Create tools: kept story starters ("L12" or "M3-5-7") and kept names ("Pet|Biscuit"), up to 30 each. */
    var toolStoryFav by strSet("")
    var toolNameFav by strSet("")
    var toolTeamFav by strSet("")
    /** The "Plan it" tools (see learn/PlanKit.kt): matrix tasks, today's lists, today's blocks, the last weekly review, decisions, the goal ladder and countdowns. */
    var toolMatrix by str("")
    var toolTop3 by str("")
    var toolOneThreeFive by str("")
    var toolBlocks by str("")
    var toolWeekly by str("")
    var toolDecisions by str("")
    var toolLadder by str("")
    var toolCountdowns by str("")
    var toolFridge by str("")

    /** The "Mind and habits" tools (see learn/MindKit.kt): habit ticks, top values, strengths, today's self-care ticks and journal entries. */
    var toolHabits by str("")
    var toolValues by str("")
    var toolStrengths by str("")
    var toolSelfCare by str("")
    var toolJournal by str("")

    var toolWins by str("")
    var toolKindDrawn by str("")
    var toolKindDone by str("")
    var toolQuestions by str("")
    var toolWords by str("")
    /** The Study helpers: the one writing goal (see learn/StudyMath.kt) and the starred study words (see learn/StudyWords.kt). */
    var toolWordGoal by str("")
    var toolVocabFav by str("")
    var toolRiddleGot by str("")
    var toolRiddleMissed by str("")
    var toolNoSpend by str("")
    var toolDeclutter by str("")
    var toolDeclutterStart by str("")
    /** Brain games: best scores and streaks, one "key=number" on each line (see learn/BrainGames.kt). */
    var toolGames by str("")
    /** Typing speed and reading speed: the best words a minute. 0 means none yet. */
    var toolTypingBest by int(0)
    var toolReadingBest by int(0)
    /** Gadgets: "bpm,signature", level zero "x,y", lamp "colour,brightness", "minutes,seconds", zone ids one a line. */
    var toolMetro by str("")
    var toolLevelZero by str("")
    var toolLamp by str("")
    var toolHourglass by int(3)
    var toolScore by str("")
    var toolClockSetup by str("")
    var toolCities by str("")
    /** The Travel tools: the travel journal (see learn/Travel.kt, one entry on each line) and the luggage limit in kg. */
    var toolTravelLog by str("")
    var toolLuggageLimit by str("23")
    /** Money and work tools (see learn/WorkMoney.kt): this week's hours, typed exchange rates, subscriptions and net worth lines. */
    var toolTimesheet by str("")
    var toolFx by str("")
    var toolSubs by str("")
    var toolNetWorth by str("")
    /** Fitness tools: the best plank time in seconds, and the workout log (see learn/Fitness.kt), one entry on each line. */
    var toolPlankBest by int(0)
    var toolWorkout by str("")
    /** Phone tools: the first day of the week in the Year calendar (0 Monday, 1 Sunday) and the best tap score in 10 seconds. */
    var toolWeekStart by int(0)
    var toolTapBest by int(0)
    /** Maths practice (see learn/Maths.kt): what you know, as JSON, and the topics you chose (empty = all). */
    var maths by str("")
    var mathsTopics by strSet("")
    /** Essays and their quotes, as JSON (see learn/Essay.kt). */
    var essays by str("")
    /** Speaking practice (see learn/Speak.kt): the language, your own sentences and the best scores, as JSON. */
    var speakLang by str("en-GB")
    var speakOwn by str("")
    var speakBest by str("")
    /** Where my day went (see learn/DayUse.kt): the totals of past days, as JSON. */
    var dayUse by str("")
    /** Stickers and places (see learn/Tags.kt, learn/Places.kt), as JSON. */
    var tags by str("")
    var places by str("")
    /** Sleep and steps from Health Connect (see core/Health.kt): day to [minutes asleep, steps], as JSON. Off until you turn it on. */
    var healthOn by bool(false)
    var health by str("")
    /** The AI of the phone itself (see learn/Nano.kt). Off until you turn it on. */
    var nanoOn by bool(true)
    var nanoHere by bool(false)
    /** Tokens that the phone AI reads and writes in one go. */
    var nanoLimit by int(4000)
    /** Make it yours (see learn/Yours.kt): the order of the parts, and what is hidden. */
    var yoursOrder by str("")
    var yoursHidden by strSet("")
    /** LockedIn on the PC (see core/PcLink.kt). The key belongs to this phone and your PC only. */
    var pcKey by str("")
    var pcName by str("")
    var pcHost by str("")
    /** 2 = the PC has the page, and reads encrypted lines. [pcGot] = the last thing from the page that this phone did. */
    var pcV by int(1)
    var pcGot by long(0L)
    var pcWords by strSet("youtube,reddit,x,instagram,tiktok,facebook,netflix,twitch,steam,discord")
    var pcFocus by bool(true)
    var dateNotify by bool(false)
    var upkeepNotify by bool(false)
    /** Books and challenges, as JSON (see learn/Books.kt, Challenges.kt). The challenge notice is off until you turn it on. */
    var books by str("")
    var challenges by str("")
    var challengeNotify by bool(false)
    /** The past paper attempts of each exam, as JSON: {"examId": [{"d": date, "m": minutes, "s": score, "o": out of}]}. */
    var papers by str("")
    /** Label the picture: the sets and their boxes, as JSON (see learn/Pictures.kt). */
    var pictures by str("")
    /** Read aloud: seconds to think, the speed in percent, and how many cards. */
    var listenThink by int(6)
    var listenSpeed by int(100)
    var listenMax by int(20)
    /** Walk and recall: you mark each answer, and missed cards come again. */
    var listenRecall by bool(false)
    /** The last year whose review you opened. */
    var yearSeen by int(0)

    // ---------- Emergency exit strictness: hold | type | wait
    var workspace by str("Learner")
    var deskPins by strSet("")
    var hiddenTabs by strSet("")
    var lastTab by str("today")
    var privateRecents by bool(false)
    var tapExit by bool(false)
    var essentialApps by strSet("")
    var exitLeft by bool(false)
    var stallSeconds by int(45)
    var showRecovery by bool(true)
    var oneCard by bool(false)
    var exitMode by str("hold")
    var exitWaitMin by int(10)

    // ---------- Learning path (see learn/Paths.kt): JSON of the chosen path, and the next unit
    var pathJson by str("")
    var pathUnit by int(0)

    // ---------- Grow (see learn/Grow.kt): the current goal and the experiments, as JSON
    var goalJson by str("")
    var experimentsJson by str("[]")
    /** The day you last used an idea from a lesson, and the day you last did a breathing session. */
    var ideaDay by str("")
    var calmDay by str("")
    /** Calm (see learn/Calm.kt): JSON of the daily stress check-ins, day to 1..5. Stays on the phone. */
    var stress by str("")

    // ---------- Weekly report notification
    var weeklyReport by bool(true)
    var eveningReminder by bool(true)
    /** Pocket cards: one due card in a notification every few hours in the day. */
    var pocketCards by bool(false)
    var pocketHours by int(3)
    /** Review: type the answer of a flashcard before you see it. */
    var typeAnswers by bool(false)

    // ---------- Mindful gate (distracting apps)
    var gateEnabled by bool(true)
    var gatedApps by strSet(DEFAULT_GATED)
    /** Breathing pause length for the first open of the day. */
    var gateBaseSec by int(8)
    /** Each extra open today adds this many seconds (max 30 s). */
    var gateGrowSec by int(3)
    /** Screen-time bank: free minutes you start each day with. */
    var bankFreeMin by int(20)
    /** Use the bank (opening a gated app spends earned minutes). Off = gate only. */
    var bankEnabled by bool(true)
    var earnPerLessonMin by int(30)
    var earnPerCardSec by int(60)
    /** Gate and focus also apply to these websites in Chrome, Samsung Internet, Firefox, Edge and Brave. */
    var siteBlocking by bool(true)
    var gatedSites by strSet(DEFAULT_SITES)
    var blockShorts by bool(false)
    var blockReels by bool(false)
    var grayscaleHint by bool(false)

    // ---------- Messaging during the lesson / focus
    var messagingApps by strSet(DEFAULT_MESSAGING)
    var messagingBudgetSec by int(300)

    // ---------- AI (your own keys; all optional)
    var geminiKey by str("")
    var geminiModel by str("gemini-flash-latest")
    var groqKey by str("")
    var groqModel by str("openai/gpt-oss-120b")
    var openRouterKey by str("")
    var openRouterModel by str("openrouter/free")
    var claudeKey by str("")
    var claudeModel by str("claude-haiku-5-5")
    var youtubeKey by str("")

    // ---------- Review
    var desiredRetention by int(90)
    var newCardsPerDay by int(20)

    fun isPaused() = maxOf(pausedUntil, observeUntil) > System.currentTimeMillis()

    companion object {
        const val DEFAULT_GATED =
            "com.instagram.android,com.zhiliaoapp.musically,com.ss.android.ugc.trill,com.twitter.android," +
                "com.snapchat.android,com.facebook.katana,com.reddit.frontpage"
        const val DEFAULT_SITES = "instagram.com,tiktok.com,reddit.com,x.com,twitter.com,facebook.com,youtube.com/shorts"
        const val DEFAULT_MESSAGING =
            "com.whatsapp,com.facebook.orca,com.google.android.apps.messaging,com.samsung.android.messaging," +
                "com.android.mms,org.telegram.messenger,org.thoughtcrime.securesms,com.discord"
    }
}

/** Live state of the lesson lock, focus session and gate passes. Survives app restarts. */
class LockState(ctx: Context) : KvStore(ctx, "lock") {
    /** False for an extra lesson you chose to do: it never holds the phone. */
    var locking by bool(true)
    // Lesson
    var active by bool(false)
    var day by str("")
    var phase by str("") // PICKING, VIDEO, QUIZ, EXPLAIN, DONE
    var startedAt by long(0L)
    var completedDay by str("")
    var videoId by str("")
    var videoTitle by str("")
    var videoChannel by str("")
    var videoDuration by int(0)
    var positionSec by int(0)
    var watchedSec by int(0)
    var videosDone by int(0)
    var offlineRequested by bool(false)
    var requestedVideo by str("")
    var fromQueue by bool(false)
    var deferredQueueIds by strSet("")
    var lessonBookmarks by str("")
    var pickError by str("")
    // The first Smart mornings deadline is fixed for the whole session, even on retry.
    var releaseAt by long(0L)
    var bootId by int(-1)
    var recoveryReason by str("")
    var lessonUntil by long(0L)
    var lockedSec by int(0)
    var breakUsedMin by int(0)
    var breakUntil by long(0L)
    var breakFrom by long(0L)
    var msgUsedSec by int(0)
    var quizJson by str("")
    var quizRound by int(0)

    /** Places (core/PlaceWatch.kt): the place that started the focus session, and "id|time" of the place where you are. */
    var placeFocus by str("")
    var placeIn by str("")

    // Morning lock. *Day values are dates ("yyyy-MM-dd").
    var mornStart by long(0L)
    var mornUntil by long(0L)
    /** A lock started and its end was not handled yet. */
    var mornLive by bool(false)
    var mornDay by str("")
    var mornWaitDay by str("")
    var mornExitDay by str("")
    var mornCountDay by str("")
    var mornCount by int(0)
    /** The next alarm, and the last one that rang, with the clock app that set them. */
    var mornNext by long(0L)
    var mornNextPkg by str("")
    var mornRang by long(0L)
    var mornAlarmPkg by str("")
    /** Phone use since the last lock ended. */
    var mornUsedSec by int(0)
    var mornLastUse by long(0L)

    /** The [mornStart] of the lock that already got the routine bonus. */
    var mornBonusFor by long(0L)
    /** The last days with a finished morning lock, newest last, for challenges with friends. */
    var mornDoneDays by str("")

    // Night lock
    var nightLive by bool(false)
    var nightSkipUntil by long(0L)
    var nightLooks by int(0)

    // Study mode: the session, and what is done today
    var studyOn by bool(false)
    var studyKind by str("")
    var studySubject by str("")
    var studyGoalSec by int(0)
    /** The reading plan of this session (empty = none), and its place when the session began. */
    var studyPlan by str("")
    var studyPlanFrom by int(0)
    /** The exam and the chapter of this session: "id\nchapter" (empty = none). */
    var studyExam by str("")
    /** Exam hall: the reading time of this session, the announcements so far, its exam id, and "id|minutes" of a paper that waits for a score. */
    var studyReadSec by int(0)
    var hallSaid by int(0)
    var hallExam by str("")
    var hallLog by str("")
    /** The homework of this session (its id, or empty). */
    var studyTask by str("")
    /** Time that already counts, and since when the clock runs (elapsedRealtime; 0 = it is stopped). */
    var studyAccMs by long(0L)
    var studySince by long(0L)
    var studyBoot by int(0)
    var studyStartedAt by long(0L)
    /** How often voices stopped the timer. */
    var studyStops by int(0)
    /** Minutes between breaks (0 = none), breaks so far, and when this break ends (elapsedRealtime; 0 = no break now). */
    var studyEvery by int(0)
    var studyBreaks by int(0)
    var studyBreakEnd by long(0L)
    /** The camera makes pictures of this session (core/StudyFilm.kt). */
    var filmOn by bool(false)
    /** How long this break is, and the study time (ms) at which the last one came. */
    var studyRestSec by int(300)
    var studyBreakAt by long(0L)
    /** Quiet inbox (guard/Inbox.kt): keys of the notifications that wait, as JSON, and until when the phone keeps them. No words of them. */
    var inboxKeys by str("[]")
    var inboxDrop by str("[]")
    var inboxUntil by long(0L)
    var studyDay by str("")
    var studyDaySec by int(0)
    var studySkipDay by str("")
    var studySnoozeUntil by long(0L)
    var studySnoozeDay by str("")
    var studySnoozes by int(0)

    // Study with a friend (see guard/Together.kt)
    /** The session with a friend (JSON of Social.Room; empty = none), and how mine ended: "", "done" or "left". */
    var studyWith by str("")
    var studyWithEnd by str("")
    var studyWithSec by int(0)
    var studyWithEndAt by long(0L)
    /** The newest session that I started, and the news that I got a notice for. */
    var roomLast by long(0L)
    var roomNews by str("")
    /** Fixed times with friends (JSON, see guard/Dates.kt), and days that I did but did not send yet: "id:day,...". */
    var studyDates by str("[]")
    var dateMarks by str("")

    // Focus
    var focusUntil by long(0L)
    var focusStartedAt by long(0L)
    var focusMinutes by int(0)

    /** Strict "wait" exit: when the wait ends (0 = not started). */
    var exitWaitUntil by long(0L)
    /** You used the emergency exit during a focus schedule: it stays off until this time. */
    var scheduleSkipUntil by long(0L)
    /** After an emergency exit on the daily-limit screen: that app is allowed until this time. */
    /** Optional "what are you working on" for the current focus session. */
    var focusTask by str("")
    var limitPass by str("")
    var limitPassUntil by long(0L)

    // Gate: an app you let through, and until when.
    var passPurpose by str("")
    var checkAt by long(0L)
    var passApp by str("")
    var passUntil by long(0L)
    var passStartedAt by long(0L)
}
