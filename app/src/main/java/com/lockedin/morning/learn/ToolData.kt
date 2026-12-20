package com.lockedin.morning.learn

import com.lockedin.morning.App
import org.json.JSONArray
import org.json.JSONObject

/** What the Toolbox tools save. All of it is in Settings, so it is part of the backup. */

private fun <T> JSONArray?.objects(f: (JSONObject) -> T?): List<T> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { i -> optJSONObject(i)?.let(f) }

private fun tidy(name: String, max: Int = 40) = name.replace(Regex("\\s+"), " ").trim().take(max)

/** A short list of typed words: the wheel options and the team names. */
object Words {
    fun read(json: String): List<String> = runCatching { val a = JSONArray(json); (0 until a.length()).map { a.getString(it) }.filter { it.isNotBlank() } }.getOrDefault(emptyList())
    fun write(list: List<String>): String = JSONArray(list).toString()
    fun add(list: List<String>, word: String, max: Int): List<String> = tidy(word).let { if (it.isEmpty() || list.size >= max) list else list + it }
}

object Decisions {
    const val MAX = 30
    const val MAX_OPTIONS = 4
    const val MAX_REASONS = 10

    data class Reason(val text: String, val weight: Int, val pro: Boolean)
    data class Option(val name: String, val reasons: List<Reason> = emptyList()) {
        val pros get() = reasons.filter { it.pro }.sumOf { it.weight }
        val cons get() = reasons.filter { !it.pro }.sumOf { it.weight }
        val score get() = pros - cons
    }
    data class Decision(val id: Long, val title: String, val options: List<Option>)

    fun add(list: List<Decision>, title: String, now: Long): List<Decision> {
        val t = tidy(title)
        if (t.isEmpty() || list.size >= MAX) return list
        return listOf(Decision(maxOf(now, (list.maxOfOrNull { it.id } ?: 0) + 1), t, listOf(Option("Option 1"), Option("Option 2")))) + list
    }
    fun on(list: List<Decision>, id: Long, f: (Decision) -> Decision) = list.map { if (it.id == id) f(it) else it }
    fun option(d: Decision, at: Int, f: (Option) -> Option) = d.copy(options = d.options.mapIndexed { i, o -> if (i == at) f(o) else o })
    fun reason(o: Option, text: String, weight: Int, pro: Boolean) =
        tidy(text).let { if (it.isEmpty() || o.reasons.size >= MAX_REASONS) o else o.copy(reasons = o.reasons + Reason(it, weight.coerceIn(1, 3), pro)) }

    /** The place of the one best option. null = a tie, or no reasons yet. */
    fun best(d: Decision): Int? {
        if (d.options.all { it.reasons.isEmpty() }) return null
        val top = d.options.maxOf { it.score }
        return d.options.indices.filter { d.options[it].score == top }.singleOrNull()
    }

