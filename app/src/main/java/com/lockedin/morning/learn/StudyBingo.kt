package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.random.Random

/**
 * Study bingo: a new 3 x 3 card of small tasks each day. The middle square is free.
 * Stored as JSON in Settings: {"d": day, "c": [9 task numbers, -1 = Start], "m": stamp bits, "u": swaps used, "h": {day: lines}}.
 */
object StudyBingo {
    const val SWAPS = 2
    const val FREE = 4
    const val HISTORY = 14
    private const val FULL = 0x1FF

    val TASKS = listOf(
        "Do 10 cards", "Explain one thing out loud", "Drink a glass of water", "Tidy your desk",
        "Study 20 min, phone face down", "Write 3 things you learned", "Pack your bag for tomorrow", "Stretch for 2 minutes",
        "Do one hard question first", "Read 5 pages", "Make 5 new cards", "Check your homework list",
        "Go outside for 5 minutes", "Eat a piece of fruit", "Fix one old mistake", "Draw a mind map",
        "Ask someone one question", "Plan tomorrow in 3 lines", "Close all other tabs", "Stand up and walk around",
        "Sum up a page in 1 line", "Test yourself with no notes", "Finish one small task", "Look far away for 20 seconds",
        "Teach a friend one fact", "Study with no music", "Put your charger far from bed", "Say thank you to someone",
        "Open the window", "Start the task you avoid", "Rewrite one messy note", "Learn 5 new words",
        "Take 10 slow breaths", "Clear your downloads", "Do one past exam question", "Write your top task",
        "Set a timer and start", "Help someone at home", "Review yesterday's notes", "Sit up straight for one task",
        "Wash your face", "Put your phone in another room", "List what you do not know yet", "Do 5 squats",
        "Go to bed on time",
    )

    private val LINES = listOf(
        listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
        listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
        listOf(0, 4, 8), listOf(2, 4, 6),
    )

    data class Card(val day: String, val cells: List<Int>, val mask: Int = 1 shl FREE, val swaps: Int = 0, val history: Map<String, Int> = emptyMap()) {
        fun stamped(i: Int) = mask and (1 shl i) != 0
        val full get() = mask == FULL
        val lines get() = linesOf(mask)
        fun task(i: Int): String = if (i == FREE) "Start" else TASKS[cells[i]]
    }

    // ---- Pure helpers ----

    fun linesOf(mask: Int): List<List<Int>> = LINES.filter { line -> line.all { mask and (1 shl it) != 0 } }

    private fun seed(day: LocalDate, extra: Int = 0) = Random(day.toEpochDay() * 31 + extra)

    /** The card of the day: the same for the same date. */
    fun deal(day: LocalDate): List<Int> =
        TASKS.indices.shuffled(seed(day)).take(8).toMutableList().also { it.add(FREE, -1) }

    /** The card for [day]: the saved one, or a new one that keeps the history. */
    fun read(json: String, day: LocalDate): Card {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: JSONObject()
        val h = o.optJSONObject("h") ?: JSONObject()
        val history = h.keys().asSequence().associateWith { h.optInt(it).coerceIn(0, LINES.size) }
        val fresh = Card(day.toString(), deal(day), history = history)
        if (o.optString("d") != fresh.day) return fresh
        val a = o.optJSONArray("c") ?: return fresh
        val cells = (0 until a.length()).map { a.optInt(it, -2) }
        val ok = cells.size == 9 && cells.withIndex().all { (i, t) -> if (i == FREE) t == -1 else t in TASKS.indices }
        if (!ok) return fresh
        return Card(fresh.day, cells, (o.optInt("m") and FULL) or (1 shl FREE), o.optInt("u").coerceIn(0, SWAPS), history)
    }

    fun write(c: Card): String = JSONObject().put("d", c.day).put("c", JSONArray(c.cells)).put("m", c.mask).put("u", c.swaps)
        .put("h", JSONObject().also { h -> c.history.entries.sortedByDescending { it.key }.take(HISTORY).forEach { h.put(it.key, it.value) } })
        .toString()

    /** Stamps a square, or takes the stamp off after a wrong tap. */
    fun toggle(c: Card, i: Int): Card {
        if (i == FREE || i !in 0..8) return c
        val mask = c.mask xor (1 shl i)
        return c.copy(mask = mask, history = c.history + (c.day to linesOf(mask).size))
    }

    fun canSwap(c: Card, i: Int) = i != FREE && i in 0..8 && !c.stamped(i) && c.swaps < SWAPS

    /** Another task in this square: one that is not on the card. */
    fun swap(c: Card, i: Int): Card {
        if (!canSwap(c, i)) return c
        val day = Time.parse(c.day) ?: return c
        val next = TASKS.indices.filter { it !in c.cells }.random(seed(day, c.swaps + 1))
        return c.copy(cells = c.cells.toMutableList().also { it[i] = next }, swaps = c.swaps + 1)
    }

    /** Lines of the last [HISTORY] days, the oldest first, today last. */
    fun last(c: Card, today: LocalDate): List<Int> = (HISTORY - 1 downTo 0).map { c.history[today.minusDays(it.toLong()).toString()] ?: 0 }

    // ---- With Settings ----

    private val s get() = App.settings
    fun card(day: LocalDate = Time.todayDate()): Card = read(s.studyBingo, day)
    @Synchronized fun toggle(i: Int) { s.studyBingo = write(toggle(card(), i)) }
    @Synchronized fun swap(i: Int) { s.studyBingo = write(swap(card(), i)) }
}
