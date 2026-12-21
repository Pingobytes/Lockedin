package com.lockedin.morning.learn

import java.util.Random
import kotlin.math.pow
import kotlin.math.roundToInt

/** The logic of the "Loan and savings", "Trip cost", "Screen ruler", "Number systems" and "Text tools" tools. No Android here. */

object Loan {
    class Result(val monthly: Double, val total: Double, val interest: Double)

    /** A loan paid back in equal monthly parts. Null if a number is not valid. A rate of 0 is fine. */
    fun repay(amount: Double, yearlyPct: Double, years: Double): Result? {
        val months = (years * 12).roundToInt()
        if (amount <= 0 || yearlyPct < 0 || months < 1) return null
        val r = yearlyPct / 1200
        val monthly = if (r == 0.0) amount / months else amount * r / (1 - (1 + r).pow(-months))
        val total = monthly * months
        return Result(monthly, total, total - amount)
    }
}

object Savings {
    class Result(val end: Double, val own: Double, val interest: Double)

    /** Interest is added each month. The monthly add goes in at the end of the month. */
    fun grow(start: Double, monthly: Double, yearlyPct: Double, years: Double): Result? {
        val months = (years * 12).roundToInt()
        if (start < 0 || monthly < 0 || yearlyPct < 0 || months < 1 || start + monthly <= 0) return null
        val r = yearlyPct / 1200
        val own = start + monthly * months
        val end = if (r == 0.0) own else start * (1 + r).pow(months) + monthly * ((1 + r).pow(months) - 1) / r
        return Result(end, own, end - own)
    }
}

object TripCost {
    class Result(val litres: Double, val cost: Double, val perPerson: Double)

    fun work(distance: Double, litresPer100: Double, price: Double, people: Int, back: Boolean): Result? {
        if (distance <= 0 || litresPer100 <= 0 || price < 0 || people < 1) return null
        val litres = distance * (if (back) 2 else 1) * litresPer100 / 100
        val cost = litres * price
        return Result(litres, cost, cost / people)
    }
}

object Ruler {
    const val MM_PER_INCH = 25.4f
    /** The size of a bank card in mm. */
    const val CARD_W = 85.6f
    const val CARD_H = 54f

    /** The pixels in [mm] at [dpi]. */
    fun px(mm: Float, dpi: Float) = mm / MM_PER_INCH * dpi

    /** The real dpi of the screen, or the density dpi if the phone gives an odd number. */
    fun dpi(xdpi: Float, densityDpi: Int) = if (xdpi in 80f..900f) xdpi else densityDpi.toFloat()
}

object NumSys {
    val BASES = listOf(2, 8, 10, 16)

    fun baseName(base: Int) = when (base) { 2 -> "binary"; 8 -> "octal"; 10 -> "decimal"; else -> "hex" }

    private fun allowed(base: Int) = when (base) {
        2 -> "0 and 1"; 8 -> "0 to 7"; 10 -> "0 to 9"; else -> "0 to 9 and A to F"
    }

    /** A plain message if [text] is not a number in [base], or null if it is fine. Empty text is fine. */
    fun problem(text: String, base: Int): String? {
        val t = text.trim()
        t.firstOrNull { Character.digit(it, base) < 0 }?.let {
            return "\"$it\" is not a ${baseName(base)} digit. Use ${allowed(base)}."
        }
        if (t.isNotEmpty() && t.toLongOrNull(base) == null) return "That number is too big."
        return null
    }

    /** The value, or null if [text] is empty or not valid. */
    fun parse(text: String, base: Int): Long? = if (problem(text, base) != null) null else text.trim().toLongOrNull(base)

    fun show(value: Long, base: Int): String = java.lang.Long.toString(value, base).uppercase()

    private val ROMAN = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC", 50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")

    /** Roman numerals for 1 to 3999, else null. */
    fun roman(n: Long): String? {
        if (n !in 1..3999) return null
        var left = n.toInt()
        return buildString { for ((v, s) in ROMAN) while (left >= v) { append(s); left -= v } }
    }

    /** The number of a Roman numeral, or null if it is not a correct one. */
    fun fromRoman(text: String): Int? {
        val t = text.trim().uppercase()
        if (t.isEmpty()) return null
        var i = 0
        var sum = 0
        for ((v, s) in ROMAN) while (t.startsWith(s, i)) { sum += v; i += s.length }
        return if (i == t.length && roman(sum.toLong()) == t) sum else null
    }
}

object TextStats {
    fun words(text: String) = text.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }

    fun characters(text: String) = text.length

    /** A sentence ends with . ! or ?. Text with words but no end mark counts as one sentence. */
    fun sentences(text: String): Int {
        val marks = Regex("[^.!?]*[.!?]+").findAll(text).count { m -> m.value.any(Char::isLetterOrDigit) }
        val rest = text.substringAfterLast('.').substringAfterLast('!').substringAfterLast('?')
        return marks + if (rest.any(Char::isLetterOrDigit)) 1 else 0
    }

    const val WPM = 200

    /** Reading time in seconds at 200 words a minute. */
    fun readingSeconds(text: String) = (words(text) * 60.0 / WPM).roundToInt()

    fun readingLabel(seconds: Int) = when {
        seconds < 1 -> "0 sec"
        seconds < 60 -> "$seconds sec"
        else -> "${seconds / 60} min ${seconds % 60} sec"
    }

    fun upper(text: String) = text.uppercase()
    fun lower(text: String) = text.lowercase()

    /** Each word starts with a capital letter. Spaces and new lines stay as they are. */
    fun title(text: String): String {
        val out = StringBuilder()
        var start = true
        for (c in text.lowercase()) {
            out.append(if (start && c.isLetter()) c.uppercaseChar() else c)
            start = c.isWhitespace() || c == '-' || c == '(' || c == '"'
        }
        return out.toString()
    }

    /** The first letter of each sentence is a capital letter. The rest is lower case. */
    fun sentence(text: String): String {
        val out = StringBuilder()
        var start = true
        for (c in text.lowercase()) {
            if (start && c.isLetter()) { out.append(c.uppercaseChar()); start = false } else out.append(c)
            if (c == '.' || c == '!' || c == '?' || c == '\n') start = true
        }
        return out.toString()
    }

    fun singleSpaces(text: String) = text.replace(Regex("[ \t]{2,}"), " ").lines().joinToString("\n") { it.trimEnd() }

    fun sortLines(text: String) = text.lines().sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it }).joinToString("\n")
}

/** Shuffles without repeats. */
object Shuffle {
    /** A random order of 0 until [n]. The first one is not [notFirst], so a new round does not start with the old last. */
    fun order(n: Int, random: Random, notFirst: Int = -1): List<Int> {
        val l = (0 until n).toMutableList()
        for (i in l.lastIndex downTo 1) { val j = random.nextInt(i + 1); val t = l[i]; l[i] = l[j]; l[j] = t }
        if (n > 1 && l[0] == notFirst) { val t = l[0]; l[0] = l[1]; l[1] = t }
        return l
    }
}
