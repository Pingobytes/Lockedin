package com.lockedin.morning.learn.puzzle

import kotlin.math.*
import kotlin.random.Random

/** A point on a puzzle board. y points up (north). */
internal data class Pt(val x: Double, val y: Double) {
    fun to(o: Pt) = hypot(x - o.x, y - o.y)
}

/** Compass bearing from [a] to [b]: 0 is north, 90 is east. */
internal fun bearing(a: Pt, b: Pt) = (Math.toDegrees(atan2(b.x - a.x, b.y - a.y)) + 360) % 360

/** Turn mirrors so that a beam reaches the target. Angles are anticlockwise from the x axis. */
internal object Beam {
    const val HIT = 5.0
    const val START = 90

    class Level(val source: Pt, val aim: Double, val mirrors: List<Pt>, val target: Pt)

    class Trace(val points: List<Pt>, val hit: List<Int>, val won: Boolean)

    private fun turn(d: Double) = ((d % 360) + 360) % 360

    private fun angle(a: Pt, b: Pt) = turn(Math.toDegrees(atan2(b.y - a.y, b.x - a.x)))

    fun reflect(dir: Double, mirror: Double) = turn(2 * mirror - dir)

    fun trace(l: Level, angles: List<Int>): Trace {
        var at = l.source
        var dir = l.aim
        var last = -1
        val points = mutableListOf(at)
        val hit = mutableListOf<Int>()
        val things = l.mirrors + l.target
        repeat(12) {
            val c = cos(Math.toRadians(dir))
            val s = sin(Math.toRadians(dir))
            fun along(p: Pt) = (p.x - at.x) * c + (p.y - at.y) * s
            val next =
                things.indices
                    .filter { i ->
                        val p = things[i]
                        i != last &&
                            along(p) > .01 &&
                            abs((p.x - at.x) * s - (p.y - at.y) * c) <= HIT
                    }
                    .minByOrNull { along(things[it]) }
            if (next == null) {
                points += edge(at, c, s)
                return Trace(points, hit, false)
            }
            at = things[next]
            points += at
            if (next == l.mirrors.size) return Trace(points, hit, true)
            hit += next
            last = next
            dir = reflect(dir, angles[next].toDouble())
        }
        return Trace(points, hit, false)
    }

    private fun edge(p: Pt, c: Double, s: Double): Pt {
        val tx = if (c > 1e-9) (100 - p.x) / c else if (c < -1e-9) -p.x / c else 1e9
        val ty = if (s > 1e-9) (100 - p.y) / s else if (s < -1e-9) -p.y / s else 1e9
        val t = min(tx, ty)
        return Pt(p.x + c * t, p.y + s * t)
    }

    fun solution(l: Level): List<Int> {
        val path = listOf(l.source) + l.mirrors + l.target
        return l.mirrors.indices.map { i ->
            val a = angle(path[i], path[i + 1])
            val b = angle(path[i + 1], path[i + 2])
            ((a + b) / 2).roundToInt() % 180
        }
    }

    fun make(seed: Int, count: Int): Level {
        val r = Random(seed)
        while (true) {
            fun spot() = Pt(r.nextInt(12, 89).toDouble(), r.nextInt(12, 89).toDouble())
            val path = listOf(Pt(4.0, r.nextInt(15, 86).toDouble())) + List(count + 1) { spot() }
            if (path.indices.any { i -> (0 until i).any { path[i].to(path[it]) < 26 } }) continue
            val level = Level(path[0], angle(path[0], path[1]), path.subList(1, count + 1), path.last())
            val soft =
                (1..count).any {
                    val d = abs(angle(path[it - 1], path[it]) - angle(path[it], path[it + 1]))
                    min(d, 360 - d) !in 30.0..150.0
                }
            if (soft) continue
            val right = trace(level, solution(level))
            if (!right.won || right.hit != (0 until count).toList()) continue
            if (trace(level, List(count) { START }).won) continue
            return level
        }
    }
}

/** A flat pin-jointed bridge. The deck is there; the learner adds the frame above it. */
internal object Bridge {
    val joints =
        List(5) { Pt(it.toDouble(), 0.0) } + List(4) { Pt(it + .5, .9) }
    val deck = List(4) { it to it + 1 }
    const val HOLD = 24.0

    class Level(val load: Double, val budget: Double)

    /** [force]: positive is a pull, negative is a push. Null when the frame can fold. */
    class Result(val force: List<Double>?, val broken: List<Int>) {
        val stands
            get() = force != null && broken.isEmpty()
    }

