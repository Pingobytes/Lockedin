package com.lockedin.morning.learn

import kotlin.math.abs
import kotlin.math.roundToInt
import org.json.JSONArray

/** Authored positions live in a 1000 × 600 drawing, independent of screen density. */
internal object SceneBoard {
    data class Point(val x: Int, val y: Int) {
        fun move(other: Point, t: Float) =
            Point((x + (other.x - x) * t).roundToInt(), (y + (other.y - y) * t).roundToInt())

        fun nearby(other: Point) = abs(x - other.x) <= 60 && abs(y - other.y) <= 60
    }

    /** [inside] = the name of the object that holds this part. The overview does not show it. */
    data class Part(val shape: String, val name: String, val a: Point, val b: Point, val inside: String = "") {
        fun at(frame: Int): Point {
            val t = frame.coerceIn(0, 120) / 120f
            return a.move(b, t * t * (3 - 2 * t))
        }

        fun description(frame: Int): String {
            val pos = at(frame)
            val column =
                when {
                    pos.x < 333 -> "left"
                    pos.x > 667 -> "right"
                    else -> "centre"
                }
            val row =
                when {
                    pos.y < 200 -> "top"
                    pos.y > 400 -> "bottom"
                    else -> "middle"
                }
            return "$name, $shape at $row $column"
        }

        fun command(frame: Int): String {
            val p = at(frame)
            val args = "Offset(${p.x}f, ${p.y}f)"
            return when (shape) {
                "Disc" -> "drawCircle(Color.Cyan, 46f, $args)"
                "Frame" -> "drawRect(Color.Blue, Offset(${p.x-50}f, ${p.y-40}f), Size(100f, 80f))"
                "Arrow" ->
                    listOf(
                            "drawLine(Color.Yellow, Offset(${p.x-50}f, ${p.y}f), Offset(${p.x+50}f, ${p.y}f), 10f)",
                            "drawLine(Color.Yellow, Offset(${p.x+50}f, ${p.y}f), Offset(${p.x+22}f, ${p.y-28}f), 10f)",
                            "drawLine(Color.Yellow, Offset(${p.x+50}f, ${p.y}f), Offset(${p.x+22}f, ${p.y+28}f), 10f)",
                        )
                        .joinToString("\n")
                else -> "drawCircle(Color.Green, 46f, $args, style = Stroke(12f))"
            }
        }
    }

    val shapes = listOf("Disc", "Frame", "Ring", "Arrow")
    val sample =
        listOf(
            Part("Disc", "Parcel", Point(180, 400), Point(460, 400)),
            Part("Arrow", "Push", Point(350, 250), Point(630, 250)),
            Part("Frame", "Target", Point(800, 400), Point(800, 400)),
        )

    fun bounds(p: Point) = Point(p.x.coerceIn(70, 930), p.y.coerceIn(70, 470))

    fun describe(parts: List<Part>, frame: Int) = parts.joinToString(". ") { it.description(frame) }

    fun overlaps(parts: List<Part>): List<String> = buildList {
        for (i in parts.indices) for (j in i + 1 until parts.size) {
            val frame =
                (0..120).firstOrNull { t ->
                    val a = parts[i].at(t)
                    val b = parts[j].at(t)
                    abs(a.x - b.x) < 180 && abs(a.y - b.y) < 100
                }
            if (frame != null) add("${parts[i].name} and ${parts[j].name} · check frame $frame")
        }
    }

    /** The place of a label in the drawing. */
    data class Area(val l: Int, val t: Int, val r: Int, val b: Int) {
        fun hits(o: Area) = l < o.r && o.l < r && t < o.b && o.t < b
        fun move(x: Int, y: Int) = Area(l + x, t + y, r + x, b + y)
    }

