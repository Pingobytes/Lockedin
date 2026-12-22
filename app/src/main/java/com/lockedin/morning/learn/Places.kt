package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** Places where focus starts or ends by itself. All of this is pure. core/PlaceWatch.kt talks to the phone. */
object Places {
    const val MAX = 10
    val SIZES = listOf(100, 150, 250, 400)

    enum class Does(val id: String, val title: String, val sub: String) {
        FOCUS("focus", "Focus while I am here", "It starts when you arrive and stops when you leave"),
        FREE("free", "No focus here", "A focus session ends when you arrive"),
    }
    data class Place(val id: String, val name: String, val lat: Double, val lng: Double, val radius: Int = 150, val does: Does = Does.FOCUS, val on: Boolean = true)

    fun all(json: String): List<Place> = try {
        val a = JSONArray(json.ifBlank { "[]" })
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            Place(o.getString("i"), o.optString("n"), o.getDouble("a"), o.getDouble("o"), o.optInt("r", 150), Does.entries.firstOrNull { it.id == o.optString("d") } ?: Does.FOCUS, o.optBoolean("e", true))
        }
    } catch (_: Exception) { emptyList() }
    fun json(l: List<Place>): String = JSONArray().also { a -> l.take(MAX).forEach { a.put(JSONObject().put("i", it.id).put("n", it.name).put("a", it.lat).put("o", it.lng).put("r", it.radius).put("d", it.does.id).put("e", it.on)) } }.toString()
    fun put(json: String, p: Place): String = all(json).let { l -> json(if (l.any { it.id == p.id }) l.map { if (it.id == p.id) p else it } else l + p) }
    fun drop(json: String, id: String): String = json(all(json).filter { it.id != id })

    private const val EARTH = 6_371_000.0
    private fun rad(d: Double) = d * PI / 180

    /** Metres between two points. */
    fun distance(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Double {
        val h = sin(rad(bLat - aLat) / 2).let { it * it } + cos(rad(aLat)) * cos(rad(bLat)) * sin(rad(bLng - aLng) / 2).let { it * it }
        return 2 * EARTH * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
    /** The direction from a to b in degrees: 0 = north, 90 = east. */
    fun bearing(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Double {
        val d = rad(bLng - aLng)
        return (atan2(sin(d) * cos(rad(bLat)), cos(rad(aLat)) * sin(rad(bLat)) - sin(rad(aLat)) * cos(rad(bLat)) * cos(d)) * 180 / PI + 360) % 360
    }
    /** Where a place comes on the radar, 0 (you are here) to 1 (100 km or more). Near places get more room. */
    fun reach(metres: Double): Float = if (metres < 60) 0f else (ln(metres / 60) / ln(100_000.0 / 60)).toFloat().coerceIn(0.12f, 1f)
    fun far(metres: Double): String = when { metres < 950 -> "${(metres / 50).toInt() * 50} m"; metres < 9_950 -> "%.1f km".format(java.util.Locale.ENGLISH, metres / 1000); else -> "${(metres / 1000).toInt()} km" }

    enum class Act { START, STOP, NOTHING }
    /** [mine] = the place that started the focus session that runs now, or empty. */
    fun arrive(p: Place, focusOn: Boolean, blocked: Boolean): Act = when {
        !p.on || blocked -> Act.NOTHING
        p.does == Does.FOCUS -> if (focusOn) Act.NOTHING else Act.START
        else -> if (focusOn) Act.STOP else Act.NOTHING
    }
    fun leave(p: Place, focusOn: Boolean, mine: String): Act = if (focusOn && mine == p.id) Act.STOP else Act.NOTHING
}
