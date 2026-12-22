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
    data class Item(val kind: Kind, val title: String, val body: String, val route: String)
    data class Group(val kind: Kind, val items: List<Item>)

    private val MARKS = Regex("\\p{M}+")

    /** Small letters without accents. */
    fun plain(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").lowercase()

    fun words(query: String): List<String> = plain(query).split(Regex("\\s+")).filter { it.isNotEmpty() }

    /** An item matches when each word is in its title or body. Title matches come first. */
    fun search(all: List<Item>, query: String): List<Group> {
        val words = words(query)
        if (words.isEmpty()) return emptyList()
        val hits = all.mapNotNull { item ->
            val title = plain(item.title)
            val whole = title + "\n" + plain(item.body)
            if (!words.all { it in whole }) null else item to if (words.all { it in title }) 0 else 1
        }.sortedBy { it.second }.map { it.first }
        return Kind.values().mapNotNull { k -> hits.filter { it.kind == k }.takeIf { it.isNotEmpty() }?.let { Group(k, it) } }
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
