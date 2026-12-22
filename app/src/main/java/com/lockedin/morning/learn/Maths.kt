package com.lockedin.morning.learn

import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random

/** Maths practice: questions without an end, each with worked steps. All of this is pure. "^2" in a text is shown as a raised 2. */
object Maths {
    enum class Area(val title: String) { ALGEBRA("Algebra"), EQUATIONS("Equations"), TRIG("Trigonometry"), CALCULUS("Calculus") }

    /** How the answer is checked. */
    enum class Kind { NUMBER, NUMBERS, PAIR, EXPR, EXPANDED, FACTORS, INTEGRAL }
    enum class Verdict { RIGHT, WRONG, UNREADABLE, NOT_FINISHED }

    sealed interface Figure
    /** A triangle with the right angle at the bottom right, or any triangle when [free]. Labels: bottom, right side, long side, and the angle at the bottom left. */
    class Triangle(val base: Float, val height: Float, val bottom: String, val side: String, val long: String, val angle: String = "", val free: Boolean = false) : Figure
    /** The curve of [formula] from [from] to [to]. [at] = where a tangent touches, [area] = the part that is filled. */
    class Curve(val formula: String, val from: Float, val to: Float, val at: Float? = null, val area: Pair<Float, Float>? = null) : Figure
    class Sector(val degrees: Float, val radius: String, val angle: String) : Figure

    class Task(
        val topic: String, val ask: String, val show: String, val solution: String, val steps: List<String>,
        val kind: Kind = Kind.NUMBER, val near: Double = 1e-6, val tip: String = "", val figure: Figure? = null,
    )
    class Topic(val id: String, val area: Area, val title: String, val make: Random.(Int) -> Task)

    // ------------------------------------------------------------------ words

    fun num(v: Double, places: Int = 6): String {
        val p = 10.0.pow(places)
        val r = Math.round(v * p) / p
        return if (r == r.toLong().toDouble()) r.toLong().toString() else r.toBigDecimal().stripTrailingZeros().toPlainString()
    }
    private fun one(v: Double) = "%.1f".format(java.util.Locale.ROOT, v)

    /** 3x^2 - 4x + 5 from (3, -4, 5). */
    fun poly(vararg c: Int, x: String = "x"): String {
        val out = StringBuilder()
        c.forEachIndexed { i, a ->
            val p = c.size - 1 - i
            if (a == 0) return@forEachIndexed
            val m = abs(a)
            if (out.isEmpty()) { if (a < 0) out.append("-") } else out.append(if (a < 0) " - " else " + ")
            if (m != 1 || p == 0) out.append(m)
            if (p > 0) out.append(x)
            if (p > 1) out.append("^").append(p)
        }
        return out.toString().ifEmpty { "0" }
    }
    /** " + 5" or " - 5", and nothing for 0. */
    private fun plus(a: Int) = if (a == 0) "" else if (a < 0) " - ${-a}" else " + $a"
    private fun k(a: Int) = if (a == 1) "" else if (a == -1) "-" else "$a"
    private fun brackets(a: Int) = if (a < 0) "($a)" else "$a"
    private fun gcd(a: Int, b: Int): Int = if (b == 0) abs(a) else gcd(b, a % b)
    fun fraction(a: Int, b: Int): String {
        if (a % b == 0) return "${a / b}"
        val g = gcd(a, b) * if (b < 0) -1 else 1
        return "${a / g}/${b / g}"
    }

    private fun Random.of(from: Int, to: Int) = nextInt(from, to + 1)
    /** A number from -[most] to [most] that is not 0. */
    private fun Random.signed(most: Int) = of(1, most) * if (nextBoolean()) 1 else -1

    // ------------------------------------------------------------------ topics

    private const val X_TIP = "Type ^ for a power, for example 3x^2 + 5"
    private const val ONE_TIP = "Round to 1 decimal place"

    private val TRIPLES = listOf(Triple(3, 4, 5), Triple(5, 12, 13), Triple(8, 15, 17), Triple(7, 24, 25), Triple(20, 21, 29))

