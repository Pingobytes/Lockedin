package com.lockedin.morning.learn.speech

import com.lockedin.morning.learn.kit.Shelf
import com.lockedin.morning.learn.puzzle.Pt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Sounds, grammar and characters for the language desk. */
internal object Words {
    // ---- Two sounds that are easy to confuse ----

    data class Sounds(val name: String, val lang: String, val pairs: List<Pair<String, String>>)

    private fun s(name: String, lang: String, text: String) = Sounds(name, lang, text.split(' ').map { it.substringBefore('/') to it.substringAfter('/') })

    val SOUNDS =
        listOf(
            s("ship / sheep", "en", "ship/sheep bit/beat live/leave fill/feel sit/seat chip/cheap"),
            s("pen / pan", "en", "pen/pan bed/bad men/man said/sad lend/land beg/bag"),
            s("light / right", "en", "light/right long/wrong lead/read glass/grass collect/correct lane/rain"),
            s("vine / wine", "en", "vine/wine vest/west veil/whale vet/wet verse/worse"),
            s("sink / think", "en", "sink/think sick/thick mouse/mouth pass/path sum/thumb"),
            s("ban / van", "en", "ban/van berry/very boat/vote best/vest base/vase"),
            s("thin / thing", "en", "thin/thing win/wing sin/sing ran/rang fan/fang"),
            s("sip / ship", "en", "sip/ship see/she save/shave mess/mesh seat/sheet"),
            s("pero / perro", "es", "pero/perro caro/carro cero/cerro coro/corro moro/morro"),
            s("dessous / dessus", "fr", "dessous/dessus vous/vu tout/tu roue/rue pour/pur"),
            s("schon / schön", "de", "schon/schön konnte/könnte zahlen/zählen Mutter/Mütter fordern/fördern"),
        )

    /** The sound pair with the most mistakes for each answer. New pairs come before pairs that you know. */
    fun next(tries: Map<String, List<Int>>, lang: String, r: Random): Sounds =
        SOUNDS.filter { it.lang == lang }.shuffled(r).maxBy { x -> tries[x.name]?.let { (it[1] + 1.0) / (it[0] + it[1] + 2) } ?: .5 }

    // ---- Gender in groups ----

    data class Noun(val word: String, val group: Int)

    val GENDER: Map<String, Pair<List<String>, List<Noun>>> =
        mapOf(
            "German" to (listOf("der", "die", "das") to nouns("Tisch Hund Apfel Löffel Schlüssel Berg Baum Stuhl Zug Regen", "Lampe Katze Blume Tür Zeitung Sonne Straße Tasche Gabel Brücke", "Buch Kind Haus Fenster Messer Auto Brot Mädchen Pferd Wasser")),
            "French" to (listOf("le", "la") to nouns("livre chien soleil pain fromage train jardin couteau problème musée", "table maison lune voiture fleur porte clé plage chaise pomme")),
            "Spanish" to (listOf("el", "la") to nouns("libro perro mapa problema día sol coche puente agua* zapato", "mesa casa mano luna foto calle flor llave silla noche")),
            "Italian" to (listOf("il", "la") to nouns("libro cane sole pane treno giardino problema mare fiume latte", "casa mano luna porta chiave notte strada sedia mela foto")),
        )

    private fun nouns(vararg l: String) = l.flatMapIndexed { i, t -> t.split(' ').filter { !it.endsWith("*") }.map { Noun(it, i) } }

    // ---- Tense on a timeline ----

    data class Event(val who: String, val base: String, val third: String, val past: String, val part: String, val rest: String)

    val EVENTS =
        listOf(
            Event("She", "write", "writes", "wrote", "written", "a letter"),
            Event("He", "take", "takes", "took", "taken", "the train"),
            Event("The team", "build", "builds", "built", "built", "a bridge"),
            Event("My sister", "eat", "eats", "ate", "eaten", "breakfast"),
            Event("The dog", "find", "finds", "found", "found", "a bone"),
            Event("The teacher", "choose", "chooses", "chose", "chosen", "a book"),
        )

    /** −2 = before another past event, −1 = past, 0 = now, 1 = future, 2 = finished before a future moment. */
    val TENSES = mapOf(-2 to "Past perfect", -1 to "Past simple", 0 to "Present simple", 1 to "Future", 2 to "Future perfect")

