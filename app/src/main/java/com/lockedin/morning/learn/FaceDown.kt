package com.lockedin.morning.learn

import com.lockedin.morning.App
import org.json.JSONObject

/**
 * Face down: the time that the phone lies on its screen.
 * The totals are stored as JSON in Settings: {"t": all seconds, "b": best run, "n": runs}.
 */
object FaceDown {
    /** Gravity on the z axis, in m/s². Face up is about +9.8, screen down about -9.8. */
    const val DOWN_Z = -8f
    /** It must rise above this to count as picked up. The gap stops a flicker. */
    const val UP_Z = -6f
    const val DEBOUNCE_MS = 800L
    /** A run shorter than this is not stored. */
    const val MIN_RUN_SEC = 5

    /** [since] = when the counting began. [runMs] is set at the one step where the phone was picked up. */
    data class State(val down: Boolean = false, val since: Long = 0L, val changeAt: Long = -1L, val runMs: Long = -1L)

    /** One sample of the sensor. A new side must hold for [DEBOUNCE_MS] before it counts. */
    fun step(s: State, z: Float, now: Long): State {
        val other = if (s.down) z > UP_Z else z <= DOWN_Z
        if (!other) return s.copy(changeAt = -1L, runMs = -1L)
        val at = if (s.changeAt < 0) now else s.changeAt
        if (now - at < DEBOUNCE_MS) return s.copy(changeAt = at, runMs = -1L)
        // The run ends when the pick-up began, not when it was sure.
        return if (s.down) State(runMs = (at - s.since).coerceAtLeast(0)) else State(down = true, since = now)
    }

    data class Stats(val total: Int = 0, val best: Int = 0, val runs: Int = 0)

    fun read(json: String): Stats = runCatching {
        val o = JSONObject(json)
        Stats(o.optInt("t"), o.optInt("b"), o.optInt("n"))
    }.getOrDefault(Stats())

    fun record(json: String, sec: Int): String {
        if (sec < MIN_RUN_SEC) return json
        val s = read(json)
        return JSONObject().put("t", s.total + sec).put("b", maxOf(s.best, sec)).put("n", s.runs + 1).toString()
    }

    fun stats(): Stats = read(App.settings.faceDown)
    @Synchronized fun record(sec: Int) { App.settings.faceDown = record(App.settings.faceDown, sec) }
}
