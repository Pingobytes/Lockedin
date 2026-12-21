package com.lockedin.morning.learn

import java.time.LocalDate
import java.util.Random

/** The "Mind and habits" tools: pure logic and lists. Not therapy and not medical advice. */
object Mind {
    const val CRISIS = "This is a self-help tool, not treatment. If you are in crisis, call your local emergency number or a crisis line."
}

// ---------- Habit tracker

object Habits {
    const val MAX = 8
    const val DAYS = 120
    const val NAME_MAX = 30

    class Habit(val name: String, val days: Set<LocalDate>)

    /** One habit a line: "name|2026-12-20,2026-12-21". A bad part is skipped. */
    fun parse(text: String): List<Habit> = text.lines().mapNotNull { line ->
        val at = line.indexOf('|')
        if (at < 1) return@mapNotNull null
        val days = line.substring(at + 1).split(",").mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }.toSet()
        Habit(line.substring(0, at), days)
    }.take(MAX)

    fun clean(name: String): String = name.replace("|", " ").replace("\n", " ").trim().take(NAME_MAX)

    /** Only the last [DAYS] days up to [today] are kept. */
    fun format(habits: List<Habit>, today: LocalDate): String {
        val first = today.minusDays(DAYS - 1L)
        return habits.take(MAX).joinToString("\n") { h ->
            h.name + "|" + h.days.filter { !it.isBefore(first) && !it.isAfter(today) }.sorted().joinToString(",")
        }
    }

    fun add(habits: List<Habit>, name: String): List<Habit> {
        val n = clean(name)
        return if (n.isEmpty() || habits.size >= MAX || habits.any { it.name.equals(n, true) }) habits else habits + Habit(n, emptySet())
    }

    fun remove(habits: List<Habit>, at: Int): List<Habit> = habits.filterIndexed { i, _ -> i != at }

    fun toggle(habits: List<Habit>, at: Int, day: LocalDate): List<Habit> = habits.mapIndexed { i, h ->
        if (i != at) h else Habit(h.name, if (day in h.days) h.days - day else h.days + day)
    }

    /**
     * Days in a row that end today. If today is not ticked yet, the run that ends yesterday still counts:
     * the day is not over. If neither today nor yesterday is ticked, it is 0.
     */
    fun current(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    /** The longest run of days in a row. */
    fun best(days: Set<LocalDate>): Int {
        var best = 0
        for (d in days) {
            if (d.minusDays(1) in days) continue
            var n = 0; var x = d
            while (x in days) { n++; x = x.plusDays(1) }
            if (n > best) best = n
        }
        return best
    }

    /** The last [n] days up to [today], oldest first, as true for a ticked day. */
    fun lastDays(days: Set<LocalDate>, today: LocalDate, n: Int = 14): List<Boolean> =
        (n - 1 downTo 0).map { today.minusDays(it.toLong()) in days }
}

// ---------- Thought record

object ThoughtRecord {
    class Step(val title: String, val prompt: String, val rated: Boolean = false)

    val STEPS = listOf(
        Step("Situation", "What happened? Where were you, and who was there? Write only the facts."),
        Step("Feeling", "What did you feel? Name it, then say how strong it was from 0 to 10.", rated = true),
        Step("Thought", "What went through your mind? What did you tell yourself?"),
        Step("Evidence for", "What facts support this thought? Write facts, not guesses."),
        Step("Evidence against", "What facts do not fit this thought? What would a kind friend point out?"),
        Step("A balanced thought", "Write a new thought that takes in both sides. It does not have to be cheerful. It has to be fair."),
        Step("Feeling again", "Look at the feeling now. Name it, and say how strong it is from 0 to 10.", rated = true),
    )

    /** [answers] and [ratings] have one item for each step. A rating of -1 means none. */
    fun summary(answers: List<String>, ratings: List<Int>): String = buildString {
        append("Thought record\n")
        STEPS.forEachIndexed { i, s ->
            append("\n").append(s.title).append(": ").append(answers.getOrNull(i)?.trim().orEmpty().ifEmpty { "(blank)" })
            val r = ratings.getOrNull(i) ?: -1
            if (s.rated && r in 0..10) append(" (").append(r).append("/10)")
        }
        val a = ratings.getOrNull(1) ?: -1; val b = ratings.getOrNull(6) ?: -1
        if (a in 0..10 && b in 0..10) append("\n\nFeeling strength: ").append(a).append(" before, ").append(b).append(" after.")
    }
}

// ---------- Values picker

object Values {
    const val PICK_MAX = 10
    const val TOP = 5

