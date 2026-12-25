package com.lockedin.morning.learn

import com.lockedin.morning.core.Time
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A roster can narrow an existing lesson window. It cannot turn on a lock. */
internal object MorningRoster {
    @Serializable
    data class Routine(val name: String, val from: Int, val until: Int, val first: String = "") {
        val valid
            get() = name.isNotBlank() && from in 0..1438 && until in (from + 1)..1439
    }

    @Serializable data class Busy(val day: String, val from: Int, val until: Int)

    @Serializable
    data class Plan(
        val anchor: String = "",
        val cycle: String = "",
        val a: Routine = Routine("Home A", 420, 510),
        val b: Routine = Routine("Home B", 390, 495),
        val busy: List<Busy> = emptyList(),
        val pins: Map<String, String> = emptyMap(),
        val reminders: Map<String, String> = emptyMap(),
        val handled: String = "",
        val lunch: String = "",
    ) {
        fun code(day: LocalDate): Char? {
            if (cycle.isEmpty()) return null
            val first = runCatching { LocalDate.parse(anchor) }.getOrNull() ?: return '-'
            if (day < first) return null
            val index = ((day.toEpochDay() - first.toEpochDay()) % cycle.length).toInt()
            return cycle[index]
        }

        fun routine(day: LocalDate) =
            when (code(day)) {
                'A' -> a
                'B' -> b
                else -> null
            }

        fun note(day: LocalDate) = reminders[day.toString()] ?: routine(day)?.first.orEmpty()

        fun remind(day: LocalDate, note: String) =
            copy(
                reminders =
                    if (note.isBlank()) reminders - day.toString()
                    else reminders + (day.toString() to note.trim())
            )

        fun pin(day: LocalDate, id: String) =
            copy(pins = if (id.isBlank()) pins - day.toString() else pins + (day.toString() to id))

        fun pinned(day: LocalDate) = pins[day.toString()].orEmpty()

        fun pending(day: LocalDate) = handled != day.toString() && note(day).isNotBlank()

        fun allows(day: LocalDate, minute: Int): Boolean {
            if (pending(day)) return false
            if (code(day) != null) {
                val rule = routine(day) ?: return false
                if (!rule.valid || minute !in rule.from until rule.until) return false
            }
            return busy.none { it.day == day.toString() && minute in it.from until it.until }
        }

        /**
         * First available interval, skipping overlapping events without adding their durations
         * twice.
         */
        fun nextWindow(day: LocalDate, earliest: Int, latest: Int): IntRange? {
            val profile = routine(day)
            if (code(day) != null && profile?.valid != true) return null
            var start = maxOf(earliest, profile?.from ?: 0)
            val end = minOf(latest, profile?.until ?: 1440)
            for (slot in busy.filter { it.day == day.toString() }.sortedBy { it.from }) {
                if (slot.until <= start) continue
                if (slot.from > start)
                    return if (start < end) start until minOf(end, slot.from) else null
                start = slot.until
            }
            return if (start < end) start until end else null
        }

        fun deadline(day: LocalDate, minute: Int, zone: ZoneId): Long? {
            val next =
                busy.filter { it.day == day.toString() && it.from > minute }.minOfOrNull { it.from }
            val end = listOfNotNull(next, routine(day)?.until).minOrNull() ?: return null
            return day.atTime(end / 60, end % 60).atZone(zone).toInstant().toEpochMilli()
        }

        fun selected(
            day: LocalDate,
            unavailable: Set<String>,
            remainingMs: Long,
            durationMs: Long,
        ): Boolean =
            pinned(day).isNotBlank() &&
                pinned(day) !in unavailable &&
                durationMs > 0 &&
                durationMs <= remainingMs
    }

    fun parse(raw: String) =
        if (raw.isBlank()) Plan()
        else
            runCatching { Json.decodeFromString(Plan.serializer(), raw) }
                .getOrElse { Plan(anchor = "invalid", cycle = "-") }

    fun encode(plan: Plan) = Json.encodeToString(Plan.serializer(), plan)

    private var cached: Pair<String, Plan>? = null

    @Synchronized
    fun load(): Plan {
        val raw = Workflows.local.getString("morningRoster", "").orEmpty()
        return cached?.takeIf { it.first == raw }?.second ?: parse(raw).also { cached = raw to it }
    }

    @Synchronized
    fun save(plan: Plan) {
        val today = Time.todayDate().toString()
        val fresh =
            plan.copy(
                busy = plan.busy.distinct().filter { it.day >= today },
                reminders = plan.reminders.filterKeys { it >= today },
                pins = plan.pins.filterKeys { it >= today },
            )
        val raw = encode(fresh)
        Workflows.local.edit().putString("morningRoster", raw).apply()
        cached = raw to fresh
    }

    @Synchronized
    fun consume(id: String) {
        val plan = load()
        val today = Time.todayDate()
        if (plan.pinned(today) == id) save(plan.pin(today, ""))
    }

    fun limit(existing: Long): Long {
        val until =
            load().deadline(Time.todayDate(), Time.minuteOfDay(), Time.zone()) ?: return existing
        return if (existing <= 0) until else minOf(existing, until)
    }
}
