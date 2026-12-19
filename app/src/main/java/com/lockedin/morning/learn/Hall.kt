package com.lockedin.morning.learn

/** Exam hall mode: the announcements and the wall clock. No Android here, so that tests can check it. */
object Hall {
    const val MIN_MINUTES = 10
    const val MAX_MINUTES = 240
    val LENGTHS = listOf(30, 60, 90, 120, 180)
    val READING = listOf(0, 5, 10, 15)

    /** An announcement, [atSec] seconds after the start. */
    data class Cue(val atSec: Int, val text: String)

    /** The announcements of a paper, in the order of time. Two at the same second become one. */
    fun cues(writeSec: Int, readSec: Int): List<Cue> {
        val l = mutableListOf<Cue>()
        if (readSec > 0) l += Cue(readSec, "You may start.")
        if (writeSec >= 20 * 60) l += Cue(readSec + writeSec / 2, "Halfway.")
        if (writeSec > 30 * 60) l += Cue(readSec + writeSec - 30 * 60, "30 minutes left.")
        if (writeSec > 10 * 60) l += Cue(readSec + writeSec - 5 * 60, "5 minutes left.")
        return l.groupBy { it.atSec }.map { (t, c) -> Cue(t, c.joinToString(" ") { it.text }) }.sortedBy { it.atSec }
    }

    /** How many announcements are due. */
    fun said(cues: List<Cue>, elapsedSec: Int) = cues.count { it.atSec <= elapsedSec }

    /** Seconds until the next announcement, or null when no more come. */
    fun nextIn(cues: List<Cue>, elapsedSec: Int): Int? = cues.firstOrNull { it.atSec > elapsedSec }?.let { it.atSec - elapsedSec }

    fun reading(elapsedSec: Int, readSec: Int) = elapsedSec < readSec

    /** The words on the screen now. */
    fun notice(cues: List<Cue>, elapsedSec: Int, readSec: Int): String = when {
        reading(elapsedSec, readSec) -> "Reading time. Do not write."
        else -> cues.lastOrNull { it.atSec <= elapsedSec }?.text ?: "You may start."
    }

    /** Degrees from 12 o'clock, clockwise, for a time in seconds of the day. */
    fun hourAngle(daySec: Int) = (daySec % 43_200) / 120f
    fun minuteAngle(daySec: Int) = (daySec % 3600) / 10f
    fun secondAngle(daySec: Int) = (daySec % 60) * 6f
}
