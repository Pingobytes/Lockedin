package com.lockedin.morning.learn

import com.google.android.gms.internal.mlkit_vision_text_common.zzxy
import com.google.android.gms.internal.mlkit_vision_text_common.zzya
import com.google.android.gms.internal.mlkit_vision_text_common.zzyc
import org.junit.Assert.assertEquals
import org.junit.Test

/** The names inside Google's library change with each version. This test fails if a line or a word has another type. */
class PhotoTypesTest {
    private fun word(t: String) = zzya(t, null, emptyList<Any>(), "en", 1f, 0f, emptyList<Any>())
    private fun line(vararg w: String) = zzyc(w.joinToString(" "), null, emptyList<Any>(), "en", w.map(::word), 1f, 0f)

    @Test fun linesAndWords() {
        val blocks = listOf(zzxy("", null, emptyList<Any>(), "en", listOf(line("3x", "=", "22"), line("x", "=", "9"))))
        assertEquals(listOf(listOf("3x = 22", "x = 9")), Photo.linesOf(blocks))
        assertEquals(listOf(listOf("3x", "=", "22"), listOf("x", "=", "9")), Photo.wordsOf(blocks).map { l -> l.map { it.first } })
    }

    /** Google's own classes must take the same types, or the test above proves nothing. */
    @Test fun sameTypesAsGoogle() {
        fun takes(outer: String, inner: Class<*>) = Class.forName("com.google.mlkit.vision.text.Text\$$outer").declaredConstructors.any { it.parameterTypes.first() == inner }
        assertEquals(listOf(true, true, true), listOf(takes("TextBlock", zzxy::class.java), takes("Line", zzyc::class.java), takes("Element", zzya::class.java)))
    }
}
