package com.lockedin.morning.learn.puzzle

import com.lockedin.morning.learn.kit.Shelf
import kotlinx.serialization.Serializable
import org.json.JSONObject

/** Two situations for one principle of the learner's own lesson. The situations differ, the principle stays. */
internal object NewPlace {
    @Serializable data class Ask(val text: String, val options: List<String>)
    @Serializable data class Made(val lesson: String, val name: String, val rule: String, val asks: List<Ask>)
    val shelf = Shelf("newplace", kotlinx.serialization.builtins.ListSerializer(Made.serializer())) { emptyList() }

    fun idea(m: Made) = SameIdea.Idea(m.name, m.rule, m.asks.map { SameIdea.Ask(it.text, it.options) })

    fun prompt(title: String, notes: List<Pair<String, String>>, before: List<String>) = buildString {
        appendLine("A learner finished the lesson “$title”. Notes from the lesson, as question and answer:")
        notes.take(12).forEach { (q, a) -> appendLine("- $q → $a".take(300)) }
        appendLine("Choose ONE principle that these notes support. Write two questions that need this principle.")
        appendLine("Question 1 uses the situation of the lesson. Question 2 uses a different place, different people and different things, but the same principle decides the answer.")
        appendLine("Do not name the principle in a question. Use short sentences. Each question has 3 options, and the FIRST option is the right one.")
        if (before.isNotEmpty()) appendLine("Do not use these principles again: ${before.joinToString("; ")}")
        append("""Answer with JSON only: {"name":"…","rule":"one sentence","asks":[{"text":"…","options":["right","wrong","wrong"]},{"text":"…","options":["right","wrong","wrong"]}]}""")
    }

    private val word = Regex("[\\p{L}]{5,}")
    private fun words(t: String) = word.findAll(t.lowercase()).map { it.value }.toSet()

    /** Null when the answer has the wrong form, or when the second situation is the first one again. */
    fun read(raw: String, lesson: String): Made? = runCatching {
        val o = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1)); val a = o.getJSONArray("asks")
        val asks = (0 until a.length()).map { i -> val q = a.getJSONObject(i); val l = q.getJSONArray("options"); Ask(q.getString("text").trim(), (0 until l.length()).map { l.getString(it).trim() }) }
        val m = Made(lesson, o.getString("name").trim(), o.getString("rule").trim(), asks)
        m.takeIf { it.name.isNotEmpty() && it.rule.isNotEmpty() && asks.size == 2 && asks.all { q -> q.text.length > 15 && q.options.size == 3 && q.options.all(String::isNotEmpty) && q.options.map(String::lowercase).distinct().size == 3 } && different(asks[0].text, asks[1].text) && asks.none { q -> m.name.lowercase() in q.text.lowercase() } }
    }.getOrNull()

    fun different(a: String, b: String): Boolean { val x = words(a); val y = words(b); val all = minOf(x.size, y.size); return all == 0 && a != b || all > 0 && x.count { it in y } * 2 < all }
}