    val TOPICS: List<Topic> = listOf(
        Topic("collect", Area.ALGEBRA, "Like terms") { lv ->
            val a = of(2, 9); val b = signed(9); val c = signed(8); val d = signed(9)
            if (lv < 3) Task("collect", "Simplify", "${poly(a, b)}${if (c < 0) " - ${k(-c)}x" else " + ${k(c)}x"}${plus(d)}", poly(a + c, b + d), listOf(
                "Put the terms with x together: ${a}x ${if (c < 0) "- ${k(-c)}x" else "+ ${k(c)}x"} = ${poly(a + c, 0)}",
                "Put the numbers together: $b${plus(d)} = ${b + d}",
                "Answer: ${poly(a + c, b + d)}"), Kind.EXPANDED, tip = X_TIP)
            else { val e = signed(6)
                Task("collect", "Simplify", "${poly(a, b, 0)}${if (c < 0) " - ${k(-c)}x^2" else " + ${k(c)}x^2"}${if (e < 0) " - ${k(-e)}x" else " + ${k(e)}x"}", poly(a + c, b + e, 0), listOf(
                    "x^2 and x are different terms. Do not mix them.",
                    "x^2 terms: ${a} ${if (c < 0) "- ${-c}" else "+ $c"} = ${a + c}",
                    "x terms: $b${plus(e)} = ${b + e}",
                    "Answer: ${poly(a + c, b + e, 0)}"), Kind.EXPANDED, tip = X_TIP) }
        },
        Topic("expand", Area.ALGEBRA, "Brackets") { lv ->
            when (lv) {
                1 -> { val a = of(2, 9); val b = of(1, 6); val c = signed(9)
                    Task("expand", "Expand", "$a(${poly(b, c)})", poly(a * b, a * c), listOf(
                        "Multiply $a by each term in the bracket.", "$a × ${k(b)}x = ${a * b}x, and $a × ${brackets(c)} = ${a * c}", "Answer: ${poly(a * b, a * c)}"), Kind.EXPANDED, tip = X_TIP) }
                2 -> { val p = signed(9); val q = signed(9)
                    Task("expand", "Expand", "(x${plus(p)})(x${plus(q)})", poly(1, p + q, p * q), listOf(
                        "Multiply each term by each term: x × x = x^2",
                        "The x terms: ${poly(p, 0)} and ${poly(q, 0)} give ${poly(p + q, 0)}",
                        "The numbers: ${brackets(p)} × ${brackets(q)} = ${p * q}", "Answer: ${poly(1, p + q, p * q)}"), Kind.EXPANDED, tip = X_TIP) }
                else -> { val a = of(2, 5); val b = signed(7)
                    Task("expand", "Expand", "(${poly(a, b)})^2", poly(a * a, 2 * a * b, b * b), listOf(
                        "A square is the bracket times itself: (${poly(a, b)})(${poly(a, b)})",
                        "First term squared: ${a * a}x^2", "Twice the product: 2 × ${a}x × ${brackets(b)} = ${poly(2 * a * b, 0)}",
                        "Last term squared: ${b * b}", "Answer: ${poly(a * a, 2 * a * b, b * b)}"), Kind.EXPANDED, tip = X_TIP) }
            }
        },
        Topic("factor", Area.ALGEBRA, "Factorise") { lv ->
            when (lv) {
                1 -> { val g = of(2, 9); var a = of(1, 7); val b = signed(9); while (gcd(a, b) != 1) a = of(1, 7)
                    Task("factor", "Factorise", poly(g * a, g * b), "$g(${poly(a, b)})", listOf(
                        "Find the biggest number that divides ${g * a} and ${abs(g * b)}: it is $g.", "${g * a}x ÷ $g = ${k(a)}x, and ${g * b} ÷ $g = $b", "Answer: $g(${poly(a, b)})"), Kind.FACTORS, tip = "Type it with brackets, for example 3(x + 2)") }
                2 -> { val p = signed(9); var q = signed(9); while (q == -p) q = signed(9)
                    Task("factor", "Factorise", poly(1, p + q, p * q), "(x${plus(p)})(x${plus(q)})", listOf(
                        "Find two numbers that multiply to ${p * q} and add to ${p + q}.", "They are $p and $q.", "Answer: (x${plus(p)})(x${plus(q)})"), Kind.FACTORS, tip = "Type two brackets, for example (x + 2)(x - 5)") }
                else -> { val a = of(1, 5); val b = of(2, 9)
                    if (a == 1 || gcd(a, b) != 1) { val c = of(2, 12)
                        Task("factor", "Factorise", poly(1, 0, -c * c), "(x + $c)(x - $c)", listOf("This is a difference of two squares: x^2 - $c^2", "a^2 - b^2 = (a + b)(a - b)", "Answer: (x + $c)(x - $c)"), Kind.FACTORS, tip = "Type two brackets") }
                    else Task("factor", "Factorise", poly(a * a, 0, -b * b), "(${poly(a, b)})(${poly(a, -b)})", listOf(
                        "Both terms are squares: ${a * a}x^2 = (${k(a)}x)^2 and ${b * b} = $b^2", "a^2 - b^2 = (a + b)(a - b)", "Answer: (${poly(a, b)})(${poly(a, -b)})"), Kind.FACTORS, tip = "Type two brackets") }
            }
        },
        Topic("powers", Area.ALGEBRA, "Powers") { lv ->
            val a = of(2, 7); val b = of(2, 6)
            when {
                lv == 1 && nextBoolean() -> Task("powers", "Simplify", "x^$a × x^$b", "x^${a + b}", listOf("The base is the same, so add the powers.", "$a + $b = ${a + b}", "Answer: x^${a + b}"), Kind.EXPR, tip = X_TIP)
                lv == 1 -> Task("powers", "Simplify", "x^${a + b} ÷ x^$b", "x^$a", listOf("The base is the same, so subtract the powers.", "${a + b} - $b = $a", "Answer: x^$a"), Kind.EXPR, tip = X_TIP)
                lv == 2 -> { val c = of(2, 4); val d = of(2, 3)
                    Task("powers", "Simplify", "(${c}x^$a)^$d", "${c.toDouble().pow(d).toInt()}x^${a * d}", listOf("The power outside works on each part.", "$c^$d = ${c.toDouble().pow(d).toInt()}", "(x^$a)^$d: multiply the powers, $a × $d = ${a * d}", "Answer: ${c.toDouble().pow(d).toInt()}x^${a * d}"), Kind.EXPR, tip = X_TIP) }
                else -> { val r = of(2, 5); val n = of(2, 3); val up = of(1, 2) * if (nextBoolean()) 1 else -1; val base = r.toDouble().pow(n).toInt()
                    val top = r.toDouble().pow(abs(up)).toInt()
                    Task("powers", "Work out", "$base^(${if (up < 0) "-" else ""}${abs(up)}/$n)", if (up < 0) "1/$top" else "$top", listOf(
                        "The bottom of the power is a root: the ${if (n == 2) "square" else "cube"} root of $base is $r.",
                        if (abs(up) > 1) "The top is a power: $r^${abs(up)} = $top" else "The top is 1, so the value stays $r.",
                        if (up < 0) "The minus sign means 1 over it: 1/$top" else "Answer: $top"), tip = "You can type a fraction, for example 1/4") }
            }
        },
        Topic("fractions", Area.ALGEBRA, "Fractions") { lv ->
            var b = of(2, if (lv == 1) 6 else 9); var d = of(2, if (lv == 1) 6 else 9); while (d == b) d = of(2, 9)
            val a = of(1, b - 1); val c = of(1, d - 1)
            if (lv == 3) Task("fractions", "Work out", "$a/$b ÷ $c/$d", fraction(a * d, b * c), listOf("To divide, turn the second fraction over and multiply.", "$a/$b × $d/$c = ${a * d}/${b * c}", "Answer: ${fraction(a * d, b * c)}"), tip = "Type a fraction, for example 3/4")
            else { val minus = lv == 2 && a * d > c * b; val m = b * d / gcd(b, d); val top = a * (m / b) + c * (m / d) * if (minus) -1 else 1
                Task("fractions", "Work out", "$a/$b ${if (minus) "-" else "+"} $c/$d", fraction(top, m), listOf("Give both the same bottom: $m", "$a/$b = ${a * (m / b)}/$m and $c/$d = ${c * (m / d)}/$m",
                    "${a * (m / b)} ${if (minus) "-" else "+"} ${c * (m / d)} = $top, so $top/$m", "Answer: ${fraction(top, m)}"), tip = "Type a fraction, for example 3/4") }
        },
        Topic("percent", Area.ALGEBRA, "Percent") { lv ->
            val p = of(1, 9) * 5; val up = nextBoolean(); val v = of(2, 40) * 20
            val f = 1 + (if (up) p else -p) / 100.0
            if (lv < 3) Task("percent", if (up) "Increase $v by $p%" else "Decrease $v by $p%", "$v ${if (up) "+" else "-"} $p%", num(v * f), listOf(
                "100% ${if (up) "+" else "-"} $p% = ${if (up) 100 + p else 100 - p}%", "As a number: ${num(f)}", "$v × ${num(f)} = ${num(v * f)}"))
            else Task("percent", "A price ${if (up) "went up" else "went down"} by $p%. Now it is ${num(v * f)}. What was it before?", "? → ${num(v * f)}", "$v", listOf(
                "Now it is ${if (up) 100 + p else 100 - p}% of the old price, so the old price was multiplied by ${num(f)}.", "Go back: divide. ${num(v * f)} ÷ ${num(f)} = $v", "Answer: $v"))
        },
        Topic("sequence", Area.ALGEBRA, "Sequences") { lv ->
            val d = if (lv == 1) of(2, 9) else signed(9); val s = of(-5, 15); val z = s - d
            val list = (1..4).joinToString(", ") { "${z + d * it}" }
            if (lv < 3) Task("sequence", "Find the rule for term n", "$list, …", poly(d, z, x = "n"), listOf("Each term changes by $d, so the rule starts with ${poly(d, 0, x = "n")}.",
                "For n = 1 that gives $d, but the first term is $s. The difference is $z.", "Answer: ${poly(d, z, x = "n")}"), Kind.EXPANDED, tip = "Use n, for example 3n + 2")
            else { val n = of(20, 60)
                Task("sequence", "What is term $n?", "$list, …", "${z + d * n}", listOf("The rule is ${poly(d, z, x = "n")}", "Put in n = $n: ${brackets(d)} × $n${plus(z)}", "Answer: ${z + d * n}")) }
        },
        Topic("logs", Area.ALGEBRA, "Logarithms") { lv ->
            val b = listOf(2, 3, 5, 10)[of(0, 3)]; val n = of(2, if (b == 2) 7 else 3)
            if (lv == 1) Task("logs", "Work out", "log base $b of ${b.toDouble().pow(n).toInt()}", "$n", listOf("Ask: $b to which power gives ${b.toDouble().pow(n).toInt()}?", "$b^$n = ${b.toDouble().pow(n).toInt()}", "Answer: $n"))
            else { val total = b.toDouble().pow(n).toInt(); val parts = (2..total / 2).filter { total % it == 0 }
                if (lv == 2 && parts.isNotEmpty()) { val p = parts[of(0, parts.size - 1)]
                    Task("logs", "Work out (base $b)", "log $p + log ${total / p}", "$n", listOf("log a + log b = log (a × b)", "$p × ${total / p} = $total", "$b^$n = $total, so the answer is $n")) }
                else { val m = of(2, 6)
                    Task("logs", "Work out (base $b)", "log ${total * m} - log $m", "$n", listOf("log a - log b = log (a ÷ b)", "${total * m} ÷ $m = $total", "$b^$n = $total, so the answer is $n")) } }
        },

        Topic("linear", Area.EQUATIONS, "Linear") { lv ->
            val x = if (lv == 1) of(1, 12) else signed(10); val a = of(2, 9); val b = signed(12)
            when (lv) {
                1 -> Task("linear", "Solve", "${poly(a, b)} = ${a * x + b}", "$x", listOf("${if (b < 0) "Add ${-b} to" else "Subtract $b from"} both sides: ${a}x = ${a * x}", "Divide both sides by $a: x = $x"))
                2 -> { var c = signed(8); while (c == a) c = signed(8); val d = a * x + b - c * x
                    Task("linear", "Solve", "${poly(a, b)} = ${poly(c, d)}", "$x", listOf("Get x on one side: ${if (c < 0) "add ${k(-c)}x" else "subtract ${k(c)}x"}. ${poly(a - c, b)} = $d",
                        "${if (b < 0) "Add ${-b}" else "Subtract $b"}: ${poly(a - c, 0)} = ${d - b}", if (a - c == 1) "x = $x" else "Divide by ${a - c}: x = $x")) }
                else -> { val c = of(2, 6); val p = signed(6); val q = signed(6)
                    // a(x + p) = c(x + q) + r
                    val r = a * (x + p) - c * (x + q); val a2 = if (a == c) a + 1 else a; val r2 = if (a == c) a2 * (x + p) - c * (x + q) else r
                    Task("linear", "Solve", "$a2(x${plus(p)}) = $c(x${plus(q)})${plus(r2)}", "$x", listOf("Expand the brackets: ${poly(a2, a2 * p)} = ${poly(c, c * q)}${plus(r2)}",
                        "Tidy: ${poly(a2, a2 * p)} = ${poly(c, c * q + r2)}", "Get x on one side: ${poly(a2 - c, 0)} = ${c * q + r2 - a2 * p}", "x = $x")) }
            }
        },
        Topic("quadratic", Area.EQUATIONS, "Quadratic") { lv ->
            val p = signed(9); var q = signed(9); while (q == p || q == -p) q = signed(9)
            if (lv < 3) Task("quadratic", "Solve. Give both answers.", "${poly(1, -(p + q), p * q)} = 0", "$p, $q", listOf("Find two numbers that multiply to ${p * q} and add to ${-(p + q)}: ${-p} and ${-q}",
                "(x${plus(-p)})(x${plus(-q)}) = 0", "One bracket must be 0: x = $p or x = $q"), Kind.NUMBERS, tip = "Type both, for example 2, -5")
            else { val a = of(2, 4); val s = of(-5, 5); val c = a * p * q; val b = -a * (p + q)
                if (s % 2 == 0) Task("quadratic", "Solve. Give both answers.", "${poly(a, b, c)} = 0", "$p, $q", listOf("Divide everything by $a: ${poly(1, -(p + q), p * q)} = 0", "(x${plus(-p)})(x${plus(-q)}) = 0", "x = $p or x = $q"), Kind.NUMBERS, tip = "Type both, for example 2, -5")
                else { val n = of(1, 6); val h = signed(5)
                    // (x + h)^2 = n^2
                    Task("quadratic", "Solve. Give both answers.", "(x${plus(h)})^2 = ${n * n}", "${n - h}, ${-n - h}", listOf("Take the root of both sides: x${plus(h)} = $n or x${plus(h)} = -$n", "${if (h < 0) "Add ${-h}" else "Subtract $h"}: x = ${n - h} or x = ${-n - h}"), Kind.NUMBERS, tip = "Type both, for example 2, -5") } }
        },
        Topic("simultaneous", Area.EQUATIONS, "Two equations") { lv ->
            val x = signed(7); val y = signed(7); val a = of(1, 4); val b = of(1, 4); var c = of(1, 5); var d = if (lv == 1) -b else signed(5)
            while (a * d - b * c == 0) { c = of(1, 5); d = if (lv == 1) -b else signed(5) }
            fun line(m: Int, n: Int) = "${k(m)}x ${if (n < 0) "- ${k(-n)}" else "+ ${k(n)}"}y"
            val e = a * x + b * y; val f = c * x + d * y
            val steps = if (d == -b) listOf("Add the equations. The y terms go away: ${k(a + c)}x = ${e + f}", "x = $x", "Put x in the first equation: ${if (a == 1) "" else "$a × "}${brackets(x)} ${if (b == 1) "+ y" else "+ ${b}y"} = $e", "y = $y")
            else listOf("Make the y terms equal. Multiply the first by $d and the second by $b.", "${poly(a * d, 0)} ${if (b * d < 0) "- ${-b * d}" else "+ ${b * d}"}y = ${e * d} and ${poly(c * b, 0)} ${if (b * d < 0) "- ${-b * d}" else "+ ${b * d}"}y = ${f * b}",
                "Subtract: ${poly(a * d - c * b, 0)} = ${e * d - f * b}, so x = $x", "Put x in the first equation: y = $y")
            Task("simultaneous", "Solve for x and y", "${line(a, b)} = $e\n${line(c, d)} = $f", "$x, $y", steps, Kind.PAIR, tip = "Type x, then y, for example 3, -2")
        },
        Topic("powereq", Area.EQUATIONS, "x in the power") { lv ->
            val b = of(2, 5); val x = of(2, if (b == 2) 7 else 4); val v = b.toDouble().pow(x).toInt()
            when (lv) {
                1 -> Task("powereq", "Solve", "$b^x = $v", "$x", listOf("Write $v as a power of $b: $v = $b^$x", "The bases are equal, so the powers are equal: x = $x"))
                2 -> { val c = of(2, 6); Task("powereq", "Solve", "$c × $b^x = ${c * v}", "$x", listOf("Divide by $c: $b^x = $v", "$v = $b^$x", "x = $x")) }
                else -> { val s = signed(3); Task("powereq", "Solve", "$b^(x${plus(s)}) = $v", "${x - s}", listOf("$v = $b^$x", "The powers are equal: x${plus(s)} = $x", "x = ${x - s}")) }
            }
        },

        Topic("pythagoras", Area.TRIG, "Pythagoras") { lv ->
            val (a0, b0, c0) = TRIPLES[of(0, TRIPLES.size - 1)]; val m = of(1, 3); val a = a0 * m; val b = b0 * m; val c = c0 * m
            when (lv) {
                1 -> Task("pythagoras", "Find the long side", "c = ?", "$c", listOf("c^2 = a^2 + b^2", "c^2 = $a^2 + $b^2 = ${a * a + b * b}", "c = √${a * a + b * b} = $c"), figure = Triangle(b.toFloat(), a.toFloat(), "$b", "$a", "c"))
                2 -> Task("pythagoras", "Find the missing side", "a = ?", "$a", listOf("a^2 = c^2 - b^2", "a^2 = $c^2 - $b^2 = ${c * c - b * b}", "a = √${c * c - b * b} = $a"), figure = Triangle(b.toFloat(), a.toFloat(), "$b", "a", "$c"))
                else -> { val p = of(3, 14); val q = of(3, 14); val r = sqrt((p * p + q * q).toDouble())
                    Task("pythagoras", "Find the long side", "c = ?", one(r), listOf("c^2 = $p^2 + $q^2 = ${p * p + q * q}", "c = √${p * p + q * q}", "c = ${one(r)}"), near = 0.0501, tip = ONE_TIP, figure = Triangle(q.toFloat(), p.toFloat(), "$q", "$p", "c")) }
            }
        },
        Topic("sides", Area.TRIG, "Find a side") { lv ->
            val deg = of(5, 13) * 5; val t = Math.toRadians(deg.toDouble()); val v = of(4, 20)
            when (if (lv == 1) of(0, 1) else of(0, 3)) {
                0 -> { val r = v * sin(t); Task("sides", "Find x", "x = ?", one(r), listOf("x is opposite the angle, and $v is the long side: use sin.", "sin $deg° = x ÷ $v", "x = $v × sin $deg° = ${one(r)}"), near = 0.0501, tip = ONE_TIP, figure = Triangle(cos(t).toFloat(), sin(t).toFloat(), "", "x", "$v", "$deg°")) }
                1 -> { val r = v * cos(t); Task("sides", "Find x", "x = ?", one(r), listOf("x is next to the angle, and $v is the long side: use cos.", "cos $deg° = x ÷ $v", "x = $v × cos $deg° = ${one(r)}"), near = 0.0501, tip = ONE_TIP, figure = Triangle(cos(t).toFloat(), sin(t).toFloat(), "x", "", "$v", "$deg°")) }
                2 -> { val r = v * tan(t); Task("sides", "Find x", "x = ?", one(r), listOf("x is opposite the angle, and $v is next to it: use tan.", "tan $deg° = x ÷ $v", "x = $v × tan $deg° = ${one(r)}"), near = 0.0501, tip = ONE_TIP, figure = Triangle(cos(t).toFloat(), sin(t).toFloat(), "$v", "x", "", "$deg°")) }
                else -> { val r = v / sin(t); Task("sides", "Find x", "x = ?", one(r), listOf("$v is opposite the angle, and x is the long side: use sin.", "sin $deg° = $v ÷ x", "x = $v ÷ sin $deg° = ${one(r)}"), near = 0.0501, tip = ONE_TIP, figure = Triangle(cos(t).toFloat(), sin(t).toFloat(), "", "$v", "x", "$deg°")) }
            }
        },
        Topic("angles", Area.TRIG, "Find an angle") { lv ->
            val a = of(3, 14); val b = of(3, 14); val c = maxOf(a, b) + of(1, 6)
            when (if (lv == 1) 0 else of(0, 2)) {
                0 -> { val r = Math.toDegrees(atan(a.toDouble() / b)); Task("angles", "Find the angle, in degrees", "angle = ?", one(r), listOf("You know the opposite side and the side next to the angle: use tan.", "tan ? = $a ÷ $b", "? = atan($a ÷ $b) = ${one(r)}°"), near = 0.0501, tip = ONE_TIP, figure = Triangle(b.toFloat(), a.toFloat(), "$b", "$a", "", "?")) }
                1 -> { val r = Math.toDegrees(asin(a.toDouble() / c)); Task("angles", "Find the angle, in degrees", "angle = ?", one(r), listOf("You know the opposite side and the long side: use sin.", "sin ? = $a ÷ $c", "? = asin($a ÷ $c) = ${one(r)}°"), near = 0.0501, tip = ONE_TIP, figure = Triangle(sqrt((c * c - a * a).toFloat()), a.toFloat(), "", "$a", "$c", "?")) }
                else -> { val r = Math.toDegrees(acos(b.toDouble() / c)); Task("angles", "Find the angle, in degrees", "angle = ?", one(r), listOf("You know the side next to the angle and the long side: use cos.", "cos ? = $b ÷ $c", "? = acos($b ÷ $c) = ${one(r)}°"), near = 0.0501, tip = ONE_TIP, figure = Triangle(b.toFloat(), sqrt((c * c - b * b).toFloat()), "$b", "", "$c", "?")) }
            }
        },
        Topic("exact", Area.TRIG, "Exact values") { lv ->
            val all = listOf("sin 30°" to "1/2", "cos 60°" to "1/2", "tan 45°" to "1", "sin 90°" to "1", "cos 0°" to "1", "cos 90°" to "0",
                "sin 45°" to "√2/2", "cos 45°" to "√2/2", "sin 60°" to "√3/2", "cos 30°" to "√3/2", "tan 60°" to "√3", "tan 30°" to "√3/3",
                "sin 150°" to "1/2", "cos 120°" to "-1/2", "sin 270°" to "-1", "cos 180°" to "-1", "tan 135°" to "-1", "cos 150°" to "-√3/2")
            val (q, a) = all[when (lv) { 1 -> of(0, 5); 2 -> of(6, 11); else -> of(12, 17) }]
            val d = q.filter { it.isDigit() }.toInt()
            Task("exact", "Give the exact value", q, a, listOf(when {
                d == 45 || d == 135 -> "Think of a triangle with sides 1, 1 and √2."
                d % 90 == 0 -> "Think of the point on a circle with radius 1 at $d°."
                else -> "Think of half an equal triangle: sides 1, √3 and 2." },
                if (d > 90 && d % 90 != 0) "$d° is in the second quarter: sin is positive, cos and tan are negative. Use ${180 - d}°." else "sin is opposite ÷ long side, cos is next ÷ long side.", "Answer: $a"),
                near = 1e-4, tip = "You can type √3/2 or a fraction")
        },
        Topic("sector", Area.TRIG, "Circles") { lv ->
            val r = of(3, 12); val deg = of(2, 11) * 15
            when (lv) {
                1 -> { val v = PI * r * r; Task("sector", "Find the area of the circle", "r = $r", one(v), listOf("Area = π × r^2", "π × $r^2 = π × ${r * r}", "Area = ${one(v)}"), near = 0.0501, tip = ONE_TIP, figure = Sector(360f, "$r", "")) }
                2 -> { val v = deg / 360.0 * 2 * PI * r; Task("sector", "Find the length of the curved edge", "r = $r, angle $deg°", one(v), listOf("The whole edge is 2 × π × r = ${one(2 * PI * r)}", "The part is $deg/360 of it.", "Length = ${one(v)}"), near = 0.0501, tip = ONE_TIP, figure = Sector(deg.toFloat(), "$r", "$deg°")) }
                else -> { val v = deg / 360.0 * PI * r * r; Task("sector", "Find the area of the slice", "r = $r, angle $deg°", one(v), listOf("The whole area is π × r^2 = ${one(PI * r * r)}", "The slice is $deg/360 of it.", "Area = ${one(v)}"), near = 0.0501, tip = ONE_TIP, figure = Sector(deg.toFloat(), "$r", "$deg°")) }
            }
        },
        Topic("cosine", Area.TRIG, "Cosine rule") { lv ->
            val a = of(4, 13); val b = of(4, 13); val deg = of(7, 23) * 5; val t = Math.toRadians(deg.toDouble()); val c = sqrt(a * a + b * b - 2 * a * b * cos(t))
            if (lv < 3) Task("cosine", "Find x", "x = ?", one(c), listOf("You know two sides and the angle between them: use the cosine rule.", "x^2 = $a^2 + $b^2 - 2 × $a × $b × cos $deg°", "x^2 = ${num(a * a + b * b - 2 * a * b * cos(t), 2)}", "x = ${one(c)}"),
                near = 0.0501, tip = ONE_TIP, figure = Triangle(b.toFloat(), (a * sin(t)).toFloat(), "$b", "x", "$a", "$deg°", free = true))
            else { val v = 0.5 * a * b * sin(t)
                Task("cosine", "Find the area of the triangle", "Area = ?", one(v), listOf("Area = ½ × a × b × sin C", "½ × $a × $b × sin $deg°", "Area = ${one(v)}"), near = 0.0501, tip = ONE_TIP, figure = Triangle(b.toFloat(), (a * sin(t)).toFloat(), "$b", "", "$a", "$deg°", free = true)) }
        },

        Topic("derive", Area.CALCULUS, "Differentiate") { lv ->
            val a = signed(6); val b = signed(8); val c = signed(9); val d = signed(6)
            if (lv == 1) Task("derive", "Differentiate", "y = ${poly(a, b, c)}", poly(2 * a, b), listOf("Bring the power down and make the power 1 less.", "${poly(a, 0, 0)} becomes ${poly(2 * a, 0)}", "${poly(b, 0)} becomes $b, and the number $c becomes 0", "Answer: ${poly(2 * a, b)}"), Kind.EXPR, tip = X_TIP)
            else { val n = of(3, if (lv == 2) 3 else 5); val top = IntArray(n + 1).also { it[0] = a; it[n - 2] = b; it[n - 1] = d; it[n] = c }
                val der = IntArray(n) { i -> top[i] * (n - i) }
                Task("derive", "Differentiate", "y = ${poly(*top)}", poly(*der), listOf("Do each term: bring the power down and make the power 1 less.", "${k(a)}x^$n becomes ${a * n}x^${n - 1}", "${poly(b, 0, 0)} becomes ${poly(2 * b, 0)}, and ${poly(d, 0)} becomes $d", "Answer: ${poly(*der)}"), Kind.EXPR, tip = X_TIP) }
        },
        Topic("gradient", Area.CALCULUS, "Gradient at a point") { lv ->
            val a = signed(if (lv == 1) 2 else 3); val b = signed(5); val c = of(-4, 4); val x = of(-3, 3)
            if (lv < 3) Task("gradient", "Find the gradient at x = $x", "y = ${poly(a, b, c)}", "${2 * a * x + b}", listOf("Differentiate: ${poly(2 * a, b)}", "Put in x = $x: ${brackets(2 * a)} × ${brackets(x)}${plus(b)}", "Gradient = ${2 * a * x + b}"),
                figure = Curve(poly(a, b, c), x - 4f, x + 4f, at = x.toFloat()))
            else { val m = 3 * x * x + 2 * a * x + b
                Task("gradient", "Find the gradient at x = $x", "y = ${poly(1, a, b, c)}", "$m", listOf("Differentiate: ${poly(3, 2 * a, b)}", "Put in x = $x: 3 × ${brackets(x)}^2 ${if (a < 0) "- ${-2 * a}" else "+ ${2 * a}"} × ${brackets(x)}${plus(b)}", "Gradient = $m"), figure = Curve(poly(1, a, b, c), x - 3f, x + 3f, at = x.toFloat())) }
        },
        Topic("turning", Area.CALCULUS, "Turning points") { lv ->
            val a = if (lv == 1) 1 else signed(3); val x = signed(5); val b = -2 * a * x; val c = of(-5, 9); val y = a * x * x + b * x + c
            if (lv < 3) Task("turning", "Where is the turning point? Give x.", "y = ${poly(a, b, c)}", "$x", listOf("At a turning point the gradient is 0.", "Differentiate: ${poly(2 * a, b)} = 0", "x = $x"), figure = Curve(poly(a, b, c), x - 4f, x + 4f))
            else Task("turning", "Find the turning point", "y = ${poly(a, b, c)}", "$x, $y", listOf("Differentiate: ${poly(2 * a, b)} = 0, so x = $x", "Put x = $x in the first formula: y = $y", "The point is ($x, $y)"), Kind.PAIR, tip = "Type x, then y, for example 3, -2", figure = Curve(poly(a, b, c), x - 4f, x + 4f))
        },
        Topic("integrate", Area.CALCULUS, "Integrate") { lv ->
            val a = signed(4); val b = signed(5); val c = signed(7)
            if (lv == 1) Task("integrate", "Integrate", "∫ (${poly(2 * a, c)}) dx", "${poly(a, c, 0)} + c", listOf("Make the power 1 more, then divide by the new power.", "${poly(2 * a, 0)} becomes ${poly(a, 0, 0)}, and $c becomes ${poly(c, 0)}", "Add c, because a number disappears when you differentiate.", "Answer: ${poly(a, c, 0)} + c"), Kind.INTEGRAL, tip = X_TIP)
            else Task("integrate", "Integrate", "∫ (${poly(3 * a, 2 * b, c)}) dx", "${poly(a, b, c, 0)} + c", listOf("Make each power 1 more, then divide by the new power.", "${poly(3 * a, 0, 0)} becomes ${poly(a, 0, 0, 0)}", "${poly(2 * b, 0)} becomes ${poly(b, 0, 0)}, and $c becomes ${poly(c, 0)}", "Answer: ${poly(a, b, c, 0)} + c"), Kind.INTEGRAL, tip = X_TIP)
        },
        Topic("area", Area.CALCULUS, "Area under a curve") { lv ->
            val from = if (lv == 1) 0 else of(-2, 1); val to = from + of(1, 3); val a = if (lv == 3) of(1, 2) else 1; val c = of(1, 6)
            // y = 3a x^2 + c, which is always above the axis
            fun big(x: Int) = a * x * x * x + c * x
            Task("area", "Find the area from x = $from to x = $to", "y = ${poly(3 * a, 0, c)}", "${big(to) - big(from)}", listOf("Integrate: ${poly(a, 0, c, 0)}", "At x = $to: ${big(to)}. At x = $from: ${big(from)}", "Subtract: ${big(to)} - ${brackets(big(from))} = ${big(to) - big(from)}"),
                figure = Curve(poly(3 * a, 0, c), minOf(from - 1, -1).toFloat(), to + 1f, area = from.toFloat() to to.toFloat()))
        },
        Topic("chain", Area.CALCULUS, "Chain rule") { lv ->
            val a = of(2, 5); val b = signed(6); val n = of(3, 6)
            when (lv) {
                1 -> Task("chain", "Differentiate", "y = (${poly(a, b)})^$n", "${a * n}(${poly(a, b)})^${n - 1}", listOf("First the outside: $n(…)^${n - 1}", "Then multiply by the derivative of the inside, which is $a.", "$n × $a = ${a * n}", "Answer: ${a * n}(${poly(a, b)})^${n - 1}"), Kind.EXPR, tip = "You can keep the brackets")
                2 -> { val m = of(2, 9); if (nextBoolean()) Task("chain", "Differentiate (x in radians)", "y = sin(${m}x)", "$m cos(${m}x)", listOf("sin becomes cos. The inside stays: cos(${m}x)", "Multiply by the derivative of the inside: $m", "Answer: $m cos(${m}x)"), Kind.EXPR, tip = "For example 3cos(2x)")
                    else Task("chain", "Differentiate (x in radians)", "y = cos(${m}x)", "-$m sin(${m}x)", listOf("cos becomes -sin. The inside stays: -sin(${m}x)", "Multiply by the derivative of the inside: $m", "Answer: -$m sin(${m}x)"), Kind.EXPR, tip = "For example -3sin(2x)") }
                else -> { val m = of(2, 6); if (nextBoolean()) Task("chain", "Differentiate", "y = e^(${m}x)", "${m}e^(${m}x)", listOf("e^(…) stays the same: e^(${m}x)", "Multiply by the derivative of the inside: $m", "Answer: ${m}e^(${m}x)"), Kind.EXPR, tip = "Put the power in brackets, for example 2e^(2x)")
                    else Task("chain", "Differentiate. This is a product.", "y = ${k(a)}x × e^x", "${a}e^x + ${a}x × e^x", listOf("Product rule: (u × v)' = u' × v + u × v'", "u = ${a}x gives u' = $a. v = e^x gives v' = e^x", "Answer: ${a}e^x + ${a}x × e^x"), Kind.EXPR, tip = "For example 2e^x + 2x × e^x") }
            }
        },
    )
    fun topic(id: String) = TOPICS.firstOrNull { it.id == id }

