package com.lockedin.morning.ui.video

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import com.lockedin.morning.learn.Script

/** The card of "Show me on my screen": its own words are not a part of the page. */
internal val GuideMark = SemanticsPropertyKey<Boolean>("Guide")

/** Finds the buttons, fields and sliders of a page by their words. [all] = also those of the guide (ui/video/Guide.kt). */
open class Finder(private val view: View, private val all: Boolean = true) {
    protected val w get() = view.width.toFloat()
    protected val h get() = view.height.toFloat()

    private fun root(): ViewRootForTest? {
        fun look(v: View): ViewRootForTest? = (v as? ViewRootForTest) ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { look(g.getChildAt(it)) } }
        return look(view)
    }

    private fun flat(n: SemanticsNode, out: MutableList<SemanticsNode> = mutableListOf()): List<SemanticsNode> { if (all || GuideMark !in n.config) { out += n; n.children.forEach { flat(it, out) } }; return out }

    /** All parts of the page, or of the dialog that is on top of it. */
    fun parts(merged: Boolean): List<SemanticsNode> {
        val o = root()?.semanticsOwner ?: return emptyList()
        val all = flat(if (merged) o.rootSemanticsNode else o.unmergedRootSemanticsNode)
        val top = all.lastOrNull { SemanticsProperties.IsDialog in it.config } ?: return all
        return flat(top)
    }

    fun words(n: SemanticsNode): List<String> = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    /** The place of a part, also if it is not on the screen. */
    fun full(n: SemanticsNode) = n.positionInRoot.let { Rect(it.x, it.y, it.x + n.size.width, it.y + n.size.height) }
    fun box(n: SemanticsNode) = n.boundsInRoot.takeIf { it.width > 1 && it.height > 1 } ?: full(n)

    fun match(what: String, nth: Int): SemanticsNode? {
        val hits = parts(false).mapNotNull { n -> words(n).map { Script.fit(it, what) }.filter { it >= 0 }.minOrNull()?.let { n to it } }.filter { it.first.size.width > 0 }
        val best = hits.minOfOrNull { it.second } ?: return null
        return hits.filter { it.second == best }.map { it.first }.sortedWith(compareBy({ (full(it).top / 8).toInt() }, { full(it).left })).getOrNull(nth - 1)
    }

    fun field(what: String, nth: Int): SemanticsNode? {
        val all = parts(true).filter { SemanticsActions.SetText in it.config }
        if (what.isEmpty()) return all.getOrNull(nth - 1)
        val hits = all.mapNotNull { n -> (words(n) + n.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()).map { Script.fit(it, what) }.filter { it >= 0 }.minOrNull()?.let { n to it } }
        val best = hits.minOfOrNull { it.second } ?: return null
        return hits.filter { it.second == best }.map { it.first }.getOrNull(nth - 1)
    }

    fun seen(n: SemanticsNode): Boolean {
        val f = full(n); val b = n.boundsInRoot
        val tall = minOf(f.height, h * 0.5f); val wide = minOf(f.width, w * 0.5f)
        return b.height >= tall * 0.95f && b.width >= wide * 0.95f && b.center.y in h * 0.1f..h * 0.93f
    }

    /** A slider: by its words, or the [nth] one. */
    fun slider(what: String, nth: Int): SemanticsNode? {
        val list = parts(true).filter { SemanticsActions.SetProgress in it.config }
        return if (what.isEmpty()) list.getOrNull(nth - 1) else list.filter { x -> words(x).any { Script.fit(it, what) >= 0 } }.getOrNull(nth - 1)
    }

    /** What a step of a script talks about. */
    fun target(a: Script.Act): SemanticsNode? = when (a.verb) { "type" -> field(a.what, a.n); "slide" -> slider(a.what, a.n); else -> match(a.what, a.n) }

    /** The largest list on the page, for a search further down. */
    fun list(): SemanticsNode? = parts(false).filter { SemanticsActions.ScrollBy in it.config && SemanticsProperties.VerticalScrollAxisRange in it.config }.maxByOrNull { it.size.height.toFloat() * it.size.width }
}
