package com.lockedin.morning.ui.video

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** The voice of the phone reads the sentences. */
internal class Speaker(ctx: Context) {
    private var ok = false
    private var end: CompletableDeferred<Unit>? = null
    private var first = ""
    private val tts: TextToSpeech = TextToSpeech(ctx.applicationContext) { s -> ok = s == TextToSpeech.SUCCESS; if (ok) { setUp(); if (first.isNotEmpty()) say(first) } }

    private fun setUp() {
        tts.language = Locale.UK
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { end?.complete(Unit) }
            @Deprecated("old") override fun onError(id: String?) { end?.complete(Unit) }
        })
    }

    fun say(t: String) {
        first = t
        if (!ok || t.isEmpty()) return
        first = ""
        end?.complete(Unit); end = CompletableDeferred()
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "say")
    }
    /** A sentence is not over yet. */
    val busy get() = end?.isActive == true
    /** Waits until the sentence is over. */
    suspend fun done() { withTimeoutOrNull(12_000) { end?.await() } }
    fun stop() { end?.complete(Unit); try { tts.stop() } catch (_: Exception) {} }
    fun close() { stop(); try { tts.shutdown() } catch (_: Exception) {} }
}
