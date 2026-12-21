package com.lockedin.morning.learn

import java.time.LocalDate
import kotlin.math.roundToInt

/** The logic of the "Calm and body" tools in the Toolbox. No Android here. */

/** A clock text like "9:05" from seconds. */
fun mmss(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

object Breathing {
    enum class Kind { In, Hold, Out }
    class Phase(val kind: Kind, val secs: Int) {
        val word get() = when (kind) { Kind.In -> "Breathe in"; Kind.Hold -> "Hold"; Kind.Out -> "Breathe out" }
    }
    class Pattern(val name: String, val phases: List<Phase>) {
        val cycle get() = phases.sumOf { it.secs }
    }
    /** Where the pacer is: the phase, the seconds into it, the finished rounds and the circle size from 0 to 1. */
    class At(val phase: Int, val into: Double, val rounds: Int, val level: Double)

    val PATTERNS = listOf(
        Pattern("Box 4-4-4-4", listOf(Phase(Kind.In, 4), Phase(Kind.Hold, 4), Phase(Kind.Out, 4), Phase(Kind.Hold, 4))),
        Pattern("4-7-8", listOf(Phase(Kind.In, 4), Phase(Kind.Hold, 7), Phase(Kind.Out, 8))),
        Pattern("Calm 5-5", listOf(Phase(Kind.In, 5), Phase(Kind.Out, 5))),
    )

    fun at(p: Pattern, elapsed: Double): At {
        val t = elapsed.coerceAtLeast(0.0)
        val cycle = p.cycle.toDouble()
        val rounds = (t / cycle).toInt()
        var left = t - rounds * cycle
        for ((i, ph) in p.phases.withIndex()) {
            if (left < ph.secs || i == p.phases.lastIndex) {
                val into = left.coerceAtMost(ph.secs.toDouble())
                return At(i, into, rounds, level(p, i, into))
            }
            left -= ph.secs
        }
        return At(0, 0.0, rounds, 0.0)
    }

    /** A hold keeps the size of the breath before it. */
    private fun level(p: Pattern, i: Int, into: Double): Double {
        val ph = p.phases[i]
        return when (ph.kind) {
            Kind.In -> into / ph.secs
            Kind.Out -> 1 - into / ph.secs
            Kind.Hold -> {
                var j = i
                repeat(p.phases.size) { if (p.phases[j].kind == Kind.Hold) j = (j - 1 + p.phases.size) % p.phases.size }
                if (p.phases[j].kind == Kind.In) 1.0 else 0.0
            }
        }
    }
}

object Grounding {
    class Step(val count: Int, val sense: String, val hint: String)
    val STEPS = listOf(
        Step(5, "see", "Look around. Name 5 things that you can see."),
        Step(4, "hear or feel", "Listen. Name 4 things that you can hear or feel."),
        Step(3, "touch", "Reach out. Touch 3 things and notice how they feel."),
        Step(2, "smell", "Breathe in. Find 2 things that you can smell."),
        Step(1, "taste", "Notice 1 taste in your mouth. Or name a taste you like."),
    )
}

object Relax {
    class Step(val part: String, val tense: Boolean, val secs: Int) {
        val word get() = if (tense) "Tense" else "Release"
    }
    const val TENSE = 5
    const val RELEASE = 10
    val PARTS = listOf("Hands", "Arms", "Shoulders", "Face", "Chest", "Stomach", "Legs", "Feet")
    val HOW = mapOf(
        "Hands" to "Make a fist.", "Arms" to "Bend your arms and tighten them.", "Shoulders" to "Lift your shoulders to your ears.",
        "Face" to "Scrunch your face.", "Chest" to "Take a breath and hold it softly.", "Stomach" to "Tighten your stomach.",
        "Legs" to "Press your legs together.", "Feet" to "Curl your toes.",
    )
    /** Each part: tense, then release. */
    val STEPS: List<Step> = PARTS.flatMap { listOf(Step(it, true, TENSE), Step(it, false, RELEASE)) }
    val TOTAL get() = STEPS.sumOf { it.secs }
}

object Mood {
    const val DAYS = 120
    val NAMES = listOf("Awful", "Low", "Okay", "Good", "Great")

    /** "2026-12-20:4,2026-12-21:2". A bad part is skipped. */
    fun parse(text: String): Map<LocalDate, Int> = text.split(",").mapNotNull { part ->
        val bits = part.trim().split(":")
        val day = bits.getOrNull(0)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val n = bits.getOrNull(1)?.toIntOrNull()
        if (bits.size == 2 && day != null && n != null && n in 1..5) day to n else null
    }.toMap()

    /** The last [DAYS] days only, oldest first. */
    fun format(log: Map<LocalDate, Int>): String =
        log.entries.sortedBy { it.key }.takeLast(DAYS).joinToString(",") { "${it.key}:${it.value}" }

    fun set(log: Map<LocalDate, Int>, day: LocalDate, mood: Int): Map<LocalDate, Int> =
        if (mood in 1..5) log + (day to mood) else log

    /** The last [n] days up to [today], oldest first. Null for a day with no mood. */
    fun lastDays(log: Map<LocalDate, Int>, today: LocalDate, n: Int = 14): List<Int?> =
        (n - 1 downTo 0).map { log[today.minusDays(it.toLong())] }

    /** How many times each mood 1 to 5 was logged (index 0 is mood 1). */
    fun counts(log: Map<LocalDate, Int>): List<Int> = (1..5).map { m -> log.values.count { it == m } }
}

object SleepCalc {
    const val CYCLE = 90
    const val SETTLE = 15
    class Option(val cycles: Int, val minute: Int) {
        val hours get() = cycles * CYCLE / 60.0
    }
    private fun wrap(m: Int) = ((m % 1440) + 1440) % 1440

    /** Bedtimes for a wake time (minutes after midnight): 6 cycles, then 5. */
    fun bedtimes(wake: Int): List<Option> = listOf(6, 5).map { Option(it, wrap(wake - it * CYCLE - SETTLE)) }

    /** Wake times for a bedtime: 5 cycles, then 6. */
    fun wakeTimes(bed: Int): List<Option> = listOf(5, 6).map { Option(it, wrap(bed + SETTLE + it * CYCLE)) }
}

object Tempo {
    const val KEEP = 8
    const val IDLE_MS = 3000L

    /** The taps (times in ms) after a new tap. After 3 s idle, a new tap starts again. Only the last 8 stay. */
    fun add(taps: List<Long>, now: Long): List<Long> {
        val base = if (taps.isNotEmpty() && now - taps.last() > IDLE_MS) emptyList() else taps
        return (base + now).takeLast(KEEP)
    }

    /** Beats a minute from the average gap of the taps. Null with fewer than 2 taps. */
    fun bpm(taps: List<Long>): Int? {
        if (taps.size < 2) return null
        val gap = (taps.last() - taps.first()).toDouble() / (taps.size - 1)
        if (gap <= 0) return null
        return (60000.0 / gap).roundToInt()
    }

    fun name(bpm: Int): String = when {
        bpm < 40 -> "Grave"
        bpm < 60 -> "Largo"
        bpm < 66 -> "Larghetto"
        bpm < 76 -> "Adagio"
        bpm < 108 -> "Andante"
        bpm < 120 -> "Moderato"
        bpm < 156 -> "Allegro"
        bpm < 176 -> "Vivace"
        bpm < 200 -> "Presto"
        else -> "Prestissimo"
    }
}

object Caffeine {
    const val DEFAULT_HOURS = 8
    class Drink(val name: String, val mg: Int)
    val DRINKS = listOf(
        Drink("Coffee, 1 cup", 95), Drink("Espresso, 1 shot", 63), Drink("Tea, 1 cup", 47),
        Drink("Cola, 1 can", 34), Drink("Energy drink, 1 can", 80),
    )

    /** The time (minutes after midnight) to stop, [hours] before [bed]. */
    fun stopAt(bed: Int, hours: Int): Int = (((bed - hours * 60) % 1440) + 1440) % 1440
}

object WaterNeed {
    enum class Level(val label: String, val lowMl: Int, val highMl: Int) {
        Low("Low", 28, 33), Medium("Medium", 33, 38), High("High", 38, 44)
    }
    const val LB = 0.45359237
    const val CUP_ML = 250
    class Range(val lowL: Double, val highL: Double) {
        val lowCups get() = (lowL * 1000 / CUP_ML).roundToInt()
        val highCups get() = (highL * 1000 / CUP_ML).roundToInt()
    }

    fun kg(weight: Double, pounds: Boolean): Double = if (pounds) weight * LB else weight

    /** A rough range in litres a day. Null for a weight outside 20 to 300 kg. */
    fun range(kg: Double, level: Level): Range? {
        if (!kg.isFinite() || kg < 20 || kg > 300) return null
        return Range(kg * level.lowMl / 1000, kg * level.highMl / 1000)
    }
}

object Affirm {
    const val MAX_FAVS = 30

    /** The place of the sentence for [day]. [more] steps on for "Another one". */
    fun index(day: LocalDate, more: Int = 0): Int = Math.floorMod(Daily.index(day, LINES.size) + more, LINES.size)

    /** Add or take away a favourite. A full list does not take a new one. */
    fun toggle(favs: Set<Int>, i: Int): Set<Int> = when {
        i !in LINES.indices -> favs
        i in favs -> favs - i
        favs.size >= MAX_FAVS -> favs
        else -> favs + i
    }

    fun read(items: Set<String>): Set<Int> = items.mapNotNull { it.toIntOrNull() }.filter { it in LINES.indices }.toSet()

    val LINES = listOf(
        "You are doing enough for today.",
        "A small step still counts.",
        "You can rest and still be a good person.",
        "It is fine to ask for help.",
        "You have done hard things before.",
        "This feeling will change.",
        "You do not need to be perfect.",
        "Your best today can be small.",
        "You are allowed to take your time.",
        "One slow breath is a good start.",
        "You can say no and still be kind.",
        "Mistakes help you learn.",
        "You deserve the same kindness you give to others.",
        "You do not have to fix it all today.",
        "Good things can come slowly.",
        "You are more than your worst day.",
        "It is fine to feel what you feel.",
        "You can begin again at any time.",
        "Rest is part of the work.",
        "You are learning, and that takes time.",
        "Today you can choose one kind thing for yourself.",
        "Your pace is the right pace.",
        "You have people who care about you.",
        "A hard moment is not a hard life.",
        "You can do this one step at a time.",
        "Your feelings make sense.",
        "You are allowed to change your mind.",
        "Little habits add up.",
        "You do not have to know everything.",
        "You can be proud of how far you have come.",
        "Calm is a skill, and you can practise it.",
        "You are safe in this moment.",
        "It is fine to leave some things for tomorrow.",
        "You can listen to your body and rest.",
        "You make a difference to someone.",
        "Not every day has to be a great day.",
        "You can be gentle with yourself.",
        "Asking a question is a brave thing to do.",
        "You are allowed to have limits.",
        "Today is a fresh page.",
        "You can notice a worry and let it pass.",
        "You do not need to earn your rest.",
        "Your effort matters, even when nobody sees it.",
        "You can choose what to give your attention to.",
        "Slow progress is still progress.",
        "You can be both tired and strong.",
        "It is fine to need a break.",
        "You have a good mind, and you can trust it.",
        "Kind words to yourself are a good habit.",
        "You are allowed to enjoy small things.",
        "You can handle one thing at a time.",
        "A walk, a drink of water, a deep breath: these help.",
        "You do not have to compare yourself with anyone.",
        "You can learn from today and move on.",
        "You are allowed to be a work in progress.",
        "It is fine to feel proud of small wins.",
        "You can take a pause before you answer.",
        "You are worth the time you spend on yourself.",
        "Every day you try, you grow.",
        "You can be calm, even when things are busy.",
        "Your voice matters.",
        "You are doing better than you think.",
        "You can let go of what you cannot change.",
        "Today, you can be your own good friend.",
    )
}
