package com.lockedin.morning.learn.world

import com.lockedin.morning.core.Time
import com.lockedin.morning.learn.Mistakes
import com.lockedin.morning.learn.SkillBook
import com.lockedin.morning.learn.kit.Shelf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.serialization.Serializable

/** Marks for things that minutes cannot show. They stay on this phone and nobody can buy them. */
internal object Prizes {
    @Serializable data class Prize(val id: String, val title: String, val why: String, val day: Long, val own: String = "", val meaning: String = "", val seen: Boolean = false)

    @Serializable data class Goal(val id: Long, val reward: String, val steps: List<String>, val done: List<Int> = emptyList())

    @Serializable data class Talk(val topic: String, val audience: String, val text: String, val understood: Boolean, val day: Long)

    @Serializable data class Link(val a: String, val b: String, val why: String)

    /** A small message for one person: thanks, a better lesson through a question, or an accepted correction. */
    @Serializable data class Token(val id: String, val kind: String, val text: String, val from: String = "")

    @Serializable data class Course(val name: String, val proof: String)

    @Serializable
    data class Book(
        val weekly: Boolean = false,
        val loud: Int = 1,
        val prizes: List<Prize> = emptyList(),
        val goals: List<Goal> = emptyList(),
        val talks: List<Talk> = emptyList(),
        val links: List<Link> = emptyList(),
        val tokens: List<Token> = emptyList(),
        val sent: List<Token> = emptyList(),
        val courses: List<Course> = emptyList(),
        val style: String = "Paper",
        val widget: String = "",
        /** Minute of the day at which the learner wants to stop. -1 = no agreement. */
        val stop: Int = -1,
        val stopDay: Long = 0,
        val surprise: String = "",
    )

    val shelf = Shelf("prizes", Book.serializer()) { Book() }

    val LOUD = listOf("Text only", "Small", "Bright", "Full scene")
    val STYLES = listOf("Paper", "Lagoon", "Ember", "Meadow", "Midnight")

    fun give(b: Book, id: String, title: String, why: String, day: Long) = if (b.prizes.any { it.id == id }) b else b.copy(prizes = b.prizes + Prize(id, title, why, day))

    /** Saves a prize from another screen. */
    fun earn(id: String, title: String, why: String) = shelf.save(give(shelf.load(), id, title, why, Time.todayDate().toEpochDay()))

    /** The day on which a prize opens. Weekly prizes open together on the next Sunday. */
    fun opens(p: Prize, weekly: Boolean): Long = if (!weekly) p.day else LocalDate.ofEpochDay(p.day).with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).toEpochDay()

    fun waiting(b: Book, today: Long) = b.prizes.filter { !it.seen && opens(it, b.weekly) <= today }

    /** A mistake that needed three weeks or more before its last repeat went well. */
    fun oldMistakes(all: List<Mistakes.Entry>) =
        all.filter { it.fixed && it.last.isNotEmpty() && it.day.isNotEmpty() }.filter { runCatching { LocalDate.parse(it.last).toEpochDay() - LocalDate.parse(it.day).toEpochDay() >= 21 }.getOrDefault(false) }

    /** Two groups of people with a different background, and both understood. */
    fun twoAudiences(talks: List<Talk>) = talks.filter { it.understood }.groupBy { it.topic.trim().lowercase() }.filterValues { l -> l.map { it.audience }.distinct().size >= 2 }.keys

    fun words(s: String) = s.split(Regex("\\s+")).count { it.any(Char::isLetter) }

    /** One new style for each link between two different subjects that has a real reason. */
    fun styles(links: List<Link>) = STYLES.take(1 + links.count { it.a != it.b && words(it.why) >= 8 })

    /** Skills that were hard first: a failed attempt or help, and an unaided one later. */
    fun onceHard(all: List<SkillBook.Entry>) = all.groupBy { it.topic }.filterValues { l -> l.sortedBy { it.date }.let { s -> s.indexOfFirst { !it.solo }.let { k -> k >= 0 && s.drop(k + 1).any { it.solo } } } }.keys.toList()

    /** Did the learner stop near the agreed time? */
    fun kept(stop: Int, now: Int) = stop >= 0 && now in stop - 10..stop + 5

    /** How each puzzle was made. It opens after the first win. */
    val MAKING =
        mapOf(
            "beam" to "The app starts with a solved board. It sends the light from the star back to the lamp, and then it turns the mirrors at random. For this reason, each board has an answer.",
            "bridge" to "Each joint must be in balance. The app writes two equations for each joint and solves all of them together. A part turns red when its force is more than its limit.",
            "gears" to "The app picks the gears first and then hides them. The number of gears decides the direction, and the first and last gear decide the speed. This is why the middle gears are the hard part.",
            "courier" to "Each leg is a pair of numbers: east and north. The way home is minus the sum. The app rounds the route only when it draws it.",
            "roads" to "The app removes each road one time and checks if every town is still connected. This is a real check for power grids and computer networks.",
            "tank" to "The delay of two days is the full trick. People correct too late, and then too much. The same thing occurs with a slow shower tap.",
            "event" to "The second part removes one plan that you really chose. A plan that has no spare time or money breaks.",
            "deal" to "Both sides have secret weights for each point. A trade is good when each side gives up what it values least.",
            "machine" to "The app counts how many tests a good search needs: half of the parts each time. Your result compares with this number.",
            "rule" to "Each secret rule also fits a simpler guess. You find the difference only when you test a number that you expect to fail.",
            "search" to "Seven questions can split 64 squares into single ones, because 2 × 2 × 2 × 2 × 2 × 2 is 64. One question is spare.",
            "witness" to "The app writes the true times first. Then it moves one clock and changes one statement. All other statements stay possible.",
            "vote" to "The four elections come from known examples where good rules disagree. No rule passes every check, and this was proven in 1951.",
            "method" to "The app also calculates what each wrong method gives. So it knows if you made a small slip or used a wrong idea.",
            "range" to "The pointer is never on a line. An honest range is about one mark wide, because this is what a person can see.",
            "proof" to "The app stores which step needs which other step. It accepts each order that respects these links, not only one.",
        )
}