    fun read(json: String): List<Decision> = runCatching {
        JSONArray(json).objects { o ->
            Decision(o.optLong("id"), o.optString("t"), o.optJSONArray("o").objects { p ->
                Option(p.optString("n"), p.optJSONArray("r").objects { r -> Reason(r.optString("t"), r.optInt("w", 1).coerceIn(1, 3), r.optBoolean("p")) })
            }.take(MAX_OPTIONS)).takeIf { it.title.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<Decision>): String = JSONArray(list.map { d ->
        JSONObject().put("id", d.id).put("t", d.title).put("o", JSONArray(d.options.map { o ->
            JSONObject().put("n", o.name).put("r", JSONArray(o.reasons.map { JSONObject().put("t", it.text).put("w", it.weight).put("p", it.pro) }))
        }))
    }).toString()

    fun all(): List<Decision> = read(App.settings.decisions)
    @Synchronized fun change(f: (List<Decision>) -> List<Decision>) { App.settings.decisions = write(f(all())) }
}

object Tallies {
    const val MAX = 20
    const val TOP = 999_999
    data class Counter(val id: Long, val name: String, val count: Int = 0)

    fun add(list: List<Counter>, name: String, now: Long): List<Counter> {
        val n = tidy(name)
        if (n.isEmpty() || list.size >= MAX) return list
        return list + Counter(maxOf(now, (list.maxOfOrNull { it.id } ?: 0) + 1), n)
    }
    fun bump(list: List<Counter>, id: Long, by: Int) = list.map { if (it.id == id) it.copy(count = (it.count + by).coerceIn(0, TOP)) else it }
    fun reset(list: List<Counter>, id: Long) = list.map { if (it.id == id) it.copy(count = 0) else it }
    fun remove(list: List<Counter>, id: Long) = list.filter { it.id != id }

    fun read(json: String): List<Counter> = runCatching {
        JSONArray(json).objects { Counter(it.optLong("id"), it.optString("n"), it.optInt("c").coerceIn(0, TOP)).takeIf { c -> c.name.isNotBlank() } }
    }.getOrDefault(emptyList())
    fun write(list: List<Counter>): String = JSONArray(list.map { JSONObject().put("id", it.id).put("n", it.name).put("c", it.count) }).toString()

    fun all(): List<Counter> = read(App.settings.tallies)
    @Synchronized fun change(f: (List<Counter>) -> List<Counter>) { App.settings.tallies = write(f(all())) }
}

/**
 * A stopwatch that runs on with the screen closed: it keeps the start time, not a ticking number.
 * [since] is elapsedRealtime. After a restart that clock starts again, so then [wall] (the date and time) is used.
 */
object Stopwatch {
    const val MAX_LAPS = 99
    data class State(val running: Boolean = false, val acc: Long = 0, val since: Long = 0, val wall: Long = 0, val boot: Int = 0, val laps: List<Long> = emptyList())

    fun restarted(s: State, now: Long, boot: Int) = s.running && (boot != s.boot || now < s.since)
    fun elapsed(s: State, now: Long, wall: Long, boot: Int): Long =
        s.acc + if (!s.running) 0 else if (restarted(s, now, boot)) (wall - s.wall).coerceAtLeast(0) else now - s.since

    fun start(s: State, now: Long, wall: Long, boot: Int) = if (s.running) s else s.copy(running = true, since = now, wall = wall, boot = boot)
    fun stop(s: State, now: Long, wall: Long, boot: Int) = if (!s.running) s else s.copy(running = false, acc = elapsed(s, now, wall, boot), since = 0, wall = 0)
    /** After a restart: count from the new clock. */
    fun rebase(s: State, now: Long, wall: Long, boot: Int) = if (restarted(s, now, boot)) start(stop(s, now, wall, boot), now, wall, boot) else s
    fun lap(s: State, now: Long, wall: Long, boot: Int) = if (!s.running || s.laps.size >= MAX_LAPS) s else s.copy(laps = s.laps + elapsed(s, now, wall, boot))

    /** The length of each lap, first lap first. [State.laps] holds the total time at each lap. */
    fun lengths(s: State) = s.laps.mapIndexed { i, t -> t - if (i == 0) 0 else s.laps[i - 1] }
    /** The places of the fastest and the slowest lap. null with fewer than 2 laps. */
    fun marks(lengths: List<Long>): Pair<Int, Int>? =
        if (lengths.size < 2) null else lengths.indices.minBy { lengths[it] } to lengths.indices.maxBy { lengths[it] }

    fun text(ms: Long): String {
        val t = ms.coerceAtLeast(0) / 10
        val h = t / 360_000
        val rest = "%02d:%02d.%02d".format(java.util.Locale.ROOT, t / 6000 % 60, t / 100 % 60, t % 100)
        return if (h > 0) "$h:$rest" else rest
    }

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val a = o.optJSONArray("l") ?: JSONArray()
        State(o.optBoolean("r"), o.optLong("a"), o.optLong("s"), o.optLong("w"), o.optInt("b"), (0 until a.length()).map { a.getLong(it) })
    }.getOrDefault(State())
    fun write(s: State): String = JSONObject().put("r", s.running).put("a", s.acc).put("s", s.since).put("w", s.wall).put("b", s.boot).put("l", JSONArray(s.laps)).toString()
}
