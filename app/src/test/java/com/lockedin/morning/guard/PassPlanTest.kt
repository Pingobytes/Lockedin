package com.lockedin.morning.guard

import com.lockedin.morning.guard.PassPlan.Access
import com.lockedin.morning.guard.PassPlan.Config
import com.lockedin.morning.guard.PassPlan.Meter
import com.lockedin.morning.guard.PassPlan.Prompt
import com.lockedin.morning.guard.PassPlan.Recent
import com.lockedin.morning.guard.PassPlan.Record
import com.lockedin.morning.guard.PassPlan.Report
import com.lockedin.morning.guard.PassPlan.Window
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class PassPlanTest {
    private val day = LocalDate.of(2026, 12, 25)
    private val zone = ZoneId.of("Australia/Brisbane")
    private val now = day.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private val social = Window("Catch-up", setOf("messages", "friends"), now, now + 600000)
    private val project = Window("Project", setOf("docs", "photos"), now, now + 60000, "Essay")

    @Test
    fun sharedTimerCannotRestartOnSwitch() {
        val access = Access(catchUp = social)
        assertFalse(access.skipGate("friends", now - 1))
        assertTrue(access.skipGate("messages", now))
        assertTrue(access.skipGate("friends", social.end - 1))
        assertFalse(access.skipGate("messages", social.end))
        assertFalse(access.skipGate("friends", social.end))
        assertFalse(access.skipGate("elsewhere", now))
    }

    @Test
    fun exceptionsAreNarrow() {
        val access =
            Access(
                trip = "maps",
                authentication = Window("Auth", setOf("codes"), now, now + 120000),
                event = social.copy(kind = "Event"),
                project = project,
            )
        assertTrue(access.focusException("maps", now + PassPlan.DAY))
        assertFalse(access.copy(trip = "").focusException("maps", now))
        assertTrue(access.focusException("codes", now))
        assertFalse(access.focusException("codes", now + 120000))
        assertFalse(access.focusException("friends", now))
        assertFalse(access.skipGate("docs", now))
        assertEquals(access, PassPlan.access(PassPlan.encode(access)))
    }

    @Test
    fun invalidWindows() {
        fun slot(a: String, b: String) =
            PassPlan.window("Event", setOf("music"), day, a, b, zone, now)
        assertNull(slot("17:00", "16:59"))
        assertNull(slot("09:00", "10:00"))
        assertNull(slot("11:00", "25:00"))
        assertNull(slot("23:00", "00:30"))
        assertNull(slot("15:00", "15:00"))
        val ongoing = slot("09:30", "10:01")!!
        assertEquals(now + 60000, ongoing.end)
        assertFalse(social.copy(end = now + PassPlan.DAY + 1).active(now))
        assertFalse(social.copy(end = now - 1).active(now))
    }

    @Test
    fun daylightGapRejected() {
        val gap =
            PassPlan.window(
                "Event",
                setOf("a"),
                LocalDate.of(2026, 10, 4),
                "02:30",
                "03:45",
                ZoneId.of("Australia/Sydney"),
                0,
            )
        assertNull(gap)
    }

    @Test
    fun inactiveTimeAndDuplicateTicksDontCount() {
        val m = Meter(now, now + 300000, "mail", "Check messages")
        m.sample(now + 1000, 1000, true)
        m.sample(now + 2000, 1000, false)
        m.sample(now + 3000, 1000, true)
        m.sample(now + 3000, 1000, true)
        m.sample(now + 2000, 1000, true)
        m.purpose = "Reply"
        val row = m.record("Finished")
        assertEquals(2, row.used)
        assertEquals(298, row.unspent)
        assertEquals("Reply", row.purpose)
        assertEquals(300, row.planned)
    }

    @Test
    fun boundedSamplingRespectsStartAndEnd() {
        val m = Meter(now, now + 5000, "docs", "Edit")
        m.sample(now + 500, 1000, true)
        m.sample(now + 1500, 1000, true)
        m.sample(now + 3500, 2000, true)
        m.sample(now + 5500, 2000, true)
        m.sample(now + 5600, 2000, true)
        assertEquals(5, m.record("Time up").used)
        assertEquals(0, m.record("Time up").unspent)
        val stalled = Meter(now, now + 300000, "news", "Read")
        stalled.sample(now + 50000, 50000, true)
        assertEquals(3, stalled.record("Finish").used)
    }

    @Test
    fun quickReturnIsCountedOnce() {
        val state = Recent()
        state.leave("news", now)
        assertFalse(state.opened("other", now + 10))
        assertTrue(state.opened("news", now + 30000))
        assertFalse(state.opened("news", now + 30001))
        state.leave("news", now + 30002)
        assertFalse(state.opened("news", now + 60003))
    }

    @Test
    fun loopNeedsFourRealAlternationsInTheWindow() {
        val r = Recent()
        listOf("A", "A", "B", "A").forEachIndexed { i, k -> r.opened(k, now + i) }
        assertFalse(r.loop("A", now + 5))
        r.opened("B", now + 6)
        assertTrue(r.loop("B", now + 6))
        assertFalse(r.loop("A", now + 6))
        assertFalse(r.loop("B", now + 90001))
        r.opened("C", now + 10)
        assertFalse(r.loop("C", now + 10))
    }

    @Test
    fun privateTaskListsAreBoundedAndIndependent() {
        var config = Config(prompts = mapOf("messages" to Prompt("Why?", "Reading", true)))
        repeat(14) { config = config.defer("messages", "task $it") }
        assertEquals(10, config.later["messages"]!!.size)
        config = config.defer("second", " reply ").defer("second", "reply")
        assertEquals(listOf("reply"), config.later["second"])
        assertFalse(config.remove("second", "reply").later.containsKey("second"))
        assertFalse(config.prompt("second").archived)
        assertEquals(config, PassPlan.config(PassPlan.encode(config)))
    }

    @Test
    fun historyRetainsMostRecentSixty() {
        var report = Report()
        repeat(100) {
            report =
                report.add(Record("site:test", "", it.toLong(), 60, 30, "Finished", "Homework"))
        }
        assertEquals(60, report.history.size)
        assertEquals(40L, report.history.last().start)
        assertEquals(report, PassPlan.report(PassPlan.encode(report)))
        assertEquals(1, report.reopened("app").reopens["app"])
    }

    @Test
    fun bankForecastDoesNotAwardTime() {
        assertEquals(0, PassPlan.forecast(50, 1))
        assertEquals(1, PassPlan.forecast(301, 5))
        assertEquals(360, PassPlan.forecast(360, -1))
    }

    @Test
    fun emptyDataGrantsNothing() {
        assertEquals(Access(), PassPlan.access("broken"))
        assertFalse(PassPlan.config("broken").keepHistory)
        assertEquals(Report(), PassPlan.report("broken"))
    }

    @Test
    fun suspendedTimeHasNoCrossAppOrNextDayCarry() {
        val m = Meter(now, now + 300000, "mail", "Reply")
        val stored = m.pause(now + 32000, "today")!!
        assertEquals(268, stored.resumeSeconds("mail", "today", null))
        assertEquals(85, stored.resumeSeconds("mail", "today", 85))
        assertEquals(0, stored.resumeSeconds("mail", "today", 0))
        assertEquals(0, stored.resumeSeconds("docs", "today", 1000))
        assertEquals(0, stored.resumeSeconds("mail", "tomorrow", 1000))
        assertNull(m.pause(now + 300000, "today"))
        assertNull(m.pause(now - 2, "today"))
    }

    @Test
    fun browserExceptionNeverSilencesWebsite() {
        val web = "site:example.test"
        val browser = "reader"
        val archive = Config(prompts = mapOf(browser to Prompt(archived = true)))
        val trip = Access(trip = browser)
        assertEquals(web, PassPlan.gate(browser, web, now, Access(), archive))
        assertEquals(web, PassPlan.gate(browser, web, now, trip, Config()))
        assertEquals(browser, PassPlan.gate(browser, web, now, Access(), Config()))
        assertNull(PassPlan.gate(browser, null, now, trip, Config()))
        assertNull(PassPlan.gate(null, null, now, Access(), Config()))
    }
}