    val example = deck + listOf(5 to 6, 6 to 7, 7 to 8) + List(4) { listOf(it to it + 5, it + 1 to it + 5) }.flatten()

    fun length(m: Pair<Int, Int>) = joints[m.first].to(joints[m.second])

    fun cost(ms: Collection<Pair<Int, Int>>) = ms.sumOf(::length)

    fun level(n: Int) =
        when (n) {
            1 -> Level(8.0, cost(example) * 1.2)
            2 -> Level(10.0, cost(example) * 1.12)
            else -> Level(10.0, cost(example) * 1.03)
        }

    /** A long part bends out sideways when you push it, so it holds less. */
    fun pushLimit(m: Pair<Int, Int>) = HOLD / max(1.0, length(m).pow(2))

    fun allowed(m: Pair<Int, Int>): Boolean {
        val a = joints[m.first]
        val b = joints[m.second]
        return m.first != m.second &&
            joints.indices.none { i ->
                val p = joints[i]
                i != m.first && i != m.second && abs(a.to(p) + p.to(b) - a.to(b)) < 1e-6
            }
    }

    fun test(members: List<Pair<Int, Int>>, load: Double): Result {
        val used = members.flatMap { listOf(it.first, it.second) }.toSortedSet().toList()
        // Left end: fixed. Right end: can roll sideways.
        val free = used.flatMap { listOf(it * 2, it * 2 + 1) } - setOf(0, 1, 9)
        val at = free.withIndex().associate { it.value to it.index }
        val n = free.size
        val a = Array(n) { DoubleArray(n + 1) }
        fun row(m: Pair<Int, Int>): Pair<IntArray, DoubleArray> {
            val p = joints[m.first]
            val q = joints[m.second]
            val c = (q.x - p.x) / length(m)
            val s = (q.y - p.y) / length(m)
            return intArrayOf(m.first * 2, m.first * 2 + 1, m.second * 2, m.second * 2 + 1) to
                doubleArrayOf(-c, -s, c, s)
        }
        for (m in members) {
            val (ids, v) = row(m)
            for (i in 0..3) for (j in 0..3) {
                val x = at[ids[i]] ?: continue
                val y = at[ids[j]] ?: continue
                a[x][y] += v[i] * v[j] / length(m)
            }
        }
        for (j in 1..3) at[j * 2 + 1]?.let { a[it][n] = -load }
        for (c in 0 until n) {
            val best = (c until n).maxBy { abs(a[it][c]) }
            if (abs(a[best][c]) < 1e-8) return Result(null, emptyList())
            val t = a[c]
            a[c] = a[best]
            a[best] = t
            for (i in 0 until n) if (i != c) {
                val f = a[i][c] / a[c][c]
                if (f != 0.0) for (k in c..n) a[i][k] -= f * a[c][k]
            }
        }
        val move = DoubleArray(n) { a[it][n] / a[it][it] }
        val force =
            members.map { m ->
                val (ids, v) = row(m)
                (0..3).sumOf { i -> (at[ids[i]]?.let { move[it] } ?: 0.0) * v[i] } / length(m)
            }
        return Result(
            force,
            force.indices.filter { force[it] > HOLD || -force[it] > pushLimit(members[it]) },
        )
    }
}

/** Two visible gears and a covered middle. The motion shows which train is under the cover. */
internal object Gears {
    enum class Hidden(val label: String, val wheels: Int, val step: Int) {
        ONE("One plain gear", 1, 1),
        TWO("Two plain gears", 2, 1),
        STEP("One stepped gear (×2)", 1, 2),
        TWO_STEP("Two gears, one stepped (×2)", 2, 2),
    }

    class Level(val left: Int, val right: Int, val hidden: Hidden)

    fun make(seed: Int): Level {
        val r = Random(seed)
        val teeth = listOf(12, 16, 24, 32)
        return Level(teeth.random(r), teeth.random(r), Hidden.entries.random(r))
    }

    /** Turns of the right wheel for one turn of the left wheel. Minus is the opposite direction. */
    fun ratio(left: Int, right: Int, h: Hidden) =
        (if (h.wheels % 2 == 1) 1 else -1) * h.step * left.toDouble() / right
}

/** A map that stretches the land. Two scales bring the distances back. */
internal object Chart {
    class Level(
        val latitude: Int,
        val tall: Double,
        val places: List<Pair<String, Pt>>,
        val pairs: List<Pair<Int, Int>>,
    ) {
        val wide = 1 / cos(Math.toRadians(latitude.toDouble()))
    }

