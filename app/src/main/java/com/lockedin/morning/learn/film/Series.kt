package com.lockedin.morning.learn.film

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import com.lockedin.morning.learn.CreatorFeed
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.Workflows.Cue
import com.lockedin.morning.learn.film.Film.Chapter
import com.lockedin.morning.learn.film.Film.Sight
import com.lockedin.morning.learn.kit.Shelf
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** Courses and series of videos: order, sessions, copies, changes, and how two queues become one. */
internal object Series {
    @Serializable data class Rule(val words: String, val channel: String = "", val project: String = "")
    /** Topics and videos that one person of the family suggests. No history. */
    @Serializable data class Picks(val name: String, val topics: List<String>, val videos: List<Item>)
    @Serializable data class Item(val id: String, val title: String, val channel: String = "", val sec: Int = 0, val must: Boolean = false)
    @Serializable data class Sheet(val video: String, val name: String, val uri: String)

    @Serializable
    data class State(
        /** Course → the last video that you want to see. */
        val stop: Map<String, String> = emptyMap(),
        /** Video → chapters that you finished. */
        val done: Map<String, Set<Int>> = emptyMap(),
        /** Video → minutes for one viewing session. */
        val session: Map<String, Int> = emptyMap(),
        val rules: List<Rule> = emptyList(),
        val must: Set<String> = emptySet(),
        val family: List<Picks> = emptyList(),
        val sheets: List<Sheet> = emptyList(),
        /** Weekday 1–7 for a topic that you did not choose. 0 = off. */
        val wild: Int = 0,
        /** At most this part of the lessons of seven days from one creator, in percent. 0 = no limit. */
        val share: Int = 0,
        /** Theme words, and how many lessons of a week may have them. */
        val themes: String = "",
        val themeMax: Int = 1,
        /** Channel → genre that you approved. */
        val approved: Map<String, String> = emptyMap(),
        /** Proposed moves: channel → old genre → new genre. */
        val moves: List<Move> = emptyList(),
        /** Playlist → order on the day that you joined. */
        val lists: List<PlayList> = emptyList(),
        /** Free study minutes from Monday to Sunday. Empty = the length of your lessons. */
        val minutes: List<Int> = emptyList(),
        /** Language of captions that you want. */
        val lang: String = "",
        val told: Set<String> = emptySet(),
    )
    @Serializable data class Move(val channel: String, val from: String, val to: String)
    @Serializable data class PlayList(val id: String, val title: String, val day: String, val items: List<Item>, val now: List<Item> = emptyList(), val checked: String = "")

    val shelf = Shelf("film.series", State.serializer()) { State() }
    @Volatile private var memory: State? = null
    val state: State get() = memory ?: shelf.load().also { memory = it }
    @Synchronized fun edit(f: (State) -> State) { val n = f(state); memory = n; shelf.save(n) }
    fun refresh() { memory = null }

    // ------------------------------------------------------------------ which videos belong together

    data class Group(val name: String, val items: List<Video>)

    private val number = Regex("""(?i)\b(?:part|lecture|lesson|episode|ep|class|unit|chapter|week|day|video)\.?\s*#?\s*(\d{1,3})\b|#(\d{1,3})\b|^(\d{1,3})[.):\s]""")
    fun number(title: String): Int? = number.find(title)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toIntOrNull()

    private fun plain(title: String) = CreatorFeed.keywords(number.replace(title, " "))
    fun like(a: String, b: String): Double { val x = plain(a); val y = plain(b); return if (x.isEmpty() || y.isEmpty()) 0.0 else (x intersect y).size.toDouble() / minOf(x.size, y.size) }

