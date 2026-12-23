package com.lockedin.morning.learn

import com.lockedin.morning.ui.main.WhatsNew
import com.lockedin.morning.ui.toolbox.Toolbox
import com.lockedin.morning.ui.video.Videos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The scripts of the mini videos: the reader, and the real files in assets/videos. */
class MiniVideosTest {
    private val raw = File("src/main/assets/videos").listFiles()!!.sortedBy { it.name }.flatMap { Script.parse(it.readText()) }
    private val all = raw.map(Videos::full)

    @Test fun `a script has a head, sentences and acts`() {
        val v = Script.parse("## Study\n# x | A title | page/1 | 🎯\n@in Study → X\n@set a=b=c\nSay this.\n> tap Add #2\n> type Name = Tea = good\n// no\nThen this.\n> skip 25m").single()
        assertEquals(listOf("x", "A title", "page/1", "🎯", "Study", "Study → X"), listOf(v.id, v.title, v.open, v.pic, v.group, v.place))
        assertEquals(mapOf("a" to "b=c"), v.set)
        assertEquals(Script.Act("tap", "Add", "", 2), v.steps[0].acts[0])
        assertEquals(Script.Act("type", "Name", "Tea = good"), v.steps[0].acts[1])
        assertEquals("Then this.", v.steps[1].say)
        assertEquals(Script.Act("drag", "0.1 0.2 0.3 0.4 1.5"), Script.act("drag 0.1 0.2 0.3 0.4 1.5")); assertEquals(Script.Act("drag", "Write shi here", "0.1 0.2 0.3 0.4"), Script.act("drag Write shi here = 0.1 0.2 0.3 0.4"))
        assertEquals(25 * 60_000L, Script.span("25m")); assertEquals(1500L, Script.span("1.5"))
    }

    @Test fun `words fit without pictures and capitals`() {
        assertEquals(0, Script.fit("💧 Drink water", "drink water")); assertEquals(1, Script.fit("Add 3 things", "add"))
        assertEquals(2, Script.fit("Please add", "add")); assertEquals(-1, Script.fit("Save", "add")); assertEquals(-1, Script.fit("Save", ""))
    }

    @Test fun `each video has its own id, a title, a page and some steps`() {
        assertEquals(emptyList<String>(), all.groupBy { it.id }.filter { it.value.size > 1 }.keys.toList())
        assertEquals(emptyList<String>(), all.filter { it.title.isBlank() || it.open.isBlank() || it.group.isBlank() || it.steps.size !in 2..6 }.map { it.id })
        assertTrue("${all.size}", all.size > 400)
    }

    @Test fun `only known acts and short sentences`() {
        assertEquals(emptyList<String>(), all.flatMap { v -> v.steps.flatMap { it.acts }.filter { it.verb !in Script.VERBS }.map { "${v.id} ${it.verb}" } })
        assertEquals(emptyList<String>(), all.flatMap { v -> v.steps.filter { it.say.length > 90 || it.say.isBlank() }.map { "${v.id}: ${it.say}" } })
        assertEquals(emptyList<String>(), all.filter { Script.seconds(it) !in 5..45 }.map { "${it.id} ${Script.seconds(it)}" })
    }

    @Test fun `each tool and each feature of the list has a video`() {
        assertEquals(emptyList<String>(), Toolbox.ALL.map { it.id } - all.map { it.id }.toSet())
        assertEquals(emptyList<String>(), WhatsNew.TOUR.flatMap { it.items }.filter { Videos.forItem(all, it.title, it.route) == null }.map { it.title })
        // "Repaired" tells what works again. It is not a feature.
        assertEquals(emptyList<String>(), WhatsNew.NOTES.first().items.filter { it.title != "Repaired" }.filter { Videos.forItem(all, it.title, it.route) == null }.map { it.title })
    }

    @Test fun `a page finds its own videos`() {
        assertEquals(listOf("wheel"), Videos.forPage(all, "tool/wheel").map { it.id })
        assertTrue(Videos.forPage(all, "grades/7").any { it.id == "f-grades" })
        assertEquals(emptyList<Script.Video>(), Videos.forPage(all, "nothing"))
    }

    @Test fun `the video of the day is one that you did not see`() {
        val first = Videos.ofDay(all, emptySet(), 100)!!
        assertEquals(first, Videos.ofDay(all, emptySet(), 100))
        assertTrue(Videos.ofDay(all, setOf(first.id), 100)!!.id != first.id)
        assertNull(Videos.ofDay(all, all.map { it.id }.toSet(), 100))
    }

    @Test fun `show me has a step for each touch`() {
        val v = Script.parse("## A\n# x | T | water | 🎯\nTap it.\n> tap Add\n> wait 2\n> type Name = Tea\nLook.\n> wait 1").single()
        assertEquals(listOf("tap", "type", null), Script.moves(v).map { it.act?.verb })
        assertEquals(listOf("Tap it.", "Tap it.", "Look."), Script.moves(v).map { it.say })
        assertTrue(Script.canShow(v)); assertTrue(!Script.canShow(v.copy(open = "scene/home"))); assertTrue(!Script.canShow(v.copy(steps = v.steps.drop(1))))
        assertEquals("Tap \u201CAdd\u201D.", Script.task(Script.moves(v)[0].act!!)); assertTrue("Tea" in Script.task(Script.moves(v)[1].act!!))
        assertTrue("${all.count(Script::canShow)}", all.count(Script::canShow) > 350)
    }

    @Test fun `the play button of a page shows a video of that page`() {
        // A video that only passes through a page must not come before the own video of the page.
        assertEquals("f-water", Videos.forPage(all, "water").first(Script::canShow).id)
    }
}
