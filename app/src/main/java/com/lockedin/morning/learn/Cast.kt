package com.lockedin.morning.learn

import org.json.JSONArray
import org.json.JSONObject

/**
 * Study podcast: writes a talk of two people from your cards or your notes. [core.CastMaker] makes the sound.
 * The first person asks and leads. The second one answers.
 */
object Cast {
    /** [host] 0 or 1. [rest] = quiet after it, in milliseconds. [chapter] = a new part starts here. */
    data class Say(val host: Int, val text: String, val rest: Int = 350, val chapter: String = "")
    /** A finished file. [at] of a chapter = its place in milliseconds. */
    data class Chapter(val at: Int, val name: String)
    data class Episode(val id: Long, val title: String, val ms: Int, val chapters: List<Chapter>, val story: String = "")
    enum class From { CARDS, LESSON, TEXT }

    const val MAX = 30
    const val MAX_TEXT = 24_000
    const val MIN_TEXT = 200

    // ---------------------------------------------------------------- the words between the cards

    private val NEXT = listOf("Next one.", "Here is another one.", "Now this.", "All right, next.", "Let us go on.", "And this one.", "Okay, a new one.", "Now try this one.")
    private val START = listOf("I think I know this.", "Okay, let me think.", "Give me a second.", "I remember this one.", "Let me see.", "Right.")
    private val GOOD = listOf("Good.", "Exactly.", "That is it.", "Yes.", "Correct.", "Nice.")
    private val BACK = listOf("Quick check.", "Do you still know this one?", "Back to an earlier one.", "Let us see if it stayed in your head.")

    /** A name that a voice can say: without the picture in front of it. */
    private fun plain(t: String) = t.replace(Regex("_{2,}"), " blank ").replace(Regex("\\s+"), " ").trim()
    private fun end(t: String) = plain(t).let { if (it.isEmpty() || it.last() in ".!?…:") it else "$it." }
    fun minutes(ms: Int) = ((ms + 30_000) / 60_000).coerceAtLeast(1)

    /**
     * Cards: a question, [think] seconds for you, then the answer. After each fourth card an earlier one comes back,
     * because a second try in the same hour helps you to keep it.
     */
    fun fromCards(title: String, cards: List<Pair<String, String>>, names: Pair<String, String>, think: Int): List<Say> {
        val all = cards.map { plain(it.first) to plain(it.second) }.filter { it.first.any(Char::isLetterOrDigit) && it.second.any(Char::isLetterOrDigit) }
        if (all.isEmpty()) return emptyList()
        val out = mutableListOf(Say(0, "Hello, and welcome. I am ${names.first}.", 250, "Hello"), Say(1, "And I am ${names.second}.", 300),
            Say(0, "Today we talk about ${end(title)} ${if (all.size == 1) "We have one question" else "We have ${all.size} questions"}." + if (think > 0) " After each question there is a short rest. Say the answer before ${names.second} does." else "", 500), Say(1, "I am ready.", 600))
        fun one(i: Int, lead: String, chapter: String, known: Boolean) {
            val (q, a) = all[i]
            out += Say(0, "$lead ${end(q)}", 350 + think * 1000, chapter)
            // The person thinks aloud only now and then, else it gets boring.
            out += Say(1, (if (!known && i % 3 == 1) START[i / 3 % START.size] + " " else "") + end(a), 350)
            if (i % 2 == 0 || known) out += Say(0, GOOD[(i + if (known) 3 else 0) % GOOD.size], 550) else out[out.lastIndex] = out.last().copy(rest = 900)
        }
        all.indices.forEach { i ->
            one(i, if (i == 0) "Here is the first one." else if (i == all.lastIndex && all.size > 2) "And the last one." else NEXT[i % NEXT.size], all[i].first.take(80), false)
            if (i % 4 == 3 && i < all.lastIndex) one((i - 5).coerceAtLeast(0), BACK[i / 4 % BACK.size], "", true)
        }
        out += Say(1, "That was the last one. How many did you know?", 500, "The end")
        out += Say(0, "The ones that you missed come back in Review. See you next time.", 400)
        return out
    }

