package com.lockedin.morning.learn

import com.lockedin.morning.App
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.tan
import kotlin.random.Random

/** Map practice: the countries of the world as shapes, and rounds of 10 questions on them. tools/atlas.py makes the file assets/atlas.txt. */
object Atlas {
    /** The map is flat: x = longitude, y = the latitude after a Miller projection, down is positive. One unit = one degree at the equator. */
    fun flat(lat: Double) = (-1.25 * ln(tan(PI / 4 + 0.4 * lat * PI / 180)) * 180 / PI).toFloat()

    /** One country. [rings] = its areas, as x, y, x, y… [asked] = false for a place that is not a country of its own. */
    class Land(val code: String, val name: String, val capital: String, val note: String, val region: String, val rings: List<FloatArray>, val dot: Boolean, val lines: Set<Int>) {
        val asked get() = note.isEmpty()
        private fun area(r: FloatArray): Float { var s = 0f; var j = r.size - 2; for (i in r.indices step 2) { s += r[j] * r[i + 1] - r[i] * r[j + 1]; j = i }; return abs(s / 2) }
        /** The biggest area: the name and the small dot belong there. */
        val main: FloatArray = rings.maxBy(::area)
        /** left, top, right, bottom of the main area. */
        val box = frame(listOf(main))
        /** A point well inside the main area. The middle of the box is no good for a country like Croatia or Vietnam. */
        private val inside: FloatArray by lazy {
            var best = -1f; val p = floatArrayOf((box[0] + box[2]) / 2, (box[1] + box[3]) / 2)
            if (!dot) for (i in 1..11) for (k in 1..11) {
                val px = box[0] + (box[2] - box[0]) * i / 12; val py = box[1] + (box[3] - box[1]) * k / 12
                // In the main area, and not only on an island: the widest place of Italy is on Sardinia.
                if (!within(main, px, py) || !has(px, py)) continue
                val d = room(px, py); if (d > best) { best = d; p[0] = px; p[1] = py }
            }
            p
        }
        val x get() = inside[0]
        val y get() = inside[1]
        /** The distance from a point to the nearest border. */
        private fun room(px: Float, py: Float): Float {
            var d = 1e9f; var j = main.size - 2
            for (i in main.indices step 2) {
                val ax = main[j]; val ay = main[j + 1]; val bx = main[i] - ax; val by = main[i + 1] - ay; val n = bx * bx + by * by
                val t = if (n == 0f) 0f else (((px - ax) * bx + (py - ay) * by) / n).coerceIn(0f, 1f)
                d = minOf(d, hypot(px - ax - bx * t, py - ay - by * t)); j = i
            }
            return d
        }
        /** The areas near the main one. France without Guiana, the United States without Hawaii. */
        val near: List<FloatArray> = maxOf(box[2] - box[0], box[3] - box[1]).let { big -> rings.filter { r -> val b = frame(listOf(r)); maxOf(b[0] - box[2], box[0] - b[2], b[1] - box[3], box[1] - b[3]) < big * 0.35f } }
        val wide get() = maxOf(box[2] - box[0], box[3] - box[1])

        /** True if the point is in the country. Holes count as outside. */
        fun has(px: Float, py: Float): Boolean {
            var odd = false
            for (r in rings) if (within(r, px, py)) odd = !odd
            return odd
        }
        private fun within(r: FloatArray, px: Float, py: Float): Boolean {
            var odd = false; var j = r.size - 2
            for (i in r.indices step 2) { if ((r[i + 1] > py) != (r[j + 1] > py) && px < (r[j] - r[i]) * (py - r[i + 1]) / (r[j + 1] - r[i + 1]) + r[i]) odd = !odd; j = i }
            return odd
        }
        /** The capital is a fair question. Not for Singapore, Kuwait City and other names that give the answer. */
        val capitalAsked get() = asked && capital.isNotEmpty() && !capital.startsWith(name.take(5)) && !name.contains(capital)
    }

