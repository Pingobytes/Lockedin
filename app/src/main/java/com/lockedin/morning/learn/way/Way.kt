package com.lockedin.morning.learn.way

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Find
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.kit.Shelf
import kotlinx.serialization.Serializable

/** Where the learner is in the app, how they came there and how they come back. */
internal object Way {
    /** [why]: what opened the page, for example "Search" or a recommendation. */
    @Serializable data class Step(val route: String, val at: Long, val why: String = "")

    @Serializable data class Layout(val at: Long, val what: String, val pins: Set<String>, val hidden: Set<String>, val mode: String, val labels: Map<String, String> = emptyMap(), val pads: List<String> = emptyList())

    @Serializable
    data class Book(
        val steps: List<Step> = emptyList(),
        val task: String = "",
        /** "a>b" → how often b came directly after a. */
        val next: Map<String, Int> = emptyMap(),
        val layouts: List<Layout> = emptyList(),
        val sets: Map<String, List<String>> = emptyMap(),
        /** The set of pages that is open now. */
        val set: String = "",
        val query: String = "",
        val filter: String = "",
        val scroll: Int = 0,
        /** Areas that the learner never wants to see. */
        val off: Set<String> = emptySet(),
    )

    val shelf = Shelf("way", Book.serializer()) { Book() }
    var now by mutableStateOf(Book())
        private set
    private var ready = false
    fun load() { if (!ready) { ready = true; now = runCatching { shelf.load() }.getOrElse { Book() } } }
    fun put(b: Book) { load(); now = b; shelf.save(b) }

    /** Tells the reason of the next page. */
    @Volatile var because = ""

    private val WORK = setOf("note", "study", "newcard", "essaywrite", "newtext", "text", "mindmap", "homework", "studio", "actions", "drawit", "capsule", "paper", "mistakes", "exam", "book")
    private val DESK = setOf("draft", "projects", "mock", "examlab", "design", "field", "concept", "repair", "questions", "session", "partner", "lab", "language", "term", "coach", "motion", "queue")
    /** A page where the learner makes something. */
    fun isWork(route: String) = route.substringBefore('/').let { it in WORK || it == "desk" && route.substringAfter('/').substringBefore('-') in DESK }
    private val TAB = setOf("today", "learn", "review", "friends", "you")

    fun visit(b: Book, route: String, at: Long, why: String): Book {
        val last = b.steps.lastOrNull()
        if (last?.route == route || route.isBlank()) return b
        // Back to an earlier page of this walk: the way gets shorter, not longer.
        val here = if (last != null && at - last.at > 30 * 60_000L || route in TAB) emptyList() else b.steps
        val i = here.indexOfLast { it.route == route }
        val steps = if (i >= 0) here.take(i + 1) else (here + Step(route, at, why)).takeLast(30)
        val pair = if (last != null && i < 0 && at - last.at < 10 * 60_000L && last.route !in TAB && route !in TAB && route != "find" && last.route != "find") "${last.route}>$route" else null
        val next = if (pair == null) b.next else (b.next + (pair to (b.next[pair] ?: 0) + 1)).let { m -> if (m.size <= 300) m else m.entries.sortedByDescending { it.value }.take(200).associate { it.toPair() } }
        val task = if (isWork(route) && (b.task.isEmpty() || steps.none { it.route == b.task })) route else b.task
        return b.copy(steps = steps, next = next, task = task)
    }

    /** The unfinished task, when the learner is two or more links away from it. */
    fun back(b: Book): Pair<String, Int>? {
        val i = b.steps.indexOfLast { it.route == b.task }
        return if (i < 0 || b.steps.size - 1 - i < 2) null else b.task to b.steps.size - 1 - i
    }

    /** Pages that often come after this one. */
    fun often(b: Book, route: String): List<String> = b.next.filter { it.key.startsWith("$route>") && it.value >= 3 }.entries.sortedByDescending { it.value }.map { it.key.substringAfter('>') }.take(3)

    // Undo for the look of the app

