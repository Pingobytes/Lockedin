package com.lockedin.morning.learn

import com.lockedin.morning.learn.DayUse.Event
import com.lockedin.morning.learn.DayUse.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class PhoneDayTest {
    private val min = 60_000L
    private fun on(t: Long, p: String, page: String = "a") = Event(t * min, p, page, true)
    private fun off(t: Long, p: String, page: String = "a") = Event(t * min, p, page, false)

    @Test fun spansFollowTheScreen() {
        val e = listOf(on(1, "x"), off(5, "x"), on(5, "x", "b"), off(9, "x", "a"), on(10, "y"), Event(14 * min, "", "", false), on(20, "home"), off(25, "home"), on(70, "z"))
        assertEquals(listOf(Span("x", min, 10 * min), Span("y", 10 * min, 14 * min), Span("z", 70 * min, 100 * min)), DayUse.spans(e, 0, 100 * min, setOf("home")))
        // Already open at midnight.
        assertEquals(listOf(Span("x", 3 * min, 4 * min)), DayUse.spans(listOf(on(1, "x"), off(4, "x")), 3 * min, 100 * min))
        assertTrue(DayUse.spans(emptyList(), 0, 1).isEmpty())
    }

    @Test fun hoursAndFacts() {
        val l = listOf(Span("a", 50 * min, 130 * min), Span("b", 300 * min, 310 * min), Span("a", 320 * min, 325 * min))
        val h = DayUse.hours(l, 0)
        assertEquals(listOf(10, 60, 10, 0, 0, 15), h.take(6).map(DayUse::minutes))
        assertEquals(0f, h[1][0].from); assertEquals(1f, h[1][0].to)
        val f = DayUse.facts(l, 0)
        assertEquals(95 * min, f.totalMs); assertEquals(1, f.worstHour); assertEquals(130 * min, f.quietFrom); assertEquals(300 * min, f.quietTo); assertEquals(l[0], f.longest)
        assertEquals(listOf("a" to 85 * min, "b" to 10 * min), DayUse.byApp(l))
        assertEquals(0, DayUse.facts(emptyList(), 0).worstMin)
    }

    @Test fun daysBefore() {
        val j = DayUse.put(DayUse.put("", listOf(DayUse.Day("2026-12-02", 100, "a", 50), DayUse.Day("2026-12-01", 200, "a", 90))), listOf(DayUse.Day("2026-12-02", 110, "b", 60), DayUse.Day("2026-12-03", 0, "", 0)))
        val d = DayUse.days(j)
        assertEquals(listOf(200, 110, 0), d.map { it.minutes }); assertEquals("2026-12-02", DayUse.best(d)!!.day)
        assertEquals("1 h 5 min less than usual", DayUse.compare(90, d)); assertEquals("About the same as usual", DayUse.compare(150, d)); assertEquals("", DayUse.compare(90, d.take(1)))
    }

    @Test fun tags() {
        val id = Tags.newId(java.util.Random(4))
        assertEquals(12, id.length); assertEquals(id, Tags.idOf(Tags.link(id)))
        assertNull(Tags.idOf("https://x/$id")); assertNull(Tags.idOf("lockedin://tag/short")); assertNull(Tags.idOf(null)); assertNull(Tags.idOf("lockedin://tag/../../settings"))
        val t = Tags.Tag(id, "Desk", Tags.Does.STUDY, "📚 Textbook", 45)
        val j = Tags.put(Tags.put("", t), t.copy(used = 1))
        assertEquals(listOf(t.copy(used = 1)), Tags.all(j)); assertTrue(Tags.all(Tags.drop(j, id)).isEmpty())
    }

    @Test fun places() {
        assertEquals(343_500.0, Places.distance(51.5074, -0.1278, 48.8566, 2.3522), 1000.0)
        assertEquals(90.0, Places.bearing(0.0, 0.0, 0.0, 1.0), 0.01); assertEquals(180.0, Places.bearing(1.0, 0.0, 0.0, 0.0), 0.01)
        assertEquals(0f, Places.reach(10.0)); assertEquals(1f, Places.reach(9e6)); assertTrue(Places.reach(500.0) < Places.reach(5000.0))
        assertEquals("300 m", Places.far(320.0)); assertEquals("1.2 km", Places.far(1230.0)); assertEquals("14 km", Places.far(14_300.0))
        val p = Places.Place("p", "Library", 1.5, 2.5); val home = p.copy(id = "h", does = Places.Does.FREE)
        assertEquals(listOf(p, home), Places.all(Places.put(Places.put("", p), home)))
        assertEquals(Places.Act.START, Places.arrive(p, false, false)); assertEquals(Places.Act.NOTHING, Places.arrive(p, true, false)); assertEquals(Places.Act.NOTHING, Places.arrive(p, false, true))
        assertEquals(Places.Act.STOP, Places.arrive(home, true, false)); assertEquals(Places.Act.NOTHING, Places.arrive(home.copy(on = false), true, false))
        // A session that you started yourself goes on when you leave.
        assertEquals(Places.Act.NOTHING, Places.leave(p, true, "")); assertEquals(Places.Act.STOP, Places.leave(p, true, "p"))
    }

    @Test fun health() {
        val z = ZoneId.of("UTC"); val h = 3_600_000L; val d = 1_765_411_200_000L // 11 Dec 2025, 00:00
        val n = HealthDays.nights(listOf(HealthDays.Sleep(d - 2 * h, d + 6 * h, h), HealthDays.Sleep(d - h, d + 5 * h), HealthDays.Sleep(d + 13 * h, d + 14 * h)), z)
        assertEquals(mapOf("2025-12-11" to 8 * 60), n)
        val j = HealthDays.merge(HealthDays.merge("", n, mapOf("2025-12-11" to 5000)), mapOf("2025-12-11" to 0), mapOf("2025-12-11" to 7000, "2025-12-12" to 0))
        assertEquals(mapOf("2025-12-11" to HealthDays.Day(480, 7000)), HealthDays.read(j))
        assertEquals(7, HealthDays.usual(listOf(0, 9, 7, 5))); assertEquals("8,421", HealthDays.count(8421)); assertEquals("7 h 5 min", HealthDays.hours(425))
    }
}
