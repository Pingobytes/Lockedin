package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Trips: a date, some nights, a packing list and a "before you go" list.
 * Stored as JSON in Settings: [{"id", "n", "s": start, "g": nights, "k": type, "p": [{"n", "d": ticked}], "b": [...], "t": told}].
 */
object Trips {
    const val MAX = 30
    const val MAX_ITEMS = 60
    const val MAX_NAME = 40
    const val MAX_NIGHTS = 60

    enum class Type(val label: String, val pack: List<String>, val before: List<String>) {
        Beach("Beach", listOf("Swimwear", "Towel", "Sunscreen", "Sunglasses", "Hat", "Sandals"), listOf("Check the weather")),
        City("City", listOf("Walking shoes", "Jacket", "Day bag", "Tickets"), listOf("Check your tickets and booking")),
        Camping("Camping", listOf("Tent", "Sleeping bag", "Mat", "Torch", "First aid kit", "Water bottle", "Insect spray", "Warm jumper"), listOf("Check the tent and torch", "Check fire rules")),
        Work("Work", listOf("Work clothes", "Good shoes", "Laptop and charger", "ID or pass"), listOf("Set your out of office")),
        Family("Family", listOf("Gifts", "Snacks", "Games or books"), listOf("Tell them when you arrive")),
    }

    private val BEFORE = listOf("Lock up the house", "Charge your phone", "Check your documents and cards", "Empty the bins", "Turn off appliances")

    data class Item(val name: String, val done: Boolean = false)
    data class Trip(
        val id: Long, val name: String, val start: String, val nights: Int, val type: Type,
        val pack: List<Item> = emptyList(), val before: List<Item> = emptyList(), val told: String = "",
    ) {
        fun startDate(): LocalDate = Time.parse(start) ?: LocalDate.MIN
        /** Days until you leave. Under 0 = you have left. */
        fun days(today: LocalDate): Long = ChronoUnit.DAYS.between(today, startDate())
        fun past(today: LocalDate) = startDate().plusDays(nights.toLong()).isBefore(today)
        fun packed() = pack.count { it.done }
        /** Leaves in 3 days or less, and something is not ticked. */
        fun soon(today: LocalDate) = days(today) in 0..3 && (pack + before).any { !it.done }
    }

    // ---- Pure helpers ----

    /** Clothes go by the number of nights, up to a week: wash after that. */
    fun defaultPack(type: Type, nights: Int): List<String> {
        val n = nights.coerceIn(1, 7)
        val clothes = listOf("Tops ($n)", "Underwear (${n + 1})", "Socks (${n + 1})", "Bottoms (${(n + 1) / 2})")
        val basics = (if (nights > 0) clothes + listOf("Sleepwear", "Toothbrush and paste") else emptyList()) + listOf("Phone charger", "Medicines", "Wallet")
        return basics + type.pack
    }

    fun defaultBefore(type: Type): List<String> = BEFORE + type.before

    private fun base(name: String) = name.replace(Regex(" \\(\\d+\\)$"), "").lowercase()

    /** A new set of usual things. Your own things stay, removed things stay removed, and ticks stay. */
    private fun remake(now: List<Item>, old: List<String>, new: List<String>): List<Item> {
        val usual = old.map(::base).toSet()
        val have = now.associateBy { base(it.name) }
        val removed = usual - have.keys
        val made = new.filter { base(it) !in removed }.map { Item(it, have[base(it)]?.done == true) }
        val own = now.filter { base(it.name) !in usual && made.none { m -> base(m.name) == base(it.name) } }
        return made + own
    }

    private fun clean(s: String) = s.replace('\n', ' ').trim().take(MAX_NAME)

    fun add(list: List<Trip>, name: String, start: LocalDate, nights: Int, type: Type, now: Long): List<Trip> {
        val n = clean(name)
        if (n.isEmpty() || list.size >= MAX) return list
        val id = maxOf(now, (list.maxOfOrNull { it.id } ?: 0L) + 1)
        val g = nights.coerceIn(0, MAX_NIGHTS)
        return list + Trip(id, n, start.toString(), g, type, defaultPack(type, g).map { Item(it) }, defaultBefore(type).map { Item(it) })
    }