    /** Each value has one short question to think about. */
    val ALL: List<Pair<String, String>> = listOf(
        "Honesty" to "Where could you be a little more honest today?",
        "Family" to "Who in your family could use a call or a hug?",
        "Curiosity" to "What do you want to ask about or look up this week?",
        "Freedom" to "What choice is yours to make, and have you made it?",
        "Kindness" to "Who can you be gentle with today?",
        "Courage" to "What small brave step have you been putting off?",
        "Health" to "What would your body thank you for today?",
        "Creativity" to "What could you make, even badly, this week?",
        "Fairness" to "Where could you give someone an equal chance?",
        "Loyalty" to "Who has stood by you, and how can you stand by them?",
        "Learning" to "What is one new thing you could learn this month?",
        "Adventure" to "What new place or plan makes you a little excited?",
        "Calm" to "What helps you slow down, and when will you do it?",
        "Respect" to "Whose view could you hear out fully today?",
        "Humour" to "What made you laugh lately, and who can you share it with?",
        "Patience" to "Where would waiting a little help you?",
        "Generosity" to "What could you give today with no wish for a return?",
        "Responsibility" to "What is yours to look after, and is it done?",
        "Growth" to "What is one thing you do better now than a year ago?",
        "Friendship" to "Which friend have you not talked to for a while?",
        "Faith" to "What do you trust in when things are hard?",
        "Beauty" to "What beautiful thing can you stop and notice today?",
        "Nature" to "When can you be outside this week?",
        "Hard work" to "What task deserves your full effort today?",
        "Independence" to "What could you do on your own that you usually ask for help with?",
        "Trust" to "Who trusts you, and how do you keep that?",
        "Gratitude" to "What is one thing you are glad of right now?",
        "Balance" to "Which part of your life needs more time this week?",
        "Fun" to "When did you last play, and when is the next time?",
        "Peace" to "What could you let go of to feel more at peace?",
        "Wisdom" to "What have you learned the hard way that you could pass on?",
        "Service" to "How could you help your community in a small way?",
        "Belonging" to "Where do you feel you fit, and how can you show up there?",
        "Tradition" to "Which old habit or custom do you want to keep alive?",
        "Simplicity" to "What could you remove from your day to make it lighter?",
        "Success" to "What does a good result look like to you, in your own words?",
        "Teamwork" to "How can you help your group do well today?",
        "Self-control" to "What is one urge you can pause before you act on it?",
        "Hope" to "What are you looking forward to?",
        "Love" to "Who needs to hear that you care?",
    )
    val NAMES: List<String> get() = ALL.map { it.first }

    fun prompt(name: String): String = ALL.firstOrNull { it.first == name }?.second ?: ""

    fun toggle(picked: List<String>, name: String): List<String> =
        if (name in picked) picked - name else if (picked.size < PICK_MAX && name in NAMES) picked + name else picked

    /** The step "narrow down" needs at least [TOP] values. */
    fun canNarrow(picked: List<String>) = picked.size >= TOP

    fun isFinal(list: List<String>) = list.size in 1..TOP

    /** Saved as "Honesty,Family". Unknown names and repeats are dropped. */
    fun parse(text: String): List<String> = text.split(",").map { it.trim() }.filter { it in NAMES }.distinct().take(TOP)

    fun format(list: List<String>): String = list.take(TOP).joinToString(",")
}

// ---------- Strengths spotter

object Strengths {
    const val MAX = 8

    val ALL: List<Pair<String, String>> = listOf(
        "Curiosity" to "You like to ask why and to explore new things.",
        "Creativity" to "You think of new ways to do or make things.",
        "Open mind" to "You look at all sides before you decide.",
        "Love of learning" to "You enjoy getting better at things and knowing more.",
        "Perspective" to "Others come to you for advice, because you see the big picture.",
        "Bravery" to "You act on what is right, even when you feel afraid.",
        "Perseverance" to "You keep going until the job is done, even when it is hard.",
        "Honesty" to "You say what is true and you act in a real way.",
        "Zest" to "You bring energy and life to what you do.",
        "Love" to "You value close bonds and let people see that you care.",
        "Kindness" to "You do favours and good deeds for others, often with no reason.",
        "Social awareness" to "You notice what others feel and what makes them tick.",
        "Teamwork" to "You do your part well when you work in a group.",
        "Fairness" to "You give each person a fair chance.",
        "Leadership" to "You help a group to work well and to reach its goal.",
        "Forgiveness" to "You let people start again after they get it wrong.",
        "Humility" to "You let your work speak. You do not need the spotlight.",
        "Prudence" to "You think ahead and pick your steps with care.",
        "Self-control" to "You manage your urges and feelings, and keep to your plan.",
        "Love of beauty" to "You notice and enjoy fine things, in nature, art or skill.",
        "Gratitude" to "You see good things and you take time to say thanks.",
        "Hope" to "You expect good things and work to bring them about.",
        "Humour" to "You like to laugh and to make others smile.",
        "Meaning" to "You have a sense of purpose that is bigger than you.",
    )
    val NAMES: List<String> get() = ALL.map { it.first }

