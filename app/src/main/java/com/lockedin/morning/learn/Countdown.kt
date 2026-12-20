package com.lockedin.morning.learn

import java.time.LocalDate

/** What the countdown wallpaper shows, and when it needs a new picture. */
object Countdown {
    val LOOKS = listOf("Dawn", "Night", "Paper")

    /** The next exam, and the one or two after it. */
    fun pick(exams: List<Exams.Exam>, today: LocalDate): List<Exams.Exam> =
        exams.filter { !it.past(today) }.sortedBy { it.date }.take(3)

    /** The big words: "12" and "days until", or "Today" and "is the day for". */
    fun headline(days: Int): Pair<String, String> = when (days) {
        0 -> "Today" to "is the day for"
        1 -> "1" to "day until"
        else -> "$days" to "days until"
    }

    /** With the daily switch on, one new picture each day. */
    fun due(daily: Boolean, lastDay: String, today: String) = daily && lastDay != today
}
