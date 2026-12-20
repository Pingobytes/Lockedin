package com.lockedin.morning.learn

/** When the notices of the Life features may come. Each one is off until you turn it on. */
object Life {
    /** The evening notice of the bag can be at a time in this range. The worker runs once an hour. */
    val BAG_TIMES = (16 * 60)..(23 * 60)

    /**
     * A notice may go out now: it is on, none went today, no lock holds the phone, and the time of day fits.
     * [minute] is the minute of the day.
     */
    fun may(on: Boolean, sentDay: String, today: String, locked: Boolean, minute: Int, from: Int = 9 * 60, until: Int = 21 * 60) =
        on && sentDay != today && !locked && minute in from until until
}
