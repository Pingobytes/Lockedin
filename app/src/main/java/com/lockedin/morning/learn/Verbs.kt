package com.lockedin.morning.learn

import com.lockedin.morning.App
import org.json.JSONObject
import java.text.Normalizer
import kotlin.random.Random

/**
 * Verb drills: the present tense of 12 common verbs in four languages.
 * Stored as JSON in Settings: {"l": language, "t": type mode, "m": {"es:tener": misses}}.
 */
object Verbs {
    const val QUESTIONS = 10
    const val MAX_MISSES = 9

    /** [word]|[english]|six forms, in the order of the persons. */
    private fun rows(vararg lines: String) = lines.map { line ->
        val (w, e, f) = line.split('|')
        Verb(w, e, f.split(' '))
    }

    data class Verb(val word: String, val english: String, val forms: List<String>)

    enum class Lang(val id: String, val label: String, val persons: List<String>, val verbs: List<Verb>) {
        ES("es", "Spanish", listOf("yo", "tú", "él", "nosotros", "vosotros", "ellos"), rows(
            "ser|to be (who or what)|soy eres es somos sois son",
            "estar|to be (how or where)|estoy estás está estamos estáis están",
            "tener|to have|tengo tienes tiene tenemos tenéis tienen",
            "ir|to go|voy vas va vamos vais van",
            "hacer|to do, to make|hago haces hace hacemos hacéis hacen",
            "poder|to be able to|puedo puedes puede podemos podéis pueden",
            "querer|to want|quiero quieres quiere queremos queréis quieren",
            "decir|to say|digo dices dice decimos decís dicen",
            "venir|to come|vengo vienes viene venimos venís vienen",
            "saber|to know|sé sabes sabe sabemos sabéis saben",
            "hablar|to speak|hablo hablas habla hablamos habláis hablan",
            "comer|to eat|como comes come comemos coméis comen",
        )),
        FR("fr", "French", listOf("je", "tu", "il", "nous", "vous", "ils"), rows(
            "être|to be|suis es est sommes êtes sont",
            "avoir|to have|ai as a avons avez ont",
            "aller|to go|vais vas va allons allez vont",
            "faire|to do, to make|fais fais fait faisons faites font",
            "pouvoir|to be able to|peux peux peut pouvons pouvez peuvent",
            "vouloir|to want|veux veux veut voulons voulez veulent",
            "dire|to say|dis dis dit disons dites disent",
            "venir|to come|viens viens vient venons venez viennent",
            "savoir|to know|sais sais sait savons savez savent",
            "prendre|to take|prends prends prend prenons prenez prennent",
            "parler|to speak|parle parles parle parlons parlez parlent",
            "manger|to eat|mange manges mange mangeons mangez mangent",
        )),
        DE("de", "German", listOf("ich", "du", "er", "wir", "ihr", "sie (they)"), rows(
            "sein|to be|bin bist ist sind seid sind",
            "haben|to have|habe hast hat haben habt haben",
            "werden|to become|werde wirst wird werden werdet werden",
            "gehen|to go|gehe gehst geht gehen geht gehen",
            "kommen|to come|komme kommst kommt kommen kommt kommen",
            "machen|to do, to make|mache machst macht machen macht machen",
            "können|to be able to|kann kannst kann können könnt können",
            "wollen|to want|will willst will wollen wollt wollen",
            "sagen|to say|sage sagst sagt sagen sagt sagen",
            "wissen|to know|weiß weißt weiß wissen wisst wissen",
            "sehen|to see|sehe siehst sieht sehen seht sehen",
            "essen|to eat|esse isst isst essen esst essen",
        )),
        IT("it", "Italian", listOf("io", "tu", "lui", "noi", "voi", "loro"), rows(
            "essere|to be|sono sei è siamo siete sono",
            "avere|to have|ho hai ha abbiamo avete hanno",
            "andare|to go|vado vai va andiamo andate vanno",
            "fare|to do, to make|faccio fai fa facciamo fate fanno",
            "potere|to be able to|posso puoi può possiamo potete possono",
            "volere|to want|voglio vuoi vuole vogliamo volete vogliono",
            "dire|to say|dico dici dice diciamo dite dicono",
            "venire|to come|vengo vieni viene veniamo venite vengono",
            "sapere|to know|so sai sa sappiamo sapete sanno",
            "stare|to stay, to be|sto stai sta stiamo state stanno",
            "parlare|to speak|parlo parli parla parliamo parlate parlano",
            "mangiare|to eat|mangio mangi mangia mangiamo mangiate mangiano",
        )),
    }

    data class State(val lang: Lang = Lang.ES, val type: Boolean = false, val misses: Map<String, Int> = emptyMap()) {
        fun missed(l: Lang, v: Verb) = misses["${l.id}:${v.word}"] ?: 0
    }

