package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Meals: one dinner for each day, your own saved meals with what goes in them, and a shopping list.
 * Stored as JSON in Settings: {"w": {"date": dinner}, "m": [{"id", "n", "i": [..]}], "s": [{"id", "n", "d": ticked}]}.
 */
object Meals {
    const val MAX_NAME = 40
    const val MAX_MEALS = 60
    const val MAX_INGREDIENTS = 30
    const val MAX_SHOP = 100
    /** Dinners older than this many days are dropped. */
    private const val KEEP_DAYS = 14L

    data class Meal(val id: Long, val name: String, val ingredients: List<String> = emptyList())
    data class Shop(val id: Long, val name: String, val done: Boolean = false)
    data class State(val week: Map<String, String> = emptyMap(), val meals: List<Meal> = emptyList(), val shop: List<Shop> = emptyList()) {
        fun dinner(day: LocalDate) = week[day.toString()] ?: ""
        fun meal(name: String) = meals.firstOrNull { same(it.name) == same(name) }
    }

    // ---- Pure helpers ----

    private fun same(s: String) = Find.plain(s.trim())
    private fun tidy(s: String) = s.replace('\n', ' ').trim().take(MAX_NAME)
    private fun nextId(ids: List<Long>, now: Long) = maxOf(now, (ids.maxOrNull() ?: 0L) + 1)

    /** Ingredients typed as one text: one on each line, or with commas. */
    fun ingredients(text: String): List<String> =
        text.split('\n', ',').map { tidy(it) }.filter { it.isNotEmpty() }.distinctBy { same(it) }.take(MAX_INGREDIENTS)

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val w = o.optJSONObject("w") ?: JSONObject()
        val m = o.optJSONArray("m") ?: JSONArray()
        val s = o.optJSONArray("s") ?: JSONArray()
        State(
            w.keys().asSequence().associateWith { w.optString(it) }.filterValues { it.isNotBlank() },
            (0 until m.length()).mapNotNull { n ->
                val x = m.optJSONObject(n) ?: return@mapNotNull null
                val i = x.optJSONArray("i") ?: JSONArray()
                Meal(x.optLong("id"), x.optString("n", ""), (0 until i.length()).map { i.optString(it) }).takeIf { it.name.isNotBlank() }
            },
            (0 until s.length()).mapNotNull { n ->
                val x = s.optJSONObject(n) ?: return@mapNotNull null
                Shop(x.optLong("id"), x.optString("n", ""), x.optBoolean("d")).takeIf { it.name.isNotBlank() }
            },
        )
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject()
        .put("w", JSONObject().also { w -> s.week.forEach { (d, n) -> w.put(d, n) } })
        .put("m", JSONArray().also { a -> s.meals.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("i", JSONArray(it.ingredients))) } })
        .put("s", JSONArray().also { a -> s.shop.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("d", it.done)) } })
        .toString()

    /** The seven days, Monday first, of the week of [today], or of the week [ahead] weeks later. */
    fun days(today: LocalDate, ahead: Int = 0): List<LocalDate> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(ahead.toLong())
        return (0L..6L).map { monday.plusDays(it) }
    }

    /** Sets or, with a blank name, clears the dinner of a day. */
    fun plan(s: State, day: LocalDate, name: String, today: LocalDate): State {
        val old = today.minusDays(KEEP_DAYS).toString()
        val week = s.week.filterKeys { it >= old }.toMutableMap()
        val n = tidy(name)
        if (n.isEmpty()) week.remove(day.toString()) else week[day.toString()] = n
        return s.copy(week = week)
    }

    /** A saved meal for [day] that no day of its week has, or null when all are used. [pick] chooses one of 0 until n. */
    fun surprise(s: State, day: LocalDate, pick: (Int) -> Int): String? {
        val used = days(day).map { same(s.dinner(it)) }.toSet()
        val free = s.meals.filter { same(it.name) !in used }
        return if (free.isEmpty()) null else free[pick(free.size)].name
    }

    /** Adds a meal, or changes the one with [id]. A second meal with the same name is not added. */
    fun saveMeal(s: State, id: Long, name: String, ingredients: List<String>, now: Long): State {
        val n = tidy(name)
        if (n.isEmpty()) return s
        val old = s.meals.firstOrNull { it.id == id } ?: s.meal(n)
        if (old != null) return s.copy(meals = s.meals.map { if (it.id == old.id) Meal(old.id, n, ingredients) else it })
        if (s.meals.size >= MAX_MEALS) return s
        return s.copy(meals = s.meals + Meal(nextId(s.meals.map { it.id }, now), n, ingredients))
    }

    fun removeMeal(s: State, id: Long): State = s.copy(meals = s.meals.filter { it.id != id })

    /** Adds to the shopping list. A thing that is on the list already is not added again; if it was ticked, it is unticked. */
    fun addShop(s: State, names: List<String>, now: Long): State {
        var list = s.shop
        for (raw in names) {
            val n = tidy(raw)
            if (n.isEmpty()) continue
            val at = list.indexOfFirst { same(it.name) == same(n) }
            if (at >= 0) list = list.mapIndexed { i, x -> if (i == at) x.copy(done = false) else x }
            else if (list.size < MAX_SHOP) list = list + Shop(nextId(list.map { it.id }, now), n)
        }
        return s.copy(shop = list)
    }

    /** What goes in the dinners of the seven days from [today]. */
    fun weekIngredients(s: State, today: LocalDate): List<String> =
        (0L..6L).flatMap { s.meal(s.dinner(today.plusDays(it)))?.ingredients.orEmpty() }.distinctBy { same(it) }

    fun tick(s: State, id: Long): State = s.copy(shop = s.shop.map { if (it.id == id) it.copy(done = !it.done) else it })
    fun removeShop(s: State, id: Long): State = s.copy(shop = s.shop.filter { it.id != id })
    fun clearTicked(s: State): State = s.copy(shop = s.shop.filter { !it.done })

    /** The list as text to send: only the things that you still need. */
    fun shareText(shop: List<Shop>): String = shop.filter { !it.done }.let { l ->
        if (l.isEmpty()) "" else "Shopping list\n" + l.joinToString("\n") { "- ${it.name}" }
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.meals)
    @Synchronized fun change(f: (State) -> State) { s.meals = write(f(state())) }
    fun plan(day: LocalDate, name: String) = change { plan(it, day, name, Time.todayDate()) }
    fun saveMeal(id: Long, name: String, ingredients: List<String>) = change { saveMeal(it, id, name, ingredients, Time.now()) }
    fun addShop(names: List<String>) = change { addShop(it, names, Time.now()) }
}
