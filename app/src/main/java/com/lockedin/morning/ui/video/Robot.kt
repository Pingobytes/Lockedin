package com.lockedin.morning.ui.video

import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import com.lockedin.morning.core.Practice

/**
 * The robot check on GitHub: it opens a page with practice files and taps everything that it can tap, like a person who
 * wants to break it. A crash ends the process, and the last line "TAP" in the log says which button did it. It also
 * writes down buttons with no name, very small buttons, buttons that do nothing and words that are cut off.
 */
internal class Robot(private val d: Director, private val show: Show, private val dp: Float) {
    companion object {
        const val ID = "robot@"
        private const val TAPS = 24
        private const val MS = 26_000L
        /** On how many pages it tapped a word. The same button at the top of every page needs only a few taps. */
        private val met = mutableMapOf<String, Int>()
    }

    private val notes = linkedSetOf<String>()
    private fun name(n: SemanticsNode) = d.words(n).filter { it.isNotBlank() }.joinToString(" / ").replace('\n', ' ').take(60)
    private fun at() = if (show.scene.isNotEmpty()) show.scene else Practice.at
    private fun words() = d.parts(false).flatMap { d.words(it) }.filter { it.isNotBlank() }

    /** All that a person can see change. */
    private fun look() = buildString {
        append(at()).append(show.stage.messages).append(show.stage.layers.size).append(show.sharing).append(show.asks != null)
        d.parts(false).forEach { n -> val c = n.config
            d.words(n).forEach { append(it) }; append(c.getOrNull(SemanticsProperties.EditableText)?.text).append(c.getOrNull(SemanticsProperties.ToggleableState)).append(c.getOrNull(SemanticsProperties.Selected))
            append(c.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.current).append(c.getOrNull(SemanticsProperties.StateDescription)).append(c.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value?.invoke())
        }
    }

    private fun faults() {
        for (n in d.parts(true)) {
            val c = n.config
            if (SemanticsActions.OnClick !in c || n.size.width == 0 || SemanticsActions.SetText in c) continue
            val f = d.full(n)
            // The dark part around a dialog, and the dialog itself, take touches too. They are not buttons.
            if (f.width > 250 * dp && f.height > 250 * dp) continue
            if (name(n).isEmpty() && c.getOrNull(SemanticsProperties.StateDescription).isNullOrBlank() && !inside(n)) notes += "no name: ${c.getOrNull(SemanticsProperties.Role) ?: "a button"} at ${(f.left / dp).toInt()},${(f.top / dp).toInt()}, ${(f.width / dp).toInt()} x ${(f.height / dp).toInt()} dp"
            else if ((f.height < 16 * dp || f.width < 16 * dp) && notes.count { it.startsWith("small") } < 6) notes += "small: \"${name(n)}\" ${(f.width / dp).toInt()} x ${(f.height / dp).toInt()} dp"
        }
        for (n in d.parts(false)) {
            val out = mutableListOf<TextLayoutResult>()
            n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
            // "hasVisualOverflow" is true for a part of a pixel too: count only what a person can see.
            out.firstOrNull()?.let { t ->
                val p = t.multiParagraph; val o = t.layoutInput.overflow
                if (o != TextOverflow.Ellipsis && o != TextOverflow.Visible && (p.didExceedMaxLines || p.height > t.size.height + 3 * dp || (0 until p.lineCount).any { p.getLineWidth(it) > t.size.width + 3 * dp }))
                    notes += "cut: \"${t.layoutInput.text.text.take(60)}\""
            }
        }
    }
    /** A part of a button that has a name, for example the ring of a check box in a row. */
    private fun inside(n: SemanticsNode): Boolean { var p = n.parent; var k = 0; while (p != null && k++ < 3) { if (SemanticsActions.OnClick in p.config && name(p).isNotEmpty()) return true; p = p.parent }; return false }

