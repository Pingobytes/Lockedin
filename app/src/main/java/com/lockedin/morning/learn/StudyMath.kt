package com.lockedin.morning.learn

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

/** The sums behind the Study helpers of the Toolbox. No Android here, so that tests can check them. */

/** A number to [places] decimals, with no useless zeros and no "-0". Always a point as the decimal mark. */
fun studyNum(x: Double, places: Int = 4): String {
    if (!x.isFinite()) return ""
    var s = String.format(Locale.ROOT, "%.${places}f", x)
    if (s.contains('.')) s = s.trimEnd('0').trimEnd('.')
    return if (s == "-0" || s.isEmpty()) "0" else s
}

/** Rows of text cells in one string, so that a list of rows survives a screen turn. */
object Cells {
    fun encode(rows: List<List<String>>): String = rows.joinToString("\n") { r -> r.joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') } }
    fun decode(text: String, columns: Int, rowsMin: Int = 1): List<List<String>> {
        val rows = if (text.isEmpty()) emptyList() else text.split("\n").map { r -> r.split("\t").let { c -> List(columns) { c.getOrElse(it) { "" } } } }
        return if (rows.size >= rowsMin) rows else rows + List(rowsMin - rows.size) { List(columns) { "" } }
    }
}

/** Grade calculator. Weights and marks are in percent. */
object GradeCalc {
    data class Item(val weight: Double, val mark: Double)

    /** Points of the final grade that the marked work has earned so far. */
    fun earned(items: List<Item>): Double = items.sumOf { it.weight * it.mark / 100.0 }

    /** The weighted average of the marked work: what you have now. null = nothing marked yet. */
    fun current(items: List<Item>): Double? {
        val w = items.sumOf { it.weight }
        return if (w <= 0.0) null else earned(items) / w * 100.0
    }

    /** The mark that the last assessment (worth [lastWeight] %) must have to reach [target] % in the end. null = no weight. */
    fun needed(items: List<Item>, lastWeight: Double, target: Double): Double? =
        if (lastWeight <= 0.0) null else (target - earned(items)) / lastWeight * 100.0
}

/** GPA on the standard 4.0 scale. */
object GpaCalc {
    val LETTERS = listOf("A+", "A", "A-", "B+", "B", "B-", "C+", "C", "C-", "D+", "D", "F")
    private val POINTS = listOf(4.0, 4.0, 3.7, 3.3, 3.0, 2.7, 2.3, 2.0, 1.7, 1.3, 1.0, 0.0)

    fun points(letter: String): Double? = LETTERS.indexOf(letter).takeIf { it >= 0 }?.let { POINTS[it] }

    /** Credit-weighted GPA of (credits, letter) pairs. Courses with no credits do not count. null = no course counts. */
    fun gpa(courses: List<Pair<Double, String>>): Double? {
        val c = courses.filter { it.first > 0.0 && points(it.second) != null }
        val credits = c.sumOf { it.first }
        return if (credits <= 0.0) null else c.sumOf { it.first * points(it.second)!! } / credits
    }
}

/** Quadratic equation a x^2 + b x + c = 0. */
object Quadratic {
    enum class Kind { TWO, ONE, COMPLEX }
    /** [x1] and [x2] are real roots. [re] and [im] are the parts of the complex roots re ± im i. */
    data class Result(val kind: Kind, val disc: Double, val x1: Double, val x2: Double, val re: Double, val im: Double, val vx: Double, val vy: Double)

    /** null when a is 0: it is not a quadratic then. */
    fun solve(a: Double, b: Double, c: Double): Result? {
        if (a == 0.0) return null
        val d = b * b - 4 * a * c
        val vx = -b / (2 * a)
        val vy = a * vx * vx + b * vx + c
        return when {
            d > 0 -> {
                val q = -0.5 * (b + (if (b >= 0) 1 else -1) * sqrt(d))
                val r1 = q / a
                val r2 = if (q != 0.0) c / q else r1
                Result(Kind.TWO, d, minOf(r1, r2), maxOf(r1, r2), 0.0, 0.0, vx, vy)
            }
            d == 0.0 -> Result(Kind.ONE, d, vx, vx, 0.0, 0.0, vx, vy)
            else -> Result(Kind.COMPLEX, d, 0.0, 0.0, vx, sqrt(-d) / (2 * abs(a)), vx, vy)
        }
    }

    /** The two complex roots as text, "re + im i" and "re - im i". */
    fun complexText(r: Result): Pair<String, String> {
        val re = studyNum(r.re); val im = studyNum(r.im)
        return "$re + ${im}i" to "$re − ${im}i"
    }

    /** When a is 0 and b is not: the root of the line b x + c = 0. */
    fun line(b: Double, c: Double): Double? = if (b == 0.0) null else -c / b
}

/** Fractions and mixed numbers, with no limit on size. */
object Fractions {
    data class Frac(val n: BigInteger, val d: BigInteger) {
        init { require(d.signum() > 0) }
    }

