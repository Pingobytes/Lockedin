package com.lockedin.morning.learn.puzzle

import kotlin.math.*
import kotlin.random.Random

/** Roads that must still reach every town after any one road closes. */
internal object Roads {
    val names = listOf("Depot", "Ash", "Birch", "Cedar", "Elm", "Fir")

    class Level(val towns: List<Pt>, val roads: List<Pair<Int, Int>>, val best: Int, val budget: Int) {
        fun price(i: Int) = roads[i].let { (a, b) -> towns[a].to(towns[b]).roundToInt() }

        fun cost(picked: Set<Int>) = picked.sumOf(::price)
    }

    /** Towns that a van from the depot can reach. */
    fun reach(l: Level, picked: Set<Int>): Set<Int> {
        val seen = mutableSetOf(0)
        var grew = true
        while (grew) {
            grew = false
            for (i in picked) {
                val (a, b) = l.roads[i]
                if ((a in seen) != (b in seen)) {
                    seen += a
                    seen += b
                    grew = true
                }
            }
        }
        return seen
    }

    /** Roads that cut off a town when they close. */
    fun weak(l: Level, picked: Set<Int>) =
        picked.filter { reach(l, picked - it).size < l.towns.size }

    fun survives(l: Level, picked: Set<Int>) =
        reach(l, picked).size == l.towns.size && weak(l, picked).isEmpty()

    fun make(seed: Int): Level {
        val r = Random(seed)
        while (true) {
            val t = List(names.size) { Pt(r.nextInt(10, 91).toDouble(), r.nextInt(12, 91).toDouble()) }
            if (t.indices.any { i -> (0 until i).any { t[i].to(t[it]) < 26 } }) continue
            val roads =
                t.indices
                    .flatMap { i ->
                        (t.indices - i).sortedBy { t[i].to(t[it]) }.take(3).map { min(i, it) to max(i, it) }
                    }
                    .distinct()
            val rough = Level(t, roads, 0, 0)
            var best = Int.MAX_VALUE
            for (mask in 1 until (1 shl roads.size)) {
                if (Integer.bitCount(mask) < t.size) continue
                val picked = roads.indices.filterTo(mutableSetOf()) { mask shr it and 1 == 1 }
                val cost = rough.cost(picked)
                if (cost < best && survives(rough, picked)) best = cost
            }
            if (best < Int.MAX_VALUE) return Level(t, roads, best, (best * 1.12).roundToInt())
        }
    }
}

/** Follow bearings and distances on a grid map. */
internal object Courier {
    const val SIDE = 10

    class Leg(val bearing: Int, val metres: Int, val from: Pt, val to: Pt)

    class Level(val metres: Int, val start: Pt, val legs: List<Leg>) {
        val end
            get() = legs.last().to
    }

    fun move(p: Pt, bearing: Int, squares: Double) =
        Pt(
            p.x + squares * sin(Math.toRadians(bearing.toDouble())),
            p.y + squares * cos(Math.toRadians(bearing.toDouble())),
        )

    fun make(seed: Int): Level {
        val r = Random(seed)
        val scale = listOf(100, 200, 250, 500).random(r)
        while (true) {
            val start = Pt(r.nextInt(2, 9).toDouble(), r.nextInt(2, 9).toDouble())
            var at = start
            val legs =
                List(3) {
                    val turn = r.nextInt(72) * 5
                    val metres = r.nextInt(5, 13) * scale / 2
                    val next = move(at, turn, metres.toDouble() / scale)
                    Leg(turn, metres, at, next).also { at = next }
                }
            if (legs.any { it.to.x !in .5..9.5 || it.to.y !in .5..9.5 }) continue
            if (at.to(start) < 2) continue
            return Level(scale, start, legs)
        }
    }

    fun near(tap: Pt, leg: Leg) = tap.to(leg.to) <= .6

    fun home(l: Level) = bearing(l.end, l.start).roundToInt() % 360 to (l.end.to(l.start) * l.metres)

    fun homeRight(l: Level, turn: Int, metres: Int): Boolean {
        val (a, d) = home(l)
        val off = abs(a - turn) % 360
        return min(off, 360 - off) <= 6 && abs(metres - d) <= d * .1
    }
}

/** Find a lost person with yes or no questions. */
internal object Rescue64 {
    const val SIDE = 8
    val lands = listOf("forest", "sand", "rock", "marsh")

