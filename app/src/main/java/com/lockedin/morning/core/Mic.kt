package com.lockedin.morning.core

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.lockedin.morning.guard.StudyService
import kotlin.math.sqrt

/** The microphone for "Say it like them" and the talk coach. The sound stays in memory. Nothing is saved, and nothing is sent. */
class Mic(private val ctx: Context) {
    companion object {
        const val RATE = 44_100
        /** One piece is 50 milliseconds. */
        const val PIECE = RATE / 20
        /** Why you cannot use it now, or null. */
        fun blocked(ctx: Context): String? = when {
            StudyService.running -> "Stop silent study first. It uses the microphone."
            RecorderService.now.value != null -> "The class recorder uses the microphone. Stop it first."
            ctx.getSystemService(AudioManager::class.java)?.mode.let { it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION } -> "A call uses the microphone. Try again after the call."
            else -> null
        }
        fun level(a: ShortArray): Float { var s = 0.0; for (x in a) s += x * x.toDouble(); return sqrt(s / a.size.coerceAtLeast(1)).toFloat() / 32_768f }
    }

    @Volatile private var turn = 0

    /** [piece] gets each piece on a thread of its own. False from it = stop. [over] comes one time at the end, with null or the reason why it did not work. */
    @SuppressLint("MissingPermission")
    fun start(piece: (ShortArray) -> Boolean, over: (String?) -> Unit) {
        val my = ++turn
        blocked(ctx)?.let { over(it); return }
        Thread({
            var why: String? = "The microphone is busy. Close the other app that uses it, then try again."
            val room = maxOf(AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), PIECE * 8)
            val r = try { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, room) } catch (_: Exception) { null }
            try {
                if (r != null && r.state == AudioRecord.STATE_INITIALIZED) {
                    r.startRecording()
                    val a = ShortArray(PIECE)
                    while (turn == my) {
                        var n = 0; while (n < PIECE && turn == my) { val k = r.read(a, n, PIECE - n); if (k <= 0) break; n += k }
                        if (n < PIECE) { if (turn == my) break; why = null; break }
                        why = null
                        if (!piece(a.copyOf())) break
                    }
                    if (turn != my) why = null
                }
            } catch (_: Exception) {} finally { try { r?.stop() } catch (_: Exception) {}; r?.release() }
            over(why)
        }, "mic").start()
    }
    fun stop() { turn++ }
}

/** Plays a short sound from memory, and knows where it is. */
class Clip {
    private var t: AudioTrack? = null
    private var size = 1
    /** From 0 to 1, or -1 when nothing plays. */
    val at: Float get() { val x = t ?: return -1f; val p = try { x.playbackHeadPosition } catch (_: Exception) { return -1f }; return if (p >= size) -1f else p / size.toFloat() }
    fun play(a: ShortArray, rate: Int = Mic.RATE) {
        stop(); if (a.isEmpty()) return
        try {
            size = a.size
            t = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(a.size * 2)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).build().apply { write(a, 0, a.size); play() }
        } catch (_: Exception) { stop() }
    }
    fun stop() { try { t?.release() } catch (_: Exception) {}; t = null }
}
