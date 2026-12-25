package com.lockedin.morning.learn.speech

import com.lockedin.morning.learn.kit.Shelf
import kotlinx.serialization.Serializable

/** One sentence for different people, repair of a misunderstanding, and the places where words are missing. */
internal object Register {
    @Serializable data class Pair2(val idea: String, val formal: String = "", val casual: String = "", val formalClip: String = "", val casualClip: String = "", val note: String = "")
    /** [stuck] = how often the learner had no words there. */
    @Serializable data class Place(val name: String, val stuck: Int = 1, val phrases: List<String> = emptyList(), val x: Float = .5f, val y: Float = .5f)
    @Serializable data class State(val pairs: List<Pair2> = emptyList(), val places: List<Place> = emptyList(), val lang: String = "English")
    val shelf = Shelf("register", State.serializer()) { State() }

    private fun set(t: String) = t.split(' ').toSet()
    private val common = mapOf(
        "English" to set("the a an i you he she it we they is are was were do does did not no yes please to of in on at for with my your this that have has had can could would like want what where when how and but or because there here one two three from me sorry mean"),
        "Spanish" to set("el la los las un una yo tú tu usted él ella nosotros es son está están era no sí por favor de en a con para mi su este esta eso tengo tiene puedo quiero quisiera qué dónde cuándo cómo y pero o porque aquí uno dos tres me lo se que perdón digo"),
        "French" to set("le la les un une des je tu vous il elle nous est sont était ne pas non oui s'il plaît de en à avec pour mon ma votre ce cette ça j'ai a ai peux veux voudrais que où quand comment et mais ou parce ici deux trois me du au pardon dire"),
        "German" to set("der die das ein eine einen ich du sie er wir ist sind war nicht nein ja bitte zu von in an auf für mit mein ihr dieser habe hat kann möchte will was wo wann wie und aber oder weil hier eins zwei drei mir es dem den entschuldigung meine"))
    val languages get() = common.keys.toList()
    private fun words(t: String) = Regex("[\\p{L}']+").findAll(t.lowercase()).map { it.value }.toList()
    /** The words that belong to another language and not to [lang]. */
    fun foreign(t: String, lang: String): List<String> { val own = common.getValue(lang); val w = words(t).filter { it !in own }; val other = common.filterKeys { it != lang }.maxByOrNull { (_, s) -> w.count { it in s } } ?: return emptyList(); val hit = w.filter { it in other.value }.distinct(); return if (hit.size >= 2 || hit.size == 1 && words(t).none { it in own }) hit else emptyList() }

    private val polite = mapOf("English" to "please|could you|would you|may i|i would like|excuse me|sir|madam|kindly|thank you|good (morning|afternoon|evening)", "Spanish" to "por favor|usted|quisiera|podría|disculpe|señor|señora|buenos días|buenas (tardes|noches)|gracias", "French" to "s'il vous plaît|vous|voudrais|pourriez|excusez|monsieur|madame|bonjour|bonsoir|merci", "German" to "bitte|sie|könnten|würden|möchte|entschuldigen|herr|frau|guten (morgen|tag|abend)|danke")
    private val loose = mapOf("English" to "hey|hi|gonna|wanna|yeah|cool|guys|mate|stuff|thanks|can i get|n't|what's up", "Spanish" to "hola|oye|tú|tío|vale|guay|qué tal|quiero|dame", "French" to "salut|tu|ouais|cool|t'as|j'veux|ça va|truc|file-moi", "German" to "hey|hi|hallo|du|na|cool|krass|klar|gib|willst|kannste|tschüss")
    private fun hits(p: String, t: String) = Regex("(?<!\\p{L})(?:$p)(?!\\p{L})").findAll(t.lowercase().replace('’', '\'')).map { it.value }.distinct().toList()
    data class Tone(val polite: List<String>, val loose: List<String>, val perSentence: Int) { val score get() = polite.size - loose.size }
    fun tone(t: String, lang: String) = Tone(hits(polite.getValue(lang), t), hits(loose.getValue(lang), t) + if (lang == "English") Regex("\\p{L}+n't|\\p{L}+'(?:ll|re|ve|m|d)\\b").findAll(t.lowercase().replace('’', '\'')).map { it.value }.distinct().toList() else emptyList(), words(t).size / t.split(Regex("[.!?]+")).count { it.isNotBlank() }.coerceAtLeast(1))
    fun compare(formal: String, casual: String, lang: String): List<String> = buildList {
        val f = tone(formal, lang); val c = tone(casual, lang)
        if (f.polite.isNotEmpty()) add("Polite words: ${f.polite.joinToString(", ")}"); if (c.loose.isNotEmpty()) add("Relaxed words: ${c.loose.joinToString(", ")}")
        if (f.perSentence > c.perSentence) add("The formal version has longer sentences: ${f.perSentence} and ${c.perSentence} words.") else if (f.perSentence < c.perSentence) add("The casual version has longer sentences. This is not usual.")
        val same = words(formal).toSet() intersect words(casual).toSet(); if (same.isNotEmpty()) add("In both: ${same.take(8).joinToString(", ")}")
        if (f.score <= c.score) add("Both versions sound alike. Try a polite form of the verb in the formal one.") }