    fun make(n: BigInteger, d: BigInteger): Frac? {
        if (d.signum() == 0) return null
        val g = n.gcd(d).let { if (it.signum() == 0) BigInteger.ONE else it }
        val s = if (d.signum() < 0) BigInteger.ONE.negate() else BigInteger.ONE
        return Frac(n / g * s, d / g * s)
    }

    /** A mixed number from three typed parts: whole, top, bottom. A blank whole is 0, a blank bottom is 1. A minus on the whole makes all of it negative. null = not valid. */
    fun parse(whole: String, top: String, bottom: String): Frac? {
        val w = whole.trim(); val t = top.trim(); val b = bottom.trim()
        val neg = w.startsWith("-") || t.startsWith("-")
        fun big(s: String, blank: String) = (s.trimStart('-').ifEmpty { blank }).takeIf { it.length <= 18 && it.all(Char::isDigit) }?.toBigInteger()
        val wi = big(w, "0") ?: return null
        val ti = big(t, "0") ?: return null
        val bi = big(b, "1") ?: return null
        if (bi.signum() == 0) return null
        val n = wi * bi + ti
        return make(if (neg) n.negate() else n, bi)
    }

    fun add(x: Frac, y: Frac) = make(x.n * y.d + y.n * x.d, x.d * y.d)!!
    fun sub(x: Frac, y: Frac) = make(x.n * y.d - y.n * x.d, x.d * y.d)!!
    fun mul(x: Frac, y: Frac) = make(x.n * y.n, x.d * y.d)!!
    /** null = divide by zero. */
    fun div(x: Frac, y: Frac) = make(x.n * y.d, x.d * y.n)

    fun text(f: Frac) = if (f.d == BigInteger.ONE) "${f.n}" else "${f.n}/${f.d}"

    /** "2 1/3", "-2 1/3", "1/2", "3". */
    fun mixed(f: Frac): String {
        val a = f.n.abs()
        val whole = a / f.d
        val rest = a % f.d
        val sign = if (f.n.signum() < 0) "-" else ""
        return when {
            rest.signum() == 0 -> "${f.n}"
            whole.signum() == 0 -> text(f)
            else -> "$sign$whole $rest/${f.d}"
        }
    }

    /** True when the decimal ends (the bottom has only the factors 2 and 5). */
    fun ends(f: Frac): Boolean {
        var d = f.d
        for (p in listOf(2, 5)) { val bp = BigInteger.valueOf(p.toLong()); while (d.mod(bp).signum() == 0) d /= bp }
        return d == BigInteger.ONE
    }

    /** The decimal. A long one is cut to 6 places and starts with "≈ ". */
    fun decimal(f: Frac): String {
        val x = BigDecimal(f.n).divide(BigDecimal(f.d), 6, RoundingMode.HALF_UP)
        val s = if (x.signum() == 0) "0" else x.stripTrailingZeros().toPlainString()
        return if (ends(f) && f.d.bitLength() < 200) s else "≈ $s"
    }
}

/** Prime factors, GCD and LCM. */
object PrimeMath {
    const val MAX = 1_000_000_000_000L

    /** (prime, exponent) pairs for [n] from 2 to [MAX]. Empty for other numbers. */
    fun factor(n: Long): List<Pair<Long, Int>> {
        if (n < 2 || n > MAX) return emptyList()
        var m = n
        val out = ArrayList<Pair<Long, Int>>()
        var p = 2L
        while (p * p <= m) {
            if (m % p == 0L) {
                var e = 0
                while (m % p == 0L) { m /= p; e++ }
                out += p to e
            }
            p += if (p == 2L) 1 else 2
        }
        if (m > 1) out += m to 1
        return out
    }

    fun isPrime(n: Long) = factor(n).let { it.size == 1 && it[0].second == 1 }
    fun divisorCount(f: List<Pair<Long, Int>>): Long = f.fold(1L) { acc, p -> acc * (p.second + 1) }
    fun factorText(f: List<Pair<Long, Int>>) = f.joinToString(" × ") { if (it.second == 1) "${it.first}" else "${it.first}^${it.second}" }
    fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
    /** Can be bigger than a Long, so it is a BigInteger. */
    fun lcm(a: Long, b: Long): BigInteger = BigInteger.valueOf(a / gcd(a, b)) * BigInteger.valueOf(b)
}

/** Shape formulas. */
object Shapes {
    enum class Shape(val title: String, val sizes: List<String>) {
        Circle("Circle", listOf("Radius")),
        Rectangle("Rectangle", listOf("Length", "Width")),
        Triangle("Triangle", listOf("Base", "Height", "Side 2", "Side 3")),
        Trapezoid("Trapezoid", listOf("Parallel side a", "Parallel side b", "Height", "Leg c", "Leg d")),
        Sphere("Sphere", listOf("Radius")),
        Cylinder("Cylinder", listOf("Radius", "Height")),
        Cone("Cone", listOf("Radius", "Height")),
        Cube("Cube", listOf("Edge")),
    }

