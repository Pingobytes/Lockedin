package com.lockedin.morning.learn

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow

/** Focus music. The phone writes a new piece each time, bar by bar, and makes every sound itself. There are no sound files. */
object Music {
    const val RATE = 32_000
    /** The longest time that a note sounds after the end of its bar. */
    private const val TAIL = RATE * 5

    enum class Voice { KEYS, BELL }

    /**
     * [chords] are half tones above [root] (a MIDI note). [scale] is for the melody. [hold] = bars for each chord.
     * [notes] = how often a melody note comes, [high] = how far the melody is above the root.
     */
    class Mood(val id: String, val emoji: String, val name: String, val line: String, val bpm: Int, val root: Int, val hold: Int, val pad: Float,
        val voice: Voice, val notes: Float, val high: Int, val beats: Boolean, val scale: IntArray, val chords: List<IntArray>)

    private val MAJOR = intArrayOf(0, 2, 4, 7, 9)
    private val MINOR = intArrayOf(0, 3, 5, 7, 10)

    val MOODS = listOf(
        Mood("music-calm", "☁️", "Calm keys", "Slow, warm notes for reading", 56, 48, 1, 0.045f, Voice.KEYS, 0.5f, 24, false, MAJOR,
            listOf(intArrayOf(0, 4, 7, 11), intArrayOf(-3, 0, 4, 7), intArrayOf(-7, -3, 0, 4), intArrayOf(-5, 0, 2, 7))),
        Mood("music-deep", "🎯", "Deep focus", "Long tones and almost no melody", 48, 43, 2, 0.07f, Voice.BELL, 0.1f, 24, false, intArrayOf(0, 2, 5, 7, 9),
            listOf(intArrayOf(0, 7, 12, 14), intArrayOf(0, 7, 10, 17), intArrayOf(-2, 5, 12, 14), intArrayOf(0, 5, 12, 16))),
        Mood("music-beats", "🎧", "Soft beats", "A slow drum, for work that you know well", 76, 41, 1, 0.02f, Voice.KEYS, 0.3f, 24, true, MAJOR,
            listOf(intArrayOf(2, 5, 9, 12), intArrayOf(-5, 5, 9, 11), intArrayOf(0, 4, 7, 11), intArrayOf(-3, 0, 4, 7))),
        Mood("music-night", "🌙", "Night bells", "Dark and quiet, for late work", 50, 45, 1, 0.055f, Voice.BELL, 0.32f, 24, false, MINOR,
            listOf(intArrayOf(0, 3, 7, 14), intArrayOf(-4, 0, 3, 7), intArrayOf(3, 7, 10, 14), intArrayOf(-5, -2, 2, 5))),
    )
    fun mood(id: String): Mood? = MOODS.firstOrNull { it.id == id }

    /** A note for the picture. [at] and [len] are parts of the bar. [soft] = part of the chord. */
    class Note(val at: Float, val len: Float, val pitch: Int, val soft: Boolean)
    /** A bar that plays from [start] (elapsedRealtime) for [ms]. */
    class Bar(val start: Long, val ms: Int, val notes: List<Note>)
    /** The last bars and the next one, for the picture. */
    val bars = MutableStateFlow<List<Bar>>(emptyList())

    /** A short piece that goes back to its start with no click, as one channel. For the study timer. */
    fun loop(m: Mood, seed: Int = 7): ShortArray {
        val c = Composer(m, seed)
        val n = if (m.beats) 8 else 4
        val out = FloatArray(n * c.frames)
        // The notes that still sound after the last bar go on over the first bars.
        for (b in 0 until n + 3) c.next(play = b < n).let { bar -> for (i in 0 until c.frames) out[(b * c.frames + i) % out.size] += (bar[i * 2] + bar[i * 2 + 1]) / 2f }
        return ShortArray(out.size) { out[it].coerceIn(-32767f, 32767f).toInt().toShort() }
    }

