package com.lockedin.morning.learn.make

import com.lockedin.morning.learn.ColourMath
import com.lockedin.morning.learn.puzzle.Pt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** The models behind the design bench: plans, folding, colour, cutting, assembly, circuits, signs and space. */
internal object Bench {
    // ---- A plan from one known length ----

    /** Real length of each side, when side [known] is [length] long. */
    fun sides(p: List<Pt>, known: Int, length: Double): List<Double> {
        val s = p.indices.map { p[it].to(p[(it + 1) % p.size]) }
        return s.map { it * length / s[known] }
    }

    fun area(p: List<Pt>, known: Int, length: Double): Double {
        val k = length / p[known].to(p[(known + 1) % p.size])
        return abs(p.indices.sumOf { i -> val a = p[i]; val b = p[(i + 1) % p.size]; a.x * b.y - b.x * a.y }) / 2 * k * k
    }

    /** Makes nearly straight corners exact, so that a finger sketch becomes a plan. */
    fun square(p: List<Pt>): List<Pt> {
        val out = p.toMutableList()
        for (i in 1 until out.size) { val a = out[i - 1]; val b = out[i]; if (abs(a.x - b.x) < abs(a.y - b.y) * .15) out[i] = Pt(a.x, b.y) else if (abs(a.y - b.y) < abs(a.x - b.x) * .15) out[i] = Pt(b.x, a.y) }
        val a = out.first()
        val z = out.last()
        if (out.size > 3) { if (abs(a.x - z.x) < abs(a.y - z.y) * .15) out[out.size - 1] = Pt(a.x, z.y) else if (abs(a.y - z.y) < abs(a.x - z.x) * .15) out[out.size - 1] = Pt(z.x, a.y) }
        return out
    }

    // ---- Cardboard that folds along drawn lines ----

    data class V3(val x: Double, val y: Double, val z: Double) {
        operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
        operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
        operator fun times(k: Double) = V3(x * k, y * k, z * k)
        infix fun dot(o: V3) = x * o.x + y * o.y + z * o.z
        infix fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
        val len get() = sqrt(this dot this)
    }

    data class Fold(val a: Pt, val b: Pt)

    private fun side(f: Fold, p: Pt) = (f.b.x - f.a.x) * (p.y - f.a.y) - (f.b.y - f.a.y) * (p.x - f.a.x)

    /** Extends a drawn line to the edge of a sheet of [w] by [h]. Null when the line is too short. */
    fun through(a: Pt, b: Pt, w: Double, h: Double): Fold? {
        if (a.to(b) < 5) return null
        val dx = b.x - a.x
        val dy = b.y - a.y
        val t = buildList {
            if (abs(dx) > 1e-6) { add(-a.x / dx); add((w - a.x) / dx) }
            if (abs(dy) > 1e-6) { add(-a.y / dy); add((h - a.y) / dy) }
        }.map { Pt(a.x + it * dx, a.y + it * dy) }.filter { it.x in -1e-6..w + 1e-6 && it.y in -1e-6..h + 1e-6 }
        val p = t.minByOrNull { it.x * dx + it.y * dy } ?: return null
        val q = t.maxByOrNull { it.x * dx + it.y * dy } ?: return null
        return if (p.to(q) < 5) null else Fold(p, q)
    }

    /** Two folds may not cross inside the sheet, because one fold would then stop the other one. */
    fun crosses(a: Fold, b: Fold) = side(a, b.a) * side(a, b.b) < -1e-6 && side(b, a.a) * side(b, a.b) < -1e-6

    private fun cut(poly: List<Pt>, f: Fold, keep: Int): List<Pt> {
        val out = mutableListOf<Pt>()
        for (i in poly.indices) {
            val p = poly[i]
            val q = poly[(i + 1) % poly.size]
            val sp = side(f, p) * keep
            val sq = side(f, q) * keep
            if (sp >= -1e-9) out += p
            if (sp > 1e-9 && sq < -1e-9 || sp < -1e-9 && sq > 1e-9) { val t = sp / (sp - sq); out += Pt(p.x + t * (q.x - p.x), p.y + t * (q.y - p.y)) }
        }
        return out
    }

    private fun turn(p: V3, a: V3, axis: V3, angle: Double): V3 {
        val k = axis * (1 / axis.len)
        val v = p - a
        return a + v * cos(angle) + (k cross v) * sin(angle) + k * ((k dot v) * (1 - cos(angle)))
    }

