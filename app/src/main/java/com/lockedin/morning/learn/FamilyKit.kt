package com.lockedin.morning.learn

import java.util.Random

/** Small helpers for the Family tools. The saved texts are plain lines: fields split by "|", one record on each line. */
object Fam {
    /** One short line of text: no "|", no new lines, no double spaces. */
    fun clean(s: String, max: Int): String = s.replace('|', ' ').replace(Regex("\\s+"), " ").trim().take(max)

    /** "a owl" is wrong: "an owl". */
    fun a(noun: String): String = (if (noun.firstOrNull()?.lowercaseChar() in setOf('a', 'e', 'i', 'o')) "an " else "a ") + noun

    /** A money text such as "12.50" or "3,5" in cents. Null when it is not a number or is too big. */
    fun cents(text: String): Int? {
        val t = text.trim().replace(',', '.')
        if (t.isEmpty() || t.count { it == '.' } > 1 || !t.all { it.isDigit() || it == '.' }) return null
        val (whole, frac) = if ('.' in t) t.substringBefore('.') to t.substringAfter('.') else t to ""
        if (frac.length > 2 || (whole.isEmpty() && frac.isEmpty())) return null
        val w = whole.ifEmpty { "0" }.toLongOrNull() ?: return null
        val c = w * 100 + frac.padEnd(2, '0').toLong()
        return if (c > 9_999_999L) null else c.toInt()
    }

    fun money(cents: Int): String {
        val v = kotlin.math.abs(cents.toLong())
        return (if (cents < 0) "-" else "") + "${v / 100}.${(v % 100).toString().padStart(2, '0')}"
    }
}

// ---------- Star chart

object Stars {
    const val MAX_GOALS = 6
    const val MAX_DAYS = 60
    const val MAX_TARGET = 100

    /** [target] is the number of stars for the reward. [days] are epoch days with a star. */
    data class Goal(val name: String, val target: Int, val days: Set<Long>)

    fun read(text: String): List<Goal> = text.lines().mapNotNull { line ->
        val p = line.split('|')
        if (p.size < 3) return@mapNotNull null
        val name = Fam.clean(p[0], 24).ifEmpty { return@mapNotNull null }
        Goal(name, (p[1].toIntOrNull() ?: 7).coerceIn(1, MAX_TARGET), p[2].split(',').mapNotNull { it.toLongOrNull() }.sorted().takeLast(MAX_DAYS).toSet())
    }.take(MAX_GOALS)

    fun write(goals: List<Goal>): String = goals.take(MAX_GOALS).joinToString("\n") { g ->
        "${g.name}|${g.target}|${g.days.sorted().takeLast(MAX_DAYS).joinToString(",")}"
    }

    fun add(goals: List<Goal>, name: String, target: Int): List<Goal> {
        val n = Fam.clean(name, 24)
        return if (n.isEmpty() || goals.size >= MAX_GOALS) goals else goals + Goal(n, target.coerceIn(1, MAX_TARGET), emptySet())
    }

    /** Puts a star on a day, or takes it away. Only the newest 60 days stay. */
    fun toggle(g: Goal, day: Long): Goal {
        val d = if (day in g.days) g.days - day else g.days + day
        return g.copy(days = d.sorted().takeLast(MAX_DAYS).toSet())
    }

    /** The 7 days that end on [today], oldest first: true = a star. */
    fun grid(g: Goal, today: Long): List<Boolean> = (today - 6..today).map { it in g.days }

    fun count(g: Goal): Int = g.days.size
    fun toGo(g: Goal): Int = (g.target - count(g)).coerceAtLeast(0)
    fun done(g: Goal): Boolean = count(g) >= g.target
}

// ---------- Reward jar

object PointJar {
    const val MAX_REWARDS = 12
    const val MAX_HISTORY = 20
    const val MAX_POINTS = 99_999

    data class Reward(val name: String, val price: Int)
    data class Change(val delta: Int, val note: String)
    data class State(val points: Int = 0, val rewards: List<Reward> = emptyList(), val history: List<Change> = emptyList())

    fun read(text: String): State {
        var s = State()
        for (line in text.lines()) {
            val p = line.split('|')
            when (p[0]) {
                "P" -> s = s.copy(points = (p.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, MAX_POINTS))
                "R" -> if (p.size >= 3 && s.rewards.size < MAX_REWARDS) {
                    val n = Fam.clean(p[1], 24); val price = p[2].toIntOrNull()
                    if (n.isNotEmpty() && price != null) s = s.copy(rewards = s.rewards + Reward(n, price.coerceIn(1, MAX_POINTS)))
                }
                "H" -> if (p.size >= 3 && s.history.size < MAX_HISTORY) p[1].toIntOrNull()?.let { s = s.copy(history = s.history + Change(it, Fam.clean(p[2], 30))) }
            }
        }
        return s
    }

