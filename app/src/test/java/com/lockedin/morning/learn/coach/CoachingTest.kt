package com.lockedin.morning.learn.coach

import com.lockedin.morning.learn.coach.Coaching.Activity
import com.lockedin.morning.learn.coach.Coaching.Ask
import com.lockedin.morning.learn.coach.Coaching.Fix
import com.lockedin.morning.learn.coach.Coaching.Item
import com.lockedin.morning.learn.coach.Coaching.Try
import com.lockedin.morning.learn.coach.Coaching.Work
import com.lockedin.morning.learn.kit.Packs
import com.lockedin.morning.learn.kit.kitJson
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class CoachingTest {
    private val a =
        Activity(
            "a1", "Fractions",
            listOf(
                Item(1, "Add", "1/2 + 1/4?", "three quarters", "Equal parts", listOf(Fix("two sixths", "Use equal parts first.")), "Now try 1/3 + 1/6."),
                Item(2, "Build", "Make a circuit", "", paths = listOf(listOf("Wire", "Lamp"), listOf("Lamp", "Wire"))),
            ),
            sections = listOf("Intro", "Example"), goals = listOf("Add fractions with different parts", "Compare two fractions"),
        )

    private fun work(name: String, answer: String, vararg asks: Ask) = Work("a1", "Fractions", name, listOf(Try(1, answer, "")), asks.toList(), listOf("Example"))

    @Test
    fun packsSurviveAChatMessage() {
        val code = Packs.wrap("sheet", Coaching.Sheet.serializer(), Coaching.sheet(a))
        val p = Packs.open("Hi! Open this:\n$code\nSee you.")!!
        assertEquals(Coaching.sheet(a), Packs.read(p, "sheet", Coaching.Sheet.serializer()))
        assertNull(Packs.read(p, "work", Work.serializer()))
        assertNull(Packs.open(code.dropLast(9)))
        assertNull(Packs.open("no code here"))
    }

    @Test
    fun theLearnerCopyHidesAnswers() {
        val s = Coaching.sheet(a)
        val raw = kitJson.encodeToString(Coaching.Sheet.serializer(), s)
        for (secret in listOf("quarters", "sixths", "equal parts first", "1/3")) assertFalse(secret, secret in raw)
        assertEquals(Coaching.Reply(true, "Now try 1/3 + 1/6."), Coaching.reply(s.tasks[0], "Three quarters"))
        assertEquals(Coaching.Reply(false, "Use equal parts first."), Coaching.reply(s.tasks[0], "two sixths"))
        assertNull(Coaching.reply(s.tasks[0], "one half"))
        assertNull(Coaching.reply(s.tasks[1], ""))
    }

    @Test
    fun hiddenAnswersStayOnThePhone() {
        val w = Work("a1", "F", "Sam", listOf(Try(1, "secret", "because", hidden = true), Try(1, "open", "")))
        assertEquals(listOf("", "open"), Coaching.send(w).tries.map { it.answer })
        assertNull(Coaching.right(a.items[0], w.tries[0]))
        assertEquals(true, Coaching.right(a.items[1], Try(2, "", "", path = 1)))
    }

    @Test
    fun laterNotesNeedASecondTry() {
        val n = Coaching.Note(1, "Look again", later = true)
        assertFalse(Coaching.open(n, listOf(Try(1, "x", ""), Try(2, "y", ""))))
        assertTrue(Coaching.open(n, listOf(Try(1, "x", ""), Try(1, "y", ""))))
    }

    @Test
    fun gapsNeedAGroup() {
        val two = listOf(work("A", "one half"), work("B", "three quarters"))
        assertTrue(Coaching.gaps(a, two).isEmpty())
        assertEquals(listOf(Coaching.Gap("Add", "Equal parts", 2, 3)), Coaching.gaps(a, two + work("C", "nine")))
        assertEquals(listOf("Intro" to 0, "Example" to 2), Coaching.pace(a, two))
    }

    @Test
    fun groupsQuestionsWithoutPrivateOnes() {
        val asks = listOf(Ask("Why do equal parts matter?"), Ask("What are equal parts?"), Ask("When is the test?"), Ask("I feel lost", true))
        val t = Coaching.topics(asks)
        assertEquals(listOf(2, 1), t.map { it.asks.size })
        assertTrue(t.none { g -> g.asks.any { it.private } })
        val plan = Coaching.plan(t, 45)
        assertEquals(45, plan.sumOf { it.minutes })
        assertEquals(45, Coaching.plan(emptyList(), 45).sumOf { it.minutes })
    }

    @Test
    fun parallelPapersCoverTheSameSkills() {
        val bank = listOf(Item(9, "add", "1/2 + 1/4?", "x"), Item(8, "Add", "1/5 + 1/5?", "2/5"))
        val v = Coaching.parallel(a, bank)
        assertEquals(listOf("1/5 + 1/5?"), v.items.map { it.q })
        assertEquals(listOf("Build"), v.missing)
    }

    @Test
    fun returnDaysAreDifferentWeekdaysAfterMarking() {
        val fri = LocalDate.of(2026, 12, 4).toEpochDay()
        val r = Coaching.returns(listOf(Coaching.Paper("Essay", fri, 10, 18), Coaching.Paper("Quiz", fri, 1, 5), Coaching.Paper("Lab", fri, 1, 5)), 90)
        assertEquals(LocalDate.of(2026, 12, 8), r[0].day)
        assertEquals(3, r.map { it.day }.distinct().size)
        assertTrue(r.none { it.day.dayOfWeek == DayOfWeek.SATURDAY || it.day.dayOfWeek == DayOfWeek.SUNDAY })
    }

    @Test
    fun findsPersonalSentencesAndGoalsWithoutQuestions() {
        val p = Coaching.personal("First divide by two. Then I told Marta the result. My brother uses this. Write to a@b.com.")
        assertEquals(listOf(false, true, true, true), p.map { it.second })
        val r = Coaching.reflect(a, listOf(Ask("How do I add fractions?"), Ask("When is lunch?")))
        assertEquals(listOf(1, 0), r.goals.map { it.second })
        assertEquals(listOf("When is lunch?"), r.outside)
    }

    @Test
    fun handoverLeavesPrivateQuestionsOut() {
        val s = Coaching.summary(listOf(work("Sam", "x", Ask("Open one"), Ask("Private one", true))), emptyList())
        assertTrue(s.any { "Open one" in it })
        assertTrue(s.none { "Private one" in it })
    }
}
