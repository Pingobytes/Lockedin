package com.lockedin.morning.learn

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A voluntary study timer. It never starts a gate, awards XP or pauses another timer. */
internal object WorkBlock {
    const val MIN = 60000L

    @Serializable
    data class Task(
        val goal: String,
        val stop: String,
        val kind: String,
        val setting: String,
        val minutes: Int,
        val reserve: Int = 0,
        val hideClock: Boolean = false,
        val keyboard: Boolean = false,
        val minimumMinutes: Int = 0,
    ) {
        val timed
            get() = minutes > 0

        fun begin(now: Long) = Run(this, now)
    }

    @Serializable
    data class Run(
        val task: Task,
        val start: Long,
        val banked: Long = 0L,
        val paused: Boolean = false,
        val steps: List<String> = emptyList(),
        val round: Int = 1,
        val stepBase: Int = 0,
        val extra: Int = 0,
        val checked: Boolean = false,
        val notes: String = "",
        val settled: Long = 0L,
    ) {
        val length
            get() = (task.minutes + extra) * MIN

        fun elapsed(now: Long): Long {
            val raw = banked + if (paused) 0L else (now - start).coerceAtLeast(0)
            return if (task.timed) raw.coerceAtMost(length) else raw
        }

        fun total(now: Long) = settled + elapsed(now)

        fun left(now: Long) = (length - elapsed(now)).coerceAtLeast(0)

        fun finished(now: Long) = task.timed && left(now) == 0L

        fun closing(now: Long) = task.timed && left(now) in 1..MIN

        fun check(now: Long) =
            task.timed &&
                !paused &&
                !checked &&
                steps.size == stepBase &&
                elapsed(now) >= length / 2 &&
                left(now) > MIN

        fun pause(now: Long) = if (paused) this else copy(paused = true, banked = elapsed(now))

        fun resume(now: Long) = if (!paused) this else copy(paused = false, start = now)

        fun log(text: String) =
            if (text.isBlank() || steps.size >= 80) this
            else copy(steps = steps + text.trim().take(200))

        // Leave room for the final deliverable even after all 80 progress slots are full.
        fun withOutput(text: String) =
            if (text.isBlank() || steps.size > 80) this
            else copy(steps = steps + text.trim().take(200))

        fun restart(now: Long) =
            copy(
                start = now,
                settled = total(now),
                banked = 0,
                paused = false,
                round = round + 1,
                stepBase = steps.size,
                extra = 0,
                checked = false,
            )

        fun extend(now: Long, freeUntil: Long): Run {
            if (
                !task.timed ||
                    paused ||
                    extra > 0 ||
                    left(now) == 0L ||
                    now + left(now) + 5 * MIN > freeUntil
            )
                return this
            return copy(extra = 5)
        }

        fun result(now: Long, rating: Int?, worked: String) =
            Result(
                task,
                now,
                total(now),
                steps,
                notes,
                worked.trim(),
                rating?.takeIf { it in 1..5 },
                round,
            )
    }

    @Serializable
    data class Result(
        val task: Task,
        val end: Long,
        val duration: Long,
        val steps: List<String>,
        val notes: String,
        val worked: String,
        val rating: Int?,
        val rounds: Int,
    )

    @Serializable
    data class Journal(
        val active: Run? = null,
        val archive: List<Result> = emptyList(),
        val restUntil: Long = 0L,
        val minimum: Map<String, Int> = emptyMap(),
    ) {
        fun begin(task: Task, now: Long, min: Int): Journal {
            if (
                active != null ||
                    now < restUntil ||
                    task.goal.isBlank() ||
                    task.stop.isBlank() ||
                    min !in 1..180 ||
                    task.minutes !in 0..180 ||
                    task.timed && task.minutes < min
            )
                return this
            return copy(
                active = task.copy(minimumMinutes = min).begin(now),
                minimum = minimum + (task.kind to min),
                restUntil = 0,
            )
        }

        fun end(now: Long, rating: Int?, worked: String): Journal {
            val run = active ?: return this
            val result = run.result(now, rating, worked)
            return copy(
                active = null,
                archive = (listOf(result) + archive).take(40),
                restUntil = now + run.task.reserve.coerceIn(0, 60) * MIN,
            )
        }

        fun ratings() =
            archive
                .filter { it.rating != null }
                .groupBy { it.task.setting }
                .mapValues { (_, data) -> data.size to data.mapNotNull { it.rating }.average() }
    }

    private val codec = Json { ignoreUnknownKeys = true }

    fun encode(journal: Journal) = codec.encodeToString(Journal.serializer(), journal)

    fun read(raw: String): Journal? =
        if (raw.isBlank()) Journal()
        else runCatching { codec.decodeFromString(Journal.serializer(), raw) }.getOrNull()

    /** Half-open intervals. A meeting at the extended finish time is allowed. */
    fun freeUntil(now: Long, slots: List<Pair<Long, Long>>): Long =
        slots
            .filter { it.second > now && it.second > it.first }
            .minOfOrNull { it.first.coerceAtLeast(now) } ?: Long.MAX_VALUE
}
