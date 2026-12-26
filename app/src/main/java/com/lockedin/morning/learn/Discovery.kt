package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Card
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Personalisation rules shared by the library, Today and the morning lock. */
object Discovery {
    data class Tool(val id: String, val title: String, val detail: String)
    val groups = linkedMapOf(
        "Quick starts" to listOf(
            Tool("start", "Study now", "A round tailored to your time, exams and cards"),
            Tool("feed", "Three-minute feed", "Five illustrated questions, then a stopping point"),
            Tool("mystery", "Mystery lesson", "A surprise from outside your usual subjects"),
            Tool("film", "Interactive documentaries", "Pause a film and predict what comes next"),
            Tool("mission", "Real-world missions", "Try a lesson away from the screen")),
        "Your knowledge" to listOf(
            Tool("map", "Knowledge universe", "Explore connected subjects and your own lessons"),
            Tool("tree", "Skill trees", "Unlock harder challenges in each subject"),
            Tool("confusion", "Confusion detector", "Relearn cards you repeatedly miss"),
            Tool("gaps", "Knowledge gaps", "Check a curriculum against your cards"),
            Tool("search", "Personal knowledge search", "Lessons, notes, cards and podcast transcripts"),
            Tool("history", "Time machine", "Compare recall and retry old questions")),
        "Conversation" to listOf(
            Tool("oral", "Oral examiner", "Follow-up questions that get harder"),
            Tool("interest", "Learn through your interests", "Connect a topic to what you love"),
            Tool("debate", "Debate", "Defend a position and test your evidence"),
            Tool("language", "Language immersion", "Practise everyday conversations"),
            Tool("job", "Mock interviews", "Try a role and get personal feedback")),
        "Listen" to listOf(
            Tool("radio", "Personal radio", "A continuous mix of your day, lessons and recall"),
            Tool("book", "Audiobook studio", "Read a document in chapters, bookmark and revise"),
            Tool("command", "Voice-controlled study", "Repeat, move on, explain or make a card"),
            Tool("podcast", "Interactive podcasts", "Open an episode and ask the hosts a question")),
        "Adventures" to listOf(
            Tool("pet", "Your companion", "Watch Pip grow with your study days"),
            Tool("world", "Weekly expeditions", "Collect souvenirs on a new route each week"),
            Tool("season", "Seasonal events", "Earn limited-edition colours for Pip"),
            Tool("return", "Comeback challenge", "Three gentle days to get back into learning")),
        "Phone and routine" to listOf(
            Tool("morning", "Smart mornings", "Fit a lesson in before you leave"),
            Tool("intent", "Why am I here?", "Check your intention during a gate pass"),
            Tool("forecast", "Distraction forecast", "When you tend to open distracting apps"),
            Tool("exit", "Emergency exit practice", "Rehearse every exit without locking anything"),
            Tool("recovery", "Lesson recovery", "How the player handles stalls and errors"),
            Tool("adaptive", "Adaptive library", "Keep your favourites close"))
    )
    val tools = groups.values.flatten()
    fun route(id: String) = when {
        id.startsWith("library:") -> id.removePrefix("library:")
        id == "podcast" -> id
        else -> "discover/$id"
    }
    fun rank(cards: List<Card>, exam: Set<String>, now: Long) = cards.filterNot { it.suspended }
        .sortedWith(compareByDescending<Card> { it.videoId in exam }
            .thenByDescending { it.state != 0 && it.due <= now }
            .thenByDescending { it.lapses }.thenBy { it.due })
    fun budget(now: Int, leave: Int, classes: List<Int>): Int? =
        (classes + leave).filter { it in (now + 1)..1439 }.minOrNull()?.minus(now)
    fun nextDeadline(): Long? {
        val now = java.time.Instant.ofEpochMilli(Time.now()).atZone(Time.zone())
        val classes = Timetable.all().filter { it.on(now.dayOfWeek.value - 1) }.map { it.start }
        return deadline(now, Workflows.leave(now.toLocalDate()), classes)?.minus(Workflows.reserve()*60000L)
    }

    fun deadline(now: java.time.ZonedDateTime, leave: Int, classes: List<Int>): Long? {
        val minute = now.hour * 60 + now.minute
        // A lock started in the departure minute must not roll forward to the next class.
        val target = if (minute == leave || minute in classes) minute
            else minute + (budget(minute, leave, classes) ?: return null)
        return now.withHour(target / 60).withMinute(target % 60).withSecond(0).withNano(0).toInstant().toEpochMilli()
    }

    fun morningMinutes(): Int? = nextDeadline()?.let { ((it - Time.now()).coerceAtLeast(0L) / 60_000L).toInt() }

    /** Reserve time for the quiz. Never round a short window up to a longer playlist. */
    fun fit(all: List<Toon.Lesson>, seen: Set<String>, minutes: Int, seed: Long) =
        fitWithin(all, seen, minutes * 60_000L, seed)

    fun fitWithin(all: List<Toon.Lesson>, seen: Set<String>, availableMs: Long, seed: Long): List<Toon.Lesson> {
        var left = (availableMs - 45_000L).coerceAtLeast(0)
        return all.shuffled(java.util.Random(seed)).sortedBy { it.id in seen }.asSequence().filter {
            if (it.ms > left) false else { left -= it.ms; true }
        }.take(8).toList()
    }

