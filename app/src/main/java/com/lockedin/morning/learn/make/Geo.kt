package com.lockedin.morning.learn.make

import com.lockedin.morning.learn.NightSky
import com.lockedin.morning.learn.kit.Shelf
import com.lockedin.morning.learn.puzzle.Pt
import com.lockedin.morning.learn.puzzle.bearing
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Outdoor work: places, sun and shade, slopes, scale and photo series. */
internal object Geo {
    @Serializable data class Seen(val id: Long, val what: String, val lat: Double, val lon: Double, val day: Long, val note: String = "")

    /** About one kilometre. The exact place never goes into a shared map. */
    fun blur(s: Seen) = s.copy(lat = (s.lat * 100).roundToInt() / 100.0, lon = (s.lon * 100).roundToInt() / 100.0, note = "")

    // ---- Sun ----

    @Serializable data class SunNote(val at: Long, val az: Int, val alt: Int)

    fun sun(ms: Long, lat: Double, lon: Double): NightSky.AltAz = NightSky.sun(ms).let { NightSky.altAz(it.ra, it.dec, ms, NightSky.City("", lat, lon, "UTC")) }

    /** Difference between a note and the predicted place of the sun, in degrees of azimuth and of height. */
    fun off(n: SunNote, lat: Double, lon: Double): Pair<Int, Int> = sun(n.at, lat, lon).let { s -> (((n.az - s.az + 540) % 360) - 180).roundToInt() to (n.alt - s.alt).roundToInt() }

    /** A box on the plan in metres. North is up, x goes to the east and y to the north. */
    @Serializable data class House(val x: Double, val y: Double, val w: Double, val d: Double, val h: Double)

    /** True when the straight line from the ground to the sun passes a building below its roof. */
    fun shaded(x: Double, y: Double, az: Double, alt: Double, houses: List<House>): Boolean {
        if (alt <= 0) return true
        val dx = sin(az * PI / 180)
        val dy = cos(az * PI / 180)
        return houses.any { b ->
            fun cut(p: Double, d: Double, lo: Double, hi: Double): Pair<Double, Double>? =
                if (abs(d) < 1e-9) (if (p in lo..hi) 0.0 to Double.MAX_VALUE else null) else ((lo - p) / d to (hi - p) / d).let { (a, c) -> minOf(a, c) to maxOf(a, c) }
            val a = cut(x, dx, b.x, b.x + b.w) ?: return@any false
            val c = cut(y, dy, b.y, b.y + b.d) ?: return@any false
            val from = maxOf(a.first, c.first, 0.0)
            from < minOf(a.second, c.second) && from * tan(alt * PI / 180) < b.h
        }
    }

    /** Hours of direct sun for each cell on one day. Clouds and trees are not in this model. */
    fun light(size: Int, metres: Double, dayStart: Long, lat: Double, lon: Double, houses: List<House>): List<Double> {
        val steps = (0 until 48).map { sun(dayStart + it * 1_800_000L, lat, lon) }.filter { it.alt > 0 }
        return List(size * size) { i ->
            val x = (i % size + .5) * metres / size
            val y = metres - (i / size + .5) * metres / size
            steps.count { !shaded(x, y, it.az, it.alt, houses) } / 2.0
        }
    }

    // ---- Water on a slope ----

    class Slope(seed: Int) {
        private val hills = Random(seed).let { r -> List(5) { listOf(r.nextDouble(), r.nextDouble(), r.nextDouble(.12, .3), r.nextDouble(-6.0, 12.0)) } + listOf(listOf(r.nextDouble(-8.0, 8.0), r.nextDouble(10.0, 18.0))) }

        /** Height in metres at x, y from 0 to 1. The land falls to one side, with hills and hollows. */
        fun at(x: Double, y: Double): Double = hills.last().let { (a, b) -> 20 + a * x - b * y } + hills.dropLast(1).sumOf { (hx, hy, w, h) -> h * exp(-((x - hx) * (x - hx) + (y - hy) * (y - hy)) / (2 * w * w)) }
    }

    /** Where water goes from [start]: always to the lowest neighbour, until it is in a hollow or at the edge. */
    fun flow(s: Slope, start: Pt): List<Pt> {
        val out = mutableListOf(start)
        val step = .02
        while (out.size < 400) {
            val p = out.last()
            val n = (0 until 16).map { it * PI / 8 }.map { Pt(p.x + step * cos(it), p.y + step * sin(it)) }.minBy { s.at(it.x, it.y) }
            if (s.at(n.x, n.y) >= s.at(p.x, p.y) - 1e-6) break
            out += n
            if (n.x !in 0.0..1.0 || n.y !in 0.0..1.0) break
        }
        return out
    }

