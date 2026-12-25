package com.lockedin.morning.learn.film

import com.lockedin.morning.App
import com.lockedin.morning.core.Http
import com.lockedin.morning.learn.Toons
import com.lockedin.morning.learn.Workflows
import com.lockedin.morning.learn.Workflows.Cue
import com.lockedin.morning.learn.YouTube
import com.lockedin.morning.learn.kit.Shelf
import java.io.File
import java.net.URLEncoder
import kotlin.math.abs
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.json.JSONObject

/** What the app knows about a video, next to its row in the library: chapters, captions, and how it looked the last time. */
internal object Film {
    @Serializable data class Chapter(val sec: Int, val title: String, val goal: String = "")

    /** The video on the day that you watched it. [words] has a few word numbers for each minute. */
    @Serializable data class Sight(val day: String, val sec: Int, val chapters: List<String>, val words: List<List<Int>>)

    @Serializable
    data class Info(
        val id: String,
        val title: String = "",
        val channel: String = "",
        val sec: Int = 0,
        val about: String = "",
        val chapters: List<Chapter> = emptyList(),
        /** Your own chapters. Null = the chapters of the creator. */
        val own: List<Chapter>? = null,
        /** True when a machine wrote the captions. */
        val auto: Boolean? = null,
        val langs: List<String> = emptyList(),
        val checked: Long = 0,
        /** The time at which the video was gone, or 0. */
        val gone: Long = 0,
        val sight: Sight? = null,
        /** Words of machine captions that you checked. */
        val sure: Set<String> = emptySet(),
    ) {
        val parts get() = (own ?: chapters).sortedBy { it.sec }
    }

    /** A question that you recorded while the video went on. */
    @Serializable data class Ask(val video: String, val title: String, val sec: Int, val voice: String = "", val text: String = "", val done: Boolean = false)

    val shelf = Shelf("film.info", MapSerializer(String.serializer(), Info.serializer())) { emptyMap() }
    val asks = Shelf("film.asks", kotlinx.serialization.builtins.ListSerializer(Ask.serializer())) { emptyList() }

    /** Channel → wrong text → right text. One correction is good for the full course. */
    val fixes = Shelf("film.fixes", MapSerializer(String.serializer(), MapSerializer(String.serializer(), String.serializer()))) { emptyMap() }

    fun info(id: String) = shelf.load()[id] ?: Info(id)

    @Synchronized fun put(id: String, change: (Info) -> Info) {
        val all = shelf.load()
        val next = change(all[id] ?: Info(id))
        val keep = if (all.size < MAX || id in all) all else all.entries.sortedByDescending { it.value.checked }.take(MAX - 1).associate { it.key to it.value }
        shelf.save(keep + (id to next))
    }

    private const val MAX = 300

    // ------------------------------------------------------------------ chapters

    private val line = Regex("""^\W{0,3}(?:(\d{1,2}):)?(\d{1,2}):(\d{2})\W{0,4}\s*(.{2,90})$""")

    /** The chapters that the creator wrote in the description: at least two lines with a time, in order. */
    fun chapters(description: String): List<Chapter> {
        val l = description.lines().mapNotNull { row ->
            val (h, m, s, t) = line.find(row.trim())?.destructured ?: return@mapNotNull null
            Chapter((h.toIntOrNull() ?: 0) * 3600 + m.toInt() * 60 + s.toInt(), t.trim())
        }
        val up = l.fold(emptyList<Chapter>()) { a, c -> if (a.isEmpty() || c.sec > a.last().sec) a + c else a }
        return if (up.size >= 2) up else emptyList()
    }

    fun text(l: List<Chapter>) = l.joinToString("\n") { "${YouTube.clock(it.sec)} ${it.title}" + if (it.goal.isBlank()) "" else " | ${it.goal}" }

    fun read(text: String) = chapters(text).map { c -> c.copy(title = c.title.substringBefore('|').trim(), goal = c.title.substringAfter('|', "").trim()) }

    fun end(l: List<Chapter>, i: Int, all: Int) = l.getOrNull(i + 1)?.sec ?: maxOf(all, l[i].sec)

    private val aim = Regex("""\b(we will|we'll|you will|you'll|let's|let us|going to|learn|how to|why)\b""", RegexOption.IGNORE_CASE)

    /** What a chapter wants to teach: your own words, or the sentence of the teacher that says it. */
    fun goal(l: List<Chapter>, i: Int, cues: List<Cue>, all: Int): String {
        val c = l[i]
        if (c.goal.isNotBlank()) return c.goal
        val inside = sentences(cues).filter { it.sec in c.sec until end(l, i, all).coerceAtLeast(c.sec + 1) }
        return (inside.firstOrNull { aim.containsMatchIn(it.text) } ?: inside.firstOrNull { it.text.split(' ').size >= 5 })?.text?.take(220).orEmpty()
    }

