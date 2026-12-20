package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Care: your pets and plants, each with tasks that come back after some days.
 * Stored as JSON in Settings: [{"id", "n", "k": kind, "t": [{"id", "n", "e": every days, "d": last done, "p": the date before that}]}].
 */
object Care {
    const val MAX = 20
    const val MAX_TASKS = 10
    const val MAX_NAME = 30
    enum class Kind(val label: String, val tasks: List<Pair<String, Int>>) {
        Dog("Dog", listOf("Feed" to 1, "Water" to 1, "Walk" to 1)),
        Cat("Cat", listOf("Feed" to 1, "Water" to 1, "Litter" to 2)),
        Fish("Fish", listOf("Feed" to 1, "Change water" to 14)),
        Bird("Bird", listOf("Feed" to 1, "Water" to 1, "Clean cage" to 7)),
        Small("Small pet", listOf("Feed" to 1, "Water" to 1, "Clean cage" to 7)),
        Plant("Plant", listOf("Water" to 3, "Feed" to 30)),
        Other("Other", listOf("Feed" to 1)),
    }
    val EVERY = listOf(1 to "Daily", 2 to "2 days", 3 to "3 days", 7 to "Weekly", 14 to "2 weeks", 30 to "Monthly", 90 to "3 months")

    data class Task(val id: Long, val name: String, val every: Int, val done: String = "", val before: String = "") {
        /** Days after the due day: 0 = due today, under 0 = not yet. A new task is due now. */
        fun late(today: LocalDate): Long = Time.parse(done)?.let { ChronoUnit.DAYS.between(it.plusDays(every.toLong()), today) } ?: 0L
        fun due(today: LocalDate) = late(today) >= 0
        fun doneOn(today: LocalDate) = done == today.toString()
    }
    enum class Mood { Happy, Waiting, Sad }
    data class One(val id: Long, val name: String, val kind: Kind, val tasks: List<Task>) {
        /** Happy: nothing is due. Waiting: something is due today. Sad: something is late. */
        fun mood(today: LocalDate): Mood = when {
            tasks.any { it.late(today) > 0 } -> Mood.Sad
            tasks.any { it.due(today) } -> Mood.Waiting
            else -> Mood.Happy
        }
    }

    // ---- Pure helpers ----

    fun read(json: String): List<One> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optJSONArray("t") ?: JSONArray()
            One(o.optLong("id"), o.optString("n", ""), Kind.values().firstOrNull { it.name == o.optString("k") } ?: Kind.Other,
                (0 until t.length()).mapNotNull { n ->
                    val x = t.optJSONObject(n) ?: return@mapNotNull null
                    Task(x.optLong("id"), x.optString("n", ""), x.optInt("e", 1).coerceAtLeast(1), x.optString("d", ""), x.optString("p", "")).takeIf { it.name.isNotBlank() }
                }).takeIf { it.name.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<One>): String = JSONArray().also { a ->
        list.forEach { o ->
            val t = JSONArray()
            o.tasks.forEach { t.put(JSONObject().put("id", it.id).put("n", it.name).put("e", it.every).put("d", it.done).put("p", it.before)) }
            a.put(JSONObject().put("id", o.id).put("n", o.name).put("k", o.kind.name).put("t", t))
        }
    }.toString()

    private fun clean(name: String) = name.replace('\n', ' ').trim().take(MAX_NAME)

    /** A new pet or plant gets the usual tasks of its kind. You can remove them and add your own. */
    fun add(list: List<One>, name: String, kind: Kind, now: Long): List<One> {
        val n = clean(name)
        if (n.isEmpty() || list.size >= MAX) return list
        val id = maxOf(now, (list.maxOfOrNull { it.id } ?: 0L) + 1)
        return list + One(id, n, kind, kind.tasks.mapIndexed { i, (t, e) -> Task(i + 1L, t, e) })
    }
    fun remove(list: List<One>, id: Long) = list.filter { it.id != id }

    private fun on(list: List<One>, id: Long, f: (One) -> One) = list.map { if (it.id == id) f(it) else it }

    fun addTask(list: List<One>, id: Long, name: String, every: Int) = on(list, id) { o ->
        val n = clean(name)
        if (n.isEmpty() || o.tasks.size >= MAX_TASKS || o.tasks.any { it.name.equals(n, ignoreCase = true) }) o
        else o.copy(tasks = o.tasks + Task((o.tasks.maxOfOrNull { it.id } ?: 0L) + 1, n, every.coerceAtLeast(1)))
    }
    fun removeTask(list: List<One>, id: Long, task: Long) = on(list, id) { o -> o.copy(tasks = o.tasks.filter { it.id != task }) }
    fun done(list: List<One>, id: Long, task: Long, today: LocalDate) = on(list, id) { o ->
        o.copy(tasks = o.tasks.map { if (it.id == task && !it.doneOn(today)) it.copy(done = today.toString(), before = it.done) else it })
    }
    fun undo(list: List<One>, id: Long, task: Long, today: LocalDate) = on(list, id) { o ->
        o.copy(tasks = o.tasks.map { if (it.id == task && it.doneOn(today)) it.copy(done = it.before, before = "") else it })
    }

    fun dueCount(list: List<One>, today: LocalDate): Int = list.sumOf { o -> o.tasks.count { it.due(today) } }

    /** The daily notice, or null when nothing is due. */
    fun notice(list: List<One>, today: LocalDate): Pair<String, String>? {
        val d = list.flatMap { o -> o.tasks.filter { it.due(today) }.map { "${o.name}: ${it.name}" } }
        if (d.isEmpty()) return null
        return "🌱 Care for today" to if (d.size <= 3) d.joinToString(", ") else "${d.take(2).joinToString(", ")} and ${d.size - 2} more"
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<One> = read(s.care)
    @Synchronized fun change(f: (List<One>) -> List<One>) { s.care = write(f(all())) }
    fun add(name: String, kind: Kind) = change { add(it, name, kind, Time.now()) }
    fun done(id: Long, task: Long) = change { done(it, id, task, Time.todayDate()) }
}
