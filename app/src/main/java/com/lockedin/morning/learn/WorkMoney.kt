package com.lockedin.morning.learn

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

/** The sums behind the "Money and work" tools. No Android here, so that tests can check them. Guides only, not financial advice. */

/** A money amount with 2 decimals and groups, with no currency sign (the app does not know your currency). */
fun cash(x: Double, locale: Locale = Locale.getDefault()): String = String.format(locale, "%,.2f", if (abs(x) < 0.005) 0.0 else x)

/** Pay converter: before tax. */
object PayRate {
    enum class Per(val label: String) { Hour("Hourly"), Week("Weekly"), Month("Monthly"), Year("Yearly") }
    data class Rates(val hour: Double, val week: Double, val month: Double, val year: Double)

    /** [amount] is the pay for one [per]. A month is a twelfth of a year. null = the hours or weeks are not usable. */
    fun convert(amount: Double, per: Per, hoursPerWeek: Double, weeksPerYear: Double): Rates? {
        if (amount < 0 || hoursPerWeek <= 0 || weeksPerYear <= 0 || hoursPerWeek > 168 || weeksPerYear > 53) return null
        val year = when (per) {
            Per.Hour -> amount * hoursPerWeek * weeksPerYear
            Per.Week -> amount * weeksPerYear
            Per.Month -> amount * 12
            Per.Year -> amount
        }
        return Rates(year / weeksPerYear / hoursPerWeek, year / weeksPerYear, year / 12, year)
    }
}

object OvertimePay {
    val MULTIPLIERS = listOf(1.25, 1.5, 2.0)
    data class Pay(val regular: Double, val overtime: Double) { val total get() = regular + overtime }

    fun pay(rate: Double, regularHours: Double, overtimeHours: Double, multiplier: Double): Pay? {
        if (rate < 0 || regularHours < 0 || overtimeHours < 0 || multiplier < 1.0 || multiplier > 10.0) return null
        return Pay(rate * regularHours, rate * multiplier * overtimeHours)
    }
}

/** Hours worked in one week. A day has up to 3 entries. Saved as text (see [write]). */
object Timesheet {
    const val MAX_ENTRIES = 3
    val BREAKS = listOf(0, 15, 30, 45, 60)
    /** Minutes from midnight. An end that is before the start means the next day. */
    data class Entry(val start: Int, val end: Int, val breakMin: Int)
    /** [week] is the date of the Monday, [days] has 7 lists. [rate] is the text that was typed. */
    data class Sheet(val week: String, val rate: String, val days: List<List<Entry>>)

    fun monday(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    fun empty(monday: LocalDate, rate: String = "") = Sheet(monday.toString(), rate, List(7) { emptyList() })

    fun minutes(e: Entry): Int {
        val span = if (e.end >= e.start) e.end - e.start else e.end + 1440 - e.start
        return (span - e.breakMin).coerceAtLeast(0)
    }
    fun dayMinutes(d: List<Entry>) = d.sumOf { minutes(it) }
    fun weekMinutes(s: Sheet) = s.days.sumOf { dayMinutes(it) }
    fun pay(minutes: Int, rate: Double?): Double? = rate?.takeIf { it >= 0 }?.let { minutes / 60.0 * it }
    fun hm(minutes: Int): String = if (minutes < 60) "$minutes min" else if (minutes % 60 == 0) "${minutes / 60} h" else "${minutes / 60} h ${minutes % 60} min"
    fun clock(m: Int): String = "%02d:%02d".format(m / 60 % 24, m % 60)

    private fun valid(e: Entry) = e.start in 0..1439 && e.end in 0..1439 && e.breakMin in 0..600

    fun add(s: Sheet, day: Int, e: Entry): Sheet {
        if (day !in 0..6 || !valid(e) || s.days[day].size >= MAX_ENTRIES) return s
        return s.copy(days = s.days.mapIndexed { i, l -> if (i == day) l + e else l })
    }
    fun remove(s: Sheet, day: Int, at: Int): Sheet =
        if (day !in 0..6 || at !in s.days[day].indices) s else s.copy(days = s.days.mapIndexed { i, l -> if (i == day) l.filterIndexed { j, _ -> j != at } else l })

    fun write(s: Sheet): String = buildString {
        append("w\t${s.week}\t${s.rate.filter { it.isDigit() || it == '.' || it == ',' }.take(14)}")
        s.days.forEachIndexed { d, l -> l.take(MAX_ENTRIES).forEach { append("\ne\t$d\t${it.start}\t${it.end}\t${it.breakMin}") } }
    }

    /** A sheet of an older week is dropped (the rate stays). */
    fun read(text: String, monday: LocalDate): Sheet {
        val lines = text.lines()
        val head = lines.firstOrNull()?.split("\t")
        if (head == null || head.size < 2 || head[0] != "w") return empty(monday)
        val rate = head.getOrElse(2) { "" }
        if (head[1] != monday.toString()) return empty(monday, rate)
        var s = empty(monday, rate)
        for (l in lines.drop(1)) {
            val p = l.split("\t")
            if (p.size != 5 || p[0] != "e") continue
            val n = p.drop(1).map { it.toIntOrNull() ?: return@map null }
            if (n.any { it == null }) continue
            s = add(s, n[0]!!, Entry(n[1]!!, n[2]!!, n[3]!!))
        }
        return s
    }
}

object StackedDiscount {
    const val MAX_STEPS = 3
    data class Result(val finalPrice: Double, val saved: Double, val effectivePercent: Double)

