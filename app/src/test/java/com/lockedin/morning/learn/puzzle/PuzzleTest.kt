package com.lockedin.morning.learn.puzzle

import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class PuzzleTest {
    @Test
    fun beamsCanReachTheTarget() {
        assertEquals(90.0, Beam.reflect(0.0, 45.0), 1e-9)
        for (n in 1..3) for (seed in 0..60) {
            val l = Beam.make(seed, n)
            assertTrue(Beam.trace(l, Beam.solution(l)).won)
            assertFalse(Beam.trace(l, List(n) { Beam.START }).won)
            val miss = Beam.trace(l, List(n) { (Beam.solution(l)[it] + 40) % 180 })
            assertTrue(miss.points.size >= 2)
        }
    }

    @Test
    fun bridgePhysics() {
        assertNull(Bridge.test(Bridge.deck, 10.0).force)
        val r = Bridge.test(Bridge.example, 10.0)
        // Top middle part from the moment about the middle joint: 20 / 0.9.
        assertEquals(-20 / .9, r.force!![5], 1e-6)
        // Deck part two from the moment about the second top joint: 17.5 / 0.9.
        assertEquals(17.5 / .9, r.force[1], 1e-6)
        for (n in 1..3) {
            val l = Bridge.level(n)
            assertTrue(Bridge.cost(Bridge.example) <= l.budget)
            assertTrue(Bridge.test(Bridge.example, l.load).stands)
        }
        assertFalse(Bridge.test(Bridge.example, 14.0).stands)
        assertFalse(Bridge.allowed(0 to 2))
        assertTrue(Bridge.allowed(0 to 6))
        assertNull(Bridge.test(Bridge.example - (5 to 6), 10.0).force)
    }

    @Test
    fun gearsShowOneAnswer() {
        for (a in listOf(12, 16, 24, 32)) for (b in listOf(12, 16, 24, 32)) {
            assertEquals(4, Gears.Hidden.entries.map { Gears.ratio(a, b, it) }.toSet().size)
        }
        assertEquals(1.0, Gears.ratio(12, 12, Gears.Hidden.ONE), 0.0)
        assertEquals(-2.0, Gears.ratio(12, 12, Gears.Hidden.TWO_STEP), 0.0)
    }

    @Test
    fun chartsCanBeRepaired() {
        for (seed in 0..200) {
            val l = Chart.make(seed)
            val w = Math.round(100 / l.wide).toInt()
            val h = Math.round(100 / l.tall).toInt()
            assertTrue(Chart.solved(l, w, h))
            assertTrue(w in 40..140 && h in 40..140)
            assertFalse(Chart.solved(l, 100, 100))
            l.pairs.forEach { assertEquals(Chart.real(l, it), Chart.measured(l, it, w, h), Chart.real(l, it) * .04) }
        }
    }

    @Test
    fun theFakeRowIsTheWorstRow() {
        for (seed in 0..300) {
            val l = Fake.make(seed)
            val off = l.rows.mapIndexed { i, (_, y) -> abs(y / l.expected[i] - 1) }
            assertEquals(l.fake, off.indices.maxBy { off[it] })
            assertTrue(off.filterIndexed { i, _ -> i != l.fake }.all { it < .03 })
        }
    }

    @Test
    fun roadsHaveAPlanInTheBudget() {
        for (seed in 0..15) {
            val l = Roads.make(seed)
            assertTrue(l.budget >= l.best)
            assertTrue(Roads.survives(l, l.roads.indices.toSet()))
            assertFalse(Roads.survives(l, emptySet()))
        }
        val square = Roads.Level(List(6) { Pt(it.toDouble(), 0.0) }, List(5) { it to it + 1 } + (0 to 5), 0, 0)
        assertTrue(Roads.survives(square, (0..5).toSet()))
        assertEquals((0..4).toSet(), Roads.weak(square, (0..4).toSet()).toSet())
    }

    @Test
    fun courierLegs() {
        assertEquals(90.0, bearing(Pt(0.0, 0.0), Pt(3.0, 0.0)), 1e-9)
        assertEquals(180.0, bearing(Pt(0.0, 3.0), Pt(0.0, 0.0)), 1e-9)
        for (seed in 0..200) {
            val l = Courier.make(seed)
            l.legs.forEach {
                assertEquals(it.metres.toDouble() / l.metres, it.from.to(it.to), 1e-9)
                assertTrue(Courier.near(it.to, it))
            }
            val (turn, far) = Courier.home(l)
            assertTrue(Courier.homeRight(l, turn, Math.round(far).toInt()))
            assertFalse(Courier.homeRight(l, (turn + 90) % 360, Math.round(far).toInt()))
        }
    }

    @Test
    fun sixGoodQuestionsAreEnough() {
        val asks = (1..7).flatMap { listOf(Rescue64.Ask('C', it), Rescue64.Ask('R', it)) }
        for (seed in 0..100) {
            val l = Rescue64.make(seed)
            var left = (0..63).toSet()
            repeat(6) {
                val ask = asks.minBy { a -> abs(left.count { a.yes(l, it) } * 2 - left.size) }
                assertTrue(Rescue64.useful(l, left, ask))
                left = Rescue64.answer(l, left, ask)
            }
            assertEquals(setOf(l.at), left)
            assertFalse(Rescue64.useful(l, left, asks[0]))
        }
    }

    @Test
    fun trenchHasACleanOrder() {
        for (seed in 0..200) {
            val l = Trench.make(seed)
            val gone = mutableSetOf<Int>()
            while (gone.size < l.names.size) {
                val next = l.names.indices.first { it !in gone && Trench.mixed(l, gone, it).isEmpty() }
                gone += next
            }
            assertTrue(Trench.mixed(l, emptySet(), 4).isNotEmpty())
        }
    }

    @Test
    fun habitatNeedsAPlanAndHasOne() {
        for (seed in 0..20) {
            assertEquals("hunger", Habitat.run(seed, List(10) { Habitat.Day(2, false) }).last().end)
            assertEquals("waste", Habitat.run(seed, List(10) { Habitat.Day(4, false) }).last().end)
            val hot = Habitat.heat(seed)
            fun win(days: List<Habitat.Day>): Boolean {
                val s = Habitat.run(seed, days).last()
                if (s.end != null) return s.end == "safe"
                return Habitat.food.any { win(days + Habitat.Day(it, days.size + 1 == hot.last)) }
            }
            assertTrue(win(emptyList()))
        }
        val s = Habitat.run(1, listOf(Habitat.Day(4, false), Habitat.Day(0, false), Habitat.Day(0, false)))
        assertEquals(5 * .343 + 2 * .49 + 2 * .7 + 4, s.last().waste, 1e-9)
    }

    @Test
    fun galaSurvivesTheChange() {
        for (seed in 0..200) {
            val l = Gala.make(seed)
            assertTrue(Gala.plans.any { Gala.works(l, it, true) })
            assertTrue(Gala.plans.any { Gala.works(l, it, false) && !Gala.works(l, it, true) })
        }
    }

    @Test
    fun bargains() {
        assertEquals(24, Bargain.shares.toSet().size)
        for (seed in 0..200) {
            val l = Bargain.make(seed)
            assertEquals(10, Bargain.worth(l.mine, listOf(1, 2, 3)))
            assertEquals(10, Bargain.worth(l.theirs, listOf(1, 2, 3)))
            assertTrue(Bargain.accepts(l, Bargain.best(l), Bargain.ROUNDS))
            for (r in 1..4) assertTrue(Bargain.accepts(l, Bargain.counter(l, r), r))
        }
        assertEquals(listOf(7, 6, 5, 5), (1..4).map(Bargain::floor))
    }

    @Test
    fun machineTestsLeadToOnePart() {
        Machine.plans.forEach { p ->
            p.parts.indices.forEach { bad ->
                val seen = p.parts.indices.associateWith { p.works(it, bad) }
                assertEquals(listOf(bad), p.suspects(seen))
                assertTrue(p.ends.any { !p.works(it, bad) })
            }
        }
        val p = Machine.plans[0]
        assertEquals(listOf(3, 4, 5), p.suspects(mapOf(5 to false, 8 to true)))
    }

    @Test
    fun secretRules() {
        for (seed in 0..100) {
            val l = SecretRule.make(seed)
            assertTrue(l.options.size >= 4 && l.secret in l.options)
            assertEquals(l.options, SecretRule.open(l, listOf(l.start)))
            // Enough tests leave one rule.
            val all = (0..24).flatMap { a -> (0..24).map { b -> listOf(a, b, (a * 7 + b * 5) % 25) } }
            assertEquals(listOf(l.secret), SecretRule.open(l, all))
        }
    }

    @Test
    fun oneWitnessIsWrong() {
        for (seed in 0..300) {
            val l = Witness.make(seed)
            assertEquals(1, l.says.count { !it.fits })
            val at = l.events.associate { it.name.lowercase() to it.minute }
            l.says.forEach { s ->
                val t = s.text.removeSuffix(".").lowercase()
                val true_ =
                    if (" before " in t) t.split(" before ").let { at.getValue(it[0]) < at.getValue(it[1]) }
                    else {
                        val m = Regex("(.+) (\\d+) minutes after (.+)").matchEntire(t)!!.groupValues
                        at.getValue(m[1]) - at.getValue(m[3]) == m[2].toInt()
                    }
                assertEquals(s.text, s.fits, true_)
            }
        }
    }

    @Test
    fun talesHaveOneOrder() {
        for (seed in 0..100) {
            val l = TwoTales.make(seed)
            assertTrue(TwoTales.broken(l, listOf(0, 1, 2, 3, 4)).isEmpty())
            assertTrue(TwoTales.broken(l, l.start).isNotEmpty())
            assertEquals(5, l.lines.size)
            assertEquals(1, l.lines.count { it.first > it.then })
        }
    }

    @Test
    fun notesBecomeACase() {
        val cards = List(9) { "Question $it" to "Answer ${it % 7}" }
        val c = NoteCase.make(cards, 3)!!
        assertEquals(5, c.clues.size)
        assertFalse(c.clues.any { it.second == c.secret })
        assertEquals(6, c.answers.toSet().size)
        assertNull(NoteCase.make(cards.take(5), 3))
    }

    @Test
    fun shopProofFitsTheCause() {
        for (seed in 0..200) {
            val l = Shop.make(seed)
            assertEquals(-l.size, l.rows[l.item].gap)
            assertEquals(if (l.cause == Shop.Cause.SCAN) 0 else -l.size, l.rows.sumOf { it.gap })
            assertEquals(1, l.proof.count { it.any(Char::isDigit) })
            assertTrue(l.rows.all { it.counted >= 0 })
        }
    }

    @Test
    fun votingRules() {
        val (split, middle, clear, circle) = Ballot.elections
        val first = Ballot.Rule(0, false, false)
        val steps = Ballot.Rule(50, false, false)
        assertEquals('C', Ballot.winner(split, first))
        assertEquals('A', Ballot.winner(split, Ballot.Rule(0, true, false)))
        assertEquals('A', Ballot.winner(middle, Ballot.Rule(0, true, false)))
        assertEquals('B', Ballot.duelWinner(middle))
        assertEquals('B', Ballot.winner(clear, steps))
        assertEquals('A', Ballot.winner(clear, first))
        assertNull(Ballot.duelWinner(circle))
        assertEquals('C', Ballot.duelLoser(split))
        // No rule passes every check.
        for (n in 0..100 step 10) for (a in listOf(true, false)) for (b in listOf(true, false))
            assertFalse(Ballot.checks(Ballot.Rule(n, a, b)).all { it.ok })
        assertEquals(3, Ballot.checks(Ballot.Rule(50, false, true)).count { it.ok })
    }

    @Test
    fun writtenCases() {
        ClaimRace.sources.forEach { s ->
            assertEquals(6, s.claims.size)
            ClaimRace.Bin.entries.forEach { b -> assertEquals(s.title, 2, s.claims.count { it.bin == b }) }
        }
        FairDebate.rounds.forEach { r -> assertEquals(1, r.versions.count { it.fair }) }
        assertEquals(Court.errors.indices.toSet(), Court.lines.map { it.error }.toSet())
        for (seed in 0..30) assertEquals(Poster.Role.entries.toSet(), Poster.make(seed).blocks.map { it.role }.toSet())
    }

    @Test
    fun panelStepsAlwaysChangeSomething() {
        for (t in Panel.Tongue.entries) for (seed in 0..100) {
            val now = mutableMapOf("light" to 0, "door" to 0, "volume" to 0)
            val steps = Panel.make(t, seed)
            assertEquals(6, steps.size)
            steps.flatMap { it.acts }.filter { it.what in now }.forEach {
                assertNotEquals(now[it.what], it.level)
                now[it.what] = it.level
            }
        }
    }

    @Test
    fun wordsBuildThePicture() {
        assertEquals(
            "Put the circle in the top row, at the left edge.\nFrom the circle, go 1 step down and 2 steps right. Put the star there.",
            Words.describe(linkedMapOf(0 to 0, 6 to 3)),
        )
        val goal = mapOf(0 to 0, 5 to 1, 6 to 2, 9 to 3)
        assertEquals(4, Words.score(goal, goal))
        assertTrue(Words.moved(goal, goal.mapKeys { it.key + 1 }))
        assertFalse(Words.moved(goal, goal))
    }
}
