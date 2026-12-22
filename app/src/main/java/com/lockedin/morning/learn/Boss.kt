package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.StudySession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Each exam is a boss with a life bar. Your work for the exam hits it: minutes of study, right cards, chapters, tests.
 * A day with no work heals it a little. Nothing is saved for this: the life comes from what you did, day by day, so an
 * exam that you added long ago has a fight too. Only the day that you beat it is saved, because that must stay.
 */
object Boss {
    const val CHAPTER = 40
    const val CARD = 2
    /** Life for each day that you have, on top of the chapters. */
    private const val EACH_DAY = 15
    /** A day off gives back this part of its full life, in percent. */
    const val HEAL = 3

    enum class Mood(val key: String) { Strong("strong"), Tired("tired"), Weak("weak"), Beaten("beaten") }

    /** [words]: a subject with a word that starts like one of these gets this boss. [id] = its picture in assets/bosses.txt. */
    enum class Form(val id: String, val boss: String, words: String) {
        Bug("bug", "Bugbyte", "comput program coding code informatic it ict software java python web"),
        Numbers("numbers", "Count Minus", "math algebra calcul statist geometr trigon arithm account econom financ business"),
        Cells("cells", "Blobzilla", "bio cell medic nurs health anatom psych sport animal"),
        Flask("flask", "Fizzgar", "chem pharma cook food"),
        Storm("storm", "Voltor", "phys electr mechan engineer astron science technolog"),
        Lava("lava", "Magmog", "geo earth environ climat travel driv"),
        Mummy("mummy", "Mumbles", "histor ancient classic relig politic law civic art philos sociolog music"),
        Ink("ink", "Inkthulhu", "engl french spanish german italian latin greek dutch chinese japanese korean russian arabic portug polish turk irish welsh languag literat essay writ read gramm poet vocab word"),
        Fur("fur", "Grumblor", "");
        private val list = words.split(' ').filter { it.isNotEmpty() }
        // Very short words must fit exactly: "it" is a subject, "Italian" has its own word.
        internal fun fits(word: String) = list.any { if (it.length <= 3 && it != "bio" && it != "geo") word == it else word.startsWith(it) }
    }

    fun form(title: String): Form {
        val words = title.lowercase().split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        return words.firstNotNullOfOrNull { w -> Form.entries.firstOrNull { it.fits(w) } } ?: Form.Fur
    }

    /** What you did on one day, and what is left of the boss after it. */
    data class Day(val day: LocalDate, val minutes: Int = 0, val right: Int = 0, val chapters: Int = 0, val tests: Int = 0, val healed: Int = 0, val life: Int = 0) {
        val hit get() = minutes + right * CARD + chapters * CHAPTER + tests
    }

    data class Fight(val most: Int, val days: List<Day>, val beaten: LocalDate? = null) {
        val life get() = if (beaten != null) 0 else days.lastOrNull()?.life ?: most
        val part get() = life / most.toFloat()
        val mood get() = mood(life, most)
        val hits get() = days.sumOf { it.hit }
    }

    fun mood(life: Int, most: Int) = when { life <= 0 -> Mood.Beaten; life * 3 > most * 2 -> Mood.Strong; life * 3 > most -> Mood.Tired; else -> Mood.Weak }

    /** The full life of the boss: more chapters and more time make it bigger. */
    fun most(chapters: Int, from: LocalDate, exam: LocalDate) = chapters * CHAPTER + EACH_DAY * ChronoUnit.DAYS.between(from, exam).toInt().coerceIn(2, 60)

    /** The whole fight, from the day that you added the exam. [won] = the day that you beat it, if that is saved. */
    fun fight(from: LocalDate, exam: LocalDate, chapters: Int, today: LocalDate, work: Map<LocalDate, Day>, won: LocalDate? = null): Fight {
        val most = most(chapters, from, exam)
        val out = mutableListOf<Day>(); var life = most
        var d = from; val end = minOf(today, exam)
        while (d <= end) {
            val w = work[d] ?: Day(d)
            var healed = 0
            if (w.hit > 0) life = (life - w.hit).coerceAtLeast(0)
            // Today is not over yet, and the first day is free.
            else if (d != today && d != from) { healed = minOf(most - life, (most * HEAL + 99) / 100); life += healed }
            out += w.copy(day = d, healed = healed, life = life)
            if (life == 0 || d == won) return Fight(most, out, d)
            d = d.plusDays(1)
        }
        return Fight(most, out, won)
    }

    /** Damage for each day that is left, with today and without the exam day, to beat it in time. */
    fun pace(f: Fight, left: Int) = if (f.beaten != null) 0 else (f.life + left.coerceAtLeast(1) - 1) / left.coerceAtLeast(1)

