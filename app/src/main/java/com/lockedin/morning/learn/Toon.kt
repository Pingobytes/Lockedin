package com.lockedin.morning.learn

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * The explainer videos (assets/lessons): short animated lessons. A lesson is a text file, not a film, so 40 of them are
 * smaller than one photo. The picture at a moment depends only on that moment, so you can go back and forward.
 * The stage is 160 wide and 140 high. No Android here: a test draws the same pictures on a computer.
 *
 *     ## Biology                                    the group of the lessons below
 *     # heart | How your heart works | ❤️           id, title, picture
 *     @bg #16305E #0E1E3E                           the colour of the background, top and bottom
 *     @about One line for the list.
 *     @poster 4                                     the sentence whose last picture is the poster
 *     Your heart is a pump.                         a sentence: a new step
 *     + body blob 80 40 110 60 80 100 50 60 #E2566B a new thing on the stage: name, kind, numbers, colour
 *     > body dx=20 s=1.2 sec=1.5                    moves it to these values in 1.5 seconds
 *     * body pulse=1.08,0.9                         something that goes on and on
 *     ~ 0.8                                         the next lines start 0.8 seconds later
 *     - body                                        it goes away
 *     ? Question | right | wrong | wrong | wrong | = why
 *     = front of a card | back
 *     ! One line to remember.
 */
object Toon {
    const val W = 160f
    const val H = 140f

    class Say(val text: String, val at: Long, val ms: Long)
    class Lesson internal constructor(val id: String, val title: String, val pic: String, val group: String, val about: String, val top: Int, val low: Int, val poster: Long,
                 internal val things: List<Thing>, val says: List<Say>, val questions: List<Ai.Mcq>, val cards: List<Ai.Flash>, val points: List<String>, val errors: List<String>) {
        val ms: Long get() = says.lastOrNull()?.let { it.at + it.ms } ?: 0
        fun step(t: Long): Int = says.indexOfLast { it.at <= t }.coerceAtLeast(0)
    }

    /** Draws on a canvas. [width] 0 = fill the shape. The colour goes from [top] at [y0] to [low] at [y1]. */
    interface Pen {
        fun shape(lines: List<FloatArray>, closed: Boolean, width: Float, top: Int, low: Int, y0: Float, y1: Float, a: Float)
        fun words(t: String, x: Float, y: Float, size: Float, turn: Float, color: Int, a: Float, align: Int)
    }

    // What can change with time. VIS and POP belong to the way in and out.
    private const val DX = 0; private const val DY = 1; private const val S = 2; private const val SX = 3; private const val SY = 4; private const val ROT = 5
    private const val A = 6; private const val T = 7; private const val V = 8; private const val VIS = 9; private const val POP = 10
    private val PROPS = mapOf("dx" to DX, "dy" to DY, "s" to S, "sx" to SX, "sy" to SY, "rot" to ROT, "a" to A, "t" to T, "v" to V)

    private class Key(val at: Long, val ms: Long, val to: Float, val line: Boolean)
    private class Tint(val at: Long, val ms: Long, val top: Int, val low: Int)
    private class Loop(val kind: String, val a: Float, val b: Float, val from: Long, var until: Long = Long.MAX_VALUE)

