package com.lockedin.morning.learn

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/** Real sleep and steps, from the health store of the phone. All of this is pure. core/Health.kt reads it. */
object HealthDays {
    const val KEEP = 120
    data class Day(val sleep: Int = 0, val steps: Int = 0)
    data class Sleep(val from: Long, val to: Long, val awakeMs: Long = 0) { val minutes get() = ((to - from - awakeMs) / 60_000).toInt().coerceAtLeast(0) }

    /** Minutes of sleep for each day. A night belongs to the day when you wake up. When a watch and a phone both saw a night, the longer one counts. A nap adds up. */
    fun nights(all: List<Sleep>, zone: ZoneId): Map<String, Int> {
        val keep = mutableListOf<Sleep>()
        all.filter { it.to > it.from }.sortedByDescending { it.minutes }.forEach { s -> if (keep.none { s.from < it.to && it.from < s.to }) keep.add(s) }
        return keep.groupBy { Instant.ofEpochMilli(it.to).atZone(zone).toLocalDate().toString() }.mapValues { (_, l) -> l.sumOf { it.minutes } }
    }

    fun read(json: String): Map<String, Day> = try {
        JSONObject(json.ifBlank { "{}" }).let { j -> j.keys().asSequence().associateWith { k -> j.getJSONArray(k).let { Day(it.getInt(0), it.getInt(1)) } } }.toSortedMap()
    } catch (_: Exception) { emptyMap() }

    /** New numbers win, but a 0 never deletes an old number: the store may only keep the last month. */
    fun merge(json: String, sleep: Map<String, Int>, steps: Map<String, Int>): String {
        val old = read(json)
        val days = (old.keys + sleep.keys + steps.keys).sorted().takeLast(KEEP)
        return JSONObject().also { j -> days.forEach { d ->
            val o = old[d] ?: Day()
            val n = Day(sleep[d]?.takeIf { it > 0 } ?: o.sleep, steps[d]?.takeIf { it > 0 } ?: o.steps)
            if (n != Day()) j.put(d, org.json.JSONArray().put(n.sleep).put(n.steps))
        } }.toString()
    }

    /** The middle value. One bad night does not move it. */
    fun usual(v: List<Int>): Int = v.filter { it > 0 }.sorted().let { if (it.isEmpty()) 0 else it[it.size / 2] }
    fun hours(min: Int): String = "${min / 60} h ${min % 60} min"
    /** 8421 becomes "8,421". */
    fun count(n: Int): String = "%,d".format(java.util.Locale.ENGLISH, n)
}