    fun toggle(picked: List<String>, name: String): List<String> =
        if (name in picked) picked - name else if (picked.size < MAX && name in NAMES) picked + name else picked

    fun parse(text: String): List<String> = text.split(",").map { it.trim() }.filter { it in NAMES }.distinct().take(MAX)

    fun format(list: List<String>): String = list.take(MAX).joinToString(",")

    fun description(name: String): String = ALL.firstOrNull { it.first == name }?.second ?: ""
}

// ---------- Self-care menu

object SelfCare {
    const val PER = 8

    val GROUPS: List<Pair<String, List<String>>> = listOf(
        "Body" to listOf(
            "Drink a full glass of water", "Stretch for five minutes", "Take a short walk", "Eat something with colour on the plate",
            "Wash your face with warm water", "Stand in the sun for a few minutes", "Do ten slow squats", "Put your feet up for ten minutes",
        ),
        "Mind" to listOf(
            "Write three lines in a notebook", "Read a page of a book", "Do one small task you put off", "Turn off notifications for an hour",
            "Tidy one small spot", "Learn one new word", "Solve a puzzle", "Write tomorrow's top task",
        ),
        "People" to listOf(
            "Send a kind message to a friend", "Call someone you miss", "Say thank you to someone", "Ask a person how they really are",
            "Give a real hug", "Share a meal with someone", "Reply to a message you left", "Compliment someone out loud",
        ),
        "Joy" to listOf(
            "Play a song you love", "Dance in the kitchen", "Draw or doodle", "Watch something that makes you laugh",
            "Look at old happy photos", "Try a new recipe", "Play with a pet", "Make yourself a nice drink",
        ),
        "Rest" to listOf(
            "Close your eyes for five minutes", "Take a warm shower or bath", "Go to bed 30 minutes early", "Sit by a window and do nothing",
            "Breathe slowly ten times", "Put your phone in another room", "Listen to soft music", "Say no to one thing",
        ),
    )

    val COUNT get() = GROUPS.size * PER

    fun id(group: Int, idea: Int) = group * PER + idea

    fun text(id: Int): String = GROUPS.getOrNull(id / PER)?.second?.getOrNull(id % PER) ?: ""

    /** "2026-12-21:3,9". Ticks of another day are not today's: they are dropped. */
    fun parse(text: String, today: LocalDate): Set<Int> {
        val at = text.indexOf(':')
        if (at < 1 || text.substring(0, at) != today.toString()) return emptySet()
        return text.substring(at + 1).split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 0 until COUNT }.toSet()
    }

    fun format(done: Set<Int>, today: LocalDate): String = "$today:" + done.sorted().joinToString(",")

    /** An idea that is not ticked yet. Null if all are ticked. */
    fun pick(done: Set<Int>, rng: Random): Int? = (0 until COUNT).filter { it !in done }.let { if (it.isEmpty()) null else it[rng.nextInt(it.size)] }
}

// ---------- Cool-down

object Cooldown {
    class Step(val title: String, val text: String, val seconds: Int)

    val STEPS = listOf(
        Step("Count to 10, slowly", "Count in your head, one number each second or slower. Feel your feet on the floor.", 15),
        Step("Drink water", "Take a glass of water. Sip it slowly. Feel it go down.", 30),
        Step("Step away", "Leave the room or the screen if you can. Look at something far away.", 30),
        Step("4 slow breaths", "Breathe in through your nose for 4. Breathe out slowly for 6. Do it 4 times.", 40),
        Step("Shake out your hands", "Let your arms hang. Shake your hands, then your arms. Let the tension go.", 15),
        Step("Name the feeling", "Say it in your mind: \"I feel angry\" or \"I feel stressed\". A name makes a feeling smaller.", 20),
    )

    fun clamp(i: Int) = i.coerceIn(0, STEPS.size - 1)
    fun next(i: Int) = clamp(i + 1)
    fun back(i: Int) = clamp(i - 1)
    fun isLast(i: Int) = i >= STEPS.size - 1
    fun label(i: Int) = "Step ${clamp(i) + 1} of ${STEPS.size}"
    fun totalSeconds() = STEPS.sumOf { it.seconds }
}

