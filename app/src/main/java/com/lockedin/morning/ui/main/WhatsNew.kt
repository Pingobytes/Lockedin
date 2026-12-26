package com.lockedin.morning.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.ui.theme.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lockedin.morning.App
import com.lockedin.morning.ui.theme.BigButton
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.GroupLine
import com.lockedin.morning.ui.theme.LineRow
import com.lockedin.morning.ui.theme.Pic
import com.lockedin.morning.ui.theme.SectionTitle
import com.lockedin.morning.ui.theme.extra
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.windowInsetsTopHeight

/**
 * The popup after an update. Add a [Note] for every release that users should hear about.
 * Builds with no note (small fixes) show nothing.
 */
object WhatsNew {
    /** [route] = a "Try it" button opens that screen (the same names as the routes in MainScaffold). */
    data class Item(val emoji: String, val title: String, val text: String, val route: String? = null)
    /** [tour] = also show the whole list of features, because many things moved. */
    data class Note(val build: Int, val items: List<Item>, val tour: Boolean = false)
    data class Section(val title: String, val items: List<Item>)

    /** Newest first. */
    val NOTES = listOf(
        Note(162, listOf(
            Item("🧰", "Study desk", "Find tools by category, search with several words and use the bookmark to pin a favourite.", "desk/home"),
            Item("🚫", "Shorts & Reels", "Open Shorts from Today. See which apps are covered and what to check if blocking is off.", "settings/BLOCK"),
        )),
        Note(160, listOf(
            Item("🚫", "Shorts & Reels", "The Shorts blocker also works in YouTube Morphe now. Switch on Block YouTube Shorts for both apps.", "settings/BLOCK"),
        )),
        Note(159, listOf(
            Item("🧰", "Study desk", "Study desk is one place for all new tools. Search it with a few words, or say what you want to do.", "desk/home"),
            Item("🚪", "Safer exits", "Each lock has a button to leave. Locks and safety shows why a lock is on, its history and a place to try the exit.", "desk/safety"),
            Item("🧩", "Puzzle room", "Short puzzles that need thinking: broken machines, fair debates, bridges and more.", "desk/games"),
            Item("🔁", "Card order and ideas", "Choose how your cards mix, speak your answers and see why a card comes now.", "desk/reviewlab"),
            Item("🔒", "Privacy and storage", "See what leaves the phone. Make profiles, exports and a temporary session.", "desk/vault"),
            Item("👁", "Comfort and access", "Text size, reading ruler, vibration, simple words and buttons in reach of your thumb.", "desk/comfort"),
        ), tour = true),
        Note(156, listOf(
            Item("🎧", "Study podcast", "Study → Study podcast. Two people talk about your cards, a lesson or your own notes. One asks, you think, the other one answers. Listen with the screen off, tap a line to go there, and save or share the sound file. Your phone makes it.", "podcast"),
            Item("🌙", "Sleep stories", "Today → Life → Sleep stories. Six calm stories, read slowly, with rain or waves under them. The sound goes on after the story and gets quiet.", "stories"),
            Item("🌅", "Morning briefing", "Today → Life → Morning briefing, or the card on Today in the morning. The app says your day: classes, homework, exams, calendar, cards and sleep. It can do that by itself when you open the app in the morning.", "brief"),
            Item("🗣", "Say it like them", "Study → Say it like them. You see the melody of a sentence as a line. Say it, and your line lies over it. You get one tip at a time. 8 languages, or your own sentences.", "melody"),
            Item("💯", "Numbers by ear", "Study → Numbers by ear. Hear a price, a time, a year or a phone number in 8 languages, and type it.", "numbers"),
            Item("💬", "Talk coach", "Study → Talk coach. Practise a class talk with cards and a clock. Then see your time, your pace, your rests and how lively your voice is.", "talk"),
        )),
        Note(153, listOf(
            Item("🗣", "Human voice", "The app no longer has to speak like a robot. Open Settings → Voice, tap Get the human voice (145 MB, one time, use Wi-Fi) and choose one of 10 people. It is free, it works without internet, and no text leaves your phone. It reads Dictation, the lessons, the mini videos, Read aloud and Speaking practice.", "settings/VOICE"),
        )),
        Note(147, listOf(
            Item("🔬", "Science lab", "Study → Science lab. 8 experiments that move: a pendulum, waves, a lens, bulbs and a battery and more. Change them with sliders and do 3 tasks in each one.", "lab"),
            Item("🌍", "Map practice", "Study → Map practice. Find countries on a real map, name them, or know them by their capital or shape. The ones that you know turn green.", "atlas"),
            Item("👂", "Dictation", "Study → Dictation. Your phone says it and you write it: hard English words, sentences in 7 languages, or the list of your next test. You see each wrong letter, and your mistakes come back.", "dictation"),
            Item("✍️", "Learn an alphabet", "Study → Learn an alphabet. Hiragana, Katakana, Korean, Russian and Greek. Trace a letter with your finger, hear it, and then write it from memory. The app reads what you wrote.", "abc"),
            Item("🎹", "Read music", "Study → Read music. Learn the notes in both clefs on a small piano. Train your ear with high and low, jumps, and major and minor.", "readmusic"),
            Item("💻", "Code puzzles", "Study → Code puzzles. 70 puzzles with real Python. Say what a program prints, find the mistake, or build it. Then watch it run line by line. You can also write and run your own program.", "code"),
            Item("🧪", "Chemistry", "Study → Chemistry. Build 23 molecules from atoms, and balance 25 equations. You see each molecule of the reaction.", "chem"),
        )),
        Note(136, listOf(
            Item("🎬", "Explainer videos", "Study → Explainer videos. 34 short lessons that the app draws itself: the heart, atoms, volcanoes, fractions, eclipses and more. Each one takes about a minute, ends with a quiz and gives you flashcards. They need no internet.", "explainers"),
            Item("📡", "A lesson with no internet", "No internet in the morning? The lock screen now has the button Watch short lessons with no internet. They count as your lesson."),
            Item("👆", "Show me on this page", "Tap the play button at the top of a page, then Show me on this page. A hand points at the buttons on your own page, and you tap them. Tap Try it for a first go on the Water page.", "water"),
            Item("🏆", "Exam boss", "Each exam is now a boss with a life bar. A minute of study, a right card and a chapter hit it. A day with no study gives it a little life back. Beat it before the exam and get ${com.lockedin.morning.learn.Boss.PRIZE} XP. You find it on the page of an exam.", "bosses"),
        )),
        Note(132, listOf(
            Item("📺", "Mini videos", "Each feature now has its own short video: more than 400. A hand shows you where to tap on the real app, with made-up data. Find them in Settings → Backup & about → Mini videos, or tap the play button at the top of a page.", "videos"),
            Item("📺", "Video of the day", "Today shows one mini video that you have not seen. Turn it off in Make it yours.", "today"),
            Item("✏️", "Quick add", "Type \"biology test on Friday\", \"spent 4.50 on lunch\" or \"buy milk\". The app puts each line on the right page. It works without internet.", "add"),
            Item("📊", "Put in order", "Study → Put in order. Type the steps of a process. The app mixes them, and you tap them in the right order.", "order"),
            Item("👀", "Compare two things", "Study → Compare two things. Put points in two circles: only the first, both, only the second. Then test yourself.", "compare"),
            Item("🟦", "Fill the table", "Study → Fill the table. Paste a table, choose how many cells are empty, and fill them from memory.", "filltable"),
            Item("✏️", "Draw it", "Study → Draw it. Draw a diagram from memory before the sand runs out. Then tick the parts that you remembered.", "drawit"),
            Item("🗣️", "Verb drills", "Study → Verb drills. The present tense of 12 common verbs in Spanish, French, German and Italian.", "verbs"),
            Item("🎯", "Study bingo", "Study → Study bingo. Nine small study tasks each day. Three in a row is a bingo.", "studybingo"),
            Item("⏱️", "Guess the time", "Study → Guess the time. Guess how long a task takes, then see how long it really took.", "guesstime"),
            Item("⏳", "Time capsule", "Life → Time capsule. Write to yourself and choose the day when it opens.", "capsule"),
            Item("✅", "Repaired", "13 buttons next to a title are back, for example Add at Habits, + Goal at Study, and Stop at an experiment. The travel phrases no longer close the app."),
        )),
        Note(125, listOf(
            Item("🖥", "LockedIn on the PC", "A page on your Kubuntu PC with your timer and your day. Type a question, Enter, the answer, Enter: the card is on your phone. Run the install line again on the PC to get it.", "pc"),
            Item("🏠", "Shared home", "One shopping list and one chore list for the people you live with. When one person ticks the milk, it is ticked for all.", "household"),
            Item("📐", "Mark my work", "Take a photo of your maths. The app checks each step, circles the first mistake and gives you a new question of the same kind.", "markwork"),
            Item("📥", "Quiet inbox", "Notifications wait while you study. In your break you get one short list, and at the end they come back. The people that you choose come through at once.", "inbox"),
            Item("⏱", "Live timer", "The study timer stays in the status bar and on the lock screen, with a button for a break. The small chip needs Android 16 or newer.", "livetimer"),
            Item("📅", "Plan until the exam", "The app reads your phone calendar and puts study in your free hours, up to the exam. It can write the blocks in your calendar.", "calendarplan"),
            Item("📷", "Photo to timetable", "Take a photo of your school timetable. You check the classes, and one tap saves the week.", "timetablephoto"),
            Item("🧠", "Anki decks", "Bring in an .apkg file. The cards come in with their next day, so you do not start again.", "anki"),
            Item("🎥", "Study film", "Put the phone on a stand. An hour of study becomes a film of about 20 seconds with your timer on it.", "studyfilm"),
            Item("🌅", "Calm home screen", "Use LockedIn as the home screen of your phone: the time, your day and six apps. No feeds and no red dots.", "calmhome"),
            Item("🛠", "Repaired: cards from a photo", "Since build 122 the app could not read the text of a book page or of a scanned PDF. It can again.", "photo"),
        )),
        Note(124, listOf(
            Item("🔌", "Block the PC too", "One timer for both screens. When you study on the phone, your Kubuntu PC turns on Do Not Disturb, and YouTube and other sites go away. Life → Block the PC too.", "pc"),
            Item("🤖", "AI on this phone", "On a new Galaxy or Pixel, the AI of the phone itself now writes notes, quizzes and cards. No key, no account and no internet. Settings → Daily lesson.", "settings/DAILY"),
            Item("🎚", "Make it yours", "Choose what Today, Study and Life show, and drag the parts into your order. Or start from a set, for example Student or Less scrolling.", "yours/today"),
            Item("✏", "Maths practice", "Endless questions on 24 topics. Each has an answer in steps. It gets harder when you are right, and it comes back to your weak topics.", "maths"),
            Item("📝", "Essay planner", "Write your answer, collect quotes and fill the paragraphs. Then write against the clock, and check your draft.", "essays"),
            Item("🗣", "Speaking practice", "Hear a sentence and say it. You see which words were clear. 8 languages, or your own sentences.", "speak"),
            Item("📵", "Where my day went", "Your phone day on a 24-hour strip: each block is an app. Tap an hour to see it, and set a limit there.", "dayuse"),
            Item("👆", "Tap to start", "Touch an NFC sticker, and the study timer, focus, a glass of water or the wind-down starts. A sticker in the kitchen can end the morning lock.", "tags"),
            Item("🗺", "Places", "Focus turns on when you come to the library, and off when you leave. The places stay on your phone.", "places"),
            Item("😴", "Real sleep and steps", "Take the numbers of your watch or phone from Health Connect. What helps you then uses real sleep, not only your answers.", "health"),
        )),
        Note(122, listOf(
            Item("⬇️", "A much smaller app", "The download is now about 3.8 MB. It was 17.4 MB. Nothing was removed. The text reader for book pages now comes from Google Play services, one time."),
            Item("🟦", "Crossword", "A puzzle from your own flashcards. Tap a square, read the clue and type. Study → Crossword.", "crossword"),
            Item("🧠", "Mind maps", "Draw a topic as branches. Drag a branch to move it, then tap Make cards. Study → Mind maps.", "mindmaps"),
            Item("🎧", "Class recorder", "Record a class. Tap Mark this moment when the teacher says something important, and jump back to it later. Ask before you record. Study → Class recorder.", "recorder"),
            Item("⚡", "Fast reader", "One word at a time, at the speed that you choose. Paste a text, open a PDF or use your notes. Study → Fast reader.", "fastread"),
            Item("📈", "Graph calculator", "Sums with a history, and up to 4 graphs. It finds the zeros, the highest and lowest points and the crossings. Study → Graph calculator.", "graph"),
            Item("🌊", "Focus music", "Your phone writes a new quiet piece each time. 4 moods, no internet. You can also choose it as the sound of the study timer. Study → Focus music.", "music"),
            Item("⏰", "Desk clock", "A big clock for your desk, in 3 styles. It can also be the screen saver of your phone. Study → Desk clock.", "deskclock"),
            Item("📷", "Photo a day", "One photo and one line each day. Tap Play to see them as a film. Today → Life → Photo a day.", "photoday"),
            Item("🌙", "Night sky", "The stars, planets and Moon over your city now. Point your phone at the sky to see their names. Today → Life → Night sky.", "nightsky"),
            Item("🟦", "QR codes", "Make a code for your Wi-Fi, a link or your cards. A friend scans it and has your cards, with no internet. Today → Life → QR codes.", "qr"),
            Item("📄", "Scanned PDFs", "From your notes now also reads a PDF that is only pictures of pages. The first pages take about a second each.", "note"),
        )),
        Note(121, listOf(
            Item("🛠", "200 tools", "The Toolbox now has 200 tools. 90 new ones in 9 new groups: Fitness, Create, Party and games, Family and kids, Travel, Know it, Plan it, Phone tools, and Mind and habits. Use the search box at the top to find any tool. Every tool has a How to use card. Today → Life → Toolbox.", "toolbox"),
        )),
        Note(120, listOf(
            Item("🛠", "30 more tools", "The Toolbox now has 110 tools. Kitchen and home: recipe scaler, oven temperatures, egg timer, ingredient swaps, what's for dinner, fridge dates, coffee ratio, pan sizes, paint and area, laundry symbols. Money and work: pay converter, overtime, hours worked, stacked discounts, currency by hand, subscriptions, rent splitter, net worth, debt payoff, savings goal date. Study helpers: grade and GPA calculators, quadratic solver, fractions, prime factors, shape formulas, citation helper, writing goal, word of the day and a periodic table. Today → Life → Toolbox.", "toolbox"),
        )),
        Note(119, listOf(
            Item("🛠", "20 more tools", "The Toolbox now has 80 tools. A new group, Calm and body, has a breathing pacer, grounding, muscle relax, worry time, a mood check, a sleep calculator, tap tempo, a caffeine cutoff, a water guide and a daily affirmation. Ten new brain games: times tables, capital cities, memory pairs, colour echo, lights out, 2048, hangman, quick trivia, odd one out and mini sudoku. Today → Life → Toolbox.", "toolbox"),
        )),
        Note(118, listOf(
            Item("🛠", "10 more tools", "The Toolbox now has 60 tools: loan and savings, trip cost, a screen ruler, number systems, text tools, a password maker, Secret Santa, a typing test, a reading test and Would you rather. Today → Life → Toolbox.", "toolbox"),
            Item("❓", "How to use cards", "Every tool has a How to use card at the top. It is open the first time you visit a tool. Tap it to open it again.", "tool/coin"),
            Item("👆", "Try it buttons", "What's new and All features now have a Try it button. It takes you to that screen. Find All features in Settings → Backup & about.", "settings"),
        )),
        Note(117, listOf(
            Item("🛠", "Gadgets", "10 new tools: a metronome, spirit level, compass, night lamp, hourglass, scoreboard, game clock, world clock, date calculator and Morse flasher. The Toolbox now has 50 tools. Today → Life → Toolbox.", "toolbox"),
        )),
        Note(116, listOf(
            Item("🧠", "Brain games", "10 small games: reaction time, number memory, pattern repeat, a sliding puzzle, a maths sprint, word scramble, noughts and crosses, hidden mines, colour trap and number hunt. Today → Life → Toolbox.", "toolbox"),
        )),
        Note(115, listOf(
            Item("🛠", "A better day", "10 new tools: a wins log, kindness cards, a daily question, talk starters, a word and a riddle, a boredom button, eye rest, no-spend days and declutter. Today → Life → Toolbox.", "toolbox"),
        )),
        Note(114, listOf(
            Item("🛠", "Remember it", "10 new tools: where you put things, lent items, parking, sizes, a watch list, places, recipes, wishes, a bucket list and one line a day. Today → Life → Toolbox.", "toolbox"),
        )),
        Note(113, listOf(
            Item("🛠", "Toolbox", "10 handy tools: coin and dice, a spinning wheel, a unit converter, a bill splitter, a stopwatch and more. Today → Life → Toolbox.", "toolbox"),
        )),
        Note(112, listOf(
            Item("🎒", "Trips", "A packing list, a list for before you go and a countdown. Today → Life → Trips.", "trips"),
            Item("📅", "Dates to remember", "Birthdays with gift ideas, and renewals like your passport. Today → Life → Dates to remember.", "dates"),
            Item("🛠", "Car and home", "Jobs that repeat, with a ring that shows when each is due. Today → Life → Car and home.", "upkeep"),
        )),
        Note(111, listOf(
            Item("🟦", "A tidier Life", "Life is now one page of picture tiles. Today → Life → Show all.", "life"),
            Item("💰", "Spending and budgets", "Log what you spend and set an envelope for each category. You type it all: no bank connection. Today → Life → Spending.", "money"),
            Item("🏦", "Savings jars", "Name a goal and watch the jar fill. Today → Life → Savings.", "savings"),
            Item("💳", "Bills", "Subscriptions and bills with due days and a monthly total. Today → Life → Bills.", "bills"),
            Item("🌱", "Pets and plants", "Food, water and walks, with faces that are happier when you are up to date. Today → Life → Pets and plants.", "care"),
            Item("⏱", "Hobby practice", "A practice timer, a weekly ring and a streak that allows rest days. Today → Life → Hobbies.", "hobbies"),
        )),
        Note(110, listOf(
            Item("📚", "Books", "A shelf for want to read, reading and finished, with stars and a yearly goal. Today → Life → Books.", "books"),
            Item("⏱", "Pages and reading timer", "Log your page to see your pace and finish date. Time your reading. Today → Life → Books.", "books"),
            Item("💬", "Quotes", "Save lines you like, see one each day and share it as a picture. Today → Life → Books.", "books"),
            Item("🎯", "Challenges", "7, 14 or 30 days with a path of days and a flag. Up to 3 at once. Today → Life → Challenges.", "challenges"),
            Item("🤝", "Challenge a friend", "Share your progress as a picture. It has no name on it. Today → Life → Challenges.", "challenges"),
        )),
        Note(109, listOf(
            Item("🍽", "Meals", "Plan one dinner a day. Surprise me picks one of your own meals. Today → Life → Meals.", "meals"),
            Item("🛒", "Shopping list", "Tick off items, add this week's ingredients with one tap, and share the list. Today → Life → Meals.", "shopping"),
            Item("⏲", "Cook timers", "Several named timers at once, with a sound when each ends. Today → Life → Meals.", "cooktimers"),
            Item("🧹", "Chores", "See what is due today and watch your house get tidier. Today → Life → Chores.", "chores"),
            Item("🏠", "Ten minute tidy", "Ten minutes, one due chore at a time. Today → Life → Chores.", "tidy"),
        )),
        Note(108, listOf(
            Item("💧", "Water", "Tap to add a glass to your own daily count, and see the last 14 days. Today → Life → Move.", "water"),
            Item("⏱", "Interval timer", "Work and rest rounds with a big ring and beeps. Today → Life → Move.", "interval"),
            Item("☀️", "Outside time", "Start and stop a timer when you are outside, and see your week. Today → Life → Move.", "outside"),
            Item("🚶", "Sitting break", "A notice after a long time on the phone with no break. Off until you turn it on. Today → Life → Move.", "sitting"),
        )),
        Note(107, listOf(
            Item("🌙", "Sleep sounds that fade", "Rain, waves or noise for 15 to 60 minutes, also with the screen off. Today → Life → Wind down.", "sleepsound"),
            Item("📝", "Empty your head", "Write your worries at bedtime. They wait in the parking lot until morning. Today → Life → Wind down.", "head"),
            Item("⭐", "Three good things", "Three short lines each evening, and a calendar to read them again. Today → Life → Wind down.", "good"),
            Item("✅", "Evening routine", "Your own steps with timers, one at a time. Today → Life → Wind down.", "routine"),
        )),
        Note(106, listOf(
            Item("⏳", "Wait to buy", "Put a thing you want on a list. When the time is up, buy it or skip it, and see the money you did not spend. Today → Life.", "waitbuy"),
            Item("👋", "Keep in touch", "Type the people you care about and how often. The app shows who is due. Today → Life.", "touch"),
            Item("🎒", "Tomorrow's bag", "A list for each weekday, so you pack the right things the evening before. Today → Life.", "bag"),
        )),
        Note(105, listOf(
            Item("🔎", "Find anything", "One search box for your cards, mistakes, exams, notes and more. At the top of the Study tab.", "find"),
            Item("🃏", "Make a card", "Select text in any app, open the menu and tap Make a card."),
            Item("📝", "Park a thought", "Write it down from any app: add the Quick Settings tile, or long press the app icon."),
            Item("⏱", "Past paper time", "The saved minutes now count writing time only, not reading time."),
            Item("🌙", "Sleep check", "If you use only the sleep check, you no longer get the Grow check-in question."),
            Item("🃏", "Card duels", "If you stop a duel and play the same cards again, the clock goes on.", "duels"),
        )),
        Note(104, listOf(
            Item("📞", "Phone and Emergency", "They now stay on the study lock screen while you park a thought or stretch."),
            Item("🃏", "Card duels", "A duel notice is no longer lost when the news arrives at night.", "duels"),
            Item("🖼", "Label the picture", "Your round stays when you turn the phone.", "pictures"),
            Item("📝", "Ask the teacher", "A second tap on Make a card no longer makes the same card again.", "ask"),
        )),
        Note(103, listOf(
            Item("🖼", "Countdown wallpaper", "Put the days to your next exam on your home or lock screen. Pick 1 of 3 looks. Study → Countdown wallpaper.", "wallpaper"),
            Item("📱", "Face down", "Lay your phone on its screen and study. It counts the time until you pick it up. Study → Face down.", "facedown"),
            Item("✅", "Start ritual", "A short list to tick before you study, for example water on the desk. Off until you turn it on. Study → Start ritual.", "ritual"),
        )),
        Note(102, listOf(
            Item("🏆", "Reward jar", "Write your own reward and pick a jar size. Study time fills the jar with marbles. Study → Set the timer → Reward jar.", "jar"),
            Item("🚶", "Instead of that", "List small things to do in place of scrolling. A blocked app shows one. Settings → Instead of that.", "settings"),
            Item("🧘", "Break moves", "A stick figure shows stretches and a 20-second eye rest. Study → Break moves, or tap it during a break.", "moves"),
        )),
        Note(101, listOf(
            Item("🃏", "Match", "Pair 6 questions with 6 answers against the clock. A wrong pair adds 3 seconds. Study → Match.", "match"),
            Item("🏛", "Memory palace", "Put a list on a walk through a house, one item at each place. Then walk it from memory. Study → Memory palace.", "palaces"),
            Item("💡", "Mnemonic maker", "Type a list and get a silly sentence for its first letters, or write your own. Study → Mnemonic maker.", "mnemonic"),
        )),
        Note(100, listOf(
            Item("🟢", "Traffic lights", "Mark each chapter red, amber or green. The app picks what to study next. On an exam page, tap Traffic lights."),
            Item("💬", "Ask the teacher", "Save questions for your next class, write the answers and share the list. On an exam page, or Study → Ask the teacher.", "ask"),
            Item("🔁", "Redo days", "A mistake comes back after 3 days and again after 7. Today tells you. Redo it in the Mistake notebook."),
        )),
        Note(99, listOf(
            Item("🃏", "Card duel", "Play 10 of your cards, then a friend plays the same ones. The higher score wins, then the faster time. Friends tab → Duels.", "duels"),
        )),
        Note(98, listOf(
            Item("🖼", "Label the picture", "Take a photo of a diagram, or choose a picture. Draw boxes over the labels, then name each one. A missed box comes back. Study → Label the picture.", "pictures"),
            Item("🚶", "Walk and recall", "Read aloud can now ask you to mark each answer: Got it or Missed. Missed cards come again on the same walk. Study → Read aloud → Walk and recall.", "listen"),
        )),
        Note(97, listOf(
            Item("⏱", "Exam hall", "Do a paper under real conditions. The phone locks and stays quiet, with a big wall clock and short announcements. On an exam page or the study screen, tap Exam hall."),
            Item("🎯", "Guess and result", "Guess your score before a practice test or a past paper. A chart shows if you guess too high or too low. On an exam page, tap Guess and result."),
            Item("🌙", "Sleep check", "See your last 14 nights as moons and get a bedtime for tonight. Today warns you when an exam is near and your sleep is poor. On an exam page, tap Sleep check."),
        )),
        Note(96, listOf(
            Item("📝", "Parking lot", "A thought that will not go away? On the study screen, tap Park a thought, write it and go back to your timer. After the session you see your list. Find open thoughts on Study → Set the timer."),
            Item("❤️", "Letter to yourself", "Write why you want this. The app shows your note when you try to open a blocked app. You → Letter to yourself."),
            Item("⚡", "Sprint", "60 seconds of your own cards. Get as many as you can and beat your best. It does not change your review plan. Study → Sprint."),
        )),
        Note(95, listOf(
            Item("🌱", "Focus garden", "Each study session grows one plant. A longer session grows a bigger plant. See your week as a garden and share it. Study → Focus garden."),
        )),
        Note(94, listOf(
            Item("📝", "Mistake notebook", "On an exam page, tap Mistake notebook. Log each question you got wrong and why: careless, a gap, misread, too slow or wrong method. A chart shows your most common reason and gives one tip. Tap Make a card to turn a mistake into a flashcard. After a past paper, tap Log mistakes."),
        )),
        Note(93, listOf(
            Item("🕒", "When urges hit", "The weekly report now draws a 24-hour clock showing when you open the mindful gate most often, with a practical tip for your peak hour."),
        )),
        Note(92, listOf(
            Item("📌", "Cheat sheet", "On an exam page, tap Cheat sheet. Pin formulas, key facts, dates and reminders, filter by type, and export a 2-column A4 PDF to glance at before the exam."),
        )),
        Note(91, listOf(
            Item("✅", "Exam readiness", "Each exam page now starts with Exam readiness: one 0–100 score built from chapters, re-reads, card memory, recall checks and exam-day prep, with one tap to fix the weakest part."),
        )),
        Note(90, listOf(
            Item("🎯", "Grade goal", "On an exam page, tap Grade goal. Enter your coursework marks and weights, pick your target grade, and see the exact mark you need on the final. Includes a live what-if slider."),
            Item("🛠️", "Small fixes", "Fixed the year picture scaling with 10 active days, stopped common words like \"into\" from counting as keywords in Explain it back, and made clock formatting wrap negative times."),
        )),
        Note(89, listOf(
            Item("💡", "Teach it back", "Study → Teach it back, or on an exam page. Explain any topic as if to a 12-year-old. The app checks for hard words, long sentences, examples and missed cards, asks 3 beginner questions, then scores your simpler second draft."),
        )),
        Note(88, listOf(
            Item("📤", "Share your study timeline", "In Study → Exam season → Share, or Week plan, make a picture of your exams and your next 7 days to send to a friend. Choose which exams and whether to show your progress, or copy it as text."),
        )),
        Note(87, listOf(
            Item("🔁", "Re-read plan", "On an exam page, tap Re-read plan. Finished chapters come back after 1, 3, 7, 14 and 30 days, or the day before the exam. Today tells you when chapters are due."),
        )),
        Note(86, listOf(
            Item("🌅", "Exam morning", "On an exam page, tap Exam morning. Say when the exam starts and how long the trip takes. The app works back and tells you when to wake up, eat, review and leave. Tap Set alarm to put the wake-up time in your clock app. The day before an exam, Today asks you to plan it."),
        )),
        Note(85, listOf(
            Item("🧘", "Calm", "Study → Calm, or You → Calm. Pick a breathing pattern and a length, and follow the circle. Each day, tell the app how you feel about your exams. The answer stays on your phone. A graph shows the last 14 days."),
        )),
        Note(84, listOf(
            Item("⏱", "Exam hall", "A paper with the phone locked and quiet, a wall clock and announcements. No pause and no breaks. Find it on an exam page or the study screen."),
            Item("🎯", "Guess and result", "Guess your score, then see the real one. Find it on an exam page."),
            Item("🌙", "Sleep check", "Your last 14 nights from your check-ins, and a bedtime for tonight. Find it on an exam page or on the Grow page."),
            Item("⏱️", "Past paper", "On an exam page, tap Past paper. Set the time and the marks, and write a real paper on paper. The phone shows the time left and the mark that you should be at. When you finish, type your score to see how you do over time."),
        )),
        Note(83, listOf(
            Item("🗓️", "Week plan", "Study → Coming up → Week. You see your next 7 days: classes and study blocks for each exam. Tap Add to your calendar to send the blocks to your calendar app."),
        )),
        Note(82, listOf(
            Item("🎒", "Exam-day kit", "An exam page has Exam-day kit. Tick what you pack: pens, calculator, ID. Add your own items. Today reminds you the day before."),
        )),
        Note(81, listOf(
            Item("✏️", "Blurt", "An exam page has Blurt. Write all you know in 5 minutes, without notes. The app shows which cards your text holds, and you review the rest."),
        )),
        Note(80, listOf(
            Item("⚡", "Cram the night before", "The day before an exam, Today offers Cram. You go through up to 40 cards of the exam, the weakest first. A missed card comes back until you know it."),
            Item("🎓", "Exam countdown on the widget", "The sky widget shows your next exam when it is 2 weeks away or less."),
        )),
        Note(79, listOf(
            Item("📅", "Exam season", "With 2 or more exams, Study shows them on one time line. You see which exams are close together."),
            Item("🗓️", "Add to your calendar", "An exam page puts the exam day in your calendar app."),
        )),
        Note(78, listOf(
            Item("🌙", "Cards before sleep", "In the first hour of the night lock, the lock screen offers 5 cards. Sleep helps you keep what you learned last."),
        )),
        Note(77, listOf(
            Item("📈", "Exam results", "Add your mark after an exam. You → Exam results shows your marks next to your hours of study, and if more study gave better marks."),
        )),
        Note(76, listOf(
            Item("🎧", "Say the answer", "With Type the answer on, tap the microphone and say it. Good for words in another language."),
            Item("🤝", "Share your cards", "Send cards to a friend as a list. They paste it into Write a new card → A list. All cards → Share, or Share on a set of cards."),
        )),
        Note(75, listOf(
            Item("📝", "Paste a list", "Write a new card → A list. Paste one card on each line, like \"der Hund - the dog\". All become cards at once."),
            Item("🔁", "Ask both ways", "For words in another language: a second card asks from the answer to the question."),
            Item("📅", "Your study days", "An exam page shows a square for each day to the exam. Green squares are days that you studied for it."),
        )),
        Note(74, listOf(
            Item("🃏", "All cards", "See every card in one list, with how sure you are to know it now. Search, change, pause or delete. Study → All cards."),
            Item("✏️", "Write your own cards", "Write a question and an answer. Or paste a sentence and tap the words to hide: each word makes a gap card."),
        )),
        Note(73, listOf(
            Item("✏️", "Type the answer", "Type the answer of a flashcard, then check it. Small typing errors are fine. Settings → Review → Type the answer."),
            Item("🃏", "Pocket cards", "One card in a notification every few hours. Show the answer and rate it there. Settings → Reminders → Pocket cards."),
            Item("📄", "Revision sheet", "An exam page makes a PDF of all its cards. Print it, fold it on the line and test yourself on paper."),
        )),
        Note(72, listOf(
            Item("🎓", "After an exam", "Today asks how it went. Write one thing to do differently. You see it when you add your next exam."),
            Item("🗓️", "The road to your exam", "An exam page shows the way from today to the exam day: chapters done, chapters left and the days for review."),
            Item("📊", "New report", "The weekly report shows a sun for each day. Long rays mean much learning."),
            Item("🎨", "New pages", "Practice test, Read aloud and Learn by heart have new pictures that show how they work."),
        )),
        Note(71, listOf(
            Item("🎓", "Exam warm-up", "On the day of an exam, Today asks you to warm up. You see up to 10 cards of the exam, the hardest first. Then put the phone away."),
        )),
        Note(70, listOf(
            Item("🌅", "Sky widget", "Your home screen shows the sky of this hour. Your classes and study blocks are on the sun's way. Settings → Appearance → Add sky widget."),
            Item("🧠", "Hard cards", "If you forget a card 3 times, more reviews do not help much. Change it, split it or add a memory hook. Study → Hard cards."),
            Item("📊", "Coming back", "Bars show how many cards come back on each of the next 14 days. Study → Memory."),
        )),
        Note(69, listOf(
            Item("🌅", "A new look", "The whole app has a new design. Today starts with the sky of this hour. The sun goes over your day, and your classes and study blocks are on its way."),
            Item("🎓", "A Study tab", "Cards, the timer, exams, homework, the timetable and all ways to learn are now in one place."),
            Item("📝", "Homework", "Type what it is, when it is due and how long it takes. The app divides the work over the days before. Study → Coming up → Add."),
            Item("⏰", "Best hours", "See at which hours you remember most. The plan puts exams and homework there. Study → Best hours."),
            Item("🗣️", "Explain it back", "Explain a topic in your own words, with no notes. You see the points that you left out. Study → Explain it back."),
            Item("🔎", "Find a setting", "Settings has a search field. Type a word, for example alarm."),
        ), tour = true),
        Note(68, listOf(
            Item("🎧", "Read aloud", "Your phone reads your cards to you: the question, time to think, then the answer. It works with the screen off and with the buttons on your headphones. Study → Read aloud."),
            Item("🗓️", "Timetable", "Type your classes. Each day, the app plans your study around them, from your exams, your goals and the classes of the day. Study → Timetable."),
            Item("🔕", "Focus in class", "If you want it, distracting apps stay closed during your classes. You find the switch on the Timetable page."),
            Item("☀️", "Your year in a picture", "Each day is a ray of light, and busy days are long. Choose a style and share it. You → Your year in one picture."),
        )),
        Note(67, listOf(
            Item("📝", "Practice test", "Take a test from your own cards, with a time limit and a score. You see your weak chapters, and your mistakes go to Review. Study → Practice test, or an exam."),
            Item("🧠", "Learn by heart", "A verse, a poem or a definition. Words go away step by step, until you say it all. The app checks your words. Study → Learn by heart."),
            Item("☕", "Study breaks", "Choose 15 + 3, 25 + 5 or 50 + 10. The timer stops for your break and starts again by itself. Study → Set the timer → Breaks."),
            Item("🌧️", "Study sounds", "Rain, waves or noise while the timer runs. They work with no internet. In silent study, use headphones."),
            Item("🎯", "Goals for each subject", "Set minutes a week for a subject. You see how much a day is left. Study → Set the timer → This week by subject."),
        )),
        Note(66, listOf(
            Item("⚡", "Instant invites", "When a friend asks you to study, the notice comes at once, also when your screen is off. The same is true for group rooms and answers."),
            Item("👏", "Faster cheers and challenges", "Cheers, partner alerts and morning challenges arrive in seconds, not once an hour."),
            Item("🌙", "Quiet at night", "From 22:00 to 07:00, a phone that is not in use stays quiet. You see the news later."),
            Item("🔐", "Privacy", "The notices go through Google with one word and no names. This is on only with Friends. Settings → Privacy has the details."),
        )),
        Note(65, listOf(
            Item("👥", "Study with a group", "Start a room for your study group. Up to 8 people study at the same time, and you see everyone's timer. Study → Set the timer → With others."),
            Item("📅", "Study with a friend each week", "Choose the days and the time. Both phones ask you to study, and you build a streak together."),
            Item("🔥", "A shared streak", "A planned day counts when both of you studied. It does not have to be at the same time. Other days do not break the streak."),
        )),
        Note(64, listOf(
            Item("🎓", "Exam countdown", "Type the day of your exam and the chapters. The app tells you what to study each day. If you miss a day, it divides the rest again. Study → Coming up → Add."),
            Item("🧠", "Fresh on exam day", "The cards of your exam come back once more in the last days, so nothing waits until it is too late."),
            Item("📷", "Cards from a book page", "Photograph a page of your textbook. Your phone reads the text, and you get flashcards. Learn → Make cards from a book page."),
            Item("📱", "Study widget", "See today's minutes on your home screen. Tap Start, and the next session begins. Hold the home screen → Widgets → Locked In."),
        )),
        Note(63, listOf(
            Item("👥", "Study with a friend", "Choose a friend and how long. When they say yes, both timers start, and you see each other's timer. Study → Set the timer → Study with a friend."),
            Item("👀", "You see when they stop", "If your friend leaves early, you get a notice. If you leave early, they get one."),
            Item("🔔", "Invites", "An invite comes as a notice when your friend uses their phone. It ends after 15 minutes. Settings → Study turns this off."),
        )),
        Note(60, listOf(
            Item("🃏", "What did you learn?", "After study, write 1 to 3 things that you remember. They become flashcards, and they come back in Review. You can also do it later: Study → Set the timer → Last sessions."),
            Item("📖", "Bible reading plans", "Choose John, Proverbs, the whole Bible or any other book. Each study session shows the next chapters. Study → Reading plans."),
            Item("📘", "Plans for any book", "Type the name and the pages of your textbook. Choose how many pages you read each time."),
            Item("🕊️", "No lost days", "If you miss a day, the plan waits for you. After a session, you can correct how far you read."),
        )),
        Note(59, listOf(
            Item("📖", "Study mode", "Put your phone away and study the Bible, a textbook or anything else. The phone is locked until your time is done. Study → Set the timer."),
            Item("🤫", "Silent study", "The timer runs only while the room is quiet. When people talk it stops, and it runs again after 5 seconds of quiet."),
            Item("⏱️", "Plain timer", "Do you read out loud, or is your place loud? Use the timer that you pause yourself."),
            Item("📅", "Study every day", "Choose the minutes, the time and the days. At that time, the phone asks you to study. Settings → Study."),
            Item("🔐", "Nothing is recorded", "Silent study needs the microphone. Your phone checks the sound itself. It does not save it, send it or understand words."),
        )),
        Note(57, listOf(
            Item("☀️", "Morning lock", "Lock the whole phone for the first 20 minutes of your day. Calls, alarms and emergency numbers still work. It waits for your last alarm. Settings → Morning lock."),
            Item("🌙", "Night lock", "The phone locks at bedtime and opens when your last alarm rings. Calls, alarms and emergency numbers still work. Settings → Night lock."),
            Item("🚶", "Prove you are up", "End the morning lock early: walk 30 steps, or scan a barcode in your bathroom. Settings → Morning lock."),
            Item("🌅", "Morning routine", "Tick your habits on the morning lock. When all are done, the phone opens 5 minutes early."),
            Item("🤝", "Morning challenge", "You and a friend do the morning lock for 7 days, and see each other's days. Friends → tap a friend."),
            Item("📄", "Lessons from your notes", "Text, a web page or a PDF becomes a quiz and flashcards. Learn → Notes, or share it to Locked In."),
            Item("🔐", "Privacy", "Read the privacy policy and delete your server data in Settings → Privacy. If the app crashes, it asks before it sends a report."),
            Item("🌱", "Grow", "A new place to improve your days. Today → Grow. All of it is free. Only the coach chat needs an AI key or Pro."),
            Item("🎯", "One goal, one small step a day", "Type a goal. You get a step for each day. If a step is too hard, it gets smaller. Each week the plan changes to fit what worked."),
            Item("✅", "Habits", "Add small habits and tick them off on Today. Link each one to something you already do."),
            Item("🧪", "7-day experiments", "Try one change for a week, for example no phone in bed. The app compares your real numbers before and after."),
            Item("🌙", "Daily check-in", "Rate your mood, energy and sleep in 10 seconds. After 8 days, the app can show what goes with your better days."),
            Item("💬", "Coach", "Ask anything about your habits and goals. It knows your numbers. Type or talk."),
            Item("🌬️", "Breathe", "3 guided breathing patterns for stress, focus and sleep."),
            Item("💡", "Use it today", "Each day, one idea from your lessons to use in real life."),
        )),
        Note(56, listOf(
            Item("💳", "Buy Pro in the app", "Settings → Locked In Pro. Pick monthly, yearly or lifetime and pay on a secure Stripe page. Pro turns on by itself."),
            Item("🔑", "Your key by email", "After you pay, we email your key. One key works on up to 3 phones."),
            Item("📧", "Lost your key?", "On the Pro screen, tap \"Lost your key? Email it to me\"."),
            Item("🛡️", "Safer licence", "Pro now uses a signed licence. It works offline for up to 3 weeks."),
        )),
        Note(55, listOf(
            Item("⭐", "Locked In Pro", "Try it free for 7 days. Settings → Locked In Pro."),
            Item("🤖", "AI with no key", "With Pro, lessons, quizzes and paths work without your own AI key."),
            Item("☁️", "Cloud backup", "An encrypted backup every day. Restore it on a new phone with your key."),
            Item("🤝", "Accountability partner", "Tap a friend → Make accountability partner. They hear about it when you give up early."),
            Item("👥", "Study groups", "Friends → Groups. Join with a code. Pro makes new groups."),
            Item("📈", "Insights", "The You tab shows 6 months of trends with Pro."),
            Item("🗺️", "Saved paths", "With Pro, every path you start is kept, with your place in it."),
            Item("🎨", "Colours and widget", "4 new colours and a see-through widget with Pro."),
        )),
        Note(54, listOf(
            Item("📖", "Full guide in the app", "All features now has the whole guide: setup, the lesson, every focus tool, reminders and backup. Settings → Backup & about → All features."),
        )),
        Note(53, listOf(
            Item("🎉", "What's new", "After each update, this screen shows what changed. To see it again, open Settings → Backup & about."),
            Item("🧭", "Feature tour", "To see every feature, tap All features in Settings → Backup & about."),
        )),
        Note(51, listOf(
            Item("🟢", "Week dots on the widget", "The large widget shows the last 7 days. A sun is a good day."),
            Item("🌙", "One notice on Sunday", "On Sunday the weekly report comes, and the daily recap does not."),
        )),
        Note(50, listOf(
            Item("↩️", "Undo in Review", "Tapped the wrong rating? Tap Undo."),
            Item("🟢", "Week dots", "Today shows the last 7 days. A lesson or 10 reviews makes a good day."),
            Item("⏭️", "Skipped today", "If you leave the lesson without a pass, Today says so. Tap Do it now."),
        )),
        Note(49, listOf(
            Item("🔕", "Silence during focus", "Turn on Do Not Disturb during focus. Settings → Reminders."),
            Item("⏰", "Schedule heads-up", "A notice comes 15 minutes before a schedule starts."),
            Item("⏱️", "Gate minutes", "The gate shows your time in that app today."),
            Item("📤", "Share your week", "Send your weekly report as a short text."),
            Item("⚙️", "Fewer settings", "14 tiles instead of 18. Quiet hours are in Schedules. AI keys are in Daily lesson."),
        )),
    )