    // One turn of a sine. A phase is an Int that runs over, so a long note stays exact.
    private const val BITS = 14
    private val SINE = FloatArray(1 shl BITS) { sin(2 * PI * it / (1 shl BITS)).toFloat() }
    private fun s(phase: Int) = SINE[phase ushr (32 - BITS)]
    private fun step(hz: Double) = (hz / RATE * 4294967296.0).toLong().toInt()
    private fun hz(pitch: Int) = 440.0 * 2.0.pow((pitch - 69) / 12.0)

    class Composer(private val m: Mood, seed: Int = Random.nextInt()) {
        private val r = Random(seed)
        /** Samples in a bar of 4 beats, for each side. */
        val frames = RATE * 240 / m.bpm
        private val beat = frames / 4
        /** Left and right in turns: this bar, and what sounds on after it. */
        private val mix = FloatArray((frames + TAIL) * 2)
        private val echo = FloatArray(beat * 3 / 2)
        private var at = 0
        private var bar = 0
        private var key = 0
        private var place = r.nextInt(m.scale.size * 2)
        /** The notes of the last bar. */
        var notes = emptyList<Note>()
            private set

        /** The next bar: left and right in turns. With [play] off, no new notes come. */
        fun next(play: Boolean = true): ShortArray {
            val list = ArrayList<Note>()
            if (play) write(list)
            notes = list
            val out = ShortArray(frames * 2)
            for (i in 0 until frames) {
                // The echo goes from side to side.
                val a = mix[i * 2] + echo[at + 1] * 0.34f
                val b = mix[i * 2 + 1] + echo[at] * 0.34f
                echo[at] = a; echo[at + 1] = b
                at += 2; if (at + 1 >= echo.size) at = 0
                out[i * 2] = pcm(a); out[i * 2 + 1] = pcm(b)
            }
            System.arraycopy(mix, frames * 2, mix, 0, TAIL * 2)
            mix.fill(0f, TAIL * 2)
            bar++
            return out
        }
        /** Soft at the top, so that many notes at once do not break the sound. */
        private fun pcm(x: Float) = (tanh(x * 1.6f) * 0.8f * Short.MAX_VALUE).toInt().toShort()

        private fun write(list: MutableList<Note>) {
            // A new key now and then, at the start of the row of chords.
            if (bar > 0 && bar % (m.chords.size * m.hold * 3) == 0) key = intArrayOf(-3, -2, 0, 2, 3)[r.nextInt(5)]
            val root = m.root + key
            val chord = m.chords[bar / m.hold % m.chords.size]
            if (bar % m.hold == 0) chord.forEachIndexed { i, c ->
                pad(root + 12 + c, frames * m.hold + RATE, m.pad * (1.1f - i * 0.12f), 0.25f + i * 0.17f)
                list += Note(0f, m.hold.toFloat(), root + 12 + c, true)
            } else notes.filter { it.soft }.forEach { list += Note(0f, 1f, it.pitch, true) }
            bass(0, root + chord.min().let { if (it < -4) it + 12 else it } - if (m.beats) 0 else 12, if (m.beats) beat * 3 / 2 else frames, if (m.beats) 0.16f else 0.07f)
            if (m.beats) drums(list, root, chord)
            for (slot in 0 until 8) {
                if (r.nextFloat() > m.notes * if (slot % 2 == 0) 1.3f else 0.6f) continue
                place = (place + r.nextInt(-2, 3)).coerceIn(0, m.scale.size * 2 - 1)
                val pitch = root + m.high + m.scale[place % m.scale.size] + 12 * (place / m.scale.size)
                // A little early or late, like a hand.
                val from = (slot * beat / 2 + swing(slot) + r.nextInt(RATE / 60)).coerceAtMost(frames - 1)
                strike(from, pitch, (0.09f + r.nextFloat() * 0.06f) * if (m.voice == Voice.BELL) 0.7f else 1f, 0.25f + r.nextFloat() * 0.5f, m.voice)
                list += Note(from / frames.toFloat(), 0.12f, pitch, false)
            }
        }
        private fun swing(slot: Int) = if (m.beats && slot % 2 == 1) beat / 7 else 0

