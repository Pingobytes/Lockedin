package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlanKitTest {
    // Matrix
    @Test fun matrixAddRemoveCapAndRoundTrip() {
        var l = emptyList<Matrix.Task>()
        l = Matrix.add(l, "  Pay  rent ", 0)
        l = Matrix.add(l, "Call | Sam", 2)
        l = Matrix.add(l, "", 1)
        l = Matrix.add(l, "x", 9)
        assertEquals(2, l.size)
        assertEquals("Pay rent", l[0].text)
        assertEquals(l, Matrix.read(Matrix.write(l)))
        assertEquals(1, Matrix.count(l, 2))
        assertEquals(listOf(l[1]), Matrix.inBox(l, 2))
        assertEquals(listOf(l[1]), Matrix.remove(l, l[0]))
        var full = emptyList<Matrix.Task>()
        repeat(60) { full = Matrix.add(full, "t$it", it % 4) }
        assertEquals(Matrix.MAX, full.size)
    }

    // Slots
    @Test fun slotsResetOnNewDayAndKeepHistory() {
        var s = Slots.empty(3, 100)
        for (i in 0..2) { s = Slots.setText(s, i, "task $i"); s = Slots.toggle(s, i) }
        assertTrue(100L in s.full)
        val next = Slots.read(Slots.write(s), 3, 101)
        assertEquals(101L, next.day)
        assertEquals(listOf("", "", ""), next.texts)
        assertEquals(0, Slots.doneCount(next))
        assertEquals(setOf(100L), next.full)
        val same = Slots.read(Slots.write(s), 3, 100)
        assertEquals(s, same)
    }

    @Test fun slotsStreak() {
        val full = (96L..100L).toSet() + 90L
        val s = Slots.State(100, listOf("a"), listOf(false), full)
        assertEquals(5, Slots.streak(s, 100))
        assertEquals(5, Slots.streak(s.copy(day = 101), 101))   // today not done yet: streak stays
        assertEquals(0, Slots.streak(s.copy(day = 103), 103))   // a missed day breaks it
        assertEquals(0, Slots.streak(Slots.empty(3, 5), 5))
    }

    @Test fun slotsUntickRemovesFullDay() {
        var s = Slots.empty(3, 10)
        for (i in 0..2) s = Slots.toggle(Slots.setText(s, i, "t"), i)
        assertEquals(1, Slots.streak(s, 10))
        s = Slots.toggle(s, 1)
        assertFalse(10L in s.full)
        assertEquals(0, Slots.streak(s, 10))
    }

    @Test fun slotsEmptyCannotBeTickedAndOneThreeFive() {
        var s = Slots.empty(9, 7)
        s = Slots.toggle(s, 0)
        assertEquals(0, Slots.doneCount(s))
        for (i in 0..8) s = Slots.toggle(Slots.setText(s, i, "a$i"), i)
        assertEquals(9, Slots.doneCount(s))
        assertEquals(1, Slots.streak(s, 7))
        assertEquals(s, Slots.read(Slots.write(s), 9, 7))
        s = Slots.setText(s, 4, "")
        assertFalse(s.done[4])
        assertEquals(0, Slots.streak(s, 7))
    }

    @Test fun slotsBadTextGivesEmpty() {
        assertEquals(Slots.empty(3, 5), Slots.read("", 3, 5))
        assertEquals(Slots.empty(3, 5), Slots.read("garbage", 3, 5))
    }

    // Blocks
    @Test fun blocksTimeLabels() {
        assertEquals("6:00", Blocks.time(0))
        assertEquals("6:30", Blocks.time(1))
        assertEquals("22:00", Blocks.time(32))
    }

    @Test fun blocksRejectOverlap() {
        var r = Blocks.add(emptyList(), 2, 5, "Work", 0)
        assertNull(r.error)
        assertEquals(Blocks.Block(2, 6, 0, "Work"), r.blocks[0])
        assertEquals(2.0, Blocks.hours(r.blocks), 0.0)
        val bad = Blocks.add(r.blocks, 4, 8, "Clash", 1)
        assertNotNull(bad.error)
        assertEquals(r.blocks, bad.blocks)
        assertNotNull(Blocks.add(r.blocks, 0, 2, "Touch edge", 1).error)   // slot 2 is taken
        r = Blocks.add(r.blocks, 6, 6, "Next", 1)                          // right after: no overlap
        assertNull(r.error)
        assertEquals(2.5, Blocks.hours(r.blocks), 0.0)
        assertEquals("2.5", Blocks.hoursText(2.5)); assertEquals("3", Blocks.hoursText(3.0))
    }

    @Test fun blocksEndBeforeStartAndLimits() {
        assertEquals(Blocks.Block(3, 6, 0, "A"), Blocks.add(emptyList(), 5, 3, "A", 0).blocks[0])
        assertNotNull(Blocks.add(emptyList(), 0, 40, "A", 0).error)
        assertNotNull(Blocks.add(emptyList(), 0, 1, " ", 0).error)
        assertNull(Blocks.add(emptyList(), 30, 31, "Last", 0).error)
        var l = emptyList<Blocks.Block>()
        for (i in 0 until 40 step 2) if (i < 32) l = Blocks.add(l, i, i, "b$i", 0).blocks
        assertEquals(16, l.size)
    }

    @Test fun blocksCapTwenty() {
        var l = emptyList<Blocks.Block>()
        for (i in 0 until 20) l = (Blocks.Block(i, i + 1, 0, "b") .let { l + it })
        assertNotNull(Blocks.add(l, 25, 25, "more", 0).error)
    }

    @Test fun blocksSavedForTodayOnly() {
        val l = Blocks.add(Blocks.add(emptyList(), 0, 1, "Study", 2).blocks, 4, 5, "Walk", 3).blocks
        assertEquals(l, Blocks.read(Blocks.write(l, 50), 50))
        assertTrue(Blocks.read(Blocks.write(l, 50), 51).isEmpty())
        assertEquals(Blocks.Block(0, 2, 2, "Study"), Blocks.blockAt(l, 1))
        assertNull(Blocks.blockAt(l, 2))
        assertTrue(Blocks.read("50\n3|2|0|x\n0|99|0|y", 50).isEmpty())
    }

    // Weekly
    @Test fun weeklyRoundTrip() {
        assertEquals(7, Weekly.PROMPTS.size)
        val r = Weekly.Review(20000, listOf("a", "", "c", "d | e", "", "f", "g"))
        val back = Weekly.read(Weekly.write(r))!!
        assertEquals(20000L, back.day)
        assertEquals(listOf("a", "", "c", "d e", "", "f", "g"), back.answers)
        assertNull(Weekly.read(""))
        assertNull(Weekly.read(Weekly.write(Weekly.Review(1, List(7) { "" }))))
    }

    // DecisionJournal
    @Test fun decisionsParseAndFormat() {
        assertEquals(LocalDate.of(2026, 12, 21), DecisionJournal.parseDate("2026-12-21"))
        assertNull(DecisionJournal.parseDate("2026-13-40"))
        assertNull(DecisionJournal.parseDate("tomorrow"))
        assertEquals("2024-02-29", DecisionJournal.formatDate(LocalDate.of(2024, 2, 29)))
    }

    @Test fun decisionsSortedAndRoundTrip() {
        var l = emptyList<DecisionJournal.Item>()
        l = DecisionJournal.add(l, "Buy a bike", "Health", "Ride daily", LocalDate.of(2027, 3, 1))
        l = DecisionJournal.add(l, "Change job", "Growth", "Happier", LocalDate.of(2027, 1, 1))
        assertEquals(listOf("Change job", "Buy a bike"), l.map { it.what })
        l = DecisionJournal.setOutcome(l, 0, "It went well")
        val back = DecisionJournal.read(DecisionJournal.write(l))
        assertEquals(l, back)
        assertFalse(DecisionJournal.due(l[0], LocalDate.of(2027, 6, 1)))      // has an outcome
        assertTrue(DecisionJournal.due(l[1], LocalDate.of(2027, 3, 1)))
        assertFalse(DecisionJournal.due(l[1], LocalDate.of(2027, 2, 28)))
        assertEquals(1, DecisionJournal.remove(l, 0).size)
        assertTrue(DecisionJournal.read("a|b|c|notadate|").isEmpty())
    }

    @Test fun decisionsCapAndLater() {
        var l = emptyList<DecisionJournal.Item>()
        repeat(70) { l = DecisionJournal.add(l, "d$it", "", "", LocalDate.of(2027, 1, 1).plusDays(it.toLong())) }
        assertEquals(DecisionJournal.MAX, l.size)
        assertEquals(LocalDate.of(2026, 12, 28), DecisionJournal.later(LocalDate.of(2026, 12, 21), 7))
        assertEquals(LocalDate.of(2027, 3, 21), DecisionJournal.later(LocalDate.of(2026, 12, 21), -3))
        assertEquals(LocalDate.of(2024, 2, 29), DecisionJournal.later(LocalDate.of(2024, 1, 31), -1))
    }

    // Ladder
    @Test fun ladderProgress() {
        var s = GoalLadder.setGoal(GoalLadder.EMPTY, "Run 5 km")
        s = GoalLadder.addMilestone(s, "Week 1")
        s = GoalLadder.addMilestone(s, "Week 2")
        assertEquals(0f, GoalLadder.overall(s), 0f)
        for (t in listOf("a", "b", "c", "d")) s = GoalLadder.addStep(s, 0, t)
        assertEquals(3, s.milestones[0].steps.size)
        s = GoalLadder.addStep(s, 1, "x")
        s = GoalLadder.toggleStep(s, 0, 0)
        assertEquals(1f / 3f, GoalLadder.progress(s.milestones[0]), 0.0001f)
        assertEquals(0f, GoalLadder.progress(s.milestones[1]), 0f)
        assertEquals(0.25f, GoalLadder.overall(s), 0.0001f)
        s = GoalLadder.toggleStep(s, 1, 0)
        assertEquals(0.5f, GoalLadder.overall(s), 0.0001f)
        assertEquals(50, GoalLadder.percent(GoalLadder.overall(s)))
        assertEquals(33, GoalLadder.percent(1f / 3f))
        assertEquals(s, GoalLadder.read(GoalLadder.write(s)))
        s = GoalLadder.removeStep(s, 0, 0)
        assertEquals(2, s.milestones[0].steps.size)
        assertEquals(1, GoalLadder.removeMilestone(s, 0).milestones.size)
    }

    @Test fun ladderLimits() {
        var s = GoalLadder.EMPTY
        repeat(6) { s = GoalLadder.addMilestone(s, "m$it") }
        assertEquals(4, s.milestones.size)
        assertEquals(s, GoalLadder.addMilestone(s, " "))
        assertEquals(s, GoalLadder.addStep(s, 9, "x"))
        assertEquals(GoalLadder.EMPTY, GoalLadder.read(""))
    }

    // Meeting cost
    @Test fun meetingCostMaths() {
        assertEquals(50.0, MeetCost.cost(5, 20.0, 30.0), 1e-9)
        assertEquals(0.0, MeetCost.cost(0, 20.0, 30.0), 1e-9)
        assertEquals(0.0, MeetCost.cost(5, -3.0, 30.0), 1e-9)
        assertEquals(MeetCost.cost(4, 30.0, 15.0), MeetCost.running(4, 30.0, 900), 1e-9)
        assertEquals(1.0, MeetCost.running(6, 60.0, 10), 1e-9)
        assertEquals(12.5, MeetCost.parse("12,5")!!, 0.0)
        assertEquals(12.5, MeetCost.parse(" 12.5 ")!!, 0.0)
        assertNull(MeetCost.parse("abc")); assertNull(MeetCost.parse("-4")); assertNull(MeetCost.parse(""))
        assertEquals("0:09", MeetCost.clock(9)); assertEquals("1:05", MeetCost.clock(65)); assertEquals("1:01:01", MeetCost.clock(3661))
    }

    // EventCountdowns
    @Test fun countdownDaysLeftAndLeapYears() {
        assertEquals(0L, EventCountdowns.daysLeft(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 21)))
        assertEquals(10L, EventCountdowns.daysLeft(LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 21)))
        assertEquals(2L, EventCountdowns.daysLeft(LocalDate.of(2024, 3, 1), LocalDate.of(2024, 2, 28)))   // leap year
        assertEquals(1L, EventCountdowns.daysLeft(LocalDate.of(2023, 3, 1), LocalDate.of(2023, 2, 28)))   // not a leap year
        assertEquals(366L, EventCountdowns.daysLeft(LocalDate.of(2025, 1, 1), LocalDate.of(2024, 1, 1)))
        assertEquals(365L, EventCountdowns.daysLeft(LocalDate.of(2026, 1, 1), LocalDate.of(2025, 1, 1)))
        assertEquals(-5L, EventCountdowns.daysLeft(LocalDate.of(2026, 12, 16), LocalDate.of(2026, 12, 21)))
        assertEquals(1461L, EventCountdowns.daysLeft(LocalDate.of(2028, 2, 29), LocalDate.of(2024, 2, 29)))
    }

    @Test fun countdownBandsLabelsAndSaving() {
        assertEquals(listOf(4, 0, 1, 1, 2, 2, 3), listOf(-1L, 0L, 1L, 7L, 8L, 30L, 31L).map(EventCountdowns::band))
        assertEquals("today!", EventCountdowns.label(0)); assertEquals("1 day left", EventCountdowns.label(1))
        assertEquals("12 days left", EventCountdowns.label(12)); assertEquals("3 days ago", EventCountdowns.label(-3))
        var l = EventCountdowns.add(emptyList(), "Trip", LocalDate.of(2027, 5, 1))
        l = EventCountdowns.add(l, "Exam", LocalDate.of(2027, 2, 1))
        assertEquals(listOf("Exam", "Trip"), l.map { it.name })
        assertEquals(l, EventCountdowns.read(EventCountdowns.write(l)))
        repeat(12) { l = EventCountdowns.add(l, "e$it", LocalDate.of(2027, 6, 1)) }
        assertEquals(EventCountdowns.MAX, l.size)
        assertEquals(1, EventCountdowns.remove(EventCountdowns.add(emptyList(), "A", LocalDate.of(2027, 1, 1)) + EventCountdowns.Item("B", LocalDate.of(2027, 1, 2)), 0).size)
    }

    // Brain dump
    @Test fun brainDumpParseGroupAndText() {
        val items = BrainDump.parse("Call mum\n\n  Buy milk  \nCall mum\nTidy desk\nOld email")
        assertEquals(listOf("Call mum", "Buy milk", "Tidy desk", "Old email"), items)
        val choices = listOf(0, 1, 2, 3)
        assertEquals(listOf("Buy milk"), BrainDump.group(items, choices, 1))
        assertEquals("Do:\n- Call mum\n\nDelegate:\n- Buy milk\n\nSchedule:\n- Tidy desk\n\nLet go:\n- Old email", BrainDump.asText(items, choices))
        assertEquals("Do:\n- Call mum", BrainDump.asText(items, listOf(0, -1, -1, -1)))
        assertEquals(BrainDump.MAX, BrainDump.parse((1..80).joinToString("\n") { "t$it" }).size)
    }
}
