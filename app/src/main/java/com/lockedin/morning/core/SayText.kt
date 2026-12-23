package com.lockedin.morning.core

import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.sqrt

/** Makes a text ready for the human voice: clean words, short parts, and one number for each letter. */
object SayText {
    /** The languages that the human voice speaks. */
    val LANGS = setOf("en", "ko", "ja", "ar", "bg", "cs", "da", "de", "el", "es", "et", "fi", "fr", "hi", "hr", "hu", "id", "it", "lt", "lv", "nl", "pl", "pt", "ro", "ru", "sk", "sl", "sv", "tr", "uk", "vi")

    private val SWAP = mapOf('–' to "-", '‑' to "-", '—' to "-", '_' to " ", '“' to "\"", '”' to "\"", '‘' to "'", '’' to "'", '´' to "'", '`' to "'",
        '[' to " ", ']' to " ", '|' to " ", '/' to " ", '#' to " ", '*' to " ", '•' to " ", '→' to " ", '←' to " ", '\\' to " ", '@' to " at ", '&' to " and ")
    /** Signs of maths, as English words. The model knows only the letters. */
    private val MATHS = listOf("°C" to " degrees", "°" to " degrees", "=" to " equals ", "+" to " plus ", "×" to " times ", "÷" to " divided by ", "²" to " squared", "³" to " cubed", "√" to " the square root of ",
        "π" to " pi ", "≈" to " is about ", "≤" to " is at most ", "≥" to " is at least ", "<" to " is less than ", ">" to " is more than ", "−" to " minus ", "½" to " a half", "¼" to " a quarter", "¾" to " three quarters")
    private val SPACE = Regex("\\s+")
    private val BEFORE = Regex(" +([,.!?;:])")
    private const val END = ".!?;:,'\")]}…。」』】〉》›»"

    /** Words that the voice can say. Empty = there is nothing to say. */
    fun clean(text: String, lang: String = "en"): String {
        val b = StringBuilder()
        val t = if (lang == "en") MATHS.fold(text) { s, (sign, word) -> s.replace(sign, word) } else text.replace('<', ' ').replace('>', ' ')
        var i = 0
        while (i < t.length) {
            val c = t.codePointAt(i); i += Character.charCount(c)
            val swap = if (c < 0x10000) SWAP[c.toChar()] else null
            if (swap != null) b.append(swap)
            else if (c < 0x10000 && Character.getType(c) != Character.OTHER_SYMBOL.toInt() && c !in 0xFE00..0xFE0F && c != 0x200D) b.append(c.toChar())
        }
        val s = b.toString().let { if (lang == "en") it.replace("e.g.", "for example").replace("i.e.", "that is") else it }.replace(SPACE, " ").replace(BEFORE, "$1").trim()
        return if (s.none { it.isLetterOrDigit() }) "" else s
    }

    /** Parts of at most [max] letters, cut after a sentence, else after a comma, else between two words. The first part is short, so the voice starts soon. */
    fun parts(t: String, max: Int = 220, first: Int = 110): List<String> {
        val out = mutableListOf<String>(); var rest = t.trim()
        while (rest.isNotEmpty()) {
            val room = if (out.isEmpty()) first else max
            if (rest.length <= room) { out += rest; break }
            // The end of the last sentence that fits. A point needs a space and then no small letter: "Dr. smith" and "3.5" are not an end.
            fun cut(marks: String, from: Int) = (minOf(room, rest.length - 2) downTo from).firstOrNull { rest[it] in marks && (rest[it] in "。！？、" || (rest[it + 1] == ' ' && rest.getOrNull(it + 2)?.isLowerCase() != true)) }
            val at = cut(".!?…。！？", 12) ?: (minOf(room, rest.length - 1) downTo 12).firstOrNull { rest[it] in ",;:、" && (rest[it] == '、' || rest[it + 1] == ' ') } ?: rest.lastIndexOf(' ', room).takeIf { it >= 12 } ?: (room - 1)
            out += rest.substring(0, at + 1).trim(); rest = rest.substring(at + 1).trim()
        }
        return out.filter { p -> p.any { it.isLetterOrDigit() } }
    }