    /** Videos with a project name, and numbered videos of one creator with words in common. */
    fun groups(all: List<Video>, project: (String) -> String): List<Group> {
        val (own, rest) = all.partition { project(it.id).isNotBlank() }
        val out = own.groupBy { project(it.id) }.map { (n, l) -> Group(n, l) }.toMutableList()
        rest.filter { number(it.title) != null }.groupBy { it.channel.lowercase() }.values.forEach { l ->
            val left = l.toMutableList()
            while (left.isNotEmpty()) {
                val first = left.removeAt(0)
                val same = left.filter { like(it.title, first.title) >= .5 }
                left -= same.toSet()
                if (same.isNotEmpty()) {
                    val words = (same + first).map { plain(it.title) }.reduce { a, b -> a intersect b }
                    out += Group(words.joinToString(" ").replaceFirstChar(Char::uppercase).ifBlank { first.channel } + " · " + first.channel, (same + first).sortedBy { number(it.title) })
                }
            }
        }
        return out.filter { it.items.size > 1 }.map { g -> g.copy(items = g.items.sortedWith(compareBy({ number(it.title) ?: 999 }, { it.addedAt }))) }
    }

    /** The first unfinished video of a series that you started. It goes before other saves. */
    fun nextUp(groups: List<Group>): List<Pair<Group, Video>> = groups.filter { g -> g.items.any { it.status == VideoStatus.DONE } }
        .mapNotNull { g -> g.items.firstOrNull { it.status == VideoStatus.QUEUED || it.status == VideoStatus.WATCHING }?.let { g to it } }.sortedByDescending { (g, _) -> g.items.maxOf { it.completedAt } }

    /** Videos after the stopping point of their series. */
    fun beyond(groups: List<Group>, stop: Map<String, String>): Set<String> = groups.flatMap { g -> val i = g.items.indexOfFirst { it.id == stop[g.name] }; if (i < 0) emptyList() else g.items.drop(i + 1).map { it.id } }.toSet()

    /** The first video whose words are not in the topics that you finished. */
    fun startAt(items: List<Video>, known: List<String>): Video? {
        val words = known.map(::plain)
        return items.firstOrNull { v -> val w = plain(v.title) - items.map { plain(it.title) }.reduce { a, b -> a intersect b }; w.isEmpty() || words.none { k -> (w intersect k).size * 2 >= w.size } }
    }

    // ------------------------------------------------------------------ copies

    /** How much of [a] is also in [b], from 0 to 1. It compares words of each minute. */
    fun inside(a: Sight, b: Sight): Double {
        val w = a.words.filter { it.size >= 4 }
        if (w.size < 2 || b.words.isEmpty()) return 0.0
        val all = b.words.flatten().toSet()
        return w.count { m -> m.count { it in all } * 10 >= m.size * 7 }.toDouble() / w.size
    }

    data class Copy(val clip: String, val full: String, val part: Double)
    /** Short videos that a longer one already covers. */
    fun copies(all: Map<String, Sight>): List<Copy> = all.entries.flatMap { (id, a) -> all.entries.filter { it.key != id && it.value.sec > a.sec * 1.2 }.map { (o, b) -> Copy(id, o, inside(a, b)) } }
        .filter { it.part >= .6 }.groupBy { it.clip }.map { (_, l) -> l.maxBy { it.part } }

    /** Seconds that you really save if you remove [id]: the parts that another queued video also has cost no extra time later. */
    fun saves(id: String, all: Map<String, Sight>): Pair<Int, Int> {
        val a = all[id] ?: return 0 to 0
        val other = all.filterKeys { it != id }.values.flatMap { it.words }.flatten().toSet()
        val same = a.words.count { m -> m.size >= 4 && m.count { it in other } * 10 >= m.size * 7 } * 60
        return a.sec to minOf(same, a.sec)
    }

    /** A newer and longer upload with almost the same title. */
    fun revised(v: Video, sec: Int, uploads: List<Triple<String, String, Int>>): Triple<String, String, Int>? =
        uploads.firstOrNull { (id, t, s) -> id != v.id && number(t) == number(v.title) && like(t, v.title) >= .75 && (s > sec + 30 || s == 0 && Regex("(?i)\\b(revised|updated|new version|extended|full|v2|remastered)\\b").containsMatchIn(t)) }

    // ------------------------------------------------------------------ time

    /** Viewing sessions that end at a chapter. Each entry = the chapters of one session. */
    fun sessions(parts: List<Chapter>, all: Int, minutes: Int): List<IntRange> {
        if (parts.isEmpty()) return emptyList()
        val out = mutableListOf<IntRange>(); var from = 0
        for (i in parts.indices) {
            val now = Film.end(parts, i, all) - parts[from].sec
            if (now > minutes * 60 && i > from) { out += from until i; from = i }
        }
        return out + listOf(from..parts.lastIndex)
    }

