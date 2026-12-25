package com.lockedin.morning.learn.puzzle

import com.lockedin.morning.learn.quiz.Units
import kotlin.random.Random

/** Word problems with exact data. Three games use them: method marks, missing data and extra data. */
internal object Story {
    data class Fact(val text: String, val name: String)

    /** The first method is the right one. */
    data class Method(val text: String, val value: Double)

    data class Level(val intro: String, val facts: List<Fact>, val extra: Fact, val ask: String, val methods: List<Method>, val unit: String) {
        val answer get() = methods[0].value
    }

    const val KINDS = 8

    fun make(seed: Int): Level {
        val r = Random(seed * 71 + 5)
        fun pick(vararg n: Int) = n[r.nextInt(n.size)]
        return when (Math.floorMod(seed, KINDS)) {
            0 -> {
                val v = pick(60, 72, 80, 90); val t = pick(3, 4, 5)
                Level("A coach drives on a motorway.", listOf(Fact("Its steady speed is $v km/h.", "the speed"), Fact("It drives for $t hours.", "the driving time")), Fact("It has 48 seats.", "the number of seats"),
                    "How far does it drive?", listOf(Method("speed × time", v * t.toDouble()), Method("speed ÷ time", v / t.toDouble()), Method("speed + time", v + t.toDouble())), "km")
            }
            1 -> {
                val w = pick(6, 8, 12); val h = pick(3, 4); val c = pick(6, 8, 10)
                Level("You paint one wall.", listOf(Fact("The wall is $w m wide.", "the width"), Fact("It is $h m high.", "the height"), Fact("One litre covers $c m².", "the area for one litre")), Fact("The paint must dry for 5 hours.", "the drying time"),
                    "How much paint do you need for one layer?", listOf(Method("width × height ÷ area per litre", w * h / c.toDouble()), Method("width × height × area per litre", w * h * c.toDouble()), Method("(width + height) ÷ area per litre", (w + h) / c.toDouble())), "l")
            }
            2 -> {
                val n = pick(4, 5); val g = pick(200, 300, 400); val k = pick(6, 7, 9)
                Level("You cook rice for guests.", listOf(Fact("The recipe is for $n people.", "the number of people in the recipe"), Fact("The recipe uses $g g of rice.", "the rice in the recipe"), Fact("$k people will eat.", "the number of guests")), Fact("The rice cooks for 18 minutes.", "the cooking time"),
                    "How much rice do you need?", listOf(Method("rice ÷ people in the recipe × guests", g * k / n.toDouble()), Method("rice × guests", g * k.toDouble()), Method("rice + guests − people in the recipe", (g + k - n).toDouble())), "g")
            }
            3 -> {
                val v = pick(20, 40, 50); val d = pick(3, 7, 8); val m = v * d
                Level("You find a metal block.", listOf(Fact("Its mass is $m g.", "the mass"), Fact("Its volume is $v cm³.", "the volume")), Fact("It lay 30 cm below the ground.", "the depth in the ground"),
                    "What is its density?", listOf(Method("mass ÷ volume", d.toDouble()), Method("volume ÷ mass", v / m.toDouble()), Method("mass × volume", m * v.toDouble())), "g/cm³")
            }
            4 -> {
                val a = pick(40, 60, 90); val w = pick(15, 20, 25); val n = pick(6, 8, 10); val goal = a + w * n
                Level("You save for a bike.", listOf(Fact("The bike costs $$goal.", "the price of the bike"), Fact("You already have $$a.", "the money you have"), Fact("You save $$w each week.", "the money for each week")), Fact("The bike has 21 gears.", "the number of gears"),
                    "How many weeks must you save?", listOf(Method("(price − money you have) ÷ money per week", n.toDouble()), Method("price ÷ money per week", goal / w.toDouble()), Method("(price + money you have) ÷ money per week", (goal + a) / w.toDouble())), "weeks")
            }
            5 -> {
                val p = pick(500, 1500, 2000); val h = pick(4, 6, 8)
                Level("A heater runs in a cold room.", listOf(Fact("It uses $p W.", "the power"), Fact("It runs for $h hours.", "the running time")), Fact("The room is 19 °C warm.", "the room temperature"),
                    "How much energy does it use?", listOf(Method("power × time", p * h / 1000.0), Method("power ÷ time", p / h / 1000.0), Method("power + time", (p + h) / 1000.0)), "kWh")
            }
            6 -> {
                val c = pick(80, 120, 160); val d = pick(15, 25, 35)
                Level("A jacket is on sale.", listOf(Fact("The normal price is $$c.", "the normal price"), Fact("The shop takes $d% off.", "the discount")), Fact("The sale ends in 6 days.", "the end of the sale"),
                    "What do you pay?", listOf(Method("price × (100 − discount) ÷ 100", c * (100 - d) / 100.0), Method("price − discount", (c - d).toDouble()), Method("price × discount ÷ 100", c * d / 100.0)), "$")
            }
            else -> {
                val s = pick(300, 450, 600); val t = pick(50, 75, 100)
                Level("A cyclist crosses a bridge.", listOf(Fact("The bridge is $s m long.", "the length of the bridge"), Fact("The crossing takes $t s.", "the crossing time")), Fact("The bridge is 12 m high.", "the height of the bridge"),
                    "What is the average speed?", listOf(Method("length ÷ time", s / t.toDouble()), Method("length × time", s * t.toDouble()), Method("time ÷ length", t / s.toDouble())), "m/s")
            }
        }
    }