    class Line(val label: String, val formula: String, val value: Double)

    /** The results for the sizes that you gave. [v] has one number (or null) for each of the shape's sizes. A line needs all the sizes that its formula uses. */
    fun compute(s: Shape, v: List<Double?>): List<Line> {
        fun g(i: Int) = v.getOrNull(i)?.takeIf { it > 0.0 && it.isFinite() }
        val out = ArrayList<Line>()
        fun add(label: String, formula: String, vararg need: Int, f: (List<Double>) -> Double) {
            val xs = need.map { g(it) ?: return }
            out += Line(label, formula, f(xs))
        }
        when (s) {
            Shape.Circle -> {
                add("Area", "A = π × r²", 0) { PI * it[0] * it[0] }
                add("Circumference", "C = 2 × π × r", 0) { 2 * PI * it[0] }
                add("Diameter", "d = 2 × r", 0) { 2 * it[0] }
            }
            Shape.Rectangle -> {
                add("Area", "A = l × w", 0, 1) { it[0] * it[1] }
                add("Perimeter", "P = 2 × (l + w)", 0, 1) { 2 * (it[0] + it[1]) }
                add("Diagonal", "d = √(l² + w²)", 0, 1) { sqrt(it[0] * it[0] + it[1] * it[1]) }
            }
            Shape.Triangle -> {
                add("Area", "A = ½ × base × height", 0, 1) { it[0] * it[1] / 2 }
                add("Perimeter", "P = base + side 2 + side 3", 0, 2, 3) { it[0] + it[1] + it[2] }
            }
            Shape.Trapezoid -> {
                add("Area", "A = ½ × (a + b) × h", 0, 1, 2) { (it[0] + it[1]) * it[2] / 2 }
                add("Perimeter", "P = a + b + c + d", 0, 1, 3, 4) { it.sum() }
            }
            Shape.Sphere -> {
                add("Surface area", "A = 4 × π × r²", 0) { 4 * PI * it[0] * it[0] }
                add("Volume", "V = 4/3 × π × r³", 0) { 4.0 / 3 * PI * it[0] * it[0] * it[0] }
            }
            Shape.Cylinder -> {
                add("Volume", "V = π × r² × h", 0, 1) { PI * it[0] * it[0] * it[1] }
                add("Side area", "A = 2 × π × r × h", 0, 1) { 2 * PI * it[0] * it[1] }
                add("Surface area", "A = 2 × π × r × (r + h)", 0, 1) { 2 * PI * it[0] * (it[0] + it[1]) }
            }
            Shape.Cone -> {
                add("Slant height", "l = √(r² + h²)", 0, 1) { sqrt(it[0] * it[0] + it[1] * it[1]) }
                add("Volume", "V = ⅓ × π × r² × h", 0, 1) { PI * it[0] * it[0] * it[1] / 3 }
                add("Surface area", "A = π × r × (r + l)", 0, 1) { PI * it[0] * (it[0] + sqrt(it[0] * it[0] + it[1] * it[1])) }
            }
            Shape.Cube -> {
                add("Surface area", "A = 6 × a²", 0) { 6 * it[0] * it[0] }
                add("Volume", "V = a³", 0) { it[0] * it[0] * it[0] }
                add("Sum of the edges", "E = 12 × a", 0) { 12 * it[0] }
                add("Space diagonal", "d = a × √3", 0) { it[0] * sqrt(3.0) }
            }
        }
        return out
    }
}

/** Reference lines in APA 7 and MLA 9 style for a web page. A basic form: check your teacher's style guide. */
object Cite {
    /** [group] = the author is a group or a company, so its name stays as typed. */
    data class Source(val author: String, val year: String, val title: String, val site: String, val url: String, val read: String, val group: Boolean = false)

    private fun clean(s: String) = s.replace(Regex("\\s+"), " ").trim()
    private fun end(s: String) = s.trimEnd().let { if (it.isEmpty() || it.last() in ".?!") it else "$it." }

    /** (family name, given names) of one person typed as "Jane A. Smith" or "Smith, Jane A.". null = leave the text as typed. */
    private fun person(n: String): Pair<String, List<String>>? {
        if (n.contains("&") || n.contains(" and ", true) || n.contains(";")) return null
        val commas = n.count { it == ',' }
        if (commas > 1) return null
        if (commas == 1) {
            val (last, first) = n.split(",").map { it.trim() }
            return if (last.isEmpty() || first.isEmpty()) null else last to first.split(" ")
        }
        val parts = n.split(" ")
        return if (parts.size < 2) null else parts.last() to parts.dropLast(1)
    }

