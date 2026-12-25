package com.lockedin.morning.learn.film

import com.lockedin.morning.core.SoundPrint
import com.lockedin.morning.learn.kit.Shelf
import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** Videos of the learner on this phone, with the part that repeats in each of them. */
internal object Skips {
    @Serializable data class Own(val uri: String, val name: String, val series: String, val from: Int = 0, val to: Int = 0)

    val shelf = Shelf("film.own", ListSerializer(Own.serializer())) { emptyList() }

    fun inside(o: Own, sec: Int) = o.to > o.from && sec in o.from until o.to

    /** Video → start and end of the part that it shares with one other video, in seconds. */
    fun find(prints: List<Pair<Own, FloatArray>>): Map<String, Pair<Int, Int>> {
        val out = HashMap<String, Pair<Int, Int>>()
        fun put(o: Own, at: Int, n: Int) { val s = 1000 / SoundPrint.STEP_MS; val p = at / s to (at + n) / s; val old = out[o.uri]; if (old == null || p.second - p.first > old.second - old.first) out[o.uri] = p }
        for (i in prints.indices) for (j in i + 1 until prints.size) {
            if (j > i + 2 && prints[i].first.uri in out && prints[j].first.uri in out) continue
            SoundPrint.same(prints[i].second, prints[j].second)?.let { (a, b, n) -> put(prints[i].first, a, n); put(prints[j].first, b, n) }
        }
        return out
    }

    // Small grey pictures of the drawn scenes

    fun text(version: Int, all: Map<String, IntArray>) = "$version\n" + all.entries.joinToString("\n") { (k, v) -> k + " " + v.joinToString("") { it.coerceIn(0, 255).toString(16).padStart(2, '0') } }
    fun prints(text: String) = text.lineSequence().drop(1).mapNotNull { l -> val (k, v) = l.split(' ', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null; k to IntArray(v.length / 2) { v.substring(it * 2, it * 2 + 2).toIntOrNull(16) ?: 0 } }.toMap()

    /** How many of 100 points are clearly lighter or darker. */
    fun apart(a: IntArray, b: IntArray): Int = if (a.size != b.size || a.isEmpty()) 100 else a.indices.count { abs(a[it] - b[it]) > 24 } * 100 / a.size
}
