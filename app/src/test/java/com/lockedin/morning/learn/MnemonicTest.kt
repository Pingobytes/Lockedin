package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MnemonicTest {
    @Test fun firstLetters() {
        val l = Mnemonic.parse("mercury\n\n  Éire \n1914 war\n123\n(venus)")
        assertEquals(listOf('M', 'E', 'W', 'V'), l.map { it.letter })
        assertEquals(12, Mnemonic.parse(List(20) { "a$it" }.joinToString("\n")).size)
    }

    @Test fun everySentenceMatchesItsLetters() {
        val all = ('A'..'Z').toList()
        for (n in 1..Mnemonic.MAX_ITEMS) for (start in all.indices step 3) for (seed in 0..4) {
            val letters = List(n) { all[(start + it) % all.size] }
            val s = Mnemonic.sentence(letters, seed)
            assertTrue("$letters: $s", Mnemonic.matches(s, letters))
        }
        // A letter that comes many times.
        assertTrue(Mnemonic.matches(Mnemonic.sentence(List(12) { 'X' }, 1), List(12) { 'X' }))
    }

    @Test fun anotherGivesADifferentOne() {
        val letters = listOf('M', 'V', 'E')
        assertEquals(Mnemonic.sentence(letters, 1), Mnemonic.sentence(letters, 1))
        assertNotEquals(Mnemonic.sentence(letters, 1), Mnemonic.sentence(letters, Mnemonic.another(letters, 1)))
    }

    @Test fun checksYourOwn() {
        val letters = listOf('M', 'V')
        assertTrue(Mnemonic.matches("My  very,", letters))
        assertFalse(Mnemonic.matches("My", letters))
        assertFalse(Mnemonic.matches("My very nice", letters))
        assertFalse(Mnemonic.matches("Very my", letters))
        assertFalse(Mnemonic.matches("", emptyList()))
    }

    @Test fun favourites() {
        var json = Mnemonic.save("", listOf("Mercury", "Venus"), "My van.")
        json = Mnemonic.save(json, listOf("Mercury", "Venus"), "My van.")
        assertEquals(1, Mnemonic.saved(json).size)
        repeat(60) { json = Mnemonic.save(json, listOf("a"), "Ants $it.") }
        assertEquals(Mnemonic.MAX_SAVED, Mnemonic.saved(json).size)
        val id = Mnemonic.saved(json).last().id
        assertFalse(Mnemonic.saved(Mnemonic.remove(json, id)).any { it.id == id })
        assertEquals("1. a\n2. b", Mnemonic.cardBack(listOf("a", "b")))
    }
}
