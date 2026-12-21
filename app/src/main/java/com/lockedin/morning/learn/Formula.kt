package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** The sums of the graph calculator: a small parser, the number format and the search for points on a curve. */
object Formula {
    const val MAX_TEXT = 200
    const val MAX_HISTORY = 20
    const val MAX_GRAPHS = 4
    private const val MAX_DEPTH = 100

    class Bad(message: String) : Exception(message)

    private class Env(var x: Double, val ans: Double) { var divZero = false }
    private fun interface Node { fun go(e: Env): Double }

    /** A compiled formula. [at] is fast and gives NaN or infinity where there is no value. */
    class Expr internal constructor(private val root: Any, private val ans: Double) {
        private val env = Env(0.0, ans)
        fun at(x: Double): Double { env.x = x; return (root as Node).go(env) }
        /** The value, or [Bad] with words for the screen. */
        fun value(): Double {
            val e = Env(0.0, ans)
            val v = (root as Node).go(e)
            if (e.divZero) throw Bad("You cannot divide by zero")
            if (v.isNaN()) throw Bad("Not a real number")
            if (v.isInfinite()) throw Bad("The number is too big")
            return v
        }
    }

    fun evaluate(text: String, degrees: Boolean = false, ans: Double = 0.0): Double = compile(text, degrees, ans, false).value()

    fun compile(text: String, degrees: Boolean = false, ans: Double = 0.0, allowX: Boolean = true): Expr {
        if (text.length > MAX_TEXT) throw Bad("This is too long")
        val p = Parser(tokens(text, allowX), degrees)
        if (p.done()) throw Bad("Type a sum first")
        val n = p.sum()
        if (!p.done()) throw Bad(if (p.peek() == ")") "A bracket is missing" else "Something is missing before \"${p.peek()}\"")
        return Expr(n, ans)
    }

    /** Adds the closing brackets that are not typed yet. */
    fun close(text: String): String = text + ")".repeat((text.count { it == '(' } - text.count { it == ')' }).coerceAtLeast(0))

    private val FUNCTIONS = listOf("sin", "cos", "tan", "asin", "acos", "atan", "sqrt", "cbrt", "abs", "ln", "log", "exp", "floor", "ceil", "round", "min", "max")
    private val NAMES = (FUNCTIONS + listOf("pi", "ans", "e", "x")).sortedByDescending { it.length }

    private fun tokens(text: String, allowX: Boolean): List<Any> {
        val out = ArrayList<Any>()
        var i = 0
        fun digit(at: Int) = at < text.length && text[at] in '0'..'9'
        while (i < text.length) {
            val c = text[i]
            when {
                c.isWhitespace() -> i++
                c in '0'..'9' || c == '.' -> {
                    var j = i
                    while (digit(j) || (j < text.length && text[j] == '.')) j++
                    if (j < text.length && (text[j] == 'e' || text[j] == 'E')) {
                        val sign = j + 1 < text.length && text[j + 1] in "+-−"
                        var k = j + if (sign) 2 else 1
                        if (digit(k)) { while (digit(k)) k++; j = k }
                    }
                    val s = text.substring(i, j)
                    out.add(s.replace('−', '-').toDoubleOrNull() ?: throw Bad("This is not a number: $s"))
                    i = j
                }
                c == 'π' -> { out.add("pi"); i++ }
                c == '√' -> { out.add("√"); i++ }
                c.isLetter() -> {
                    var j = i
                    while (j < text.length && text[j].isLetter() && text[j] != 'π') j++
                    val run = text.substring(i, j).lowercase()
                    var k = 0
                    while (k < run.length) {
                        val name = NAMES.firstOrNull { run.startsWith(it, k) && (allowX || it != "x") } ?: throw Bad("Do not know: ${run.substring(k)}")
                        out.add(name); k += name.length
                    }
                    i = j
                }
                c in "+-*/^()!%,×÷−·" -> {
                    out.add(when (c) { '×', '·' -> "*"; '÷' -> "/"; '−' -> "-"; else -> c.toString() })
                    i++
                }
                else -> throw Bad("Do not know: $c")
            }
        }
        return out
    }

