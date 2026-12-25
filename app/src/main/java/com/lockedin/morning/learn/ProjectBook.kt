package com.lockedin.morning.learn

import java.time.LocalDateTime
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal object ProjectBook {
    private val codec = Json { ignoreUnknownKeys = true }

    fun key() = UUID.randomUUID().toString()

    fun encode(project: Project) = codec.encodeToString(Project.serializer(), project)

    fun read(raw: String) =
        runCatching { codec.decodeFromString(Project.serializer(), raw) }.getOrNull()

    @Serializable
    data class Milestone(
        val title: String,
        val minutes: Int,
        val core: Boolean = true,
        val id: String = key(),
        val proof: String = "",
        val skill: String = "",
        val waiting: String = "",
        val decision: String = "",
        val improvement: String = "",
        val picture: String = "",
        val revision: Int = 0,
        val tradedTo: String = "",
    ) {
        val done
            get() = proof.isNotBlank() || picture.isNotBlank()

        val active
            get() = tradedTo.isEmpty()
    }

    @Serializable
    data class Change(
        val name: String,
        val before: String,
        val after: String,
        val affected: String,
    )

    @Serializable
    data class Supply(val name: String, val estimate: Int, val used: Int = 0, val stock: Int = 0) {
        val missing
            get() = (estimate - used - stock).coerceAtLeast(0)
    }

    @Serializable
    data class Trial(
        val approach: String,
        val variable: String,
        val outcome: String,
        val minutes: Int,
        val passed: Boolean,
    )

    @Serializable
    data class Booking(val item: String, val team: String, val date: String, val minutes: Int) {
        val start
            get() = LocalDateTime.parse(date)

        val end
            get() = start.plusMinutes(minutes.toLong())

        fun conflicts(other: Booking) =
            item.trim().equals(other.item.trim(), true) && start < other.end && other.start < end
    }

    @Serializable
    data class Attachment(
        val id: String,
        val name: String,
        val instructions: String,
        val paragraph: Int = 1,
        val issue: String = "",
        val viewpoint: String = "",
    )

    @Serializable
    data class Project(
        val title: String,
        val id: String = key(),
        val plan: List<Milestone> = emptyList(),
        val claims: Map<String, String> = emptyMap(),
        val supplies: List<Supply> = emptyList(),
        val trials: List<Trial> = emptyList(),
        val bookings: List<Booking> = emptyList(),
        val changes: List<Change> = emptyList(),
        val files: List<Attachment> = emptyList(),
        val later: List<String> = emptyList(),
        val next: String = "",
        val note: String = "",
        val limit: Int = 60,
        val firstSec: Long = 0,
        val redoSec: Long = 0,
        val since: Long = 0,
        val rework: Boolean = false,
        val reference: String = "",
        val choice: String = "",
        val decision: String = "",
    ) {
        val core
            get() = plan.filter { it.core }

        val complete
            get() = core.isNotEmpty() && core.all { it.done }

        val available
            get() = !complete && supplies.isNotEmpty() && supplies.all { it.missing == 0 }

        val proved
            get() = plan.filter { it.done && it.active }

        val stale: List<String>
            get() {
                val latest = mutableMapOf<String, Int>()
                changes.forEachIndexed { i, c -> latest[c.affected] = i + 1 }
                return plan
                    .filter { it.active && !it.done && it.revision < (latest[it.id] ?: 0) }
                    .map { it.id }
            }

        /** Full backups include metadata only. Missing photos cannot qualify as proof. */
        fun checkProof(availablePictures: Set<String>): Project {
            if (plan.none { it.picture.isNotBlank() && it.picture !in availablePictures })
                return this
            return copy(
                plan =
                    plan.map { if (it.picture in availablePictures) it else it.copy(picture = "") },
                decision = "",
            )
        }

        fun replace(m: Milestone) =
            copy(plan = plan.map { if (it.id == m.id) m else it }, decision = "")

        fun trade(source: String, destination: String): Project {
            val from = plan.single { it.id == source }
            val to = plan.single { it.id == destination }
            require(from.active && !from.core && !from.done && to.core && !to.done)
            return replace(from.copy(tradedTo = to.id))
                .replace(to.copy(minutes = to.minutes + from.minutes))
        }

        fun elapsed(now: Long) = if (since > 0) ((now - since) / 1000L).coerceAtLeast(0) else 0L

        fun stop(now: Long): Project {
            val seconds = elapsed(now)
            return if (rework) copy(redoSec = redoSec + seconds, since = 0)
            else copy(firstSec = firstSec + seconds, since = 0)
        }

        fun reel() =
            proved.mapIndexed { i, m ->
                "${i*10}–${(i+1)*10} s · ${m.title} · " +
                    if (m.picture.isNotBlank()) "show result photo" else m.proof
            }

        // Deliberate allow-list. Project notes, file locations and mentor comments are private.
        fun portfolio() = buildString {
            appendLine(title)
            for (m in proved) {
                appendLine()
                appendLine(m.title)
                if (m.skill.isNotBlank()) appendLine("Skill · " + m.skill)
                appendLine(m.proof.ifBlank { "Photo attached on the original device" })
            }
        }

        fun followUp(): String? {
            val counts =
                proved
                    .map { it.skill.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .groupingBy { it }
                    .eachCount()
            val least = counts.minByOrNull { it.value } ?: return null
            val example = proved.first { it.skill.trim().equals(least.key, true) }
            return "${least.key} appears in ${least.value} completed ${if (least.value == 1) "step" else "steps"}. Build a second version of “${example.title}” for a different audience. Demonstrate ${least.key} twice and compare the results."
        }
    }

    fun paragraphs(text: String) =
        text
            .replace("\r\n", "\n")
            .split(Regex("\n[\\t ]*\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
