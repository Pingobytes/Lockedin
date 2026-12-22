package com.lockedin.morning.learn

import org.json.JSONObject

/** Speaking practice: sentences in some languages, and the comparison of what the phone heard. All of this is pure. */
object Speak {
    class Language(val tag: String, val name: String, val lines: List<String>)
    data class Line(val text: String, val meaning: String)

    private val MEANING = listOf("Good morning, how are you?", "My name is Anna.", "I would like a coffee, please.", "Where is the train station?", "How much does this cost?", "I do not understand.",
        "Can you speak more slowly, please?", "What time is it?", "The weather is beautiful today.", "I am learning a new language.", "Yesterday I went to the cinema with my friends.", "If I had more time, I would read more books.")

    val LANGUAGES = listOf(
        Language("en-GB", "English", listOf("She sells sea shells by the sea shore.", "The weather is worse than I thought.", "I would rather work through the whole thing.", "Three free throws won the third game.",
            "He usually measures the width and the length.", "Comfortable clothes are on the chair.", "The scientist thoroughly checked the theory.", "Which wristwatches are Swiss wristwatches?",
            "Red lorry, yellow lorry.", "They thought about it throughout the month.", "The rural jury was in a hurry.", "I scream, you scream, we all scream for ice cream.")),
        Language("es-ES", "Spanish", listOf("Buenos días, ¿cómo estás?", "Me llamo Anna.", "Quisiera un café, por favor.", "¿Dónde está la estación de tren?", "¿Cuánto cuesta esto?", "No entiendo.",
            "¿Puede hablar más despacio, por favor?", "¿Qué hora es?", "Hoy hace muy buen tiempo.", "Estoy aprendiendo un idioma nuevo.", "Ayer fui al cine con mis amigos.", "Si tuviera más tiempo, leería más libros.")),
        Language("fr-FR", "French", listOf("Bonjour, comment allez-vous ?", "Je m'appelle Anna.", "Je voudrais un café, s'il vous plaît.", "Où est la gare ?", "Combien ça coûte ?", "Je ne comprends pas.",
            "Pouvez-vous parler plus lentement, s'il vous plaît ?", "Quelle heure est-il ?", "Il fait très beau aujourd'hui.", "J'apprends une nouvelle langue.", "Hier, je suis allé au cinéma avec mes amis.", "Si j'avais plus de temps, je lirais plus de livres.")),
        Language("de-DE", "German", listOf("Guten Morgen, wie geht es Ihnen?", "Ich heiße Anna.", "Ich möchte einen Kaffee, bitte.", "Wo ist der Bahnhof?", "Wie viel kostet das?", "Ich verstehe nicht.",
            "Können Sie bitte langsamer sprechen?", "Wie spät ist es?", "Das Wetter ist heute schön.", "Ich lerne eine neue Sprache.", "Gestern bin ich mit meinen Freunden ins Kino gegangen.", "Wenn ich mehr Zeit hätte, würde ich mehr Bücher lesen.")),
        Language("it-IT", "Italian", listOf("Buongiorno, come sta?", "Mi chiamo Anna.", "Vorrei un caffè, per favore.", "Dov'è la stazione?", "Quanto costa questo?", "Non capisco.",
            "Può parlare più lentamente, per favore?", "Che ore sono?", "Oggi il tempo è bellissimo.", "Sto imparando una nuova lingua.", "Ieri sono andato al cinema con i miei amici.", "Se avessi più tempo, leggerei più libri.")),
        Language("pt-BR", "Portuguese", listOf("Bom dia, como você está?", "Meu nome é Anna.", "Eu gostaria de um café, por favor.", "Onde fica a estação de trem?", "Quanto custa isso?", "Eu não entendo.",
            "Você pode falar mais devagar, por favor?", "Que horas são?", "O tempo está lindo hoje.", "Estou aprendendo uma nova língua.", "Ontem fui ao cinema com meus amigos.", "Se eu tivesse mais tempo, leria mais livros.")),
        Language("nl-NL", "Dutch", listOf("Goedemorgen, hoe gaat het met u?", "Ik heet Anna.", "Ik wil graag een koffie, alstublieft.", "Waar is het station?", "Hoeveel kost dit?", "Ik begrijp het niet.",
            "Kunt u wat langzamer spreken, alstublieft?", "Hoe laat is het?", "Het weer is mooi vandaag.", "Ik leer een nieuwe taal.", "Gisteren ging ik met mijn vrienden naar de bioscoop.", "Als ik meer tijd had, zou ik meer boeken lezen.")),
        Language("ja-JP", "Japanese", listOf("おはようございます。お元気ですか。", "私の名前はアンナです。", "コーヒーをください。", "駅はどこですか。", "これはいくらですか。", "わかりません。",
            "もっとゆっくり話してください。", "今何時ですか。", "今日はとてもいい天気ですね。", "新しい言語を勉強しています。", "昨日友達と映画館に行きました。", "もっと時間があれば、もっと本を読みます。")),
    )
    fun language(tag: String) = LANGUAGES.firstOrNull { it.tag == tag } ?: LANGUAGES[0]

