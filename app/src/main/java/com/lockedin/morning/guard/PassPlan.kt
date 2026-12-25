package com.lockedin.morning.guard

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Rules for discretionary visits. No content, contacts or browser history are inputs. */
internal object PassPlan {
    @Serializable
    data class Prompt(
        val question: String = "",
        val reminder: String = "",
        val archived: Boolean = false,
    )

    @Serializable
    data class Config(
        val prompts: Map<String, Prompt> = emptyMap(),
        val secondThought: Boolean = false,
        val endOnFocus: Boolean = false,
        val notify: Boolean = false,
        val keepHistory: Boolean = false,
        val later: Map<String, List<String>> = emptyMap(),
    ) {
        fun prompt(key: String) = prompts[key] ?: Prompt()

        fun defer(key: String, task: String): Config {
            val clean = task.trim().take(120)
            val entries = later[key].orEmpty()
            if (clean.isBlank() || clean in entries || entries.size >= 10) return this
            return copy(later = later + (key to (entries + clean)))
        }

        fun remove(key: String, task: String): Config {
            val rest = later[key].orEmpty() - task
            return copy(later = if (rest.isEmpty()) later - key else later + (key to rest))
        }
    }

    @Serializable
    data class Window(
        val kind: String,
        val keys: Set<String>,
        val start: Long,
        val end: Long,
        val title: String = "",
    ) {
        fun active(now: Long) = end > start && end - start <= DAY && now in start until end

        fun includes(key: String, now: Long) = key in keys && active(now)
    }

    @Serializable
    data class Access(
        val trip: String = "",
        val authentication: Window? = null,
        val catchUp: Window? = null,
        val event: Window? = null,
        val project: Window? = null,
    ) {
        fun focusException(key: String, now: Long) =
            key.isNotBlank() && (trip == key || authentication?.includes(key, now) == true)

        fun skipGate(key: String, now: Long) =
            focusException(key, now) ||
                catchUp?.includes(key, now) == true ||
                event?.includes(key, now) == true

        fun warning(now: Long): Window? =
            listOfNotNull(authentication, catchUp, event)
                .filter { it.active(now) }
                .minByOrNull { it.end }
    }

    /** A browser exception never exempts a separately gated website. */
    fun gate(app: String?, site: String?, now: Long, access: Access, config: Config): String? {
        if (app != null && !access.skipGate(app, now) && !config.prompt(app).archived) return app
        return site?.takeUnless { access.skipGate(it, now) || config.prompt(it).archived }
    }

    const val DAY = 86_400_000L

    fun window(
        kind: String,
        keys: Set<String>,
        day: LocalDate,
        from: String,
        to: String,
        zone: ZoneId,
        now: Long,
    ): Window? {
        if (keys.isEmpty() || keys.any { it.isBlank() }) return null
        val a = runCatching { LocalTime.parse(from) }.getOrNull() ?: return null
        val b = runCatching { LocalTime.parse(to) }.getOrNull() ?: return null
        if (b <= a) return null
        val first = day.atTime(a).atZone(zone)
        val last = day.atTime(b).atZone(zone)
        if (first.toLocalTime() != a || last.toLocalTime() != b) return null
        val start = first.toInstant().toEpochMilli()
        val end = last.toInstant().toEpochMilli()
        if (end <= now || end <= start || end - start > DAY) return null
        return Window(kind, keys, start, end)
    }

    @Serializable
    data class Record(
        val key: String,
        val purpose: String,
        val start: Long,
        val planned: Int,
        val used: Int,
        val result: String,
        val project: String = "",
        val label: Label = Label.NONE,
    ) {
        val unspent
            get() = (planned - used).coerceAtLeast(0)
    }

    data class Paused(val key: String, val purpose: String, val day: String, val seconds: Int) {
        fun resumeSeconds(request: String, today: String, bank: Int?): Int {
            if (request != key || today != day) return 0
            return minOf(seconds, bank ?: seconds).coerceAtLeast(0)
        }
    }

