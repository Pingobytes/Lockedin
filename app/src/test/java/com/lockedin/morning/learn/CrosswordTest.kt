package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CrosswordTest {
    private fun check(p: Crossword.Puzzle) {
        assertTrue(p.words.size in Crossword.MIN_WORDS..Crossword.MAX_WORDS)
        assertTrue(p.rows <= Crossword.MAX_SIDE && p.cols <= Crossword.MAX_SIDE)
        val cells = HashMap<Int, Char>()
        p.words.forEach { w ->
            assertTrue(w.row >= 0 && w.col >= 0)
            assertTrue(if (w.across) w.col + w.word.length <= p.cols else w.row + w.word.length <= p.rows)
            w.word.forEachIndexed { i, ch -> val old = cells.put(w.cell(i, p.cols), ch); assertTrue(old == null || old == ch) }
        }
        // Every run of 2 or more letters is a placed word.
        val runs = mutableListOf<Triple<Int, Boolean, String>>()
        fun scan(across: Boolean) {
            for (a in 0 until if (across) p.rows else p.cols) {
                var text = ""
                var start = 0
                for (b in 0..if (across) p.cols else p.rows) {
                    val inside = b < if (across) p.cols else p.rows
                    val k = if (across) a * p.cols + b else b * p.cols + a
                    val ch = if (inside) p.solution[k] else ' '
                    if (ch != ' ') { if (text.isEmpty()) start = k; text += ch }
                    else { if (text.length > 1) runs.add(Triple(start, across, text)); text = "" }
                }
            }
        }
        scan(true); scan(false)
        assertEquals(p.words.map { Triple(it.cell(0, p.cols), it.across, it.word) }.toSet(), runs.toSet())
        assertEquals(p.words.size, runs.size)
        // One connected puzzle.
        val seen = mutableSetOf(cells.keys.first())
        val todo = ArrayDeque(seen)
        while (todo.isNotEmpty()) {
            val k = todo.removeFirst()
            val near = listOfNotNull(k - p.cols, k + p.cols, if (k % p.cols > 0) k - 1 else null, if (k % p.cols < p.cols - 1) k + 1 else null)
            near.filter { it in cells && seen.add(it) }.forEach { todo.add(it) }
        }
        assertEquals(cells.size, seen.size)
        // Numbers go left to right, top to bottom.
        val starts = p.words.sortedBy { it.row * p.cols + it.col }.map { (it.row * p.cols + it.col) to it.number }.distinct()
        assertEquals((1..starts.size).toList(), starts.map { it.second })
    }

    @Test fun generatedPuzzlesAreValid() {
        for (seed in 0 until 40) {
            val p = Crossword.generate(Crossword.EXAMPLE, Random(seed), 20)
            assertNotNull(p)
            check(p!!)
        }
        for (seed in 0 until 80) {
            val r = Random(seed)
            val letters = "AEIORSTNL".take(3 + seed % 7)
            val words = List(5 + r.nextInt(30)) { Crossword.Entry(String(CharArray(3 + r.nextInt(9)) { letters[r.nextInt(letters.length)] }), "c$it") }
            Crossword.generate(words, r, 10)?.let { check(it) }
        }
    }

    @Test fun tooFewOrUncrossableWordsGiveNothing() {
        assertNull(Crossword.generate(Crossword.EXAMPLE.take(4)))
        assertNull(Crossword.generate(listOf("AAA", "BBB", "CCC", "DDD", "EEE").map { Crossword.Entry(it, it) }, Random(1)))
    }

    @Test fun wordsAreNormalised() {
        assertEquals("CAFE", Crossword.letters(" café "))
        assertEquals("NEWYORK", Crossword.letters("New York"))
        assertEquals("XRAY", Crossword.letters("X-ray"))
        assertEquals("OHARE", Crossword.letters("O’Hare"))
        assertNull(Crossword.letters("to"))
        assertNull(Crossword.letters("abcdefghijkl"))
        assertNull(Crossword.letters("H2O"))
        assertNull(Crossword.letters("one two three"))
        assertNull(Crossword.letters("straße"))
        assertNull(Crossword.entry("What is the Nile?", "Nile"))
        assertEquals("Big city (3, 4)", Crossword.entry("Big  city", "New York")!!.clue)
        assertNotNull(Crossword.entry("A reaction gives off what?", "ion"))
        assertEquals(1, Crossword.entries(listOf("a" to "Rome", "b" to "rome")).size)
    }

    @Test fun savedGameComesBack() {
        val p = Crossword.generate(Crossword.EXAMPLE, Random(3))!!
        val first = p.words.first().cell(0, p.cols)
        val g = Crossword.start(p).put(first, 'Q').copy(helps = 2, counted = true)
        val back = Crossword.read(Crossword.write(g))!!
        assertEquals(g.typed, back.typed)
        assertEquals(p.words, back.puzzle.words)
        assertEquals(2, back.helps)
        assertTrue(back.counted)
        assertEquals(setOf(first), back.wrong())
        assertTrue(g.copy(typed = p.solution).solved)
    }

    @Test fun brokenJsonGivesNoGame() {
        listOf("", "x", "[]", "{}", """{"r":3,"k":3,"w":[]}""", """{"r":99,"k":3,"w":[{}]}""",
            """{"r":3,"k":3,"w":[{"w":"ABCD","y":0,"x":0,"a":true}]}""",
            """{"r":3,"k":3,"w":[{"w":"ABC","y":0,"x":0,"a":true},{"w":"XYZ","y":0,"x":0,"a":false}]}""",
        ).forEach { assertNull(it, Crossword.read(it)) }
        assertEquals("   ", Crossword.read("""{"r":1,"k":3,"w":[{"w":"ABC","y":0,"x":0,"a":true}],"t":"?"}""")!!.typed)
    }
}