    /** The day on which a course can end when each day has [perDay] free minutes. Null = never. */
    fun finish(seconds: List<Int>, today: LocalDate, perDay: (LocalDate) -> Int): LocalDate? {
        val left = ArrayDeque(seconds.map { (it + 59) / 60 }.filter { it > 0 })
        if (left.isEmpty()) return today
        var d = today
        repeat(730) {
            var free = perDay(d)
            while (left.isNotEmpty() && free > 0) { val use = minOf(free, left.first()); free -= use; if (use == left.first()) left.removeFirst() else left[0] = left.first() - use }
            if (left.isEmpty()) return d
            d = d.plusDays(1)
        }
        return null
    }

    // ------------------------------------------------------------------ order

    private val before = Regex("""(?i)\b(as we saw|as you know|remember that|you already know|recall that|we learned|from last time|previously|we have seen|you should know|assume you know)\b(.{4,120})""")

    data class Early(val at: Video, val cue: Cue, val later: Video)
    /** A teacher uses a topic as known, but a later video teaches it. */
    fun assumes(items: List<Video>, cues: (String) -> List<Cue>): List<Early> = buildList {
        val common = items.map { plain(it.title) }.reduceOrNull { a, b -> a intersect b }.orEmpty()
        items.forEachIndexed { i, v ->
            val lines = Film.sentences(cues(v.id))
            for (c in lines) {
                val said = before.find(c.text)?.groupValues?.get(2) ?: continue
                val w = CreatorFeed.keywords(said)
                val later = items.drop(i + 1).firstOrNull { l -> (plain(l.title) - common).any { it.length > 3 && it in w } } ?: continue
                if (items.take(i + 1).none { e -> (plain(e.title) - common).any { it in w && it in plain(later.title) } }) add(Early(v, c, later))
            }
        }
    }.distinctBy { it.at.id to it.later.id }

    /** Two queues in one: the videos that each person must see come first, in turns. */
    fun merge(a: List<Item>, b: List<Item>): List<Item> {
        fun turns(x: List<Item>, y: List<Item>) = (0 until maxOf(x.size, y.size)).flatMap { listOfNotNull(x.getOrNull(it), y.getOrNull(it)) }
        val must = (a + b).filter { it.must }.map { it.id }.toSet()
        return (turns(a.filter { it.must }, b.filter { it.must }) + turns(a.filter { !it.must }, b.filter { !it.must })).map { it.copy(must = it.id in must) }.distinctBy { it.id }
    }

    /** Moves a full group [by] places. Other groups and single videos keep their order. */
    fun moveGroup(order: List<List<String>>, at: Int, by: Int): List<List<String>> { val to = (at + by).coerceIn(order.indices); return order.toMutableList().apply { add(to, removeAt(at)) } }

    // ------------------------------------------------------------------ choices

    private val shows = Regex("""(?i)\b(look at|here you can see|you can see|as you see|this (?:diagram|graph|picture|drawing|chart|animation)|watch (?:this|what|how)|on the (?:left|right|screen|board)|let me (?:show|draw)|i'?ll draw)\b""")
    /** 0 = only words, 1 = many pictures. It counts sentences that point at the screen, and quiet parts. */
    fun visual(cues: List<Cue>, sec: Int): Double { val s = Film.sentences(cues); if (s.isEmpty()) return 0.0
        val quiet = Film.silent(cues, sec).sumOf { it.second }
        return (s.count { shows.containsMatchIn(it.text) } * 6.0 / s.size + quiet * 2.0 / sec.coerceAtLeast(60)).coerceIn(0.0, 1.0) }

    /** Things that a video shows, in the words of the teacher. */
    fun shown(cues: List<Cue>): List<Cue> = Film.sentences(cues).filter { shows.containsMatchIn(it.text) }

    private val limits = Regex("""(?i)\b(except|unless|does not (?:work|hold|apply)|doesn'?t (?:work|hold|apply)|is not always|isn'?t always|only (?:if|when|works)|fails? (?:when|if|for)|breaks? down|counterexample|not true (?:for|when|if)|however)\b""")
    /** Sentences that say where an idea stops to be true. [words] = the idea. */
    fun counter(words: Set<String>, cues: List<Cue>): List<Cue> = Film.sentences(cues).filter { limits.containsMatchIn(it.text) && Film.words(it.text).any { w -> w in words } }

