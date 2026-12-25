package com.lockedin.morning.learn.quiz

import com.lockedin.morning.learn.Ai
import com.lockedin.morning.learn.Typed
import com.lockedin.morning.learn.Workflows
import org.json.JSONArray
import org.json.JSONObject

/** Finds the sentence in a source that is nearest to an answer. It compares words. It does not judge the meaning. */
internal object Evidence {
    data class Line(val text: String, val sec: Int = -1)

    private val small =
        "the a an and or of to in on at for with from by as is are was were be been it its this that these those you your they their he she his her we our not no do does did have has had will would can could should what which who when where why how than then into about more most some any all one if but so because"
            .split(' ')
            .toSet()

    /** Words that carry the meaning, without common endings. */
    fun keys(s: String): Set<String> =
        Typed.norm(s).split(' ').filter { it.isNotEmpty() && it !in small && (it.length > 2 || it.any(Char::isDigit)) }.map(::root).toSet()

    private fun root(w: String): String {
        for (end in listOf("ing", "ed", "es", "s")) if (w.length - end.length >= 4 && w.endsWith(end)) return w.dropLast(end.length).trimEnd('e')
        return if (w.length > 4) w.trimEnd('e') else w
    }

    /** Captions often have no full stops, so a long piece is cut after 40 words. */
    fun split(text: String, sec: Int = -1): List<Line> =
        text.split(Regex("(?<=[.!?])\\s+|\\n+")).flatMap { it.trim().split(Regex("\\s+")).chunked(40) }.map { it.joinToString(" ") }.filter { it.isNotBlank() }.map { Line(it, sec) }

    fun lines(cues: List<Workflows.Cue>) = cues.flatMap { split(it.text, it.sec) }

    /** The sentence with at least 60% of the key words of [answer]. The words of [question] decide between equal sentences. */
    fun nearest(lines: List<Line>, question: String, answer: String): Line? {
        val want = keys(answer)
        if (want.isEmpty()) return null
        val hint = keys(question)
        return lines
            .map { l ->
                val have = keys(l.text)
                Triple(l, want.count { it in have } / want.size.toDouble(), hint.count { it in have } / hint.size.coerceAtLeast(1).toDouble())
            }
            .filter { it.second >= .6 }
            .maxByOrNull { it.second + it.third }
            ?.first
    }

    /** A question about [answer] has a source only when a sentence has the words of the answer and a word of the question. */
    fun linked(lines: List<Line>, question: String, answer: String): Line? =
        nearest(lines, question, answer)?.takeIf { l ->
            val have = keys(l.text)
            val rest = keys(question) - keys(answer)
            rest.isEmpty() || rest.any { it in have }
        }
}

/** What a question asks you to do. The label comes from its words, so it is a guess. */
internal enum class Skill(val label: String, private val rule: Regex) {
    Apply("Use it", Regex("you're in|you are in|imagine|suppose|scenario|your friend|what should you|which should you|what would you", RegexOption.IGNORE_CASE)),
    Why("Reasons", Regex("\\bwhy\\b|\\breason\\b|\\bcauses?\\b|because", RegexOption.IGNORE_CASE)),
    Compare("Compare", Regex("\\bdiffer|\\bcompared?\\b|\\bversus\\b|\\bthan\\b|\\bunlike\\b", RegexOption.IGNORE_CASE)),
    Order("Steps", Regex("\\bfirst\\b|\\bnext\\b|\\bafter\\b|\\bbefore\\b|\\bsteps?\\b|\\border\\b", RegexOption.IGNORE_CASE)),
    Number("Numbers", Regex("how many|how much|how long|how far|how old|percent|what year|calculate", RegexOption.IGNORE_CASE)),
    Fact("Facts", Regex(""));

    companion object {
        fun of(question: String) = entries.first { it.rule.containsMatchIn(question) }
    }
}

/** Pairs that the learner mixed up: the right answer and the answer that they gave. */
internal object MixUps {
    const val MAX = 200

    data class Pair(val key: String, val given: String, val n: Int = 1)

    private fun same(a: String, b: String) = Typed.norm(a) == Typed.norm(b)

    fun add(all: List<Pair>, key: String, given: String): List<Pair> {
        if (key.isBlank() || given.isBlank() || same(key, given) || key.length > 160 || given.length > 160) return all
        val old = all.find { same(it.key, key) && same(it.given, given) }
        return (all.filter { it !== old } + Pair(key.trim(), given.trim(), (old?.n ?: 0) + 1)).takeLast(MAX)
    }

    /** Answers that the learner confused with [key], in both directions, the most frequent first. */
    fun of(all: List<Pair>, key: String): List<String> =
        all.mapNotNull { if (same(it.key, key)) it.given to it.n else if (same(it.given, key)) it.key to it.n else null }.sortedByDescending { it.second }.map { it.first }.distinctBy(Typed::norm)

    /** Puts one old mix-up in the place of a wrong option. The number of options and the right answer stay the same. */
    fun use(q: Ai.Mcq, all: List<Pair>): Ai.Mcq {
        val new = of(all, q.options[q.answer]).firstOrNull { x -> q.options.none { same(it, x) } } ?: return q
        val at = q.options.indices.lastOrNull { it != q.answer } ?: return q
        return q.copy(options = q.options.toMutableList().also { it[at] = new })
    }

    fun read(json: String): List<Pair> =
        runCatching {
            val a = JSONArray(json)
            List(a.length()) { a.getJSONObject(it).run { Pair(getString("k"), getString("g"), optInt("n", 1)) } }
        }.getOrDefault(emptyList())

    fun write(all: List<Pair>): String = JSONArray().also { a -> all.forEach { a.put(JSONObject().put("k", it.key).put("g", it.given).put("n", it.n)) } }.toString()

    // ---- On this phone. Nothing is saved before the learner allows it. ----

    val on get() = Workflows.local.getBoolean("quiz.mixups", false)

    fun load() = if (on) read(Workflows.local.getString("quiz.mixed", "").orEmpty()) else emptyList()

    fun note(key: String, given: String) {
        if (on) Workflows.local.edit().putString("quiz.mixed", write(add(load(), key, given))).apply()
    }
}

/** Questions that the learner put outside their syllabus. They do not come back. */
internal object Outside {
    private fun id(q: String) = Typed.norm(q).take(200)

    private fun all() = Workflows.local.getStringSet("quiz.outside", emptySet()).orEmpty()

    fun has(q: String) = id(q) in all()

    fun add(q: String) = Workflows.local.edit().putStringSet("quiz.outside", all() + id(q)).apply()

    fun remove(q: String) = Workflows.local.edit().putStringSet("quiz.outside", all() - id(q)).apply()
}
