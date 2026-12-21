package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import kotlin.math.PI
import kotlin.math.sqrt

class StudyToolsTest {
    private fun near(a: Double, b: Double) = assertEquals(a, b, 1e-9)

    // ----- helpers
    @Test fun studyNumTrimsAndHidesMinusZero() {
        assertEquals("1.5", studyNum(1.5)); assertEquals("0", studyNum(-0.00001)); assertEquals("2", studyNum(2.0)); assertEquals("3.1416", studyNum(3.14159265))
        assertEquals("-2.5", studyNum(-2.5)); assertEquals("", studyNum(Double.NaN))
    }

    @Test fun cellsRoundTrip() {
        val rows = listOf(listOf("Test 1", "20", "80"), listOf("", "", "5"))
        assertEquals(rows, Cells.decode(Cells.encode(rows), 3))
        assertEquals(3, Cells.decode("", 3, 3).size)
        assertEquals(listOf("a b", "", ""), Cells.decode(Cells.encode(listOf(listOf("a\tb", "", ""))), 3)[0])
    }

    // ----- grade
    @Test fun gradeCurrentAndNeeded() {
        val items = listOf(GradeCalc.Item(20.0, 80.0), GradeCalc.Item(30.0, 70.0))
        near(37.0, GradeCalc.earned(items)); near(74.0, GradeCalc.current(items)!!)
        near(66.0, GradeCalc.needed(items, 50.0, 70.0)!!)
        assertTrue(GradeCalc.needed(items, 50.0, 100.0)!! > 100.0)
        assertTrue(GradeCalc.needed(items, 50.0, 30.0)!! < 0.0)
        assertNull(GradeCalc.needed(items, 0.0, 70.0)); assertNull(GradeCalc.current(emptyList()))
    }

    // ----- GPA
    @Test fun gpaScale() {
        val expect = mapOf("A+" to 4.0, "A" to 4.0, "A-" to 3.7, "B+" to 3.3, "B" to 3.0, "B-" to 2.7, "C+" to 2.3, "C" to 2.0, "C-" to 1.7, "D+" to 1.3, "D" to 1.0, "F" to 0.0)
        assertEquals(expect.keys.toList(), GpaCalc.LETTERS)
        for ((l, p) in expect) near(p, GpaCalc.points(l)!!)
        assertNull(GpaCalc.points("Z"))
    }

    @Test fun gpaIsCreditWeighted() {
        near(2.78, GpaCalc.gpa(listOf(3.0 to "A", 3.0 to "B", 4.0 to "C-"))!!)
        near(4.0, GpaCalc.gpa(listOf(2.0 to "A+", 0.0 to "F"))!!)
        assertNull(GpaCalc.gpa(emptyList())); assertNull(GpaCalc.gpa(listOf(0.0 to "A")))
    }

    // ----- quadratic
    @Test fun quadTwoRoots() {
        val r = Quadratic.solve(1.0, -3.0, 2.0)!!
        assertEquals(Quadratic.Kind.TWO, r.kind); near(1.0, r.x1); near(2.0, r.x2); near(1.0, r.disc); near(1.5, r.vx); near(-0.25, r.vy)
        val n = Quadratic.solve(-1.0, 0.0, 4.0)!!
        near(-2.0, n.x1); near(2.0, n.x2); near(0.0, n.vx); near(4.0, n.vy)
    }

    @Test fun quadOneRoot() {
        val r = Quadratic.solve(1.0, 2.0, 1.0)!!
        assertEquals(Quadratic.Kind.ONE, r.kind); near(-1.0, r.x1); near(-1.0, r.x2)
    }

    @Test fun quadComplexRoots() {
        val r = Quadratic.solve(1.0, 0.0, 1.0)!!
        assertEquals(Quadratic.Kind.COMPLEX, r.kind); assertEquals("0 + 1i" to "0 − 1i", Quadratic.complexText(r))
        val q = Quadratic.solve(2.0, 4.0, 10.0)!!
        assertEquals("-1 + 2i" to "-1 − 2i", Quadratic.complexText(q))
    }

    @Test fun quadRootsCheckOut() {
        for ((a, b, c) in listOf(Triple(2.0, -7.0, 3.0), Triple(1.0, 1e-4, -1.0), Triple(-3.0, 5.0, 2.0), Triple(1.0, 0.0, -9.0))) {
            val r = Quadratic.solve(a, b, c)!!
            for (x in listOf(r.x1, r.x2)) assertEquals(0.0, a * x * x + b * x + c, 1e-9)
        }
    }

