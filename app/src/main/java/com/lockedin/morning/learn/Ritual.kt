package com.lockedin.morning.learn

import com.lockedin.morning.App
import org.json.JSONArray
import org.json.JSONObject

/** Start ritual: a short list to do before you study. Stored as JSON in Settings: {"on": true, "items": [...]}. */
object Ritual {
    const val MAX_ITEMS = 6
    const val MAX_TEXT = 60
    val SUGGESTED = listOf("Water on the desk", "Phone face down", "One goal written", "Desk clear")

    /** Off until you switch it on. */
    data class State(val on: Boolean = false, val items: List<String> = SUGGESTED) {
        /** The list shows only when it is on and has something on it. */
        val shows get() = on && items.isNotEmpty()
    }

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val a = o.getJSONArray("items")
        State(o.optBoolean("on"), (0 until a.length()).map { a.getString(it) }.take(MAX_ITEMS))
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject().put("on", s.on).put("items", JSONArray(s.items)).toString()

    /** Adds a step. An empty one, a double one or a seventh one changes nothing. */
    fun add(s: State, text: String): State {
        val t = text.replace('\n', ' ').trim().take(MAX_TEXT)
        if (t.isEmpty() || s.items.size >= MAX_ITEMS || s.items.any { it.equals(t, ignoreCase = true) }) return s
        return s.copy(items = s.items + t)
    }

    fun remove(s: State, text: String) = s.copy(items = s.items - text)

    fun state(): State = read(App.settings.ritual)
    fun save(s: State) { App.settings.ritual = write(s) }
}
