package com.lockedin.morning.learn

/** The clock of a card duel that you stopped. It goes on from there when you play the same cards again. */
object DuelClock {
    /** The same cards give the same key, in any order. */
    fun key(cards: List<Duel.Q>): String = "cards:${cards.size}:" + cards.map { it.q + "\u0000" + it.a }.sorted().hashCode()
    fun key(duelId: Long): String = "duel:$duelId"

    /** The time never goes back. */
    fun resume(now: Long, saved: Long): Long = maxOf(now, saved, 0L).coerceAtMost(Duel.MAX_MS)
}
