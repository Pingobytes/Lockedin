package com.lockedin.morning.learn

import kotlin.random.Random

/** Numbers by ear: a number, a price, a time, a year or a phone number in another language. You hear it, and you type it. */
object NumberWords {
    enum class Kind(val id: String, val title: String, val about: String) {
        SMALL("small", "0 to 100", "Start here"), BIG("big", "Big numbers", "101 to 9,999"), PRICE("price", "Prices", "In a shop or a café"),
        TIME("time", "Times", "Trains and meetings"), YEAR("year", "Years", "1500 to 2030"), PHONE("phone", "Phone numbers", "Digit by digit")
    }
    /** [say] = the words. [answer] = the digits that you type. */
    data class Ask(val kind: Kind, val answer: String, val say: String)
    const val ROUND = 8
    const val XP = 5
    val LANGS = listOf("es-ES", "fr-FR", "de-DE", "it-IT", "pt-BR", "nl-NL", "ja-JP", "en-GB")

    // ---------------------------------------------------------------- the words, from 0 to 9,999

    private val EN = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split(' ')
    private val EN10 = "twenty thirty forty fifty sixty seventy eighty ninety".split(' ')
    private val ES = ("cero uno dos tres cuatro cinco seis siete ocho nueve diez once doce trece catorce quince dieciséis diecisiete dieciocho diecinueve veinte " +
        "veintiuno veintidós veintitrés veinticuatro veinticinco veintiséis veintisiete veintiocho veintinueve").split(' ')
    private val ES10 = "treinta cuarenta cincuenta sesenta setenta ochenta noventa".split(' ')
    private val ES100 = "ciento doscientos trescientos cuatrocientos quinientos seiscientos setecientos ochocientos novecientos".split(' ')
    private val FR = "zéro un deux trois quatre cinq six sept huit neuf dix onze douze treize quatorze quinze seize dix-sept dix-huit dix-neuf".split(' ')
    private val FR10 = "vingt trente quarante cinquante soixante".split(' ')
    private val DE = "null eins zwei drei vier fünf sechs sieben acht neun zehn elf zwölf dreizehn vierzehn fünfzehn sechzehn siebzehn achtzehn neunzehn".split(' ')
    private val DE10 = "zwanzig dreißig vierzig fünfzig sechzig siebzig achtzig neunzig".split(' ')
    private val IT = "zero uno due tre quattro cinque sei sette otto nove dieci undici dodici tredici quattordici quindici sedici diciassette diciotto diciannove".split(' ')
    private val IT10 = "venti trenta quaranta cinquanta sessanta settanta ottanta novanta".split(' ')
    private val PT = "zero um dois três quatro cinco seis sete oito nove dez onze doze treze quatorze quinze dezesseis dezessete dezoito dezenove".split(' ')
    private val PT10 = "vinte trinta quarenta cinquenta sessenta setenta oitenta noventa".split(' ')
    private val PT100 = "cento duzentos trezentos quatrocentos quinhentos seiscentos setecentos oitocentos novecentos".split(' ')
    private val NL = "nul een twee drie vier vijf zes zeven acht negen tien elf twaalf dertien veertien vijftien zestien zeventien achttien negentien".split(' ')
    private val NL10 = "twintig dertig veertig vijftig zestig zeventig tachtig negentig".split(' ')
    private const val JA = "〇一二三四五六七八九"

    fun words(n: Int, lang: String): String {
        require(n in 0..9999)
        return when (lang) { "es" -> es(n); "fr" -> fr(n); "de" -> de(n); "it" -> it(n); "pt" -> pt(n); "nl" -> nl(n); "ja" -> ja(n); else -> en(n) }
    }

