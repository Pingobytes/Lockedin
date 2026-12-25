package com.lockedin.morning.learn

import java.time.LocalDate

internal object Reasoning {
    fun firstError(expected: List<String>, observed: List<String>): Int? =
        (0 until maxOf(expected.size, observed.size)).firstOrNull {
            expected.getOrNull(it)?.trim() != observed.getOrNull(it)?.trim()
        }

    fun unitMismatch(text: String): Int? {
        val units =
            mapOf(
                "s" to "time",
                "min" to "time",
                "h" to "time",
                "kg" to "mass",
                "g" to "mass",
                "m" to "length",
                "cm" to "length",
                "km" to "length",
                "m²" to "area",
                "cm²" to "area",
                "km²" to "area",
                "m/s" to "speed",
                "km/h" to "speed",
            )
        var dim: String? = null
        for ((i, line) in text.lines().withIndex()) {
            if (line.isBlank()) continue
            val current = units[line.trim().substringAfterLast(' ')] ?: return i
            if (dim != null && current != dim) return i
            dim = current
        }
        return null
    }

    data class Record(
        val day: LocalDate,
        val task: String,
        val attempt: String,
        val rule: String,
        val type: String,
        val verb: String,
        val fix: String,
        val why: String = "",
        val confident: Boolean = false,
        val prerequisite: String = "",
        val question: String = "",
        val alert: String = "",
        val next: String = "",
        val transfer: String = "",
        val outcome: String = "",
    ) {
        val resolved
            get() = why.isNotBlank() && fix.isNotBlank()

        fun due(today: LocalDate) =
            resolved && !today.isBefore(day.plusDays(7)) && outcome.isBlank()

        fun matches(q: String) =
            listOf(
                    task,
                    attempt,
                    rule,
                    type,
                    verb,
                    fix,
                    why,
                    prerequisite,
                    question,
                    alert,
                    next,
                    transfer,
                )
                .any { it.contains(q, true) }

        fun mentor() = "$task\nI tried · $attempt\nPossible fix · $fix\n$question"
    }

    fun patterns(items: List<Record>) =
        items
            .groupBy { it.rule.trim().lowercase() }
            .filter { it.key.isNotEmpty() && it.value.size > 1 }

    fun conflicts(lines: List<String>): List<String> {
        val rows =
            lines
                .map { it.split('|').map(String::trim) }
                .filter { it.size == 3 && it.none(String::isBlank) }
        return rows
            .groupBy { it[0].lowercase() }
            .filterValues { g ->
                g.map { it[1] }.distinct().size > 1 && g.map { it[2] }.distinct().size > 1
            }
            .values
            .map { g -> g.first()[0] + " · " + g.joinToString { "${it[1]} (${it[2]})" } }
    }

    fun chronology(date: Int, actual: Int, events: List<Pair<Int, String>>) =
        events
            .filter { (year, _) -> year in minOf(date, actual)..maxOf(date, actual) }
            .sortedBy { it.first }
}