    /** What the boss says. */
    fun talk(f: Fight, today: LocalDate, left: Int): String {
        val now = f.days.lastOrNull()?.takeIf { it.day == today }
        val before = f.days.dropLast(if (now != null) 1 else 0).lastOrNull()
        return when {
            f.beaten != null -> "You win. I did not think that you would study this much."
            left < 0 -> "The exam is over. See you at the next one."
            now != null && now.chapters > 0 -> "A whole chapter? That hurt!"
            now != null && now.hit >= 60 -> "Stop! ${now.hit} in one day is not fair!"
            now != null && now.hit > 0 -> when (f.mood) { Mood.Strong -> "Was that a book? It tickles."; Mood.Tired -> "Ouch. Is there not a film that you want to see?"; else -> "Please, take a break. A long one." }
            before != null && before.healed > 0 -> "You took a day off. Thank you, I slept very well."
            left == 0 -> "Today is the day. Are you ready? I am."
            f.mood == Mood.Weak -> "I am only resting my eyes…"
            f.mood == Mood.Tired -> "I can still beat you. If you stay on the sofa."
            else -> "You have $left ${if (left == 1) "day" else "days"}. I am not afraid of you."
        }
    }

    // ------------------------------------------------------------------ the picture

    @Volatile private var script: Pair<Map<String, String>, Map<String, String>>? = null
    private val drawn = java.util.concurrent.ConcurrentHashMap<String, Toon.Lesson>()

    /** The bodies by id, and the faces by mood. */
    fun read(text: String): Pair<Map<String, String>, Map<String, String>> {
        val parts = text.split(Regex("(?m)^%"))
        val body = parts[0].split(Regex("(?m)^(?=# )")).filter { it.startsWith("# ") }.associateBy { it.drop(2).substringBefore(' ') }
        return body to parts.drop(1).associate { it.substringBefore('\n').trim() to it.substringAfter('\n') }
    }
    fun draw(s: Pair<Map<String, String>, Map<String, String>>, f: Form, m: Mood): Toon.Lesson = Toon.parse(s.first.getValue(f.id) + s.second.getValue(m.key)).first()

    fun drawnNow(f: Form, m: Mood): Toon.Lesson? = drawn[f.id + m.key]
    fun picture(f: Form, m: Mood): Toon.Lesson = drawn.getOrPut(f.id + m.key) {
        draw(script ?: read(App.ctx.assets.open("bosses.txt").use { it.readBytes().decodeToString() }).also { script = it }, f, m)
    }

    // ------------------------------------------------------------------ from the app

    private val s get() = App.settings
    private fun pairs(t: String) = t.split('\n').filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
    /** The life that you saw last, so that the page can show what is new. */
    fun seen(id: String): Int? = pairs(s.bossSeen)[id]?.toIntOrNull()
    fun saw(id: String, life: Int) { val ids = Exams.all().map { it.id }.toSet(); s.bossSeen = (pairs(s.bossSeen).filterKeys { it in ids } + (id to "$life")).entries.joinToString("\n") { "${it.key}=${it.value}" } }
    fun won(id: String): LocalDate? = pairs(s.bossWon)[id]?.let { Time.parse(it) }
    const val PRIZE = 50
    /** Saves the win. True = for the first time, and you get [PRIZE] XP. */
    @Synchronized fun win(e: Exams.Exam, day: LocalDate): Boolean {
        val had = pairs(s.bossWon); if (e.id in had) return false
        s.bossWon = (had + (e.id to Time.format(day))).entries.joinToString("\n") { "${it.key}=${it.value}" }
        Progress.award(PRIZE); Progress.log("study", "You beat ${form(e.title).boss}, the boss of ${e.title}", "$PRIZE XP")
        return true
    }

    /** The study sessions that belong to [e]. */
    private fun mine(e: Exams.Exam, all: List<Exams.Exam>, l: List<StudySession>): List<StudySession> {
        val names = all.map { it.title }.sortedByDescending { it.length }
        return l.filter { x -> x.subject.startsWith("${Exams.EMOJI} ") && names.firstOrNull { x.subject.startsWith("${Exams.EMOJI} $it:") } == e.title }
    }

    suspend fun load(e: Exams.Exam, today: LocalDate = Time.todayDate()): Fight = withContext(Dispatchers.IO) {
        val from = minOf(Time.parse(e.created) ?: today, today, e.day.minusDays(1)); val first = Time.format(from)
        val study = mine(e, Exams.all(), App.db.study().between(first, Time.format(today))).groupBy { it.day }.mapValues { (_, l) -> l.sumOf { it.sec } / 60 }
        val right = if (e.notes.isEmpty()) emptyMap() else App.db.reviews().rightByDay(e.notes.toList(), first).associate { it.day to it.n }
        val chapters = e.chapters.filter { it.done.isNotEmpty() }.groupingBy { it.done }.eachCount()
        val tests = (Practice.scores(e.id).map { Time.dayOf(it.t) to it.percent } + Paper.history(e.id).map { it.date to it.percent }).groupBy({ it.first }, { it.second / 2 }).mapValues { it.value.sum() }
        val days = (study.keys + right.keys + chapters.keys + tests.keys).mapNotNull { k ->
            Time.parse(k)?.let { it to Day(it, study[k] ?: 0, right[k] ?: 0, chapters[k] ?: 0, tests[k] ?: 0) }
        }.toMap()
        fight(from, e.day, e.chapters.size, today, days, won(e.id))
    }
}
