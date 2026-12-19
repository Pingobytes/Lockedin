package com.lockedin.morning.learn

/**
 * Walk and recall: Read aloud, where you mark each answer "Got it" or "Missed".
 * A missed card comes again later in the same walk. None of this changes the review plan.
 */
object Walk {
    /** The time to press a button after the answer. Without a press, the walk goes on. */
    const val WAIT_MS = 6000L
    /** A missed card comes back after this many other cards. */
    const val GAP = 3
    /** The most times that one card is asked in one walk. */
    const val MAX_ASKS = 3

    data class Step<T>(val queue: List<T>, val marks: Map<Int, Boolean>)
    data class Count(val cards: Int, val first: Int, val later: Int, val missed: Int, val unmarked: Int)

    /** Marks the card at [pos]. A second mark for the same place does nothing. */
    fun <T> mark(queue: List<T>, marks: Map<Int, Boolean>, pos: Int, got: Boolean): Step<T> {
        if (pos !in queue.indices || pos in marks) return Step(queue, marks)
        val card = queue[pos]
        val again = !got && queue.take(pos + 1).count { it == card } < MAX_ASKS
        val next = if (again) queue.toMutableList().apply { add(minOf(pos + 1 + GAP, size), card) } else queue
        // Later places move up by one, but they have no marks yet: you mark in order.
        return Step(next, marks + (pos to got))
    }

    fun <T> count(queue: List<T>, marks: Map<Int, Boolean>): Count {
        val byCard = queue.indices.groupBy { queue[it] }.values.map { places -> places.sorted().mapNotNull { marks[it] } }
        return Count(
            cards = byCard.size,
            first = byCard.count { it.isNotEmpty() && it.all { got -> got } },
            later = byCard.count { false in it && true in it },
            missed = byCard.count { it.isNotEmpty() && true !in it },
            unmarked = byCard.count { it.isEmpty() },
        )
    }
}
