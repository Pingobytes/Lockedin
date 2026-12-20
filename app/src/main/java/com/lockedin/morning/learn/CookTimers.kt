package com.lockedin.morning.learn

import com.lockedin.morning.App
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cook timers: several named countdowns at once. [end] is a clock time, so that a timer goes on when the app is closed.
 * Stored as JSON in Settings: [{"id", "n", "e": end, "m": length in ms, "r": rang}].
 */
object CookTimers {
    const val MAX = 8
    const val MAX_NAME = 30
    val MINUTES = listOf(1, 3, 5, 10, 15, 20, 30, 45, 60)
    val LENGTHS = 1..600
    /** A timer that ended longer ago than this (the phone was off) gives no sound any more. */
    private const val LATE = 6 * 3_600_000L

    data class Timer(val id: Long, val name: String, val end: Long, val length: Long, val rang: Boolean = false) {
        fun leftMs(now: Long) = (end - now).coerceIn(0, length)
        fun done(now: Long) = now >= end
    }

    // ---- Pure helpers ----

    fun read(json: String): List<Timer> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { n ->
            val x = a.optJSONObject(n) ?: return@mapNotNull null
            Timer(x.optLong("id"), x.optString("n", "Timer"), x.optLong("e"), x.optLong("m"), x.optBoolean("r")).takeIf { it.length > 0 }
        }
    }.getOrDefault(emptyList())

    fun write(list: List<Timer>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("e", it.end).put("m", it.length).put("r", it.rang)) }
    }.toString()

    /** The list with a new timer, or null when it is full. */
    fun add(list: List<Timer>, name: String, minutes: Int, now: Long): List<Timer>? {
        if (list.size >= MAX) return null
        val n = name.replace('\n', ' ').trim().take(MAX_NAME).ifEmpty { "Timer ${list.size + 1}" }
        val ms = minutes.coerceIn(LENGTHS) * 60_000L
        return list + Timer(maxOf(now, (list.maxOfOrNull { it.id } ?: 0L) + 1), n, now + ms, ms)
    }

    /** Should this timer make a sound now? */
    fun mustRing(t: Timer, now: Long) = !t.rang && t.done(now) && now - t.end < LATE

    // ---- With Settings ----

    private val s get() = App.settings
    fun all(): List<Timer> = read(s.cookTimers)
    @Synchronized fun save(list: List<Timer>) { s.cookTimers = write(list) }

    /** Marks the timer as rung. Returns it only the first time, so that it rings once. */
    @Synchronized fun claim(id: Long, now: Long): Timer? {
        val list = all()
        val t = list.firstOrNull { it.id == id && mustRing(it, now) } ?: return null
        save(list.map { if (it.id == id) it.copy(rang = true) else it })
        return t
    }
}