    fun frame(rings: List<FloatArray>): FloatArray {
        val b = floatArrayOf(1e9f, 1e9f, -1e9f, -1e9f)
        for (r in rings) for (i in r.indices step 2) { b[0] = minOf(b[0], r[i]); b[1] = minOf(b[1], r[i + 1]); b[2] = maxOf(b[2], r[i]); b[3] = maxOf(b[3], r[i + 1]) }
        return b
    }

    class World(val lands: List<Land>) {
        val by = lands.associateBy { it.code }
        /** The countries that have a line in common with this one. */
        fun next(l: Land) = lands.filter { o -> o !== l && o.lines.any { it in l.lines } }
        fun of(region: String) = lands.filter { it.asked && (region == ALL || it.region == region) }
        /** The country at a point. A small one also counts if the point is near it: [reach] is that distance. */
        fun at(x: Float, y: Float, reach: Float, first: Land? = null): Land? {
            fun off(l: Land) = hypot(maxOf(l.box[0] - x, 0f, x - l.box[2]), maxOf(l.box[1] - y, 0f, y - l.box[3]))
            // The country of the question wins if it is small and the finger is near: nobody can touch a place of 2 mm exactly.
            if (first != null && first.wide < reach * 2 && off(first) < reach) return first
            lands.filter { it.dot || it.wide < reach * 0.8f }.filter { off(it) < reach * 0.5f }.minByOrNull(::off)?.let { return it }
            return lands.firstOrNull { it.has(x, y) } ?: lands.filter { off(it) < reach }.minByOrNull(::off)
        }
    }

    // ------------------------------------------------------------------ the file

    fun read(text: String): World {
        val rows = text.trim().lines()
        val lines = rows[0].split(' ').map(::points)
        return World(rows.drop(1).map { row ->
            val (code, name, capital, region, shape) = row.split('|')
            val note = if (capital.startsWith("!")) capital.drop(1) else ""
            val used = HashSet<Int>()
            val rings = if (shape.startsWith("@")) { val (x, y) = shape.drop(1).split(',').map { it.toDouble() }; listOf(dot(x.toFloat(), flat(y))) }
            else shape.split(';').map { ring ->
                val out = ArrayList<Float>()
                ring.split(',').forEach { n ->
                    val back = n.startsWith("~"); val i = n.removePrefix("~").toInt(); used += i
                    val l = lines[i]
                    for (k in (if (back) l.indices.reversed() else l.indices).drop(if (out.isEmpty()) 0 else 1)) { out += l[k].first; out += l[k].second }
                }
                out.toFloatArray()
            }
            // The 180° line goes through Russia and Fiji. What is east of it comes next to the rest, on the right side of the map.
            if (code in setOf("RU", "FJ", "TO", "WS")) rings.forEach { r -> for (i in r.indices step 2) if (r[i] < -100) r[i] += 360f }
            Land(code, name, if (note.isEmpty()) capital else "", note, region, rings, shape.startsWith("@"), used)
        })
    }
    private fun dot(x: Float, y: Float) = FloatArray(24) { i -> (i / 2 * PI / 6).let { if (i % 2 == 0) x + 0.22f * kotlin.math.cos(it).toFloat() else y + 0.22f * kotlin.math.sin(it).toFloat() } }
    private fun points(s: String): List<Pair<Float, Float>> {
        val out = ArrayList<Pair<Float, Float>>(); var i = 0; var x = 0; var y = 0
        fun num(): Int { var n = 0; var shift = 0; while (true) { val c = s[i++].code - 40; n = n or ((c and 31) shl shift); shift += 5; if (c < 32) break }; return if (n and 1 == 1) (n shr 1).inv() else n shr 1 }
        while (i < s.length) { x += num(); y += num(); out += x / 20f to flat(y / 20.0) }
        return out
    }
    private var kept: World? = null
    @Synchronized fun world(): World = kept ?: read(App.instance.assets.open("atlas.txt").use { it.readBytes().decodeToString() }).also { kept = it }

    // ------------------------------------------------------------------ the parts of the world