    /** Keep the quiz reserve and change the selection even when two random seeds agree. */
    fun offlineMix(pool: List<Toon.Lesson>, seen: Set<String>, minutes: Int, seed: Long,
                   previous: List<String> = emptyList()): List<Toon.Lesson> {
        val pick = fit(pool, seen, minutes, seed)
        if (pick.isEmpty() || pick.map { it.id } != previous) return pick
        if (pick.size > 1) return pick.drop(1) + pick.first()
        return fit(pool.filterNot { it.id == pick.first().id }, seen, minutes, seed).ifEmpty { pick }
    }

    fun forecast(hours: List<Int>): List<Pair<Int, Int>> =
        hours.filter { it in 0..23 }.groupingBy { it }.eachCount().toList()
            .sortedWith(compareByDescending<Pair<Int,Int>> { it.second }.thenBy { it.first }).take(3)

    fun matches(query: String, text: String): Boolean {
        val words = Find.words(query).map { it.trim { ch -> !ch.isLetterOrDigit() } }.filter { it.isNotEmpty() }.filter { it !in setOf("how","the","what","is","are","a","an","of","to","does","why","do") }
        val body = Find.plain(text)
        return words.isNotEmpty() && words.all { it in body }
    }
    fun chunks(text: String, size: Int = 650): List<String> = buildList {
        require(size > 0)
        var start = 0
        while (start < text.length) {
            val end = minOf(text.length, start + size)
            val part = text.substring(start, end)
            val cut = if (end == text.length) part.length else listOf("\n", ". ", "? ", "! ", " ")
                .map { part.lastIndexOf(it) + 1 }.firstOrNull { it > size / 2 } ?: part.length
            part.take(cut).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            start += cut
        }
    }
    fun comeback(previous: LocalDate?, today: LocalDate) = previous != null && ChronoUnit.DAYS.between(previous,today) >= 3
    fun stage(days: Int) = listOf(0, 2, 5, 12, 25).indexOfLast { days >= it }.coerceAtLeast(0)
    fun season(day: LocalDate) = "${day.year} · " + listOf("Coral", "Orchid", "Glacier", "Citrus")[(day.monthValue - 1) / 3]
    fun week(day: LocalDate) = day.minusDays(day.dayOfWeek.value - 1L)
    fun mystery(all: List<Toon.Lesson>, seen: Set<String>, seed: Long): Toon.Lesson? {
        val counts = all.filter { it.id in seen }.groupingBy { it.group }.eachCount()
        return all.shuffled(java.util.Random(seed)).minWithOrNull(compareBy<Toon.Lesson> { it.id in seen }.thenBy { counts[it.group] ?: 0 })
    }
    fun command(raw: String): String = when (raw.lowercase().trim().trimEnd('.', '!', '?')) {
        "repeat", "again" -> "repeat"
        "next", "next question" -> "next"
        "explain", "explain that" -> "explain"
        "make a card", "make a flashcard", "save" -> "save"
        "answer", "show answer" -> "answer"
        "stop", "end", "quit" -> "stop"
        else -> ""
    }
    fun stalled(idle: Long, playing: Boolean, ready: Boolean, buffering: Boolean) =
        idle >= 18_000 && (playing || !ready || buffering)
}

/** Small local progress records. Keep generated content and conversation text out of the settings. */
object Trail {
    private val p get() = App.settings.sp
    fun get(key: String) = p.getString("discover.$key", "").orEmpty()
    fun set(key: String, value: String) { p.edit().putString("discover.$key", value).apply() }
    fun items(key: String) = get(key).split('|').filter { it.isNotEmpty() }
    fun add(key: String, value: String, limit: Int = 400) {
        set(key, (listOf(value) + items(key)).distinct().take(limit).joinToString("|"))
    }
    fun visit(id: String) {
        if (App.settings.adaptLibrary) {
            set("visits", (listOf(id) + items("visits")).take(40).joinToString("|"))
        }
    }
    fun visitPage(route: String) {
        // Today is the landing page, never a library item.
        if (route == "today" || !App.settings.adaptLibrary || route.contains('{')) return
        if (route == "podcast") visit(route)
        else if (Yours.PARTS.any { part -> part.items.any { it.key == route } }) visit("library:$route")
    }
    fun favourites(): List<Discovery.Tool> {
        val recent = items("visits")
        return recent.distinct().sortedByDescending { id -> recent.count { it == id } }
            .mapNotNull { id ->
                if (!id.startsWith("library:")) Discovery.tools.find { it.id == id }
                else Yours.PARTS.firstNotNullOfOrNull { p ->
                    p.items.firstOrNull { it.key == Discovery.route(id) && p.id !in App.settings.yoursHidden && p.id(it) !in App.settings.yoursHidden }
                        ?.let { Discovery.Tool(id, it.name, p.name) }
                }
            }.take(4)
    }
    @Synchronized fun finish(id: String, xp: Int = 3): Boolean {
        val today = Time.today()
        add("days", today)
        if (get("won.$id") == today) return false
        set("won.$id", today)
        Progress.award(xp)
        return true
    }
}
