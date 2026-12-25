package com.lockedin.morning.learn

import com.lockedin.morning.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.*

/** Immutable catalogue. The only bundled material is text and arithmetic instructions. */
object Studio {
    enum class Kind(val title: String, val verb: String) {
        SOLVE("Calculators", "Calculate"), SPRINT("Timers", "Start a session"),
        CHECK("Checklists", "Check your work"), WRITE("Templates", "Write a draft"),
        QUIZ("Quizzes", "Test yourself")
    }

    data class Tool(val id: String, val kind: Kind, val topic: String, val title: String, val fields: List<String>) {
        val labels = if (kind == Kind.SOLVE) fields.first().split(',') else emptyList()
        val search = Find.plain("$title $topic ${kind.title} $summary")
        val options get() = fields.subList(1, 4).shuffled(java.util.Random(id.hashCode().toLong()))
        val example = if (kind == Kind.SOLVE) fields[3].split(',') else emptyList()
        private val operations = if (kind == Kind.SOLVE) fields[2].split(' ') else emptyList()
        val summary get() = when (kind) {
            Kind.SOLVE -> labels.joinToString(" · ")
            Kind.QUIZ -> fields.first()
            else -> fields.joinToString(" · ")
        }

        /** RPN only, with a fixed instruction set. Never evaluate arbitrary code or user expressions. */
        fun calculate(input: List<String>): String? {
            if (kind != Kind.SOLVE || input.size != labels.size) return null
            val numbers = input.map { it.trim().replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite) ?: return null }
            val stack = DoubleArray(16)
            var n = 0
            for (token in operations) {
                val result = when (token) {
                    "a","b","c" -> numbers.getOrNull(token[0] - 'a') ?: return null
                    "pi" -> PI
                    "floor","ceil","sqrt" -> {
                        if (n < 1) return null
                        val x = stack[--n]
                        when (token) { "floor" -> floor(x); "ceil" -> ceil(x); else -> sqrt(x) }
                    }
                    "+","-","*","/","^" -> {
                        if (n < 2) return null
                        val y = stack[--n]
                        val x = stack[--n]
                        when (token) { "+" -> x + y; "-" -> x - y; "*" -> x * y; "/" -> x / y; else -> x.pow(y) }
                    }
                    else -> token.toDoubleOrNull() ?: return null
                }
                if (!result.isFinite() || n == stack.size) return null
                stack[n++] = result
            }
            if (n != 1) return null
            val x = stack[0]
            val value = if (abs(x) >= 1e10 || (x != 0.0 && abs(x) < .0001)) String.format(Locale.ROOT, "%.5g", x)
                else String.format(Locale.ROOT, "%.4f", x).trimEnd('0').trimEnd('.')
            return "$value ${fields[1]}"
        }

        /** Present the exact operations used by the calculator, with the learner's numbers. */
        fun working(values: List<String>): String {
            val stack = ArrayDeque<String>()
            for (token in operations) {
                stack.addLast(when (token) {
                    "a", "b", "c" -> values[token[0] - 'a'].let { if (it.startsWith("-")) "($it)" else it }
                    "pi" -> "π"
                    "sqrt" -> "√(${stack.removeLast()})"
                    "floor" -> "⌊${stack.removeLast()}⌋"
                    "ceil" -> "⌈${stack.removeLast()}⌉"
                    "+", "-", "*", "/", "^" -> {
                        val right = stack.removeLast()
                        val left = stack.removeLast()
                        val symbol = when (token) { "*" -> "×"; "/" -> "÷"; "-" -> "−"; else -> token }
                        "($left $symbol $right)"
                    }
                    else -> token
                })
            }
            return stack.single().removeSurrounding("(", ")")
        }

        fun document(values: List<String>) = title + "\n\n" + fields.mapIndexed { i, prompt ->
            prompt + "\n" + values.getOrNull(i).orEmpty().trim()
        }.joinToString("\n\n")

        fun timeline(captions: List<String>) = captions.runningFold(0L) { end, text ->
            end + (1700L + text.length * 52).coerceAtMost(7000)
        }

        fun scenes(inputs: List<String> = example): List<String> = when (kind) {
            Kind.SOLVE -> {
                val result = calculate(inputs)
                val sample = if (result == null) example else inputs
                labels.mapIndexed { i, name -> "$name  ·  ${sample[i]}" } +
                    "${working(sample)} = ${result ?: calculate(example)}"
            }
            Kind.SPRINT -> fields.mapIndexed { i, t -> "${listOf("Prepare", "Work", "Finish")[i]}  ·  $t" }
            Kind.CHECK -> fields.mapIndexed { i, t -> "${i+1} of ${fields.size}  ·  $t" }
            Kind.WRITE -> fields.mapIndexed { i, t -> "${listOf("Open with", "Develop", "Finish with")[i]}  ·  $t" }
            Kind.QUIZ -> listOf(fields[0], fields[1], fields.last())
        }
    }

    class Catalog(val tools: List<Tool>) {
        val byId = tools.associateBy { it.id }
        val groups = tools.groupBy { it.kind }
        fun filter(query: String, kind: Kind?, pins: Set<String>?, done: Set<String>?) : List<Tool> {
            val words = Find.words(query)
            return (if (kind != null) groups[kind].orEmpty() else tools).filter { tool ->
                (pins == null || tool.id in pins) && (done == null || tool.id !in done) && words.all { it in tool.search }
            }
        }
    }

    private val separators = Regex("[^a-z0-9]+")

    fun parse(kind: Kind, text: String): List<Tool> = buildList {
        var topic = ""
        for (line in text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }) {
            if (line.startsWith('#')) { topic = line.drop(1); continue }
            val cells = line.split('|')
            // Names are stable keys. Reordering a pack never moves somebody's draft.
            val slug = cells.first().lowercase().replace(separators, "-").trim('-')
            add(Tool("${kind.name.lowercase()}-$slug", kind, topic, cells.first(), cells.drop(1)))
        }
    }

    private val library by lazy {
        Catalog(Kind.entries.flatMap { k ->
            App.ctx.assets.open("studio/${k.name.lowercase()}.txt").bufferedReader().use { parse(k, it.readText()) }
        })
    }
    suspend fun load(): Catalog = withContext(Dispatchers.Default) { library }

    /** First and last fifths frame a longer middle work block. */
    fun phase(elapsed: Long, duration: Long): Int = when {
        elapsed >= duration -> 3
        elapsed >= duration * 4 / 5 -> 2
        elapsed >= duration / 5 -> 1
        else -> 0
    }
}