    /** The sentences of [tag]: the built-in ones and then your own. */
    fun lines(tag: String, own: String): List<Line> = language(tag).let { l -> l.lines.mapIndexed { i, t -> Line(t, if (tag.startsWith("en")) "" else MEANING[i]) } } + own(own, tag)

    fun own(json: String, tag: String): List<Line> = try { JSONObject(json.ifBlank { "{}" }).optString(tag).split("\n").filter { it.isNotBlank() }.map { Line(it.substringBefore('\t'), it.substringAfter('\t', "")) } } catch (_: Exception) { emptyList() }
    /** One sentence on each line. "Hola = Hello" also gives the meaning. */
    fun setOwn(json: String, tag: String, text: String): String = (try { JSONObject(json.ifBlank { "{}" }) } catch (_: Exception) { JSONObject() }).put(tag, text.split("\n").map { l ->
        val a = l.replace('\t', ' ').split(Regex("\\s+=\\s+"), 2); a[0].trim().take(200) to a.getOrElse(1) { "" }.trim().take(200) }.filter { it.first.isNotEmpty() }.take(60).joinToString("\n") { (a, b) -> if (b.isEmpty()) a else "$a\t$b" }).toString()

    // ------------------------------------------------------------------ what the phone heard

    enum class Heard { YES, NEARLY, NO }
    /** [parts] = the pieces of the sentence as you see them, with the result of each one. */
    data class Result(val parts: List<Pair<String, Heard>>, val percent: Int, val said: String)

    private fun signs(tag: String) = tag.startsWith("ja") || tag.startsWith("zh")
    private fun plain(w: String) = Find.plain(w.lowercase()).filter { it.isLetterOrDigit() }
    /** Words, or single signs for a language that has no spaces. */
    fun pieces(text: String, tag: String): List<String> = if (signs(tag)) text.filter { !it.isWhitespace() }.map { it.toString() } else text.split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun distance(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val next = IntArray(b.length + 1); next[0] = i
            for (j in 1..b.length) next[j] = minOf(next[j - 1] + 1, row[j] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            row = next
        }
        return row[b.length]
    }
    private fun like(a: String, b: String): Heard = when { a == b -> Heard.YES; a.length >= 3 && distance(a, b) <= maxOf(1, a.length / 3) -> Heard.NEARLY; else -> Heard.NO }

    /** Puts the heard words next to the sentence, in order, so that one missing word does not make the rest wrong. */
    fun compare(sentence: String, said: String, tag: String): Result {
        val shown = pieces(sentence, tag)
        val want = shown.map(::plain)
        val got = pieces(said, tag).map(::plain).filter { it.isNotEmpty() }
        fun points(h: Heard) = when (h) { Heard.YES -> 2; Heard.NEARLY -> 1; Heard.NO -> 0 }
        val best = Array(want.size + 1) { IntArray(got.size + 1) }
        for (i in want.indices.reversed()) for (j in got.indices.reversed()) {
            val p = points(like(want[i], got[j]))
            best[i][j] = maxOf(best[i + 1][j], best[i][j + 1], if (p > 0) p + best[i + 1][j + 1] else 0)
        }
        val marks = Array(want.size) { Heard.NO }
        var i = 0; var j = 0
        while (i < want.size && j < got.size) {
            val h = like(want[i], got[j]); val p = points(h)
            if (p > 0 && best[i][j] == p + best[i + 1][j + 1]) { marks[i] = h; i++; j++ } else if (best[i][j] == best[i + 1][j]) i++ else j++
        }
        val real = want.indices.filter { want[it].isNotEmpty() }
        // Marks alone, for example "?", are not words.
        want.forEachIndexed { k, w -> if (w.isEmpty()) marks[k] = Heard.YES }
        val sum = real.sumOf { points(marks[it]) }
        return Result(shown.mapIndexed { k, w -> w to marks[k] }, if (real.isEmpty()) 0 else sum * 100 / (2 * real.size), said)
    }

    /** The phone gives a few guesses. The best one counts. */
    fun best(sentence: String, guesses: List<String>, tag: String): Result? = guesses.filter { it.isNotBlank() }.map { compare(sentence, it, tag) }.maxByOrNull { it.percent }

    fun bests(json: String): Map<String, Int> = try { JSONObject(json.ifBlank { "{}" }).let { j -> j.keys().asSequence().associateWith { j.getInt(it) } } } catch (_: Exception) { emptyMap() }
    fun setBest(json: String, sentence: String, percent: Int): String = bests(json).let { b ->
        if ((b[sentence] ?: -1) >= percent) json else JSONObject((b + (sentence to percent)).entries.toList().takeLast(400).associate { it.key to it.value }).toString()
    }
    fun word(percent: Int) = when { percent >= 95 -> "Very clear"; percent >= 75 -> "Clear"; percent >= 45 -> "Partly clear"; else -> "Not clear yet" }
}
