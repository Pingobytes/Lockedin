package com.lockedin.morning.learn.exam

import com.lockedin.morning.learn.Formula
import com.lockedin.morning.learn.PracticeDesk.Prompt
import com.lockedin.morning.learn.SkillBook
import com.lockedin.morning.learn.kit.Shelf
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The rules behind the exam lab. All marks come from the learner or from a clear rule. */
internal object ExamLab {
    /** [state]: 0 new, 1 shaky, 2 known. [page] is the index of the photo. */
    @Serializable data class Skill(val name: String, val page: Int, val state: Int = 0)

    @Serializable data class Syllabus(val id: Long, val name: String, val photos: List<String> = emptyList(), val skills: List<Skill> = emptyList())

    @Serializable data class Support(val what: String, val day: Long, val state: String = "Asked", val tests: List<String> = emptyList(), val note: String = "")

    @Serializable data class Slide(val file: String, val lines: List<Line> = emptyList())

    /** [size] is the height of the letters as a part of the slide height. */
    @Serializable data class Line(val text: String, val size: Float)

    /** [level] from 1 (easy) to 3 (hard). */
    @Serializable data class Item(val task: String, val marks: Int, val topic: String, val level: Int, val answer: String)

    @Serializable data class Tool(val name: String, val formula: String, val clues: String)

    @Serializable data class Page(val file: String, val question: Int, val marks: Int = -1)

    @Serializable data class Variant(val task: String, val solution: String, val points: List<String>, val tries: List<Int> = emptyList())

    @Serializable
    data class Book(
        val syllabi: List<Syllabus> = emptyList(),
        val supports: List<Support> = emptyList(),
        val slides: List<Slide> = emptyList(),
        val tools: List<Tool> = emptyList(),
        val pages: List<Page> = emptyList(),
        val variants: List<Variant> = emptyList(),
    )

    val shelf = Shelf("examlab", Book.serializer()) { Book() }

    // Syllabus photos

    private val bullet = Regex("""^\s*(?:[•\-–*▪●]|\(?\d{1,2}(?:\.\d{1,2})*[.)]?|\(?[a-z][.)])\s+""", RegexOption.IGNORE_CASE)

    /** Lines that look like a skill or a topic. The learner edits the list. */
    fun skills(text: String, page: Int): List<Skill> =
        text.lines().flatMap { it.split(Regex("""\s[•▪●]\s|;\s""")) }.map { it.replace(bullet, "").trim().trimEnd('.', ',', ';') }
            .filter { l -> l.length in 4..160 && l.count { it.isLetter() } * 2 > l.length && !Regex("""(?i)^(page|syllabus|contents|version|copyright|©).{0,20}$""").matches(l) }
            .distinctBy { it.lowercase() }.map { Skill(it.replaceFirstChar(Char::uppercase), page) }

    private val dull = setOf("the", "and", "for", "with", "from", "that", "this", "use", "using", "their", "of", "to", "in", "a", "an", "is", "are", "by", "on", "or", "be", "what", "how", "why", "when", "which", "your", "you", "its", "it", "as", "at")

    fun words(s: String): Set<String> = Regex("""\p{L}{2,}""").findAll(s.lowercase()).map { it.value }.filter { it !in dull }.map(::stem).toSet()

    /** A small stem, so that "equations" and "equation" are equal. */
    internal fun stem(w: String): String = when {
        w.length > 5 && w.endsWith("ies") -> w.dropLast(3) + "y"
        w.length > 6 && w.endsWith("ing") -> w.dropLast(3).let { if (it.length > 3 && it.last() == it[it.length - 2]) it.dropLast(1) else it }
        w.length > 4 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
        else -> w
    }

    fun alike(a: String, b: String): Float {
        val x = words(a); val y = words(b)
        return if (x.isEmpty() || y.isEmpty()) 0f else (x intersect y).size / minOf(x.size, y.size).toFloat()
    }

    data class Bridge(val fresh: List<Skill>, val shaky: List<Skill>, val same: List<Skill>)

    /** What the new course has and the old course did not have. */
    fun bridge(old: List<Skill>, new: List<Skill>): Bridge {
        val m = new.map { n -> n to old.filter { alike(it.name, n.name) >= .6f }.maxByOrNull { alike(it.name, n.name) } }
        return Bridge(m.filter { it.second == null }.map { it.first }, m.filter { it.second != null && it.second!!.state < 2 }.map { it.first }, m.filter { it.second?.state == 2 }.map { it.first })
    }

