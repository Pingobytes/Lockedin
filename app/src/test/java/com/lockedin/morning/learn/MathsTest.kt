package com.lockedin.morning.learn

import com.lockedin.morning.learn.Maths.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MathsTest {
    @Test fun everySolutionIsRight() {
        for (t in Maths.TOPICS) for (lv in 1..3) for (seed in 0 until 300) {
            val task = t.make(Random(seed), lv)
            val where = "${t.id} level $lv seed $seed: ${task.show} -> ${task.solution}"
            assertEquals(where, t.id, task.topic)
            assertEquals(where, Verdict.RIGHT, Maths.check(task, task.solution))
            assertTrue(where, task.steps.size >= 2)
            val all = (task.steps + task.show + task.ask + task.solution).joinToString(" | ")
            for (bad in listOf("+ -", "- -", "NaN", " 1x", "(1x", "--", "+ 0 ", "null")) assertTrue("$where has '$bad': $all", bad !in all)
            (task.figure as? Maths.Curve)?.let { f -> assertTrue(where, Formula.compile(f.formula).at(f.from.toDouble()).isFinite()) }
        }
    }

    @Test fun wrongAnswersAreWrong() {
        for (t in Maths.TOPICS) for (seed in 0 until 60) {
            val task = t.make(Random(seed), 2)
            val off = when (task.kind) {
                Maths.Kind.NUMBERS, Maths.Kind.PAIR -> "77, 78"
                Maths.Kind.NUMBER -> "9999.5"
                else -> "x + 777"
            }
            assertEquals("${t.id} $seed", Verdict.WRONG, Maths.check(task, if (t.id == "sequence") "n + 777" else off))
        }
    }

    private fun task(kind: Maths.Kind, solution: String, topic: String = "x") = Maths.Task(topic, "", "", solution, listOf("", ""), kind)

    @Test fun otherWaysToTypeIt() {
        val e = task(Maths.Kind.EXPR, "6x^2 - 4")
        for (s in listOf("6x² − 4", "-4+6x^2", "y = 2(3x^2-2)", "dy/dx = 6*x*x - 4", "6X^2-4")) assertEquals(s, Verdict.RIGHT, Maths.check(e, s))
        val f = task(Maths.Kind.FACTORS, "(x + 2)(x - 5)")
        assertEquals(Verdict.RIGHT, Maths.check(f, "(x-5)(x+2)"))
        assertEquals(Verdict.NOT_FINISHED, Maths.check(f, "x^2 - 3x - 10"))
        assertEquals(Verdict.NOT_FINISHED, Maths.check(f, "x(x-3) - 10"))
        val x = task(Maths.Kind.EXPANDED, "x^2 + 5x + 6")
        assertEquals(Verdict.NOT_FINISHED, Maths.check(x, "(x+2)(x+3)"))
        assertEquals(Verdict.NOT_FINISHED, Maths.check(x, "x^2 + 2x + 3x + 6"))
        val q = task(Maths.Kind.NUMBERS, "2, -5")
        for (s in listOf("-5, 2", "x = 2 or x = -5", "2;-5", "2 and -5")) assertEquals(s, Verdict.RIGHT, Maths.check(q, s))
        assertEquals(Verdict.NOT_FINISHED, Maths.check(q, "2"))
        assertEquals(Verdict.WRONG, Maths.check(task(Maths.Kind.PAIR, "3, -2"), "-2, 3"))
        assertEquals(Verdict.RIGHT, Maths.check(task(Maths.Kind.INTEGRAL, "x^3 + 2x + c"), "x^3+2x"))
        assertEquals(Verdict.RIGHT, Maths.check(task(Maths.Kind.NUMBER, "3/4"), "0.75"))
        assertEquals(Verdict.UNREADABLE, Maths.check(e, "6x^^"))
        assertEquals(Verdict.UNREADABLE, Maths.check(e, " "))
    }

    @Test fun levelsGoUpAndDown() {
        var s = Maths.State()
        repeat(3) { s = Maths.after(s, "linear", true, "2026-12-22") }
        assertEquals(2, s.skill("linear").level)
        repeat(2) { s = Maths.after(s, "linear", false, "2026-12-22") }
        assertEquals(1, s.skill("linear").level)
        assertEquals(5, s.today); assertEquals(3, s.right)
        assertEquals(1, Maths.after(s, "linear", true, "2026-12-23").today)
        assertEquals(s, Maths.read(Maths.write(s)))
        assertEquals(Maths.State(), Maths.read("not json"))
    }

    @Test fun wrongTopicsComeBackMore() {
        var s = Maths.State()
        Maths.TOPICS.forEach { t -> repeat(6) { s = Maths.after(s, t.id, t.id != "logs", "d") } }
        val r = Random(4)
        var before: String? = null
        val seen = (1..1000).map { Maths.next(s, emptySet(), before, r).topic.also { before = it } }
        assertTrue("logs: ${seen.count { it == "logs" }}", seen.count { it == "logs" } > 2 * seen.count { it == "linear" })
        assertTrue(seen.zipWithNext().none { (a, b) -> a == b })
        assertTrue((1..20).all { Maths.next(s, setOf("chain"), "chain", r).topic == "chain" })
    }
}
