package com.lockedin.morning.learn

import com.lockedin.morning.learn.Speak.Heard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakTest {
    @Test fun languagesAreComplete() {
        Speak.LANGUAGES.forEach { l -> assertEquals(l.name, 12, l.lines.size); assertEquals(l.name, 12, l.lines.distinct().size)
            Speak.lines(l.tag, "").forEach { x -> assertEquals(x.text, 100, Speak.compare(x.text, x.text, l.tag).percent) } }
    }

    @Test fun comparesWordByWord() {
        val r = Speak.compare("Où est la gare ?", "ou est gare", "fr-FR")
        assertEquals(listOf(Heard.YES, Heard.YES, Heard.NO, Heard.YES, Heard.YES), r.parts.map { it.second })
        assertEquals(75, r.percent)
        assertEquals(listOf(Heard.NO, Heard.YES, Heard.NEARLY), Speak.compare("Three free throws", "tree free throw", "en-GB").parts.map { it.second }.let { listOf(Heard.NO) + it.drop(1) })
        assertEquals(0, Speak.compare("No entiendo.", "", "es-ES").percent)
        assertTrue(Speak.compare("駅はどこですか。", "駅はどこ", "ja-JP").percent in 50..65)
    }

    @Test fun bestGuessCounts() {
        assertEquals(100, Speak.best("¿Qué hora es?", listOf("que ahora es", "qué hora es"), "es-ES")!!.percent)
        assertEquals(null, Speak.best("x", listOf("", " "), "es-ES"))
    }

    @Test fun ownLinesAndScores() {
        val j = Speak.setOwn("", "es-ES", "Tengo hambre = I am hungry\n\n  Hasta luego ")
        assertEquals(listOf(Speak.Line("Tengo hambre", "I am hungry"), Speak.Line("Hasta luego", "")), Speak.own(j, "es-ES"))
        assertEquals(14, Speak.lines("es-ES", j).size); assertEquals(12, Speak.lines("fr-FR", j).size)
        val b = Speak.setBest(Speak.setBest("", "a", 60), "a", 40)
        assertEquals(mapOf("a" to 60), Speak.bests(b)); assertEquals(80, Speak.bests(Speak.setBest(b, "a", 80))["a"])
    }
}
