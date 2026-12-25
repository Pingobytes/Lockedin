package com.lockedin.morning.learn

import com.lockedin.morning.data.Video
import com.lockedin.morning.data.VideoStatus
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class LessonPreferencesTest {
    private val normal = VideoRange(8, 23)
    private val short = VideoRange(4, 10)
    private val friday = LocalDate.parse("2026-12-25")

    @Test fun deferredPicksLeaveTheQueueIntactUntilTheNextSession() {
        val list = listOf(Video("done", "", "", status = VideoStatus.DONE),
            Video("one", "", ""), Video("two", "", ""), Video("three", "", ""))
        assertEquals("one", nextInQueue(list, emptySet())?.id)
        assertEquals("two", nextInQueue(list, setOf("one"))?.id)
        assertEquals("three", nextInQueue(list, setOf("one", "two"))?.id)
        assertNull(nextInQueue(list, setOf("one", "two", "three")))
        assertEquals("one", nextInQueue(list, emptySet())?.id)
    }

    @Test fun weekendOverrideSwitchesOnSaturdayAndOffOnMonday() {
        assertEquals(normal, VideoRange.on(friday, normal, short))
        assertEquals(short, VideoRange.on(friday.plusDays(1), normal, short))
        assertEquals(short, VideoRange.on(friday.plusDays(2), normal, short))
        assertEquals(normal, VideoRange.on(friday.plusDays(3), normal, short))
        assertEquals(normal, VideoRange.on(friday.plusDays(1), normal, null))
    }

    @Test fun invalidRangesCannotReplaceTheDefault() {
        assertFalse(VideoRange.valid(2, 30))
        assertFalse(VideoRange.valid(15, 10))
        assertFalse(VideoRange.valid(3, 241))
        assertTrue(VideoRange.valid(3, 240))
        assertTrue(VideoRange.valid(30, 30))
        assertEquals(normal, VideoRange.on(friday.plusDays(1), normal, VideoRange(60, 30)))
        assertEquals(VideoRange(15, 30), VideoRange.on(friday, VideoRange(0, 0), null))
    }

    @Test fun wholeChannelMatchingKeepsRelatedNamesSeparate() {
        val rules = ChannelRules().change("TED", ChannelChoice.MUTE)
        assertFalse(rules.allows(" @Ted "))
        assertTrue(rules.allows("TED-Ed"))
        assertEquals(listOf("TED-Ed", "Big Think"), rules.sources(listOf("TED", "TED-Ed", "Big Think", "bigthink")))
    }

    @Test fun changingAPreferenceReplacesItsPriorValueAndInvalidatesCache() {
        val muted = ChannelRules().change("CrashCourse", ChannelChoice.MUTE)
        val preferred = muted.change("Crash Course", ChannelChoice.PREFER)
        assertTrue(preferred.muted.isEmpty())
        assertEquals(ChannelChoice.PREFER, preferred.choice("crashcourse"))
        assertNotEquals(muted.cacheKey, preferred.cacheKey)
        assertEquals(ChannelRules(), preferred.change("CRASHCOURSE", ChannelChoice.NORMAL))
        assertEquals(listOf("A"), preferred.sources(listOf("A")))
    }

    private fun candidate(id: String, channel: String, sec: Int) = YouTube.Candidate(id, id, channel, sec)
    private val pool = listOf(
        candidate("a", "One", 480), candidate("b", "One", 1380),
        candidate("c", "Two", 600), candidate("d", "Three", 600),
        candidate("short", "One", 479), candidate("long", "Two", 1381)
    )

    private fun picks(rules: ChannelRules, seen: Set<String> = emptySet()) =
        YouTube.select(pool, listOf("One", "Two", "Three"), normal.seconds.first, normal.seconds.last, seen, 16, rules)

    @Test fun automaticPicksRespectBothBoundsAndRotateChannels() {
        val ranked = picks(ChannelRules(setOf("One"), setOf("Three")))
        assertEquals(setOf("a", "b", "c"), ranked.map { it.id }.toSet())
        assertEquals(listOf("One", "Two", "One"), ranked.map { it.channel })
    }

    @Test fun allMutedOrSeenCannotFallBackToExcludedVideos() {
        assertTrue(picks(ChannelRules(muted = setOf("One", "Two", "Three"))).isEmpty())
        assertTrue(picks(ChannelRules(), pool.map { it.id }.toSet()).isEmpty())
        assertTrue(YouTube.select(pool, emptyList(), 0, 2000, emptySet(), 3, ChannelRules()).isEmpty())
    }

    @Test fun unknownLengthIsCheckedLaterAndDuplicateIdsOnlyAppearOnce() {
        val item = candidate("new", "One", 0)
        val result = YouTube.select(listOf(item, item), listOf("One"), 480, 1380, emptySet(), 4, ChannelRules())
        assertEquals(listOf(item), result)
    }
}