    /**
     * Notes: the two people take turns. A short line without a point at its end is a title. [points] = the most important
     * things of a lesson: they come at the end one more time.
     */
    fun fromText(title: String, text: String, points: List<String>, names: Pair<String, String>): List<Say> {
        val parts = mutableListOf<Pair<String, MutableList<String>>>()
        for (l in text.take(MAX_TEXT).lines().map { it.trim().trimStart('-', '•', '*', '#', '–').trim() }.filter { l -> l.any(Char::isLetterOrDigit) }) {
            if (l.length <= 70 && l.last() !in ".!?:;,…\"”)" && Notes.linkIn(l) == null) parts += l to mutableListOf()
            else { if (parts.isEmpty()) parts += "" to mutableListOf(); parts.last().second += l }
        }
        // A list of short lines is not a list of titles: then all of it is text.
        val body = if (parts.count { it.second.isEmpty() } > parts.size / 2) listOf("" to parts.flatMap { p -> listOf(p.first).filter { it.isNotEmpty() } + p.second }.toMutableList()) else parts
        val chunks = body.map { (h, l) -> h to l.flatMap { turns(it) } }
        if (chunks.all { it.second.isEmpty() }) return emptyList()
        val out = mutableListOf(Say(0, "Hello, and welcome. I am ${names.first}.", 250, "Hello"), Say(1, "And I am ${names.second}.", 300), Say(0, "Today we talk about ${end(title)}", 700))
        var who = 1; var k = 0
        for ((h, l) in chunks) {
            if (h.isNotEmpty()) { out += Say(1 - who, "${if (k == 0) "We start with this" else listOf("Next", "Now", "The next part")[k % 3]}: ${end(h)}", 500, h.take(80)); k++ }
            l.forEachIndexed { i, t -> out += Say(who, t, if (i == l.lastIndex) 900 else 450, if (h.isEmpty() && i % 8 == 0) t.substringBefore('.').take(60) else ""); who = 1 - who }
        }
        val again = points.map(::end).filter { it.length > 3 }.ifEmpty { chunks.mapNotNull { it.second.firstOrNull()?.let(::first) }.filter { it.length in 20..220 } }.take(6)
        if (again.size >= 2) {
            out += Say(0, "Let us go over it one more time. What must we keep in our heads?", 700, "One more time")
            again.forEachIndexed { i, t -> out += Say(if (i % 2 == 0) 1 else 0, t, 900) }
        }
        out += Say(0, "That is all for today. Try to tell it to somebody in your own words.", 400, "The end"); out += Say(1, "See you next time.", 400)
        return out
    }
    private fun first(t: String) = sentences(t).first()
    private fun sentences(t: String) = t.split(Regex("(?<=[.!?…])\\s+(?=[^a-z])")).map { it.trim() }.filter { it.isNotEmpty() }
    /** One person speaks two or three sentences, then the other one goes on. */
    private fun turns(t: String): List<String> {
        val out = mutableListOf(""); var n = 0
        for (s in sentences(plain(t))) { if (n > 0 && (n >= 3 || out.last().length + s.length > 260)) { out += ""; n = 0 }; out[out.lastIndex] = (out.last() + " " + s).trim(); n++ }
        return out.filter { it.any(Char::isLetterOrDigit) }
    }

    // ---------------------------------------------------------------- a talk by your AI

    fun prompt(title: String, text: String, names: Pair<String, String>) = """
        Write a short study podcast in simple English about the notes below. Two people talk: ${names.first} leads and asks good questions, ${names.second} explains.
        They speak like two friends: short sentences, one idea at a time, a small everyday example for each hard idea. No jokes about people, no music, no stage directions.
        Use ONLY facts from the notes. If something is not in the notes, do not say it. End with the three most important things.
        Write 24 to 40 lines. Each line starts with "A:" (${names.first}) or "B:" (${names.second}). Before a new part, write one line that starts with "#" and a title of 2 to 5 words. Write nothing else.

        Title: $title
        Notes:
    """.trimIndent() + "\n" + text.take(MAX_TEXT)

    /** The lines of the AI. Null = it is not a talk of two people. */
    fun fromAi(raw: String): List<Say>? {
        val out = mutableListOf<Say>(); var chapter = "Hello"
        for (l in raw.lines().map { it.trim().replace("**", "") }) {
            if (l.startsWith("#")) { chapter = l.trimStart('#').trim().take(80); continue }
            val m = Regex("^([ABab])\\s*:\\s*(.+)$").find(l) ?: continue
            val t = plain(m.groupValues[2].replace(Regex("\\([^)]*\\)"), " ")); if (t.none(Char::isLetterOrDigit)) continue
            if (chapter.isNotEmpty() && out.isNotEmpty()) out[out.lastIndex] = out.last().copy(rest = 900)
            out += Say(if (m.groupValues[1].uppercase() == "A") 0 else 1, end(t).take(900), 380, chapter); chapter = ""
        }
        return out.takeIf { o -> o.size >= 6 && o.map { it.host }.toSet().size == 2 }
    }

    /** About how long it is, before the sound is there: 14.5 letters in a second. */
    fun guess(l: List<Say>): Int = l.sumOf { it.text.length * 69 + it.rest }

    // ---------------------------------------------------------------- saved

    fun read(json: String): List<Episode> = try {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i -> try {
            val o = a.getJSONObject(i); val c = o.optJSONArray("c") ?: JSONArray()
            Episode(o.getLong("id"), o.getString("t"), o.getInt("ms"), (0 until c.length()).map { k -> c.getJSONObject(k).let { Chapter(it.getInt("a"), it.getString("n")) } }, o.optString("s"))
        } catch (_: Exception) { null } }
    } catch (_: Exception) { emptyList() }
    fun write(l: List<Episode>): String = JSONArray().apply { l.forEach { e ->
        put(JSONObject().put("id", e.id).put("t", e.title).put("ms", e.ms).put("s", e.story).put("c", JSONArray().apply { e.chapters.forEach { put(JSONObject().put("a", it.at).put("n", it.name)) } }))
    } }.toString()
    fun fileName(id: Long) = "$id.m4a"

    /** What a person says, and when: the player shows it line by line. It is in a small file next to the sound. */
    data class Turn(val at: Int, val host: Int, val text: String)
    fun writeTurns(l: List<Turn>): String = JSONArray().apply { l.forEach { put(JSONArray().put(it.at).put(it.host).put(it.text)) } }.toString()
    fun readTurns(json: String): List<Turn> = try { JSONArray(json).let { a -> (0 until a.length()).map { i -> a.getJSONArray(i).let { Turn(it.getInt(0), it.getInt(1), it.getString(2)) } } } } catch (_: Exception) { emptyList() }
    fun turnAt(l: List<Turn>, ms: Int): Int = l.indexOfLast { it.at <= ms + 120 }
}
