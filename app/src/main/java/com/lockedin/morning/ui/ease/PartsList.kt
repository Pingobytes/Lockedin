package com.lockedin.morning.ui.ease

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.lockedin.morning.learn.ease.Parts
import com.lockedin.morning.ui.kit.Link
import com.lockedin.morning.ui.theme.LowMotion
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.video.GuideMark
import kotlinx.coroutines.delay

/** A movement that never ends, or a steady value for people who want no movement. */
@Composable
internal fun steady(from: Float, to: Float, spec: InfiniteRepeatableSpec<Float>, rest: Float): State<Float> =
    if (LowMotion.current) remember(rest) { mutableFloatStateOf(rest) } else rememberInfiniteTransition(label = "loop").animateFloat(from, to, spec, label = "loop")

/** The parts of a picture as a list. Each part tells what is around it. */
@Composable
internal fun PartsList(all: List<Parts.Part>, open: Boolean = false) {
    if (all.isEmpty()) return
    var on by remember { mutableStateOf(open) }
    var at by remember(all.map { it.name }) { mutableIntStateOf(0) }
    if (!on) { Link("Read the picture part by part (${all.size})") { on = true }; return }
    val p = all[at.coerceIn(all.indices)]
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(extra.card).padding(14.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) { Text("${at + 1} of ${all.size} · ${p.name}", style = MaterialTheme.typography.titleMedium); Text(Parts.around(p, all), color = extra.muted) }
        Row { Link("Previous", at > 0) { at-- }; Link("Next", at < all.lastIndex) { at++ }; Link("Close") { on = false } }
    }
}

/** Draws or drags with taps: first the start, then the next points, then Go. It works on each page, because it makes a normal touch for the page below. */
@Composable
internal fun BoxScope.TapDrag(end: () -> Unit) {
    val view = LocalView.current
    val p = remember { mutableStateListOf<Offset>() }
    var go by remember { mutableStateOf(false) }
    var w by remember { mutableIntStateOf(0) }
    LaunchedEffect(go) { if (go) { delay(80); drag(view, p.toList()); p.clear(); go = false } }
    if (!go) Canvas(Modifier.fillMaxSize().padding(bottom = 120.dp).semantics { contentDescription = "Tap the start and then the next points"; set(GuideMark, true) }.pointerInput(Unit) { w = size.width; detectTapGestures { p += it } }) {
        p.zipWithNext().forEach { (a, b) -> drawLine(Color.Black, a, b, 9.dp.toPx()); drawLine(Color(0xffffd54a), a, b, 5.dp.toPx()) }
        p.forEachIndexed { i, o -> drawCircle(Color.Black, 14.dp.toPx(), o); drawCircle(if (i == 0) Color(0xff7dd87d) else Color(0xffffd54a), 11.dp.toPx(), o) }
    }
    Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(8.dp).clip(RoundedCornerShape(18.dp)).background(extra.cardHigh).padding(10.dp).semantics { set(GuideMark, true) }) {
        Text(when (p.size) { 0 -> "Tap the thing that you want to move."; 1 -> "Tap where it must go."; else -> "Tap Go, or add more points." })
        val step = 12.dp
        val d = with(androidx.compose.ui.platform.LocalDensity.current) { step.toPx() }
        if (p.isNotEmpty()) Row { listOf("←" to Offset(-d, 0f), "→" to Offset(d, 0f), "↑" to Offset(0f, -d), "↓" to Offset(0f, d)).forEach { (t, o) -> Link(t) { p[p.lastIndex] = p.last() + o } } }
        Row { Link("Go", p.size >= 2) { go = true }; Link("Remove point", p.isNotEmpty()) { p.removeAt(p.lastIndex) }; Link("Close") { end() } }
    }
}

private suspend fun drag(view: View, p: List<Offset>) {
    val from = SystemClock.uptimeMillis()
    fun send(kind: Int, o: Offset) { val e = MotionEvent.obtain(from, SystemClock.uptimeMillis(), kind, o.x, o.y, 0); view.dispatchTouchEvent(e); e.recycle() }
    send(MotionEvent.ACTION_DOWN, p[0]); delay(60)
    p.zipWithNext().forEach { (a, b) -> for (i in 1..16) { send(MotionEvent.ACTION_MOVE, a + (b - a) * (i / 16f)); delay(12) } }
    send(MotionEvent.ACTION_UP, p.last())
}