    /** What a person wants, what the other one understands first, and the words that must be in the repair. */
    data class Mix(val scene: String, val opener: Map<String, String>, val wrong: Map<String, String>, val right: Map<String, String>, val need: Map<String, List<String>>, val task: String)
    val mixes = listOf(
        Mix("Station", mapOf("English" to "Good morning. Where would you like to go?", "Spanish" to "Buenos días. ¿Adónde quiere ir?", "French" to "Bonjour. Vous allez où ?", "German" to "Guten Morgen. Wohin möchten Sie?"), mapOf("English" to "One ticket for today, right?", "Spanish" to "Un billete para hoy, ¿verdad?", "French" to "Un billet pour aujourd'hui, c'est ça ?", "German" to "Eine Fahrkarte für heute, richtig?"),
            mapOf("English" to "Ah, for tomorrow. Here you are.", "Spanish" to "Ah, para mañana. Aquí tiene.", "French" to "Ah, pour demain. Voilà.", "German" to "Ach so, für morgen. Bitte sehr."), mapOf("English" to listOf("tomorrow"), "Spanish" to listOf("mañana"), "French" to listOf("demain"), "German" to listOf("morgen")), "Buy a ticket for tomorrow."),
        Mix("Café", mapOf("English" to "Hello! What can I bring you?", "Spanish" to "¡Hola! ¿Qué le traigo?", "French" to "Bonjour ! Qu'est-ce que je vous sers ?", "German" to "Hallo! Was darf ich bringen?"), mapOf("English" to "Tea with milk, coming up.", "Spanish" to "Un té con leche, muy bien.", "French" to "Un thé au lait, très bien.", "German" to "Einen Tee mit Milch, gern."),
            mapOf("English" to "Sorry! Without milk, of course.", "Spanish" to "¡Perdón! Sin leche, claro.", "French" to "Pardon ! Sans lait, bien sûr.", "German" to "Entschuldigung! Ohne Milch, natürlich."), mapOf("English" to listOf("without", "no"), "Spanish" to listOf("sin"), "French" to listOf("sans"), "German" to listOf("ohne", "keine")), "Order tea without milk."),
        Mix("Doctor", mapOf("English" to "Hello. What is the problem?", "Spanish" to "Hola. ¿Qué le pasa?", "French" to "Bonjour. Qu'est-ce qui ne va pas ?", "German" to "Guten Tag. Was fehlt Ihnen?"), mapOf("English" to "So your right hand hurts?", "Spanish" to "¿Entonces le duele la mano derecha?", "French" to "Donc vous avez mal à la main droite ?", "German" to "Also tut die rechte Hand weh?"),
            mapOf("English" to "The left hand. Thank you, I see it now.", "Spanish" to "La izquierda. Gracias, ya lo veo.", "French" to "La main gauche. Merci, je vois.", "German" to "Die linke Hand. Danke, jetzt sehe ich es."), mapOf("English" to listOf("left"), "Spanish" to listOf("izquierda"), "French" to listOf("gauche"), "German" to listOf("linke", "links", "linken")), "Say that your left hand hurts."))
    enum class Turn { FOREIGN, UNCLEAR, FIXED }
    fun repair(m: Mix, t: String, lang: String) = if (foreign(t, lang).isNotEmpty()) Turn.FOREIGN else if (words(t).any { it in m.need.getValue(lang) }) Turn.FIXED else Turn.UNCLEAR

    /** Mila, a character with one memory. Each turn needs the other register. */
    data class Line(val say: String, val formal: Boolean)
    private val talk = listOf(
        Line("Good afternoon. I am the new teacher here. May I ask your name?", true) to Line("Hey, it's me again, Mila from the party! What's your name again?", false),
        Line("Thank you, {name}. Could you tell me what you study?", true) to Line("Right, {name}! So what are you into?", false),
        Line("{topic} is a fine subject. Would you help me to find the library?", true) to Line("{topic}? Cool! Wanna show me the library?", false),
        Line("That is very kind. When would it suit you?", true) to Line("Nice! When do you have time?", false),
        Line("I look forward to {when}. Goodbye, {name}.", true) to Line("OK, see you {when}, {name}!", false))
    fun line(turn: Int, said: List<String>): Line? { val (f, c) = talk.getOrNull(turn) ?: return null; val l = if (turn % 2 == 0) f else c
        fun clean(i: Int, cut: String) = said.getOrNull(i).orEmpty().replace(Regex("(?i)$cut"), "").trim().trimEnd('.', '!', ',').ifBlank { null }
        return l.copy(say = l.say.replace("{name}", clean(0, "^.*?(my name is|i am|i'm|it's|name's)\\s+")?.split(' ')?.take(2)?.joinToString(" ") ?: "you").replace("{topic}", clean(1, "^.*?(i study|i am studying|i'm studying|i like|i'm into|into)\\s+")?.replaceFirstChar(Char::uppercase) ?: "That").replace("{when}", clean(3, "^.*?(on|at|maybe|how about)\\s+(?=\\w)")?.lowercase() ?: "it")) }
    /** Is the answer in the register of this turn? Empty = yes. */
    fun fit(t: String, formal: Boolean): String { val x = tone(t, "English"); return if (formal && x.loose.isNotEmpty()) "Too relaxed for a teacher: ${x.loose.joinToString(", ")}" else if (!formal && x.polite.any { it != "thank you" }) "Too stiff for a friend: ${x.polite.joinToString(", ")}" else if (formal && x.polite.isEmpty()) "Correct, but add one polite word." else "" }

    /** Places with many blocks and few phrases first. */
    fun need(l: List<Place>) = l.sortedByDescending { it.stuck * 2 - it.phrases.size }
}
