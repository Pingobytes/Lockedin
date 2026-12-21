package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WordCraftTest {
    /** Words that the guess counts right. The guess is wrong for words like "poem", "idea", "science" and "lovely". */
    private val KNOWN = mapOf(
        "cat" to 1, "strength" to 1, "through" to 1, "played" to 1, "makes" to 1, "whale" to 1, "friend" to 1, "thought" to 1,
        "water" to 2, "table" to 2, "happy" to 2, "window" to 2, "people" to 2, "apple" to 2, "little" to 2, "music" to 2,
        "ocean" to 2, "money" to 2, "yellow" to 2, "wanted" to 2, "houses" to 2, "orange" to 2, "movie" to 2, "coffee" to 2,
        "garden" to 2, "mountain" to 2, "watches" to 2, "banana" to 3, "family" to 3, "beautiful" to 3, "important" to 3,
        "elephant" to 3, "yesterday" to 3, "piano" to 3, "radio" to 3, "usual" to 3, "computer" to 3, "potato" to 3,
        "tomorrow" to 3, "material" to 4, "television" to 4, "education" to 4, "community" to 4, "university" to 5, "imagination" to 5,
    )

    @Test fun thirtyKnownWordsAreRight() {
        assertTrue(KNOWN.size >= 30)
        for ((w, n) in KNOWN) assertEquals(w, n, Syllables.word(w))
    }

    @Test fun capitalsApostrophesAndEmpty() {
        assertEquals(3, Syllables.word("BANANA"))
        assertEquals(1, Syllables.word("don't"))
        assertEquals(0, Syllables.word(""))
        assertEquals(0, Syllables.word("123"))
        assertEquals(1, Syllables.word("a"))
    }

    @Test fun lines() {
        assertEquals(5, Syllables.line("An old silent pond"))
        assertEquals(3, Syllables.line("one two three"))
        assertEquals(4, Syllables.line("water-melon"))
        assertEquals(0, Syllables.line("  ... "))
        val per = Syllables.perWord("big banana")
        assertEquals(listOf("big" to 1, "banana" to 3), per)
    }

    @Test fun haikuCheck() {
        val good = Haiku.rows("An old silent pond\nA frog jumps into the pond\nSplash! Silence again")
        assertEquals(listOf(5, 7, 5), good.map { it.count })
        assertTrue(Haiku.isHaiku(good))
        val bad = Haiku.rows("one\n\ntwo words here\nthree")
        assertEquals(3, bad.size)
        assertFalse(Haiku.isHaiku(bad))
        assertFalse(Haiku.rows("a\nb\nc\nd").let { Haiku.isHaiku(it) })
        assertNull(Haiku.rows("a\nb\nc\nd")[3].target)
        assertTrue(Haiku.rows("").isEmpty())
    }

    @Test fun rhymeFamiliesAreBigEnough() {
        assertTrue(Rhymes.FAMILIES.size >= 40)
        assertTrue(Rhymes.FAMILIES.sumOf { it.words.size } >= 150)
        for (f in Rhymes.FAMILIES) assertTrue("${f.ending} has ${f.words.size} words", f.words.size >= 3)
    }

    @Test fun everyRhymeWordEndsWithItsFamilyEnding() {
        for (f in Rhymes.FAMILIES) for (w in f.words) {
            assertTrue("$w must end with ${f.ending}", w.endsWith(f.ending))
            assertEquals("$w is lower case letters", w, w.filter { it in 'a'..'z' })
        }
    }

    @Test fun rhymeDataHasNoDuplicates() {
        val endings = Rhymes.FAMILIES.map { it.ending }
        assertEquals(endings.size, endings.toSet().size)
        val all = Rhymes.FAMILIES.flatMap { it.words }
        assertEquals(all.size, all.toSet().size)
        for (f in Rhymes.FAMILIES) assertEquals(f.words.size, f.words.toSet().size)
    }

    @Test fun everyFamilyWordFindsItsOwnFamily() {
        for (f in Rhymes.FAMILIES) for (w in f.words) assertEquals(w, f.ending, Rhymes.find(w)?.ending)
    }

    @Test fun rhymeLookup() {
        assertTrue("hat" in Rhymes.rhymesFor("cat"))
        assertFalse("cat" in Rhymes.rhymesFor("cat"))
        assertTrue("night" in Rhymes.rhymesFor("Light "))
        // A word that is not in a list is matched by its ending.
        assertTrue("cat" in Rhymes.rhymesFor("wombat"))
        assertEquals("ight", Rhymes.find("tonight")?.ending)
        assertNull(Rhymes.find(""))
        assertNull(Rhymes.find("q"))
        assertNull(Rhymes.find("xyzzy"))
        assertTrue(Rhymes.rhymesFor("xyzzy").isEmpty())
    }

    @Test fun inventedWordsAreValid() {
        assertEquals("an old", Invent.withA("old"))
        assertEquals("a tiny sock", Invent.withA("tiny sock"))
        assertEquals("an extreme yawn", Invent.withA("extreme yawn"))
        assertEquals(Invent.PREFIXES.size, Invent.PREFIXES.map { it.text }.toSet().size)
        assertEquals(Invent.ROOTS.size, Invent.ROOTS.map { it.text }.toSet().size)
        assertEquals(Invent.SUFFIXES.size, Invent.SUFFIXES.map { it.text }.toSet().size)
        assertTrue(Invent.PREFIXES.size >= 12 && Invent.ROOTS.size >= 15 && Invent.SUFFIXES.size >= 8)
        for (s in Invent.SUFFIXES) assertTrue(s.template.contains("%A"))
        val seen = HashSet<String>()
        repeat(300) {
            val m = Invent.make(Random(it))
            seen += m.word
            assertTrue(m.word, m.word.all { c -> c in 'a'..'z' })
            assertTrue(m.word.length in 6..24)
            assertTrue(m.meaning.isNotBlank() && !m.meaning.contains("%") && m.meaning.endsWith("."))
            assertTrue(m.parts.contains("-"))
            assertTrue(Invent.ROOTS.any { r -> m.word.contains(r.text) })
            assertTrue(Invent.SUFFIXES.any { s -> m.word.endsWith(s.text) })
        }
        assertTrue(seen.size > 100)
    }

    @Test fun buildPutsThePartsTogether() {
        val m = Invent.build(Invent.Prefix("micro", "tiny"), Invent.Root("sock"), Invent.Suffix("ology", "A made-up science about %A."))
        assertEquals("microsockology", m.word)
        assertEquals("A made-up science about a tiny sock.", m.meaning)
        assertNotNull(m.parts)
        assertEquals("sockish", Invent.build(null, Invent.Root("sock"), Invent.Suffix("ish", "Looking a bit like %A.")).word)
    }
}
