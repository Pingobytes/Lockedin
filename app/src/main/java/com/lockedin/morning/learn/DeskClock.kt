package com.lockedin.morning.learn

import com.lockedin.morning.core.Time
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/** The logic of the desk clock: the time in words, burn-in protection and the line under the clock. */
object DeskClock {
    val STYLES = listOf("tall" to "Tall", "round" to "Round", "words" to "Words")

    private val HOURS = listOf("twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven")
    private val PAST = listOf("five", "ten", "quarter", "twenty", "twenty-five", "half")

    /** The time, exact to 5 minutes (rounded down; the clock shows the other minutes as dots). */
    fun words(hour: Int, minute: Int): String {
        val step = minute / 5
        val next = step > 6
        val h = (hour + if (next) 1 else 0) % 24
        val name = when (h) { 0 -> "midnight"; 12 -> "noon"; else -> HOURS[h % 12] }
        return when {
            step == 0 -> if (h % 12 == 0) name else "$name o'clock"
            next -> "${PAST[11 - step]} to $name"
            else -> "${PAST[step - 1]} past $name"
        }
    }

    fun dots(minute: Int) = minute % 5

    /** How far the picture moves in this minute, as parts of the width and the height. Never more than 3%. */
    fun shift(minute: Long): Pair<Float, Float> =
        (0.03 * sin(2 * PI * (minute % 47) / 47)).toFloat() to (0.03 * sin(2 * PI * (minute % 31) / 31 + 1.0)).toFloat()

    fun night(hour: Int) = hour >= 22 || hour < 6

    /**
     * The one thing that comes next: a class today, else the nearest exam or homework of the next 2 weeks,
     * else the next class of the week. [now] = minutes after midnight.
     */
    fun next(today: LocalDate, now: Int, classes: List<Timetable.Lesson>, exams: List<Exams.Exam>, tasks: List<Homework.Task>,
             time: (Int) -> String = Time::hhmm): String? {
        fun on(d: LocalDate) = classes.filter { it.on(d.dayOfWeek.value - 1) }.sortedBy { it.start }
        on(today).firstOrNull { it.end > now }?.let { return if (it.start <= now) "${it.name} now, until ${time(it.end)}" else "${it.name} at ${time(it.start)}" }
        val exam = exams.filter { it.daysLeft(today) in 0..14 }.minByOrNull { it.daysLeft(today) }
        val task = tasks.filter { it.open && it.daysLeft(today) <= 14 }.minByOrNull { it.daysLeft(today) }
        if (exam != null && (task == null || exam.daysLeft(today) <= task.daysLeft(today).coerceAtLeast(0)))
            return "Exam: ${exam.title}, ${Exams.inDays(exam.daysLeft(today))}"
        if (task != null) {
            val n = task.daysLeft(today)
            return "Homework: ${task.title}, ${if (n < 0) "late" else "due ${Exams.inDays(n)}"}"
        }
        for (k in 1L..7L) {
            val day = today.plusDays(k)
            val c = on(day).firstOrNull() ?: continue
            val name = if (k == 1L) "tomorrow" else "on " + day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            return "${c.name} $name at ${time(c.start)}"
        }
        return null
    }
}
