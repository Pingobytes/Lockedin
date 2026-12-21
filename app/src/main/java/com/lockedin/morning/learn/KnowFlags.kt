package com.lockedin.morning.learn

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** A shape of a flag, in the units of the flag. The flag is [FlagSpec.w] wide and [FlagSpec.h] high. */
sealed class FlagShape(val color: Long)
class FRect(val x: Float, val y: Float, val w: Float, val h: Float, color: Long) : FlagShape(color)
class FDisc(val cx: Float, val cy: Float, val r: Float, color: Long) : FlagShape(color)
class FPoly(val points: List<Pair<Float, Float>>, color: Long) : FlagShape(color)

/** A five-pointed star with one point up. [r] is the radius of the circle that touches the points. */
class FStar(val cx: Float, val cy: Float, val r: Float, color: Long) : FlagShape(color) {
    fun points(): List<Pair<Float, Float>> = (0 until 10).map { k ->
        val radius = if (k % 2 == 0) r else r * 0.381966f
        val a = (-PI / 2 + k * PI / 5).toFloat()
        (cx + radius * cos(a)) to (cy + radius * sin(a))
    }
}

class FlagSpec(val w: Float, val h: Float, val shapes: List<FlagShape>)

/** A country, the colours of its flag, and a drawing if its flag is simple enough to draw exactly. */
class Flag(val name: String, val colours: String, val spec: FlagSpec?)

object Flags {
    private fun bandsH(w: Float, h: Float, colors: List<Long>, weights: List<Float> = colors.map { 1f }): FlagSpec {
        val total = weights.sum()
        var y = 0f
        return FlagSpec(w, h, colors.mapIndexed { i, c ->
            val bh = h * weights[i] / total
            FRect(0f, y, w, bh, c).also { y += bh }
        })
    }

    private fun bandsV(w: Float, h: Float, colors: List<Long>, weights: List<Float> = colors.map { 1f }): FlagSpec {
        val total = weights.sum()
        var x = 0f
        return FlagSpec(w, h, colors.mapIndexed { i, c ->
            val bw = w * weights[i] / total
            FRect(x, 0f, bw, h, c).also { x += bw }
        })
    }

    private const val WHITE = 0xFFFFFFFF
    private const val BLACK = 0xFF000000

    /** A cross on a field: the field, then the arms as rectangles. */
    private fun cross(w: Float, h: Float, field: Long, vararg arms: FRect) = FlagSpec(w, h, listOf(FRect(0f, 0f, w, h, field)) + arms)

    private fun f(name: String, colours: String, spec: FlagSpec? = null) = Flag(name, colours, spec)

