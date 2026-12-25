package com.lockedin.morning.actions

import com.lockedin.morning.core.Time
import com.lockedin.morning.data.*
import java.time.*
import java.util.Locale
import kotlin.math.*

internal enum class Source {
    EDITOR,
    LESSONS,
    CARDS,
    REVIEWS,
    SESSIONS,
    DAYS,
}

internal class Input(
    val raw: String = "",
    val videos: List<Video> = emptyList(),
    val cards: List<Card> = emptyList(),
    val logs: List<ReviewLog> = emptyList(),
    val sessions: List<StudySession> = emptyList(),
    val days: List<DayStat> = emptyList(),
    val now: Long = Time.now(),
) {
    val text = raw.trim()
    val lines by lazy { text.lines().map { it.trim() }.filter { it.isNotEmpty() } }
    val words by lazy { text.tokens() }
    val sentences by lazy { text.split(Regex("""(?<=[.!?])\s+|\n+""")).filter { it.isNotBlank() } }
    val nums by lazy { text.split(Regex("""[,\s]+""")).map { it.number() } }
    val today
        get() = date(now)

    val deck by lazy { cards.filterNot { it.suspended } }
    val learned by lazy { videos.filter { it.status == VideoStatus.DONE } }
    val queue by lazy { videos.filter { it.status == VideoStatus.QUEUED }.sortedBy { it.addedAt } }
}

internal class Action(
    val group: String,
    val hint: String,
    val example: String,
    val source: Source,
    val title: String,
    val extension: String,
    val budget: Boolean,
    private val perform: Input.() -> Any?,
) {
    val id = title.lowercase().replace(slug, "-").trim('-')
    val index = "$group $title $hint".lowercase()

    fun run(input: Input): String {
        if (source == Source.EDITOR)
            require(input.text.isNotEmpty()) { "Add your own input or try the example." }
        require(input.raw.length <= 12000 && input.lines.size <= 300) {
            "Use at most 300 lines and 12,000 characters."
        }
        return display(input.perform())
            .ifBlank { "No matches in this input." }
            .let { if (it.length > 24000) it.take(24000) + "\n… Result shortened." else it }
    }

    companion object {
        private val slug = Regex("[^a-z0-9]+")
    }
}

internal class Shelf {
    val all = mutableListOf<Action>()
    private lateinit var group: String
    private lateinit var hint: String
    private lateinit var sample: String
    private var source = Source.EDITOR

    fun section(name: String, guide: String, example: String = "", data: Source = Source.EDITOR) {
        group = name
        hint = guide
        sample = example
        source = data
    }

    fun act(
        title: String,
        extension: String = "txt",
        budget: Boolean = false,
        code: Input.() -> Any?,
    ) {
        all.add(Action(group, hint, sample, source, title, extension, budget, code))
    }
}

internal object Actions {
    val list by lazy {
        Shelf()
            .apply {
                history()
                language()
                planning()
                science()
                craft()
            }
            .all
            .toList()
    }
    val byId by lazy { list.associateBy { it.id } }
}

private val wordPattern = Regex("""[\p{L}\p{N}]+(?:['’\-][\p{L}\p{N}]+)*""")

internal fun String.tokens() = wordPattern.findAll(this).map { it.value }.toList()

internal fun String.number() =
    toDoubleOrNull()?.takeIf { it.isFinite() && abs(it) <= 1e12 }
        ?: error("Enter finite numbers up to a trillion.")

internal fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(Time.zone()).toLocalDate()

internal fun hour(ms: Long) = Instant.ofEpochMilli(ms).atZone(Time.zone()).hour

internal fun Double.fmt() =
    when {
        !isFinite() -> "Undefined"
        abs(this) >= 1e10 || (this != 0.0 && abs(this) < 0.00001) ->
            String.format(Locale.ROOT, "%.5g", this)
        else -> String.format(Locale.ROOT, "%.5f", this).trimEnd('0').trimEnd('.')
    }

internal fun pct(a: Int, b: Int) = if (b == 0) "No observations" else "${(100.0*a/b).fmt()}%"

internal fun display(x: Any?): String =
    when (x) {
        null -> ""
        is String -> x
        is Double -> x.fmt()
        is Boolean -> if (x) "Yes" else "No"
        is Pair<*, *> -> display(x.first) + "  →  " + display(x.second)
        is Map<*, *> ->
            x.entries.joinToString("\n", limit = 300, truncated = "… Result shortened.") {
                display(it.key to it.value)
            }
        is Iterable<*> ->
            x.joinToString("\n", limit = 300, truncated = "… Result shortened.") { display(it) }
        else -> x.toString()
    }

internal fun <T> List<T>.counts() =
    groupingBy { it }.eachCount().toList().sortedByDescending { it.second }

internal fun <T> List<T>.pairs(): List<Pair<T, T>> {
    require(size <= 180) { "Use at most 180 items for pair comparisons." }
    return flatMapIndexed { i, a -> (i + 1 until size).map { a to this[it] } }
}

internal fun List<Double>.mean() = if (isEmpty()) null else average()

internal fun List<Double>.median(): Double {
    require(isNotEmpty())
    val s = sorted()
    return (s[size / 2] + s[(size - 1) / 2]) / 2
}

internal fun <T> List<T>.runs(): List<List<T>> {
    val out = mutableListOf<MutableList<T>>()
    for (v in this) {
        if (out.isEmpty() || out.last().last() != v) out.add(mutableListOf())
        out.last().add(v)
    }
    return out
}

internal fun <T> List<T>.weave(): List<T> = buildList {
    var l = 0
    var r = this@weave.lastIndex
    while (l <= r) {
        add(this@weave[l++])
        if (l <= r) add(this@weave[r--])
    }
}