    @Test fun quadAZeroHasNoSolution() {
        assertNull(Quadratic.solve(0.0, 2.0, 4.0))
        near(-2.0, Quadratic.line(2.0, 4.0)!!); assertNull(Quadratic.line(0.0, 4.0))
    }

    // ----- fractions
    private fun f(w: String, t: String, b: String) = Fractions.parse(w, t, b)!!

    @Test fun fractionOperations() {
        val half = f("", "1", "2"); val third = f("", "1", "3")
        assertEquals("5/6", Fractions.text(Fractions.add(half, third)))
        assertEquals("1/6", Fractions.text(Fractions.sub(half, third)))
        assertEquals("1/6", Fractions.text(Fractions.mul(half, third)))
        assertEquals("3/2", Fractions.text(Fractions.div(half, third)!!))
        assertEquals("-1/4", Fractions.text(Fractions.sub(half, f("", "3", "4"))))
        assertEquals("1/2", Fractions.text(Fractions.mul(f("", "2", "3"), f("", "3", "4"))))
        assertEquals("1", Fractions.text(Fractions.add(half, half)))
        assertNull(Fractions.div(half, f("", "0", "5")))
    }

    @Test fun fractionParseAndMixed() {
        assertEquals("7/3", Fractions.text(f("2", "1", "3")))
        assertEquals("2 1/3", Fractions.mixed(f("2", "1", "3")))
        assertEquals("-1 1/2", Fractions.mixed(f("-1", "1", "2")))
        assertEquals("-3/2", Fractions.text(f("-1", "1", "2")))
        assertEquals("2", Fractions.mixed(f("", "6", "3")))
        assertEquals("3", Fractions.mixed(f("3", "", "")))
        assertEquals("1/2", Fractions.mixed(f("", "2", "4")))
        assertEquals("-1/2", Fractions.mixed(f("", "-2", "4")))
        assertNull(Fractions.parse("1", "1", "0")); assertNull(Fractions.parse("x", "1", "2"))
    }

    @Test fun fractionDecimal() {
        assertEquals("0.25", Fractions.decimal(f("", "1", "4"))); assertEquals("2.5", Fractions.decimal(f("", "5", "2")))
        assertEquals("≈ 0.333333", Fractions.decimal(f("", "1", "3"))); assertEquals("≈ 2.333333", Fractions.decimal(f("2", "1", "3")))
        assertEquals("0", Fractions.decimal(f("", "0", "3"))); assertEquals("-0.5", Fractions.decimal(f("", "-1", "2")))
    }

    // ----- primes
    @Test fun primeFactors() {
        val f = PrimeMath.factor(360)
        assertEquals(listOf(2L to 3, 3L to 2, 5L to 1), f)
        assertEquals("2^3 × 3^2 × 5", PrimeMath.factorText(f)); assertEquals(24L, PrimeMath.divisorCount(f))
        assertTrue(PrimeMath.isPrime(97)); assertTrue(PrimeMath.isPrime(2)); assertTrue(PrimeMath.isPrime(1_000_000_007))
        assertTrue(!PrimeMath.isPrime(1)); assertTrue(!PrimeMath.isPrime(91))
        assertEquals(listOf(2L to 12, 5L to 12), PrimeMath.factor(PrimeMath.MAX))
        assertEquals(listOf(999983L to 1, 1000003L to 1), PrimeMath.factor(999983L * 1000003L))
        assertTrue(PrimeMath.factor(1).isEmpty()); assertTrue(PrimeMath.factor(PrimeMath.MAX + 1).isEmpty())
    }

    @Test fun factorsMultiplyBack() {
        for (n in listOf(2L, 12L, 1001L, 65536L, 600851475143L, 999999999999L)) {
            val back = PrimeMath.factor(n).fold(1L) { acc, (p, e) -> var x = acc; repeat(e) { x *= p }; x }
            assertEquals(n, back)
        }
    }

    @Test fun gcdAndLcm() {
        assertEquals(6L, PrimeMath.gcd(12, 18)); assertEquals(BigInteger.valueOf(36), PrimeMath.lcm(12, 18))
        assertEquals(1L, PrimeMath.gcd(17, 5))
        assertEquals(BigInteger("999999999999000000000000"), PrimeMath.lcm(999_999_999_999L, PrimeMath.MAX))
    }