    /** The panels in space. The largest panel stays flat. [part] goes from 0 (flat) to 1 (each fold at its full angle in degrees). */
    fun fold(w: Double, h: Double, folds: List<Fold>, angles: List<Int>, part: Double): List<List<V3>> {
        var panels = listOf(listOf(Pt(0.0, 0.0), Pt(w, 0.0), Pt(w, h), Pt(0.0, h)))
        folds.forEach { f -> panels = panels.flatMap { p -> listOf(cut(p, f, 1), cut(p, f, -1)).filter { it.size >= 3 && size(it) > 1 } } }
        fun mid(p: List<Pt>) = Pt(p.sumOf { it.x } / p.size, p.sumOf { it.y } / p.size)
        val base = mid(panels.maxBy(::size))
        return panels.map { p ->
            val m = mid(p)
            // A panel turns around each fold between it and the base. The fold next to the panel turns first.
            val path = folds.indices.filter { side(folds[it], m) * side(folds[it], base) < 0 }.sortedBy { i -> folds.indices.count { j -> j != i && side(folds[j], mid2(folds[i])) * side(folds[j], base) < 0 } }.reversed()
            var v = p.map { V3(it.x, it.y, 0.0) }
            path.forEach { i -> val f = folds[i]; val s = if (side(f, base) > 0) -1 else 1; val a = V3(f.a.x, f.a.y, 0.0); val axis = V3(f.b.x, f.b.y, 0.0) - a; v = v.map { turn(it, a, axis, s * part * angles[i] * PI / 180) } }
            v
        }
    }

    private fun mid2(f: Fold) = Pt((f.a.x + f.b.x) / 2, (f.a.y + f.b.y) / 2)

    private fun size(p: List<Pt>) = abs(p.indices.sumOf { i -> val a = p[i]; val b = p[(i + 1) % p.size]; a.x * b.y - b.x * a.y }) / 2

    // ---- Colours for people who see colours differently ----

    enum class Eyes(val label: String, val m: DoubleArray) {
        All("Full colour vision", doubleArrayOf(1.0, .0, .0, .0, 1.0, .0, .0, .0, 1.0)),
        Protan("No red cones", doubleArrayOf(.152286, 1.052583, -.204868, .114503, .786281, .099216, -.003882, -.048116, 1.051998)),
        Deutan("No green cones", doubleArrayOf(.367322, .860646, -.227968, .280085, .672501, .047413, -.011820, .042940, .968881)),
        Tritan("No blue cones", doubleArrayOf(1.255528, -.076749, -.178779, -.078411, .930809, .147602, .004733, .691367, .303900)),
    }

    private fun lin(v: Int) = (v / 255.0).let { if (it <= .04045) it / 12.92 else ((it + .055) / 1.055).pow(2.4) }

    private fun gam(v: Double) = v.coerceIn(.0, 1.0).let { ((if (it <= .0031308) it * 12.92 else 1.055 * it.pow(1 / 2.4) - .055) * 255).roundToInt() }

    /** Machado, Oliveira and Fernandes (2009), full severity. */
    fun seen(c: Int, e: Eyes): Int {
        val v = listOf(lin(ColourMath.red(c)), lin(ColourMath.green(c)), lin(ColourMath.blue(c)))
        fun row(i: Int) = gam(v.indices.sumOf { e.m[i * 3 + it] * v[it] })
        return ColourMath.pack(row(0), row(1), row(2))
    }

    private fun lab(c: Int): DoubleArray {
        val r = lin(ColourMath.red(c))
        val g = lin(ColourMath.green(c))
        val b = lin(ColourMath.blue(c))
        fun f(t: Double) = if (t > .008856) Math.cbrt(t) else 7.787 * t + 16 / 116.0
        val x = f((.4124 * r + .3576 * g + .1805 * b) / .95047)
        val y = f(.2126 * r + .7152 * g + .0722 * b)
        val z = f((.0193 * r + .1192 * g + .9505 * b) / 1.08883)
        return doubleArrayOf(116 * y - 16, 500 * (x - y), 200 * (y - z))
    }

    fun apart(a: Int, b: Int) = lab(a).zip(lab(b).toList()).sumOf { (x, y) -> (x - y) * (x - y) }.let(::sqrt)

