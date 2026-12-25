package com.lockedin.morning.ui.kit

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange

/** A drag that starts on a thing moves it. A drag that starts beside it scrolls the page. */
internal suspend fun PointerInputScope.grab(hit: (Offset) -> Boolean, end: () -> Unit = {}, move: (Offset) -> Unit) = awaitEachGesture {
    val d = awaitFirstDown(); if (!hit(d.position)) return@awaitEachGesture
    d.consume(); drag(d.id) { val by = it.positionChange(); it.consume(); if (by != Offset.Zero) move(by) }; end()
}