    /** [percents] are applied one after the other, each on the price that is left. null = no usable price. */
    fun apply(price: Double, percents: List<Double>): Result? {
        if (price <= 0) return null
        var p = price
        for (x in percents.take(MAX_STEPS)) p *= 1 - x.coerceIn(0.0, 100.0) / 100
        return Result(p, price - p, (price - p) / price * 100)
    }
}

/** Exchange rates that you type by hand. There is no network. */
object FxPairs {
    const val MAX = 6
    data class Pair(val from: String, val to: String, val rate: Double)

    fun code(text: String) = text.filter { it.isLetter() }.uppercase().take(5)
    /** [amount] of the first money in the second money. [rate] = how much of the second money 1 of the first is worth. */
    fun forward(amount: Double, rate: Double): Double? = if (rate > 0) amount * rate else null
    fun backward(amount: Double, rate: Double): Double? = if (rate > 0) amount / rate else null

    /** A pair with the same codes gets the new rate. The list keeps its newest [MAX]. */
    fun add(list: List<Pair>, p: Pair): List<Pair> {
        if (p.rate <= 0 || !p.rate.isFinite() || p.from.isBlank() || p.to.isBlank()) return list
        return (list.filterNot { it.from == p.from && it.to == p.to } + p).takeLast(MAX)
    }

    fun write(l: List<Pair>) = l.take(MAX).joinToString("\n") { "${it.from}\t${it.to}\t${shortNumber(it.rate)}" }
    fun read(text: String): List<Pair> = text.lines().mapNotNull { line ->
        val p = line.split("\t")
        val r = p.getOrNull(2)?.let { typedNumber(it) }
        if (p.size == 3 && r != null && r > 0 && code(p[0]).isNotEmpty() && code(p[1]).isNotEmpty()) Pair(code(p[0]), code(p[1]), r) else null
    }.take(MAX)
}

object SubList {
    const val MAX = 40
    const val MAX_NAME = 40
    enum class Cycle(val label: String, val perYear: Double) { Week("Week", 52.0), Month("Month", 12.0), Year("Year", 1.0) }
    data class Sub(val name: String, val price: Double, val cycle: Cycle) {
        val yearly get() = price * cycle.perYear
        val monthly get() = yearly / 12
    }

    fun clean(name: String) = name.replace('\t', ' ').replace('\n', ' ').trim().take(MAX_NAME)
    fun monthly(l: List<Sub>) = l.sumOf { it.monthly }
    fun yearly(l: List<Sub>) = l.sumOf { it.yearly }
    /** Dearest first (by the cost of a month). */
    fun sorted(l: List<Sub>) = l.sortedWith(compareByDescending<Sub> { it.monthly }.thenBy { it.name.lowercase() })

    fun add(l: List<Sub>, s: Sub): List<Sub> {
        val n = clean(s.name)
        return if (n.isEmpty() || s.price <= 0 || !s.price.isFinite() || l.size >= MAX) l else l + s.copy(name = n)
    }

    fun write(l: List<Sub>) = l.take(MAX).joinToString("\n") { "${clean(it.name)}\t${shortNumber(it.price)}\t${it.cycle.ordinal}" }
    fun read(text: String): List<Sub> = text.lines().mapNotNull { line ->
        val p = line.split("\t")
        val price = p.getOrNull(1)?.let { typedNumber(it) }
        val cycle = p.getOrNull(2)?.toIntOrNull()?.let { Cycle.values().getOrNull(it) }
        if (p.size == 3 && price != null && price > 0 && cycle != null && clean(p[0]).isNotEmpty()) Sub(clean(p[0]), price, cycle) else null
    }.take(MAX)
}

object RentShare {
    enum class Mode(val label: String, val weight: String) { Equal("Equal", ""), Room("By room size", "Room size"), Income("By income", "Income") }

    /**
     * The rent in cents for each person. The parts add up to [totalCents] exactly (the biggest remainders get the spare cents).
     * Equal mode, or weights that do not add up to more than 0, share the rent the same for all.
     */
    fun split(totalCents: Long, weights: List<Double>, mode: Mode): List<Long> {
        val n = weights.size
        if (n == 0 || totalCents < 0) return emptyList()
        val w = if (mode == Mode.Equal || weights.any { it < 0 || !it.isFinite() } || weights.sum() <= 0) List(n) { 1.0 } else weights
        val sum = w.sum()
        val exact = w.map { totalCents * it / sum }
        val base = exact.map { it.toLong() }.toMutableList()
        var left = totalCents - base.sum()
        for (i in exact.indices.sortedByDescending { exact[it] - base[it] }) {
            if (left <= 0) break
            base[i] += 1; left--
        }
        return base
    }
}

object NetWorthSum {
    const val MAX = 40
    data class Line(val debt: Boolean, val name: String, val amount: Double)