    val TOUR = listOf(
        Section("Start here", listOf(
            Item("🛡️", "Accessibility service", "Settings → Accessibility → Locked In → On. The lesson, the gate and focus do not work without it. It only checks which app is open. It never reads your messages."),
            Item("🔔", "Notifications", "Allow them for reminders and timers."),
            Item("🔋", "Run in the background", "Allow it, so that Android does not stop the app to save battery. Check all three in Settings → Permissions."),
            Item("🧭", "The tabs", "Today: the next thing to do, and your whole day. Study: cards, the timer, exams, homework and the timetable. Learn: videos and paths. Friends: friends and leagues. You: your level and your numbers. The gear on Today opens Settings."),
            Item("✏️", "Quick add", "Today → Quick add. Type things as you think them, one on each line. Exams, homework, dates, money, shopping, habits and thoughts go to the right page.", "add"),
            Item("🗣", "Human voice", "Settings → Voice. Get a voice that sounds like a person, and tap one of the 10 people to hear it. It is on your phone and needs no internet. Turn it off there to hear the voice of Android again.", "settings/VOICE"),
            Item("📺", "Mini videos", "Settings → Backup & about → Mini videos. Each feature has its own video of a few seconds. Many pages have a play button at the top.", "videos"),
            Item("👆", "Show me on this page", "Tap the play button at the top of a page, then Show me on this page. A hand points at the buttons on your own page. Nothing happens that you do not tap yourself.", "water"),
            Item("📺", "Video of the day", "Today → Video of the day. One mini video that you have not seen yet."),
        )),
        Section("The daily lesson", listOf(
            Item("🔒", "Morning lesson", "In the morning, your phone locks to a short video and a quiz. Watch to the end. Get 70% right to unlock the phone."),
            Item("📡", "A lesson with no internet", "If there is no internet, tap Watch short lessons with no internet on the lock screen. The app draws the lessons itself. They count as your lesson, with a quiz at the end."),
            Item("🔁", "If you fail", "The app shows what you missed. Then try again."),
            Item("✍️", "No quiz?", "If the app cannot write a quiz, write a summary of 40 words or more instead."),
            Item("☕", "Lesson breaks", "You get 15 minutes of breaks per lesson. The lesson comes back when the timer ends."),
            Item("🆘", "Emergency exit", "Hold the exit button for 2 seconds. Calls and alarms always work. After a safety time limit, the phone unlocks by itself."),
            Item("⏭️", "Skipped today", "If you leave without a pass, Today says so. Tap Do it now. It still counts."),
            Item("🔎", "Pick your video", "In Learn, search a topic or paste a YouTube link. You can also share a video from the YouTube app to Locked In. Queued videos come first."),
            Item("🗺️", "Paths", "In Learn, type any topic, for example chess. With an AI key, you get a course. Each day's lesson is the next unit."),
            Item("🤖", "AI on this phone", "Settings → Daily lesson → AI on this phone. New Galaxy, Pixel and other phones have a small AI inside. It writes notes, quizzes and cards with no key and no internet. The first time, the phone downloads it.", "settings/DAILY"),
            Item("🤖", "AI keys (optional)", "Settings → Daily lesson. A free Gemini key lets the app write notes, quizzes and flashcards, even for videos with no captions. If you have a key, the app uses it before the AI on the phone.", "settings/DAILY"),
            Item("📄", "From your notes", "Learn → Queue or Notes → Make a lesson from your notes. Paste text or a link, or pick a PDF. You can also share a page or a PDF from another app. You get key points, a quiz and flashcards. With no AI key, the quiz is simple."),
            Item("🎚️", "Lesson settings", "Settings → Daily lesson: video length, videos per lesson, quiz size, pass mark and your topics.", "settings"),
        )),
        Section("Remember it", listOf(
            Item("🎬", "Explainer videos", "Study → Explainer videos. 34 short lessons with moving drawings: biology, chemistry, physics, geography, maths and space. After each one you get a quiz, and its cards go to Review.", "explainers"),
            Item("🎧", "Study podcast", "Study → Study podcast. Choose cards, a lesson or your own text, tap a name to change the person, then tap Make the podcast. In the player, tap a line to go there. Save to Music puts it in the Music folder of your phone.", "podcast"),
            Item("🔬", "Science lab", "Study → Science lab. Move a slider and see what changes. Each of the 8 experiments has 3 tasks, and tells you the rule behind it.", "lab"),
            Item("🌍", "Map practice", "Study → Map practice. Choose a part of the world and a way: find it, name it, by its capital, by its shape. A round starts with the countries that you do not know.", "atlas"),
            Item("👂", "Dictation", "Study → Dictation. Tap the speaker to hear it again, or Slowly. Paste your own list for a spelling test. A wrong word stays in Your mistakes until you write it right.", "dictation"),
            Item("✍️", "Learn an alphabet", "Study → Learn an alphabet. Learn five letters at a time: trace, read, find, write. Tap one letter to trace only that one.", "abc"),
            Item("🎹", "Read music", "Study → Read music. Nine kinds of round: treble clef, bass clef, up or down, the size of a jump, major or minor.", "readmusic"),
            Item("💻", "Code puzzles", "Study → Code puzzles. Ten topics, from names to famous programs. Watch it run shows each line and the value of each name. Write and run code gives you an empty page.", "code"),
            Item("🧪", "Chemistry", "Study → Chemistry. Tap an atom, then a place. Tap a bond to make it double. In an equation, change the big numbers until each count is the same.", "chem"),
            Item("🔎", "Find anything", "One search box for your cards, mistakes, exams, notes and more. At the top of the Study tab.", "find"),
            Item("🃏", "Make a card", "Select text in any app, open the menu and tap Make a card."),
            Item("🧠", "Review", "Each lesson makes flashcards. A card comes back just before you would forget it (FSRS-6). Rate each card."),
            Item("🎧", "Read aloud", "Study → Read aloud. Choose the cards, the time to think and the speed. You can rate a card with I knew it or Forgot. Cards without a rating stay in Review.", "listen"),
            Item("🚶", "Walk and recall", "Study → Read aloud → Walk and recall. After each answer, tap Got it or Missed, or use Next and Back on your headphones. Your review plan does not change.", "listen"),
            Item("🖼", "Label the picture", "Study → Label the picture, or on an exam page. Draw boxes over the labels of a diagram. Then name them one by one.", "pictures"),
            Item("📝", "Practice test", "Study → Practice test, or the same button on an exam. You need 4 cards or more. The score comes at the end, and the cards that you missed are due in Review.", "test"),
            Item("🗣️", "Explain it back", "Study → Explain it back. Choose a topic and explain it in your own words, with no notes. You see which points you left out, and their cards are due in Review. With an AI key or Pro, the AI compares the meaning. Without one, the app compares the words.", "explain"),
            Item("💡", "Teach it back", "Study → Teach it back. Explain any topic simply, see hard words and missing examples, answer 3 student questions, then refine your draft to lift your clarity score.", "teach"),
            Item("✏", "Maths practice", "Study → Maths practice. Pick your topics and type the answer. Tap Show a step when you are stuck. Three right answers in a row make a topic harder.", "maths"),
            Item("📝", "Essay planner", "Study → Essay planner. Type the question and your answer in one sentence. Add quotes, then fill each paragraph: point, quote, explain, link. Tap Write to start the clock.", "essays"),
            Item("🗣", "Speaking practice", "Study → Speaking practice. Choose the language, tap the speaker to hear the sentence, then tap the microphone and say it. Green words were clear. The speech app of your phone does the listening.", "speak"),
            Item("🗣", "Say it like them", "Study → Say it like them. Tap Hear it, then the microphone. The gold line is their voice, the blue one is yours. Hear yourself plays what you said. Nothing is saved.", "melody"),
            Item("💯", "Numbers by ear", "Study → Numbers by ear. Choose a language and a kind of number. Tap Slowly if it was too fast. The words come after your answer.", "numbers"),
            Item("💬", "Talk coach", "Study → Talk coach. An empty line in your text starts a new card. Tap Start, speak, tap Next card. The red line in the result is the time that you wanted.", "talk"),
            Item("📐", "Mark my work", "Study → Mark my work. Type or photograph the question and your steps. Correct what the photo got wrong, then tap Check my steps. A red ring shows the first mistake, and you get a new question of the same kind. With no AI it checks equations with one letter, and sums.", "markwork"),
            Item("🧠", "Anki decks", "Study → Anki decks. Tap Open a deck file and pick an .apkg file. Choose the decks and the exam that they are for. Only words come over: no pictures and no sounds.", "anki"),
            Item("🟦", "Crossword", "Study → Crossword. It needs 5 cards with short answers, or tap Try an example. Tap a square twice to change the direction. Check marks wrong letters.", "crossword"),
            Item("🧠", "Mind maps", "Study → Mind maps. Tap a branch, then Add branch, Edit, Colour or Delete. Drag it to move it. Pinch to zoom. Make cards turns each branch into a card.", "mindmaps"),
            Item("⚡", "Fast reader", "Study → Fast reader. Tap the word to start and stop. Set 100 to 700 words a minute. When it stops, you see the whole sentence.", "fastread"),
            Item("🎧", "Class recorder", "Study → Class recorder. A mark goes 5 seconds back. Later, tap a flag to hear it, write a question and make cards. The sound stays on your phone. Ask people before you record them.", "recorder"),
            Item("📈", "Graph calculator", "Study → Graph calculator. Type sin(x) or x^2 − 2. Drag to move, pinch to zoom, tap a line to read a point.", "graph"),
            Item("🧠", "Learn by heart", "Study → Learn by heart. Add your own text, or pick a Bible verse. At the end, say it or type it. At 90% it becomes a card in Review.", "texts"),
            Item("⚡", "Sprint", "Study → Sprint. 60 seconds of your own cards. Tap to see the answer, then Got it or Missed. It keeps your best score and does not change when cards come back. You need 5 cards.", "sprint"),
            Item("🃏", "Match", "Study → Match. Tap a question and its answer. It needs 6 cards with short text. It keeps your best time and does not change when cards come back.", "match"),
            Item("🏛", "Memory palace", "Study → Memory palace. Put up to 12 items at places in a house and picture something silly at each one. Walk it forwards or backwards.", "palaces"),
            Item("💡", "Mnemonic maker", "Study → Mnemonic maker. Type a list, one item on each line. Get a sentence for the first letters, save it or make a card. It works offline.", "mnemonic"),
            Item("📊", "Put in order", "Study → Put in order. Make a list of steps, then tap them in the right order. It keeps your best time.", "order"),
            Item("👀", "Compare two things", "Study → Compare two things. Two circles for what is different and what is the same. It can make cards.", "compare"),
            Item("🟦", "Fill the table", "Study → Fill the table. Empty cells that you fill from memory: easy, medium or hard.", "filltable"),
            Item("✏️", "Draw it", "Study → Draw it. Draw a diagram from memory, then tick the parts that you remembered.", "drawit"),
            Item("🗣️", "Verb drills", "Study → Verb drills. 12 common verbs in four languages. Verbs that you miss come back more often.", "verbs"),
            Item("🎯", "Study bingo", "Study → Study bingo. Nine small tasks each day. You can swap one.", "studybingo"),
            Item("⏱️", "Guess the time", "Study → Guess the time. Compare your guess with the real time of a task.", "guesstime"),
            Item("↩️", "Undo", "Tapped the wrong rating? Tap Undo."),
            Item("🔥", "Streak", "Do a lesson or 10 reviews each day. Each 7 days in a row earns a freeze. A freeze saves your streak on a missed day."),
            Item("☀️", "The week", "The last 7 days, on Today and on the widget. A sun is a good day."),
            Item("⚡", "XP and quests", "Get XP for lessons, reviews, focus and back-outs. Do 3 small quests each day. Set your daily XP goal in Settings → Review."),
        )),
        Section("Life", listOf(
            Item("🌅", "Morning briefing", "Today → Life → Morning briefing. Tap Say my day. Turn on Say it in the morning, then the app does it one time each morning. It is quiet if your phone is on silent.", "brief"),
            Item("🛠", "Toolbox", "Today → Life → Show all → Toolbox. Small tools for each day. Tap a star to keep a tool at the top. Find anything finds them by name.", "toolbox"),
            Item("🔎", "Remember it tools", "Toolbox → Remember it. Note where things are, what you lent, your car's row and clothing sizes.", "toolbox"),
            Item("📝", "Lists and one line a day", "Toolbox → Remember it. Watch list, places, recipes, wishes, bucket list and a short line for each day with a mood dot.", "toolbox"),
            Item("⭐", "Good things each day", "Toolbox → A better day. Log small wins, draw a kindness card, answer a question, learn a word and try a riddle.", "toolbox"),
            Item("👀", "Breaks and less stuff", "Toolbox → A better day. The boredom button, eye rest, no-spend days, the declutter counter and talk starters.", "toolbox"),
            Item("🧠", "Brain games", "Toolbox → Brain games. 12 short games and tests with your best score saved: memory, puzzles, sums, words and speed.", "toolbox"),
            Item("🧭", "Gadgets", "Toolbox → Gadgets. Metronome, spirit level, compass, night lamp and hourglass timer.", "toolbox"),
            Item("⏱", "Clocks and scores", "Toolbox → Gadgets. Scoreboard, game clock for two, world clock, date calculator and Morse flasher.", "toolbox"),
            Item("🎚", "Make it yours", "The last row of Today, Study and Life. Turn parts off, open a part to turn off single rows, and drag the dots to change the order. Hidden pages stay in Find anything.", "yours/today"),
            Item("📵", "Where my day went", "Today → Life → Where my day went. Allow usage access one time. Tap an hour of the strip to see its apps, and tap an app to give it a daily limit.", "dayuse"),
            Item("👆", "Tap to start", "Today → Life → Tap to start. Buy empty NFC stickers (NTAG213 or NTAG215). Choose what a sticker does, tap Next and hold the phone on it. After that, touch it with the phone unlocked.", "tags"),
            Item("🗺", "Places", "Today → Life → Places. Add the place where you are, or find an address. Choose if focus starts by itself or if the app asks you. Android needs the location permission Allow all the time.", "places"),
            Item("😴", "Sleep and steps", "Today → Life → Sleep and steps. Allow Health Connect to give your sleep and steps to the app. For a Galaxy Watch, turn on the sync to Health Connect in Samsung Health.", "health"),
            Item("🖥", "Type cards on the PC", "Today → Life → LockedIn on the PC. Open LockedIn in the start menu of the PC. Type a question and press Enter, then the answer and Enter. Or paste a list with \"word - meaning\" on each line. You can also tick your day there and start the timer.", "pc"),
            Item("🏠", "Shared home", "Today → Life → Shared home. Tap Make our home, then send the code to the others. They need the app and tap I have a code. Add milk or a chore, and everyone sees it. A tick with no internet waits on your phone and goes out later.", "household"),
            Item("🌅", "Calm home screen", "Today → Life → Calm home screen. Choose up to six apps, then tap Use it as my home screen. Android asks you one time. To go back, open the same page. It has no widgets.", "calmhome"),
            Item("🔌", "Block the PC too", "Today → Life → LockedIn on the PC. Run one line on your Linux PC, then type the code that it shows. When you study, the PC gives a warning of 5 seconds, then it puts the site away. lockedin-pc off opens the PC again.", "pc"),
            Item("🟦", "All of Life", "Today → Life → Show all. One page of tiles for home, health, calm, money, plans, and fun and people.", "life"),
            Item("💰", "Spending and budgets", "Today → Life → Spending. Add an amount, a category and a note. Tap an envelope to set its monthly budget. There is no bank connection.", "money"),
            Item("🏦", "Savings jars", "Today → Life → Savings. Name a goal and an amount, then add money as you save it.", "savings"),
            Item("💳", "Bills", "Today → Life → Bills. Type the due day of each bill or subscription. An optional notice comes the day before, never during a lock.", "bills"),
            Item("🌱", "Pets and plants", "Today → Life → Pets and plants. Name them, tick each task, and add your own tasks. A daily notice is optional.", "care"),
            Item("⏱", "Hobbies", "Today → Life → Hobbies. Start the practice timer, set weekly minutes and keep a streak. Up to 2 rest days in a row are fine.", "hobbies"),
            Item("🎒", "Trips", "Today → Life → Trips. Pick the type and the nights to get a packing list. Change it as you like. Use a past trip again. A notice the day before is optional.", "trips"),
            Item("📅", "Dates to remember", "Today → Life → Dates to remember. Add birthdays, anniversaries or expiry dates. Tap Renewed to move a date on. Notices are optional.", "dates"),
            Item("🛠", "Car and home", "Today → Life → Car and home. Add a ready job or your own. Tap Done today. A notice when it is due is optional.", "upkeep"),
            Item("⏳", "Wait to buy", "Today → Life → Wait to buy. Add a thing, a price if you want, and a wait of 24 hours to 30 days. Then tap Buy it or Skip it.", "waitbuy"),
            Item("⏳", "Time capsule", "Today → Life → Time capsule. A message to yourself that opens on a day that you choose. A notice is optional.", "capsule"),
            Item("👋", "Keep in touch", "Today → Life → Keep in touch. Type a name and how often. Tap Done after you were in touch. Message opens the share sheet and never sends by itself. The app does not read your contacts.", "touch"),
            Item("🎒", "Tomorrow's bag", "Today → Life → Tomorrow's bag. Make a list for each weekday and tick it off. An evening notice is optional.", "bag"),
            Item("🍽", "Meals", "Today → Life → Meals. Tap a day, type a dinner or pick a saved meal. Save meals with their ingredients in My meals.", "meals"),
            Item("🛒", "Shopping list", "Today → Life → Meals → Shopping list. Add this week's ingredients adds what goes in the dinners of the next 7 days.", "shopping"),
            Item("⏲", "Cook timers", "Today → Life → Meals → Cook timers. Up to 8 at once. They go on when the app is closed. Your alarms are not changed.", "cooktimers"),
            Item("🧹", "Chores", "Today → Life → Chores. Set how often, then tap Done. A daily notice is optional and never comes during a lock.", "chores"),
            Item("🏠", "Ten minute tidy", "Today → Life → Chores → Ten minute tidy. The screen stays on while the 10 minutes run.", "tidy"),
            Item("📚", "Books", "Today → Life → Books. Add a title, author and pages. Tap a book to log your page or use the reading timer. Rate finished books and set a yearly goal.", "books"),
            Item("💬", "Quotes", "Today → Life → Books, then tap a book. Save a line you like. Quote of the day shows one, and you can share it as a picture.", "books"),
            Item("🎯", "Challenges", "Today → Life → Challenges. Pick an idea or type your own. Tick each day. You can also tick yesterday.", "challenges"),
            Item("🤝", "Challenge a friend", "Today → Life → Challenges → Challenge a friend. Sends a picture of your days and the challenge text. It has no name.", "challenges"),
            Item("💧", "Water", "Today → Life → Move → Water. Tap to add a glass and set your own number. Optional notices, at most 3 a day.", "water"),
            Item("⏱", "Interval timer", "Today → Life → Move → Interval timer. Pick work, rest and rounds. The screen stays on while it runs.", "interval"),
            Item("☀️", "Outside time", "Today → Life → Move → Outside time. Tap I'm outside, then Stop. It does not use your location.", "outside"),
            Item("🚶", "Sitting break", "Today → Life → Move → Sitting break. Pick the minutes. It needs the accessibility service.", "sitting"),
        )),
        Section("Grow: improve your days", listOf(
            Item("🎯", "Goal", "Today → Grow → Goal. Type what you want and why. Do one small step a day, then tap Done, Too hard or Not today. After a week, tap Plan next week. With an AI key or Pro, the AI writes the steps and can ask you questions first.", "grow"),
            Item("✅", "Habits", "Tick them off on Today. Pick the days. Add a cue: \"After I make coffee\". Tap a habit in Grow to change or remove it."),
            Item("🌙", "Check-in", "Mood, energy, sleep and one good thing. If you use Grow, the 9 pm recap reminds you. Your notes stay on your phone and in your backups. They are never sent to an AI."),
            Item("🧪", "Experiments", "Pick one change for 7 days. At the end you see before and after. Keep it as a habit with one tap."),
            Item("🔍", "What helps you", "After 8 check-ins: what goes with a better mood. It is a hint, not proof."),
            Item("💬", "Coach", "Shows tips from your numbers. With an AI key or Pro, you can also chat. Your app numbers, habits and goal go to that AI. Chats are not saved.", "coach"),
            Item("🌬️", "Breathe", "Box, 4-7-8 or slow breathing for 2 minutes."),
            Item("💡", "Use it today", "One takeaway from your last lessons. Use it in real life for 10 XP."),
        )),
        Section("Less scrolling", listOf(
            Item("☀️", "Morning lock", "Settings → Morning lock. The whole phone is locked for the first 5–60 minutes after you get up. Calls, alarms and emergency numbers work. If another alarm is due within 2 hours, the lock waits for it. If you go back to sleep and a new alarm rings, it starts again. You can allow extra apps, for example a health app.", "settings"),
            Item("🚶", "Prove you are up", "Settings → Morning lock. Walk 30 steps or scan a barcode that you saved, and the morning lock ends early. It still counts as done.", "settings"),
            Item("🌅", "Morning routine", "Your habits show on the morning lock. Tick them all, and the phone opens 5 minutes early. Choose which ones in Settings → Morning lock.", "settings"),
            Item("🌙", "Night lock", "Settings → Night lock. The whole phone is locked from bedtime until your last alarm rings, or until the \"Opens by\" time. A change during the night starts the next night.", "settings"),
            Item("🧠", "Cards before sleep", "In the first hour of the night lock, tap 5 cards before sleep. Sleep helps you keep what you learned last."),
            Item("📖", "Study mode", "Study → Set the timer. Choose what, how long and how, then put your phone away. The phone is locked until the time is done. Settings → Study has the daily plan and allowed apps."),
            Item("🌱", "Focus garden", "Study → Focus garden. Each study session of 1 minute or more grows a plant. Each subject has its kind of plant. Nothing wilts.", "garden"),
            Item("🏆", "Reward jar", "Write your own reward and pick a jar size. Study time fills the jar with marbles. Study → Set the timer → Reward jar.", "jar"),
            Item("✅", "Start ritual", "Study → Start ritual. Write up to 6 steps and turn it on. The list shows when you start a session on the study timer page. You can always skip it.", "ritual"),
            Item("📱", "Face down", "Study → Face down. Tap Start and lay the phone on its screen. It buzzes, counts, and shows your run and your best when you pick it up.", "facedown"),
            Item("🖼", "Countdown wallpaper", "Study → Countdown wallpaper. The days to your next exam as your wallpaper. It can update every day.", "wallpaper"),
            Item("📝", "Parking lot", "During study, tap Park a thought and write it down. The timer keeps running. Later, tick it off, delete it or make it homework on Study → Set the timer → Parking lot."),
            Item("❤️", "Letter to yourself", "You → Letter to yourself. Write why you want this. It shows as a note when you try to open a blocked app.", "letter"),
            Item("👥", "Study with a friend", "Study → Set the timer → Study with a friend now, or tap a friend in Friends. Both of you study at the same time. You see their timer on your lock screen, and when they stop early."),
            Item("👥", "Study rooms", "Study → Set the timer → Study with a group now. Your timer starts, and the others in the group can join for as long as somebody studies. 8 people at most."),
            Item("📅", "Fixed times", "Study → Set the timer → Study with a friend each week. When your friend says yes, both phones ask you at that time. Tap it to change or stop it."),
            Item("🗓️", "Reading plans", "Study → Reading plans. Pick a part of the Bible, or type a book and its pages. Tap a plan to change your place or the amount."),
            Item("🎓", "Exams", "Study → Coming up → Add. Type the day and the chapters, and tick each chapter when it is done. You get a notice 7, 3 and 1 days before. The cards that you make for an exam come back once more just before it."),
            Item("📷", "Cards from a book page", "Learn or Study → Make cards from a book page. Photograph one page or more, correct the text, then check the cards. The picture stays on your phone.", "photo"),
            Item("📱", "Study widget", "Hold your home screen → Widgets → Locked In. It shows today's minutes and the next subject. Start begins a session at once."),
            Item("🌅", "Sky widget", "Settings → Appearance → Add sky widget. It shows the sky of this hour, with the sun at the time now and your classes and study blocks on its way.", "settings"),
            Item("🧠", "Hard cards", "Study → Hard cards. It shows the cards that you forgot 3 times or more. Change a card, pause it, or with an AI key split it into small cards or add a memory hook. A changed card starts again as new.", "hard"),
            Item("📊", "Coming back", "Study → Memory. A bar for each of the next 14 days shows how many cards come back. Late cards count for today."),
            Item("📥", "Quiet inbox", "Today → Life → Quiet inbox. Turn it on and allow notification access. During study, messages wait. In your break you see who wrote. Add the names of people who always come through.", "inbox"),
            Item("⏱", "Live timer", "Study → Live timer. The timer counts on the lock screen and in the notifications, with buttons. On Android 16 or newer it is also a small chip in the status bar.", "livetimer"),
            Item("🎥", "Study film", "Study → Study film. Tap Point the camera, then Film my next session. Put the phone on a stand and start the timer. The study screen must stay open. At the end you get a film of about 20 seconds to share or save.", "studyfilm"),
            Item("📷", "Photo to timetable", "Study → Timetable → Read a photo of my timetable. Check the classes, set times if the photo has none, and save.", "timetablephoto"),
            Item("📅", "Plan until the exam", "Study → Plan until the exam. Allow the calendar, then choose which calendars count and how long you study each day. Tap one button to put the blocks in your calendar.", "calendarplan"),
            Item("🏆", "Exam boss", "Each exam is a boss. One minute of study takes 1 from its life, a right card 2, a chapter 40. A practice test takes half of your score. After a day with no study it gets 3% back. See them all in Study → Exam boss.", "bosses"),
            Item("📅", "Exam season", "With 2 or more exams, Study → Coming up shows all of them on one time line. Green is the share of chapters done. The line is today."),
            Item("📅", "Your study days", "On an exam page, one square for each day to the exam. Green: you studied for it. Gold: the exam."),
            Item("📄", "Revision sheet", "On an exam page, tap Revision sheet. You get a PDF with all the cards of the exam. Fold it on the line to test yourself."),
            Item("🌅", "Exam morning", "Plan the morning of an exam. The app works back from the start time and sets your wake-up alarm."),
            Item("🔁", "Re-read plan", "Finished chapters come back after 1, 3, 7, 14 and 30 days, so you keep them fresh until the exam."),
            Item("🎯", "Grade goal", "Enter coursework marks and weights to see the exact mark you need on the final exam, with a live what-if slider."),
            Item("✅", "Exam readiness", "See how ready you are for each exam in one score, and jump straight to the weakest part."),
            Item("📌", "Cheat sheet", "Pin formulas, dates and key facts for each exam, and export them as a compact PDF."),
            Item("📤", "Share timeline", "Make a picture or text summary of your exam timeline and next 7 days to send to a friend. Everything stays on your phone until you share it."),
            Item("📝", "Mistake notebook", "Log what went wrong in a past paper. See your most common reason and make cards from your mistakes."),
            Item("🔁", "Redo days", "A mistake comes back after 3 days and again after 7, until you can do it."),
            Item("🟢", "Traffic lights", "Mark each chapter of an exam red, amber or green, and get one Study next pick."),
            Item("💬", "Ask the teacher", "Keep your questions for class in one list. Share it, write the answers and make cards.", "ask"),
            Item("🧘", "Calm", "Breathe with a circle that grows and shrinks, and tell the app how you feel about your exams. It reminds you when an exam is near. The answers stay on your phone.", "calm"),
            Item("⏱️", "Past paper", "On an exam page, tap Past paper. The phone times a real paper and shows the mark that you should be at. Type your score at the end and see it grow."),
            Item("🗓️", "Week plan", "Study → Coming up → Week. It shows the next 7 days with your classes and your study blocks. Tap Add to your calendar to send them to your calendar app.", "week"),
            Item("🎒", "Exam-day kit", "On an exam page, tap Exam-day kit. Tick each thing that you pack. On the day before the exam, Today tells you what is left."),
            Item("✏️", "Blurt", "On an exam page, write all you remember. A ring shows how many of the cards your text holds. Then review the missed ones."),
            Item("⚡", "Cram", "The day before an exam, Today shows Cram. An exam page has it too. Missed cards come back until you know them all."),
            Item("🎓", "Exam countdown", "The sky widget on your home screen shows your next exam in the last 2 weeks."),
            Item("🎓", "Exam warm-up", "On the day of an exam that has cards, Today shows Warm up. You review up to 10 cards of the exam, the hardest first, and then you are ready."),
            Item("📈", "Exam results", "You → Exam results. A dot for each exam: hours of study across, your mark up. The line shows your trend.", "results"),
            Item("💡", "After an exam", "A day after an exam, Today asks how it went: hard, so-so or good. Write one thing to do differently. The New exam page shows it the next time."),
            Item("🤝", "Share your cards", "All cards → Share these cards as a list. A friend pastes the text into Write a new card → A list."),
            Item("📝", "Paste a list", "All cards → Write a new card → A list. One card on each line: question, then a dash, semicolon, equals sign or tab, then the answer."),
            Item("🃏", "All cards", "Study → All cards. The arc shows how sure you are to know a card now. Weak cards come first. A fix to the text keeps what you remember.", "cards"),
            Item("✏️", "Write your own cards", "All cards → Write a new card. A question and an answer, or a sentence with gaps. Pick an exam, and the cards come back before it."),
            Item("✏️", "Type the answer", "Settings → Review. Short answers ask you to type them, or to say them with the microphone. We check the answer and suggest a rating.", "settings"),
            Item("🃏", "Pocket cards", "Settings → Reminders. One due card in a notification every 2 to 6 hours, from 9am to 9pm.", "settings"),
            Item("🃏", "Study flashcards", "After a session, tap Write what you learned. Check the cards and save them. With an AI key or Pro, the AI writes them from your text. Without one, the app makes simple cards."),
            Item("📝", "Homework", "Study → Coming up → Add → Homework. Type what it is, the day and how long it takes. The app divides the work over the days before and puts it in the plan for today. You get a notice the day before.", "homework"),
            Item("🌅", "Best hours", "Study → Best hours. It shows at which hours you remember most and study in quiet. If you want it, exams and homework go to your best hour in the plan.", "hours"),
            Item("🗓️", "Timetable", "Study → Timetable. Add each class with its days and times. The plan for today shows filled classes and outlined study blocks. Tap a block to start. If you start late, the plan moves.", "timetable"),
            Item("☕", "Breaks", "Study → Set the timer → Breaks. After 15, 25 or 50 minutes, you rest. The phone stays locked, and you can skip a break. There are no breaks when you study with others."),
            Item("🧘", "Break moves", "A stick figure shows stretches and a 20-second eye rest. Study → Break moves, or tap it during a break.", "moves"),
            Item("📝", "Park a thought", "Write it down from any app: add the Quick Settings tile, or long press the app icon."),
            Item("🌧️", "Study sounds", "Study → Set the timer → Sound. Rain, waves, deep noise or soft noise. Your phone makes them itself. You can change the sound during study. In silent study they need headphones."),
            Item("🌊", "Focus music", "Study → Focus music. Pick a mood and a time, then tap Play. The dots are the notes that you hear. It plays with the screen off.", "music"),
            Item("⏰", "Desk clock", "Study → Desk clock. Tall digits, a round clock or the time in words. Tap Use as screen saver to see it when the phone charges.", "deskclock"),
            Item("🎯", "Subject goals", "Study → Set the timer → This week by subject. Tap + Goal and choose minutes a week. Tap a subject to see its last 6 weeks."),
            Item("🤫", "Silent study", "The timer stops when people talk, and runs again when the room is quiet. Your phone checks the sound itself and saves none of it. The plain timer does not listen."),
            Item("🌬️", "Mindful gate", "A breathing pause before distracting apps and sites. It grows each time you open the app that day. Pick a reason to go in, or tap Back out for XP."),
            Item("🏦", "Screen-time bank", "You get 20 free minutes a day. A lesson adds 30 minutes. Each right card adds 1 minute. Gated apps use time from the bank."),
            Item("⌛", "Daily limits", "Set a time limit per app or site. At the limit, it locks until midnight."),
            Item("🚶", "Instead of that", "List small things to do in place of scrolling. A blocked app shows one. Settings → Instead of that.", "settings"),
            Item("🚫", "Shorts & Reels", "Block Shorts and Reels, and keep the rest of the app. Experimental."),
            Item("🎯", "Focus", "Start a focus session from Today, the Quick Settings tile or a long press on the app icon. Type your task. Distracting apps and sites are blocked."),
            Item("🔕", "Silence during focus", "Settings → Reminders. Turns on Do Not Disturb during focus, and turns it off after.", "settings"),
            Item("📅", "Schedules", "Repeating focus blocks, for example Study 9–12 on weekdays, or Bedtime. A notice comes 15 minutes before each one."),
            Item("🌙", "Quiet hours", "Settings → Schedules. During work or school: no lesson, no gate, no reminders.", "settings"),
            Item("🛡️", "Strict mode", "Make the exit harder: hold and give a reason, type a phrase, or wait 2–30 minutes."),
            Item("⏸️", "Pause", "Turn off the lesson, the gate and focus blocking for a while, for example on a sick day."),
        )),
        Section("Life tools", listOf(
            Item("🟦", "The Life page", "Today → Life → Show all. One page of picture tiles in groups: Home, Plans, Health, Calm, Money, Fun and people, and Look and listen. The Toolbox is at the top.", "life"),
            Item("🏠", "Home", "Meals, Chores, Tomorrow's bag and Pets and plants. Dinners and shopping, jobs that are due, a list to pack, and care for pets and plants.", "meals"),
            Item("📅", "Plans", "Trips, Dates to remember, and Car and home. Packing lists, birthdays and renewals, and jobs that repeat. Each one can send a notice.", "trips"),
            Item("💰", "Money", "Spending, Savings, Bills and Wait to buy. Log what you spend, fill savings jars, and see your bills and their monthly total. You type it all. There is no bank connection.", "money"),
            Item("💧", "Health", "Move and Water. Interval timer, outside time, a sitting break and a daily glass count.", "move"),
            Item("🌙", "Calm and wind down", "Wind down and Calm. Sleep sounds, a place for worries, three good things, an evening routine, breathing and a check-in.", "winddown"),
            Item("🤝", "Fun and people", "Keep in touch, Hobbies, Books and Challenges. Who to say hello to, practice timers, a book shelf, and goals for 7, 14 or 30 days.", "life"),
            Item("📷", "Photo a day", "Take one photo each day and write one line. Tap a day in the calendar to see it big. Play shows a film. An evening notice is optional.", "photoday"),
            Item("🌙", "Night sky", "Pick your city. Move the slider to see the next 12 hours. Tap a star for its name. Point your phone turns the map with you.", "nightsky"),
            Item("🟦", "QR codes", "Make: text, a link, Wi-Fi, a contact or a deck of cards. Scan: see what a code holds before you open it.", "qr"),
        )),
        Section("Toolbox", listOf(
            Item("🛠", "Everyday tools", "Coin and dice, Spin the wheel, Decision helper, Unit converter, Bill splitter, Best price, Percentages, Team picker, Tally counters, Stopwatch, Loan and savings, Trip cost, Screen ruler, Number systems, Text tools, Password maker and Secret Santa.", "toolbox"),
            Item("🔎", "Remember it", "Where did I put it, Lent and borrowed, Where I parked, Clothing sizes, Watch list, Places to try, Recipe box, Wish list, Bucket list and One line a day.", "toolbox"),
            Item("⭐", "A better day", "Wins log, Kindness cards, Daily question, Conversation starters, Word of the day, Riddle of the day, Boredom button, Eye rest, No-spend days, Declutter counter and Would you rather.", "toolbox"),
            Item("🧠", "Brain games", "Reaction time, Number memory, Pattern repeat, Sliding puzzle, Maths sprint, Word scramble, Noughts and crosses, Hidden mines, Colour trap, Number hunt, Typing speed, Reading speed, Times tables, Capital cities, Memory pairs, Colour echo, Lights out, 2048, Hangman, Quick trivia, Odd one out and Mini sudoku. Your best scores stay.", "toolbox"),
            Item("🧭", "Gadgets", "Metronome, Spirit level, Compass, Night lamp, Hourglass timer, Scoreboard, Game clock for two, World clock, Date calculator and Morse flasher.", "toolbox"),
            Item("🫧", "Calm and body", "The Toolbox has 200 tools. Calm and body has Breathing pacer, 5-4-3-2-1 grounding, Muscle relax guide, Worry time, Mood check, Sleep calculator, Tap tempo, Caffeine cutoff, How much water and Daily affirmation.", "toolbox"),
            Item("🍳", "Kitchen and home", "Recipe scaler, Oven temperatures, Egg timer, Ingredient swaps, What's for dinner, Fridge dates, Coffee ratio, Baking pan sizes, Paint and area and Laundry symbols.", "toolbox"),
            Item("💶", "Money and work", "Pay converter, Overtime pay, Hours worked, Stacked discounts, Currency by hand, Subscriptions, Rent splitter, Net worth, Debt payoff and Savings goal date. They are guides, not financial advice.", "toolbox"),
            Item("🎓", "Study helpers", "Grade calculator, GPA calculator, Quadratic solver, Fraction calculator, Prime factors, Shape formulas, Citation helper, Writing goal, Study word of the day and Periodic table. They are guides: check your teacher's rules.", "toolbox"),
            Item("🏃", "Fitness", "Rep counter, One-rep max, Running pace, Race splits, Heart rate zones, Plank timer, Workout log, Circuit timer, Stretch routine and Steps and distance. They are guides: ask a doctor or coach for advice.", "toolbox"),
            Item("🎨", "Create", "Colour palettes, Colour converter, Story starters, Drawing prompts, Syllable counter, Rhyme finder, Chord finder, Character maker, Name ideas and Invent a word. Your kept story starters and names stay. They are for fun and as a guide.", "toolbox"),
            Item("🎉", "Party and games", "10 tools for friends and family: Truth or dare, Charades and Pictionary, 20 questions helper, Bingo caller, Spin the bottle, Ice breakers, Never have I ever, Team names, Pass the phone and Rank it. Your favourite team names stay on your phone.", "toolbox"),
            Item("👨‍👩‍👧", "Family and kids", "Star chart, Reward jar, Bedtime story maker, Kids reading log, Kids timer, Allowance tracker, I spy, Scavenger hunt, Chore picker and Feelings chart. Your star charts, reward jar, reading log and allowance stay on your phone.", "toolbox"),
            Item("✈️", "Travel", "10 tools: Travel phrases, Time difference, Jet lag helper, Plug types, Luggage weight, Tipping guide, Road trip planner, Travel journal, Days away and Emergency numbers. Your travel journal stays on your phone.", "toolbox"),
            Item("📚", "Know it", "10 tools: Planets, Animal facts, Human body facts, Phonetic alphabet, Braille alphabet, Metric prefixes, Why it works, On this day, Idioms explained and Flag colours. Short facts that do not change. Your favourite idioms stay on your phone.", "toolbox"),
            Item("🗓", "Plan it", "10 tools: Priority matrix, Top three today, 1-3-5 list, Time blocks, Weekly review, Decision journal, Goal ladder, Meeting cost, Countdowns and Brain dump sorter. Your priority lists, goals, decision journal and countdowns stay on your phone.", "toolbox"),
            Item("📱", "Phone tools", "10 tools: Tone generator, Screen test, Touch test, Sketch pad, Angle finder, Graph paper, Week numbers, Year calendar, Random numbers and Keyboard test. Your best tap score and your week start stay on your phone.", "toolbox"),
            Item("🧭", "Mind and habits", "10 tools: Habit tracker, Thought record, Values picker, Strengths spotter, Self-care menu, Cool-down, Two-minute start, Choose well, Journal prompts and Let it go. Self-help tools, not treatment. Your habits, values, strengths, self-care ticks and journal stay on your phone. The Toolbox now has 200 tools.", "toolbox"),
            Item("⭐", "Search and stars", "Type in Search the tools to find a tool by name. Tap the star on a tool, or press and hold it, to keep it at the top under Favourites.", "toolbox"),
            Item("💡", "How to use", "Each tool has a How to use card at the top of its page. Tap it to open the steps. Each step is one short sentence.", "toolbox"),
        )),
        Section("Wind down", listOf(
            Item("😴", "Sleep stories", "Today → Life → Sleep stories. The first time, your phone needs some minutes to read a story. Then it keeps it. Choose who reads, the sound under it and how long that sound goes on.", "stories"),
            Item("🌙", "Sleep sounds", "Today → Life → Wind down → Sleep sounds. The sound fades out and stops. Stop it from the notification. Your alarms are not changed.", "sleepsound"),
            Item("📝", "Empty your head", "Write one thing on each line and close the box. Find them in the parking lot.", "head"),
            Item("⭐", "Three good things", "Write up to three lines. Tap a gold day in the calendar to read it again.", "good"),
            Item("✅", "Evening routine", "Add your steps, then tap Start. A notice each evening is optional. No lock needs it.", "routine"),
        )),
        Section("Progress and friends", listOf(
            Item("📈", "You tab", "Your level is a mountain. The light shows how far you are to the next level. Below it: your numbers, your weeks and your screen time.", "you"),
            Item("📊", "Weekly report", "In You: learning time, distracting time, top apps, your reasons and a 24-hour clock of when urges hit. Tap share to send a short text.", "report"),
            Item("👋", "Friends", "Friends tab → turn on. Share your code or type a friend's code. Tap a friend to cheer them on.", "friends"),
            Item("🃏", "Card duel", "Friends → Duels. Pick a friend and play 10 of your cards. Your friend plays the same cards. You mark yourselves, so be honest.", "duels"),
            Item("🏆", "Leagues", "Each week you join a league of up to 20 people. Finish in the green zone to move up on Monday."),
            Item("☀️", "Morning challenge", "Tap a friend → Start a 7-day morning challenge. It starts the day after your friend accepts. Each of you sees the other's days."),
            Item("☀️", "Your year", "You → Your year in one picture. Your phone makes it. Your name is on it only if you want that.", "year"),
            Item("🔐", "Privacy", "Your name, emoji, XP, streak and level go to the server, your finished mornings if you join a challenge, your timer when you study with a friend, and the cards in a card duel, which that friend gets and the server deletes after 30 days. Notices go through Google with no names in them. The human voice loads one time from Hugging Face and then runs on your phone. Your podcasts, sleep stories, talks and number scores stay on your phone. In Say it like them and Talk coach, your phone checks your voice and saves no sound. Your trips, dates, the explainer videos that you watched, your exam bosses, your practice in the Study games, your dictation list and your program, upkeep jobs and Toolbox lists (options, names, counters, decisions, the Remember it tools and the A better day tools) your gadget settings, scoreboard and world clock cities, your mood log, favourite affirmations, your favourite idioms, saved dinner ideas and fridge foods with their dates, your writing goal and starred study words, your hours worked this week, typed exchange rates, subscriptions and net worth lines, your workout log and best plank time, your favourite story starters and names, your favourite team names, your star charts, reward jar, reading log and allowance, your travel journal, your priority lists, goals, decision journal and countdowns, your habits, values, strengths, self-care ticks and journal, and your brain game, typing and reading scores, your best tap score, your crosswords, mind maps, reader text, sums and graphs, your essays, maths and speaking scores, stickers, places, phone use per day, and sleep and steps stay on your phone and in your backups. The AI on the phone does not send your text. LockedIn on the PC talks only to your own PC. A shared home puts your name, emoji and its two lists on the server, for the people with the code. Quiet inbox and your phone calendar are read on the phone only, and the study film stays there. The photo in Mark my work goes to your AI only if you added a key. Your photos of the day and your class recordings stay on your phone and in a backup file, but not in the online backup. The level, compass and night sky read motion sensors and save no readings. Delete your data in Settings → Privacy."),
        )),
        Section("Reminders", listOf(
            Item("🔥", "Streak at risk", "After 7 pm, if you have not kept your streak yet."),
            Item("🌙", "Daily recap", "At 9 pm: minutes learning, minutes distracting and pickups. Not on Sunday."),
            Item("📊", "Weekly report", "Sunday after 6 pm.", "report"),
            Item("👏", "Cheers and league", "When a friend cheers you on, it arrives at once. You also hear when someone passes you in your league."),
            Item("⚙️", "Turn them off", "Settings → Reminders. Each one has its own switch. No reminders in quiet hours or while paused.", "settings"),
        )),
        Section("Locked In Pro", listOf(
            Item("⭐", "Free trial", "Settings → Locked In Pro → Start the free trial. 7 days, no card.", "pro"),
            Item("💳", "Buy Pro", "Settings → Locked In Pro → pick a plan. You pay on a Stripe page. Pro turns on by itself on that phone.", "pro"),
            Item("🔑", "Your key", "A Pro key looks like LI-XXXX-XXXX-XXXX. We email it to you. Type it on another phone to get Pro there. One key works on up to 3 phones."),
            Item("📧", "Lost key", "Pro screen → \"Lost your key? Email it to me\". Type the email you paid with."),
            Item("🤖", "AI with no key", "Pro uses Locked In AI when you have no Gemini key. Your own key comes first."),
            Item("☁️", "Cloud backup", "Once a day, locked with your key. Restore it from the Pro screen."),
            Item("🤝", "Accountability partner", "Tap a friend → Make accountability partner."),
            Item("👥", "Study groups", "Friends → Groups. Anyone can join with a code. Pro makes groups."),
            Item("📈", "Insights", "6 months of trends in the You tab."),
            Item("📅", "Limits on free", "Free has 2 schedules and Hold to exit. Pro has more."),
        )),
        Section("Home screen and backup", listOf(
            Item("📱", "Widget", "Long-press the home screen → Widgets → Locked In. Drag it to the home screen. The large size shows the most."),
            Item("👆", "Shortcuts", "Long-press the app icon for Lesson, Focus or Review."),
            Item("🟦", "Quick Settings tile", "Add the Focus tile to start a 25-minute focus session."),
            Item("💾", "Backup", "Settings → Backup & about → Save a backup. One file moves everything to a new phone. It has your AI keys, so keep it private.", "settings"),
            Item("🛠️", "Crash reports", "If the app crashes, it shows the error the next time and asks if it may send it. It has no name and no ID."),
            Item("⬇️", "Updates", "Settings → Backup & about → Check for updates.", "settings"),
        )),
    )

