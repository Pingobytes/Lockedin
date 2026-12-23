package com.lockedin.morning.learn

import com.lockedin.morning.App
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** The science lab: small experiments with sliders. Here are the rules of nature, the page draws them. */
object Lab {
    /** One thing that you can change. With [names] you choose one of them, and the value is its place in the list. */
    class Knob(val name: String, val unit: String, val from: Float, val to: Float, val step: Float, val start: Float, val names: List<String> = emptyList()) {
        fun show(v: Float) = if (names.isNotEmpty()) names[v.toInt().coerceIn(names.indices)] else "${num(v.toDouble(), if (step % 1f != 0f) 1 else 0)} $unit"
        /** The nearest value that the slider can have. */
        fun snap(v: Float) = (from + Math.round((v - from) / step) * step).coerceIn(from, to)
    }
    /** A task. [why] is shown after you did it. */
    class Goal(val ask: String, val why: String, val ok: (FloatArray) -> Boolean)
    class Exp(val id: String, val title: String, val about: String, val rule: String, val knobs: List<Knob>, val goals: List<Goal>, val read: (FloatArray) -> List<Pair<String, String>>) {
        fun start() = FloatArray(knobs.size) { knobs[it].start }
    }

    fun num(v: Double, digits: Int = 1): String = String.format(Locale.US, "%.${digits}f", v).let { if ('.' in it) it.trimEnd('0').trimEnd('.') else it }.let { if (it == "-0") "0" else it }

    val PLACES = listOf("Moon", "Mars", "Earth", "Jupiter")
    private val PULL = doubleArrayOf(1.62, 3.71, 9.81, 24.79)
    fun pull(place: Float) = PULL[place.toInt().coerceIn(PULL.indices)]
    private fun place() = Knob("Place", "", 0f, 3f, 1f, 2f, PLACES)
    private const val EARTH = 2f
    private fun near(a: Double, b: Double, by: Double) = abs(a - b) <= by

    // ---- pendulum: length, weight, swing, place
    /** Seconds for one swing, there and back. */
    fun swing(v: FloatArray) = 2 * PI * sqrt(v[0] / pull(v[3]))

    // ---- fall: height, place, air
    /** The fastest speed of a hammer and of a feather in the air of the Earth, in metres per second. */
    private const val HAMMER = 60.0
    private const val FEATHER = 1.5
    private fun top(feather: Boolean, g: Double) = (if (feather) FEATHER else HAMMER) * sqrt(g / 9.81)
    /** Seconds until it lands. */
    fun fall(v: FloatArray, feather: Boolean): Double {
        val g = pull(v[1]); val h = v[0].toDouble()
        if (v[2] < 0.5f) return sqrt(2 * h / g)
        val top = top(feather, g); val x = g * h / (top * top)
        // acosh(e^x), written so that a large x does not become infinite.
        return top / g * (x + ln(1 + sqrt(1 - exp(-2 * x))))
    }
    /** How far it fell after [t] seconds. */
    fun fallen(v: FloatArray, feather: Boolean, t: Double): Double {
        val g = pull(v[1])
        if (v[2] < 0.5f) return minOf(g * t * t / 2, v[0].toDouble())
        val top = top(feather, g); val y = g * t / top
        return minOf(top * top / g * (y + ln((1 + exp(-2 * y)) / 2)), v[0].toDouble())
    }

    // ---- throw: angle, speed, place
    private fun rad(deg: Float) = deg * PI / 180
    fun range(v: FloatArray) = v[1] * v[1] * sin(2 * rad(v[0])) / pull(v[2])
    fun peak(v: FloatArray) = (v[1] * sin(rad(v[0]))).let { it * it } / (2 * pull(v[2]))
    fun flight(v: FloatArray) = 2 * v[1] * sin(rad(v[0])) / pull(v[2])
    const val FLAG = 30

    // ---- circuit: volts, bulbs, way (0 = in a row, 1 = side by side)
    private const val OHM = 10.0
    fun current(v: FloatArray) = if (v[2] < 0.5f) v[0] / (v[1] * OHM) else v[0] * v[1] / OHM
    /** The power of one bulb, in watts. */
    fun light(v: FloatArray) = (if (v[2] < 0.5f) v[0] / v[1] else v[0]).toDouble().let { it * it / OHM }

    // ---- lens: distance of the thing, focal length
    /** Where the picture is, in centimetres behind the lens. Less than 0 = in front of it, null = there is no picture. */
    fun picture(v: FloatArray): Double? = if (v[0] == v[1]) null else 1 / (1.0 / v[1] - 1.0 / v[0])
    /** The size of the picture: 2 = two times as big. Less than 0 = upside down. */
    fun size(v: FloatArray) = picture(v)?.let { -it / v[0] }

    // ---- gas: temperature, space
    fun pressure(v: FloatArray) = 0.1 * 8.314 * (v[0] + 273.15) / v[1]

