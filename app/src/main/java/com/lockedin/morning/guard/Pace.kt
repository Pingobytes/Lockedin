package com.lockedin.morning.guard

/**
 * How long the guard sleeps between two looks. It looks each second only while it counts or holds something. Otherwise an
 * event, a changed setting, a known end time or the next full minute wakes it. All rules of the day start on a full minute.
 */
internal object Pace {
    const val LIVE = 1_000L
    /** The screen is on, and there is nothing to count or to block. */
    const val CALM = 15_000L
    /** The screen is off or locked. */
    const val DARK = 10_000L
    /** After each event, and after a lock ends, the guard looks each second for this long. */
    const val SETTLE = 6_000L
    private const val LATE = 20L

    /** [ends] = the times at which a rule starts or ends. Times in the past do not count. */
    fun wait(now: Long, live: Boolean, on: Boolean, ends: List<Long>): Long {
        if (live) return LIVE
        val minute = 60_000L - Math.floorMod(now, 60_000L)
        val end = ends.filter { it > now }.minOfOrNull { it - now } ?: Long.MAX_VALUE
        return minOf(minOf(minute, end) + LATE, if (on) CALM else DARK)
    }

    /** Seconds since the last look. After a long sleep of the phone, only the planned wait counts. */
    fun passed(ms: Long, planned: Long): Double = ms.coerceIn(0L, maxOf(3_000L, planned + 2_000L)) / 1000.0
}