    /** Notes newer than [seen], up to [current]. */
    fun since(seen: Int, current: Int) = NOTES.filter { it.build in (seen + 1)..current }

    /** What to show at app start, or null. A user who never saw this popup gets the full tour. */
    fun pending(current: Int): Pair<List<Note>, Boolean>? {
        val seen = App.settings.seenBuild
        if (current <= 0 || seen >= current) return null
        if (seen == 0) return NOTES.filter { it.build <= current }.take(1) to true
        val notes = since(seen, current)
        if (notes.isEmpty()) { App.settings.seenBuild = current; return null }
        return notes to notes.any { it.tour }
    }
}

@Composable
fun WhatsNewDialog(notes: List<WhatsNew.Note>, tour: Boolean, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val scroll = rememberScrollState()
        val go: (String) -> Unit = { r -> MainActivity.openRoute.value = r; onClose() }
        // This popup is a window of its own, so it chooses the colour of the icons in the status bar itself: white on the sky, dark on a light page.
        val view = LocalView.current; val light = MaterialTheme.colorScheme.background.luminance() > 0.5f; val low = scroll.value > 300
        LaunchedEffect(light, low) {
            val w = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(w, view).run { isAppearanceLightStatusBars = light && low; isAppearanceLightNavigationBars = light }
        }
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
          Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                SkyScene(440, emptyList(), Modifier.fillMaxWidth().height(230.dp)) {
                    Column(Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Text(if (notes.isEmpty() && tour) "All features" else "What's new", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                        if (notes.isNotEmpty()) Text(if (notes.size == 1) "Build ${notes[0].build}" else "Builds ${notes.last().build} to ${notes.first().build}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    }
                }
                Column(Modifier.padding(horizontal = 20.dp)) {
                    WatchAll(notes.flatMap { it.items }, go)
                    notes.flatMap { it.items }.forEach { Entry(it, go) }
                    if (tour) {
                        if (notes.isNotEmpty()) SectionTitle("All features", Modifier.padding(top = 14.dp))
                        Group { WhatsNew.TOUR.forEachIndexed { i, sec -> if (i > 0) GroupLine(16.dp); Part(sec, go) } }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            // The clock stays readable when the text goes under it.
            if (scroll.value > 300) Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(MaterialTheme.colorScheme.background))
          }
            BigButton("Got it", Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 20.dp, vertical = 12.dp), onClick = onClose)
        }
    }
}

