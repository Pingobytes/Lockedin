package com.lockedin.morning.learn

/**
 * The scripts of the mini videos (assets/videos). A script is plain text, so 300 of them are small and easy to change:
 *
 *     # wheel | Spin the wheel | tool/wheel | 🎯
 *     Type an option and tap Add.
 *     > type New option = Pizza
 *     > tap Add
 *
 * A line that starts with # begins a video: id, title, the page that it opens, and a picture. A tool needs only its id.
 * A line that starts with > is something the finger does. Any other line is a sentence on the screen: a new step.
 */
object Script {
    /** [n] = which one, if a text is on the page more than once (1 = the first). */
    data class Act(val verb: String, val what: String, val value: String = "", val n: Int = 1)
    data class Step(val say: String, val acts: List<Act>)
    data class Video(val id: String, val title: String, val open: String, val pic: String, val group: String, val steps: List<Step>, val set: Map<String, String> = emptyMap(), val place: String = "")

    val VERBS = setOf("tap", "hold", "type", "slide", "scroll", "point", "wide", "poke", "drag", "wait", "back", "open", "skip", "ask", "note", "key", "until", "words")

    fun parse(text: String): List<Video> {
        val out = mutableListOf<Video>()
        var group = ""; var head: List<String>? = null; var set = mutableMapOf<String, String>(); var place = ""
        val steps = mutableListOf<Pair<String, MutableList<Act>>>()
        fun flush() {
            val h = head ?: return
            out += Video(h[0], h.getOrElse(1) { "" }, h.getOrElse(2) { "" }, h.getOrElse(3) { "" }, group, steps.map { Step(it.first, it.second.toList()) }, set, place)
            head = null; steps.clear(); set = mutableMapOf(); place = ""
        }
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }.forEach { l ->
            when {
                l.startsWith("## ") -> { flush(); group = l.drop(3).trim() }
                l.startsWith("# ") -> { flush(); head = l.drop(2).split("|").map { it.trim() } }
                l.startsWith("@set ") -> l.drop(5).split("=", limit = 2).let { set[it[0].trim()] = it.getOrElse(1) { "" }.trim() }
                l.startsWith("@in ") -> place = l.drop(4).trim()
                l.startsWith("> ") -> { if (steps.isEmpty()) steps += "" to mutableListOf(); steps.last().second += act(l.drop(2).trim()) }
                else -> steps += l to mutableListOf()
            }
        }
        flush()
        return out
    }

    private val NTH = Regex("^(.*\\S)?\\s*#(\\d+)$")

    fun act(line: String): Act {
        val verb = line.substringBefore(' ')
        val rest = line.substringAfter(' ', "").trim()
        fun nth(t: String): Pair<String, Int> = NTH.matchEntire(t)?.let { it.groupValues[1] to it.groupValues[2].toInt() } ?: (t to 1)
        return when (verb) {
            "type", "slide", "ask", "note" -> { val (a, n) = nth(rest.substringBefore(" = ").removeSuffix(" =").trim()); Act(verb, a, rest.substringAfter(" = ", "").trim(), n) }
            // "drag Words = 0.2 0.5 0.8 0.5": the numbers are parts of the thing with these words, not of the screen.
            "drag" -> if (" = " in rest) nth(rest.substringBefore(" = ").trim()).let { (a, n) -> Act(verb, a, rest.substringAfter(" = ").trim(), n) } else Act(verb, rest)
            "tap", "hold", "point", "scroll", "until", "key" -> nth(rest).let { (a, n) -> Act(verb, a, "", n) }
            else -> Act(verb, rest)
        }
    }

    /** "20m", "90s", "3h", "2d" or "1.5" (seconds), in milliseconds. */
    fun span(t: String): Long {
        val n = t.trimEnd('s', 'm', 'h', 'd').toDoubleOrNull() ?: return 0
        return (n * when (t.lastOrNull()) { 'm' -> 60_000.0; 'h' -> 3_600_000.0; 'd' -> 86_400_000.0; else -> 1000.0 }).toLong()
    }

    /** How long a sentence stays, so that you can read it at a normal speed. */
    fun readMs(say: String): Long = if (say.isEmpty()) 0 else (1100L + say.length * 46L).coerceIn(1800L, 6500L)

    /** About how long a video is, in seconds. */
    fun seconds(v: Video): Int = (v.steps.sumOf { s -> maxOf(readMs(s.say), 700 + s.acts.sumOf { cost(it) }) } / 1000).toInt() + 1
    private fun cost(a: Act): Long = when (a.verb) {
        "tap", "hold", "poke" -> 1000; "type" -> 700 + a.value.length * 55L; "slide", "drag", "scroll" -> 1200; "wait" -> span(a.what); "point" -> 1300; "ask" -> 2000; else -> 300
    }

    /** One step of "Show me on my screen". With no [act] you only read. */
    data class Move(val say: String, val act: Act?)
    private val SHOWN = setOf("tap", "hold", "type", "slide", "point", "poke", "drag", "back", "open")

    /** The same video as steps for your own finger. Waits and other film tricks are not in it. */
    fun moves(v: Video): List<Move> = v.steps.flatMap { s ->
        val acts = s.acts.filter { it.verb in SHOWN }
        if (acts.isNotEmpty()) acts.map { Move(s.say, it) } else if (s.say.isEmpty()) emptyList() else listOf(Move(s.say, null))
    }
    /** The app can show it on your own page: it is a page of the app, and there is something to touch or to see. */
    fun canShow(v: Video) = v.open.isNotEmpty() && !v.open.startsWith("scene/") && !v.open.startsWith("@") && v.steps.none { s -> s.acts.any { it.verb == "open" && it.what.startsWith("scene/") } } &&
        moves(v).any { it.act != null && it.act.verb != "open" }

    /** What your finger must do, in words. */
    fun task(a: Act): String = when (a.verb) {
        "tap" -> "Tap \u201C${a.what}\u201D."; "hold" -> "Hold your finger on \u201C${a.what}\u201D."
        "type" -> if (a.value.isEmpty()) "Clear this field." else "Type here. For example: ${a.value.replace("\\n", ", ").take(60)}"
        "slide" -> "Move this slider."; "poke" -> "Tap here."; "drag" -> "Draw with your finger."; "back" -> "Go back one page."
        else -> ""
    }

    private val EMOJI = Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D\\p{Cs}]")
    /** A text without pictures, spaces at the ends, and capitals. */
    fun plain(t: String) = t.replace(EMOJI, "").replace('’', '\'').replace('\u00A0', ' ').trim().lowercase()

    /** How well [shown] fits [asked]: 0 = the same, 1 = it starts with it, 2 = it is in it, -1 = no. */
    fun fit(shown: String, asked: String): Int {
        val a = plain(shown); val b = plain(asked)
        return when { b.isEmpty() -> -1; a == b -> 0; a.startsWith(b) -> 1; a.contains(b) -> 2; else -> -1 }
    }
}