    /** The label of [p] below its shape. It goes out of the way of the camera hole and round corners in [cuts]. */
    fun label(p: Part, frame: Int, cuts: List<Area> = emptyList()): Area {
        val at = p.at(frame); val w = (p.name.length * 17).coerceIn(20, 175); val x = at.x.coerceIn(105, 895)
        val low = Area(x - w / 2, at.y + 66, x + w / 2, at.y + 102)
        val bad = cuts.filter { it.hits(low) }.ifEmpty { return low }
        val ways = listOf(low.move(0, -165)) + bad.flatMap { c -> listOf(low.move(c.r - low.l + 8, 0), low.move(c.l - low.r - 8, 0), low.move(0, c.b - low.t + 8), low.move(0, c.t - low.b - 8)) }
        return ways.filter { n -> cuts.none { it.hits(n) } && n.l >= 0 && n.r <= 1000 && n.t >= 0 && n.b <= 600 }.minByOrNull { abs(it.l - low.l) + abs(it.t - low.t) } ?: low
    }

    private fun shape(p: Part, frame: Int) = p.at(frame).let { if (p.shape == "Arrow") Area(it.x - 50, it.y - 33, it.x + 50, it.y + 33) else Area(it.x - 48, it.y - 44, it.x + 48, it.y + 44) }

    /** Labels that another object covers for a time: at least a quarter of the label. It looks at all 121 frames. */
    fun hidden(parts: List<Part>, cuts: List<Area> = emptyList()): List<String> = buildList {
        for (p in parts) for (o in parts) if (p !== o && p.inside == o.inside) {
            val f = (0..120).filter { t ->
                val a = label(p, t, cuts); val s = shape(o, t)
                val w = minOf(a.r, s.r) - maxOf(a.l, s.l); val h = minOf(a.b, s.b) - maxOf(a.t, s.t)
                w > 0 && h > 0 && w * h * 4 >= (a.r - a.l) * (a.b - a.t)
            }
            if (f.isNotEmpty()) add("“${p.name}” is behind ${o.name} in ${f.size} frames, first in frame ${f.first()}")
        }
        for (p in parts) if (cuts.isNotEmpty()) (0..120).firstOrNull { t -> cuts.any { it.hits(label(p, t, cuts)) } }?.let { add("“${p.name}” has no free place next to the camera hole in frame $it") }
    }

    /** The parts of one view: the overview, or the inside of the object [of]. */
    fun view(parts: List<Part>, of: String) = parts.filter { it.inside == of && it.name != of }

    fun encode(parts: List<Part>) =
        JSONArray(
                parts.map { JSONArray(listOf(it.shape, it.name, it.a.x, it.a.y, it.b.x, it.b.y, it.inside)) }
            )
            .toString()

    fun read(text: String) =
        runCatching {
                val a = JSONArray(text)
                (0 until a.length().coerceAtMost(12)).map { i ->
                    with(a.getJSONArray(i)) {
                        require(getString(0) in shapes)
                        Part(
                            getString(0),
                            getString(1).take(20),
                            bounds(Point(getInt(2), getInt(3))),
                            bounds(Point(getInt(4), getInt(5))),
                            optString(6).take(20),
                        )
                    }
                }
            }
            .getOrDefault(sample)

    data class Step(val label: String, val needs: Set<String>)

    fun parse(text: String) =
        text
            .lineSequence()
            .map { line ->
                Step(
                    line.substringBefore('|').trim(),
                    line
                        .substringAfter('|', "")
                        .split(',')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .toSet(),
                )
            }
            .filter { it.label.isNotEmpty() }
            .distinctBy { it.label }
            .take(24)
            .toList()

    fun gaps(steps: List<Step>): Map<String, Set<String>> {
        val seen = mutableSetOf<String>()
        return buildMap {
            for (s in steps) {
                val missing = s.needs - seen
                if (missing.isNotEmpty()) put(s.label, missing)
                seen.add(s.label)
            }
        }
    }

    data class Value(val label: String, val n: Double)

    fun series(text: String) =
        text
            .lineSequence()
            .mapNotNull { row ->
                val cells = row.split(',', '\t')
                val v = cells.getOrNull(1)?.trim()?.toDoubleOrNull() ?: return@mapNotNull null
                if (!v.isFinite() || abs(v) > 1e100 || cells.size != 2 || cells[0].isBlank()) null
                else Value(cells[0].trim().take(80), v)
            }
            .take(300)
            .toList()

    fun scale(values: List<Value>): List<Float> {
        if (values.isEmpty()) return emptyList()
        val lo = values.minOf { it.n }
        val hi = values.maxOf { it.n }
        return values.map { if (lo == hi) .5f else ((it.n - lo) / (hi - lo)).toFloat() }
    }
}
