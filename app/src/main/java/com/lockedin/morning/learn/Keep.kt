package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The "Remember it" tools of the Toolbox. Each one keeps a list of small records: an id and named texts.
 * The text "name" is the only one that a record needs.
 */
object Keep {
    const val MAX = 500

    data class Rec(val id: Long = 0, val f: Map<String, String> = emptyMap()) {
        operator fun get(key: String) = f[key].orEmpty()
        val name get() = get("name")
        fun with(vararg pairs: Pair<String, String>) = copy(f = f + pairs)
    }

    /** Adds a new record (id 0) in front, or saves a changed one in its place. A blank name or a full list changes nothing. */
    fun put(list: List<Rec>, rec: Rec, now: Long, max: Int = MAX): List<Rec> {
        val clean = rec.copy(f = rec.f.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() })
        if (clean.name.isEmpty()) return list
        if (clean.id != 0L) return list.map { if (it.id == clean.id) clean else it }
        if (list.size >= max) return list
        return listOf(clean.copy(id = maxOf(now, (list.maxOfOrNull { it.id } ?: 0) + 1))) + list
    }

    fun remove(list: List<Rec>, id: Long) = list.filter { it.id != id }

    /** The records that have every word of [query] in one of the [keys]. */
    fun find(list: List<Rec>, query: String, keys: List<String>): List<Rec> {
        val words = Find.words(query)
        if (words.isEmpty()) return list
        return list.filter { r -> Find.plain(keys.joinToString(" ") { r[it] }).let { text -> words.all { it in text } } }
    }

    /** One at random. It is not [last] again when there is another one. */
    fun pick(list: List<Rec>, last: Long, random: java.util.Random): Rec? {
        val from = list.filter { it.id != last }.ifEmpty { list }
        return if (from.isEmpty()) null else from[random.nextInt(from.size)]
    }

    fun read(json: String): List<Rec> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o: JSONObject = a.optJSONObject(i) ?: return@mapNotNull null
            val f = o.keys().asSequence().filter { it != "id" }.associateWith { o.optString(it) }
            Rec(o.optLong("id"), f).takeIf { it.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<Rec>): String = JSONArray(list.map { r ->
        JSONObject().also { o -> r.f.forEach { (k, v) -> o.put(k, v) }; o.put("id", r.id) }
    }).toString()

    fun day(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()

    /** Days that a lent thing was or is away. null without a date. */
    fun daysOut(r: Rec, today: LocalDate): Long? =
        day(r["date"])?.let { ChronoUnit.DAYS.between(it, day(r["back"]) ?: today).coerceAtLeast(0) }
}

/** The parking meter. It only counts from the time that you parked: there is no notice. */
object Meter {
    /** Time left, less than 0 when it is over. null with no meter. */
    fun left(at: Long, minutes: Int, now: Long): Long? = if (minutes <= 0) null else at + minutes * 60_000L - now

    fun text(ms: Long): String {
        val s = (if (ms >= 0) (ms + 999) / 1000 else -ms / 1000)
        val rest = "%02d:%02d".format(java.util.Locale.ROOT, s / 60 % 60, s % 60)
        return if (s >= 3600) "${s / 3600}:$rest" else rest
    }
}

/** Scales the number at the start of an ingredient line: "2 eggs", "1.5 l milk", "1 1/2 cups", "½ tsp", "2-3 cloves". */
object Recipes {
    private val SIGNS = mapOf('½' to 0.5, '¼' to 0.25, '¾' to 0.75, '⅓' to 1.0 / 3, '⅔' to 2.0 / 3)
    private const val ONE = """(?:\d+\s+\d+/\d+|\d+/\d+|\d+(?:[.,]\d+)?(?:\s?[½¼¾⅓⅔])?|[½¼¾⅓⅔])"""
    private val START = Regex("""^($ONE)(?:(\s?[-–]\s?|\s+to\s+)($ONE))?""")

    fun lines(text: String) = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }

    private fun value(t: String): Double? {
        var sum = 0.0
        var s = t.trim()
        s.lastOrNull()?.let { c -> SIGNS[c]?.let { sum += it; s = s.dropLast(1).trim() } }
        if (s.isEmpty()) return sum
        for (part in s.split(Regex("\\s+"))) {
            val v = if ('/' in part) part.substringBefore('/').toDouble() / part.substringAfter('/').toDouble()
            else part.replace(',', '.').toDouble()
            if (!v.isFinite()) return null
            sum += v
        }
        return sum
    }

    private fun shown(v: Double) = java.math.BigDecimal(v).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    fun scale(line: String, factor: Double): String {
        if (factor == 1.0) return line
        val m = START.find(line) ?: return line
        val a = value(m.groupValues[1]) ?: return line
        var out = shown(a * factor)
        if (m.groupValues[3].isNotEmpty()) out += m.groupValues[2] + shown((value(m.groupValues[3]) ?: return line) * factor)
        return out + line.substring(m.range.last + 1)
    }
}

/** One line a day: at most one record for each date ("day"). */
object Lines {
    const val MAX = 4000
    fun on(list: List<Keep.Rec>, day: LocalDate) = list.firstOrNull { it["day"] == day.toString() }
    /** The same date one year before. 29 February gives 28 February. */
    fun yearAgo(list: List<Keep.Rec>, day: LocalDate) = on(list, day.minusYears(1))
}

/** The sum of the typed prices, in the smallest coin. [got] picks bought or still wished. */
fun wishTotal(list: List<Keep.Rec>, got: Boolean, digits: Int): Long =
    list.filter { it["got"].isNotEmpty() == got }.sumOf { WaitBuy.parse(it["price"], digits) ?: 0L }
