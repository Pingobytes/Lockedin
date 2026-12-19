package com.lockedin.morning.learn

import java.time.LocalDate

/**
 * Sleep check: your own 1 to 5 answers from the daily check-in. A day holds the answer for the night before it.
 * This is not a measurement and not medical advice.
 */
object Sleep {
    const val NIGHTS = 14
    const val RECENT = 5
    const val POOR = 3.0
    const val EXAM_DAYS = 7
    /** Time to fall asleep. */
    const val SETTLE = 15
    private const val DEFAULT_WAKE = 7 * 60

    /** [score] = 1 to 5, or 0 without an answer. */
    data class Night(val day: LocalDate, val score: Int)

    /** The last [n] nights, oldest first. [scores] is day ("yyyy-MM-dd") to 1..5. */
    fun nights(scores: Map<String, Int>, today: LocalDate, n: Int = NIGHTS): List<Night> =
        (n - 1 downTo 0).map { today.minusDays(it.toLong()) }.map { d -> Night(d, scores[d.toString()]?.takeIf { it in 1..5 } ?: 0) }

    fun average(nights: List<Night>): Double? = nights.filter { it.score > 0 }.map { it.score }.takeIf { it.isNotEmpty() }?.average()

    /** At least 2 answers in the last [RECENT] nights, and their average is below [POOR]. */
    fun poor(nights: List<Night>): Boolean {
        val l = nights.takeLast(RECENT).filter { it.score > 0 }
        return l.size >= 2 && l.map { it.score }.average() < POOR
    }

    fun warn(examInDays: Int?, nights: List<Night>) = examInDays != null && examInDays in 0..EXAM_DAYS && poor(nights)

    fun line(nights: List<Night>): String {
        val n = nights.count { it.score > 0 }
        val avg = average(nights)
        return when {
            avg == null -> "No answers yet. Tell the app how you slept."
            n < 3 -> "Too few nights to see a pattern. Answer for a few more days."
            poor(nights) -> "Your last nights were poor. Try an earlier night today."
            avg < POOR -> "Many nights were poor, but the last ones were better."
            avg < 4 -> "Your sleep was okay. A regular bedtime can help."
            else -> "You slept well. Keep the same bedtime."
        }
    }

    enum class From(val label: String) { ALARM("your next alarm"), OWN("the wake time you set"), NIGHT("the end of your night lock"), USUAL("a usual wake time") }

    /** The wake time in minutes of the day. An alarm counts only from 3:00 to 12:00, so a nap alarm does not count. */
    fun wake(alarmMin: Int?, own: Int, nightLock: Boolean, nightUntil: Int): Pair<Int, From> = when {
        alarmMin != null && alarmMin in 3 * 60..12 * 60 -> alarmMin to From.ALARM
        own >= 0 -> own to From.OWN
        nightLock -> nightUntil to From.NIGHT
        else -> DEFAULT_WAKE to From.USUAL
    }

    fun bedtime(wakeMin: Int, hours: Int): Int = Math.floorMod(wakeMin - hours * 60 - SETTLE, 1440)
}
