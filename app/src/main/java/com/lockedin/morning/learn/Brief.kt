package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.PhoneCalendar
import com.lockedin.morning.core.Time
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** The morning briefing: your day in a few sentences, spoken by the app. It reads only what is on your phone. */
object Brief {
    /** One thing in the day. [min] = minute of the day. */
    data class Slot(val min: Int, val name: String)
    data class Facts(val name: String, val day: LocalDate, val min: Int, val classes: List<Slot> = emptyList(), val events: List<Slot> = emptyList(), val homework: List<Pair<String, Int>> = emptyList(),
        val exams: List<Pair<String, Int>> = emptyList(), val cards: Int = 0, val dates: List<String> = emptyList(), val bills: List<String> = emptyList(), val sleepMin: Int = 0, val streak: Int = 0, val goal: String = "")
    /** [pic] = the kind of picture next to the sentence. */
    enum class Pic { SUN, CLASS, EVENT, WORK, EXAM, CARDS, DATE, MONEY, SLEEP, STREAK, GO }
    data class Line(val pic: Pic, val text: String)

    /** "ten past eight": as a person says it. */
    fun time(min: Int): String {
        val h = min / 60 % 24; val m = min % 60; val n = NumberWords.words(if (h % 12 == 0) 12 else h % 12, "en")
        return when (m) { 0 -> if (h == 12) "noon" else "$n o'clock"; 15 -> "quarter past $n"; 30 -> "half past $n"; 45 -> "quarter to ${next(h)}"; in 1..29 -> if (m % 5 == 0) "${NumberWords.words(m, "en")} past $n" else "$n ${two(m)}"; else -> if (m % 5 == 0) "${NumberWords.words(60 - m, "en")} to ${next(h)}" else "$n ${two(m)}" }
    }
    private fun next(h: Int) = NumberWords.words((h + 1).let { if (it % 12 == 0) 12 else it % 12 }, "en")
    private fun two(m: Int) = if (m < 10) "oh ${NumberWords.words(m, "en")}" else NumberWords.words(m, "en")
    private fun day(d: LocalDate) = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK) + ", the " + d.dayOfMonth.let { it.toString() + if (it in 11..13) "th" else when (it % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" } } + " of " + d.month.getDisplayName(TextStyle.FULL, Locale.UK)
    fun list(l: List<String>): String = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " and " + l.last()
    /** A name without a picture in front of it. */
    private fun plain(t: String) = t.trim().dropWhile { !it.isLetterOrDigit() }.trim().trimEnd('.', '!')
    private fun days(n: Int) = when (n) { 0 -> "today"; 1 -> "tomorrow"; else -> "in $n days" }

    fun lines(f: Facts): List<Line> = buildList {
        val hello = when { f.min < 12 * 60 -> "Good morning"; f.min < 18 * 60 -> "Good afternoon"; else -> "Good evening" }
        add(Line(Pic.SUN, "$hello${plain(f.name).let { if (it.isEmpty()) "" else ", $it" }}. It is ${day(f.day)}."))
        if (f.sleepMin >= 60) add(Line(Pic.SLEEP, "You slept ${(f.sleepMin + 15) / 60} hours${if ((f.sleepMin + 15) % 60 >= 30) " and a half" else ""}." + if (f.sleepMin < 6 * 60) " That is short, so go to bed earlier tonight." else ""))
        f.exams.filter { it.second in 0..21 }.sortedBy { it.second }.take(2).forEach { (n, d) -> add(Line(Pic.EXAM, "Your ${plain(n)} exam is ${days(d)}." + if (d == 0) " You are ready. Take a breath." else "")) }
        val c = f.classes.filter { it.min > f.min }.sortedBy { it.min }
        if (c.isNotEmpty()) add(Line(Pic.CLASS, if (c.size == 1) "You have one class: ${plain(c[0].name)} at ${time(c[0].min)}." else "You have ${NumberWords.words(c.size.coerceAtMost(99), "en")} classes. ${plain(c[0].name)} is first, at ${time(c[0].min)}. Then ${list(c.drop(1).take(5).map { plain(it.name) }.distinct())}."))
        val e = f.events.filter { it.min > f.min }.sortedBy { it.min }.take(3)
        if (e.isNotEmpty()) add(Line(Pic.EVENT, "In your calendar: ${list(e.map { "${plain(it.name)} at ${time(it.min)}" })}."))
        val near = f.homework.filter { it.second <= 1 }.sortedBy { it.second }
        if (near.isNotEmpty()) add(Line(Pic.WORK, near.take(3).joinToString(" ") { (n, d) -> "${plain(n)} is ${if (d < 0) "late" else "due ${days(d)}"}." } + if (near.size > 3) " And ${near.size - 3} more." else ""))
        else if (f.homework.isNotEmpty()) f.homework.minBy { it.second }.let { (n, d) -> add(Line(Pic.WORK, "No homework is due today. Next is ${plain(n)}, ${days(d)}.")) }
        f.dates.take(3).forEach { add(Line(Pic.DATE, it)) }
        if (f.bills.isNotEmpty()) add(Line(Pic.MONEY, "You pay ${list(f.bills.take(3).map(::plain))} today."))
        if (f.cards > 0) add(Line(Pic.CARDS, if (f.cards == 1) "One card waits for you in Review." else "${f.cards} cards wait for you in Review. That is about ${((f.cards + 4) / 5).let { if (it == 1) "one minute" else "$it minutes" }}."))
        if (f.streak >= 2) add(Line(Pic.STREAK, "You are on a streak of ${f.streak} days. Keep it alive."))
        if (f.goal.isNotBlank()) add(Line(Pic.GO, "Your small step for today: ${plain(f.goal)}."))
        if (size == 1) add(Line(Pic.GO, "Nothing is planned. Pick one thing that would make today a good day."))
        else if (f.goal.isBlank()) add(Line(Pic.GO, "That is your day. Start with the first thing, and put the phone away."))
    }

    // ---------------------------------------------------------------- from the app

    /** Blocking: call it off the main thread. */
    suspend fun facts(): Facts {
        val s = App.settings; val d = Time.todayDate(); val dow = d.dayOfWeek.value - 1
        val sleep = if (s.healthOn) HealthDays.read(s.health)[Time.today()]?.sleep ?: 0 else 0
        return Facts(s.name, d, Time.minuteOfDay(),
            Timetable.all().filter { it.on(dow) }.map { Slot(it.start, it.name) },
            if (PhoneCalendar.on) { PhoneCalendar.load(App.ctx); PhoneCalendar.events.value[d].orEmpty().map { Slot(it.start, it.title) } } else emptyList(),
            Homework.open().map { listOf(it.subject, it.title).filter { x -> x.isNotBlank() }.joinToString(", ") to it.daysLeft(d) },
            Exams.coming().map { it.title to it.daysLeft(d) }, App.db.cards().dueCount(Time.now()).first(),
            KeyDates.all().filter { it.left(d) in 0L..1L }.map { k -> k.day(d) }, Money.state().bills.filter { it.next(d) == d }.map { it.name }, sleep, Progress.streak().days, Grow.goal()?.takeIf { it.today() == null }?.let { it.steps.getOrNull(it.next) }.orEmpty())
    }
    private fun KeyDates.Entry.day(d: LocalDate): String {
        val n = left(d).toInt(); val w = if (n == 0) "Today" else "Tomorrow"; val who = plain(name); val y = years(d)
        return when { kind == KeyDates.Kind.Birthday -> "$w is the birthday of $who." + if (y != null) " $who turns $y." else ""; kind == KeyDates.Kind.Anniversary -> "$w is an anniversary: $who."; else -> "$who (${kind.label.lowercase()}) ends ${w.lowercase()}." }
    }

    /** In the morning, the app says it by itself the first time that you open it. Not if the phone is on silent, and not in a lesson. */
    fun wants(auto: Boolean, last: String, today: String, min: Int) = auto && last != today && min in 4 * 60 until 12 * 60
}
