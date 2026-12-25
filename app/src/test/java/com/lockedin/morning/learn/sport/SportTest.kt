package com.lockedin.morning.learn.sport

import com.lockedin.morning.learn.sport.Sport.Go
import com.lockedin.morning.learn.sport.Sport.Match
import com.lockedin.morning.learn.sport.Sport.Moment
import org.junit.Assert.*
import org.junit.Test

class SportTest {
    private fun go(good: Boolean, surface: String = "Grass", choice: String = "", id: Long = 0) = Go(1, "Pass", surface, good, choice = choice, id = id)

    @Test
    fun separatesSurfacesAndFindsTheWeakDecision() {
        val all = listOf(go(true), go(false, "Sand"), go(false, choice = "Long ball"), go(false, choice = "Long ball"), go(true, choice = "Short"))
        assertEquals(listOf(Sport.Rate("Grass", 2, 4), Sport.Rate("Sand", 0, 1)), Sport.surfaces(all, "pass"))
        assertEquals("Long ball", Sport.weakChoice(all)!!.name)
        assertNull(Sport.weakChoice(all.take(3)))
        assertTrue(Sport.drill("Long ball").size >= 4)
    }

    @Test
    fun oneBestExampleForEachSkill() {
        val all = listOf(go(true, id = 1), go(true, id = 2))
        val a = Sport.best(all, 1)
        assertEquals(listOf(true, false), a.map { it.best })
        assertEquals(listOf(false, true), Sport.best(a, 2).map { it.best })
        assertTrue(Sport.best(a, 1).none { it.best })
    }

    @Test
    fun countsBallsAfterAMove() {
        val m = Match(1, "x", moments = listOf(Moment(10, "Moved into space", "A"), Moment(14, "Received the ball", "A"), Moment(30, "Moved into space", "A"), Moment(31, "Received the ball", "B"), Moment(60, "Moved into space", "B")))
        assertEquals(1 to 3, Sport.found(m))
        assertEquals(1 to 2, Sport.found(m, "A"))
        assertFalse(Sport.open(m))
        assertTrue(Sport.open(m.copy(moments = m.moments.map { it.copy(ok = true) })))
    }

    @Test
    fun substitutionsKeepTheTimeInEachPlace() {
        var s = Sport.swap(emptyList(), 0, "Ana", "Goal")
        s = Sport.swap(s, 0, "Ben", "Bench")
        s = Sport.swap(s, 100, "Ben", "Goal")
        assertEquals("Bench", Sport.place(s, "Ana"))
        assertEquals(mapOf("Ana" to mapOf("Goal" to 100, "Bench" to 50), "Ben" to mapOf("Bench" to 100, "Goal" to 50)), Sport.minutes(s, 150))
        assertEquals(listOf("Goal", "Bench"), Sport.swap(s, 100, "Ana", "Goal").let { listOf(Sport.place(it, "Ana"), Sport.place(it, "Ben")) })
    }

    @Test
    fun formationsHaveElevenPlayersAndFindableGaps() {
        Sport.SHAPES.forEach { (k, l) ->
            assertEquals(k, 11, l.size)
            val g = Sport.gaps(k, 5)
            assertEquals(3, g.distinct().size)
            g.forEach { assertEquals(it, Sport.hit(k, g, l[it].x.toDouble(), l[it].y.toDouble())) }
        }
        assertNull(Sport.hit("4-4-2", listOf(1), 99.0, 1.0))
    }

    @Test
    fun hipsPointAtTheTarget() {
        repeat(300) { val b = Sport.body(it); assertEquals(b.target, ((b.hips + 75) / 30).coerceIn(0, 4)) }
    }

    @Test
    fun comparesFormats() {
        for (n in 4..16) {
            val (league, cup, groups) = Sport.formats(n, 300)
            assertEquals(n * (n - 1) / 2, league.matches)
            assertEquals(n - 1, cup.matches)
            assertTrue(groups.matches in cup.matches..league.matches + 3)
            assertTrue("$n", league.bestWins > cup.bestWins - 8)
            assertTrue(cup.bestWins in 1..99)
        }
        Sport.CALLS.forEach { assertTrue(it.right in it.options.indices) }
    }
}