    const val CLEAR = 22.0

    /** The nearest two colours of a chart for each kind of vision. */
    fun worst(colours: List<Int>): Map<Eyes, Triple<Int, Int, Double>> =
        Eyes.entries.associateWith { e -> colours.indices.flatMap { i -> (i + 1..colours.lastIndex).map { j -> Triple(i, j, apart(seen(colours[i], e), seen(colours[j], e))) } }.minBy { it.third } }

    val BROKEN = listOf(listOf(0xC0392B, 0x4C8C2B, 0x8A6D1F, 0x2E86C1), listOf(0xE67E22, 0x7CB342, 0xC0CA33, 0x8D6E63), listOf(0x8E44AD, 0x2C5FC9, 0x3F6FB5, 0x16A085))

    // ---- Cutting parts from one sheet ----

    data class Part(val w: Int, val h: Int, val name: String)

    data class Put(val x: Int, val y: Int, val turned: Boolean = false)

    fun box(p: Part, at: Put) = if (at.turned) p.h to p.w else p.w to p.h

    fun problem(w: Int, h: Int, parts: List<Part>, puts: List<Put?>): String? {
        val b = puts.mapIndexedNotNull { i, u -> u?.let { val (bw, bh) = box(parts[i], it); intArrayOf(it.x, it.y, it.x + bw, it.y + bh, i) } }
        b.find { it[0] < 0 || it[1] < 0 || it[2] > w || it[3] > h }?.let { return "Part ${parts[it[4]].name} is not fully on the sheet." }
        for (i in b.indices) for (j in i + 1..b.lastIndex) if (b[i][0] < b[j][2] && b[j][0] < b[i][2] && b[i][1] < b[j][3] && b[j][1] < b[i][3]) return "Parts ${parts[b[i][4]].name} and ${parts[b[j][4]].name} overlap."
        return null
    }

    /** Length of the sheet that the parts use, from the left edge. The rest stays in one piece. */
    fun used(parts: List<Part>, puts: List<Put?>) = puts.mapIndexed { i, u -> u?.let { it.x + box(parts[i], it).first } ?: 0 }.maxOrNull() ?: 0

    /** Many random orders with a bottom-left rule. It is a good result, not a proof of the best one. */
    fun pack(w: Int, h: Int, parts: List<Part>, seed: Int = 3, tries: Int = 400): List<Put>? {
        val r = Random(seed)
        var best: List<Put>? = null
        var least = Int.MAX_VALUE
        repeat(tries) { n ->
            val order = if (n == 0) parts.indices.sortedByDescending { parts[it].w * parts[it].h } else parts.indices.shuffled(r)
            val puts = arrayOfNulls<Put>(parts.size)
            val done = mutableListOf<IntArray>()
            for (i in order) {
                val xs = (listOf(0) + done.map { it[2] }).distinct().sorted()
                val ys = (listOf(0) + done.map { it[3] }).distinct().sorted()
                val at = listOf(false, true).shuffled(r).flatMap { t -> val (bw, bh) = box(parts[i], Put(0, 0, t)); xs.flatMap { x -> ys.map { y -> Put(x, y, t) } }.filter { u -> u.x + bw <= w && u.y + bh <= h && done.none { u.x < it[2] && it[0] < u.x + bw && u.y < it[3] && it[1] < u.y + bh } } }.minByOrNull { u -> (u.x + box(parts[i], u).first) * 1000 + u.y } ?: return@repeat
                val (bw, bh) = box(parts[i], at)
                puts[i] = at
                done += intArrayOf(at.x, at.y, at.x + bw, at.y + bh)
            }
            val l = puts.filterNotNull()
            val u = used(parts, l)
            if (u < least) { least = u; best = l }
        }
        return best
    }

    fun parts(seed: Int): List<Part> = Random(seed).let { r -> List(6) { Part(r.nextInt(2, 8), r.nextInt(2, 6), "ABCDEF"[it].toString()) } }

    // ---- The order of assembly ----

    /** [after] = the parts that must be there first. */
    data class Piece(val name: String, val after: List<Int>, val why: String)

    data class Kit(val name: String, val pieces: List<Piece>)