    fun say(e: Event, at: Int) =
        when (at) {
            -2 -> "${e.who} had ${e.part} ${e.rest} before I arrived."
            -1 -> "${e.who} ${e.past} ${e.rest} yesterday."
            0 -> "${e.who} ${e.third} ${e.rest} every day."
            1 -> "${e.who} will ${e.base} ${e.rest} tomorrow."
            else -> "${e.who} will have ${e.part} ${e.rest} by Friday."
        }

    // ---- Grammar that you know but do not use ----

    enum class Structure(val label: String, val rule: Regex, val ask: String, val options: List<String>, val right: Int) {
        Passive("Passive", Regex("\\b(is|are|was|were|been|being|be) (\\w+ly )?(\\w+ed|made|built|written|given|taken|found|sent|seen|done|held|told|known|paid|sold|kept)\\b", RegexOption.IGNORE_CASE), "Which sentence does not name who did it?", listOf("The bridge was built in 1932.", "Workers built the bridge."), 0),
        Condition("If + would", Regex("\\bif\\b[^.!?]*\\bwould\\b|\\bwould\\b[^.!?]*\\bif\\b", RegexOption.IGNORE_CASE), "Which sentence speaks about something that is not real now?", listOf("If I have time, I call.", "If I had time, I would call."), 1),
        Perfect("Present perfect", Regex("\\b(have|has|'ve) (\\w+ly |never |ever |already |just )?(\\w+ed|been|seen|done|made|gone|written|taken|had|found|read|eaten|bought|met)\\b", RegexOption.IGNORE_CASE), "Which sentence connects the past with now?", listOf("I have lost my key.", "I lost my key in May."), 0),
        Relative("Which / who clause", Regex("\\w+,? (which|who|whose|whom) \\w+", RegexOption.IGNORE_CASE), "Which sentence describes a person inside the same sentence?", listOf("The man is kind. He lives here.", "The man who lives here is kind."), 1),
        Contrast("Although", Regex("\\b(although|even though|despite|whereas)\\b", RegexOption.IGNORE_CASE), "Which sentence shows an unexpected result?", listOf("Although it rained, we walked.", "It rained, so we stayed."), 0),
        Continuous("Past continuous", Regex("\\b(was|were) \\w+ing\\b", RegexOption.IGNORE_CASE), "Which action was in progress?", listOf("I cooked at six.", "I was cooking at six."), 1),
        Modal("Might / could", Regex("\\b(might|could) (not )?(be|have|\\w+)\\b", RegexOption.IGNORE_CASE), "Which sentence is not certain?", listOf("It might snow.", "It will snow."), 0),
    }

    data class Use(val s: Structure, val times: Int, val knows: Boolean?)

    /** Uses in your own texts. The rules find common forms, not every form. */
    fun uses(texts: List<String>, known: Map<String, Boolean>) = Structure.entries.map { s -> Use(s, texts.sumOf { s.rule.findAll(it).count() }, known[s.name]) }

    fun avoided(uses: List<Use>, words: Int) = if (words < 150) emptyList() else uses.filter { it.knows == true && it.times == 0 }

    // ---- Pauses in a reading ----

    data class Pause(val from: Double, val to: Double)

    /** [levels] has one loudness for each 50 ms. A pause is at least [min] seconds of quiet between speech. */
    fun pauses(levels: List<Float>, min: Double = .25): List<Pause> {
        val loud = levels.sorted().getOrElse(levels.size * 9 / 10) { 0f }
        val limit = maxOf(.004f, loud * .14f)
        val first = levels.indexOfFirst { it > limit }
        val last = levels.indexOfLast { it > limit }
        val out = mutableListOf<Pause>()
        var from = -1
        for (i in first.coerceAtLeast(0)..last) if (levels[i] <= limit) { if (from < 0) from = i } else if (from >= 0) { if ((i - from) * .05 >= min - 1e-6) out += Pause(from * .05, i * .05); from = -1 }
        return out
    }

    data class Stop(val word: String, val mark: Char, val share: Double)

    /** Punctuation and its place in the text, counted in letters. */
    fun stops(text: String): List<Stop> {
        val letters = text.count { it.isLetterOrDigit() }.coerceAtLeast(1)
        var n = 0
        val out = mutableListOf<Stop>()
        text.trim().forEachIndexed { i, c ->
            if (c.isLetterOrDigit()) n++
            else if (c in ".,;:!?—" && n < letters && out.lastOrNull()?.share != n / letters.toDouble()) out += Stop(text.trim().take(i).takeLastWhile { !it.isWhitespace() }, c, n / letters.toDouble())
        }
        return out
    }

    data class Fit(val stop: Stop, val pause: Pause?)