    // ----- shapes
    private fun calc(s: Shapes.Shape, vararg v: Double?) = Shapes.compute(s, v.toList()).associate { it.label to it.value }

    @Test fun shapeFormulas() {
        near(PI, calc(Shapes.Shape.Circle, 1.0)["Area"]!!); near(2 * PI, calc(Shapes.Shape.Circle, 1.0)["Circumference"]!!)
        val r = calc(Shapes.Shape.Rectangle, 3.0, 4.0)
        near(12.0, r["Area"]!!); near(14.0, r["Perimeter"]!!); near(5.0, r["Diagonal"]!!)
        near(12.0, calc(Shapes.Shape.Triangle, 6.0, 4.0, 5.0, 5.0)["Area"]!!); near(16.0, calc(Shapes.Shape.Triangle, 6.0, 4.0, 5.0, 5.0)["Perimeter"]!!)
        val t = calc(Shapes.Shape.Trapezoid, 3.0, 5.0, 4.0, 2.0, 2.0)
        near(16.0, t["Area"]!!); near(12.0, t["Perimeter"]!!)
        near(36 * PI, calc(Shapes.Shape.Sphere, 3.0)["Volume"]!!); near(36 * PI, calc(Shapes.Shape.Sphere, 3.0)["Surface area"]!!)
        val cy = calc(Shapes.Shape.Cylinder, 2.0, 5.0)
        near(20 * PI, cy["Volume"]!!); near(20 * PI, cy["Side area"]!!); near(28 * PI, cy["Surface area"]!!)
        val co = calc(Shapes.Shape.Cone, 3.0, 4.0)
        near(5.0, co["Slant height"]!!); near(12 * PI, co["Volume"]!!); near(24 * PI, co["Surface area"]!!)
        val cu = calc(Shapes.Shape.Cube, 2.0)
        near(24.0, cu["Surface area"]!!); near(8.0, cu["Volume"]!!); near(24.0, cu["Sum of the edges"]!!); near(2 * sqrt(3.0), cu["Space diagonal"]!!)
    }

    @Test fun shapeLinesNeedTheirSizes() {
        assertEquals(setOf("Area"), calc(Shapes.Shape.Triangle, 6.0, 4.0, null, null).keys)
        assertTrue(calc(Shapes.Shape.Circle, 0.0).isEmpty()); assertTrue(calc(Shapes.Shape.Circle, -1.0).isEmpty())
        assertTrue(calc(Shapes.Shape.Rectangle, 3.0, null).isEmpty()); assertTrue(calc(Shapes.Shape.Cone).isEmpty())
        for (s in Shapes.Shape.values()) assertTrue(s.title, calc(s, *Array(s.sizes.size) { 2.0 }).isNotEmpty() && s.sizes.size <= 5)
        assertEquals(8, Shapes.Shape.values().size)
    }

    // ----- citation
    private val src = Cite.Source("Jane Smith", "2024", "Study tips", "Learning Hub", "https://example.com/tips", "5 March 2026")

    @Test fun apaFormat() {
        assertEquals("Smith, J. (2024). Study tips. Learning Hub. https://example.com/tips", Cite.apa(src))
        assertEquals("Smith, J. A. (2024). Study tips. https://example.com/tips", Cite.apa(src.copy(author = "Jane A. Smith", site = "")))
        assertEquals("Smith, J.-P. (2024). Study tips. https://example.com/tips", Cite.apa(src.copy(author = "Jean-Pierre Smith", site = "")))
        assertEquals("Smith, J. (n.d.). Study tips. https://example.com/tips", Cite.apa(src.copy(year = "", site = "")))
        assertEquals("Study tips. (2024). Learning Hub. https://example.com/tips", Cite.apa(src.copy(author = "")))
        assertEquals("World Health Organization. (2024). Study tips. https://example.com/tips",
            Cite.apa(src.copy(author = "World Health Organization", group = true, site = "World Health Organization")))
        assertEquals("Smith, J. (2024). Study tips? Learning Hub. https://example.com/tips", Cite.apa(src.copy(title = "Study tips?")))
    }

