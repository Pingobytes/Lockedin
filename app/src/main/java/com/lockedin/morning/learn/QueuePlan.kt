package com.lockedin.morning.learn

import androidx.room.withTransaction
import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Video
import com.lockedin.morning.learn.film.Series
import java.time.LocalDate
import kotlinx.coroutines.flow.first

internal object QueuePlan {
    data class Rule(
        val ref: Boolean = false,
        val date: LocalDate? = null,
        val after: String = "",
        val project: String = "",
        val slot: String = "",
        val materials: String = "",
        val expire: LocalDate? = null,
    )

    private fun rule(id: String): Rule {
        val p = Workflows.local
        fun read(key: String) = p.getString("queue.$id.$key", "").orEmpty().trim()
        return Rule(
            p.getBoolean("queue.$id.ref", false),
            Time.parse(read("date")),
            read("after"),
            read("project"),
            read("slot"),
            read("materials"),
            Time.parse(read("expire")),
        )
    }

    fun reasons(
        entry: Rule,
        day: LocalDate,
        finished: Set<String>,
        filled: Set<Pair<String, String>>,
    ): List<String> = buildList {
        if (entry.ref) add("Reference only")
        if (entry.date != null && entry.date != day)
            add(if (entry.date < day) "Date passed" else "Saved for ${entry.date}")
        if (entry.expire != null && entry.expire < day) add("Decision deadline passed")
        if (entry.after != "" && entry.after !in finished) add("Waiting for prerequisite")
        if (entry.slot != "" && (entry.project to entry.slot) in filled)
            add("Alternative completed")
    }

    fun eligible(
        queue: List<Video>,
        rules: Map<String, Rule>,
        finished: Set<String>,
        day: LocalDate,
        defer: Set<String>,
        active: String,
    ): List<Video> {
        val filled =
            finished.mapNotNull { rules[it]?.let { rule -> rule.project to rule.slot } }.toSet()
        return queue
            .filter { v ->
                val rule = rules[v.id] ?: Rule()
                v.id !in defer &&
                    (active == "" || rule.project == active) &&
                    reasons(rule, day, finished, filled).isEmpty()
            }
            .sortedByDescending { rules[it.id]?.date == day }
    }

    /** The next part of a series that you started goes first. Parts after your stopping point do not come. */
    internal fun inSeries(queue: List<Video>, done: List<Video>, s: Series.State, project: (String) -> String): List<Video> {
        val groups = Series.groups(done + queue, project)
        val late = Series.beyond(groups, s.stop)
        val up = Series.nextUp(groups).map { it.second.id }
        return queue.filter { it.id !in late }.sortedWith(compareBy({ up.indexOf(it.id).let { i -> if (i < 0) 99 else i } }, { it.id !in s.must }))
    }

    fun rules(videos: List<Video>) = videos.associate { it.id to rule(it.id) }

    fun next(queue: List<Video>, done: List<Video>, defer: Set<String>): Video? {
        if (queue.isEmpty()) return null
        val rules = QueuePlan.rules(queue)
        val withSlots =
            if (rules.values.any { it.slot.isNotEmpty() }) rules + QueuePlan.rules(done) else rules
        return eligible(
                inSeries(queue, done, Series.state) { id -> rules[id]?.project ?: Series.project(id) },
                withSlots,
                done.map { it.id }.toSet(),
                Time.todayDate(),
                defer,
                Workflows.local.getString("queue.active", "").orEmpty(),
            )
            .firstOrNull()
    }

    suspend fun next(defer: Set<String>): Video? {
        val db = App.db.videos()
        val queue = db.queue().first()
        if (queue.isEmpty()) return null
        return next(queue, db.doneNow(), defer)
    }

    suspend fun reorder(order: List<String>) {
        App.db.withTransaction {
            val videos = App.db.videos()
            val rows = videos.queue().first()
            val ranks = order.withIndex().associate { it.value to it.index }
            val sorted = rows.sortedBy { ranks[it.id] ?: Int.MAX_VALUE }
            val base = rows.firstOrNull()?.addedAt ?: return@withTransaction
            sorted.forEachIndexed { i, v -> videos.update(v.copy(addedAt = base + i)) }
        }
    }

    fun matches(query: String, text: String): Int {
        val words =
            query
                .lowercase()
                .split(Regex("""[^\p{L}\p{N}]+"""))
                .filter {
                    it.length > 2 &&
                        it !in
                            setOf(
                                "how",
                                "the",
                                "what",
                                "why",
                                "can",
                                "does",
                                "and",
                                "for",
                                "are",
                                "you",
                                "this",
                                "that",
                                "into",
                                "which",
                            )
                }
                .distinct()
        val body = text.lowercase()
        return words.count { it in body }
    }
}