    private class Parser(val t: List<Any>, val degrees: Boolean) {
        var i = 0
        var depth = 0
        fun done() = i >= t.size
        fun peek(): String = if (done()) "" else t[i].let { if (it is Double) format(it) else it as String }
        fun eat(s: String): Boolean = if (!done() && t[i] == s) { i++; true } else false

        fun sum(): Node {
            var a = product()
            while (true) {
                val l = a
                a = if (eat("+")) add(l, product(), 1.0) else if (eat("-")) add(l, product(), -1.0) else return a
            }
        }

        // What is left of 1 - 0.9 - 0.1 is not a real difference.
        private fun add(a: Node, b: Node, sign: Double) = Node { e ->
            val x = a.go(e)
            val y = b.go(e) * sign
            val r = x + y
            if (abs(r) < 1e-14 * maxOf(abs(x), abs(y))) 0.0 else r
        }

        private fun product(): Node {
            var a = unary()
            while (true) {
                val l = a
                a = when {
                    eat("*") -> unary().let { r -> Node { l.go(it) * r.go(it) } }
                    eat("/") -> unary().let { r ->
                        Node { e -> val x = l.go(e); val y = r.go(e); if (y == 0.0) { e.divZero = true; Double.NaN } else x / y }
                    }
                    // 2x, 3(x+1), 2pi
                    !done() && t[i].let { it == "(" || it == "√" || it is String && it in NAMES } -> power().let { r -> Node { l.go(it) * r.go(it) } }
                    else -> return a
                }
            }
        }

        private fun unary(): Node {
            if (++depth > MAX_DEPTH) throw Bad("This is too long")
            val n = if (eat("-")) unary().let { a -> Node { -a.go(it) } } else if (eat("+")) unary() else power()
            depth--
            return n
        }

        private fun power(): Node {
            val a = postfix()
            if (!eat("^")) return a
            val b = unary()
            return Node { e ->
                val x = a.go(e)
                val y = b.go(e)
                if (x == 0.0 && y < 0) { e.divZero = true; Double.NaN } else x.pow(y)
            }
        }

        private fun postfix(): Node {
            var a = primary()
            while (true) {
                val l = a
                a = if (eat("!")) Node { factorial(l.go(it)) } else if (eat("%")) Node { l.go(it) / 100.0 } else return a
            }
        }

        private fun inBrackets(): Node {
            val n = sum()
            if (!eat(")")) throw Bad(if (done() || peek() == ",") "A bracket is missing" else "Something is missing before \"${peek()}\"")
            return n
        }

        private fun primary(): Node {
            if (done()) throw Bad("Something is missing at the end")
            val v = t[i++]
            if (v is Double) return Node { v }
            return when (val s = v as String) {
                "(" -> { if (++depth > MAX_DEPTH) throw Bad("This is too long"); inBrackets().also { depth-- } }
                "√" -> { if (++depth > MAX_DEPTH) throw Bad("This is too long"); val a = postfix(); depth--; Node { kotlin.math.sqrt(a.go(it)) } }
                "x" -> Node { it.x }
                "ans" -> Node { it.ans }
                "pi" -> Node { Math.PI }
                "e" -> Node { Math.E }
                else -> if (s in FUNCTIONS) call(s) else throw Bad(if (s == ")") "Something is missing in the brackets" else "Something is missing before \"$s\"")
            }
        }

