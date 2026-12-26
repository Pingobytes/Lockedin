package com.lockedin.morning.learn

import com.lockedin.morning.ui.main.WhatsNew
import com.lockedin.morning.ui.main.deskPages
import com.lockedin.morning.ui.main.pageFamily
import com.lockedin.morning.ui.toolbox.ToolHelp
import com.lockedin.morning.ui.toolbox.Toolbox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TutorialTest {
    /** The five main tabs and the secondary pages. */
    private val known: Set<String> by lazy {
        val file = File("src/main/java/com/lockedin/morning/ui/main/MainScaffold.kt")
        assertTrue("Cannot find ${file.absolutePath}", file.exists())
        Regex("""(?:composable|page)\("([^"]+)"""").findAll(file.readText()).map { it.groupValues[1] }.toSet()
    }

    private val routes: List<String> by lazy {
        (WhatsNew.NOTES.flatMap { it.items } + WhatsNew.TOUR.flatMap { it.items }).mapNotNull { it.route }
    }

    @Test fun everyDestinationCanBeLocatedBeforeOpeningIt() {
        val families = known.groupBy(::pageFamily)
        assertTrue(known.size >= 198)
        for (pattern in known) {
            val route = pattern.replace(Regex("""\{[^}]+}"""), "example%2Fvalue")
            assertTrue(pattern in families[pageFamily(route)].orEmpty())
        }
        assertEquals(setOf("abc", "abc/{id}", "abc/{id}/{what}"), families["abc"]?.toSet())
        assertEquals("settings", pageFamily("settings/BLOCK"))
        assertEquals("desk", pageFamily("desk/home?x=1"))
        assertEquals("find", pageFamily("find?text=one/two"))
        assertEquals("study", pageFamily("study#timer"))
    }

    @Test fun bundledHelpRetainsHistoryAndTour() {
        val builds = WhatsNew.NOTES.map { it.build }
        assertEquals(builds.distinct().sortedDescending(), builds)
        assertEquals(265, WhatsNew.since(0, 162).sumOf { it.items.size })
        assertEquals(listOf(162, 160, 159), WhatsNew.since(158, 162).map { it.build })
        assertEquals(listOf(159, 69), WhatsNew.since(0, 162).filter { it.tour }.map { it.build })
        assertEquals(listOf("desk/home", "settings/BLOCK"), WhatsNew.since(160, 162).single().items.map { it.route })
        assertTrue(WhatsNew.TOUR.size >= 13)
        assertTrue(WhatsNew.TOUR.sumOf { it.items.size } >= 266)
        for (name in listOf("tour", "releases")) {
            val rows = com.lockedin.morning.core.catalogRows(name)
            assertTrue(rows.all { row -> row.size in 4..5 && row.all { it.isNotBlank() } })
        }
    }

    @Test fun everyToolHasSteps() {
        val ids = Toolbox.ALL.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(ids.toSet(), ToolHelp.STEPS.keys)
        for ((id, steps) in ToolHelp.STEPS) assertTrue("$id has ${steps.size} steps", steps.size in 2..5)
    }

    @Test fun stepsAreShort() {
        for ((id, steps) in ToolHelp.STEPS) for (s in steps) {
            assertTrue("$id has a blank step", s.isNotBlank())
            assertTrue("$id has a long step: $s", s.length < 140)
        }
    }

    private fun source(name: String) = File("src/main/java/com/lockedin/morning/ui/main/$name.kt").readText()

    /** "Make it yours" lists the same rows and tiles as the pages, and each one opens a page. */
    @Test fun yoursKnowsAllRows() {
        fun keys(p: Yours.Page) = Yours.PARTS.filter { it.page == p }.flatMap { it.items }.map { it.key }.sorted()
        assertEquals(Regex("""Entry\("(\w+)"\)""").findAll(source("ReviewScreen")).map { it.groupValues[1] }.toList().sorted(), keys(Yours.Page.Study))
        val tiles = Regex("""Tile\(Glyph\.\w+, .*?"(\w+)", (?:gold|mint|sky|flame|iris|rose)""").findAll(source("LifeHub")).map { it.groupValues[1] }.toList().sorted()
        assertEquals(tiles, keys(Yours.Page.Life))
        for (i in Yours.PARTS.flatMap { it.items }) assertTrue("Unknown page: ${i.key}", i.key in known)
    }

    @Test fun routesAreReal() {
        assertTrue(known.contains("toolbox"))
        assertTrue(routes.isNotEmpty())
        for (r in routes) {
            assertTrue("A route cannot have an argument: $r", '{' !in r)
            // "tool/coin" fits the one route "tool/{id}". The next test checks the id.
            if (r.startsWith("settings/")) assertTrue("Unknown settings page: $r", Regex("(?m)^    ${r.substringAfter('/')}\\(").containsMatchIn(source("SettingsScreen")))
            else if (r.startsWith("yours/")) assertTrue("Unknown page: $r", Yours.Page.entries.any { it.key == r.substringAfter('/') })
            else if (r.startsWith("desk/")) assertTrue(
                "Unknown desk page: $r",
                r == "desk/home" || r == "desk/games" || r.substringAfter('/') in deskPages,
            )
            else if (!r.startsWith("tool/")) assertTrue("Unknown route: $r", r in known)
        }
    }

    @Test fun toolRoutesNameATool() {
        for (r in routes.filter { it.startsWith("tool/") }) assertTrue("No tool for $r", Toolbox.byId(r.removePrefix("tool/")) != null)
    }
}
