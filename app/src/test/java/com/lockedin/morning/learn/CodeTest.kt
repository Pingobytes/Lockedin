package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CodeTest {
    private val all = Code.ALL.flatMap { it.puzzles }

    @Test fun `every puzzle has one right answer`() {
        assertEquals(10, Code.ALL.size); assertTrue(Code.ALL.all { it.puzzles.size == 7 }); assertEquals(all.size, all.map { it.id }.toSet().size)
        all.filter { it.sort == Code.Sort.PRINT }.forEach { p ->
            val r = Py.run(p.text); assertNull("${p.id} ${r.error?.say}", r.error)
            assertEquals(p.id, p.options[0], r.out.trimEnd()); assertEquals(p.id, 4, p.options.toSet().size)
        }
        all.forEach { assertTrue(it.id, it.why.length in 20..170); assertTrue(it.id, it.code.size in 1..9 && it.code.all { l -> l.length <= 44 }); assertTrue(it.id, it.goal.isNotEmpty() == (it.sort != Code.Sort.PRINT)) }
    }

    @Test fun `the repaired line is the only thing that was wrong`() = all.filter { it.sort == Code.Sort.BUG }.forEach { p ->
        assertTrue(p.id, p.bug in 1..p.code.size && p.fix != p.code[p.bug - 1])
        val good = Py.run(p.fixed); assertNull("${p.id} ${good.error?.say}", good.error)
        val bad = Py.run(p.text); assertTrue(p.id, bad.error != null || bad.out != good.out)
        // The goal names what it prints.
        assertTrue("${p.id}: ${good.out}", good.out.trim().split("\n").all { it.substringAfterLast(' ') in p.goal || p.id == "for:5" })
    }

    @Test fun `lines in another order are right if they do the same`() {
        all.filter { it.sort == Code.Sort.ORDER }.forEach { p ->
            assertTrue(p.id, Code.builds(p, p.code)); assertFalse(p.id, Code.builds(p, p.code.dropLast(1))); assertFalse(p.id, Code.builds(p, p.code.reversed()))
            if (p.extra.isNotEmpty()) assertFalse(p.id, Code.builds(p, p.extra + p.code))
            repeat(20) { val m = Code.mixed(p, Random(it)); assertEquals((p.code + p.extra).sorted(), m.sorted()); assertFalse(m.take(p.code.size) == p.code) }
        }
        val swap = all.first { it.id == "names:5" }; assertTrue(Code.builds(swap, listOf(1, 0, 2, 3, 4, 5).map { swap.code[it] }))
        val even = all.first { it.id == "lists:6" }; assertTrue(Code.builds(even, listOf(1, 0, 2, 3, 4, 5).map { even.code[it] }))
    }

    @Test fun `errors say the line and what to do`() {
        fun err(s: String) = Py.run(s).error!!.let { "${it.line} ${it.kind}" }
        assertEquals("2 NameError", err("total = 5\nprint(totl)")); assertTrue(Py.run("total = 5\nprint(totl)").error!!.say.contains("Do you mean total?"))
        assertEquals("1 SyntaxError", err("if 3 > 2\n    print(1)")); assertEquals("2 IndentationError", err("if 3 > 2:\nprint(1)")); assertEquals("1 SyntaxError", err("print \"a\""))
        assertEquals("1 SyntaxError", err("print(\"a)")); assertEquals("1 SyntaxError", err("print((1)")); assertEquals("1 TypeError", err("print(\"5\" + 5)")); assertEquals("3 IndexError", err("a = [1]\n\nprint(a[1])"))
        assertEquals("1 SyntaxError", err("if x = 3:\n    pass")); assertEquals("1 SyntaxError", err("5 = x")); assertEquals("2 IndentationError", err("x = 1\n  y = 2")); assertEquals("3 ZeroDivisionError", err("def f(a):\n    b = 1\n    return a / 0\nprint(f(1))"))
        listOf("", "\n\n", "#", "print()").forEach { assertNull(Py.run(it).error) }
    }

    @Test fun `a program that never stops is stopped`() {
        listOf("while True:\n    pass", "def f():\n    return f()\nf()", "x = \"a\"\nwhile True:\n    x = x + x", "x = [1]\nfor i in x:\n    x.append(i)", "x = 2\nwhile True:\n    x = x * x", "print([[0] * 9000 for i in range(9000)])", "print(" + "(".repeat(5000) + "1" + ")".repeat(5000) + ")").forEach { assertTrue(it.take(40), Py.run(it).error != null) }
        // Any text is safe.
        val bits = listOf("print", "(", ")", "x", "=", "1", "\"", "[", "]", ":", "\n", "    ", "for", "in", "if", "{", "}", ",", "+", "def", "return", ".", "f\"{", "not", "-")
        repeat(4000) { n -> val r = Random(n); Py.run(List(r.nextInt(1, 25)) { bits.random(r) }.joinToString(if (n % 2 == 0) " " else "")) }
    }

    @Test fun `each step says what the line did`() {
        val r = Py.run("n = 2\nwhile n > 0:\n    print(n)\n    n = n - 1")
        assertEquals(listOf(1, 2, 3, 4, 2, 3, 4, 2), r.steps.map { it.line })
        assertEquals(listOf("n is now 2", "n > 0 is True", "It prints 2", "n is now 1", "n > 0 is True", "It prints 1", "n is now 0", "n > 0 is False. The loop ends"), r.steps.map { it.note })
        assertEquals(listOf("n" to "0"), r.steps.last().vars); assertEquals("2\n1\n", r.out)
        val f = Py.run("def add(a, b):\n    return a + b\nx = add(2, 3)").steps
        assertEquals(listOf("Python keeps the function add for later", "add() starts with a = 2 and b = 3", "add() gives back 5", "x is now 5"), f.map { it.note }); assertEquals("add", f[1].where); assertEquals("", f[3].where)
        assertTrue(Code.SAMPLES.all { Py.run(it.second).error == null })
        assertEquals(listOf(Triple(0, 3, Py.Paint.WORD), Triple(6, 8, Py.Paint.WORD), Triple(9, 14, Py.Paint.CALL), Triple(15, 16, Py.Paint.NUMBER), Triple(20, 23, Py.Paint.NOTE)), Py.paint("for i in range(3):  # x"))
    }
}