    /** Index of each piece of the drawn path that goes up. Water cannot follow it. */
    fun uphill(s: Slope, path: List<Pt>): List<Int> = path.zipWithNext().mapIndexedNotNull { i, (a, b) -> i.takeIf { s.at(b.x, b.y) > s.at(a.x, a.y) + .05 } }

    /** Mean distance between the drawn path and the path of the water, from 0 to 1. */
    fun apart(path: List<Pt>, water: List<Pt>) = if (path.isEmpty()) 1.0 else water.map { w -> path.minOf { it.to(w) } }.average()

    // ---- A landmark from words only ----

    data class Find(val known: List<Pair<String, Pt>>, val target: Pt, val metres: Int, val clue: String)

    private val names = listOf("well", "mill", "church", "bridge", "station", "school")
    private val winds = listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")

    fun wind(a: Pt, b: Pt) = winds[((bearing(a, b) + 22.5) / 45).toInt() % 8]

    /** [exact] gives degrees, otherwise the wind direction and two distances. Coordinates go from 0 to 100, y goes up. */
    fun find(seed: Int, exact: Boolean): Find {
        val r = Random(seed)
        while (true) {
            fun spot() = Pt(r.nextDouble(12.0, 88.0), r.nextDouble(12.0, 88.0))
            val k = names.shuffled(r).take(2).map { it to spot() }
            val t = spot()
            if (k[0].second.to(k[1].second) < 30 || k.any { it.second.to(t) < 18 }) continue
            val m = r.nextInt(2, 7) * 5
            fun far(i: Int) = (k[i].second.to(t) * m / 10).roundToInt() * 10
            val clue = if (exact) "The old oak is ${far(0)} m from the ${k[0].first}, in the direction ${bearing(k[0].second, t).roundToInt() % 360}°." else "The old oak is ${wind(k[0].second, t)} of the ${k[0].first}. It is ${far(0)} m from the ${k[0].first} and ${far(1)} m from the ${k[1].first}."
            // The two distances cross at two points. Keep the puzzle only when the wind direction decides between them.
            if (!exact && other(k[0].second, k[1].second, t).let { it.x in 0.0..100.0 && it.y in 0.0..100.0 && wind(k[0].second, it) == wind(k[0].second, t) }) continue
            return Find(k, t, m, clue)
        }
    }

    /** Mirror image of [t] over the line through [a] and [b]. */
    fun other(a: Pt, b: Pt, t: Pt): Pt {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val k = ((t.x - a.x) * dx + (t.y - a.y) * dy) / (dx * dx + dy * dy)
        return Pt(2 * (a.x + k * dx) - t.x, 2 * (a.y + k * dy) - t.y)
    }

    // ---- Photos ----

    @Serializable data class Pin(val x: Float, val y: Float, val name: String, val note: String = "", val bad: Boolean = false)

    @Serializable data class Shot(val file: String, val day: Long, val pins: List<Pin> = emptyList())

    /** The same place at different times. The pins with the same name mark the same thing. */
    @Serializable data class Site(val id: Long, val title: String, val shots: List<Shot> = emptyList())

    fun landmarks(s: Site) = s.shots.flatMap { x -> x.pins.map { it.name } }.distinct()

    /** Real length from a known length on the same photo. Correct only for things at the same distance from the camera. */
    fun length(known: Double, knownPx: Float, px: Float): Double? = if (knownPx < 5) null else known * px / knownPx

    /** A round scale bar with a length between a sixth and a third of the photo. */
    fun bar(perPx: Double, width: Float): Double {
        val max = perPx * width / 3
        val p = Math.pow(10.0, Math.floor(Math.log10(max)))
        return listOf(5, 2, 1).map { it * p }.first { it <= max }
    }

    // ---- A tour for classmates ----

    @Serializable data class Stop(val x: Float, val y: Float, val title: String, val text: String, val ask: String = "")

    @Serializable data class Tour(val title: String, val stops: List<Stop> = emptyList())

    @Serializable
    data class Book(
        val seen: List<Seen> = emptyList(),
        val sun: List<SunNote> = emptyList(),
        val lat: Double = 51.51,
        val lon: Double = -0.13,
        val houses: List<House> = listOf(House(6.0, 1.0, 8.0, 4.0, 6.0)),
        val garden: Double = 20.0,
        val sites: List<Site> = emptyList(),
        val tour: Tour = Tour("My investigation"),
        val got: List<Tour> = emptyList(),
        val prototypes: List<Site> = emptyList(),
    )

    val shelf = Shelf("field.geo", Book.serializer()) { Book() }

    fun dist(ax: Float, ay: Float, bx: Float, by: Float) = hypot(ax - bx, ay - by)
}
