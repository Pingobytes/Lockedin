package com.lockedin.morning.learn.quiz

import com.lockedin.morning.learn.Typed
import com.lockedin.morning.learn.Workflows
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

/** Spelling groups that count as one word, for example "colour" and "color". */
internal object Spelling {
    val common =
        listOf("colour color", "centre center", "metre meter", "litre liter", "fibre fiber", "behaviour behavior", "analyse analyze", "organise organize", "defence defense", "grey gray", "aluminium aluminum", "sulphur sulfur", "tyre tire", "programme program", "catalogue catalog")
            .map { it.split(' ') }

    fun fold(text: String, groups: List<List<String>>): String {
        if (groups.isEmpty()) return text
        val to = groups.flatMap { g -> g.map { it.lowercase() to g[0].lowercase() } }.toMap()
        return Regex("[\\p{L}\\p{M}'’-]+").replace(text) { to[it.value.lowercase()] ?: it.value }
    }

    /** "colour = color" or "colour, color". One word on each side. */
    fun group(line: String): List<String>? =
        line.split('=', ',', '/').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.takeIf { g -> g.size in 2..5 && g.all { ' ' !in it && it.length <= 40 } }

    fun load() = Workshop.load().spelling
}

/** The learner's own questions, with the sources that prove the answers. */
internal data class Workshop(val sources: List<Source> = emptyList(), val items: List<Own> = emptyList(), val spelling: List<List<String>> = emptyList()) {
    data class Source(val id: Long, val title: String, val text: String)

    /** [quotes] has one sentence for each answer, or "" when the source does not name that answer. */
    data class Own(
        val id: Long,
        val q: String,
        val answers: List<String>,
        val source: Long = 0,
        val quotes: List<String> = emptyList(),
        /** The answer must use the unit of the key. */
        val exactUnit: Boolean = false,
        /** The easier question that this one grew from. */
        val from: Long = 0,
        val right: Int = 0,
        val wrong: Int = 0,
    )

    data class Change(val answer: String, val before: String, val now: String)

    enum class Mark { Right, Other, Converted, Unit, Close, Wrong }

    private fun quote(source: Long, answer: String): String {
        val want = " " + Typed.norm(Spelling.fold(answer, spelling)) + " "
        if (want.isBlank()) return ""
        return sources.find { it.id == source }?.let { s -> Evidence.split(s.text).firstOrNull { want in " " + Typed.norm(Spelling.fold(it.text, spelling)) + " " }?.text }.orEmpty()
    }

    fun nextId() = (sources.map { it.id } + items.map { it.id }).maxOrNull()?.plus(1) ?: 1L

    /** Saves the question and links each answer to its sentence. */
    fun put(o: Own): Workshop {
        val clean = o.answers.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy(Typed::norm).take(6)
        val new = o.copy(q = o.q.trim(), answers = clean, quotes = clean.map { quote(o.source, it) })
        return copy(items = if (items.any { it.id == o.id }) items.map { if (it.id == o.id) new else it } else items + new)
    }

    fun put(s: Source) = copy(sources = if (sources.any { it.id == s.id }) sources.map { if (it.id == s.id) s else it } else sources + s)

    fun drop(id: Long) = copy(sources = sources.filter { it.id != id }, items = items.filter { it.id != id }.map { if (it.from == id) it.copy(from = 0) else it })

    /** The first answer always counts. Each extra answer needs a sentence in the source. */
    fun credited(o: Own) = o.answers.filterIndexed { i, _ -> i == 0 || o.quotes.getOrNull(i).orEmpty().isNotEmpty() }

    fun unproven(o: Own) = o.quotes.firstOrNull().isNullOrEmpty()

    /** Sentences that proved an answer and are no longer in the source. The question waits until the learner checks it. */
    fun changes(o: Own): List<Change> {
        val lines = sources.find { it.id == o.source }?.let { Evidence.split(it.text) }.orEmpty()
        return o.answers.indices.mapNotNull { i ->
            val old = o.quotes.getOrNull(i).orEmpty()
            if (old.isEmpty() || lines.any { it.text == old }) return@mapNotNull null
            val k = Evidence.keys(old)
            val now = lines.maxByOrNull { l -> (Evidence.keys(l.text) intersect k).size }?.takeIf { (Evidence.keys(it.text) intersect k).size * 3 >= k.size }
            Change(o.answers[i], old, now?.text.orEmpty())
        }
    }

