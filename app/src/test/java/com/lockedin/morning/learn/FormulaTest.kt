package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class FormulaTest {
    private fun eq(want: String, sum: String, degrees: Boolean = false, ans: Double = 0.0) =
        assertEquals(sum, want, Formula.format(Formula.evaluate(sum, degrees, ans)))

    private fun bad(want: String, sum: String, degrees: Boolean = false) {
        val got = try { Formula.evaluate(sum, degrees); "no error" } catch (x: Formula.Bad) { x.message }
        assertEquals(sum, want, got)
    }

    private fun f(text: String): (Double) -> Double = Formula.compile(text)::at

    private fun near(want: List<Double>, got: List<Double>) {
        assertEquals("$got", want.size, got.size)
        want.indices.forEach { assertEquals(want[it], got[it], 1e-6) }
    }

    @Test fun sumsAndPrecedence() {
        eq("14", "2+3*4")
        eq("20", "(2+3)*4")
        eq("512", "2^3^2")
        eq("-4", "-2^2")
        eq("4", "(-2)^2")
        eq("0.5", "2^-1")
        eq("2", "8/2/2")
        eq("-4", "1-2-3")
        eq("1500", "1.5e3")
        eq("0.0015", "1.5e-3")
        eq("0.3", "0.1+0.2")
        eq("0", "1-0.9-0.1")
        eq("6", "2×3")
        eq("3", "9÷3")
        eq("-1", "2−3")
        eq("7", "ans+2", ans = 5.0)
    }

    @Test fun implicitMultiplication() {
        eq("21", "3(4+3)")
        eq("12", "(1+2)(2+2)")
        eq("6.283185307", "2pi")
        eq("6.283185307", "2π")
        eq("8.154845485", "3e")
        eq("6", "2√9")
        eq("10", "2ans", ans = 5.0)
        assertEquals(6.0, Formula.compile("2x").at(3.0), 0.0)
        assertEquals(12.0, Formula.compile("3(x+1)").at(3.0), 0.0)
        assertEquals(18.0, Formula.compile("2x^2").at(3.0), 0.0)
        assertEquals(PI * kotlin.math.sin(PI), Formula.compile("xsin(x)").at(PI), 1e-12)
    }

    @Test fun functions() {
        eq("4", "√16")
        eq("5", "√(16+9)")
        eq("3", "cbrt(27)")
        eq("120", "5!")
        eq("1", "0!")
        eq("0.5", "50%")
        eq("10", "200×5%")
        eq("3", "log(1000)")
        eq("1", "ln(e)")
        eq("2", "floor(2.9)")
        eq("3", "ceil(2.1)")
        eq("-3", "round(-2.5)")
        eq("1", "min(3,1,2)")
        eq("3", "max(3,1,2)")
        eq("7", "abs(-7)")
    }

    @Test fun degreesAndRadians() {
        eq("0.5", "sin(30)", degrees = true)
        eq("0", "cos(90)", degrees = true)
        eq("0", "sin(180)", degrees = true)
        eq("45", "atan(1)", degrees = true)
        eq("0", "sin(pi)")
        eq("1", "sin(pi/2)")
        bad("Not a real number", "tan(90)", degrees = true)
    }

    @Test fun errorsInWords() {
        bad("A bracket is missing", "2*(3+4")
        bad("A bracket is missing", "3+4)")
        bad("A bracket is missing after sin", "sin 3")
        bad("Do not know: foo", "2+foo")
        bad("Do not know: x", "2x")
        bad("You cannot divide by zero", "1/0")
        bad("You cannot divide by zero", "1/(2-2)")
        bad("You cannot divide by zero", "0^-1")
        bad("Not a real number", "√(-1)")
        bad("Not a real number", "ln(0)")
        bad("Not a real number", "asin(2)")
        bad("Not a real number", "2.5!")
        bad("The number is too big", "171!")
        bad("Something is missing at the end", "2+")
        bad("Type a sum first", "   ")
        bad("This is not a number: 1.2.3", "1.2.3")
        bad("Something is missing before \"3\"", "2 3")
        bad("This is too long", "-".repeat(150) + "1")
    }

    @Test fun numberFormat() {
        assertEquals("0", Formula.format(-0.0))
        assertEquals("0.3333333333", Formula.format(1.0 / 3))
        assertEquals("120000000", Formula.format(1.2e8))
        assertEquals("1.2 × 10^12", Formula.format(1.2e12))
        assertEquals("-2.5 × 10^-8", Formula.format(-2.5e-8))
        assertEquals("1 × 10^10", Formula.format(9999999999.9999))
        // What the screen shows can be typed again.
        assertEquals(1.2e12, Formula.evaluate("1.2 × 10^12"), 1.0)
    }

    @Test fun zeros() {
        near(listOf(-kotlin.math.sqrt(2.0), kotlin.math.sqrt(2.0)), Formula.zeros(f("x^2-2"), -10.0, 10.0))
        near(listOf(-2 * PI, -PI, 0.0, PI, 2 * PI), Formula.zeros(f("sin(x)"), -7.0, 7.0))
        assertEquals(6, Formula.zeros(f("sin(x)"), -50.0, 50.0).size)
        near(emptyList(), Formula.zeros(f("1/x"), -10.0, 10.0))
        near(emptyList(), Formula.zeros(f("1/x"), -9.7, 10.0))
        near(listOf(1.0), Formula.zeros(f("(x-1)^2"), -10.0, 10.0))
        near(listOf(1.0), Formula.zeros(f("(x-1)^2"), -9.3, 10.1))
        near(emptyList(), Formula.zeros(f("x^2+0.001"), -10.0, 10.0))
        near(emptyList(), Formula.zeros(f("0"), -10.0, 10.0))
    }

    @Test fun turningPoints() {
        near(listOf(-1.0), Formula.turns(f("x^3-3x"), -10.0, 10.0, true))
        near(listOf(1.0), Formula.turns(f("x^3-3x"), -10.0, 10.0, false))
        near(listOf(0.0), Formula.turns(f("x^2"), -10.0, 10.0, false))
        near(emptyList(), Formula.turns(f("x^2"), -10.0, 10.0, true))
        near(emptyList(), Formula.turns(f("1/x^2"), -9.7, 10.0, true))
        near(emptyList(), Formula.turns(f("floor(x)"), -5.0, 5.0, true))
    }

    @Test fun crossings() {
        near(listOf(-1.0, 2.0), Formula.crossings(f("x^2"), f("x+2"), -10.0, 10.0))
        near(emptyList(), Formula.crossings(f("x"), f("x+1"), -10.0, 10.0))
        near(emptyList(), Formula.crossings(f("x"), f("x"), -10.0, 10.0))
    }

    @Test fun niceSteps() {
        assertEquals(5.0, Formula.niceStep(20.0), 1e-12)
        assertEquals(2.0, Formula.niceStep(12.0), 1e-12)
        assertEquals(1.0, Formula.niceStep(6.0), 1e-12)
        assertEquals(0.002, Formula.niceStep(0.01), 1e-15)
        assertEquals(200000.0, Formula.niceStep(1e6), 1e-6)
    }

    @Test fun jumpsOnlyAtBreaks() {
        fun jump(text: String, a: Double, b: Double) = f(text).let { Formula.jumps(it, a, it(a), b, it(b)) }
        assertTrue(jump("1/x", -0.01, 0.013))
        assertTrue(jump("tan(x)", 1.55, 1.59))
        assertTrue(jump("floor(x)", 0.99, 1.01))
        assertFalse(jump("50x", 1.0, 1.1))
        assertFalse(jump("x^3", 3.0, 3.1))
    }

    @Test fun savedData() {
        val list = listOf(Formula.Past("1+1", 2.0), Formula.Past("2^10", 1024.0))
        assertEquals(list, Formula.history(Formula.historyJson(list)))
        assertEquals(Formula.MAX_HISTORY, Formula.history(Formula.historyJson(List(40) { list[0] })).size)
        assertTrue(Formula.history("{broken").isEmpty())
        assertTrue(Formula.history("[1,{\"e\":\"\"},null]").isEmpty())
        assertEquals(listOf("x", "", "x^2"), Formula.graphs(Formula.graphsText(listOf("x", "", "x^2"))))
        assertEquals(Formula.MAX_GRAPHS, Formula.graphs("a\nb\nc\nd\ne\nf").size)
    }
}
