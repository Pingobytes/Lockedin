package com.lockedin.morning.learn

import kotlin.math.ceil
import kotlin.math.roundToInt

/** A text one word at a time. All of this is pure. */
object FastRead {
    const val MAX_TEXT = 60_000
    const val MAX_WORD = 14
    const val MIN_WPM = 100
    const val MAX_WPM = 700
    const val NONE = 0
    const val COMMA = 1
    const val SENTENCE = 2
    const val PARAGRAPH = 3

    data class Token(val text: String, val pause: Int = NONE)

    private val SPACE = Regex("[\\s\\u00A0]+")
    private val AFTER_DASH = Regex("(?<=[—–]|--)(?![—–-])")
    /** A blank line, or a new line after the end of a sentence. PDF lines that only wrap stay together. */
    private val BREAK = Regex("\\n\\s*\\n|(?<=[.!?…:][\"'”’)\\]]{0,2})[ \\t\\r]*\\n")

    fun split(text: String): List<Token> {
        val out = mutableListOf<Token>()
        text.take(MAX_TEXT).split(BREAK).forEach { para ->
            val start = out.size
            para.split(SPACE).flatMap { it.split(AFTER_DASH) }.filter { it.isNotEmpty() }.forEach { w ->
                if (w.none { it.isLetterOrDigit() || it.isSurrogate() || Character.getType(it) == Character.OTHER_SYMBOL.toInt() }) {
                    // A lone dash or mark is not a word: it only makes a short stop.
                    if (out.size > start && out.last().pause == NONE) out[out.lastIndex] = out.last().copy(pause = pauseOf(w).coerceAtLeast(COMMA))
                } else {
                    val parts = cut(w)
                    parts.forEachIndexed { i, p -> out.add(Token(p, if (i == parts.lastIndex) pauseOf(w) else NONE)) }
                }
            }
            if (out.size > start) out[out.lastIndex] = out.last().copy(pause = PARAGRAPH)
        }
        return out
    }

    private fun cut(word: String): List<String> {
        val out = mutableListOf<String>()
        var rest = word
        while (rest.length > MAX_WORD) {
            var at = MAX_WORD - 1
            // Do not cut a letter in two.
            while (at > 1 && (rest[at].isLowSurrogate() || Character.getType(rest[at]) == Character.NON_SPACING_MARK.toInt())) at--
            val head = rest.substring(0, at)
            out.add(if (head.endsWith("-")) head else "$head-")
            rest = rest.substring(at)
        }
        out.add(rest)
        return out
    }

    private fun pauseOf(w: String): Int = when (w.trimEnd('"', '\'', '”', '’', ')', ']', '»').lastOrNull()) {
        '.', '!', '?', '…', '。' -> SENTENCE
        ',', ';', ':', '—', '–', '-' -> if (w.endsWith("-") && !w.endsWith("--")) NONE else COMMA
        else -> NONE
    }

    /** The letter that the eye rests on: about 35% into the word, punctuation not counted. */
    fun focus(word: String): Int {
        val first = word.indexOfFirst { it.isLetterOrDigit() }
        if (first < 0) return 0
        val last = word.indexOfLast { it.isLetterOrDigit() }
        val i = first + ((last - first) * 0.35f).roundToInt()
        return if (i > 0 && word[i].isLowSurrogate()) i - 1 else i
    }

    private fun weight(t: Token): Float {
        val long = 1f + 0.06f * maxOf(0, t.text.length - 6)
        return long * when (t.pause) { COMMA -> 1.5f; SENTENCE -> 2.2f; PARAGRAPH -> 2.5f; else -> 1f }
    }

    fun meanWeight(tokens: List<Token>): Float = if (tokens.isEmpty()) 1f else (tokens.sumOf { weight(it).toDouble() } / tokens.size).toFloat()

    /**
     * The time for one word. The weights are divided by their [mean], so the whole text keeps the chosen speed.
     * [since] counts the words since you pressed play: the first 3 are slower.
     */
    fun millis(t: Token, wpm: Int, mean: Float, since: Int = 3): Long {
        val soft = if (since < 3) 1.6f - 0.2f * since else 1f
        return (60_000f / wpm.coerceIn(MIN_WPM, MAX_WPM) * weight(t) / mean * soft).toLong()
    }

    fun minutesLeft(total: Int, at: Int, wpm: Int): Int = ceil(maxOf(0, total - at) / wpm.coerceIn(MIN_WPM, MAX_WPM).toDouble()).toInt()

    /** The first and last word of the sentence around [at], at most 30 words to each side. */
    fun sentence(tokens: List<Token>, at: Int): IntRange {
        if (tokens.isEmpty()) return IntRange.EMPTY
        val i = at.coerceIn(0, tokens.lastIndex)
        var from = i
        while (from > 0 && i - from < 30 && tokens[from - 1].pause < SENTENCE) from--
        var to = i
        while (to < tokens.lastIndex && to - i < 30 && tokens[to].pause < SENTENCE) to++
        return from..to
    }
}