    fun write(s: State): String = (listOf("P|${s.points}") + s.rewards.take(MAX_REWARDS).map { "R|${it.name}|${it.price}" } +
        s.history.take(MAX_HISTORY).map { "H|${it.delta}|${it.note}" }).joinToString("\n")

    fun addReward(s: State, name: String, price: Int): State {
        val n = Fam.clean(name, 24)
        return if (n.isEmpty() || price < 1 || s.rewards.size >= MAX_REWARDS) s else s.copy(rewards = s.rewards + Reward(n, price.coerceAtMost(MAX_POINTS)))
    }

    fun removeReward(s: State, i: Int): State = s.copy(rewards = s.rewards.filterIndexed { n, _ -> n != i })

    /** Adds (+) or takes away (-) points. The jar never goes below 0, and a spend of more than the jar holds does nothing. The newest change is first. */
    fun change(s: State, delta: Int, note: String): State {
        if (delta == 0) return s
        val now = s.points + delta
        if (now < 0) return s
        return s.copy(points = now.coerceAtMost(MAX_POINTS), history = (listOf(Change(delta, Fam.clean(note, 30))) + s.history).take(MAX_HISTORY))
    }

    fun canBuy(s: State, i: Int): Boolean = s.rewards.getOrNull(i)?.let { s.points >= it.price } ?: false

    fun buy(s: State, i: Int): State {
        val r = s.rewards.getOrNull(i) ?: return s
        return if (canBuy(s, i)) change(s, -r.price, "Got: ${r.name}") else s
    }

    /** How full the jar looks, 0 to 1. The top of the jar is the dearest reward (or 50 points when there is none). */
    fun level(s: State): Float {
        val top = (s.rewards.maxOfOrNull { it.price } ?: 50).coerceAtLeast(1)
        return (s.points.toFloat() / top).coerceIn(0f, 1f)
    }
}

// ---------- Reading log

object ReadLog {
    const val MAX = 100

    data class Entry(val day: Long, val title: String, val minutes: Int)

    fun read(text: String): List<Entry> = text.lines().mapNotNull { line ->
        val p = line.split('|')
        if (p.size < 3) return@mapNotNull null
        val d = p[0].toLongOrNull() ?: return@mapNotNull null
        val m = p[1].toIntOrNull() ?: return@mapNotNull null
        Entry(d, Fam.clean(p[2], 40).ifEmpty { "A book" }, m.coerceIn(1, 600))
    }.take(MAX)

    fun write(list: List<Entry>): String = list.take(MAX).joinToString("\n") { "${it.day}|${it.minutes}|${it.title}" }

    /** The newest entry is first. */
    fun add(list: List<Entry>, day: Long, title: String, minutes: Int): List<Entry> {
        if (minutes < 1) return list
        return (listOf(Entry(day, Fam.clean(title, 40).ifEmpty { "A book" }, minutes.coerceAtMost(600))) + list).take(MAX)
    }

    /** The Monday of the week of [day]. */
    fun weekStart(day: Long): Long = day - Math.floorMod(day + 3, 7L)

    fun weekMinutes(list: List<Entry>, today: Long): Int = list.filter { it.day in weekStart(today)..today }.sumOf { it.minutes }

    /** Days in a row with some reading. A streak is still alive when the last day is yesterday. */
    fun streak(list: List<Entry>, today: Long): Int {
        val days = list.map { it.day }.toSet()
        var d = if (today in days) today else today - 1
        var n = 0
        while (d in days) { n++; d-- }
        return n
    }
}

// ---------- Allowance

object Allowance {
    const val MAX_LINES = 100

    data class Line(val cents: Int, val day: Long, val note: String)
    data class State(val child: String = "", val weekly: Int = 0, val goalName: String = "", val goal: Int = 0, val lines: List<Line> = emptyList())

