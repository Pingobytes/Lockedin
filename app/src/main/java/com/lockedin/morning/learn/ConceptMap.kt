package com.lockedin.morning.learn

/** Every arrow goes from supporting material to the idea it supports. */
internal class ConceptMap(val links: List<Link>) {
    data class Link(val start: String, val kind: String, val end: String, val source: String) {
        override fun toString() = "$start → $kind → $end"
    }

    val terms = links.flatMap { listOf(it.start, it.end) }.distinct().sorted()
    private val both =
        buildMap<String, MutableList<String>> {
            for (e in links) {
                getOrPut(e.start) { mutableListOf() }.add(e.end)
                getOrPut(e.end) { mutableListOf() }.add(e.start)
            }
        }
    private val foundations =
        links.filter { it.kind in setOf("Needs", "Defines", "Evidence", "Cause", "Assumption") }
    private val incoming = foundations.groupBy({ it.end }, { it.start })
    private val outgoing = foundations.groupBy({ it.start }, { it.end })
    private val definitions =
        links.filter { it.kind == "Defines" }.groupBy({ it.start }, { it.end })
    val examplesOnly =
        links.groupBy { it.end }.filterValues { it.all { l -> l.kind == "Example" } }.keys

    fun shortest(start: String, goals: Set<String>): List<String> {
        val queue = ArrayDeque<String>()
        val parent = mutableMapOf<String, String?>()
        queue.add(start)
        parent[start] = null
        while (queue.isNotEmpty()) {
            val a = queue.removeFirst()
            if (a in goals) return generateSequence(a) { parent[it] }.toList().asReversed()
            for (b in both[a].orEmpty()) if (b !in parent) {
                queue.add(b)
                parent[b] = a
            }
        }
        return emptyList()
    }

    private fun downstream(a: String, graph: Map<String, List<String>>): Set<String> {
        val seen = linkedSetOf<String>()
        val queue = ArrayDeque<String>()
        queue.add(a)
        while (queue.isNotEmpty()) for (x in graph[queue.removeFirst()].orEmpty()) if (seen.add(x))
            queue.add(x)
        return seen
    }

    fun affected(assumption: String) = downstream(assumption, outgoing) - assumption

    val circular by lazy { definitions.keys.filter { it in downstream(it, definitions) } }

    data class Plan(val study: List<String>, val blocked: Set<String>)

    fun plan(goal: String, known: Set<String>): Plan {
        val pending = linkedSetOf<String>()
        val queue = ArrayDeque<String>()
        queue.add(goal)
        while (queue.isNotEmpty()) {
            val item = queue.removeFirst()
            if (item !in known && pending.add(item)) queue.addAll(incoming[item].orEmpty())
        }
        val study = mutableListOf<String>()
        while (pending.isNotEmpty()) {
            val ready = pending.filter { node -> incoming[node].orEmpty().none { it in pending } }
            if (ready.isEmpty()) break
            study.addAll(ready)
            pending.removeAll(ready.toSet())
        }
        return Plan(study, pending)
    }

    fun gaps(steps: List<String>) =
        steps.zipWithNext().filter { (x, y) -> y !in outgoing[x].orEmpty() }

    fun middle(left: String, right: String) =
        outgoing[left].orEmpty().intersect(incoming[right].orEmpty().toSet()) - left - right

    companion object {
        val kinds =
            listOf(
                "Cause",
                "Needs",
                "Example",
                "Exception",
                "Analogy",
                "Defines",
                "Evidence",
                "Assumption",
                "Contrast",
                "Contradiction",
            )

        fun parse(line: String): Link? {
            val cols = line.split('|').map { it.trim() }
            if (cols.size != 4 || cols.any { it.isEmpty() } || cols[1] !in kinds) return null
            return Link(cols[0], cols[1], cols[2], cols[3])
        }
    }
}
