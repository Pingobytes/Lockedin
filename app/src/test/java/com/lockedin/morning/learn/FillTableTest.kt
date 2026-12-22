package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FillTableTest {
    private val example = FillTable.parse(FillTable.EXAMPLE)

    @Test fun theExampleIsGood() {
        assertNull(example.error)
        assertEquals(5, example.rows.size)
        assertEquals(listOf("to be", "am", "are", "is"), example.rows[1])
    }

    @Test fun oneSignDividesTheCells() {
        assertEquals(listOf("big, large", "gross"), FillTable.parse("English; German\nbig, large; gross").rows[1])
        assertEquals(listOf("a", "b;c"), FillTable.parse("x\ty\na\tb;c").rows[1])
        assertEquals(listOf("a", "1", ""), FillTable.parse("x,y,z\n\na,1").rows[1])
    }

    @Test fun badTablesSayWhy() {
        listOf("", "a,b", "a\nb", "a,b,c,d,e,f\n1,2,3,4,5,6", "a,b\n1,2,3", "a,b\n1,", "a,b\n" + "1,2\n".repeat(13))
            .forEach { assertTrue(it, FillTable.parse(it).error != null) }
        assertNull(FillTable.parse("a,b\n" + "1,2\n".repeat(12)).error)
    }

    @Test fun holesAreNeverHeadingsOrFirstColumn() {
        (0..2).forEach { level ->
            val holes = FillTable.holes(example.rows, level, kotlin.random.Random(level))
            assertEquals(listOf(3, 6, 10)[level], holes.size)
            assertTrue(holes.all { it / 10 >= 1 && it % 10 >= 1 })
            assertEquals(holes.size, holes.distinct().size)
        }
        assertEquals(listOf(FillTable.cell(1, 1)), FillTable.holes(FillTable.parse("a,b,c\nx,1,").rows, 0))
    }

    @Test fun checkIsNotStrict() {
        assertTrue(FillTable.matches("  Éléphant ", "elephant"))
        assertTrue(FillTable.matches("icecream", "Ice cream"))
        assertTrue(FillTable.matches("uber", "über"))
        assertFalse(FillTable.matches("", "a"))
        assertFalse(FillTable.matches("cat", "cats"))
    }

    @Test fun brokenJsonGivesAnEmptyList() {
        listOf("", "[", "[1]", "[{\"id\":1,\"t\":\"one line\"}]").forEach { assertTrue(FillTable.all(it).isEmpty()) }
    }

    @Test fun savedWithBestScores() {
        val (json, id) = FillTable.save("", 0, "", FillTable.EXAMPLE)
        assertEquals("Verb", FillTable.all(json)[0].name)
        val scored = FillTable.record(FillTable.record(json, id, 2, 80), id, 2, 40)
        assertEquals(listOf(-1, -1, 80), FillTable.all(scored)[0].best)
        assertEquals(listOf(-1, -1, 80), FillTable.all(FillTable.save(scored, id, "New name", FillTable.EXAMPLE).first)[0].best)
        assertEquals(listOf(-1, -1, -1), FillTable.all(FillTable.save(scored, id, "n", "a,b\n1,2").first)[0].best)
        assertEquals(0L, FillTable.save(json, 0, "x", "a").second)
        assertTrue(FillTable.all(FillTable.delete(json, id)).isEmpty())
    }
}