    /** Matches each mark with the nearest pause in order. Speech time without the pauses gives the place in the text. */
    fun align(stops: List<Stop>, pauses: List<Pause>, start: Double, end: Double): Pair<List<Fit>, List<Pause>> {
        val speech = (end - start - pauses.sumOf { it.to - it.from }).coerceAtLeast(.1)
        var quiet = 0.0
        val at = pauses.map { p -> ((p.from - start - quiet) / speech).also { quiet += p.to - p.from } }
        val n = stops.size
        val m = pauses.size
        val miss = .07
        val cost = Array(n + 1) { DoubleArray(m + 1) }
        for (i in 0..n) for (j in 0..m) if (i > 0 || j > 0) cost[i][j] = minOf(if (i > 0) cost[i - 1][j] + miss else 9.0, if (j > 0) cost[i][j - 1] + miss else 9.0, if (i > 0 && j > 0) cost[i - 1][j - 1] + abs(stops[i - 1].share - at[j - 1]) else 9.0)
        val fits = arrayOfNulls<Pause>(n)
        val extra = mutableListOf<Pause>()
        var i = n
        var j = m
        while (i > 0 || j > 0)
            when {
                i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + abs(stops[i - 1].share - at[j - 1]) -> { fits[i - 1] = pauses[j - 1]; i--; j-- }
                i > 0 && cost[i][j] == cost[i - 1][j] + miss -> i--
                else -> extra += pauses[--j]
            }
        return stops.mapIndexed { k, s -> Fit(s, fits[k]) } to extra.reversed()
    }

    // ---- Strokes of a character ----

    data class Sign(val sign: String, val means: String, val strokes: List<List<Pt>>)

    private fun sign(c: String, m: String, t: String) = Sign(c, m, t.split(';').map { l -> l.trim().split(' ').map { p -> Pt(p.substringBefore(',').toDouble(), p.substringAfter(',').toDouble()) } })

    val SIGNS =
        listOf(
            sign("一", "one", "10,50 90,50"),
            sign("二", "two", "25,30 75,30; 10,75 90,75"),
            sign("三", "three", "20,22 80,22; 25,50 75,50; 10,80 90,80"),
            sign("十", "ten", "10,45 90,45; 50,10 50,92"),
            sign("人", "person", "50,12 42,50 12,88; 48,42 62,68 90,88"),
            sign("大", "big", "12,38 88,38; 50,10 45,52 12,90; 50,42 64,70 90,90"),
            sign("口", "mouth", "22,25 22,82; 22,25 80,25 78,82; 22,78 78,78"),
            sign("日", "sun", "28,12 28,90; 28,12 74,12 74,90; 28,50 74,50; 28,88 74,88"),
            sign("工", "work", "20,20 80,20; 50,20 50,82; 8,82 92,82"),
            sign("土", "earth", "22,38 78,38; 50,10 50,85; 8,85 92,85"),
            sign("山", "mountain", "50,12 50,82; 15,42 15,82 85,82; 85,42 85,84"),
            sign("木", "tree", "10,35 90,35; 50,8 50,94; 48,37 34,62 10,80; 52,37 66,62 90,80"),
        )

    enum class Fault { None, Direction, Order, Shape }

    private fun angle(l: List<Pt>) = atan2(l.last().y - l.first().y, l.last().x - l.first().x)

    private fun near(a: List<Pt>, b: List<Pt>) = a.first().to(b.first()) < 26 && a.last().to(b.last()) < 26

    /** Checks one drawn stroke against the stroke that comes now. */
    fun stroke(s: Sign, at: Int, drawn: List<Pt>): Fault {
        val want = s.strokes[at]
        var turn = abs(angle(drawn) - angle(want))
        if (turn > PI) turn = 2 * PI - turn
        return when {
            near(drawn, want) && turn < PI / 4 -> Fault.None
            near(drawn.reversed(), want) -> Fault.Direction
            s.strokes.drop(at + 1).any { near(drawn, it) } -> Fault.Order
            else -> Fault.Shape
        }
    }

    // ---- Words from places ----

    @Serializable data class Regional(val phrase: String, val means: String, val source: String, val x: Float, val y: Float, val place: String)

    @Serializable data class Book(val sounds: Map<String, List<Int>> = emptyMap(), val gender: Map<String, List<Int>> = emptyMap(), val known: Map<String, Boolean> = emptyMap(), val regional: List<Regional> = emptyList())

    val shelf = Shelf("lang.book", Book.serializer()) { Book() }
}
