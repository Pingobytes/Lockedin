package com.lockedin.morning.core

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Short voice clips. They stay in the private storage of the app until the learner deletes them. */
internal class VoiceClip(private val ctx: Context) {
    private var rec: MediaRecorder? = null
    private var play: MediaPlayer? = null
    private var name = ""

    companion object {
        const val MAX_MS = 120_000
        fun file(ctx: Context, name: String) = File(File(ctx.applicationContext.filesDir, "voice").apply { mkdirs() }, name)
        fun delete(ctx: Context, name: String) { if (name.isNotEmpty()) file(ctx, name).delete() }

        /** The sound for another phone. Without the key it is only noise. */
        fun seal(ctx: Context, name: String, key: ByteArray): ByteArray { val iv = ByteArray(12).also { java.security.SecureRandom().nextBytes(it) }; return iv + Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)) }.doFinal(file(ctx, name).readBytes()) }

        fun open(ctx: Context, name: String, data: ByteArray, key: ByteArray): Boolean = runCatching { file(ctx, name).writeBytes(Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, data, 0, 12)) }.doFinal(data, 12, data.size - 12)) }.isSuccess
    }

    /** Returns why it did not start, or null. */
    fun record(full: () -> Unit): String? {
        Mic.blocked(ctx)?.let { return it }
        quiet()
        val n = "voice-${System.currentTimeMillis()}.m4a"
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC); r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16_000); r.setAudioEncodingBitRate(32_000); r.setMaxDuration(MAX_MS); r.setOutputFile(file(ctx, n).path)
            r.setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) full() }
            r.prepare(); r.start(); rec = r; name = n; null
        } catch (_: Exception) { r.release(); file(ctx, n).delete(); "The microphone is not free. Close the other app that uses it." }
    }

    /** Returns the name of the file, or null when the clip is too short. */
    fun stop(): String? { val r = rec ?: return null; rec = null; val ok = runCatching { r.stop() }.isSuccess; r.release(); return if (ok) name else { file(ctx, name).delete(); null } }

    fun play(n: String, over: () -> Unit = {}): Boolean {
        quiet()
        return runCatching { play = MediaPlayer().apply { setDataSource(file(ctx, n).path); setOnCompletionListener { over() }; prepare(); start() } }.isSuccess
    }

    fun quiet() { runCatching { play?.release() }; play = null }

    fun close() { stop()?.let { delete(ctx, it) }; quiet() }
}
