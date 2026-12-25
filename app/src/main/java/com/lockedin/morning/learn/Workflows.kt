package com.lockedin.morning.learn

import com.lockedin.morning.App
import com.lockedin.morning.core.Time
import com.lockedin.morning.data.Genres
import java.time.LocalDate

object Workflows {
    /** Changes when a value on the desk changes. */
    fun stamp() = local.all.hashCode()

    val local
        get() = App.ctx.getSharedPreferences("workflows", 0)

    data class Budget(
        val minutes: Int,
        val video: Int,
        val quiz: Int,
        val ready: Int,
        val walk: Int,
    ) {
        val left
            get() = minutes - video - quiz - ready - walk

        val capacity
            get() = (minutes - quiz - ready - walk).coerceAtLeast(0)
    }

    fun budget(
        start: Int,
        leave: Int,
        classes: List<Int>,
        video: Int,
        quiz: Int,
        ready: Int,
        walk: Int,
    ): Budget {
        val end = minOf(leave, classes.filter { it >= start }.minOrNull() ?: 1440)
        return Budget((end - start).coerceAtLeast(0), video, quiz, ready, walk)
    }

    fun reserve() = local.getInt("walk", 0) + local.getInt("ready", 0)

    fun leave(day: LocalDate) =
        if (local.getString("override", "") == day.toString())
            local.getInt("special", App.settings.leaveBy)
        else App.settings.leaveBy

    fun startAllowed(now: Int, day: LocalDate): Boolean {
        val skip = local.getString("skip", "") == day.toString()
        val start = App.settings.windowStartHour * 60
        return !skip && MorningRoster.load().allows(day, now) &&
            now !in start until (start + local.getInt("inbox", 0)) &&
            (!App.settings.smartMorning || now < leave(day) - reserve())
    }

    fun quizMs(): Long {
        val seconds = local.getInt("average", 0)
        if (local.getBoolean("adaptiveQuiz", false) && seconds > 0)
            return ((seconds + 59) / 60) * 60000L
        return local.getInt("quiz", 0).takeIf { it > 0 }?.times(60000L) ?: 45000L
    }

    fun observeQuiz(seconds: Int) {
        if (seconds in 10..1800) {
            val avg = local.getInt("average", seconds)
            local.edit().putInt("average", (avg * 3 + seconds + 2) / 4).apply()
        }
    }

    // Smooth weighted round robin. Break ties in the order the learner saw in the editor.
    fun blend(weights: List<Int>, count: Int): List<Int> {
        val w = weights.map { it.coerceIn(0, 10) }
        if (w.sum() == 0) return emptyList()
        val scores = IntArray(w.size)
        return List(count) {
            for (i in w.indices) scores[i] += w[i]
            val pick = scores.indices.maxBy { scores[it] }
            scores[pick] -= w.sum()
            pick
        }
    }

    fun genre(day: LocalDate): Genres.Genre? {
        val choices = Genres.selected()
        if (com.lockedin.morning.learn.film.Series.state.wild == day.dayOfWeek.value) com.lockedin.morning.learn.film.Series.wild(Genres.all(), choices.toSet(), day)?.let { return it }
        val fixed = local.getString("day${day.dayOfWeek.value}", "")
        choices
            .find { it.id == fixed }
            ?.let {
                return it
            }
        if (!local.getBoolean("rotate", false)) return null
        val plan = blend(choices.map { local.getInt("weight.${it.id}", 1) }, 7)
        return plan.getOrNull(day.dayOfWeek.value - 1)?.let { choices[it] }
    }

    fun range(day: LocalDate, genre: Genres.Genre?): VideoRange {
        val ordinary = VideoRange.current(day)
        genre ?: return ordinary
        val k = genre.id + if (day.dayOfWeek.value >= 6) ".weekend" else ".weekday"
        val a = local.getInt("min.$k", 0)
        val b = local.getInt("max.$k", 0)
        return if (VideoRange.valid(a, b)) VideoRange(a, b) else ordinary
    }

    fun channels(): List<String> {
        val g = genre(Time.todayDate()) ?: return Genres.channelNames()
        return ChannelRules.current().sources(g.channels.map { it.name })
    }

    fun range() = range(Time.todayDate(), genre(Time.todayDate()))

