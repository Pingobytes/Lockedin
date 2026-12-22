package com.lockedin.morning.learn

import com.lockedin.morning.learn.MarkWork.Mark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MarkWorkTest {
    private fun ok(vararg l: String) = MarkWork.check(l.toList()).map { it.ok }

    @Test fun aRightEquationStaysRight() {
        assertEquals(listOf(null, true, true), ok("2x + 3 = 11", "2x = 8", "x = 4"))
        assertEquals(listOf(null, true, true), ok("3(y − 2) = 9", "3y - 6 = 9", "y = 5"))
        assertEquals(listOf(null, true), ok("3x = 10", "x = 3.33"))
        assertEquals(listOf(null, true), ok("x² = 9", "x = ±3"))
        assertEquals(listOf(null, true, true), ok("x² + x − 6 = 0", "(x − 2)(x + 3) = 0", "x = 2 or x = −3"))
        assertEquals(listOf(null, true, true), ok("x² + x − 6 = 0", "x = 2", "x = −3"))
        assertEquals(listOf(null, true), ok("x/200 = 5", "x = 1000"))
        assertEquals(listOf(null, true), ok("2x = ½", "x = 1/4"))
    }

    @Test fun theFirstWrongStep() {
        val l = MarkWork.check(listOf("2x + 3 = 11", "2x = 14", "x = 7"))
        assertEquals(listOf(null, false, true), l.map { it.ok })
        assertEquals("Line 1 gives x = 4. Line 2 gives x = 7.", l[1].proof)
        assertEquals(listOf(null, false), ok("x^2 = 9", "x = 3")) // one answer is lost
        assertEquals(listOf(null, false), ok("x² + x − 6 = 0", "x = 2"))
        assertEquals(listOf(null, false), ok("3x = 10", "x = 3.2"))
    }

    @Test fun sumsAndExpressions() {
        assertEquals(listOf(true), ok("3 x 4 = 12"))
        assertEquals(listOf(false), ok("3 × 4 = 14"))
        assertEquals(listOf(null, true, true), ok("(2 + 3) × 4²", "= 5 × 16", "= 80"))
        assertEquals(listOf(null, true, false), ok("(2 + 3) × 4²", "= 5 × 16", "= 90"))
        val l = MarkWork.check(listOf("(x+3)²", "= x² + 9"))
        assertEquals(false, l[1].ok)
        assertEquals("Try x = 2: (x+3)^(2) gives 25, and x^(2) + 9 gives 13.", l[1].proof)
        assertEquals(listOf(null, true), ok("(a+b)²", "= a² + 2ab + b²"))
        assertEquals(listOf(null, false), ok("(a+b)²", "= a² + b²"))
        assertEquals(listOf(null, true), ok("10/3", "≈ 3.3"))
        assertEquals(listOf(null, false), ok("10/3", "= 3"))
    }

    @Test fun notSureIsNotWrong() {
        // Units, words, two letters, inequalities: the phone does not guess.
        assertEquals(listOf(null, null), ok("12 / 4", "= 3 m/s"))
        assertEquals(listOf(null, null), ok("v = u + at", "t = (v − u)/a"))
        assertEquals(listOf(null, null), ok("2x < 8", "x < 4"))
        assertEquals(listOf(null, null, null), ok("2x = 8", "I divide by 2", "x = 7"))
        assertEquals(listOf(null, null), ok("The mass is 3 kg", "F = ma"))
        // A square adds an answer. That is allowed.
        assertEquals(listOf(null, null), ok("√x = x − 2", "x = x² − 4x + 4"))
    }

    @Test fun thePhoneWinsFromTheAi() {
        val said = MarkWork.Said("Solve 2x + 3 = 11", listOf("2x + 3 = 11" to true, "2x = 8" to false, "x = 16" to true), "Wrong words", "Wrong fix", "Equations", "Q", "A")
        val r = MarkWork.mark(said, "Gemini", Random(1))
        assertEquals(2, r.wrong)
        assertEquals(listOf(Mark.Ok, Mark.Ok, Mark.Wrong), r.steps.map { it.mark })
        assertEquals("", r.why) // the AI spoke about another step
        assertEquals("Line 2 gives x = 4. Line 3 gives x = 16.", r.proof)
        val after = MarkWork.mark(said.copy(steps = listOf("2x + 3 = 11" to true, "2x = 14" to false, "x = 7" to true)), "Gemini", Random(1))
        assertEquals(listOf(Mark.Ok, Mark.Wrong, Mark.After), after.steps.map { it.mark })
        assertEquals("Wrong words", after.why)
    }

    @Test fun similarQuestionsHaveTheirAnswer() {
        for (n in 0 until 30) {
            val (q, a) = MarkWork.similar(listOf("2x + 3 = 11"), Random(n))!!
            assertTrue("$q $a", MarkWork.check(listOf(q, a)).last().ok == true)
            assertEquals(true, MarkWork.right(a.substringAfter("= "), a))
            assertEquals(false, MarkWork.right("999", a))
        }
        val (q, a) = MarkWork.similar(listOf("x² + x − 6 = 0"), Random(4))!!
        assertTrue("$q $a", MarkWork.check(listOf(q, a)).last().ok == true)
        assertTrue(q.contains("^(2)"))
        assertNotNull(MarkWork.similar(listOf("12 × 4 + 6 = 54"), Random(2)))
        assertNull(MarkWork.similar(listOf("Name the parts of a cell"), Random(2)))
        assertNull(MarkWork.right("mitosis", "Meiosis"))
        assertEquals(true, MarkWork.right("-3, 2", "x = 2 or x = -3"))
        assertEquals(true, MarkWork.right("3.33", "x = 10/3"))
    }

    @Test fun readsTheReply() {
        val s = MarkWork.parse("```json\n{\"question\":\"Solve\",\"steps\":[{\"text\":\"2x = 8\",\"ok\":true},{\"text\":\"\"},{\"text\":\"x = 4\"}],\"why\":null,\"topic\":\"Equations\"}\n```")
        assertEquals(listOf("2x = 8" to true, "x = 4" to null), s.steps)
        assertEquals("", s.why)
        val c = MarkWork.card(MarkWork.alone("", listOf("2x + 3 = 11", "2x = 14"), Random(1)))!!
        assertTrue(c.front.contains("2x + 3 = 11"))
        assertTrue(c.back.contains("Not: 2x = 14"))
        assertFalse(MarkWork.alone("", listOf("A cell", "It has a wall")).good)
        assertEquals("2x + 3 = 7", MarkWork.plain("1) 2x + 3 = 7"))
        assertEquals("1200 + 4", MarkWork.plain("1,200 + 4"))
    }
}