    /** The numbers of the letters of one part, as the speech model knows them. [index] = the number of each letter, or less than 0. */
    fun ids(part: String, lang: String, index: IntArray): LongArray {
        val t = Normalizer.normalize(part, Normalizer.Form.NFKD).let { if (it.last() in END) it else "$it." }
        return "<$lang>$t</$lang>".map { index.getOrElse(it.code) { -1 } }.filter { it >= 0 }.map { it.toLong() }.toLongArray()
    }

    /** Cuts the silence at both ends (the model makes half a second of it) and gives each sound the same loudness. */
    fun tidy(a: FloatArray, rate: Int): ShortArray {
        val w = rate / 100; val n = a.size / w
        val loud = FloatArray(n) { i -> var s = 0f; for (k in i * w until (i + 1) * w) s += a[k] * a[k]; sqrt(s / w) }
        val from = loud.indexOfFirst { it > 0.005f }; if (from < 0) return ShortArray(rate / 10)
        val to = loud.indexOfLast { it > 0.005f }
        val start = maxOf(0, (from - 5) * w); val end = minOf(a.size, (to + 13) * w)
        // The loudness of the words, not of the rests between them.
        val said = loud.filter { it > 0.02f }.ifEmpty { listOf(1f) }
        val level = sqrt(said.sumOf { (it * it).toDouble() } / said.size).toFloat(); val top = a.maxOf { abs(it) }
        val gain = minOf(0.16f / level, 0.95f / top, 4f).coerceAtLeast(0.1f); val fade = minOf(rate / 100, (end - start) / 2).coerceAtLeast(1)
        return ShortArray(end - start) { i -> (a[start + i] * gain * minOf(1f, i / fade.toFloat(), (end - start - 1 - i) / fade.toFloat()) * 32_767f).coerceIn(-32_767f, 32_767f).toInt().toShort() }
    }

    /** The numbers of a WAV file, [rate] for each second. Null = it is not such a file. */
    fun wav(b: ByteArray, rate: Int): ShortArray? {
        fun int(at: Int) = (b[at].toInt() and 255) or ((b[at + 1].toInt() and 255) shl 8) or ((b[at + 2].toInt() and 255) shl 16) or (b[at + 3].toInt() shl 24)
        fun short(at: Int) = ((b[at].toInt() and 255) or (b[at + 1].toInt() shl 8)).toShort()
        if (b.size < 44 || String(b, 0, 4, Charsets.ISO_8859_1) != "RIFF") return null
        var at = 12; var from = 0; var wide = 0; var ways = 0
        while (at + 8 <= b.size) {
            val name = String(b, at, 4, Charsets.ISO_8859_1); val size = int(at + 4)
            if (name == "fmt ") { ways = short(at + 10).toInt(); from = int(at + 12); wide = short(at + 22).toInt() / 8 }
            if (name == "data") {
                if (from <= 0 || ways <= 0 || wide !in 1..2) return null
                // Some voices do not write the right length.
                val start = at + 8; val n = (if (size in 1..b.size - start) size else b.size - start) / (wide * ways)
                fun value(i: Int) = (start + i.coerceIn(0, n - 1) * wide * ways).let { if (wide == 2) short(it).toFloat() else ((b[it].toInt() and 255) - 128) * 256f }
                if (n == 0) return ShortArray(0)
                return ShortArray((n.toLong() * rate / from).toInt()) { k -> val x = k * from.toDouble() / rate; val i = x.toInt(); val f = (x - i).toFloat(); (value(i) * (1 - f) + value(i + 1) * f).toInt().toShort() }
            }
            if (size < 0) return null
            at += 8 + size + size % 2
        }
        return null
    }
}
