package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Dates to remember: birthdays and anniversaries (each year), and renewals (one expiry date).
 * Stored as JSON in Settings: [{"id", "n", "k": kind, "d": date, "r": repeat years, "g": [gift ideas], "t": [notices sent]}].
 */
object KeyDates {
    const val MAX = 100
    const val MAX_NAME = 40
    const val MAX_GIFTS = 20
    /** The year of a birthday when you do not know it. Year 0 is a leap year, so 29 February works. */
    const val NO_YEAR = 0

    enum class Kind(val label: String, val yearly: Boolean) {
        Birthday("Birthday", true), Anniversary("Anniversary", true),
        Passport("Passport", false), Licence("Licence", false), Car("Car registration", false),
        Insurance("Insurance", false), Warranty("Warranty", false), Other("Other", false),
    }

    data class Entry(
        val id: Long, val name: String, val kind: Kind, val date: String,
        val repeat: Int = 0, val gifts: List<String> = emptyList(), val told: List<String> = emptyList(),
    ) {
        fun day(): LocalDate = Time.parse(date) ?: LocalDate.of(2000, 1, 1)
        /** The day that counts now: the next birthday, or the expiry date. */
        fun next(today: LocalDate): LocalDate = if (kind.yearly) nextYearly(day(), today) else day()
        /** Days left. Under 0 = expired. */
        fun left(today: LocalDate): Long = ChronoUnit.DAYS.between(today, next(today))
        /** The age or the number of years on the next day, or null when the year is not known. */
        fun years(today: LocalDate): Int? = day().year.takeIf { kind.yearly && it != NO_YEAR }?.let { next(today).year - it }?.takeIf { it > 0 }
        fun soon(today: LocalDate) = left(today) <= if (kind.yearly) 7 else 30
    }

    // ---- Pure helpers ----

    /** The next time of this month and day, today included. 29 February is 28 February in other years. */
    fun nextYearly(day: LocalDate, today: LocalDate): LocalDate {
        fun inYear(y: Int) = java.time.MonthDay.from(day).atYear(y)
        return inYear(today.year).takeIf { !it.isBefore(today) } ?: inYear(today.year + 1)
    }

    /** Where "Renewed" moves the date: by the repeat years, until it is after today. */
    fun rolled(e: Entry, today: LocalDate): LocalDate? {
        if (e.kind.yearly || e.repeat <= 0) return null
        var n = 1L
        while (!e.day().plusYears(n * e.repeat).isAfter(today)) n++
        return e.day().plusYears(n * e.repeat)
    }

    private fun clean(s: String) = s.replace('\n', ' ').trim().take(MAX_NAME)
    private fun on(list: List<Entry>, id: Long, f: (Entry) -> Entry) = list.map { if (it.id == id) f(it) else it }

    fun add(list: List<Entry>, name: String, kind: Kind, date: LocalDate, repeat: Int, now: Long): List<Entry> {
        val n = clean(name)
        if (n.isEmpty() || list.size >= MAX) return list
        val id = maxOf(now, (list.maxOfOrNull { it.id } ?: 0L) + 1)
        return list + Entry(id, n, kind, date.toString(), if (kind.yearly) 0 else repeat.coerceIn(0, 20))
    }
    fun edit(list: List<Entry>, id: Long, name: String, kind: Kind, date: LocalDate, repeat: Int) = on(list, id) {
        it.copy(name = clean(name).ifEmpty { it.name }, kind = kind, date = date.toString(), repeat = if (kind.yearly) 0 else repeat.coerceIn(0, 20))
    }
    fun remove(list: List<Entry>, id: Long) = list.filter { it.id != id }
    fun renewed(list: List<Entry>, id: Long, today: LocalDate) = on(list, id) { e -> rolled(e, today)?.let { e.copy(date = it.toString()) } ?: e }
    fun addGift(list: List<Entry>, id: Long, gift: String) = on(list, id) { e ->
        val g = clean(gift)
        if (g.isEmpty() || e.gifts.size >= MAX_GIFTS || g in e.gifts) e else e.copy(gifts = e.gifts + g)
    }
    fun removeGift(list: List<Entry>, id: Long, gift: String) = on(list, id) { it.copy(gifts = it.gifts - gift) }

    fun sorted(list: List<Entry>, today: LocalDate) = list.sortedWith(compareBy({ it.left(today) }, { it.name.lowercase() }))

    fun inWords(left: Long): String = when {
        left < -1 -> "${-left} days ago"
        left == -1L -> "yesterday"
        left == 0L -> "today"
        left == 1L -> "tomorrow"
        else -> "in $left days"
    }

    /**
     * Notices: 7 days and 1 day before a birthday or anniversary, 30 and 7 days before a renewal. Each one goes once.
     * A late check still sends the nearest one. Returns the text and the list with the sent ones noted.
     */
    fun notice(list: List<Entry>, today: LocalDate): Pair<List<Entry>, Pair<String, String>>? {
        val lines = mutableListOf<String>()
        val new = list.map { e ->
            val left = e.left(today)
            val stages = if (e.kind.yearly) listOf(1, 7) else listOf(7, 30)
            val stage = stages.firstOrNull { left <= it }
            val key = "${e.next(today)}:$stage"
            if (left < 0 || stage == null || key in e.told) return@map e
            val what = when (e.kind) { Kind.Birthday -> "'s birthday is "; Kind.Anniversary -> ": anniversary "; else -> " expires " }
            lines += e.name + what + inWords(left)
            e.copy(told = (e.told + key).takeLast(4))
        }
        if (lines.isEmpty()) return null
        return new to ("📅 Coming up" to if (lines.size <= 3) lines.joinToString(". ") else "${lines.take(2).joinToString(". ")} and ${lines.size - 2} more")
    }

    private fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }

    fun read(json: String): List<Entry> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            Entry(o.optLong("id"), o.optString("n", ""), Kind.values().firstOrNull { it.name == o.optString("k") } ?: Kind.Other,
                o.optString("d", ""), o.optInt("r"), strings(o.optJSONArray("g")), strings(o.optJSONArray("t")))
                .takeIf { it.name.isNotBlank() && Time.parse(it.date) != null }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<Entry>): String = JSONArray().also { a ->
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("n", it.name).put("k", it.kind.name).put("d", it.date).put("r", it.repeat)
                .put("g", JSONArray(it.gifts)).put("t", JSONArray(it.told)))
        }
    }.toString()

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Entry> = read(s.keyDates)
    @Synchronized fun change(f: (List<Entry>) -> List<Entry>) { s.keyDates = write(f(all())) }
    @Synchronized fun takeNotice(today: LocalDate): Pair<String, String>? = notice(all(), today)?.let { (l, n) -> s.keyDates = write(l); n }
}
