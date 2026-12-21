package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class ExtraMathTest {
    @Test fun loanWithNoInterestIsEvenParts() {
        val r = Loan.repay(12000.0, 0.0, 1.0)!!
        assertEquals(1000.0, r.monthly, 1e-9)
        assertEquals(12000.0, r.total, 1e-9)
        assertEquals(0.0, r.interest, 1e-9)
    }

    @Test fun loanKnownValue() {
        // 200,000 at 6% for 30 years: 1199.10 a month.
        val r = Loan.repay(200000.0, 6.0, 30.0)!!
        assertEquals(1199.10, r.monthly, 0.01)
        assertEquals(r.monthly * 360, r.total, 1e-6)
        assertEquals(231676.38, r.interest, 1.0)
        assertNull(Loan.repay(0.0, 5.0, 3.0))
        assertNull(Loan.repay(1000.0, 5.0, 0.0))
        assertNull(Loan.repay(1000.0, -1.0, 2.0))
    }

    @Test fun savingsGrow() {
        val none = Savings.grow(1000.0, 100.0, 0.0, 2.0)!!
        assertEquals(3400.0, none.end, 1e-9)
        assertEquals(3400.0, none.own, 1e-9)
        assertEquals(0.0, none.interest, 1e-9)
        // 1000 start at 12% for 1 year, no adds: 1000 * 1.01^12.
        assertEquals(1126.83, Savings.grow(1000.0, 0.0, 12.0, 1.0)!!.end, 0.01)
        val s = Savings.grow(0.0, 100.0, 6.0, 10.0)!!
        assertEquals(12000.0, s.own, 1e-9)
        assertEquals(16387.93, s.end, 0.01)
        assertEquals(s.end - s.own, s.interest, 1e-9)
        assertNull(Savings.grow(0.0, 0.0, 5.0, 5.0))
    }

    @Test fun tripCost() {
        val r = TripCost.work(200.0, 6.0, 1.5, 4, false)!!
        assertEquals(12.0, r.litres, 1e-9)
        assertEquals(18.0, r.cost, 1e-9)
        assertEquals(4.5, r.perPerson, 1e-9)
        val back = TripCost.work(200.0, 6.0, 1.5, 4, true)!!
        assertEquals(36.0, back.cost, 1e-9)
        assertEquals(9.0, back.perPerson, 1e-9)
        assertNull(TripCost.work(0.0, 6.0, 1.5, 1, false))
        assertNull(TripCost.work(10.0, 6.0, 1.5, 0, false))
    }

    @Test fun rulerSizes() {
        assertEquals(160f, Ruler.px(25.4f, 160f), 1e-3f)
        assertEquals(420f, Ruler.dpi(420f, 480), 0f)
        assertEquals(480f, Ruler.dpi(0f, 480), 0f)
    }

    @Test fun basesRoundTrip() {
        for (base in NumSys.BASES) for (n in listOf(0L, 1L, 7L, 10L, 255L, 4095L, 123456789L, Long.MAX_VALUE)) {
            assertEquals(n, NumSys.parse(NumSys.show(n, base), base))
        }
        assertEquals("11111111", NumSys.show(255, 2))
        assertEquals("FF", NumSys.show(255, 16))
        assertEquals("377", NumSys.show(255, 8))
        assertEquals(255L, NumSys.parse("ff", 16))
    }

    @Test fun badDigitsAreRejected() {
        assertNull(NumSys.problem("", 2))
        assertNull(NumSys.problem("1011", 2))
        assertTrue(NumSys.problem("102", 2)!!.contains("0 and 1"))
        assertTrue(NumSys.problem("8", 8)!!.contains("0 to 7"))
        assertTrue(NumSys.problem("12a", 10)!!.contains("0 to 9"))
        assertNotNull(NumSys.problem("-5", 10))
        assertNotNull(NumSys.problem("FFFFFFFFFFFFFFFF", 16))
        assertNull(NumSys.parse("12a", 10))
    }

    @Test fun romanNumerals() {
        val known = mapOf(1 to "I", 4 to "IV", 9 to "IX", 14 to "XIV", 40 to "XL", 90 to "XC", 400 to "CD", 1994 to "MCMXCIV", 3999 to "MMMCMXCIX")
        for ((n, s) in known) { assertEquals(s, NumSys.roman(n.toLong())); assertEquals(n, NumSys.fromRoman(s)) }
        assertNull(NumSys.roman(0))
        assertNull(NumSys.roman(4000))
        for (n in 1..3999) assertEquals(n, NumSys.fromRoman(NumSys.roman(n.toLong())!!))
        assertNull(NumSys.fromRoman("IIII"))
    }

    @Test fun textCounts() {
        val t = "Hello world. How are you? Fine!"
        assertEquals(6, TextStats.words(t))
        assertEquals(t.length, TextStats.characters(t))
        assertEquals(3, TextStats.sentences(t))
        assertEquals(1, TextStats.sentences("no end mark"))
        assertEquals(0, TextStats.sentences("  ... "))
        assertEquals(0, TextStats.words("   \n "))
        assertEquals(2, TextStats.sentences("One. Two"))
        // 200 words are one minute.
        assertEquals(60, TextStats.readingSeconds(List(200) { "word" }.joinToString(" ")))
        assertEquals("1 min 30 sec", TextStats.readingLabel(90))
        assertEquals("12 sec", TextStats.readingLabel(12))
    }

    @Test fun textChanges() {
        assertEquals("HELLO", TextStats.upper("Hello"))
        assertEquals("hello", TextStats.lower("HeLLo"))
        assertEquals("The Quick Brown Fox\nJumps", TextStats.title("the QUICK brown fox\njumps"))
        assertEquals("Hello there. How are you? Fine.", TextStats.sentence("HELLO THERE. how are you? fine."))
        assertEquals("a b c\nd e", TextStats.singleSpaces("a  b   c  \nd \t e"))
        assertEquals("apple\nBanana\ncherry", TextStats.sortLines("cherry\nBanana\napple"))
    }

    @Test fun shuffleHasNoRepeats() {
        val r = Random(3)
        repeat(50) {
            val o = Shuffle.order(63, r)
            assertEquals((0 until 63).toList(), o.sorted())
        }
        repeat(50) { assertTrue(Shuffle.order(5, r, notFirst = 2)[0] != 2) }
        assertEquals(listOf(0), Shuffle.order(1, r, 0))
    }
}