        private fun drums(list: MutableList<Note>, root: Int, chord: IntArray) {
            for (t in floatArrayOf(0f, 2.57f)) chord.forEachIndexed { i, c -> strike((t * beat).toInt() + i * 180, root + 12 + c, 0.055f, 0.35f + i * 0.1f, Voice.KEYS) }
            bass((2.57f * beat).toInt(), root + chord.min().let { if (it < -4) it + 12 else it }, beat, 0.12f)
            kick(0, 0.42f); kick((2.57f * beat).toInt(), 0.34f)
            if (bar % 4 == 3) kick((3.57f * beat).toInt(), 0.24f)
            hiss(beat, 0.13f, 0.11f, 0.35f); hiss(beat * 3, 0.13f, 0.11f, 0.35f)
            for (slot in 0 until 8) if (r.nextFloat() < 0.88f) hiss(slot * beat / 2 + swing(slot), if (slot % 2 == 0) 0.035f else 0.022f, 0.022f, 1f)
        }

        /** Adds a sound of [len] samples. [pan]: 0 = left, 1 = right. */
        private inline fun add(from: Int, len: Int, pan: Float, f: (Int) -> Float) {
            val left = cos(pan * PI / 2).toFloat()
            val right = sin(pan * PI / 2).toFloat()
            for (i in 0 until minOf(len, mix.size / 2 - from)) { val v = f(i); mix[(from + i) * 2] += v * left; mix[(from + i) * 2 + 1] += v * right }
        }

        /** A long, wide tone that comes and goes slowly. */
        private fun pad(pitch: Int, len: Int, loud: Float, pan: Float) {
            // A chord of 2 bars is longer than the room that is left, so it ends with the room.
            val n = minOf(len, mix.size / 2)
            val up = RATE * 6 / 5
            val down = RATE * 3 / 2
            val a = step(hz(pitch)); val b = step(hz(pitch) * 1.0035); val c = step(hz(pitch) * 2.001)
            add(0, n, pan) { i ->
                val e = minOf(1f, i / up.toFloat(), (n - i) / down.toFloat())
                e * e * (3 - 2 * e) * loud * (s(i * a) + s(i * b) + 0.22f * s(i * c))
            }
        }

        private fun bass(from: Int, pitch: Int, len: Int, loud: Float) {
            val a = step(hz(pitch))
            val up = RATE / 40
            val down = len / 2
            add(from, len, 0.5f) { i -> minOf(1f, i / up.toFloat(), (len - i) / down.toFloat()) * loud * (s(i * a) + 0.18f * s(i * a * 2)) }
        }

        /** One note of the keys or of a bell. It dies away by itself. */
        private fun strike(from: Int, pitch: Int, loud: Float, pan: Float, voice: Voice) {
            val bell = voice == Voice.BELL
            val len = RATE * if (bell) 4 else 3
            val a = step(hz(pitch))
            val b = step(hz(pitch) * if (bell) 2.756 else 2.0)
            val fall = exp(-(if (bell) 1.3f else 1.7f) / RATE)
            val fall2 = exp(-(if (bell) 3.4f else 4.5f) / RATE)
            var e = loud
            var e2 = loud * 0.38f
            val end = RATE / 5
            add(from, len, pan) { i ->
                e *= fall; e2 *= fall2
                minOf(1f, i / 220f, (len - i) / end.toFloat()) * (e * s(i * a) + e2 * s(i * b))
            }
        }

        private fun kick(from: Int, loud: Float) {
            var phase = 0
            add(from, RATE * 3 / 10, 0.5f) { i ->
                val t = i / RATE.toFloat()
                phase += step(46.0 + 80 * exp(-t * 32))
                minOf(1f, i / 60f, (RATE * 0.3f - i) / 800f) * loud * exp(-t * 11) * s(phase)
            }
        }

        /** Noise: short and high for a hat, longer and dark for a brush. [bright]: 1 = only the high part. */
        private fun hiss(from: Int, loud: Float, sec: Float, bright: Float) {
            var low = 0f
            add(from, (RATE * sec * 5).toInt(), 0.55f) { i ->
                val w = r.nextFloat() * 2 - 1
                low += (w - low) * 0.3f
                minOf(1f, i / 40f) * loud * exp(-i / (RATE * sec)) * if (bright == 1f) w - low else low * (1 - bright) + w * bright * 0.5f
            }
        }
    }
}
