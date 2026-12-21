package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class KnowTest {
    // ---------- Planets
    @Test fun eightPlanetsInOrder() {
        assertEquals(8, Planets.ALL.size)
        assertEquals((1..8).toList(), Planets.ALL.map { it.order })
        assertEquals(8, Planets.ALL.map { it.name }.toSet().size)
        assertEquals("Mercury", Planets.ALL.first().name)
        assertEquals("Neptune", Planets.ALL.last().name)
    }

    @Test fun moonsAreSureOnes() {
        fun moons(n: String) = Planets.ALL.first { it.name == n }.moons
        assertEquals("1 moon", moons("Earth"))
        assertEquals("2 moons", moons("Mars"))
        assertEquals("0 moons", moons("Mercury"))
        assertEquals("0 moons", moons("Venus"))
        for (n in listOf("Jupiter", "Saturn", "Uranus")) assertEquals("dozens of moons", moons(n))
        assertEquals("16 known moons", moons("Neptune"))
    }

    @Test fun planetRowFitsAndKeepsScale() {
        val r = Planets.radii(300f, 6f)
        assertEquals(8, r.size)
        assertEquals(300f, r.sumOf { it * 2.0 }.toFloat() + 6f * 7, 0.5f)
        val jupiter = r[4]; val earth = r[2]
        assertEquals(142984f / 12756f, jupiter / earth, 0.01f)
        assertTrue(Planets.ALL.all { it.diameterKm > 0 && it.fact.isNotBlank() })
    }

    // ---------- Animals
    @Test fun animalsAreListedOnce() {
        assertTrue(Animals.ALL.size >= 60)
        assertEquals(Animals.ALL.size, Animals.ALL.map { it.name }.toSet().size)
        assertTrue(Animals.ALL.all { it.group in Animals.GROUPS && it.fact.isNotBlank() })
        for (g in Animals.GROUPS) assertTrue("$g has few animals", Animals.ALL.count { it.group == g } >= 10)
    }

    @Test fun animalSearch() {
        assertEquals(Animals.ALL.size, Animals.search("", null).size)
        assertTrue(Animals.search("cheetah", null).any { it.name == "Cheetah" })
        assertTrue(Animals.search("", "Birds").all { it.group == "Birds" })
        assertTrue(Animals.search("zzzz", null).isEmpty())
    }

    // ---------- Body
    @Test fun bodyFacts() {
        assertTrue(Body.ALL.size >= 40)
        assertEquals(Body.ALL.size, Body.ALL.map { it.text }.toSet().size)
        assertTrue(Body.ALL.all { it.group in Body.GROUPS })
        for (g in Body.GROUPS) assertTrue(Body.ALL.any { it.group == g })
        assertTrue(Body.search("206", null).isNotEmpty())
        assertTrue(Body.search("", "Heart and blood").all { it.group == "Heart and blood" })
    }

    // ---------- NATO
    @Test fun natoTable() {
        assertEquals(26, Nato.LETTERS.size)
        assertEquals(26, Nato.LETTERS.map { it.word }.toSet().size)
        assertEquals(('A'..'Z').toList(), Nato.LETTERS.map { it.symbol })
        assertEquals("Alfa", Nato.of('a')?.word)
        assertEquals("Juliett", Nato.of('J')?.word)
        assertEquals("Whiskey", Nato.of('W')?.word)
        assertEquals("X-ray", Nato.of('x')?.word)
        for (l in Nato.LETTERS) assertEquals(l.symbol, l.word[0].uppercaseChar().takeIf { it != 'X' } ?: 'X')
        assertEquals(10, Nato.DIGITS.size)
        assertEquals("Niner", Nato.of('9')?.say)
        assertEquals(36, Nato.ALL.map { it.symbol }.toSet().size)
    }

    @Test fun natoSpells() {
        assertEquals(listOf("Hotel", "India", "Three"), Nato.spell("Hi 3!").map { it.word })
        assertEquals("Tree", Nato.spell("3").single().say)
        assertTrue(Nato.spell("... !").isEmpty())
        assertEquals(1, Nato.search("zulu").size)
        assertEquals(Nato.ALL.size, Nato.search("").size)
    }

    // ---------- Braille
    @Test fun brailleLettersMatchTheStandard() {
        val want = mapOf(
            'a' to "1", 'b' to "12", 'c' to "14", 'd' to "145", 'e' to "15", 'f' to "124", 'g' to "1245", 'h' to "125", 'i' to "24",
            'j' to "245", 'k' to "13", 'l' to "123", 'm' to "134", 'n' to "1345", 'o' to "135", 'p' to "1234", 'q' to "12345",
            'r' to "1235", 's' to "234", 't' to "2345", 'u' to "136", 'v' to "1236", 'w' to "2456", 'x' to "1346", 'y' to "13456", 'z' to "1356",
        )
        assertEquals(26, Braille.LETTERS.size)
        for ((c, d) in want) assertEquals("dots of $c", d, Braille.letter(c))
        assertEquals(26, Braille.LETTERS.map { it.second }.toSet().size)
        assertTrue(Braille.LETTERS.all { (_, d) -> d.all { it in '1'..'6' } && d == d.toList().sorted().joinToString("") })
    }

    @Test fun brailleDigitsUseTheFirstTenLetters() {
        assertEquals("1", Braille.digit('1')); assertEquals("245", Braille.digit('0')); assertEquals("24", Braille.digit('9'))
        assertEquals("3456", Braille.NUMBER_SIGN)
        assertNull(Braille.digit('x'))
    }

    @Test fun brailleEncodes() {
        assertEquals(listOf("125", "15", "123", "123", "135"), Braille.encode("Hello").map { it.dots })
        assertEquals(listOf("125", "", "24"), Braille.encode("h i").map { it.dots })
        // A number sign once for a run of digits, again after a space.
        assertEquals(listOf("3456", "1", "12", "", "3456", "14"), Braille.encode("12 3").map { it.dots })
        // A letter from a to j after digits needs the letter sign.
        assertEquals(listOf("3456", "1", "56", "1"), Braille.encode("1a").map { it.dots })
        assertEquals(listOf("3456", "1", "13"), Braille.encode("1k").map { it.dots })
        assertTrue(Braille.encode("?!.").isEmpty())
        assertEquals(1, Braille.search("q").count { it.first == 'q' })
    }

    // ---------- Prefixes
    @Test fun prefixTable() {
        assertEquals(listOf(-12, -9, -6, -3, -2, 0, 3, 6, 9, 12), Prefixes.ALL.map { it.power })
        assertEquals(Prefixes.ALL.size, Prefixes.ALL.map { it.name }.toSet().size)
        assertTrue(Prefixes.ALL.all { it.example.isNotBlank() })
    }

    @Test fun prefixConversions() {
        fun p(n: String) = Prefixes.ALL.first { it.name == n }
        assertEquals("1000", Prefixes.convert("1", p("kilo"), p("(none)")))
        assertEquals("0.001", Prefixes.convert("1", p("(none)"), p("kilo")))
        assertEquals("1000000", Prefixes.convert("1", p("mega"), p("(none)")))
        assertEquals("1000", Prefixes.convert("1", p("nano"), p("pico")))
        assertEquals("2500", Prefixes.convert("2.5", p("kilo"), p("(none)")))
        assertEquals("2500", Prefixes.convert("2,5", p("kilo"), p("(none)")))
        assertEquals("1", Prefixes.convert("1000", p("milli"), p("(none)")))
        assertEquals("0", Prefixes.convert("0", p("giga"), p("nano")))
        assertEquals("1000000000000", Prefixes.convert("1", p("tera"), p("(none)")))
        assertNull(Prefixes.convert("abc", p("kilo"), p("mega")))
        assertNull(Prefixes.convert("", p("kilo"), p("mega")))
        // Turning it back gives the same number.
        for (a in Prefixes.ALL) for (b in Prefixes.ALL) {
            val there = Prefixes.convert("12.5", a, b)!!
            assertEquals("12.5", Prefixes.convert(there, b, a))
        }
    }

    @Test fun bigSeconds() {
        assertEquals("11.6 days", BigSeconds.plain(1e6))
        assertEquals("31.7 years", BigSeconds.plain(1e9))
        assertEquals("31,700 years", BigSeconds.plain(1e12))
        assertEquals("30.0 seconds", BigSeconds.plain(30.0))
        assertEquals("1.5 hours", BigSeconds.plain(5400.0))
    }

    // ---------- Why it works
    @Test fun explanationsAreShort() {
        assertTrue(WhyItWorks.ALL.size >= 40)
        assertEquals(WhyItWorks.ALL.size, WhyItWorks.ALL.map { it.question }.toSet().size)
        for (w in WhyItWorks.ALL) {
            val sentences = Regex("""[.!?](\s|$)""").findAll(w.answer).count()
            assertTrue("${w.question}: $sentences sentences", sentences in 2..3)
            assertTrue(w.question.endsWith("?"))
        }
        assertTrue(WhyItWorks.search("rainbow").isNotEmpty())
    }

    // ---------- On this day
    @Test fun historyIsValid() {
        assertTrue(History.ALL.size >= 150)
        for (e in History.ALL) {
            // 2024 is a leap year, so 29 February is allowed. It must be a real date.
            runCatching { LocalDate.of(2024, e.month, e.day) }.getOrElse { throw AssertionError("Bad date ${e.month}/${e.day}") }
            assertTrue("Bad year ${e.year}", e.year in 1..2025)
            assertTrue(e.text.isNotBlank() && e.text.length < 160)
        }
        val keys = History.ALL.map { Triple(it.month, it.day, it.year) to it.text }
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(History.ALL.size, History.ALL.map { it.text }.toSet().size)
    }

    @Test fun historyFindsTheNextDay() {
        val exact = History.on(LocalDate.of(2025, 7, 20))
        assertTrue(exact.exact)
        assertTrue(exact.events.any { it.year == 1969 })
        // 21 July has no event. The next day with events is later in July.
        val next = History.on(LocalDate.of(2025, 7, 21))
        assertFalse(next.exact)
        assertTrue(next.month == 7 && next.day > 21)
        assertTrue(next.events.isNotEmpty())
        // After the last day of the year, it goes round to the first day.
        val wrap = History.on(LocalDate.of(2025, 12, 31))
        assertFalse(wrap.exact)
        assertEquals(1 to 1, wrap.month to wrap.day)
        // Every date of a year gives some events.
        var d = LocalDate.of(2024, 1, 1)
        while (d.year == 2024) { assertTrue(History.on(d).events.isNotEmpty()); d = d.plusDays(1) }
    }

    // ---------- Idioms
    @Test fun idiomsAreListedOnce() {
        assertTrue(Idioms.ALL.size >= 80)
        assertEquals(Idioms.ALL.size, Idioms.ALL.map { it.phrase }.toSet().size)
        assertTrue(Idioms.ALL.all { it.meaning.isNotBlank() && it.example.isNotBlank() })
    }

    @Test fun idiomOfTheDayFollowsTheDate() {
        val a = LocalDate.of(2026, 12, 21)
        assertEquals(Idioms.today(a), Idioms.today(a))
        assertTrue(Idioms.today(a, 5) in Idioms.ALL.indices)
        assertTrue(Idioms.today(a, -3) in Idioms.ALL.indices)
        val days = (0 until Idioms.ALL.size).map { Idioms.today(a.plusDays(it.toLong())) }.toSet()
        assertEquals(Idioms.ALL.size, days.size)
        assertTrue(Idioms.search("secret").isNotEmpty())
        assertEquals(Idioms.ALL.size, Idioms.search("").size)
    }

    @Test fun idiomFavouritesAreCapped() {
        var favs = emptySet<Int>()
        for (i in 0 until 40) favs = Idioms.toggle(favs, i)
        assertEquals(Idioms.MAX_FAVS, favs.size)
        assertEquals(Idioms.MAX_FAVS - 1, Idioms.toggle(favs, 0).size)
        assertEquals(favs, Idioms.toggle(favs, 35))
        assertEquals(favs, Idioms.toggle(favs, 9999))
        assertEquals(setOf(1, 2), Idioms.read(setOf("1", "2", "x", "9999", "-1")))
    }

    // ---------- Flags
    @Test fun flagsAreListedOnce() {
        assertTrue(Flags.ALL.size >= 60)
        assertEquals(Flags.ALL.size, Flags.ALL.map { it.name }.toSet().size)
        assertTrue(Flags.ALL.all { it.colours.isNotBlank() })
        assertTrue(Flags.DRAWN.size >= 40)
        for (n in listOf("France", "Italy", "Germany", "Ireland", "Netherlands", "Japan", "Sweden", "Switzerland", "Poland")) assertNotNull(n, Flags.ALL.firstOrNull { it.name == n }?.spec)
    }

    @Test fun everyFlagSpecIsValid() {
        for (f in Flags.DRAWN) {
            val s = f.spec!!
            val eps = 0.001f
            assertTrue("${f.name} size", s.w > 0 && s.h > 0)
            assertTrue("${f.name} has no shapes", s.shapes.isNotEmpty())
            val first = s.shapes.first()
            assertTrue("${f.name} must start with a field", first is FRect && first.x == 0f && first.y == 0f && first.w >= s.w - eps && first.h >= s.h - eps ||
                s.shapes.filterIsInstance<FRect>().sumOf { (it.w * it.h).toDouble() } >= s.w * s.h - eps)
            for (sh in s.shapes) {
                assertTrue("${f.name} colour", (sh.color ushr 24) == 0xFFL)
                when (sh) {
                    is FRect -> {
                        assertTrue("${f.name} rect size", sh.w > 0 && sh.h > 0)
                        assertTrue("${f.name} rect inside", sh.x >= 0 && sh.y >= 0 && sh.x + sh.w <= s.w + eps && sh.y + sh.h <= s.h + eps)
                    }
                    is FDisc -> assertTrue("${f.name} disc inside", sh.r > 0 && sh.cx - sh.r >= -eps && sh.cy - sh.r >= -eps && sh.cx + sh.r <= s.w + eps && sh.cy + sh.r <= s.h + eps)
                    is FPoly -> assertTrue("${f.name} poly", sh.points.size >= 3 && sh.points.all { (x, y) -> x in -eps..s.w + eps && y in -eps..s.h + eps })
                    is FStar -> assertTrue("${f.name} star", sh.points().size == 10 && sh.points().all { (x, y) -> x in -eps..s.w + eps && y in -eps..s.h + eps })
                }
            }
        }
    }

    @Test fun stripedFlagsFillTheFlag() {
        // For flags made only of bands, the bands cover the whole flag with no gap and no overlap.
        for (f in Flags.DRAWN) {
            val rects = f.spec!!.shapes
            if (rects.any { it !is FRect }) continue
            val s = f.spec!!
            val bands = rects.filterIsInstance<FRect>()
            // A flag with a full-size field and parts on top is not only bands.
            if (bands.first().let { it.w >= s.w - 0.001f && it.h >= s.h - 0.001f }) continue
            val area = bands.sumOf { (it.w * it.h).toDouble() }
            assertEquals("${f.name} area", (s.w * s.h).toDouble(), area, 0.01)
        }
    }

    @Test fun knownFlagDetails() {
        fun spec(n: String) = Flags.ALL.first { it.name == n }.spec!!
        // Japan: the disc is 3/5 of the height.
        val japan = spec("Japan").shapes.filterIsInstance<FDisc>().single()
        assertEquals(0.3f * spec("Japan").h, japan.r, 0.0001f)
        // Sweden: a yellow cross on blue, 16 by 10.
        assertEquals(16f, spec("Sweden").w); assertEquals(10f, spec("Sweden").h)
        // France: blue, white and red, left to right.
        assertEquals(listOf(0xFF0055A4, 0xFFFFFFFF, 0xFFEF4135), spec("France").shapes.map { it.color })
        // Greece: 9 stripes in a 27 by 18 flag. 5 blue ones, and a blue canton.
        assertEquals(5, spec("Greece").shapes.filterIsInstance<FRect>().count { it.color == 0xFF0D5EAF && it.w == 27f })
    }

    @Test fun flagQuiz() {
        val r = Random(7)
        repeat(300) {
            val q = Flags.question(r)
            assertEquals(4, q.choices.size)
            assertEquals(4, q.choices.map { it.name }.toSet().size)
            assertEquals(1, q.choices.count { it.name == q.answer.name })
            assertTrue(q.choices.all { it.spec != null })
            assertTrue(q.choices.none { it.name != q.answer.name && Flags.alike(it.name, q.answer.name) })
        }
        assertTrue(Flags.alike("Romania", "Chad"))
        assertFalse(Flags.alike("France", "Japan"))
        assertTrue(Flags.search("france").any { it.name == "France" })
        assertTrue(Flags.search("crescent").isEmpty())
    }
}
