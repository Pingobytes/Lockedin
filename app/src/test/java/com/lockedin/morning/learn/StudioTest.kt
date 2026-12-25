package com.lockedin.morning.learn

import com.lockedin.morning.learn.Studio.Kind
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class StudioTest {
    private val catalog = Studio.Catalog(Kind.entries.flatMap { kind ->
        Studio.parse(kind, File("src/main/assets/studio/${kind.name.lowercase()}.txt").readText())
    })

    @Test fun fivePacksAreCompleteWithUniqueRoutes() {
        assertEquals(500, catalog.tools.size)
        assertEquals(500, catalog.byId.size)
        assertEquals(500, catalog.tools.map { it.title }.distinct().size)
        for (kind in Kind.entries) {
            val group = catalog.groups.getValue(kind)
            assertEquals(100, group.size)
            assertEquals(10, group.groupBy { it.topic }.size)
            assertTrue(group.groupBy { it.topic }.values.all { it.size == 10 })
            for (t in group) {
                assertTrue(t.id, t.id.matches(Regex("[a-z0-9]+(-[a-z0-9]+)+")))
                assertTrue(t.id, t.topic.isNotBlank() && t.fields.none { it.isBlank() })
                val count = when (kind) {
                    Kind.QUIZ -> 5
                    Kind.SOLVE, Kind.CHECK -> 4
                    else -> 3
                }
                assertEquals(t.id, count, t.fields.size)
            }
        }
    }

    @Test fun everyFilmHasTimedCaptions() {
        for (t in catalog.tools) {
            val scenes = t.scenes()
            assertTrue(t.id, scenes.size in 2..4 && scenes.none { it.isBlank() || "null" in it })
            val timeline = t.timeline(scenes)
            assertEquals(0L, timeline.first())
            assertEquals(scenes.size + 1, timeline.size)
            assertTrue(t.id, timeline.zipWithNext().all { (a,b) -> b-a in 1700L..7000L })
        }
        assertEquals(500, catalog.tools.map { it.scenes() }.distinct().size)
    }

    @Test fun allExamplesWorkAndUseEveryInput() {
        for (t in catalog.groups.getValue(Kind.SOLVE)) {
            assertTrue(t.id, t.labels.size in 1..3)
            assertEquals(t.id, t.labels.size, t.example.size)
            assertNotNull(t.id, t.calculate(t.example))
            t.labels.indices.forEach { assertTrue(t.id, ('a'+it).toString() in t.fields[2].split(' ')) }
            assertNull(t.id, t.calculate(listOf("")))
        }
    }

    @Test fun videoAndCalculatorShowTheSameWorking() {
        val read = catalog.byId.getValue("solve-reading-time")
        assertEquals("12 × 5 = 60 min", read.scenes().last())
        val time = catalog.byId.getValue("solve-time-per-mark")
        assertEquals("(90 − 10) ÷ 40", time.working(listOf("90", "10", "40")))
        assertEquals("(170 − 10) ÷ 80 = 2 min", time.scenes(listOf("170", "10", "80")).last())
        assertEquals(time.scenes(), time.scenes(listOf("120", "10", "0")))
        assertTrue(catalog.byId.getValue("solve-sphere-volume").scenes().last().contains("π"))
    }

    @Test fun workedExamples() {
        fun test(key: String, values: String, expected: String?) {
            assertEquals(key, expected, catalog.byId.getValue("solve-$key").calculate(values.split(' ')))
        }
        test("reading-time", "24 1,5", "36 min")
        test("shot-percentage", "4 5", "80 %")
        test("marks-needed", "75 65 24", "25 marks")
        test("animation-frames", "1.26 25", "32 frames")
        test("right-triangle-longest-side", "3 4", "5 units")
        test("sphere-volume", "3", "113.0973 cubic units")
        test("at-least-one-success", "50 2", "75 %")
        test("geometric-sequence", "3 2 4", "24 value")
        test("time-per-mark", "100 10 60", "1.5 min")
        test("round-robin-fixtures", "10", "45 games")
        test("fuel-use", "40 500", "8 L per 100 km")
        test("words-per-minute", "10 0", null)
        test("pendulum-period", "-1", null)
        test("reading-time", "NaN 1", null)
        test("reading-time", "1e300 1e300", null)
        test("reading-time", "10", null)
    }

    @Test fun answersAreStableAndUnambiguous() {
        for (t in catalog.groups.getValue(Kind.QUIZ)) {
            assertEquals(t.id, t.options, t.options)
            assertEquals(t.id, 3, t.options.map { it.lowercase() }.distinct().size)
            assertEquals(t.id, 1, t.options.count { it == t.fields[1] })
            assertEquals(t.id, t.fields.last(), t.scenes().last())
        }
    }

    @Test fun checklistStepsAndTemplatePromptsDiffer() {
        for (kind in listOf(Kind.WRITE, Kind.SPRINT, Kind.CHECK)) {
            for (t in catalog.groups.getValue(kind)) assertEquals(t.id, t.fields.size, t.fields.distinct().size)
        }
        val draft = catalog.byId.getValue("write-mistake-diagnosis").document(listOf("  Initial answer ", "Reason", "Plan"))
        assertTrue(draft.contains("What I wrote\nInitial answer"))
        assertTrue(draft.endsWith("Plan"))
    }

    @Test fun searchCombinesFilters() {
        val id = "solve-reading-time"
        val saved = setOf(id, "quiz-prime-check")
        assertEquals(id, catalog.filter("  TIME   reaDing ", Kind.SOLVE, saved, null).single().id)
        assertEquals("quiz-prime-check", catalog.filter("", null, saved, setOf(id)).single().id)
        assertTrue(catalog.filter("reading", Kind.QUIZ, saved, null).isEmpty())
        assertEquals(500, catalog.filter("", null, null, null).size)
    }

    @Test fun phaseTransitionsAreExactAtEveryDuration() {
        for (minutes in 1L..60L) {
            val length = minutes * 60000
            val points = listOf(0L, length/5-1, length/5, length*4/5-1, length*4/5, length-1, length, length+1)
            assertEquals(listOf(0,0,1,1,2,2,3,3), points.map { Studio.phase(it, length) })
        }
    }
}
