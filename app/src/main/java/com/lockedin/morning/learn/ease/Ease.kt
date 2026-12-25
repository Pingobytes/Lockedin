package com.lockedin.morning.learn.ease

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lockedin.morning.learn.kit.Shelf
import kotlinx.serialization.Serializable

/** How the app looks, sounds and reacts for one person. All parts of the app read [now]. */
internal object Ease {
    @Serializable
    data class Rules(
        val ruler: Boolean = false,
        /** Height of the clear band, in lines of text. */
        val band: Int = 2,
        val outline: Boolean = false,
        /** The longest way that a page may slide, in dp. */
        val slide: Int = 200,
        /** Milliseconds after a new question in which a quiz option takes no tap. */
        val tapWait: Int = 0,
        /** Go to the explanation after an answer. */
        val follow: Boolean = false,
        /** Size of formulas, in percent of the text around them. */
        val maths: Int = 100,
        val patterns: Boolean = false,
        val calm: Boolean = false,
        val waitSpeech: Boolean = false,
        val plain: Boolean = false,
        val terms: Set<String> = emptySet(),
        /** Words that the voice says wrongly, and how to write them for the voice. */
        val say: Map<String, String> = emptyMap(),
        /** Sound name → "vibrate", "light", "both". */
        val cues: Map<String, String> = emptyMap(),
        val stages: Boolean = false,
        val panel: Boolean = false,
        val tour: Boolean = false,
        val toured: Set<String> = emptySet(),
        /** Show a small picture before a setting changes. */
        val preview: Boolean = false,
        val steps: Boolean = false,
        /** Size of all text in this app, in percent of the phone setting. */
        val text: Int = 100,
        /** A bar with actions when text is selected. */
        val dock: Boolean = false,
        /** The place of the thumb, as parts of the width and the height. Empty = off. */
        val thumb: List<Float> = emptyList(),
        val pads: List<String> = listOf("find", "study", "review"),
        /** The order in which Back closes the layers. */
        val back: List<String> = LAYERS,
        val wayBack: Boolean = true,
        // Own captions over a video.
        val captions: Boolean = false,
        val capPlace: String = "Bottom",
        val capShade: Int = 70,
        val capHold: Int = 4,
        val capSize: Int = 18,
    )

    val LAYERS = listOf("Text bar", "Walkthrough", "Comfort panel", "Hidden parts", "Reading ruler")

    val shelf = Shelf("ease", Rules.serializer()) { Rules() }

    private val state by lazy { mutableStateOf(runCatching { shelf.load() }.getOrElse { Rules() }) }
    val now: Rules get() = state.value
    fun set(r: Rules) { state.value = r; shelf.save(r) }
    /** Reads the saved rules again, for example after a restore. */
    fun refresh() { state.value = shelf.load() }

    /** Counts the presses of the hint key. */
    var hints by mutableIntStateOf(0)
    /** How many questions the page shows now. */
    var questions by mutableIntStateOf(0)
    /** True while a page with a time limit is open. */
    var timed by mutableIntStateOf(0)
    /** True while the finger draws on a page that is full of drawing. */
    var drawing by mutableIntStateOf(0)
    /** Counts the moments when the edge of the screen lights up. */
    var lights by mutableIntStateOf(0)

    private var last = 0L
    /** False = this tap comes too soon after the one before it. */
    fun tap(at: Long = android.os.SystemClock.elapsedRealtime()): Boolean { val ok = now.tapWait == 0 || at - last >= now.tapWait; if (ok) last = at; return ok }

    // Private parts of a screenshot

    private val secret = Regex("""\S+@\S+|\b[A-Za-z0-9_-]{16,}\b|\b\d[\d ./-]{5,}\d\b|(?i)\b(password|key|code|token|name|email|address|phone)\b\s*[:·]\s*\S+""")
    fun private(text: String) = secret.containsMatchIn(text)

    // Formulas in text

    private val formula = Regex("""(?:(?<![\p{L}\p{N}])[\p{L}\p{N}²³√π().,]{1,8}\s*[=+×÷*/^<>≤≥±−]\s*)+[-−]?[\p{L}\p{N}²³√π().,]{1,8}(?![\p{L}\p{N}])""")

    /** The places of formulas. A date, a path or "and/or" is not a formula. */
    fun formulas(text: String): List<IntRange> = formula.findAll(text).filter { m -> val v = m.value; v.any { it in "=^×÷≤≥±²³√" } || v.any { it.isDigit() } && v.any { it in "+−<>" } }.map { it.range }.toList()

    // The voice

    /** Puts the learner's own spelling in the place of words that a voice says wrongly. */
    fun spoken(text: String, say: Map<String, String> = now.say): String {
        if (say.isEmpty()) return text
        var t = text
        say.forEach { (w, s) -> if (w.isNotBlank()) t = Regex((if (w.first().isLetterOrDigit()) "(?<![\\p{L}\\p{N}])" else "") + Regex.escape(w) + if (w.last().isLetterOrDigit()) "(?![\\p{L}\\p{N}])" else "", RegexOption.IGNORE_CASE).replace(t, Regex.escapeReplacement(s)) }
        return t
    }

