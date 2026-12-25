package com.lockedin.morning.learn

import java.time.LocalDate
import kotlin.math.*

internal object FieldStudy {
    data class Note(
        val concept: String,
        val detail: String,
        val kind: String,
        val location: String,
        val date: String,
        val uncertain: Boolean,
        val weather: String,
    )

    fun note(
        concept: String,
        detail: String,
        kind: String,
        location: String,
        day: LocalDate,
        sensitive: Boolean,
        uncertain: Boolean,
        weather: String,
    ) =
        Note(
            concept.trim(),
            detail.trim(),
            kind,
            if (sensitive) "" else location.trim(),
            if (sensitive) "" else day.toString(),
            uncertain,
            weather,
        )

    fun estimate(reference: Double, shadow: Double, target: Double) =
        if (reference > 0 && shadow > 0 && target > 0)
            (target / shadow * reference).takeIf { it.isFinite() }
        else null

    fun sample(seed: Int, count: Int) =
        (0..24).shuffled(kotlin.random.Random(seed)).take(count.coerceIn(0, 25))

    fun firstSightings(notes: List<Note>) =
        notes
            .filter { it.date != "" && it.kind in listOf("Sighting", "Bloom") }
            .groupBy { Triple(it.concept.lowercase(), it.kind, it.date.take(4)) }
            .values
            .map { list -> list.minBy { it.date } }
            .sortedBy { it.date }

    fun route(minutes: Int, stops: List<Pair<String, Int>>): List<String> {
        var time = minutes
        return stops
            .filter { it.second > 0 }
            .sortedBy { it.second }
            .mapNotNull { (name, duration) ->
                if (duration <= time) {
                    time -= duration
                    name
                } else null
            }
    }

    fun words(text: String) =
        Regex("""[\p{L}\p{M}’'-]+""")
            .findAll(text.lowercase())
            .map { it.value }
            .filter { it.any(Char::isLetter) }
            .toSet()

    fun unlock(lines: List<String>, known: Set<String>): List<Pair<String, Int>> =
        lines
            .mapNotNull { (words(it) - known).singleOrNull() }
            .groupingBy { it }
            .eachCount()
            .toList()
            .sortedByDescending { it.second }

    fun box(w: Double, h: Double, d: Double): Pair<Double, Double>? =
        if (minOf(w, h, d) > 0 && maxOf(w, h, d) <= 1e6) 2 * (w * h + w * d + h * d) to w * h * d
        else null

    fun balance(pivot: Float, load: Float) = load * (1f - pivot) / pivot

    fun tower(offsets: List<Double>): Int? {
        for (i in offsets.indices.reversed()) {
            val support = offsets.getOrElse(i - 1) { 0.0 }
            if (abs(offsets.drop(i).average() - support) > .5) return i
        }
        return null
    }
}