    // ------------------------------------------------------------------ captions

    private fun many(s: String) = s.split(Regex("\\s+")).count { it.isNotBlank() }

    /** Cuts long blocks into sentences. The time in a block follows the number of words. */
    fun sentences(cues: List<Cue>, wordsPerSec: Double = 2.6): List<Cue> {
        val timed = cues.filter { it.sec >= 0 }
        return timed.flatMapIndexed { i, c ->
            val parts = c.text.split(Regex("(?<=[.!?…])\\s+")).filter { it.isNotBlank() }.flatMap(::short)
            val next = timed.getOrNull(i + 1)?.sec ?: (c.sec + (many(c.text) / wordsPerSec).toInt() + 1)
            val speech = minOf((next - c.sec).toDouble(), many(c.text) / wordsPerSec).coerceAtLeast(1.0)
            var before = 0
            val total = parts.sumOf(::many).coerceAtLeast(1)
            parts.map { p -> Cue(c.sec + (speech * before / total).toInt(), p.trim()).also { before += many(p) } }
        }
    }

    private fun short(s: String): List<String> = s.split(Regex("\\s+")).filter { it.isNotBlank() }.let { w -> if (w.size <= 22) listOf(s) else w.chunked(if (w.size <= 40) (w.size + 1) / 2 else 18).map { it.joinToString(" ") } }

    /** The caption at the time [t], or null. After the last word it stays for [hold] seconds. */
    fun now(lines: List<Cue>, t: Double, hold: Int): Cue? {
        val i = lines.indexOfLast { it.sec <= t }
        val c = lines.getOrNull(i) ?: return null
        return if (t <= c.sec + many(c.text) / 2.6 + hold) c else null
    }