    fun make(seed: Int): Level {
        val r = Random(seed)
        val names = listOf("Harbour", "Lighthouse", "Mill", "Tower")
        while (true) {
            val spots = List(4) { Pt(r.nextInt(-40, 41).toDouble(), r.nextInt(-40, 41).toDouble()) }
            if (spots.indices.any { i -> (0 until i).any { spots[i].to(spots[it]) < 28 } }) continue
            val flat = (1..3).minByOrNull { abs(spots[it].y - spots[0].y) / spots[it].to(spots[0]) }!!
            val steep = (1..3).minByOrNull { abs(spots[it].x - spots[0].x) / spots[it].to(spots[0]) }!!
            // One distance must depend mainly on the width and one mainly on the height.
            if (abs(spots[flat].y - spots[0].y) > .3 * spots[flat].to(spots[0])) continue
            if (abs(spots[steep].x - spots[0].x) > .3 * spots[steep].to(spots[0])) continue
            val other = (1..3).first { it != flat && it != steep }
            return Level(
                r.nextInt(25, 66),
                r.nextInt(75, 136) / 100.0,
                names.zip(spots),
                listOf(0 to flat, 0 to steep, flat to other),
            )
        }
    }

    fun shown(l: Level, p: Pt, width: Int, height: Int) =
        Pt(p.x * l.wide * width / 100, p.y * l.tall * height / 100)

    fun real(l: Level, pair: Pair<Int, Int>) =
        l.places[pair.first].second.to(l.places[pair.second].second)

    fun measured(l: Level, pair: Pair<Int, Int>, width: Int, height: Int) =
        shown(l, l.places[pair.first].second, width, height)
            .to(shown(l, l.places[pair.second].second, width, height))

    fun solved(l: Level, width: Int, height: Int) =
        abs(l.wide * width / 100 - 1) < .04 && abs(l.tall * height / 100 - 1) < .04
}

/** Measurements that follow a law, and one that somebody made up. */
internal object Fake {
    class Level(
        val title: String,
        val columns: Pair<String, String>,
        val rows: List<Pair<Double, Double>>,
        val fake: Int,
        val law: String,
        val expected: List<Double>,
    )

    private class Law(
        val title: String,
        val columns: Pair<String, String>,
        val xs: List<Double>,
        val text: String,
        val f: (Double) -> Double,
    )

    private val laws =
        listOf(
            Law("Pendulum on Earth", "Length · cm" to "One swing there and back · s", listOf(20.0, 40.0, 60.0, 80.0, 100.0, 120.0, 150.0), "Four times the length gives two times the period. The period follows the square root of the length.") { 2 * PI * sqrt(it / 100 / 9.81) },
            Law("Dropped steel ball", "Height · m" to "Fall time · s", listOf(1.0, 2.0, 3.0, 5.0, 8.0, 10.0, 12.0), "Four times the height gives two times the fall time. Air resistance is very small here.") { sqrt(2 * it / 9.81) },
            Law("One resistor", "Voltage · V" to "Current · mA", listOf(1.5, 3.0, 4.5, 6.0, 9.0, 12.0), "Voltage divided by current stays the same for this resistor.") { it / 220 * 1000 },
            Law("Aluminium blocks", "Volume · cm³" to "Mass · g", listOf(5.0, 12.0, 20.0, 28.0, 35.0, 50.0), "Mass divided by volume is the density. It is about 2.7 g/cm³ for aluminium.") { it * 2.7 },
            Law("One spring", "Hanging mass · g" to "Stretch · mm", listOf(50.0, 100.0, 150.0, 200.0, 300.0, 400.0), "Two times the mass gives two times the stretch, until the spring is damaged.") { it * .245 },
        )

    val count
        get() = laws.size

    fun make(seed: Int): Level {
        val r = Random(seed)
        val law = laws[Math.floorMod(seed, laws.size)]
        val xs = law.xs.shuffled(r).take(5).sorted()
        val fake = r.nextInt(5)
        val push = if (r.nextBoolean()) r.nextInt(122, 136) / 100.0 else r.nextInt(70, 80) / 100.0
        val rows =
            xs.mapIndexed { i, x ->
                val y = law.f(x) * (if (i == fake) push else 1 + r.nextInt(-12, 13) / 1000.0)
                val digits = if (y < 10) 100.0 else 10.0
                x to (y * digits).roundToInt() / digits
            }
        return Level(law.title, law.columns, rows, fake, law.text, xs.map(law.f))
    }
}