        private fun call(name: String): Node {
            if (!eat("(")) throw Bad("A bracket is missing after $name")
            if (++depth > MAX_DEPTH) throw Bad("This is too long")
            val args = ArrayList<Node>()
            args.add(sum())
            while (eat(",")) args.add(sum())
            if (!eat(")")) throw Bad("A bracket is missing")
            depth--
            val a = args[0]
            if (name == "min" || name == "max") {
                if (args.size < 2) throw Bad("$name needs two numbers, with a comma")
                val small = name == "min"
                return Node { e ->
                    var r = a.go(e)
                    for (k in 1 until args.size) r = if (small) minOf(r, args[k].go(e)) else maxOf(r, args[k].go(e))
                    r
                }
            }
            if (args.size > 1) throw Bad("$name needs one number")
            val turn = if (degrees) Math.PI / 180 else 1.0
            val f: (Double) -> Double = when (name) {
                "sin" -> { v -> snap(kotlin.math.sin(v * turn)) }
                "cos" -> { v -> snap(kotlin.math.cos(v * turn)) }
                "tan" -> { v -> kotlin.math.tan(v * turn).let { if (abs(it) > 1e15) Double.NaN else snap(it) } }
                "asin" -> { v -> kotlin.math.asin(v) / turn }
                "acos" -> { v -> kotlin.math.acos(v) / turn }
                "atan" -> { v -> kotlin.math.atan(v) / turn }
                "sqrt" -> { v -> kotlin.math.sqrt(v) }
                "cbrt" -> { v -> Math.cbrt(v) }
                "abs" -> { v -> abs(v) }
                "ln" -> { v -> if (v > 0) kotlin.math.ln(v) else Double.NaN }
                "log" -> { v -> if (v > 0) log10(v) else Double.NaN }
                "exp" -> { v -> kotlin.math.exp(v) }
                "floor" -> { v -> floor(v) }
                "ceil" -> { v -> kotlin.math.ceil(v) }
                else -> { v -> if (v < 0) -floor(-v + 0.5) else floor(v + 0.5) }
            }
            return Node { f(a.go(it)) }
        }
    }

    private fun snap(v: Double) = if (abs(v) < 1e-15) 0.0 else v

    private fun factorial(v: Double): Double {
        if (!(v >= 0) || v != floor(v)) return Double.NaN
        if (v > 170) return Double.POSITIVE_INFINITY
        var r = 1.0
        for (k in 2..v.toInt()) r *= k
        return r
    }

    /** Up to [digits] figures. Very large and very small numbers look like 1.2 × 10^8. */
    fun format(v: Double, digits: Int = 10): String {
        if (v.isNaN()) return "Not a real number"
        if (v.isInfinite()) return "The number is too big"
        if (v == 0.0) return "0"
        val b = BigDecimal(v).round(MathContext(digits)).stripTrailingZeros()
        val power = b.precision() - b.scale() - 1
        return if (power >= 10 || power < -6) "${b.movePointLeft(power).stripTrailingZeros().toPlainString()} × 10^$power" else b.toPlainString()
    }

    // ---------- Points on a curve

    private const val STEPS = 1200

    /** The zeros of [f] between [from] and [to], also where the curve only touches the axis. A jump through infinity is not a zero. */
    fun zeros(f: (Double) -> Double, from: Double, to: Double, max: Int = 6): List<Double> {
        val h = (to - from) / STEPS
        if (!(h > 0) || h.isInfinite()) return emptyList()
        // One step more on each side, so a zero on the edge counts.
        val xs = DoubleArray(STEPS + 3) { from + (it - 1) * h }
        val ys = DoubleArray(xs.size) { f(xs[it]) }
        // A curve that lies on the axis has no single zeros.
        if (ys.count { it == 0.0 } > 20) return emptyList()
        val found = ArrayList<Double>()
        for (i in 0 until xs.size - 1) {
            val a = ys[i]
            val b = ys[i + 1]
            if (a == 0.0) found.add(xs[i])
            else if (a * b < 0) {
                var lo = xs[i]
                var hi = xs[i + 1]
                repeat(60) {
                    val m = (lo + hi) / 2
                    val y = f(m)
                    if (y == 0.0) { lo = m; hi = m } else if (y * a > 0) lo = m else hi = m
                }
                val m = (lo + hi) / 2
                if (abs(f(m)) < 1e-6) found.add(m)
            } else if (i > 0 && ys[i - 1] * a > 0 && a * b > 0 && abs(a) <= abs(ys[i - 1]) && abs(a) < abs(b)) {
                val m = golden(xs[i - 1], xs[i + 1]) { abs(f(it)) }
                if (abs(f(m)) < 1e-9) found.add(m)
            }
        }
        return tidy(found, from, to, h, max)
    }

