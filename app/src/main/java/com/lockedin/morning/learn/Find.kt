package com.lockedin.morning.learn

import java.text.Normalizer

/** Find anything: one search over the things that you made. No Android here, so that tests can check it. */
object Find {
    /** The groups, in the order of the results. */
    enum class Kind(val label: String) {
        Tool("Tools"), Card("Flashcards"), Mistake("Mistakes"), Exam("Exams"), Note("Lessons and notes"), Cheat("Cheat sheets"),
        Homework("Homework"), Thought("Parked thoughts"), Question("Questions for class"), Text("Learn by heart"),
        Plan("Reading plans"), Palace("Memory palaces"), Mnemonic("Memory sentences"), Picture("Picture sets"),
        Letter("Letter to yourself"), Buy("Wait to buy"), Person("Keep in touch"), Bag("Tomorrow's bag"),
        Good("Three good things"), Meal("Meals"), Shopping("Shopping list"), Chore("Chores"),
        Book("Books"), Quote("Quotes"), Challenge("Challenges"),
        Spend("Spending"), Goal("Savings goals"), Bill("Bills"), Care("Pets and plants"), Hobby("Hobbies"),
        Trip("Trips"), KeyDate("Dates to remember"), Upkeep("Car and home"), Map("Mind maps"), Recording("Recordings"), Video("Mini videos"),
    }

    /** [route] = the screen that a tap opens. [body] is searched too. */
    data class Item(val kind: Kind, val title: String, val body: String, val route: String) {
        internal val foldedTitle = plain(title)
        internal val foldedBody = plain(body)
    }
    data class Group(val kind: Kind, val items: List<Item>)

    private val MARKS = Regex("\\p{M}+")

    /** Small letters without accents. */
    fun plain(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").lowercase()

    private val spaces = Regex("\\s+")
    fun words(query: String): List<String> = plain(query).split(spaces).filter { it.isNotEmpty() }

    /** An item matches when each word is in its title or body. Title matches come first. */
    fun search(all: List<Item>, query: String): List<Group> {
        val words = words(query)
        if (words.isEmpty()) return emptyList()
        val titles = mutableMapOf<Kind, MutableList<Item>>()
        val bodies = mutableMapOf<Kind, MutableList<Item>>()
        for (item in all) {
            val group = when {
                words.all { it in item.foldedTitle } -> titles
                words.all { it in item.foldedTitle || it in item.foldedBody } -> bodies
                else -> continue
            }
            group.getOrPut(item.kind) { mutableListOf() }.add(item)
        }
        return Kind.entries.mapNotNull { k ->
            val matches = titles[k].orEmpty() + bodies[k].orEmpty()
            if (matches.isEmpty()) null else Group(k, matches)
        }
    }

    /** The part of [body] to show under the title: around the first word that is found, else the start. */
    fun snippet(body: String, query: String, max: Int = 80): String {
        val flat = body.replace(Regex("\\s+"), " ").trim()
        if (flat.length <= max) return flat
        // Accents can change the length, so this place is close but not always exact.
        val low = plain(flat)
        val at = words(query).map { low.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: 0
        val from = (at - max / 4).coerceIn(0, flat.length - max)
        return (if (from > 0) "…" else "") + flat.substring(from, from + max).trim() + (if (from + max < flat.length) "…" else "")
    }
}
