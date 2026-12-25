package com.lockedin.morning.learn.make

import com.lockedin.morning.learn.TermPlan
import com.lockedin.morning.learn.coach.Handin
import com.lockedin.morning.learn.speech.Register
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class PosesTest {
    @Test fun softMovement() {
        val far = Poses.stand.map { it + .2f }; val f = Poses.put(Poses.put(Poses.Film(), Poses.Key(10, far)), Poses.Key(0, Poses.stand))
        assertEquals(Poses.stand, Poses.at(f, -3f)); assertEquals(far, Poses.at(f, 40f)); assertEquals(.6f, Poses.at(f, 5f)!![0], .001f); assertTrue(Poses.gaps(f).single().contains("9 drawings"))
        assertTrue(Poses.gaps(Poses.put(f.copy(keys = f.keys.take(1)), Poses.Key(2, far))).single().contains("jumps")); assertNull(Poses.at(Poses.Film(), 1f)); assertEquals(1, Poses.put(f.copy(keys = f.keys.take(1)), Poses.Key(0, far)).keys.size)
    }
    @Test fun rocks() {
        fun r(vararg k: String) = Poses.Rock("", "", emptyList(), k.map { Poses.Stamp(it, 0f, 0f) })
        val w = Poses.walk(listOf(r("Layers"), r("Shells"), r("Holes")))
        assertTrue(w.any { "2 of 3" in it }); assertTrue(w.last().contains("stop 2 and stop 3")); assertTrue("melted" in Poses.clue(listOf("Large crystals")))
    }
    @Test fun lessMaterial() {
        val t = Poses.things[0]; val all = Poses.used(t, emptyMap()); assertEquals(36 * 36 * 2.5 + 4 * 45 * 16 + 2 * 30 * 6, all, .01); val s = mapOf("Seat" to listOf(30f, 30f, 1.5f), "Bar" to listOf(0f, 0f, 0f))
        assertTrue(Poses.used(t, s) < all); assertTrue(Poses.weak(t, s).isEmpty()); assertTrue(Poses.weak(t, mapOf("Seat" to listOf(20f, 30f, 1f))).size == 2); Poses.things.forEach { assertTrue(it.name, Poses.weak(it, emptyMap()).isEmpty()) }
    }
    @Test fun approval() {
        val a = Handin.Reply("T", "Plan", Handin.mark("My  text"), "Ann", true, ""); val s = listOf("Plan", "Draft", "Final")
        assertEquals(listOf(Handin.Gate.OPEN, Handin.Gate.WAITS, Handin.Gate.BLOCKED), Handin.gates("T", s, "My text", listOf(a)).map { it.second }); assertEquals(Handin.Gate.CHANGED, Handin.gates("T", s, "My new text", listOf(a))[0].second); assertEquals(Handin.Gate.NO, Handin.gates("T", s, "My text", listOf(a, a.copy(ok = false)))[0].second)
        val t = Handin.merge(Handin.Term("T", "force", 2, listOf("push"), mapOf("A" to "push")), Handin.Term("T", "force", 2, listOf("push or pull"), mapOf("B" to "push or pull"))); assertEquals(2, t.options.size); assertNull(Handin.agreed(t)); assertEquals("push or pull", Handin.agreed(Handin.merge(t, t.copy(votes = mapOf("A" to "push or pull")))))
    }
    @Test fun missingParts() {
        val l = Handin.missing("Volcano study\nThe rocks are old. See Appendix B and in Appendix A.\nAppendix A\nData", "Volcano study", "Add a cover page and a bibliography"); assertEquals(3, l.size); assertTrue(l[0].contains("name or date")); assertTrue(l[1].contains("appendix B"))
        assertTrue(Handin.missing("Volcano study\nName: Ann\nText\nReferences\nBook", "Volcano study", "cover page, bibliography").isEmpty()); assertEquals(1, Handin.missing("Text starts here.", "Volcano study", "").size)
    }
    @Test fun onlyItsOwnPreparationMoves() {
        val d = LocalDate.of(2026, 5, 20); fun u(id: String, k: String, day: Int, topic: String = "Heat") = TermPlan.Unit("term.event.$id", "Physics", topic, d.withDayOfMonth(day), kind = k, minutes = 60, start = LocalTime.of(10, 0))
        val exam = u("x", "Assessment", 20); val rows = listOf(exam, u("prep.x", "Revision", 19), u("r", "Revision", 12), u("o", "Revision", 19, "Light")); val now = d.withDayOfMonth(1).atTime(8, 0)
        val m = Handin.replan(rows, exam, exam.copy(date = d.withDayOfMonth(15)), now); assertEquals(listOf("term.event.prep.x"), m.map { it.block.id }); assertTrue(m[0].to!! < d.withDayOfMonth(15).atTime(10, 0)); assertTrue(Handin.replan(rows, exam, exam, now).isEmpty())
        assertEquals(2, Handin.replan(rows, exam, exam.copy(date = d.withDayOfMonth(10)), now).size)
    }
    @Test fun registers() {
        assertTrue("please" in Register.tone("Could you help me, please?", "English").polite); assertTrue(Register.compare("Could you please open the window for me?", "Hey, open the window.", "English").size >= 3); assertTrue(Register.compare("Open it", "Open it", "English").last().startsWith("Both"))
        assertEquals("", Register.fit("Good afternoon, I am Ann.", true)); assertTrue(Register.fit("Hey, I'm Ann", true).startsWith("Too relaxed")); assertTrue(Register.fit("Good evening, sir", false).startsWith("Too stiff"))
        assertTrue("Ann" in Register.line(1, listOf("My name is Ann"))!!.say); assertTrue(Register.line(1, listOf("x"))!!.formal.not()); assertNull(Register.line(9, emptyList()))
    }
    @Test fun staysInTheLanguage() {
        val m = Register.mixes[0]; assertEquals(Register.Turn.FIXED, Register.repair(m, "No, perdón, para mañana.", "Spanish")); assertEquals(Register.Turn.FOREIGN, Register.repair(m, "No, I want it for tomorrow", "Spanish")); assertEquals(Register.Turn.UNCLEAR, Register.repair(m, "No, no es eso", "Spanish"))
        Register.mixes.forEach { x -> Register.languages.forEach { l -> assertTrue(x.need[l]!!.isNotEmpty() && x.opener[l] != null && x.wrong[l] != null && x.right[l] != null) } }
        assertEquals("Shop", Register.need(listOf(Register.Place("Bus", 1), Register.Place("Shop", 3))).first().name)
    }
}