    fun read(text: String): State {
        var s = State()
        for (row in text.lines()) {
            val p = row.split('|')
            when (p[0]) {
                "A" -> if (p.size >= 5) s = s.copy(child = Fam.clean(p[1], 20), weekly = (p[2].toIntOrNull() ?: 0).coerceIn(0, 9_999_999),
                    goalName = Fam.clean(p[3], 24), goal = (p[4].toIntOrNull() ?: 0).coerceIn(0, 9_999_999))
                "L" -> if (p.size >= 4 && s.lines.size < MAX_LINES) {
                    val c = p[1].toIntOrNull(); val d = p[2].toLongOrNull()
                    if (c != null && d != null) s = s.copy(lines = s.lines + Line(c, d, Fam.clean(p[3], 30)))
                }
            }
        }
        return s
    }

    fun write(s: State): String = (listOf("A|${s.child}|${s.weekly}|${s.goalName}|${s.goal}") +
        s.lines.take(MAX_LINES).map { "L|${it.cents}|${it.day}|${it.note}" }).joinToString("\n")

    fun balance(s: State): Long = s.lines.sumOf { it.cents.toLong() }

    /** Adds a line (newest first). An amount of 0 does nothing. Only the newest 100 lines stay. */
    fun add(s: State, cents: Int, day: Long, note: String): State =
        if (cents == 0) s else s.copy(lines = (listOf(Line(cents, day, Fam.clean(note, 30))) + s.lines).take(MAX_LINES))

    /** How far to the savings goal, 0 to 1. */
    fun progress(s: State): Float = if (s.goal <= 0) 0f else (balance(s).toFloat() / s.goal).coerceIn(0f, 1f)
}

// ---------- Chore picker

object FairChores {
    /**
     * Gives each chore to one person, round robin after a shuffle. The result has one list for each person (same order
     * as [people]). The counts of any two people differ by 1 at most.
     */
    fun assign(people: List<String>, chores: List<String>, rnd: Random): List<List<String>> {
        if (people.isEmpty()) return emptyList()
        val order = people.indices.toMutableList().also { it.shuffle(rnd) }
        val out = List(people.size) { mutableListOf<String>() }
        chores.toMutableList().also { it.shuffle(rnd) }.forEachIndexed { k, c -> out[order[k % people.size]].add(c) }
        return out
    }
}

// ---------- Kids timer

object KidTimer {
    val PRESETS = listOf(5, 10, 15, 30)
    const val MAX_MINUTES = 120

    /** The part of the disc that is left, 0 to 1. */
    fun fraction(leftMs: Long, totalMs: Long): Float = if (totalMs <= 0) 0f else (leftMs.toFloat() / totalMs).coerceIn(0f, 1f)

    /** "12:05" for 725 s left. A part of a second counts as a whole second. */
    fun label(leftMs: Long): String {
        val s = ((leftMs.coerceAtLeast(0) + 999) / 1000).toInt()
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }
}

// ---------- Bedtime story

object Bedtale {
    val HEROES = listOf("small fox", "sleepy bear cub", "brave little mouse", "friendly dragon", "curious rabbit", "tiny hedgehog", "young owl",
        "gentle giant", "little robot", "kind turtle", "star-gazing cat", "patient elephant", "cheerful penguin", "dreamy squirrel")
    val PLACES = listOf("the quiet forest", "the sleepy village by the sea", "the moonlit meadow", "the old stone castle", "the warm little cottage",
        "the tall green hill", "the silver lake", "the cosy treehouse", "the snowy mountain", "the golden beach", "the garden of flowers",
        "the little harbour", "the singing river", "the peaceful island")
    val HELPERS = listOf("kind owl", "gentle whale", "wise old tortoise", "friendly firefly", "soft grey rabbit", "singing bluebird", "calm deer",
        "cheerful hedgehog", "patient bear", "bright little star", "warm sleepy cat", "helpful otter", "smiling moon", "tiny glowing snail")