    internal class Thing(val id: String, val kind: String, val lines: List<FloatArray>, val closed: Boolean, val num: List<Float>, val opt: Map<String, String>, val text: String,
                         val top: Int, val low: Int, val edge: Int?, val width: Float, val px: Float, val py: Float, val parent: Thing?, val z: Int, val from: Long) {
        private val start = floatArrayOf(0f, 0f, 1f, 1f, 1f, 0f, 1f, 1f, 0f, 0f, 1f)
        private val keys = Array(start.size) { mutableListOf<Key>() }
        private val tints = mutableListOf<Tint>()
        private val loops = mutableListOf<Loop>()
        val y0: Float = lines.minOfOrNull { l -> l.filterIndexed { i, _ -> i % 2 == 1 }.minOrNull() ?: 0f } ?: 0f
        val y1: Float = lines.maxOfOrNull { l -> l.filterIndexed { i, _ -> i % 2 == 1 }.maxOrNull() ?: 0f } ?: 0f

        fun set(p: Int, v: Float) { start[p] = v }
        fun key(p: Int, at: Long, ms: Long, to: Float, line: Boolean = false) { keys[p] += Key(at, ms, to, line) }
        fun tint(at: Long, ms: Long, top: Int, low: Int) { tints += Tint(at, ms, top, low) }
        fun loop(kind: String, a: Float, b: Float, at: Long) { loops.filter { it.kind == kind }.forEach { it.until = min(it.until, at) }; loops += Loop(kind, a, b, at) }
        fun stop(at: Long) = loops.forEach { it.until = min(it.until, at) }

        fun at(p: Int, t: Long): Float {
            var v = start[p]
            for (k in keys[p]) {
                if (t <= k.at) break
                v = if (t >= k.at + k.ms) k.to else v + (k.to - v) * ((t - k.at) / k.ms.toFloat()).let { if (k.line) it else it * it * (3 - 2 * it) }
            }
            return v
        }

        fun colours(t: Long): Pair<Int, Int> {
            var a = top; var b = low
            for (k in tints) { if (t <= k.at) break; val f = ((t - k.at) / k.ms.toFloat()).coerceAtMost(1f); a = mix(a, k.top, f); b = mix(b, k.low, f) }
            return a to b
        }

        /** Scale x, scale y, turn, move x, move y: all of them at [t]. */
        fun pose(t: Long): FloatArray {
            val s = at(S, t) * at(POP, t)
            val out = floatArrayOf(s * at(SX, t), s * at(SY, t), at(ROT, t), at(DX, t), at(DY, t))
            for (l in loops) {
                if (t < l.from) continue
                val p = (min(t, l.until) - l.from) / 1000f / l.b.coerceAtLeast(0.05f)
                val w = sin(2 * PI * p).toFloat()
                when (l.kind) {
                    "spin" -> out[2] += 360f * p * l.a
                    "pulse" -> { val k = 1 + (l.a - 1) * (0.5f - 0.5f * cos(2 * PI * p).toFloat()); out[0] *= k; out[1] *= k }
                    "sway" -> out[2] += l.a * w
                    "float" -> out[4] += l.a * w
                    "slide" -> out[3] += l.a * w
                }
            }
            return out
        }
        /** How much you see of it, with its group. */
        fun seen(t: Long): Float {
            if (t < from) return 0f
            var a = at(VIS, t) * at(A, t)
            for (l in loops) if (l.kind == "blink" && t in l.from..l.until) a *= 0.5f + 0.5f * cos(2 * PI * (t - l.from) / 1000.0 / l.b).toFloat()
            return a * (parent?.seen(t) ?: 1f)
        }
    }

    fun mix(a: Int, b: Int, f: Float): Int {
        fun c(s: Int) = ((a shr s and 255) + ((b shr s and 255) - (a shr s and 255)) * f).toInt().coerceIn(0, 255) shl s
        return c(16) or c(8) or c(0)
    }

    // ------------------------------------------------------------------ drawing

