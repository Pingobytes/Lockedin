package com.lockedin.morning.learn

import java.math.BigDecimal
import java.math.MathContext
import java.util.Random

/** The sums behind the Toolbox tools. No Android here, so that tests can check them. */

/** Typed numbers: a comma or a point is the decimal mark. null = not a number (yet). */
fun typedNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && kotlin.math.abs(it) < 1e15 }

/** A result with no useless zeros, to 7 figures. */
fun shortNumber(x: Double): String {
    if (!x.isFinite()) return ""
    if (x == 0.0) return "0"
    return BigDecimal(x).round(MathContext(7)).stripTrailingZeros().toPlainString()
}

object Chance {
    fun roll(count: Int, sides: Int, random: Random): List<Int> = List(count.coerceIn(1, 6)) { random.nextInt(sides) + 1 }

    /** The wheel turns clockwise; the pointer is at the top; part 0 starts at the pointer. */
    fun wheelIndex(rotation: Float, n: Int): Int = if (n < 1) 0 else (((360f - rotation % 360f) % 360f) / (360f / n)).toInt().coerceIn(0, n - 1)

    /** The rotation that stops on part [index], at least 4 turns after [from]. [jitter] 0..1 = where in the part. */
    fun wheelTarget(from: Float, index: Int, n: Int, jitter: Float): Float {
        val at = (index + 0.1f + 0.8f * jitter.coerceIn(0f, 1f)) * (360f / n)
        return from - from % 360f + 5 * 360f + (360f - at) % 360f
    }

    /** [names] shuffled into [teams] teams whose sizes differ by 1 at most. */
    fun teams(names: List<String>, teams: Int, seed: Long): List<List<String>> {
        if (names.isEmpty()) return emptyList()
        val n = teams.coerceIn(1, names.size)
        val mixed = names.shuffled(Random(seed))
        return List(n) { t -> mixed.filterIndexed { i, _ -> i % n == t } }
    }
}

object Units {
    /** base = value * factor + offset. */
    class Unit(val name: String, val factor: Double, val offset: Double = 0.0)
    enum class Kind(val label: String, val units: List<Unit>) {
        Length("Length", listOf(Unit("mm", 0.001), Unit("cm", 0.01), Unit("m", 1.0), Unit("km", 1000.0), Unit("inch", 0.0254), Unit("foot", 0.3048), Unit("yard", 0.9144), Unit("mile", 1609.344))),
        Weight("Weight", listOf(Unit("mg", 0.000001), Unit("g", 0.001), Unit("kg", 1.0), Unit("tonne", 1000.0), Unit("oz", 0.028349523125), Unit("lb", 0.45359237), Unit("stone", 6.35029318))),
        Temperature("Temperature", listOf(Unit("°C", 1.0), Unit("°F", 5.0 / 9, -160.0 / 9), Unit("K", 1.0, -273.15))),
        Volume("Volume", listOf(Unit("mL", 0.001), Unit("L", 1.0), Unit("tsp (5 mL)", 0.005), Unit("tbsp (15 mL)", 0.015), Unit("cup (250 mL)", 0.25), Unit("fl oz (US)", 0.0295735295625), Unit("pint (UK)", 0.56826125), Unit("gallon (US)", 3.785411784))),
        Speed("Speed", listOf(Unit("km/h", 1 / 3.6), Unit("mph", 0.44704), Unit("m/s", 1.0), Unit("knot", 1852.0 / 3600), Unit("ft/s", 0.3048))),
        Data("Data", listOf(Unit("bit", 0.125), Unit("byte", 1.0), Unit("kB", 1e3), Unit("MB", 1e6), Unit("GB", 1e9), Unit("TB", 1e12), Unit("KiB", 1024.0), Unit("MiB", 1048576.0), Unit("GiB", 1073741824.0))),
    }

    fun convert(x: Double, from: Unit, to: Unit): Double = (x * from.factor + from.offset - to.offset) / to.factor
}

object Split {
    /**
     * What each person pays, in cents. [shares] = one weight for each person. [tip] in percent.
     * Without [roundUp], the parts add up to the total exactly. With it, each part goes up to the next whole [unit] (100 = one dollar).
     */
    fun bill(total: Long, tip: Double, shares: List<Int>, roundUp: Boolean, unit: Long = 100): List<Long> {
        if (shares.isEmpty()) return emptyList()
        val due = Math.round(total * (1 + tip / 100))
        val sum = shares.sum().coerceAtLeast(1).toDouble()
        val exact = shares.map { due * it / sum }
        if (roundUp) return exact.map { Math.ceil(it / unit - 1e-9).toLong() * unit }
        val parts = exact.map { it.toLong() }.toMutableList()
        // The cents that are left go to the largest remainders.
        exact.indices.sortedByDescending { exact[it] - parts[it] }.take((due - parts.sum()).toInt().coerceIn(0, parts.size)).forEach { parts[it]++ }
        return parts
    }
}

object Deals {
    enum class Size(val label: String, val kind: String, val times: Double) {
        G("g", "weight", 1.0), Kg("kg", "weight", 1000.0), Ml("mL", "volume", 1.0), L("L", "volume", 1000.0), Each("each", "count", 1.0)
    }
    /** The amount that unit prices are for: 100 g, 100 mL or 1 thing. */
    fun per(kind: String) = if (kind == "count") 1.0 else 100.0
    fun perLabel(kind: String) = when (kind) { "weight" -> "per 100 g"; "volume" -> "per 100 mL"; else -> "each" }

    /** Cents per [per]. null = not filled in. */
    fun unitPrice(price: Long?, size: Double?, unit: Size): Double? =
        if (price == null || price <= 0 || size == null || size <= 0) null else price / (size * unit.times) * per(unit.kind)

    /** The places of the cheapest ones (a tie gives more than one). Empty if fewer than 2 are filled in. */
    fun winners(prices: List<Double?>): Set<Int> {
        val full = prices.filterNotNull()
        if (full.size < 2) return emptySet()
        val best = full.min()
        return prices.indices.filter { prices[it] != null && prices[it]!! <= best * (1 + 1e-9) }.toSet()
    }
}

object Percent {
    fun of(percent: Double, of: Double) = percent * of / 100
    fun what(part: Double, whole: Double): Double? = if (whole == 0.0) null else part / whole * 100
    fun change(from: Double, to: Double): Double? = if (from == 0.0) null else (to - from) / kotlin.math.abs(from) * 100
    fun discounted(price: Double, off: Double) = price * (1 - off / 100)
}