    /** What the problem is (after "the hero"), and how the helper makes it gentle again (after "the helper"). */
    data class Problem(val label: String, val what: String, val fix: String)
    val PROBLEMS = listOf(
        Problem("Cannot sleep", "could not fall asleep because the night felt too quiet", "hummed a soft song until the quiet felt friendly"),
        Problem("Lost a button", "had lost a tiny silver button", "looked under every leaf and found it shining next to a stone"),
        Problem("Feeling shy", "felt a little shy about a brand new day", "shared a story about being shy too, and the shy feeling grew small"),
        Problem("A long shadow", "was a bit afraid of a long shadow on the wall", "showed that the shadow was only a friendly tree dancing in the moonlight"),
        Problem("Missing a friend", "missed a friend who lived far away", "taught a little song to send a goodnight wish across the hills"),
        Problem("A lost dream", "could not remember a favourite dream", "said that dreams love to come back to those who rest and smile"),
        Problem("Too excited", "felt too excited to sleep", "showed how to breathe slowly, like a wave rolling onto the sand"),
        Problem("Dropped berries", "had dropped a basket of berries", "helped to pick them up, one by one, until the basket was full again"),
        Problem("Lost the way", "lost the way back home in the dusk", "lit a gentle lantern and walked along the path together"),
        Problem("The day is over", "felt sad that the sunny day was over", "pointed to the sky and said that the sun was only going to sleep, like everyone else"),
        Problem("No cosy spot", "could not find a cosy place to rest", "made a soft bed of moss and warm leaves"),
        Problem("A big day soon", "was worried about a big day tomorrow", "said that a good night of sleep gives the best start to a big day"),
        Problem("Cold and lonely", "felt a little cold and lonely", "wrapped a woolly blanket around the shoulders and stayed close"),
        Problem("A wobbly tooth", "had a wobbly tooth and a wobbly feeling", "said that wobbly things are a sign of growing up, and that growing is a good thing"),
    )

    /** A short, calm story of 10 sentences. The same choices and the same [rnd] give the same story. */
    fun story(hero: Int, place: Int, helper: Int, problem: Int, rnd: Random): List<String> {
        val h = HEROES[hero]; val pl = PLACES[place]; val he = HELPERS[helper]; val pr = PROBLEMS[problem]
        fun pick(vararg v: String) = v[rnd.nextInt(v.size)]
        return listOf(
            pick("Once upon a time, ${Fam.a(h)} lived in $pl.", "Long ago, ${Fam.a(h)} made a home in $pl.", "In a land far away, ${Fam.a(h)} lived in $pl."),
            pick("The sun was getting low, and the sky turned soft and golden.", "The day was slowing down, and the sky glowed pink and gold.", "Evening came, and the world grew calm and quiet."),
            pick("One evening, the $h ${pr.what}.", "That night, the $h ${pr.what}.", "Just as the stars came out, the $h ${pr.what}."),
            "The $h sat down and took a slow, deep breath.",
            pick("Just then, ${Fam.a(he)} came along the path.", "Soon, ${Fam.a(he)} came by with a gentle smile.", "Then ${Fam.a(he)} appeared, soft and slow."),
            "The $he smiled and said hello in a soft, friendly voice.",
            "The $he ${pr.fix}.",
            pick("Little by little, the $h felt warm and safe again.", "Soon, the $h felt calm, warm and happy.", "Slowly, everything felt right again for the $h."),
            pick("Together, they watched the first stars appear over $pl.", "Side by side, they listened to the soft sounds of $pl.", "Together, they looked at the moon above $pl."),
            pick("The $h gave a big, sleepy yawn, curled up, and fell fast asleep.", "The $h said goodnight to the $he, closed their eyes, and drifted off to sleep.",
                "With a happy sigh, the $h snuggled down and slept all night long."),
        )
    }
}

// ---------- I spy

object ISpy {
    private val COLOURS = listOf("red", "blue", "green", "yellow", "orange", "purple", "pink", "white", "black", "brown", "grey", "silver", "gold",
        "dark", "bright", "striped")
    private val SHAPES = listOf("round", "square", "long", "flat", "pointy", "curved", "tall", "tiny", "very big", "wavy", "straight", "triangle shaped")
    private val FEELS = listOf("shiny", "soft", "bumpy", "with wheels", "with a door", "with windows", "with letters on it", "with numbers on it",
        "that moves", "that is made of metal", "that is made of wood", "that is very old")
    private val COMBOS = listOf("round and red", "long and green", "tall and grey", "square and white", "small and yellow", "big and blue",
        "round and black", "flat and brown", "tall and brown", "shiny and silver", "round and orange", "bumpy and green", "tiny and pink",
        "long and white", "big and white", "square and blue", "tall and green", "round and yellow", "straight and black", "bright and red")

    /** 60 prompts for colours and shapes. */
    val LOOKS: List<String> = (COLOURS + SHAPES + FEELS + COMBOS).map { "something $it" }

    val LETTER_LIST = "ABCDEFGHJKLMNPRSTWOI".toList()

    /** 20 prompts for letters. */
    val LETTERS: List<String> = LETTER_LIST.map { "something that starts with $it" }
}

// ---------- Scavenger hunt

object Scavenger {
    const val SIZE = 12
    val KINDS = listOf("Indoor", "Garden", "Park", "Car trip")

