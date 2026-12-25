package com.lockedin.morning.learn.skill

import com.lockedin.morning.data.DayStat
import com.lockedin.morning.learn.SkillBook.Entry
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class ProofTest {
    private val d = LocalDate.of(2026, 10, 1)
    private fun e(day: Long, solo: Boolean, problem: String = "p", context: String = "", method: String = "", mode: String = "Solo", topic: String = "t") =
        Entry(topic, d.plusDays(day), problem, "", mode, if (solo) "Unaided" else "Still learning", 50, context, method, false, "", "")

    @Test fun aNewSituationIsNotFamiliar() {
        val (old, new) = Proof.familiar(listOf(e(0, true, context = "Shop"), e(1, true, context = "shop "), e(2, false, context = "Bus"), e(3, true)))
        assertEquals(1, old.size); assertEquals(2, new.size); assertEquals(50, Proof.share(new)); assertNull(Proof.share(emptyList()))
    }

    @Test fun lastingNeedsASuccessFirst() {
        assertEquals(20 to 5, Proof.lasts(listOf(e(0, true), e(20, true), e(25, false), e(60, true))))
        assertEquals(null to null, Proof.lasts(listOf(e(0, false), e(9, true))))
    }

    @Test fun strengthLevels() {
        assertEquals(Proof.Strength.None, Proof.strength(listOf(e(0, false))))
        assertEquals(Proof.Strength.Same, Proof.strength(listOf(e(0, true), e(1, true, "P"))))
        assertEquals(Proof.Strength.Narrow, Proof.strength(listOf(e(0, true), e(1, true, "q"))))
        assertEquals(Proof.Strength.Good, Proof.strength(listOf(e(0, true, context = "a"), e(1, true, "q", "b"))))
    }

    @Test fun methodsBeforeTheFirstSuccess() {
        val l = listOf(e(0, false, method = "Video"), e(3, false, method = "Drawing"), e(5, true, method = "x"), e(6, true), e(0, true, topic = "u"))
        assertEquals(listOf("drawing" to 1), Proof.methods(l))
    }

    @Test fun practiceAndMix() {
        assertEquals(2 to 12, Proof.practised(listOf(e(0, true), e(0, true), e(1, true), e(-60, true)), 3, d.plusDays(3)))
        assertTrue(Proof.verdict(0, 12, null).contains("nothing about the difficulty"))
        assertEquals(listOf(50, 0, 50), Proof.mix(listOf(e(0, true), e(1, true, mode = "Practical"))).getValue("2026 · 4"))
        assertEquals(d.plusDays(1), Proof.firstPractical(listOf(e(0, true), e(1, true, mode = "Practical")))!!.date)
    }

    @Test fun ownMetricAndAnswers() {
        val days = listOf(DayStat("a", reviews = 50, distractSec = 600), DayStat("b"))
        assertEquals(10.0, Proof.value(Proof.Metric("m", "Minutes in distracting apps", "Per active day"), days)!!, .01)
        assertNull(Proof.value(Proof.Metric("m", "Lessons", "Per focus hour"), days))
        assertEquals(50 to 4L, Proof.answers(listOf(Proof.Ask("a", 1, 2, done = 5), Proof.Ask("b", 1))))
        assertEquals(Triple("Ann", 1, 2), Proof.sources(listOf(Proof.Feedback("Ann", "", 1, true), Proof.Feedback("Ann", "", 1), Proof.Feedback("Bo", "", 1)))[0])
    }
}
