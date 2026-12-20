package com.lockedin.morning.learn

import com.lockedin.morning.App
import org.json.JSONArray
import org.json.JSONObject

/**
 * Label the picture: a picture with boxes that hide its labels.
 * The picture is a file (see core/PictureFiles.kt). This part is stored as JSON in Settings:
 * [{"i": id, "n": name, "e": exam id, "b": [{"x","y","w","h": parts of the picture, 0..1, "t": hidden word}]}].
 */
object Pictures {
    const val MAX_SETS = 100
    const val MAX_BOXES = 40
    const val MAX_NAME = 60
    const val MAX_WORD = 60
    /** A smaller box is a slip of the finger. */
    const val MIN_SIDE = 0.02f

    data class Box(val x: Float, val y: Float, val w: Float, val h: Float, val word: String = "") {
        fun has(px: Float, py: Float) = px >= x && px <= x + w && py >= y && py <= y + h
    }
    data class Deck(val id: Long, val name: String, val exam: String = "", val boxes: List<Box> = emptyList()) {
        val file get() = "$id.jpg"
    }

    // ---- Pure helpers ----

    /** A box from two corners, in any order. Null = too small. */
    fun box(x1: Float, y1: Float, x2: Float, y2: Float): Box? {
        val l = minOf(x1, x2).coerceIn(0f, 1f); val r = maxOf(x1, x2).coerceIn(0f, 1f)
        val t = minOf(y1, y2).coerceIn(0f, 1f); val b = maxOf(y1, y2).coerceIn(0f, 1f)
        return if (r - l < MIN_SIDE || b - t < MIN_SIDE) null else Box(l, t, r - l, b - t)
    }

    /** The box on top at this point, or -1. */
    fun hit(boxes: List<Box>, x: Float, y: Float): Int = boxes.indexOfLast { it.has(x, y) }

    fun read(json: String): List<Deck> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optLong("i", 0L)
            if (id <= 0L) return@mapNotNull null
            val bs = o.optJSONArray("b") ?: JSONArray()
            val boxes = (0 until bs.length()).mapNotNull { k ->
                val b = bs.optJSONObject(k) ?: return@mapNotNull null
                val x = b.optDouble("x", -1.0).toFloat(); val y = b.optDouble("y", -1.0).toFloat()
                val w = b.optDouble("w", 0.0).toFloat(); val h = b.optDouble("h", 0.0).toFloat()
                if (!(x >= 0f && y >= 0f && w > 0f && h > 0f)) null
                else box(x, y, x + w, y + h)?.copy(word = b.optString("t", "").take(MAX_WORD))
            }.take(MAX_BOXES)
            Deck(id, o.optString("n", "").take(MAX_NAME), o.optString("e", ""), boxes)
        }
    }.getOrDefault(emptyList())

    fun write(l: List<Deck>): String = JSONArray().also { a ->
        l.forEach { d ->
            val bs = JSONArray()
            d.boxes.forEach { bs.put(JSONObject().put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("w", it.w.toDouble()).put("h", it.h.toDouble()).put("t", it.word)) }
            a.put(JSONObject().put("i", d.id).put("n", d.name).put("e", d.exam).put("b", bs))
        }
    }.toString()

    /** Changes the set with the same id, or adds it. */
    fun put(json: String, d: Deck): String {
        val l = read(json)
        val clean = d.copy(name = d.name.take(MAX_NAME), boxes = d.boxes.take(MAX_BOXES))
        return write(if (l.any { it.id == d.id }) l.map { if (it.id == d.id) clean else it } else l + clean)
    }

    fun remove(json: String, id: Long): String = write(read(json).filterNot { it.id == id })

    /** One practice round. [queue] holds box numbers, the first one is asked now. */
    data class Round(val queue: List<Int>, val total: Int, val missed: Set<Int> = emptySet()) {
        val now get() = queue.firstOrNull()
        val done get() = queue.isEmpty()
        /** Boxes that you knew the first time. */
        val score get() = total - missed.size
        val left get() = queue.distinct().size

        /** A missed box goes to the end of the round, so it comes back. */
        fun answer(got: Boolean): Round {
            val box = now ?: return this
            return if (got) copy(queue = queue.drop(1)) else copy(queue = queue.drop(1) + box, missed = missed + box)
        }
    }

    /** A round as numbers, to keep it when the screen turns: the total, the missed count, the missed boxes and the queue. */
    fun pack(r: Round): IntArray = intArrayOf(r.total, r.missed.size) + r.missed.toIntArray() + r.queue.toIntArray()
    fun unpack(a: IntArray): Round = Round(a.drop(2 + a[1]), a[0], a.drop(2).take(a[1]).toSet())

    fun round(boxes: Int, random: kotlin.random.Random = kotlin.random.Random.Default) = Round((0 until boxes).shuffled(random), boxes)

    // ---- With Settings ----

    private val s get() = App.settings
    /** Newest first. */
    fun all(): List<Deck> = read(s.pictures).sortedByDescending { it.id }
    fun byId(id: Long) = read(s.pictures).firstOrNull { it.id == id }
    @Synchronized fun save(d: Deck) { s.pictures = put(s.pictures, d) }
    @Synchronized fun delete(id: Long) { s.pictures = remove(s.pictures, id) }
}
