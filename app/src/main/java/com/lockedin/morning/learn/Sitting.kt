package com.lockedin.morning.learn

/** Sitting break: a notice after a long time of screen use with no break. The accessibility service counts it. */
object Sitting {
    val MINUTES = listOf(30, 45, 60, 90)
    /** The screen off (or locked) for this long is a break. */
    const val BREAK_MS = 5 * 60_000L

    /** [since]: when this stretch of use began. [lastOn]: the last time the screen was on. 0 = not yet. */
    data class Use(val since: Long = 0, val lastOn: Long = 0)

    /** Call this while the screen is on. [now] is a clock that also runs while the phone sleeps. */
    fun on(u: Use, now: Long): Use = if (u.lastOn == 0L || now - u.lastOn >= BREAK_MS) Use(now, now) else u.copy(lastOn = now)

    fun due(u: Use, minutes: Int): Boolean = u.since > 0 && u.lastOn - u.since >= minutes * 60_000L
}
