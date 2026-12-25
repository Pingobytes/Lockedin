package com.lockedin.morning.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Reads a text aloud, for the whole app: with the human voice ([Human]) if it is on the phone, else with the best voice of Android.
 * Only one text at a time: a new one stops the old one. The end comes on any thread, and not after [stop].
 */
class Reader(private val ctx: Context, private val sound: AudioAttributes = SPEECH, warm: Boolean = true) {
    enum class End { DONE, FAILED, NO_VOICE, NO_LANGUAGE }
    private val turn = AtomicInteger()
    @Volatile private var track: AudioTrack? = null

    init { if (warm) Human.warm(ctx) }

    /** [rate] 1 = normal, 0.6 = slowly. [who] = one of [Human.PEOPLE], or null = the person that you chose. */
    fun say(text: String, tag: String = "en-GB", rate: Float = 1f, who: Int? = null, end: (End) -> Unit = {}) {
        val lang = tag.substringBefore('-'); val clean = SayText.clean(com.lockedin.morning.learn.ease.Ease.spoken(text), lang); halt(clean)
        val my = turn.get()
        fun live() = turn.get() == my
        // The model needs a word. It says one letter badly, and the voice of Android says it well.
        if (!Human.on(ctx) || lang !in SayText.LANGS || clean.count { it.isLetterOrDigit() } < 3) { android(text, tag, rate, end); return }
        Human.run {
            if (!live()) return@run
            val who = who ?: Human.who(ctx); val q = LinkedBlockingQueue<ShortArray>(); var first = true
            try {
                for (p in SayText.parts(clean)) {
                    val s = Human.sound(ctx, p, lang, who) { !live() }
                    if (!live()) return@run
                    if (s == null) { if (first) android(text, tag, rate, end); return@run }
                    q.put(s)
                    if (first) { first = false; Thread({ play(q, rate, ::live) { if (live()) end(End.DONE) } }, "voice-out").start() }
                }
            } finally { q.put(EMPTY) }
        }
    }

    /** Makes the sound of a sentence that comes soon, so that it starts at once. */
    fun soon(text: String, tag: String = "en-GB") {
        val my = turn.get(); val lang = tag.substringBefore('-')
        if (!Human.on(ctx) || lang !in SayText.LANGS) return
        val clean = SayText.clean(text, lang)
        // It goes on when this sentence is the next one to speak.
        fun stale() = turn.get() != my && now != clean
        Human.run { SayText.parts(clean).firstOrNull()?.let { if (!stale()) Human.sound(ctx, it, lang, stale = ::stale) } }
    }

