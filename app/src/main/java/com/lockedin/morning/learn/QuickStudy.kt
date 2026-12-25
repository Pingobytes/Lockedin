package com.lockedin.morning.learn

import com.lockedin.morning.data.Card

/** A day's extra practice. Save identifiers and picks, never the study material itself. */
data class QuickStudy(
    val day: String,
    val ids: List<Long>,
    val marks: String = "",
    val minutes: Int = 5,
    val retry: Boolean = false
) {
    val done get() = marks.length
    val finished get() = done == ids.size
    val right get() = marks.count { it == '+' }
    val missed get() = marks.indices.filter { marks[it] == '-' }.map { ids[it] }

    fun answer(id: Long, recalled: Boolean): QuickStudy {
        if (ids.getOrNull(done) != id) return this
        return copy(marks = marks + if (recalled) "+" else "-")
    }

    fun redo() = if (finished && missed.isNotEmpty()) copy(ids = missed, marks = "", retry = true) else this

    /** Deleting or pausing a card while away must not move its score onto the next one. */
    fun reconcile(available: Set<Long>): QuickStudy? {
        val keep = ids.indices.filter { ids[it] in available }
        if (keep.isEmpty()) return null
        return copy(ids = keep.map { ids[it] }, marks = keep.filter { it < done }.joinToString("") { marks[it].toString() })
    }

    fun encode() = listOf(day, minutes, if (retry) 1 else 0, marks, ids.joinToString(",")).joinToString("|")

    companion object {
        const val KEY = "quick"
        const val FIRST = "quickFirst"
        fun read(text: String, day: String): QuickStudy? {
            val fields = text.split('|')
            if (fields.size != 5 || fields[0] != day || fields[2] !in listOf("0", "1")) return null
            val minutes = fields[1].toIntOrNull()?.takeIf { it in 1..15 } ?: return null
            val ids = fields[4].split(',').map { it.toLongOrNull() ?: return null }
            if (ids.size > minutes * 2 || ids.distinct().size != ids.size) return null
            val marks = fields[3]
            if (marks.length > ids.size || marks.any { it != '+' && it != '-' }) return null
            return QuickStudy(day, ids, marks, minutes, fields[2] == "1")
        }

        /** Preserve the ranked order within each group, bringing fresh material ahead of recent successes. */
        fun plan(day: String, ranked: List<Card>, minutes: Int, previous: QuickStudy? = null): QuickStudy {
            val limit = minutes.coerceIn(1, 15)
            val known = previous?.takeIf { it.day == day }?.let { it.ids.take(it.done).toSet() - it.missed.toSet() }.orEmpty()
            val ids = ranked.asSequence().filterNot { it.suspended }.map { it.id }
            val mix = (ids.filterNot { it in known } + ids.filter { it in known }).distinct().take(limit * 2)
            return QuickStudy(day, mix.toList(), minutes = limit)
        }
    }
}

data class FeedRound(val day: String, val answers: Map<String, Int> = emptyMap()) {
    fun select(id: String, option: Int): FeedRound {
        if (option !in 0..3 || id in answers || answers.size >= SIZE) return this
        return copy(answers = answers + (id to option))
    }
    fun forQuestions(keys: List<String>) = copy(answers = answers.filterKeys { it in keys })
    fun next(keys: List<String>) = keys.indexOfFirst { it !in answers }.let { if (it < 0) keys.size else it }
    fun mistakes(keys: List<String>, correct: List<Int>) = keys.indices.filter { i ->
        keys[i] in answers && answers[keys[i]] != correct[i]
    }
    fun encode() = day + "|" + answers.entries.joinToString(",") { "${it.key}:${it.value}" }

    companion object {
        const val SIZE = 5
        const val KEY = "dailyFeed"
        const val RETRY = "dailyFeedRetry"
        fun read(raw: String, day: String): FeedRound {
            var round = FeedRound(day)
            if (raw.substringBefore('|') != day) return round
            raw.substringAfter('|', "").split(',').forEach { entry ->
                val id = entry.substringBefore(':')
                val answer = entry.substringAfter(':',"").toIntOrNull()
                if (id.isNotEmpty() && answer != null) round = round.select(id, answer)
            }
            return round
        }
    }
}
