package com.lockedin.morning.learn

import java.time.LocalDate
import kotlin.math.abs
import org.json.JSONObject

internal object SubjectShelf {
    data class Lesson(
        val id: String,
        val title: String,
        val creator: String,
        val base: String,
        val extra: Map<String, String> = emptyMap(),
    ) {
        fun tag(key: String) = extra[key].orEmpty().trim()

        val paths
            get() =
                terms(tag("branches")) + setOf(base.trim().lowercase()).filter { it.isNotBlank() }

        val topics by lazy {
            CreatorFeed.keywords(title + " " + tag("topics") + " " + paths.joinToString(" "))
        }
        val difficulty
            get() = levels.indexOf(tag("level"))

        val practice
            get() = tag("practice").toIntOrNull()?.takeIf { it in 0..100 }

        val text by lazy { (title + " " + base + " " + extra.values.joinToString(" ")).lowercase() }
    }

    val levels = listOf("Beginner", "Intermediate", "Expert")
    val seasons = listOf("Winter", "Spring", "Summer", "Autumn")
    val formats =
        listOf(
            "Worked example",
            "Interview",
            "Demonstration",
            "Explanation",
            "Match analysis",
            "Live result",
        )

    fun season(day: LocalDate, south: Boolean) =
        seasons[((day.monthValue % 12) / 3 + if (south) 2 else 0) % 4]

    fun terms(s: String) =
        s.lowercase().split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun json(data: Map<String, String>) = JSONObject(data).toString()

    fun parse(text: String) =
        runCatching {
                val o = JSONObject(text)
                o.keys().asSequence().associateWith { o.getString(it) }
            }
            .getOrDefault(emptyMap())

    data class Filter(
        val topic: String = "",
        val omit: Set<String> = emptySet(),
        val level: Int? = null,
        val equipment: Set<String>? = null,
        val muted: Boolean = false,
        val small: Boolean = false,
        val spoilers: Boolean = false,
        val style: String = "",
        val toolsOnly: Boolean = false,
        val preferPractice: Int? = null,
        val requirements: Map<String, String> = emptyMap(),
        val positive: Set<String> = emptySet(),
        val vocabulary: Set<String> = emptySet(),
        val seasonal: String = "",
        val avoidCreator: Set<String> = emptySet(),
        val examples: Set<String> = emptySet(),
    ) {
        fun reasons(l: Lesson): List<String> = buildList {
            if (!l.text.contains(topic.trim(), true)) add("Topic")
            if (omit.any { it in l.text }) add("Exclusion")
            if (positive.isNotEmpty() && positive.none { it in l.text }) add("Content rule")
            if (level != null && l.difficulty !in 0..level) add("Difficulty")
            if (
                equipment != null &&
                    (l.tag("equipment").isEmpty() ||
                        (terms(l.tag("equipment")) - "none").any { it !in equipment })
            )
                add("Equipment")
            if (
                toolsOnly &&
                    (l.tag("equipment").isBlank() || l.tag("equipment").equals("none", true))
            )
                add("Tools")
            if (muted && l.tag("mute") != "Yes") add("Muted")
            if (small && l.tag("small") != "Yes") add("Small screen")
            if (spoilers && (l.tag("style") != "Match analysis" || l.tag("spoilerFree") != "Yes"))
                add("Results")
            for ((k, v) in requirements) if (v.isNotBlank() && !l.tag(k).contains(v.trim(), true))
                add(k)
            if (vocabulary.isNotEmpty() && l.topics.intersect(vocabulary).isEmpty())
                add("Vocabulary")
            if (seasonal.isNotBlank() && !l.tag("season").equals(seasonal, true)) add("Season")
            if (l.creator in avoidCreator) add("Weekly creator limit")
            if (l.tag("example").isNotEmpty() && l.tag("example").lowercase() in examples)
                add("Repeated example")
        }

        fun score(l: Lesson): Int =
            (if (style.isNotBlank() && style == l.tag("style")) 150 else 0) +
                (preferPractice?.let { target -> l.practice?.let { 100 - abs(it - target) } ?: -1 }
                    ?: 0)
    }

    fun sample(lessons: List<Lesson>): List<Lesson> {
        val groups = linkedSetOf<String>()
        return lessons
            .filter { l ->
                val topic = l.paths.firstOrNull() ?: return@filter false
                groups.add(topic)
            }
            .take(3)
    }

    fun relatives(seed: Lesson, pool: List<Lesson>) =
        pool
            .filter { it.id != seed.id && it.topics.intersect(seed.topics).isNotEmpty() }
            .sortedByDescending { it.topics.intersect(seed.topics).size }

    fun vocab(l: Lesson, deck: Set<String>) = terms(l.tag("requires")).filter { it in deck }

    fun gaps(requirements: Set<String>, lessons: List<Lesson>) =
        requirements.filter { req -> lessons.none { it.text.contains(req, true) } }

    fun ceiling(recent: List<String>, slots: Int) =
        recent.groupingBy { it }.eachCount().filterValues { it >= slots }.keys

    fun siblings(pool: List<Lesson>) =
        pool
            .flatMap { it.topics }
            .groupingBy { it }
            .eachCount()
            .filter { it.value >= 2 }
            .toList()
            .sortedByDescending { it.second }
            .take(12)

    fun combine(a: Map<String, String>, b: Map<String, String>) =
        a +
            mapOf(
                "omit" to (terms(a["omit"].orEmpty()) + terms(b["omit"].orEmpty())).joinToString(),
                "positive" to
                    (terms(a["positive"].orEmpty()) + terms(b["positive"].orEmpty())).joinToString(),
            )
}
