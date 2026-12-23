package com.lockedin.morning.learn

import com.lockedin.morning.learn.Atlas.Way
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class AtlasTest {
    private val w = Atlas.read((File("src/main/assets/atlas.txt").takeIf { it.exists() } ?: File("app/src/main/assets/atlas.txt")).readText())
    private fun at(lat: Double, lon: Double, reach: Float = 0f) = w.at(lon.toFloat(), Atlas.flat(lat), reach)?.code

    @Test fun theFileHasEachCountryOneTime() {
        assertEquals(202, w.lands.size); assertEquals(202, w.by.size)
        assertEquals(197, w.of(Atlas.ALL).size)
        assertEquals(197, Atlas.REGIONS.drop(1).sumOf { w.of(it.id).size })
        w.lands.forEach { l -> assertTrue(l.code, l.name.isNotBlank() && l.rings.all { it.size >= 6 && it.none { v -> v.isNaN() } }) }
        assertEquals(w.lands.map { it.name }.distinct().size, w.lands.size)
    }

    @Test fun citiesAreInTheirCountry() {
        mapOf("FR" to (48.86 to 2.35), "KE" to (-1.29 to 36.82), "AU" to (-33.0 to 148.0), "BR" to (-15.8 to -47.9), "US" to (39.0 to -95.0), "CA" to (52.0 to -106.0), "JP" to (36.2 to 138.0), "IN" to (28.6 to 77.2),
            "CN" to (39.9 to 116.4), "EG" to (30.0 to 31.2), "ZA" to (-26.2 to 28.0), "LS" to (-29.5 to 28.3), "RU" to (55.75 to 37.6), "DE" to (52.5 to 13.4), "MX" to (19.4 to -99.1), "AR" to (-34.0 to -64.0), "NG" to (9.0 to 7.5),
            "GL" to (72.0 to -40.0), "SO" to (9.6 to 44.5), "CY" to (35.0 to 33.0), "NZ" to (-44.0 to 170.5)).forEach { (c, p) -> assertEquals(c, at(p.first, p.second)) }
        assertEquals("the UN counts Crimea as Ukraine", "UA", at(45.2, 34.2))
        assertEquals("the east end of Russia is on the right side", "RU", at(66.5, 183.0))
        assertEquals("the sea", null, at(30.0, -40.0))
    }

    @Test fun aSmallCountryIsEasyToTouch() {
        assertEquals("MT", at(35.7, 14.7, 1.5f)); assertEquals("SG", at(1.35, 103.82, 1f)); assertEquals("VA", at(41.9, 12.45, 1f))
        assertEquals("a big country near a small one", "IT", at(43.2, 11.3, 0.8f))
        val lu = w.by.getValue("LU"); assertEquals(lu, w.at(lu.x + 1.2f, lu.y, 1.6f, lu))
        w.lands.filter { !it.dot }.forEach { assertTrue("the name of ${it.name} is not in the country", it.has(it.x, it.y)) }
    }

    @Test fun bordersComeFromTheMap() {
        assertEquals(setOf("Ethiopia", "Somalia", "South Sudan", "Tanzania", "Uganda"), w.next(w.by.getValue("KE")).map { it.name }.toSet())
        assertEquals(listOf("Spain"), w.next(w.by.getValue("PT")).map { it.name }); assertEquals(emptyList<Atlas.Land>(), w.next(w.by.getValue("AU")))
        assertTrue("UA" !in w.next(w.by.getValue("TR")).map { it.code })
    }

    @Test fun aRoundStartsWithWhatYouDoNotKnow() {
        val all = Atlas.pool(w, "sa", Way.Find); assertEquals(12, all.size)
        val known = all.take(5).associate { it.code to Way.Find.bit }
        val r = Atlas.round(w, "sa", Way.Find, known, r = Random(1)); assertEquals(10, r.size)
        assertTrue(all.drop(5).all { l -> r.any { it.land === l } })
        val other = Atlas.round(w, "sa", Way.Find, all.take(5).associate { it.code to Way.Name.bit }, r = Random(1)); assertEquals(10, other.map { it.land }.distinct().size)
        assertEquals(setOf("PE", "CL"), Atlas.round(w, "sa", Way.Name, emptyMap(), listOf("PE", "CL"), Random(1)).map { it.land.code }.toSet())
    }

    @Test fun eachWayWorksInEachRegion() {
        for (reg in Atlas.REGIONS) for (way in Way.entries) {
            val r = Atlas.round(w, reg.id, way, emptyMap(), r = Random(3)); assertTrue("${reg.id} ${way.id}", r.size >= 4)
            r.forEach { a -> if (way.taps) assertTrue(a.options.isEmpty()) else { assertEquals(4, a.options.distinct().size); assertTrue(a.land in a.options) } }
        }
        listOf("SG", "LU", "MX", "KW", "GT", "PA", "DJ", "SM", "VA", "AD", "IL", "GQ", "ST", "MC").forEach { assertFalse(it, w.by.getValue(it).capitalAsked) }
        assertTrue(w.by.getValue("KE").capitalAsked)
        // The outline of France has no Guiana in it, and the one of the United States has no Hawaii.
        assertTrue(Atlas.frame(w.by.getValue("FR").near)[0] > -10); val us = w.by.getValue("US"); assertTrue(us.near.size < us.rings.size && Atlas.frame(us.near)[3] < Atlas.flat(24.0))
    }

    @Test fun whatYouKnowIsKept() {
        val m = mapOf("KE" to 5, "UG" to 15); assertEquals(m, Atlas.known(Atlas.write(m))); assertEquals(emptyMap<String, Int>(), Atlas.known(""))
        assertEquals("KE5", Atlas.write(mapOf("KE" to 5, "UG" to 0)))
        assertEquals(1, Atlas.count(w, "af", mapOf("KE" to 1, "FR" to 1))); assertEquals(2, Atlas.count(w, Atlas.ALL, mapOf("KE" to 1, "FR" to 1)))
    }
}