    // Slides

    /** The angle of a letter at the eye, in arc minutes. Text needs about 20 for comfort, and under 10 most people cannot read it. */
    fun angle(size: Float, screenMetres: Float, distance: Float) = Math.toDegrees(2 * atan(size * screenMetres / 2.0 / distance)) * 60

    fun farthest(size: Float, screenMetres: Float, need: Double = 20.0) = size * screenMetres / (2 * kotlin.math.tan(Math.toRadians(need / 60) / 2))

    // Adaptive mock

    data class Done(val item: Item, val got: Int, val sec: Int)

    fun items(text: String): List<Item> = text.lines().map { l -> l.split('|').map { it.trim() } }.filter { it[0].isNotEmpty() }.map { p ->
        Item(p[0], p.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 50) ?: 1, p.getOrNull(2).orEmpty().ifEmpty { "General" }, p.getOrNull(3)?.toIntOrNull()?.coerceIn(1, 3) ?: 2, p.getOrNull(4).orEmpty())
    }

    /** "Algebra 40" on each line. The result adds up to 1. */
    fun weights(text: String): Map<String, Float> {
        val m = text.lines().mapNotNull { l -> Regex("""^(.+?)[\s:|]+(\d+(?:\.\d+)?)\s*%?$""").find(l.trim())?.let { it.groupValues[1].trim() to it.groupValues[2].toFloat() } }.filter { it.second > 0 }.toMap()
        val sum = m.values.sum()
        return m.mapValues { it.value / sum }
    }

    /** The topic that is most behind its weight goes next. The level follows the last answer in that topic. Null = the marks or the questions are used. */
    fun next(pool: List<Item>, weights: Map<String, Float>, done: List<Done>, total: Int): Item? {
        val used = done.map { it.item }.toSet()
        val spent = done.sumOf { it.item.marks }
        val left = pool.filter { it !in used && it.marks <= total - spent }
        fun gap(t: String) = (weights.entries.find { it.key.equals(t, true) }?.value ?: 0f) * total - done.filter { it.item.topic.equals(t, true) }.sumOf { it.item.marks }
        val topic = left.map { it.topic }.distinctBy { it.lowercase() }.filter { gap(it) > 0 }.maxByOrNull { gap(it) } ?: return null
        val last = done.lastOrNull { it.item.topic.equals(topic, true) }
        val want = if (last == null) 2 else (last.item.level + if (last.got * 10 >= last.item.marks * 7) 1 else if (last.got * 10 < last.item.marks * 4) -1 else 0).coerceIn(1, 3)
        return left.filter { it.topic.equals(topic, true) }.minWith(compareBy({ abs(it.level - want) }, { it.marks > gap(topic) + 2 }))
    }

    // Optional sections

    /** The app counts only the first [allowed] answers, as many exams do. */
    fun counted(answered: List<Int>, marks: List<Int>, allowed: Int, best: Boolean): Int = answered.map { marks.getOrElse(it) { 0 } }.let { l -> (if (best) l.sortedDescending() else l).take(allowed).sum() }

    // After the last mark

    fun sentences(s: String): List<String> = s.split(Regex("""(?<=[.!?])\s+|\n+""")).map { it.trim() }.filter { it.isNotEmpty() }

    /** [marked]: the sentences that earned a mark. Gives the words after the last one and all words. */
    fun after(answer: String, marked: Set<Int>): Pair<Int, Int> {
        val n = sentences(answer).map { it.split(Regex("\\s+")).size }
        val last = marked.filter { it in n.indices }.maxOrNull() ?: return 0 to n.sum()
        return n.drop(last + 1).sum() to n.sum()
    }

    // Second instruction

    private val verbs = "describe|explain|state|calculate|compare|evaluate|justify|identify|suggest|list|define|discuss|give|outline|show|draw|sketch|name|find|write|analyse|analyze|determine|prove|estimate|predict|comment|label|solve|propose|contrast|assess|summarise|summarize"
    private val cut = Regex("""(?i)(?:(?<=[.?;:])\s+|,?\s+(?:and|then|and then)\s+(?:also\s+)?)(?=(?:$verbs)\b)|(?<=\?)\s+""")

    fun orders(task: String): List<String> = task.split(cut).map { it.trim().trimEnd(',') }.filter { it.isNotEmpty() }

    private val why = Regex("""(?i)\b(because|since|so that|therefore|as a result|this means|due to|leads? to|causes?|hence|so)\b""")

    /** The instructions for which the answer shows no sign. This is a hint: only a reader can be sure. */
    fun missed(task: String, answer: String): List<String> {
        val o = orders(task)
        if (o.size < 2 || answer.isBlank()) return if (answer.isBlank()) o else emptyList()
        val a = words(answer)
        val count = sentences(answer).size
        return o.filterIndexed { i, part ->
            val verb = Regex("(?i)\\b($verbs)\\b").find(part)?.value?.lowercase().orEmpty()
            val others = o.filterIndexed { k, _ -> k != i }.flatMap { words(it) }.toSet()
            val own = words(part).filter { it !in others && !Regex("(?i)$verbs").matches(it) && it != stem(verb) }
            when {
                verb in setOf("explain", "justify") -> !why.containsMatchIn(answer)
                verb in setOf("calculate", "estimate", "determine") -> answer.none { it.isDigit() }
                verb in setOf("compare", "contrast") -> !Regex("(?i)\\b(than|while|whereas|both|but|unlike|however|more|less)\\b").containsMatchIn(answer)
                own.isEmpty() -> i >= count
                else -> i > 0 && own.none { it in a }
            }
        }
    }

    // Formulas

    private val symbol = Regex("""\p{L}+""")

    /** Tools with a clue in the task that the answer does not use. */
    fun unused(tools: List<Tool>, task: String, answer: String): List<Tool> {
        val t = words(task); val low = task.lowercase()
        return tools.filter { f ->
            val clue = f.clues.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            clue.any { c -> low.contains(c) || words(c).let { w -> w.isNotEmpty() && t.containsAll(w) } } && !uses(f, answer)
        }
    }

    fun uses(f: Tool, answer: String): Boolean {
        val a = answer.replace(" ", "")
        if (f.name.length > 3 && answer.contains(f.name, true) || a.contains(f.formula.replace(" ", ""), true)) return true
        val parts = f.formula.split('=')
        val left = parts[0].trim()
        if (parts.size < 2 || left.isEmpty()) return false
        val right = symbol.findAll(parts[1]).map { it.value }.toSet()
        // A line of working: the same left side, and numbers or the symbols of the right side.
        return a.lines().any { l -> Regex("(?<![\\p{L}])" + Regex.escape(left.replace(" ", "")) + "=").find(l)?.let { m -> l.substring(m.range.last + 1).let { r -> r.any { it.isDigit() } && r.any { it in "+-−*×·/÷^²³√(" } || right.isNotEmpty() && right.all { s -> r.contains(s) } } } == true }
    }

    // New values

    private val number = Regex("""(?<![\w.])\d+(?:\.\d+)?(?![\w]*\})""")

    /** The numbers of a task get the names a, b, c … in their order. */
    fun values(task: String): List<Double> = number.findAll(task).map { it.value.toDouble() }.take(6).toList()

    fun fill(task: String, v: List<Double>): String { var i = 0; return number.replace(task) { m -> v.getOrNull(i++)?.let { Formula.format(it) } ?: m.value } }

    /** The same kind of number: whole numbers stay whole, and the size stays near. */
    fun fresh(v: List<Double>, r: Random): List<Double> = v.map { x ->
        val text = Formula.format(x); val places = text.substringAfter('.', "").length
        var n = x
        repeat(20) { if (n == x || n == 0.0) { val k = x * (.5 + r.nextDouble()); val p = Math.pow(10.0, places.toDouble()); n = ((k * p).roundToInt() / p).let { q -> if (abs(q - x) * p < 1) x + (if (r.nextBoolean()) 1 else 2) / p else q } } }
        n
    }

    /** The answer for these values. [solution] is a sum with a, b, c …, for example "a*b/2". */
    fun answer(solution: String, v: List<Double>): Double? = runCatching {
        val known = setOf("sin", "cos", "tan", "asin", "acos", "atan", "sqrt", "cbrt", "abs", "ln", "log", "exp", "floor", "ceil", "round", "min", "max", "pi", "e")
        val s = symbol.replace(solution) { m -> val k = m.value; if (k in known && k != "e") k else if (k.length == 1 && k[0] - 'a' in v.indices) "(" + java.math.BigDecimal(v[k[0] - 'a']).setScale(12, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + ")" else k }
        Formula.evaluate(s)
    }.getOrNull()

    fun near(given: String, right: Double): Boolean = given.trim().replace(',', '.').toDoubleOrNull()?.let { abs(it - right) <= maxOf(abs(right) * .01, .005) } == true

    // Handwriting

    /** The question number at the start of a photographed page, for example "3." or "Q3" or "Question 3". */
    fun numberOf(lines: List<String>, count: Int): Int? = lines.take(6).firstNotNullOfOrNull { l -> (Regex("""(?i)^\s*(?:question|q|no\.?|nr\.?|#)\s*(\d{1,2})\b""").find(l) ?: Regex("""^\s*\(?(\d{1,2})\s*[.):]""").find(l) ?: Regex("""^\s*(\d{1,2})\s*$""").find(l))?.groupValues?.get(1)?.toInt()?.takeIf { it in 1..count } }

    // Only with hints

    /** Problems from skills that had help and never worked alone. */
    fun hinted(all: List<SkillBook.Entry>): List<SkillBook.Entry> = all.groupBy { it.topic }.filter { (_, l) -> l.none { it.solo } && l.any { it.result == "With help" } }.flatMap { (_, l) -> l.filter { it.result == "With help" }.sortedByDescending { it.date }.distinctBy { it.problem.lowercase() }.take(3) }

    // Oral exam

    /** A request that uses the last words of the speaker. */
    fun interrupt(said: String, n: Int): String {
        val w = said.trim().split(Regex("\\s+"))
        val key = Regex("""\p{L}{5,}""").findAll(said).map { it.value }.filter { it.lowercase() !in dull }.toList().let { l -> l.maxByOrNull { it.length } }.orEmpty()
        val tail = w.takeLast(6).joinToString(" ")
        return if (key.isEmpty()) "Can you say that again in other words?" else when (n % 5) {
            0 -> "One moment. What do you mean by $key?"
            1 -> "Can you give me an example of $key?"
            2 -> "You said: $tail. How do you know that?"
            3 -> "Can you explain $key to a person who never heard of it?"
            else -> "Is that always true? Tell me about an exception."
        }
    }

    // Parts, marks and pauses in the mock paper

    @Serializable data class Part(val name: String, val text: String, val marks: Int)

    /** "(a) Name two gases. [2] (b) Explain why. [3]" */
    fun parts(task: String): List<Part> = Regex("""\(([a-h]|i{1,3}|iv|v)\)\s*(.*?)\s*[\[(](\d{1,2})(?:\s*(?:marks?|m))?[\])]""").findAll(task).map { Part(it.groupValues[1], it.groupValues[2], it.groupValues[3].toInt()) }.toList()

    /** A plan for the paper: the order and the seconds of each question. */
    @Serializable data class Slot(val q: Int, val sec: Int)

    fun plan(paper: List<Prompt>, usable: Int): List<Slot> { val sum = paper.sumOf { it.marks }.coerceAtLeast(1); return paper.mapIndexed { i, p -> Slot(i, (usable.toLong() * p.marks / sum).toInt()) } }

    /** One change of the answer: seconds from the start, the question and the letters. */
    data class Key(val sec: Int, val q: Int, val len: Int)

    fun log(raw: String): List<Key> = raw.split(';').mapNotNull { s -> s.split(',').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }?.let { Key(it[0], it[1], it[2]) } }

    data class Pause(val from: Int, val to: Int, val q: Int) { val sec get() = to - from }

    /** Breaks of [min] seconds or more without typing. The question is the one where typing starts again. */
    fun pauses(l: List<Key>, end: Int, min: Int = 20): List<Pause> {
        val s = listOf(Key(0, l.firstOrNull()?.q ?: 0, 0)) + l + Key(end, l.lastOrNull()?.q ?: 0, 0)
        return s.zipWithNext().filter { (a, b) -> b.sec - a.sec >= min }.map { (a, b) -> Pause(a.sec, b.sec, b.q) }
    }
}
