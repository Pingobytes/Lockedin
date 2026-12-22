package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject

/**
 * Draw it: draw a thing from memory, then tick the words that are in your drawing.
 * Stored as JSON in Settings: [{"id": 1, "t": topic, "w": [word], "y": [numbers of the ticked words], "a": drawing}].
 *
 * A drawing is compact text: one stroke per ";", each one a colour digit and then 4 digits per point (x and y, 00 to 99).
 */
object DrawIt {
    const val SECONDS = 60
    const val MAX_SAVED = 12
    const val MAX_WORDS = 12
    const val MAX_WORD = 40
    const val MAX_TOPIC = 60
    const val COLOURS = 4
    const val MAX_STROKES = 200
    const val MAX_POINTS = 2000
    /** A point nearer than this to the one before adds nothing. */
    private const val STEP = 2

    data class Topic(val short: String, val topic: String, val words: List<String>)

    val READY = listOf(
        Topic("Plant cell", "The parts of a plant cell", listOf("cell wall", "cell membrane", "nucleus", "vacuole", "chloroplast", "cytoplasm", "mitochondria")),
        Topic("Water cycle", "The water cycle", listOf("sun", "evaporation", "cloud", "condensation", "rain", "river", "sea")),
        Topic("Flower", "The parts of a flower", listOf("petal", "sepal", "stamen", "anther", "stigma", "ovary", "stem")),
        Topic("Heart", "The human heart", listOf("left atrium", "right atrium", "left ventricle", "right ventricle", "aorta", "vein", "valve")),
        Topic("Volcano", "Inside a volcano", listOf("magma chamber", "vent", "crater", "lava", "ash cloud", "crust")),
        Topic("Solar system", "The planets in order", listOf("Mercury", "Venus", "Earth", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune")),
    )

    /** [points] are x, y, x, y. */
    data class Line(val colour: Int, val points: List<Int>)
    data class Drawing(val id: Long, val topic: String, val words: List<String>, val ticked: List<Int>, val art: String) {
        /** Percent, or null without a word list. */
        val score: Int? get() = if (words.isEmpty()) null else ticked.size * 100 / words.size
    }

    fun words(text: String): List<String> =
        text.lines().map { it.trim().take(MAX_WORD).trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(MAX_WORDS)

    /** Drops points that are near the one before. The last point stays, so a line ends where the finger left. */
    fun thin(points: List<Int>): List<Int> {
        val out = ArrayList<Int>()
        val last = points.size / 2 - 1
        for (i in 0..last) {
            val x = points[i * 2].coerceIn(0, 99)
            val y = points[i * 2 + 1].coerceIn(0, 99)
            if (out.isNotEmpty()) {
                val dx = x - out[out.size - 2]
                val dy = y - out[out.size - 1]
                if (dx * dx + dy * dy < STEP * STEP && (i < last || (dx == 0 && dy == 0))) continue
            }
            out.add(x); out.add(y)
        }
        return out
    }

    fun encode(lines: List<Line>): String = lines.joinToString(";") { l ->
        l.colour.toString() + l.points.joinToString("") { it.coerceIn(0, 99).toString().padStart(2, '0') }
    }

    /** Strokes that do not make sense are left out. */
    fun decode(art: String): List<Line> = art.split(';').mapNotNull { s ->
        if (s.length < 5 || (s.length - 1) % 4 != 0 || s.any { it !in '0'..'9' }) return@mapNotNull null
        val colour = s[0] - '0'
        if (colour >= COLOURS) return@mapNotNull null
        Line(colour, s.drop(1).chunked(2).map { it.toInt() })
    }.take(MAX_STROKES)

    /** The drawing with one more stroke. It does not change when the sheet is full. */
    fun add(art: String, colour: Int, points: List<Int>): String {
        val lines = decode(art)
        val kept = thin(points)
        if (kept.isEmpty() || lines.size >= MAX_STROKES || lines.sumOf { it.points.size / 2 } + kept.size / 2 > MAX_POINTS) return art
        return encode(lines + Line(colour.coerceIn(0, COLOURS - 1), kept))
    }

    fun undo(art: String): String = encode(decode(art).dropLast(1))

    fun all(json: String): List<Drawing> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optLong("id", 0L).takeIf { it > 0 } ?: return@mapNotNull null
            val w = o.optJSONArray("w") ?: JSONArray()
            val list = words((0 until w.length()).joinToString("\n") { w.optString(it, "") })
            val y = o.optJSONArray("y") ?: JSONArray()
            val ticked = (0 until y.length()).map { y.optInt(it, -1) }.filter { it in list.indices }.distinct()
            Drawing(id, o.optString("t", "").trim().take(MAX_TOPIC).ifEmpty { "My drawing" }, list, ticked, encode(decode(o.optString("a", ""))))
        }.distinctBy { it.id }.takeLast(MAX_SAVED)
    }.getOrDefault(emptyList())

    private fun write(list: List<Drawing>): String = JSONArray().also { a ->
        list.forEach { a.put(JSONObject().put("id", it.id).put("t", it.topic).put("w", JSONArray(it.words)).put("y", JSONArray(it.ticked)).put("a", it.art)) }
    }.toString()

    /** Adds a drawing at the end. The oldest one goes when there are too many. */
    fun save(json: String, topic: String, words: List<String>, ticked: List<Int>, art: String): String {
        val list = all(json)
        val id = (list.maxOfOrNull { it.id } ?: 0L) + 1L
        return write((list + Drawing(id, topic.trim().take(MAX_TOPIC), words, ticked.sorted(), art)).takeLast(MAX_SAVED))
    }

    fun delete(json: String, id: Long): String = write(all(json).filter { it.id != id })
}
