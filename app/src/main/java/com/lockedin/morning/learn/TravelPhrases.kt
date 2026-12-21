package com.lockedin.morning.learn

/** Travel phrases for 10 languages. Every language has every key of [Phrases.KEYS]. */
object Phrases {
    /** The English phrases, in the order of the page. */
    val KEYS: List<String> = listOf(
        "Hello", "Please", "Thank you", "Yes", "No", "Excuse me", "Sorry",
        "Where is the toilet?", "Where is the station?", "How much is it?", "Water", "Help!", "The bill, please",
    )

    class Language(val name: String, val note: String, val words: List<String>) {
        fun say(key: String): String = words[KEYS.indexOf(key)]
    }

    val ALL: List<Language> = listOf(
        Language("Spanish", "", listOf(
            "Hola", "Por favor", "Gracias", "Sí", "No", "Perdone", "Lo siento",
            "¿Dónde está el baño?", "¿Dónde está la estación?", "¿Cuánto cuesta?", "Agua", "¡Ayuda!", "La cuenta, por favor")),
        Language("French", "", listOf(
            "Bonjour", "S'il vous plaît", "Merci", "Oui", "Non", "Excusez-moi", "Désolé",
            "Où sont les toilettes ?", "Où est la gare ?", "Combien ça coûte ?", "De l'eau", "Au secours !", "L'addition, s'il vous plaît")),
        Language("German", "", listOf(
            "Hallo", "Bitte", "Danke", "Ja", "Nein", "Entschuldigung", "Es tut mir leid",
            "Wo ist die Toilette?", "Wo ist der Bahnhof?", "Wie viel kostet das?", "Wasser", "Hilfe!", "Die Rechnung, bitte")),
        Language("Italian", "", listOf(
            "Ciao", "Per favore", "Grazie", "Sì", "No", "Mi scusi", "Mi dispiace",
            "Dov'è il bagno?", "Dov'è la stazione?", "Quanto costa?", "Acqua", "Aiuto!", "Il conto, per favore")),
        Language("Portuguese", "Some words differ in Portugal and Brazil. Here, toilet is the Brazil word.", listOf(
            "Olá", "Por favor", "Obrigado (man) / Obrigada (woman)", "Sim", "Não", "Com licença", "Desculpe",
            "Onde fica o banheiro?", "Onde fica a estação?", "Quanto custa?", "Água", "Socorro!", "A conta, por favor")),
        Language("Dutch", "", listOf(
            "Hallo", "Alstublieft", "Dank u wel", "Ja", "Nee", "Pardon", "Sorry",
            "Waar is het toilet?", "Waar is het station?", "Hoeveel kost het?", "Water", "Help!", "De rekening, alstublieft")),
        Language("Japanese (romaji)", "", listOf(
            "Konnichiwa", "Onegaishimasu", "Arigatō", "Hai", "Iie", "Sumimasen", "Gomen nasai",
            "Toire wa doko desu ka?", "Eki wa doko desu ka?", "Ikura desu ka?", "Mizu", "Tasukete!", "Okaikei onegaishimasu")),
        Language("Mandarin (pinyin)", "", listOf(
            "Nǐ hǎo", "Qǐng", "Xièxie", "Shì de", "Bù", "Qǐngwèn", "Duìbuqǐ",
            "Cèsuǒ zài nǎlǐ?", "Huǒchēzhàn zài nǎlǐ?", "Duōshao qián?", "Shuǐ", "Jiùmìng!", "Mǎidān")),
        Language("Turkish", "", listOf(
            "Merhaba", "Lütfen", "Teşekkür ederim", "Evet", "Hayır", "Affedersiniz", "Özür dilerim",
            "Tuvalet nerede?", "İstasyon nerede?", "Ne kadar?", "Su", "Yardım edin!", "Hesap, lütfen")),
        Language("Greek (transliterated)", "", listOf(
            "Yia sou", "Parakaló", "Efcharistó", "Ne", "Óchi", "Signómi", "Lypámai",
            "Poú eínai i toualéta?", "Poú eínai o stathmós?", "Póso káni?", "Neró", "Voítheia!", "O logariasmós, parakaló")),
    )

    /** The phrases of one language that match [query] in English or in the language. All of them for a blank query. */
    fun search(language: Language, query: String): List<Pair<String, String>> {
        val q = Find.plain(query.trim())
        return KEYS.mapIndexed { i, k -> k to language.words[i] }
            .filter { (k, w) -> q.isEmpty() || Find.plain(k).contains(q) || Find.plain(w).contains(q) }
    }
}