    /** The stage at [t] milliseconds. The caller paints the background. */
    fun draw(l: Lesson, t: Long, pen: Pen) {
        for (e in l.things) {
            val a = e.seen(t)
            if (a <= 0.004f || e.kind == "group") continue
            val (top, low) = e.colours(t)
            // From the thing to its group, and on to the stage.
            val chain = generateSequence(e) { it.parent }.map { it to it.pose(t) }.toList()
            fun place(x: Float, y: Float, out: FloatArray, i: Int) {
                var px = x; var py = y
                for ((g, p) in chain) {
                    val ux = (px - g.px) * p[0]; val uy = (py - g.py) * p[1]
                    val r = p[2] * PI / 180; val c = cos(r).toFloat(); val s = sin(r).toFloat()
                    px = ux * c - uy * s + g.px + p[3]; py = ux * s + uy * c + g.py + p[4]
                }
                out[i] = px; out[i + 1] = py
            }
            val big = chain.fold(1f) { k, (_, p) -> k * (abs(p[0]) + abs(p[1])) / 2 }
            if (e.kind == "text") {
                val at = FloatArray(2); place(e.px, e.py, at, 0)
                val n = e.at(V, t)
                val word = if ("{v}" in e.text) e.text.replace("{v}", if (abs(n) < 10 && e.opt["dp"] != null) "%.${e.opt["dp"]}f".format(java.util.Locale.UK, n) else "%,d".format(java.util.Locale.UK, Math.round(n))) else e.text
                pen.words(word, at[0], at[1], e.num[2] * big, chain.fold(0f) { r, (_, p) -> r + p[2] }, top, a, when (e.opt["align"]) { "l" -> -1; "r" -> 1; else -> 0 })
                continue
            }
            val part = e.at(T, t).coerceIn(0f, 1f)
            var lines = e.lines
            var closed = e.closed
            var head: FloatArray? = null
            when (e.kind) {
                "flow" -> {
                    val n = e.opt["n"]?.toIntOrNull() ?: 6; val r = e.opt["r"]?.toFloatOrNull() ?: 1.6f; val sec = e.opt["sec"]?.toFloatOrNull() ?: 3f
                    lines = (0 until n).mapNotNull { i -> val p = ((t - e.from) / 1000f / sec + i / n.toFloat()) % 1f; if (p > part) null else along(e.lines[0], p).let { circle(it[0], it[1], r, r, 12) } }
                }
                "wave" -> {
                    val (x, y, w, amp, len) = e.num; val sec = e.opt["sec"]?.toFloatOrNull() ?: 2f; val deep = e.opt["to"]?.toFloatOrNull()
                    val n = 64; val go = (t - e.from) / 1000f / sec * (if (e.opt["dir"] == "l") -1 else 1)
                    val p = FloatArray((n + 1) * 2 + if (deep != null) 4 else 0)
                    for (i in 0..n) { val at = w * part * i / n; p[i * 2] = x + at; p[i * 2 + 1] = y - amp * sin(2 * PI * (at / len - go)).toFloat() }
                    if (deep != null) { p[n * 2 + 2] = x + w * part; p[n * 2 + 3] = y + deep; p[n * 2 + 4] = x; p[n * 2 + 5] = y + deep }
                    lines = listOf(p); closed = deep != null
                }
                "pie" -> lines = listOf(slice(e.num[0], e.num[1], e.num[2], e.num[3], e.num[4] * part))
                "arrow" -> {
                    val cut = if (part < 1f) trim(e.lines[0], part) else e.lines[0]
                    lines = listOf(cut)
                    if (part > 0.05f) head = tip(cut, e.opt["head"]?.toFloatOrNull() ?: (2.2f + e.width * 1.7f))
                }
                else -> if (part < 1f && (!e.closed || e.width > 0 && e.edge == null)) { lines = e.lines.map { trim(if (e.closed) it + floatArrayOf(it[0], it[1]) else it, part) }; closed = false }
            }
            var y0 = e.y0; var y1 = e.y1
            if (e.kind == "wave") { y0 = e.num[1] - e.num[3]; y1 = e.num[1] + (e.opt["to"]?.toFloatOrNull() ?: e.num[3]) }
            val spot = FloatArray(4); place(e.px, y0, spot, 0); place(e.px, y1, spot, 2)
            fun put(l: FloatArray) = FloatArray(l.size).also { o -> var i = 0; while (i < l.size) { place(l[i], l[i + 1], o, i); i += 2 } }
            val done = lines.filter { it.size >= 4 }.map(::put)
            if (done.isEmpty()) continue
            // A shape is full, or a line. With an edge it is both.
            if (e.edge != null) { pen.shape(done, closed, 0f, top, low, spot[1], spot[3], a); pen.shape(done, closed, e.width * big, e.edge, e.edge, 0f, 1f, a) }
            else pen.shape(done, closed, e.width * big, top, low, spot[1], spot[3], a)
            head?.let { pen.shape(listOf(put(it)), true, 0f, top, low, spot[1], spot[3], a) }
        }
    }

