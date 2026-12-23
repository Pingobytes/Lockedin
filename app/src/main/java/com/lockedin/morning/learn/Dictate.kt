package com.lockedin.morning.learn

import com.lockedin.morning.App
import kotlin.random.Random

/** Dictation: the phone says a word or a sentence, you write it, and you see each letter that is wrong. */
object Dictate {
    /** [say] = what the voice says. For a word, that is the word, a sentence with it, and the word again. */
    data class Line(val text: String, val tag: String, val more: String = "") { val say get() = if (more.isEmpty()) text else "$text. $more $text." }
    class Set(val id: String, val name: String, val about: String, val lines: List<Line>)

    private fun words(s: String) = s.trim().lines().map { l -> l.split('|').let { Line(it[0].trim(), "en-GB", it[1].trim()) } }
    val WORDS = listOf(
        Set("often", "Often wrong", "Words that most people get wrong", words("""
            necessary|It is necessary to sleep.
            separate|Keep the two bags separate.
            definitely|I will definitely come.
            receive|Did you receive my letter?
            believe|I believe you.
            beautiful|What a beautiful morning.
            because|We stopped because it rained.
            friend|My friend lives near here.
            tomorrow|See you tomorrow.
            weird|I had a weird dream.
            until|Wait until the bell rings.
            which|Which book is yours?
            their|The children lost their ball.
            really|This is really good.
            business|She has her own business.
            different|We took a different road.
            calendar|Write it on the calendar.
            library|The library opens at nine.
            surprise|The party was a surprise.
            finally|We finally found the key.
            address|Write your address here.
            probably|It will probably rain.
            interesting|That is an interesting idea.
            favourite|Blue is my favourite colour.
            immediately|Call me immediately.
            environment|We must protect the environment.
            government|The government made a new law.
            knowledge|Reading gives you knowledge.""")),
        Set("hard", "Hard words", "For a spelling champion", words("""
            accommodate|The hotel can accommodate fifty guests.
            embarrass|Do not embarrass your brother.
            conscience|She had a clear conscience.
            rhythm|Dance to the rhythm.
            occurred|The mistake occurred twice.
            privilege|It is a privilege to meet you.
            maintenance|The lift needs maintenance.
            questionnaire|Please fill in the questionnaire.
            mischievous|The puppy is mischievous.
            liaison|He is the liaison between the two teams.
            manoeuvre|Parking the bus is a hard manoeuvre.
            bureaucracy|There is too much bureaucracy.
            conscientious|She is a conscientious student.
            pronunciation|Your pronunciation is clear.
            millennium|A millennium is one thousand years.
            unnecessary|That noise was unnecessary.
            exaggerate|Please do not exaggerate.
            acquaintance|He is an old acquaintance.
            hierarchy|The hierarchy has five levels.
            perseverance|Perseverance wins in the end.
            supersede|The new rules supersede the old ones.
            fluorescent|The jacket is fluorescent yellow.
            entrepreneur|The entrepreneur started three companies.
            guarantee|The phone has a two-year guarantee.""")),
        Set("school", "School words", "Science, maths, English and history", words("""
            photosynthesis|Plants make sugar by photosynthesis.
            parallel|Draw two parallel lines.
            isosceles|An isosceles triangle has two equal sides.
            hypotenuse|The hypotenuse is the longest side.
            simile|A simile compares two things.
            onomatopoeia|Buzz is an example of onomatopoeia.
            metaphor|This poem has one long metaphor.
            chlorophyll|Chlorophyll makes leaves green.
            temperature|The temperature fell at night.
            parliament|The new parliament meets today.
            archaeology|Archaeology studies old things in the ground.
            circumference|Measure the circumference of the wheel.
            symmetrical|A butterfly is symmetrical.
            respiration|Respiration gives cells energy.
            vertebrate|A fish is a vertebrate.
            mitochondria|Mitochondria give the cell energy.
            democracy|In a democracy, the people vote.
            medieval|The castle is medieval.
            catastrophe|The flood was a catastrophe.
            equilibrium|The scales are in equilibrium.
            hypothesis|Test your hypothesis.
            soliloquy|The play opens with a soliloquy.
            evaporation|Heat makes evaporation faster.
            chemistry|We mixed two liquids in chemistry.""")),
    )
    const val OWN = "own"
    const val AGAIN = "again"
    /** The languages. Japanese is not here: one sound can have more than one right sign. */
    val LANGUAGES = Speak.LANGUAGES.filter { !it.tag.startsWith("ja") }

    /** A set of words, your own list, your mistakes, or the sentences of a language ("es-ES"). */
    fun set(id: String): Set? = WORDS.firstOrNull { it.id == id } ?: when (id) {
        OWN -> Set(OWN, "Your list", "The words of your own spelling test", own())
        AGAIN -> Set(AGAIN, "Your mistakes", "Write one right, and it leaves this list", again())
        else -> LANGUAGES.firstOrNull { it.tag == id }?.let { l -> Set(id, l.name, "Sentences", Speak.lines(id, App.settings.speakOwn).map { Line(it.text, id) }) }
    }

    // ------------------------------------------------------------------ your own list