    /** The main words of the first minute, without the sentences. */
    fun concepts(cues: List<Cue>, title: String): List<String> {
        val first = Film.sentences(cues).filter { it.sec in 0..75 }.joinToString(" ") { it.text }
        val t = CreatorFeed.keywords(title)
        return Film.words(first).filter { it.length >= 5 && it !in FILLER }.sortedByDescending { w -> (if (w in t) 100 else 0) + Regex("\\b$w\\b", RegexOption.IGNORE_CASE).findAll(first).count() * 10 + w.length }.take(6)
    }
    private val FILLER = setOf("about", "going", "today", "really", "these", "those", "think", "which", "their", "would", "could", "should", "welcome", "video", "everyone", "hello", "because", "something", "everything", "actually", "people", "thing", "things", "little", "maybe", "right", "first", "again", "after", "before", "other", "there", "where", "being", "every", "still", "never", "always", "start", "talk", "talking", "channel", "subscribe")

    /** Topics that you chose but that the rules never give a day: topic, its fair number of days and the real number in [days]. */
    fun losers(names: List<String>, weights: List<Int>, days: List<String?>): List<Triple<String, Int, Int>> {
        val sum = weights.sum().coerceAtLeast(1)
        return names.mapIndexed { i, n -> Triple(n, Math.round(days.size * weights[i].toFloat() / sum), days.count { it == n }) }.filter { it.third < it.second }.sortedBy { it.third - it.second }
    }

    /** Is one more lesson of this creator and title still inside the limits of the week? */
    fun inLimits(s: State, week: List<Video>, channel: String, title: String): Boolean {
        if (s.share in 1..99 && week.size >= 2) { val n = week.count { it.channel.equals(channel, true) }; if ((n + 1) * 100 > (week.size + 1) * maxOf(s.share, 100 / (week.size + 1))) return false }
        val t = s.themes.split(',', '\n').map { it.trim().lowercase() }.filter { it.length > 2 }
        if (t.isNotEmpty()) { val has = { x: String -> t.any { it in x.lowercase() } }; if (has(title) && week.count { has(it.title + " " + it.summary) } >= s.themeMax) return false }
        return true
    }

    /** A topic outside the ones that you chose, a different one each week. */
    fun <T> wild(all: List<T>, chosen: Set<T>, day: LocalDate): T? = all.filter { it !in chosen }.let { l -> if (l.isEmpty()) null else l[(day.toEpochDay() / 7 % l.size).toInt()] }

    fun match(r: Rule, title: String, channel: String): Boolean { val w = CreatorFeed.keywords(r.words); return w.isNotEmpty() && CreatorFeed.keywords(title).containsAll(w) && (r.channel.isBlank() || channel.contains(r.channel, true)) }

    /** Which channels would change their genre: only channels that you use. */
    fun moves(old: Map<String, String>, new: Map<String, String>, used: Set<String>): List<Move> = new.filter { (c, g) -> c in used && old[c] != null && old[c] != g }.map { (c, g) -> Move(c, old.getValue(c), g) }

    fun listChanges(l: PlayList): List<String> = buildList {
        if (l.now.isEmpty()) return@buildList
        val a = l.items.map { it.id }; val b = l.now.map { it.id }
        l.now.filter { it.id !in a }.forEach { add("New: ${it.title}") }
        l.items.filter { it.id !in b }.forEach { add("Gone: ${it.title}") }
        val x = a.filter { it in b }; val y = b.filter { it in a }
        if (x != y) { val moved = y.filterIndexed { i, id -> x[i] != id }; add("New order: " + l.now.filter { it.id in moved }.take(4).joinToString { "${it.title} is now number ${b.indexOf(it.id) + 1}" }) }
    }

    // ------------------------------------------------------------------ the app uses it

    /** Videos that finished in the last seven days. */
    suspend fun week(): List<Video> { val from = Time.now() - 7 * 86_400_000L; return App.db.videos().doneNow().filter { it.completedAt >= from } }

