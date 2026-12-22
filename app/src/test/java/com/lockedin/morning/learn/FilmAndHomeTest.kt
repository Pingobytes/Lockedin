package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilmAndHomeTest {
    @Test fun aSessionGivesTwentySeconds() {
        assertEquals(3125L, Film.everyMs(25 * 60))
        assertEquals(20, (25 * 60_000L / Film.everyMs(25 * 60) / Film.FPS).toInt())
        // A very short session gives a shorter film, not hundreds of pictures a minute.
        assertEquals(500L, Film.everyMs(60))
    }

    @Test fun namesHoldTheFacts() {
        val s = Film.Shot(12, 270, 1503)
        assertEquals(s, Film.shot(s.file))
        assertNull(Film.shot("x.jpg"))
        val m = Film.Made(1_770_000_000_000, 1500, "Maths: 2/3 & more")
        assertEquals(m, Film.made(m.file))
        assertTrue('/' !in m.file)
        // File names stay in order.
        assertTrue(Film.Shot(9, 0, 1).file < Film.Shot(10, 0, 1).file)
    }

    @Test fun upright() {
        // A phone that stands up: the back camera sits at 90, the front one at 270.
        assertEquals(90, Film.turn(90, 0, false)); assertEquals(270, Film.turn(270, 0, true))
        assertEquals(0, Film.turn(90, 90, false)); assertEquals(0, Film.turn(270, 90, true))
        assertEquals(720 to 1280, Film.size(1280, 720, 90)); assertEquals(1280 to 720, Film.size(1280, 720, 0))
        assertEquals(1f, Film.cover(720, 1280, 720, 1280)); assertEquals(1.5f, Film.cover(480, 1280, 720, 1280))
    }

    @Test fun colours() {
        assertEquals(16, Film.y(0)); assertEquals(235, Film.y(0xFFFFFF)); assertEquals(128, Film.u(0)); assertEquals(128, Film.v(0xFFFFFF))
        assertEquals(240, Film.v(0xFF0000)); assertEquals(240, Film.u(0x0000FF))
    }

    private val apps = listOf("Calculator", "Calendar", "Camera", "Google Maps", "Gmail", "Müller", "WhatsApp")
    private fun find(q: String) = Launcher.find(q, apps) { it }

    @Test fun findsApps() {
        assertEquals(apps, find(""))
        assertEquals(listOf("Calculator", "Calendar", "Camera"), find("ca"))
        assertEquals("Google Maps", find("maps").first())
        assertEquals(listOf("Gmail", "Google Maps"), find("gm"))
        assertEquals(listOf("WhatsApp"), find("app"))
        assertEquals(listOf("Müller"), find("mull"))
        assertEquals(emptyList<String>(), find("xyz"))
    }

    @Test fun shownApps() {
        val on = setOf("a", "b", "c", "d", "e", "f", "g")
        assertEquals(listOf("a", "c"), Launcher.shown("", listOf("a", "gone", "c"), on))
        assertEquals(listOf("b"), Launcher.shown("b,gone,b", listOf("a"), on))
        assertEquals(6, Launcher.shown("a,b,c,d,e,f,g", emptyList(), on).size)
    }
}