    // ------------------------------------------------------------------ checking

    private val RAISED = mapOf('²' to "^2", '³' to "^3", '⁴' to "^4", '½' to "(1/2)", '–' to "-", '−' to "-", '°' to "")

    internal fun clean(text: String): String = text.trim().lowercase().map { RAISED[it] ?: it.toString() }.joinToString("")
        .replace(Regex("^\\s*(y'|f'\\(x\\)|dy/dx|[xycan?]|term n|area)\\s*="), "").trim()

    /** Points that hit no special value of the formulas above. */
    private val POINTS = doubleArrayOf(0.37, 0.71, 1.13, 1.57, -0.43)
    private fun same(a: String, b: String): Boolean {
        val f = Formula.compile(a); val g = Formula.compile(b)
        return POINTS.all { x -> val u = f.at(x); val v = g.at(x); u.isFinite() && abs(u - v) <= 1e-6 * maxOf(1.0, abs(v)) }
    }
    private fun numbers(t: String) = t.split(Regex("\\s*(,|;|\\bor\\b|\\band\\b)\\s*")).filter { it.isNotBlank() }.map { Formula.evaluate(it.replace(Regex("^[xy]\\s*="), "")) }

    fun check(t: Task, typed: String): Verdict {
        val a = clean(typed)
        if (a.isEmpty()) return Verdict.UNREADABLE
        return try {
            when (t.kind) {
                Kind.NUMBER -> ok(abs(Formula.evaluate(a.removeSuffix("%")) - Formula.evaluate(clean(t.solution))) <= t.near)
                Kind.NUMBERS, Kind.PAIR -> {
                    var u = numbers(a); var v = numbers(clean(t.solution))
                    if (u.size < v.size) return Verdict.NOT_FINISHED
                    if (t.kind == Kind.NUMBERS) { u = u.sorted(); v = v.sorted() }
                    ok(u.size == v.size && u.indices.all { abs(u[it] - v[it]) < t.near })
                }
                else -> {
                    var u = a; var v = clean(t.solution)
                    if (t.topic == "sequence") { u = u.replace('n', 'x'); v = v.replace('n', 'x') }
                    if (t.kind == Kind.INTEGRAL) { u = u.replace(Regex("\\s*\\+\\s*c\\s*$"), ""); v = v.replace(Regex("\\s*\\+\\s*c\\s*$"), "") }
                    if (!same(u, v)) return Verdict.WRONG
                    when (t.kind) {
                        // The same value, but the work is not done.
                        Kind.FACTORS -> if (!factored(u, v)) Verdict.NOT_FINISHED else Verdict.RIGHT
                        Kind.EXPANDED -> if ('(' in u || u.count { it == 'x' } > v.count { it == 'x' }) Verdict.NOT_FINISHED else Verdict.RIGHT
                        else -> Verdict.RIGHT
                    }
                }
            }
        } catch (_: Exception) { Verdict.UNREADABLE }
    }
    private fun ok(b: Boolean) = if (b) Verdict.RIGHT else Verdict.WRONG
    /** Nothing may be added outside the brackets, and there must be as many brackets as in the answer. */
    private fun factored(u: String, v: String): Boolean {
        var depth = 0; var seen = false
        for (c in u) { if (c == '(') depth++ else if (c == ')') depth-- else if (depth == 0) { if ((c == '+' || c == '-') && seen) return false }; if (!c.isWhitespace()) seen = true }
        return u.count { it == '(' } >= v.count { it == '(' }
    }

