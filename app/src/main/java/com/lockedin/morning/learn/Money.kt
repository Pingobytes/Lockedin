package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/**
 * Money: a spending log, a monthly budget for each category, savings goals and bills. You type all of it.
 * Amounts are whole numbers in the smallest unit of the money (see [WaitBuy.parse] and [WaitBuy.money]).
 * Stored as JSON in Settings: {"s": [{"id", "a", "c", "n", "d": day}], "b": {category: budget},
 * "g": [{"id", "n", "t": target, "v": saved}], "r": [{"id", "n", "a", "d": day of the month}]}.
 */
object Money {
    val CATEGORIES = listOf("Food", "Home", "Travel", "Fun", "Health", "Shopping", "Other")
    const val MAX_SPENDS = 2000
    const val MAX_GOALS = 12
    const val MAX_BILLS = 40
    const val MAX_NAME = 40

    data class Spend(val id: Long, val amount: Long, val category: String, val note: String, val day: String)
    data class Goal(val id: Long, val name: String, val target: Long, val saved: Long) {
        val fill: Float get() = if (target <= 0) 0f else (saved.toDouble() / target).toFloat().coerceIn(0f, 1f)
        val full get() = target in 1..saved
    }
    data class Bill(val id: Long, val name: String, val amount: Long, val day: Int) {
        /** The next due day, today included. Day 31 is the last day of a shorter month. */
        fun next(today: LocalDate): LocalDate {
            val m = YearMonth.from(today)
            val here = m.atDay(minOf(day, m.lengthOfMonth()))
            if (!here.isBefore(today)) return here
            val n = m.plusMonths(1)
            return n.atDay(minOf(day, n.lengthOfMonth()))
        }
    }
    data class State(val spends: List<Spend> = emptyList(), val budgets: Map<String, Long> = emptyMap(), val goals: List<Goal> = emptyList(), val bills: List<Bill> = emptyList())

    // ---- Pure helpers ----

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        fun <T> list(key: String, f: (JSONObject) -> T?): List<T> {
            val a = o.optJSONArray(key) ?: JSONArray()
            return (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(f) }
        }
        val b = o.optJSONObject("b") ?: JSONObject()
        State(
            list("s") { Spend(it.optLong("id"), it.optLong("a"), it.optString("c", "Other"), it.optString("n", ""), it.optString("d", "")).takeIf { s -> s.amount > 0 } },
            b.keys().asSequence().associateWith { b.optLong(it) }.filterValues { it > 0 },
            list("g") { Goal(it.optLong("id"), it.optString("n", ""), it.optLong("t"), it.optLong("v")).takeIf { g -> g.name.isNotBlank() } },
            list("r") { Bill(it.optLong("id"), it.optString("n", ""), it.optLong("a"), it.optInt("d", 1).coerceIn(1, 31)).takeIf { r -> r.name.isNotBlank() } },
        )
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject()
        .put("s", JSONArray().also { a -> s.spends.forEach { a.put(JSONObject().put("id", it.id).put("a", it.amount).put("c", it.category).put("n", it.note).put("d", it.day)) } })
        .put("b", JSONObject().also { b -> s.budgets.forEach { (k, v) -> b.put(k, v) } })
        .put("g", JSONArray().also { a -> s.goals.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("t", it.target).put("v", it.saved)) } })
        .put("r", JSONArray().also { a -> s.bills.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("a", it.amount).put("d", it.day)) } })
        .toString()

    private fun clean(name: String) = name.replace('\n', ' ').trim().take(MAX_NAME)
    private fun id(now: Long, last: Long?) = maxOf(now, (last ?: 0L) + 1)
    private fun cap(v: Long) = v.coerceIn(0, WaitBuy.MAX_PRICE)

    fun spend(s: State, amount: Long, category: String, note: String, today: LocalDate, now: Long): State {
        if (amount <= 0) return s
        val x = Spend(id(now, s.spends.maxOfOrNull { it.id }), cap(amount), category, clean(note), today.toString())
        return s.copy(spends = (s.spends + x).takeLast(MAX_SPENDS))
    }
    fun unspend(s: State, id: Long) = s.copy(spends = s.spends.filter { it.id != id })

    /** 0 takes the budget away. */
    fun budget(s: State, category: String, amount: Long) =
        s.copy(budgets = if (amount > 0) s.budgets + (category to cap(amount)) else s.budgets - category)

    fun month(s: State, m: YearMonth): List<Spend> = s.spends.filter { it.day.startsWith("$m-") }
    fun total(list: List<Spend>): Long = list.sumOf { it.amount }
    fun byCategory(list: List<Spend>): Map<String, Long> = list.groupBy { it.category }.mapValues { total(it.value) }

    fun addGoal(s: State, name: String, target: Long, now: Long): State {
        val n = clean(name)
        if (n.isEmpty() || target <= 0 || s.goals.size >= MAX_GOALS) return s
        return s.copy(goals = s.goals + Goal(id(now, s.goals.maxOfOrNull { it.id }), n, cap(target), 0))
    }
    /** Puts money in a goal; a minus [amount] takes it out. The goal never goes under 0. */
    fun save(s: State, id: Long, amount: Long) = s.copy(goals = s.goals.map { if (it.id == id) it.copy(saved = cap(it.saved + amount)) else it })
    fun removeGoal(s: State, id: Long) = s.copy(goals = s.goals.filter { it.id != id })

    fun addBill(s: State, name: String, amount: Long, day: Int, now: Long): State {
        val n = clean(name)
        if (n.isEmpty() || day !in 1..31 || s.bills.size >= MAX_BILLS) return s
        return s.copy(bills = s.bills + Bill(id(now, s.bills.maxOfOrNull { it.id }), n, cap(amount), day))
    }
    fun removeBill(s: State, id: Long) = s.copy(bills = s.bills.filter { it.id != id })
    fun billsTotal(s: State): Long = s.bills.sumOf { it.amount }
    /** Bills, the next one first. */
    fun upcoming(s: State, today: LocalDate): List<Bill> = s.bills.sortedBy { it.next(today) }

    /** The notice for bills that are due tomorrow, or null. It has no amounts: it can show on the lock screen. */
    fun notice(s: State, today: LocalDate): Pair<String, String>? {
        val t = today.plusDays(1)
        val d = s.bills.filter { it.next(today) == t }
        if (d.isEmpty()) return null
        return "💳 Due tomorrow" to if (d.size <= 3) d.joinToString(", ") { it.name } else "${d.take(2).joinToString(", ") { it.name }} and ${d.size - 2} more"
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.money)
    @Synchronized fun change(f: (State) -> State) { s.money = write(f(state())) }
    fun spend(amount: Long, category: String, note: String) = change { spend(it, amount, category, note, Time.todayDate(), Time.now()) }
    fun addGoal(name: String, target: Long) = change { addGoal(it, name, target, Time.now()) }
    fun addBill(name: String, amount: Long, day: Int) = change { addBill(it, name, amount, day, Time.now()) }
}
