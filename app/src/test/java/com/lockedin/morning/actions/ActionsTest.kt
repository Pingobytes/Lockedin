package com.lockedin.morning.actions

import com.lockedin.morning.data.*
import java.io.File
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

private val start = 1_700_000_000_000L

private fun demo(raw: String) =
    Input(
        raw = raw,
        now = start + 91 * 86400000L,
        videos =
            listOf(
                Video("A", "Chemistry", "Science", 600, status = 0, addedAt = start),
                Video("B", "Physics", "Studio", 1200, status = 0, addedAt = start),
                Video("C", "Maths", "School", 180, status = 0, addedAt = start),
                Video(
                    "D",
                    "Sports",
                    "Health",
                    120,
                    status = 2,
                    addedAt = start,
                    completedAt = start + 1000000,
                    notes = "01:05 Why?",
                    quizTotal = 5,
                    quizScore = 3,
                ),
                Video(
                    "E",
                    "Nature",
                    "World",
                    800,
                    status = 2,
                    addedAt = start,
                    completedAt = start + 2000000,
                ),
            ),
        cards =
            listOf(
                Card(1, "a", "flash", "Capital", "Oslo", reps = 2, lapses = 3, stability = 2.0),
                Card(2, "b", "flash", "Capital", "Paris"),
                Card(3, "a", "mcq", "Select tea", "", options = "Tea\nTea", answer = 0),
            ),
        logs =
            List(30) { i ->
                ReviewLog(
                    i.toLong(),
                    i % 3 + 1L,
                    date(start).plusDays(i / 3L).toString(),
                    start + i * 36000000L,
                    i % 4 + 1,
                    i.toDouble(),
                    i + 0.2,
                )
            },
        sessions =
            List(12) { i ->
                StudySession(
                    i.toLong(),
                    date(start).plusDays(i / 2L).toString(),
                    start + i * 43200000L,
                    "Topic ${i%3}",
                    "study",
                    500 + i * 500,
                    i % 3,
                    i % 2 == 0,
                )
            },
        days =
            List(30) { i ->
                DayStat(
                    LocalDate.of(2026, 1, i + 1).toString(),
                    xp = i,
                    watchSec = i * 60,
                    lessons = i % 3,
                    reviews = i,
                    reviewsRight = i / 2,
                    gateOpens = i % 4,
                    backOuts = i % 2,
                    distractSec = i * 180,
                    focusMin = i * 2,
                    earnedSec = i * 30,
                    spentSec = i * 15,
                    exits = i % 3,
                )
            },
    )

@RunWith(Parameterized::class)
class ActionExecutionTest(private val id: String) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun ids(): List<String> = Actions.list.map { it.id }
    }

    @Test
    fun execute() {
        val a = Actions.byId.getValue(id)
        val result = a.run(demo(a.example))
        assertTrue(result.isNotBlank())
        assertFalse(result.contains("kotlin.Unit"))
        assertFalse(result.contains("NaN"))
        assertFalse(result.contains("Infinity"))
        if (a.source != Source.EDITOR) assertTrue(a.run(Input(a.example)).isNotBlank())
    }
}

class ActionsTest {
    private fun result(key: String, value: String? = null): String {
        val a = Actions.list.single { it.title.startsWith(key) }
        return a.run(demo(value ?: a.example))
    }

    @Test
    fun everyActionHasItsOwnTitleAndSafeRoute() {
        assertEquals(500, Actions.list.size)
        assertEquals(500, Actions.list.distinctBy { it.title }.size)
        assertEquals(500, Actions.byId.size)
        assertEquals(25, Actions.list.groupBy { it.group }.size)
        assertEquals(100, Actions.list.count { it.source != Source.EDITOR })
        assertTrue(
            Actions.list.all {
                it.id.matches(Regex("[a-z0-9]+(-[a-z0-9]+)*")) && it.hint.isNotBlank()
            }
        )
        val studio =
            File("src/main/assets/studio")
                .listFiles()!!
                .flatMap { it.readLines() }
                .map { it.substringBefore('|').lowercase() }
                .toSet()
        assertTrue(Actions.list.none { it.title.lowercase() in studio })
    }

    @Test
    fun carryTranscriptIntoReadingAndPreserveQuestionBoundaries() {
        val transcript = result("Create a continuous transcript")
        val result = result("Separate open questions", transcript)
        assertEquals("Questions  →  What would you change?", result.lineSequence().first())
        assertTrue(result.contains("Read the first chapter."))
    }

