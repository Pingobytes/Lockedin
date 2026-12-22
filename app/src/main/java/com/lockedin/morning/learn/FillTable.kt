package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/**
 * Fill the table: a small table where some cells are empty and you type them.
 * Stored as JSON in Settings: [{"id": 1, "n": name, "t": the typed text, "b": [best % for easy, medium, hard]}]. -1 = no score yet.
 */
object FillTable {
    const val MAX_TABLES = 20
    const val MAX_COLUMNS = 5
    const val MAX_ROWS = 12
    const val MAX_NAME = 40
    const val MAX_CELL = 40
    const val MAX_TEXT = 4000

    val LEVELS = listOf("Easy", "Medium", "Hard")
    private val SHARE = listOf(25, 50, 80)

    const val EXAMPLE_NAME = "English verbs"
    const val EXAMPLE = "Verb, I, you, he\nto be, am, are, is\nto have, have, have, has\nto go, go, go, goes\nto do, do, do, does"

    data class Saved(val id: Long, val name: String, val text: String, val best: List<Int> = listOf(-1, -1, -1))

    /** The first line of [rows] is the headings. [error] is null when the table is good. */
    data class Grid(val rows: List<List<String>>, val error: String?)

    /** One sign divides all cells: a tab, else a semicolon, else a comma. So a cell can have a comma in a table with semicolons. */
    fun parse(text: String): Grid {
        fun bad(why: String) = Grid(emptyList(), why)
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.size < 2) return bad("Type the headings on line 1 and at least one row below.")
        if (lines.size > MAX_ROWS + 1) return bad("Use $MAX_ROWS rows or fewer under the headings.")
        val sign = when { '\t' in lines[0] -> '\t'; ';' in lines[0] -> ';'; else -> ',' }
        val cut = lines.map { line -> line.split(sign).map { it.trim().take(MAX_CELL) } }
        val columns = cut[0].size
        if (columns < 2) return bad("Divide the cells with a comma, semicolon or tab.")
        if (columns > MAX_COLUMNS) return bad("Use $MAX_COLUMNS columns or fewer.")
        cut.forEachIndexed { i, r -> if (r.size > columns) return bad("Line ${i + 1} has more cells than the headings.") }
        val rows = cut.map { r -> r + List(columns - r.size) { "" } }
        if (rows.drop(1).none { r -> r.drop(1).any { it.isNotEmpty() } }) return bad("Fill some cells after the first column.")
        return Grid(rows, null)
    }

    /** A cell as one number. */
    fun cell(row: Int, column: Int) = row * 10 + column

    /** The cells to empty: never the headings, never the first column, never a cell without text. In reading order. */
    fun holes(rows: List<List<String>>, level: Int, random: kotlin.random.Random = kotlin.random.Random.Default): List<Int> {
        val can = (1 until rows.size).flatMap { r -> (1 until rows[r].size).filter { rows[r][it].isNotEmpty() }.map { cell(r, it) } }
        if (can.isEmpty()) return emptyList()
        val n = ((can.size * SHARE[level.coerceIn(0, 2)] + 50) / 100).coerceIn(1, can.size)
        return can.shuffled(random).take(n).sorted()
    }

    private fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("[\\u0300-\\u036f\\s]"), "").lowercase()

    /** Capitals, spaces and accents do not count. */
    fun matches(typed: String, right: String) = plain(typed) == plain(right)

    fun percent(right: Int, all: Int) = if (all <= 0) 0 else right * 100 / all

    fun all(json: String): List<Saved> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optLong("id", 0L).takeIf { it > 0 } ?: return@mapNotNull null
            val text = o.optString("t", "").take(MAX_TEXT)
            if (parse(text).error != null) return@mapNotNull null
            val b = o.optJSONArray("b")
            Saved(id, o.optString("n", "").trim().take(MAX_NAME).ifEmpty { "My table" }, text, List(3) { (b?.optInt(it, -1) ?: -1).coerceIn(-1, 100) })
        }.distinctBy { it.id }.take(MAX_TABLES)
    }.getOrDefault(emptyList())

    private fun write(list: List<Saved>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("t", it.text).put("b", JSONArray(it.best))) }
    }.toString()

    /** Saves a new table (id 0) or changes one. Gives the new JSON and the id, or id 0 when nothing was saved. */
    fun save(json: String, id: Long, name: String, text: String): Pair<String, Long> {
        val list = all(json)
        val old = list.firstOrNull { it.id == id }
        val t = text.take(MAX_TEXT).trim('\n', ' ')
        val grid = parse(t)
        if (grid.error != null || (old == null && list.size >= MAX_TABLES)) return json to 0L
        val newId = old?.id ?: ((list.maxOfOrNull { it.id } ?: 0L) + 1L)
        val n = name.trim().take(MAX_NAME).ifEmpty { grid.rows[0][0].ifEmpty { "My table" } }
        // Other cells make another table: the best scores start again.
        val item = Saved(newId, n, t, if (old != null && parse(old.text).rows == grid.rows) old.best else listOf(-1, -1, -1))
        return write(if (old == null) list + item else list.map { if (it.id == id) item else it }) to newId
    }

    fun delete(json: String, id: Long): String = write(all(json).filter { it.id != id })

    fun record(json: String, id: Long, level: Int, score: Int): String = write(all(json).map { s ->
        if (s.id != id) s else s.copy(best = s.best.mapIndexed { i, b -> if (i == level) maxOf(b, score) else b })
    })
}
