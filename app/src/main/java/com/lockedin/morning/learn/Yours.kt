package com.lockedin.morning.learn

/**
 * Make it yours: which parts Today, Study and Life show, and in which order. No Android here, so that tests can check it.
 * A part has the id "page/part", and a row or tile in it has "page/part/item". Hidden things stay in "Find anything".
 */
object Yours {
    /** A row or a tile. For Study and Life, [key] is the route of its screen. */
    data class Item(val key: String, val name: String)
    data class Part(val page: Page, val key: String, val name: String, val note: String, val items: List<Item> = emptyList()) {
        val id get() = "${page.key}/$key"
        fun id(item: Item) = "$id/${item.key}"
    }

    enum class Page(val key: String, val title: String) {
        Today("today", "Today"), Study("study", "Study"), Life("life", "Life");

        // Opening Today should not build the rows of Study and Life.
        internal val parts by lazy { defaults(this) }
    }

    private fun items(vararg s: String) = s.map { Item(it.substringBefore('='), it.substringAfter('=')) }

    private fun defaults(page: Page): List<Part> = when (page) {
        Page.Today -> listOf(
            Part(page, "add", "Quick add", "Type it, and it goes in the right list"),
            Part(page, "day", "Your day", "The list of today"),
            Part(page, "life", "Life", "What needs you now"),
            Part(page, "score", "Day score", "Points and your level"),
            Part(page, "idea", "Idea of the day", "One small thing to try"),
            Part(page, "focus", "Focus", "Block apps for a while"),
            Part(page, "quests", "Quests", "Three small goals"),
            Part(page, "video", "Video of the day", "A mini video about one feature"),
        )
        Page.Study -> listOf(
            Part(page, "coming", "Coming up", "Exams and homework"),
            Part(page, "plan", "Plan", "Timetable, reading, breaks", items(
                "ask=Ask the teacher", "timetable=Timetable", "calendarplan=Plan until the exam", "hours=Best hours", "plan=Reading plans", "moves=Break moves",
                "guesstime=Guess the time", "facedown=Face down", "livetimer=Live timer", "ritual=Start ritual", "wallpaper=Countdown wallpaper")),
            Part(page, "ways", "Ways to learn", "Games, tests and practice", items(
                "explainers=Explainer videos", "podcast=Study podcast", "bosses=Exam boss", "lab=Science lab", "atlas=Map practice", "dictation=Dictation", "abc=Learn an alphabet", "readmusic=Read music", "chem=Chemistry", "code=Code puzzles", "markwork=Mark my work", "maths=Maths practice", "speak=Speaking practice", "melody=Say it like them", "numbers=Numbers by ear", "sprint=Sprint", "match=Match", "crossword=Crossword", "palaces=Memory palace",
                "mnemonic=Mnemonic maker", "order=Put in order", "compare=Compare two things", "filltable=Fill the table", "drawit=Draw it", "verbs=Verb drills", "pictures=Label the picture", "explain=Explain it back", "teach=Teach it back",
                "test=Practice test", "listen=Read aloud", "texts=Learn by heart", "photo=Cards from a book page", "studybingo=Study bingo")),
            Part(page, "tools", "Study tools", "Essays, maps, recorder", items(
                "anki=Anki decks", "essays=Essay planner", "talk=Talk coach", "mindmaps=Mind maps", "recorder=Class recorder", "fastread=Fast reader", "graph=Graph calculator",
                "music=Focus music", "deskclock=Desk clock", "studyfilm=Study film")),
            Part(page, "memory", "Memory", "What you know, and all cards"),
        )
        Page.Life -> listOf(
            Part(page, "home", "Home", "Meals, chores, bag", items("meals=Meals", "chores=Chores", "bag=Tomorrow's bag", "care=Pets and plants", "household=Shared home")),
            Part(page, "plans", "Plans", "Trips and dates", items("trips=Trips", "dates=Dates to remember", "upkeep=Car and home", "qr=QR codes", "brief=Morning briefing")),
            Part(page, "phone", "Phone and PC", "Your day, stickers, places", items(
                "dayuse=Where my day went", "tags=Tap to start", "places=Places", "inbox=Quiet inbox", "calmhome=Calm home screen", "pc=LockedIn on the PC")),
            Part(page, "health", "Health", "Sleep, steps, water", items("health=Sleep and steps", "move=Move", "water=Water")),
            Part(page, "calm", "Calm", "Sleep and breathing", items("winddown=Wind down", "stories=Sleep stories", "calm=Calm")),
            Part(page, "money", "Money", "Spending and savings", items("money=Spending", "savings=Savings", "bills=Bills", "waitbuy=Wait to buy")),
            Part(page, "people", "Fun and people", "Friends, hobbies, books", items(
                "touch=Keep in touch", "hobbies=Hobbies", "books=Books", "challenges=Challenges")),
            Part(page, "look", "Look and listen", "Photos, sky, music", items("photoday=Photo a day", "capsule=Time capsule", "nightsky=Night sky", "music=Focus music")),
        )
    }

