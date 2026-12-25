package com.lockedin.morning.learn

import com.lockedin.morning.data.Video
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class QueuePlanTest {
    private val day = LocalDate.of(2026, 12, 24)
    private val videos = "abcdefg".map { Video(it.toString(), it.toString(), "Test") }
    private val rules =
        mapOf(
            "a" to QueuePlan.Rule(ref = true),
            "b" to QueuePlan.Rule(date = day.plusDays(1)),
            "c" to QueuePlan.Rule(after = "first"),
            "d" to QueuePlan.Rule(project = "Math", slot = "Algebra"),
            "e" to QueuePlan.Rule(expire = day.minusDays(1)),
            "f" to QueuePlan.Rule(project = "Math", date = day),
            "first" to QueuePlan.Rule(project = "Math", slot = "Algebra"),
        )

    private fun list(
        done: Set<String> = emptySet(),
        defer: Set<String> = emptySet(),
        project: String = "",
    ) = QueuePlan.eligible(videos, rules, done, day, defer, project).map { it.id }

    @Test
    fun datesReferenceAndPriority() {
        assertEquals(listOf("f", "d", "g"), list())
    }

    @Test
    fun afterPrerequisiteAlternativesRetire() {
        assertEquals(listOf("f", "c", "g"), list(setOf("first")))
    }

    @Test
    fun filtersCompose() {
        assertEquals(listOf("d"), list(defer = setOf("f"), project = "Math"))
    }

    @Test
    fun questionWords() {
        assertEquals(2, QueuePlan.matches("How does your HEART pump?", "The heart is a pump."))
    }
}
