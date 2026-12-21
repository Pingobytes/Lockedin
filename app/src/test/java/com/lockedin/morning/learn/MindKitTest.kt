package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.Random

class MindKitTest {
    private val today = LocalDate.of(2026, 12, 21)
    private fun days(vararg back: Int) = back.map { today.minusDays(it.toLong()) }.toSet()

    @Test fun streakTodayTicked() {
        assertEquals(3, Habits.current(days(0, 1, 2), today))
        assertEquals(1, Habits.current(days(0), today))
    }

    @Test fun streakKeepsWhenTodayNotTickedYet() {
        assertEquals(2, Habits.current(days(1, 2), today))
    }

    @Test fun streakBreaksAfterAGap() {
        assertEquals(0, Habits.current(days(2, 3, 4), today))
        assertEquals(1, Habits.current(days(0, 2, 3), today))
        assertEquals(0, Habits.current(emptySet(), today))
    }

    @Test fun bestStreakWithGaps() {
        assertEquals(4, Habits.best(days(0, 1, 5, 6, 7, 8, 12)))
        assertEquals(0, Habits.best(emptySet()))
        assertEquals(1, Habits.best(days(3)))
    }

    @Test fun habitListRulesAndStorage() {
        var h = Habits.add(emptyList(), " Walk | now ")
        assertEquals("Walk   now", h[0].name)
        h = Habits.add(h, "WALK   NOW")
        assertEquals(1, h.size)
        for (i in 1..10) h = Habits.add(h, "H$i")
        assertEquals(Habits.MAX, h.size)
        h = Habits.toggle(h, 0, today)
        assertTrue(today in h[0].days)
        h = Habits.toggle(h, 0, today)
        assertFalse(today in h[0].days)
        assertEquals(Habits.MAX - 1, Habits.remove(h, 0).size)
    }

    @Test fun habitsSaveLast120DaysOnly() {
        val old = today.minusDays(130)
        val h = listOf(Habits.Habit("Read", setOf(old, today.minusDays(119), today)))
        val back = Habits.parse(Habits.format(h, today))
        assertEquals(1, back.size)
        assertEquals("Read", back[0].name)
        assertEquals(setOf(today.minusDays(119), today), back[0].days)
        assertEquals(0, Habits.parse("junk\n|2026-01-01").size)
    }

    @Test fun lastDaysRow() {
        val row = Habits.lastDays(days(0, 2), today)
        assertEquals(14, row.size)
        assertTrue(row[13]); assertFalse(row[12]); assertTrue(row[11])
    }

    @Test fun thoughtStepsInOrder() {
        assertEquals(listOf("Situation", "Feeling", "Thought", "Evidence for", "Evidence against", "A balanced thought", "Feeling again"), ThoughtRecord.STEPS.map { it.title })
        assertEquals(listOf(1, 6), ThoughtRecord.STEPS.withIndex().filter { it.value.rated }.map { it.index })
    }

    @Test fun thoughtSummary() {
        val a = listOf("Late for work", "Worried", "I will be fired", "Late twice", "Boss was kind", "One late day is fine", "Calmer")
        val r = listOf(-1, 8, -1, -1, -1, -1, 4)
        val s = ThoughtRecord.summary(a, r)
        assertTrue(s.contains("Feeling: Worried (8/10)"))
        assertTrue(s.contains("Feeling again: Calmer (4/10)"))
        assertTrue(s.contains("8 before, 4 after"))
        assertTrue(ThoughtRecord.summary(emptyList(), emptyList()).contains("(blank)"))
    }

    @Test fun valuesListsAreSound() {
        assertEquals(40, Values.ALL.size)
        assertEquals(40, Values.NAMES.toSet().size)
        assertEquals(40, Values.ALL.map { it.second }.toSet().size)
        assertTrue(Values.ALL.all { it.second.isNotBlank() && it.second.length < 90 })
    }

    @Test fun valuesPickAndNarrow() {
        var p = emptyList<String>()
        for (n in Values.NAMES.take(12)) p = Values.toggle(p, n)
        assertEquals(10, p.size)
        assertEquals(p, Values.toggle(p, "Love"))
        assertFalse(Values.canNarrow(p.take(4)))
        assertTrue(Values.canNarrow(p.take(5)))
        assertEquals(9, Values.toggle(p, p[0]).size)
        assertFalse(Values.isFinal(p)); assertTrue(Values.isFinal(p.take(5)))
        assertEquals(listOf("Honesty", "Family"), Values.parse("Honesty, Nope,Family,Honesty"))
        assertEquals("Honesty,Family", Values.format(listOf("Honesty", "Family")))
        assertEquals("Where could you be a little more honest today?", Values.prompt("Honesty"))
    }

    @Test fun strengthsListIsSound() {
        assertEquals(24, Strengths.ALL.size)
        assertEquals(24, Strengths.NAMES.toSet().size)
        assertTrue(Strengths.ALL.all { it.second.isNotBlank() })
        var p = emptyList<String>()
        for (n in Strengths.NAMES.take(10)) p = Strengths.toggle(p, n)
        assertEquals(Strengths.MAX, p.size)
        assertEquals(Strengths.parse(Strengths.format(p)), p)
    }

