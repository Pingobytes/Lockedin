package com.lockedin.morning.learn.kit

import android.content.Intent
import com.lockedin.morning.core.Time
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** What left this phone, and by which route. */
internal object Trail {
    @Serializable data class Out(val what: String, val route: String, val at: Long)

    val shelf = Shelf("share.trail", ListSerializer(Out.serializer())) { emptyList() }

    /** Always true, so that a caller can note and send in one step. */
    fun sent(what: String, route: String): Boolean {
        shelf.save((shelf.load() + Out(what, route, Time.now())).takeLast(200))
        return true
    }

    /** The Android share sheet, with a line in the history. Android does not tell which app you choose there. */
    fun chooser(i: Intent, title: String?): Intent {
        sent(title ?: when (i.type?.substringBefore('/')) { "video" -> "A video"; "audio" -> "A recording"; "image" -> "A picture"; else -> "A text" }, "Share sheet")
        return Intent.createChooser(i, title)
    }
}