    // Simple words

    private val simple = listOf(
        "evaluate" to "say how good or bad", "justify" to "give reasons for", "hypothesise" to "make a careful guess", "hypothesis" to "careful guess that you can test", "infer" to "work out from the facts",
        "demonstrate" to "show", "illustrate" to "show with an example", "determine" to "find out", "utilise" to "use", "utilize" to "use", "subsequently" to "after that", "prior to" to "before", "approximately" to "about",
        "sufficient" to "enough", "consequently" to "so", "commence" to "start", "terminate" to "end", "assess" to "check how good", "analyse" to "look at each part of", "analyze" to "look at each part of",
        "summarise" to "say in a few words", "summarize" to "say in a few words", "outline" to "give the main points of", "distinguish" to "say how they are different:", "derive" to "get step by step", "annotate" to "write notes on",
        "elaborate" to "say more", "substantiate" to "prove with facts", "synthesise" to "put together", "contrast" to "say what is different", "verify" to "check", "preceding" to "earlier", "respectively" to "in the same order",
        "facilitate" to "help", "acquire" to "get", "numerous" to "many", "additional" to "more", "initial" to "first", "obtain" to "get", "in order to" to "to", "with respect to" to "about",
    )

    /** Instruction words in simple words. Null = nothing to change. Words in [keep] are technical and stay. */
    fun plain(text: String, keep: Set<String> = emptySet()): String? {
        var t = text
        simple.forEach { (w, s) -> if (w !in keep) t = Regex("(?i)\\b$w\\b").replace(t) { m -> if (m.value[0].isUpperCase()) s.replaceFirstChar(Char::uppercase) else s } }
        return t.takeIf { it != text }
    }

    // Vibrations

    val SOUNDS = listOf("Timer ends", "Study session ends", "Lesson stage", "Right answer", "Wrong answer")

    /** Milliseconds: wait, vibrate, wait, vibrate … Each stage of a lesson has its own feeling. */
    fun pattern(stage: String): LongArray = when (stage) {
        "Picking" -> longArrayOf(0, 60)
        "Video" -> longArrayOf(0, 260)
        "Quiz" -> longArrayOf(0, 60, 90, 60)
        "Explain" -> longArrayOf(0, 60, 90, 60, 90, 60)
        "Done" -> longArrayOf(0, 260, 120, 60, 90, 60)
        "Right answer" -> longArrayOf(0, 40, 60, 40)
        "Wrong answer" -> longArrayOf(0, 180)
        else -> longArrayOf(0, 200, 150, 200)
    }

    /** Seconds that a person needs to hear [text] at a normal speed of a screen reader. */
    fun hear(text: String) = (text.length / 15f + 1f).coerceIn(2f, 60f)

    // One switch

    /** The next part that the switch would choose. Empty lists stay at -1. */
    fun scan(at: Int, size: Int) = if (size <= 0) -1 else (at + 1) % size

    /** The best place for a round button: the middle of the points that the thumb reached, away from the edges. */
    fun reach(points: List<Pair<Float, Float>>): List<Float> = if (points.size < 5) emptyList() else {
        val x = points.map { it.first }.sorted(); val y = points.map { it.second }.sorted()
        listOf(x[x.size / 2].coerceIn(.12f, .88f), y[y.size / 2].coerceIn(.3f, .9f))
    }

    // Layout check

    data class Box(val name: String, val l: Float, val t: Float, val r: Float, val b: Float, val tap: Boolean, val cut: Boolean)

    /** Problems of the layout in plain words. [min] is the smallest good size of a button, in pixels. */
    fun clipped(all: List<Box>, width: Float, min: Float): List<String> = buildList {
        all.forEach { x ->
            val n = x.name.ifBlank { "A part without a name" }.take(50)
            if (x.cut) add("“$n”: the text is cut off.")
            if (x.l < -1 || x.r > width + 1) add("“$n” goes over the edge of the screen.")
            if (x.tap && (x.r - x.l < min - 1 || x.b - x.t < min - 1)) add("“$n” is small for a finger (${((x.r - x.l) / min * 48).toInt()} × ${((x.b - x.t) / min * 48).toInt()} dp).")
            if (x.tap && x.name.isBlank()) add("A button has no name for a screen reader.")
        }
        val taps = all.filter { it.tap }
        taps.forEachIndexed { i, a -> taps.drop(i + 1).forEach { c -> val w = minOf(a.r, c.r) - maxOf(a.l, c.l); val h = minOf(a.b, c.b) - maxOf(a.t, c.t); val inside = a.l >= c.l && a.r <= c.r && a.t >= c.t && a.b <= c.b || c.l >= a.l && c.r <= a.r && c.t >= a.t && c.b <= a.b; if (!inside && w > min / 6 && h > min / 6) add("“${a.name.take(30)}” and “${c.name.take(30)}” lie on each other.") } }
    }.distinct()
}