    @Test fun mlaFormat() {
        assertEquals("Smith, Jane. “Study tips.” Learning Hub, 2024, https://example.com/tips. Accessed 5 March 2026.", Cite.mla(src))
        assertEquals("Smith, Jane A. “Study tips.” https://example.com/tips.", Cite.mla(src.copy(author = "Jane A. Smith", site = "", year = "", read = "")))
        assertEquals("“Study tips.” Learning Hub, 2024.", Cite.mla(src.copy(author = "", url = "", read = "")))
        assertEquals("Smith, Jane. “Study tips.”", Cite.mla(src.copy(site = "", year = "", url = "", read = "")))
        assertEquals("Smith, Jane. “Study tips.” Learning Hub.", Cite.mla(src.copy(year = "", url = "", read = "")))
    }

    @Test fun authorNames() {
        assertEquals("Smith, J.", Cite.apaAuthor("Smith, Jane")); assertEquals("Smith, Jane.", Cite.mlaAuthor("Jane Smith"))
        assertEquals("Smith, J., & Lee, K.", Cite.apaAuthor("Smith, J., & Lee, K.")); assertEquals("Madonna.", Cite.apaAuthor("Madonna"))
        assertEquals("", Cite.apaAuthor("  "))
    }

    // ----- writing goal
    @Test fun perDayRoundsUp() {
        assertEquals(80, WordGoal.perDay(1000, 200, 10)); assertEquals(82, WordGoal.perDay(1000, 350, 8))
        assertEquals(800, WordGoal.perDay(1000, 200, 0)); assertEquals(800, WordGoal.perDay(1000, 200, 1)); assertEquals(0, WordGoal.perDay(1000, 1200, 3))
    }

    @Test fun goalTracking() {
        val g = WordGoal.Goal(1000, 10, 100, 200, mapOf(100L to 50, 101L to 100))
        assertEquals(350, WordGoal.written(g)); assertEquals(650, WordGoal.remaining(g))
        assertEquals(8, WordGoal.daysLeft(g, 102)); assertEquals(10, WordGoal.daysLeft(g, 100)); assertEquals(1, WordGoal.daysLeft(g, 109)); assertEquals(0, WordGoal.daysLeft(g, 110))
        assertEquals(350, WordGoal.writtenBefore(g, 102)); assertEquals(82, WordGoal.todayTarget(g, 102))
        assertEquals(80, WordGoal.todayTarget(g.copy(counts = emptyMap()), 100))
        assertEquals(100, WordGoal.todayCount(g, 101)); assertEquals(0, WordGoal.todayCount(g, 105))
        val h = WordGoal.withToday(g, 102, 40)
        assertEquals(390, WordGoal.written(h)); assertEquals(82, WordGoal.todayTarget(h, 102))
    }

    @Test fun goalEncoding() {
        val g = WordGoal.Goal(5000, 30, 20000, 120, mapOf(20000L to 300, 20001L to 0))
        assertEquals(g, WordGoal.decode(WordGoal.encode(g)))
        assertEquals(WordGoal.Goal(900, 5, 7, 0, emptyMap()), WordGoal.decode(WordGoal.encode(WordGoal.Goal(900, 5, 7, 0, emptyMap()))))
        assertNull(WordGoal.decode("")); assertNull(WordGoal.decode("junk"))
        val many = WordGoal.Goal(10, 400, 0, 0, (0L until 500L).associateWith { 1 })
        assertEquals(WordGoal.MAX_DAYS, WordGoal.decode(WordGoal.encode(many))!!.counts.size)
        assertNotNull(WordGoal.decode("10|3|5|0|"))
    }

    // ----- study words
    @Test fun vocabListIsGood() {
        val all = Vocab.ALL
        assertTrue("${all.size} words", all.size >= 80)
        assertEquals(all.size, all.map { it.word }.toSet().size)
        val old = WordList.ALL.map { it.word.lowercase() }.toSet()
        for (w in all) {
            assertTrue(w.word, w.word.all { it.isLetter() && it.isLowerCase() })
            assertTrue(w.word, w.word.lowercase() !in old)
            assertTrue(w.word, w.meaning.length in 8..110); assertTrue(w.word, w.example.length in 15..130)
            assertTrue("${w.word}: ${w.example}", w.example.lowercase().contains(w.word.take(5).lowercase().take(minOf(5, w.word.length))))
        }
        assertEquals(40, Vocab.MAX_FAVS); assertNotNull(Vocab.find(all[0].word)); assertNull(Vocab.find("zzz"))
    }