    class Level(val land: List<Int>, val at: Int)

    data class Ask(val kind: Char, val n: Int) {
        fun text() =
            when (kind) {
                'C' -> "West of line $n?"
                'R' -> "North of line $n?"
                else -> "In the ${lands[n]}?"
            }

        fun yes(l: Level, cell: Int) =
            when (kind) {
                'C' -> cell % SIDE < n
                'R' -> cell / SIDE < n
                else -> l.land[cell] == n
            }
    }

    fun make(seed: Int): Level {
        val r = Random(seed)
        val seeds = List(10) { Triple(r.nextInt(SIDE), r.nextInt(SIDE), it % lands.size) }
        val land =
            List(SIDE * SIDE) { c ->
                seeds.minBy { (x, y, _) -> hypot(x - c % SIDE + .1, y - c / SIDE + .2) }.third
            }
        return Level(land, r.nextInt(SIDE * SIDE))
    }

    fun useful(l: Level, left: Set<Int>, ask: Ask) = left.count { ask.yes(l, it) } in 1 until left.size

    fun answer(l: Level, left: Set<Int>, ask: Ask): Set<Int> {
        val yes = ask.yes(l, l.at)
        return left.filterTo(mutableSetOf()) { ask.yes(l, it) == yes }
    }
}

/** Remove the newest layer first. A pit is newer than every layer that it cuts. */
internal object Trench {
    val layers = listOf("Topsoil", "Grey silt", "Burnt clay", "Brown loam", "Gravel")
    private val finds =
        listOf("a bottle top", "a clay pipe", "roof nails", "a bone comb", "a flint blade", "a glass bead", "a bronze pin")

    class Pit(val name: String, val top: Int, val bottom: Int)

    class Level(val pits: List<Pit>, val finds: List<String>) {
        val names = layers + pits.map { it.name }

        /** Items that must go before [item]. */
        fun above(item: Int): Set<Int> =
            if (item < layers.size)
                (0 until item).toSet() +
                    pits.indices.filter { item in pits[it].top..pits[it].bottom }.map { it + layers.size }
            else (0 until pits[item - layers.size].top).toSet()
    }

    fun make(seed: Int): Level {
        val r = Random(seed)
        val pits =
            listOf("Pit A", "Pit B").map {
                val top = r.nextInt(0, 3)
                Pit(it, top, r.nextInt(top + 1, layers.size))
            }
        return Level(pits, finds.shuffled(r).take(layers.size + pits.size))
    }

    /** Items whose finds get mixed when [item] goes now. Empty is a clean removal. */
    fun mixed(l: Level, gone: Set<Int>, item: Int) = l.above(item) - gone
}

/** Ten days with a fish tank. Waste comes two days after the food. */
internal object Habitat {
    const val DAYS = 10
    const val LIMIT = 10.0
    val food = listOf(0, 2, 4)

    data class Day(val food: Int, val fresh: Boolean)

    class State(val day: Int, val energy: Int, val waste: Double, val from: Map<Int, Double>, val end: String?)

    fun heat(seed: Int) = Random(seed).nextInt(3, 6).let { it..it + 2 }

    fun run(seed: Int, days: List<Day>): List<State> {
        val hot = heat(seed)
        var energy = 6
        // Which day's food made the waste that is in the water now. Day 0 is before the game.
        var from = mapOf(0 to 5.0)
        val out = mutableListOf(State(0, energy, 5.0, from, null))
        for ((i, d) in days.withIndex()) {
            val day = i + 1
            energy += d.food - if (day in hot) 5 else 2
            val source = day - 2
            val add = if (source >= 1) days[source - 1].food else 2
            from = from.mapValues { it.value * .7 * if (d.fresh) .5 else 1.0 }
            from = from + (max(source, 0) to (from[max(source, 0)] ?: 0.0) + add)
            val waste = from.values.sum()
            val end =
                when {
                    energy <= 0 -> "hunger"
                    waste > LIMIT -> "waste"
                    day == DAYS -> "safe"
                    else -> null
                }
            out += State(day, energy, waste, from, end)
            if (end != null) break
        }
        return out
    }

    /** The day that added most of the waste. */
    fun cause(s: State) = s.from.maxBy { it.value }.key
}

