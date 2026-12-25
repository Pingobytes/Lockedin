package com.lockedin.morning.learn.pair

import com.lockedin.morning.learn.kit.Shelf
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.serialization.Serializable

/** Work with one partner through text codes. Each code holds only what the learner chose to send. */
internal object Partner {
    /** [mine] and [yours]: two different tasks until the checkpoint. */
    @Serializable data class Meet(val id: String, val host: String, val question: String, val at: Long, val minutes: Int, val mine: String = "", val yours: String = "", val check: Long = 0)

    /** [state]: 0 planned, 1 happened, 2 did not happen, 3 moved. */
    @Serializable data class Plan(val meet: Meet, val own: Boolean, val state: Int = 0, val other: Int = 0)

    /** The answer about a session. It has no score, no duration and no reason. */
    @Serializable data class Word(val id: String, val happened: Boolean = false, val at: Long = 0)

    @Serializable data class HintAsk(val id: String, val problem: String, val tried: String, val level: Int, val from: String = "")

    @Serializable data class Hint(val id: String, val level: Int, val text: String)

    @Serializable data class Later(val text: String, val question: String, val who: String, val due: Long, val step: Int = 0)

    @Serializable data class Draft(val id: Long, val about: String, val parts: List<Part> = emptyList())

    @Serializable data class Part(val text: String, val share: Boolean = false)

    /** The key goes in the text code. The sound goes in a separate file. */
    @Serializable data class Voice(val id: String, val key: String, val about: String, val file: String = "", val mine: Boolean = true, val meDone: Boolean = false, val themDone: Boolean = false)

    @Serializable
    data class Book(
        val plans: List<Plan> = emptyList(),
        val asks: List<HintAsk> = emptyList(),
        val hints: List<Hint> = emptyList(),
        val later: List<Later> = emptyList(),
        val drafts: List<Draft> = emptyList(),
        val voices: List<Voice> = emptyList(),
        val gone: List<String> = emptyList(),
    )

    val shelf = Shelf("partner", Book.serializer()) { Book() }

    val LEVELS = listOf("A question back", "A direction", "The next step", "A full example")

    /** The same hour on the first later day that has no class in this time. [busy] gives class times in minutes. */
    fun nextSlot(from: LocalDateTime, minutes: Int, busy: (LocalDate) -> List<IntRange>, taken: List<LocalDateTime> = emptyList()): LocalDateTime? =
        (1L..14L).map { from.plusDays(it) }.firstOrNull { d ->
            val a = d.hour * 60 + d.minute
            busy(d.toLocalDate()).none { it.first < a + minutes && it.last > a } && taken.none { it.toLocalDate() == d.toLocalDate() && kotlin.math.abs(java.time.Duration.between(it, d).toMinutes()) < minutes }
        }

    /** A hint may not say more than the partner asked for. */
    fun fits(ask: HintAsk, h: Hint) = h.id == ask.id && h.level <= ask.level

    /** Days until the checks of something that a partner explained. */
    val STEPS = listOf(2, 7, 21)

    fun answered(l: Later, knew: Boolean, today: Long): Later? = if (!knew) l.copy(step = 0, due = today + STEPS[0]) else STEPS.getOrNull(l.step + 1)?.let { l.copy(step = l.step + 1, due = today + it) }

    /** Voice notes disappear when both people finished the exercise. */
    fun expired(v: Voice) = v.meDone && v.themDone

    /** Splits facts so that neither side can solve the task alone. */
    fun <T> halves(facts: List<T>, seed: Int): Pair<List<T>, List<T>> {
        val s = facts.indices.shuffled(kotlin.random.Random(seed))
        val a = s.filterIndexed { i, _ -> i % 2 == 0 }.sorted()
        return a.map { facts[it] } to facts.indices.filter { it !in a }.map { facts[it] }
    }

    /** "12:34", "1:02:03" or seconds. */
    fun seconds(s: String): Int? {
        val p = s.trim().split(':').map { it.toIntOrNull() ?: return null }
        if (p.isEmpty() || p.size > 3 || p.any { it < 0 } || p.drop(1).any { it > 59 }) return null
        return p.fold(0) { a, b -> a * 60 + b }
    }
}