    val KITS =
        listOf(
            Kit("Bicycle wheel", listOf(Piece("Hub", emptyList(), ""), Piece("Spokes", listOf(0), "The spokes hook into the hub."), Piece("Rim", listOf(1), "The spokes pull the rim to the hub."), Piece("Rim tape", listOf(2), "The tape covers the spoke holes in the rim."), Piece("Inner tube", listOf(3), "Without the tape, the spoke holes damage the tube."), Piece("Second edge of the tyre", listOf(4), "The tube must be inside before the tyre closes."))),
            Kit("Ballpoint pen", listOf(Piece("Lower barrel", emptyList(), ""), Piece("Spring", listOf(0), "The spring rests in the lower barrel."), Piece("Ink refill", listOf(1), "The refill goes through the spring."), Piece("Click mechanism", emptyList(), ""), Piece("Upper barrel", listOf(2, 3), "It closes the refill and holds the click mechanism."))),
            Kit("Gear box", listOf(Piece("Housing", emptyList(), ""), Piece("Bearings", listOf(0), "The housing holds the bearings."), Piece("Shaft with gears", listOf(1), "The shaft turns in the bearings."), Piece("Oil seal", listOf(2), "The seal goes around the shaft."), Piece("Gasket", listOf(0), "The gasket lies on the edge of the housing."), Piece("Cover", listOf(3, 4), "The cover closes the box and presses the gasket."), Piece("Oil", listOf(5), "Without the cover the oil runs out."))),
            Kit("Door hinge", listOf(Piece("Plate on the frame", emptyList(), ""), Piece("Plate on the door", emptyList(), ""), Piece("Door in position", listOf(0, 1), "Both plates must be fixed so that their rings meet."), Piece("Hinge pin", listOf(2), "The pin goes through both rings."), Piece("Cap", listOf(3), "The cap covers the pin."))),
        )

    /** Index of the first piece that comes too early, or −1. */
    fun early(k: Kit, order: List<Int>) = order.indices.firstOrNull { i -> k.pieces[order[i]].after.any { it !in order.take(i) } } ?: -1

    // ---- A circuit with switches ----

    /** Nodes on a 4 × 4 grid. The battery is between node 0 and node 15, the lamp sits on [lamp]. */
    data class Wire(val a: Int, val b: Int, val open: Boolean?)

    data class Circuit(val wires: List<Wire>, val lamp: Int)

    const val SIDE = 4

    fun circuit(seed: Int): Circuit {
        val r = Random(seed)
        while (true) {
            val all = (0 until SIDE * SIDE).flatMap { n -> listOfNotNull((n + 1).takeIf { n % SIDE < SIDE - 1 }, (n + SIDE).takeIf { n / SIDE < SIDE - 1 }).map { n to it } }.shuffled(r).take(19)
            val w = all.map { (a, b) -> Wire(a, b, when (r.nextInt(10)) { in 0..2 -> true; in 3..4 -> false; else -> null }) }
            val paths = paths(Circuit(w, 0))
            // One closed way that is not too short, and at least one tempting way that a switch blocks.
            if (paths.size == 1 && paths[0].size >= 7 && paths(Circuit(w.map { it.copy(open = null) }, 0)).size >= 4) return Circuit(w, w.indexOfFirst { x -> paths[0].zipWithNext().any { (a, b) -> setOf(a, b) == setOf(x.a, x.b) } && x.open == null }.coerceAtLeast(0))
        }
    }

    fun paths(c: Circuit): List<List<Int>> {
        val out = mutableListOf<List<Int>>()
        fun go(p: List<Int>) {
            if (out.size > 40) return
            if (p.last() == SIDE * SIDE - 1) { out += p; return }
            c.wires.filter { it.open != true && (it.a == p.last() || it.b == p.last()) }.map { if (it.a == p.last()) it.b else it.a }.filter { it !in p }.forEach { go(p + it) }
        }
        go(listOf(0))
        return out
    }

    enum class Step { Ok, NoWire, OpenSwitch, Back }

    fun step(c: Circuit, path: List<Int>, to: Int): Step {
        if (path.size > 1 && path[path.size - 2] == to) return Step.Back
        val w = c.wires.find { (it.a == path.last() && it.b == to) || (it.b == path.last() && it.a == to) } ?: return Step.NoWire
        return if (w.open == true) Step.OpenSwitch else Step.Ok
    }

