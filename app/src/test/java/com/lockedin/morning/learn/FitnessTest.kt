package com.lockedin.morning.learn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FitnessTest {
    private val D = 0.001

    @Test fun clockFormatsAndParses() {
        assertEquals("1:15", Fit.clock(75.0)); assertEquals("0:00", Fit.clock(-3.0)); assertEquals("1:02:05", Fit.clock(3725.0))
        assertEquals(45 * 60, Fit.parseClock("45")); assertEquals(25 * 60 + 30, Fit.parseClock("25:30")); assertEquals(3600 + 5 * 60 + 30, Fit.parseClock("1:05:30"))
        assertNull(Fit.parseClock("")); assertNull(Fit.parseClock("5:75")); assertNull(Fit.parseClock("a:10")); assertNull(Fit.parseClock("1:2:3:4")); assertNull(Fit.parseClock("1::3"))
    }

    @Test fun repCounter() {
        var c = Reps.Count()
        repeat(5) { c = Reps.tap(c) }
        assertEquals(5, c.current); assertEquals(5, c.total)
        c = Reps.newSet(c); assertEquals(listOf(5), c.sets); assertEquals(0, c.current)
        assertEquals(c, Reps.newSet(c)) // an empty set is not added
        repeat(3) { c = Reps.tap(c) }
        assertEquals(8, c.total); assertEquals(5, c.best)
        c = Reps.undo(c); assertEquals(2, c.current)
        c = Reps.undo(Reps.undo(c)); assertEquals(0, c.current)
        c = Reps.undo(c) // opens the last set again
        assertEquals(Reps.Count(emptyList(), 5), c)
        assertEquals(c.copy(current = 4), Reps.undo(c))
        assertEquals(Reps.Count(), Reps.undo(Reps.Count()))
        var full = Reps.Count()
        repeat(Reps.MAX_SETS + 5) { full = Reps.newSet(Reps.tap(full)) }
        assertEquals(Reps.MAX_SETS, full.sets.size)
    }

    @Test fun oneRepMax() {
        val e = OneRm.estimate(100.0, 5)!!
        assertEquals(116.667, e.epley, D); assertEquals(112.5, e.brzycki, D); assertEquals(114.583, e.average, D)
        val one = OneRm.estimate(80.0, 1)!!
        assertEquals(80.0, one.epley, D); assertEquals(80.0, one.brzycki, D)
        assertEquals(100.0, OneRm.estimate(75.0, 10)!!.epley, D)
        assertEquals(80.0, OneRm.load(100.0, 80), D); assertEquals(50.0, OneRm.load(100.0, 50), D)
        assertNull(OneRm.estimate(0.0, 5)); assertNull(OneRm.estimate(100.0, 0)); assertNull(OneRm.estimate(100.0, 31)); assertNull(OneRm.estimate(-5.0, 3))
        assertNull(OneRm.estimate(Double.NaN, 3))
        assertTrue(OneRm.lessSure(13)); assertFalse(OneRm.lessSure(12))
        assertEquals(OneRm.PERCENTS.sortedDescending(), OneRm.PERCENTS)
        assertEquals(95, OneRm.PERCENTS.first()); assertEquals(50, OneRm.PERCENTS.last())
        // a heavier set of the same reps gives a higher max
        assertTrue(OneRm.estimate(110.0, 8)!!.average > OneRm.estimate(100.0, 8)!!.average)
    }

    @Test fun paceFromTime() {
        val r = Pace.fromTime(10.0, 50 * 60.0)!!
        assertEquals(300.0, r.perKm, D); assertEquals(300 * 1.609344, r.perMile, D); assertEquals(12.0, r.kmh, D); assertEquals(12.0 / 1.609344, r.mph, D)
        assertEquals("5:00", Fit.clock(r.perKm)); assertEquals("8:03", Fit.clock(r.perMile))
        assertNull(Pace.fromTime(0.0, 100.0)); assertNull(Pace.fromTime(5.0, 0.0)); assertNull(Pace.fromPace(-1.0))
    }

    @Test fun paceTimeAndDistance() {
        assertEquals(1500.0, Pace.time(5.0, 300.0)!!, D)
        assertEquals(10.0, Pace.distance(3000.0, 300.0)!!, D)
        assertEquals(5.0 * 1.609344, Pace.toKm(5.0, true), D); assertEquals(5.0, Pace.toKm(5.0, false), D)
        assertNull(Pace.time(0.0, 300.0)); assertNull(Pace.distance(100.0, 0.0))
        assertEquals(listOf(5.0, 10.0, 21.0975, 42.195), Pace.RACES.map { it.km })
        // 5:00 per km: the marathon takes 3:31:00 (rounded)
        assertEquals("3:30:59", Fit.clock(Pace.time(42.195, 300.0)!!))
        assertEquals("1:45:29", Fit.clock(Pace.time(21.0975, 300.0)!!))
    }

    @Test fun evenSplits() {
        val p = Splits.plan(10.0, 3000.0, false)!!
        assertEquals(10, p.splits.size)
        p.splits.forEach { assertEquals(300.0, it.seconds, D) }
        assertEquals(3000.0, p.splits.last().total, D)
        assertEquals(1500.0, p.first, D); assertEquals(1500.0, p.second, D)
    }

    @Test fun partialLastSplit() {
        val p = Splits.plan(5.5, 1650.0, false)!!
        assertEquals(6, p.splits.size)
        assertEquals(150.0, p.splits.last().seconds, D)
        assertEquals(300.0, p.splits.last().perKm, D)
        assertEquals(1650.0, p.splits.sumOf { it.seconds }, D)
        assertEquals("5.5", Splits.label(5.5)); assertEquals("10", Splits.label(10.0))
        assertEquals(22, Splits.plan(21.0975, 6000.0, false)!!.splits.size)
    }

    @Test fun negativeSplitsAreTwoPercentFaster() {
        val p = Splits.plan(10.0, 3000.0, true)!!
        assertEquals(3000.0, p.splits.sumOf { it.seconds }, D)
        assertEquals(3000.0, p.splits.last().total, D)
        val first = p.splits[0].seconds; val last = p.splits[9].seconds
        assertEquals(0.98, last / first, 1e-9)
        assertEquals(first, p.splits[4].seconds, D); assertEquals(last, p.splits[5].seconds, D)
        assertEquals(p.first + p.second, 3000.0, D); assertTrue(p.second < p.first)
        assertEquals(0.98, p.second / p.first, 1e-9)
        // every split is not slower than the one before
        p.splits.zipWithNext().forEach { (a, b) -> assertTrue(b.seconds <= a.seconds + 1e-9) }
    }

    @Test fun negativeSplitWithHalfInsideAKm() {
        val p = Splits.plan(5.0, 1500.0, true)!!
        assertEquals(1500.0, p.splits.sumOf { it.seconds }, D)
        assertEquals(0.98, p.second / p.first, 1e-9)
        assertEquals(1500.0, p.splits.last().total, D)
        // the 3rd km holds the half way point, so it is between the fast and the slow pace
        val mid = p.splits[2].seconds
        assertTrue(mid < p.splits[0].seconds && mid > p.splits[4].seconds)
    }

    @Test fun splitsRejectBadInput() {
        assertNull(Splits.plan(0.0, 100.0, false)); assertNull(Splits.plan(10.0, 0.0, false)); assertNull(Splits.plan(500.0, 100.0, true))
        assertNull(Splits.plan(10.0, Double.NaN, false))
    }

    @Test fun heartZonesFromAge() {
        val z = HeartZones.zones(30)!!
        assertEquals(5, z.size)
        assertEquals(190, HeartZones.maxRate(30))
        assertEquals(listOf(95 to 114, 114 to 133, 133 to 152, 152 to 171, 171 to 190), z.map { it.low to it.high })
        assertEquals(listOf(50, 60, 70, 80, 90), z.map { it.fromPct }); assertEquals(listOf(60, 70, 80, 90, 100), z.map { it.toPct })
        assertEquals((1..5).toList(), z.map { it.number })
        z.forEach { assertTrue(it.low < it.high) }
        z.zipWithNext().forEach { (a, b) -> assertEquals(a.high, b.low) }
        assertEquals(5, HeartZones.NAMES.size); assertEquals(5, HeartZones.MEANS.size)
    }

    @Test fun karvonenZones() {
        val z = HeartZones.zones(30, 60)!!
        assertEquals(listOf(125 to 138, 138 to 151, 151 to 164, 164 to 177, 177 to 190), z.map { it.low to it.high })
        assertEquals(190, z.last().high)
        assertNull(HeartZones.zones(30, 20)); assertNull(HeartZones.zones(30, 150)); assertNull(HeartZones.zones(5)); assertNull(HeartZones.zones(120))
        assertNotNull(HeartZones.zones(100)); assertNotNull(HeartZones.zones(10))
    }

    @Test fun stepsAndDistance() {
        assertEquals(0.415 * 1.8, StepsMath.stepLengthM(180.0)!!, 1e-9)
        assertEquals(0.7055, StepsMath.stepLengthM(170.0)!!, 1e-9)
        assertNull(StepsMath.stepLengthM(50.0)); assertNull(StepsMath.stepLengthM(300.0)); assertNull(StepsMath.stepLengthM(Double.NaN))
        val len = StepsMath.stepLengthM(170.0)!!
        assertEquals(7055.0, StepsMath.distanceM(10_000.0, len), 1e-6)
        assertEquals(10_000.0, StepsMath.steps(7055.0, len), 1e-6)
        assertEquals(5000.0, StepsMath.metres(5.0, false), D); assertEquals(1609.344, StepsMath.metres(1.0, true), D)
        assertEquals(170.18, 67 * StepsMath.CM_PER_INCH, D)
    }

    @Test fun stepGoalPerHour() {
        assertEquals(500, StepsMath.perHour(8000, 16)); assertEquals(667, StepsMath.perHour(10_000, 15))
        assertEquals(1, StepsMath.perHour(1, 16))
        assertNull(StepsMath.perHour(0, 16)); assertNull(StepsMath.perHour(8000, 2)); assertNull(StepsMath.perHour(8000, 30))
        assertEquals(56_000, StepsMath.perWeek(8000)); assertEquals(8000, StepsMath.perDay(56_000)); assertEquals(1429, StepsMath.perDay(10_000))
    }

    @Test fun plankBest() {
        assertTrue(Plank.isBest(31, 30)); assertFalse(Plank.isBest(30, 30)); assertFalse(Plank.isBest(0, 0)); assertTrue(Plank.isBest(1, 0))
    }

    private val day = 20_000L

    @Test fun workoutRoundTrip() {
        val list = listOf(
            WorkoutLog.make(day, "Squat", 3, 10, 60.0)!!,
            WorkoutLog.make(day, "Push-up", 4, 15, 0.0)!!,
            WorkoutLog.make(day + 1, "Row | cable", 3, 12, 42.5)!!,
        )
        val text = WorkoutLog.write(list)
        assertEquals(list, WorkoutLog.read(text))
        assertEquals(3, text.lines().size)
        assertEquals("20000|3|10|60|Squat", text.lines()[0])
        assertEquals("Row | cable", WorkoutLog.read(text)[2].name)
        assertEquals(emptyList<WorkoutLog.Entry>(), WorkoutLog.read(""))
    }

    @Test fun workoutSkipsBadLines() {
        val text = "junk\n20000|3|10|60|Squat\nx|3|10|60|A\n20000|0|10|60|NoSets\n20000|3|10|-5|Neg\n20000|3|10|60|   \n20000|3|10"
        assertEquals(listOf(WorkoutLog.Entry(20000, "Squat", 3, 10, 60.0)), WorkoutLog.read(text))
        assertNull(WorkoutLog.make(day, "", 3, 3, 1.0)); assertNull(WorkoutLog.make(day, "A", 100, 3, 1.0)); assertNull(WorkoutLog.make(day, "A", 3, 0, 1.0))
        assertNull(WorkoutLog.make(day, "A", 3, 3, Double.NaN))
        assertEquals("a b", WorkoutLog.make(day, "a\nb", 1, 1, 0.0)!!.name)
        assertEquals(WorkoutLog.MAX_NAME, WorkoutLog.make(day, "x".repeat(100), 1, 1, 0.0)!!.name.length)
    }

    @Test fun workoutKeepsTheNewest200() {
        var list = emptyList<WorkoutLog.Entry>()
        for (i in 1..250) list = WorkoutLog.add(list, WorkoutLog.make(day, "Ex $i", 1, 1, 0.0)!!)
        assertEquals(200, list.size)
        assertEquals("Ex 51", list.first().name); assertEquals("Ex 250", list.last().name)
        val back = WorkoutLog.read(WorkoutLog.write(list))
        assertEquals(200, back.size); assertEquals(list, back)
        // a saved text with too many lines is cut as well
        val long = (1..230).joinToString("\n") { "$day|1|1|0|E$it" }
        assertEquals(200, WorkoutLog.read(long).size); assertEquals("E31", WorkoutLog.read(long).first().name)
        assertEquals(200, WorkoutLog.write(List(230) { list[0] }).lines().size)
    }

    @Test fun workoutLastDays() {
        val list = listOf(
            WorkoutLog.make(day, "A", 3, 10, 0.0)!!, WorkoutLog.make(day, "B", 2, 10, 0.0)!!,
            WorkoutLog.make(day - 3, "C", 5, 5, 0.0)!!, WorkoutLog.make(day - 14, "Old", 1, 1, 0.0)!!,
        )
        val d = WorkoutLog.lastDays(list, day)
        assertEquals(14, d.size); assertEquals(day, d[0].day); assertEquals(day - 13, d[13].day)
        assertEquals(WorkoutLog.DayCount(day, 2, 5), d[0])
        assertEquals(WorkoutLog.DayCount(day - 3, 1, 5), d[3])
        assertEquals(12, d.count { it.exercises == 0 })
        assertEquals(2, WorkoutLog.onDay(list, day).size)
    }

    @Test fun circuitScheduleWithDefaults() {
        val p = CircuitPlan.build(40, 20, 3, emptyList())
        // get ready, then 3 rounds x 8 exercises of work, and a rest after each work except the last
        assertEquals(1 + 24 + 23, p.size)
        assertEquals(CircuitPlan.Kind.Ready, p[0].kind); assertEquals(CircuitPlan.READY, p[0].seconds)
        assertEquals(CircuitPlan.DEFAULT[0], p[0].next)
        assertEquals(CircuitPlan.Kind.Work, p[1].kind); assertEquals("Jumping jacks", p[1].name); assertEquals("Squats", p[1].next)
        assertEquals(CircuitPlan.Kind.Rest, p[2].kind); assertEquals("Squats", p[2].next)
        assertEquals(24 * 40 + 23 * 20 + 5, CircuitPlan.totalSeconds(p))
        assertEquals(CircuitPlan.Kind.Work, p.last().kind); assertNull(p.last().next); assertEquals("High knees", p.last().name)
        assertEquals(3, p.last().round); assertEquals(7, p.last().exercise)
        assertEquals(24, p.count { it.kind == CircuitPlan.Kind.Work })
        // the next exercise after the last one of a round is the first of the next round
        val lastOfRound1 = p.first { it.kind == CircuitPlan.Kind.Work && it.round == 1 && it.exercise == 7 }
        assertEquals("Jumping jacks", lastOfRound1.next)
        assertEquals(8, CircuitPlan.DEFAULT.size); assertEquals(8, CircuitPlan.DEFAULT.toSet().size)
    }

    @Test fun circuitWithOwnNamesAndNoRest() {
        val p = CircuitPlan.build(30, 0, 2, listOf("  Burpees ", "", "Squats"))
        assertEquals(1 + 4, p.size)
        assertEquals(listOf("Get ready", "Burpees", "Squats", "Burpees", "Squats"), p.map { it.name })
        assertTrue(p.none { it.kind == CircuitPlan.Kind.Rest })
        val one = CircuitPlan.build(20, 10, 1, listOf("Solo"))
        assertEquals(listOf(CircuitPlan.Kind.Ready, CircuitPlan.Kind.Work), one.map { it.kind })
        assertEquals(CircuitPlan.DEFAULT, CircuitPlan.names(listOf(" ", "")))
        assertEquals(CircuitPlan.MAX_NAMES, CircuitPlan.names(List(50) { "E$it" }).size)
    }

    @Test fun circuitRejectsBadSettings() {
        assertTrue(CircuitPlan.build(0, 10, 3, emptyList()).isEmpty())
        assertTrue(CircuitPlan.build(30, -1, 3, emptyList()).isEmpty())
        assertTrue(CircuitPlan.build(30, 10, 0, emptyList()).isEmpty())
        assertTrue(CircuitPlan.build(30, 10, 21, emptyList()).isEmpty())
    }

    @Test fun circuitFindsThePhaseAtATime() {
        val p = CircuitPlan.build(10, 5, 1, listOf("A", "B"))
        // ready 5 s, work A 10 s, rest 5 s, work B 10 s = 30 s
        assertEquals(CircuitPlan.Pos(0, 5000), CircuitPlan.at(p, 0))
        assertEquals(CircuitPlan.Pos(0, 1), CircuitPlan.at(p, 4999))
        assertEquals(CircuitPlan.Pos(1, 10_000), CircuitPlan.at(p, 5000))
        assertEquals(CircuitPlan.Pos(2, 5000), CircuitPlan.at(p, 15_000))
        assertEquals(CircuitPlan.Pos(3, 1000), CircuitPlan.at(p, 29_000))
        assertNull(CircuitPlan.at(p, 30_000)); assertNull(CircuitPlan.at(emptyList(), 0))
        assertEquals(30, CircuitPlan.totalSeconds(p))
    }

    @Test fun stretchesAreComplete() {
        assertEquals(12, Stretches.ALL.size)
        assertEquals(12, Stretches.ALL.map { it.name }.toSet().size)
        Stretches.ALL.forEach { s ->
            assertTrue(s.name, s.how.length in 30..160)
            assertTrue(s.name, s.how.endsWith("."))
            for (pose in listOf(s.a, s.b)) pose.all.forEach { q -> assertTrue("${s.name} $q", q.x in 0f..1f && q.y in 0f..1f) }
            assertTrue("${s.name} has no movement", s.a.all != s.b.all)
        }
        val names = Stretches.ALL.map { it.name.lowercase() }
        for (w in listOf("neck", "shoulder", "chest", "triceps", "back", "hip", "hamstring", "quad", "calf")) assertTrue(w, names.any { w in it })
    }

    @Test fun stretchStepsDoBothSides() {
        val s = Stretches.steps()
        assertEquals(Stretches.ALL.size + Stretches.ALL.count { it.sided }, s.size)
        assertEquals(s.size * Stretches.HOLD, Stretches.totalSeconds())
        assertEquals((0 until 12).toList(), s.map { it.index }.distinct())
        for (i in Stretches.ALL.indices) {
            val sides = s.filter { it.index == i }.map { it.side }
            assertEquals(if (Stretches.ALL[i].sided) listOf(1, 2) else listOf(0), sides)
        }
        // steps keep the order of the stretches
        assertEquals(s.map { it.index }.sorted(), s.map { it.index })
    }

    @Test fun mirrorTurnsAPoseAround() {
        for (s in Stretches.ALL) {
            val m = Stretches.mirror(s.b)
            Stretches.mirror(m).all.zip(s.b.all).forEach { (x, y) -> assertEquals(y.x, x.x, 1e-6f); assertEquals(y.y, x.y, 1e-6f) }
            assertEquals(1f - s.b.head.x, m.head.x, 1e-6f)
            assertEquals(1f - s.b.lHand.x, m.rHand.x, 1e-6f)
            assertEquals(s.b.lHand.y, m.rHand.y, 1e-6f)
        }
    }
}
