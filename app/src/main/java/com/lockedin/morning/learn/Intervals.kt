package com.lockedin.morning.learn

/** An interval timer. The place in the plan comes from the time that passed, so a screen that is off loses nothing. */
object Intervals {
    /** A short count before the first round. */
    const val READY = 5

    /** [work] and [rest] are in seconds. */
    data class Plan(val work: Int, val rest: Int, val rounds: Int)

    val PRESETS = listOf("20 / 10" to Plan(20, 10, 8), "30 / 15" to Plan(30, 15, 8), "40 / 20" to Plan(40, 20, 6), "60 / 60" to Plan(60, 60, 5))
    val WORK = 5..600
    val REST = 0..600
    val ROUNDS = 1..50

    enum class Kind { Ready, Work, Rest, Done }

    /** [round] starts at 1. [leftMs] and [ofMs] are of this part. */
    data class At(val kind: Kind, val round: Int, val leftMs: Long, val ofMs: Long)

    fun clean(p: Plan) = Plan(p.work.coerceIn(WORK.first, WORK.last), p.rest.coerceIn(REST.first, REST.last), p.rounds.coerceIn(ROUNDS.first, ROUNDS.last))

    /** All of it, with the count before. There is no rest after the last round. */
    fun totalMs(p: Plan): Long = 1000L * (READY + p.rounds * p.work + (p.rounds - 1) * p.rest)

    fun at(p: Plan, elapsedMs: Long): At {
        var t = elapsedMs.coerceAtLeast(0)
        if (t < READY * 1000L) return At(Kind.Ready, 1, READY * 1000L - t, READY * 1000L)
        t -= READY * 1000L
        val work = p.work * 1000L
        val rest = p.rest * 1000L
        val i = t / (work + rest)
        val into = t % (work + rest)
        if (i >= p.rounds || (i == p.rounds - 1L && into >= work)) return At(Kind.Done, p.rounds, 0, 1)
        val round = i.toInt() + 1
        return if (into < work) At(Kind.Work, round, work - into, work) else At(Kind.Rest, round, work + rest - into, rest)
    }
}