    // ------------------------------------------------------------------ shapes, all as points

    private fun circle(x: Float, y: Float, rx: Float, ry: Float, n: Int = 44) = FloatArray(n * 2) { i -> val a = 2 * PI * (i / 2) / n; if (i % 2 == 0) x + rx * cos(a).toFloat() else y + ry * sin(a).toFloat() }
    /** 0 degrees = up, and it goes with the clock. */
    private fun arc(x: Float, y: Float, r: Float, from: Float, sweep: Float): FloatArray {
        val n = (abs(sweep) / 6).toInt().coerceIn(2, 60)
        return FloatArray((n + 1) * 2) { i -> val a = (from + sweep * (i / 2) / n - 90) * PI / 180; if (i % 2 == 0) x + r * cos(a).toFloat() else y + r * sin(a).toFloat() }
    }
    private fun slice(x: Float, y: Float, r: Float, from: Float, sweep: Float) = if (abs(sweep) >= 359.9f) circle(x, y, r, r, 60) else floatArrayOf(x, y) + arc(x, y, r, from, sweep)
    private fun box(x: Float, y: Float, w: Float, h: Float, r0: Float): FloatArray {
        val r = min(r0, min(w, h) / 2)
        if (r <= 0f) return floatArrayOf(x, y, x + w, y, x + w, y + h, x, y + h)
        return arc(x + w - r, y + r, r, 0f, 90f) + arc(x + w - r, y + h - r, r, 90f, 90f) + arc(x + r, y + h - r, r, 180f, 90f) + arc(x + r, y + r, r, 270f, 90f)
    }