    const val ALL = "world"
    class Region(val id: String, val name: String, west: Float, south: Double, east: Float, north: Double) { val box = floatArrayOf(west, flat(north), east, flat(south)) }
    val REGIONS = listOf(
        Region(ALL, "The world", -170f, -56.0, 191f, 80.0), Region("eu", "Europe", -25f, 34.5, 50f, 71.5), Region("af", "Africa", -26f, -35.5, 60f, 38.0),
        Region("as", "Asia", 25f, -11.0, 147f, 56.0), Region("na", "North America", -127f, 6.0, -57f, 58.0), Region("sa", "South America", -83f, -56.0, -33f, 13.5), Region("oc", "Oceania", 111f, -48.0, 190f, 13.0))
    fun region(id: String) = REGIONS.firstOrNull { it.id == id } ?: REGIONS[0]

    // ------------------------------------------------------------------ the questions

    enum class Way(val id: String, val title: String, val about: String, val bit: Int) {
        Find("find", "Find it", "Tap the country on the map", 1),
        Name("name", "Name it", "Which country is yellow?", 2),
        Capital("capital", "By its capital", "You see a city. Tap its country", 4),
        Shape("shape", "By its shape", "Only the outline. Which one is it?", 8);
        /** You tap the map. In the other ways, you choose a name. */
        val taps get() = this == Find || this == Capital
    }
    fun way(id: String) = Way.entries.firstOrNull { it.id == id } ?: Way.Find

    class Ask(val land: Land, val options: List<Land>)
    const val ROUND = 10

    private fun fit(l: Land, way: Way) = when (way) { Way.Capital -> l.capitalAsked; Way.Shape -> !l.dot && l.wide > 1.2f; else -> l.asked }
    /** The countries that a way can ask in a region. */
    fun pool(w: World, region: String, way: Way) = w.of(region).filter { fit(it, way) }

    /** Ten questions. First the countries that you do not know yet. [only] = the codes of the last mistakes. */
    fun round(w: World, region: String, way: Way, known: Map<String, Int> = known(), only: List<String> = emptyList(), r: Random = Random): List<Ask> {
        val all = pool(w, region, way)
        val pick = if (only.isNotEmpty()) all.filter { it.code in only }.shuffled(r) else all.shuffled(r).sortedBy { (known[it.code] ?: 0) and way.bit }.take(ROUND).shuffled(r)
        return pick.map { l -> Ask(l, if (way.taps) emptyList() else options(w, l, all, r)) }
    }
    /** The right name and 3 wrong ones. The wrong ones are near on the map, so that a guess is not easy. */
    private fun options(w: World, l: Land, all: List<Land>, r: Random): List<Land> {
        val near = all.filter { it !== l }.sortedBy { hypot(it.x - l.x, it.y - l.y) }.take(7).shuffled(r)
        val more = w.of(ALL).filter { it !== l && it !in near && it.region == l.region }.shuffled(r)
        return (near + more).take(3).plus(l).shuffled(r)
    }

    // ------------------------------------------------------------------ what you know

    const val XP = 5
    /** For each country, the ways that you got right the last time, as bits. */
    fun known(s: String = App.settings.atlas): Map<String, Int> = s.split(',').filter { it.length > 2 }.associate { it.take(2) to (it.drop(2).toIntOrNull() ?: 0) }
    fun write(m: Map<String, Int>) = m.filterValues { it > 0 }.entries.joinToString(",") { it.key + it.value }
    @Synchronized fun answer(l: Land, way: Way, right: Boolean) {
        val m = known().toMutableMap(); val had = m[l.code] ?: 0
        m[l.code] = if (right) had or way.bit else had and way.bit.inv()
        App.settings.atlas = write(m)
    }
    /** The end of a round: points for 7 right answers of 10 or more. */
    fun finish(right: Int, of: Int): Boolean { val good = of >= 4 && right * 10 >= of * 7; if (good) Progress.award(XP); return good }
    fun count(w: World, region: String, known: Map<String, Int>) = w.of(region).count { (known[it.code] ?: 0) > 0 }
}