// ---------- Two-minute start

object TwoMin {
    const val START = 120
    const val KEEP = 600
    const val KIND = "That is fine. You started, and that is the hardest part. Come back when you are ready."
    const val DONE = "Well done. You did it. Take a breath and be pleased with yourself."

    /** Whole seconds left, never below 0. Times are in milliseconds. */
    fun left(endAt: Long, now: Long): Int = (((endAt - now).coerceAtLeast(0L) + 999) / 1000).toInt()

    fun cleanTask(text: String): String = text.replace("\n", " ").trim().take(80)
}

// ---------- Choose well

object Regret {
    /** [goIfYes] is true when a "yes" leans toward going ahead. */
    class Q(val text: String, val goIfYes: Boolean, val yesNote: String, val noNote: String)

    val QUESTIONS = listOf(
        Q("Will it matter in a year?", false, "It may matter for a long time, so it deserves time.", "It is likely a small thing, so you can relax."),
        Q("Would I advise a friend to do it?", true, "You would back a friend in this choice.", "You would not advise a friend to do it."),
        Q("Do I feel calm about it right now?", true, "You feel calm, so your mind is clear.", "Strong feelings can shout. A short wait may help."),
        Q("Can I undo it if it goes wrong?", true, "You can fix it later if you need to.", "It is hard to undo, so take care."),
        Q("Does it fit what I value?", true, "It fits what you value.", "It does not fit what you value."),
        Q("Do I know enough to choose?", true, "You have the facts you need.", "You may need more facts first."),
        Q("Am I doing this to please someone else?", false, "Check whose wish this is.", "The wish is your own."),
        Q("Would I be fine if I chose nothing for a week?", false, "Waiting a week would be fine for you.", "Waiting has a cost for you."),
    )

    class Summary(val toGo: List<String>, val toWait: List<String>, val unanswered: Int)

    /** [answers] has one item for each question: true is yes, false is no, null is not answered. */
    fun summary(answers: List<Boolean?>): Summary {
        val go = ArrayList<String>(); val wait = ArrayList<String>(); var none = 0
        QUESTIONS.forEachIndexed { i, q ->
            val a = answers.getOrNull(i)
            if (a == null) { none++; return@forEachIndexed }
            val note = if (a) q.yesNote else q.noNote
            if (a == q.goIfYes) go += note else wait += note
        }
        return Summary(go, wait, none)
    }
}

// ---------- Journal prompts

object Journal {
    const val MAX = 60
    const val TEXT_MAX = 2000

    val THEMES = listOf("Today", "People", "Dreams", "Challenges", "Gratitude")