/** An event with four choices. Then one choice is no longer possible. */
internal object Gala {
    class Option(val name: String, val cost: Int, val guests: Int, val hours: Int)

    val parts = listOf("Place", "Time", "Food", "Invitation")
    val options =
        listOf(
            listOf(Option("Library room", 60, 20, 1), Option("School hall", 180, 45, 3), Option("Park tent", 240, 60, 6)),
            listOf(Option("Friday evening", 40, 25, 1), Option("Saturday noon", 60, 35, 2), Option("Monday morning", 0, 5, 0)),
            listOf(Option("Tea and biscuits", 40, 5, 1), Option("Shared dishes", 20, 12, 3), Option("Food van", 150, 25, 1)),
            listOf(Option("One poster", 5, 5, 1), Option("Letters by hand", 25, 20, 5), Option("Class messages", 0, 14, 2)),
        )

    class Level(val budget: Int, val guests: Int, val hours: Int, val lost: Pair<Int, Int>)

    val plans = List(81) { n -> listOf(n % 3, n / 3 % 3, n / 9 % 3, n / 27) }

    fun total(plan: List<Int>) = plan.mapIndexed { i, o -> options[i][o] }.let { all ->
        Triple(all.sumOf { it.cost }, all.sumOf { it.guests }, all.sumOf { it.hours })
    }

    fun works(l: Level, plan: List<Int>, changed: Boolean): Boolean {
        val (cost, guests, hours) = total(plan)
        return cost <= l.budget && guests >= l.guests && hours <= l.hours && !(changed && plan[l.lost.first] == l.lost.second)
    }

    fun make(seed: Int): Level {
        val r = Random(seed)
        while (true) {
            val (cost, guests, hours) = total(plans.random(r))
            if (guests < 70) continue
            val part = r.nextInt(4)
            val l = Level(cost + r.nextInt(5, 25), guests - r.nextInt(1, 8), hours + r.nextInt(0, 2), part to r.nextInt(3))
            val good = plans.filter { works(l, it, false) }
            val after = good.filter { works(l, it, true) }
            // The change must hurt some good plans and leave at least one.
            if (after.isEmpty() || after.size == good.size || good.size > 12) continue
            return l
        }
    }
}

/** Share things with a person whose wishes you cannot see. */
internal object Bargain {
    val things = listOf("desk" to 1, "shelves" to 2, "plants" to 3)
    const val ROUNDS = 4

    class Level(val mine: List<Int>, val theirs: List<Int>)

    val shares = List(24) { listOf(it % 2, it / 2 % 3, it / 6) }

    fun worth(values: List<Int>, share: List<Int>) = values.zip(share).sumOf { (v, n) -> v * n }

    fun rest(share: List<Int>) = things.mapIndexed { i, t -> t.second - share[i] }

    /** The lowest value that the other person takes in this round (from 1). */
    fun floor(round: Int) = maxOf(5, 8 - round)

    fun accepts(l: Level, mine: List<Int>, round: Int) = worth(l.theirs, rest(mine)) >= floor(round)

    /** Their offer: what you would get. They keep what they need and give you the most things. */
    fun counter(l: Level, round: Int): List<Int> =
        shares
            .filter { accepts(l, it, round) }
            .maxWith(compareBy({ it.sum() }, { worth(l.theirs, rest(it)) }))

    /** The best share for you that they take in the last round. */
    fun best(l: Level) = shares.filter { accepts(l, it, ROUNDS) }.maxBy { worth(l.mine, it) }

    private val wishes =
        (0..10).flatMap { a -> (0..5).flatMap { b -> (0..3).map { c -> listOf(a, b, c) } } }
            .filter { worth(it, listOf(1, 2, 3)) == 10 && it.count { v -> v == 0 } <= 1 }

    /** The kind of thing that matters most in total. */
    fun top(values: List<Int>) = values.indices.maxBy { values[it] * things[it].second }

    fun make(seed: Int): Level {
        val r = Random(seed)
        while (true) {
            val l = Level(wishes.random(r), wishes.random(r))
            val sums = l.theirs.mapIndexed { i, v -> v * things[i].second }.sortedDescending()
            if (top(l.mine) != top(l.theirs) && sums[0] > sums[1] && worth(l.mine, best(l)) >= 7) return l
        }
    }
}