    fun balanced(
        counts: List<Int>,
        random: kotlin.random.Random = kotlin.random.Random.Default,
    ): List<Int> {
        val decks = mutableMapOf<Int, MutableList<Int>>()
        var last = -1
        return counts.map { n ->
            require(n > 0)
            val deck = decks.getOrPut(n) { mutableListOf() }
            if (deck.isEmpty()) deck.addAll((0 until n).shuffled(random))
            val index = deck.indexOfFirst { it != last }.coerceAtLeast(0)
            deck.removeAt(index).also { last = it }
        }
    }

    fun countNeeded(eligible: Int, percent: Int) =
        if (eligible <= 0) 0
        else kotlin.math.round(eligible * percent / 100.0).toInt().coerceIn(1, eligible)

    data class Cue(val sec: Int, val text: String)

    private val stamp = Regex("""(?m)^\[(?:(\d+):)?(\d+):(\d\d)]\s*(.*)""")

    fun cues(text: String) =
        stamp
            .findAll(text)
            .mapNotNull {
                val (h, m, s, t) = it.destructured
                val second =
                    (h.toIntOrNull() ?: 0) * 3600 +
                        (m.toIntOrNull() ?: return@mapNotNull null) * 60 +
                        s.toInt()
                if (t.isBlank() || second < 0) null else Cue(second, t.trim())
            }
            .toList()
            .sortedBy { it.sec }

    fun lines(id: String): List<Cue> {
        if (Toons.isToon(id))
            return buildList {
                var start = 0L
                Toons.of(id).forEach { film ->
                    film.says.forEach { add(Cue(((start + it.at) / 1000L).toInt(), it.text)) }
                    start += film.ms
                }
            }
        val text = Lessons.readTranscript(id)
        return cues(text).ifEmpty {
            text.split(Regex("(?<=[.!?]) +|\\n+")).filter { it.isNotBlank() }.map { Cue(-1, it) }
        }
    }

    fun thought(cues: List<Cue>, now: Int, example: Boolean = false): Int {
        val previous = cues.filter { it.sec < now }
        val target =
            if (example)
                previous.lastOrNull {
                    it.text.contains(
                        Regex(
                            """\b(example|suppose|imagine|let's say)\b""",
                            RegexOption.IGNORE_CASE,
                        )
                    )
                }
            else previous.lastOrNull { it.text.last() in ".?!…" }
        if (target == null) return (now - 10).coerceAtLeast(0)
        var at = previous.lastIndexOf(target)
        if (!example)
            while (
                at > 0 &&
                    previous[at - 1].text.last() !in ".?!…" &&
                    target.sec - previous[at - 1].sec <= 30
            ) at--
        return previous[at].sec
    }

    fun passage(text: String, at: String, question: String): String {
        val cues = cues(text)
        val time = cues("[${at.trim('[',']')}] cue").firstOrNull()?.sec
        val keys = question.lowercase().split(Regex("\\W+")).filter { it.length >= 5 }.toSet()
        val index =
            if (time != null) cues.indexOfLast { it.sec <= time }
            else
                cues.indices.maxByOrNull { i -> keys.count { it in cues[i].text.lowercase() } }
                    ?: -1
        if (index < 0 || time == null && keys.none { it in cues[index].text.lowercase() }) return ""
        return cues
            .drop((index - 1).coerceAtLeast(0))
            .take(4)
            .joinToString(" ") { it.text }
            .take(1100)
    }

    fun evidence(paragraphs: List<String>, criterion: String): List<Int> {
        fun words(s: String) =
            s.lowercase()
                .split(Regex("""[^\p{L}\p{N}]+"""))
                .filter {
                    it.length > 2 &&
                        it !in
                            setOf(
                                "the",
                                "and",
                                "for",
                                "with",
                                "from",
                                "that",
                                "this",
                                "your",
                                "use",
                                "show",
                                "how",
                                "are",
                            )
                }
                .toSet()
        val targets = words(criterion)
        return paragraphs.indices.filter { i ->
            (words(paragraphs[i]) intersect targets).size >= minOf(2, targets.size).coerceAtLeast(1)
        }
    }

    fun aligned(lengthA: Int, lengthB: Int, a: Int, b: Int): IntRange =
        -minOf(a, b)..minOf(lengthA - a, lengthB - b)

    fun paceDistance(km: Double, minutes: Double, seconds: Double) =
        if (km > 0 && minutes > 0) (seconds / 60 * km / minutes).coerceIn(0.0, km) else 0.0
}
