package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CreateIdeasTest {
    private fun noDuplicates(name: String, list: List<String>) = assertEquals("$name has duplicates", list.size, list.toSet().size)

    @Test fun storyLists() {
        assertTrue(StoryKit.LINES.size >= 60)
        assertTrue(StoryKit.WHO.size >= 20 && StoryKit.WHERE.size >= 20 && StoryKit.TROUBLE.size >= 20)
        noDuplicates("lines", StoryKit.LINES); noDuplicates("who", StoryKit.WHO); noDuplicates("where", StoryKit.WHERE); noDuplicates("trouble", StoryKit.TROUBLE)
        for (l in StoryKit.LINES) assertTrue(l, l.length in 15..120 && (l.endsWith(".") || l.endsWith("?") || l.endsWith("!")))
        for (t in StoryKit.TROUBLE) assertTrue(t, t.endsWith("."))
        for (w in StoryKit.WHERE) assertFalse(w.endsWith("."))
    }

    @Test fun storyKeys() {
        assertEquals(StoryKit.LINES[3], StoryKit.text(StoryKit.lineKey(3)))
        val k = StoryKit.mixKey(2, 5, 7)
        assertEquals(StoryKit.mix(StoryKit.WHO[2], StoryKit.WHERE[5], StoryKit.TROUBLE[7]), StoryKit.text(k))
        assertTrue(StoryKit.isValid(k))
        for (bad in listOf("", "L", "L999", "Lx", "M1-2", "M1-2-999", "M-1-2-3", "Mx-1-1", "Z3")) assertFalse(bad, StoryKit.isValid(bad))
        assertNull(StoryKit.text("L-1"))
    }

    @Test fun keepListHoldsThirty() {
        var s = emptySet<String>()
        for (i in 0 until 40) s = KeepList.toggle(s, "L$i")
        assertEquals(30, s.size)
        assertTrue("L29" in s && "L30" !in s)
        // A full list does not take a new key, but it lets one go.
        assertEquals(s, KeepList.toggle(s, "L35"))
        val less = KeepList.toggle(s, "L5")
        assertEquals(29, less.size)
        assertEquals(30, KeepList.toggle(less, "L35").size)
        assertEquals(s, KeepList.toggle(s, "  "))
        // Old or wrong keys are dropped when the list is read.
        val dirty = setOf("L1", "L2", "junk", "L9999")
        assertEquals(listOf("L1", "L2"), KeepList.clean(dirty, valid = StoryKit::isValid))
        assertEquals(30, KeepList.clean((0 until 50).map { "L$it" }.toSet()).size)
    }

    @Test fun drawPrompts() {
        assertEquals(120, DrawKit.COUNT)
        val all = DrawKit.ALL
        assertEquals(120, all.size)
        noDuplicates("draw", all)
        for (p in all) assertTrue(p, p.startsWith("Draw a") && p.endsWith(".") && p.length < 100)
        assertEquals("Draw a sleepy fox riding a bike down a hill.", DrawKit.prompt(0))
        assertEquals(DrawKit.prompt(0), DrawKit.prompt(120))
        assertEquals(300, DrawKit.TIMER_SECONDS)
        for (i in 0 until 200) assertTrue(DrawKit.another(i % 120, Random(i)) != i % 120)
        for (i in 0 until 120) { val n = DrawKit.another(i, Random(i)); assertTrue(n in 0 until 120) }
    }

    @Test fun diceDropLowest() {
        assertEquals(15, CharacterKit.dropLowest(listOf(6, 5, 4, 1)))
        assertEquals(3, CharacterKit.dropLowest(listOf(1, 1, 1, 1)))
        assertEquals(18, CharacterKit.dropLowest(listOf(6, 6, 6, 6)))
        assertEquals(18, CharacterKit.dropLowest(listOf(1, 6, 6, 6)))
        assertEquals(14, CharacterKit.dropLowest(listOf(2, 3, 5, 6)))
        val r = Random(11)
        var lo = 99; var hi = 0
        repeat(20000) { val x = CharacterKit.roll4d6(r); assertTrue(x in 3..18); lo = minOf(lo, x); hi = maxOf(hi, x) }
        assertEquals(3, lo); assertEquals(18, hi)
    }

    @Test fun characterListsAndNames() {
        for ((n, l) in listOf("first" to CharacterKit.FIRST, "last" to CharacterKit.LAST, "traits" to CharacterKit.TRAITS, "quirks" to CharacterKit.QUIRKS, "goals" to CharacterKit.GOALS, "classes" to CharacterKit.CLASSES)) noDuplicates(n, l)
        assertTrue(CharacterKit.CLASSES.size >= 10 && CharacterKit.TRAITS.size >= 15 && CharacterKit.QUIRKS.size >= 15 && CharacterKit.GOALS.size >= 15)
        assertEquals(6, CharacterKit.ABILITIES.size)
        // No name may hold a rude word.
        val rude = listOf("ass", "fuk", "fck", "shit", "dick", "cock", "cunt", "nig", "fag", "tit", "sex", "anal", "rape", "piss", "crap", "damn", "hell", "butt", "poo", "dong", "nazi", "kkk", "gay", "fart", "cum", "slut", "whore", "tard")
        for (a in CharacterKit.FIRST) for (b in CharacterKit.MIDDLE) for (c in CharacterKit.LAST) {
            val n = (a + b + c).lowercase()
            for (r in rude) assertFalse("$n has $r", n.contains(r))
        }
        repeat(100) {
            val c = CharacterKit.make(Random(it))
            assertTrue(c.name.first().isUpperCase() && c.name.length in 3..14)
            assertEquals(6, c.scores.size)
            assertTrue(c.scores.all { s -> s in 3..18 })
            for (i in 0..5) assertEquals(Math.floorDiv(c.scores[i] - 10, 2), c.mod(i))
            val text = c.asText()
            assertTrue(text.contains(c.name) && text.contains(c.cls) && text.contains(c.quirk) && text.contains(c.goal))
            assertEquals(9, text.lines().size)
        }
        val c = CharacterKit.Character("Test", "Knight", "Brave", "Hums.", "Win.", listOf(18, 3, 10, 9, 11, 8))
        assertEquals(4, c.mod(0)); assertEquals(-4, c.mod(1)); assertEquals(0, c.mod(2)); assertEquals(-1, c.mod(3))
    }

    @Test fun nameLists() {
        for (k in NameKit.Kind.values()) {
            noDuplicates("${k.label} first", k.first); noDuplicates("${k.label} second", k.second)
            assertTrue(k.first.size >= 15 && k.second.size >= 10)
            assertTrue(k.patterns.isNotEmpty() && k.patterns.all { it.contains("{a}") || it.contains("{b}") })
        }
        assertEquals(6, NameKit.Kind.values().size)
        assertEquals(listOf("Pet", "Band", "Team", "Shop", "Boat", "Plant"), NameKit.Kind.values().map { it.label })
    }

    @Test fun twelveDifferentNamesForEachKind() {
        for (k in NameKit.Kind.values()) for (seed in 0 until 40) {
            val names = NameKit.make(k, Random(seed))
            assertEquals("${k.label} $seed", 12, names.size)
            assertEquals(12, names.toSet().size)
            for (n in names) {
                assertFalse(n, n.contains("{") || n.contains("}"))
                assertFalse(n, n.contains(","))
                assertTrue(n, n.isNotBlank() && n.length <= 40 && n == n.trim() && !n.contains("  "))
                assertTrue(NameKit.isValid(NameKit.key(k, n)))
            }
        }
    }

    @Test fun nameKeys() {
        assertEquals("Pet|Biscuit", NameKit.key(NameKit.Kind.Pet, "Biscuit"))
        assertTrue(NameKit.isValid("Boat|Lucky Gull"))
        for (bad in listOf("", "Pet", "Pet|", "Cow|Moo", "Pet|" + "x".repeat(41))) assertFalse(bad, NameKit.isValid(bad))
        assertNotNull(NameKit.Kind.values().firstOrNull { it.label == "Shop" })
    }
}
