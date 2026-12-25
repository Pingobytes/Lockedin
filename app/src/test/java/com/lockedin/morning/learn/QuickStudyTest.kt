package com.lockedin.morning.learn

import com.lockedin.morning.data.Card
import org.junit.Assert.*
import org.junit.Test

class QuickStudyTest {
    private val today = "2026-12-24"
    private val cards = (1L..6L).map { Card(it, "video", "text", "Private prompt", "Private answer") }
    private val round = QuickStudy.plan(today, cards, 2)

    @Test fun progressSurvivesReorderingWithoutSavingText() {
        val saved = round.answer(1, true).answer(2, false)
        val text = saved.encode()
        assertFalse(text.contains("Private"))
        val restored = QuickStudy.read(text, today)!!.reconcile(cards.reversed().map { it.id }.toSet())!!
        assertEquals(saved, restored)
        assertEquals(3L, restored.ids[restored.done])
        assertEquals(1, restored.right)
        assertNull(QuickStudy.read(text, "2026-12-25"))
    }

    @Test fun staleOrDuplicateMarksDoNotAdvanceAnotherCard() {
        val first = round.answer(1, true)
        assertEquals(first, first.answer(1, false))
        assertEquals(first, first.answer(4, true))
        assertEquals(first, first.redo())
    }

    @Test fun deletedCardsDropTheirOwnMarks() {
        val restored = round.answer(1, true).answer(2, false).reconcile(setOf(2L, 4L))!!
        assertEquals(listOf(2L, 4L), restored.ids)
        assertEquals("-", restored.marks)
        assertEquals(listOf(2L), restored.missed)
        assertNull(restored.reconcile(emptySet()))
    }

    @Test fun retryIncludesOnlyMissesAndStaysARetryAfterRestart() {
        val done = round.ids.fold(round) { r, id -> r.answer(id, id % 2L == 0L) }
        val redo = QuickStudy.read(done.redo().encode(), today)!!
        assertTrue(done.finished)
        assertTrue(redo.retry)
        assertEquals(listOf(1L, 3L), redo.ids)
        assertEquals(0, redo.done)
        assertTrue(redo.answer(1, true).answer(3, true).finished)
    }

    @Test fun freshRoundsFavourMissedAndUnseenCardsAndSkipSuspended() {
        val first = round.answer(1, true).answer(2, false)
        val next = QuickStudy.plan(today, cards.map { it.copy(suspended = it.id == 3L) }, 2, first)
        assertEquals(listOf(2L, 4L, 5L, 6L), next.ids)
        assertEquals(2, QuickStudy.plan(today, cards, 0).ids.size)
    }

    @Test fun invalidSnapshotsFallBackToANewRound() {
        listOf("", "1|0|++|1", "5|0|?|1", "5|0||3,3", "16|0||1", "1|0||1,2,3", "4|0||dog", "1|1||")
            .forEach { assertNull(QuickStudy.read("$today|$it", today)) }
    }

    @Test fun feedResumesFirstUnansweredAndPreservesOriginalAnswers() {
        val keys = listOf("first","second","third")
        val original = FeedRound(today).select("third", 2).select("first", 0).select("first", 1)
        val restored = FeedRound.read(original.encode(), today)
        assertEquals(1, restored.next(keys))
        assertEquals(0, restored.answers["first"])
        assertEquals(listOf(0), restored.mistakes(keys, listOf(1, 2, 2)))
        assertEquals(3, restored.select("second", 2).next(keys))
        assertTrue(FeedRound.read(original.encode(), "2026-12-25").answers.isEmpty())
    }

    @Test fun staleQuestionsAndInvalidChoicesCannotCount() {
        val restored = FeedRound.read("$today|a:1,b:2,c:5,d:-1,missing", today).forQuestions(listOf("b", "c", "d"))
        assertEquals(mapOf("b" to 2), restored.answers)
    }
}