    /** Accumulate service samples only when the selected app or site was actually foreground. */
    class Meter(
        val start: Long,
        val end: Long,
        val key: String,
        var purpose: String,
        val project: String = "",
    ) {
        private var ms = 0L
        private var previous = start

        fun pause(now: Long, day: String): Paused? {
            if (now !in start until end || end - now < 1000) return null
            return Paused(key, purpose, day, ((end - now) / 1000).toInt())
        }

        fun sample(now: Long, delta: Long, visible: Boolean) {
            if (now <= previous) return
            val from = maxOf(previous, now - delta.coerceIn(0, 3000))
            if (visible) ms += (minOf(now, end) - from).coerceAtLeast(0)
            previous = now
        }

        fun record(result: String) =
            Record(
                key,
                purpose,
                start,
                ((end - start) / 1000).toInt().coerceAtLeast(0),
                (ms / 1000).toInt(),
                result,
                project,
            )
    }

    @Serializable
    enum class Label(val title: String) {
        NONE("Unlabelled"),
        NEED("Necessary"),
        CHOICE("Discretionary"),
        HABIT("Out of habit"),
    }

    @Serializable
    data class Review(val estimate: Int? = null, val event: String = "", val zero: Boolean = false)

    @Serializable
    data class Report(
        val history: List<Record> = emptyList(),
        val reopens: Map<String, Int> = emptyMap(),
        val reviews: Map<String, Review> = emptyMap(),
        val trimmed: Long? = null,
    ) {
        fun add(record: Record): Report {
            val all = listOf(record) + history
            return copy(
                history = all.take(60),
                trimmed = all.getOrNull(60)?.start?.let { maxOf(it, trimmed ?: it) } ?: trimmed,
            )
        }

        fun label(row: Record, value: Label): Report {
            val index = history.indexOf(row)
            if (index < 0) return this
            return copy(
                history = history.toMutableList().apply { set(index, row.copy(label = value)) }
            )
        }

        fun review(date: LocalDate, value: Review): Report {
            val cleaned =
                value.copy(
                    estimate = value.estimate?.coerceIn(0, 1440),
                    event = value.event.trim().take(100),
                )
            val next =
                if (cleaned == Review()) reviews - date.toString()
                else reviews + (date.toString() to cleaned)
            return copy(
                reviews =
                    next.toSortedMap(reverseOrder()).entries.take(14).associate { it.toPair() }
            )
        }

        fun reopened(key: String) = copy(reopens = reopens + (key to ((reopens[key] ?: 0) + 1)))
    }

    /** Ignore the launcher and the gate itself. Time out short loops automatically. */
    class Recent {
        private var left = emptyMap<String, Long>()
        private var sequence = emptyList<Pair<String, Long>>()

        fun leave(key: String, now: Long) {
            left = left.filterValues { now - it in 0..30000 } + (key to now)
        }

        fun opened(key: String, now: Long): Boolean {
            val back = left[key]?.let { now - it in 0..30000 } == true
            left = left - key
            sequence = sequence.filter { now - it.second in 0..90000 }
            if (sequence.lastOrNull()?.first != key)
                sequence = (sequence + (key to now)).takeLast(4)
            return back
        }

        fun loop(key: String, now: Long) =
            sequence.size == 4 &&
                now - sequence.first().second in 0..90000 &&
                sequence[3].first == key &&
                sequence[1].first == key &&
                sequence[0].first == sequence[2].first
    }

    fun forecast(bank: Int, minutes: Int) =
        (bank.toLong() - minutes.coerceAtLeast(0) * 60L).coerceAtLeast(0).toInt()

    private val json = Json { ignoreUnknownKeys = true }

    fun config(raw: String) =
        if (raw.isBlank()) Config()
        else runCatching { json.decodeFromString(Config.serializer(), raw) }.getOrDefault(Config())

    fun access(raw: String) =
        if (raw.isBlank()) Access()
        else runCatching { json.decodeFromString(Access.serializer(), raw) }.getOrDefault(Access())

    fun report(raw: String) =
        if (raw.isBlank()) Report()
        else runCatching { json.decodeFromString(Report.serializer(), raw) }.getOrDefault(Report())

    fun encode(c: Config) = json.encodeToString(Config.serializer(), c)

    fun encode(a: Access) = json.encodeToString(Access.serializer(), a)

    fun encode(r: Report) = json.encodeToString(Report.serializer(), r)
}