    fun project(id: String) = Workflows.local.getString("queue.$id.project", "").orEmpty()

    /** The lessons of the last seven days, for the limits. */
    @Volatile var recent: List<Video> = emptyList()
    suspend fun look() { recent = if (state.share > 0 || state.themes.isNotBlank()) week() else emptyList() }

    fun sources(): List<CreatorFeed.Source> = Workflows.local.all.filterKeys { it.startsWith("creatorUC") }.values.mapNotNull { CreatorFeed.decode(it.toString()) }.sortedBy { it.name }

    /** Once a day: new uploads, rules, corrections of videos that you watched, and playlists. */
    suspend fun daily(ctx: android.content.Context) {
        val today = Time.todayDate(); val p = Workflows.local
        if (com.lockedin.morning.core.Practice.on || p.getString("series.day", "") == today.toString()) return
        val all = sources(); val lists = state.lists
        if (all.isEmpty() && lists.isEmpty()) return
        val notes = mutableListOf<String>()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val fresh = all.filterNot { it.held || it.due(today) }.map { old ->
                val new = runCatching { CreatorFeed.update(old.id, com.lockedin.morning.core.Http.get("https://www.youtube.com/feeds/videos.xml?channel_id=${old.id}", timeoutSec = 12), today, old) }.getOrNull() ?: return@map old
                p.edit().putString("creator" + new.id, CreatorFeed.encode(new)).apply(); new
            }
            fresh.forEach { s -> admit(s, today).forEach { notes += "Added by your rule: $it" } }
            val done = App.db.videos().doneNow(); val told = state.told
            corrections(done, fresh).filter { it.second.id !in told }.forEach { (v, u) -> notes += "${u.title} (you watched ${v.title})"; edit { it.copy(told = it.told + u.id) } }
            fresh.flatMap { s -> s.recent.filter { it.notice && Regex("(?i)syllabus|course update|schedule").containsMatchIn(it.title) } }.filter { it.id !in state.told }.forEach { u -> notes += u.title; edit { it.copy(told = it.told + u.id) } }
            lists.forEach { l -> check(l)?.let { n -> val c = listChanges(n); if (c.isNotEmpty() && c != listChanges(l)) notes += "${l.title}: ${c.first()}" } }
        }
        p.edit().putString("series.day", today.toString()).apply()
        if (notes.isNotEmpty()) com.lockedin.morning.core.ReminderWorker.notify(ctx, "News about your lessons", notes.take(4).joinToString("\n"), "desk/series", 47)
    }

    /** Reads a playlist again. Null = no answer. */
    fun check(l: PlayList): PlayList? = runCatching { com.lockedin.morning.learn.YouTube.playlist(l.id).second }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { now ->
        val n = l.copy(now = now.map { Item(it.id, it.title, it.channel, it.lengthSec) }, checked = Time.today()); edit { s -> s.copy(lists = s.lists.map { if (it.id == l.id) n else it }) }; n }

    /** Adds new uploads that match a saved rule. Returns their titles. */
    suspend fun admit(source: CreatorFeed.Source, today: LocalDate): List<String> = source.available(today).mapNotNull { u ->
        val r = state.rules.firstOrNull { match(it, u.title, source.name) } ?: return@mapNotNull null
        if (App.db.videos().insertIgnore(Video(u.id, u.title, source.name, genre = source.category, status = VideoStatus.QUEUED)) < 0) return@mapNotNull null
        Workflows.local.edit().putString("queue.${u.id}.project", r.project).putString("queue.${u.id}.reason", "Rule: ${r.words}").apply(); u.title
    }

    /** A notice of a creator about a tutorial that you watched. */
    fun corrections(done: List<Video>, sources: List<CreatorFeed.Source>): List<Pair<Video, CreatorFeed.Upload>> = sources.flatMap { s -> s.recent.filter { it.notice }.mapNotNull { u ->
        val v = done.filter { it.channel.equals(s.name, true) }.maxByOrNull { like(it.title, u.title.replace(Regex("(?i)correction|errata|update"), "")) } ?: return@mapNotNull null
        if (like(v.title, u.title) >= .5) v to u else null } }
}