    // ---- Signs in a building ----

    /** A grid of rooms. '#' is a wall, 'E' the entrance, 'T' the target. [signs] has a direction (0 up, 1 right, 2 down, 3 left) at a cell. */
    val HALLS = listOf(
        listOf("#########", "#E..#...#", "##.##.#.#", "#......##", "#.##.#..#", "#.#..##.#", "#...#..T#", "#########"),
        listOf("#########", "#E.....##", "#.##.#..#", "#..#.##.#", "##...#..#", "#..#...##", "#.##.#.T#", "#########"),
    )

    private val moves = listOf(-1 to 0, 0 to 1, 1 to 0, 0 to -1)

    fun find(h: List<String>, c: Char): Pair<Int, Int> = h.indexOfFirst { c in it }.let { it to h[it].indexOf(c) }

    /** A visitor follows a sign when there is one. At a crossing without a sign the visitor guesses. Null = lost after 200 steps. */
    fun visit(h: List<String>, signs: Map<Pair<Int, Int>, Int>, seed: Int): List<Pair<Int, Int>>? {
        val r = Random(seed)
        var at = find(h, 'E')
        var from: Pair<Int, Int>? = null
        val out = mutableListOf(at)
        while (h[at.first][at.second] != 'T') {
            if (out.size > 200) return null
            val open = moves.map { at.first + it.first to at.second + it.second }.filter { h[it.first][it.second] != '#' }
            val told = signs[at]?.let { d -> at.first + moves[d].first to at.second + moves[d].second }?.takeIf { it in open }
            val next = told ?: open.filter { it != from }.ifEmpty { open }.random(r)
            from = at
            at = next
            out += at
        }
        return out
    }

    data class Visits(val found: Int, val steps: Int)

    fun visitors(h: List<String>, signs: Map<Pair<Int, Int>, Int>, n: Int = 100): Visits = (0 until n).mapNotNull { visit(h, signs, it) }.let { l -> Visits(l.size, if (l.isEmpty()) 0 else l.map { it.size - 1 }.average().roundToInt()) }

    fun shortest(h: List<String>): Int {
        val start = find(h, 'E')
        val dist = mutableMapOf(start to 0)
        val q = ArrayDeque(listOf(start))
        while (q.isNotEmpty()) { val p = q.removeFirst(); moves.map { p.first + it.first to p.second + it.second }.filter { h[it.first][it.second] != '#' && it !in dist }.forEach { dist[it] = dist.getValue(p) + 1; q += it } }
        return dist.getValue(find(h, 'T'))
    }

    // ---- Parts that move through space ----

    /** A box with its lowest corner and its size, in centimetres. */
    data class Block(val name: String, val x: Int, val y: Int, val z: Int, val w: Int, val d: Int, val h: Int)

    /** First share of the movement (0–100) where the moving box touches a fixed one, with its name. */
    fun crash(move: Block, by: Triple<Int, Int, Int>, fixed: List<Block>): Pair<Int, String>? {
        for (p in 0..100) {
            val x = move.x + by.first * p / 100.0
            val y = move.y + by.second * p / 100.0
            val z = move.z + by.third * p / 100.0
            fixed.find { f -> x < f.x + f.w && f.x < x + move.w && y < f.y + f.d && f.y < y + move.d && z < f.z + f.h && f.z < z + move.h }?.let { return p to it.name }
        }
        return null
    }

    // ---- Perspective ----

    fun meet(a: Pt, b: Pt, c: Pt, d: Pt): Pt? {
        val k = (a.x - b.x) * (c.y - d.y) - (a.y - b.y) * (c.x - d.x)
        if (abs(k) < 1e-6) return null
        val m = a.x * b.y - a.y * b.x
        val n = c.x * d.y - c.y * d.x
        return Pt((m * (c.x - d.x) - (a.x - b.x) * n) / k, (m * (c.y - d.y) - (a.y - b.y) * n) / k)
    }

    data class View(val left: Pt, val right: Pt, val top: Pt, val bottom: Pt, val a: Pair<Pt, Pt>, val b: Pair<Pt, Pt>)