    val PROMPTS: List<List<String>> = listOf(
        listOf( // Today
            "What was the best moment of today so far?", "What did you do today that you are proud of?", "What took most of your energy today?",
            "What surprised you today?", "What did you learn today?", "Describe the weather and how it changed your mood.",
            "What is one thing you would do again from today?", "What is one thing you would do differently today?", "What did you eat today that you enjoyed?",
            "Where did you spend most of your time today, and how did it feel?", "What small thing made you smile today?", "What did you put off today, and why?",
            "How did your body feel today?", "What sounds did you notice today?", "What is on your mind right now?",
            "Which part of today felt slow, and which felt fast?", "What did you say yes to today? What did you say no to?", "What do you want to remember about today?",
            "If today were a colour, which colour, and why?", "What will you do in the next hour to look after yourself?",
        ),
        listOf( // People
            "Who made your week better, and how?", "Who would you like to know better?", "Describe a person who taught you something important.",
            "When did someone last listen to you well?", "Who do you miss, and what would you say to them?", "What do you value most in your close friends?",
            "How do you like to be supported when you are down?", "Write about a time you helped someone.", "Who in your life is good at making you laugh?",
            "What did you learn from a person you disagree with?", "Which person's good habit would you like to copy?", "When did you last say sorry? How did it go?",
            "Who do you want to thank, and for what?", "What makes you feel that you belong?", "Describe a meal with people you love.",
            "What do you wish people knew about you?", "Who could use a kind word from you this week?", "What is a good boundary you have set with someone?",
            "Which family story do you like to tell?", "How do you show people that you care?",
        ),
        listOf( // Dreams
            "What would you try if you knew it would work?", "Describe your perfect ordinary day in five years.", "What place would you love to visit, and why?",
            "What did you want to be as a child? What do you want now?", "What skill would you like to learn?", "Write about a dream you had that you still remember.",
            "What does a good life look like for you?", "What would you do with a free month?", "Which small dream could you start on this week?",
            "What do you hope to be doing ten years from now?", "What would your dream home feel like?", "Which book or film changed how you see the world?",
            "What is one thing on your wish list that costs nothing?", "What would you like to be known for?", "If you could master one craft, which would it be?",
            "What would you build or make if you had the tools?", "What does rest look like in your best dream of life?", "What are you curious about that you have not explored?",
            "Which version of you do you want to meet next year?", "What is the first step toward something you want?",
        ),
        listOf( // Challenges
            "What is hard for you right now? Describe it in plain words.", "What is one thing within your control in this problem?", "Write about a hard time you got through. What helped?",
            "What fear would you like to feel smaller?", "What do you keep avoiding, and what is the first tiny step?", "What would you say to a friend with your problem?",
            "What have you learned from a mistake?", "Where do you need to ask for help?", "What drains your energy, and what could you change?",
            "What are you telling yourself that may not be true?", "Which hard thing has made you stronger?", "What is one worry you can let go of today?",
            "What would make this week a little easier?", "What is a bad habit you would like to swap for a better one?", "Describe a time you felt stuck. How did you move?",
            "What do you need more of right now? What do you need less of?", "What is a small win you can plan for tomorrow?", "How do you want to handle your next hard moment?",
            "What is the kindest thing you can do for yourself today?", "What would you tell your younger self about your struggle?",
        ),
        listOf( // Gratitude
            "Name three things you are glad of today.", "Which person are you most thankful for, and why?", "What small comfort do you often forget to enjoy?",
            "What part of your home do you like most?", "What is a thing your body does well?", "What is something you have now that you once wished for?",
            "Describe a kind thing someone did for you.", "What food are you thankful for?", "Which place makes you feel calm and thankful?",
            "What lesson are you thankful that you learned?", "What is good about this season?", "Which ordinary tool or machine makes your life easier?",
            "Who gave you a chance when you needed it?", "What is one good thing that came from a hard time?", "What song or sound are you thankful for?",
            "What do you like about the work or study you do?", "What is a good memory that still makes you smile?", "Which free thing in your life do you love?",
            "What did you take for granted this week?", "Finish this line: Today I am grateful for...",
        ),
    )

    val ALL: List<String> get() = PROMPTS.flatten()

    /** A prompt of [theme] (or of any theme if [theme] is -1). It is not [not] when another one exists. */
    fun pick(theme: Int, not: String, rng: Random): String {
        val pool = if (theme in PROMPTS.indices) PROMPTS[theme] else ALL
        val others = pool.filter { it != not }.ifEmpty { pool }
        return others[rng.nextInt(others.size)]
    }

    class Entry(val day: LocalDate, val prompt: String, val text: String)

    private const val REC = '\u001E'
    private const val FLD = '\u001F'

    /** Newest first. A bad record is skipped. */
    fun parse(text: String): List<Entry> = text.split(REC).mapNotNull { rec ->
        val p = rec.split(FLD)
        val day = p.getOrNull(0)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (p.size == 3 && day != null && p[2].isNotBlank()) Entry(day, p[1], p[2]) else null
    }.take(MAX)

    fun format(entries: List<Entry>): String = entries.take(MAX).joinToString(REC.toString()) { "${it.day}$FLD${clean(it.prompt)}$FLD${clean(it.text)}" }

    private fun clean(s: String) = s.replace(REC, ' ').replace(FLD, ' ').take(TEXT_MAX)

    /** A new entry goes first. The oldest ones go when there are more than [MAX]. Blank text adds nothing. */
    fun add(entries: List<Entry>, day: LocalDate, prompt: String, text: String): List<Entry> {
        val t = clean(text).trim()
        return if (t.isEmpty()) entries else (listOf(Entry(day, clean(prompt), t)) + entries).take(MAX)
    }

    fun remove(entries: List<Entry>, at: Int): List<Entry> = entries.filterIndexed { i, _ -> i != at }
}

// ---------- Let it go

object LetGo {
    val KIND = listOf(
        "It is gone. You do not need to carry it right now.",
        "You let it go. Take a slow breath.",
        "Feelings pass, like clouds. This one is on its way.",
        "That took care. Be kind to yourself today.",
        "You can come back to it later, if you want to. For now, it is free.",
    )

    fun line(rng: Random): String = KIND[rng.nextInt(KIND.size)]
}
