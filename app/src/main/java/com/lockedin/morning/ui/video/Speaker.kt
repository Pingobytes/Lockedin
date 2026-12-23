package com.lockedin.morning.ui.video

import android.content.Context
import com.lockedin.morning.core.Reader
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/** Reads the sentences of a mini video or a lesson. */
internal class Speaker(ctx: Context) {
    private val reader by lazy { Reader(ctx, warm = false) }
    private var end: CompletableDeferred<Unit>? = null

    fun say(t: String) {
        end?.complete(Unit)
        if (t.isEmpty()) return
        val e = CompletableDeferred<Unit>(); end = e
        reader.say(t) { e.complete(Unit) }
    }
    /** Makes the sound of a sentence that comes next, so that it starts at once. */
    fun soon(t: String) { if (t.isNotEmpty()) reader.soon(t) }
    /** A sentence is not over yet. */
    val busy get() = end?.isActive == true
    /** Waits until the sentence is over. */
    suspend fun done() { withTimeoutOrNull(15_000) { end?.await() } }
    fun stop() { if (end != null) { end?.complete(Unit); reader.stop() } }
    fun close() { if (end != null) { stop(); reader.close() } }
}