    // ------------------------------------------------------------------ what you know

    /** [level] 1 to 3, [run] = right (or, below 0, wrong) answers in a row, [last] = the last answers, "1" is right, newest at the end. */
    data class Skill(val level: Int = 1, val run: Int = 0, val last: String = "") {
        val right get() = if (last.isEmpty()) 0f else last.count { it == '1' }.toFloat() / last.length
        /** 0 to 1: the level and the last answers together. */
        val strength get() = if (last.isEmpty()) 0f else ((level - 1 + right) / 3f).coerceIn(0f, 1f)
    }
    data class State(val skills: Map<String, Skill> = emptyMap(), val done: Int = 0, val right: Int = 0, val day: String = "", val today: Int = 0) {
        fun skill(id: String) = skills[id] ?: Skill()
    }

    fun read(json: String): State = try {
        val j = JSONObject(json); val t = j.optJSONObject("t") ?: JSONObject()
        State(t.keys().asSequence().filter { topic(it) != null }.associateWith { t.getJSONObject(it).let { o -> Skill(o.optInt("l", 1).coerceIn(1, 3), o.optInt("r"), o.optString("h")) } },
            j.optInt("n"), j.optInt("ok"), j.optString("d"), j.optInt("dn"))
    } catch (_: Exception) { State() }

