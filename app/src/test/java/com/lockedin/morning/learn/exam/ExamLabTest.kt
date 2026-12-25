package com.lockedin.morning.learn.exam

import com.lockedin.morning.learn.PracticeDesk
import com.lockedin.morning.learn.SkillBook
import com.lockedin.morning.learn.exam.ExamLab.Done
import com.lockedin.morning.learn.exam.ExamLab.Item
import com.lockedin.morning.learn.exam.ExamLab.Skill
import com.lockedin.morning.learn.exam.ExamLab.Tool
import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class ExamLabTest {
    @Test fun syllabusLines() {
        val s = ExamLab.skills("Page 4\n1.2 Solve quadratic equations.\n• Draw a graph; read a graph\n12\n1.2 solve quadratic equations", 3)
        assertEquals(listOf("Solve quadratic equations", "Draw a graph", "Read a graph"), s.map { it.name }); assertTrue(s.all { it.page == 3 })
    }

    @Test fun bridgeFindsNewAndShaky() {
        val b = ExamLab.bridge(listOf(Skill("Quadratic equation", 0, 2), Skill("Vectors in the plane", 0, 1)), listOf(Skill("Solving quadratic equations", 0), Skill("Vectors", 0), Skill("Complex numbers", 0)))
        assertEquals(listOf("Complex numbers"), b.fresh.map { it.name }); assertEquals(listOf("Vectors"), b.shaky.map { it.name }); assertEquals(1, b.same.size)
    }

    @Test fun slideAngles() {
        // 5 cm letters at 10 m are 17 arc minutes.
        assertEquals(17.2, ExamLab.angle(.05f, 1f, 10f), .1)
        assertEquals(20.0, ExamLab.angle(.05f, 1f, ExamLab.farthest(.05f, 1f).toFloat()), .01)
    }

    @Test fun mockFollowsWeightsAndLevel() {
        val pool = listOf("A", "B").flatMap { t -> (1..3).flatMap { l -> (1..4).map { Item("$t$l$it", 5, t, l, "") } } }
        val w = ExamLab.weights("A 60%\nB: 40"); assertEquals(.6f, w["A"]!!, .001f)
        val done = mutableListOf<Done>()
        while (true) { val i = ExamLab.next(pool, w, done, 50) ?: break; done += Done(i, if (i.topic == "A") 5 else 0, 60) }
        assertEquals(30, done.filter { it.item.topic == "A" }.sumOf { it.item.marks }); assertEquals(20, done.filter { it.item.topic == "B" }.sumOf { it.item.marks })
        assertEquals(3, done.filter { it.item.topic == "A" }[1].item.level); assertEquals(1, done.filter { it.item.topic == "B" }[1].item.level)
    }

    @Test fun onlyAllowedAnswersCount() { assertEquals(7, ExamLab.counted(listOf(0, 2, 1), listOf(3, 9, 4), 2, false)); assertEquals(13, ExamLab.counted(listOf(0, 2, 1), listOf(3, 9, 4), 2, true)) }

    @Test fun wordsAfterTheLastMark() { assertEquals(4 to 7, ExamLab.after("One two three. Four five. Six seven.", setOf(0))); assertEquals(0 to 3, ExamLab.after("One two three.", emptySet())) }

    @Test fun secondInstruction() {
        val t = "Describe the colour of the flame and explain why it changes."
        assertEquals(2, ExamLab.orders(t).size)
        assertEquals(listOf("explain why it changes."), ExamLab.missed(t, "The flame is orange."))
        assertEquals(emptyList<String>(), ExamLab.missed(t, "The flame is orange because sodium gives light."))
        assertEquals(1, ExamLab.orders("Compare iron and steel.").size)
        assertEquals(1, ExamLab.missed("Name the largest planet. State its number of moons.", "Jupiter.").size)
    }

    @Test fun formulasThatWait() {
        val f = listOf(Tool("Ohm", "V = I * R", "voltage, resistance"), Tool("Area", "A = b*h/2", "triangle"))
        assertEquals(listOf("Ohm"), ExamLab.unused(f, "Find the voltage across the lamp.", "It is 12.").map { it.name })
        assertEquals(0, ExamLab.unused(f, "Find the voltage.", "V = 2*6 = 12").size)
        assertEquals(0, ExamLab.unused(f, "Name a gas.", "Oxygen").size)
    }

    @Test fun newValues() {
        val t = "A car drives 120 km in 1.5 h. Find the speed."
        val v = ExamLab.values(t); assertEquals(listOf(120.0, 1.5), v); assertEquals(80.0, ExamLab.answer("a/b", v)!!, 1e-9)
        repeat(50) { k -> val n = ExamLab.fresh(v, Random(k)); assertNotEquals(v[0], n[0], 1e-9); assertNotEquals(v[1], n[1], 1e-9); assertTrue(n.all { it > 0 }); assertEquals(n, ExamLab.values(ExamLab.fill(t, n))) }
        assertTrue(ExamLab.near("80,2", 80.0)); assertFalse(ExamLab.near("82", 80.0)); assertNull(ExamLab.answer("a/q", v))
    }

    @Test fun numberOnThePage() { assertEquals(3, ExamLab.numberOf(listOf("Ann Lee", "Q3 the cell"), 5)); assertEquals(2, ExamLab.numberOf(listOf("2) x = 4"), 5)); assertNull(ExamLab.numberOf(listOf("19 cats", "9."), 5)) }

    @Test fun onlyHinted() {
        fun e(t: String, r: String, p: String) = SkillBook.Entry(t, LocalDate.of(2026, 1, 1), p, "", "", r, 50, "", "", false, "", "")
        assertEquals(listOf("x"), ExamLab.hinted(listOf(e("a", "With help", "x"), e("b", "With help", "y"), e("b", "Unaided", "z"), e("c", "Still learning", "w"))).map { it.problem })
    }

    @Test fun partsAndPauses() {
        assertEquals(listOf(2, 3), ExamLab.parts("(a) Name two gases. [2] (b) Explain why. (3 marks)").map { it.marks })
        val p = ExamLab.pauses(ExamLab.log("30,0,1;31,0,2;80,1,5;x"), 90)
        assertEquals(listOf(30, 49), p.map { it.sec }); assertEquals(1, p[1].q)
        assertEquals(100, ExamLab.plan(PracticeDesk.paper("a|1\nb|3"), 100).sumOf { it.sec })
    }

    @Test fun examinerUsesYourWords() { assertTrue(ExamLab.interrupt("the cell uses photosynthesis", 0).contains("photosynthesis")); assertTrue(ExamLab.interrupt("it is", 2).isNotEmpty()) }
}