    private fun en(n: Int): String = when {
        n < 20 -> EN[n]
        n < 100 -> EN10[n / 10 - 2] + if (n % 10 > 0) "-" + EN[n % 10] else ""
        n < 1000 -> EN[n / 100] + " hundred" + if (n % 100 > 0) " and " + en(n % 100) else ""
        else -> en(n / 1000) + " thousand" + (n % 1000).let { if (it == 0) "" else if (it < 100) " and " + en(it) else " " + en(it) }
    }
    private fun es(n: Int): String = when {
        n < 30 -> ES[n]
        n < 100 -> ES10[n / 10 - 3] + if (n % 10 > 0) " y " + ES[n % 10] else ""
        n == 100 -> "cien"
        n < 1000 -> ES100[n / 100 - 1] + if (n % 100 > 0) " " + es(n % 100) else ""
        else -> (if (n < 2000) "mil" else es(n / 1000) + " mil") + if (n % 1000 > 0) " " + es(n % 1000) else ""
    }
    /** [last] = nothing comes after it: only then "quatre-vingts" and "deux cents" have an s. */
    private fun fr(n: Int, last: Boolean = true): String = when {
        n < 20 -> FR[n]
        n < 70 -> FR10[n / 10 - 2] + when (n % 10) { 0 -> ""; 1 -> " et un"; else -> "-" + FR[n % 10] }
        n < 80 -> "soixante" + if (n == 71) " et onze" else "-" + FR[n - 60]
        n < 100 -> "quatre-vingt" + if (n == 80) (if (last) "s" else "") else "-" + FR[n - 80]
        n < 1000 -> (if (n < 200) "cent" else FR[n / 100] + " cent" + if (n % 100 == 0 && last) "s" else "") + if (n % 100 > 0) " " + fr(n % 100, last) else ""
        else -> (if (n < 2000) "mille" else fr(n / 1000, false) + " mille") + if (n % 1000 > 0) " " + fr(n % 1000, last) else ""
    }
    private fun de(n: Int): String = when {
        n < 20 -> DE[n]
        n < 100 -> (if (n % 10 > 0) (if (n % 10 == 1) "ein" else DE[n % 10]) + "und" else "") + DE10[n / 10 - 2]
        n < 1000 -> (if (n < 200) "ein" else DE[n / 100]) + "hundert" + if (n % 100 > 0) de(n % 100) else ""
        else -> (if (n < 2000) "ein" else DE[n / 1000]) + "tausend" + if (n % 1000 > 0) de(n % 1000) else ""
    }
    private fun it(n: Int): String = when {
        n < 20 -> IT[n]
        n < 100 -> IT10[n / 10 - 2].let { t -> when (n % 10) { 0 -> t; 1, 8 -> t.dropLast(1) + IT[n % 10]; 3 -> t + "tré"; else -> t + IT[n % 10] } }
        n < 1000 -> (if (n < 200) "" else IT[n / 100]) + (if (n % 100 / 10 == 8 || n % 100 == 8) "cent" else "cento") + if (n % 100 > 0) (if (n % 100 == 3) "tré" else it(n % 100)) else ""
        else -> (if (n < 2000) "mille" else IT[n / 1000] + "mila") + if (n % 1000 > 0) (if (n % 1000 == 3) "tré" else it(n % 1000)) else ""
    }
    private fun pt(n: Int): String = when {
        n < 20 -> PT[n]
        n < 100 -> PT10[n / 10 - 2] + if (n % 10 > 0) " e " + PT[n % 10] else ""
        n == 100 -> "cem"
        n < 1000 -> PT100[n / 100 - 1] + if (n % 100 > 0) " e " + pt(n % 100) else ""
        // "e" comes before the last part, if that part is small or ends in 00.
        else -> (if (n < 2000) "mil" else pt(n / 1000) + " mil") + (n % 1000).let { r -> if (r == 0) "" else if (r <= 100 || r % 100 == 0) " e " + pt(r) else " " + pt(r) }
    }
    private fun nl(n: Int): String = when {
        n < 20 -> NL[n]
        n < 100 -> (if (n % 10 > 0) NL[n % 10] + (if (n % 10 == 2 || n % 10 == 3) "ën" else "en") else "") + NL10[n / 10 - 2]
        n < 1000 -> (if (n < 200) "" else NL[n / 100]) + "honderd" + if (n % 100 > 0) nl(n % 100) else ""
        else -> (if (n < 2000) "" else NL[n / 1000]) + "duizend" + if (n % 1000 > 0) " " + nl(n % 1000) else ""
    }
    private fun ja(n: Int): String {
        if (n == 0) return "ゼロ"
        val b = StringBuilder(); var r = n
        for ((unit, sign) in listOf(1000 to "千", 100 to "百", 10 to "十")) { val d = r / unit; if (d > 0) { if (d > 1) b.append(JA[d]); b.append(sign) }; r %= unit }
        if (r > 0) b.append(JA[r])
        return b.toString()
    }

