package com.lockedin.morning.learn

/** Match: pair 6 questions with 6 answers against the clock. It reads cards only, so it never changes when a card comes back. */
object Match {
    const val PAIRS = 6
    const val MAX_QUESTION = 70
    const val MAX_ANSWER = 40
    const val PENALTY_MS = 3000L

    data class Pair(val id: Long, val question: String, val answer: String)
    data class Tile(val id: Long, val question: Boolean, val text: String)

    private fun key(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")

    /** Short text on one line fits a tile. A question that points at its choices does not work without them. */
    fun fits(question: String, answer: String): Boolean {
        val q = question.trim()
        val a = answer.trim()
        if (q.isEmpty() || a.isEmpty() || q.length > MAX_QUESTION || a.length > MAX_ANSWER) return false
        if ('\n' in q || '\n' in a) return false
        val low = q.lowercase()
        return "which of" !in low && "the following" !in low
    }

    /** The cards that can play: short text, and no question or answer two times. */
    fun usable(cards: List<Pair>): List<Pair> =
        cards.filter { fits(it.question, it.answer) }.distinctBy { key(it.answer) }.distinctBy { key(it.question) }

    fun enough(cards: List<Pair>) = usable(cards).size >= PAIRS

    /** The pairs of one round, or null when there are not enough cards. */
    fun round(cards: List<Pair>, random: kotlin.random.Random = kotlin.random.Random.Default): List<Pair>? =
        usable(cards.shuffled(random)).takeIf { it.size >= PAIRS }?.take(PAIRS)

    /** 12 tiles, mixed. The same [seed] gives the same order. */
    fun tiles(pairs: List<Pair>, seed: Int): List<Tile> =
        pairs.flatMap { listOf(Tile(it.id, true, it.question.trim()), Tile(it.id, false, it.answer.trim())) }.shuffled(kotlin.random.Random(seed))

    fun isPair(a: Tile, b: Tile) = a.id == b.id && a.question != b.question

    /** 0 means that there is no best time yet. A lower time is better. */
    fun isNewBest(old: Long, time: Long) = time > 0 && (old <= 0 || time < old)
    fun best(old: Long, time: Long) = if (isNewBest(old, time)) time else old

    /** "0:42.3" */
    fun clock(ms: Long): String {
        val t = ms.coerceAtLeast(0) / 100
        return "${t / 600}:${(t / 10 % 60).toString().padStart(2, '0')}.${t % 10}"
    }
}
