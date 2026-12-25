package com.lockedin.morning.ui.ease

import androidx.compose.foundation.focusable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import com.lockedin.morning.learn.ease.Ease

/** The text with its own size for formulas, or null if nothing changes. */
internal fun easeText(text: String): AnnotatedString? {
    val r = Ease.now
    if (r.maths == 100 || text.length > 4000) return null
    val f = Ease.formulas(text)
    if (f.isEmpty()) return null
    return buildAnnotatedString { append(text); f.forEach { addStyle(SpanStyle(fontSize = (r.maths / 100f).em), it.first, it.last + 1) } }
}

/** Gives a screen reader the learner's own spelling. */
internal fun Modifier.easeSay(text: String): Modifier {
    val say = Ease.now.say
    if (say.isEmpty()) return this
    val t = Ease.spoken(text, say)
    return if (t == text) this else semantics { contentDescription = t }
}

/** Lines or dots over a bar, so that categories differ without colour. Only if the learner wants it. */
internal object Hatch {
    fun androidx.compose.ui.graphics.drawscope.DrawScope.draw(kind: Int, at: androidx.compose.ui.geometry.Offset, box: androidx.compose.ui.geometry.Size) {
        if (!Ease.now.patterns) return
        val ink = androidx.compose.ui.graphics.Color.White.copy(alpha = .75f); val step = 9.dp.toPx(); val w = 2.dp.toPx()
        clipRect(at.x, at.y, at.x + box.width, at.y + box.height) {
            when (kind % 5) {
                0 -> {}
                1 -> { var x = -box.height; while (x < box.width) { drawLine(ink, androidx.compose.ui.geometry.Offset(at.x + x, at.y + box.height), androidx.compose.ui.geometry.Offset(at.x + x + box.height, at.y), w); x += step } }
                2 -> { var x = step / 2; while (x < box.width) { var y = step / 2; while (y < box.height) { drawCircle(ink, w, androidx.compose.ui.geometry.Offset(at.x + x, at.y + y)); y += step }; x += step } }
                3 -> { var x = step / 2; while (x < box.width) { drawLine(ink, androidx.compose.ui.geometry.Offset(at.x + x, at.y), androidx.compose.ui.geometry.Offset(at.x + x, at.y + box.height), w); x += step } }
                else -> { var y = step / 2; while (y < box.height) { drawLine(ink, androidx.compose.ui.geometry.Offset(at.x, at.y + y), androidx.compose.ui.geometry.Offset(at.x + box.width, at.y + y), w); y += step } }
            }
        }
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.hatch(kind: Int, at: androidx.compose.ui.geometry.Offset, box: androidx.compose.ui.geometry.Size) = with(Hatch) { draw(kind, at, box) }

/** The question of a page. With a screen reader, a button at the start of the page jumps here. */
@androidx.compose.runtime.Composable
internal fun QuestionText(text: String, style: androidx.compose.ui.text.TextStyle = androidx.compose.material3.MaterialTheme.typography.titleMedium) {
    val r = Ease.now
    androidx.compose.runtime.DisposableEffect(text) { Ease.questions++; onDispose { Ease.questions-- } }
    com.lockedin.morning.ui.theme.Text(text, Modifier.semantics { set(QuestionMark, true); heading() }.focusable(), style = style)
    if (r.plain) Ease.plain(text, r.terms)?.let { com.lockedin.morning.ui.main.DText("In simple words: $it") }
}

/** After an answer, the focus goes to the explanation if the learner wants that. */
@androidx.compose.runtime.Composable
internal fun AfterAnswer(content: @androidx.compose.runtime.Composable () -> Unit) {
    val f = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    val follow = Ease.now.follow
    androidx.compose.runtime.LaunchedEffect(Unit) { if (follow) runCatching { f.requestFocus() } }
    androidx.compose.foundation.layout.Box(Modifier.focusRequester(f).semantics(mergeDescendants = true) { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }.focusable()) { content() }
}

/** False until the voice or the screen reader had time to read [text]. */
@androidx.compose.runtime.Composable
internal fun heard(text: String): Boolean {
    val wait = Ease.now.waitSpeech && !com.lockedin.morning.core.Practice.on
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var ok by androidx.compose.runtime.remember(text, wait) { androidx.compose.runtime.mutableStateOf(!wait) }
    androidx.compose.runtime.DisposableEffect(text, wait) {
        if (!wait) return@DisposableEffect onDispose {}
        val ui = android.os.Handler(android.os.Looper.getMainLooper())
        val touch = ctx.getSystemService(android.view.accessibility.AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
        // A screen reader does not tell when it stops, so the app uses the length of the text.
        val voice = if (touch) null else com.lockedin.morning.core.Reader(ctx.applicationContext)
        voice?.say(text) { ui.post { ok = true } }
        ui.postDelayed({ ok = true }, if (touch) (Ease.hear(text) * 1000).toLong() else 60_000L)
        onDispose { voice?.close(); ui.removeCallbacksAndMessages(null) }
    }
    return ok
}
