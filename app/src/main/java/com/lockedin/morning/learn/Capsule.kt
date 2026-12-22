package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Time capsule: a message to yourself that stays closed until its day.
 * Stored as JSON in Settings: [{"id", "n": title, "x": text, "c": buried on, "o": opens on, "t": notice sent, "r": opened}].
 */
object Capsule {
    const val MAX = 20
    const val MAX_TITLE = 60
    const val MAX_TEXT = 2000

    data class Item(
        val id: Long, val title: String, val text: String, val made: String, val opens: String,
        val told: Boolean = false, val opened: Boolean = false,
    ) {
        private fun day(s: String) = Time.parse(s) ?: LocalDate.of(2000, 1, 1)
        /** Days until it opens. 0 or less = it can open. */
        fun left(today: LocalDate): Long = ChronoUnit.DAYS.between(today, day(opens))
        fun ready(today: LocalDate) = left(today) <= 0
        /** 0 = just buried, 1 = the day is here. */
        fun progress(today: LocalDate): Float {
            val all = ChronoUnit.DAYS.between(day(made), day(opens))
            if (all <= 0) return 1f
            return (ChronoUnit.DAYS.between(day(made), today).toFloat() / all).coerceIn(0f, 1f)
        }
    }

    // ---- Pure helpers ----

    fun read(json: String): List<Item> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            Item(
                o.optLong("id"), o.optString("n", "").take(MAX_TITLE), o.optString("x", "").take(MAX_TEXT),
                o.optString("c", ""), o.optString("o", ""), o.optBoolean("t"), o.optBoolean("r"),
            ).takeIf { it.text.isNotBlank() && Time.parse(it.opens) != null }
        }.take(MAX)
    }.getOrDefault(emptyList())

    fun write(list: List<Item>): String = JSONArray().also { a ->
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("n", it.title).put("x", it.text).put("c", it.made).put("o", it.opens).put("t", it.told).put("r", it.opened))
        }
    }.toString()

    /** A new capsule. Nothing changes if the text is empty, the day is not after today, or the list is full. */
    fun add(json: String, title: String, text: String, opens: LocalDate, today: LocalDate, now: Long): String {
        val list = read(json)
        val x = text.trim().take(MAX_TEXT)
        if (x.isEmpty() || !opens.isAfter(today) || list.size >= MAX) return json
        val n = title.replace('\n', ' ').trim().take(MAX_TITLE).ifEmpty { "A note to me" }
        val id = maxOf(now, (list.maxOfOrNull { it.id } ?: 0L) + 1)
        return write(list + Item(id, n, x, today.toString(), opens.toString()))
    }

    /** Only on the day or later. An opened capsule stays readable. */
    fun open(json: String, id: Long, today: LocalDate): String =
        write(read(json).map { if (it.id == id && it.ready(today)) it.copy(opened = true) else it })

    fun remove(json: String, id: Long): String = write(read(json).filter { it.id != id })

    private fun due(i: Item, day: LocalDate) = !i.told && !i.opened && i.ready(day)

    /** Title and text of the notification, or null when no capsule waits to be told. */
    fun notice(raw: String, day: LocalDate): Pair<String, String>? {
        val d = read(raw).filter { due(it, day) }
        if (d.isEmpty()) return null
        return "⏳ A time capsule can open" to
            if (d.size == 1) "\"${d[0].title}\" is ready. You wrote it to yourself." else "${d.size} time capsules are ready to open."
    }

    /** Marks the capsules that [notice] told about. Gives the new JSON. */
    fun told(raw: String, day: LocalDate): String = write(read(raw).map { if (due(it, day)) it.copy(told = true) else it })

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Item> = read(s.capsules)
    @Synchronized fun add(title: String, text: String, opens: LocalDate) { s.capsules = add(s.capsules, title, text, opens, Time.todayDate(), Time.now()) }
    @Synchronized fun open(id: Long) { s.capsules = open(s.capsules, id, Time.todayDate()) }
    @Synchronized fun remove(id: Long) { s.capsules = remove(s.capsules, id) }
}