    val ALL: List<Flag> = listOf(
        // Vertical stripes
        f("France", "blue, white, red", bandsV(3f, 2f, listOf(0xFF0055A4, WHITE, 0xFFEF4135))),
        f("Italy", "green, white, red", bandsV(3f, 2f, listOf(0xFF009246, WHITE, 0xFFCE2B37))),
        f("Ireland", "green, white, orange", bandsV(2f, 1f, listOf(0xFF169B62, WHITE, 0xFFFF883E))),
        f("Belgium", "black, yellow, red", bandsV(15f, 13f, listOf(BLACK, 0xFFFAE042, 0xFFED2939))),
        f("Romania", "blue, yellow, red", bandsV(3f, 2f, listOf(0xFF002B7F, 0xFFFCD116, 0xFFCE1126))),
        f("Mali", "green, yellow, red", bandsV(3f, 2f, listOf(0xFF14B53A, 0xFFFCD116, 0xFFCE1126))),
        f("Nigeria", "green, white, green", bandsV(2f, 1f, listOf(0xFF008751, WHITE, 0xFF008751))),
        f("Guinea", "red, yellow, green", bandsV(3f, 2f, listOf(0xFFCE1126, 0xFFFCD116, 0xFF009460))),
        f("Chad", "blue, yellow, red", bandsV(3f, 2f, listOf(0xFF002664, 0xFFFECB00, 0xFFC60C30))),
        f("Côte d'Ivoire", "orange, white, green", bandsV(3f, 2f, listOf(0xFFF77F00, WHITE, 0xFF009E60))),
        f("Peru", "red, white, red", bandsV(3f, 2f, listOf(0xFFD91023, WHITE, 0xFFD91023))),
        // Horizontal stripes
        f("Germany", "black, red, gold", bandsH(5f, 3f, listOf(BLACK, 0xFFDD0000, 0xFFFFCE00))),
        f("Netherlands", "red, white, blue", bandsH(3f, 2f, listOf(0xFFAE1C28, WHITE, 0xFF21468B))),
        f("Russia", "white, blue, red", bandsH(3f, 2f, listOf(WHITE, 0xFF0039A6, 0xFFD52B1E))),
        f("Hungary", "red, white, green", bandsH(2f, 1f, listOf(0xFFCE2939, WHITE, 0xFF477050))),
        f("Bulgaria", "white, green, red", bandsH(5f, 3f, listOf(WHITE, 0xFF00966E, 0xFFD62612))),
        f("Austria", "red, white, red", bandsH(3f, 2f, listOf(0xFFED2939, WHITE, 0xFFED2939))),
        f("Luxembourg", "red, white, light blue", bandsH(5f, 3f, listOf(0xFFEF3340, WHITE, 0xFF00A3E0))),
        f("Estonia", "blue, black, white", bandsH(11f, 7f, listOf(0xFF0072CE, BLACK, WHITE))),
        f("Lithuania", "yellow, green, red", bandsH(5f, 3f, listOf(0xFFFDB913, 0xFF006A44, 0xFFC1272D))),
        f("Latvia", "dark red, white, dark red", bandsH(2f, 1f, listOf(0xFF9E3039, WHITE, 0xFF9E3039), listOf(2f, 1f, 2f))),
        f("Armenia", "red, blue, orange", bandsH(2f, 1f, listOf(0xFFD90012, 0xFF0033A0, 0xFFF2A800))),
        f("Poland", "white, red", bandsH(8f, 5f, listOf(WHITE, 0xFFDC143C))),
        f("Ukraine", "blue, yellow", bandsH(3f, 2f, listOf(0xFF0057B7, 0xFFFFD700))),
        f("Monaco", "red, white", bandsH(5f, 4f, listOf(0xFFCE1126, WHITE))),
        f("Indonesia", "red, white", bandsH(3f, 2f, listOf(0xFFCE1126, WHITE))),
        f("Yemen", "red, white, black", bandsH(3f, 2f, listOf(0xFFCE1126, WHITE, BLACK))),
        f("Sierra Leone", "green, white, blue", bandsH(3f, 2f, listOf(0xFF1EB53A, WHITE, 0xFF0072C6))),
        f("Gabon", "green, yellow, blue", bandsH(4f, 3f, listOf(0xFF009E60, 0xFFFCD116, 0xFF3A75C4))),
        f("Mauritius", "red, blue, yellow, green", bandsH(3f, 2f, listOf(0xFFEA2839, 0xFF1A206D, 0xFFFFD500, 0xFF00A551))),
        f("Gambia", "red, blue, green, with white lines", bandsH(3f, 2f, listOf(0xFFCE1126, WHITE, 0xFF0C1C8C, WHITE, 0xFF3A7728), listOf(6f, 1f, 4f, 1f, 6f))),
        f("Thailand", "red, white, blue", bandsH(3f, 2f, listOf(0xFFA51931, WHITE, 0xFF2D2A4A, WHITE, 0xFFA51931), listOf(1f, 1f, 2f, 1f, 1f))),
        f("Costa Rica", "blue, white, red", bandsH(5f, 3f, listOf(0xFF002B7F, WHITE, 0xFFCE1126, WHITE, 0xFF002B7F), listOf(1f, 1f, 2f, 1f, 1f))),
        f("Bolivia", "red, yellow, green", bandsH(22f, 15f, listOf(0xFFD52B1E, 0xFFF9E300, 0xFF007934))),
        f("Colombia", "yellow, blue, red", FlagSpec(3f, 2f, listOf(FRect(0f, 0f, 3f, 1f, 0xFFFCD116), FRect(0f, 1f, 3f, 0.5f, 0xFF003893), FRect(0f, 1.5f, 3f, 0.5f, 0xFFCE1126)))),
        // Stripes with a part on one side
        f("Madagascar", "white, red, green", FlagSpec(3f, 2f, listOf(FRect(0f, 0f, 1f, 2f, WHITE), FRect(1f, 0f, 2f, 1f, 0xFFFC3D32), FRect(1f, 1f, 2f, 1f, 0xFF007E3A)))),
        f("Benin", "green, yellow, red", FlagSpec(3f, 2f, listOf(FRect(0f, 0f, 1.2f, 2f, 0xFF008751), FRect(1.2f, 0f, 1.8f, 1f, 0xFFFCD116), FRect(1.2f, 1f, 1.8f, 1f, 0xFFE8112D)))),
        f("United Arab Emirates", "red, green, white, black", FlagSpec(6f, 3f, listOf(
            FRect(0f, 0f, 1.5f, 3f, 0xFFFF0000), FRect(1.5f, 0f, 4.5f, 1f, 0xFF00732F), FRect(1.5f, 1f, 4.5f, 1f, WHITE), FRect(1.5f, 2f, 4.5f, 1f, BLACK)))),
        f("Czechia", "white, red, blue", FlagSpec(3f, 2f, listOf(
            FRect(0f, 0f, 3f, 1f, WHITE), FRect(0f, 1f, 3f, 1f, 0xFFD7141A), FPoly(listOf(0f to 0f, 1.5f to 1f, 0f to 2f), 0xFF11457E)))),
        // Crosses
        f("Sweden", "blue, yellow", cross(16f, 10f, 0xFF006AA7, FRect(5f, 0f, 2f, 10f, 0xFFFECC02), FRect(0f, 4f, 16f, 2f, 0xFFFECC02))),
        f("Norway", "red, white, blue", cross(22f, 16f, 0xFFBA0C2F,
            FRect(6f, 0f, 4f, 16f, WHITE), FRect(0f, 6f, 22f, 4f, WHITE), FRect(7f, 0f, 2f, 16f, 0xFF00205B), FRect(0f, 7f, 22f, 2f, 0xFF00205B))),
        f("Denmark", "red, white", cross(37f, 28f, 0xFFC8102E, FRect(12f, 0f, 4f, 28f, WHITE), FRect(0f, 12f, 37f, 4f, WHITE))),
        f("Finland", "white, blue", cross(18f, 11f, WHITE, FRect(5f, 0f, 3f, 11f, 0xFF003580), FRect(0f, 4f, 18f, 3f, 0xFF003580))),
        f("Iceland", "blue, white, red", cross(25f, 18f, 0xFF02529C,
            FRect(7f, 0f, 4f, 18f, WHITE), FRect(0f, 7f, 25f, 4f, WHITE), FRect(8f, 0f, 2f, 18f, 0xFFDC1E35), FRect(0f, 8f, 25f, 2f, 0xFFDC1E35))),
        f("Switzerland", "red, white", cross(32f, 32f, 0xFFDA291C, FRect(13f, 6f, 6f, 20f, WHITE), FRect(6f, 13f, 20f, 6f, WHITE))),
        f("Greece", "blue, white", FlagSpec(27f, 18f, listOf(FRect(0f, 0f, 27f, 18f, WHITE)) +
            (0 until 5).map { FRect(0f, it * 4f, 27f, 2f, 0xFF0D5EAF) } +
            listOf(FRect(0f, 0f, 10f, 10f, 0xFF0D5EAF), FRect(4f, 0f, 2f, 10f, WHITE), FRect(0f, 4f, 10f, 2f, WHITE)))),
        // Discs and a star
        f("Japan", "white, red", FlagSpec(3f, 2f, listOf(FRect(0f, 0f, 3f, 2f, WHITE), FDisc(1.5f, 1f, 0.6f, 0xFFBC002D)))),
        f("Bangladesh", "green, red", FlagSpec(10f, 6f, listOf(FRect(0f, 0f, 10f, 6f, 0xFF006A4E), FDisc(4.5f, 3f, 2f, 0xFFF42A41)))),
        f("Laos", "red, blue, white", FlagSpec(3f, 2f, listOf(FRect(0f, 0f, 3f, 2f, 0xFFCE1126), FRect(0f, 0.5f, 3f, 1f, 0xFF002868), FDisc(1.5f, 1f, 0.4f, WHITE)))),
        f("Palau", "light blue, yellow", FlagSpec(8f, 5f, listOf(FRect(0f, 0f, 8f, 5f, 0xFF4AADD6), FDisc(3.6f, 2.5f, 1.5f, 0xFFFFDE00)))),
        f("Vietnam", "red, yellow", FlagSpec(3f, 2f, listOf(FRect(0f, 0f, 3f, 2f, 0xFFDA251D), FStar(1.5f, 1f, 2f / 3f, 0xFFFFFF00)))),
        // Flags that this tool does not draw. They have a badge, a star, a crescent or a shape that is hard to draw exactly.
        f("United States", "red, white, blue"),
        f("United Kingdom", "red, white, blue"),
        f("Canada", "red, white"),
        f("Spain", "red, yellow"),
        f("Portugal", "green, red, yellow"),
        f("Brazil", "green, yellow, blue, white"),
        f("Mexico", "green, white, red"),
        f("Argentina", "light blue, white, yellow"),
        f("China", "red, yellow"),
        f("India", "orange, white, green, blue"),
        f("South Korea", "white, red, blue, black"),
        f("Turkey", "red, white"),
        f("Egypt", "red, white, black, gold"),
        f("South Africa", "red, blue, green, yellow, black, white"),
        f("Australia", "blue, red, white"),
        f("New Zealand", "blue, red, white"),
        f("Jamaica", "green, black, yellow"),
        f("Kenya", "black, red, green, white"),
        f("Saudi Arabia", "green, white"),
        f("Pakistan", "green, white"),
        f("Cuba", "blue, white, red"),
        f("Chile", "red, white, blue"),
        f("Israel", "blue, white"),
        f("Philippines", "blue, red, white, yellow"),
        f("Ghana", "red, yellow, green, black"),
        f("Morocco", "red, green"),
        f("Nepal", "crimson red, blue, white"),
    ).sortedBy { it.name }

    val DRAWN: List<Flag> = ALL.filter { it.spec != null }

    fun search(query: String): List<Flag> = ALL.filter { matches(query, it.name, it.colours) }

    /** Flags that look almost the same. The quiz does not put them side by side. */
    private val LOOK_ALIKE = listOf(setOf("Romania", "Chad"), setOf("Indonesia", "Monaco"), setOf("Ireland", "Côte d'Ivoire"), setOf("Netherlands", "Luxembourg"))

    fun alike(a: String, b: String) = LOOK_ALIKE.any { a in it && b in it }

    /** The right flag and three others, mixed. */
    class Question(val answer: Flag, val choices: List<Flag>)

    fun question(random: Random): Question {
        val answer = DRAWN.random(random)
        val others = DRAWN.filter { it !== answer && !alike(it.name, answer.name) }.shuffled(random).take(3)
        return Question(answer, (others + answer).shuffled(random))
    }
}