    fun look(what: String) = App.settings.let { s -> Layout(Time.now(), what, s.deskPins, s.hiddenTabs, s.workspace, listOf("today", "review", "learn", "friends", "you").associateWith { Workflows.local.getString("tab.$it", "").orEmpty() }, com.lockedin.morning.learn.ease.Ease.now.pads) }
    fun same(a: Layout, b: Layout) = a.copy(at = 0, what = "") == b.copy(at = 0, what = "")

    /** Call this before a change of the layout. */
    fun remember(what: String) { load(); val l = look(what); if (now.layouts.lastOrNull()?.let { same(it, l) } != true) put(now.copy(layouts = (now.layouts + l).takeLast(20))) }
    fun restore(l: Layout) {
        val s = App.settings
        s.deskPins = l.pins; s.hiddenTabs = l.hidden; s.workspace = l.mode
        Workflows.local.edit().apply { l.labels.forEach { (k, v) -> putString("tab.$k", v) } }.apply()
        com.lockedin.morning.learn.ease.Ease.set(com.lockedin.morning.learn.ease.Ease.now.copy(pads = l.pads))
    }

    // Search by what somebody wants to do

    private data class Wish(val words: String, val route: String, val name: String)
    private val wishes = listOf(
        Wish("bigger larger text letters font small read size", "desk/comfort", "Text size · Comfort and access"),
        Wish("stop vibration vibrate buzz feel", "desk/comfort", "Vibration · Comfort and access"),
        Wish("less movement animation dizzy flashing blink still motion", "desk/comfort", "Movement · Comfort and access"),
        Wish("dark black night colour color theme bright light look", "settings/LOOK", "Colours and theme"),
        Wish("unlock leave exit out emergency stuck locked get out", "desk/access", "Emergency access"),
        Wish("pause stop blocking holiday break off day free vacation sick", "desk/rules", "Restriction check"),
        Wish("shorter longer length minutes lesson time video long", "settings/DAILY", "Lesson length · Daily lesson"),
        Wish("fewer more questions quiz pass easier harder", "settings/DAILY", "Quiz · Daily lesson"),
        Wish("send delete remove data private privacy who sees share", "desk/data", "Data and privacy"),
        Wish("save copy backup new phone move export", "settings/ABOUT", "Backup"),
        Wish("notification notifications reminder remind quiet noise sound", "settings/NOTIFS", "Notifications"),
        Wish("block app apps limit instagram tiktok social scrolling", "settings/GATE", "Blocked apps"),
        Wish("wake wakeup alarm morning start", "settings/MORNING", "Morning lock"),
        Wish("bed bedtime sleep late evening", "settings/NIGHT", "Night lock"),
        Wish("voice robot speak read aloud listen speech", "settings/VOICE", "Voice"),
        Wish("cards forget remember review often again", "settings/REVIEW", "Review"),
        Wish("hide tab button move order arrange home", "desk/layout", "My workspace"),
        Wish("wrong answer dispute mistake quiz error unfair", "desk/appeals", "Question review"),
        Wish("distract distracted phone attention away concentrate", "desk/attention", "Attention log"),
        Wish("exam test prepare revision practice paper", "desk/mock", "Mock paper"),
    )
    private val filler = setOf("i", "want", "to", "the", "a", "an", "my", "how", "do", "can", "make", "it", "is", "in", "of", "this", "me", "on", "so", "that", "app", "please", "where", "change", "with", "for")

    /** Finds a setting by the effect that somebody describes, for example "make the letters bigger". */
    fun wish(query: String): List<Find.Item> {
        val q = Find.words(query).filter { it !in filler }.map { com.lockedin.morning.learn.exam.ExamLab.stem(it) }
        if (q.isEmpty()) return emptyList()
        return wishes.map { w -> val l = w.words.split(' ').map { com.lockedin.morning.learn.exam.ExamLab.stem(it) }; w to q.count { x -> l.any { it == x || x.length > 4 && it.startsWith(x.take(5)) } } }.filter { it.second > 0 && it.second * 2 >= q.size }.sortedByDescending { it.second }.take(4).map { (w, _) -> Find.Item(Find.Kind.Tool, w.name, "Setting", w.route) }
    }

    // History by goal