    fun fix(text: String, rules: Map<String, String>) = rules.entries.fold(text) { s, (a, b) -> s.replace(Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(a) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)) { b } }

    /** Parts where the teacher says nothing for a time but the picture goes on: start and length in seconds. */
    fun silent(cues: List<Cue>, all: Int, least: Int = 6): List<Pair<Int, Int>> {
        val l = cues.filter { it.sec >= 0 }
        return l.mapIndexedNotNull { i, c ->
            val stop = c.sec + (many(c.text) / 2.4).toInt() + 1
            val next = l.getOrNull(i + 1)?.sec ?: all
            if (next - stop >= least) stop to next - stop else null
        }
    }

    private val sample = Regex("""\b(for example|for instance|an example|another example|suppose|imagine|let's say|consider)\b""", RegexOption.IGNORE_CASE)
    private val small = setOf("the", "and", "that", "this", "with", "have", "you", "for", "from", "what", "are", "was", "where", "when", "there", "here", "example", "instance", "suppose", "imagine", "consider", "another", "say", "lets", "let", "can", "could", "will", "would")

    fun words(s: String) = Regex("[\\p{L}]{3,}").findAll(s.lowercase()).map { it.value }.filter { it !in small }.toSet()

    /** The examples after [t]. Two sentences about the same example count as one. */
    fun examples(cues: List<Cue>, t: Int = -1): List<Cue> {
        val out = mutableListOf<Pair<Cue, Set<String>>>()
        sentences(cues).filter { sample.containsMatchIn(it.text) }.forEach { c ->
            val w = words(c.text)
            val old = out.any { (o, v) -> c.sec - o.sec < 15 || v.isNotEmpty() && (v intersect w).size * 2 >= minOf(v.size, w.size).coerceAtLeast(2) }
            if (!old) out += c to w
        }
        return out.map { it.first }.filter { it.sec > t }
    }

    // ------------------------------------------------------------------ checks

    private val near = mapOf("thirteen" to "thirty", "fourteen" to "forty", "fifteen" to "fifty", "sixteen" to "sixty", "seventeen" to "seventy", "eighteen" to "eighty", "nineteen" to "ninety",
        "13" to "30", "14" to "40", "15" to "50", "16" to "60", "17" to "70", "18" to "80", "19" to "90").let { m -> m + m.entries.associate { it.value to it.key } }

    private val unit = mapOf(
        "mm" to ("length" to .001), "cm" to ("length" to .01), "m" to ("length" to 1.0), "metre" to ("length" to 1.0), "meter" to ("length" to 1.0), "km" to ("length" to 1000.0), "kilometre" to ("length" to 1000.0), "kilometer" to ("length" to 1000.0),
        "centimetre" to ("length" to .01), "centimeter" to ("length" to .01), "millimetre" to ("length" to .001), "millimeter" to ("length" to .001),
        "mg" to ("mass" to 1e-6), "milligram" to ("mass" to 1e-6), "g" to ("mass" to .001), "gram" to ("mass" to .001), "kg" to ("mass" to 1.0), "kilogram" to ("mass" to 1.0), "tonne" to ("mass" to 1000.0),
        "ms" to ("time" to .001), "s" to ("time" to 1.0), "second" to ("time" to 1.0), "min" to ("time" to 60.0), "minute" to ("time" to 60.0), "h" to ("time" to 3600.0), "hour" to ("time" to 3600.0),
        "ml" to ("volume" to .001), "millilitre" to ("volume" to .001), "milliliter" to ("volume" to .001), "l" to ("volume" to 1.0), "litre" to ("volume" to 1.0), "liter" to ("volume" to 1.0),
        "%" to ("part" to .01), "percent" to ("part" to .01), "°c" to ("heat" to 1.0), "degrees" to ("heat" to 1.0), "n" to ("force" to 1.0), "newton" to ("force" to 1.0), "kn" to ("force" to 1000.0),
        "j" to ("energy" to 1.0), "joule" to ("energy" to 1.0), "kj" to ("energy" to 1000.0), "kilojoule" to ("energy" to 1000.0), "v" to ("voltage" to 1.0), "volt" to ("voltage" to 1.0),
    )

    data class Amount(val n: Double, val unit: String, val kind: String, val base: Double)

    fun amounts(text: String): List<Amount> = Regex("""(\d+(?:[.,]\d+)?)\s*(%|°?\p{L}+)?""").findAll(text).mapNotNull { m ->
        val n = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
        val u = m.groupValues[2].lowercase()
        val hit = unit[u] ?: unit[u.removeSuffix("s")]
        Amount(n, if (hit == null) "" else u, hit?.first.orEmpty(), if (hit == null) n else n * hit.second)
    }.toList()

    /** Compares spoken words with the words on the screen. Empty = no problem found. */
    fun clash(spoken: String, shown: String): String {
        val a = amounts(spoken); val b = amounts(shown)
        for (x in a) for (y in b) {
            if (x.kind.isNotEmpty() && y.kind.isNotEmpty() && x.n == y.n && x.kind == y.kind && x.base != y.base) return "The same number has two units: ${say(x)} and ${say(y)}."
            if (x.kind.isNotEmpty() && x.kind == y.kind && x.n != y.n && abs(x.base - y.base) <= 1e-9 * abs(x.base)) return "${say(x)} and ${say(y)} are the same amount in different units."
            if (near[whole(x.n)] == whole(y.n)) return "${whole(x.n)} and ${whole(y.n)} sound almost the same. Check which one is right."
        }
        return ""
    }

    private fun whole(n: Double) = if (n == Math.rint(n) && abs(n) < 1e9) n.toLong().toString() else n.toString()
    private fun say(a: Amount) = whole(a.n) + " " + a.unit

    /** Spoken numbers that are easy to hear wrongly, or that have no unit. */
    fun risky(cues: List<Cue>): List<Pair<Cue, String>> = sentences(cues).mapNotNull { c ->
        val w = Regex("[\\p{L}]+|\\d+").findAll(c.text.lowercase()).map { it.value }.toList()
        val pair = w.firstOrNull { it in near }
        val bare = amounts(c.text).firstOrNull { it.unit.isEmpty() && it.n !in 1.0..12.0 && it.n !in 1500.0..2100.0 }
        when { pair != null -> c to "“$pair” sounds like “${near[pair]}”"; bare != null -> c to "${whole(bare.n)} has no unit here"; else -> null }
    }.take(20)

    /** Words that a machine often hears wrongly: names, and long words that come one or two times. */
    fun doubtful(cues: List<Cue>): List<String> {
        val count = HashMap<String, Int>(); val names = LinkedHashSet<String>()
        cues.forEach { c -> Regex("[\\p{L}'’-]+").findAll(c.text).forEach { m -> val w = m.value; count.merge(w.lowercase(), 1, Int::plus)
            val start = m.range.first == 0 || c.text.take(m.range.first).trimEnd().lastOrNull() in ".!?".toList()
            if (!start && w.length > 2 && w[0].isUpperCase() && w.drop(1).any { it.isLowerCase() } && w !in setOf("I'm", "I'll", "I've")) names += w } }
        val long = cues.asSequence().flatMap { Regex("[\\p{L}]{10,}").findAll(it.text).map { m -> m.value } }.filter { count.getValue(it.lowercase()) <= 2 }
        return (names.asSequence() + long).distinctBy { it.lowercase() }.take(24).toList()
    }

    // ------------------------------------------------------------------ changes since the last time

    private fun print(text: String) = words(text).map { it.hashCode() and 0x7fffffff }.sorted().take(8)

    fun sight(day: String, sec: Int, chapters: List<Chapter>, cues: List<Cue>): Sight {
        val s = sentences(cues)
        val minutes = (s.lastOrNull()?.sec ?: -60) / 60 + 1
        return Sight(day, sec, chapters.map { it.title }, (0 until minutes.coerceAtMost(240)).map { m -> print(s.filter { it.sec / 60 == m }.joinToString(" ") { it.text }) })
    }

    /** What is different now. Empty = no difference that the app can see. */
    fun changes(old: Sight, new: Sight): List<String> = buildList {
        val d = new.sec - old.sec
        if (old.sec > 0 && new.sec > 0 && abs(d) >= 5) add("It is now ${YouTube.clock(abs(d))} ${if (d > 0) "longer" else "shorter"}.")
        val more = new.chapters - old.chapters.toSet(); val less = old.chapters - new.chapters.toSet()
        if (old.chapters.isNotEmpty() || new.chapters.isNotEmpty()) {
            if (more.isNotEmpty()) add("New chapters: ${more.joinToString()}.")
            if (less.isNotEmpty()) add("Chapters that are gone: ${less.joinToString()}.")
        }
        if (old.words.isNotEmpty() && new.words.isNotEmpty()) {
            val known = old.words.flatten().toSet()
            // A minute is new when most of its words were not in the old video. A cut that only moves the words is no change.
            val fresh = new.words.indices.filter { m -> new.words[m].size >= 4 && new.words[m].count { it in known } * 2 < new.words[m].size }
            if (fresh.isNotEmpty()) add("New words in ${ranges(fresh)}.")
        }
    }

    fun ranges(minutes: List<Int>): String {
        val out = mutableListOf<IntRange>()
        minutes.sorted().forEach { m -> if (out.isNotEmpty() && out.last().last == m - 1) out[out.lastIndex] = out.last().first..m else out += m..m }
        return out.joinToString { "${it.first}:00–${it.last + 1}:00" }
    }

    // ------------------------------------------------------------------ internet

    enum class State { HERE, GONE, UNKNOWN }

    /** Asks YouTube if the video is still there. No internet = unknown, never "gone". */
    fun there(id: String): State = try {
        Http.get("https://www.youtube.com/oembed?format=json&url=" + URLEncoder.encode("https://www.youtube.com/watch?v=$id", "UTF-8"), timeoutSec = 12); State.HERE
    } catch (e: Http.HttpError) { if (e.code in listOf(400, 401, 403, 404)) State.GONE else State.UNKNOWN } catch (_: Exception) { State.UNKNOWN }

    fun parse(old: Info, player: JSONObject, now: Long): Info {
        val d = player.optJSONObject("videoDetails")
        val tracks = player.optJSONObject("captions")?.optJSONObject("playerCaptionsTracklistRenderer")?.optJSONArray("captionTracks")
        val l = (0 until (tracks?.length() ?: 0)).mapNotNull { tracks?.optJSONObject(it) }
        val about = d?.optString("shortDescription").orEmpty()
        return old.copy(title = d?.optString("title").orEmpty().ifBlank { old.title }, channel = d?.optString("author").orEmpty().ifBlank { old.channel }, sec = d?.optString("lengthSeconds")?.toIntOrNull() ?: old.sec,
            about = about.take(600), chapters = chapters(about), auto = if (l.isEmpty()) null else l.all { it.optString("kind") == "asr" }, langs = l.map { it.optString("languageCode") }.filter { it.isNotBlank() }.distinct(), checked = now, gone = 0)
    }

    /** Reads the details again when they are older than [age]. Do not call it on the main thread. */
    fun refresh(id: String, age: Long = 7 * 86_400_000L): Info {
        val old = info(id); val now = System.currentTimeMillis()
        if (Toons.isToon(id) || !id.matches(Regex("[A-Za-z0-9_-]{11}")) || com.lockedin.morning.core.Practice.on || now - old.checked < age) return old
        val p = YouTube.playerInfo(id)
        if (p != null) { put(id) { parse(it, p, now) }; YouTube.fine(p)?.let { file(id).writeText(it) } }
        else if (there(id) == State.GONE) put(id) { it.copy(checked = now, gone = if (it.gone == 0L) now else it.gone) }
        return info(id)
    }

    private fun file(id: String) = File(File(App.ctx.applicationContext.filesDir, "captions").apply { mkdirs() }, "$id.txt")

    /** Short captions with exact times when the phone has them, or the sentences of the saved transcript. */
    fun captions(id: String): List<Cue> {
        val exact = if (Toons.isToon(id)) "" else file(id).let { if (it.exists()) it.readText() else "" }
        return Workflows.cues(exact).ifEmpty { if (Toons.isToon(id)) Workflows.lines(id) else sentences(Workflows.lines(id)) }
    }
}