    fun ready() = items.filter { changes(it).isEmpty() }

    fun mark(o: Own, given: String): Mark {
        val amount = Units.read(given)
        var best = Mark.Wrong
        credited(o).forEachIndexed { i, key ->
            val want = Units.read(key)
            val m =
                if (amount != null && want != null)
                    when (Units.compare(amount, want)) {
                        Units.Fit.Same -> if (i == 0) Mark.Right else Mark.Other
                        Units.Fit.Converted -> if (o.exactUnit) Mark.Unit else Mark.Converted
                        Units.Fit.NoUnit -> if (amount.value == want.value) Mark.Unit else Mark.Wrong
                        Units.Fit.Different -> Mark.Wrong
                    }
                else if (want != null) Mark.Wrong
                else
                    when (Typed.score(Spelling.fold(given, spelling), Spelling.fold(key, spelling))) {
                        Typed.RIGHT -> if (i == 0) Mark.Right else Mark.Other
                        Typed.CLOSE -> Mark.Close
                        else -> Mark.Wrong
                    }
            if (m < best) best = m
        }
        return best
    }

    /** Up to three wrong options: old mix-ups first, then answers to other questions. */
    fun options(o: Own, mixed: List<MixUps.Pair>, random: Random): List<String> {
        val ok = o.answers.map { Typed.norm(Spelling.fold(it, spelling)) }.toSet()
        val wrong =
            (MixUps.of(mixed, o.answers[0]) + items.filter { it.id != o.id }.shuffled(random).map { it.answers[0] })
                .filter { Typed.norm(Spelling.fold(it, spelling)) !in ok && mark(o, it) > Mark.Unit }
                .distinctBy(Typed::norm)
                .take(3)
        return (wrong + o.answers[0]).shuffled(random)
    }

    fun answered(id: Long, right: Boolean) = copy(items = items.map { if (it.id != id) it else if (right) it.copy(right = it.right + 1) else it.copy(wrong = it.wrong + 1) })

    fun json(): String =
        JSONObject()
            .put("sources", JSONArray().also { a -> sources.forEach { a.put(JSONObject().put("i", it.id).put("t", it.title).put("x", it.text)) } })
            .put("spelling", JSONArray().also { a -> spelling.forEach { a.put(JSONArray(it)) } })
            .put(
                "items",
                JSONArray().also { a ->
                    items.forEach { a.put(JSONObject().put("i", it.id).put("q", it.q).put("a", JSONArray(it.answers)).put("s", it.source).put("e", JSONArray(it.quotes)).put("u", it.exactUnit).put("f", it.from).put("r", it.right).put("w", it.wrong)) }
                },
            )
            .toString()

    fun save() = Workflows.local.edit().putString("workshop", json()).apply()

    companion object {
        private fun strings(a: JSONArray) = List(a.length()) { a.getString(it) }

        fun read(json: String): Workshop =
            runCatching {
                val o = JSONObject(json)
                fun <T> list(key: String, f: (JSONArray, Int) -> T) = o.getJSONArray(key).let { a -> List(a.length()) { f(a, it) } }
                Workshop(
                    list("sources") { a, i -> a.getJSONObject(i).run { Source(getLong("i"), getString("t"), getString("x")) } },
                    list("items") { a, i ->
                        a.getJSONObject(i).run { Own(getLong("i"), getString("q"), strings(getJSONArray("a")), optLong("s"), strings(getJSONArray("e")), optBoolean("u"), optLong("f"), optInt("r"), optInt("w")) }
                    },
                    list("spelling") { a, i -> strings(a.getJSONArray(i)) },
                )
            }.getOrDefault(Workshop())

        fun load() = read(Workflows.local.getString("workshop", "").orEmpty())
    }
}
