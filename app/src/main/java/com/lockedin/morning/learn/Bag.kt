package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Tomorrow's bag: your list for each weekday, and the ticks for tomorrow.
 * Stored as JSON in Settings: {"d": {"1": [item], …}, "for": the day of the ticks, "t": [ticked item]}. 1 = Monday.
 * The ticks belong to one date, so they start empty again each day.
 */
object Bag {
    val SUGGESTIONS = listOf("Charger", "Water bottle", "Sports kit", "Lunch", "Keys")
    const val MAX = 20
    const val MAX_ITEM = 40

    data class State(val days: Map<DayOfWeek, List<String>> = emptyMap(), val tickDay: String = "", val ticked: Set<String> = emptySet()) {
        fun items(day: DayOfWeek): List<String> = days[day].orEmpty()
        /** The ticked things of the bag for [date]. */
        fun ticks(date: LocalDate): Set<String> = if (tickDay == date.toString()) ticked.intersect(items(date.dayOfWeek).toSet()) else emptySet()
    }

    // ---- Pure helpers ----

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        fun list(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.optString(it, "") }.filter { it.isNotBlank() }
        val d = o.optJSONObject("d") ?: JSONObject()
        State(
            DayOfWeek.values().associateWith { list(d.optJSONArray(it.value.toString())) }.filterValues { it.isNotEmpty() },
            o.optString("for", ""), list(o.optJSONArray("t")).toSet(),
        )
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject()
        .put("d", JSONObject().also { o -> s.days.forEach { (k, v) -> o.put(k.value.toString(), JSONArray(v)) } })
        .put("for", s.tickDay).put("t", JSONArray(s.ticked.toList())).toString()

    fun add(json: String, day: DayOfWeek, item: String): String {
        val t = item.replace('\n', ' ').trim().take(MAX_ITEM)
        val s = read(json)
        val l = s.items(day)
        if (t.isEmpty() || l.size >= MAX || l.any { it.equals(t, true) }) return json
        return write(s.copy(days = s.days + (day to l + t)))
    }

    fun remove(json: String, day: DayOfWeek, item: String): String {
        val s = read(json)
        val l = s.items(day) - item
        return write(s.copy(days = if (l.isEmpty()) s.days - day else s.days + (day to l)))
    }

    /** Ticks or unticks [item] in the bag for [date]. */
    fun tick(json: String, date: LocalDate, item: String): String {
        val s = read(json)
        val t = s.ticks(date)
        return write(s.copy(tickDay = date.toString(), ticked = if (item in t) t - item else t + item))
    }

    /** The notice on the evening before [tomorrow], or null when nothing is left to pack. */
    fun notice(s: State, tomorrow: LocalDate): Pair<String, String>? {
        val left = s.items(tomorrow.dayOfWeek) - s.ticks(tomorrow)
        return if (left.isEmpty()) null else "🎒 Tomorrow's bag" to "To pack: ${left.joinToString(", ")}."
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.bag)
    fun tomorrow(): LocalDate = Time.todayDate().plusDays(1)
    @Synchronized fun add(day: DayOfWeek, item: String) { s.bag = add(s.bag, day, item) }
    @Synchronized fun remove(day: DayOfWeek, item: String) { s.bag = remove(s.bag, day, item) }
    @Synchronized fun tick(item: String) { s.bag = tick(s.bag, tomorrow(), item) }
}
