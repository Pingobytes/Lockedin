package com.lockedin.morning.core

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/** How loud a video is, ten times in each second. Two videos with the same introduction have the same print there. */
internal object SoundPrint {
    const val STEP_MS = 100

    fun read(ctx: Context, uri: Uri, seconds: Int = 150): FloatArray {
        val x = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            x.setDataSource(ctx, uri, null)
            val track = (0 until x.trackCount).firstOrNull { x.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return FloatArray(0)
            x.selectTrack(track)
            val f = x.getTrackFormat(track)
            val c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)!!); codec = c
            c.configure(f, null, null, 0); c.start()
            val sum = DoubleArray(seconds * 1000 / STEP_MS); val n = IntArray(sum.size)
            val info = MediaCodec.BufferInfo(); var fed = false; val end = seconds * 1_000_000L; val stop = System.currentTimeMillis() + 60_000
            while (System.currentTimeMillis() < stop) {
                if (!fed) { val i = c.dequeueInputBuffer(5000); if (i >= 0) { val got = x.readSampleData(c.getInputBuffer(i)!!, 0)
                    if (got < 0 || x.sampleTime > end) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true } else { c.queueInputBuffer(i, 0, got, x.sampleTime, 0); x.advance() } } }
                val o = c.dequeueOutputBuffer(info, 5000)
                if (o >= 0) {
                    val at = (info.presentationTimeUs / 1000 / STEP_MS).toInt()
                    if (info.size > 0 && at in sum.indices) { val s = c.getOutputBuffer(o)!!.order(java.nio.ByteOrder.nativeOrder()).asShortBuffer(); var i = s.position(); while (i < s.limit()) { sum[at] += abs(s.get(i).toInt()).toDouble(); n[at]++; i += 16 } }
                    c.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            return FloatArray(sum.size) { if (n[it] == 0) 0f else ln(1 + sum[it] / n[it]).toFloat() }
        } finally { runCatching { codec?.stop() }; codec?.release(); x.release() }
    }

    /** The longest part that is in both prints: start in [a], start in [b] and length, in steps. Null = less than [least] steps. */
    fun same(a: FloatArray, b: FloatArray, least: Int = 40, window: Int = 20): Triple<Int, Int, Int>? {
        var best: Triple<Int, Int, Int>? = null
        for (off in -(a.size - window)..(b.size - window)) {
            var run = 0
            var i = maxOf(0, -off)
            while (i + window <= a.size && i + off + window <= b.size) {
                if (like(a, i, b, i + off, window) > .93f) run += window / 4 else {
                    if (run > 0) best = longer(best, i - run, off, run + window - window / 4); run = 0
                }
                i += window / 4
            }
            if (run > 0) best = longer(best, i - run, off, run + window - window / 4)
        }
        return best?.takeIf { it.third >= least }
    }

    private fun longer(old: Triple<Int, Int, Int>?, at: Int, off: Int, n: Int) = if (old == null || n > old.third) Triple(at, at + off, n) else old

    /** 1 = the same shape. Silence is like nothing. */
    private fun like(a: FloatArray, i: Int, b: FloatArray, j: Int, n: Int): Float {
        var ma = 0f; var mb = 0f
        for (k in 0 until n) { ma += a[i + k]; mb += b[j + k] }
        ma /= n; mb /= n
        var ab = 0f; var aa = 0f; var bb = 0f
        for (k in 0 until n) { val x = a[i + k] - ma; val y = b[j + k] - mb; ab += x * y; aa += x * x; bb += y * y }
        if (aa < .02f * n || bb < .02f * n) return 0f
        return ab / sqrt(aa * bb)
    }
}
