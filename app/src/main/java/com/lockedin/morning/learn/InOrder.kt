package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject

/**
 * Put in order: a list of steps that you tap in the right order.
 * Stored as JSON in Settings: [{"id": 1, "n": name, "s": [step], "b": best time in ms without a mistake, 0 = none}].
 */
object InOrder {
    const val MIN_STEPS = 3
    const val MAX_STEPS = 10
    const val MAX_LISTS = 30
    const val MAX_NAME = 40
    const val MAX_STEP = 60

    data class Steps(val id: Long, val name: String, val steps: List<String>, val best: Long = 0)

    fun lines(text: String): List<String> = text.lines().map { it.trim().take(MAX_STEP).trim() }.filter { it.isNotEmpty() }

    /** Why this list cannot be saved, or null. */
    fun problem(name: String, text: String): String? {
        val n = lines(text).size
        return when {
            name.isBlank() -> "Type a name for the list."
            n < MIN_STEPS -> "Type at least $MIN_STEPS steps, one on each line."
            n > MAX_STEPS -> "Use $MAX_STEPS steps or fewer. You have $n."
            lines(text).distinct().size == 1 -> "Type steps that are not all the same."
            else -> null
        }
    }

    fun all(json: String): List<Steps> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optLong("id", 0L).takeIf { it > 0 } ?: return@mapNotNull null
            val s = o.optJSONArray("s") ?: return@mapNotNull null
            val steps = lines((0 until s.length()).joinToString("\n") { s.optString(it, "").replace('\n', ' ') }).take(MAX_STEPS)
            if (steps.size < MIN_STEPS) return@mapNotNull null
            Steps(id, o.optString("n", "").trim().take(MAX_NAME).ifEmpty { "My list" }, steps, o.optLong("b", 0L).coerceAtLeast(0))
        }.distinctBy { it.id }.take(MAX_LISTS)
    }.getOrDefault(emptyList())

    private fun write(list: List<Steps>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("s", JSONArray(it.steps)).put("b", it.best)) }
    }.toString()

    /** Saves a new list (id 0) or changes one. Gives the new JSON and the id, or id 0 when nothing was saved. */
    fun save(json: String, id: Long, name: String, text: String): Pair<String, Long> {
        val list = all(json)
        val old = list.firstOrNull { it.id == id }
        if (problem(name, text) != null || (old == null && list.size >= MAX_LISTS)) return json to 0L
        val steps = lines(text)
        val newId = old?.id ?: ((list.maxOfOrNull { it.id } ?: 0L) + 1L)
        // Other steps make another list: the best time starts again.
        val item = Steps(newId, name.trim().take(MAX_NAME), steps, if (old != null && old.steps == steps) old.best else 0)
        return write(if (old == null) list + item else list.map { if (it.id == id) item else it }) to newId
    }

    fun delete(json: String, id: Long): String = write(all(json).filter { it.id != id })

    fun isNewBest(old: Long, time: Long, mistakes: Int) = mistakes == 0 && time > 0 && (old <= 0 || time < old)

    /** Keeps the time of a round, if it is the best one without a mistake. */
    fun record(json: String, id: Long, time: Long, mistakes: Int): String =
        write(all(json).map { if (it.id == id && isNewBest(it.best, time, mistakes)) it.copy(best = time) else it })

    /** The step numbers in a mixed order. The words never show in the right order. */
    fun mix(steps: List<String>, random: kotlin.random.Random = kotlin.random.Random.Default): List<Int> {
        val order = steps.indices.shuffled(random)
        return if (order.map { steps[it] } == steps) steps.indices.map { (it + 1) % steps.size } else order
    }

    /** Is step [picked] the next one after [done] right steps? Two steps with the same words are both right. */
    fun right(steps: List<String>, done: Int, picked: Int): Boolean =
        done in steps.indices && picked in steps.indices && steps[picked] == steps[done]
}
