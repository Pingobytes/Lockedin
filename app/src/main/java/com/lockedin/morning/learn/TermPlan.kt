package com.lockedin.morning.learn

import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONObject

internal object TermPlan {
    val kinds = listOf("Class", "Practical", "Assessment", "Oral", "Revision", "Reading", "Holiday")
    val statuses = listOf("Planned", "Covered", "Absent", "External")

    data class Unit(
        val id: String,
        val course: String,
        val topic: String,
        val date: LocalDate,
        val kind: String = "Class",
        val status: String = "Planned",
        val weight: Int = 1,
        val score: Int = 0,
        val elective: Boolean = false,
        val minutes: Int = 45,
        val start: LocalTime = LocalTime.of(9, 0),
        val place: String = "",
        val remote: Boolean = false,
        val travel: Int = 0,
        val resources: String = "",
        val preparation: String = "",
        val followup: String = "",
        val evidence: String = "",
        val partner: String = "",
        val requirement: String = "",
        val order: Int = 1,
        val opens: LocalTime? = null,
        val closes: LocalTime? = null,
    ) {
        val completed
            get() = status == "Covered" || status == "External"

        val assessment
            get() = kind == "Assessment" || kind == "Oral"

        val begins
            get() = date.atTime(start)

        val depart
            get() = begins.minusMinutes(if (remote) 0L else travel.toLong())

        val end
            get() = begins.plusMinutes(minutes.toLong())

        val unavailable
            get() =
                !remote &&
                    (opens?.let { start < it } == true ||
                        closes?.let { end > date.atTime(it) } == true)

        val label
            get() = "$course · $topic"

        val subject
            get() = topic.trim().lowercase()

        val group
            get() = course.lowercase() to requirement.trim().lowercase()

        fun json() =
            JSONObject()
                .put("course", course)
                .put("topic", topic)
                .put("date", date.toString())
                .put("kind", kind)
                .put("status", status)
                .put("weight", weight)
                .put("score", score)
                .put("elective", elective)
                .put("minutes", minutes)
                .put("start", start.toString())
                .put("place", place)
                .put("remote", remote)
                .put("travel", travel)
                .put("resources", resources)
                .put("prep", preparation)
                .put("follow", followup)
                .put("evidence", evidence)
                .put("partner", partner)
                .put("requirement", requirement)
                .put("order", order)
                .put("opens", opens?.toString().orEmpty())
                .put("closes", closes?.toString().orEmpty())
                .toString()
    }

    fun time(s: String) = runCatching { LocalTime.parse(s.trim()) }.getOrNull()

    fun parse(id: String, json: String): Unit? =
        runCatching {
                with(JSONObject(json)) {
                    Unit(
                        id,
                        getString("course"),
                        getString("topic"),
                        LocalDate.parse(getString("date")),
                        getString("kind"),
                        getString("status"),
                        getInt("weight"),
                        getInt("score"),
                        getBoolean("elective"),
                        getInt("minutes"),
                        LocalTime.parse(getString("start")),
                        getString("place"),
                        getBoolean("remote"),
                        getInt("travel"),
                        getString("resources"),
                        getString("prep"),
                        getString("follow"),
                        getString("evidence"),
                        getString("partner"),
                        getString("requirement"),
                        getInt("order"),
                        time(optString("opens")),
                        time(optString("closes")),
                    )
                }
            }
            .getOrNull()

    fun needed(rows: List<Unit>): List<Unit> {
        val satisfied =
            rows.filter { it.completed && it.requirement.isNotBlank() }.map { it.group }.toSet()
        return rows
            .filterNot { it.completed || it.requirement.isNotBlank() && it.group in satisfied }
            .sortedBy { it.begins }
    }

    // Largest remainders ensure that the displayed minutes add up to the chosen budget.
    fun allocate(rows: List<Unit>, budget: Int): Map<String, Int> {
        val scores =
            rows.associate {
                it.id to (it.weight.coerceIn(1, 100) * (100 - it.score.coerceIn(0, 100))).toLong()
            }
        val total = scores.values.sum()
        if (total == 0L || budget <= 0) return emptyMap()
        val out = scores.mapValues { (it.value * budget / total).toInt() }.toMutableMap()
        scores.keys
            .sortedByDescending { scores.getValue(it) * budget % total }
            .take(budget - out.values.sum())
            .forEach { out[it] = out.getValue(it) + 1 }
        return out
    }

    fun overlap(rows: List<Unit>) =
        rows
            .groupBy { it.subject }
            .values
            .filter { g ->
                g.map { it.course.lowercase() }.distinct().size > 1 &&
                    g.map { it.date }.distinct().size > 1
            }

    fun carry(rows: List<Unit>) =
        rows
            .filter { !it.remote && it.place.isNotBlank() }
            .groupBy { it.date }
            .filterValues { g ->
                g.map { it.place.lowercase() }.distinct().size > 1 &&
                    g.any { it.resources.isNotBlank() }
            }

    fun firstAffected(rows: List<Unit>, revision: Unit) =
        needed(rows).firstOrNull {
            it.assessment &&
                it.course == revision.course &&
                it.begins >= revision.end &&
                it.subject == revision.subject
        }

    fun catchUp(rows: List<Unit>, from: LocalDate) =
        needed(rows).filter {
            it.kind !in listOf("Revision", "Holiday") && (it.date < from || it.status == "Absent")
        }

    fun handover(rows: List<Unit>) =
        rows
            .groupBy { it.course }
            .map { (course, g) ->
                val evidence =
                    g.filter { it.evidence.isNotBlank() }
                        .joinToString { it.topic + " — " + it.evidence }
                val remaining =
                    needed(g).filter { it.kind != "Revision" }.map { it.topic }.distinct()
                "$course · ${g.count{it.completed}}/${g.size} complete\nEvidence · ${evidence.ifBlank{"None yet"}}\nNext · ${remaining.joinToString().ifBlank{"Nothing outstanding"}}"
            }
}