    // ---- float: thing, liquid
    val THINGS = listOf("Cork", "Wood", "Ice", "Iron", "Gold")
    val LIQUIDS = listOf("Alcohol", "Water", "Mercury")
    private val HEAVY = doubleArrayOf(0.24, 0.6, 0.92, 7.87, 19.3)
    private val THICK = doubleArrayOf(0.79, 1.0, 13.5)
    fun density(v: FloatArray) = HEAVY[v[0].toInt()] to THICK[v[1].toInt()]
    /** The part of the thing that is under the surface: 1 = it sinks. */
    fun under(v: FloatArray) = density(v).let { (a, b) -> (a / b).coerceAtMost(1.0) }

    val ALL = listOf(
        Exp("pendulum", "Pendulum", "A weight on a string", "The time of a swing depends on the length of the string and on gravity.",
            listOf(Knob("Length", "m", 0.2f, 3f, 0.1f, 1.5f), Knob("Weight", "kg", 1f, 10f, 1f, 2f), Knob("Swing", "°", 5f, 30f, 5f, 20f), place()),
            listOf(Goal("Make one swing take 2 seconds on Earth.", "A string of 1 metre does it. Old clocks use this: each half swing is one second.") { it[3] == EARTH && near(swing(it), 2.0, 0.05) },
                Goal("Does a heavy weight swing faster? Make it 8 kg or more.", "The time stays the same. The weight does not matter, only the length and gravity do.") { it[1] >= 8f },
                Goal("Make a swing that takes 6 seconds or more.", "A long string and weak gravity make a slow swing.") { swing(it) >= 6 }),
        ) { listOf("One swing" to "${num(swing(it), 2)} s", "Swings in a minute" to num(60 / swing(it), 0)) },
        Exp("fall", "Hammer and feather", "What lands first?", "With no air, all things fall equally fast. Air slows light things down.",
            listOf(Knob("Height", "m", 1f, 60f, 1f, 30f), place(), Knob("Air", "", 0f, 1f, 1f, 1f, listOf("No air", "Air"))),
            listOf(Goal("Make the hammer and the feather land together.", "With no air, nothing slows the feather. An astronaut did this on the Moon in 1971.") { it[2] < 0.5f },
                Goal("Make a fall of 2 seconds on Earth, with no air.", "In 2 seconds a thing falls about 20 metres. In 1 second it falls only 5 metres, because it gets faster and faster.") { it[1] == EARTH && it[2] < 0.5f && near(fall(it, false), 2.0, 0.06) },
                Goal("Make the hammer fall for 7 seconds or more.", "The Moon pulls six times less than the Earth, so things fall slowly there.") { fall(it, false) >= 7 }),
        ) { listOf("Hammer" to "${num(fall(it, false))} s", "Feather" to "${num(fall(it, true))} s") },
        Exp("throw", "Throw a ball", "Angle and speed", "Half of the speed goes up, half goes forward. The best angle is in the middle.",
            listOf(Knob("Angle", "°", 10f, 80f, 5f, 30f), Knob("Speed", "m/s", 5f, 30f, 1f, 14f), place()),
            listOf(Goal("Hit the flag at $FLAG metres on Earth.", "More speed or a better angle: both make the way longer.") { it[2] == EARTH && near(range(it), FLAG.toDouble(), 1.2) },
                Goal("Throw as far as you can with 20 m/s on Earth.", "45 degrees is the best angle, because the ball gets as much height as it gets speed forward.") { it[0] == 45f && it[1] == 20f && it[2] == EARTH },
                Goal("30° and one other angle give the same distance. Set that angle.", "30 and 60 make 90 together. All such pairs land on the same place, but the high throw takes longer.") { it[0] == 60f }),
        ) { listOf("Distance" to "${num(range(it))} m", "Highest point" to "${num(peak(it))} m", "Time" to "${num(flight(it))} s") },
        Exp("circuit", "Bulbs and a battery", "In a row or side by side", "Current = volts ÷ ohms. Each bulb here has 10 ohms.",
            listOf(Knob("Battery", "V", 1.5f, 12f, 1.5f, 6f), Knob("Bulbs", "", 1f, 4f, 1f, 1f), Knob("Way", "", 0f, 1f, 1f, 0f, listOf("In a row", "Side by side"))),
            listOf(Goal("Light 2 bulbs, each as bright as one bulb alone.", "Side by side, each bulb gets all the volts. The lamps in a house work like this.") { it[1] == 2f && it[2] > 0.5f },
                Goal("Make a current of 0.3 ampere.", "Volts push. Ohms slow the current down. 3 volts through 10 ohms make 0.3 ampere.") { near(current(it), 0.3, 0.005) },
                Goal("Light 4 bulbs with less than 0.1 ampere.", "In a row, the current must go through all bulbs. The ohms add up, so the current is small and the bulbs are dark.") { it[1] == 4f && current(it) < 0.1 }),
        ) { listOf("Current" to "${num(current(it), 2)} A", "Power of one bulb" to "${num(light(it), 2)} W") },
        Exp("wave", "Waves", "How fast does it move?", "Speed = how many waves in a second × the length of a wave.",
            listOf(Knob("Waves in a second", "", 0.5f, 3f, 0.5f, 1f), Knob("Length of a wave", "m", 1f, 6f, 0.5f, 3f), Knob("Height", "m", 0.2f, 1f, 0.1f, 0.5f)),
            listOf(Goal("Make a wave with a speed of 6 m/s.", "More waves or longer waves: both make it faster.") { near(it[0] * it[1].toDouble(), 6.0, 0.01) },
                Goal("Make a wave of 6 metres that moves at 3 m/s.", "Long waves that come slowly, one after two seconds: this is how the sea moves far from the beach.") { it[1] == 6f && it[0] == 0.5f },
                Goal("Is a high wave faster? Make the height 1 metre.", "The speed stays the same. A higher wave has more energy, but it is not faster.") { it[2] >= 0.95f }),
        ) { listOf("Speed" to "${num(it[0] * it[1].toDouble())} m/s", "One wave each" to "${num(1.0 / it[0], 2)} s") },
        Exp("lens", "A lens", "Where is the picture?", "1 ÷ focus = 1 ÷ distance of the thing + 1 ÷ distance of the picture.",
            listOf(Knob("Distance of the candle", "cm", 4f, 60f, 1f, 40f), Knob("Focus of the lens", "cm", 5f, 20f, 1f, 12f)),
            listOf(Goal("Make a picture as big as the candle.", "At two times the focus, the picture has the same size, but it is upside down.") { it[0] == it[1] * 2 },
                Goal("Use the lens as a magnifying glass.", "If a thing is nearer than the focus, you see it bigger and the right way up.") { it[0] < it[1] },
                Goal("Make a picture less than a third of the size, as in a camera.", "A thing that is far away gives a small picture near the focus. Your eye works in the same way.") { (size(it) ?: -9.0) in -0.333..0.0 }),
        ) { v -> val p = picture(v); val s = size(v)
            if (p == null || s == null) listOf("Picture" to "none", "Light" to "goes out straight")
            else listOf("Picture" to if (p > 0) "${num(p, 0)} cm behind" else "${num(-p, 0)} cm in front", "Size" to "${num(abs(s))} ×", "It is" to if (s < 0) "upside down" else "upright") },
        Exp("gas", "Gas in a box", "Heat and space", "Hot gas pushes harder. Less space makes it push harder too.",
            listOf(Knob("Temperature", "°C", -50f, 250f, 10f, 20f), Knob("Space", "litres", 1f, 5f, 0.5f, 3f)),
            listOf(Goal("Press the gas into 1.5 litres, at 20 °C.", "Half of the space gives two times the pressure. A bicycle pump works like this.") { it[1] == 1.5f && it[0] == 20f },
                Goal("Make a pressure of 200 kPa or more.", "The small parts hit the walls more often or harder. That is what pressure is.") { pressure(it) >= 200 },
                Goal("Make the pressure of the air around you: about 101 kPa.", "Now the gas pushes out as hard as the air pushes in.") { near(pressure(it), 101.3, 3.0) }),
        ) { listOf("Pressure" to "${num(pressure(it), 0)} kPa", "Air around us" to "101 kPa") },
        Exp("float", "Float or sink", "Which one is lighter?", "A thing floats if it is lighter than the same amount of liquid.",
            listOf(Knob("Thing", "", 0f, 4f, 1f, 1f, THINGS), Knob("Liquid", "", 0f, 2f, 1f, 1f, LIQUIDS)),
            listOf(Goal("Make iron float.", "Mercury is a metal that is liquid. It is heavier than iron, so iron swims on it.") { it[0] == 3f && it[1] == 2f },
                Goal("Make ice sink.", "Alcohol is lighter than ice. In water, ice floats, but 9 of its 10 parts are under the surface.") { it[0] == 2f && it[1] == 0f },
                Goal("Find a thing that sinks in all three liquids.", "Gold is one of the heaviest things that you can touch: one litre of it weighs 19 kg.") { it[0] == 4f }),
        ) { v -> val (a, b) = density(v)
            listOf("1 litre of ${THINGS[v[0].toInt()].lowercase()}" to "${num(a, 2)} kg", "1 litre of ${LIQUIDS[v[1].toInt()].lowercase()}" to "${num(b, 2)} kg", "Under the surface" to if (a > b) "all of it" else "${num(under(v) * 100, 0)}%") },
    )
    fun byId(id: String) = ALL.firstOrNull { it.id == id }

    // ------------------------------------------------------------------ what you did

    const val XP = 5
    fun done(): Set<String> = App.settings.labDone.split(',').filter { it.isNotEmpty() }.toSet()
    fun key(e: Exp, goal: Int) = "${e.id}$goal"
    /** You did a task. True = for the first time. */
    @Synchronized fun did(e: Exp, goal: Int): Boolean {
        val had = done(); val k = key(e, goal); if (k in had) return false
        App.settings.labDone = (had + k).joinToString(","); Progress.award(XP)
        return true
    }
}
