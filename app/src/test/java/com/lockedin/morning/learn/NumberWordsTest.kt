package com.lockedin.morning.learn

import com.lockedin.morning.learn.NumberWords.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class NumberWordsTest {
    private fun check(lang: String, vararg p: Pair<Int, String>) = p.forEach { (n, w) -> assertEquals("$lang $n", w, NumberWords.words(n, lang)) }

    @Test fun `english`() = check("en", 0 to "zero", 13 to "thirteen", 40 to "forty", 47 to "forty-seven", 100 to "one hundred", 215 to "two hundred and fifteen", 1007 to "one thousand and seven", 9999 to "nine thousand nine hundred and ninety-nine")
    @Test fun `spanish`() = check("es", 16 to "dieciséis", 22 to "veintidós", 31 to "treinta y uno", 100 to "cien", 101 to "ciento uno", 555 to "quinientos cincuenta y cinco", 1000 to "mil", 2700 to "dos mil setecientos", 9001 to "nueve mil uno")
    @Test fun `french`() = check("fr", 21 to "vingt et un", 70 to "soixante-dix", 71 to "soixante et onze", 77 to "soixante-dix-sept", 80 to "quatre-vingts", 81 to "quatre-vingt-un", 91 to "quatre-vingt-onze", 99 to "quatre-vingt-dix-neuf",
        100 to "cent", 200 to "deux cents", 201 to "deux cent un", 280 to "deux cent quatre-vingts", 1000 to "mille", 2300 to "deux mille trois cents")
    @Test fun `german`() = check("de", 1 to "eins", 21 to "einundzwanzig", 30 to "dreißig", 76 to "sechsundsiebzig", 100 to "einhundert", 101 to "einhunderteins", 345 to "dreihundertfünfundvierzig", 1000 to "eintausend", 2061 to "zweitausendeinundsechzig")
    @Test fun `italian`() = check("it", 21 to "ventuno", 23 to "ventitré", 28 to "ventotto", 38 to "trentotto", 61 to "sessantuno", 100 to "cento", 103 to "centotré", 108 to "centotto", 180 to "centottanta", 200 to "duecento", 1000 to "mille", 2000 to "duemila", 3456 to "tremilaquattrocentocinquantasei")
    @Test fun `portuguese`() = check("pt", 14 to "quatorze", 21 to "vinte e um", 100 to "cem", 101 to "cento e um", 342 to "trezentos e quarenta e dois", 1000 to "mil", 1200 to "mil e duzentos", 1250 to "mil duzentos e cinquenta", 2005 to "dois mil e cinco")
    @Test fun `dutch`() = check("nl", 21 to "eenentwintig", 22 to "tweeëntwintig", 33 to "drieëndertig", 48 to "achtenveertig", 80 to "tachtig", 100 to "honderd", 350 to "driehonderdvijftig", 1005 to "duizend vijf", 2600 to "tweeduizend zeshonderd")
    @Test fun `japanese`() = check("ja", 0 to "ゼロ", 10 to "十", 21 to "二十一", 300 to "三百", 1111 to "千百十一", 4090 to "四千九十")

    @Test fun `every number has its own words`() {
        for (l in listOf("en", "es", "fr", "de", "it", "pt", "nl", "ja")) assertEquals(l, 10_000, (0..9999).map { NumberWords.words(it, l) }.toSet().size)
    }

    @Test fun `prices`() {
        assertEquals("tres euros con cincuenta", NumberWords.price(3, 50, "es")); assertEquals("un euro", NumberWords.price(1, 0, "es"))
        assertEquals("veintiún euros", NumberWords.price(21, 0, "es")); assertEquals("treinta y un euros con veinte", NumberWords.price(31, 20, "es"))
        assertEquals("douze euros quatre-vingts", NumberWords.price(12, 80, "fr")); assertEquals("ein Euro zehn", NumberWords.price(1, 10, "de"))
        assertEquals("um real e vinte", NumberWords.price(1, 20, "pt")); assertEquals("千二百円", NumberWords.price(1200, 0, "ja")); assertEquals("four pounds ninety-five", NumberWords.price(4, 95, "en"))
    }

    @Test fun `times`() {
        assertEquals("las ocho y diez", NumberWords.time(8, 10, "es")); assertEquals("la una en punto", NumberWords.time(1, 0, "es")); assertEquals("las veintiuna y cinco", NumberWords.time(21, 5, "es"))
        assertEquals("vingt et une heures quinze", NumberWords.time(21, 15, "fr")); assertEquals("onze heures", NumberWords.time(11, 0, "fr")); assertEquals("ein Uhr dreißig", NumberWords.time(1, 30, "de"))
        assertEquals("vinte e duas horas e cinco", NumberWords.time(22, 5, "pt")); assertEquals("dezenove horas", NumberWords.time(19, 0, "pt")); assertEquals("le quattordici e venti", NumberWords.time(14, 20, "it"))
        assertEquals("seven oh five", NumberWords.time(7, 5, "en")); assertEquals("九時ちょうど", NumberWords.time(9, 0, "ja"))
    }

    @Test fun `years and phone numbers`() {
        assertEquals("nineteen eighty-four", NumberWords.year(1984, "en")); assertEquals("nineteen oh five", NumberWords.year(1905, "en")); assertEquals("two thousand and seven", NumberWords.year(2007, "en")); assertEquals("twenty twenty-six", NumberWords.year(2026, "en"))
        assertEquals("neunzehnhundertneunundachtzig", NumberWords.year(1989, "de")); assertEquals("zweitausendzwölf", NumberWords.year(2012, "de")); assertEquals("negentienhonderd vijftig", NumberWords.year(1950, "nl"))
        assertEquals("one two three, four five six, seven eight", NumberWords.phone("12345678", "en"))
    }

    @Test fun `a round has different questions, and its own answers are right`() {
        for (k in Kind.entries) for (t in NumberWords.LANGS) {
            val r = NumberWords.round(k, t, Random(5)); assertEquals(NumberWords.ROUND, r.map { it.answer }.toSet().size)
            for (a in r) { assertTrue("$a", NumberWords.right(a, a.answer)); assertTrue("$a", a.answer.length <= NumberWords.length(k)); assertTrue(a.say.isNotBlank()); assertFalse(NumberWords.right(a, "")) }
        }
    }

    @Test fun `what you see while you type`() {
        assertEquals("0.00 €", NumberWords.show(Kind.PRICE, "", "es-ES")); assertEquals("12.50 €", NumberWords.show(Kind.PRICE, "1250", "fr-FR")); assertEquals("£0.05", NumberWords.show(Kind.PRICE, "5", "en-GB"))
        assertEquals("08:––", NumberWords.show(Kind.TIME, "08", "es-ES")); assertEquals("1234 5–––", NumberWords.show(Kind.PHONE, "12345", "es-ES"))
        val s = NumberWords.setBest("", "es-ES", Kind.SMALL, 6); assertEquals(6, NumberWords.bests(s)["es-ES/small"]); assertEquals(s, NumberWords.setBest(s, "es-ES", Kind.SMALL, 5)); assertEquals(emptyMap<String, Int>(), NumberWords.bests("bad\n=x"))
    }
    /** The mini video "f-numbers" types this price. */
    @Test fun `the first price of the mini video stays the same`() = assertEquals("2885", NumberWords.round(NumberWords.Kind.PRICE, "es-ES", kotlin.random.Random(4)).first().answer)
}