    /** What it can still do on this page. The same words can be there more than once: at most two of them. */
    private fun todo(done: Map<String, Int>, low: Boolean = false): Pair<SemanticsNode, String>? = d.parts(true).filter { n ->
        val c = n.config
        (SemanticsActions.OnClick in c || SemanticsActions.SetText in c || SemanticsActions.SetProgress in c) && SemanticsProperties.Disabled !in c && n.size.width > 0 && (d.seen(n) || low && n.boundsInRoot.let { it.height > 12 * dp && it.height >= d.full(n).height * 0.9f })
    }.map { it to "${name(it)}|${it.config.getOrNull(SemanticsProperties.Role)}|${SemanticsActions.SetText in it.config}" }
        .filter { (_, k) -> k.substringBefore('|') != "Back" && (met[k] ?: 0) < 4 }
        .groupBy { it.second }.mapNotNull { (k, l) -> l.getOrNull(done[k] ?: 0)?.takeIf { (done[k] ?: 0) < 2 } }.minByOrNull { d.full(it.first).top }

    /** Puts everything away that the tap opened, and goes back to [page]. */
    private suspend fun home(page: String, route: String) {
        var t = 0
        while (t++ < 5) {
            if (show.asks != null) { val a = show.asks; show.asks = null; a?.done?.invoke(false); d.nap(200, true) }
            else if (show.sharing) { show.sharing = false; d.nap(150, true) }
            else if (show.stage.layers.isNotEmpty()) { d.leave(); d.nap(260, true) }
            else break
        }
        if (show.stage.layers.isNotEmpty()) d.match("Cancel", 1)?.let { d.tap(d.box(it).center) }
        if (at() == page) return
        d.leave(); d.nap(320, true)
        if (at() != page) { show.scene = ""; show.go(route); d.nap(700, true) }
    }

    suspend fun page(route: String) {
        d.nap(500, true)
        val page = at(); val start = System.currentTimeMillis()
        if (words().isEmpty()) { d.nap(1200, true); if (words().isEmpty()) d.trouble += "the page $route is empty" }
        faults()
        val done = mutableMapOf<String, Int>(); var taps = 0; var turns = 0
        while (taps < TAPS && System.currentTimeMillis() - start < MS) {
            val (n, key) = todo(done) ?: if (turns++ < 8 && d.swipe(0.7f, quick = true)) { faults(); continue }
                // At the end: a button at the edge of the screen, where a page has no more room to scroll.
                else todo(done, low = true) ?: break
            done[key] = (done[key] ?: 0) + 1; if (done[key] == 1) met[key] = (met[key] ?: 0) + 1
            val c = n.config; val what = name(n); taps++
            Log.i("Video", "TAP $route: ${what.ifEmpty { "no name" }}")
            val before = look()
            when {
                SemanticsActions.SetText in c -> { c[SemanticsActions.SetText].action?.invoke(AnnotatedString("12")); d.nap(200, true); continue }
                SemanticsActions.SetProgress in c -> c.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.range?.let { r ->
                    c[SemanticsActions.SetProgress].action?.invoke(r.start); d.nap(120, true); c[SemanticsActions.SetProgress].action?.invoke(r.endInclusive); d.nap(120, true); continue
                }
                else -> d.tap(d.box(n).let { Offset(it.center.x, it.center.y) })
            }
            if (look() == before) { d.nap(500, true); if (look() == before && c.getOrNull(SemanticsProperties.Role) == Role.Button) notes += "nothing happens: \"$what\"" }
            if (at() != page || show.stage.layers.isNotEmpty() || show.asks != null || show.sharing) {
                if (words().isEmpty()) { d.nap(1200, true); if (words().isEmpty()) d.trouble += "an empty page after \"$what\"" }
                faults()
                home(page, route)
            }
        }
        notes.forEach { Log.i("Video", "NOTE $route: $it") }
        Log.i("Video", "TAPS $route: $taps")
    }
}