    // ---------------------------------------------------------------- the things that you hear

    fun price(whole: Int, cents: Int, lang: String): String {
        val a = words(whole, lang)
        return when (lang) {
            "es" -> (if (whole == 1) "un euro" else a.un() + " euros") + if (cents > 0) " con " + words(cents, lang) else ""
            "fr" -> a + (if (whole == 1) " euro" else " euros") + if (cents > 0) " " + words(cents, lang) else ""
            "de" -> (if (whole == 1) "ein" else a) + " Euro" + if (cents > 0) " " + words(cents, lang) else ""
            "it" -> (if (whole == 1) "un euro" else "$a euro") + if (cents > 0) " e " + words(cents, lang) else ""
            "pt" -> (if (whole == 1) "um real" else "$a reais") + if (cents > 0) " e " + words(cents, lang) else ""
            "nl" -> "$a euro" + if (cents > 0) " " + words(cents, lang) else ""
            "ja" -> a + "円"
            else -> a + (if (whole == 1) " pound" else " pounds") + if (cents > 0) " " + words(cents, lang) else ""
        }
    }
    /** Before a noun, "veintiuno" is "veintiún" and "treinta y uno" is "treinta y un". */
    private fun String.un() = if (endsWith("veintiuno")) dropLast(4) + "iún" else if (endsWith(" y uno") || endsWith(" uno")) dropLast(1) else this

    /** The 24-hour clock, as on a station. */
    fun time(h: Int, m: Int, lang: String): String {
        val a = words(h, lang); val b = words(m, lang)
        return when (lang) {
            "es" -> (if (h == 1) "la una" else "las $a".let { if (it.endsWith("uno")) it.dropLast(1) + "a" else it }) + if (m > 0) " y $b" else " en punto"
            "fr" -> (if (h % 10 == 1 && h != 11) a.dropLast(2) + "une" else a) + (if (h < 2) " heure" else " heures") + if (m > 0) " $b" else ""
            "de" -> (if (h == 1) "ein" else a) + " Uhr" + if (m > 0) " $b" else ""
            "it" -> (if (h == 1) "l'una" else "le $a") + if (m > 0) " e $b" else " in punto"
            "pt" -> pt(h).fem() + (if (h < 2) " hora" else " horas") + if (m > 0) " e $b" else ""
            "nl" -> "$a uur" + if (m > 0) " $b" else ""
            "ja" -> a + "時" + if (m > 0) b + "分" else "ちょうど"
            else -> if (m == 0) "$a o'clock".let { if (h > 12 || h == 0) "$a hundred hours" else it } else if (m < 10) "$a oh ${en(m)}" else "$a $b"
        }
    }
    private fun String.fem() = when { endsWith("um") -> dropLast(2) + "uma"; endsWith("dois") -> dropLast(4) + "duas"; else -> this }

    fun year(y: Int, lang: String): String = when (lang) {
        "en" -> when { y in 2000..2009 -> en(y); y % 100 == 0 -> en(y / 100) + " hundred"; y % 100 < 10 -> en(y / 100) + " oh " + en(y % 100); else -> en(y / 100) + " " + en(y % 100) }
        "de" -> if (y in 1100..1999) de(y / 100) + "hundert" + (if (y % 100 > 0) de(y % 100) else "") else de(y)
        "nl" -> if (y in 1100..1999) nl(y / 100) + "honderd" + (if (y % 100 > 0) " " + nl(y % 100) else "") else nl(y)
        "ja" -> ja(y) + "年"
        else -> words(y, lang)
    }
    /** Groups of two or three digits, with a rest between them. */
    fun phone(digits: String, lang: String): String = digits.chunked(3).let { g -> if (g.last().length == 1) g.dropLast(2) + (g[g.size - 2] + g.last()).chunked(2) else g }
        .joinToString(if (lang == "ja") "、" else ", ") { g -> g.map { c -> if (lang == "ja") ja(c - '0') else words(c - '0', lang) }.joinToString(if (lang == "ja") "・" else " ") }