    @Test fun selfCareListIsSound() {
        assertEquals(5, SelfCare.GROUPS.size)
        assertTrue(SelfCare.GROUPS.all { it.second.size == 8 })
        val all = SelfCare.GROUPS.flatMap { it.second }
        assertEquals(40, all.toSet().size)
        assertEquals(all[9], SelfCare.text(SelfCare.id(1, 1)))
    }

    @Test fun selfCareResetsEachDay() {
        val saved = SelfCare.format(setOf(3, 9), today)
        assertEquals(setOf(3, 9), SelfCare.parse(saved, today))
        assertEquals(emptySet<Int>(), SelfCare.parse(saved, today.plusDays(1)))
        assertEquals(emptySet<Int>(), SelfCare.parse("garbage", today))
        assertEquals(emptySet<Int>(), SelfCare.parse("$today:99,x", today))
    }

    @Test fun selfCarePickSkipsDone() {
        val done = (0 until 39).toSet()
        assertEquals(39, SelfCare.pick(done, Random(1)))
        assertNull(SelfCare.pick((0 until 40).toSet(), Random(1)))
    }

    @Test fun cooldownSteps() {
        assertEquals(6, Cooldown.STEPS.size)
        assertTrue(Cooldown.STEPS.all { it.seconds in 10..60 && it.text.isNotBlank() })
        assertEquals(0, Cooldown.back(0)); assertEquals(5, Cooldown.next(5))
        assertEquals(3, Cooldown.next(2)); assertEquals(1, Cooldown.back(2))
        assertTrue(Cooldown.isLast(5)); assertFalse(Cooldown.isLast(4))
        assertEquals("Step 2 of 6", Cooldown.label(1))
        assertEquals(150, Cooldown.totalSeconds())
    }

    @Test fun twoMinuteTimer() {
        assertEquals(120, TwoMin.left(120_000, 0)); assertEquals(120, TwoMin.left(120_000, 1))
        assertEquals(1, TwoMin.left(1_000, 500)); assertEquals(0, TwoMin.left(1_000, 5_000))
        assertEquals("Fix the tap", TwoMin.cleanTask("  Fix the tap \n"))
    }

    @Test fun regretSummaryLeansEachWay() {
        assertEquals(8, Regret.QUESTIONS.size)
        val allYes = Regret.summary(List(8) { true })
        assertEquals(5, allYes.toGo.size); assertEquals(3, allYes.toWait.size)
        val allNo = Regret.summary(List(8) { false })
        assertEquals(3, allNo.toGo.size); assertEquals(5, allNo.toWait.size)
        val none = Regret.summary(List(8) { null })
        assertEquals(8, none.unanswered); assertTrue(none.toGo.isEmpty() && none.toWait.isEmpty())
        assertEquals(Regret.QUESTIONS[1].yesNote, Regret.summary(listOf(null, true)).toGo[0])
    }

    @Test fun journalPromptsAreSound() {
        assertEquals(5, Journal.PROMPTS.size)
        assertTrue(Journal.PROMPTS.all { it.size == 20 })
        assertEquals(100, Journal.ALL.size)
        assertEquals(100, Journal.ALL.toSet().size)
        val rng = Random(3)
        repeat(50) {
            val t = rng.nextInt(5)
            val p = Journal.ALL.first()
            assertTrue(Journal.pick(t, p, rng) in Journal.PROMPTS[t])
            assertTrue(Journal.pick(-1, p, rng) != p)
        }
    }

    @Test fun journalKeepsNewestSixty() {
        var e = emptyList<Journal.Entry>()
        for (i in 1..65) e = Journal.add(e, today, "P", "Entry $i")
        assertEquals(60, e.size)
        assertEquals("Entry 65", e[0].text)
        assertEquals("Entry 6", e.last().text)
        assertEquals(e.size, Journal.add(e, today, "P", "  ").size)
        assertEquals(59, Journal.remove(e, 3).size)
    }

    @Test fun journalSaveAndLoad() {
        val e = Journal.add(Journal.add(emptyList(), today.minusDays(1), "", "Older"), today, "A prompt?", "Line one\nLine two")
        val back = Journal.parse(Journal.format(e))
        assertEquals(2, back.size)
        assertEquals("Line one\nLine two", back[0].text)
        assertEquals("A prompt?", back[0].prompt)
        assertEquals(today.minusDays(1), back[1].day)
        assertEquals(0, Journal.parse("").size)
        assertEquals(0, Journal.parse("bad").size)
    }

    @Test fun kindLinesAndCrisisLine() {
        assertTrue(LetGo.KIND.size >= 3 && LetGo.KIND.toSet().size == LetGo.KIND.size)
        assertTrue(LetGo.KIND.contains(LetGo.line(Random(2))))
        assertTrue(Mind.CRISIS.startsWith("This is a self-help tool, not treatment."))
        assertTrue(Mind.CRISIS.contains("crisis line"))
    }
}
