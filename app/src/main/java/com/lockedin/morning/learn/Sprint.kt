package com.lockedin.morning.learn

/** Sprint: 60 seconds of your own cards. It is for fun and speed, so it never changes when a card comes back. */
object Sprint {
    const val SECONDS = 60
    const val MIN_CARDS = 5
    /** More than anybody can answer in one round. */
    const val MAX_CARDS = 80

    fun enough(cards: Int) = cards >= MIN_CARDS

    /** The cards of one round, in a random order. Each card comes once. */
    fun deck(ids: List<Long>, random: kotlin.random.Random = kotlin.random.Random.Default): List<Long> = ids.distinct().shuffled(random).take(MAX_CARDS)

    fun tick(leftMs: Long, passedMs: Long): Long = (leftMs - passedMs.coerceAtLeast(0)).coerceAtLeast(0)
    fun seconds(leftMs: Long): Int = ((leftMs + 999) / 1000).toInt()
    fun best(old: Int, score: Int) = maxOf(old, score)
    fun isNewBest(old: Int, score: Int) = score > old
}