    fun write(s: State): String = JSONObject().put("n", s.done).put("ok", s.right).put("d", s.day).put("dn", s.today)
        .put("t", JSONObject().also { t -> s.skills.forEach { (k, v) -> t.put(k, JSONObject().put("l", v.level).put("r", v.run).put("h", v.last)) } }).toString()

    /** 3 right in a row: harder. 2 wrong in a row: easier. */
    fun after(s: State, id: String, right: Boolean, day: String): State {
        val k = s.skill(id)
        val run = if (right) maxOf(k.run, 0) + 1 else minOf(k.run, 0) - 1
        val level = if (run >= 3 && k.level < 3) k.level + 1 else if (run <= -2 && k.level > 1) k.level - 1 else k.level
        val next = Skill(level, if (level != k.level) 0 else run, (k.last + if (right) "1" else "0").takeLast(8))
        return s.copy(skills = s.skills + (id to next), done = s.done + 1, right = s.right + if (right) 1 else 0, day = day, today = if (s.day == day) s.today + 1 else 1)
    }

    /** What went wrong comes back more often. The same kind does not come two times in a row, if there is a choice. */
    fun weight(k: Skill): Float = if (k.last.isEmpty()) 1.2f else 0.4f + 2.2f * (1f - k.right) + (if (k.last.last() == '0') 1.5f else 0f) + (3 - k.level) * 0.3f

    fun next(s: State, chosen: Set<String>, before: String?, r: Random = Random): Task {
        val all = TOPICS.filter { chosen.isEmpty() || it.id in chosen }.ifEmpty { TOPICS }
        val list = all.filter { it.id != before }.ifEmpty { all }
        var x = r.nextFloat() * list.sumOf { weight(s.skill(it.id)).toDouble() }.toFloat()
        val t = list.firstOrNull { x -= weight(s.skill(it.id)); x <= 0 } ?: list.last()
        return t.make(r, s.skill(t.id).level)
    }

    /** One XP for a right answer without help, for the first 30 of the day. */
    const val XP_A_DAY = 30
}
