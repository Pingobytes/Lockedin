package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChemTest {
    @Test fun `counts the atoms of a formula`() {
        assertEquals(mapOf("H" to 2, "O" to 1), Chem.atoms("H2O")); assertEquals(mapOf("Ca" to 1, "O" to 2, "H" to 2), Chem.atoms("Ca(OH)2")); assertEquals(mapOf("Cu" to 1, "N" to 2, "O" to 6), Chem.atoms("Cu(NO3)2"))
        assertEquals(mapOf("C" to 2, "H" to 6, "O" to 1), Chem.atoms("C2H5OH")); assertEquals("C₆H₁₂O₆", Chem.pretty("C6H12O6"))
        // The builder must know a "C" from a "Cl", and a "Co" from a "CO".
        assertEquals(mapOf("C" to 1, "H" to 3, "Cl" to 1), Chem.atoms("CH3Cl")); assertEquals(mapOf("C" to 1, "O" to 1), Chem.atoms("CO"))
    }

    @Test fun `every equation has one smallest answer`() = Chem.EQUATIONS.forEach { e ->
        assertEquals(e.id, e.all.size, e.answer.size); assertTrue(e.id, e.balanced(e.answer) && e.smallest(e.answer)); assertFalse(e.id, e.balanced(e.all.map { 1 })); assertTrue(e.id, e.answer.max() <= 20)
        assertTrue(e.id, e.balanced(e.answer.map { it * 2 }) && !e.smallest(e.answer.map { it * 2 })); assertTrue(e.id, e.elements.all { it in Chem.ELEMENTS })
        // The rank of the table of atoms is one less than the number of substances: so all other answers are only bigger copies.
        val m = e.elements.map { el -> e.all.mapIndexed { i, f -> (Chem.atoms(f)[el] ?: 0) * if (i < e.left.size) 1.0 else -1.0 }.toDoubleArray() }.toMutableList(); var rank = 0
        for (c in e.all.indices) { val p = (rank until m.size).firstOrNull { kotlin.math.abs(m[it][c]) > 1e-9 } ?: continue; val x = m[p]; m[p] = m[rank]; m[rank] = x; for (r in m.indices) if (r != rank) { val k = m[r][c] / x[c]; for (j in x.indices) m[r][j] -= k * x[j] }; rank++ }
        assertEquals(e.id, e.all.size - 1, rank)
        assertNotNull(e.hint(e.all.map { 1 })); assertNull(e.hint(e.answer))
    }

    @Test fun `you can build every molecule with taps`() {
        assertEquals(Chem.MOLECULES.size, Chem.MOLECULES.map { it.id }.toSet().size); assertEquals(23, Chem.MOLECULES.size); assertEquals(25, Chem.EQUATIONS.map { it.id }.toSet().size)
        Chem.MOLECULES.forEach { m ->
            assertEquals(m.id, Chem.atoms(m.formula), m.board.formula()); assertTrue(m.id, m.board.atoms.keys.all { m.board.free(it) == 0 && it in 0 until Chem.COLS * Chem.ROWS }); assertNull(m.id, Chem.judge(m.board, m))
            repeat(12) { n ->
                var b = Chem.Board(); m.board.atoms.entries.shuffled(Random(n)).forEach { (c, e) -> b = b.put(c, e) }
                // Taps on the bonds repair what the first guess joined in another way.
                repeat(40) { b.pairs.firstOrNull { (p, q) -> b.order(p, q) != m.board.order(p, q) && (b.order(p, q) > m.board.order(p, q) || b.free(p) > 0 && b.free(q) > 0) }?.let { (p, q) -> b = b.tap(p, q) } }
                assertNull("${m.id} $n ${Chem.judge(b, m)}", Chem.judge(b, m))
            }
        }
        // No two molecules are the same.
        Chem.MOLECULES.forEach { a -> Chem.MOLECULES.filter { it != a }.forEach { assertFalse("${a.id} ${it.id}", Chem.same(a.board, it.board)) } }
    }

    @Test fun `says what is still wrong`() {
        val water = Chem.molecule("water")!!; val e = Chem.Board()
        assertTrue(Chem.judge(e, water)!!.startsWith("Pick an atom")); assertEquals("It needs 2 more H.", Chem.judge(e.put(7, "O"), water)); assertEquals("There is no carbon in water.", Chem.judge(e.put(7, "C"), water))
        val ok = e.put(7, "O").put(6, "H").put(2, "H"); assertNull(Chem.judge(ok, water)); assertEquals("You have 3 H. It needs only 2.", Chem.judge(ok.put(19, "H"), water)); assertTrue(Chem.judge(e.put(7, "O").put(6, "H").put(19, "H"), water)!!.startsWith("One H is alone"))
        // C–O–C has the atoms of ethanol, but it is not ethanol.
        val ether = e.put(6, "C").put(7, "O").put(8, "C").put(1, "H").put(5, "H").put(11, "H").put(3, "H").put(9, "H").put(13, "H"); assertTrue(Chem.judge(ether, Chem.molecule("ethanol")!!)!!.contains("another molecule"))
        val o2 = e.put(6, "O").put(7, "O"); assertTrue(Chem.judge(o2, Chem.molecule("oxygen")!!)!!.contains("free bonds")); assertNull(Chem.judge(o2.tap(6, 7), Chem.molecule("oxygen")!!)); assertEquals(0, o2.tap(6, 7).tap(6, 7).order(6, 7)); assertEquals(o2, o2.tap(6, 8))
    }

    @Test fun `the balls of a drawing are the atoms of the formula`() = Chem.EQUATIONS.flatMap { it.all }.distinct().forEach { f ->
        val l = Chem.shape(f); assertEquals(f, Chem.atoms(f), l.groupingBy { it.el }.eachCount())
        // No ball hides another one.
        l.forEach { a -> l.filter { it !== a }.forEach { b -> assertTrue("$f ${a.el} ${b.el}", kotlin.math.hypot(a.x - b.x, a.y - b.y) > 0.75f) } }
    }
}
