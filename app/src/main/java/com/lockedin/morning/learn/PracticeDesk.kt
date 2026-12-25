package com.lockedin.morning.learn

import java.time.LocalDate

internal object PracticeDesk {
    fun items(s: String) =
        s.lines().map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }

    fun shared(a: String, b: String): List<String> {
        val keys = items(b).map { it.lowercase() }.toSet()
        return items(a).filter { it.lowercase() in keys }
    }

    fun missing(required: String, a: String, b: String) =
        items(required).filter { !a.contains(it, true) && !b.contains(it, true) }

    data class Turn(
        val teach: String = "",
        val need: String = "",
        val free: String = "",
        val concerns: String = "",
        val criteria: String = "",
        val prediction: String = "",
        val notes: String = "",
        val approach: String = "",
    )

    data class Match(
        val fromA: List<String>,
        val fromB: List<String>,
        val slots: List<String>,
        val gaps: List<String>,
        val doubts: List<String>,
        val agreed: List<String>,
    )

    fun pair(a: Turn, b: Turn, topics: String) =
        Match(
            shared(a.teach, b.need),
            shared(b.teach, a.need),
            shared(a.free, b.free),
            missing(topics, a.notes, b.notes),
            shared(a.concerns, b.concerns),
            shared(a.criteria, b.criteria),
        )

    data class Prompt(val task: String, val marks: Int, val kind: String, val solution: String)

    fun paper(text: String) =
        items(text)
            .map { line ->
                val parts = line.split('|', limit = 4).map { it.trim() }
                Prompt(
                    parts.first(),
                    parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 100) ?: 1,
                    parts.getOrNull(2).orEmpty().ifBlank { "General" },
                    parts.getOrNull(3).orEmpty(),
                )
            }
            .filter { it.task.isNotEmpty() }
            .take(60)

    fun schedule(paper: List<Prompt>, seconds: Int, review: Int): List<Int> {
        val usable = (seconds - review).coerceAtLeast(0)
        val total = paper.sumOf { it.marks }.coerceAtLeast(1)
        var marks = 0
        return paper.map { q ->
            marks += q.marks
            (usable.toLong() * marks / total).toInt()
        }
    }

    fun range(paper: List<Prompt>, scores: List<Int?>): IntRange {
        val earned = paper.indices.sumOf { scores.getOrNull(it)?.coerceIn(0, paper[it].marks) ?: 0 }
        return earned..(earned +
                paper.indices.sumOf { if (scores.getOrNull(it) == null) paper[it].marks else 0 })
    }

    data class Opportunity(
        val day: LocalDate,
        val status: String,
        val prompted: Boolean,
        val minutes: Int,
    )

    fun summary(records: List<Opportunity>): String {
        val eligible = records.filter { it.status != "Rest" }
        val done = eligible.filter { it.status in listOf("Usual", "Small") }
        val solo = done.count { !it.prompted }
        return "${done.size} of ${eligible.size} opportunities taken · $solo without reminders · ${records.size-eligible.size} rest days"
    }

    fun independence(records: List<Opportunity>): Int? {
        val done = records.filter { it.status == "Usual" || it.status == "Small" }
        return if (done.isEmpty()) null else done.count { !it.prompted } * 100 / done.size
    }
}
