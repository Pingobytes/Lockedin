package com.lockedin.morning.learn

internal object RoundTable {
    val roles =
        listOf(
            "Facilitator",
            "Recorder",
            "Evidence checker",
            "Timekeeper",
            "Reporter",
            "Challenger",
            "Observer",
            "Summariser",
        )

    data class Turn(
        val alias: String,
        val text: String = "",
        val source: String = "",
        val topic: String = "",
        val vote: String = "",
        val uncertain: Boolean = false,
        val slow: Boolean = false,
        val hours: Int = 0,
        val volunteer: String = "",
        val claims: Set<String> = emptySet(),
        val subject: String = "",
        val example: String = "",
        val proposal: String = "",
    )

    data class Followup(val question: String, val decision: String, val owner: String)

    fun role(seat: Int, round: Int, size: Int) =
        roles[(seat + round) % size.coerceIn(2, roles.size)]

    fun groups(names: List<String>, tasks: List<String>) =
        if (tasks.isEmpty()) emptyMap()
        else names.withIndex().groupBy({ tasks[it.index % tasks.size] }, { it.value })

    fun normalise(s: String) = s.lowercase().replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()

    fun cluster(items: List<String>) =
        items
            .filter { normalise(it).isNotEmpty() }
            .groupBy { normalise(it) }
            .values
            .sortedByDescending { it.size }
            .map { it.first() to it.size }

    fun single(text: String) =
        text.trim().isNotEmpty() && !Regex("""[.!?]\s+\S|[\r\n]""").containsMatchIn(text.trim())

    fun range(turns: List<Turn>): IntRange? {
        if (turns.size < 3 || turns.any { it.hours < 1 }) return null
        return turns.minOf { it.hours }..turns.maxOf { it.hours }
    }

    fun tally(turns: List<Turn>, size: Int): Map<String, Int> {
        if (turns.size < size || size < 3) return emptyMap()
        return turns.groupingBy { it.vote }.eachCount()
    }

    fun notes(log: List<Followup>) =
        log.filter { it.decision.isNotBlank() }
            .mapIndexed { i, f -> "${i+1}. ${f.question} → ${f.decision}" }

    fun handover(log: List<Followup>) =
        log.filter { it.decision.isBlank() }
            .map { it.question + " · " + it.owner.ifBlank { "Unassigned" } }

    fun unclaimed(readings: List<String>, turns: List<Turn>) =
        readings.toSet() - turns.flatMap { it.claims }.toSet()

    fun unresolved(topics: List<String>, turns: List<Turn>) =
        topics.filter { topic -> turns.any { it.topic == topic && it.uncertain } }

    fun participation(counts: List<Int>): String {
        val sum = counts.sum()
        if (sum == 0) return "No contributions yet"
        return "${counts.count{it>0}} of ${counts.size} voices · largest share ${counts.max()*100/sum}%"
    }
}
