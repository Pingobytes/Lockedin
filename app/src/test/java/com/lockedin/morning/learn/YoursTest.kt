package com.lockedin.morning.learn

import com.lockedin.morning.learn.Yours.Page
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class YoursTest {
    private fun keys(p: List<Yours.Part>) = p.map { it.key }

    @Test fun defaultLayoutReusesOnlyTheRequestedPagesParts() {
        for (page in Page.entries) {
            val defaults = Yours.shown(page, "", emptySet())
            assertSame(defaults, Yours.shown(page, "", emptySet()))
            assertTrue(defaults.all { it.page == page })
            assertEquals(Yours.PARTS.filter { it.page == page }, defaults)
        }
        // The landing page is excluded from library visit tracking.
        assertFalse(Yours.PARTS.any { part -> part.items.any { it.key == "today" } })
    }

    @Test fun orderKeepsYoursAndAddsWhatIsNew() {
        assertEquals(listOf("add", "day", "life", "score", "idea", "focus", "quests", "video"), keys(Yours.order(Page.Today, "")))
        // "score" and "quests" are missing: each goes after the part it follows by default. Unknown ids are ignored.
        assertEquals(listOf("add", "focus", "quests", "video", "day", "life", "score", "idea"), keys(Yours.order(Page.Today, "today/focus,today/gone,today/day,today/life,today/idea")))
        assertEquals("coming", Yours.order(Page.Study, "study/memory,study/plan").first().key)
        // Each page always has all of its parts, one time.
        for (p in Yours.PRESETS) for (page in Page.entries)
            assertEquals(Yours.PARTS.filter { it.page == page }.toSet(), Yours.order(page, p.order()).also { assertEquals(it.size, it.toSet().size) }.toSet())
    }

    @Test fun savingOnePageLeavesTheOthers() {
        val a = Yours.save(Yours.order(Page.Today, "").reversed(), "")
        val b = Yours.save(Yours.order(Page.Life, a).reversed(), a)
        assertEquals("video", Yours.order(Page.Today, b).first().key)
        assertEquals("look", Yours.order(Page.Life, b).first().key)
        assertEquals("coming", Yours.order(Page.Study, b).first().key)
    }

    @Test fun hideAndShow() {
        var h = Yours.set("life/calm/calm", false, emptySet())
        assertTrue(Yours.shown(Page.Life, "", h).any { it.key == "calm" })
        h = Yours.set("life/calm/stories", false, Yours.set("life/calm/winddown", false, h))
        assertFalse(Yours.shown(Page.Life, "", h).any { it.key == "calm" })
        assertEquals(3, Yours.count(Page.Life, h))
        // The part is on again: its items come back.
        assertEquals(emptySet<String>(), Yours.set("life/calm", true, h))
        // One item of a hidden part: only this item comes back.
        val one = Yours.set("life/calm/calm", true, setOf("life/calm"))
        assertEquals(setOf("life/calm/winddown", "life/calm/stories"), one)
        assertEquals(Yours.PARTS.first { it.id == "study/tools" }.items.size, Yours.count(Page.Study, setOf("study/tools")))
    }

    @Test fun presetsUseRealNames() {
        val ids = Yours.PARTS.flatMap { p -> listOf(p.id) + p.items.map { p.id(it) } }
        assertEquals(ids.size, ids.toSet().size)
        for (p in Yours.PRESETS) {
            assertTrue(p.name, ids.containsAll(p.hide) && ids.containsAll(p.first))
            assertEquals(p, Yours.preset(p.order(), p.hide))
            for (page in Page.entries) assertTrue(Yours.shown(page, p.order(), p.hide).size >= 2)
        }
        assertEquals("all", Yours.preset("", emptySet())?.key)
        assertNull(Yours.preset("", setOf("study/tools/music")))
    }
}