    val ITEMS: List<List<String>> = listOf(
        listOf("Something soft", "Something round", "Something red", "A spoon", "A book with a blue cover", "A sock", "A key", "A candle or a lamp",
            "Something that smells nice", "A picture on the wall", "Something with a button", "A cushion", "A toy", "A cup", "Something made of wood",
            "Something yellow", "A clock", "Something with a zip", "Something that makes a sound", "A plant", "A towel", "Something that is shiny",
            "A pair of shoes", "Something with stripes"),
        listOf("A green leaf", "A flower", "A stone", "A feather", "A stick", "A snail or a worm", "A butterfly or a bee", "Something yellow",
            "A spider web", "A pine cone or a seed", "A bird", "A puddle or a wet spot", "Something that smells nice", "A tree with rough bark",
            "A tiny leaf", "A big leaf", "Something purple", "A shadow", "A cloud shaped like something", "Something that grows up high",
            "A bug on the move", "A fence or a gate", "A red flower", "Something round"),
        listOf("A duck or a bird", "A dog on a lead", "A bench", "A swing", "A slide", "A tall tree", "A red flower", "A path or a bridge",
            "A pine cone", "A leaf with a pointy edge", "A bicycle", "Someone smiling", "A squirrel or a rabbit", "A rubbish bin", "A pond or a fountain",
            "A cloud", "Something yellow", "A rock", "A sign with words", "Something blue", "A hat", "A bird's nest", "Something with wheels",
            "A shadow of a tree"),
        listOf("A red car", "A bus", "A bridge", "A tunnel", "A tractor", "A truck", "A road sign", "A cow or a sheep", "A white car", "A church or a tall building",
            "A bicycle", "A yellow sign", "A boat", "A plane in the sky", "A house with a red door", "A field", "A dog", "A bird", "A traffic light",
            "A flag", "A big tree", "A blue car", "A tall crane", "A hill"),
    )

    fun pick(kind: Int, rnd: Random): List<String> = ITEMS[kind.coerceIn(0, ITEMS.lastIndex)].toMutableList().also { it.shuffle(rnd) }.take(SIZE)
}

// ---------- Feelings chart

object Feelings {
    data class Feeling(val name: String, val line: String, val tries: List<String>)

    val ALL = listOf(
        Feeling("Happy", "It feels good to be happy. You can enjoy it and share it.", listOf("Tell someone what made you happy.", "Dance or jump for a minute.", "Draw a picture of this moment.")),
        Feeling("Sad", "It is okay to feel sad. Feelings like this come and go.", listOf("Ask for a hug.", "Tell a grown-up how you feel.", "Hold a soft toy and take slow breaths.")),
        Feeling("Angry", "Feeling angry is okay. You can keep yourself and others safe while you feel it.", listOf("Take five slow breaths.", "Squeeze your hands tight, then let go.", "Go to a quiet place and count to ten.")),
        Feeling("Scared", "It is okay to feel scared. You are not alone.", listOf("Tell a grown-up you trust.", "Hold something soft.", "Breathe in slowly and out slowly.")),
        Feeling("Excited", "Your body is full of energy. That is a fun feeling.", listOf("Jump or stretch to use the energy.", "Tell a friend what you are looking forward to.", "Take a slow breath, then smile.")),
        Feeling("Tired", "Your body is telling you that it needs to rest. It is good to notice that.", listOf("Sit or lie down for a little while.", "Drink some water.", "Ask for a quiet time.")),
        Feeling("Worried", "Worries are common. They get smaller when you share them.", listOf("Tell a grown-up what you are worried about.", "Breathe in slowly and out slowly.", "Draw your worry, then fold the paper small.")),
        Feeling("Proud", "You did something that matters to you. Well done!", listOf("Tell someone what you did.", "Give yourself a big smile.", "Draw a star for yourself.")),
        Feeling("Calm", "Calm feels slow and quiet, like a still lake.", listOf("Stay still and enjoy it.", "Take a slow breath and relax your shoulders.", "Look at something nice.")),
        Feeling("Silly", "Silly feelings are fun. It is good to laugh.", listOf("Make a funny face.", "Tell a silly joke.", "Do a silly dance.")),
        Feeling("Lonely", "Feeling lonely is hard. Many people feel it sometimes, and it can pass.", listOf("Ask a friend or a grown-up to play.", "Draw or write to someone you like.", "Ask for a hug.")),
        Feeling("Surprised", "Something new or sudden happened. Your body needs a moment to catch up.", listOf("Take a deep breath.", "Tell someone what surprised you.", "Wait a moment before you decide how you feel.")),
    )
}