    val PARTS: List<Part> by lazy { Page.entries.flatMap { it.parts } }
    private val IDS by lazy {
        buildSet {
            for (part in PARTS) {
                add(part.id)
                for (item in part.items) add(part.id(item))
            }
        }
    }

    /** The parts of [page] in your order. A part that is new in an update goes after the part that it follows by default. */
    fun order(page: Page, saved: String): List<Part> {
        val all = page.parts
        if (saved.isEmpty()) return all
        val out = saved.split(',').mapNotNull { id -> all.firstOrNull { it.id == id } }.distinct().toMutableList()
        if (out.isEmpty()) return all
        all.forEachIndexed { i, p ->
            if (p !in out) out.add(if (i == 0) 0 else out.indexOf(all[i - 1]) + 1, p)
        }
        return out
    }

    /** The saved text after [parts] is the new order of its page. */
    fun save(parts: List<Part>, saved: String): String = Page.entries.flatMap { page ->
        if (parts.firstOrNull()?.page == page) parts else order(page, saved)
    }.joinToString(",") { it.id }

    /** The parts to show, in order. A part whose items are all hidden is not there. */
    fun shown(page: Page, saved: String, hidden: Set<String>): List<Part> {
        val parts = order(page, saved)
        if (hidden.isEmpty()) return parts
        return parts.filter { p -> p.id !in hidden && (p.items.isEmpty() || p.items.any { p.id(it) !in hidden }) }
    }

    /** Turn a part or an item on or off. When you turn a part on and all its items are off, they come back too. */
    fun set(id: String, on: Boolean, hidden: Set<String>): Set<String> {
        if (!on) return hidden + id
        val p = PARTS.firstOrNull { it.id == id }
        val out = hidden - id
        if (p != null && p.items.isNotEmpty() && p.items.all { p.id(it) in out }) return out - p.items.map { p.id(it) }.toSet()
        // An item in a hidden part: show the part, and leave the other items hidden.
        val part = PARTS.firstOrNull { q -> q.items.any { q.id(it) == id } }
        if (part != null && part.id in out) return out - part.id + part.items.map { part.id(it) }.filter { it != id }
        return out
    }

    /** How many rows, tiles and parts you do not see on [page]. */
    fun count(page: Page, hidden: Set<String>): Int = page.parts.sumOf { p ->
        if (p.id in hidden) p.items.size.coerceAtLeast(1) else p.items.count { p.id(it) in hidden }
    }

    // ------------------------------------------------------------------ ready-made sets

    /** [hide] = ids that are off. [first] = parts that go to the top of their page. */
    data class Preset(val key: String, val name: String, val note: String, val hide: Set<String>, val first: List<String> = emptyList()) {
        fun order(): String = Page.entries.flatMap { page ->
            val all = page.parts
            val top = first.mapNotNull { id -> all.firstOrNull { it.id == id } }
            top + (all - top.toSet())
        }.joinToString(",") { it.id }
    }

    private fun off(vararg id: String) = id.toSet()
    private fun only(part: String, vararg keep: String): Set<String> {
        val p = PARTS.first { it.id == part }
        return p.items.filter { it.key !in keep }.map { p.id(it) }.toSet()
    }

    val PRESETS: List<Preset> by lazy {
        listOf(
            Preset("all", "Everything", "All parts, in the first order", emptySet()),
            Preset("student", "Student", "School first. Less about home and money",
                off("today/idea", "life/money") + only("life/home", "bag", "meals") + only("life/plans", "dates", "qr") + only("life/people", "books", "challenges"),
                listOf("life/phone", "life/health")),
            Preset("scroll", "Less scrolling", "Focus, places, stickers and time away",
                off("today/quests", "study/tools", "life/money", "life/plans") + only("study/plan", "facedown", "moves", "ritual") + only("study/ways", "sprint", "test", "listen") + only("life/home", "meals", "chores"),
                listOf("today/focus", "today/life", "life/phone", "life/calm", "life/people")),
            Preset("life", "Life helper", "Home, money and people. Less school",
                off("today/score", "study/tools") + only("study/plan", "timetable", "plan", "moves") + only("study/ways", "listen", "texts", "speak"),
                listOf("today/life")),
            Preset("simple", "Short and simple", "Only the parts that you need each day",
                off("today/score", "today/idea", "today/quests", "study/tools", "life/plans", "life/money", "life/people", "life/look") +
                    only("study/plan", "timetable") + only("study/ways", "test", "listen") + only("life/phone", "dayuse") + only("life/home", "meals", "chores")),
        )
    }

    /** The set that you use now, or null if you changed something. */
    fun preset(saved: String, hidden: Set<String>): Preset? {
        val mine = hidden intersect IDS
        return PRESETS.firstOrNull { p -> p.hide == mine && Page.entries.all { order(it, p.order()) == order(it, saved) } }
    }
}
