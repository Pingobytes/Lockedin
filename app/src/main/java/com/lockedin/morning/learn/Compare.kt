package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject

/**
 * Compare two things: points that only the first has, that both have, and that only the second has.
 * Stored as JSON in Settings: [{"id": 1, "a": first, "b": second, "p": [{"t": point, "w": part}]}].
 */
object Compare {
    const val MAX_SETS = 30
    const val MAX_NAME = 30
    const val MAX_POINT = 100
    /** In each of the three parts. */
    const val MAX_PER_PART = 12

    const val FIRST = 0
    const val BOTH = 1
    const val SECOND = 2

    data class Point(val text: String, val part: Int)
    data class Duo(val id: Long, val first: String, val second: String, val points: List<Point> = emptyList()) {
        val title get() = "$first and $second"
        fun name(part: Int) = when (part) { FIRST -> first; SECOND -> second; else -> "Both" }
        fun count(part: Int) = points.count { it.part == part }
    }

    private fun short(s: String, max: Int) = s.replace(Regex("\\s+"), " ").trim().take(max).trim()

    /** Why these two names cannot be used, or null. */
    fun problem(first: String, second: String): String? {
        val a = short(first, MAX_NAME)
        val b = short(second, MAX_NAME)
        return when {
            a.isEmpty() || b.isEmpty() -> "Type both names."
            a.equals(b, true) -> "Type two different names."
            a.equals("both", true) || b.equals("both", true) -> "Do not use \"Both\" as a name."
            else -> null
        }
    }

    fun all(json: String): List<Duo> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optLong("id", 0L).takeIf { it > 0 } ?: return@mapNotNull null
            val first = short(o.optString("a", ""), MAX_NAME)
            val second = short(o.optString("b", ""), MAX_NAME)
            if (first.isEmpty() || second.isEmpty()) return@mapNotNull null
            val arr = o.optJSONArray("p") ?: JSONArray()
            var duo = Duo(id, first, second)
            for (k in 0 until arr.length()) arr.optJSONObject(k)?.let { duo = with(duo, it.optString("t", ""), it.optInt("w", -1)) }
            duo
        }.distinctBy { it.id }.take(MAX_SETS)
    }.getOrDefault(emptyList())

    private fun write(list: List<Duo>): String = JSONArray().also { a ->
        list.forEach { d ->
            val points = JSONArray()
            d.points.forEach { points.put(JSONObject().put("t", it.text).put("w", it.part)) }
            a.put(JSONObject().put("id", d.id).put("a", d.first).put("b", d.second).put("p", points))
        }
    }.toString()

    /** Gives the new JSON and the id of the new pair, or id 0 when nothing was saved. */
    fun add(json: String, first: String, second: String): Pair<String, Long> {
        val list = all(json)
        if (problem(first, second) != null || list.size >= MAX_SETS) return json to 0L
        val id = (list.maxOfOrNull { it.id } ?: 0L) + 1L
        return write(list + Duo(id, short(first, MAX_NAME), short(second, MAX_NAME))) to id
    }

    /** The pair with one more point. It does not change for an empty text, a text that is there, or a full part. */
    fun with(d: Duo, text: String, part: Int): Duo {
        val t = short(text, MAX_POINT)
        if (t.isEmpty() || part !in FIRST..SECOND || d.count(part) >= MAX_PER_PART || d.points.any { it.text.equals(t, true) }) return d
        return d.copy(points = d.points + Point(t, part))
    }

    fun addPoint(json: String, id: Long, text: String, part: Int): String = write(all(json).map { if (it.id == id) with(it, text, part) else it })

    fun removePoint(json: String, id: Long, text: String): String =
        write(all(json).map { d -> if (d.id == id) d.copy(points = d.points.filter { it.text != text }) else d })

    fun delete(json: String, id: Long): String = write(all(json).filter { it.id != id })

    /** One flashcard for each point: question to answer. */
    fun cards(d: Duo): List<Pair<String, String>> = d.points.map { p ->
        "${d.first}, ${d.second} or both?\n${p.text}" to if (p.part == BOTH) "Both: ${d.title}" else d.name(p.part)
    }
}
