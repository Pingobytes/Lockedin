package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

/**
 * Instead of that: your own small things to do in place of scrolling. The block screen shows one.
 * Stored as JSON in Settings: {"l": [text], "d": [time of each "I did it"]}.
 */
object Instead {
    const val MAX = 20
    const val MAX_TEXT = 60
    const val MAX_DONE = 300

    val SUGGESTIONS = listOf("Drink a glass of water", "Stretch your arms", "Step outside", "Look out of a window", "Take 10 slow breaths", "Tidy one thing", "Make your bed", "Say hello to someone near you")

    /** The drawing that goes with a text. */
    enum class Art { Water, Stretch, Outside, Window, Breathe, Tidy, People, Spark }

    data class State(val list: List<String> = emptyList(), val done: List<Long> = emptyList())

    // ---- Pure helpers ----

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val l = o.optJSONArray("l") ?: JSONArray()
        val d = o.optJSONArray("d") ?: JSONArray()
        State((0 until l.length()).map { l.optString(it, "") }.filter { it.isNotBlank() }, (0 until d.length()).map { d.optLong(it) })
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject().put("l", JSONArray(s.list)).put("d", JSONArray(s.done)).toString()

    private fun clean(text: String) = text.replace('\n', ' ').trim().take(MAX_TEXT)

    fun add(json: String, text: String): String {
        val t = clean(text)
        val s = read(json)
        if (t.isEmpty() || s.list.size >= MAX || s.list.any { it.equals(t, true) }) return json
        return write(s.copy(list = s.list + t))
    }

    fun remove(json: String, text: String): String = read(json).let { s -> write(s.copy(list = s.list - text)) }

    fun did(json: String, now: Long): String = read(json).let { s -> write(s.copy(done = (s.done + now).takeLast(MAX_DONE))) }

    /** Times done from Monday of the week of [today]. */
    fun thisWeek(json: String, today: LocalDate, zone: ZoneId): Int {
        val from = Subjects.monday(today).atStartOfDay(zone).toInstant().toEpochMilli()
        val to = Subjects.monday(today).plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        return read(json).done.count { it in from until to }
    }

    fun art(text: String): Art {
        val words = text.lowercase().split(Regex("[^a-z]+"))
        fun has(vararg w: String) = words.any { x -> w.any { x.startsWith(it) } }
        return when {
            has("water", "drink", "tea", "glass") -> Art.Water
            has("stretch", "squat", "jump", "dance", "exercise", "push") -> Art.Stretch
            has("window", "look", "sky") -> Art.Window
            has("outside", "walk", "step", "air", "garden") -> Art.Outside
            has("breath", "pray", "meditat", "calm") -> Art.Breathe
            has("tidy", "bed", "clean", "wash", "dish") -> Art.Tidy
            has("hello", "talk", "call", "someone", "friend", "mum", "dad", "hug") -> Art.People
            else -> Art.Spark
        }
    }

    // ---- With Settings ----

    private val s get() = App.settings
    fun list(): List<String> = read(s.instead).list
    fun pick(): String? = list().randomOrNull()
    fun thisWeek(): Int = thisWeek(s.instead, Time.todayDate(), Time.zone())
    @Synchronized fun add(text: String) { s.instead = add(s.instead, text) }
    @Synchronized fun remove(text: String) { s.instead = remove(s.instead, text) }
    @Synchronized fun did() { s.instead = did(s.instead, Time.now()) }
}
