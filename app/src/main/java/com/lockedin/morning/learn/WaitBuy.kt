package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Wait to buy: a thing that you want waits some time. Then you buy it or skip it.
 * Prices are whole numbers in the smallest unit of the money (cents). 0 = no price.
 * Stored as JSON in Settings: {"i": [{"id", "n", "p", "t": added, "h": hours}], "s": money not spent, "k": [{"n", "p", "t"}]}.
 */
object WaitBuy {
    val WAITS = listOf(24 to "24 h", 48 to "48 h", 7 * 24 to "7 days", 30 * 24 to "30 days")
    const val MAX = 30
    const val MAX_NAME = 50
    const val MAX_SKIPPED = 50
    const val MAX_PRICE = 100_000_000_000L
    private const val HOUR = 3_600_000L

    data class Item(val id: Long, val name: String, val price: Long, val added: Long, val hours: Int) {
        val ends get() = added + hours * HOUR
        fun ready(now: Long) = now >= ends
        /** 0 = just added, 1 = the wait is over. */
        fun progress(now: Long): Float = ((now - added).toFloat() / (hours.coerceAtLeast(1) * HOUR)).coerceIn(0f, 1f)
    }
    data class Skipped(val name: String, val price: Long, val t: Long)
    /** [saved] counts all skipped things, also the ones that [skipped] no longer lists. */
    data class State(val items: List<Item> = emptyList(), val saved: Long = 0, val skipped: List<Skipped> = emptyList())

    // ---- Pure helpers ----

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val i = o.optJSONArray("i") ?: JSONArray()
        val k = o.optJSONArray("k") ?: JSONArray()
        State(
            (0 until i.length()).mapNotNull { n ->
                val x = i.optJSONObject(n) ?: return@mapNotNull null
                Item(x.optLong("id"), x.optString("n", ""), x.optLong("p"), x.optLong("t"), x.optInt("h", 24)).takeIf { it.name.isNotBlank() }
            },
            o.optLong("s"),
            (0 until k.length()).mapNotNull { n -> k.optJSONObject(n)?.let { Skipped(it.optString("n", ""), it.optLong("p"), it.optLong("t")) } },
        )
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject()
        .put("i", JSONArray().also { a -> s.items.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("p", it.price).put("t", it.added).put("h", it.hours)) } })
        .put("s", s.saved)
        .put("k", JSONArray().also { a -> s.skipped.forEach { a.put(JSONObject().put("n", it.name).put("p", it.price).put("t", it.t)) } })
        .toString()

    fun add(json: String, name: String, price: Long, hours: Int, now: Long): String {
        val n = name.replace('\n', ' ').trim().take(MAX_NAME)
        val s = read(json)
        if (n.isEmpty() || s.items.size >= MAX) return json
        val id = maxOf(now, (s.items.maxOfOrNull { it.id } ?: 0L) + 1)
        return write(s.copy(items = s.items + Item(id, n, price.coerceIn(0, MAX_PRICE), now, hours)))
    }

    /** Takes a thing off the list: you bought it, or you added it by mistake. */
    fun remove(json: String, id: Long): String = read(json).let { s -> write(s.copy(items = s.items.filter { it.id != id })) }

    /** "Skip it", only after the wait: the price counts as money not spent. */
    fun skip(json: String, id: Long, now: Long): String {
        val s = read(json)
        val x = s.items.firstOrNull { it.id == id && it.ready(now) } ?: return json
        return write(State(s.items - x, s.saved + x.price, (s.skipped + Skipped(x.name, x.price, now)).takeLast(MAX_SKIPPED)))
    }

    /** Fraction digits of the money of [locale], for example 2 for dollars and 0 for yen. */
    fun digits(locale: Locale): Int = runCatching { Currency.getInstance(locale).defaultFractionDigits }.getOrDefault(2).coerceAtLeast(0)

    /**
     * A typed price in the smallest unit, or null if it is not a number. "1,299.50" and "1.299,50" both work:
     * the last point or comma is the decimal mark, if at most [digits] digits come after it.
     */
    fun parse(text: String, digits: Int): Long? {
        val t = text.filter { it.isDigit() || it == '.' || it == ',' }
        if (t.none { it.isDigit() }) return null
        val at = maxOf(t.lastIndexOf('.'), t.lastIndexOf(','))
        val after = if (at < 0) 0 else t.length - at - 1
        val decimal = at >= 0 && after <= digits
        val whole = (if (decimal) t.substring(0, at) else t).filter { it.isDigit() }.ifEmpty { "0" }
        val part = if (decimal) t.substring(at + 1) else ""
        val v = BigDecimal("$whole.${part}0").movePointRight(digits).setScale(0, RoundingMode.DOWN)
        return if (v > BigDecimal.valueOf(MAX_PRICE)) MAX_PRICE else v.toLong()
    }

    fun money(minor: Long, locale: Locale): String =
        NumberFormat.getCurrencyInstance(locale).format(BigDecimal.valueOf(minor).movePointLeft(digits(locale)))

    /** "3 days left", "5 h left" or "Time is up". */
    fun left(item: Item, now: Long): String {
        // The screen clock can be a little older than a new item: never show more than the whole wait.
        val ms = minOf(item.ends - now, item.hours * HOUR)
        if (ms <= 0) return "Time is up"
        val h = (ms + HOUR - 1) / HOUR
        return if (h > 48) "${(h + 23) / 24} days left" else "$h h left"
    }

    /** The notice, or null when nothing waits for an answer. */
    fun notice(items: List<Item>, now: Long): Pair<String, String>? {
        val r = items.filter { it.ready(now) }
        if (r.isEmpty()) return null
        return "⏳ Wait is over" to if (r.size == 1) "${r[0].name}: buy it or skip it?" else "${r.size} things wait for your answer."
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.waitBuy)
    @Synchronized fun add(name: String, price: Long, hours: Int) { s.waitBuy = add(s.waitBuy, name, price, hours, Time.now()) }
    @Synchronized fun remove(id: Long) { s.waitBuy = remove(s.waitBuy, id) }
    @Synchronized fun skip(id: Long) { s.waitBuy = skip(s.waitBuy, id, Time.now()) }
}