    data class Marks(val method: Boolean, val answer: Boolean, /** The number belongs to the wrong method that the learner chose. */ val follows: Boolean) {
        /** The right number with a wrong method can be luck, so it earns nothing. */
        val points get() = if (!method) 0 else if (answer) 2 else 1
    }

    private fun fits(typed: String, value: Double, unit: String): Boolean {
        val a = Units.read(typed) ?: return false
        val label = if (unit == "$") "$" else ""
        val key = Units.read(if (label.isEmpty()) "${plain(value)} $unit" else "$" + plain(value)) ?: return false
        // The question already names the unit, so a bare number is fine.
        val given = if (a.kind == "" && a.unit == "") Units.read(if (label.isEmpty()) "${plain(a.value)} $unit" else "$" + plain(a.value)) ?: return false else a
        // Accept a number that is rounded to two decimals.
        if (given.unit == key.unit && Math.abs(given.value - key.value) <= .00501) return true
        return Units.compare(given, key) != Units.Fit.Different && given.kind == key.kind
    }

    private fun plain(v: Double) = java.math.BigDecimal(v).setScale(8, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    fun show(v: Double) = java.math.BigDecimal(v).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    fun amount(l: Level) = if (l.unit == "$") "$" + show(l.answer) else (show(l.answer) + " " + l.unit).trim()

    fun mark(l: Level, method: Int, typed: String) = Marks(method == 0, fits(typed, l.answer, l.unit), method > 0 && fits(typed, l.methods[method].value, l.unit))

    /** [gap] is the missing fact, or -1 when the problem is complete. */
    data class Gap(val level: Level, val gap: Int, val choices: List<String>, val right: Int)

    const val ENOUGH = "Nothing is missing. I can solve it."

    fun gap(seed: Int): Gap {
        val l = make(seed)
        val r = Random(seed * 17 + 3)
        val gap = if (r.nextInt(4) == 0) -1 else r.nextInt(l.facts.size)
        val asks = (l.facts.map { it.name } + l.extra.name).map { "Ask for $it." }.shuffled(r) + ENOUGH
        return Gap(l, gap, asks, asks.indexOf(if (gap < 0) ENOUGH else "Ask for ${l.facts[gap].name}."))
    }

    fun shuffled(l: Level, seed: Int) = (l.facts + l.extra).shuffled(Random(seed * 13 + 1))
}

/** A scale with marks. The pointer stands between two marks, so the exact value is not known. */
internal object Reading {
    data class Level(val tool: String, val unit: String, val from: Int, val step: Int, val marks: Int, val tenths: Int) {
        /** The pointer in tenths of a step, from the first mark. */
        val value get() = from + tenths * step / 10.0
        val to get() = from + step * marks
    }

    fun make(seed: Int): Level {
        val r = Random(seed * 37 + 11)
        val (tool, unit, step) = listOf(Triple("Thermometer", "°C", 2), Triple("Measuring cylinder", "ml", 5), Triple("Ruler", "mm", 1), Triple("Spring scale", "N", 10))[Math.floorMod(seed, 4)]
        return Level(tool, unit, r.nextInt(1, 6) * step * 5, step, 10, r.nextInt(1, 9) * 10 + listOf(2, 3, 4, 6, 7, 8)[r.nextInt(6)])
    }