    /** A soft line through all points (Catmull-Rom). */
    private fun soft(p: List<Float>, round: Boolean): FloatArray {
        val n = p.size / 2
        if (n < 3) return p.toFloatArray()
        fun x(i: Int) = p[(if (round) Math.floorMod(i, n) else i.coerceIn(0, n - 1)) * 2]
        fun y(i: Int) = p[(if (round) Math.floorMod(i, n) else i.coerceIn(0, n - 1)) * 2 + 1]
        val out = mutableListOf<Float>(); val steps = 10
        fun f(a: Float, b: Float, c: Float, d: Float, t: Float) = 0.5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)
        for (i in 0 until if (round) n else n - 1) for (k in 0 until steps) {
            val t = k / steps.toFloat()
            out += f(x(i - 1), x(i), x(i + 1), x(i + 2), t); out += f(y(i - 1), y(i), y(i + 1), y(i + 2), t)
        }
        if (!round) { out += p[p.size - 2]; out += p[p.size - 1] }
        return out.toFloatArray()
    }

    /** "M x y L x y C … Q … Z", with capital letters only. */
    private fun path(d: String): List<FloatArray>? {
        val out = mutableListOf<FloatArray>(); var now = mutableListOf<Float>()
        val tok = Regex("[A-Z]|-?[0-9.]+").findAll(d).map { it.value }.toList()
        var i = 0; var cmd = ""
        fun num() = tok.getOrNull(i++)?.toFloatOrNull() ?: throw IllegalArgumentException(d)
        try {
            while (i < tok.size) {
                if (tok[i][0].isLetter()) cmd = tok[i++]
                when (cmd) {
                    "M" -> { if (now.isNotEmpty()) out += now.toFloatArray(); now = mutableListOf(num(), num()); cmd = "L" }
                    "L" -> { now += num(); now += num() }
                    "Q", "C" -> {
                        val x0 = now[now.size - 2]; val y0 = now[now.size - 1]; val c = List(if (cmd == "Q") 4 else 6) { num() }
                        for (k in 1..24) {
                            val t = k / 24f; val u = 1 - t
                            if (cmd == "Q") { now += u * u * x0 + 2 * u * t * c[0] + t * t * c[2]; now += u * u * y0 + 2 * u * t * c[1] + t * t * c[3] }
                            else { now += u * u * u * x0 + 3 * u * u * t * c[0] + 3 * u * t * t * c[2] + t * t * t * c[4]; now += u * u * u * y0 + 3 * u * u * t * c[1] + 3 * u * t * t * c[3] + t * t * t * c[5] }
                        }
                    }
                    "Z" -> {}
                    else -> return null
                }
            }
        } catch (_: IllegalArgumentException) { return null } catch (_: IndexOutOfBoundsException) { return null }
        if (now.isNotEmpty()) out += now.toFloatArray()
        return out.takeIf { it.isNotEmpty() }
    }

    private fun length(l: FloatArray): Float { var s = 0f; var i = 2; while (i < l.size) { s += hypot(l[i] - l[i - 2], l[i + 1] - l[i - 1]); i += 2 }; return s }

    /** The point at [part] of the way. */
    private fun along(l: FloatArray, part: Float): FloatArray {
        var left = length(l) * part; var i = 2
        while (i < l.size) {
            val d = hypot(l[i] - l[i - 2], l[i + 1] - l[i - 1])
            if (d >= left && d > 0) { val f = left / d; return floatArrayOf(l[i - 2] + (l[i] - l[i - 2]) * f, l[i - 1] + (l[i + 1] - l[i - 1]) * f) }
            left -= d; i += 2
        }
        return floatArrayOf(l[l.size - 2], l[l.size - 1])
    }

    private fun trim(l: FloatArray, part: Float): FloatArray {
        if (part <= 0f) return FloatArray(0)
        var left = length(l) * part; val out = mutableListOf(l[0], l[1]); var i = 2
        while (i < l.size) {
            val d = hypot(l[i] - l[i - 2], l[i + 1] - l[i - 1])
            if (d >= left) { if (d > 0) { val f = left / d; out += l[i - 2] + (l[i] - l[i - 2]) * f; out += l[i - 1] + (l[i + 1] - l[i - 1]) * f }; break }
            out += l[i]; out += l[i + 1]; left -= d; i += 2
        }
        return out.toFloatArray()
    }

    /** The head of an arrow at the end of [l]. */
    private fun tip(l: FloatArray, size: Float): FloatArray? {
        if (l.size < 4) return null
        val x = l[l.size - 2]; val y = l[l.size - 1]; var i = l.size - 4
        while (i > 0 && hypot(x - l[i], y - l[i + 1]) < size * 0.7f) i -= 2
        val dx = x - l[i]; val dy = y - l[i + 1]; val d = hypot(dx, dy).coerceAtLeast(0.001f); val ux = dx / d; val uy = dy / d
        val bx = x - ux * size * 0.5f; val by = y - uy * size * 0.5f; val s = size * 0.72f
        return floatArrayOf(x + ux * size * 0.75f, y + uy * size * 0.75f, bx - uy * s, by + ux * s, bx + uy * s, by - ux * s)
    }

    // ------------------------------------------------------------------ reading a script

    /** How long a sentence stays. The voice of the phone needs about this time. */
    fun sayMs(t: String) = (1300L + t.length * 58L).coerceAtLeast(2400L)

    private val WORD = Regex("\"[^\"]*\"|\\S+")
    private fun colour(t: String): Int? = t.removePrefix("#").takeIf { t.startsWith("#") && it.length == 6 }?.toIntOrNull(16)

    fun parse(text: String): List<Lesson> {
        val out = mutableListOf<Lesson>()
        var group = ""; var b: Builder? = null
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }.forEach { l ->
            when {
                l.startsWith("## ") -> { b?.let { out += it.end() }; b = null; group = l.drop(3).trim() }
                l.startsWith("# ") -> { b?.let { out += it.end() }; b = Builder(l.drop(2).split("|").map { it.trim() }, group) }
                else -> b?.line(l)
            }
        }
        b?.let { out += it.end() }
        return out
    }

    private class Builder(val head: List<String>, val group: String) {
        val things = mutableListOf<Thing>(); val says = mutableListOf<Say>(); val errors = mutableListOf<String>()
        val questions = mutableListOf<Ai.Mcq>(); val cards = mutableListOf<Ai.Flash>(); val points = mutableListOf<String>()
        var top = 0x16305E; var low = 0x0E1E3E; var about = ""; var poster = 0
        var say = ""; var start = 0L; var at = 0L; var end = 0L
        /** The sentence is spoken: the lines after it move the things. */
        var open = false

        fun bad(l: String, why: String) { errors += "${head[0]}: $why: $l" }

        fun flush() {
            if (!open) return
            val ms = maxOf(sayMs(say), end - start + 200)
            says += Say(say, start, ms); start += ms; at = start; end = start; open = false
        }

        fun line(l: String) {
            val rest = l.drop(1).trim()
            when (l[0]) {
                '@' -> when (l.substringBefore(' ')) {
                    "@bg" -> rest.split(' ').drop(1).mapNotNull(::colour).let { c -> if (c.size == 2) { top = c[0]; low = c[1] } else bad(l, "colour") }
                    "@about" -> about = l.substringAfter(' ').trim()
                    "@poster" -> poster = l.substringAfter(' ').trim().toIntOrNull() ?: 0
                    else -> bad(l, "unknown")
                }
                '?' -> { flush(); question(l, rest) }
                '=' -> { flush(); rest.split(" | ").let { if (it.size == 2) cards += Ai.Flash(it[0].trim(), it[1].trim(), "") else bad(l, "a card has two sides") } }
                '!' -> { flush(); points += rest }
                '+' -> add(l, rest)
                '>' -> change(l, rest)
                '*' -> loop(l, rest)
                '-' -> rest.split(' ').filter { it.isNotEmpty() }.forEach { id -> on(l, id)?.let { it.key(VIS, at, 350, 0f); end = maxOf(end, at + 350) } }
                '~' -> { at += ((rest.toFloatOrNull() ?: 0f.also { bad(l, "seconds") }) * 1000).toLong(); end = maxOf(end, at) }
                else -> { flush(); say = l; open = true }
            }
        }

        fun question(l: String, rest: String) {
            val p = rest.split(" | ").map { it.trim() }
            val why = p.lastOrNull()?.takeIf { it.startsWith("= ") }?.drop(2).orEmpty()
            val o = p.drop(1).filterNot { it.startsWith("= ") }
            if (o.size != 4 || o.distinct().size != 4) return bad(l, "a question has 4 answers")
            // The right answer is the first one in the script, and in another place in the app.
            val i = (p[0].sumOf { it.code } + questions.size) % 4
            questions += Ai.Mcq(p[0], o.drop(1).toMutableList().apply { add(i, o[0]) }, i, why, "")
        }

        fun on(l: String, id: String): Thing? = things.lastOrNull { it.id == id } ?: null.also { bad(l, "no thing \"$id\"") }

        fun add(l: String, rest: String) {
            if (!open) return bad(l, "no sentence before it")
            val w = WORD.findAll(rest).map { it.value }.toList()
            if (w.size < 2) return bad(l, "too short")
            val kind = w[1]; val more = w.drop(2)
            val num = more.mapNotNull { it.toFloatOrNull() }
            val opt = more.filter { '=' in it && !it.startsWith("\"") }.associate { it.substringBefore('=') to it.substringAfter('=').trim('"') }
            val text = more.firstOrNull { it.startsWith("\"") }?.trim('"').orEmpty()
            val hue = more.firstOrNull { it.startsWith("#") }
            val c = hue?.split('/')?.map { colour(it) ?: return bad(l, "colour") } ?: listOf(0xFFFFFF)
            val need = mapOf("dot" to 3, "oval" to 4, "box" to 4, "line" to 4, "curve" to 4, "blob" to 6, "poly" to 6, "arrow" to 4, "pie" to 5, "arc" to 5, "text" to 3, "flow" to 4, "wave" to 5, "stars" to 1, "rays" to 5, "grid" to 6, "group" to 2, "path" to 0)
            if (kind !in need) return bad(l, "unknown kind $kind")
            if (num.size < need.getValue(kind)) return bad(l, "$kind needs ${need[kind]} numbers")
            if (kind in setOf("line", "curve", "blob", "poly", "arrow", "flow") && num.size % 2 == 1) return bad(l, "points are x and y")
            val known = PROPS.keys + setOf("w", "r", "edge", "o", "g", "z", "in", "sec", "at", "align", "n", "to", "dir", "seed", "head", "dp")
            opt.keys.filter { it !in known }.forEach { bad(l, "unknown $it") }
            val n = num
            val lines: List<FloatArray> = when (kind) {
                "dot" -> listOf(circle(n[0], n[1], n[2], n[2])); "oval" -> listOf(circle(n[0], n[1], n[2], n[3]))
                "box" -> listOf(box(n[0], n[1], n[2], n[3], opt["r"]?.toFloatOrNull() ?: 0f))
                "line", "poly" -> listOf(n.toFloatArray()); "curve", "arrow", "flow" -> listOf(soft(n, false)); "blob" -> listOf(soft(n, true))
                "pie" -> listOf(slice(n[0], n[1], n[2], n[3], n[4])); "arc" -> listOf(arc(n[0], n[1], n[2], n[3], n[4]))
                "path" -> path(text) ?: return bad(l, "path")
                "stars" -> { val r = java.util.Random((opt["seed"]?.toLongOrNull() ?: 7L)); List(n[0].toInt().coerceIn(1, 200)) { val s = 0.25f + r.nextFloat() * 0.5f; circle(r.nextFloat() * W, r.nextFloat() * H, s, s, 6) } }
                "rays" -> List(n[4].toInt()) { i -> val a = 2 * PI * i / n[4]; val cx = cos(a).toFloat(); val cy = sin(a).toFloat(); floatArrayOf(n[0] + cx * n[2], n[1] + cy * n[2], n[0] + cx * n[3], n[1] + cy * n[3]) }
                "grid" -> { val nx = n[4].toInt(); val ny = n[5].toInt(); (0..nx).map { val x = n[0] + n[2] * it / nx; floatArrayOf(x, n[1], x, n[1] + n[3]) } + (0..ny).map { val y = n[1] + n[3] * it / ny; floatArrayOf(n[0], y, n[0] + n[2], y) } }
                "wave" -> listOf(floatArrayOf(n[0], n[1], n[0] + n[2], n[1])); else -> emptyList()
            }
            val lineKind = kind in setOf("line", "curve", "arrow", "arc", "rays", "grid") || kind == "wave" && "to" !in opt
            val closed = !lineKind
            val edge = opt["edge"]?.let { colour(it) ?: return bad(l, "edge") }
            val width = opt["w"]?.toFloatOrNull() ?: if (lineKind || edge != null) 1.4f else 0f
            val o = opt["o"]?.split(',')?.mapNotNull { it.toFloatOrNull() }
            val xs = lines.flatMap { a -> a.filterIndexed { i, _ -> i % 2 == 0 } }; val ys = lines.flatMap { a -> a.filterIndexed { i, _ -> i % 2 == 1 } }
            val (px, py) = when {
                o?.size == 2 -> o[0] to o[1]
                kind in setOf("dot", "oval", "text", "group", "pie", "arc", "rays") -> n[0] to n[1]
                else -> (xs.min() + xs.max()) / 2 to (ys.min() + ys.max()) / 2
            }
            val parent = opt["g"]?.let { g -> things.lastOrNull { it.id == g && it.kind == "group" } ?: return bad(l, "no group $g") }
            val t0 = at + ((opt["at"]?.toFloatOrNull() ?: 0f) * 1000).toLong()
            val th = Thing(w[0], kind, lines, closed, num, opt, text, c[0], c.getOrElse(1) { c[0] }, edge, width, px, py, parent, opt["z"]?.toIntOrNull() ?: 0, t0)
            opt.forEach { (k, v) -> PROPS[k]?.let { p -> th.set(p, v.toFloatOrNull() ?: return bad(l, k)) } }
            val how = opt["in"] ?: when { kind == "group" -> "none"; lineKind && kind != "grid" -> "draw"; kind == "text" -> "rise"; kind == "dot" || kind == "pie" -> "pop"; else -> "fade" }
            val long = when (how) { "none" -> 0L; "draw" -> 750L; else -> 450L }
            when (how) {
                "none" -> th.set(VIS, 1f)
                "draw" -> { val to = opt["t"]?.toFloatOrNull() ?: 1f; th.set(VIS, 1f); th.set(T, 0f); th.key(T, t0, long, to) }
                "pop" -> { th.set(POP, 0.3f); th.key(POP, t0, long, 1f); th.key(VIS, t0, 250, 1f) }
                "rise" -> { th.set(POP, 0.86f); th.key(POP, t0, long, 1f); th.key(VIS, t0, long, 1f) }
                "fade" -> th.key(VIS, t0, long, 1f)
                else -> bad(l, "in=$how")
            }
            end = maxOf(end, t0 + long)
            things += th
        }

        fun change(l: String, rest: String) {
            val w = rest.split(' ').filter { it.isNotEmpty() }
            val opt = w.drop(1).filter { '=' in it }.associate { it.substringBefore('=') to it.substringAfter('=') }
            val t0 = at + ((opt["at"]?.toFloatOrNull() ?: 0f) * 1000).toLong(); val ms = ((opt["sec"]?.toFloatOrNull() ?: 0.8f) * 1000).toLong().coerceAtLeast(1)
            w.firstOrNull().orEmpty().split(',').forEach { id ->
                val th = on(l, id) ?: return@forEach
                w.firstOrNull { it.startsWith("#") }?.split('/')?.mapNotNull(::colour)?.let { c -> if (c.isEmpty()) bad(l, "colour") else th.tint(t0, ms, c[0], c.getOrElse(1) { c[0] }) }
                opt.forEach { (k, v) ->
                    val p = PROPS[k]; val x = v.toFloatOrNull()
                    if (p != null && x != null) th.key(p, t0, ms, x, opt["ease"] == "lin") else if (k !in setOf("sec", "at", "ease")) bad(l, "unknown $k")
                }
            }
            end = maxOf(end, t0 + ms)
        }

        fun loop(l: String, rest: String) {
            val w = rest.split(' ').filter { it.isNotEmpty() }
            w.firstOrNull().orEmpty().split(',').forEach { id ->
                val th = on(l, id) ?: return@forEach
                w.drop(1).forEach { o ->
                    val k = o.substringBefore('='); val v = o.substringAfter('=', "").split(',').mapNotNull { it.toFloatOrNull() }
                    when {
                        k == "stop" -> th.stop(at)
                        k == "spin" && v.size == 1 -> th.loop(k, if (v[0] < 0) -1f else 1f, abs(v[0]), at)
                        k == "blink" && v.size == 1 -> th.loop(k, 0f, v[0], at)
                        k in setOf("pulse", "sway", "float", "slide") && v.size == 2 -> th.loop(k, v[0], v[1], at)
                        else -> bad(l, "loop $o")
                    }
                }
            }
        }

        fun end(): Lesson {
            flush()
            val p = says.getOrNull(poster - 1)?.let { it.at + it.ms - 60 } ?: ((says.lastOrNull()?.let { it.at + it.ms } ?: 0) * 6 / 10)
            return Lesson(head[0], head.getOrElse(1) { "" }, head.getOrElse(2) { "" }, group, about, top, low, p, things.sortedBy { it.z }, says, questions, cards, points, errors)
        }
    }
}
