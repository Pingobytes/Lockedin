package com.lockedin.morning.learn

import kotlin.math.sqrt

/** Idealised motion in metres and seconds, with gravity rounded to 10 m/s². */
internal data class DropModel(val speed: Int = 4, val height: Int = 5, val brake: Boolean = false) {
    init {
        require(speed in 1..6 && height in 5..20)
    }

    val duration = sqrt(height / 5.0)

    data class Sample(val seconds: Double, val ball: Double, val cart: Double, val above: Double)

    fun at(frame: Int, fault: Int? = null): Sample {
        val n = frame.coerceIn(0, END)
        val t = duration * n / END
        val x = speed * t
        // The deliberately incorrect recording inserts one permanent, unforced horizontal jump.
        val ball = if (fault != null && n >= fault) x + 1 else x
        return Sample(
            t,
            ball,
            if (brake) minOf(x, speed * duration / 2) else x,
            (height - 5 * t * t).coerceAtLeast(0.0),
        )
    }

    val landing
        get() = at(END).ball

    fun isPredictionCorrect(guess: Double) = kotlin.math.abs(guess - landing) <= .1

    fun steps() = (0..END step 30).map { at(it) }

    companion object {
        const val END = 120
    }
}
