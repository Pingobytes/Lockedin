package com.lockedin.morning.guard

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Dates are local epoch days. A missing day has no denominator and cannot imply zero use. */
@Serializable
internal data class GateStudy(
    val id: Long,
    val first: Long,
    val outcome: Outcome,
    val usageAccess: Boolean,
    val days: Map<Long, Day> = emptyMap(),
    val followUp: Long? = null,
    val retained: Boolean = false,
) {
    @Serializable
    enum class Outcome {
        LEAVE,
        MINUTES,
    }

    @Serializable
    data class Count(val total: Int = 0, val left: Int = 0, val seconds: Long = 0) {
        fun record(request: Int) =
            Count(total + 1, left + (if (request == 0) 1 else 0), seconds + request)

        operator fun plus(other: Count) =
            Count(total + other.total, left + other.left, seconds + other.seconds)

        fun score(outcome: Outcome): Double? {
            if (total == 0) return null
            return when (outcome) {
                Outcome.LEAVE -> 100.0 * left / total
                Outcome.MINUTES -> seconds / 60.0 / total
            }
        }
    }

    @Serializable
    data class Day(
        val early: Count = Count(),
        val middle: Count = Count(),
        val late: Count = Count(),
        val changed: Boolean = false,
        val exclude: Boolean = false,
        val note: String = "",
    ) {
        val all
            get() = early + middle + late

        val comparable
            get() = all.total > 0 && !changed && !exclude

        fun add(seconds: Int) =
            when (all.total) {
                in 0..2 -> copy(early = early.record(seconds))
                in 3..5 -> copy(middle = middle.record(seconds))
                else -> copy(late = late.record(seconds))
            }
    }

    val after
        get() = first + 14

    fun running(date: Long) = date in first until after

    fun extra(date: Long) =
        if (running(date)) (date - first) % 2L == 1L
        else date >= after && (retained || (followUp != null && date < followUp))

    fun day(date: Long) = days[date] ?: Day()

    private fun put(date: Long, value: Day) =
        if (!running(date)) this else copy(days = days + (date to value))

    fun note(date: Long, value: String, exclude: Boolean) =
        put(date, day(date).copy(note = value.trim().take(240), exclude = exclude))

    fun check(date: Long, permission: Boolean, connected: Boolean): GateStudy =
        if (permission == usageAccess && connected) this
        else put(date, day(date).copy(changed = true))

    fun record(date: Long, request: Int): GateStudy =
        if (!running(date) || request !in 0..86400) this else put(date, day(date).add(request))

    /** Equal weight per weekday, even if a single day had many more prompts. */
    data class Comparison(val pairs: Int, val usual: Double?, val extra: Double?)

    fun compare(today: Long): Comparison {
        val values =
            (first until first + 7).mapNotNull { date ->
                if (date + 7 >= today) return@mapNotNull null
                val a = day(date)
                val b = day(date + 7)
                if (!a.comparable || !b.comparable) return@mapNotNull null
                val x = a.all.score(outcome) ?: return@mapNotNull null
                val y = b.all.score(outcome) ?: return@mapNotNull null
                if (extra(date)) y to x else x to y
            }
        if (values.size < 3) return Comparison(values.size, null, null)
        return Comparison(
            values.size,
            values.map { it.first }.average(),
            values.map { it.second }.average(),
        )
    }

    fun groups(): List<Count> {
        val data = days.filter { (date, row) -> running(date) && row.comparable }.values
        return listOf(
            data.fold(Count()) { n, d -> n + d.early },
            data.fold(Count()) { n, d -> n + d.middle },
            data.fold(Count()) { n, d -> n + d.late },
        )
    }

    fun tryCue(today: Long): GateStudy =
        if (today < after || compare(today).pairs < 3 || retained || followUp != null) this
        else copy(followUp = today + 7)

    fun keep(today: Long) =
        if (followUp != null && today >= followUp) copy(retained = true, followUp = null) else this

    fun undo() = copy(followUp = null, retained = false)

    fun encode() = codec.encodeToString(serializer(), this)

    companion object {
        const val CUE = "What will tell you it’s time to leave?"
        private val codec = Json { ignoreUnknownKeys = true }

        fun read(raw: String?) =
            raw?.let { runCatching { codec.decodeFromString(serializer(), it) }.getOrNull() }
    }
}
