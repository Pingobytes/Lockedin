package com.lockedin.morning.learn

import com.lockedin.morning.data.Card
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class DiscoveryTest {
    private val lessons by lazy {
        File("src/main/assets/lessons").listFiles()!!.sortedBy { it.name }.flatMap { Toon.parse(it.readText()) }
    }

    @Test fun everyActivityHasItsOwnDestination() {
        assertEquals(30, Discovery.tools.size)
        assertEquals(30, Discovery.tools.map { Discovery.route(it.id) }.distinct().size)
        assertEquals("podcast", Discovery.route("podcast"))
        assertTrue(Discovery.tools.all { it.title.isNotBlank() && it.detail.isNotBlank() })
    }
    @Test fun deadlineUsesTheNearestUpcomingEvent() {
        assertEquals(7,Discovery.budget(480,520,listOf(430,487,590)))
        assertEquals(3,Discovery.budget(480,483,listOf(580)))
        assertNull(Discovery.budget(490,480,listOf(440,480)))
    }
    @Test fun offlineDurationsIncludeQuizReserve() {
        for (n in 1..30) {
            val list = Discovery.fit(lessons,emptySet(),n,12)
            assertTrue(list.size <= 8)
            assertTrue(list.sumOf { it.ms } + 45000L <= n * 60000L)
            if (n >= 3) assertTrue(list.isNotEmpty())
        }
        assertTrue(Discovery.fit(lessons, emptySet(), 0, 0).isEmpty())
    }
    @Test fun eachOfflineTopicCanBecomeAShortQuizWithStablePlaybackOrder() {
        for ((topic, pool) in lessons.groupBy { it.group }) {
            val mix = Discovery.fit(pool, emptySet(), 5, 47)
            assertTrue(topic, mix.isNotEmpty())
            assertTrue(mix.all { it.group == topic })
            assertEquals(mix.size, mix.map { it.id }.distinct().size)
            assertTrue(mix.sumOf { it.ms } <= 255_000L)
            assertTrue(Toons.pack(mix).questions.isNotEmpty())
            assertEquals(mix, Discovery.fit(pool, emptySet(), 5, 47))
        }
    }

    @Test fun shuffleChangesAnIdenticalDrawAsLongAsAnotherLessonFits() {
        val pool = lessons.sortedBy { it.ms }.take(2)
        val pick = Discovery.offlineMix(pool, emptySet(), 5, 12)
        val shuffled = Discovery.offlineMix(pool, emptySet(), 5, 12, pick.map { it.id })
        assertEquals(2, pick.size)
        assertEquals(pick.reversed(), shuffled)
        val only = pool.take(1)
        assertEquals(only, Discovery.offlineMix(only, emptySet(), 5, 12, only.map { it.id }))
    }

    @Test fun shortPlaylistHasAHardCutoffAtTheQuizReserve() {
        val shortest = lessons.minBy { it.ms }
        val need = shortest.ms + 45_000L
        assertTrue(Discovery.fitWithin(lessons, emptySet(), need - 1, 123).isEmpty())
        assertEquals(listOf(shortest), Discovery.fitWithin(listOf(shortest), emptySet(), need, 123))
    }
    @Test fun mysteryPrefersOtherSubjects() {
        val seen = lessons.filter { it.group == "Biology" }.take(4).map { it.id }.toSet()
        repeat(40) { assertNotEquals("Biology", Discovery.mystery(lessons,seen,it.toLong())!!.group) }
        assertNotNull(Discovery.mystery(lessons,lessons.map { it.id }.toSet(),4))
    }
    @Test fun practiceFavoursExamThenDueThenLapsesAndSkipsPaused() {
        val c = Card(1,"v","flash","term","definition",state=2,due=100)
        val bank = listOf(c,c.copy(id=2,lapses=5),c.copy(id=3,videoId="exam",due=201),
            c.copy(id=4,lapses=12,due=501),c.copy(id=5,suspended=true,lapses=20))
        assertEquals(listOf(3L,2L,1L,4L),Discovery.rank(bank,setOf("exam"),200).map { it.id })
    }
    @Test fun chunksPreserveWordsAndHandleLongLines() {
        val text = "A sentence about tides.\n" + "Longword".repeat(140) + " Then came the rain."
        val list = Discovery.chunks(text,70)
        assertTrue(list.all { it.length in 1..70 })
        assertEquals(text.filterNot { it.isWhitespace() },list.joinToString("").filterNot { it.isWhitespace() })
        assertTrue(Discovery.chunks("  ").isEmpty())
    }
    @Test fun numberedDaysAndWeeks() {
        val d = LocalDate.parse("2026-12-24")
        assertEquals("2026-12-21",Discovery.week(d).toString())
        assertEquals(Discovery.week(d),Discovery.week(d.plusDays(3)))
        assertNotEquals(Discovery.season(d),Discovery.season(d.plusDays(8)))
        assertEquals(4,Discovery.stage(26))
        assertEquals(1,Discovery.stage(4))
        assertFalse(Discovery.comeback(null,d))
        assertTrue(Discovery.comeback(d.minusDays(3),d))
    }
    @Test fun forecastCountsHoursAndHandlesEmptyInput() {
        assertEquals(listOf(9 to 3,14 to 2,0 to 1),Discovery.forecast(listOf(9,14,14,9,23,9,0,24,-1)))
        assertTrue(Discovery.forecast(emptyList()).isEmpty())
    }
    @Test fun stallsExcludeIntentionalPauses() {
        assertFalse(Discovery.stalled(99999,false,true,false))
        assertTrue(Discovery.stalled(18000,false,false,false))
        assertTrue(Discovery.stalled(18000,false,true,true))
        assertFalse(Discovery.stalled(17999,true,true,false))
        assertTrue(Discovery.stalled(18001,true,true,false))
    }
    @Test fun searchAndCommands() {
        assertTrue(Discovery.matches("What is a café?", "A local cafe"))
        assertTrue(Discovery.matches("What is gravity?", "Gravity attracts objects"))
        assertFalse(Discovery.matches("What is a", "something"))
        assertEquals("next", Discovery.command(" Next question! "))
        assertEquals("save", Discovery.command("Make a flashcard."))
        assertEquals("", Discovery.command("Don't save"))
        assertEquals("stop", Discovery.command("Stop"))
    }

    @Test fun offlineExamplesHaveSupportingLessons() {
        val expected = setOf("percent","foodchain","angles","moon","graph","water","forces","eye","circuit","energy","sound","eclipse")
        assertTrue(lessons.map { it.id }.containsAll(expected))
        assertTrue(lessons.all { it.says.size > 2 && it.questions.isNotEmpty() && it.cards.isNotEmpty() })
    }

    @Test fun languagePracticeHasMatchingSituations() {
        val prompts = listOf(0,1,2,3,4,6,7).map { Speak.lines("es-ES","")[it].meaning }
        for (language in Speak.LANGUAGES.filterNot { it.tag.startsWith("en") }) {
            val lines = Speak.lines(language.tag, "")
            assertTrue(prompts.all { prompt -> lines.any { it.meaning == prompt && it.text.isNotEmpty() } })
        }
    }

    @Test fun queuedLibraryShortcutsDoNotCollideWithNewActivities() {
        assertEquals("studyfilm",Discovery.route("library:studyfilm"))
        assertEquals("discover/film",Discovery.route("film"))
        assertEquals("discover/exit",Discovery.route("exit"))
    }
}