    // ---------------------------------------------------------------- a round

    fun ask(kind: Kind, tag: String, r: Random): Ask {
        val lang = tag.substringBefore('-')
        return when (kind) {
            Kind.SMALL -> r.nextInt(0, 101).let { Ask(kind, "$it", words(it, lang)) }
            Kind.BIG -> (if (r.nextInt(3) == 0) r.nextInt(1000, 10_000) else r.nextInt(101, 1000)).let { Ask(kind, "$it", words(it, lang)) }
            Kind.PRICE -> if (lang == "ja") (r.nextInt(8, 500) * 10).let { Ask(kind, "$it", price(it, 0, lang)) }
                else { val w = r.nextInt(1, 100); val c = if (r.nextInt(5) == 0) 0 else r.nextInt(2, 20) * 5; Ask(kind, "$w" + "%02d".format(c), price(w, c, lang)) }
            Kind.TIME -> { val h = r.nextInt(6, 24); val m = r.nextInt(0, 12) * 5; Ask(kind, "%02d%02d".format(h, m), time(h, m, lang)) }
            Kind.YEAR -> (if (r.nextInt(3) == 0) r.nextInt(2000, 2031) else r.nextInt(1500, 2000)).let { Ask(kind, "$it", year(it, lang)) }
            Kind.PHONE -> List(8) { i -> if (i == 0) r.nextInt(1, 10) else r.nextInt(0, 10) }.joinToString("").let { Ask(kind, it, phone(it, lang)) }
        }
    }
    fun round(kind: Kind, tag: String, r: Random = Random.Default): List<Ask> {
        val out = LinkedHashMap<String, Ask>()
        while (out.size < ROUND) ask(kind, tag, r).let { out[it.answer] = it }
        return out.values.toList()
    }

    /** The digits as you see them: "1250" is "12.50" for a price and "12:50" for a time. */
    fun show(kind: Kind, digits: String, tag: String): String = when (kind) {
        Kind.PRICE -> if (tag == "ja-JP") digits.ifEmpty { "0" } + " ¥" else digits.padStart(3, '0').let { it.dropLast(2) + "." + it.takeLast(2) }.let { when (tag) { "en-GB" -> "£$it"; "pt-BR" -> "R$ $it"; else -> "$it €" } }
        Kind.TIME -> digits.padEnd(4, '–').let { it.take(2) + ":" + it.drop(2) }
        Kind.PHONE -> digits.padEnd(8, '–').chunked(4).joinToString(" ")
        else -> digits.ifEmpty { "?" }
    }
    fun length(kind: Kind) = when (kind) { Kind.SMALL -> 3; Kind.PHONE -> 8; else -> 4 }
    /** For a price, "350" is the same as "0350". */
    fun right(a: Ask, typed: String) = if (a.kind == Kind.TIME || a.kind == Kind.PHONE) typed == a.answer else typed.isNotEmpty() && typed.toIntOrNull() == a.answer.toInt()

    /** The best round of each kind and language: "es-ES/small=7". */
    fun bests(saved: String): Map<String, Int> = saved.lines().mapNotNull { l -> l.substringAfterLast('=', "").toIntOrNull()?.let { l.substringBeforeLast('=') to it } }.toMap()
    fun setBest(saved: String, tag: String, kind: Kind, right: Int): String = bests(saved).let { b -> val k = "$tag/${kind.id}"; if ((b[k] ?: -1) >= right) saved else (b + (k to right)).entries.joinToString("\n") { "${it.key}=${it.value}" } }
}