/** Plays the videos of the new things, one after the other. The list of all features opens the page with all videos. */
@Composable
private fun WatchAll(items: List<WhatsNew.Item>, go: (String) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val all = com.lockedin.morning.ui.video.allVideos()
    if (all.isEmpty()) return
    val ids = androidx.compose.runtime.remember(all, items) { items.mapNotNull { com.lockedin.morning.ui.video.Videos.forItem(all, it.title, it.route)?.id }.distinct() }
    if (ids.size > 1) BigButton("Watch the ${ids.size} new videos", Modifier.padding(top = 14.dp, bottom = 4.dp)) { com.lockedin.morning.ui.video.VideoActivity.open(ctx, ids) }
    else GhostButton("See all ${all.size} mini videos", Modifier.padding(top = 14.dp, bottom = 4.dp)) { go("videos") }
}

/** One part of the list of features. It opens with a tap. */
@Composable
private fun Part(sec: WhatsNew.Section, go: (String) -> Unit) {
    var open by rememberSaveable(sec.title) { mutableStateOf(false) }
    LineRow(null, sec.title, "${sec.items.size} features", onClick = { open = !open }, end = { Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (open) "Close" else "Open", tint = extra.muted) })
    AnimatedVisibility(open) { Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) { sec.items.forEach { Entry(it, go) } } }
}

@Composable
private fun Entry(i: WhatsNew.Item, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
        Pic(i.emoji, 24.dp)
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(i.title, style = MaterialTheme.typography.titleMedium)
            Text(i.text, style = MaterialTheme.typography.bodyMedium, color = extra.muted)
            val all = com.lockedin.morning.ui.video.allVideos()
            val v = androidx.compose.runtime.remember(all, i) { com.lockedin.morning.ui.video.Videos.forItem(all, i.title, i.route) }
            if (v != null || i.route != null) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                v?.let { com.lockedin.morning.ui.video.WatchChip(it) }
                i.route?.let { r -> androidx.compose.material3.TextButton({ go(if (v != null && com.lockedin.morning.learn.Script.canShow(v)) "guide/${v.id}" else r) }) { Text("Try it") } }
            }
        }
    }
}