    /** "Jane A. Smith" becomes "Smith, J. A." A group name, or several names, stay as typed. */
    fun apaAuthor(a: String, group: Boolean = false): String {
        val n = clean(a)
        val p = if (group) null else person(n)
        if (n.isEmpty() || p == null) return end(n)
        return "${p.first}, " + p.second.joinToString(" ") { g -> g.split("-").filter { it.isNotEmpty() }.joinToString("-") { "${it.first().uppercaseChar()}." } }
    }

    /** "Jane A. Smith" becomes "Smith, Jane A." */
    fun mlaAuthor(a: String, group: Boolean = false): String {
        val n = clean(a)
        val p = if (group) null else person(n)
        if (n.isEmpty() || p == null) return end(n)
        return end("${p.first}, ${p.second.joinToString(" ")}")
    }

    fun apa(s: Source): String {
        val author = clean(s.author); val title = clean(s.title); val site = clean(s.site); val url = clean(s.url)
        val year = clean(s.year).ifEmpty { "n.d." }
        val sb = StringBuilder()
        if (author.isNotEmpty()) sb.append(end(apaAuthor(author, s.group))).append(" (").append(year).append("). ").append(end(title))
        else sb.append(end(title)).append(" (").append(year).append(").")
        if (site.isNotEmpty() && !site.equals(author, true)) sb.append(" ").append(end(site))
        if (url.isNotEmpty()) sb.append(" ").append(url)
        return sb.toString().trim()
    }

    fun mla(s: Source): String {
        val author = clean(s.author); val title = clean(s.title); val site = clean(s.site); val url = clean(s.url)
        val year = clean(s.year); val read = clean(s.read)
        val sb = StringBuilder()
        if (author.isNotEmpty()) sb.append(mlaAuthor(author, s.group))
        if (title.isNotEmpty()) sb.append(if (sb.isEmpty()) "" else " ").append("“").append(end(title)).append("”")
        val parts = listOf(site, year, url).filter { it.isNotEmpty() }
        if (parts.isNotEmpty()) sb.append(if (sb.isEmpty()) "" else " ").append(end(parts.joinToString(", ")))
        if (read.isNotEmpty()) sb.append(if (sb.isEmpty()) "" else " ").append("Accessed ").append(end(read))
        return sb.toString().trim()
    }
}

/** One saved writing goal and the words written each day. */
object WordGoal {
    const val MAX_DAYS = 400
    /** Days are epoch days. [days] is how many days the goal runs from [start], today included. [base] is what was written before the goal. */
    data class Goal(val target: Int, val days: Int, val start: Long, val base: Int, val counts: Map<Long, Int>)

    fun encode(g: Goal): String =
        "${g.target}|${g.days}|${g.start}|${g.base}|" + g.counts.entries.sortedBy { it.key }.takeLast(MAX_DAYS).joinToString(",") { "${it.key}:${it.value}" }

    fun decode(s: String): Goal? = runCatching {
        val p = s.split("|")
        val counts = p.getOrElse(4) { "" }.split(",").filter { it.isNotBlank() }.associate { c -> c.split(":").let { it[0].toLong() to it[1].toInt().coerceIn(0, 9_999_999) } }
        Goal(p[0].toInt().coerceIn(1, 9_999_999), p[1].toInt().coerceIn(1, MAX_DAYS), p[2].toLong(), p[3].toInt().coerceIn(0, 9_999_999), counts)
    }.getOrNull()

    /** Words to write each day, rounded up. When no day is left, all the rest is for today. */
    fun perDay(target: Int, written: Int, daysLeft: Int): Int {
        val rest = (target - written).coerceAtLeast(0)
        return if (daysLeft <= 1) rest else ceil(rest.toDouble() / daysLeft).toInt()
    }

    /** Days left from [today] to the end, today included. 0 when the goal has ended. */
    fun daysLeft(g: Goal, today: Long): Int = (g.days - (today - g.start)).toInt().coerceIn(0, g.days)

    fun written(g: Goal): Int = g.base + g.counts.values.sum()
    fun writtenBefore(g: Goal, today: Long): Int = g.base + g.counts.filterKeys { it < today }.values.sum()
    fun remaining(g: Goal): Int = (g.target - written(g)).coerceAtLeast(0)

    /** The words for today: what the days from today need, if all the earlier days are done. */
    fun todayTarget(g: Goal, today: Long): Int = perDay(g.target, writtenBefore(g, today), daysLeft(g, today))
    fun todayCount(g: Goal, today: Long): Int = g.counts[today] ?: 0
    fun withToday(g: Goal, today: Long, count: Int): Goal = g.copy(counts = g.counts + (today to count.coerceIn(0, 9_999_999)))
}