    /** One question: the verb and the person. [code] keeps it through a rotation. */
    data class Q(val verb: Int, val person: Int) {
        val code get() = verb * 6 + person
        companion object { fun of(code: Int) = Q(code / 6, code % 6) }
    }

    enum class Grade { RIGHT, NO_ACCENTS, WRONG }

    // ---- Pure helpers ----

    fun read(json: String): State = runCatching {
        val o = JSONObject(json)
        val m = o.optJSONObject("m") ?: JSONObject()
        State(
            Lang.values().firstOrNull { it.id == o.optString("l") } ?: Lang.ES,
            o.optBoolean("t"),
            m.keys().asSequence().associateWith { m.optInt(it).coerceIn(0, MAX_MISSES) }.filterValues { it > 0 },
        )
    }.getOrDefault(State())

    fun write(s: State): String = JSONObject().put("l", s.lang.id).put("t", s.type)
        .put("m", JSONObject().also { m -> s.misses.forEach { (k, v) -> m.put(k, v) } }).toString()

    /** A wrong answer adds one miss to the verb, a right answer takes one away. */
    fun record(s: State, l: Lang, v: Verb, right: Boolean): State {
        val key = "${l.id}:${v.word}"
        val n = (s.missed(l, v) + if (right) -1 else 1).coerceIn(0, MAX_MISSES)
        return s.copy(misses = if (n == 0) s.misses - key else s.misses + (key to n))
    }

    /** The verbs that you miss, the worst first. */
    fun weak(s: State, l: Lang): List<Pair<Verb, Int>> =
        l.verbs.map { it to s.missed(l, it) }.filter { it.second > 0 }.sortedByDescending { it.second }

    /**
     * Ten questions. A verb that you miss has a bigger chance. No verb comes two times in a row or more than
     * three times, and no question comes two times.
     */
    fun quiz(s: State, l: Lang, random: Random): List<Q> {
        val out = mutableListOf<Q>()
        while (out.size < QUESTIONS) {
            val open = l.verbs.indices.filter { i -> i != out.lastOrNull()?.verb && out.count { it.verb == i } < 3 }
            val weights = open.map { 1 + 2 * s.missed(l, l.verbs[it]) }
            var at = random.nextInt(weights.sum())
            var k = 0
            while (at >= weights[k]) { at -= weights[k]; k++ }
            val verb = open[k]
            val person = (0..5).filter { p -> out.none { it.verb == verb && it.person == p } }.random(random)
            out += Q(verb, person)
        }
        return out
    }

    /** The right form and three others of the same verb, mixed. */
    fun options(l: Lang, q: Q, random: Random): List<String> {
        val right = l.verbs[q.verb].forms[q.person]
        val same = l.verbs[q.verb].forms.distinct().filter { it != right }.shuffled(random)
        val more = l.verbs.flatMap { it.forms }.distinct().filter { it != right && it !in same }.shuffled(random)
        return ((same + more).take(3) + right).shuffled(random)
    }

    private val MARKS = Regex("\\p{Mn}+")
    private fun tidy(s: String) = Normalizer.normalize(s, Normalizer.Form.NFC).trim().lowercase().replace('’', '\'').replace(Regex("\\s+"), " ")
    private fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").replace("ß", "ss")

    /** A typed answer. The pronoun in front is allowed ("yo tengo", "j'ai"). */
    fun grade(input: String, right: String, person: String): Grade {
        val pronoun = person.substringBefore(' ')
        var t = tidy(input).trimEnd('.', '!')
        t = when {
            t.startsWith("$pronoun ") -> t.removePrefix("$pronoun ")
            pronoun == "je" && t.startsWith("j'") -> t.removePrefix("j'")
            else -> t
        }.trim()
        return when {
            t == right -> Grade.RIGHT
            plain(t) == plain(right) -> Grade.NO_ACCENTS
            else -> Grade.WRONG
        }
    }

    /** "yo tengo", and "j’ai" for French before a vowel. */
    fun joined(l: Lang, person: Int, form: String): String =
        if (l == Lang.FR && person == 0 && plain(form).first() in "aeiou") "j’$form" else "${l.persons[person]} $form"

    // ---- With Settings ----

    private val s get() = App.settings
    fun state(): State = read(s.verbDrills)
    @Synchronized fun pick(lang: Lang) { s.verbDrills = write(state().copy(lang = lang)) }
    @Synchronized fun mode(type: Boolean) { s.verbDrills = write(state().copy(type = type)) }
    @Synchronized fun answer(l: Lang, v: Verb, right: Boolean) { s.verbDrills = write(record(state(), l, v, right)) }
}