    /** The highest points ([high]) or lowest points of the curve between [from] and [to]. */
    fun turns(f: (Double) -> Double, from: Double, to: Double, high: Boolean, max: Int = 6): List<Double> {
        val h = (to - from) / STEPS
        if (!(h > 0) || h.isInfinite()) return emptyList()
        val sign = if (high) 1.0 else -1.0
        val xs = DoubleArray(STEPS + 3) { from + (it - 1) * h }
        val ys = DoubleArray(xs.size) { f(xs[it]) * sign }
        val found = ArrayList<Double>()
        for (i in 1 until xs.size - 1) {
            val a = ys[i - 1]
            val b = ys[i]
            val c = ys[i + 1]
            // Two equal samples: the top is between them.
            val top = b > a && (b > c || b == c && i + 2 < ys.size && ys[i + 2] < c)
            if (!top) continue
            val m = golden(xs[i - 1], xs[i + 1]) { -f(it) * sign }
            val y = f(m) * sign
            // Near an asymptote the search runs away: that is no turning point.
            val c2 = if (b == c) ys[i + 2] else c
            if (y.isFinite() && y - b <= (b - a) + (b - c2) + 1e-12) found.add(m)
        }
        return tidy(found, from, to, h, max)
    }

    fun crossings(f: (Double) -> Double, g: (Double) -> Double, from: Double, to: Double, max: Int = 6): List<Double> =
        zeros({ f(it) - g(it) }, from, to, max)

    private fun golden(from: Double, to: Double, low: (Double) -> Double): Double {
        val k = 0.6180339887498949
        var a = from
        var b = to
        var c = b - k * (b - a)
        var d = a + k * (b - a)
        var fc = low(c)
        var fd = low(d)
        repeat(60) {
            if (fc < fd) { b = d; d = c; fd = fc; c = b - k * (b - a); fc = low(c) }
            else { a = c; c = d; fc = fd; d = a + k * (b - a); fd = low(d) }
        }
        return (a + b) / 2
    }

    /** Rounds away the noise of the search, drops doubles, and keeps the [max] nearest to the middle. */
    private fun tidy(found: List<Double>, from: Double, to: Double, h: Double, max: Int): List<Double> {
        val grid = 10.0.pow(floor(log10(to - from)) - 7)
        val out = ArrayList<Double>()
        for (v in found.sorted()) {
            val r = BigDecimal(Math.rint(v / grid) * grid).round(MathContext(12)).toDouble() + 0.0
            if (r >= from - grid && r <= to + grid && (out.isEmpty() || r - out.last() > h / 2)) out.add(r)
        }
        val mid = (from + to) / 2
        return out.sortedBy { abs(it - mid) }.take(max).sorted()
    }

    /** A grid step of 1, 2 or 5 × 10^n that gives about [lines] lines over [range]. */
    fun niceStep(range: Double, lines: Int = 6): Double {
        if (!(range > 0) || range.isInfinite()) return 1.0
        val raw = range / lines
        val p = 10.0.pow(floor(log10(raw)))
        val m = raw / p
        return p * when { m <= 1.0000001 -> 1.0; m <= 2.0000001 -> 2.0; m <= 5.0000001 -> 5.0; else -> 10.0 }
    }

    /** True when the curve jumps between two samples, so the two points must not be joined. */
    fun jumps(f: (Double) -> Double, x0: Double, y0: Double, x1: Double, y1: Double): Boolean {
        var a = x0
        var ya = y0
        var b = x1
        var yb = y1
        val first = abs(y1 - y0)
        repeat(10) {
            val m = (a + b) / 2
            val y = f(m)
            if (!y.isFinite()) return true
            if (abs(y - ya) > abs(yb - y)) { b = m; yb = y } else { a = m; ya = y }
        }
        // A steep but whole curve gets a much smaller step each time. A jump does not.
        return abs(yb - ya) > first / 4
    }

    // ---------- What is saved

    data class Past(val text: String, val result: Double)

    fun history(json: String): List<Past> = try {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val t = o.optString("e").take(MAX_TEXT)
            val r = o.optDouble("r")
            if (t.isEmpty() || !r.isFinite()) null else Past(t, r)
        }.take(MAX_HISTORY)
    } catch (_: Exception) { emptyList() }

    /** Newest first. */
    fun historyJson(list: List<Past>): String =
        JSONArray().apply { list.take(MAX_HISTORY).forEach { put(JSONObject().put("e", it.text).put("r", it.result)) } }.toString()

    fun graphs(saved: String): List<String> = saved.split("\n").take(MAX_GRAPHS).map { it.take(MAX_TEXT) }
    fun graphsText(list: List<String>): String = list.take(MAX_GRAPHS).joinToString("\n") { it.replace("\n", " ").take(MAX_TEXT) }
}
