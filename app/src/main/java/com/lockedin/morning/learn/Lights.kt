package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Traffic lights: you mark each chapter of an exam red, amber or green.
 * Stored as JSON in Settings: [{"id": examId, "c": {"Chapter 1": 1}}]. 1 = red, 2 = amber, 3 = green.
 */
object Lights {
    const val MAX_EXAMS = 30

    /** [rank]: the lowest one is studied first. A chapter with no mark comes before a green one. */
    enum class Light(val label: String, val rank: Int) {
        None("Not marked", 2), Red("Red", 0), Amber("Amber", 1), Green("Green", 3);

        /** One tap: none, red, amber, green, and then none again. */
        fun next() = values()[(ordinal + 1) % values().size]
    }

    private fun readAll(json: String): List<Pair<String, Map<String, Light>>> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id", "").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val c = o.optJSONObject("c") ?: JSONObject()
            val map = buildMap {
                c.keys().forEach { name ->
                    val l = Light.values().getOrNull(c.optInt(name, 0))
                    if (l != null && l != Light.None) put(name, l)
                }
            }
            id to map
        }.distinctBy { it.first }
    }.getOrDefault(emptyList())

    fun of(json: String, examId: String): Map<String, Light> = readAll(json).firstOrNull { it.first == examId }?.second ?: emptyMap()

    fun cycle(json: String, examId: String, chapter: String): String {
        val all = readAll(json)
        val map = all.firstOrNull { it.first == examId }?.second.orEmpty().toMutableMap()
        val next = (map[chapter] ?: Light.None).next()
        if (next == Light.None) map.remove(chapter) else map[chapter] = next
        val list = all.filter { it.first != examId } + (examId to map)
        return JSONArray().also { a ->
            list.takeLast(MAX_EXAMS).forEach { (id, m) ->
                val c = JSONObject()
                m.forEach { (name, l) -> c.put(name, l.ordinal) }
                a.put(JSONObject().put("id", id).put("c", c))
            }
        }.toString()
    }

    /**
     * The last day on which you studied each chapter: the day you ticked it, a re-read, or a study session with its name.
     * [sessions] = subject and day of each study session.
     */
    fun lastStudied(e: Exams.Exam, passes: Map<String, List<LocalDate>>, sessions: List<Pair<String, String>>): Map<String, LocalDate> =
        buildMap {
            for (c in e.chapters) {
                val subject = e.label(c.name)
                val days = listOfNotNull(Time.parse(c.done)) + passes[c.name].orEmpty() +
                    sessions.filter { it.first == subject }.mapNotNull { Time.parse(it.second) }
                days.maxOrNull()?.let { put(c.name, it) }
            }
        }

    /** Red before amber before green. Then the one that you did not study for the longest time (never is the longest). */
    fun pick(chapters: List<String>, lights: Map<String, Light>, last: Map<String, LocalDate>): String? =
        chapters.minWithOrNull(compareBy<String> { (lights[it] ?: Light.None).rank }.thenBy { last[it] ?: LocalDate.MIN })

    // ---- With Settings ----

    private val s get() = App.settings
    fun of(examId: String): Map<String, Light> = of(s.lights, examId)
    @Synchronized fun cycle(examId: String, chapter: String) { s.lights = cycle(s.lights, examId, chapter) }
}