    // ----- periodic table
    @Test fun elementsAreComplete() {
        val all = Elements.ALL
        assertEquals(118, all.size)
        assertEquals((1..118).toList(), all.map { it.number })
        assertEquals(118, all.map { it.symbol }.toSet().size); assertEquals(118, all.map { it.name }.toSet().size)
        for (e in all) {
            assertTrue(e.symbol, e.symbol.length in 1..2 && e.symbol[0].isUpperCase() && e.symbol.drop(1).all { it.isLowerCase() })
            assertTrue(e.name, e.name.isNotBlank() && e.name[0].isUpperCase())
            assertTrue(e.group, e.group in Elements.GROUPS)
            e.mass?.let { m -> assertNotNull(m.toDoubleOrNull()); assertTrue(m, (m.substringAfter('.', "")).length <= 3) }
        }
    }

    @Test fun elementFacts() {
        val by = Elements.ALL.associateBy { it.symbol }
        assertEquals(1, by["H"]!!.number); assertEquals(26, by["Fe"]!!.number); assertEquals("Iron", by["Fe"]!!.name); assertEquals("55.845", by["Fe"]!!.mass)
        assertEquals("Gold", by["Au"]!!.name); assertEquals(79, by["Au"]!!.number); assertEquals(82, by["Pb"]!!.number); assertEquals(92, by["U"]!!.number)
        assertEquals("Oganesson", Elements.ALL.last().name); assertEquals(118, by["Og"]!!.number); assertEquals(11, by["Na"]!!.number); assertEquals(47, by["Ag"]!!.number)
        assertEquals(50, by["Sn"]!!.number); assertEquals(74, by["W"]!!.number); assertEquals(80, by["Hg"]!!.number); assertEquals(19, by["K"]!!.number)
        assertNull(by["Tc"]!!.mass); assertNull(by["Og"]!!.mass); assertEquals("12.011", by["C"]!!.mass); assertEquals("15.999", by["O"]!!.mass)
        assertEquals("Noble gas", by["He"]!!.group); assertEquals("Alkali metal", by["Li"]!!.group); assertEquals("Halogen", by["Cl"]!!.group)
        assertEquals("Alkaline earth metal", by["Ca"]!!.group); assertEquals("Metalloid", by["Si"]!!.group); assertEquals("Nonmetal", by["H"]!!.group)
        assertEquals("Transition metal", by["Fe"]!!.group); assertEquals("Lanthanide", by["Nd"]!!.group); assertEquals("Actinide", by["U"]!!.group)
        assertEquals("Post-transition metal", by["Al"]!!.group)
    }

    @Test fun elementGroupsHaveTheRightSize() {
        val n = Elements.ALL.groupingBy { it.group }.eachCount()
        assertEquals(6, n["Noble gas"]); assertEquals(5, n["Halogen"]); assertEquals(6, n["Alkali metal"]); assertEquals(6, n["Alkaline earth metal"])
        assertEquals(15, n["Lanthanide"]); assertEquals(15, n["Actinide"]); assertEquals(6, n["Metalloid"]); assertEquals(7, n["Nonmetal"])
        assertEquals(10, n["Unknown properties"])
    }

    @Test fun elementPeriods() {
        val p = Elements.ALL.associate { it.number to it.period }
        assertEquals(1, p[1]); assertEquals(1, p[2]); assertEquals(2, p[3]); assertEquals(3, p[11]); assertEquals(4, p[26]); assertEquals(5, p[47]); assertEquals(6, p[79]); assertEquals(7, p[118])
    }

    @Test fun elementSearch() {
        assertEquals(118, Elements.search("").size); assertEquals(118, Elements.search("  ").size)
        assertEquals("Fe", Elements.search("fe").first().symbol); assertEquals("Iron", Elements.search("26").single().name)
        assertEquals("Au", Elements.search("gold").single().symbol); assertEquals(13, Elements.search("aluminum").single().number)
        assertEquals(55, Elements.search("cesium").single().number); assertEquals(16, Elements.search("sulphur").single().number)
        assertTrue(Elements.search("zzz").isEmpty()); assertTrue(Elements.search("119").isEmpty()); assertTrue(Elements.search("0").isEmpty())
        assertEquals("C", Elements.search("c").first().symbol)
    }
}
