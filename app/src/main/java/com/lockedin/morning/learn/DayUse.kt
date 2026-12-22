package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject

/** The day as a picture: which app was open, minute by minute. All of this is pure. core/Usage.kt reads the events of the phone. */
object DayUse {
    const val KEEP = 35
    private const val HOUR = 3_600_000L

    /** Something the phone wrote down: an app page came to the front ([on]), left it, or (with an empty [pkg]) the screen went off. */
    data class Event(val t: Long, val pkg: String, val page: String, val on: Boolean)
    data class Span(val pkg: String, val from: Long, val to: Long) { val ms get() = to - from }

    /** One app at a time. A page that never says goodbye ends when the next one comes, or when the screen goes off. */
    fun spans(events: List<Event>, start: Long, end: Long, skip: Set<String> = emptySet()): List<Span> {
        val out = mutableListOf<Span>()
        var now: Event? = null
        fun close(t: Long) {
            val e = now ?: return
            now = null
            val a = maxOf(e.t, start); val b = minOf(t, end)
            if (b <= a || e.pkg in skip) return
            val last = out.lastOrNull()
            // The next page of the same app: one span.
            if (last != null && last.pkg == e.pkg && a - last.to < 2_000) out[out.lastIndex] = last.copy(to = b) else out.add(Span(e.pkg, a, b))
        }
        events.sortedBy { it.t }.forEach { e ->
            if (e.pkg.isEmpty()) close(e.t)
            else if (e.on) { close(e.t); now = e }
            else if (now?.pkg == e.pkg && now?.page == e.page) close(e.t)
        }
        close(end)
        return out.filter { it.ms >= 1_000 }
    }

    /** A piece of one hour: from and to are parts of the hour, 0 to 1. */
    data class Piece(val pkg: String, val from: Float, val to: Float)

    /** 24 lists, one for each hour after [start]. */
    fun hours(spans: List<Span>, start: Long): List<List<Piece>> {
        val out = List(24) { mutableListOf<Piece>() }
        spans.forEach { s ->
            var t = s.from
            while (t < s.to) {
                val h = ((t - start) / HOUR).toInt()
                if (h !in 0..23) break
                val from = start + h * HOUR
                val e = minOf(s.to, from + HOUR)
                out[h].add(Piece(s.pkg, (t - from) / HOUR.toFloat(), (e - from) / HOUR.toFloat()))
                t = e
            }
        }
        return out
    }
    fun minutes(hour: List<Piece>): Int = Math.round(hour.sumOf { (it.to - it.from).toDouble() } * 60).toInt()

    fun byApp(spans: List<Span>): List<Pair<String, Long>> = spans.groupBy { it.pkg }.map { (p, l) -> p to l.sumOf { it.ms } }.sortedByDescending { it.second }

    data class Facts(val totalMs: Long, val worstHour: Int, val worstMin: Int, val quietFrom: Long, val quietTo: Long, val longest: Span?)

    /** The longest time without the phone counts only between the first and the last use: the night does not win. */
    fun facts(spans: List<Span>, start: Long): Facts {
        val per = hours(spans, start).map(::minutes)
        val worst = per.indices.maxByOrNull { per[it] } ?: 0
        val gap = spans.zipWithNext().maxByOrNull { (a, b) -> b.from - a.to }
        return Facts(spans.sumOf { it.ms }, worst, per[worst], gap?.first?.to ?: 0L, gap?.second?.from ?: 0L, spans.maxByOrNull { it.ms })
    }

    // ------------------------------------------------------------------ the days before

    data class Day(val day: String, val minutes: Int, val top: String, val topMin: Int)

    fun days(json: String): List<Day> = try {
        val a = JSONArray(json.ifBlank { "[]" })
        (0 until a.length()).map { a.getJSONObject(it) }.map { Day(it.getString("d"), it.getInt("m"), it.optString("a"), it.optInt("t")) }.sortedBy { it.day }
    } catch (_: Exception) { emptyList() }

    fun put(json: String, new: List<Day>): String = JSONArray().also { a ->
        (days(json).associateBy { it.day } + new.associateBy { it.day }).values.sortedBy { it.day }.takeLast(KEEP)
            .forEach { a.put(JSONObject().put("d", it.day).put("m", it.minutes).put("a", it.top).put("t", it.topMin)) }
    }.toString()

    /** The day with the least phone time. A day with almost no data was most likely a day without the phone's records. */
    fun best(days: List<Day>): Day? = days.filter { it.minutes >= 5 }.takeIf { it.size >= 2 }?.minByOrNull { it.minutes }

    /** "less than usual" and so on, from the days before. */
    fun compare(minutes: Int, before: List<Day>): String {
        val l = before.filter { it.minutes >= 5 }.takeLast(7)
        if (l.size < 2) return ""
        val usual = l.map { it.minutes }.average().toInt()
        val d = minutes - usual
        return if (kotlin.math.abs(d) < maxOf(10, usual / 12)) "About the same as usual" else "${time(kotlin.math.abs(d))} ${if (d < 0) "less" else "more"} than usual"
    }
    fun time(min: Int): String = if (min < 60) "$min min" else if (min % 60 == 0) "${min / 60} h" else "${min / 60} h ${min % 60} min"
}