    fun own(s: String = App.settings.dictOwn): List<Line> = s.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { Line(it, "en-GB") }
    /** "one, two" or one on each line. A sentence with a comma stays one line if the list has line ends. */
    fun split(typed: String): List<String> {
        val rows = typed.lines().map { it.trim().trimStart('-', '•', '*').replace(Regex("^\\d+[.)]\\s*"), "").trim() }.filter { it.isNotEmpty() }
        return (if (rows.size == 1 && rows[0].split(',').let { p -> p.size > 1 && p.all { it.trim().split(' ').size <= 3 } }) rows[0].split(',').map { it.trim() }.filter { it.isNotEmpty() } else rows).map { it.take(160) }.distinct().take(100)
    }

    // ------------------------------------------------------------------ your mistakes

    /** One mistake on each line: language, text, more. */
    fun again(s: String = App.settings.dictMiss): List<Line> = s.lines().map { it.split('\t') }.filter { it.size >= 2 && it[1].isNotBlank() }.map { Line(it[1], it[0], it.getOrElse(2) { "" }) }
    fun mark(s: String, l: Line, right: Boolean): String {
        val left = again(s).filter { it.text != l.text || it.tag != l.tag }
        return (if (right) left else listOf(l) + left).take(80).joinToString("\n") { "${it.tag}\t${it.text}\t${it.more}" }
    }

    // ------------------------------------------------------------------ a round

    const val ROUND = 8
    const val XP = 5
    fun round(set: Set, r: Random = Random): List<Line> = set.lines.shuffled(r).take(ROUND)

    // ------------------------------------------------------------------ the check

    /** SMALL = only an accent or a capital letter is missing. */
    enum class Kind { RIGHT, SMALL, WRONG, GONE }
    /** One word of the sentence. [typed] = what you wrote for it. [bad] = the letters of [want] that you missed. */
    class Mark(val want: String, val typed: String, val kind: Kind, val bad: kotlin.collections.Set<Int>)
    class Result(val marks: List<Mark>, val extra: List<String>) {
        val right get() = extra.isEmpty() && marks.all { it.kind == Kind.RIGHT }
        val percent get() = if (marks.isEmpty()) 0 else (marks.sumOf { when (it.kind) { Kind.RIGHT -> 100; Kind.SMALL -> 70; else -> 0 }.toInt() } / (marks.size + extra.size))
    }

    private fun core(w: String) = w.replace('’', '\'').filter { it.isLetterOrDigit() || it == '\'' || it == '-' }.trim('\'', '-')
    private fun base(w: String) = Find.plain(core(w).lowercase())
    private fun pieces(t: String) = t.trim().split(Regex("[\\s\\u00A0]+")).filter { core(it).isNotEmpty() }

    /** Puts the typed words next to the right ones, so that one missing word does not make the rest wrong. */
    fun check(want: String, typed: String, tag: String = "en-GB"): Result {
        val a = pieces(want); val b = pieces(typed)
        val cost = Array(a.size + 1) { i -> IntArray(b.size + 1) { j -> if (i == 0) j * 10 else if (j == 0) i * 10 else 0 } }
        fun swap(i: Int, j: Int): Int { val x = base(a[i]); val y = base(b[j]); return if (x == y) 0 else 4 + 14 * Speak.distance(x, y) / maxOf(x.length, y.length) }
        for (i in 1..a.size) for (j in 1..b.size) cost[i][j] = minOf(cost[i - 1][j - 1] + swap(i - 1, j - 1), cost[i - 1][j] + 10, cost[i][j - 1] + 10)
        val out = ArrayList<Mark>(); val more = ArrayList<String>(); var i = a.size; var j = b.size
        while (i > 0 || j > 0) when {
            i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + swap(i - 1, j - 1) -> { out += mark(a[i - 1], b[j - 1], tag, i == 1); i--; j-- }
            i > 0 && cost[i][j] == cost[i - 1][j] + 10 -> { out += Mark(a[i - 1], "", Kind.GONE, a[i - 1].indices.toSet()); i-- }
            else -> { more += b[j - 1]; j-- }
        }
        return Result(out.reversed(), more.reversed())
    }
    /** Capital letters count only in German, where each noun has one. The first word is free in each language. */
    private fun mark(want: String, typed: String, tag: String, first: Boolean): Mark {
        val w = core(want); val t = core(typed); val caps = tag.startsWith("de") && !first
        fun same(x: Char, y: Char) = if (caps) x == y else x.lowercaseChar() == y.lowercaseChar()
        if (w.length == t.length && w.indices.all { same(w[it], t[it]) }) return Mark(want, typed, Kind.RIGHT, emptySet())
        val kind = if (base(want) == base(typed)) Kind.SMALL else Kind.WRONG
        // The letters that both have, in order. The rest of the right word is what you missed.
        val n = Array(w.length + 1) { IntArray(t.length + 1) }
        for (i in w.indices.reversed()) for (j in t.indices.reversed()) n[i][j] = if (same(w[i], t[j])) 1 + n[i + 1][j + 1] else maxOf(n[i + 1][j], n[i][j + 1])
        val bad = HashSet<Int>(); var i = 0; var j = 0; val at = want.indexOf(w.firstOrNull() ?: ' ').coerceAtLeast(0)
        while (i < w.length) { if (j < t.length && same(w[i], t[j])) { i++; j++ } else if (j < t.length && n[i][j + 1] >= n[i + 1][j]) j++ else { bad += at + i; i++ } }
        return Mark(want, typed, kind, bad)
    }
}
