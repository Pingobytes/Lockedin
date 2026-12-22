package com.lockedin.morning.learn

/** The numbers of a study film: when to take a picture and how to draw it. No Android here, so that tests can check it. */
object Film {
    const val FPS = 24
    /** 20 seconds of film for a full session. */
    const val FRAMES = 20 * FPS
    /** The end picture stays for one and a half seconds. */
    const val END = 36
    const val LONG = 1280
    const val SHORT = 720

    /** Study time between two pictures. A long session gets fewer pictures an hour, so each film is 20 seconds. */
    fun everyMs(goalSec: Int): Long = (goalSec * 1000L / FRAMES).coerceAtLeast(500L)

    /** One picture: its number, how many degrees to turn it, and the study time (seconds) when it was taken. */
    data class Shot(val n: Int, val turn: Int, val sec: Int) { val file get() = "%06d_%d_%d.jpg".format(java.util.Locale.ROOT, n, turn, sec) }
    fun shot(file: String): Shot? = Regex("(\\d+)_(\\d+)_(\\d+)\\.jpg").matchEntire(file)?.destructured?.let { (n, t, s) -> Shot(n.toInt(), t.toInt(), s.toInt()) }

    /** How to turn a picture of the camera so that it stands upright. [device] = how the phone is turned (0, 90, 180, 270). */
    fun turn(sensor: Int, device: Int, front: Boolean): Int = if (front) (sensor + device) % 360 else (sensor - device + 360) % 360

    /** The size of the film: as the phone stood for the first picture. */
    fun size(w: Int, h: Int, turn: Int): Pair<Int, Int> = if ((if (turn % 180 == 0) w > h else h > w)) LONG to SHORT else SHORT to LONG

    /** How much bigger to draw [w] x [h], so that it covers [toW] x [toH]. */
    fun cover(w: Int, h: Int, toW: Int, toH: Int): Float = maxOf(toW / w.toFloat(), toH / h.toFloat())

    /** The YUV numbers of a colour (BT.601, as films use them). */
    fun y(c: Int): Int = ((66 * (c shr 16 and 255) + 129 * (c shr 8 and 255) + 25 * (c and 255) + 128) shr 8) + 16
    fun u(c: Int): Int = ((-38 * (c shr 16 and 255) - 74 * (c shr 8 and 255) + 112 * (c and 255) + 128) shr 8) + 128
    fun v(c: Int): Int = ((112 * (c shr 16 and 255) - 94 * (c shr 8 and 255) - 18 * (c and 255) + 128) shr 8) + 128

    /** A finished film. Its name holds the facts: when, how long, and the subject. */
    data class Made(val at: Long, val sec: Int, val subject: String) {
        val file get() = "${at}_${sec}_${java.net.URLEncoder.encode(subject.take(40), "UTF-8")}.mp4"
    }
    fun made(file: String): Made? = Regex("(\\d+)_(\\d+)_(.*)\\.mp4").matchEntire(file)?.destructured?.let { (a, s, n) ->
        Made(a.toLong(), s.toInt(), try { java.net.URLDecoder.decode(n, "UTF-8") } catch (_: Exception) { n })
    }
}