    fun assets(l: List<Line>) = l.filter { !it.debt }.sumOf { it.amount }
    fun debts(l: List<Line>) = l.filter { it.debt }.sumOf { it.amount }
    fun total(l: List<Line>) = assets(l) - debts(l)

    fun add(l: List<Line>, x: Line): List<Line> {
        val n = SubList.clean(x.name)
        return if (n.isEmpty() || x.amount <= 0 || !x.amount.isFinite() || l.size >= MAX) l else l + x.copy(name = n)
    }

    fun write(l: List<Line>) = l.take(MAX).joinToString("\n") { "${if (it.debt) "D" else "A"}\t${SubList.clean(it.name)}\t${shortNumber(it.amount)}" }
    fun read(text: String): List<Line> = text.lines().mapNotNull { line ->
        val p = line.split("\t")
        val a = p.getOrNull(2)?.let { typedNumber(it) }
        if (p.size == 3 && (p[0] == "A" || p[0] == "D") && a != null && a > 0 && SubList.clean(p[1]).isNotEmpty()) Line(p[0] == "D", SubList.clean(p[1]), a) else null
    }.take(MAX)
}

/** Pay off several debts. A pure simulation, month by month. */
object DebtPayoff {
    const val MAX_DEBTS = 5
    const val MAX_MONTHS = 600
    enum class Method(val label: String) { Snowball("Snowball"), Avalanche("Avalanche") }
    data class Debt(val balance: Double, val yearlyPercent: Double, val minimum: Double)
    /** [finished] is false when the debts are not paid after [MAX_MONTHS] months. [order] = the debts, in the order that they reach 0. */
    data class Result(val months: Int, val interest: Double, val finished: Boolean, val order: List<Int>)

    private const val DONE = 0.005

    fun run(debts: List<Debt>, extra: Double, method: Method): Result {
        val bal = debts.map { it.balance.coerceAtLeast(0.0) }.toDoubleArray()
        val rate = debts.map { it.yearlyPercent.coerceAtLeast(0.0) / 1200 }
        val budget = debts.sumOf { it.minimum.coerceAtLeast(0.0) } + extra.coerceAtLeast(0.0)
        val order = ArrayList<Int>()
        for (i in bal.indices) if (bal[i] < DONE) { bal[i] = 0.0 }
        var interest = 0.0
        var month = 0
        fun open() = bal.indices.filter { bal[it] >= DONE }
        fun closeDone() { for (i in bal.indices) if (bal[i] in 0.0..DONE && i !in order && debts[i].balance >= DONE) { bal[i] = 0.0; order.add(i) } }
        while (open().isNotEmpty() && month < MAX_MONTHS) {
            month++
            for (i in open()) { val x = bal[i] * rate[i]; bal[i] += x; interest += x }
            var left = budget
            for (i in open()) { val p = minOf(debts[i].minimum.coerceAtLeast(0.0), bal[i], left); bal[i] -= p; left -= p }
            val target = when (method) {
                Method.Snowball -> compareBy<Int>({ bal[it] }, { -rate[it] })
                Method.Avalanche -> compareBy<Int>({ -rate[it] }, { bal[it] })
            }
            for (i in open().sortedWith(target)) {
                if (left <= 0) break
                val p = minOf(left, bal[i]); bal[i] -= p; left -= p
            }
            closeDone()
        }
        return Result(month, interest, open().isEmpty(), order)
    }
}

object GoalDate {
    const val MAX_MONTHS = 1200

    /** Months until the savings reach [goal]. Each month the interest comes first, then you add [monthly]. 0 = already there. null = never (in 100 years). */
    fun months(goal: Double, saved: Double, monthly: Double, yearlyPercent: Double): Int? {
        if (goal <= 0 || saved < 0 || monthly < 0) return null
        val i = yearlyPercent.coerceAtLeast(0.0) / 1200
        var bal = saved
        var m = 0
        while (bal < goal) {
            if (m >= MAX_MONTHS) return null
            bal = bal * (1 + i) + monthly
            m++
        }
        return m
    }

    /** The month and the year, [months] months after [from]. */
    fun reach(from: YearMonth, months: Int): YearMonth = from.plusMonths(months.toLong())

    /** The monthly amount that gets you to [goal] in [months] months. 0 = your savings and interest are enough. null = no months. */
    fun monthlyNeeded(goal: Double, saved: Double, yearlyPercent: Double, months: Int): Double? {
        if (months < 1 || goal <= 0 || saved < 0) return null
        val i = yearlyPercent.coerceAtLeast(0.0) / 1200
        val grow = (1 + i).pow(months)
        val need = if (i == 0.0) (goal - saved) / months else (goal - saved * grow) * i / (grow - 1)
        return need.coerceAtLeast(0.0)
    }

    /** Whole months from [from] to [to], at least 0. */
    fun monthsBetween(from: LocalDate, to: LocalDate): Int =
        java.time.temporal.ChronoUnit.MONTHS.between(from.withDayOfMonth(1), to.withDayOfMonth(1)).toInt().coerceAtLeast(0)
}