    @Test
    fun exportsAreExplicitAndTheRightActionsAskForMinutes() {
        assertEquals(3, Actions.list.count { it.budget })
        for (a in Actions.list.filter { it.budget }) {
            assertEquals(Source.LESSONS, a.source)
            assertTrue(runCatching { a.run(demo("0")) }.isFailure)
        }
        assertEquals(
            setOf("srt", "csv", "tsv", "md", "ics", "svg", "json", "dot", "txt"),
            Actions.list.map { it.extension }.toSet(),
        )
        assertTrue(result("Export a scale independent").endsWith("</svg>"))
        assertTrue(result("Export a dependency").startsWith("digraph"))
        assertTrue(result("Export active cards").contains("Capital\tOslo"))
        assertTrue(result("Produce a Markdown").startsWith("| Team |"))
    }

    @Test
    fun historyUsesTheBudgetAndActualAnswers() {
        assertEquals("Chemistry", result("Longest queued", "15"))
        assertEquals("Maths", result("Longest queued", "3"))
        assertEquals("Maths\nChemistry", result("Pack the most", "13"))
        assertTrue(result("Conflicting answers").contains("Oslo / Paris"))
        assertEquals("Select tea", result("Find duplicate distractors"))
        assertTrue(result("Generate timestamp").contains("youtu.be/D?t=65"))
        assertEquals("3", result("Find the longest unbroken"))
    }

    @Test
    fun transformationsPreserveMeaningfulStructure() {
        assertTrue(result("Show edits", "cat sat\n---\ncat slept").contains("− sat\n+ slept"))
        assertEquals(
            "team was",
            result("Find longest intact", "The team was great\n---\nOur team was fast"),
        )
        assertEquals("[2]", result("Find unresolved citation"))
        assertTrue(result("Export SubRip").contains("00:00:04,000 --> 00:00:17,000"))
        assertEquals("red blue green", result("Remove running", "0:00 red blue\n0:02 blue green"))
        assertTrue(result("Renumber citations", "See [7].\n[7]: Title").contains("[1]: Title"))
    }

    @Test
    fun decisionsAndPaths() {
        assertEquals(
            "16 points · Essay, Lab",
            result("Maximise task", "Quiz|20|7|10\nEssay|30|8|50\nLab|30|8|60"),
        )
        assertEquals("2", result("Count distinct routes"))
        assertEquals("A\nB", result("Find circular", "A>B\nB>A"))
        assertEquals("A → C", result("Find a shortest", "A>B\nB>C\nA>C"))
        assertTrue(result("Run instant runoff", "X>Y>Z\nX>Z>Y\nY>X>Z").endsWith("Winner · X"))
        assertEquals("20", result("Measure double booked"))
        assertEquals("2", result("Minimum simultaneous"))
        assertEquals("1", result("Count available weekdays", "2026-02-26\n2026-03-01"))
        assertTrue(result("Export all day").contains("DTSTART;VALUE=DATE:20260226"))
    }

    @Test
    fun numericAndTableFixtures() {
        assertEquals("6", result("Compute polygon", "0 0\n3 0\n0 4"))
        assertEquals("1", result("Calculate Pearson", "1 2\n2 4\n3 6"))
        assertEquals("2", result("Find exact repeating", "9 8 9 8 9"))
        assertEquals("6", result("Measure the largest fall", "3 8 5 2 11"))
        assertEquals("W L D W W", result("Create a form strip"))
        assertEquals("X|A|B\nz|5|0", result("Pivot totals", "X|Y|V\nz|A|2\nz|A|3\nz|B|0"))
        assertTrue(result("Export a quoted", "A|B\n=SUM(A1)|hi").contains("'=SUM"))
        assertTrue(result("Convert records", "A|B\nABC|He said \"go\"").contains("\\\"go\\\""))
    }

    @Test
    fun makingFixtures() {
        assertEquals(".#\n##\n..", result("Rotate pixel", "##.\n.#."))
        assertEquals("4", result("Measure exposed", "#"))
        assertEquals("2", result("Find how many identical", "Ink|3|5|Art\nPen|2|4|Art"))
        assertTrue(result("Find a subset closest", "A|2|400|B\nC|1|200|D").startsWith("1000 g"))
        assertEquals("listen, silent", result("Group exact anagrams", "listen silent"))
        assertTrue(result("Detect unresolved version", "<<<<<<< local\nA").contains("<<<<<<<"))
    }

    @Test
    fun rejectInvalidAndUnboundedInputs() {
        for ((k, v) in
            listOf(
                "Find a shortest" to "bad",
                "Order work into" to "A>B\nB>A",
                "Rotate pixel" to ".#.\n.",
                "Find unresolved" to "a".repeat(12001),
                "Find all tied" to "NaN 3",
                "Run instant" to "A>B\nB>C",
                "Measure double" to "11:00-10:00",
            )) {
            assertTrue(k, runCatching { result(k, v) }.isFailure)
        }
    }
}
