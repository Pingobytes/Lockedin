package com.lockedin.morning.learn.coach

import com.lockedin.morning.learn.TermCalendar
import com.lockedin.morning.learn.TermPlan
import com.lockedin.morning.learn.kit.Shelf
import java.time.LocalDateTime
import java.util.zip.CRC32
import kotlinx.serialization.Serializable

/** Approval by another person, one meaning for a term in a group, missing parts of a paper, and a moved assessment. */
internal object Handin {
    @Serializable data class Ask(val task: String, val stage: String, val mark: Long, val text: String)
    @Serializable data class Reply(val task: String, val stage: String, val mark: Long, val by: String, val ok: Boolean, val day: String, val note: String = "")
    /** [votes] = name → number of the meaning. */
    @Serializable data class Term(val task: String, val word: String, val people: Int = 2, val options: List<String> = emptyList(), val votes: Map<String, String> = emptyMap())
    @Serializable data class State(val replies: List<Reply> = emptyList(), val terms: List<Term> = emptyList(), val asked: List<Ask> = emptyList())
    val shelf = Shelf("handin", State.serializer()) { State() }

    /** A check number of the text. Spaces do not count. */
    fun mark(text: String) = CRC32().apply { update(text.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ").toByteArray()) }.value

    enum class Gate { OPEN, WAITS, NO, CHANGED, BLOCKED }
    /** Each stage opens after the one before it. A new text needs a new approval. */
    fun gates(task: String, stages: List<String>, text: String, l: List<Reply>): List<Pair<String, Gate>> { val m = mark(text); var free = true
        return stages.map { s -> val r = l.lastOrNull { it.task == task && it.stage == s }
            s to when { !free -> Gate.BLOCKED; r == null -> Gate.WAITS; !r.ok -> Gate.NO; r.mark != m -> Gate.CHANGED; else -> Gate.OPEN }.also { if (it != Gate.OPEN) free = false } } }

    /** The meanings and votes of two phones together. A person's own new vote wins. */
    fun merge(a: Term, b: Term) = a.copy(people = maxOf(a.people, b.people), options = (a.options + b.options).distinct(), votes = a.votes + b.votes)
    /** The meaning that all people chose. */
    fun agreed(t: Term): String? = t.votes.values.distinct().singleOrNull()?.takeIf { t.votes.size >= t.people }

    /** Parts that a paper talks about, but that are not in it. */
    fun missing(draft: String, title: String, rules: String): List<String> = buildList {
        val lines = draft.lines().map { it.trim() }.filter { it.isNotEmpty() }; if (lines.isEmpty()) return@buildList
        val top = lines.take(8); val all = (draft + "\n" + rules).lowercase(); val words = Regex("[\\p{L}\\d]+").findAll(title.lowercase()).map { it.value }.filter { it.length > 3 }.toSet()
        fun heading(p: String) = lines.any { Regex("(?i)^(\\d+\\.?\\s*)?($p)\\b.{0,60}$").matches(it) }
        val cover = Regex("\\b(cover (page|sheet)|title page)\\b").containsMatchIn(all)
        val named = words.isNotEmpty() && top.any { l -> l.length < 140 && words.count { it in l.lowercase() } * 2 >= words.size }
        val signed = top.any { Regex("(?i)^(by|name|author|student|class|course)\\b").containsMatchIn(it) } || top.any { Regex("\\b(19|20)\\d\\d\\b").containsMatchIn(it) && it.length < 60 }
        if (cover && !(named && signed)) add("The text or the rules ask for a cover page. The first lines have no ${if (!named) "title" else "name or date"}.")
        else if (!named && words.isNotEmpty()) add("The first lines do not show the title.")
        Regex("(?i)\\b(?:see|in|refer to|and) (?:the )?appendix ([A-Z]|\\d{1,2})\\b").findAll(draft).map { it.groupValues[1].uppercase() }.distinct().forEach { n -> if (lines.none { Regex("(?i)^appendix $n\\b").containsMatchIn(it) }) add("The text names appendix $n, but there is no heading for it.") }
        if (Regex("(?i)\\b(see|in|refer to) (the )?appendix\\b(?! ([A-Z]|\\d)\\b)").containsMatchIn(draft) && !heading("appendix|appendices")) add("The text names an appendix, but there is no heading for it.")
        if (Regex("(?i)\\b(bibliography|reference list|works cited)\\b").containsMatchIn(rules) && !heading("bibliography|references|works cited|sources")) add("The rules ask for a list of sources. There is no heading for it.")
        if (Regex("(?i)\\babstract\\b").containsMatchIn(rules) && !heading("abstract|summary")) add("The rules ask for an abstract. There is no heading for it.")
    }

    data class Move(val block: TermPlan.Unit, val to: LocalDateTime?)
    /** Only the preparation of this assessment moves, and only when it does not fit any more. The rest of the plan stays. */
    fun replan(rows: List<TermPlan.Unit>, old: TermPlan.Unit, new: TermPlan.Unit, now: LocalDateTime): List<Move> {
        if (!old.assessment || !new.assessment || old.depart == new.depart) return emptyList()
        val own = "term.event.prep." + old.id.removePrefix("term.event.")
        val mine = rows.filter { !it.completed && !it.assessment && it.begins > now && it.course == old.course && it.id != old.id && (it.id == own || it.kind in setOf("Revision", "Reading", "Oral practice") && it.subject == old.subject && it.end <= old.depart) }.sortedByDescending { it.begins }
        val move = if (new.depart < old.depart) mine.filter { it.end > new.depart } else mine.filter { it.id == own }
        val busy = (rows.filterNot { r -> r.id == old.id || move.any { it.id == r.id } } + new).toMutableList(); var end = new.depart
        return move.map { b -> val at = TermCalendar.slot(now, end, b.minutes, busy); if (at != null) { busy += b.copy(date = at.toLocalDate(), start = at.toLocalTime()); end = at }; Move(b, at) }
    }
    /** For the partner of an oral exam: the new time as a message. */
    fun partner(e: TermPlan.Unit, at: LocalDateTime?) = "Our practice for “${e.topic}” (${e.course}) must move. The exam is now on ${e.date} at ${e.start}." + (at?.let { " Can you practise on ${it.toLocalDate()} at ${it.toLocalTime()}?" } ?: " When do you have time before that?")
}