    private val goals = listOf(
        "Study" to "study focus session timer minutes hall", "Lesson" to "lesson video quiz watched morning passed summary unavailable", "Unlock or leave" to "unlock exit emergency left release pause skip gate open opened",
        "Block distractions" to "block blocked focus gate limit restriction schedule night", "Remember" to "card review recall flashcard repeat", "Plan" to "plan exam homework calendar schedule", "Repair a problem" to "error failed crash restore interrupted problem unavailable",
    )
    val GOALS get() = goals.map { it.first }

    /** Does an event belong to a goal? [query] can be a goal or free words. */
    fun fits(event: String, query: String): Boolean {
        val e = Find.words(event.replace('_', ' ')).map { com.lockedin.morning.learn.exam.ExamLab.stem(it) }.toSet()
        val g = goals.find { it.first.equals(query, true) }?.second ?: return Find.words(query).filter { it !in filler }.map { com.lockedin.morning.learn.exam.ExamLab.stem(it) }.let { w -> w.isEmpty() || w.any { x -> e.any { it.startsWith(x) } || goals.any { (n, l) -> l.split(' ').any { it.startsWith(x) || Find.plain(n).contains(x) } && l.split(' ').any { k -> e.any { it.startsWith(com.lockedin.morning.learn.exam.ExamLab.stem(k)) } } } } }
        return g.split(' ').any { k -> e.any { it.startsWith(com.lockedin.morning.learn.exam.ExamLab.stem(k)) } }
    }

    // Map

    data class Place(val name: String, val area: String, val route: String)
    val MAP: List<Pair<String, List<Place>>> = listOf(
        "Remember" to listOf(Place("Flashcards", "Study", "cards"), Place("Review planner", "Study desk", "desk/reviews"), Place("Concept map", "Study desk", "desk/concept"), Place("Mnemonics", "Study", "mnemonic"), Place("Memory palace", "Study", "palaces"), Place("Picture quiz", "Study", "pictures")),
        "Watch and listen" to listOf(Place("Lessons", "Learn", "learn"), Place("Queue planner", "Study desk", "desk/queue"), Place("Creator feeds", "Study desk", "desk/creators"), Place("Drawn lessons", "Learn", "explainers"), Place("Captions check", "Study desk", "desk/offline"), Place("Read aloud", "Study", "listen")),
        "Exams" to listOf(Place("Exam lab", "Study desk", "desk/examlab"), Place("Mock paper", "Study desk", "desk/mock"), Place("Term plan", "Study desk", "desk/term"), Place("Boss fight", "Study", "bosses"), Place("Results", "You", "results"), Place("Mistake notebook", "Study desk", "desk/repair")),
        "Write and make" to listOf(Place("Assignment", "Study desk", "desk/draft"), Place("Projects", "Study desk", "desk/projects"), Place("Essays", "Study", "essays"), Place("Design bench", "Study desk", "desk/design"), Place("Studio", "Learn", "studio"), Place("Lesson from notes", "Learn", "note")),
        "Numbers and science" to listOf(Place("Graphs", "Study", "graph"), Place("Maths practice", "Study", "maths"), Place("Motion lab", "Study desk", "desk/lab"), Place("Field notebook", "Study desk", "desk/field"), Place("Actions", "Learn", "actions"), Place("Puzzle room", "Study desk", "desk/games")),
        "Languages" to listOf(Place("Language practice", "Study desk", "desk/language"), Place("Speaking", "Study", "speak"), Place("Verbs", "Study", "verbs"), Place("Dictation", "Study", "dictation")),
        "Focus" to listOf(Place("Study timer", "Study", "study"), Place("Attention log", "Study desk", "desk/attention"), Place("App passes", "Study desk", "desk/passes"), Place("Restriction check", "Study desk", "desk/rules"), Place("Emergency access", "Study desk", "desk/access")),
        "Together" to listOf(Place("Friends", "Friends", "friends"), Place("Partner work", "Study desk", "desk/partner"), Place("Wi-Fi room", "Study desk", "desk/room"), Place("Tutoring", "Study desk", "desk/coach"), Place("Sharing", "Study desk", "desk/share"), Place("Group study", "Study desk", "desk/group")),
    )
    fun allowed(route: String, off: Set<String> = now.off) = MAP.none { (n, l) -> n in off && l.any { it.route == route } }
}
