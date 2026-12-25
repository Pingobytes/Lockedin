package com.lockedin.morning.learn.quiz

import com.lockedin.morning.learn.Ai
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class QuizToolsTest {
    private val text = "The heart pumps blood through the body. Plants use sunlight to make sugar. The treaty was signed in 1648 in Münster and Osnabrück."

    @Test
    fun findsTheNearestSentence() {
        val lines = Evidence.split(text)
        assertEquals(3, lines.size)
        assertEquals(lines[1], Evidence.nearest(lines, "What do plants make?", "Sugar"))
        assertEquals(lines[2], Evidence.linked(lines, "When was the treaty signed?", "In 1648"))
        assertNull(Evidence.nearest(lines, "What do plants make?", "Protein"))
        assertNull(Evidence.linked(lines, "Which gas do cars burn?", "Sugar"))
        assertNull(Evidence.nearest(emptyList(), "a", "b"))
    }

    @Test
    fun labelsSkills() {
        assertEquals(Skill.Number, Skill.of("How many bones does an adult have?"))
        assertEquals(Skill.Why, Skill.of("Why is the sky blue?"))
        assertEquals(Skill.Apply, Skill.of("You're in a meeting. What should you do?"))
        assertEquals(Skill.Fact, Skill.of("What is the capital of France?"))
    }

    @Test
    fun mixUpsReplaceOneWrongOption() {
        val all = MixUps.add(MixUps.add(emptyList(), "Mitosis", "Meiosis"), "mitosis", "meiosis")
        assertEquals(1, all.size)
        assertEquals(2, all[0].n)
        assertEquals(all, MixUps.read(MixUps.write(all)))
        val q = Ai.Mcq("Which makes two equal cells?", listOf("Osmosis", "Mitosis", "Budding"), 1, "", "")
        val n = MixUps.use(q, all)
        assertEquals("Mitosis", n.options[n.answer])
        assertEquals(listOf("Osmosis", "Mitosis", "meiosis"), n.options)
        assertEquals(n, MixUps.use(n, all))
        assertEquals(all, MixUps.add(all, "Mitosis", "mitosis"))
        assertEquals(listOf("mitosis"), MixUps.of(all, "Meiosis"))
    }

    private fun fit(a: String, b: String) = Units.compare(Units.read(a)!!, Units.read(b)!!)

    @Test
    fun readsUnits() {
        assertEquals(Units.Fit.Converted, fit("1500 m", "1.5 km"))
        assertEquals(Units.Fit.Converted, fit("1,500 m", "1.5 km"))
        assertEquals(Units.Fit.Same, fit("1,5 kilometres", "1.5 kilometres"))
        assertEquals(Units.Fit.Converted, fit("8 km", "5 miles"))
        assertEquals(Units.Fit.Converted, fit("212 °F", "100 °C"))
        assertEquals(Units.Fit.Different, fit("99 °C", "100 °C"))
        assertEquals(Units.Fit.Different, fit("210 °F", "100 °C"))
        assertEquals(Units.Fit.Converted, fit("36 km/h", "10 m/s"))
        assertEquals(Units.Fit.Different, fit("5 kg", "5 km"))
        assertEquals(Units.Fit.NoUnit, fit("5", "5 km"))
        assertEquals(Units.Fit.Converted, fit("0.5", "50%"))
        assertEquals(Units.Fit.NoUnit, fit("50", "50%"))
        assertEquals(Units.Fit.Different, fit("1941", "1942"))
        assertEquals(Units.Fit.Same, fit("3 x 10^8 m/s", "300000000 m/s"))
        assertEquals(Units.Fit.Different, fit("5 mW", "5 MW"))
        assertNull(Units.read("5 dogs"))
        assertNull(Units.read("Paris"))
        assertNull(Units.read("1.2.3"))
    }

    private val base = Workshop().put(Workshop.Source(1, "Notes", text))

    @Test
    fun extraAnswersNeedTheSource() {
        val w = base.put(Workshop.Own(2, "Where was the treaty signed?", listOf("Münster", "Osnabrück", "Vienna"), 1))
        val o = w.items[0]
        assertEquals(listOf("Münster", "Osnabrück"), w.credited(o))
        assertEquals(Workshop.Mark.Right, w.mark(o, "munster"))
        assertEquals(Workshop.Mark.Other, w.mark(o, "Osnabruck"))
        assertEquals(Workshop.Mark.Wrong, w.mark(o, "Vienna"))
        assertFalse(w.unproven(o))
        assertEquals(w, Workshop.read(w.json()))
    }

    @Test
    fun findsQuestionsWithAChangedSource() {
        val w = base.put(Workshop.Own(2, "When was the treaty signed?", listOf("1648"), 1)).put(Workshop.Own(3, "What do plants make?", listOf("sugar"), 1))
        assertEquals(2, w.ready().size)
        val n = w.put(Workshop.Source(1, "Notes", text.replace("1648", "1649")))
        assertEquals(listOf(3L), n.ready().map { it.id })
        val c = n.changes(n.items[0]).single()
        assertTrue("1649" in c.now)
        // After "Still right" the question returns, but without a source sentence.
        val kept = n.put(n.items[0])
        assertEquals(2, kept.ready().size)
        assertTrue(kept.unproven(kept.items[0]))
        assertEquals("", n.drop(1).changes(n.items[0]).single().now)
    }

    @Test
    fun marksUnitsAndSpelling() {
        val w = base.copy(spelling = listOf(listOf("colour", "color"))).put(Workshop.Own(2, "How far?", listOf("2 km"))).put(Workshop.Own(3, "How far in km?", listOf("2 km"), exactUnit = true)).put(Workshop.Own(4, "What is hue?", listOf("a kind of colour")))
        assertEquals(Workshop.Mark.Converted, w.mark(w.items[0], "2000 m"))
        assertEquals(Workshop.Mark.Unit, w.mark(w.items[1], "2000 m"))
        assertEquals(Workshop.Mark.Unit, w.mark(w.items[0], "2"))
        assertEquals(Workshop.Mark.Wrong, w.mark(w.items[0], "3 km"))
        assertEquals(Workshop.Mark.Right, w.mark(w.items[2], "A kind of Color"))
        assertEquals("the colour", Spelling.fold("the Color", w.spelling))
        assertNull(Spelling.group("colour"))
        assertEquals(listOf("grey", "gray"), Spelling.group("grey = gray"))
    }

    @Test
    fun choicesNeverHoldASecondRightAnswer() {
        var w = base.put(Workshop.Own(2, "Where was it signed?", listOf("Münster", "Osnabrück"), 1))
        listOf("Osnabrück", "Vienna", "Paris", "Rome").forEachIndexed { i, a -> w = w.put(Workshop.Own(10L + i, "Q$i", listOf(a))) }
        repeat(30) { s ->
            val c = w.options(w.items[0], listOf(MixUps.Pair("Münster", "Bern")), Random(s))
            assertEquals(4, c.size)
            assertTrue("Münster" in c && "Bern" in c && "Osnabrück" !in c)
        }
        val gone = w.put(Workshop.Own(50, "Harder", listOf("x"), from = 2)).drop(2)
        assertEquals(0L, gone.items.last().from)
    }
}