    private fun play(q: LinkedBlockingQueue<ShortArray>, rate: Float, live: () -> Boolean, end: () -> Unit) {
        val t = try {
            val f = AudioFormat.Builder().setSampleRate(Human.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()
            AudioTrack.Builder().setAudioAttributes(sound).setAudioFormat(f).setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(Human.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), Human.RATE / 2) * (if (rate > 1f) 2 else 1)).build()
        } catch (_: Exception) { end(); return }
        track = t
        try {
            if (rate != 1f) try { t.playbackParams = PlaybackParams().setSpeed(rate.coerceIn(0.4f, 2.5f)).setPitch(1f) } catch (_: Exception) {}
            t.play()
            var sent = 0L
            while (live()) {
                val s = q.take()
                if (s.isEmpty()) break
                var i = 0
                while (i < s.size && live()) { val n = t.write(s, i, minOf(2048, s.size - i)); if (n <= 0) break; i += n; sent += n }
                // A short rest between two sentences.
                if (live()) { val quiet = ShortArray(Human.RATE / 7); t.write(quiet, 0, quiet.size); sent += quiet.size }
            }
            // A track starts when its buffer is full, so silence comes after a very short sound. Then the last sound goes to the speaker.
            if (live()) ShortArray(t.bufferSizeInFrames).let { t.write(it, 0, it.size) }
            var still = 0; var last = -1
            while (live() && still < 40) { val at = t.playbackHeadPosition; if (at >= sent - Human.RATE / 8) break; if (at == last) still++ else still = 0; last = at; Thread.sleep(20) }
        } catch (_: Exception) {}
        finally { if (track === t) track = null; try { t.release() } catch (_: Exception) {} }
        end()
    }

    fun stop() = halt("")
    @Volatile private var now = ""
    private fun halt(next: String) {
        now = next; turn.incrementAndGet()
        track?.let { try { it.pause(); it.flush() } catch (_: Exception) {} }
        try { tts?.stop() } catch (_: Exception) {}
        waiting = null
    }
    fun close() { stop(); closed = true; try { tts?.shutdown() } catch (_: Exception) {}; tts = null }

    // ---------------------------------------------------------------- the voice of Android

    private val lock = Any()
    @Volatile private var closed = false
    @Volatile private var tts: TextToSpeech? = null
    @Volatile private var ready: Boolean? = null
    @Volatile private var waiting: (() -> Unit)? = null

    /** The best voice for a language. The search is slow, so it is done one time. */
    private val picked = HashMap<String, Voice?>()

    private fun android(text: String, tag: String, rate: Float, end: (End) -> Unit) {
        if (closed) return
        synchronized(lock) { if (ready == null) { waiting = { android(text, tag, rate, end) }; start(); return } }
        val t = tts
        if (ready != true || t == null) { end(End.NO_VOICE); return }
        val my = turn.get()
        if (!choose(t, tag)) { end(End.NO_LANGUAGE); return }
        t.setAudioAttributes(sound); t.setSpeechRate(rate)
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            fun over(id: String?, e: End) { if (id == "$my" && turn.get() == my) end(e) }
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) = over(id, End.DONE)
            @Deprecated("old") override fun onError(id: String?) = over(id, End.FAILED)
            override fun onError(id: String?, code: Int) = over(id, End.FAILED)
        })
        if (t.speak(text.take(TextToSpeech.getMaxSpeechInputLength() - 1), TextToSpeech.QUEUE_FLUSH, Bundle(), "$my") != TextToSpeech.SUCCESS) end(End.FAILED)
    }

    private fun start() { if (tts == null) tts = TextToSpeech(ctx.applicationContext, { s -> val go = synchronized(lock) { ready = s == TextToSpeech.SUCCESS; waiting.also { waiting = null } }; go?.invoke() }, engine()) }

    /** Takes the best voice of this language. False = the phone does not have the language. */
    private fun choose(t: TextToSpeech, tag: String): Boolean {
        val want = Locale.forLanguageTag(tag); val r = t.setLanguage(want)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return false
        if (tag in picked) picked[tag]?.let { if (it.name != t.voice?.name) t.voice = it } else try {
            val all = t.voices.orEmpty().associateBy { v -> One(v.name, code(v.locale), v.locale.country, v.quality, v.latency, v.isNetworkConnectionRequired, TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty()) }
            best(all.keys, t.voice?.name, code(want), want.country)?.let { all[it] }.let { picked[tag] = it; if (it != null && it.name != t.voice?.name) t.voice = it }
        } catch (_: Exception) {}
        return true
    }

    /** The voice of Android as a sound, for a file. It takes some time, so not on the main thread. Null = the phone has no voice for it. */
    fun take(text: String, tag: String = "en-GB", rate: Float = 1f, pitch: Float = 1f): ShortArray? {
        synchronized(lock) { if (ready == null) start() }
        for (i in 0 until 200) if (ready == null) Thread.sleep(50)
        val t = tts; if (ready != true || t == null || !choose(t, tag)) return null
        val f = File(ctx.cacheDir, "voice-${System.nanoTime()}.wav"); val over = CountDownLatch(1); var good = false; val id = "take-${System.nanoTime()}"
        try {
            t.setSpeechRate(rate); t.setPitch(pitch)
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(u: String?) {}
                override fun onDone(u: String?) { if (u == id) { good = true; over.countDown() } }
                @Deprecated("old") override fun onError(u: String?) { if (u == id) over.countDown() }
                override fun onError(u: String?, code: Int) { if (u == id) over.countDown() }
            })
            if (t.synthesizeToFile(text.take(TextToSpeech.getMaxSpeechInputLength() - 1), Bundle(), f, id) != TextToSpeech.SUCCESS) return null
            over.await(60, TimeUnit.SECONDS)
            return if (good) SayText.wav(f.readBytes(), Human.RATE) else null
        } catch (_: Exception) { return null } finally { t.setPitch(1f); f.delete() }
    }

    /** Some phones start with a simple voice of their maker. If you did not choose one in the settings of Android, the voice of Google speaks. */
    private fun engine(): String? {
        val own = try { Settings.Secure.getString(ctx.contentResolver, "tts_default_synth") } catch (_: Exception) { null }
        return if (!own.isNullOrEmpty()) null else GOOGLE.takeIf { try { ctx.packageManager.getPackageInfo(it, 0); true } catch (_: Exception) { false } }
    }
    private fun code(l: Locale) = try { l.isO3Language } catch (_: Exception) { l.language }

    /** A voice of Android. [net] = it sends the text to a server. [here] = its files are on the phone. */
    data class One(val name: String, val lang: String, val country: String, val quality: Int, val latency: Int, val net: Boolean, val here: Boolean)

    companion object {
        private const val GOOGLE = "com.google.android.tts"
        private val EMPTY = ShortArray(0)
        val SPEECH: AudioAttributes get() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        /** The best voice that keeps the text on the phone: the right country, then the quality, then the one that speaks [now]. */
        fun best(all: Collection<One>, now: String?, lang: String, country: String): One? =
            all.filter { it.lang == lang && it.here && !it.net }.maxWithOrNull(compareBy({ it.country.equals(country, true) || country.isEmpty() }, { it.quality }, { it.name == now }, { -it.latency }, { it.name }))
    }
}