    /** A box in two-point perspective. [View.a] and [View.b] are the far vertical edges, as top and bottom. */
    fun perspective(seed: Int): View {
        val r = Random(seed)
        val y = r.nextDouble(35.0, 55.0)
        val l = Pt(r.nextDouble(4.0, 14.0), y)
        val q = Pt(r.nextDouble(86.0, 96.0), y)
        val x = r.nextDouble(42.0, 58.0)
        val top = Pt(x, y - r.nextDouble(16.0, 26.0))
        val bottom = Pt(x, y + r.nextDouble(18.0, 34.0))
        fun far(v: Pt, k: Double) = Pt(top.x + (v.x - top.x) * k, top.y + (v.y - top.y) * k) to Pt(bottom.x + (v.x - bottom.x) * k, bottom.y + (v.y - bottom.y) * k)
        return View(l, q, top, bottom, far(l, r.nextDouble(.3, .5)), far(q, r.nextDouble(.3, .5)))
    }

    // ---- An icon at its real size ----

    /** Reduces a drawing of n × n cells to [to] × [to], as Android does: only the coverage stays. */
    fun shrink(cells: List<Boolean>, n: Int, to: Int): List<Float> =
        List(to * to) { i ->
            val x0 = (i % to) * n / to.toDouble()
            val y0 = (i / to) * n / to.toDouble()
            val k = n / to.toDouble()
            var s = 0.0
            for (y in y0.toInt() until minOf(n, Math.ceil(y0 + k).toInt())) for (x in x0.toInt() until minOf(n, Math.ceil(x0 + k).toInt())) if (cells[y * n + x]) s += (minOf(x + 1.0, x0 + k) - maxOf(x.toDouble(), x0)) * (minOf(y + 1.0, y0 + k) - maxOf(y.toDouble(), y0))
            (s / (k * k)).toFloat()
        }

    /** Share of small cells that are neither clear nor full. Much grey means that details are lost. */
    fun blur(small: List<Float>) = small.count { it > .2f && it < .8f } * 100 / small.count { it > .2f }.coerceAtLeast(1)

    // ---- Familiar things for scale, in centimetres ----

    val THINGS = listOf(Triple("Bank card", 8.6, 5.4), Triple("Phone", 7.2, 14.7), Triple("Sheet of A4 paper", 21.0, 29.7), Triple("Chair", 45.0, 85.0), Triple("Door", 80.0, 200.0), Triple("Adult, 1.7 m", 50.0, 170.0), Triple("Car", 430.0, 150.0))

    /** The thing that is nearest in size, so that both fit in one picture. */
    fun beside(h: Double) = THINGS.minBy { abs(kotlin.math.ln(it.third / h)) }

    // ---- Negative space: the learner draws the object from the space around it. ----

    val SHAPES: Map<String, List<Pt>> =
        mapOf(
            "Cup" to poly("20,25 70,25 70,35 88,38 88,62 70,66 66,82 26,82"),
            "House" to poly("50,12 88,44 78,44 78,86 58,86 58,60 42,60 42,86 22,86 22,44 12,44"),
            "Bottle" to poly("42,8 58,8 58,30 68,44 68,92 32,92 32,44 42,30"),
            "Chair" to poly("26,8 34,8 34,48 74,48 74,92 66,92 66,58 34,58 34,92 26,92"),
            "Key" to poly("12,38 24,28 38,32 44,44 90,44 90,60 82,60 82,52 74,52 74,58 66,58 66,52 44,52 38,64 24,68 12,58"),
        )

    private fun poly(t: String) = t.split(' ').map { Pt(it.substringBefore(',').toDouble(), it.substringAfter(',').toDouble()) }

    fun inside(p: List<Pt>, x: Double, y: Double): Boolean {
        var c = false
        var j = p.lastIndex
        for (i in p.indices) { if ((p[i].y > y) != (p[j].y > y) && x < (p[j].x - p[i].x) * (y - p[i].y) / (p[j].y - p[i].y) + p[i].x) c = !c; j = i }
        return c
    }

    /** Shared area divided by the total area of both shapes, in percent. */
    fun overlap(a: List<Pt>, b: List<Pt>): Int {
        var both = 0
        var any = 0
        for (y in 1..99 step 2) for (x in 1..99 step 2) { val p = inside(a, x.toDouble(), y.toDouble()); val q = inside(b, x.toDouble(), y.toDouble()); if (p && q) both++; if (p || q) any++ }
        return if (any == 0) 0 else both * 100 / any
    }
}
