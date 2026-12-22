package com.lockedin.morning.learn

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.lockedin.morning.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The AI that is already on some phones: Gemini Nano, in Android's AICore. It is free, needs no key and no internet,
 * and the text never leaves the phone. It is smaller than the online ones, so [Ai] asks it last.
 */
object Nano {
    enum class State { NONE, CAN_DOWNLOAD, DOWNLOADING, READY }
    const val NAME = "Phone AI"

    private val s get() = App.settings
    private val one = Mutex()
    private var client: GenerativeModel? = null
    private var checked = false

    /** Main switch on, and the model was on the phone at the last look. */
    val on get() = s.nanoOn && s.nanoHere

    private fun model(): GenerativeModel = client ?: run {
        // Started here and not at each app start (see the manifest).
        com.google.mlkit.common.MlKit.initialize(App.ctx)
        Generation.getClient().also { client = it }
    }

    suspend fun check(): State = try {
        when (model().checkStatus()) {
            FeatureStatus.AVAILABLE -> State.READY
            FeatureStatus.DOWNLOADABLE -> State.CAN_DOWNLOAD
            FeatureStatus.DOWNLOADING -> State.DOWNLOADING
            else -> State.NONE
        }.also { s.nanoHere = it == State.READY }
    } catch (e: CancellationException) { throw e }
    catch (e: Throwable) { android.util.Log.w("LockedIn", "phone ai", e); s.nanoHere = false; State.NONE }

    /** One look each time that the app starts. */
    suspend fun checkOnce() { if (!checked && s.nanoOn) { checked = true; check() } }

    /** Downloads the model. [onMb] gets the megabytes so far. Returns an error, or null. */
    suspend fun download(onMb: (Int) -> Unit): String? = try {
        var error: String? = null
        model().download().collect { d ->
            when (d) {
                is DownloadStatus.DownloadProgress -> onMb((d.totalBytesDownloaded / 1_000_000).toInt())
                is DownloadStatus.DownloadFailed -> error = why(d.e)
                else -> {}
            }
        }
        check()
        error
    } catch (e: CancellationException) { throw e }
    catch (e: Exception) { why(e) }

    /** Characters of a prompt that fit, when the answer also needs room. One token is about 3 to 4 characters. */
    fun room(tokens: Int): Int = (tokens - if (tokens >= 8_000) 3_500 else 1_400).coerceAtLeast(1_000) * 3

    /** Too long: the start and the end stay, because the instructions are there. */
    fun cut(prompt: String, max: Int): String = if (prompt.length <= max) prompt else prompt.take(max * 6 / 10) + "\n…\n" + prompt.takeLast(max * 4 / 10 - 3)

    fun limit(): Int = s.nanoLimit

    /** Blocking. Android lets an app use it only while you see the app. */
    fun ask(prompt: String, jpeg: ByteArray? = null): String = runBlocking {
        if (!ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) throw Exception("works only while the app is open")
        one.withLock {
            val m = model()
            try { s.nanoLimit = m.getTokenLimit() } catch (e: CancellationException) { throw e } catch (_: Exception) {}
            val pic = jpeg?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }
            var last: Exception? = null
            for (wait in listOf(0L, 2_000L, 6_000L)) {
                delay(wait)
                try {
                    val words = TextPart(cut(prompt, room(s.nanoLimit)))
                    val r = m.generateContent(if (pic == null) generateContentRequest(words) { temperature = 0.3f } else generateContentRequest(ImagePart(pic), words) { temperature = 0.1f })
                    val t = r.candidates.firstOrNull()?.text.orEmpty().trim()
                    if (t.isNotEmpty()) return@withLock t
                    last = Exception("empty reply")
                } catch (e: CancellationException) { throw e }
                catch (e: GenAiException) { last = Exception(why(e)); if (e.errorCode != GenAiException.ErrorCode.BUSY) break }
            }
            throw last ?: Exception("no answer")
        }
    }

    private fun why(e: Throwable): String = when ((e as? GenAiException)?.errorCode) {
        GenAiException.ErrorCode.BUSY -> "is busy. Try again in a minute"
        GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED -> "has done a lot today and rests to save the battery"
        GenAiException.ErrorCode.BACKGROUND_USE_BLOCKED -> "works only while the app is open"
        GenAiException.ErrorCode.REQUEST_TOO_LARGE -> "cannot read a text this long"
        GenAiException.ErrorCode.NOT_ENOUGH_DISK_SPACE -> "needs more free space on the phone"
        GenAiException.ErrorCode.NEEDS_SYSTEM_UPDATE -> "needs a system update of the phone"
        else -> e.message?.take(120) ?: "no answer"
    }
}
