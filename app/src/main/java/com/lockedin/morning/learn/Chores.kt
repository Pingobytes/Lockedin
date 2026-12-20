package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Chores: each one comes back after some days.
 * Stored as JSON in Settings: [{"id", "n", "e": every days, "d": last done date, "p": the date before that}].
 */
object Chores {
    const val MAX = 40
    const val MAX_NAME = 40
    val EVERY = listOf(1 to "Daily", 2 to "2 days", 3 to "3 days", 7 to "Weekly", 14 to "2 weeks", 30 to "Monthly", 90 to "3 months")
    /** Ideas for an empty list. */
    val IDEAS = listOf("Dishes" to 1, "Wipe the kitchen" to 2, "Vacuum" to 7, "Bathroom" to 7, "Take out bins" to 7, "Change sheets" to 14, "Clean the fridge" to 30)
    /** The length of the ten minute tidy. */
    const val TIDY_MS = 10 * 60_000L

    data class Chore(val id: Long, val name: String, val every: Int, val done: String = "", val before: String = "") {
        /** Days after the due day: 0 = due today, under 0 = not yet. A new chore is due now. */
        fun late(today: LocalDate): Long = Time.parse(done)?.let { ChronoUnit.DAYS.between(it.plusDays(every.toLong()), today) } ?: 0L
        fun due(today: LocalDate) = late(today) >= 0
        fun doneOn(today: LocalDate) = done == today.toString()
    }

    // ---- Pure helpers ----

    fun read(json: String): List<Chore> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { n ->
            val x = a.optJSONObject(n) ?: return@mapNotNull null
            Chore(x.optLong("id"), x.optString("n", ""), x.optInt("e", 7).coerceAtLeast(1), x.optString("d", ""), x.optString("p", "")).takeIf { it.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<Chore>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("e", it.every).put("d", it.done).put("p", it.before)) }
    }.toString()

    fun add(list: List<Chore>, name: String, every: Int, now: Long): List<Chore> {
        val n = name.replace('\n', ' ').trim().take(MAX_NAME)
        if (n.isEmpty() || list.size >= MAX || list.any { it.name.equals(n, ignoreCase = true) }) return list
        return list + Chore(maxOf(now, (list.maxOfOrNull { it.id } ?: 0L) + 1), n, every.coerceAtLeast(1))
    }

    fun remove(list: List<Chore>, id: Long) = list.filter { it.id != id }
    fun done(list: List<Chore>, id: Long, today: LocalDate) =
        list.map { if (it.id == id && !it.doneOn(today)) it.copy(done = today.toString(), before = it.done) else it }
    fun undo(list: List<Chore>, id: Long, today: LocalDate) =
        list.map { if (it.id == id && it.doneOn(today)) it.copy(done = it.before, before = "") else it }

    /** The due chores, the latest first. */
    fun due(list: List<Chore>, today: LocalDate): List<Chore> = list.filter { it.due(today) }.sortedByDescending { it.late(today) }

    /** How tidy the house is: 1 = nothing is due, 0 = all is due. */
    fun tidiness(list: List<Chore>, today: LocalDate): Float = if (list.isEmpty()) 1f else 1f - due(list, today).size.toFloat() / list.size

    /** The chore of the ten minute tidy: the latest due one that you did not skip. After all were skipped, they come again. */
    fun next(list: List<Chore>, today: LocalDate, skipped: List<Long>): Chore? {
        val due = due(list, today)
        return due.firstOrNull { it.id !in skipped } ?: due.minByOrNull { skipped.lastIndexOf(it.id) }
    }

    /** The daily notice, or null when nothing is due. */
    fun notice(list: List<Chore>, today: LocalDate): Pair<String, String>? {
        val d = due(list, today)
        if (d.isEmpty()) return null
        return "🧹 Chores for today" to if (d.size <= 3) d.joinToString(", ") { it.name } else "${d.take(2).joinToString(", ") { it.name }} and ${d.size - 2} more"
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Chore> = read(s.chores)
    @Synchronized fun change(f: (List<Chore>) -> List<Chore>) { s.chores = write(f(all())) }
    fun add(name: String, every: Int) = change { add(it, name, every, Time.now()) }
    fun done(id: Long) = change { done(it, id, Time.todayDate()) }
}