    /** A new trip with the lists of an old one, with no ticks. */
    fun reuse(list: List<Trip>, from: Long, name: String, start: LocalDate, nights: Int, type: Type, now: Long): List<Trip> {
        val old = list.firstOrNull { it.id == from } ?: return list
        val added = add(list, name, start, nights, type, now)
        if (added.size == list.size) return list
        val id = added.last().id
        val copy = old.copy(id = id, pack = old.pack.map { it.copy(done = false) }, before = old.before.map { it.copy(done = false) }, told = "")
        return edit(list + copy, id, name, start, nights, type)
    }

    private fun on(list: List<Trip>, id: Long, f: (Trip) -> Trip) = list.map { if (it.id == id) f(it) else it }

    fun edit(list: List<Trip>, id: Long, name: String, start: LocalDate, nights: Int, type: Type) = on(list, id) { t ->
        val g = nights.coerceIn(0, MAX_NIGHTS)
        val same = g == t.nights && type == t.type
        t.copy(
            name = clean(name).ifEmpty { t.name }, start = start.toString(), nights = g, type = type,
            pack = if (same) t.pack else remake(t.pack, defaultPack(t.type, t.nights), defaultPack(type, g)),
            before = if (type == t.type) t.before else remake(t.before, defaultBefore(t.type), defaultBefore(type)),
        )
    }

    fun remove(list: List<Trip>, id: Long) = list.filter { it.id != id }

    private fun lists(t: Trip, before: Boolean, f: (List<Item>) -> List<Item>) = if (before) t.copy(before = f(t.before)) else t.copy(pack = f(t.pack))

    fun addItem(list: List<Trip>, id: Long, before: Boolean, name: String) = on(list, id) { t ->
        val n = clean(name)
        lists(t, before) { l -> if (n.isEmpty() || l.size >= MAX_ITEMS || l.any { it.name.equals(n, ignoreCase = true) }) l else l + Item(n) }
    }
    fun removeItem(list: List<Trip>, id: Long, before: Boolean, name: String) = on(list, id) { t -> lists(t, before) { l -> l.filter { it.name != name } } }
    fun tick(list: List<Trip>, id: Long, before: Boolean, name: String) = on(list, id) { t -> lists(t, before) { l -> l.map { if (it.name == name) it.copy(done = !it.done) else it } } }

    /** Next trips first (the nearest on top), then past trips (the newest on top). */
    fun sorted(list: List<Trip>, today: LocalDate): List<Trip> =
        list.filter { !it.past(today) }.sortedBy { it.start } + list.filter { it.past(today) }.sortedByDescending { it.start }

    /** The notice of the day before, once for each trip date, and the list with that noted. */
    fun notice(list: List<Trip>, today: LocalDate): Pair<List<Trip>, Pair<String, String>>? {
        val due = list.filter { it.days(today) == 1L && it.told != it.start }
        if (due.isEmpty()) return null
        val left = due.sumOf { t -> (t.pack + t.before).count { !it.done } }
        val text = due.joinToString(", ") { it.name } + if (left > 0) ": $left things to tick." else ": all ticked."
        return list.map { t -> if (due.any { it.id == t.id }) t.copy(told = t.start) else t } to ("🎒 You leave tomorrow" to text)
    }

    private fun items(a: JSONArray?): List<Item> = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i ->
        a.optJSONObject(i)?.let { Item(it.optString("n", ""), it.optBoolean("d")) }?.takeIf { it.name.isNotBlank() }
    }
    private fun array(l: List<Item>) = JSONArray().also { a -> l.forEach { a.put(JSONObject().put("n", it.name).put("d", it.done)) } }

    fun read(json: String): List<Trip> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            Trip(o.optLong("id"), o.optString("n", ""), o.optString("s", ""), o.optInt("g"),
                Type.values().firstOrNull { it.name == o.optString("k") } ?: Type.City,
                items(o.optJSONArray("p")), items(o.optJSONArray("b")), o.optString("t", ""))
                .takeIf { it.name.isNotBlank() && Time.parse(it.start) != null }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<Trip>): String = JSONArray().also { a ->
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("n", it.name).put("s", it.start).put("g", it.nights).put("k", it.type.name)
                .put("p", array(it.pack)).put("b", array(it.before)).put("t", it.told))
        }
    }.toString()

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Trip> = read(s.trips)
    @Synchronized fun change(f: (List<Trip>) -> List<Trip>) { s.trips = write(f(all())) }
    @Synchronized fun takeNotice(today: LocalDate): Pair<String, String>? = notice(all(), today)?.let { (l, n) -> s.trips = write(l); n }
}