    enum class Fit { Good, Misses, Narrow, Wide }

    /** Good: the range holds the pointer, is at least half a step wide and not wider than one and a half steps. */
    fun check(l: Level, low: Double, high: Double): Fit {
        val w = high - low
        return when {
            l.value < low - 1e-9 || l.value > high + 1e-9 -> Fit.Misses
            w < l.step * .5 - 1e-9 -> Fit.Narrow
            w > l.step * 1.5 + 1e-9 -> Fit.Wide
            else -> Fit.Good
        }
    }
}

/** A drawing with one error. One edit repairs it. */
internal object OneEdit {
    enum class Kind { ARROWS, BARS, LINE }

    /** For [Kind.ARROWS], 1 points forward and 0 points back. */
    data class Level(val kind: Kind, val title: String, val names: List<String>, val facts: List<String>, val shown: List<Int>, val truth: List<Int>, val top: Int, val why: String) {
        val wrong get() = shown.indices.first { shown[it] != truth[it] }
    }

    private val chains =
        listOf(
            Triple("Food chain. Each arrow must show where the energy goes.", listOf("Grass", "Grasshopper", "Frog", "Snake", "Eagle"), "The energy moves from the food to the animal that eats it."),
            Triple("Blood flow. Each arrow must show where the blood goes.", listOf("Right heart", "Lungs", "Left heart", "Arteries", "Body"), "The blood collects oxygen in the lungs before the left side of the heart pumps it to the body."),
            Triple("A sound that you hear. Each arrow must show where the signal goes.", listOf("Air", "Eardrum", "Small bones", "Inner ear", "Brain"), "The sound moves inwards. The inner ear changes it to nerve signals for the brain."),
            Triple("How a law starts in many parliaments. Each arrow shows the next step.", listOf("Idea", "Draft", "Debate", "Vote", "Law"), "The parliament votes after the debate, because the debate can change the draft."),
        )

    fun make(seed: Int): Level {
        val r = Random(seed * 53 + 7)
        return when (Math.floorMod(seed, 3)) {
            0 -> {
                val (t, n, why) = chains[Math.floorMod(seed / 3, chains.size)]
                val bad = r.nextInt(4)
                Level(Kind.ARROWS, t, n, emptyList(), List(4) { if (it == bad) 0 else 1 }, List(4) { 1 }, 1, why)
            }
            1 -> {
                val (what, n) = listOf("Books read" to listOf("Mon", "Tue", "Wed", "Thu", "Fri"), "Rain in mm" to listOf("Jan", "Feb", "Mar", "Apr", "May"), "Birds counted" to listOf("Park", "River", "Wood", "Farm", "Town"))[Math.floorMod(seed / 3, 3)]
                val truth = List(5) { r.nextInt(3, 19) }
                val bad = r.nextInt(5)
                val off = truth[bad].let { v -> if (v > 10) v - r.nextInt(3, 7) else v + r.nextInt(3, 7) }
                Level(Kind.BARS, "$what. The table is correct. One bar is not.", n, n.indices.map { "${n[it]}: ${truth[it]}" }, truth.mapIndexed { i, v -> if (i == bad) off else v }, truth, 20, "Read each bar against the scale, then compare it with the table.")
            }
            else -> {
                // Twelfths between 0 and 2.
                val all = listOf("1/4" to 3, "1/3" to 4, "1/2" to 6, "2/3" to 8, "3/4" to 9, "5/4" to 15, "3/2" to 18, "5/3" to 20, "11/6" to 22)
                val use = all.shuffled(r).take(4).sortedBy { it.second }
                val bad = r.nextInt(4)
                val free = (1..23).filter { x -> use.none { kotlin.math.abs(it.second - x) < 2 } }
                Level(Kind.LINE, "Number line from 0 to 2. One fraction is in the wrong place.", use.map { it.first }, emptyList(), use.mapIndexed { i, p -> if (i == bad) free[r.nextInt(free.size)] else p.second }, use.map { it.second }, 24, "Compare each fraction with 1/2, 1 and 3/2 first. Then find its exact place.")
            }
        }
    }

    fun fixed(l: Level, at: Int, value: Int) = at == l.wrong && value == l.truth[at]
}
