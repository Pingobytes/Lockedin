package com.lockedin.morning.learn

import java.time.LocalDate
import org.json.JSONObject

internal object SkillBook {
    data class Entry(
        val topic: String,
        val date: LocalDate,
        val problem: String,
        val work: String,
        val mode: String,
        val result: String,
        val confidence: Int,
        val context: String,
        val method: String,
        val change: Boolean,
        val source: String,
        val reflection: String,
    ) {
        val solo
            get() = result == "Unaided"

        val solved
            get() = solo || result == "With help"
    }

    data class Summary(
        val topic: String,
        val n: Int,
        val accuracy: Int,
        val confidence: Int,
        val first: LocalDate?,
        val days: Int,
        val settings: Int,
        val distinct: Int,
        val achieved: Boolean,
    )

    fun stats(items: List<Entry>): List<Summary> =
        items
            .groupBy { it.topic }
            .map { (name, records) ->
                val unaided = records.filter { it.solo }
                val first = unaided.minOfOrNull { it.date }
                val last = unaided.maxOfOrNull { it.date }
                val days =
                    if (first != null && last != null)
                        (last.toEpochDay() - first.toEpochDay()).toInt()
                    else 0
                val distinct = unaided.map { it.problem.lowercase() }.distinct().size
                Summary(
                    name,
                    records.size,
                    unaided.size * 100 / records.size,
                    records.map { it.confidence }.average().toInt(),
                    first,
                    days,
                    unaided.map { it.context.lowercase() }.filter { it != "" }.distinct().size,
                    distinct,
                    distinct >= 2,
                )
            }

    fun percent(items: List<Entry>): String =
        if (items.isEmpty()) "No attempts"
        else "${items.count{it.solo}*100/items.size}% independent"

    fun term(items: List<Entry>, from: LocalDate) =
        items.filter { it.date >= from && it.date < from.plusDays(7) }

    fun milestone(items: List<Entry>): Entry? {
        val unique = mutableSetOf<String>()
        return items
            .sortedBy { it.date }
            .firstOrNull { it.solo && unique.add(it.problem.lowercase()) && unique.size == 2 }
    }

    fun store(e: Entry): String = e.run {
        JSONObject()
            .put("topic", topic)
            .put("date", date.toString())
            .put("problem", problem)
            .put("work", work)
            .put("mode", mode)
            .put("result", result)
            .put("confidence", confidence)
            .put("context", context)
            .put("method", method)
            .put("change", change)
            .put("source", source)
            .put("reflection", reflection)
            .toString()
        }
    
        fun read(s: String) =
        runCatching {
                val o = JSONObject(s)
                Entry(
                    o.getString("topic"),
                    LocalDate.parse(o.getString("date")),
                    o.getString("problem"),
                    o.getString("work"),
                    o.getString("mode"),
                    o.getString("result"),
                    o.getInt("confidence"),
                    o.getString("context"),
                    o.getString("method"),
                    o.getBoolean("change"),
                    o.getString("source"),
                    o.getString("reflection"),
                )
            }
            .getOrNull()

    /** All attempts that this phone has, the oldest first. */
    fun all(): List<Entry> =
        Workflows.local.all.filterKeys { it.startsWith("attempt.") }.toSortedMap().values.mapNotNull { read(it.toString()) }

    fun add(e: Entry) = Workflows.local.edit().putString("attempt.${com.lockedin.morning.core.Time.now()}.${java.util.UUID.randomUUID()}", store(e)).apply()
}
