package com.lockedin.morning.learn

/** The calm home screen: which apps it shows and how you find the others. No Android here, so that tests can check it. */
object Launcher {
    const val MAX = 6

    private fun plain(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

    /** How well [name] fits what you typed: 0 = best, null = not at all. "ca" finds Calendar and Camera, "gm" finds Google Maps. */
    fun rank(typed: String, name: String): Int? {
        val q = plain(typed); val n = plain(name)
        if (q.isEmpty()) return 0
        val words = n.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        return when {
            n == q -> 0
            n.startsWith(q) -> 1
            words.any { it.startsWith(q) } -> 2
            q.length > 1 && words.joinToString("") { it.take(1) }.startsWith(q) -> 3
            q in n -> 4
            else -> null
        }
    }

    /** The apps that fit, the best first. [names] is in alphabetical order. */
    fun <T> find(typed: String, all: List<T>, name: (T) -> String): List<T> =
        all.mapNotNull { a -> rank(typed, name(a))?.let { it to a } }.sortedBy { it.first }.map { it.second }

    /** The saved apps that are still on the phone. With nothing saved, [first] is used. */
    fun shown(saved: String, first: List<String>, installed: Set<String>): List<String> =
        saved.split(',').filter { it.isNotEmpty() }.ifEmpty { first }.filter { it in installed }.distinct().take(MAX)
}
